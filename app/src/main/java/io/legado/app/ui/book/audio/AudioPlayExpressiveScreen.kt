package io.legado.app.ui.book.audio

import android.widget.ImageView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.legado.app.R
import io.legado.app.model.AudioPlay
import io.legado.app.model.BookCover
import io.legado.app.ui.compose.components.ExpressiveMaxOverlayWidth
import io.legado.app.ui.compose.components.InvertedSearchInputBar
import io.legado.app.ui.compose.components.SteplessOverlaySheet
import io.legado.app.ui.compose.components.TopNonlinearScrim
import io.legado.app.ui.compose.components.resolveHandednessOrder
import io.legado.app.ui.compose.theme.LocalSameHueColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Callbacks bridging [AudioPlayExpressiveScreen] to [AudioPlayActivity] without modifying
 * [io.legado.app.service.AudioPlayService].
 */
data class AudioPlayExpressiveActions(
    val onBack: () -> Unit,
    val onTogglePlayPause: () -> Unit,
    val onStopPlay: () -> Unit,
    val onSkipPrevious: () -> Unit,
    val onSkipNext: () -> Unit,
    val onSeekTo: (Int) -> Unit,
    val onCyclePlayMode: () -> Unit,
    val onToggleOverlay: (AudioPlayerOverlaySlot) -> Unit,
    val onDismissOverlay: () -> Unit,
    val onChapterSearchChange: (String) -> Unit,
    val onSelectChapter: (Int) -> Unit,
    val onOpenFullToc: () -> Unit,
    val onSetTimerMinutes: (Int) -> Unit,
    val onSetChapterStop: (Int) -> Unit,
    val onSetSpeed: (Float) -> Unit,
    val onChangeSource: () -> Unit,
    val onSkipCredits: () -> Unit,
    val onCacheRange: () -> Unit,
    val onClearCurrentCache: () -> Unit,
    val onSelectCacheFolder: () -> Unit,
    val onCopyAudioUrl: () -> Unit,
    val onEditSource: () -> Unit,
    val onLogin: () -> Unit,
    val onToggleWakeLock: (Boolean) -> Unit,
    val onCustomButton: () -> Unit,
    val onShowAppLog: () -> Unit,
)

/**
 * Expressive Thumb-First Audiobook Player (`Tier 5.2`).
 *
 * Designed to float cleanly over the blurred cover artwork (`iv_bg`) using nonlinear
 * gradients, a large circular play hub with same-hue loading ring, and non-modal
 * bottom sheets for chapters, timer, playback speed, and source utilities.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AudioPlayExpressiveScreen(
    state: AudioPlayExpressiveState,
    actions: AudioPlayExpressiveActions,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val sameHue = LocalSameHueColors.current
    val navPlusIme = WindowInsets.navigationBars.union(WindowInsets.ime)

    var draggingPosition by remember(state.positionMs, state.durationMs) {
        mutableFloatStateOf(state.positionMs.toFloat())
    }
    var isDraggingSlider by remember { mutableStateOf(false) }

    val scrimGradient = remember {
        Brush.verticalGradient(
            0.0f to Color(0xBB0B0C10),
            0.35f to Color(0x660B0C10),
            0.70f to Color(0xCC0B0C10),
            1.0f to Color(0xF2090A0D),
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scrimGradient),
    ) {
        TopNonlinearScrim(
            color = Color(0xFF0B0C10),
            modifier = Modifier.align(Alignment.TopCenter),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Minimal floating top bar (no heavy solid AppBar)
            Row(
                modifier = Modifier
                    .widthIn(max = ExpressiveMaxOverlayWidth)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier.size(42.dp),
                ) {
                    IconButton(onClick = actions.onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = Color.White,
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = state.bookTitle.ifBlank { stringResource(R.string.audio_play) },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (state.sourceName.isNotBlank()) {
                        Text(
                            text = state.sourceName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier.size(42.dp),
                ) {
                    IconButton(onClick = { actions.onToggleOverlay(AudioPlayerOverlaySlot.MORE) }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.more_menu),
                            tint = Color.White,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.6f))

            // Hero artwork card with 0.78 rounded proportion
            Surface(
                modifier = Modifier
                    .widthIn(max = 240.dp)
                    .fillMaxWidth(0.62f)
                    .aspectRatio(0.82f),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = 14.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = state.bookTitle.take(1).ifBlank { "♪" },
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            ImageView(ctx).apply {
                                scaleType = ImageView.ScaleType.CENTER_CROP
                            }
                        },
                        update = { imageView ->
                            BookCover.load(
                                imageView.context,
                                state.coverUrl,
                                sourceOrigin = state.coverSourceOrigin,
                            ).into(imageView)
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Active status pills (Timer / Speed)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.chapterToStop > 0 || state.timerMinutes > 0) {
                    val timerText = if (state.chapterToStop > 0) {
                        stringResource(R.string.audio_stop_chapters, state.chapterToStop)
                    } else {
                        stringResource(R.string.timer_m, state.timerMinutes)
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { actions.onToggleOverlay(AudioPlayerOverlaySlot.TIMER) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = timerText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
                if (state.canAdjustSpeed && state.playSpeed != 1.0f) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.88f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { actions.onToggleOverlay(AudioPlayerOverlaySlot.SPEED) },
                    ) {
                        Text(
                            text = AudioPlayExpressiveReducer.formatSpeedLabel(state.playSpeed),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Episode title + progress subtitle
            Column(
                modifier = Modifier
                    .widthIn(max = ExpressiveMaxOverlayWidth)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = state.chapterTitle.ifBlank { state.bookTitle },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.basicMarquee(),
                )
                if (state.chapterCount > 0) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(
                            R.string.audio_chapter_progress,
                            state.chapterIndex + 1,
                            state.chapterCount,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Bottom thumb-zone playback hub
            Column(
                modifier = Modifier
                    .widthIn(max = ExpressiveMaxOverlayWidth)
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Seek slider + time labels
                val maxDuration = state.durationMs.coerceAtLeast(1).toFloat()
                val displayPos = if (isDraggingSlider) draggingPosition else state.positionMs.toFloat()
                Column(modifier = Modifier.fillMaxWidth()) {
                    Slider(
                        value = displayPos.coerceIn(0f, maxDuration),
                        onValueChange = {
                            isDraggingSlider = true
                            draggingPosition = it
                        },
                        onValueChangeFinished = {
                            isDraggingSlider = false
                            actions.onSeekTo(draggingPosition.roundToInt())
                        },
                        valueRange = 0f..maxDuration,
                        enabled = state.durationMs > 0,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.24f),
                        ),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = AudioPlayExpressiveReducer.formatDurationMs(displayPos.roundToInt()),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f),
                        )
                        Text(
                            text = AudioPlayExpressiveReducer.formatDurationMs(state.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f),
                        )
                    }
                }

                // Primary transport controls (Play Mode, Prev, Big Circular Play/Pause Hub, Next, Chapters)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val modeIcon = when (state.playMode) {
                        AudioPlay.PlayMode.LIST_END_STOP -> Icons.Rounded.StopCircle
                        AudioPlay.PlayMode.SINGLE_LOOP -> Icons.Rounded.RepeatOne
                        AudioPlay.PlayMode.RANDOM -> Icons.Rounded.Shuffle
                        AudioPlay.PlayMode.LIST_LOOP -> Icons.Rounded.Repeat
                    }
                    IconButton(onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.onCyclePlayMode()
                    }) {
                        Icon(
                            imageVector = modeIcon,
                            contentDescription = stringResource(R.string.play_mode),
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(24.dp),
                        )
                    }

                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            actions.onSkipPrevious()
                        },
                        enabled = state.canSkipPrevious,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = stringResource(R.string.skip_previous),
                            tint = if (state.canSkipPrevious) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(34.dp),
                        )
                    }

                    // Hero circular Play/Pause button with non-blocking outer progress ring
                    Box(
                        modifier = Modifier.size(74.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            modifier = Modifier
                                .size(66.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    actions.onTogglePlayPause()
                                },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shadowElevation = 8.dp,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.audio_play),
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                        }
                        if (state.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.fillMaxSize(),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = sameHue.progressRingTrack,
                                strokeWidth = 3.dp,
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            actions.onSkipNext()
                        },
                        enabled = state.canSkipNext,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = stringResource(R.string.skip_next),
                            tint = if (state.canSkipNext) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(34.dp),
                        )
                    }

                    IconButton(onClick = { actions.onToggleOverlay(AudioPlayerOverlaySlot.CHAPTERS) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                            contentDescription = stringResource(R.string.chapter_list),
                            tint = if (state.activeOverlay == AudioPlayerOverlaySlot.CHAPTERS) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.White.copy(alpha = 0.9f)
                            },
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }

                // Floating bottom utility capsule (Timer, Speed, Chapters - mirrored for left-handed)
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val pills = resolveHandednessOrder(
                        isLeftHanded = state.isLeftHanded,
                        items = buildList {
                            add(
                                Triple(
                                    Icons.Rounded.Timer,
                                    stringResource(R.string.set_timer),
                                    AudioPlayerOverlaySlot.TIMER,
                                ),
                            )
                            if (state.canAdjustSpeed) {
                                add(
                                    Triple(
                                        Icons.Rounded.Speed,
                                        AudioPlayExpressiveReducer.formatSpeedLabel(state.playSpeed),
                                        AudioPlayerOverlaySlot.SPEED,
                                    ),
                                )
                            }
                            add(
                                Triple(
                                    Icons.AutoMirrored.Rounded.FormatListBulleted,
                                    stringResource(R.string.chapter_list),
                                    AudioPlayerOverlaySlot.CHAPTERS,
                                ),
                            )
                        },
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        pills.forEach { (icon, label, slot) ->
                            val selected = state.activeOverlay == slot
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else Color.Transparent,
                                    )
                                    .clickable { actions.onToggleOverlay(slot) }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Anti-misclick transparent dismissal layer when any non-modal sheet is open
        if (state.hasActiveOverlay) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(state.activeOverlay) {
                        detectTapGestures(onTap = { actions.onDismissOverlay() })
                    },
            )
        }

        // Unified Non-Modal Overlay Slot directly above navigationBars ∪ IME
        AnimatedVisibility(
            visible = state.hasActiveOverlay,
            enter = fadeIn() + slideInVertically(
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            ) { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = ExpressiveMaxOverlayWidth)
                .fillMaxWidth()
                .windowInsetsPadding(navPlusIme)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            when (state.activeOverlay) {
                AudioPlayerOverlaySlot.CHAPTERS -> AudioChaptersSheet(
                    state = state,
                    onSearchChange = actions.onChapterSearchChange,
                    onSelectChapter = actions.onSelectChapter,
                    onOpenFullToc = actions.onOpenFullToc,
                    onClose = actions.onDismissOverlay,
                )
                AudioPlayerOverlaySlot.TIMER -> AudioTimerSheet(
                    timerMinutes = state.timerMinutes,
                    chapterToStop = state.chapterToStop,
                    onSetMinutes = actions.onSetTimerMinutes,
                    onSetChapterStop = actions.onSetChapterStop,
                    onClose = actions.onDismissOverlay,
                )
                AudioPlayerOverlaySlot.SPEED -> AudioSpeedSheet(
                    speed = state.playSpeed,
                    onSetSpeed = actions.onSetSpeed,
                    onClose = actions.onDismissOverlay,
                )
                AudioPlayerOverlaySlot.MORE -> AudioMoreSheet(
                    state = state,
                    actions = actions,
                    onClose = actions.onDismissOverlay,
                )
                AudioPlayerOverlaySlot.NONE -> Unit
            }
        }
    }
}

@Composable
private fun AudioChaptersSheet(
    state: AudioPlayExpressiveState,
    onSearchChange: (String) -> Unit,
    onSelectChapter: (Int) -> Unit,
    onOpenFullToc: () -> Unit,
    onClose: () -> Unit,
) {
    val filtered = remember(state.chapters, state.chapterSearchQuery) {
        AudioPlayExpressiveReducer.filterChapters(state.chapters, state.chapterSearchQuery)
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(state.chapters.size, state.chapterIndex) {
        if (state.chapterSearchQuery.isBlank() && state.chapterIndex in state.chapters.indices) {
            listState.scrollToItem(state.chapterIndex.coerceAtLeast(0))
        }
    }

    SteplessOverlaySheet(
        initialHeight = 400.dp,
        minHeight = 200.dp,
        maxHeight = 560.dp,
        onDismissByDrag = onClose,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.chapter_list),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = {
                scope.launch {
                    val idx = filtered.indexOfFirst { it.index == state.chapterIndex }
                    if (idx >= 0) listState.animateScrollToItem(idx)
                }
            }) {
                Icon(Icons.Rounded.MyLocation, contentDescription = null)
            }
            IconButton(onClick = onOpenFullToc) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.close))
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(filtered, key = { it.index }) { item ->
                val isCurrent = item.index == state.chapterIndex
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isCurrent) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        Color.Transparent
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectChapter(item.index) },
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isCurrent) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
        }

        // Inverted thumb-anchored chapter search input at bottom edge
        InvertedSearchInputBar(
            query = state.chapterSearchQuery,
            onQueryChange = onSearchChange,
            placeholder = stringResource(R.string.search),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AudioTimerSheet(
    timerMinutes: Int,
    chapterToStop: Int,
    onSetMinutes: (Int) -> Unit,
    onSetChapterStop: (Int) -> Unit,
    onClose: () -> Unit,
) {
    val minutePresets = listOf(0, 15, 30, 45, 60, 90)
    val chapterPresets = listOf(0, 1, 2, 3, 5)

    SteplessOverlaySheet(
        initialHeight = 320.dp,
        minHeight = 200.dp,
        maxHeight = 420.dp,
        onDismissByDrag = onClose,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.set_timer),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.close))
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                minutePresets.forEach { min ->
                    FilterChip(
                        selected = timerMinutes == min && chapterToStop == 0,
                        onClick = {
                            onSetChapterStop(0)
                            onSetMinutes(min)
                        },
                        label = {
                            Text(
                                if (min == 0) stringResource(R.string.close)
                                else stringResource(R.string.timer_m, min),
                            )
                        },
                    )
                }
            }

            Slider(
                value = timerMinutes.coerceIn(0, 180).toFloat(),
                onValueChange = {
                    onSetChapterStop(0)
                    onSetMinutes(it.roundToInt())
                },
                valueRange = 0f..180f,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                chapterPresets.forEach { count ->
                    FilterChip(
                        selected = chapterToStop == count && count > 0,
                        onClick = {
                            if (count > 0) onSetMinutes(0)
                            onSetChapterStop(count)
                        },
                        label = {
                            Text(
                                if (count == 0) stringResource(R.string.close)
                                else stringResource(R.string.audio_stop_chapters, count),
                            )
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AudioSpeedSheet(
    speed: Float,
    onSetSpeed: (Float) -> Unit,
    onClose: () -> Unit,
) {
    val presets = listOf(0.8f, 1.0f, 1.2f, 1.5f, 2.0f, 2.5f, 3.0f)

    SteplessOverlaySheet(
        initialHeight = 250.dp,
        minHeight = 180.dp,
        maxHeight = 320.dp,
        onDismissByDrag = onClose,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${stringResource(R.string.speed_control)} · ${AudioPlayExpressiveReducer.formatSpeedLabel(speed)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { onSetSpeed(1.0f) }) {
                Text(stringResource(R.string.reset))
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.close))
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Slider(
                value = AudioPlayExpressiveReducer.normalizeSpeed(speed),
                onValueChange = { onSetSpeed(AudioPlayExpressiveReducer.normalizeSpeed(it)) },
                valueRange = 0.5f..3.0f,
                steps = 24,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                presets.forEach { preset ->
                    FilterChip(
                        selected = AudioPlayExpressiveReducer.normalizeSpeed(speed) == preset,
                        onClick = { onSetSpeed(preset) },
                        label = { Text(AudioPlayExpressiveReducer.formatSpeedLabel(preset)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioMoreSheet(
    state: AudioPlayExpressiveState,
    actions: AudioPlayExpressiveActions,
    onClose: () -> Unit,
) {
    SteplessOverlaySheet(
        initialHeight = 380.dp,
        minHeight = 200.dp,
        maxHeight = 520.dp,
        onDismissByDrag = onClose,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.more_menu),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.close))
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AudioMoreRow(stringResource(R.string.change_origin)) {
                onClose(); actions.onChangeSource()
            }
            AudioMoreRow(stringResource(R.string.skip_book_credits)) {
                onClose(); actions.onSkipCredits()
            }
            AudioMoreRow(stringResource(R.string.audio_cache_range)) {
                onClose(); actions.onCacheRange()
            }
            AudioMoreRow(stringResource(R.string.audio_cache_clear_current_chapter)) {
                onClose(); actions.onClearCurrentCache()
            }
            AudioMoreRow(stringResource(R.string.audio_cache_select_folder)) {
                onClose(); actions.onSelectCacheFolder()
            }
            AudioMoreRow(stringResource(R.string.copy_play_url)) {
                onClose(); actions.onCopyAudioUrl()
            }
            AudioMoreRow(stringResource(R.string.edit_book_source)) {
                onClose(); actions.onEditSource()
            }
            if (state.hasLogin) {
                AudioMoreRow(stringResource(R.string.login)) {
                    onClose(); actions.onLogin()
                }
            }
            if (state.hasCustomButton) {
                AudioMoreRow(stringResource(R.string.custom_button)) {
                    onClose(); actions.onCustomButton()
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { actions.onToggleWakeLock(!state.wakeLockEnabled) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.audio_play_wake_lock),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = state.wakeLockEnabled,
                    onCheckedChange = actions.onToggleWakeLock,
                )
            }
            AudioMoreRow(stringResource(R.string.log)) {
                onClose(); actions.onShowAppLog()
            }
            AudioMoreRow(stringResource(R.string.stop)) {
                onClose(); actions.onStopPlay()
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun AudioMoreRow(
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
        )
    }
}
