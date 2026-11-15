package com.studyguardian.ai.viewmodel

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.studyguardian.ai.music.MusicCategory
import com.studyguardian.ai.music.MusicSourceFilter
import com.studyguardian.ai.music.RepeatModeOption
import com.studyguardian.ai.music.StudyMusicCatalog
import com.studyguardian.ai.music.StudyMusicPlaybackService
import com.studyguardian.ai.music.StudyMusicPreferences
import com.studyguardian.ai.music.StudyTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class StudyMusicUiState(
    val selectedCategory: MusicCategory = MusicCategory.FOCUS_INSTRUMENTAL,
    val sourceFilter: MusicSourceFilter = MusicSourceFilter.ALL,
    val builtInTracks: List<StudyTrack> = emptyList(),
    val localTracks: List<StudyTrack> = emptyList(),
    val currentTrack: StudyTrack? = null,
    val isPlaying: Boolean = false,
    val isControllerReady: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 0.85f,
    val repeatMode: RepeatModeOption = RepeatModeOption.ONE,
    val shuffleEnabled: Boolean = false,
    val sleepTimerPresetMinutes: Int = 0,
    val sleepTimerRemainingSeconds: Int = 0,
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val visibleTracks: List<StudyTrack>
        get() {
            val pool = when (sourceFilter) {
                MusicSourceFilter.ALL -> builtInTracks + localTracks
                MusicSourceFilter.LOCAL_ONLY -> localTracks
            }
            return pool.filter { it.category == selectedCategory }
        }

    val allSourceTracks: List<StudyTrack>
        get() = when (sourceFilter) {
            MusicSourceFilter.ALL -> builtInTracks + localTracks
            MusicSourceFilter.LOCAL_ONLY -> localTracks
        }
}

class StudyMusicViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = StudyMusicPreferences(application.applicationContext)
    private val builtIn = StudyMusicCatalog.builtInTracks(application.packageName)

    private val _uiState = MutableStateFlow(
        StudyMusicUiState(builtInTracks = builtIn)
    )
    val uiState: StateFlow<StudyMusicUiState> = _uiState.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                startPositionTicker()
            } else {
                stopPositionTicker()
                syncProgressFromController()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncProgressFromController()
            if (playbackState == Player.STATE_ENDED) {
                _uiState.update { it.copy(isPlaying = false, currentPositionMs = 0L) }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val matchedTrack = findTrackByIdOrUri(mediaItem?.mediaId, mediaItem?.localConfiguration?.uri?.toString())
            _uiState.update { state ->
                val resolvedDuration = resolveDuration(mediaController?.duration, matchedTrack?.durationMs)
                state.copy(
                    currentTrack = matchedTrack ?: state.currentTrack,
                    currentPositionMs = 0L,
                    durationMs = resolvedDuration,
                    errorMessage = null
                )
            }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            val mapped = when (repeatMode) {
                Player.REPEAT_MODE_ONE -> RepeatModeOption.ONE
                Player.REPEAT_MODE_ALL -> RepeatModeOption.ALL
                else -> RepeatModeOption.OFF
            }
            _uiState.update { it.copy(repeatMode = mapped) }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _uiState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onPlayerError(error: PlaybackException) {
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    errorMessage = "Could not play this audio file. If it was moved or deleted, please select it again."
                )
            }
        }
    }

    init {
        observePreferences()
        connectMediaController()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            prefs.prefsFlow.collectLatest { saved ->
                _uiState.update { state ->
                    state.copy(
                        localTracks = saved.localTracks,
                        volume = saved.volume,
                        repeatMode = saved.repeatMode,
                        shuffleEnabled = saved.shuffleEnabled
                    )
                }
                mediaController?.let { controller ->
                    controller.volume = saved.volume
                    controller.repeatMode = saved.repeatMode.toMedia3RepeatMode()
                    controller.shuffleModeEnabled = saved.shuffleEnabled
                }
            }
        }
    }

    private fun connectMediaController() {
        val app = getApplication<Application>()
        val token = SessionToken(app, ComponentName(app, StudyMusicPlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }
                    .onSuccess { controller ->
                        mediaController = controller
                        controller.addListener(playerListener)
                        val stateSnapshot = _uiState.value
                        controller.volume = stateSnapshot.volume
                        controller.repeatMode = stateSnapshot.repeatMode.toMedia3RepeatMode()
                        controller.shuffleModeEnabled = stateSnapshot.shuffleEnabled

                        val activeItem = controller.currentMediaItem
                        val matchedTrack = findTrackByIdOrUri(
                            activeItem?.mediaId,
                            activeItem?.localConfiguration?.uri?.toString()
                        )
                        _uiState.update {
                            it.copy(
                                isControllerReady = true,
                                currentTrack = matchedTrack ?: it.currentTrack,
                                isPlaying = controller.isPlaying,
                                currentPositionMs = controller.currentPosition.coerceAtLeast(0L),
                                durationMs = resolveDuration(controller.duration, matchedTrack?.durationMs)
                            )
                        }
                        if (controller.isPlaying) {
                            startPositionTicker()
                        }
                    }
                    .onFailure {
                        _uiState.update {
                            it.copy(
                                isControllerReady = false,
                                errorMessage = "Unable to connect to audio playback service."
                            )
                        }
                    }
            },
            ContextCompat.getMainExecutor(app)
        )
    }

    fun selectCategory(category: MusicCategory) {
        _uiState.update { it.copy(selectedCategory = category, errorMessage = null) }
    }

    fun setSourceFilter(filter: MusicSourceFilter) {
        _uiState.update { it.copy(sourceFilter = filter, errorMessage = null) }
    }

    fun playTrack(track: StudyTrack) {
        val controller = mediaController ?: run {
            _uiState.update { it.copy(errorMessage = "Audio player is still initializing. Please try again.") }
            return
        }
        val state = _uiState.value
        val categoryFirstQueue = buildOrderedQueue(track, state)
        val mediaItems = categoryFirstQueue.map { it.toMediaItem() }
        val startIndex = categoryFirstQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)

        controller.setMediaItems(mediaItems, startIndex, 0L)
        controller.repeatMode = state.repeatMode.toMedia3RepeatMode()
        controller.shuffleModeEnabled = state.shuffleEnabled
        controller.volume = state.volume
        controller.prepare()
        controller.play()

        _uiState.update {
            it.copy(
                currentTrack = track,
                durationMs = track.durationMs.coerceAtLeast(0L),
                currentPositionMs = 0L,
                isPlaying = true,
                statusMessage = null,
                errorMessage = null
            )
        }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        val state = _uiState.value
        if (controller.isPlaying) {
            controller.pause()
        } else if (controller.mediaItemCount > 0) {
            if (controller.playbackState == Player.STATE_ENDED) {
                controller.seekTo(0L)
            }
            controller.play()
        } else {
            val firstAvailable = state.visibleTracks.firstOrNull() ?: state.allSourceTracks.firstOrNull()
            if (firstAvailable != null) {
                playTrack(firstAvailable)
            } else {
                _uiState.update {
                    it.copy(statusMessage = "No audio tracks available. Use Select Local Music to add files.")
                }
            }
        }
    }

    fun skipNext() {
        val controller = mediaController ?: return
        val state = _uiState.value
        val queue = state.allSourceTracks
        if (queue.isEmpty()) return

        if (controller.mediaItemCount > 1 && controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
            controller.play()
            return
        }

        val currentIdx = queue.indexOfFirst { it.id == state.currentTrack?.id }
        val nextTrack = if (currentIdx >= 0) {
            queue[(currentIdx + 1) % queue.size]
        } else {
            queue.first()
        }
        playTrack(nextTrack)
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        val state = _uiState.value
        val queue = state.allSourceTracks
        if (queue.isEmpty()) return

        if (controller.currentPosition > 3_000L) {
            controller.seekTo(0L)
            return
        }

        if (controller.mediaItemCount > 1 && controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
            controller.play()
            return
        }

        val currentIdx = queue.indexOfFirst { it.id == state.currentTrack?.id }
        val prevTrack = if (currentIdx >= 0) {
            queue[(currentIdx - 1 + queue.size) % queue.size]
        } else {
            queue.last()
        }
        playTrack(prevTrack)
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        val clamped = positionMs.coerceIn(0L, _uiState.value.durationMs.coerceAtLeast(0L))
        controller.seekTo(clamped)
        _uiState.update { it.copy(currentPositionMs = clamped) }
    }

    fun cycleRepeatMode() {
        val next = when (_uiState.value.repeatMode) {
            RepeatModeOption.OFF -> RepeatModeOption.ONE
            RepeatModeOption.ONE -> RepeatModeOption.ALL
            RepeatModeOption.ALL -> RepeatModeOption.OFF
        }
        mediaController?.repeatMode = next.toMedia3RepeatMode()
        _uiState.update { it.copy(repeatMode = next) }
        viewModelScope.launch {
            prefs.setRepeatMode(next)
        }
    }

    fun toggleShuffle() {
        val next = !_uiState.value.shuffleEnabled
        mediaController?.shuffleModeEnabled = next
        _uiState.update { it.copy(shuffleEnabled = next) }
        viewModelScope.launch {
            prefs.setShuffleEnabled(next)
        }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        mediaController?.volume = clamped
        _uiState.update { it.copy(volume = clamped) }
        viewModelScope.launch {
            prefs.setVolume(clamped)
        }
    }

    fun stopMusic(message: String? = "Playback stopped.") {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        mediaController?.apply {
            pause()
            stop()
            clearMediaItems()
        }
        stopPositionTicker()
        _uiState.update {
            it.copy(
                isPlaying = false,
                currentTrack = null,
                currentPositionMs = 0L,
                durationMs = 0L,
                sleepTimerPresetMinutes = 0,
                sleepTimerRemainingSeconds = 0,
                statusMessage = message
            )
        }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null

        if (minutes <= 0) {
            _uiState.update {
                it.copy(
                    sleepTimerPresetMinutes = 0,
                    sleepTimerRemainingSeconds = 0,
                    statusMessage = "Music sleep timer turned off."
                )
            }
            return
        }

        val totalSec = minutes * 60
        _uiState.update {
            it.copy(
                sleepTimerPresetMinutes = minutes,
                sleepTimerRemainingSeconds = totalSec,
                statusMessage = "Music timer set for $minutes min."
            )
        }

        sleepTimerJob = viewModelScope.launch {
            var remaining = totalSec
            while (remaining > 0) {
                delay(1_000L)
                remaining -= 1
                _uiState.update { it.copy(sleepTimerRemainingSeconds = remaining) }
            }
            stopMusic(message = "Study music timer finished. Playback stopped.")
        }
    }

    fun importLocalAudioUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val app = getApplication<Application>()
        val targetCategory = _uiState.value.selectedCategory

        viewModelScope.launch {
            val imported = withContext(Dispatchers.IO) {
                val resolver = app.contentResolver
                val results = mutableListOf<StudyTrack>()
                for (uri in uris) {
                    runCatching {
                        resolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                    val track = extractTrackMetadata(app, uri, targetCategory)
                    if (track != null) {
                        results.add(track)
                    }
                }
                results
            }

            if (imported.isEmpty()) {
                _uiState.update {
                    it.copy(errorMessage = "Could not read selected audio file(s). Please choose valid MP3, WAV, M4A, or OGG files.")
                }
            } else {
                prefs.addLocalTracks(imported)
                _uiState.update {
                    it.copy(
                        statusMessage = "Added ${imported.size} local track(s) to ${targetCategory.label}.",
                        errorMessage = null
                    )
                }
            }
        }
    }

    fun removeLocalTrack(track: StudyTrack) {
        if (!track.isLocalFile) return
        viewModelScope.launch {
            if (_uiState.value.currentTrack?.id == track.id) {
                stopMusic(message = null)
            }
            prefs.removeLocalTrack(track.id)
            _uiState.update {
                it.copy(statusMessage = "Removed \"${track.title}\" from local music.")
            }
        }
    }

    fun clearBannerMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    private fun startPositionTicker() {
        if (positionTickerJob?.isActive == true) return
        positionTickerJob = viewModelScope.launch {
            while (true) {
                syncProgressFromController()
                delay(350L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    private fun syncProgressFromController() {
        val controller = mediaController ?: return
        val currentState = _uiState.value
        val dur = resolveDuration(controller.duration, currentState.currentTrack?.durationMs)
        val pos = controller.currentPosition.coerceIn(0L, dur.coerceAtLeast(0L))
        _uiState.update {
            it.copy(
                currentPositionMs = pos,
                durationMs = dur,
                isPlaying = controller.isPlaying
            )
        }
    }

    private fun resolveDuration(controllerDuration: Long?, fallbackMs: Long?): Long {
        if (controllerDuration != null && controllerDuration != C.TIME_UNSET && controllerDuration > 0L) {
            return controllerDuration
        }
        return (fallbackMs ?: 0L).coerceAtLeast(0L)
    }

    private fun findTrackByIdOrUri(mediaId: String?, uriString: String?): StudyTrack? {
        val all = builtIn + _uiState.value.localTracks
        if (!mediaId.isNullOrBlank()) {
            all.firstOrNull { it.id == mediaId }?.let { return it }
        }
        if (!uriString.isNullOrBlank()) {
            all.firstOrNull { it.uriString == uriString }?.let { return it }
        }
        return null
    }

    private fun buildOrderedQueue(selected: StudyTrack, state: StudyMusicUiState): List<StudyTrack> {
        val allPool = state.allSourceTracks
        val inSameCategory = allPool.filter { it.category == selected.category }
        val remaining = allPool.filter { it.category != selected.category }
        val combined = inSameCategory + remaining
        return if (combined.any { it.id == selected.id }) combined else listOf(selected) + combined
    }

    private fun StudyTrack.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artistOrSource)
            .setAlbumTitle(category.label)
            .build()
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(uriString)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun RepeatModeOption.toMedia3RepeatMode(): Int = when (this) {
        RepeatModeOption.OFF -> Player.REPEAT_MODE_OFF
        RepeatModeOption.ONE -> Player.REPEAT_MODE_ONE
        RepeatModeOption.ALL -> Player.REPEAT_MODE_ALL
    }

    private fun extractTrackMetadata(
        app: Application,
        uri: Uri,
        category: MusicCategory
    ): StudyTrack? {
        var displayName: String? = null
        runCatching {
            app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val col = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (col >= 0) displayName = cursor.getString(col)
                    }
                }
        }

        var metaTitle: String? = null
        var metaArtist: String? = null
        var durationMs = 0L
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(app, uri)
            metaTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            metaArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            // Fall back to OpenableColumns display name if retriever cannot inspect headers
            if (displayName.isNullOrBlank()) return null
        } finally {
            runCatching { retriever.release() }
        }

        val fallbackName = displayName
            ?.substringBeforeLast('.')
            ?.takeIf { it.isNotBlank() }
            ?: "Local Audio Track"
        val resolvedTitle = metaTitle?.takeIf { it.isNotBlank() } ?: fallbackName
        val resolvedArtist = metaArtist?.takeIf { it.isNotBlank() } ?: "Local Audio File"

        return StudyTrack(
            id = "local_${UUID.randomUUID()}",
            title = resolvedTitle,
            artistOrSource = resolvedArtist,
            category = category,
            uriString = uri.toString(),
            durationMs = durationMs.coerceAtLeast(0L),
            isLocalFile = true
        )
    }

    override fun onCleared() {
        stopPositionTicker()
        sleepTimerJob?.cancel()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        mediaController = null
        super.onCleared()
    }
}
