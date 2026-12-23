@file:Suppress("DEPRECATION")

package io.legado.app.ui.rss.favorites

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.SubMenu
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentStatePagerAdapter
import androidx.lifecycle.lifecycleScope
import androidx.viewpager.widget.ViewPager
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.databinding.ActivityRssFavoritesBinding
import io.legado.app.lib.dialogs.alert
import io.legado.app.lib.theme.accentColor
import io.legado.app.utils.gone
import io.legado.app.utils.viewbindingdelegate.viewBinding
import io.legado.app.utils.visible
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.legado.app.data.entities.RssStar
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.compose.components.ExpressiveManageListScreen
import io.legado.app.ui.compose.components.ManageListItemUi
import io.legado.app.ui.compose.components.ManageOverlayAction
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme
import io.legado.app.ui.rss.read.ReadRssActivity
import io.legado.app.utils.getPrefBoolean
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 收藏夹
 */
class RssFavoritesActivity : BaseActivity<ActivityRssFavoritesBinding>() {

    override val binding by viewBinding(ActivityRssFavoritesBinding::inflate)
    private var useExpressiveUi = false

    override fun usesComposeContentView(): Boolean = AppConfig.isThumbFirstBookshelf

    private val expressiveGroups = MutableStateFlow<List<String>>(emptyList())
    private val expressiveSelectedGroup = MutableStateFlow("")
    private val expressiveStars = MutableStateFlow<List<RssStar>>(emptyList())
    private val expressiveSearchQuery = MutableStateFlow("")
    private val expressiveSelectedLinks = MutableStateFlow<Set<String>>(emptySet())
    private var starsFlowJob: Job? = null
    private val adapter by lazy { TabFragmentPageAdapter() }
    private var groupList = mutableListOf<String>()
    private var groupsMenu: SubMenu? = null
    private var currentGroup = ""

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        useExpressiveUi = AppConfig.isThumbFirstBookshelf
        if (useExpressiveUi) {
            setupExpressiveUi()
            upFragments()
            return
        }
        initView()
        upFragments()
    }

    private fun observeStarsForGroup(group: String) {
        starsFlowJob?.cancel()
        if (group.isBlank()) {
            expressiveStars.value = emptyList()
            return
        }
        starsFlowJob = lifecycleScope.launch {
            appDb.rssStarDao.flowByGroup(group)
                .catch { AppLog.put("订阅收藏数据获取失败\n${it.localizedMessage}", it) }
                .flowOn(IO)
                .collect { expressiveStars.value = it }
        }
    }

    private fun setupExpressiveUi() {
        val isLeftHanded = getPrefBoolean("thumbFirstLeftHanded", false)
        val amoledPureBlack = getPrefBoolean("thumbFirstAmoledBlack", false)
        setContentView(
            ComposeView(this).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                setContent {
                    val groups by expressiveGroups.collectAsStateWithLifecycle()
                    val selectedGroup by expressiveSelectedGroup.collectAsStateWithLifecycle()
                    val stars by expressiveStars.collectAsStateWithLifecycle()
                    val query by expressiveSearchQuery.collectAsStateWithLifecycle()
                    val selectedLinks by expressiveSelectedLinks.collectAsStateWithLifecycle()
                    val filtered = if (query.isBlank()) {
                        stars
                    } else {
                        stars.filter {
                            it.title.contains(query, ignoreCase = true) ||
                                it.origin.contains(query, ignoreCase = true)
                        }
                    }
                    val uiItems = filtered.map { star ->
                        ManageListItemUi(
                            id = "${star.origin}|${star.link}",
                            title = star.title,
                            subtitle = listOfNotNull(
                                star.origin.takeIf { it.isNotBlank() },
                                star.pubDate?.takeIf { it.isNotBlank() },
                            ).joinToString(" · "),
                        )
                    }
                    val starById = filtered.associateBy { "${it.origin}|${it.link}" }
                    val selectedStars = { filtered.filter { "${it.origin}|${it.link}" in selectedLinks } }

                    LegadoExpressiveTheme(amoledPureBlack = amoledPureBlack) {
                        ExpressiveManageListScreen(
                            title = getString(R.string.favorite),
                            items = uiItems,
                            selectedIds = selectedLinks,
                            isLeftHanded = isLeftHanded,
                            searchQuery = query,
                            onSearchQueryChange = { q ->
                                expressiveSearchQuery.value = q
                                expressiveSelectedLinks.value = emptySet()
                            },
                            groups = groups,
                            selectedGroup = selectedGroup,
                            onSelectGroup = { g ->
                                val target = g.ifBlank { groups.firstOrNull().orEmpty() }
                                expressiveSelectedGroup.value = target
                                expressiveSelectedLinks.value = emptySet()
                                observeStarsForGroup(target)
                            },
                            onBack = { finish() },
                            onAddClick = { finish() },
                            onItemClick = { item ->
                                starById[item.id]?.let { star ->
                                    ReadRssActivity.start(
                                        this@RssFavoritesActivity,
                                        star.origin,
                                        star.title,
                                        star.link,
                                        star.sort,
                                    )
                                }
                            },
                            onToggleSelect = { id ->
                                expressiveSelectedLinks.update { cur -> if (id in cur) cur - id else cur + id }
                            },
                            onSelectAll = {
                                expressiveSelectedLinks.value = filtered.map { "${it.origin}|${it.link}" }.toSet()
                            },
                            onInvertSelection = {
                                val allIds = filtered.map { "${it.origin}|${it.link}" }.toSet()
                                expressiveSelectedLinks.update { cur -> allIds - cur }
                            },
                            onClearSelection = { expressiveSelectedLinks.value = emptySet() },
                            itemMenuActions = listOf(
                                ManageOverlayAction("delete", getString(R.string.delete), Icons.Rounded.DeleteOutline, isDestructive = true),
                            ),
                            onItemMenuAction = { item, actionId ->
                                val star = starById[item.id] ?: return@ExpressiveManageListScreen
                                if (actionId == "delete") {
                                    lifecycleScope.launch(IO) {
                                        appDb.rssStarDao.delete(star.origin, star.link)
                                    }
                                }
                            },
                            moreActions = listOf(
                                ManageOverlayAction("del_group", getString(R.string.delete) + getString(R.string.group), Icons.Rounded.DeleteOutline, isDestructive = true),
                                ManageOverlayAction("del_all", getString(R.string.delete_all), Icons.Rounded.DeleteSweep, isDestructive = true),
                            ),
                            onMoreAction = { actionId ->
                                when (actionId) {
                                    "del_group" -> {
                                        val grp = expressiveSelectedGroup.value
                                        if (grp.isNotBlank()) {
                                            alert(R.string.draw) {
                                                setMessage(getString(R.string.sure_del) + "\n<" + grp + ">" + getString(R.string.group))
                                                noButton()
                                                yesButton {
                                                    lifecycleScope.launch(IO) {
                                                        appDb.rssStarDao.deleteByGroup(grp)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    "del_all" -> deleteAll()
                                }
                            },
                            onBatchDelete = {
                                val picked = selectedStars()
                                if (picked.isNotEmpty()) {
                                    alert(titleResource = R.string.draw, messageResource = R.string.sure_del) {
                                        yesButton {
                                            lifecycleScope.launch(IO) {
                                                picked.forEach { appDb.rssStarDao.delete(it.origin, it.link) }
                                            }
                                            expressiveSelectedLinks.value = emptySet()
                                        }
                                        noButton()
                                    }
                                }
                            },
                        )
                    }
                }
            },
        )
    }

    override fun onResume() {
        super.onResume()
        if (useExpressiveUi) return
        //从ReadRssActivity退出时，判断是否需要重新定位tabLayout选中项
        if (currentGroup.isNotEmpty() && groupList.isNotEmpty()) {
            var item = groupList.indexOf(currentGroup)
            val currentItem = binding.viewPager.currentItem
            //如果坐标没有变化，则结束
            if (item == currentItem) {
                return
            }
            if (item == -1) {
                item = currentItem
            }
            lifecycleScope.launch {
                delay(100)
                binding.tabLayout.getTabAt(item)?.select()
            }
        }
    }

    private fun initView() {
        binding.viewPager.adapter = adapter
        binding.viewPager.addOnPageChangeListener(object : ViewPager.OnPageChangeListener {
            override fun onPageScrolled(
                position: Int,
                positionOffset: Float,
                positionOffsetPixels: Int
            ) {
            }

            override fun onPageSelected(position: Int) {
                currentGroup = groupList[position]
            }

            override fun onPageScrollStateChanged(state: Int) {}

        })
        binding.tabLayout.setupWithViewPager(binding.viewPager)
        binding.tabLayout.setSelectedTabIndicatorColor(accentColor)
    }

    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        if (useExpressiveUi) return false
        menuInflater.inflate(R.menu.rss_favorites, menu)
        groupsMenu = menu.findItem(R.id.menu_group)?.subMenu
        upGroupsMenu()
        return super.onCompatCreateOptionsMenu(menu)
    }

    private fun upGroupsMenu() = groupsMenu?.let { subMenu ->
        subMenu.removeGroup(R.id.menu_group)
        groupList.forEachIndexed { index, it ->
            subMenu.add(R.id.menu_group, Menu.NONE, index, it)
        }
    }

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        if (item.groupId == R.id.menu_group) {
            binding.viewPager.setCurrentItem(item.order)
        } else {
            when (item.itemId) {
                R.id.menu_del_group -> deleteGroup()
                R.id.menu_del_all -> deleteAll()
            }
        }
        return super.onCompatOptionsItemSelected(item)
    }

    private fun upFragments() {
        lifecycleScope.launch {
            appDb.rssStarDao.flowGroups().catch {
                AppLog.put("订阅分组数据获取失败\n${it.localizedMessage}", it)
            }.distinctUntilChanged().flowOn(IO).collect {
                groupList.clear()
                groupList.addAll(it)
                if (useExpressiveUi) {
                    expressiveGroups.value = it
                    val current = expressiveSelectedGroup.value
                    val next = if (current in it) current else it.firstOrNull().orEmpty()
                    if (next != current || expressiveStars.value.isEmpty()) {
                        expressiveSelectedGroup.value = next
                        observeStarsForGroup(next)
                    }
                } else {
                    if (groupList.size == 1) {
                        binding.tabLayout.gone()
                    } else {
                        binding.tabLayout.visible()
                    }
                    if (groupsMenu != null) {
                        upGroupsMenu()
                    }
                    adapter.notifyDataSetChanged()
                }
            }
        }
    }

    private fun deleteGroup() {
        if (groupList.isEmpty()) {
            return
        }
        alert(R.string.draw) {
            val item = binding.viewPager.currentItem
            val group = groupList[item]
            setMessage(
                getString(R.string.sure_del) + "\n<" + group + ">" + getString(R.string.group)
            )
            noButton()
            yesButton {
                appDb.rssStarDao.deleteByGroup(group)
            }
        }
    }

    private fun deleteAll() {
        alert(R.string.draw) {
            setMessage(
                getString(R.string.sure_del) + "\n<" + getString(R.string.all) + ">"
                        + getString(R.string.favorite)
            )
            noButton()
            yesButton {
                appDb.rssStarDao.deleteAll()
            }
        }
    }

    private inner class TabFragmentPageAdapter :
        FragmentStatePagerAdapter(supportFragmentManager, BEHAVIOR_RESUME_ONLY_CURRENT_FRAGMENT) {

        override fun getItemPosition(`object`: Any): Int {
            return POSITION_NONE
        }

        override fun getPageTitle(position: Int): CharSequence {
            return groupList[position]
        }

        override fun getItem(position: Int): Fragment {
            val group = groupList[position]
            return RssFavoritesFragment(group)
        }

        override fun getCount(): Int {
            return groupList.size
        }

    }
}
