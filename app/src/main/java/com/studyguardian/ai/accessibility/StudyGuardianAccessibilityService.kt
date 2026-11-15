package com.studyguardian.ai.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.studyguardian.ai.ai.GeminiAiService
import com.studyguardian.ai.blocker.BlockingOverlayActivity
import com.studyguardian.ai.blocker.ContentClassifier
import com.studyguardian.ai.data.BlockedEventEntity
import com.studyguardian.ai.data.GuardianPreferences
import com.studyguardian.ai.database.StudyGuardianDatabase
import com.studyguardian.ai.domain.ContentCategory
import com.studyguardian.ai.domain.UnknownContentRule
import com.studyguardian.ai.repository.StudyGuardianContainer
import com.studyguardian.ai.scheduler.ScheduleEngine
import com.studyguardian.ai.utils.InstalledAppsHelper
import com.studyguardian.ai.utils.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Privacy-first local AccessibilityService:
 * - Only runs inspection during active scheduled study/break or active Focus Timer.
 * - Reads only foreground package name and accessible UI labels strictly in memory.
 * - Never captures screenshots or stores/uploads personal chat content.
 */
class StudyGuardianAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lastCheckMillis = 0L
    private var lastBlockedPkg = ""
    private var lastBlockedMillis = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui" || pkg.contains("launcher")) return

        val now = System.currentTimeMillis()
        if (now - lastCheckMillis < 450L) return
        lastCheckMillis = now

        // Snapshot accessible text & viewIds locally in memory before async work
        val texts = mutableListOf<String>()
        val viewIds = mutableListOf<String>()
        event.text?.forEach { cs ->
            val str = cs?.toString()?.trim().orEmpty()
            if (str.isNotBlank() && texts.size < 18) texts.add(str)
        }
        val root = rootInActiveWindow
        if (root != null) {
            collectAccessibleHints(root, texts, viewIds, depth = 0)
        }

        serviceScope.launch {
            val prefs = GuardianPreferences(applicationContext)
            val settings = prefs.getSettingsOnce()
            if (!settings.protectionEnabled) return@launch
            if (now < settings.pauseUntilMillis || now < settings.emergencyExitUntilMillis) return@launch

            val db = StudyGuardianDatabase.getInstance(applicationContext)
            val sessions = db.scheduleDao().getAllSessionsOnce()
            val scheduleStatus = ScheduleEngine.evaluateNow(
                allSessions = sessions,
                mode = settings.activeScheduleMode,
                schedulePaused = settings.schedulePaused
            )
            val timerState = prefs.getTimerOnce()
            val focusTimerActive = timerState.isRunning && !timerState.mode.name.contains("BREAK")

            // Outside scheduled study/break and without an active Focus Timer, do not enforce scheduled blocking.
            if (!scheduleStatus.isInStudySession && !scheduleStatus.isInBreak && !focusTimerActive) {
                return@launch
            }

            val rules = db.blockerDao().getAppRulesOnce()
            val appLabel = InstalledAppsHelper.getAppLabel(applicationContext, pkg)

            var decision = ContentClassifier.classifyLocal(
                packageName = pkg,
                appLabel = appLabel,
                accessibleTexts = texts,
                viewIds = viewIds,
                rules = rules,
                settings = settings,
                isDuringBreak = scheduleStatus.isInBreak && !focusTimerActive
            )

            // Optional minimal-metadata Gemini Flash-Lite refinement ONLY when user explicitly opted in
            if (settings.aiContentClassificationOptIn &&
                decision.isUncertain &&
                decision.category == ContentCategory.UNKNOWN &&
                !scheduleStatus.isInBreak
            ) {
                val snippet = texts.firstOrNull { it.length in 5..100 }.orEmpty()
                val aiResult = StudyGuardianContainer.getRepository(applicationContext)
                    .aiService.classifyContentMetadataOptional(appLabel, snippet)
                if (aiResult != null && aiResult.category != ContentCategory.UNKNOWN) {
                    val blockByAi = aiResult.category.isDistractingByDefault ||
                        (settings.unknownContentRule == UnknownContentRule.BLOCK && aiResult.category != ContentCategory.EDUCATIONAL)
                    decision = decision.copy(
                        category = aiResult.category,
                        shouldBlock = blockByAi,
                        reason = aiResult.reason,
                        isUncertain = false,
                        usedAi = true
                    )
                }
            }

            if (decision.shouldBlock) {
                if (pkg == lastBlockedPkg && now - lastBlockedMillis < 2500L) return@launch
                lastBlockedPkg = pkg
                lastBlockedMillis = now

                val eventId = db.blockerDao().insertBlockedEvent(
                    BlockedEventEntity(
                        packageName = pkg,
                        appLabel = appLabel,
                        categoryName = decision.category.displayName,
                        reason = decision.reason,
                        wasShortForm = decision.isShortFormVideo,
                        dateEpochDay = TimeUtils.currentEpochDay()
                    )
                )

                val remainingMins = if (focusTimerActive) {
                    (timerState.remainingSeconds / 60).coerceAtLeast(1)
                } else {
                    scheduleStatus.remainingActiveMinutes
                }

                val overlayIntent = Intent(applicationContext, BlockingOverlayActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra(BlockingOverlayActivity.EXTRA_PACKAGE_NAME, pkg)
                    putExtra(BlockingOverlayActivity.EXTRA_APP_LABEL, appLabel)
                    putExtra(BlockingOverlayActivity.EXTRA_CATEGORY, decision.category.displayName)
                    putExtra(BlockingOverlayActivity.EXTRA_REASON, decision.reason)
                    putExtra(BlockingOverlayActivity.EXTRA_REMAINING_MINUTES, remainingMins)
                    putExtra(BlockingOverlayActivity.EXTRA_EVENT_ID, eventId)
                }
                startActivity(overlayIntent)
            }
        }
    }

    private fun collectAccessibleHints(
        node: AccessibilityNodeInfo,
        texts: MutableList<String>,
        viewIds: MutableList<String>,
        depth: Int
    ) {
        if (depth > 5 || (texts.size >= 24 && viewIds.size >= 24)) return
        node.viewIdResourceName?.let { id ->
            if (viewIds.size < 24) viewIds.add(id)
        }
        node.text?.toString()?.trim()?.takeIf { it.isNotBlank() && it.length <= 120 }?.let { t ->
            if (texts.size < 24) texts.add(t)
        }
        node.contentDescription?.toString()?.trim()?.takeIf { it.isNotBlank() && it.length <= 120 }?.let { d ->
            if (texts.size < 24) texts.add(d)
        }
        for (i in 0 until node.childCount.coerceAtMost(12)) {
            val child = node.getChild(i) ?: continue
            collectAccessibleHints(child, texts, viewIds, depth + 1)
        }
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        fun isServiceEnabled(context: Context): Boolean {
            val expected = ComponentName(context, StudyGuardianAccessibilityService::class.java)
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                val component = ComponentName.unflattenFromString(splitter.next())
                if (component == expected) return true
            }
            return false
        }
    }
}
