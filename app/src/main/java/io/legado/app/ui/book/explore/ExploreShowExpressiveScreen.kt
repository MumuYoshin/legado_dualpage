package io.legado.app.ui.book.explore

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.FilledTonalButton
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
import io.legado.app.ui.compose.components.ExpressiveSectionCard
import io.legado.app.ui.compose.components.ExpressiveSectionHeader
import io.legado.app.ui.compose.components.ExpressiveSettingRow
import io.legado.app.ui.compose.components.ExpressiveSwitchRow
import io.legado.app.ui.compose.components.SteplessOverlaySheet
import io.legado.app.ui.compose.components.ThumbFirstScaffold
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme
import io.legado.app.ui.main.bookshelf.style3.cover.LegadoBookCoverThumbnail

@Composable
internal fun ExploreShowExpressiveScreen(
    uiState: ExploreShowExpressiveUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onLoadPreviousPage: () -> Unit,
    onClickBook: (ExploreShowBookUiItem) -> Unit,
    onSelectCategory: (ExploreCategory) -> Unit,
    onOpenPagePicker: () -> Unit,
    onToggleShowCategories: () -> Unit,
    onToggleShowReadRecord: () -> Unit,
    onAddLoadedBooksToShelf: () -> Unit,
) {
    LegadoExpressiveTheme(amoledPureBlack = uiState.amoledPureBlack) {
        var activeOverlay by remember { mutableStateOf(ExploreShowOverlayType.None) }
        val listState = rememberLazyListState()

        val reachedBottom by remember {
            derivedStateOf {
                val total = listState.layoutInfo.totalItemsCount
                val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                total > 0 && lastVisible >= total - 2
            }
        }

        LaunchedEffect(reachedBottom, uiState.isLoading, uiState.hasMore, uiState.errorMessage) {
            if (reachedBottom && !uiState.isLoading && uiState.hasMore && uiState.errorMessage == null) {
                onLoadMore()
            }
        }

        BackHandler {
            when (resolveExploreShowBackAction(activeOverlay)) {
                ExploreShowBackAction.DismissOverlay -> activeOverlay = ExploreShowOverlayType.None
                ExploreShowBackAction.Exit -> onBack()
            }
        }

        ThumbFirstScaffold(
            hasActiveOverlay = activeOverlay != ExploreShowOverlayType.None,
            onDismissOverlay = { activeOverlay = ExploreShowOverlayType.None },
            bottomContentReserve = 96.dp,
            overlaySlot = {
                when (activeOverlay) {
                    ExploreShowOverlayType.None -> Unit
                    ExploreShowOverlayType.Categories -> ExploreShowCategoriesSheet(
                        categories = uiState.categories,
                        selected = uiState.selectedCategory,
                        onDismiss = { activeOverlay = ExploreShowOverlayType.None },
                        onSelect = { category ->
                            activeOverlay = ExploreShowOverlayType.None
                            onSelectCategory(category)
                        },
                    )

                    ExploreShowOverlayType.Options -> ExploreShowOptionsSheet(
                        uiState = uiState,
                        onDismiss = { activeOverlay = ExploreShowOverlayType.None },
                        onToggleShowCategories = onToggleShowCategories,
                        onToggleShowReadRecord = onToggleShowReadRecord,
                        onAddLoadedBooksToShelf = {
                            activeOverlay = ExploreShowOverlayType.None
                            onAddLoadedBooksToShelf()
                        },
                    )
                }
            },
            bottomBar = {
                ExpressiveBottomActionBar(
                    isLeftHanded = uiState.isLeftHanded,
                    fab = { hubHeight ->
                        ExpressiveHubFab(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.refresh),
                            size = hubHeight,
                            isBusy = uiState.isLoading,
                            onClick = onRefresh,
                        )
                    },
                ) {
                    val backButton: @Composable () -> Unit = {
                        ExpressiveBottomBackButton(
                            onClick = onBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                    val titleAndPage: @Composable () -> Unit = {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable(onClick = onOpenPagePicker)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = uiState.title.ifBlank { stringResource(R.string.discovery) },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            ) {
                                Text(
                                    text = stringResource(R.string.menu_page, uiState.currentPage),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                    val categoryButton: @Composable () -> Unit = {
                        if (uiState.isDiscoveryEntry && uiState.categories.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        activeOverlay = if (activeOverlay == ExploreShowOverlayType.Categories) {
                                            ExploreShowOverlayType.None
                                        } else {
                                            ExploreShowOverlayType.Categories
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Category,
                                    contentDescription = stringResource(R.string.show_explore_categories),
                                    tint = if (activeOverlay == ExploreShowOverlayType.Categories) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                    val optionsButton: @Composable () -> Unit = {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable {
                                    activeOverlay = if (activeOverlay == ExploreShowOverlayType.Options) {
                                        ExploreShowOverlayType.None
                                    } else {
                                        ExploreShowOverlayType.Options
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = stringResource(R.string.more_menu),
                                tint = if (activeOverlay == ExploreShowOverlayType.Options) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    if (uiState.isLeftHanded) {
                        optionsButton()
                        categoryButton()
                        titleAndPage()
                        backButton()
                    } else {
                        backButton()
                        titleAndPage()
                        categoryButton()
                        optionsButton()
                    }
                }
            },
        ) { contentPadding ->
            if (uiState.books.isEmpty() && !uiState.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    ExpressiveEmptyState(
                        icon = Icons.Rounded.Explore,
                        title = uiState.errorMessage ?: stringResource(R.string.empty),
                        actionLabel = stringResource(R.string.refresh),
                        onActionClick = onRefresh,
                    )
                }
                return@ThumbFirstScaffold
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
                if (uiState.firstPage > 1) {
                    item(key = "load_prev_page") {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            FilledTonalButton(
                                onClick = onLoadPreviousPage,
                                enabled = !uiState.isLoading,
                            ) {
                                Text(text = stringResource(R.string.menu_page, uiState.firstPage - 1))
                            }
                        }
                    }
                }

                items(
                    items = uiState.books,
                    key = { it.id },
                ) { item ->
                    ExploreShowBookCard(
                        item = item,
                        onClick = { onClickBook(item) },
                    )
                }

                if (uiState.errorMessage != null && uiState.books.isNotEmpty()) {
                    item(key = "error_footer") {
                        ExpressiveSectionCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = uiState.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                TextButton(onClick = onLoadMore) {
                                    Text(text = stringResource(R.string.refresh))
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
private fun ExploreShowBookCard(
    item: ExploreShowBookUiItem,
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
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
private fun ExploreShowCategoriesSheet(
    categories: List<ExploreCategory>,
    selected: ExploreCategory?,
    onDismiss: () -> Unit,
    onSelect: (ExploreCategory) -> Unit,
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
            item(key = "cat_header") {
                ExpressiveSectionHeader(title = stringResource(R.string.show_explore_categories))
            }
            item(key = "cat_card") {
                ExpressiveSectionCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    categories.forEachIndexed { index, category ->
                        if (index > 0) ExpressiveItemDivider(startIndent = false)
                        ExpressiveSettingRow(
                            title = category.title,
                            trailing = if (category == selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            } else null,
                            onClick = { onSelect(category) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreShowOptionsSheet(
    uiState: ExploreShowExpressiveUiState,
    onDismiss: () -> Unit,
    onToggleShowCategories: () -> Unit,
    onToggleShowReadRecord: () -> Unit,
    onAddLoadedBooksToShelf: () -> Unit,
) {
    SteplessOverlaySheet(
        initialHeight = 260.dp,
        minHeight = 160.dp,
        maxHeight = 380.dp,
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
                    if (uiState.isDiscoveryEntry) {
                        ExpressiveSwitchRow(
                            title = stringResource(R.string.show_explore_categories),
                            checked = uiState.showExploreCategories,
                            onCheckedChange = { onToggleShowCategories() },
                        )
                        ExpressiveItemDivider(startIndent = false)
                    }
                    ExpressiveSwitchRow(
                        title = stringResource(R.string.show_search_read_record),
                        checked = uiState.showReadRecord,
                        onCheckedChange = { onToggleShowReadRecord() },
                    )
                    ExpressiveItemDivider(startIndent = false)
                    ExpressiveSettingRow(
                        title = stringResource(R.string.add_loaded_books_to_bookshelf),
                        leadingIcon = Icons.Rounded.LibraryAdd,
                        enabled = !uiState.addBooksBusy,
                        onClick = onAddLoadedBooksToShelf,
                    )
                }
            }
        }
    }
}
