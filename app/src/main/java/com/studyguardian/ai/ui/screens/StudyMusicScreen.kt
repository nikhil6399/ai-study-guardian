package com.studyguardian.ai.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.Forest
import androidx.compose.material.icons.outlined.Piano
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.studyguardian.ai.music.MusicCategory
import com.studyguardian.ai.music.MusicSourceFilter
import com.studyguardian.ai.music.RepeatModeOption
import com.studyguardian.ai.music.StudyTrack
import com.studyguardian.ai.music.formatDurationMs
import com.studyguardian.ai.music.formatTimerSeconds
import com.studyguardian.ai.ui.components.GlowingStatusPill
import com.studyguardian.ai.ui.components.GuardianCard
import com.studyguardian.ai.ui.components.SectionHeader
import com.studyguardian.ai.viewmodel.StudyMusicUiState
import com.studyguardian.ai.viewmodel.StudyMusicViewModel
import kotlin.math.roundToInt

@Composable
fun StudyMusicScreen(viewModel: StudyMusicViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val localAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importLocalAudioUris(uris)
        }
    }

    val openLocalPicker: () -> Unit = {
        localAudioPicker.launch(arrayOf("audio/*"))
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 760.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    StudyMusicHeader(state = state, onOpenLocalPicker = openLocalPicker)
                    StatusOrErrorBanner(
                        statusMessage = state.statusMessage,
                        errorMessage = state.errorMessage,
                        onDismiss = viewModel::clearBannerMessages
                    )
                    NowPlayingDeckCard(
                        state = state,
                        onPlayPause = viewModel::togglePlayPause,
                        onNext = viewModel::skipNext,
                        onPrev = viewModel::skipPrevious,
                        onSeekTo = viewModel::seekTo,
                        onCycleRepeat = viewModel::cycleRepeatMode,
                        onToggleShuffle = viewModel::toggleShuffle,
                        onVolumeChange = viewModel::setVolume,
                        onStop = { viewModel.stopMusic() }
                    )
                    SleepTimerCard(
                        selectedPreset = state.sleepTimerPresetMinutes,
                        remainingSeconds = state.sleepTimerRemainingSeconds,
                        onSelectMinutes = viewModel::setSleepTimerMinutes
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CategoryAndSourceSelector(
                        selectedCategory = state.selectedCategory,
                        sourceFilter = state.sourceFilter,
                        onSelectCategory = viewModel::selectCategory,
                        onSelectSource = viewModel::setSourceFilter,
                        onOpenLocalPicker = openLocalPicker
                    )
                    TrackLibraryList(
                        tracks = state.visibleTracks,
                        currentTrack = state.currentTrack,
                        isPlaying = state.isPlaying,
                        selectedCategory = state.selectedCategory,
                        sourceFilter = state.sourceFilter,
                        onTrackClick = viewModel::playTrack,
                        onRemoveLocalTrack = viewModel::removeLocalTrack,
                        onOpenLocalPicker = openLocalPicker,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    StudyMusicHeader(state = state, onOpenLocalPicker = openLocalPicker)
                }
                if (state.statusMessage != null || state.errorMessage != null) {
                    item {
                        StatusOrErrorBanner(
                            statusMessage = state.statusMessage,
                            errorMessage = state.errorMessage,
                            onDismiss = viewModel::clearBannerMessages
                        )
                    }
                }
                item {
                    NowPlayingDeckCard(
                        state = state,
                        onPlayPause = viewModel::togglePlayPause,
                        onNext = viewModel::skipNext,
                        onPrev = viewModel::skipPrevious,
                        onSeekTo = viewModel::seekTo,
                        onCycleRepeat = viewModel::cycleRepeatMode,
                        onToggleShuffle = viewModel::toggleShuffle,
                        onVolumeChange = viewModel::setVolume,
                        onStop = { viewModel.stopMusic() }
                    )
                }
                item {
                    SleepTimerCard(
                        selectedPreset = state.sleepTimerPresetMinutes,
                        remainingSeconds = state.sleepTimerRemainingSeconds,
                        onSelectMinutes = viewModel::setSleepTimerMinutes
                    )
                }
                item {
                    CategoryAndSourceSelector(
                        selectedCategory = state.selectedCategory,
                        sourceFilter = state.sourceFilter,
                        onSelectCategory = viewModel::selectCategory,
                        onSelectSource = viewModel::setSourceFilter,
                        onOpenLocalPicker = openLocalPicker
                    )
                }
                if (state.visibleTracks.isEmpty()) {
                    item {
                        EmptyMusicLibraryCard(
                            selectedCategory = state.selectedCategory,
                            sourceFilter = state.sourceFilter,
                            onOpenLocalPicker = openLocalPicker
                        )
                    }
                } else {
                    items(state.visibleTracks, key = { it.id }) { track ->
                        TrackRowCard(
                            track = track,
                            isCurrent = state.currentTrack?.id == track.id,
                            isPlaying = state.isPlaying && state.currentTrack?.id == track.id,
                            onPlayClick = { viewModel.playTrack(track) },
                            onRemoveClick = if (track.isLocalFile) {
                                { viewModel.removeLocalTrack(track) }
                            } else null
                        )
                    }
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun StudyMusicHeader(
    state: StudyMusicUiState,
    onOpenLocalPicker: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.study_music_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = stringResource(R.string.study_music_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        FilledTonalButton(
            onClick = onOpenLocalPicker,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("select_local_music_header_button")
        ) {
            Icon(
                imageVector = Icons.Filled.FolderOpen,
                contentDescription = stringResource(R.string.select_local_music),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Local Music",
                maxLines = 1
            )
        }
    }

    if (state.sleepTimerRemainingSeconds > 0 || state.isPlaying) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (state.isPlaying) {
                GlowingStatusPill(
                    text = "Background Audio Active",
                    color = MaterialTheme.colorScheme.primary,
                    icon = Icons.Filled.GraphicEq
                )
            }
            if (state.sleepTimerRemainingSeconds > 0) {
                GlowingStatusPill(
                    text = "Timer ${formatTimerSeconds(state.sleepTimerRemainingSeconds)}",
                    color = MaterialTheme.colorScheme.secondary,
                    icon = Icons.Filled.Timer
                )
            }
        }
    }
}

@Composable
private fun StatusOrErrorBanner(
    statusMessage: String?,
    errorMessage: String?,
    onDismiss: () -> Unit
) {
    val message = errorMessage ?: statusMessage ?: return
    val isError = errorMessage != null
    val containerColor = if (isError) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val contentColor = if (isError) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("music_status_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Dismiss message",
                    tint = contentColor
                )
            }
        }
    }
}

@Composable
private fun NowPlayingDeckCard(
    state: StudyMusicUiState,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onStop: () -> Unit
) {
    val activeTrack = state.currentTrack
    val displayTitle = activeTrack?.title ?: "Ready for Focus Audio"
    val displaySource = activeTrack?.let { "${it.category.label} • ${it.artistOrSource}" }
        ?: state.selectedCategory.tagline

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(0f) }

    val totalMs = state.durationMs.coerceAtLeast(0L)
    val effectivePosMs = if (isScrubbing) {
        (scrubValue * totalMs).toLong()
    } else {
        state.currentPositionMs.coerceIn(0L, totalMs.coerceAtLeast(1L))
    }
    val sliderProgress = if (isScrubbing) {
        scrubValue
    } else if (totalMs > 0L) {
        (state.currentPositionMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val pulseTransition = rememberInfiniteTransition(label = "music_pulse")
    val pulseFactor by pulseTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    GuardianCard(glowAccent = if (state.isPlaying) MaterialTheme.colorScheme.primary else null) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = if (state.isPlaying) pulseFactor else 0.7f),
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.85f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIcon(activeTrack?.category ?: state.selectedCategory),
                    contentDescription = displayTitle,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(32.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (state.isPlaying) "NOW PLAYING" else if (activeTrack != null) "PAUSED" else "STUDY PLAYER",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("music_current_track_name")
                )
                Text(
                    text = displaySource,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Interactive Seek / Progress Bar + Duration labels
        Slider(
            value = sliderProgress,
            onValueChange = { fraction ->
                isScrubbing = true
                scrubValue = fraction
            },
            onValueChangeFinished = {
                if (totalMs > 0L) {
                    onSeekTo((scrubValue * totalMs).toLong())
                }
                isScrubbing = false
            },
            enabled = activeTrack != null && totalMs > 0L,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("music_progress_slider")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDurationMs(effectivePosMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("music_elapsed_time")
            )
            Text(
                text = formatDurationMs(totalMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("music_total_duration")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Primary Playback Controls: Shuffle, Prev, Play/Pause, Next, Repeat
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onToggleShuffle,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("music_shuffle_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Shuffle,
                    contentDescription = if (state.shuffleEnabled) "Shuffle On" else "Shuffle Off",
                    tint = if (state.shuffleEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            FilledTonalIconButton(
                onClick = onPrev,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("music_prev_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.SkipPrevious,
                    contentDescription = "Previous track"
                )
            }

            FilledIconButton(
                onClick = onPlayPause,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .size(60.dp)
                    .testTag("music_play_pause_button")
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    modifier = Modifier.size(32.dp)
                )
            }

            FilledTonalIconButton(
                onClick = onNext,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("music_next_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.SkipNext,
                    contentDescription = "Next track"
                )
            }

            IconButton(
                onClick = onCycleRepeat,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("music_repeat_button")
            ) {
                val repeatIcon = if (state.repeatMode == RepeatModeOption.ONE) {
                    Icons.Filled.RepeatOne
                } else {
                    Icons.Filled.Repeat
                }
                val repeatTint = if (state.repeatMode != RepeatModeOption.OFF) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Icon(
                    imageVector = repeatIcon,
                    contentDescription = state.repeatMode.label,
                    tint = repeatTint
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Volume Control Row + Stop Music Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val volumeIcon = when {
                state.volume <= 0.01f -> Icons.AutoMirrored.Filled.VolumeOff
                state.volume < 0.5f -> Icons.AutoMirrored.Filled.VolumeDown
                else -> Icons.AutoMirrored.Filled.VolumeUp
            }
            IconButton(
                onClick = { onVolumeChange(if (state.volume > 0.01f) 0f else 0.85f) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("music_mute_toggle_button")
            ) {
                Icon(
                    imageVector = volumeIcon,
                    contentDescription = if (state.volume <= 0.01f) "Unmute volume" else "Mute volume",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Slider(
                value = state.volume,
                onValueChange = onVolumeChange,
                modifier = Modifier
                    .weight(1f)
                    .testTag("music_volume_slider")
            )

            Text(
                text = "${(state.volume * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.widthIn(min = 38.dp),
                textAlign = TextAlign.End
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = state.repeatMode.label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )

            OutlinedButton(
                onClick = onStop,
                enabled = activeTrack != null || state.isPlaying,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                border = BorderStroke(
                    1.dp,
                    if (activeTrack != null || state.isPlaying) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("music_stop_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Stop,
                    contentDescription = stringResource(R.string.stop_music),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.stop_music))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SleepTimerCard(
    selectedPreset: Int,
    remainingSeconds: Int,
    onSelectMinutes: (Int) -> Unit
) {
    val presets = listOf(0 to "Off", 15 to "15m", 25 to "25m", 45 to "45m", 60 to "60m")

    GuardianCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Timer,
                    contentDescription = "Music timer",
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Music Timer",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = if (remainingSeconds > 0) {
                    "Stops in ${formatTimerSeconds(remainingSeconds)}"
                } else {
                    "Auto-stop off"
                },
                style = MaterialTheme.typography.labelLarge,
                color = if (remainingSeconds > 0) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.testTag("music_timer_countdown")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { (minutes, label) ->
                val isSelected = (minutes == 0 && remainingSeconds <= 0) ||
                    (minutes > 0 && selectedPreset == minutes && remainingSeconds > 0)
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectMinutes(minutes) },
                    label = { Text(label) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("music_timer_chip_${minutes}")
                )
            }
        }
    }
}

@Composable
private fun CategoryAndSourceSelector(
    selectedCategory: MusicCategory,
    sourceFilter: MusicSourceFilter,
    onSelectCategory: (MusicCategory) -> Unit,
    onSelectSource: (MusicSourceFilter) -> Unit,
    onOpenLocalPicker: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(
            title = "Soundscape Categories",
            actionLabel = stringResource(R.string.select_local_music),
            onActionClick = onOpenLocalPicker
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(MusicCategory.entries) { category ->
                val selected = category == selectedCategory
                FilterChip(
                    selected = selected,
                    onClick = { onSelectCategory(category) },
                    leadingIcon = {
                        Icon(
                            imageVector = categoryIcon(category),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    label = { Text(category.label, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("music_category_${category.name.lowercase()}")
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MusicSourceFilter.entries.forEach { filter ->
                FilterChip(
                    selected = sourceFilter == filter,
                    onClick = { onSelectSource(filter) },
                    label = { Text(filter.label) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("music_source_filter_${filter.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
private fun TrackLibraryList(
    tracks: List<StudyTrack>,
    currentTrack: StudyTrack?,
    isPlaying: Boolean,
    selectedCategory: MusicCategory,
    sourceFilter: MusicSourceFilter,
    onTrackClick: (StudyTrack) -> Unit,
    onRemoveLocalTrack: (StudyTrack) -> Unit,
    onOpenLocalPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (tracks.isEmpty()) {
        Box(modifier = modifier.fillMaxWidth()) {
            EmptyMusicLibraryCard(
                selectedCategory = selectedCategory,
                sourceFilter = sourceFilter,
                onOpenLocalPicker = onOpenLocalPicker
            )
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(tracks, key = { it.id }) { track ->
                TrackRowCard(
                    track = track,
                    isCurrent = currentTrack?.id == track.id,
                    isPlaying = isPlaying && currentTrack?.id == track.id,
                    onPlayClick = { onTrackClick(track) },
                    onRemoveClick = if (track.isLocalFile) {
                        { onRemoveLocalTrack(track) }
                    } else null
                )
            }
        }
    }
}

@Composable
private fun TrackRowCard(
    track: StudyTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onPlayClick: () -> Unit,
    onRemoveClick: (() -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isCurrent) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        border = BorderStroke(
            width = if (isCurrent) 1.5.dp else 1.dp,
            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPlayClick)
            .testTag("music_track_item_${track.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (isCurrent) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.secondaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        isPlaying -> Icons.Filled.GraphicEq
                        track.isLocalFile -> Icons.Filled.AudioFile
                        else -> categoryIcon(track.category)
                    },
                    contentDescription = track.title,
                    tint = if (isCurrent) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artistOrSource} • ${formatDurationMs(track.durationMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (onRemoveClick != null) {
                IconButton(
                    onClick = onRemoveClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("music_remove_local_${track.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Remove ${track.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyMusicLibraryCard(
    selectedCategory: MusicCategory,
    sourceFilter: MusicSourceFilter,
    onOpenLocalPicker: () -> Unit
) {
    GuardianCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.LibraryMusic,
                    contentDescription = "No audio files in ${selectedCategory.label}",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(32.dp)
                )
            }

            Text(
                text = if (sourceFilter == MusicSourceFilter.LOCAL_ONLY) {
                    "No Local Music in ${selectedCategory.label}"
                } else {
                    "No Audio Files Available"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Select MP3, M4A, WAV, or OGG study tracks from your device to build your personal ${selectedCategory.label} playlist.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Button(
                onClick = onOpenLocalPicker,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("select_local_music_empty_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.select_local_music))
            }
        }
    }
}

private fun categoryIcon(category: MusicCategory): ImageVector = when (category) {
    MusicCategory.FOCUS_INSTRUMENTAL -> Icons.Filled.MusicNote
    MusicCategory.CALM_PIANO -> Icons.Outlined.Piano
    MusicCategory.NATURE_SOUNDS -> Icons.Outlined.Forest
    MusicCategory.RAIN_SOUNDS -> Icons.Filled.WaterDrop
    MusicCategory.WHITE_NOISE -> Icons.Filled.Spa
    MusicCategory.MEDITATION_SOUNDS -> Icons.Filled.SelfImprovement
}
