package io.legado.app.ui.main

import io.legado.app.ui.main.bookshelf.style3.MainTabDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MainNavigationModelTest {

    @Test
    fun `all tabs enabled builds bookshelf explore rss settings in order`() {
        val tabs = MainNavigationModel.buildVisibleTabs(showDiscovery = true, showRss = true)

        assertEquals(
            listOf(
                MainTabDestination.BOOKSHELF,
                MainTabDestination.EXPLORE,
                MainTabDestination.RSS,
                MainTabDestination.SETTINGS,
            ),
            tabs.map { it.destination },
        )
        assertEquals(listOf(0, 1, 2, 3), tabs.map { it.pageIndex })
        assertEquals(0, MainNavigationModel.resolvePageIndex(tabs, MainTabDestination.BOOKSHELF))
        assertEquals(1, MainNavigationModel.resolvePageIndex(tabs, MainTabDestination.EXPLORE))
        assertEquals(2, MainNavigationModel.resolvePageIndex(tabs, MainTabDestination.RSS))
        assertEquals(3, MainNavigationModel.resolvePageIndex(tabs, MainTabDestination.SETTINGS))
    }

    @Test
    fun `hiding discovery keeps rss and compacts indices`() {
        val tabs = MainNavigationModel.buildVisibleTabs(showDiscovery = false, showRss = true)

        assertEquals(
            listOf(MainTabDestination.BOOKSHELF, MainTabDestination.RSS, MainTabDestination.SETTINGS),
            tabs.map { it.destination },
        )
        assertNull(MainNavigationModel.resolvePageIndex(tabs, MainTabDestination.EXPLORE))
        assertEquals(1, MainNavigationModel.resolvePageIndex(tabs, MainTabDestination.RSS))
        assertEquals(2, MainNavigationModel.resolvePageIndex(tabs, MainTabDestination.SETTINGS))
        assertEquals(MainNavigationModel.SLOT_RSS, MainNavigationModel.resolveFragmentSlotId(tabs, 1))
    }

    @Test
    fun `hiding both discovery and rss leaves bookshelf and settings`() {
        val tabs = MainNavigationModel.buildVisibleTabs(showDiscovery = false, showRss = false)

        assertEquals(
            listOf(MainTabDestination.BOOKSHELF, MainTabDestination.SETTINGS),
            tabs.map { it.destination },
        )
        assertNull(MainNavigationModel.resolvePageIndex(tabs, MainTabDestination.EXPLORE))
        assertNull(MainNavigationModel.resolvePageIndex(tabs, MainTabDestination.RSS))
        assertEquals(1, MainNavigationModel.resolvePageIndex(tabs, MainTabDestination.SETTINGS))
        assertEquals(MainNavigationModel.SLOT_MY, MainNavigationModel.resolveFragmentSlotId(tabs, 99))
    }
}
