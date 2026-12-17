package io.legado.app.ui.main.explore

import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.SubMenu
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import androidx.appcompat.widget.SearchView
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.isGone
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import io.legado.app.R
import io.legado.app.base.VMBaseFragment
import io.legado.app.constant.AppLog
import io.legado.app.data.AppDatabase
import io.legado.app.data.appDb
import io.legado.app.data.entities.BookSourcePart
import io.legado.app.databinding.FragmentExploreBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.help.source.clearExploreKindsCache
import io.legado.app.help.source.exploreKinds
import io.legado.app.lib.dialogs.alert
import io.legado.app.lib.theme.primaryColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.ui.book.explore.ExploreShowActivity
import io.legado.app.ui.book.search.SearchActivity
import io.legado.app.ui.book.source.edit.BookSourceEditActivity
import io.legado.app.ui.book.source.manage.BookSourceActivity
import io.legado.app.ui.main.MainFragmentInterface
import io.legado.app.utils.applyTint
import io.legado.app.utils.flowWithLifecycleAndDatabaseChange
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.setEdgeEffectColor
import io.legado.app.utils.startActivity
import io.legado.app.utils.transaction
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val GROUP_QUERY_PREFIX = "group:"
private const val PREF_THUMB_FIRST_LEFT_HANDED = "thumbFirstLeftHanded"
private const val PREF_THUMB_FIRST_AMOLED_BLACK = "thumbFirstAmoledBlack"

internal fun exploreGroupFromQuery(query: CharSequence?): String? {
    return query?.toString()
        ?.takeIf { it.startsWith(GROUP_QUERY_PREFIX) }
        ?.removePrefix(GROUP_QUERY_PREFIX)
}

internal fun isExploreAllQuery(query: CharSequence?): Boolean =
    exploreGroupFromQuery(query) == null

internal fun exploreScrollState(
    pending: Pair<Int, Int>?,
    position: Int,
    currentTop: Int?,
): Pair<Pair<Int, Int>?, Int> {
    val offset = pending?.takeIf { it.first == position }?.second ?: currentTop ?: 0
    val nextPending: Pair<Int, Int>? = if (pending?.first == position) null else position to offset
    return nextPending to offset
}

internal fun selectedExploreGroup(
    query: CharSequence?,
    groups: Set<String>
): String? = exploreGroupFromQuery(query)?.takeIf(groups::contains)

/**
 * 发现界面
 */
class ExploreFragment() : VMBaseFragment<ExploreViewModel>(R.layout.fragment_explore),
    MainFragmentInterface,
    ExploreAdapter.CallBack {

    constructor(position: Int) : this() {
        val bundle = Bundle()
        bundle.putInt("position", position)
        arguments = bundle
    }

    override val position: Int? get() = arguments?.getInt("position")

    override val viewModel by viewModels<ExploreViewModel>()
    private val binding by viewBinding(FragmentExploreBinding::bind)
    private val adapter by lazy { ExploreAdapter(requireContext(), this) }
    private val linearLayoutManager by lazy { LinearLayoutManager(context) }
    private val searchView: SearchView by lazy {
        binding.titleBar.findViewById(R.id.search_view)
    }
    private val diffItemCallBack = ExploreDiffItemCallBack()
    private val groups = linkedSetOf<String>()
    private var exploreFlowJob: Job? = null
    private var groupsMenu: SubMenu? = null
    private var pendingExploreScroll: Pair<Int, Int>? = null
    private var useExpressiveUi: Boolean = false
    private val expressiveState = MutableStateFlow(ExploreExpressiveUiState())
    private var kindsLoadJob: Job? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        useExpressiveUi = AppConfig.isThumbFirstBookshelf
        if (!useExpressiveUi) {
            return super.onCreateView(inflater, container, savedInstanceState)
        }
        syncExpressivePreferences()
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val state by expressiveState.collectAsStateWithLifecycle()
                ExploreExpressiveScreen(
                    uiState = state,
                    onSearchQueryChange = { query ->
                        expressiveState.update { it.copy(searchQuery = query, selectedGroup = null) }
                        upExploreData(buildExploreDaoQuery(query, null))
                    },
                    onSelectGroup = { group ->
                        expressiveState.update { it.copy(selectedGroup = group, searchQuery = "") }
                        upExploreData(buildExploreDaoQuery("", group))
                    },
                    onToggleExpandSource = ::toggleExpandSourceExpressive,
                    onOpenExplore = ::openExplore,
                    onRefreshSourceKinds = ::refreshSourceKindsExpressive,
                    onTopSource = ::toTop,
                    onEditSource = ::editSource,
                    onSearchInSource = ::searchBook,
                    onDeleteSource = ::deleteSource,
                    onOpenSourceManage = { startActivity<BookSourceActivity>() },
                )
            }
        }
    }

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        if (useExpressiveUi) {
            initGroupData()
            upExploreData()
            return
        }
        setSupportToolbar(binding.titleBar.toolbar)
        initSearchView()
        initRecyclerView()
        initGroupData()
        upExploreData()
    }

    private fun syncExpressivePreferences() {
        val ctx = context ?: return
        expressiveState.update {
            it.copy(
                isLeftHanded = ctx.getPrefBoolean(PREF_THUMB_FIRST_LEFT_HANDED, false),
                amoledPureBlack = ctx.getPrefBoolean(PREF_THUMB_FIRST_AMOLED_BLACK, false),
            )
        }
    }

    private fun toggleExpandSourceExpressive(source: BookSourcePart) {
        val currentExpanded = expressiveState.value.expandedSourceUrl
        if (currentExpanded == source.bookSourceUrl) {
            kindsLoadJob?.cancel()
            expressiveState.update { it.copy(expandedSourceUrl = null, loadingSourceUrl = null) }
            return
        }
        expressiveState.update { it.copy(expandedSourceUrl = source.bookSourceUrl) }
        if (expressiveState.value.loadedKinds.containsKey(source.bookSourceUrl)) {
            return
        }
        loadSourceKindsExpressive(source, clearCache = false)
    }

    private fun refreshSourceKindsExpressive(source: BookSourcePart) {
        expressiveState.update { it.copy(expandedSourceUrl = source.bookSourceUrl) }
        loadSourceKindsExpressive(source, clearCache = true)
    }

    private fun loadSourceKindsExpressive(source: BookSourcePart, clearCache: Boolean) {
        kindsLoadJob?.cancel()
        expressiveState.update { it.copy(loadingSourceUrl = source.bookSourceUrl) }
        kindsLoadJob = viewLifecycleOwner.lifecycleScope.launch {
            val kinds = runCatching {
                withContext(IO) {
                    if (clearCache) {
                        source.clearExploreKindsCache()
                    }
                    source.exploreKinds()
                }
            }.getOrDefault(emptyList())
            expressiveState.update { state ->
                val updatedMap = state.loadedKinds.toMutableMap()
                updatedMap[source.bookSourceUrl] = kinds
                state.copy(
                    loadingSourceUrl = if (state.loadingSourceUrl == source.bookSourceUrl) null else state.loadingSourceUrl,
                    loadedKinds = updatedMap,
                )
            }
        }
    }

    override fun onCompatCreateOptionsMenu(menu: Menu) {
        if (useExpressiveUi) return
        super.onCompatCreateOptionsMenu(menu)
        menuInflater.inflate(R.menu.main_explore, menu)
        groupsMenu = menu.findItem(R.id.menu_group)?.subMenu
        upGroupsMenu()
    }

    private fun initSearchView() {
        searchView.applyTint(primaryTextColor)
        searchView.isSubmitButtonEnabled = true
        searchView.queryHint = getString(R.string.screen_find)
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                return false
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                upExploreData(newText)
                updateGroupsMenuChecks(newText)
                return false
            }
        })
    }

    private fun initRecyclerView() {
        binding.rvFind.setEdgeEffectColor(primaryColor)
        binding.rvFind.layoutManager = linearLayoutManager
        // Category height changes immediately; moving the following rows would overlap it.
        binding.rvFind.itemAnimator = null
        binding.rvFind.adapter = adapter
        binding.fastScroller.attachRecyclerView(binding.rvFind)
        upFastScrollerBar()
        adapter.registerAdapterDataObserver(object : RecyclerView.AdapterDataObserver() {

            override fun onItemRangeInserted(positionStart: Int, itemCount: Int) {
                super.onItemRangeInserted(positionStart, itemCount)
                if (positionStart == 0) {
                    binding.rvFind.scrollToPosition(0)
                }
            }
        })
    }

    private fun upFastScrollerBar() {
        val show = AppConfig.showDiscoveryFastScroller
        binding.fastScroller.isEnabled = show
        binding.rvFind.scrollBarSize = if (show) {
            0
        } else {
            ViewConfiguration.get(requireContext()).scaledScrollBarSize
        }
    }

    private fun initGroupData() {
        viewLifecycleOwner.lifecycleScope.launch {
            appDb.bookSourceDao.flowExploreGroups()
                .flowWithLifecycleAndDatabaseChange(
                    viewLifecycleOwner.lifecycle,
                    Lifecycle.State.RESUMED,
                    AppDatabase.BOOK_SOURCE_TABLE_NAME
                )
                .conflate()
                .distinctUntilChanged()
                .collect {
                    groups.clear()
                    groups.addAll(it)
                    if (useExpressiveUi) {
                        val currentGroup = expressiveState.value.selectedGroup
                        val resetGroup = currentGroup != null && currentGroup !in groups
                        expressiveState.update { state ->
                            state.copy(
                                groups = it,
                                selectedGroup = if (resetGroup) null else state.selectedGroup,
                            )
                        }
                        if (resetGroup) {
                            upExploreData(buildExploreDaoQuery(expressiveState.value.searchQuery, null))
                        }
                    } else {
                        upGroupsMenu(resetMissingGroup = true)
                    }
                    delay(500)
                }
        }
    }

    private fun upExploreData(searchKey: String? = null) {
        exploreFlowJob?.cancel()
        exploreFlowJob = viewLifecycleOwner.lifecycleScope.launch {
            val selectedGroup = exploreGroupFromQuery(searchKey)
            when {
                searchKey.isNullOrBlank() -> {
                    appDb.bookSourceDao.flowExplore()
                }

                selectedGroup != null -> {
                    appDb.bookSourceDao.flowGroupExplore(selectedGroup)
                }

                else -> {
                    appDb.bookSourceDao.flowExplore(searchKey)
                }
            }.flowWithLifecycleAndDatabaseChange(
                viewLifecycleOwner.lifecycle,
                Lifecycle.State.RESUMED,
                AppDatabase.BOOK_SOURCE_TABLE_NAME
            ).catch {
                AppLog.put("发现界面更新数据出错", it)
            }.conflate().flowOn(IO).collect {
                if (useExpressiveUi) {
                    expressiveState.update { state -> state.copy(sources = it) }
                } else {
                    binding.tvEmptyMsg.isGone = it.isNotEmpty() || searchView.query.isNotEmpty()
                    adapter.setItems(it, diffItemCallBack)
                }
                delay(500)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (useExpressiveUi) {
            syncExpressivePreferences()
            return
        }
        upFastScrollerBar()
        adapter.upResumed(true)
    }

    override fun onPause() {
        if (!useExpressiveUi) {
            adapter.upResumed(false)
            searchView.clearFocus()
            adapter.onPause()
        }
        super.onPause()
    }

    override fun onDestroyView() {
        kindsLoadJob?.cancel()
        if (!useExpressiveUi) {
            binding.fastScroller.detachRecyclerView()
        }
        super.onDestroyView()
    }

    private fun upGroupsMenu(resetMissingGroup: Boolean = false) {
        val subMenu = groupsMenu ?: return
        val requestedGroup = exploreGroupFromQuery(searchView.query)
        if (resetMissingGroup && requestedGroup != null && requestedGroup !in groups) {
            searchView.setQuery("", false)
        }
        subMenu.transaction { menu ->
            menu.removeGroup(R.id.menu_group_text)
            menu.add(
                R.id.menu_group_text,
                R.id.menu_group_all,
                Menu.NONE,
                R.string.all_source
            )
            groups.forEach { group ->
                menu.add(R.id.menu_group_text, Menu.NONE, Menu.NONE, group)
            }
            menu.setGroupCheckable(R.id.menu_group_text, true, true)
        }
        updateGroupsMenuChecks()
    }

    private fun updateGroupsMenuChecks(query: CharSequence? = searchView.query) {
        val selectedGroup = selectedExploreGroup(query, groups)
        groupsMenu?.transaction { menu ->
            menu.setGroupCheckable(R.id.menu_group_text, true, false)
            for (index in 0 until menu.size()) {
                val item = menu.getItem(index)
                if (item.groupId != R.id.menu_group_text) continue
                item.isChecked = if (item.itemId == R.id.menu_group_all) {
                    isExploreAllQuery(query)
                } else {
                    item.title.toString() == selectedGroup
                }
            }
            menu.setGroupCheckable(R.id.menu_group_text, true, true)
        }
    }

    override val scope: CoroutineScope
        get() = viewLifecycleOwner.lifecycleScope

    override fun onCompatOptionsItemSelected(item: MenuItem) {
        super.onCompatOptionsItemSelected(item)
        when {
            item.itemId == R.id.menu_source_manage -> startActivity<BookSourceActivity>()

            item.itemId == R.id.menu_group_all -> {
                item.isChecked = true
                searchView.setQuery("", true)
            }

            item.groupId == R.id.menu_group_text -> {
                item.isChecked = true
                searchView.setQuery("$GROUP_QUERY_PREFIX${item.title}", true)
            }
        }
    }

    override fun scrollTo(pos: Int) {
        val layoutManager = binding.rvFind.layoutManager as LinearLayoutManager
        val currentTop = layoutManager.findViewByPosition(pos)?.let { layoutManager.getDecoratedTop(it) }
        val (nextPending, offset) = exploreScrollState(pendingExploreScroll, pos, currentTop)
        pendingExploreScroll = nextPending
        layoutManager.scrollToPositionWithOffset(pos, offset)
    }

    override fun openExplore(sourceUrl: String, title: String, exploreUrl: String?) {
        if (exploreUrl.isNullOrBlank()) return
        startActivity<ExploreShowActivity> {
            putExtra("exploreName", title)
            putExtra("sourceUrl", sourceUrl)
            putExtra("exploreUrl", exploreUrl)
            putExtra("showExploreCategories", true)
        }
    }

    override fun editSource(sourceUrl: String) {
        startActivity<BookSourceEditActivity> {
            putExtra("sourceUrl", sourceUrl)
        }
    }

    override fun toTop(source: BookSourcePart) {
        viewModel.topSource(source)
    }

    override fun deleteSource(source: BookSourcePart) {
        alert(R.string.draw) {
            setMessage(getString(R.string.sure_del) + "\n" + source.bookSourceName)
            noButton()
            yesButton {
                viewModel.deleteSource(source)
            }
        }
    }

    override fun searchBook(bookSource: BookSourcePart) {
        SearchActivity.start(requireContext(), bookSource)
    }

    fun compressExplore() {
        if (useExpressiveUi) {
            if (expressiveState.value.expandedSourceUrl != null) {
                expressiveState.update { it.copy(expandedSourceUrl = null, loadingSourceUrl = null) }
            } else {
                expressiveState.update { it.copy(scrollToTopSignal = it.scrollToTopSignal + 1) }
            }
            return
        }
        if (!adapter.compressExplore()) {
            if (AppConfig.isEInkMode) {
                binding.rvFind.scrollToPosition(0)
            } else {
                binding.rvFind.smoothScrollToPosition(0)
            }
        }
    }

}
