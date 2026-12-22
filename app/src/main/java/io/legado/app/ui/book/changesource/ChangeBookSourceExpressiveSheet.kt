package io.legado.app.ui.book.changesource

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.ui.book.read.compose.ReaderEyeCareTheme
import io.legado.app.ui.compose.components.ExpressiveEmptyState
import io.legado.app.ui.compose.components.InvertedSearchInputBar
import io.legado.app.ui.compose.components.SteplessOverlaySheet
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme

/**
 * Non-modal `SteplessOverlaySheet` for changing book sources (`ui/book/changesource/`):
 * - Zero fullscreen black scrim; tap exposed area above sheet to dismiss.
 * - Dual-layer theme decoupling: uses [ReaderEyeCareTheme] when invoked from the reader,
 *   and [LegadoExpressiveTheme] elsewhere.
 * - Inverted ergonomics: group quick-filter chips and search bar sit at the bottom thumb edge.
 * - Capped at `560.dp` width for dual-page / tablet screens.
 */
@Composable
fun ChangeBookSourceExpressiveSheet(
    state: ChangeBookSourceExpressiveState,
    useEyeCareTheme: Boolean,
    isDarkTheme: Boolean,
    onQueryChange: (String) -> Unit,
    onSelectGroup: (String) -> Unit,
    onSelectCandidate: (ChangeSourceCandidate) -> Unit,
    onToggleSearch: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val content: @Composable () -> Unit = {
        ChangeBookSourceSheetContent(
            state = state,
            onQueryChange = onQueryChange,
            onSelectGroup = onSelectGroup,
            onSelectCandidate = onSelectCandidate,
            onToggleSearch = onToggleSearch,
            onDismiss = onDismiss,
            modifier = modifier,
        )
    }

    if (useEyeCareTheme) {
        ReaderEyeCareTheme(
            darkTheme = isDarkTheme,
            content = content,
        )
    } else {
        LegadoExpressiveTheme(
            amoledPureBlack = state.amoledPureBlack,
            content = content,
        )
    }
}

@Composable
private fun ChangeBookSourceSheetContent(
    state: ChangeBookSourceExpressiveState,
    onQueryChange: (String) -> Unit,
    onSelectGroup: (String) -> Unit,
    onSelectCandidate: (ChangeSourceCandidate) -> Unit,
    onToggleSearch: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val navPlusIme = WindowInsets.navigationBars.union(WindowInsets.ime)
    val items = state.filteredCandidates

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent),
    ) {
        // Non-modal dismiss zone above the sheet (zero dim scrim)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = null,
                    indication = null,
                    onClick = onDismiss,
                ),
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(navPlusIme),
            contentAlignment = Alignment.BottomCenter,
        ) {
            SteplessOverlaySheet(
                initialHeight = 460.dp,
                minHeight = 200.dp,
                maxHeight = 640.dp,
                onDismissByDrag = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header status row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = (state.bookName.ifBlank { stringResource(R.string.change_origin) }) +
                                (if (state.author.isNotBlank()) " · ${state.author}" else "") +
                                " (${items.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleSearch()
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (state.isSearching) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(34.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Stop,
                                        contentDescription = stringResource(R.string.stop),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = stringResource(R.string.refresh),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                    .clickable(onClick = onDismiss),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.close),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    // Virtualized candidate source list
                    if (items.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            ExpressiveEmptyState(
                                icon = Icons.Rounded.Refresh,
                                title = if (state.isSearching) {
                                    stringResource(R.string.loading)
                                } else {
                                    stringResource(R.string.empty)
                                },
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(items, key = { it.id }) { candidate ->
                                SourceCandidateCard(
                                    candidate = candidate,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectCandidate(candidate)
                                    },
                                )
                            }
                        }
                    }

                    // Inverted group quick-filter chips at bottom
                    if (state.groups.isNotEmpty()) {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            item(key = "all_groups") {
                                FilterChip(
                                    selected = state.selectedGroup.isEmpty(),
                                    onClick = { onSelectGroup("") },
                                    label = { Text(stringResource(R.string.all_source)) },
                                )
                            }
                            items(state.groups, key = { it }) { group ->
                                FilterChip(
                                    selected = state.selectedGroup == group,
                                    onClick = { onSelectGroup(group) },
                                    label = { Text(group) },
                                )
                            }
                        }
                    }

                    // Inverted search input bar anchored at bottom edge
                    InvertedSearchInputBar(
                        query = state.query,
                        onQueryChange = onQueryChange,
                        placeholder = stringResource(R.string.screen_find),
                        onSearch = { onQueryChange(state.query) },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SourceCandidateCard(
    candidate: ChangeSourceCandidate,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (candidate.isCurrentSource) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = candidate.originName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (candidate.respondTimeMs > 0L) {
                        Text(
                            text = "${candidate.respondTimeMs}ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (candidate.latestChapterTitle.isNotBlank()) {
                    Text(
                        text = candidate.latestChapterTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (candidate.isCurrentSource) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
