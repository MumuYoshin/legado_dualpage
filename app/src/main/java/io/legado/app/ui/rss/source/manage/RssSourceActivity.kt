package io.legado.app.ui.rss.source.manage

import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Unpublished
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.VerticalAlignTop

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.SubMenu
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.widget.PopupMenu
import androidx.appcompat.widget.SearchView
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ItemTouchHelper
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme
import io.legado.app.utils.getPrefBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.RssSource
import io.legado.app.databinding.ActivityRssSourceBinding
import io.legado.app.databinding.DialogEditTextBinding
import io.legado.app.help.DirectLinkUpload
import io.legado.app.help.SourceSharePassphrase
import io.legado.app.lib.dialogs.alert
import io.legado.app.lib.dialogs.sourceSharePassphraseButton
import io.legado.app.lib.theme.primaryColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.ui.association.ImportRssSourceDialog
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.qrcode.QrCodeResult
import io.legado.app.ui.rss.source.edit.RssSourceEditActivity
import io.legado.app.ui.widget.SelectActionBar
import io.legado.app.ui.widget.recycler.DragSelectTouchHelper
import io.legado.app.ui.widget.recycler.ItemTouchCallback
import io.legado.app.ui.widget.recycler.VerticalDivider
import io.legado.app.utils.ACache
import io.legado.app.utils.applyTint
import io.legado.app.utils.dpToPx
import io.legado.app.utils.isAbsUrl
import io.legado.app.utils.launch
import io.legado.app.utils.sendToClip
import io.legado.app.utils.setEdgeEffectColor
import io.legado.app.utils.share
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.showHelp
import io.legado.app.utils.splitNotBlank
import io.legado.app.utils.startActivity
import io.legado.app.utils.transaction
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/**
 * 订阅源管理
 */
class RssSourceActivity : VMBaseActivity<ActivityRssSourceBinding, RssSourceViewModel>(),
    PopupMenu.OnMenuItemClickListener,
    SelectActionBar.CallBack,
    RssSourceAdapter.CallBack {

    override val binding by viewBinding(ActivityRssSourceBinding::inflate)
    override val viewModel by viewModels<RssSourceViewModel>()
    private val importRecordKey = "rssSourceRecordKey"
    private val adapter by lazy { RssSourceAdapter(this, this) }
    private val searchView: SearchView by lazy {
        binding.titleBar.findViewById(R.id.search_view)
    }
    private var sourceFlowJob: Job? = null
    private var groups = arrayListOf<String>()
    private var groupMenu: SubMenu? = null
    private val qrCodeResult = registerForActivityResult(QrCodeResult()) {
        it ?: return@registerForActivityResult
        showDialogFragment(ImportRssSourceDialog(it))
    }
    private val importDoc = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            showDialogFragment(ImportRssSourceDialog(uri.toString()))
        }
    }
    private val exportResult = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            val url = uri.toString()
            alert(R.string.export_success) {
                if (url.isAbsUrl()) {
                    setMessage(DirectLinkUpload.getSummary())
                    sourceSharePassphraseButton(
                        layoutInflater,
                        url,
                        SourceSharePassphrase.Type.RSS_SOURCE,
                    )
                }
                val alertBinding = DialogEditTextBinding.inflate(layoutInflater).apply {
                    editView.hint = getString(R.string.path)
                    editView.setText(url)
                }
                customView { alertBinding.root }
                okButton {
                    sendToClip(url)
                }
            }
        }
    }

    private var useExpressiveUi = false

    override fun usesComposeContentView(): Boolean = AppConfig.isThumbFirstBookshelf

    private val expressiveState = MutableStateFlow(RssSourceExpressiveState())
    private val expressiveSources = MutableStateFlow<List<RssSource>>(emptyList())
    private val expressiveGroups = MutableStateFlow<List<String>>(emptyList())
    private val expressiveSelectedGroup = MutableStateFlow("")
    private val expressiveSelectedUrls = MutableStateFlow<Set<String>>(emptySet())

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        useExpressiveUi = AppConfig.isThumbFirstBookshelf
        if (useExpressiveUi) {
            setupExpressiveUi()
            initGroupFlow()
            upSourceFlow()
            return
        }
        initRecyclerView()
        initSearchView()
        initGroupFlow()
        upSourceFlow()
        initSelectActionBar()
    }

    private fun setupExpressiveUi() {
        val isLeftHanded = getPrefBoolean("thumbFirstLeftHanded", false)
        val amoledPureBlack = getPrefBoolean("thumbFirstAmoledBlack", false)
        setContentView(
            androidx.compose.ui.platform.ComposeView(this).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                setContent {
                    val state by expressiveState.collectAsStateWithLifecycle()
                    val sources by expressiveSources.collectAsStateWithLifecycle()
                    val groupsList by expressiveGroups.collectAsStateWithLifecycle()
                    val selectedGroup by expressiveSelectedGroup.collectAsStateWithLifecycle()
                    val selectedUrls by expressiveSelectedUrls.collectAsStateWithLifecycle()
                    val uiItems = sources.map { src ->
                        io.legado.app.ui.compose.components.ManageListItemUi(
                            id = src.sourceUrl,
                            title = src.sourceName,
                            subtitle = src.sourceGroup?.takeIf { it.isNotBlank() } ?: src.sourceUrl,
                            enabled = src.enabled,
                        )
                    }
                    val sourceByUrl = sources.associateBy { it.sourceUrl }
                    val selectedSources = { sources.filter { it.sourceUrl in selectedUrls } }

                    LegadoExpressiveTheme(amoledPureBlack = amoledPureBlack) {
                        io.legado.app.ui.compose.components.ExpressiveManageListScreen(
                            title = getString(R.string.rss_source),
                            items = uiItems,
                            selectedIds = selectedUrls,
                            isLeftHanded = isLeftHanded,
                            searchQuery = state.searchQuery,
                            onSearchQueryChange = { q ->
                                expressiveState.update { it.copy(searchQuery = q) }
                                expressiveSelectedUrls.value = emptySet()
                                val key = when {
                                    q.isNotBlank() -> q
                                    selectedGroup.isNotBlank() -> "group:$selectedGroup"
                                    else -> ""
                                }
                                upSourceFlow(key)
                            },
                            groups = groupsList,
                            selectedGroup = selectedGroup,
                            onSelectGroup = { g ->
                                expressiveSelectedGroup.value = g
                                expressiveSelectedUrls.value = emptySet()
                                upSourceFlow(if (g.isNotBlank()) "group:$g" else state.searchQuery)
                            },
                            onBack = { finish() },
                            onAddClick = { startActivity<RssSourceEditActivity>() },
                            onItemClick = { item -> sourceByUrl[item.id]?.let(::edit) },
                            onToggleSelect = { id ->
                                expressiveSelectedUrls.update { cur -> if (id in cur) cur - id else cur + id }
                            },
                            onSelectAll = {
                                expressiveSelectedUrls.value = sources.map { it.sourceUrl }.toSet()
                            },
                            onInvertSelection = {
                                val allIds = sources.map { it.sourceUrl }.toSet()
                                expressiveSelectedUrls.update { cur -> allIds - cur }
                            },
                            onClearSelection = { expressiveSelectedUrls.value = emptySet() },
                            onToggleEnabled = { item, checked ->
                                sourceByUrl[item.id]?.let { enable(checked, it) }
                            },
                            onEditItem = { item -> sourceByUrl[item.id]?.let(::edit) },
                            itemMenuActions = listOf(
                                io.legado.app.ui.compose.components.ManageOverlayAction(
                                    "top",
                                    getString(R.string.to_top),
                                    androidx.compose.material.icons.Icons.Rounded.VerticalAlignTop,
                                ),
                                io.legado.app.ui.compose.components.ManageOverlayAction(
                                    "bottom",
                                    getString(R.string.to_bottom),
                                    androidx.compose.material.icons.Icons.Rounded.VerticalAlignBottom,
                                ),
                                io.legado.app.ui.compose.components.ManageOverlayAction(
                                    "delete",
                                    getString(R.string.delete),
                                    androidx.compose.material.icons.Icons.Rounded.DeleteOutline,
                                    isDestructive = true,
                                ),
                            ),
                            onItemMenuAction = { item, actionId ->
                                val src = sourceByUrl[item.id] ?: return@ExpressiveManageListScreen
                                when (actionId) {
                                    "top" -> toTop(src)
                                    "bottom" -> toBottom(src)
                                    "delete" -> del(src)
                                }
                            },
                            moreActions = listOf(
                                io.legado.app.ui.compose.components.ManageOverlayAction(
                                    "group_manage",
                                    getString(R.string.group_manage),
                                    androidx.compose.material.icons.Icons.Rounded.FolderOpen,
                                ),
                                io.legado.app.ui.compose.components.ManageOverlayAction(
                                    "import_local",
                                    getString(R.string.import_local),
                                    androidx.compose.material.icons.Icons.Rounded.FileOpen,
                                ),
                                io.legado.app.ui.compose.components.ManageOverlayAction(
                                    "import_online",
                                    getString(R.string.import_on_line),
                                    androidx.compose.material.icons.Icons.Rounded.CloudDownload,
                                ),
                                io.legado.app.ui.compose.components.ManageOverlayAction(
                                    "import_qr",
                                    getString(R.string.import_by_qr_code),
                                    androidx.compose.material.icons.Icons.Rounded.QrCodeScanner,
                                ),
                                io.legado.app.ui.compose.components.ManageOverlayAction(
                                    "import_default",
                                    getString(R.string.import_default_rule),
                                    androidx.compose.material.icons.Icons.Rounded.Restore,
                                ),
                                io.legado.app.ui.compose.components.ManageOverlayAction(
                                    "help",
                                    getString(R.string.help),
                                    androidx.compose.material.icons.Icons.AutoMirrored.Rounded.HelpOutline,
                                ),
                            ),
                            onMoreAction = { actionId ->
                                when (actionId) {
                                    "group_manage" -> showDialogFragment<GroupManageDialog>()
                                    "import_local" -> importDoc.launch {
                                        mode = HandleFileContract.FILE
                                        allowExtensions = arrayOf("txt", "json")
                                    }
                                    "import_online" -> showImportDialog()
                                    "import_qr" -> qrCodeResult.launch()
                                    "import_default" -> viewModel.importDefault()
                                    "help" -> showHelp("SourceMRssHelp")
                                }
                            },
                            batchActions = listOf(
                                io.legado.app.ui.compose.components.ManageOverlayAction(
                                    "enable",
                                    getString(R.string.enable_selection),
                                    androidx.compose.material.icons.Icons.Rounded.CheckCircleOutline,
                                ),
                                io.legado.app.ui.compose.components.ManageOverlayAction(
                                    "disable",
                                    getString(R.string.disable_selection),
                                    androidx.compose.material.icons.Icons.Rounded.Unpublished,
                                ),
                                io.legado.app.ui.compose.components.ManageOverlayAction(
                                    "top",
                                    getString(R.string.to_top),
                                    androidx.compose.material.icons.Icons.Rounded.VerticalAlignTop,
                                ),
                                io.legado.app.ui.compose.components.ManageOverlayAction(
                                    "bottom",
                                    getString(R.string.to_bottom),
                                    androidx.compose.material.icons.Icons.Rounded.VerticalAlignBottom,
                                ),
                                io.legado.app.ui.compose.components.ManageOverlayAction(
                                    "share",
                                    getString(R.string.share_selected_source),
                                    androidx.compose.material.icons.Icons.Rounded.Share,
                                ),
                                io.legado.app.ui.compose.components.ManageOverlayAction(
                                    "export",
                                    getString(R.string.export_selection),
                                    androidx.compose.material.icons.Icons.Rounded.Download,
                                ),
                            ),
                            onBatchAction = { actionId ->
                                val picked = selectedSources()
                                if (picked.isEmpty()) return@ExpressiveManageListScreen
                                when (actionId) {
                                    "enable" -> viewModel.enableSelection(picked)
                                    "disable" -> viewModel.disableSelection(picked)
                                    "top" -> viewModel.topSource(*picked.toTypedArray())
                                    "bottom" -> viewModel.bottomSource(*picked.toTypedArray())
                                    "share" -> viewModel.saveToFile(picked) { file, _ -> share(file) }
                                    "export" -> viewModel.saveToFile(picked) { file, name ->
                                        exportResult.launch {
                                            mode = HandleFileContract.EXPORT
                                            fileData = HandleFileContract.FileData(name, file, "application/json")
                                        }
                                    }
                                }
                            },
                            onBatchDelete = {
                                val picked = selectedSources()
                                if (picked.isNotEmpty()) {
                                    alert(titleResource = R.string.draw, messageResource = R.string.sure_del) {
                                        yesButton {
                                            viewModel.del(*picked.toTypedArray())
                                            expressiveSelectedUrls.value = emptySet()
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

    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        if (useExpressiveUi) return false
        menuInflater.inflate(R.menu.rss_source, menu)
        return super.onCompatCreateOptionsMenu(menu)
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        if (useExpressiveUi) return false
        groupMenu = menu.findItem(R.id.menu_group)?.subMenu
        upGroupMenu()
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.menu_add -> startActivity<RssSourceEditActivity>()
            R.id.menu_import_local -> importDoc.launch {
                mode = HandleFileContract.FILE
                allowExtensions = arrayOf("txt", "json")
            }

            R.id.menu_import_onLine -> showImportDialog()
            R.id.menu_import_qr -> qrCodeResult.launch()
            R.id.menu_group_manage -> showDialogFragment<GroupManageDialog>()
            R.id.menu_import_default -> viewModel.importDefault()
            R.id.menu_enabled_group -> {
                searchView.setQuery(getString(R.string.enabled), true)
            }

            R.id.menu_disabled_group -> {
                searchView.setQuery(getString(R.string.disabled), true)
            }

            R.id.menu_group_login -> {
                searchView.setQuery(getString(R.string.need_login), true)
            }

            R.id.menu_group_null -> {
                searchView.setQuery(getString(R.string.no_group), true)
            }

            R.id.menu_help -> showHelp("SourceMRssHelp")
            else -> if (item.groupId == R.id.source_group) {
                searchView.setQuery("group:${item.title}", true)
            }
        }
        return super.onCompatOptionsItemSelected(item)
    }

    override fun onMenuItemClick(item: MenuItem?): Boolean {
        when (item?.itemId) {
            R.id.menu_enable_selection -> viewModel.enableSelection(adapter.selection)
            R.id.menu_disable_selection -> viewModel.disableSelection(adapter.selection)
            R.id.menu_add_group -> selectionAddToGroups()
            R.id.menu_remove_group -> selectionRemoveFromGroups()
            R.id.menu_top_sel -> viewModel.topSource(*adapter.selection.toTypedArray())
            R.id.menu_bottom_sel -> viewModel.bottomSource(*adapter.selection.toTypedArray())
            R.id.menu_export_selection -> viewModel.saveToFile(adapter.selection) { file, name ->
                exportResult.launch {
                    mode = HandleFileContract.EXPORT
                    fileData = HandleFileContract.FileData(
                        name, file, "application/json"
                    )
                }
            }

            R.id.menu_share_source -> viewModel.saveToFile(adapter.selection) { file, name ->
                share(file)
            }

            R.id.menu_check_selected_interval -> adapter.checkSelectedInterval()
        }
        return true
    }

    private fun initRecyclerView() {
        binding.recyclerView.setEdgeEffectColor(primaryColor)
        binding.recyclerView.addItemDecoration(VerticalDivider(this))
        binding.recyclerView.adapter = adapter
        // When this page is opened, it is in selection mode
        val dragSelectTouchHelper: DragSelectTouchHelper =
            DragSelectTouchHelper(adapter.dragSelectCallback).setSlideArea(16, 50)
        dragSelectTouchHelper.attachToRecyclerView(binding.recyclerView)
        dragSelectTouchHelper.activeSlideSelect()
        // Note: need judge selection first, so add ItemTouchHelper after it.
        val itemTouchCallback = ItemTouchCallback(adapter)
        itemTouchCallback.isCanDrag = true
        ItemTouchHelper(itemTouchCallback).attachToRecyclerView(binding.recyclerView)
    }

    private fun initSearchView() {
        binding.titleBar.findViewById<SearchView>(R.id.search_view).let {
            it.applyTint(primaryTextColor)
            it.onActionViewExpanded()
            it.queryHint = getString(R.string.search_rss_source)
            it.clearFocus()
            it.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
                override fun onQueryTextSubmit(query: String?): Boolean {
                    return false
                }

                override fun onQueryTextChange(newText: String?): Boolean {
                    upSourceFlow(newText)
                    return false
                }
            })
        }
    }

    private fun initSelectActionBar() {
        binding.selectActionBar.setMainActionText(R.string.delete)
        binding.selectActionBar.inflateMenu(R.menu.rss_source_sel)
        binding.selectActionBar.setOnMenuItemClickListener(this)
        binding.selectActionBar.setCallBack(this)
    }

    private fun initGroupFlow() {
        lifecycleScope.launch {
            appDb.rssSourceDao.flowGroups().conflate().collect {
                groups.clear()
                groups.addAll(it)
                expressiveGroups.value = it.toList()
                if (!useExpressiveUi) {
                    upGroupMenu()
                }
            }
        }
    }

    @SuppressLint("InflateParams")
    private fun selectionAddToGroups() {
        alert(titleResource = R.string.add_group) {
            val alertBinding = DialogEditTextBinding.inflate(layoutInflater).apply {
                editView.setHint(R.string.group_name)
                editView.setFilterValues(groups.toList())
                editView.dropDownHeight = 180.dpToPx()
            }
            customView { alertBinding.root }
            okButton {
                alertBinding.editView.text?.toString()?.let {
                    if (it.isNotEmpty()) {
                        viewModel.selectionAddToGroups(adapter.selection, it)
                    }
                }
            }
            cancelButton()
        }
    }

    @SuppressLint("InflateParams")
    private fun selectionRemoveFromGroups() {
        alert(titleResource = R.string.remove_group) {
            val alertBinding = DialogEditTextBinding.inflate(layoutInflater).apply {
                editView.setHint(R.string.group_name)
                editView.setFilterValues(groups.toList())
                editView.dropDownHeight = 180.dpToPx()
            }
            customView { alertBinding.root }
            okButton {
                alertBinding.editView.text?.toString()?.let {
                    if (it.isNotEmpty()) {
                        viewModel.selectionRemoveFromGroups(adapter.selection, it)
                    }
                }
            }
            cancelButton()
        }
    }

    override fun selectAll(selectAll: Boolean) {
        if (selectAll) {
            adapter.selectAll()
        } else {
            adapter.revertSelection()
        }
    }

    override fun revertSelection() {
        adapter.revertSelection()
    }

    override fun onClickSelectBarMainAction() {
        delSourceDialog()
    }

    private fun delSourceDialog() {
        alert(titleResource = R.string.draw, messageResource = R.string.sure_del) {
            yesButton { viewModel.del(*adapter.selection.toTypedArray()) }
            noButton()
        }
    }

    private fun upGroupMenu() = groupMenu?.transaction { menu ->
        menu.removeGroup(R.id.source_group)
        groups.forEach {
            menu.add(R.id.source_group, Menu.NONE, Menu.NONE, it)
        }
    }

    private fun upSourceFlow(searchKey: String? = null) {
        sourceFlowJob?.cancel()
        sourceFlowJob = lifecycleScope.launch {
            when {
                searchKey.isNullOrBlank() -> {
                    appDb.rssSourceDao.flowAll()
                }

                searchKey == getString(R.string.enabled) -> {
                    appDb.rssSourceDao.flowEnabled()
                }

                searchKey == getString(R.string.disabled) -> {
                    appDb.rssSourceDao.flowDisabled()
                }

                searchKey == getString(R.string.need_login) -> {
                    appDb.rssSourceDao.flowLogin()
                }

                searchKey == getString(R.string.no_group) -> {
                    appDb.rssSourceDao.flowNoGroup()
                }

                searchKey.startsWith("group:") -> {
                    val key = searchKey.substringAfter("group:")
                    appDb.rssSourceDao.flowGroupSearch(key)
                }

                else -> {
                    appDb.rssSourceDao.flowSearch(searchKey)
                }
            }.catch {
                AppLog.put("订阅源管理界面更新数据出错", it)
            }.flowOn(IO).conflate().collect {
                if (useExpressiveUi) {
                    expressiveSources.value = it
                } else {
                    adapter.setItems(it, adapter.diffItemCallback)
                }
                delay(100)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!useExpressiveUi) {
            adapter.upResumed(true)
        }
    }

    override fun onPause() {
        if (!useExpressiveUi) {
            adapter.upResumed(false)
        }
        super.onPause()
    }

    override fun upCountView() {
        if (!useExpressiveUi) {
            binding.selectActionBar.upCountView(
                adapter.selection.size,
                adapter.itemCount
            )
        }
    }

    @SuppressLint("InflateParams")
    private fun showImportDialog() {
        val aCache = ACache.get(cacheDir = false)
        val cacheUrls: MutableList<String> = aCache
            .getAsString(importRecordKey)
            ?.splitNotBlank(",")
            ?.toMutableList() ?: mutableListOf()
        alert(titleResource = R.string.import_on_line) {
            val alertBinding = DialogEditTextBinding.inflate(layoutInflater).apply {
                editView.hint = "url"
                editView.setFilterValues(cacheUrls)
                editView.delCallBack = {
                    cacheUrls.remove(it)
                    aCache.put(importRecordKey, cacheUrls.joinToString(","))
                }
            }
            customView { alertBinding.root }
            okButton {
                val text = alertBinding.editView.text?.toString()
                text?.let {
                    if (it.isAbsUrl() && !cacheUrls.contains(it)) {
                        cacheUrls.add(0, it)
                        aCache.put(importRecordKey, cacheUrls.joinToString(","))
                    }
                    showDialogFragment(
                        ImportRssSourceDialog(it)
                    )
                }
            }
            cancelButton()
        }
    }

    override fun del(source: RssSource) {
        alert(R.string.draw) {
            setMessage(getString(R.string.sure_del) + "\n" + source.sourceName)
            noButton()
            yesButton {
                viewModel.del(source)
            }
        }
    }

    override fun edit(source: RssSource) {
        startActivity<RssSourceEditActivity> {
            putExtra("sourceUrl", source.sourceUrl)
        }
    }

    override fun enable(enable: Boolean, source: RssSource) {
        viewModel.enable(source.sourceUrl, enable)
    }

    override fun toTop(source: RssSource) {
        viewModel.topSource(source)
    }

    override fun toBottom(source: RssSource) {
        viewModel.bottomSource(source)
    }

    override fun move(sourceUrl: String, targetUrl: String, after: Boolean, onFinally: () -> Unit) {
        viewModel.move(sourceUrl, targetUrl, after, onFinally)
    }

    override fun reload() = upSourceFlow(
        if (useExpressiveUi) {
            expressiveState.value.searchQuery
        } else {
            binding.titleBar.findViewById<SearchView>(R.id.search_view).query.toString()
        }
    )

}
