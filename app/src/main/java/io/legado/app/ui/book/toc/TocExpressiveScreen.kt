package io.legado.app.ui.book.toc

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookHighlight
import io.legado.app.data.entities.Bookmark
import io.legado.app.ui.compose.components.ThumbFirstScaffold
import kotlinx.coroutines.launch

/**
 * Pure-Compose 3-tab TOC / Bookmark / Highlight screen for [TocActivity],
 * replacing legacy XML `ViewPager`, `TabLayout`, and `RecyclerView` fragments.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TocExpressiveScreen(
    barState: TocExpressiveState,
    durChapterIndex: Int,
    chapters: List<BookChapter>,
    bookmarks: List<Bookmark>,
    highlights: List<BookHighlight>,
    onBack: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleReverse: () -> Unit,
    onOpenTxtTocRule: () -> Unit,
    onClickChapter: (BookChapter) -> Unit,
    onClickBookmark: (Bookmark) -> Unit,
    onLongClickBookmark: (Bookmark, Int) -> Unit,
    onClickHighlight: (BookHighlight) -> Unit,
    modifier: Modifier = Modifier,
) {
    val query = barState.searchQuery.trim()
    val displayChapters = run {
        val base = if (barState.isReversed) chapters.asReversed() else chapters
        if (query.isBlank()) base else base.filter { it.title.contains(query, ignoreCase = true) }
    }
    val displayBookmarks = if (query.isBlank()) {
        bookmarks
    } else {
        bookmarks.filter {
            it.chapterName.contains(query, ignoreCase = true) ||
                it.bookText.contains(query, ignoreCase = true) ||
                it.content.contains(query, ignoreCase = true)
        }
    }
    val displayHighlights = if (query.isBlank()) {
        highlights
    } else {
        highlights.filter {
            it.chapterName.contains(query, ignoreCase = true) ||
                it.bookText.contains(query, ignoreCase = true) ||
                it.note.contains(query, ignoreCase = true)
        }
    }

    val chapterListState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(chapters.size, durChapterIndex, barState.isReversed) {
        if (barState.selectedTab == 0 && query.isBlank() && displayChapters.isNotEmpty()) {
            val pos = displayChapters.indexOfFirst { it.index == durChapterIndex }
            if (pos >= 0) {
                chapterListState.scrollToItem((pos - 2).coerceAtLeast(0))
            }
        }
    }

    ThumbFirstScaffold(
        modifier = modifier,
        bottomContentReserve = if (barState.isSearchExpanded) 156.dp else 96.dp,
        overlaySlot = {
            if (barState.selectedTab == 0 && displayChapters.isNotEmpty()) {
                val curPos = displayChapters.indexOfFirst { it.index == durChapterIndex }
                if (curPos >= 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Surface(
                            onClick = {
                                scope.launch {
                                    chapterListState.animateScrollToItem((curPos - 2).coerceAtLeast(0))
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            tonalElevation = 2.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MyLocation,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.chapter_list),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            TocExpressiveBar(
                state = barState,
                onBack = onBack,
                onSelectTab = onSelectTab,
                onToggleSearch = onToggleSearch,
                onSearchQueryChange = onSearchQueryChange,
                onToggleReverse = onToggleReverse,
                onOpenTxtTocRule = onOpenTxtTocRule,
            )
        },
    ) { contentPadding ->
        val listPadding = PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = contentPadding.calculateTopPadding() + 4.dp,
            bottom = contentPadding.calculateBottomPadding() + 8.dp,
        )

        when (barState.selectedTab) {
            0 -> {
                if (displayChapters.isEmpty()) {
                    TocEmptyBox(contentPadding)
                } else {
                    LazyColumn(
                        state = chapterListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = listPadding,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(displayChapters, key = { "${it.index}_${it.url}" }) { chapter ->
                            val isCurrent = chapter.index == durChapterIndex
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onClickChapter(chapter) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isCurrent) {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                tonalElevation = if (isCurrent) 2.dp else 0.dp,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = chapter.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                        ),
                                        color = if (isCurrent) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (!chapter.tag.isNullOrBlank()) {
                                        Text(
                                            text = chapter.tag.orEmpty(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                if (displayBookmarks.isEmpty()) {
                    TocEmptyBox(contentPadding)
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = listPadding,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(displayBookmarks.indices.toList(), key = { idx -> displayBookmarks[idx].time }) { idx ->
                            val bm = displayBookmarks[idx]
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .combinedClickable(
                                        onClick = { onClickBookmark(bm) },
                                        onLongClick = { onLongClickBookmark(bm, idx) },
                                    ),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Bookmark,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = bm.chapterName,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (bm.bookText.isNotBlank()) {
                                        Text(
                                            text = bm.bookText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (bm.content.isNotBlank()) {
                                        Text(
                                            text = bm.content,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                if (displayHighlights.isEmpty()) {
                    TocEmptyBox(contentPadding)
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = listPadding,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(displayHighlights, key = { it.time }) { hl ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onClickHighlight(hl) },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.BorderColor,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = hl.chapterName,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (hl.bookText.isNotBlank()) {
                                        Text(
                                            text = hl.bookText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (hl.note.isNotBlank()) {
                                        Text(
                                            text = hl.note,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 2,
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
private fun TocEmptyBox(contentPadding: PaddingValues) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
