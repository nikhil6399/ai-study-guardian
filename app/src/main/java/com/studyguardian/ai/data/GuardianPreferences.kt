package com.studyguardian.ai.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppThemeMode
import com.studyguardian.ai.domain.BreakPermissionMode
import com.studyguardian.ai.domain.FocusTimerUiState
import com.studyguardian.ai.domain.ScheduleMode
import com.studyguardian.ai.domain.TimerPresetMode
import com.studyguardian.ai.domain.UnknownContentRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.guardianDataStore: DataStore<Preferences> by preferencesDataStore(name = "guardian_prefs")

data class GuardianSettingsState(
    val protectionEnabled: Boolean = true,
    val smartModeEnabled: Boolean = true,
    val shortsBlockerEnabled: Boolean = true,
    val blockYoutubeShorts: Boolean = true,
    val blockInstagramReels: Boolean = true,
    val blockFacebookReels: Boolean = true,
    val unknownContentRule: UnknownContentRule = UnknownContentRule.ASK_REVIEW,
    val breakPermissionMode: BreakPermissionMode = BreakPermissionMode.ALLOW_MESSAGING_ONLY,
    val aiContentClassificationOptIn: Boolean = false,
    val pauseUntilMillis: Long = 0L,
    val emergencyExitUntilMillis: Long = 0L,
    val emergencyExitCountToday: Int = 0,
    val schedulePaused: Boolean = false,
    val activeScheduleMode: ScheduleMode = ScheduleMode.REGULAR,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val lastTimezoneId: String = ""
)

class GuardianPreferences(private val context: Context) {

    private object Keys {
        val PROTECTION_ENABLED = booleanPreferencesKey("protection_enabled")
        val SMART_MODE_ENABLED = booleanPreferencesKey("smart_mode_enabled")
        val SHORTS_BLOCKER_ENABLED = booleanPreferencesKey("shorts_blocker_enabled")
        val BLOCK_YT_SHORTS = booleanPreferencesKey("block_yt_shorts")
        val BLOCK_IG_REELS = booleanPreferencesKey("block_ig_reels")
        val BLOCK_FB_REELS = booleanPreferencesKey("block_fb_reels")
        val UNKNOWN_CONTENT_RULE = stringPreferencesKey("unknown_content_rule")
        val BREAK_PERMISSION_MODE = stringPreferencesKey("break_permission_mode")
        val AI_CLASSIFY_OPT_IN = booleanPreferencesKey("ai_classify_opt_in")
        val PAUSE_UNTIL_MILLIS = longPreferencesKey("pause_until_millis")
        val EMERGENCY_EXIT_UNTIL_MILLIS = longPreferencesKey("emergency_exit_until_millis")
        val EMERGENCY_COUNT_TODAY = intPreferencesKey("emergency_count_today")
        val EMERGENCY_DAY = longPreferencesKey("emergency_day")
        val SCHEDULE_PAUSED = booleanPreferencesKey("schedule_paused")
        val ACTIVE_SCHEDULE_MODE = stringPreferencesKey("active_schedule_mode")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LAST_TIMEZONE_ID = stringPreferencesKey("last_timezone_id")
        val GUEST_MODE_ENABLED = booleanPreferencesKey("guest_mode_enabled")

        // Timer persistence
        val TIMER_MODE = stringPreferencesKey("timer_mode")
        val TIMER_TOTAL_SEC = intPreferencesKey("timer_total_sec")
        val TIMER_REMAINING_SEC = intPreferencesKey("timer_remaining_sec")
        val TIMER_IS_RUNNING = booleanPreferencesKey("timer_is_running")
        val TIMER_TARGET_END_MILLIS = longPreferencesKey("timer_target_end_millis")
        val TIMER_SUBJECT = stringPreferencesKey("timer_subject")
        val TIMER_CUSTOM_MIN = intPreferencesKey("timer_custom_min")
    }

    val guestModeFlow: Flow<Boolean> = context.guardianDataStore.data.map { prefs ->
        prefs[Keys.GUEST_MODE_ENABLED] ?: false
    }

    suspend fun setGuestMode(enabled: Boolean) {
        context.guardianDataStore.edit { it[Keys.GUEST_MODE_ENABLED] = enabled }
    }

    val settingsFlow: Flow<GuardianSettingsState> = context.guardianDataStore.data.map { prefs ->
        GuardianSettingsState(
            protectionEnabled = prefs[Keys.PROTECTION_ENABLED] ?: true,
            smartModeEnabled = prefs[Keys.SMART_MODE_ENABLED] ?: true,
            shortsBlockerEnabled = prefs[Keys.SHORTS_BLOCKER_ENABLED] ?: true,
            blockYoutubeShorts = prefs[Keys.BLOCK_YT_SHORTS] ?: true,
            blockInstagramReels = prefs[Keys.BLOCK_IG_REELS] ?: true,
            blockFacebookReels = prefs[Keys.BLOCK_FB_REELS] ?: true,
            unknownContentRule = prefs[Keys.UNKNOWN_CONTENT_RULE]?.let {
                runCatching { UnknownContentRule.valueOf(it) }.getOrNull()
            } ?: UnknownContentRule.ASK_REVIEW,
            breakPermissionMode = prefs[Keys.BREAK_PERMISSION_MODE]?.let {
                runCatching { BreakPermissionMode.valueOf(it) }.getOrNull()
            } ?: BreakPermissionMode.ALLOW_MESSAGING_ONLY,
            aiContentClassificationOptIn = prefs[Keys.AI_CLASSIFY_OPT_IN] ?: false,
            pauseUntilMillis = prefs[Keys.PAUSE_UNTIL_MILLIS] ?: 0L,
            emergencyExitUntilMillis = prefs[Keys.EMERGENCY_EXIT_UNTIL_MILLIS] ?: 0L,
            emergencyExitCountToday = prefs[Keys.EMERGENCY_COUNT_TODAY] ?: 0,
            schedulePaused = prefs[Keys.SCHEDULE_PAUSED] ?: false,
            activeScheduleMode = prefs[Keys.ACTIVE_SCHEDULE_MODE]?.let {
                runCatching { ScheduleMode.valueOf(it) }.getOrNull()
            } ?: ScheduleMode.REGULAR,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { AppThemeMode.valueOf(it) }.getOrNull()
            } ?: AppThemeMode.DARK,
            lastTimezoneId = prefs[Keys.LAST_TIMEZONE_ID] ?: ""
        )
    }

    val timerFlow: Flow<FocusTimerUiState> = context.guardianDataStore.data.map { prefs ->
        val mode = prefs[Keys.TIMER_MODE]?.let {
            runCatching { TimerPresetMode.valueOf(it) }.getOrNull()
        } ?: TimerPresetMode.FOCUS_25
        val isRunning = prefs[Keys.TIMER_IS_RUNNING] ?: false
        val targetEnd = prefs[Keys.TIMER_TARGET_END_MILLIS] ?: 0L
        val total = prefs[Keys.TIMER_TOTAL_SEC] ?: (mode.defaultMinutes * 60)
        val savedRemaining = prefs[Keys.TIMER_REMAINING_SEC] ?: total
        val computedRemaining = if (isRunning && targetEnd > 0L) {
            ((targetEnd - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
        } else {
            savedRemaining
        }
        FocusTimerUiState(
            mode = mode,
            totalSeconds = total,
            remainingSeconds = computedRemaining,
            isRunning = isRunning && computedRemaining > 0,
            selectedSubject = prefs[Keys.TIMER_SUBJECT] ?: "Physics",
            targetEndMillis = targetEnd,
            customMinutes = prefs[Keys.TIMER_CUSTOM_MIN] ?: 45
        )
    }

    suspend fun getSettingsOnce(): GuardianSettingsState = settingsFlow.first()

    suspend fun getTimerOnce(): FocusTimerUiState = timerFlow.first()

    suspend fun setProtectionEnabled(enabled: Boolean) {
        context.guardianDataStore.edit { it[Keys.PROTECTION_ENABLED] = enabled }
    }

    suspend fun setSmartModeEnabled(enabled: Boolean) {
        context.guardianDataStore.edit { it[Keys.SMART_MODE_ENABLED] = enabled }
    }

    suspend fun setShortsBlocker(
        master: Boolean? = null,
        youtube: Boolean? = null,
        instagram: Boolean? = null,
        facebook: Boolean? = null
    ) {
        context.guardianDataStore.edit { prefs ->
            master?.let { prefs[Keys.SHORTS_BLOCKER_ENABLED] = it }
            youtube?.let { prefs[Keys.BLOCK_YT_SHORTS] = it }
            instagram?.let { prefs[Keys.BLOCK_IG_REELS] = it }
            facebook?.let { prefs[Keys.BLOCK_FB_REELS] = it }
        }
    }

    suspend fun setUnknownContentRule(rule: UnknownContentRule) {
        context.guardianDataStore.edit { it[Keys.UNKNOWN_CONTENT_RULE] = rule.name }
    }

    suspend fun setBreakPermissionMode(mode: BreakPermissionMode) {
        context.guardianDataStore.edit { it[Keys.BREAK_PERMISSION_MODE] = mode.name }
    }

    suspend fun setAiClassificationOptIn(optIn: Boolean) {
        context.guardianDataStore.edit { it[Keys.AI_CLASSIFY_OPT_IN] = optIn }
    }

    suspend fun setTemporaryPauseUntil(untilMillis: Long) {
        context.guardianDataStore.edit { it[Keys.PAUSE_UNTIL_MILLIS] = untilMillis }
    }

    suspend fun triggerEmergencyExit(untilMillis: Long, epochDay: Long) {
        context.guardianDataStore.edit { prefs ->
            val prevDay = prefs[Keys.EMERGENCY_DAY] ?: 0L
            val currentCount = if (prevDay == epochDay) prefs[Keys.EMERGENCY_COUNT_TODAY] ?: 0 else 0
            prefs[Keys.EMERGENCY_DAY] = epochDay
            prefs[Keys.EMERGENCY_COUNT_TODAY] = currentCount + 1
            prefs[Keys.EMERGENCY_EXIT_UNTIL_MILLIS] = untilMillis
        }
    }

    suspend fun setSchedulePaused(paused: Boolean) {
        context.guardianDataStore.edit { it[Keys.SCHEDULE_PAUSED] = paused }
    }

    suspend fun setActiveScheduleMode(mode: ScheduleMode) {
        context.guardianDataStore.edit { it[Keys.ACTIVE_SCHEDULE_MODE] = mode.name }
    }

    suspend fun setAudioVisualSettings(
        sound: Boolean? = null,
        vibration: Boolean? = null,
        notifications: Boolean? = null
    ) {
        context.guardianDataStore.edit { prefs ->
            sound?.let { prefs[Keys.SOUND_ENABLED] = it }
            vibration?.let { prefs[Keys.VIBRATION_ENABLED] = it }
            notifications?.let { prefs[Keys.NOTIFICATIONS_ENABLED] = it }
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.guardianDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLastTimezoneId(zoneId: String) {
        context.guardianDataStore.edit { it[Keys.LAST_TIMEZONE_ID] = zoneId }
    }

    suspend fun saveTimerState(state: FocusTimerUiState) {
        context.guardianDataStore.edit { prefs ->
            prefs[Keys.TIMER_MODE] = state.mode.name
            prefs[Keys.TIMER_TOTAL_SEC] = state.totalSeconds
            prefs[Keys.TIMER_REMAINING_SEC] = state.remainingSeconds
            prefs[Keys.TIMER_IS_RUNNING] = state.isRunning
            prefs[Keys.TIMER_TARGET_END_MILLIS] = state.targetEndMillis
            prefs[Keys.TIMER_SUBJECT] = state.selectedSubject
            prefs[Keys.TIMER_CUSTOM_MIN] = state.customMinutes
        }
    }

    suspend fun clearAllPreferences() {
        context.guardianDataStore.edit { it.clear() }
    }
}
