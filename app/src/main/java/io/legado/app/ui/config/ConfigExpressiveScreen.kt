package io.legado.app.ui.config

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceGroup
import androidx.preference.PreferenceScreen
import androidx.preference.TwoStatePreference
import io.legado.app.R
import io.legado.app.ui.compose.components.ExpressiveBottomActionBar
import io.legado.app.ui.compose.components.ExpressiveBottomBackButton
import io.legado.app.ui.compose.components.ExpressiveEmptyState
import io.legado.app.ui.compose.components.ExpressiveItemDivider
import io.legado.app.ui.compose.components.ExpressiveSectionCard
import io.legado.app.ui.compose.components.ExpressiveSectionHeader
import io.legado.app.ui.compose.components.ExpressiveSettingRow
import io.legado.app.ui.compose.components.ExpressiveSwitchRow
import io.legado.app.ui.compose.components.InvertedSearchInputBar
import io.legado.app.ui.compose.components.ThumbFirstScaffold
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme

internal enum class ConfigBackAction {
    ClearSearch,
    Exit,
}

internal data class ConfigPreferenceItem(
    val id: String,
    val key: String?,
    val title: String,
    val summary: String?,
    val isEnabled: Boolean,
    val isSwitch: Boolean,
    val isChecked: Boolean,
    val preferenceRef: Preference? = null,
)

internal data class ConfigPreferenceSection(
    val id: String,
    val title: String?,
    val items: List<ConfigPreferenceItem>,
)

internal data class ConfigExpressiveUiState(
    val screenTitle: String = "",
    val searchQuery: String = "",
    val sections: List<ConfigPreferenceSection> = emptyList(),
    val isLeftHanded: Boolean = false,
    val amoledPureBlack: Boolean = false,
)

internal fun resolveConfigBackAction(searchQuery: String): ConfigBackAction =
    if (searchQuery.isNotBlank()) ConfigBackAction.ClearSearch else ConfigBackAction.Exit

internal fun filterConfigSections(
    sections: List<ConfigPreferenceSection>,
    query: String,
): List<ConfigPreferenceSection> {
    val normalized = query.trim()
    if (normalized.isEmpty()) return sections
    return sections.mapNotNull { section ->
        val categoryMatch = section.title?.contains(normalized, ignoreCase = true) == true
        val matchingItems = if (categoryMatch) {
            section.items
        } else {
            section.items.filter { item ->
                item.title.contains(normalized, ignoreCase = true) ||
                    item.summary?.contains(normalized, ignoreCase = true) == true
            }
        }
        if (matchingItems.isEmpty()) null else section.copy(items = matchingItems)
    }
}

internal fun extractPreferenceSections(screen: PreferenceScreen?): List<ConfigPreferenceSection> {
    if (screen == null) return emptyList()
    val sections = mutableListOf<ConfigPreferenceSection>()
    val uncategorized = mutableListOf<ConfigPreferenceItem>()
    var counter = 0

    fun flushUncategorized() {
        if (uncategorized.isNotEmpty()) {
            sections.add(
                ConfigPreferenceSection(
                    id = "sec_uncat_${sections.size}",
                    title = null,
                    items = uncategorized.toList(),
                ),
            )
            uncategorized.clear()
        }
    }

    fun mapPreference(pref: Preference): ConfigPreferenceItem? {
        if (!pref.isVisible) return null
        val title = pref.title?.toString()?.takeIf { it.isNotBlank() }
            ?: pref.summary?.toString()?.takeIf { it.isNotBlank() }
            ?: return null
        val summary = pref.summary?.toString()?.takeIf { it.isNotBlank() && it != title }
        val isSwitch = pref is TwoStatePreference
        val isChecked = (pref as? TwoStatePreference)?.isChecked == true
        return ConfigPreferenceItem(
            id = "${pref.key ?: "pref"}_${counter++}",
            key = pref.key,
            title = title,
            summary = summary,
            isEnabled = pref.isEnabled,
            isSwitch = isSwitch,
            isChecked = isChecked,
            preferenceRef = pref,
        )
    }

    fun collectGroup(group: PreferenceGroup) {
        repeat(group.preferenceCount) { index ->
            val pref = group.getPreference(index)
            if (!pref.isVisible) return@repeat
            if (pref is PreferenceCategory) {
                flushUncategorized()
                val categoryItems = mutableListOf<ConfigPreferenceItem>()
                repeat(pref.preferenceCount) { childIdx ->
                    val child = pref.getPreference(childIdx)
                    if (child is PreferenceGroup) {
                        collectGroup(child)
                    } else {
                        mapPreference(child)?.let(categoryItems::add)
                    }
                }
                if (categoryItems.isNotEmpty()) {
                    sections.add(
                        ConfigPreferenceSection(
                            id = "sec_${pref.key ?: sections.size}_${counter++}",
                            title = pref.title?.toString()?.takeIf { it.isNotBlank() },
                            items = categoryItems,
                        ),
                    )
                }
            } else if (pref is PreferenceGroup) {
                collectGroup(pref)
            } else {
                mapPreference(pref)?.let(uncategorized::add)
            }
        }
    }

    collectGroup(screen)
    flushUncategorized()
    return sections
}

@SuppressLint("RestrictedApi")
internal fun triggerPreferenceClick(item: ConfigPreferenceItem) {
    item.preferenceRef?.performClick()
}

@Composable
internal fun ConfigExpressiveScreen(
    uiState: ConfigExpressiveUiState,
    onBack: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClickPreference: (ConfigPreferenceItem) -> Unit,
) {
    LegadoExpressiveTheme(amoledPureBlack = uiState.amoledPureBlack) {
        val visibleSections = remember(uiState.sections, uiState.searchQuery) {
            filterConfigSections(uiState.sections, uiState.searchQuery)
        }

        BackHandler {
            when (resolveConfigBackAction(uiState.searchQuery)) {
                ConfigBackAction.ClearSearch -> onSearchQueryChange("")
                ConfigBackAction.Exit -> onBack()
            }
        }

        ThumbFirstScaffold(
            bottomContentReserve = 96.dp,
            bottomBar = {
                ExpressiveBottomActionBar(
                    isLeftHanded = uiState.isLeftHanded,
                ) {
                    val backButton: @Composable () -> Unit = {
                        ExpressiveBottomBackButton(
                            onClick = onBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                    val searchBar: @Composable () -> Unit = {
                        InvertedSearchInputBar(
                            query = uiState.searchQuery,
                            onQueryChange = onSearchQueryChange,
                            placeholder = uiState.screenTitle.ifBlank { stringResource(R.string.setting) },
                            clearContentDescription = stringResource(R.string.clear),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (uiState.isLeftHanded) {
                        searchBar()
                        backButton()
                    } else {
                        backButton()
                        searchBar()
                    }
                }
            },
        ) { contentPadding ->
            if (visibleSections.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    ExpressiveEmptyState(
                        icon = Icons.Rounded.Settings,
                        title = stringResource(R.string.config_search_empty),
                    )
                }
                return@ThumbFirstScaffold
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = contentPadding.calculateTopPadding() + 8.dp,
                    bottom = contentPadding.calculateBottomPadding() + 8.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                itemsIndexed(
                    items = visibleSections,
                    key = { _, section -> section.id },
                ) { _, section ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (!section.title.isNullOrBlank()) {
                            ExpressiveSectionHeader(title = section.title)
                        }
                        ExpressiveSectionCard {
                            section.items.forEachIndexed { index, item ->
                                if (index > 0) {
                                    ExpressiveItemDivider(startIndent = false)
                                }
                                if (item.isSwitch) {
                                    ExpressiveSwitchRow(
                                        title = item.title,
                                        subtitle = item.summary,
                                        checked = item.isChecked,
                                        enabled = item.isEnabled,
                                        onCheckedChange = { onClickPreference(item) },
                                    )
                                } else {
                                    ExpressiveSettingRow(
                                        title = item.title,
                                        subtitle = item.summary,
                                        enabled = item.isEnabled,
                                        trailing = {
                                            Icon(
                                                imageVector = Icons.Rounded.ChevronRight,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                            )
                                        },
                                        onClick = { onClickPreference(item) },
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
