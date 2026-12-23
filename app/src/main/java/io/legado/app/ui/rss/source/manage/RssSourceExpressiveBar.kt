package io.legado.app.ui.rss.source.manage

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Search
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

data class RssSourceExpressiveState(
    val searchQuery: String = "",
    val isSearchExpanded: Boolean = false,
    val isLeftHanded: Boolean = false,
    val amoledPureBlack: Boolean = false,
)

/**
 * Bottom-anchored Expressive control hub for [RssSourceActivity].
 */
@Composable
fun RssSourceExpressiveBar(
    state: RssSourceExpressiveState,
    onBack: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onAddSource: () -> Unit,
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
            InvertedSearchInputBar(
                query = state.searchQuery,
                onQueryChange = onSearchQueryChange,
                placeholder = stringResource(R.string.search),
                onSearch = { onSearchQueryChange(state.searchQuery) },
                modifier = Modifier
                    .widthIn(max = io.legado.app.ui.compose.components.ExpressiveMaxOverlayWidth)
                    .fillMaxWidth(),
            )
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
                            text = stringResource(R.string.rss_source),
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
                        .clickable(onClick = onAddSource),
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
