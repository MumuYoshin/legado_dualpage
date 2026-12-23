package io.legado.app.ui.main.explore

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Source
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.data.entities.BookSourcePart
import io.legado.app.data.entities.rule.ExploreKind
import io.legado.app.ui.compose.components.ExpressiveBottomActionBar
import io.legado.app.ui.compose.components.ExpressiveEmptyState
import io.legado.app.ui.compose.components.ExpressiveHubFab
import io.legado.app.ui.compose.components.ExpressiveItemDivider
import io.legado.app.ui.compose.components.ExpressiveSectionCard
import io.legado.app.ui.compose.components.ExpressiveSectionHeader
import io.legado.app.ui.compose.components.ExpressiveSettingRow
import io.legado.app.ui.compose.components.InvertedSearchInputBar
import io.legado.app.ui.compose.components.SteplessOverlaySheet
import io.legado.app.ui.compose.components.ThumbFirstScaffold
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ExploreExpressiveScreen(
    uiState: ExploreExpressiveUiState,
    onSearchQueryChange: (String) -> Unit,
    onSelectGroup: (String?) -> Unit,
    onToggleExpandSource: (BookSourcePart) -> Unit,
    onOpenExplore: (sourceUrl: String, title: String, exploreUrl: String?) -> Unit,
    onRefreshSourceKinds: (BookSourcePart) -> Unit,
    onTopSource: (BookSourcePart) -> Unit,
    onEditSource: (String) -> Unit,
    onSearchInSource: (BookSourcePart) -> Unit,
    onDeleteSource: (BookSourcePart) -> Unit,
    onOpenSourceManage: () -> Unit,
) {
    LegadoExpressiveTheme(amoledPureBlack = uiState.amoledPureBlack) {
        var activeOverlay by remember { mutableStateOf(ExploreOverlayType.None) }
        var actionTargetSource by remember { mutableStateOf<BookSourcePart?>(null) }
        val listState = rememberLazyListState()

        LaunchedEffect(uiState.scrollToTopSignal) {
            if (uiState.scrollToTopSignal > 0) {
                listState.animateScrollToItem(0)
            }
        }

        val backAction = resolveExploreBackAction(
            activeOverlay = activeOverlay,
            searchQuery = uiState.searchQuery,
            selectedGroup = uiState.selectedGroup,
            expandedSourceUrl = uiState.expandedSourceUrl,
        )
        BackHandler(enabled = backAction != ExploreBackAction.PassThrough) {
            when (backAction) {
                ExploreBackAction.DismissOverlay -> {
                    activeOverlay = ExploreOverlayType.None
                    actionTargetSource = null
                }
                ExploreBackAction.ClearSearchOrGroup -> {
                    onSearchQueryChange("")
                    onSelectGroup(null)
                }
                ExploreBackAction.CollapseExpanded -> {
                    uiState.sources.firstOrNull { it.bookSourceUrl == uiState.expandedSourceUrl }
                        ?.let(onToggleExpandSource)
                }
                ExploreBackAction.PassThrough -> Unit
            }
        }

        val mainNavClearance = io.legado.app.ui.compose.components.rememberExpressiveBottomHubHeight() + 12.dp

        ThumbFirstScaffold(
            hasActiveOverlay = activeOverlay != ExploreOverlayType.None,
            onDismissOverlay = {
                activeOverlay = ExploreOverlayType.None
                actionTargetSource = null
            },
            bottomContentReserve = 176.dp,
            overlaySlot = {
                when (activeOverlay) {
                    ExploreOverlayType.None -> Unit
                    ExploreOverlayType.Groups -> ExploreGroupsSheet(
                        groups = uiState.groups,
                        selectedGroup = uiState.selectedGroup,
                        onDismiss = { activeOverlay = ExploreOverlayType.None },
                        onSelectGroup = { group ->
                            onSelectGroup(group)
                            activeOverlay = ExploreOverlayType.None
                        },
                        onOpenSourceManage = {
                            activeOverlay = ExploreOverlayType.None
                            onOpenSourceManage()
                        },
                    )

                    ExploreOverlayType.SourceActions -> {
                        val target = actionTargetSource
                        if (target != null) {
                            ExploreSourceActionsSheet(
                                source = target,
                                onDismiss = {
                                    activeOverlay = ExploreOverlayType.None
                                    actionTargetSource = null
                                },
                                onRefresh = {
                                    activeOverlay = ExploreOverlayType.None
                                    onRefreshSourceKinds(target)
                                },
                                onSearch = {
                                    activeOverlay = ExploreOverlayType.None
                                    onSearchInSource(target)
                                },
                                onToTop = {
                                    activeOverlay = ExploreOverlayType.None
                                    onTopSource(target)
                                },
                                onEdit = {
                                    activeOverlay = ExploreOverlayType.None
                                    onEditSource(target.bookSourceUrl)
                                },
                                onDelete = {
                                    activeOverlay = ExploreOverlayType.None
                                    onDeleteSource(target)
                                },
                            )
                        }
                    }
                }
            },
            bottomBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ExpressiveBottomActionBar(
                        isLeftHanded = uiState.isLeftHanded,
                        fab = { hubHeight ->
                            ExpressiveHubFab(
                                icon = Icons.Rounded.FilterList,
                                contentDescription = stringResource(R.string.group),
                                size = hubHeight,
                                isHighlighted = uiState.selectedGroup != null || activeOverlay == ExploreOverlayType.Groups,
                                onClick = {
                                    activeOverlay = if (activeOverlay == ExploreOverlayType.Groups) {
                                        ExploreOverlayType.None
                                    } else {
                                        ExploreOverlayType.Groups
                                    }
                                },
                            )
                        },
                    ) {
                        InvertedSearchInputBar(
                            query = uiState.searchQuery,
                            onQueryChange = onSearchQueryChange,
                            placeholder = uiState.selectedGroup?.let {
                                "${stringResource(R.string.screen_find)} · $it"
                            } ?: stringResource(R.string.screen_find),
                            clearContentDescription = stringResource(R.string.clear),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(mainNavClearance))
                }
            },
        ) { contentPadding ->
            if (uiState.sources.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    ExpressiveEmptyState(
                        icon = Icons.Rounded.Explore,
                        title = stringResource(R.string.find_empty),
                        actionLabel = stringResource(R.string.book_source_manage),
                        onActionClick = onOpenSourceManage,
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
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                uiState.sources.forEach { source ->
                    val isExpanded = uiState.expandedSourceUrl == source.bookSourceUrl
                    val isLoading = uiState.loadingSourceUrl == source.bookSourceUrl
                    val kinds = uiState.loadedKinds[source.bookSourceUrl].orEmpty()

                    item(key = "src_${source.bookSourceUrl}") {
                        ExploreSourceHeaderCard(
                            source = source,
                            isExpanded = isExpanded,
                            isLoading = isLoading,
                            onToggleExpand = { onToggleExpandSource(source) },
                            onOpenActions = {
                                actionTargetSource = source
                                activeOverlay = ExploreOverlayType.SourceActions
                            },
                        )
                    }

                    if (isExpanded && !isLoading && kinds.isNotEmpty()) {
                        val rows = chunkExploreKindsForRows(kinds, columnsPerRow = 3)
                        itemsIndexed(
                            items = rows,
                            key = { rowIndex, _ -> "kinds_${source.bookSourceUrl}_$rowIndex" },
                        ) { _, rowKinds ->
                            ExploreKindRow(
                                rowKinds = rowKinds,
                                onClickKind = { kind ->
                                    onOpenExplore(source.bookSourceUrl, kind.title, kind.url)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExploreSourceHeaderCard(
    source: BookSourcePart,
    isExpanded: Boolean,
    isLoading: Boolean,
    onToggleExpand: () -> Unit,
    onOpenActions: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(
                onClick = onToggleExpand,
                onLongClick = onOpenActions,
            ),
        shape = RoundedCornerShape(18.dp),
        color = if (isExpanded) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        tonalElevation = if (isExpanded) 2.dp else 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = source.bookSourceName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val groupText = source.bookSourceGroup?.takeIf { it.isNotBlank() }
                if (groupText != null) {
                    Text(
                        text = groupText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }

            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .size(18.dp),
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenActions),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.more_menu),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun ExploreKindRow(
    rowKinds: List<ExploreKind>,
    onClickKind: (ExploreKind) -> Unit,
) {
    if (rowKinds.size == 1 && rowKinds.first().url.isNullOrBlank()) {
        val header = rowKinds.first()
        Text(
            text = header.title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
        return
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rowKinds.forEach { kind ->
            val clickable = !kind.url.isNullOrBlank()
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .then(if (clickable) Modifier.clickable { onClickKind(kind) } else Modifier),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    text = kind.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun ExploreGroupsSheet(
    groups: List<String>,
    selectedGroup: String?,
    onDismiss: () -> Unit,
    onSelectGroup: (String?) -> Unit,
    onOpenSourceManage: () -> Unit,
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
            item(key = "groups_header") {
                ExpressiveSectionHeader(
                    title = stringResource(R.string.group),
                    trailing = {
                        TextButton(onClick = onOpenSourceManage) {
                            Icon(
                                imageVector = Icons.Rounded.Source,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = stringResource(R.string.book_source_manage))
                        }
                    },
                )
            }
            item(key = "groups_card") {
                ExpressiveSectionCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    ExpressiveSettingRow(
                        title = stringResource(R.string.all_source),
                        trailing = if (selectedGroup == null) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else null,
                        onClick = { onSelectGroup(null) },
                    )
                    groups.forEach { group ->
                        ExpressiveItemDivider(startIndent = false)
                        ExpressiveSettingRow(
                            title = group,
                            trailing = if (selectedGroup == group) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            } else null,
                            onClick = { onSelectGroup(group) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreSourceActionsSheet(
    source: BookSourcePart,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onSearch: () -> Unit,
    onToTop: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    SteplessOverlaySheet(
        initialHeight = 320.dp,
        minHeight = 180.dp,
        maxHeight = 420.dp,
        onDismissByDrag = onDismiss,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item(key = "action_header") {
                ExpressiveSectionHeader(title = source.bookSourceName)
            }
            item(key = "action_list") {
                ExpressiveSectionCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    ExpressiveSettingRow(
                        title = stringResource(R.string.refresh),
                        leadingIcon = Icons.Rounded.Refresh,
                        onClick = onRefresh,
                    )
                    ExpressiveItemDivider()
                    ExpressiveSettingRow(
                        title = stringResource(R.string.search),
                        leadingIcon = Icons.Rounded.Search,
                        onClick = onSearch,
                    )
                    ExpressiveItemDivider()
                    ExpressiveSettingRow(
                        title = stringResource(R.string.to_top),
                        leadingIcon = Icons.Rounded.VerticalAlignTop,
                        onClick = onToTop,
                    )
                    ExpressiveItemDivider()
                    ExpressiveSettingRow(
                        title = stringResource(R.string.edit),
                        leadingIcon = Icons.Rounded.Edit,
                        onClick = onEdit,
                    )
                    ExpressiveItemDivider()
                    ExpressiveSettingRow(
                        title = stringResource(R.string.delete),
                        leadingIcon = Icons.Rounded.DeleteOutline,
                        leadingIconTint = MaterialTheme.colorScheme.error,
                        onClick = onDelete,
                    )
                }
            }
        }
    }
}
