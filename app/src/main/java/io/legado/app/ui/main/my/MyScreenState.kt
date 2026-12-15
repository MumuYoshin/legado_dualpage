package io.legado.app.ui.main.my

import androidx.compose.runtime.Immutable

/**
 * Default keys hidden into the "More" sub-page, matching [MyFragment.MyPreferenceFragment].
 */
val DEFAULT_MY_MORE_ITEMS: Set<String> = setOf("check_update", "check_beta_update")

enum class MySectionId {
    SOURCES_AND_RULES,
    SERVICES,
    SETTINGS,
    OTHER,
}

enum class MyItemType {
    ACTION,
    SWITCH,
    THEME_MODE,
}

enum class MyItemSpec(
    val key: String,
    val section: MySectionId,
    val type: MyItemType = MyItemType.ACTION,
    val customizable: Boolean = true,
) {
    BOOK_SOURCE_MANAGE("bookSourceManage", MySectionId.SOURCES_AND_RULES),
    AUTO_TASK_MANAGE("autoTaskManage", MySectionId.SOURCES_AND_RULES),
    AUTO_TASK_SERVICE("autoTaskService", MySectionId.SOURCES_AND_RULES, MyItemType.SWITCH),
    TXT_TOC_RULE_MANAGE("txtTocRuleManage", MySectionId.SOURCES_AND_RULES),
    REPLACE_MANAGE("replaceManage", MySectionId.SOURCES_AND_RULES),
    DICT_RULE_MANAGE("dictRuleManage", MySectionId.SOURCES_AND_RULES),

    THEME_MODE("themeMode", MySectionId.SERVICES, MyItemType.THEME_MODE),
    WEB_SERVICE("webService", MySectionId.SERVICES, MyItemType.SWITCH),
    MCP_SERVICE("mcpService", MySectionId.SERVICES, MyItemType.SWITCH),

    WEB_DAV_SETTING("web_dav_setting", MySectionId.SETTINGS),
    THEME_SETTING("theme_setting", MySectionId.SETTINGS),
    OTHER_SETTING("setting", MySectionId.SETTINGS),

    BOOKMARK("bookmark", MySectionId.OTHER),
    READ_RECORD("readRecord", MySectionId.OTHER),
    FILE_MANAGE("fileManage", MySectionId.OTHER),
    ABOUT("about", MySectionId.OTHER),
    CHECK_UPDATE("check_update", MySectionId.OTHER),
    CHECK_BETA_UPDATE("check_beta_update", MySectionId.OTHER),
    MY_MORE("myMore", MySectionId.OTHER, customizable = false),
    EXIT("exit", MySectionId.OTHER, customizable = false),
}

@Immutable
data class MySectionModel(
    val id: MySectionId,
    val items: List<MyItemSpec>,
)

@Immutable
data class MyUiState(
    val amoledPureBlack: Boolean = false,
    val isLeftHanded: Boolean = false,
    val themeModeValue: String = "0",
    val webServiceRunning: Boolean = false,
    val webServiceAddress: String = "",
    val mcpServiceRunning: Boolean = false,
    val mcpServiceAddress: String = "",
    val autoTaskServiceEnabled: Boolean = false,
    val hiddenInMoreKeys: Set<String> = DEFAULT_MY_MORE_ITEMS,
)

sealed interface MyOverlay {
    data object None : MyOverlay
    data object ThemeModePicker : MyOverlay
    data object CustomizeItems : MyOverlay
}

/**
 * Pure projection of visible sections on the main "My" tab.
 * Non-customizable items (`myMore`, `exit`) are always shown; empty sections are omitted.
 */
fun buildVisibleMySections(hiddenInMoreKeys: Set<String>): List<MySectionModel> {
    return MySectionId.entries.mapNotNull { sectionId ->
        val visibleItems = MyItemSpec.entries.filter { spec ->
            spec.section == sectionId && (!spec.customizable || spec.key !in hiddenInMoreKeys)
        }
        if (visibleItems.isEmpty()) null else MySectionModel(sectionId, visibleItems)
    }
}

/**
 * Returns all customizable item specs for the "Customize My" overlay checklist.
 */
fun customizableMyItems(): List<MyItemSpec> =
    MyItemSpec.entries.filter { it.customizable }
