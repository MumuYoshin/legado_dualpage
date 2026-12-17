package io.legado.app.ui.book.searchContent

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.ui.book.read.compose.ReaderEyeCareTheme
import io.legado.app.ui.compose.components.ExpressiveBottomActionBar
import io.legado.app.ui.compose.components.ExpressiveBottomBackButton
import io.legado.app.ui.compose.components.ExpressiveEmptyState
import io.legado.app.ui.compose.components.ExpressiveHubFab
import io.legado.app.ui.compose.components.InvertedSearchInputBar
import io.legado.app.ui.compose.components.ThumbFirstScaffold
import kotlinx.coroutines.launch

/**
 * Reader-layer full-text content search screen.
 *
 * Strictly wrapped in [ReaderEyeCareTheme] (decoupled from Android Dynamic Color per
 * `legado-thumb-first-spec` Section 1.2) with bottom-anchored search input, regex/replace/scope
 * quick toggles, and virtualized highlighted results.
 */
@Composable
internal fun SearchContentExpressiveScreen(
    uiState: SearchContentExpressiveUiState,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onStopSearch: () -> Unit,
    onToggleReplace: () -> Unit,
    onToggleRegex: () -> Unit,
    onSelectScope: (ContentSearchScope) -> Unit,
    onClickResult: (SearchResult, Int) -> Unit,
) {
    ReaderEyeCareTheme(darkTheme = uiState.isDarkTheme) {
        val keyboardController = LocalSoftwareKeyboardController.current
        val listState = rememberLazyListState()
        val scope = rememberCoroutineScope()

        LaunchedEffect(uiState.initialScrollIndex, uiState.results.size) {
            val target = uiState.initialScrollIndex
            if (target > 0 && target < uiState.results.size) {
                listState.scrollToItem(target)
            }
        }

        BackHandler {
            when (resolveContentSearchBackAction(uiState.isSearching)) {
                ContentSearchBackAction.StopSearch -> onStopSearch()
                ContentSearchBackAction.Exit -> onBack()
            }
        }

        ThumbFirstScaffold(
            bottomContentReserve = 148.dp,
            bottomBar = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ContentSearchControlsRow(
                        uiState = uiState,
                        onToggleReplace = onToggleReplace,
                        onToggleRegex = onToggleRegex,
                        onSelectScope = onSelectScope,
                        onScrollTop = {
                            if (uiState.results.isNotEmpty()) {
                                scope.launch { listState.animateScrollToItem(0) }
                            }
                        },
                        onScrollBottom = {
                            if (uiState.results.isNotEmpty()) {
                                scope.launch { listState.animateScrollToItem(uiState.results.lastIndex) }
                            }
                        },
                    )

                    ExpressiveBottomActionBar(
                        isLeftHanded = uiState.isLeftHanded,
                        fab = { hubHeight ->
                            ExpressiveHubFab(
                                icon = if (uiState.isSearching) Icons.Rounded.Stop else Icons.Rounded.Search,
                                contentDescription = if (uiState.isSearching) {
                                    stringResource(R.string.stop)
                                } else {
                                    stringResource(R.string.search)
                                },
                                size = hubHeight,
                                isBusy = uiState.isSearching,
                                isHighlighted = uiState.isSearching,
                                onClick = {
                                    if (uiState.isSearching) {
                                        onStopSearch()
                                    } else {
                                        keyboardController?.hide()
                                        onSubmitSearch(uiState.query)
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
                                placeholder = stringResource(R.string.search),
                                clearContentDescription = stringResource(R.string.clear),
                                onSearch = {
                                    keyboardController?.hide()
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
            if (uiState.results.isEmpty() && !uiState.isSearching) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    ExpressiveEmptyState(
                        icon = Icons.Rounded.Search,
                        title = uiState.statusMessage ?: stringResource(R.string.search),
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
                itemsIndexed(
                    items = uiState.results,
                    key = { index, item -> "${item.chapterIndex}_${item.queryIndexInChapter}_$index" },
                ) { index, result ->
                    ContentSearchResultCard(
                        result = result,
                        onClick = { onClickResult(result, index) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ContentSearchControlsRow(
    uiState: SearchContentExpressiveUiState,
    onToggleReplace: () -> Unit,
    onToggleRegex: () -> Unit,
    onSelectScope: (ContentSearchScope) -> Unit,
    onScrollTop: () -> Unit,
    onScrollBottom: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Text(
                text = "${stringResource(R.string.search_content_size)}: ${uiState.results.size}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            )
        }

        FilterChip(
            selected = uiState.regexEnabled,
            onClick = onToggleRegex,
            label = { Text(text = stringResource(R.string.regex), maxLines = 1) },
            leadingIcon = if (uiState.regexEnabled) {
                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
            } else null,
            colors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
            border = null,
        )

        FilterChip(
            selected = uiState.replaceEnabled,
            onClick = onToggleReplace,
            label = { Text(text = stringResource(R.string.replace), maxLines = 1) },
            leadingIcon = if (uiState.replaceEnabled) {
                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
            } else null,
            colors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
            border = null,
        )

        listOf(
            ContentSearchScope.ALL to R.string.content_search_scope_all,
            ContentSearchScope.DOWN to R.string.content_search_scope_down,
            ContentSearchScope.UP to R.string.content_search_scope_up,
        ).forEach { (scopeOption, labelRes) ->
            FilterChip(
                selected = uiState.scope == scopeOption,
                onClick = { onSelectScope(scopeOption) },
                label = { Text(text = stringResource(labelRes), maxLines = 1) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                border = null,
            )
        }

        if (uiState.results.isNotEmpty()) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onScrollTop),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onScrollBottom),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ContentSearchResultCard(
    result: SearchResult,
    onClick: () -> Unit,
) {
    val highlightColor = MaterialTheme.colorScheme.primary
    val highlightBg = MaterialTheme.colorScheme.primaryContainer
    val matchRange = remember(result.resultText, result.query, result.isRegex) {
        findContentMatchRange(result.resultText, result.query, result.isRegex)
    }
    val annotatedSnippet = remember(result.resultText, matchRange, highlightColor, highlightBg) {
        buildAnnotatedString {
            if (matchRange != null) {
                append(result.resultText.substring(0, matchRange.first))
                withStyle(
                    SpanStyle(
                        color = highlightColor,
                        background = highlightBg,
                        fontWeight = FontWeight.SemiBold,
                    ),
                ) {
                    append(result.resultText.substring(matchRange.first, matchRange.last + 1))
                }
                append(result.resultText.substring(matchRange.last + 1))
            } else {
                append(result.resultText)
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (result.chapterTitle.isNotBlank()) {
                Text(
                    text = result.chapterTitle,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = annotatedSnippet,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
