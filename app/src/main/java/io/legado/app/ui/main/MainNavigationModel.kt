package io.legado.app.ui.main

import io.legado.app.R
import io.legado.app.ui.main.bookshelf.style3.MainTabDestination

/**
 * Single source of truth for top-level MainActivity navigation destinations.
 *
 * Shared by both the legacy `BottomNavigationView` / `ViewPager` in `MainActivity`
 * and the Compose `BottomNavigationHub` so tab visibility (`showDiscovery`, `showRSS`),
 * ordering, and index resolution stay strictly in sync.
 */
data class MainNavTab(
    val destination: MainTabDestination,
    val pageIndex: Int,
    val fragmentSlotId: Int,
    val legacyMenuId: Int,
)

object MainNavigationModel {
    const val SLOT_BOOKSHELF = 0
    const val SLOT_EXPLORE = 1
    const val SLOT_RSS = 2
    const val SLOT_MY = 3

    fun buildVisibleTabs(
        showDiscovery: Boolean,
        showRss: Boolean,
    ): List<MainNavTab> = buildList {
        add(
            MainNavTab(
                destination = MainTabDestination.BOOKSHELF,
                pageIndex = size,
                fragmentSlotId = SLOT_BOOKSHELF,
                legacyMenuId = R.id.menu_bookshelf,
            ),
        )
        if (showDiscovery) {
            add(
                MainNavTab(
                    destination = MainTabDestination.EXPLORE,
                    pageIndex = size,
                    fragmentSlotId = SLOT_EXPLORE,
                    legacyMenuId = R.id.menu_discovery,
                ),
            )
        }
        if (showRss) {
            add(
                MainNavTab(
                    destination = MainTabDestination.RSS,
                    pageIndex = size,
                    fragmentSlotId = SLOT_RSS,
                    legacyMenuId = R.id.menu_rss,
                ),
            )
        }
        add(
            MainNavTab(
                destination = MainTabDestination.SETTINGS,
                pageIndex = size,
                fragmentSlotId = SLOT_MY,
                legacyMenuId = R.id.menu_my_config,
            ),
        )
    }

    fun resolvePageIndex(
        tabs: List<MainNavTab>,
        destination: MainTabDestination,
    ): Int? = tabs.firstOrNull { it.destination == destination }?.pageIndex

    fun resolveFragmentSlotId(
        tabs: List<MainNavTab>,
        pageIndex: Int,
    ): Int = tabs.getOrNull(pageIndex)?.fragmentSlotId ?: SLOT_MY

    fun resolveDestination(
        tabs: List<MainNavTab>,
        pageIndex: Int,
    ): MainTabDestination = tabs.getOrNull(pageIndex)?.destination ?: MainTabDestination.BOOKSHELF

    /**
     * Onion-layer back navigation priority for MainActivity:
     * 1. Let the currently active tab consume any in-page overlay/search/selection state.
     * 2. If on a non-bookshelf tab, return to tab 0 (Bookshelf).
     * 3. Otherwise trigger double-click exit confirmation.
     */
    fun resolveMainBackAction(
        activeTabConsumedBack: Boolean,
        currentPageIndex: Int,
    ): MainBackAction = when {
        activeTabConsumedBack -> MainBackAction.CONSUMED_BY_TAB
        currentPageIndex != 0 -> MainBackAction.SWITCH_TO_BOOKSHELF
        else -> MainBackAction.EXIT_CONFIRM
    }
}

enum class MainBackAction {
    CONSUMED_BY_TAB,
    SWITCH_TO_BOOKSHELF,
    EXIT_CONFIRM,
}

