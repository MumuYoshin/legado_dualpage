package io.legado.app.ui.config

import org.junit.Assert.assertEquals
import org.junit.Test

class ConfigExpressiveStateTest {

    @Test
    fun resolveConfigBackAction_clearsSearchBeforeExit() {
        assertEquals(ConfigBackAction.ClearSearch, resolveConfigBackAction("webdav"))
        assertEquals(ConfigBackAction.Exit, resolveConfigBackAction(""))
        assertEquals(ConfigBackAction.Exit, resolveConfigBackAction("   "))
    }

    @Test
    fun filterConfigSections_matchesTitleSummaryAndCategory() {
        val sections = listOf(
            ConfigPreferenceSection(
                id = "s1",
                title = "Appearance",
                items = listOf(
                    ConfigPreferenceItem("1", "k1", "Night Theme", "Dark surface", true, true, false),
                    ConfigPreferenceItem("2", "k2", "Font Scale", "Adjust size", true, false, false),
                ),
            ),
            ConfigPreferenceSection(
                id = "s2",
                title = "Backup",
                items = listOf(
                    ConfigPreferenceItem("3", "k3", "WebDAV URL", "Sync server", true, false, false),
                ),
            ),
        )

        assertEquals(2, filterConfigSections(sections, "").size)

        val byItem = filterConfigSections(sections, "webdav")
        assertEquals(1, byItem.size)
        assertEquals(listOf("WebDAV URL"), byItem.first().items.map { it.title })

        val byCategory = filterConfigSections(sections, "appear")
        assertEquals(1, byCategory.size)
        assertEquals(2, byCategory.first().items.size)

        val bySummary = filterConfigSections(sections, "dark")
        assertEquals(1, bySummary.size)
        assertEquals(listOf("Night Theme"), bySummary.first().items.map { it.title })
    }
}
