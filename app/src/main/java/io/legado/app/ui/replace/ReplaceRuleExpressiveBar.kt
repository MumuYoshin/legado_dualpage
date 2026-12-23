package io.legado.app.ui.replace

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.ui.compose.components.InvertedSearchInputBar

data class ReplaceRuleExpressiveState(
    val searchQuery: String = "",
    val selectedGroup: String = "",
    val groups: List<String> = emptyList(),
    val isSearchExpanded: Boolean = false,
    val isLeftHanded: Boolean = false,
    val amoledPureBlack: Boolean = false,
) {
    fun buildQueryKey(): String = when {
        searchQuery.isNotBlank() -> searchQuery.trim()
        selectedGroup.isNotBlank() -> "group:$selectedGroup"
        else -> ""
    }
}

/**
 * Bottom-anchored Expressive control hub for [ReplaceRuleActivity].
 * Houses back, search toggle, group quick-filter chips, and add-rule `+` FAB in the thumb zone.
 */
@Composable
fun ReplaceRuleExpressiveBar(
    state: ReplaceRuleExpressiveState,
    onBack: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectGroup: (String) -> Unit,
    onAddRule: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val navPlusIme = WindowInsets.navigationBars.union(WindowInsets.ime)

    val hubHeight = io.legado.app.ui.compose.components.rememberExpressiveBottomHubHeight()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(navPlusIme)
            .padding(
                horizontal = io.legado.app.ui.compose.components.ExpressiveBottomBarHorizontalPadding,
                vertical = io.legado.app.ui.compose.components.ExpressiveBottomBarVerticalPadding,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnimatedVisibility(
            visible = state.isSearchExpanded,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = io.legado.app.ui.compose.components.ExpressiveMaxOverlayWidth)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (state.groups.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item(key = "all") {
                            FilterChip(
                                selected = state.selectedGroup.isEmpty(),
                                onClick = { onSelectGroup("") },
                                label = { Text(stringResource(R.string.all)) },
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
                InvertedSearchInputBar(
                    query = state.searchQuery,
                    onQueryChange = onSearchQueryChange,
                    placeholder = stringResource(R.string.replace_purify_search),
                    onSearch = { onSearchQueryChange(state.searchQuery) },
                )
            }
        }

        Row(
            modifier = Modifier
                .widthIn(max = io.legado.app.ui.compose.components.ExpressiveMaxOverlayWidth)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(io.legado.app.ui.compose.components.ExpressiveBottomHubGap),
        ) {
            val capsule: @Composable (Modifier) -> Unit = { capMod ->
                Surface(
                    modifier = capMod.height(hubHeight),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onBack),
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
                            text = if (state.selectedGroup.isNotBlank()) state.selectedGroup
                            else stringResource(R.string.replace_purify),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onToggleSearch),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.search),
                                tint = if (state.isSearchExpanded || state.searchQuery.isNotBlank()) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            val addFab: @Composable () -> Unit = {
                Surface(
                    modifier = Modifier
                        .size(hubHeight)
                        .clip(CircleShape)
                        .clickable(onClick = onAddRule),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shadowElevation = 6.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.add),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            if (state.isLeftHanded) {
                addFab()
                capsule(Modifier.weight(1f))
            } else {
                capsule(Modifier.weight(1f))
                addFab()
            }
        }
    }
}
