package io.legado.app.ui.book.read.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.ui.compose.components.SteplessOverlaySheet
import kotlin.math.roundToInt

/**
 * Non-modal eye-care Read-Aloud control overlay (`Tier 4.4`).
 *
 * Replaces the modal ReadAloudDialog in Compose Reader mode with a stepless, zero-dim
 * bottom sheet containing mini-player transport controls, speech rate, sleep timer,
 * TTS engine picker, and quick navigation.
 */
@Composable
fun ReaderReadAloudOverlay(
    state: ReaderReadAloudUiState,
    onPlayPause: () -> Unit,
    onStop: () -> Unit,
    onPrevParagraph: () -> Unit,
    onNextParagraph: () -> Unit,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onToggleFollowSystem: (Boolean) -> Unit,
    onSpeechRateChange: (Int) -> Unit,
    onTimerChange: (Int) -> Unit,
    onOpenSleepTimerDialog: () -> Unit,
    onOpenSpeakEngine: () -> Unit,
    onOpenAloudSettings: () -> Unit,
    onOpenToc: () -> Unit,
    onOpenMainMenu: () -> Unit,
    onToBackstage: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var sliderSpeed by remember(state.speechRate) { mutableFloatStateOf(state.speechRate.toFloat()) }
    var sliderTimer by remember(state.timerMinutes) { mutableFloatStateOf(state.timerMinutes.toFloat()) }

    SteplessOverlaySheet(
        modifier = modifier,
        initialHeight = 360.dp,
        minHeight = 180.dp,
        maxHeight = 520.dp,
        applySystemAndImeInsets = true,
        onDismissByDrag = onDismiss,
    ) {
        // Header row: title + prev/next chapter
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.reader_aloud_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onPrevChapter) {
                    Text(stringResource(R.string.reader_hud_prev_chapter), style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = onNextChapter) {
                    Text(stringResource(R.string.reader_hud_next_chapter), style = MaterialTheme.typography.labelMedium)
                }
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
            // Transport controls (Prev Para / Play-Pause / Next Para / Stop)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalIconButton(onClick = onPrevParagraph) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = stringResource(R.string.read_aloud_prev_paragraph))
                }
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPlayPause()
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(54.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (state.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = stringResource(if (state.isPaused) R.string.audio_play else R.string.pause),
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
                FilledTonalIconButton(onClick = onNextParagraph) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.read_aloud_next_paragraph))
                }
                FilledTonalIconButton(onClick = onStop) {
                    Icon(Icons.Rounded.Stop, contentDescription = stringResource(R.string.stop))
                }
            }

            // TTS Engine row
            Surface(
                onClick = onOpenSpeakEngine,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            Icons.Rounded.RecordVoiceOver,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.reader_aloud_engine),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = state.engineName.ifBlank { stringResource(R.string.system_tts) },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Speech rate + Follow system
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.reader_aloud_follow_sys),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Switch(
                    checked = state.followSystemRate,
                    onCheckedChange = onToggleFollowSystem,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.reader_aloud_speed),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconButton(
                    onClick = {
                        val next = (sliderSpeed.roundToInt() - 1).coerceIn(0, 50)
                        sliderSpeed = next.toFloat()
                        onSpeechRateChange(next)
                    },
                    enabled = !state.followSystemRate,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Slider(
                    value = sliderSpeed.coerceIn(0f, 50f),
                    onValueChange = { sliderSpeed = it },
                    onValueChangeFinished = { onSpeechRateChange(sliderSpeed.roundToInt()) },
                    enabled = !state.followSystemRate,
                    valueRange = 0f..50f,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        val next = (sliderSpeed.roundToInt() + 1).coerceIn(0, 50)
                        sliderSpeed = next.toFloat()
                        onSpeechRateChange(next)
                    },
                    enabled = !state.followSystemRate,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Text(
                    text = "${sliderSpeed.roundToInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            // Sleep timer row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = onOpenSleepTimerDialog,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.Timer,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = when {
                                state.chapterToStop > 0 -> stringResource(R.string.sleep_timer_chapters, state.chapterToStop)
                                sliderTimer.roundToInt() > 0 -> stringResource(R.string.timer_m, sliderTimer.roundToInt())
                                else -> stringResource(R.string.reader_aloud_timer)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
                Slider(
                    value = sliderTimer.coerceIn(0f, 180f),
                    onValueChange = { sliderTimer = it },
                    onValueChangeFinished = { onTimerChange(sliderTimer.roundToInt()) },
                    valueRange = 0f..180f,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
            modifier = Modifier.padding(horizontal = 14.dp),
        )

        // Bottom thumb actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AloudBottomChip(
                icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                label = stringResource(R.string.chapter_list),
                onClick = onOpenToc,
                modifier = Modifier.weight(1f),
            )
            AloudBottomChip(
                icon = Icons.Rounded.Tune,
                label = stringResource(R.string.setting),
                onClick = onOpenAloudSettings,
                modifier = Modifier.weight(1f),
            )
            AloudBottomChip(
                icon = Icons.Rounded.Workspaces,
                label = stringResource(R.string.reader_aloud_backstage),
                onClick = onToBackstage,
                modifier = Modifier.weight(1f),
            )
            AloudBottomChip(
                icon = Icons.Rounded.Menu,
                label = stringResource(R.string.reader_hud_search_main_menu),
                onClick = onOpenMainMenu,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AloudBottomChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(38.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
