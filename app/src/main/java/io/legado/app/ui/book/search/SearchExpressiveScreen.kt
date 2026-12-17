package io.legado.app.ui.book.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Source
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.data.entities.SearchKeyword
import io.legado.app.ui.compose.components.ExpressiveBottomActionBar
import io.legado.app.ui.compose.components.ExpressiveBottomBackButton
import io.legado.app.ui.compose.components.ExpressiveEmptyState
import io.legado.app.ui.compose.components.ExpressiveHubFab
import io.legado.app.ui.compose.components.ExpressiveItemDivider
import io.legado.app.ui.compose.components.ExpressiveSectionCard
import io.legado.app.ui.compose.components.ExpressiveSectionHeader
import io.legado.app.ui.compose.components.ExpressiveSettingRow
import io.legado.app.ui.compose.components.ExpressiveSwitchRow
import io.legado.app.ui.compose.components.InvertedSearchInputBar
import io.legado.app.ui.compose.components.SteplessOverlaySheet
import io.legado.app.ui.compose.components.ThumbFirstScaffold
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme
import io.legado.app.ui.main.bookshelf.style3.cover.LegadoBookCoverThumbnail

@Composable
internal fun SearchExpressiveScreen(
    uiState: SearchExpressiveUiState,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onStopSearch: () -> Unit,
    onLoadMore: () -> Unit,
    onShowHistory: () -> Unit,
    onClickBook: (SearchBookUiItem) -> Unit,
    onClickShelfMatch: (SearchShelfMatchItem) -> Unit,
    onClickHistory: (String) -> Unit,
    onDeleteHistory: (SearchKeyword) -> Unit,
    onClearHistory: () -> Unit,
    onTogglePrecisionSearch: () -> Unit,
    onToggleShowReadRecord: () -> Unit,
    onSelectAllScope: () -> Unit,
    onToggleGroupScope: (String) -> Unit,
    onOpenAdvancedScopeDialog: () -> Unit,
    onOpenFilterDialog: () -> Unit,
    onOpenSourceManage: () -> Unit,
    onOpenLog: () -> Unit,
) {
    LegadoExpressiveTheme(amoledPureBlack = uiState.amoledPureBlack) {
        val keyboardController = LocalSoftwareKeyboardController.current
        var activeOverlay by remember { mutableStateOf(SearchOverlayType.None) }

        BackHandler {
            when (
                resolveSearchBackAction(
                    activeOverlay = activeOverlay,
                    isSearching = uiState.isSearching,
                    showInputHelp = uiState.showInputHelp,
                    hasResults = uiState.results.isNotEmpty(),
                )
            ) {
                SearchBackAction.DismissOverlay -> activeOverlay = SearchOverlayType.None
                SearchBackAction.StopSearch -> onStopSearch()
                SearchBackAction.ShowHistory -> onShowHistory()
                SearchBackAction.Exit -> onBack()
            }
        }

        ThumbFirstScaffold(
            hasActiveOverlay = activeOverlay != SearchOverlayType.None,
            onDismissOverlay = { activeOverlay = SearchOverlayType.None },
            bottomContentReserve = 152.dp,
            overlaySlot = {
                when (activeOverlay) {
                    SearchOverlayType.None -> Unit
                    SearchOverlayType.Options -> SearchOptionsSheet(
                        uiState = uiState,
                        onDismiss = { activeOverlay = SearchOverlayType.None },
                        onTogglePrecisionSearch = onTogglePrecisionSearch,
                        onToggleShowReadRecord = onToggleShowReadRecord,
                        onOpenFilterDialog = {
                            activeOverlay = SearchOverlayType.None
                            onOpenFilterDialog()
                        },
                        onOpenSourceManage = {
                            activeOverlay = SearchOverlayType.None
                            onOpenSourceManage()
                        },
                        onOpenLog = {
                            activeOverlay = SearchOverlayType.None
                            onOpenLog()
                        },
                    )

                    SearchOverlayType.Scope -> SearchScopeSheet(
                        uiState = uiState,
                        onDismiss = { activeOverlay = SearchOverlayType.None },
                        onSelectAllScope = {
                            onSelectAllScope()
                            activeOverlay = SearchOverlayType.None
                        },
                        onToggleGroupScope = onToggleGroupScope,
                        onOpenAdvancedScopeDialog = {
                            activeOverlay = SearchOverlayType.None
                            onOpenAdvancedScopeDialog()
                        },
                    )
                }
            },
            bottomBar = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Quick-toggle strip closest to the thumb & IME keyboard
                    SearchQuickFilterRow(
                        uiState = uiState,
                        onTogglePrecisionSearch = onTogglePrecisionSearch,
                        onClickScope = {
                            activeOverlay = if (activeOverlay == SearchOverlayType.Scope) {
                                SearchOverlayType.None
                            } else {
                                SearchOverlayType.Scope
                            }
                        },
                        onClickOptions = {
                            activeOverlay = if (activeOverlay == SearchOverlayType.Options) {
                                SearchOverlayType.None
                            } else {
                                SearchOverlayType.Options
                            }
                        },
                    )

                    ExpressiveBottomActionBar(
                        isLeftHanded = uiState.isLeftHanded,
                        fab = { hubHeight ->
                            val fabIcon = when {
                                uiState.isSearching -> Icons.Rounded.Stop
                                !uiState.isManualStopped && uiState.hasMore && !uiState.showInputHelp -> Icons.Rounded.PlayArrow
                                else -> Icons.Rounded.Search
                            }
                            val fabDesc = when {
                                uiState.isSearching -> stringResource(R.string.stop)
                                !uiState.isManualStopped && uiState.hasMore && !uiState.showInputHelp -> stringResource(R.string.search)
                                else -> stringResource(R.string.search)
                            }
                            ExpressiveHubFab(
                                icon = fabIcon,
                                contentDescription = fabDesc,
                                size = hubHeight,
                                isBusy = uiState.isSearching,
                                isHighlighted = uiState.isSearching,
                                onClick = {
                                    when {
                                        uiState.isSearching -> onStopSearch()
                                        !uiState.isManualStopped && uiState.hasMore && !uiState.showInputHelp -> onLoadMore()
                                        else -> {
                                            keyboardController?.hide()
                                            activeOverlay = SearchOverlayType.None
                                            onSubmitSearch(uiState.query)
                                        }
                                    }
                                },
                            )
                        },
                    ) {
                        val backButton: @Composable () -> Unit = {
                            ExpressiveBottomBackButton(
                                onClick = onBack,
                                contentDescription = stringResource(R.string.back),
                            )
                        }
                        val inputBar: @Composable () -> Unit = {
                            InvertedSearchInputBar(
                                query = uiState.query,
                                onQueryChange = onQueryChange,
                                placeholder = stringResource(R.string.search_book_key),
                                clearContentDescription = stringResource(R.string.clear),
                                onSearch = {
                                    keyboardController?.hide()
                                    activeOverlay = SearchOverlayType.None
                                    onSubmitSearch(uiState.query)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (uiState.isLeftHanded) {
                            inputBar()
                            backButton()
                        } else {
                            backButton()
                            inputBar()
                        }
                    }
                }
            },
        ) { contentPadding ->
            if (uiState.showInputHelp) {
                SearchHistoryAndShelfContent(
                    uiState = uiState,
                    contentPadding = contentPadding,
                    onClickShelfMatch = onClickShelfMatch,
                    onClickHistory = { key ->
                        keyboardController?.hide()
                        onClickHistory(key)
                    },
                    onDeleteHistory = onDeleteHistory,
                    onClearHistory = onClearHistory,
                )
            } else {
                SearchResultsContent(
                    uiState = uiState,
                    contentPadding = contentPadding,
                    onClickBook = onClickBook,
                    onLoadMore = onLoadMore,
                    onShowHistory = onShowHistory,
                )
            }
        }
    }
}

@Composable
private fun SearchQuickFilterRow(
    uiState: SearchExpressiveUiState,
    onTogglePrecisionSearch: () -> Unit,
    onClickScope: () -> Unit,
    onClickOptions: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = uiState.precisionSearch,
            onClick = onTogglePrecisionSearch,
            label = {
                Text(
                    text = stringResource(R.string.precision_search),
                    maxLines = 1,
                )
            },
            leadingIcon = if (uiState.precisionSearch) {
                {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            } else null,
            colors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
            border = null,
        )

        FilterChip(
            selected = !uiState.isAllScope,
            onClick = onClickScope,
            label = {
                Text(
                    text = uiState.scopeDisplay.ifBlank { stringResource(R.string.all_source) },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Source,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            },
            colors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
            border = null,
        )

        FilterChip(
            selected = uiState.activeFilterCount > 0,
            onClick = onClickOptions,
            label = {
                val suffix = if (uiState.activeFilterCount > 0) " (${uiState.activeFilterCount})" else ""
                Text(
                    text = stringResource(R.string.more_menu) + suffix,
                    maxLines = 1,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            },
            colors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
            border = null,
        )

        if (uiState.isSearching && uiState.totalCount > 0) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = "${uiState.searchedCount}/${uiState.totalCount}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun SearchHistoryAndShelfContent(
    uiState: SearchExpressiveUiState,
    contentPadding: PaddingValues,
    onClickShelfMatch: (SearchShelfMatchItem) -> Unit,
    onClickHistory: (String) -> Unit,
    onDeleteHistory: (SearchKeyword) -> Unit,
    onClearHistory: () -> Unit,
) {
    val invertedHistory = remember(uiState.historyKeywords) {
        invertHistoryForThumbReach(uiState.historyKeywords)
    }

    if (uiState.bookshelfMatches.isEmpty() && invertedHistory.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
            contentAlignment = Alignment.BottomCenter,
        ) {
            ExpressiveEmptyState(
                icon = Icons.Rounded.Search,
                title = stringResource(R.string.search_book_key),
                subtitle = uiState.scopeDisplay.ifBlank { stringResource(R.string.all_source) },
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 8.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Bottom),
    ) {
        if (uiState.bookshelfMatches.isNotEmpty()) {
            item(key = "shelf_matches_card") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ExpressiveSectionHeader(title = stringResource(R.string.bookshelf))
                    ExpressiveSectionCard {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            uiState.bookshelfMatches.forEach { shelfBook ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onClickShelfMatch(shelfBook) },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.LibraryBooks,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = shelfBook.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (invertedHistory.isNotEmpty()) {
            item(key = "history_card") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ExpressiveSectionHeader(
                        title = stringResource(R.string.searchHistory),
                        trailing = {
                            TextButton(onClick = onClearHistory) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = stringResource(R.string.clear))
                            }
                        },
                    )
                    ExpressiveSectionCard {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            invertedHistory.forEach { keyword ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .combinedClickable(
                                            onClick = { onClickHistory(keyword.word) },
                                            onLongClick = { onDeleteHistory(keyword) },
                                        ),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.History,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Text(
                                            text = keyword.word,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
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
private fun SearchResultsContent(
    uiState: SearchExpressiveUiState,
    contentPadding: PaddingValues,
    onClickBook: (SearchBookUiItem) -> Unit,
    onLoadMore: () -> Unit,
    onShowHistory: () -> Unit,
) {
    val listState = rememberLazyListState()
    val reachedBottom by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 2
        }
    }

    LaunchedEffect(reachedBottom, uiState.isSearching, uiState.hasMore, uiState.isManualStopped) {
        if (reachedBottom && !uiState.isSearching && uiState.hasMore && !uiState.isManualStopped) {
            onLoadMore()
        }
    }

    if (uiState.results.isEmpty() && !uiState.isSearching) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            ExpressiveEmptyState(
                icon = Icons.Rounded.Search,
                title = stringResource(R.string.empty),
                subtitle = uiState.scopeDisplay.ifBlank { stringResource(R.string.all_source) },
                actionLabel = stringResource(R.string.searchHistory),
                onActionClick = onShowHistory,
            )
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = contentPadding.calculateTopPadding() + 6.dp,
            bottom = contentPadding.calculateBottomPadding() + 8.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(
            items = uiState.results,
            key = { it.id },
        ) { item ->
            SearchResultBookCard(
                item = item,
                onClick = { onClickBook(item) },
            )
        }
    }
}

@Composable
private fun SearchResultBookCard(
    item: SearchBookUiItem,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LegadoBookCoverThumbnail(
                bookName = item.name,
                coverUrl = item.coverUrl,
                sourceOrigin = item.sourceOrigin,
                modifier = Modifier
                    .width(64.dp)
                    .aspectRatio(0.72f)
                    .clip(RoundedCornerShape(12.dp)),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (item.isInBookshelf) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BookmarkAdded,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = stringResource(R.string.bookshelf),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    } else if (item.hasReadRecord) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiary),
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Text(
                            text = "${item.originCount}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }

                if (item.author.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.author_show, item.author),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (item.kinds.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        item.kinds.forEach { kind ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = kind,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }

                if (!item.latestChapter.isNullOrBlank()) {
                    Text(
                        text = item.latestChapter,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (!item.intro.isNullOrBlank()) {
                    Text(
                        text = item.intro,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchOptionsSheet(
    uiState: SearchExpressiveUiState,
    onDismiss: () -> Unit,
    onTogglePrecisionSearch: () -> Unit,
    onToggleShowReadRecord: () -> Unit,
    onOpenFilterDialog: () -> Unit,
    onOpenSourceManage: () -> Unit,
    onOpenLog: () -> Unit,
) {
    SteplessOverlaySheet(
        initialHeight = 310.dp,
        minHeight = 160.dp,
        maxHeight = 460.dp,
        onDismissByDrag = onDismiss,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item(key = "options_card") {
                ExpressiveSectionCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    ExpressiveSwitchRow(
                        title = stringResource(R.string.precision_search),
                        checked = uiState.precisionSearch,
                        onCheckedChange = { onTogglePrecisionSearch() },
                    )
                    ExpressiveItemDivider(startIndent = false)
                    ExpressiveSwitchRow(
                        title = stringResource(R.string.show_search_read_record),
                        checked = uiState.showReadRecord,
                        onCheckedChange = { onToggleShowReadRecord() },
                    )
                    ExpressiveItemDivider(startIndent = false)
                    ExpressiveSettingRow(
                        title = stringResource(R.string.search_result_filter),
                        subtitle = if (uiState.activeFilterCount > 0) {
                            "${uiState.activeFilterCount}"
                        } else null,
                        leadingIcon = Icons.Rounded.FilterList,
                        onClick = onOpenFilterDialog,
                    )
                    ExpressiveItemDivider()
                    ExpressiveSettingRow(
                        title = stringResource(R.string.book_source_manage),
                        leadingIcon = Icons.Rounded.Source,
                        onClick = onOpenSourceManage,
                    )
                    ExpressiveItemDivider()
                    ExpressiveSettingRow(
                        title = stringResource(R.string.log),
                        leadingIcon = Icons.Rounded.Terminal,
                        onClick = onOpenLog,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchScopeSheet(
    uiState: SearchExpressiveUiState,
    onDismiss: () -> Unit,
    onSelectAllScope: () -> Unit,
    onToggleGroupScope: (String) -> Unit,
    onOpenAdvancedScopeDialog: () -> Unit,
) {
    SteplessOverlaySheet(
        initialHeight = 320.dp,
        minHeight = 160.dp,
        maxHeight = 480.dp,
        onDismissByDrag = onDismiss,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item(key = "scope_header") {
                ExpressiveSectionHeader(
                    title = stringResource(R.string.search_scope),
                    trailing = {
                        TextButton(onClick = onOpenAdvancedScopeDialog) {
                            Text(text = stringResource(R.string.more_menu))
                        }
                    },
                )
            }
            item(key = "scope_list") {
                ExpressiveSectionCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    ExpressiveSettingRow(
                        title = stringResource(R.string.all_source),
                        trailing = if (uiState.isAllScope) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else null,
                        onClick = onSelectAllScope,
                    )
                    uiState.availableGroups.forEach { group ->
                        val selected = uiState.selectedScopeNames.contains(group)
                        ExpressiveItemDivider(startIndent = false)
                        ExpressiveSettingRow(
                            title = group,
                            trailing = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            } else null,
                            onClick = { onToggleGroupScope(group) },
                        )
                    }
                }
            }
        }
    }
}
