package com.studyguardian.ai.studytube

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class StudyTubeCategory(
    val label: String,
    val defaultQuery: String,
    val chips: List<String>
) {
    ALL_STUDY(
        label = "All Study",
        defaultQuery = "NCERT JEE NEET UPSC coding full lecture study",
        chips = listOf(
            "Physics Full Chapter One Shot",
            "Organic Chemistry Complete Revision",
            "Mathematics Calculus Full Lecture",
            "NCERT Biology Line by Line"
        )
    ),
    CLASS_1_TO_8(
        label = "Class 1–8",
        defaultQuery = "NCERT Class 1 to 8 Maths Science English full chapter",
        chips = listOf(
            "Class 5 Maths NCERT Full Chapter",
            "Class 6 Science NCERT Lecture",
            "Class 7 Maths & Science Complete",
            "Class 8 NCERT Maths Science Olympiad"
        )
    ),
    CLASS_9_10(
        label = "Class 9–10",
        defaultQuery = "CBSE Class 9 Class 10 NCERT board exam full lecture",
        chips = listOf(
            "Class 9 Science & Maths NCERT",
            "Class 10 Maths Full Syllabus One Shot",
            "Class 10 Science Board Revision",
            "Class 10 SST & English Grammar"
        )
    ),
    CLASS_11_12(
        label = "Class 11–12",
        defaultQuery = "Class 11 Class 12 NCERT Physics Chemistry Maths Biology Commerce",
        chips = listOf(
            "Class 11 Physics Kinematics & Laws",
            "Class 11 Chemistry Thermodynamics",
            "Class 12 Physics Derivations One Shot",
            "Class 12 Maths Integration & Vectors"
        )
    ),
    JEE_NEET(
        label = "JEE & NEET",
        defaultQuery = "JEE Main Advanced NEET UG full chapter lecture PYQ",
        chips = listOf(
            "JEE Main Physics Complete PYQ",
            "JEE Maths Calculus & Algebra",
            "NEET Biology Complete NCERT",
            "NEET Chemistry Organic & Physical"
        )
    ),
    UPSC_GOVT(
        label = "UPSC / SSC / Govt",
        defaultQuery = "UPSC CSE SSC CGL Banking Railway NDA CDS full lecture",
        chips = listOf(
            "UPSC Indian Polity Laxmikanth",
            "SSC CGL Maths & Reasoning Full",
            "Banking IBPS SBI Quantitative Aptitude",
            "Railway NDA CDS GK & Science"
        )
    ),
    COLLEGE_EXAMS(
        label = "CUET / GATE / College",
        defaultQuery = "CUET GATE CAT BTech BSc engineering full lecture",
        chips = listOf(
            "CUET Domain & General Test Prep",
            "GATE Computer Science Full Course",
            "Engineering Mathematics Complete",
            "BSc & Semester Exam Revision"
        )
    ),
    CODING_TECH(
        label = "Coding & Tech",
        defaultQuery = "coding programming computer science artificial intelligence full course",
        chips = listOf(
            "Kotlin Android Jetpack Compose",
            "Data Structures Algorithms DSA",
            "Python Full Course Programming",
            "Machine Learning AI & Linux"
        )
    )
}

object StudyTubeFilter {

    private val allowedHosts = setOf(
        "m.youtube.com",
        "www.youtube.com",
        "youtube.com",
        "youtu.be",
        "www.youtube-nocookie.com",
        "youtube-nocookie.com",
        "accounts.google.com",
        "accounts.youtube.com",
        "myaccount.google.com",
        "consent.google.com",
        "consent.youtube.com",
        "ogs.google.com",
        "apis.google.com"
    )

    private val cdnAssetHosts = setOf(
        "googlevideo.com",
        "ytimg.com",
        "ggpht.com",
        "gstatic.com",
        "googleusercontent.com",
        "googleapis.com",
        "gvt1.com"
    )

    private val distractingKeywords = listOf(
        "shorts",
        "#shorts",
        "short video",
        "reels",
        "tiktok",
        "prank",
        "comedy",
        "standup",
        "stand-up",
        "roast",
        "vlog",
        "meme",
        "funny",
        "movie",
        "trailer",
        "web series",
        "dj remix",
        "bgmi",
        "pubg",
        "free fire",
        "gta",
        "minecraft",
        "gaming",
        "reaction",
        "gossip",
        "bigg boss",
        "ipl highlights",
        "cricket match"
    )

    private val studyCodingTechKeywords = listOf(
        "study", "lecture", "class", "class 1", "class 2", "class 3", "class 4",
        "class 5", "class 6", "class 7", "class 8", "class 9", "class 10",
        "class 11", "class 12", "ncert", "cbse", "icse", "state board",
        "jee", "neet", "upsc", "ssc", "cgl", "chsl", "banking", "ibps", "sbi",
        "railway", "rrb", "nda", "cds", "gate", "cuet", "cat", "clat", "olympiad",
        "physics", "chemistry", "math", "maths", "mathematics", "biology", "science",
        "history", "geography", "economics", "polity", "accountancy", "commerce",
        "hindi", "sanskrit", "english grammar", "aptitude", "reasoning", "gk", "gs",
        "exam", "board", "revision", "one shot", "pyq", "formula", "derivation",
        "tutorial", "course", "lesson", "btech", "bsc", "diploma", "polytechnic",
        "coding", "programming", "code", "developer", "software", "android", "kotlin",
        "java", "python", "c++", "javascript", "typescript", "react", "web dev",
        "dsa", "algorithm", "data structure", "leetcode", "system design", "sql",
        "database", "tech", "technology", "computer", "ai", "machine learning",
        "deep learning", "linux", "git", "github", "cloud", "docker", "cs50",
        "mit", "nptel", "khan academy", "freecodecamp", "engineering", "cybersecurity"
    )

    private val distractingWordRegexes = distractingKeywords.map { kw ->
        Regex("""(?:^|\b)${Regex.escape(kw)}(?:\b|$)""", RegexOption.IGNORE_CASE)
    }

    private val studyWordRegexes = studyCodingTechKeywords.map { kw ->
        Regex("""(?:^|\b)${Regex.escape(kw)}(?:\b|$)""", RegexOption.IGNORE_CASE)
    }

    fun isShortsUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("/shorts/") ||
            lower.endsWith("/shorts") ||
            lower.contains("youtube.com/shorts") ||
            lower.contains("youtu.be/shorts") ||
            lower.contains("reel_watch")
    }

    fun isAccountOrExternalPromptUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.startsWith("intent:") ||
            lower.startsWith("vnd.youtube:") ||
            lower.contains("play.google.com")
    }

    fun isDistractingFeedUrl(url: String): Boolean {
        val lower = url.lowercase()
        return isShortsUrl(lower) ||
            isAccountOrExternalPromptUrl(lower) ||
            lower.contains("/feed/trending") ||
            lower.contains("/gaming")
    }

    fun isAssetOrMediaHost(host: String): Boolean {
        val h = host.lowercase()
        return cdnAssetHosts.any { h == it || h.endsWith(".$it") }
    }

    fun isAllowedNavigationUrl(url: String): Boolean {
        val trimmed = url.trim()
        val lowerTrimmed = trimmed.lowercase()
        if (lowerTrimmed.startsWith("about:") ||
            lowerTrimmed.startsWith("data:") ||
            lowerTrimmed.startsWith("blob:") ||
            lowerTrimmed.startsWith("javascript:")
        ) {
            return true
        }
        if (isAccountOrExternalPromptUrl(lowerTrimmed)) return false
        val uri = runCatching { URI.create(trimmed) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme != "https" && scheme != "http") return false

        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank()) return false
        if (isAssetOrMediaHost(host)) return true

        val isYtOrAuthHost = allowedHosts.any { host == it || host.endsWith(".$it") }
        if (!isYtOrAuthHost) return false

        if (isDistractingFeedUrl(trimmed)) return false

        val path = uri.path.orEmpty().lowercase()
        if (path.startsWith("/results")) {
            val query = extractQueryParam(uri.rawQuery.orEmpty(), "search_query")
            if (query.isNotBlank() && isDistractingText(query)) {
                return false
            }
        }
        return true
    }

    private fun extractQueryParam(rawQuery: String, key: String): String {
        if (rawQuery.isBlank()) return ""
        return rawQuery.split("&").firstNotNullOfOrNull { pair ->
            val parts = pair.split("=", limit = 2)
            if (parts.size == 2 && parts[0] == key) {
                runCatching { URLDecoder.decode(parts[1], StandardCharsets.UTF_8.name()) }.getOrDefault(parts[1])
            } else {
                null
            }
        }.orEmpty()
    }

    fun isDistractingText(rawText: String): Boolean {
        val clean = rawText.trim()
        if (clean.isBlank()) return false
        val hasDistracting = distractingWordRegexes.any { it.containsMatchIn(clean) }
        if (!hasDistracting) return false

        val lower = clean.lowercase()
        if (lower.contains("shorts") || lower.contains("reel") || lower.contains("prank") ||
            lower.contains("bgmi") || lower.contains("free fire") || lower.contains("roast") ||
            lower.contains("comedy") || lower.contains("trailer")
        ) {
            return true
        }
        val hasStudyIntent = studyWordRegexes.any { it.containsMatchIn(clean) }
        return !hasStudyIntent
    }

    fun isAllowedTitle(rawTitle: String): Boolean {
        val clean = rawTitle.trim()
        if (clean.isBlank()) return true
        return !isDistractingText(clean)
    }

    fun buildStudySearchUrl(rawQuery: String, category: StudyTubeCategory): String {
        val sanitized = rawQuery
            .replace(Regex("""#?shorts?\b""", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifBlank { category.defaultQuery }

        val finalQuery = if (studyWordRegexes.any { it.containsMatchIn(sanitized) }) {
            sanitized
        } else {
            val suffix = when (category) {
                StudyTubeCategory.CODING_TECH -> "coding programming technology lecture"
                StudyTubeCategory.CLASS_1_TO_8 -> "NCERT class school study lecture"
                StudyTubeCategory.CLASS_9_10 -> "NCERT board exam study lecture"
                StudyTubeCategory.CLASS_11_12 -> "NCERT class 11 12 lecture"
                StudyTubeCategory.JEE_NEET -> "JEE NEET full lecture"
                StudyTubeCategory.UPSC_GOVT -> "UPSC SSC govt exam lecture"
                StudyTubeCategory.COLLEGE_EXAMS -> "CUET GATE engineering lecture"
                StudyTubeCategory.ALL_STUDY -> "study lecture full course"
            }
            "$sanitized $suffix"
        }

        val encoded = URLEncoder.encode(finalQuery, StandardCharsets.UTF_8.name())
        return "https://m.youtube.com/results?search_query=$encoded"
    }

    /**
     * CSS & JS injected into m.youtube.com so:
     * - Shorts tabs, Shorts reels/lockups, Gaming, and "Open in YouTube App" external prompts are cleanly hidden.
     * - Full native YouTube features (Search, Home, Subscriptions, You/History/Downloads, Sign-In when needed,
     *   video quality settings, captions, playback speed, fullscreen, seek bar) work 100% smoothly.
     */
    val YOUTUBE_STUDY_INJECTION_JS: String = """
        (function() {
            if (!document.getElementById('studytube-style')) {
                var style = document.createElement('style');
                style.id = 'studytube-style';
                style.textContent = [
                    'ytm-reel-shelf-renderer',
                    'ytd-reel-shelf-renderer',
                    'ytm-shorts-lockup-view-model',
                    'ytm-shorts-lockup-view-model-v2',
                    'ytm-reel-item-renderer',
                    'a[href*="/shorts/"]',
                    'ytm-pivot-bar-item-renderer[tab-identifier="FEshorts"]',
                    'ytm-chips-shelf-renderer a[href*="shorts"]',
                    '.reel-shelf-items',
                    '#shorts-container',
                    'a[href^="intent:"]',
                    'a[href^="vnd.youtube"]',
                    'ytm-app-install-banner',
                    '.open-app-button',
                    '.mobile-topbar-header-endpoint[href*="intent:"]'
                ].join(', ') + ' { display: none !important; visibility: hidden !important; height: 0 !important; max-height: 0 !important; overflow: hidden !important; pointer-events: none !important; }';
                (document.head || document.documentElement).appendChild(style);
            }

            var isScrubbing = false;
            var scrubTimer = null;

            function shouldBlockExternalOrShorts(el) {
                if (!el) return false;
                var txt = (el.textContent || '').trim().toLowerCase();
                var aria = (el.getAttribute('aria-label') || '').trim().toLowerCase();
                var href = (el.getAttribute('href') || '').trim().toLowerCase();
                var combined = txt + ' ' + aria;
                if (href.indexOf('intent:') === 0 || href.indexOf('vnd.youtube') === 0 || href.indexOf('/shorts') !== -1) {
                    return true;
                }
                if (combined === 'open app' || combined === 'open youtube' || combined === 'get youtube' || combined === 'use app') {
                    return true;
                }
                return false;
            }

            function scrubYouTubeDom() {
                if (isScrubbing) return;
                isScrubbing = true;
                try {
                    var href = window.location.href || '';
                    var lowerHref = href.toLowerCase();
                    if (lowerHref.indexOf('/shorts') !== -1 || lowerHref.indexOf('/gaming') !== -1) {
                        if (window.StudyTubeBridge) {
                            window.StudyTubeBridge.onShortsBlocked(href);
                        }
                        return;
                    }

                    var pivots = document.querySelectorAll('ytm-pivot-bar-item-renderer, [role="tab"]');
                    for (var i = 0; i < pivots.length; i++) {
                        var el = pivots[i];
                        var txt = (el.textContent || '').trim().toLowerCase();
                        if (txt === 'shorts' || txt === 'gaming' || el.querySelector('a[href*="/shorts"]')) {
                            if (el.style.display !== 'none') el.style.display = 'none';
                        }
                    }

                    var banners = document.querySelectorAll('ytm-app-install-banner, ytm-mobile-topbar-renderer a, ytm-mobile-topbar-renderer button');
                    for (var h = 0; h < banners.length; h++) {
                        var act = banners[h];
                        if (act.style.display === 'none') continue;
                        if (act.tagName.toLowerCase().indexOf('app-install') !== -1 || shouldBlockExternalOrShorts(act)) {
                            act.style.display = 'none';
                        }
                    }

                    var reelShelves = document.querySelectorAll('ytm-reel-shelf-renderer, ytd-reel-shelf-renderer');
                    for (var j = 0; j < reelShelves.length; j++) {
                        var shelf = reelShelves[j];
                        if (shelf.style.display !== 'none') {
                            shelf.style.display = 'none';
                        }
                    }

                    var shortsLinks = document.querySelectorAll('a[href*="/shorts/"]');
                    for (var k = 0; k < shortsLinks.length; k++) {
                        var a = shortsLinks[k];
                        var card = a.closest('ytm-video-with-context-renderer, ytm-compact-video-renderer, ytm-rich-item-renderer, ytm-reel-item-renderer, ytm-shorts-lockup-view-model, ytm-shorts-lockup-view-model-v2');
                        if (card) {
                            if (card.style.display !== 'none') card.style.display = 'none';
                        } else if (a.style.display !== 'none') {
                            a.style.display = 'none';
                        }
                    }

                    if (href.indexOf('/watch') !== -1 && window.StudyTubeBridge) {
                        var titleEl = document.querySelector('h2.slim-video-information-title, .slim-video-metadata-header h2, h1.title');
                        var titleTxt = (titleEl && titleEl.textContent) ? titleEl.textContent.trim() : (document.title || '');
                        if (titleTxt && titleTxt.toLowerCase() !== 'youtube' && titleTxt !== window.__lastStudyTubeTitle) {
                            window.__lastStudyTubeTitle = titleTxt;
                            window.StudyTubeBridge.onWatchTitleDetected(titleTxt, href);
                        }
                    }
                } catch (e) {} finally {
                    isScrubbing = false;
                }
            }

            function scheduleScrub() {
                if (scrubTimer) return;
                scrubTimer = setTimeout(function() {
                    scrubTimer = null;
                    scrubYouTubeDom();
                }, 260);
            }

            scrubYouTubeDom();
            if (!window.__studyTubeObserverInstalled) {
                window.__studyTubeObserverInstalled = true;
                var target = document.body || document.documentElement;
                if (target) {
                    var obs = new MutationObserver(scheduleScrub);
                    obs.observe(target, { childList: true, subtree: true });
                }
                document.addEventListener('click', function(e) {
                    var node = e.target;
                    while (node && node !== document) {
                        if (shouldBlockExternalOrShorts(node)) {
                            e.preventDefault();
                            e.stopPropagation();
                            return false;
                        }
                        node = node.parentElement;
                    }
                }, true);
                window.addEventListener('popstate', scheduleScrub);
                window.addEventListener('yt-navigate-finish', scheduleScrub);
            }
        })();
    """.trimIndent()
}
