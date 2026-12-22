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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
 * Non-modal eye-care Auto-Page speed overlay (`Tier 4.4`).
 *
 * Allows dragging the auto-turn speed slider while watching live auto-paging above
 * with zero dark scrim.
 */
@Composable
fun ReaderAutoReadOverlay(
    state: ReaderAutoReadUiState,
    onSpeedChange: (Int) -> Unit,
    onOpenToc: () -> Unit,
    onOpenPageAnimConfig: () -> Unit,
    onOpenMainMenu: () -> Unit,
    onStopAutoPage: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var sliderSpeed by remember(state.speedSeconds) {
        mutableFloatStateOf(coerceAutoReadSpeed(state.speedSeconds).toFloat())
    }

    SteplessOverlaySheet(
        modifier = modifier,
        initialHeight = 200.dp,
        minHeight = 160.dp,
        maxHeight = 280.dp,
        applySystemAndImeInsets = true,
        onDismissByDrag = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.reader_auto_read_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "${sliderSpeed.roundToInt()}s",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.reader_auto_read_speed),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = sliderSpeed.coerceIn(1f, 120f),
                    onValueChange = { sliderSpeed = it },
                    onValueChangeFinished = {
                        onSpeedChange(coerceAutoReadSpeed(sliderSpeed.roundToInt()))
                    },
                    valueRange = 1f..120f,
                    modifier = Modifier.weight(1f),
                )
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AutoReadActionChip(
                    icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                    label = stringResource(R.string.chapter_list),
                    emphasized = false,
                    onClick = onOpenToc,
                    modifier = Modifier.weight(1f),
                )
                AutoReadActionChip(
                    icon = Icons.Rounded.Animation,
                    label = stringResource(R.string.reader_auto_read_anim),
                    emphasized = false,
                    onClick = onOpenPageAnimConfig,
                    modifier = Modifier.weight(1f),
                )
                AutoReadActionChip(
                    icon = Icons.Rounded.Menu,
                    label = stringResource(R.string.reader_hud_search_main_menu),
                    emphasized = false,
                    onClick = onOpenMainMenu,
                    modifier = Modifier.weight(1f),
                )
                AutoReadActionChip(
                    icon = Icons.Rounded.StopCircle,
                    label = stringResource(R.string.reader_auto_read_stop),
                    emphasized = true,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onStopAutoPage()
                    },
                    modifier = Modifier.weight(1.2f),
                )
            }
        }
    }
}

@Composable
private fun AutoReadActionChip(
    icon: ImageVector,
    label: String,
    emphasized: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(38.dp),
        shape = CircleShape,
        color = if (emphasized) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        contentColor = if (emphasized) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSecondaryContainer
        },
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
