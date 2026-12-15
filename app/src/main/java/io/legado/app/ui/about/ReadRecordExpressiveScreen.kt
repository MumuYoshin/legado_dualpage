package io.legado.app.ui.about

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.ui.compose.components.ExpressiveBottomActionBar
import io.legado.app.ui.compose.components.ExpressiveBottomBackButton
import io.legado.app.ui.compose.components.ExpressiveEmptyState
import io.legado.app.ui.compose.components.ExpressiveHubFab
import io.legado.app.ui.compose.components.ExpressiveItemDivider
import io.legado.app.ui.compose.components.ExpressiveMaxOverlayWidth
import io.legado.app.ui.compose.components.ExpressiveSectionCard
import io.legado.app.ui.compose.components.ExpressiveSwitchRow
import io.legado.app.ui.compose.components.InvertedSearchInputBar
import io.legado.app.ui.compose.components.SteplessOverlaySheet
import io.legado.app.ui.compose.components.ThumbFirstScaffold
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme

@Immutable
data class ReadRecordItemUi(
    val id: String,
    val bookName: String,
    val rawAuthor: String,
    val displayAuthor: String,
    val chapterTitle: String,
    val durationLabel: String,
    val lastReadLabel: String,
)

@Immutable
data class ReadRecordUiState(
    val amoledPureBlack: Boolean = false,
    val isLeftHanded: Boolean = false,
    val totalBookCount: Int = 0,
    val totalDurationLabel: String = "",
    val searchQuery: String = "",
    val sortMode: Int = 0,
    val enableReadRecord: Boolean = true,
    val useDays: Boolean = false,
    val showSeconds: Boolean = true,
    val items: List<ReadRecordItemUi> = emptyList(),
)

sealed interface ReadRecordOverlay {
    data object None : ReadRecordOverlay
    data object Search : ReadRecordOverlay
    data object SortAndOptions : ReadRecordOverlay
}

/**
 * Pure helper computing summary totals from raw read-time durations.
 */
fun summarizeReadRecordDurations(
    durationsMillis: List<Long>,
    useDays: Boolean,
    showSeconds: Boolean,
): Pair<Int, String> = durationsMillis.size to formatDuring(
    mss = durationsMillis.sum(),
    useDays = useDays,
    showSeconds = showSeconds,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReadRecordExpressiveScreen(
    uiState: ReadRecordUiState,
    onBack: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectSortMode: (Int) -> Unit,
    onToggleEnableRecord: (Boolean) -> Unit,
    onToggleUseDays: (Boolean) -> Unit,
    onToggleShowSeconds: (Boolean) -> Unit,
    onClearAll: () -> Unit,
    onItemClick: (ReadRecordItemUi) -> Unit,
    onItemLongClick: (ReadRecordItemUi) -> Unit,
    onItemDelete: (ReadRecordItemUi) -> Unit,
) {
    var activeOverlay by remember { mutableStateOf<ReadRecordOverlay>(ReadRecordOverlay.None) }

    LegadoExpressiveTheme(amoledPureBlack = uiState.amoledPureBlack) {
        ThumbFirstScaffold(
            hasActiveOverlay = activeOverlay !is ReadRecordOverlay.None,
            onDismissOverlay = { activeOverlay = ReadRecordOverlay.None },
            overlaySlot = {
                AnimatedContent(
                    targetState = activeOverlay,
                    transitionSpec = {
                        val enter = fadeIn(tween(150)) + slideInVertically(tween(200)) { it / 3 }
                        val exit = fadeOut(tween(120)) + slideOutVertically(tween(150)) { it / 3 }
                        enter togetherWith exit
                    },
                    label = "read_record_overlay",
                ) { overlay ->
                    when (overlay) {
                        ReadRecordOverlay.None -> Unit
                        ReadRecordOverlay.Search -> {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                tonalElevation = 6.dp,
                                shadowElevation = 8.dp,
                            ) {
                                InvertedSearchInputBar(
                                    query = uiState.searchQuery,
                                    onQueryChange = onSearchQueryChange,
                                    placeholder = stringResource(R.string.search),
                                    clearContentDescription = stringResource(R.string.clear),
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }
                        ReadRecordOverlay.SortAndOptions -> {
                            ReadRecordOptionsSheet(
                                sortMode = uiState.sortMode,
                                enableReadRecord = uiState.enableReadRecord,
                                useDays = uiState.useDays,
                                showSeconds = uiState.showSeconds,
                                onSelectSortMode = {
                                    onSelectSortMode(it)
                                    activeOverlay = ReadRecordOverlay.None
                                },
                                onToggleEnableRecord = onToggleEnableRecord,
                                onToggleUseDays = onToggleUseDays,
                                onToggleShowSeconds = onToggleShowSeconds,
                                onDismiss = { activeOverlay = ReadRecordOverlay.None },
                            )
                        }
                    }
                }
            },
            bottomBar = {
                ExpressiveBottomActionBar(
                    isLeftHanded = uiState.isLeftHanded,
                    fab = { hubHeight ->
                        val isSearchOpen = activeOverlay is ReadRecordOverlay.Search
                        ExpressiveHubFab(
                            icon = if (isSearchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.search),
                            size = hubHeight,
                            isHighlighted = isSearchOpen || uiState.searchQuery.isNotBlank(),
                            onClick = {
                                activeOverlay = if (isSearchOpen) {
                                    ReadRecordOverlay.None
                                } else {
                                    ReadRecordOverlay.Search
                                }
                            },
                        )
                    },
                ) {
                    ExpressiveBottomBackButton(
                        onClick = {
                            if (activeOverlay !is ReadRecordOverlay.None) {
                                activeOverlay = ReadRecordOverlay.None
                            } else if (uiState.searchQuery.isNotBlank()) {
                                onSearchQueryChange("")
                            } else {
                                onBack()
                            }
                        },
                        contentDescription = stringResource(R.string.back),
                    )
                    Text(
                        text = if (uiState.searchQuery.isNotBlank()) {
                            uiState.searchQuery
                        } else {
                            stringResource(R.string.read_record)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp),
                    )
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable {
                                activeOverlay = if (activeOverlay is ReadRecordOverlay.SortAndOptions) {
                                    ReadRecordOverlay.None
                                } else {
                                    ReadRecordOverlay.SortAndOptions
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = stringResource(R.string.sort),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onClearAll),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.clear),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            },
        ) { contentPadding ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = ExpressiveMaxOverlayWidth)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = contentPadding.calculateTopPadding() + 4.dp,
                        bottom = contentPadding.calculateBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "summary_card") {
                        ExpressiveSectionCard(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(
                                    text = stringResource(R.string.read_record_book_count, uiState.totalBookCount),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.read_record_total_duration, uiState.totalDurationLabel),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                )
                            }
                        }
                    }

                    if (uiState.items.isEmpty()) {
                        item(key = "empty") {
                            ExpressiveEmptyState(
                                icon = Icons.Rounded.History,
                                title = stringResource(R.string.empty),
                            )
                        }
                    } else {
                        items(items = uiState.items, key = { it.id }) { item ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .combinedClickable(
                                        onClick = { onItemClick(item) },
                                        onLongClick = { onItemLongClick(item) },
                                    ),
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                tonalElevation = 1.dp,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.bookName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = item.displayAuthor,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (item.chapterTitle.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = item.chapterTitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                            ) {
                                                Text(
                                                    text = item.durationLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                )
                                            }
                                            if (item.lastReadLabel.isNotBlank()) {
                                                Text(
                                                    text = item.lastReadLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .clickable { onItemDelete(item) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.delete),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadRecordOptionsSheet(
    sortMode: Int,
    enableReadRecord: Boolean,
    useDays: Boolean,
    showSeconds: Boolean,
    onSelectSortMode: (Int) -> Unit,
    onToggleEnableRecord: (Boolean) -> Unit,
    onToggleUseDays: (Boolean) -> Unit,
    onToggleShowSeconds: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val sortOptions = listOf(
        0 to R.string.sort_by_name,
        1 to R.string.reading_time_sort,
        2 to R.string.last_read_time_sort,
    )
    SteplessOverlaySheet(
        initialHeight = 380.dp,
        minHeight = 200.dp,
        maxHeight = 480.dp,
        onDismissByDrag = onDismiss,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        ) {
            items(sortOptions, key = { it.first }) { (mode, labelRes) ->
                val selected = sortMode == mode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onSelectSortMode(mode) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (selected) {
                            Icons.Rounded.RadioButtonChecked
                        } else {
                            Icons.Rounded.RadioButtonUnchecked
                        },
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            item { ExpressiveItemDivider(startIndent = false) }
            item {
                ExpressiveSwitchRow(
                    title = stringResource(R.string.enable_record),
                    checked = enableReadRecord,
                    onCheckedChange = onToggleEnableRecord,
                )
            }
            item {
                ExpressiveSwitchRow(
                    title = stringResource(R.string.read_record_use_days),
                    checked = useDays,
                    onCheckedChange = onToggleUseDays,
                )
            }
            item {
                ExpressiveSwitchRow(
                    title = stringResource(R.string.read_record_show_seconds),
                    checked = showSeconds,
                    onCheckedChange = onToggleShowSeconds,
                )
            }
        }
    }
}
