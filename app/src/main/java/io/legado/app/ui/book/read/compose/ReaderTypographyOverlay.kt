package io.legado.app.ui.book.read.compose

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.ui.compose.components.SteplessOverlaySheet
import kotlin.math.roundToInt

/**
 * Non-modal bottom typography, appearance, & margin live-preview overlay
 * (`legado-thumb-first-spec` Section 5.1, Tier 4.5a & 4.5b).
 *
 * - Grows directly from the bottom with NO full-screen dark scrim so the user watches the live
 *   book text above re-layout / re-theme in real time as controls move.
 * - Supports stepless drag-handle height resizing.
 * - Uses calm eye-care colors decoupled from system Dynamic Color.
 */
@Composable
fun ReaderTypographyOverlay(
    state: ReaderTypographyUiState,
    onSelectTab: (ReaderTypographyTab) -> Unit,
    onSelectMarginRegion: (ReaderMarginRegion) -> Unit,
    onTextSizeChange: (Int) -> Unit,
    onLetterSpacingChange: (Float) -> Unit,
    onLineSpacingChange: (Int) -> Unit,
    onParagraphSpacingChange: (Int) -> Unit,
    onPaddingHorizontalChange: (Int) -> Unit,
    onPaddingVerticalChange: (Int) -> Unit,
    onRegionPaddingChange: (ReaderMarginRegion, Int, Int, Int, Int) -> Unit,
    onValueChangeFinished: () -> Unit,
    onToggleVerticalLayout: (Boolean) -> Unit,
    onToggleShareLayout: (Boolean) -> Unit,
    onSelectStylePreset: (Int) -> Unit,
    onApplyEyeCareSwatch: (ReaderEyeCareSwatch) -> Unit,
    onOpenFontSelect: () -> Unit,
    onOpenBgTextConfig: () -> Unit,
    onOpenTipConfig: () -> Unit,
    onOpenLegacyStyleDialog: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SteplessOverlaySheet(
        modifier = modifier,
        initialHeight = 350.dp,
        minHeight = 150.dp,
        maxHeight = 540.dp,
        applySystemAndImeInsets = true,
        onDismissByDrag = onDismiss,
    ) {
        // Header + Tab switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = state.selectedTab == ReaderTypographyTab.TYPOGRAPHY,
                    onClick = { onSelectTab(ReaderTypographyTab.TYPOGRAPHY) },
                    label = { Text(stringResource(R.string.reader_tab_typography)) },
                )
                FilterChip(
                    selected = state.selectedTab == ReaderTypographyTab.APPEARANCE,
                    onClick = { onSelectTab(ReaderTypographyTab.APPEARANCE) },
                    label = { Text(stringResource(R.string.reader_tab_appearance)) },
                )
                FilterChip(
                    selected = state.selectedTab == ReaderTypographyTab.MARGINS,
                    onClick = { onSelectTab(ReaderTypographyTab.MARGINS) },
                    label = { Text(stringResource(R.string.reader_tab_margins)) },
                )
            }
            TextButton(onClick = onOpenLegacyStyleDialog) {
                Text(
                    stringResource(R.string.reader_overlay_advanced_style),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (state.selectedTab) {
                ReaderTypographyTab.TYPOGRAPHY -> {
                    // Layout orientation toggle (Horizontal vs Traditional Vertical-RL)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = !state.verticalLayout,
                            onClick = { if (state.verticalLayout) onToggleVerticalLayout(false) },
                            label = { Text(stringResource(R.string.reader_overlay_horizontal)) },
                            modifier = Modifier.weight(1f),
                        )
                        FilterChip(
                            selected = state.verticalLayout,
                            onClick = { if (!state.verticalLayout) onToggleVerticalLayout(true) },
                            label = { Text(stringResource(R.string.reader_overlay_vertical)) },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // Typography sliders (live re-layout)
                    TypographySliderRow(
                        label = stringResource(R.string.reader_overlay_text_size),
                        valueLabel = "${state.textSize}",
                        value = state.textSize.toFloat(),
                        valueRange = 12f..40f,
                        onValueChange = { onTextSizeChange(it.roundToInt()) },
                        onValueChangeFinished = onValueChangeFinished,
                    )
                    TypographySliderRow(
                        label = stringResource(R.string.reader_overlay_letter_spacing),
                        valueLabel = String.format("%.2f", state.letterSpacing),
                        value = state.letterSpacing,
                        valueRange = -0.1f..0.4f,
                        onValueChange = { onLetterSpacingChange((it * 20f).roundToInt() / 20f) },
                        onValueChangeFinished = onValueChangeFinished,
                    )
                    TypographySliderRow(
                        label = stringResource(R.string.reader_overlay_line_spacing),
                        valueLabel = "${state.lineSpacingExtra}",
                        value = state.lineSpacingExtra.toFloat(),
                        valueRange = 0f..24f,
                        onValueChange = { onLineSpacingChange(it.roundToInt()) },
                        onValueChangeFinished = onValueChangeFinished,
                    )
                    TypographySliderRow(
                        label = stringResource(R.string.reader_overlay_paragraph_spacing),
                        valueLabel = "${state.paragraphSpacing}",
                        value = state.paragraphSpacing.toFloat(),
                        valueRange = 0f..24f,
                        onValueChange = { onParagraphSpacingChange(it.roundToInt()) },
                        onValueChangeFinished = onValueChangeFinished,
                    )
                    TypographySliderRow(
                        label = stringResource(R.string.reader_overlay_padding_h),
                        valueLabel = "${state.paddingHorizontal}dp",
                        value = state.paddingHorizontal.toFloat(),
                        valueRange = 0f..48f,
                        onValueChange = { onPaddingHorizontalChange(it.roundToInt()) },
                        onValueChangeFinished = onValueChangeFinished,
                    )
                    TypographySliderRow(
                        label = stringResource(R.string.reader_overlay_padding_v),
                        valueLabel = "${state.paddingVertical}dp",
                        value = state.paddingVertical.toFloat(),
                        valueRange = 0f..48f,
                        onValueChange = { onPaddingVerticalChange(it.roundToInt()) },
                        onValueChangeFinished = onValueChangeFinished,
                    )
                }

                ReaderTypographyTab.APPEARANCE -> {
                    Text(
                        text = stringResource(R.string.reader_appearance_swatches),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                    ) {
                        items(DefaultReaderEyeCareSwatches, key = { it.id }) { swatch ->
                            Surface(
                                onClick = { onApplyEyeCareSwatch(swatch) },
                                shape = RoundedCornerShape(14.dp),
                                color = Color(swatch.bgArgb),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                ),
                            ) {
                                Text(
                                    text = swatch.label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                    color = Color(swatch.textArgb),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            onClick = onOpenFontSelect,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 10.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.FontDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.reader_appearance_font),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                        Surface(
                            onClick = onOpenBgTextConfig,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 10.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.ColorLens,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.reader_appearance_bg_text),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.reader_appearance_share_layout),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Switch(
                            checked = state.shareLayout,
                            onCheckedChange = onToggleShareLayout,
                        )
                    }
                }

                ReaderTypographyTab.MARGINS -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = state.marginRegion == ReaderMarginRegion.BODY,
                            onClick = { onSelectMarginRegion(ReaderMarginRegion.BODY) },
                            label = { Text(stringResource(R.string.reader_margins_body)) },
                            modifier = Modifier.weight(1f),
                        )
                        FilterChip(
                            selected = state.marginRegion == ReaderMarginRegion.HEADER,
                            onClick = { onSelectMarginRegion(ReaderMarginRegion.HEADER) },
                            label = { Text(stringResource(R.string.reader_margins_header)) },
                            modifier = Modifier.weight(1f),
                        )
                        FilterChip(
                            selected = state.marginRegion == ReaderMarginRegion.FOOTER,
                            onClick = { onSelectMarginRegion(ReaderMarginRegion.FOOTER) },
                            label = { Text(stringResource(R.string.reader_margins_footer)) },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    val (curTop, curBottom, curLeft, curRight) = when (state.marginRegion) {
                        ReaderMarginRegion.BODY -> listOf(
                            state.paddingTop, state.paddingBottom, state.paddingLeft, state.paddingRight,
                        )
                        ReaderMarginRegion.HEADER -> listOf(
                            state.headerPaddingTop, state.headerPaddingBottom, state.headerPaddingLeft, state.headerPaddingRight,
                        )
                        ReaderMarginRegion.FOOTER -> listOf(
                            state.footerPaddingTop, state.footerPaddingBottom, state.footerPaddingLeft, state.footerPaddingRight,
                        )
                    }

                    TypographySliderRow(
                        label = stringResource(R.string.reader_margins_top),
                        valueLabel = "${curTop}dp",
                        value = curTop.toFloat(),
                        valueRange = 0f..64f,
                        onValueChange = {
                            onRegionPaddingChange(state.marginRegion, it.roundToInt(), curBottom, curLeft, curRight)
                        },
                        onValueChangeFinished = onValueChangeFinished,
                    )
                    TypographySliderRow(
                        label = stringResource(R.string.reader_margins_bottom),
                        valueLabel = "${curBottom}dp",
                        value = curBottom.toFloat(),
                        valueRange = 0f..64f,
                        onValueChange = {
                            onRegionPaddingChange(state.marginRegion, curTop, it.roundToInt(), curLeft, curRight)
                        },
                        onValueChangeFinished = onValueChangeFinished,
                    )
                    TypographySliderRow(
                        label = stringResource(R.string.reader_margins_left),
                        valueLabel = "${curLeft}dp",
                        value = curLeft.toFloat(),
                        valueRange = 0f..64f,
                        onValueChange = {
                            onRegionPaddingChange(state.marginRegion, curTop, curBottom, it.roundToInt(), curRight)
                        },
                        onValueChangeFinished = onValueChangeFinished,
                    )
                    TypographySliderRow(
                        label = stringResource(R.string.reader_margins_right),
                        valueLabel = "${curRight}dp",
                        value = curRight.toFloat(),
                        valueRange = 0f..64f,
                        onValueChange = {
                            onRegionPaddingChange(state.marginRegion, curTop, curBottom, curLeft, it.roundToInt())
                        },
                        onValueChangeFinished = onValueChangeFinished,
                    )

                    Surface(
                        onClick = onOpenTipConfig,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Subtitles,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.reader_margins_tip_config),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            }
        }

        // Bottom-most quick preset strip closest to thumb
        if (state.styleNames.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(state.styleNames) { index, name ->
                    FilterChip(
                        selected = index == state.styleSelect,
                        onClick = { onSelectStylePreset(index) },
                        label = { Text(name) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TypographySliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 2.dp),
        )
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = valueLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
