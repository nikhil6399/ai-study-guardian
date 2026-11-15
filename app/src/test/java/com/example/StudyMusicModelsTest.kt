package com.example

import com.studyguardian.ai.music.MusicCategory
import com.studyguardian.ai.music.MusicSourceFilter
import com.studyguardian.ai.music.StudyMusicCatalog
import com.studyguardian.ai.music.StudyTrack
import com.studyguardian.ai.music.formatDurationMs
import com.studyguardian.ai.music.formatTimerSeconds
import com.studyguardian.ai.viewmodel.StudyMusicUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyMusicModelsTest {

    @Test
    fun catalog_providesOriginalTrackForEveryRequiredCategory() {
        val tracks = StudyMusicCatalog.builtInTracks("com.aistudio.studyguardian.q7m4xp")
        val categories = tracks.map { it.category }.toSet()
        assertEquals(MusicCategory.entries.toSet(), categories)
        assertTrue(tracks.all { it.uriString.startsWith("android.resource://com.aistudio.studyguardian.q7m4xp/") })
        assertTrue(tracks.all { it.durationMs > 0L && !it.isLocalFile })
    }

    @Test
    fun uiState_filtersLocalOnlyAndSelectedCategoryCorrectly() {
        val builtIn = StudyMusicCatalog.builtInTracks("com.aistudio.studyguardian.q7m4xp")
        val localRain = StudyTrack(
            id = "local_1",
            title = "My Rain Track",
            artistOrSource = "Local Audio File",
            category = MusicCategory.RAIN_SOUNDS,
            uriString = "content://media/external/audio/media/42",
            durationMs = 180_000L,
            isLocalFile = true
        )

        val emptyLocalState = StudyMusicUiState(
            selectedCategory = MusicCategory.RAIN_SOUNDS,
            sourceFilter = MusicSourceFilter.LOCAL_ONLY,
            builtInTracks = builtIn,
            localTracks = emptyList()
        )
        assertTrue(emptyLocalState.visibleTracks.isEmpty())

        val populatedLocalState = emptyLocalState.copy(localTracks = listOf(localRain))
        assertEquals(listOf(localRain), populatedLocalState.visibleTracks)
    }

    @Test
    fun formatters_formatDurationsAndTimersAccurately() {
        assertEquals("00:00", formatDurationMs(0L))
        assertEquals("00:12", formatDurationMs(12_000L))
        assertEquals("03:05", formatDurationMs(185_000L))
        assertEquals("25:00", formatTimerSeconds(25 * 60))
        assertEquals("01:05", formatTimerSeconds(65))
    }
}
