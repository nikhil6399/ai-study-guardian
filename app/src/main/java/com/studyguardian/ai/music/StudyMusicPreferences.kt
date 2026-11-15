package com.studyguardian.ai.music

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.studyMusicDataStore by preferencesDataStore(name = "study_music_prefs")

data class StudyMusicPrefsState(
    val localTracks: List<StudyTrack> = emptyList(),
    val volume: Float = 0.85f,
    val repeatMode: RepeatModeOption = RepeatModeOption.ONE,
    val shuffleEnabled: Boolean = false
)

class StudyMusicPreferences(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val LOCAL_TRACKS_JSON = stringPreferencesKey("local_tracks_json")
        val VOLUME = floatPreferencesKey("music_volume")
        val REPEAT_MODE = stringPreferencesKey("music_repeat_mode")
        val SHUFFLE = booleanPreferencesKey("music_shuffle")
    }

    val prefsFlow: Flow<StudyMusicPrefsState> = context.studyMusicDataStore.data.map { prefs ->
        val rawTracks = prefs[Keys.LOCAL_TRACKS_JSON].orEmpty()
        val parsedTracks = if (rawTracks.isBlank()) {
            emptyList()
        } else {
            runCatching { json.decodeFromString<List<StudyTrack>>(rawTracks) }
                .getOrDefault(emptyList())
        }
        val repeatMode = prefs[Keys.REPEAT_MODE]?.let { raw ->
            runCatching { RepeatModeOption.valueOf(raw) }.getOrNull()
        } ?: RepeatModeOption.ONE

        StudyMusicPrefsState(
            localTracks = parsedTracks,
            volume = (prefs[Keys.VOLUME] ?: 0.85f).coerceIn(0f, 1f),
            repeatMode = repeatMode,
            shuffleEnabled = prefs[Keys.SHUFFLE] ?: false
        )
    }

    suspend fun addLocalTracks(newTracks: List<StudyTrack>) {
        if (newTracks.isEmpty()) return
        context.studyMusicDataStore.edit { prefs ->
            val current = decodeTracks(prefs[Keys.LOCAL_TRACKS_JSON])
            val existingUris = current.mapTo(mutableSetOf()) { it.uriString }
            val merged = current + newTracks.filter { it.uriString !in existingUris }
            prefs[Keys.LOCAL_TRACKS_JSON] = json.encodeToString(merged)
        }
    }

    suspend fun removeLocalTrack(trackId: String) {
        context.studyMusicDataStore.edit { prefs ->
            val updated = decodeTracks(prefs[Keys.LOCAL_TRACKS_JSON])
                .filterNot { it.id == trackId }
            prefs[Keys.LOCAL_TRACKS_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun setVolume(volume: Float) {
        context.studyMusicDataStore.edit { prefs ->
            prefs[Keys.VOLUME] = volume.coerceIn(0f, 1f)
        }
    }

    suspend fun setRepeatMode(mode: RepeatModeOption) {
        context.studyMusicDataStore.edit { prefs ->
            prefs[Keys.REPEAT_MODE] = mode.name
        }
    }

    suspend fun setShuffleEnabled(enabled: Boolean) {
        context.studyMusicDataStore.edit { prefs ->
            prefs[Keys.SHUFFLE] = enabled
        }
    }

    private fun decodeTracks(raw: String?): List<StudyTrack> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<StudyTrack>>(raw) }
            .getOrDefault(emptyList())
    }
}
