package com.studyguardian.ai.music

import com.example.R
import kotlinx.serialization.Serializable

enum class MusicCategory(
    val label: String,
    val tagline: String
) {
    FOCUS_INSTRUMENTAL("Focus Instrumental", "Warm chord pads for deep problem solving"),
    CALM_PIANO("Calm Piano", "Soft felt-piano notes for reading & revision"),
    NATURE_SOUNDS("Nature Sounds", "Breeze and forest stream ambience"),
    RAIN_SOUNDS("Rain Sounds", "Steady rainfall to mask background chatter"),
    WHITE_NOISE("White Noise", "Smooth study noise for intense concentration"),
    MEDITATION_SOUNDS("Meditation Sounds", "Harmonic breathing drone for exam calm")
}

enum class MusicSourceFilter(val label: String) {
    ALL("All Tracks"),
    LOCAL_ONLY("Local Music")
}

enum class RepeatModeOption(val label: String) {
    OFF("Repeat Off"),
    ONE("Repeat One"),
    ALL("Repeat All")
}

@Serializable
data class StudyTrack(
    val id: String,
    val title: String,
    val artistOrSource: String,
    val category: MusicCategory,
    val uriString: String,
    val durationMs: Long,
    val isLocalFile: Boolean = false
)

object StudyMusicCatalog {
    fun builtInTracks(packageName: String): List<StudyTrack> = listOf(
        StudyTrack(
            id = "builtin_focus_instrumental",
            title = "Deep Focus Pad",
            artistOrSource = "Built-in Original Study Loop",
            category = MusicCategory.FOCUS_INSTRUMENTAL,
            uriString = rawUri(packageName, R.raw.sample_focus_instrumental),
            durationMs = 12_000L,
            isLocalFile = false
        ),
        StudyTrack(
            id = "builtin_calm_piano",
            title = "Quiet Revision Keys",
            artistOrSource = "Built-in Original Study Loop",
            category = MusicCategory.CALM_PIANO,
            uriString = rawUri(packageName, R.raw.sample_calm_piano),
            durationMs = 12_000L,
            isLocalFile = false
        ),
        StudyTrack(
            id = "builtin_nature_sounds",
            title = "Forest Breeze & Stream",
            artistOrSource = "Built-in Original Study Loop",
            category = MusicCategory.NATURE_SOUNDS,
            uriString = rawUri(packageName, R.raw.sample_nature_sounds),
            durationMs = 10_000L,
            isLocalFile = false
        ),
        StudyTrack(
            id = "builtin_rain_sounds",
            title = "Gentle Study Rain",
            artistOrSource = "Built-in Original Study Loop",
            category = MusicCategory.RAIN_SOUNDS,
            uriString = rawUri(packageName, R.raw.sample_rain_sounds),
            durationMs = 10_000L,
            isLocalFile = false
        ),
        StudyTrack(
            id = "builtin_white_noise",
            title = "Soft Study White Noise",
            artistOrSource = "Built-in Original Study Loop",
            category = MusicCategory.WHITE_NOISE,
            uriString = rawUri(packageName, R.raw.sample_white_noise),
            durationMs = 10_000L,
            isLocalFile = false
        ),
        StudyTrack(
            id = "builtin_meditation_sounds",
            title = "Calm Harmonic Drone",
            artistOrSource = "Built-in Original Study Loop",
            category = MusicCategory.MEDITATION_SOUNDS,
            uriString = rawUri(packageName, R.raw.sample_meditation_sounds),
            durationMs = 12_000L,
            isLocalFile = false
        )
    )

    private fun rawUri(packageName: String, rawResId: Int): String =
        "android.resource://$packageName/$rawResId"
}

fun formatDurationMs(durationMs: Long): String {
    val safeSec = (durationMs.coerceAtLeast(0L) / 1000L).toInt()
    val mins = safeSec / 60
    val secs = safeSec % 60
    return String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
}

fun formatTimerSeconds(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
}
