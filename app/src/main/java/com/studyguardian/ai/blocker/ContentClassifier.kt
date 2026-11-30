package com.studyguardian.ai.blocker

import com.studyguardian.ai.data.AppRuleEntity
import com.studyguardian.ai.data.GuardianSettingsState
import com.studyguardian.ai.domain.BreakPermissionMode
import com.studyguardian.ai.domain.ClassificationDecision
import com.studyguardian.ai.domain.ContentCategory
import com.studyguardian.ai.domain.UnknownContentRule

object ShortsReelsDetector {

    data class ShortFormMatch(
        val detected: Boolean,
        val platformLabel: String,
        val detail: String
    )

    private val youtubeShortIndicators = listOf(
        "reel_player_page_container",
        "reel_watch_fragment_root",
        "shorts_player",
        "reel_recycler",
        "browse_feed_shorts",
        "shorts_shelf",
        "reel_shelf",
        "youtube shorts",
        "#shorts",
        "shorts"
    )

    private val instagramReelIndicators = listOf(
        "clips_viewer",
        "reel_viewer",
        "reels_tray",
        "clips_media",
        "reels"
    )

    private val facebookReelIndicators = listOf(
        "fb_shorts",
        "reels_player",
        "reels"
    )

    private val wordBoundaryRegex = Regex("""(?:^|\b)#?shorts?(?:\b|$)""")

    /**
     * Uses only accessible view IDs and visible UI labels exposed by Android AccessibilityService.
     * Does not depend on undocumented internals; falls back transparently if an app hides UI nodes.
     */
    fun detectShortForm(
        packageName: String,
        accessibleTexts: List<String>,
        viewIds: List<String>,
        settings: GuardianSettingsState
    ): ShortFormMatch {
        if (!settings.shortsBlockerEnabled) {
            return ShortFormMatch(false, "", "")
        }

        val lowerTexts = accessibleTexts.map { it.lowercase() }
        val lowerIds = viewIds.map { it.lowercase() }
        val combined = lowerTexts + lowerIds

        // Dedicated short-video apps (always short-form video feed)
        if (packageName == "com.zhiliaoapp.musically" || packageName == "com.ss.android.ugc.trill") {
            return ShortFormMatch(true, "TikTok / Short Video", "Short-form video feed detected")
        }

        if (packageName == "com.google.android.youtube" && settings.blockYoutubeShorts) {
            val matchedByViewId = lowerIds.any { id ->
                youtubeShortIndicators.any { ind -> id.contains(ind) }
            }
            val matchedByText = lowerTexts.any { token ->
                val trimmed = token.trim()
                trimmed == "shorts" ||
                    trimmed.contains("youtube shorts") ||
                    trimmed.contains("#shorts") ||
                    (trimmed.contains("shorts") && wordBoundaryRegex.containsMatchIn(trimmed))
            }
            if (matchedByViewId || matchedByText) {
                return ShortFormMatch(
                    detected = true,
                    platformLabel = "YouTube Shorts",
                    detail = "YouTube Shorts experience detected (regular YouTube lectures remain allowed)."
                )
            }
        }

        if (packageName == "com.instagram.android" && settings.blockInstagramReels) {
            val matched = combined.any { token ->
                instagramReelIndicators.any { ind ->
                    if (ind == "reels") token.trim() == "reels" || token.contains("reels")
                    else token.contains(ind)
                }
            }
            if (matched) {
                return ShortFormMatch(
                    detected = true,
                    platformLabel = "Instagram Reels",
                    detail = "Instagram Reels feed detected via accessible UI indicators."
                )
            }
        }

        if ((packageName == "com.facebook.katana" || packageName == "com.facebook.lite") && settings.blockFacebookReels) {
            val matched = combined.any { token ->
                facebookReelIndicators.any { ind ->
                    if (ind == "reels") token.trim() == "reels" || token.contains("facebook reels")
                    else token.contains(ind)
                }
            }
            if (matched) {
                return ShortFormMatch(
                    detected = true,
                    platformLabel = "Facebook Reels",
                    detail = "Facebook Reels short-video experience detected."
                )
            }
        }

        return ShortFormMatch(false, "", "")
    }
}

object ContentClassifier {

    private val educationalKeywords = listOf(
        "jee", "neet", "ncert", "physics", "chemistry", "mathematics", "maths", "biology",
        "organic", "inorganic", "calculus", "electrostatics", "thermodynamics", "kinematics",
        "lecture", "tutorial", "khan academy", "physics wallah", "unacademy", "vedantu",
        "allen", "aakash", "revision", "pyq", "mock test", "formula", "derivation", "study"
    )

    private val entertainmentKeywords = listOf(
        "comedy", "prank", "standup", "roast", "vlog", "funny", "meme", "trailer",
        "movie", "gaming stream", "bgmi", "free fire", "highlights", "ipl", "reaction"
    )

    private val knownEducationalPackages = setOf(
        "org.khanacademy.android",
        "xyz.penpencil.physicswala",
        "com.unacademyapp",
        "com.byjus.thelearningapp",
        "com.vedantu.app",
        "com.adobe.reader",
        "com.google.android.apps.docs",
        "com.microsoft.office.word",
        "com.duolingo"
    )

    private val knownGamingPackages = setOf(
        "com.pubg.imobile",
        "com.dts.freefireth",
        "com.supercell.clashofclans",
        "com.supercell.clashroyale",
        "com.miHoYo.GenshinImpact",
        "com.activision.callofduty.shooter",
        "com.roblox.client"
    )

    private val knownSocialPackages = setOf(
        "com.instagram.android",
        "com.facebook.katana",
        "com.snapchat.android",
        "com.twitter.android",
        "com.reddit.frontpage",
        "com.zhiliaoapp.musically"
    )

    private val knownEntertainmentPackages = setOf(
        "com.netflix.mediaclient",
        "com.amazon.avod.thirdpartyclient",
        "in.startv.hotstar",
        "com.jio.media.ondemand",
        "tv.twitch.android.app"
    )

    private val knownMessagingPackages = setOf(
        "com.whatsapp",
        "org.telegram.messenger",
        "com.discord",
        "com.google.android.apps.messaging",
        "com.Slack"
    )

    fun classifyLocal(
        packageName: String,
        appLabel: String,
        accessibleTexts: List<String>,
        viewIds: List<String>,
        rules: List<AppRuleEntity>,
        settings: GuardianSettingsState,
        isDuringBreak: Boolean
    ): ClassificationDecision {
        // 1. User explicit rules take top priority
        val explicitRule = rules.firstOrNull { it.packageName == packageName }
        if (explicitRule != null) {
            when (explicitRule.ruleType) {
                "ALLOWLIST", "EXCEPTION" -> {
                    // Even in allowlisted YouTube, check Shorts if Shorts blocker is enabled!
                    if (packageName == "com.google.android.youtube") {
                        val shorts = ShortsReelsDetector.detectShortForm(packageName, accessibleTexts, viewIds, settings)
                        if (shorts.detected && (!isDuringBreak || settings.breakPermissionMode != BreakPermissionMode.ALLOW_ALL)) {
                            return ClassificationDecision(
                                category = ContentCategory.SHORT_FORM_VIDEOS,
                                shouldBlock = true,
                                reason = shorts.detail,
                                isUncertain = false,
                                isShortFormVideo = true
                            )
                        }
                    }
                    return ClassificationDecision(
                        category = ContentCategory.EDUCATIONAL,
                        shouldBlock = false,
                        reason = "Allowed by your Educational Allowlist / Exception rule.",
                        isUncertain = false,
                        isShortFormVideo = false
                    )
                }
                "BLOCKLIST" -> {
                    if (!isDuringBreak || settings.breakPermissionMode != BreakPermissionMode.ALLOW_ALL) {
                        return ClassificationDecision(
                            category = ContentCategory.ENTERTAINMENT,
                            shouldBlock = true,
                            reason = "$appLabel is on your custom Blocklist.",
                            isUncertain = false,
                            isShortFormVideo = false
                        )
                    }
                }
            }
        }

        // 2. Short-form video detection (Shorts / Reels)
        val shortMatch = ShortsReelsDetector.detectShortForm(packageName, accessibleTexts, viewIds, settings)
        if (shortMatch.detected) {
            val blockDuringBreak = isDuringBreak && settings.breakPermissionMode != BreakPermissionMode.ALLOW_ALL
            if (!isDuringBreak || blockDuringBreak) {
                return ClassificationDecision(
                    category = ContentCategory.SHORT_FORM_VIDEOS,
                    shouldBlock = true,
                    reason = "${shortMatch.platformLabel}: ${shortMatch.detail}",
                    isUncertain = false,
                    isShortFormVideo = true
                )
            }
        }

        // 3. During breaks, apply break permissions
        if (isDuringBreak) {
            return when (settings.breakPermissionMode) {
                BreakPermissionMode.ALLOW_ALL -> ClassificationDecision(
                    ContentCategory.UNKNOWN, false, "Break time: unrestricted access enabled.", false, false
                )
                BreakPermissionMode.ALLOW_ALL_EXCEPT_SHORTS -> ClassificationDecision(
                    ContentCategory.UNKNOWN, false, "Break time: allowed (Shorts/Reels still blocked).", false, false
                )
                BreakPermissionMode.ALLOW_MESSAGING_ONLY -> {
                    val isMessaging = packageName in knownMessagingPackages
                    ClassificationDecision(
                        category = if (isMessaging) ContentCategory.MESSAGING else ContentCategory.SOCIAL_MEDIA,
                        shouldBlock = !isMessaging,
                        reason = if (isMessaging) "Break time: messaging permitted." else "Break mode allows Messaging only.",
                        isUncertain = false,
                        isShortFormVideo = false
                    )
                }
            }
        }

        // 4. Smart Mode: Educational vs Distracting inspection for video/browser apps (e.g. YouTube)
        val joinedText = accessibleTexts.joinToString(" ").lowercase()
        val hasEduSignals = educationalKeywords.any { joinedText.contains(it) }
        val hasEntertainmentSignals = entertainmentKeywords.any { joinedText.contains(it) }

        if (packageName == "com.google.android.youtube" || packageName.contains("chrome") || packageName.contains("browser")) {
            return when {
                hasEduSignals && !hasEntertainmentSignals -> ClassificationDecision(
                    category = ContentCategory.EDUCATIONAL,
                    shouldBlock = false,
                    reason = "Educational lecture/study content detected.",
                    isUncertain = false,
                    isShortFormVideo = false
                )
                hasEntertainmentSignals -> ClassificationDecision(
                    category = ContentCategory.ENTERTAINMENT,
                    shouldBlock = true,
                    reason = "Distracting entertainment keywords detected during study session.",
                    isUncertain = false,
                    isShortFormVideo = false
                )
                else -> applyUnknownRule(settings.unknownContentRule, "$appLabel (content topic not determinable)")
            }
        }

        // 5. Known package categories
        return when (packageName) {
            in knownEducationalPackages -> ClassificationDecision(
                ContentCategory.EDUCATIONAL, false, "Educational study application.", false, false
            )
            in knownGamingPackages -> ClassificationDecision(
                ContentCategory.GAMING, true, "Gaming app blocked during scheduled study.", false, false
            )
            in knownEntertainmentPackages -> ClassificationDecision(
                ContentCategory.ENTERTAINMENT, true, "Entertainment streaming blocked during scheduled study.", false, false
            )
            in knownSocialPackages -> ClassificationDecision(
                ContentCategory.SOCIAL_MEDIA, true, "Social media blocked during scheduled study.", false, false
            )
            in knownMessagingPackages -> ClassificationDecision(
                ContentCategory.MESSAGING, false, "Messaging permitted unless added to your blocklist.", false, false
            )
            else -> applyUnknownRule(settings.unknownContentRule, appLabel)
        }
    }

    private fun applyUnknownRule(rule: UnknownContentRule, label: String): ClassificationDecision {
        return when (rule) {
            UnknownContentRule.BLOCK -> ClassificationDecision(
                category = ContentCategory.UNKNOWN,
                shouldBlock = true,
                reason = "Strict Unknown Rule: $label blocked until added to your Allowlist.",
                isUncertain = true,
                isShortFormVideo = false
            )
            UnknownContentRule.ASK_REVIEW -> ClassificationDecision(
                category = ContentCategory.UNKNOWN,
                shouldBlock = false,
                reason = "$label has unknown study classification (reviewable in Smart Protection).",
                isUncertain = true,
                isShortFormVideo = false
            )
            UnknownContentRule.ALLOW -> ClassificationDecision(
                category = ContentCategory.UNKNOWN,
                shouldBlock = false,
                reason = "Allowed under Unknown Content = Allow rule.",
                isUncertain = true,
                isShortFormVideo = false
            )
        }
    }
}
