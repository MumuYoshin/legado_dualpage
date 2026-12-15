package io.legado.app.ui.main.my

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MyScreenStateTest {

    @Test
    fun defaultHiddenItems_excludeUpdateChecksAndKeepCoreEntries() {
        val sections = buildVisibleMySections(DEFAULT_MY_MORE_ITEMS)
        val visibleKeys = sections.flatMap { it.items }.map { it.key }.toSet()

        assertFalse("check_update" in visibleKeys)
        assertFalse("check_beta_update" in visibleKeys)
        assertTrue("bookSourceManage" in visibleKeys)
        assertTrue("themeMode" in visibleKeys)
        assertTrue("myMore" in visibleKeys)
        assertTrue("exit" in visibleKeys)
    }

    @Test
    fun nonCustomizableItems_remainVisibleEvenIfPresentInHiddenSet() {
        val sections = buildVisibleMySections(setOf("myMore", "exit", "about"))
        val visibleKeys = sections.flatMap { it.items }.map { it.key }.toSet()

        assertTrue("myMore" in visibleKeys)
        assertTrue("exit" in visibleKeys)
        assertFalse("about" in visibleKeys)
    }

    @Test
    fun emptySections_areOmittedWhenAllTheirItemsAreHidden() {
        val allSettingsKeys = setOf("web_dav_setting", "theme_setting", "setting")
        val sections = buildVisibleMySections(allSettingsKeys)

        assertFalse(sections.any { it.id == MySectionId.SETTINGS })
        assertTrue(sections.any { it.id == MySectionId.OTHER })
    }

    @Test
    fun customizableMyItems_excludesMyMoreAndExit() {
        val keys = customizableMyItems().map { it.key }.toSet()

        assertFalse("myMore" in keys)
        assertFalse("exit" in keys)
        assertEquals(MyItemSpec.entries.size - 2, keys.size)
    }
}
