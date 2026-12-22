package io.legado.app.ui.book.manga

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.ui.book.manga.config.MangaColorFilterConfig
import io.legado.app.ui.book.manga.config.MangaFooterConfig
import io.legado.app.ui.book.read.compose.ReaderEyeCareTheme
import io.legado.app.ui.compose.components.ExpressiveMaxOverlayWidth
import io.legado.app.ui.compose.components.SteplessOverlaySheet
import io.legado.app.ui.compose.components.TopNonlinearScrim
import io.legado.app.ui.compose.components.resolveHandednessOrder
import io.legado.app.ui.widget.ReaderInfoBarView
import kotlin.math.roundToInt

/**
 * Callbacks bridging [MangaOverlayHost] to [ReadMangaActivity] without touching
 * the underlying manga recyclerview / image cache engine.
 */
data class MangaOverlayActions(
    val onBack: () -> Unit,
    val onDismissAll: () -> Unit,
    val onDismissTopLayer: () -> Unit,
    val onOpenSubSheet: (MangaOverlaySlot) -> Unit,
    val onOpenBookInfo: () -> Unit,
    val onChangeSource: () -> Unit,
    val onRefresh: () -> Unit,
    val onDownload: () -> Unit,
    val onOpenCatalog: () -> Unit,
    val onPrevChapter: () -> Unit,
    val onNextChapter: () -> Unit,
    val onSkipToPage: (Int) -> Unit,
    val onToggleHorizontalScroll: (Boolean) -> Unit,
    val onToggleRightToLeft: (Boolean) -> Unit,
    val onToggleDisableHorizontalPageSnap: (Boolean) -> Unit,
    val onToggleDisableMangaPageAnim: (Boolean) -> Unit,
    val onToggleDisableMangaScale: (Boolean) -> Unit,
    val onToggleDisableClickScroll: (Boolean) -> Unit,
    val onToggleLongClickSaveImage: (Boolean) -> Unit,
    val onToggleHideMangaTitle: (Boolean) -> Unit,
    val onToggleAutoPage: (Boolean) -> Unit,
    val onToggleAutoScroll: (Boolean) -> Unit,
    val onUpdateAutoPageSpeed: (Int) -> Unit,
    val onUpdatePreDownloadNum: (Int) -> Unit,
    val onToggleEInk: (Boolean) -> Unit,
    val onUpdateEInkThreshold: (Int) -> Unit,
    val onToggleGray: (Boolean) -> Unit,
    val onUpdateColorFilter: (MangaColorFilterConfig) -> Unit,
    val onUpdateFooterConfig: (MangaFooterConfig) -> Unit,
)

/**
 * Dark eye-care Compose overlay host for the Manga Reader (`Tier 5.1`).
 *
 * Strictly uses [ReaderEyeCareTheme] (darkTheme = true), zero full-screen dimming scrim,
 * `560dp` max width constraint for tablet/dual-page balance, and non-modal tap-outside
 * dismissal so manga pages remain visible for live preview of color/brightness/footer tweaks.
 */
@Composable
fun MangaOverlayHost(
    state: MangaOverlayState,
    actions: MangaOverlayActions,
    modifier: Modifier = Modifier,
) {
    ReaderEyeCareTheme(darkTheme = true) {
        Box(modifier = modifier.fillMaxSize()) {
            // Transparent anti-misclick layer: tapping exposed manga canvas closes overlays
            // cleanly without turning pages.
            if (state.isAnyOpen) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(state.activeSlot) {
                            detectTapGestures(onTap = { actions.onDismissAll() })
                        },
                )
            }

            // Main HUD (top floating capsule + bottom thumb-arc bar)
            AnimatedVisibility(
                visible = state.activeSlot == MangaOverlaySlot.HUD,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(150)),
                modifier = Modifier.fillMaxSize(),
            ) {
                MangaMainHud(state = state, actions = actions)
            }

            // Non-modal stepless sub-sheets directly above the bottom inset
            AnimatedVisibility(
                visible = state.activeSlot != MangaOverlaySlot.NONE &&
                    state.activeSlot != MangaOverlaySlot.HUD,
                enter = fadeIn(tween(160)) + slideInVertically(tween(200)) { it / 2 },
                exit = fadeOut(tween(140)) + slideOutVertically(tween(160)) { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = ExpressiveMaxOverlayWidth)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                when (state.activeSlot) {
                    MangaOverlaySlot.SETTINGS -> MangaSettingsSheet(
                        state = state,
                        actions = actions,
                    )
                    MangaOverlaySlot.COLOR_FILTER -> MangaColorFilterSheet(
                        config = state.colorFilter,
                        onChange = actions.onUpdateColorFilter,
                        onClose = actions.onDismissTopLayer,
                    )
                    MangaOverlaySlot.EPAPER -> MangaEpaperSheet(
                        threshold = state.eInkThreshold,
                        onChange = actions.onUpdateEInkThreshold,
                        onClose = actions.onDismissTopLayer,
                    )
                    MangaOverlaySlot.FOOTER -> MangaFooterSheet(
                        config = state.footerConfig,
                        onChange = actions.onUpdateFooterConfig,
                        onClose = actions.onDismissTopLayer,
                    )
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun MangaMainHud(
    state: MangaOverlayState,
    actions: MangaOverlayActions,
) {
    val haptic = LocalHapticFeedback.current
    var sliderPos by remember(state.safePageIndex, state.safePageCount) {
        mutableFloatStateOf(state.safePageIndex.toFloat())
    }

    Box(modifier = Modifier.fillMaxSize()) {
        TopNonlinearScrim(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // Top floating minimal dark eye-care capsule
        Surface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .widthIn(max = ExpressiveMaxOverlayWidth)
                .fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
            tonalElevation = 2.dp,
            shadowElevation = 4.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = actions.onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = actions.onOpenBookInfo)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = state.bookTitle.ifBlank { stringResource(R.string.app_name) },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = buildString {
                        if (state.chapterName.isNotBlank()) append(state.chapterName)
                        if (state.sourceName.isNotBlank()) {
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
                IconButton(onClick = actions.onChangeSource) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = stringResource(R.string.change_origin),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(onClick = actions.onRefresh) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.refresh),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(onClick = actions.onDownload) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = stringResource(R.string.offline_cache),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // Bottom thumb-arc floating hub
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .widthIn(max = ExpressiveMaxOverlayWidth)
                .fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
            tonalElevation = 4.dp,
            shadowElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Page progress slider respecting manga RTL reading direction
                val isRtlTrack = state.isHorizontalScroll && state.isRightToLeft
                val maxSlider = (state.safePageCount - 1).coerceAtLeast(1).toFloat()
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (isRtlTrack) LayoutDirection.Rtl else LayoutDirection.Ltr,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TextButton(onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            actions.onPrevChapter()
                        }) {
                            Text(
                                text = stringResource(R.string.previous_chapter),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        }
                        Slider(
                            value = sliderPos.coerceIn(0f, maxSlider),
                            onValueChange = { value ->
                                sliderPos = value
                                val target = value.roundToInt().coerceIn(0, state.safePageCount - 1)
                                if (target != state.safePageIndex) {
                                    actions.onSkipToPage(target)
                                }
                            },
                            valueRange = 0f..maxSlider,
                            enabled = state.safePageCount > 1,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            actions.onNextChapter()
                        }) {
                            Text(
                                text = stringResource(R.string.next_chapter),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Compact page counter indicator
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${state.safePageIndex + 1} / ${state.safePageCount}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${state.chapterIndex + 1} / ${state.chapterCount.coerceAtLeast(1)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Primary action buttons (mirrored automatically for left-handed users)
                val primaryItems = resolveHandednessOrder(
                    isLeftHanded = state.isLeftHanded,
                    items = listOf(
                        MangaHudActionItem(
                            icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                            label = stringResource(R.string.chapter_list),
                            active = false,
                            onClick = actions.onOpenCatalog,
                        ),
                        MangaHudActionItem(
                            icon = if (state.isHorizontalScroll) Icons.Rounded.AutoStories else Icons.Rounded.ViewAgenda,
                            label = stringResource(R.string.enable_manga_horizontal_scroll),
                            active = state.isHorizontalScroll,
                            onClick = { actions.onToggleHorizontalScroll(!state.isHorizontalScroll) },
                        ),
                        MangaHudActionItem(
                            icon = Icons.Rounded.Palette,
                            label = stringResource(R.string.manga_color_filter),
                            active = state.colorFilter.toJson().isNotEmpty(),
                            onClick = { actions.onOpenSubSheet(MangaOverlaySlot.COLOR_FILTER) },
                        ),
                        MangaHudActionItem(
                            icon = Icons.Rounded.Subtitles,
                            label = stringResource(R.string.manga_footer_config),
                            active = !state.footerConfig.hideFooter,
                            onClick = { actions.onOpenSubSheet(MangaOverlaySlot.FOOTER) },
                        ),
                        MangaHudActionItem(
                            icon = Icons.Rounded.Tune,
                            label = stringResource(R.string.setting),
                            active = false,
                            onClick = { actions.onOpenSubSheet(MangaOverlaySlot.SETTINGS) },
                        ),
                    ),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    primaryItems.forEach { item ->
                        MangaHudActionButton(
                            item = item,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

private data class MangaHudActionItem(
    val icon: ImageVector,
    val label: String,
    val active: Boolean,
    val onClick: () -> Unit,
)

@Composable
private fun MangaHudActionButton(
    item: MangaHudActionItem,
    modifier: Modifier = Modifier,
) {
    val tint = if (item.active) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = item.onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = item.label,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MangaSheetHeader(
    title: String,
    onClose: () -> Unit,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        trailingAction?.invoke()
        IconButton(onClick = onClose) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.close),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MangaSettingsSheet(
    state: MangaOverlayState,
    actions: MangaOverlayActions,
) {
    SteplessOverlaySheet(
        initialHeight = 380.dp,
        minHeight = 160.dp,
        maxHeight = 560.dp,
        onDismissByDrag = actions.onDismissTopLayer,
    ) {
        MangaSheetHeader(
            title = stringResource(R.string.setting),
            onClose = actions.onDismissTopLayer,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MangaToggleRow(
                label = stringResource(R.string.enable_manga_horizontal_scroll),
                checked = state.isHorizontalScroll,
                onCheckedChange = actions.onToggleHorizontalScroll,
            )
            if (state.isHorizontalScroll) {
                MangaToggleRow(
                    label = stringResource(R.string.manga_right_to_left),
                    checked = state.isRightToLeft,
                    onCheckedChange = actions.onToggleRightToLeft,
                )
                if (!state.disableMangaPageAnim) {
                    MangaToggleRow(
                        label = stringResource(R.string.disable_horizontal_page_snap),
                        checked = state.disableHorizontalPageSnap,
                        onCheckedChange = actions.onToggleDisableHorizontalPageSnap,
                    )
                }
            }
            MangaToggleRow(
                label = stringResource(R.string.disable_manga_page_anim),
                checked = state.disableMangaPageAnim,
                onCheckedChange = actions.onToggleDisableMangaPageAnim,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            MangaToggleRow(
                label = stringResource(R.string.enable_auto_page_scroll),
                checked = state.enableAutoPage,
                onCheckedChange = actions.onToggleAutoPage,
            )
            MangaToggleRow(
                label = stringResource(R.string.enable_auto_scroll),
                checked = state.enableAutoScroll,
                onCheckedChange = actions.onToggleAutoScroll,
            )
            if (state.enableAutoPage || state.enableAutoScroll) {
                MangaStepperRow(
                    label = stringResource(R.string.setting_manga_auto_page_speed),
                    value = state.autoPageSpeed,
                    onDecrement = { actions.onUpdateAutoPageSpeed(MangaOverlayReducer.clampAutoSpeed(state.autoPageSpeed - 1)) },
                    onIncrement = { actions.onUpdateAutoPageSpeed(MangaOverlayReducer.clampAutoSpeed(state.autoPageSpeed + 1)) },
                )
            }
            MangaStepperRow(
                label = stringResource(R.string.pre_download),
                value = state.preDownloadNum,
                onDecrement = { actions.onUpdatePreDownloadNum(MangaOverlayReducer.clampPreDownload(state.preDownloadNum - 1)) },
                onIncrement = { actions.onUpdatePreDownloadNum(MangaOverlayReducer.clampPreDownload(state.preDownloadNum + 1)) },
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            MangaToggleRow(
                label = stringResource(R.string.manga_epaper),
                checked = state.enableEInk,
                onCheckedChange = actions.onToggleEInk,
            )
            if (state.enableEInk) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { actions.onOpenSubSheet(MangaOverlaySlot.EPAPER) },
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Contrast,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.manga_epaper_stting),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = state.eInkThreshold.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            MangaToggleRow(
                label = stringResource(R.string.enable_manga_gray),
                checked = state.enableGray,
                onCheckedChange = actions.onToggleGray,
            )
            MangaToggleRow(
                label = stringResource(R.string.hide_manga_title),
                checked = state.hideMangaTitle,
                onCheckedChange = actions.onToggleHideMangaTitle,
            )
            MangaToggleRow(
                label = stringResource(R.string.disable_manga_scale),
                checked = state.disableMangaScale,
                onCheckedChange = actions.onToggleDisableMangaScale,
            )
            MangaToggleRow(
                label = stringResource(R.string.disable_manga_click_scroll),
                checked = state.disableClickScroll,
                onCheckedChange = actions.onToggleDisableClickScroll,
            )
            MangaToggleRow(
                label = stringResource(R.string.manga_long_click_save_image),
                checked = state.longClickSaveImage,
                onCheckedChange = actions.onToggleLongClickSaveImage,
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun MangaColorFilterSheet(
    config: MangaColorFilterConfig,
    onChange: (MangaColorFilterConfig) -> Unit,
    onClose: () -> Unit,
) {
    SteplessOverlaySheet(
        initialHeight = 320.dp,
        minHeight = 160.dp,
        maxHeight = 460.dp,
        onDismissByDrag = onClose,
    ) {
        MangaSheetHeader(
            title = stringResource(R.string.manga_color_filter),
            onClose = onClose,
            trailingAction = {
                TextButton(onClick = { onChange(MangaColorFilterConfig()) }) {
                    Text(text = stringResource(R.string.reset))
                }
            },
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MangaSliderRow(
                label = stringResource(R.string.brightness),
                value = config.l,
                onValueChange = { onChange(config.copy(l = it)) },
            )
            MangaSliderRow(
                label = "R",
                value = config.r,
                onValueChange = { onChange(config.copy(r = it)) },
            )
            MangaSliderRow(
                label = "G",
                value = config.g,
                onValueChange = { onChange(config.copy(g = it)) },
            )
            MangaSliderRow(
                label = "B",
                value = config.b,
                onValueChange = { onChange(config.copy(b = it)) },
            )
            MangaSliderRow(
                label = "A",
                value = config.a,
                onValueChange = { onChange(config.copy(a = it)) },
            )
        }
    }
}

@Composable
private fun MangaEpaperSheet(
    threshold: Int,
    onChange: (Int) -> Unit,
    onClose: () -> Unit,
) {
    SteplessOverlaySheet(
        initialHeight = 176.dp,
        minHeight = 140.dp,
        maxHeight = 240.dp,
        onDismissByDrag = onClose,
    ) {
        MangaSheetHeader(
            title = stringResource(R.string.manga_epaper_stting),
            onClose = onClose,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            MangaSliderRow(
                label = stringResource(R.string.manga_epaper_value),
                value = threshold,
                onValueChange = onChange,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MangaFooterSheet(
    config: MangaFooterConfig,
    onChange: (MangaFooterConfig) -> Unit,
    onClose: () -> Unit,
) {
    SteplessOverlaySheet(
        initialHeight = 320.dp,
        minHeight = 160.dp,
        maxHeight = 460.dp,
        onDismissByDrag = onClose,
    ) {
        MangaSheetHeader(
            title = stringResource(R.string.manga_footer_config),
            onClose = onClose,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MangaToggleRow(
                label = stringResource(R.string.manga_header_footer),
                checked = !config.hideFooter,
                onCheckedChange = { show -> onChange(config.copy(hideFooter = !show)) },
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = config.footerOrientation == ReaderInfoBarView.ALIGN_LEFT,
                    onClick = { onChange(config.copy(footerOrientation = ReaderInfoBarView.ALIGN_LEFT)) },
                    label = { Text(stringResource(R.string.manga_radio_left)) },
                )
                FilterChip(
                    selected = config.footerOrientation == ReaderInfoBarView.ALIGN_CENTER,
                    onClick = { onChange(config.copy(footerOrientation = ReaderInfoBarView.ALIGN_CENTER)) },
                    label = { Text(stringResource(R.string.manga_radio_center)) },
                )
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = !config.hideChapterName,
                    onClick = { onChange(config.copy(hideChapterName = !config.hideChapterName)) },
                    label = { Text(stringResource(R.string.manga_check_chapter_name)) },
                )
                FilterChip(
                    selected = !config.hideChapter,
                    onClick = { onChange(config.copy(hideChapter = !config.hideChapter)) },
                    label = { Text(stringResource(R.string.manga_check_chapter)) },
                )
                FilterChip(
                    selected = !config.hideChapterLabel,
                    onClick = { onChange(config.copy(hideChapterLabel = !config.hideChapterLabel)) },
                    label = { Text(stringResource(R.string.manga_check_chapter_label)) },
                )
                FilterChip(
                    selected = !config.hidePageNumber,
                    onClick = { onChange(config.copy(hidePageNumber = !config.hidePageNumber)) },
                    label = { Text(stringResource(R.string.manga_check_page_number)) },
                )
                FilterChip(
                    selected = !config.hidePageNumberLabel,
                    onClick = { onChange(config.copy(hidePageNumberLabel = !config.hidePageNumberLabel)) },
                    label = { Text(stringResource(R.string.manga_check_page_label)) },
                )
                FilterChip(
                    selected = !config.hideProgressRatio,
                    onClick = { onChange(config.copy(hideProgressRatio = !config.hideProgressRatio)) },
                    label = { Text(stringResource(R.string.manga_check_progress)) },
                )
                FilterChip(
                    selected = !config.hideProgressRatioLabel,
                    onClick = { onChange(config.copy(hideProgressRatioLabel = !config.hideProgressRatioLabel)) },
                    label = { Text(stringResource(R.string.manga_check_progress_label)) },
                )
            }
        }
    }
}

@Composable
private fun MangaToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun MangaStepperRow(
    label: String,
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDecrement, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Text(
                    text = value.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                IconButton(onClick = onIncrement, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun MangaSliderRow(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(64.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Slider(
            value = value.coerceIn(0, 255).toFloat(),
            onValueChange = { onValueChange(it.roundToInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(32.dp),
        )
    }
}
