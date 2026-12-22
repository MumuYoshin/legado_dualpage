package io.legado.app.ui.book.source.debug

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.ui.compose.components.ExpressiveBottomActionBar
import io.legado.app.ui.compose.components.ExpressiveHubFab
import io.legado.app.ui.compose.components.ExpressiveMaxOverlayWidth
import io.legado.app.ui.compose.components.InvertedSearchInputBar
import io.legado.app.ui.compose.components.SteplessOverlaySheet

enum class DebugLogFilter {
    ALL,
    ERRORS,
    URLS,
}

data class BookSourceDebugExpressiveState(
    val query: String = "",
    val logFilter: DebugLogFilter = DebugLogFilter.ALL,
    val logFilterQuery: String = "",
    val isLoading: Boolean = false,
    val isFilterBarOpen: Boolean = false,
    val isHtmlSheetOpen: Boolean = false,
    val quickCheckWord: String = "我的",
    val quickExploreUrl: String? = null,
    val isLeftHanded: Boolean = false,
    val amoledPureBlack: Boolean = false,
) {
    val hasActiveOverlay: Boolean get() = isHtmlSheetOpen || isFilterBarOpen
}

/**
 * Pure log filter and onion-layer back navigation helpers for [BookSourceDebugActivity] (`Tier 5.3b`).
 */
object BookSourceDebugExpressiveReducer {

    fun filterLogs(
        logs: List<String>,
        filter: DebugLogFilter,
        keyword: String = "",
    ): List<String> {
        val byCategory = when (filter) {
            DebugLogFilter.ALL -> logs
            DebugLogFilter.ERRORS -> logs.filter { line ->
                line.contains("error", ignoreCase = true) ||
                    line.contains("失败") ||
                    line.contains("错误") ||
                    line.contains("异常") ||
                    line.contains("⇒ 0")
            }
            DebugLogFilter.URLS -> logs.filter { line ->
                line.contains("http://", ignoreCase = true) ||
                    line.contains("https://", ignoreCase = true) ||
                    line.contains("⇒")
            }
        }
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) return byCategory
        return byCategory.filter { it.contains(trimmed, ignoreCase = true) }
    }

    fun applyPrefix(query: String, prefix: String): String {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return prefix
        return if (trimmed.startsWith(prefix)) trimmed else "$prefix$trimmed"
    }

    fun dismissTopLayer(state: BookSourceDebugExpressiveState): BookSourceDebugExpressiveState = when {
        state.isHtmlSheetOpen -> state.copy(isHtmlSheetOpen = false)
        state.isFilterBarOpen -> state.copy(isFilterBarOpen = false)
        state.logFilter != DebugLogFilter.ALL || state.logFilterQuery.isNotEmpty() ->
            state.copy(logFilter = DebugLogFilter.ALL, logFilterQuery = "")
        else -> state
    }
}

data class BookSourceDebugExpressiveActions(
    val onBack: () -> Unit,
    val onQueryChange: (String) -> Unit,
    val onRunDebug: (String) -> Unit,
    val onSelectFilter: (DebugLogFilter) -> Unit,
    val onToggleFilterBar: () -> Unit,
    val onToggleHtmlSheet: () -> Unit,
    val onScanQr: () -> Unit,
    val onShowSearchSrc: () -> Unit,
    val onShowBookSrc: () -> Unit,
    val onShowTocSrc: () -> Unit,
    val onShowContentSrc: () -> Unit,
    val onRefreshExplore: () -> Unit,
    val onShowHelp: () -> Unit,
)

/**
 * Bottom-anchored Expressive debug console hub for [BookSourceDebugActivity] (`Tier 5.3b`).
 */
@Composable
fun BookSourceDebugExpressiveBar(
    state: BookSourceDebugExpressiveState,
    actions: BookSourceDebugExpressiveActions,
    modifier: Modifier = Modifier,
) {
    val navPlusIme = WindowInsets.navigationBars.union(WindowInsets.ime)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(navPlusIme)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnimatedVisibility(
            visible = state.isHtmlSheetOpen,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .widthIn(max = ExpressiveMaxOverlayWidth)
                .fillMaxWidth(),
        ) {
            SteplessOverlaySheet(
                initialHeight = 300.dp,
                minHeight = 180.dp,
                maxHeight = 420.dp,
                onDismissByDrag = actions.onToggleHtmlSheet,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.debug_source),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = actions.onToggleHtmlSheet) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.close))
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    DebugSheetItem(stringResource(R.string.search_src)) {
                        actions.onToggleHtmlSheet(); actions.onShowSearchSrc()
                    }
                    DebugSheetItem(stringResource(R.string.boo_src)) {
                        actions.onToggleHtmlSheet(); actions.onShowBookSrc()
                    }
                    DebugSheetItem(stringResource(R.string.toc_src)) {
                        actions.onToggleHtmlSheet(); actions.onShowTocSrc()
                    }
                    DebugSheetItem(stringResource(R.string.content_src)) {
                        actions.onToggleHtmlSheet(); actions.onShowContentSrc()
                    }
                    DebugSheetItem(stringResource(R.string.refresh_explore)) {
                        actions.onToggleHtmlSheet(); actions.onRefreshExplore()
                    }
                    DebugSheetItem(stringResource(R.string.help)) {
                        actions.onToggleHtmlSheet(); actions.onShowHelp()
                    }
                }
            }
        }

        // Log filter chips bar (toggled from capsule)
        AnimatedVisibility(
            visible = state.isFilterBarOpen,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .widthIn(max = ExpressiveMaxOverlayWidth)
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = state.logFilter == DebugLogFilter.ALL,
                    onClick = { actions.onSelectFilter(DebugLogFilter.ALL) },
                    label = { Text(stringResource(R.string.all)) },
                )
                FilterChip(
                    selected = state.logFilter == DebugLogFilter.ERRORS,
                    onClick = { actions.onSelectFilter(DebugLogFilter.ERRORS) },
                    label = { Text("Error") },
                )
                FilterChip(
                    selected = state.logFilter == DebugLogFilter.URLS,
                    onClick = { actions.onSelectFilter(DebugLogFilter.URLS) },
                    label = { Text("URL / ⇒") },
                )
                FilterChip(
                    selected = false,
                    onClick = { actions.onRunDebug(state.quickCheckWord) },
                    label = { Text(state.quickCheckWord) },
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        actions.onQueryChange(
                            BookSourceDebugExpressiveReducer.applyPrefix(state.query, "++"),
                        )
                    },
                    label = { Text("++TOC") },
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        actions.onQueryChange(
                            BookSourceDebugExpressiveReducer.applyPrefix(state.query, "--"),
                        )
                    },
                    label = { Text("--Content") },
                )
                state.quickExploreUrl?.let { explore ->
                    FilterChip(
                        selected = false,
                        onClick = { actions.onRunDebug(explore) },
                        label = { Text(explore.substringBefore("::"), maxLines = 1) },
                    )
                }
            }
        }

        // Inverted debug query input flush above bottom action hub
        InvertedSearchInputBar(
            query = state.query,
            onQueryChange = actions.onQueryChange,
            placeholder = stringResource(R.string.search_book_key),
            onSearch = { actions.onRunDebug(state.query.ifBlank { state.quickCheckWord }) },
            modifier = Modifier
                .widthIn(max = ExpressiveMaxOverlayWidth)
                .fillMaxWidth(),
        )

        ExpressiveBottomActionBar(
            modifier = Modifier.widthIn(max = ExpressiveMaxOverlayWidth),
            isLeftHanded = state.isLeftHanded,
            fab = { hubHeight ->
                ExpressiveHubFab(
                    icon = Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.debug_source),
                    onClick = { actions.onRunDebug(state.query.ifBlank { state.quickCheckWord }) },
                    size = hubHeight,
                    isBusy = state.isLoading,
                )
            },
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(onClick = actions.onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = stringResource(R.string.debug_source),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
            )
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(onClick = actions.onToggleFilterBar),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.FilterList,
                    contentDescription = null,
                    tint = if (state.isFilterBarOpen || state.logFilter != DebugLogFilter.ALL) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(onClick = actions.onToggleHtmlSheet),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Code,
                    contentDescription = stringResource(R.string.search_src),
                    tint = if (state.isHtmlSheetOpen) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(onClick = actions.onScanQr),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.QrCodeScanner,
                    contentDescription = stringResource(R.string.scan_qr_code),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun DebugSheetItem(
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
        )
    }
}
