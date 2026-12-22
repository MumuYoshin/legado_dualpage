package io.legado.app.ui.book.read.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

/**
 * Eye-care floating search result navigation HUD (`Tier 4.3`).
 *
 * Hosted inside `ReaderOverlayHost`'s single overlay slot so it never overlaps with
 * the main Reader HUD, TOC, or Typography overlays.
 */
@Composable
fun ReaderSearchHudOverlay(
    state: ReaderSearchHudUiState,
    onPrevResult: () -> Unit,
    onNextResult: () -> Unit,
    onOpenResultsList: () -> Unit,
    onOpenMainMenu: () -> Unit,
    onExitSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val hasResults = state.totalResults > 0
    val displayIndex = if (hasResults && state.currentIndex >= 0) state.currentIndex + 1 else 0

    Surface(
        modifier = modifier
            .navigationBarsPadding()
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Search result summary line
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = state.chapterTitle.ifBlank { state.query },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = stringResource(
                            R.string.reader_hud_search_result_counter,
                            displayIndex,
                            state.totalResults,
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            // Prev / Next primary navigation row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SearchHudActionPill(
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    label = stringResource(R.string.reader_hud_search_prev),
                    enabled = hasResults,
                    emphasized = true,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPrevResult()
                    },
                    modifier = Modifier.weight(1f),
                )
                SearchHudActionPill(
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    label = stringResource(R.string.reader_hud_search_next),
                    enabled = hasResults,
                    emphasized = true,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNextResult()
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            // Secondary thumb row: Results list / Main Menu / Exit
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SearchHudActionPill(
                    icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                    label = stringResource(R.string.reader_hud_search_list),
                    enabled = true,
                    emphasized = false,
                    onClick = onOpenResultsList,
                    modifier = Modifier.weight(1f),
                )
                SearchHudActionPill(
                    icon = Icons.Rounded.Menu,
                    label = stringResource(R.string.reader_hud_search_main_menu),
                    enabled = true,
                    emphasized = false,
                    onClick = onOpenMainMenu,
                    modifier = Modifier.weight(1f),
                )
                SearchHudActionPill(
                    icon = Icons.Rounded.Close,
                    label = stringResource(R.string.reader_hud_search_exit),
                    enabled = true,
                    emphasized = false,
                    onClick = onExitSearch,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SearchHudActionPill(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    emphasized: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(40.dp),
        shape = CircleShape,
        color = if (emphasized) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        contentColor = if (emphasized) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
