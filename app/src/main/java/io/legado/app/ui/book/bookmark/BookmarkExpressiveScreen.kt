package io.legado.app.ui.book.bookmark

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.data.entities.Bookmark
import io.legado.app.ui.book.read.compose.ReaderEyeCareTheme
import io.legado.app.ui.compose.components.ExpressiveBottomActionBar
import io.legado.app.ui.compose.components.ExpressiveBottomBackButton
import io.legado.app.ui.compose.components.ExpressiveEmptyState
import io.legado.app.ui.compose.components.ExpressiveHubFab
import io.legado.app.ui.compose.components.ExpressiveItemDivider
import io.legado.app.ui.compose.components.ExpressiveMaxOverlayWidth
import io.legado.app.ui.compose.components.ExpressiveSectionCard
import io.legado.app.ui.compose.components.ExpressiveSectionHeader
import io.legado.app.ui.compose.components.InvertedSearchInputBar
import io.legado.app.ui.compose.components.SteplessOverlaySheet
import io.legado.app.ui.compose.components.ThumbFirstScaffold
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme

@Immutable
data class BookmarkEntryUi(
    val bookmark: Bookmark,
    val originalIndex: Int,
)

@Immutable
data class BookmarkBookGroup(
    val key: String,
    val bookName: String,
    val bookAuthor: String,
    val entries: List<BookmarkEntryUi>,
)

/**
 * Pure helper grouping bookmarks by book identity and filtering by search query.
 */
fun groupAndFilterBookmarks(
    bookmarks: List<Bookmark>,
    query: String,
): List<BookmarkBookGroup> {
    val trimmed = query.trim()
    val filtered = bookmarks.mapIndexedNotNull { index, bookmark ->
        val matches = trimmed.isEmpty() ||
            bookmark.bookName.contains(trimmed, ignoreCase = true) ||
            bookmark.bookAuthor.contains(trimmed, ignoreCase = true) ||
            bookmark.chapterName.contains(trimmed, ignoreCase = true) ||
            bookmark.bookText.contains(trimmed, ignoreCase = true) ||
            bookmark.content.contains(trimmed, ignoreCase = true)
        if (matches) BookmarkEntryUi(bookmark, index) else null
    }
    return filtered
        .groupBy { "${it.bookmark.bookName}\u0000${it.bookmark.bookAuthor}" }
        .map { (key, entries) ->
            val first = entries.first().bookmark
            BookmarkBookGroup(
                key = key,
                bookName = first.bookName,
                bookAuthor = first.bookAuthor,
                entries = entries,
            )
        }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AllBookmarkExpressiveScreen(
    bookmarks: List<Bookmark>,
    amoledPureBlack: Boolean,
    isLeftHanded: Boolean,
    onBack: () -> Unit,
    onExportJson: () -> Unit,
    onExportMarkdown: () -> Unit,
    onBookmarkClick: (Bookmark, Int) -> Unit,
    onBookmarkLongClick: (Bookmark, Int) -> Unit,
) {
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val groups = remember(bookmarks, searchQuery) {
        groupAndFilterBookmarks(bookmarks, searchQuery)
    }

    LegadoExpressiveTheme(amoledPureBlack = amoledPureBlack) {
        ThumbFirstScaffold(
            hasActiveOverlay = searchOpen,
            onDismissOverlay = { searchOpen = false },
            overlaySlot = {
                AnimatedVisibility(
                    visible = searchOpen,
                    enter = fadeIn(tween(150)) + slideInVertically(tween(200)) { it / 3 },
                    exit = fadeOut(tween(120)) + slideOutVertically(tween(150)) { it / 3 },
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 6.dp,
                        shadowElevation = 8.dp,
                    ) {
                        InvertedSearchInputBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = stringResource(R.string.search),
                            clearContentDescription = stringResource(R.string.clear),
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            },
            bottomBar = {
                ExpressiveBottomActionBar(
                    isLeftHanded = isLeftHanded,
                    fab = { hubHeight ->
                        ExpressiveHubFab(
                            icon = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.search),
                            size = hubHeight,
                            isHighlighted = searchOpen || searchQuery.isNotBlank(),
                            onClick = { searchOpen = !searchOpen },
                        )
                    },
                ) {
                    ExpressiveBottomBackButton(
                        onClick = {
                            when {
                                searchOpen -> searchOpen = false
                                searchQuery.isNotBlank() -> searchQuery = ""
                                else -> onBack()
                            }
                        },
                        contentDescription = stringResource(R.string.back),
                    )
                    Text(
                        text = if (searchQuery.isNotBlank()) searchQuery else stringResource(R.string.bookmark),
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
                            .clickable(onClick = onExportJson),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileUpload,
                            contentDescription = stringResource(R.string.export),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onExportMarkdown),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = stringResource(R.string.export_md),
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
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (groups.isEmpty()) {
                        item(key = "empty") {
                            ExpressiveEmptyState(
                                icon = Icons.Rounded.BookmarkBorder,
                                title = stringResource(R.string.empty),
                            )
                        }
                    } else {
                        items(items = groups, key = { it.key }) { group ->
                            Column {
                                val headerTitle = if (group.bookAuthor.isNotBlank()) {
                                    "${group.bookName} · ${group.bookAuthor}"
                                } else {
                                    group.bookName
                                }
                                ExpressiveSectionHeader(title = headerTitle)
                                ExpressiveSectionCard {
                                    group.entries.forEachIndexed { idx, entry ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .combinedClickable(
                                                    onClick = { onBookmarkClick(entry.bookmark, entry.originalIndex) },
                                                    onLongClick = { onBookmarkLongClick(entry.bookmark, entry.originalIndex) },
                                                )
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                        ) {
                                            Text(
                                                text = entry.bookmark.chapterName,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (entry.bookmark.bookText.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = entry.bookmark.bookText,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 3,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            if (entry.bookmark.content.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = entry.bookmark.content,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 3,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        if (idx < group.entries.lastIndex) {
                                            ExpressiveItemDivider(startIndent = false)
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
}

@Composable
fun BookmarkEditOverlaySheet(
    chapterName: String,
    initialBookText: String,
    initialContent: String,
    canDelete: Boolean,
    useEyeCareTheme: Boolean,
    isDarkTheme: Boolean,
    amoledPureBlack: Boolean,
    onSave: (bookText: String, content: String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val contentBlock: @Composable () -> Unit = {
        var bookText by remember(initialBookText) { mutableStateOf(initialBookText) }
        var noteText by remember(initialContent) { mutableStateOf(initialContent) }

        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { onDismiss() })
                    },
            )
            SteplessOverlaySheet(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = ExpressiveMaxOverlayWidth)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                initialHeight = 360.dp,
                minHeight = 240.dp,
                maxHeight = 520.dp,
                applySystemAndImeInsets = true,
                onDismissByDrag = onDismiss,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = chapterName.ifBlank { stringResource(R.string.bookmark) },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    OutlinedTextField(
                        value = bookText,
                        onValueChange = { bookText = it },
                        label = { Text(stringResource(R.string.content)) },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 4,
                    )
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text(stringResource(R.string.note_content)) },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 4,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (canDelete) {
                        TextButton(onClick = onDelete) {
                            Text(
                                text = stringResource(R.string.delete),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.cancel))
                        }
                        Button(onClick = { onSave(bookText, noteText) }) {
                            Text(stringResource(R.string.ok))
                        }
                    }
                }
            }
        }
    }

    if (useEyeCareTheme) {
        ReaderEyeCareTheme(darkTheme = isDarkTheme, content = contentBlock)
    } else {
        LegadoExpressiveTheme(amoledPureBlack = amoledPureBlack, content = contentBlock)
    }
}
