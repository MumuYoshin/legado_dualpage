package io.legado.app.ui.book.source.debug

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.activity.addCallback
import androidx.activity.viewModels
import androidx.appcompat.widget.SearchView
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.databinding.ActivitySourceDebugBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.help.source.clearExploreKindsCache
import io.legado.app.help.source.exploreKinds
import io.legado.app.lib.dialogs.selector
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.backgroundColor
import io.legado.app.lib.theme.primaryColor
import io.legado.app.lib.theme.transparentNavBar
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme
import io.legado.app.ui.qrcode.QrCodeResult
import io.legado.app.ui.widget.dialog.TextDialog
import io.legado.app.utils.applyNavigationBarPadding
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.launch
import io.legado.app.utils.setEdgeEffectColor
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.showHelp
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import splitties.views.onClick
import splitties.views.onLongClick

class BookSourceDebugActivity : VMBaseActivity<ActivitySourceDebugBinding, BookSourceDebugModel>() {

    override val binding by viewBinding(ActivitySourceDebugBinding::inflate)
    override val viewModel by viewModels<BookSourceDebugModel>()

    private val adapter by lazy { BookSourceDebugAdapter(this) }
    private var loading = false
    private val searchView: SearchView by lazy {
        binding.titleBar.findViewById(R.id.search_view)
    }
    private val qrCodeResult = registerForActivityResult(QrCodeResult()) {
        it?.let {
            startSearch(it)
        }
    }
    private var useExpressiveUi = false
    private val expressiveState = MutableStateFlow(BookSourceDebugExpressiveState())
    private val rawDebugLogs = ArrayList<String>()

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        useExpressiveUi = AppConfig.isThumbFirstBookshelf
        binding.help.setBackgroundColor(
            if (transparentNavBar && !AppConfig.isEInkMode) Color.TRANSPARENT else backgroundColor
        )
        initRecyclerView()
        initSearchView()
        if (useExpressiveUi) {
            setupExpressiveDebugBar()
        }
        viewModel.init(intent.getStringExtra("key")) {
            initHelpView()
        }
        viewModel.observe { state, msg ->
            lifecycleScope.launch {
                rawDebugLogs.add(msg)
                if (useExpressiveUi) {
                    val filter = expressiveState.value.logFilter
                    val keyword = expressiveState.value.logFilterQuery
                    if (BookSourceDebugExpressiveReducer.filterLogs(listOf(msg), filter, keyword).isNotEmpty()) {
                        adapter.addItem(msg)
                    }
                } else {
                    adapter.addItem(msg)
                }
                if (state == -1 || state == 1000) {
                    loading = false
                    binding.rotateLoading.gone()
                    if (useExpressiveUi) {
                        expressiveState.update { it.copy(isLoading = false) }
                    }
                }
            }
        }
    }

    private fun setupExpressiveDebugBar() {
        binding.titleBar.visibility = View.GONE
        binding.help.visibility = View.GONE
        binding.recyclerView.visibility = View.VISIBLE
        expressiveState.update {
            it.copy(
                isLeftHanded = getPrefBoolean("thumbFirstLeftHanded", false),
                amoledPureBlack = getPrefBoolean("thumbFirstAmoledBlack", false),
            )
        }
        onBackPressedDispatcher.addCallback(this) {
            val current = expressiveState.value
            val next = BookSourceDebugExpressiveReducer.dismissTopLayer(current)
            if (next != current) {
                expressiveState.value = next
                reapplyLogFilter()
            } else {
                finish()
            }
        }
        val actions = BookSourceDebugExpressiveActions(
            onBack = { onBackPressedDispatcher.onBackPressed() },
            onQueryChange = { q -> expressiveState.update { it.copy(query = q) } },
            onRunDebug = { key ->
                expressiveState.update {
                    it.copy(query = key, isHtmlSheetOpen = false)
                }
                startSearch(key)
            },
            onSelectFilter = { filter ->
                expressiveState.update { it.copy(logFilter = filter) }
                reapplyLogFilter()
            },
            onToggleFilterBar = {
                expressiveState.update {
                    it.copy(isFilterBarOpen = !it.isFilterBarOpen, isHtmlSheetOpen = false)
                }
            },
            onToggleHtmlSheet = {
                expressiveState.update {
                    it.copy(isHtmlSheetOpen = !it.isHtmlSheetOpen, isFilterBarOpen = false)
                }
            },
            onScanQr = { qrCodeResult.launch() },
            onShowSearchSrc = { showDialogFragment(TextDialog("html", viewModel.searchSrc)) },
            onShowBookSrc = { showDialogFragment(TextDialog("html", viewModel.bookSrc)) },
            onShowTocSrc = { showDialogFragment(TextDialog("html", viewModel.tocSrc)) },
            onShowContentSrc = { showDialogFragment(TextDialog("html", viewModel.contentSrc)) },
            onRefreshExplore = {
                lifecycleScope.launch {
                    viewModel.bookSource?.clearExploreKindsCache()
                    rawDebugLogs.clear()
                    adapter.clearItems()
                    initExploreKinds()
                }
            },
            onShowHelp = { showHelp("debugHelp") },
        )
        binding.expressiveSourceDebugBar.visibility = View.VISIBLE
        binding.expressiveSourceDebugBar.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val state by expressiveState.collectAsStateWithLifecycle()
                LegadoExpressiveTheme(amoledPureBlack = state.amoledPureBlack) {
                    BookSourceDebugExpressiveBar(
                        state = state,
                        actions = actions,
                    )
                }
            }
        }
    }

    private fun reapplyLogFilter() {
        val state = expressiveState.value
        val filtered = BookSourceDebugExpressiveReducer.filterLogs(
            rawDebugLogs,
            state.logFilter,
            state.logFilterQuery,
        )
        adapter.setItems(filtered)
    }

    private fun initRecyclerView() {
        binding.recyclerView.setEdgeEffectColor(primaryColor)
        binding.recyclerView.adapter = adapter
        if (!useExpressiveUi) {
            binding.recyclerView.applyNavigationBarPadding()
        }
        binding.rotateLoading.loadingColor = accentColor
    }

    private fun initSearchView() {
        searchView.onActionViewExpanded()
        searchView.isSubmitButtonEnabled = true
        searchView.queryHint = getString(R.string.search_book_key)
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                searchView.clearFocus()
                openOrCloseHelp(false)
                startSearch(query ?: "我的")
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                return false
            }
        })
        searchView.setOnQueryTextFocusChangeListener { _, hasFocus ->
            if (!useExpressiveUi) openOrCloseHelp(hasFocus)
        }
        if (!useExpressiveUi) openOrCloseHelp(true)
    }

    @SuppressLint("SetTextI18n")
    private fun initHelpView() {
        viewModel.bookSource?.ruleSearch?.checkKeyWord?.let {
            if (it.isNotBlank()) {
                binding.textMy.text = it
                if (useExpressiveUi) {
                    expressiveState.update { state -> state.copy(quickCheckWord = it) }
                }
            }
        }
        binding.textMy.onClick {
            searchView.setQuery(binding.textMy.text, true)
        }
        binding.textXt.onClick {
            searchView.setQuery(binding.textXt.text, true)
        }
        binding.textFx.onClick {
            if (!binding.textFx.text.startsWith("ERROR:")) {
                searchView.setQuery(binding.textFx.text, true)
            }
        }
        binding.textInfo.onClick {
            if (!searchView.query.isNullOrBlank()) {
                searchView.setQuery(searchView.query, true)
            }
        }
        binding.textToc.onClick {
            prefixAutoComplete("++")
        }
        binding.textContent.onClick {
            prefixAutoComplete("--")
        }
        initExploreKinds()
    }

    @SuppressLint("SetTextI18n")
    private fun initExploreKinds() {
        lifecycleScope.launch {
            val exploreKinds = viewModel.bookSource?.exploreKinds()?.filter {
                !it.url.isNullOrBlank()
            }
            exploreKinds?.firstOrNull()?.let {
                val formatted = "${it.title}::${it.url}"
                binding.textFx.text = formatted
                if (useExpressiveUi && !it.title.startsWith("ERROR:")) {
                    expressiveState.update { state -> state.copy(quickExploreUrl = formatted) }
                }
                if (it.title.startsWith("ERROR:")) {
                    adapter.addItem("获取发现出错\n${it.url}")
                    openOrCloseHelp(false)
                    searchView.clearFocus()
                    return@launch
                }
            }
            @Suppress("USELESS_ELVIS")
            exploreKinds?.map { it.title ?: "" }?.let { exploreKindTitles ->
                binding.textFx.onLongClick {
                    selector("选择发现", exploreKindTitles) { _, index ->
                        val explore = exploreKinds[index]
                        binding.textFx.text = "${explore.title}::${explore.url}"
                        searchView.setQuery(binding.textFx.text, true)
                    }
                }
            }
        }
    }

    private fun prefixAutoComplete(prefix: String) {
        val query = searchView.query
        if (query.isNullOrBlank() || query.length <= 2) {
            searchView.setQuery(prefix, false)
        } else {
            if (!query.startsWith(prefix)) {
                searchView.setQuery("$prefix$query", true)
            } else {
                searchView.setQuery(query, true)
            }
        }
    }

    /**
     * 打开关闭历史界面
     */
    private fun openOrCloseHelp(open: Boolean) {
        if (useExpressiveUi) {
            binding.help.visibility = View.GONE
            binding.recyclerView.visibility = View.VISIBLE
            binding.rotateLoading.gone()
            return
        }
        if (open) {
            binding.help.visibility = View.VISIBLE
            binding.recyclerView.visibility = View.GONE
        } else {
            binding.help.visibility = View.GONE
            binding.recyclerView.visibility = View.VISIBLE
        }
        if (open || !loading) binding.rotateLoading.gone() else binding.rotateLoading.visible()
    }

    private fun startSearch(key: String) {
        openOrCloseHelp(false)
        rawDebugLogs.clear()
        adapter.clearItems()
        viewModel.startDebug(key, {
            loading = true
            if (useExpressiveUi) {
                expressiveState.update { it.copy(isLoading = true) }
            } else if (binding.help.visibility != View.VISIBLE) {
                binding.rotateLoading.visible()
            }
        }, { error ->
            loading = false
            binding.rotateLoading.gone()
            if (useExpressiveUi) {
                expressiveState.update { it.copy(isLoading = false) }
            }
            toastOnUi(error.localizedMessage ?: "调试失败")
        })
    }

    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.book_source_debug, menu)
        return super.onCompatCreateOptionsMenu(menu)
    }

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.menu_scan -> qrCodeResult.launch()
            R.id.menu_search_src -> showDialogFragment(TextDialog("html", viewModel.searchSrc))
            R.id.menu_book_src -> showDialogFragment(TextDialog("html", viewModel.bookSrc))
            R.id.menu_toc_src -> showDialogFragment(TextDialog("html", viewModel.tocSrc))
            R.id.menu_content_src -> showDialogFragment(TextDialog("html", viewModel.contentSrc))
            R.id.menu_refresh_explore -> lifecycleScope.launch {
                viewModel.bookSource?.clearExploreKindsCache()
                adapter.clearItems()
                openOrCloseHelp(true)
                initExploreKinds()
            }

            R.id.menu_help -> showHelp("debugHelp")
        }
        return super.onCompatOptionsItemSelected(item)
    }

}
