package io.legado.app.ui.book.read.compose

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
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
import io.legado.app.ui.compose.components.TopNonlinearScrim
import kotlin.math.roundToInt

/**
 * Calm, eye-care main Reader Control HUD (`Tier 4.1`).
 *
 * - Top: `TopNonlinearScrim` + compact floating capsule (no heavy solid Toolbar).
 * - Bottom: Thumb-arc floating hub (`<= 560dp` width cap for dual-page / tablet) with
 *   chapter/page progress, brightness sync slider, utility pills, and left-hand mirrored
 *   primary actions.
 * - Strictly rendered inside `ReaderEyeCareTheme` with zero full-screen dark scrim.
 */
@Composable
fun ReaderHudOverlay(
    state: ReaderHudUiState,
    onBack: () -> Unit,
    onOpenBookInfo: () -> Unit,
    onChangeSource: () -> Unit,
    onSearch: () -> Unit,
    onToggleAutoPage: () -> Unit,
    onOpenReplaceRule: () -> Unit,
    onToggleNightTheme: () -> Unit,
    onToggleBrightnessAuto: () -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onBrightnessChangeFinished: (Int) -> Unit,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onProgressChangeFinished: (Int) -> Unit,
    onOpenToc: () -> Unit,
    onClickReadAloud: () -> Unit,
    onOpenTypography: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMemo: () -> Unit,
    onOverflowAction: (String) -> Unit,
    onCustomizeMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var overflowExpanded by remember { mutableStateOf(false) }

    var draggingProgress by remember(state.progressValue, state.progressMax) {
        mutableFloatStateOf(state.progressValue.toFloat())
    }
    var isDraggingProgress by remember { mutableStateOf(false) }

    var draggingBrightness by remember(state.brightness) {
        mutableFloatStateOf(state.brightness.toFloat())
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Top nonlinear protective scrim so status bar icons remain legible over any page bg
        TopNonlinearScrim(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // Top floating minimal eye-care capsule
        Surface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
            tonalElevation = 2.dp,
            shadowElevation = 4.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenBookInfo)
                        .padding(horizontal = 4.dp),
                ) {
                    Text(
                        text = state.bookName.ifBlank { stringResource(R.string.app_name) },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = buildString {
                        if (state.chapterTitle.isNotBlank()) append(state.chapterTitle)
                        if (!state.isLocalBook && state.sourceName.isNotBlank()) {
                            if (isNotEmpty()) append(" · ")
                            append(state.sourceName)
                        }
                    }
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (!state.isLocalBook) {
                    IconButton(onClick = onChangeSource) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = stringResource(R.string.reader_hud_change_source),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                Box {
                    IconButton(onClick = { overflowExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.reader_hud_more),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    DropdownMenu(
                        expanded = overflowExpanded,
                        onDismissRequest = { overflowExpanded = false },
                    ) {
                        state.overflowActions.forEach { item ->
                            DropdownMenuItem(
                                text = { Text(item.title) },
                                onClick = {
                                    overflowExpanded = false
                                    onOverflowAction(item.key)
                                },
                            )
                        }
                        if (state.overflowActions.isNotEmpty()) {
                            HorizontalDivider()
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.reader_hud_customize_menu)) },
                            onClick = {
                                overflowExpanded = false
                                onCustomizeMenu()
                            },
                        )
                    }
                }
            }
        }

        // Bottom thumb-arc floating hub
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
            tonalElevation = 3.dp,
            shadowElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Quick utility pills (Search, AutoPage, Replace, Night/Day)
                val quickRowItems = remember(state.isLeftHanded) {
                    val base = listOf("search", "auto_page", "replace", "night")
                    if (state.isLeftHanded) base.asReversed() else base
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    quickRowItems.forEach { id ->
                        when (id) {
                            "search" -> HudQuickPill(
                                icon = Icons.Rounded.Search,
                                label = stringResource(R.string.search),
                                active = false,
                                onClick = onSearch,
                                modifier = Modifier.weight(1f),
                            )
                            "auto_page" -> HudQuickPill(
                                icon = if (state.isAutoPage) Icons.Rounded.StopCircle else Icons.Rounded.PlayCircleOutline,
                                label = stringResource(
                                    if (state.isAutoPage) R.string.auto_next_page_stop else R.string.auto_next_page,
                                ),
                                active = state.isAutoPage,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleAutoPage()
                                },
                                modifier = Modifier.weight(1f),
                            )
                            "replace" -> HudQuickPill(
                                icon = Icons.Rounded.FindReplace,
                                label = stringResource(R.string.replace_rule),
                                active = false,
                                onClick = onOpenReplaceRule,
                                modifier = Modifier.weight(1f),
                            )
                            "night" -> HudQuickPill(
                                icon = if (state.isNightTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                label = stringResource(
                                    if (state.isNightTheme) R.string.reader_hud_day_mode else R.string.reader_hud_night_mode,
                                ),
                                active = state.isNightTheme,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleNightTheme()
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // Brightness row
                if (state.showBrightnessControl) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleBrightnessAuto()
                            },
                            shape = CircleShape,
                            color = if (state.brightnessAuto) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (state.brightnessAuto) {
                                        Icons.Rounded.BrightnessAuto
                                    } else {
                                        Icons.Rounded.BrightnessMedium
                                    },
                                    contentDescription = stringResource(R.string.reader_hud_auto_brightness),
                                    modifier = Modifier.size(16.dp),
                                    tint = if (state.brightnessAuto) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.reader_hud_auto_brightness),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (state.brightnessAuto) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }

                        Slider(
                            value = draggingBrightness.coerceIn(0f, 255f),
                            onValueChange = { v ->
                                draggingBrightness = v
                                onBrightnessChange(v.roundToInt())
                            },
                            onValueChangeFinished = {
                                onBrightnessChangeFinished(draggingBrightness.roundToInt())
                            },
                            enabled = !state.brightnessAuto,
                            valueRange = 0f..255f,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Chapter / Page progress row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TextButton(
                        onClick = onPrevChapter,
                        enabled = state.canMovePrevChapter,
                    ) {
                        Text(
                            text = stringResource(R.string.reader_hud_prev_chapter),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    val sliderMax = state.progressMax.coerceAtLeast(1).toFloat()
                    val sliderVal = if (isDraggingProgress) {
                        draggingProgress
                    } else {
                        state.progressValue.toFloat()
                    }.coerceIn(0f, sliderMax)
                    Slider(
                        value = sliderVal,
                        onValueChange = { v ->
                            isDraggingProgress = true
                            draggingProgress = v
                        },
                        onValueChangeFinished = {
                            isDraggingProgress = false
                            onProgressChangeFinished(draggingProgress.roundToInt())
                        },
                        enabled = state.progressMax > 0,
                        valueRange = 0f..sliderMax,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onNextChapter,
                        enabled = state.canMoveNextChapter,
                    ) {
                        Text(
                            text = stringResource(R.string.reader_hud_next_chapter),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                )

                // Primary thumb-zone actions (handedness-mirrored)
                val primaryActions = remember(state.isLeftHanded, state.showMemo) {
                    resolveHudPrimaryActions(state.isLeftHanded, state.showMemo)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    primaryActions.forEach { action ->
                        when (action) {
                            ReaderHudPrimaryAction.TOC -> HudPrimaryActionButton(
                                icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                                label = stringResource(R.string.chapter_list),
                                active = false,
                                onClick = onOpenToc,
                                modifier = Modifier.weight(1f),
                            )
                            ReaderHudPrimaryAction.READ_ALOUD -> HudPrimaryActionButton(
                                icon = Icons.Rounded.Headphones,
                                label = stringResource(R.string.read_aloud),
                                active = state.isReadAloudRunning,
                                onClick = onClickReadAloud,
                                modifier = Modifier.weight(1f),
                            )
                            ReaderHudPrimaryAction.TYPOGRAPHY -> HudPrimaryActionButton(
                                icon = Icons.Rounded.TextFields,
                                label = stringResource(R.string.reader_tab_typography),
                                active = false,
                                onClick = onOpenTypography,
                                modifier = Modifier.weight(1f),
                            )
                            ReaderHudPrimaryAction.MEMO -> HudPrimaryActionButton(
                                icon = Icons.Rounded.EditNote,
                                label = stringResource(R.string.book_memo),
                                active = false,
                                onClick = onOpenMemo,
                                modifier = Modifier.weight(1f),
                            )
                            ReaderHudPrimaryAction.SETTINGS -> HudPrimaryActionButton(
                                icon = Icons.Rounded.Tune,
                                label = stringResource(R.string.setting),
                                active = false,
                                onClick = onOpenSettings,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudQuickPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(36.dp),
        shape = CircleShape,
        color = if (active) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        contentColor = if (active) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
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

@Composable
private fun HudPrimaryActionButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (active) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (active) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
