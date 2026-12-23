package io.legado.app.ui.replace

import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.QrCodeScanner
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
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.widget.PopupMenu
import androidx.appcompat.widget.SearchView
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme
import io.legado.app.utils.getPrefBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.ReplaceRule
import io.legado.app.databinding.ActivityReplaceRuleBinding
import io.legado.app.databinding.DialogEditTextBinding
import io.legado.app.help.DirectLinkUpload
import io.legado.app.help.SourceSharePassphrase
import io.legado.app.help.book.ContentProcessor
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReplacePreviewConfig
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.lib.dialogs.alert
import io.legado.app.lib.dialogs.sourceSharePassphraseButton
import io.legado.app.lib.theme.primaryColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.ui.association.ImportReplaceRuleDialog
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.qrcode.QrCodeResult
import io.legado.app.ui.replace.edit.ReplaceEditActivity
import io.legado.app.ui.widget.SelectActionBar
import io.legado.app.ui.widget.recycler.DragSelectTouchHelper
import io.legado.app.ui.widget.recycler.ItemTouchCallback
import io.legado.app.ui.widget.recycler.VerticalDivider
import io.legado.app.utils.ACache
import io.legado.app.utils.GSON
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
import io.legado.app.utils.stackTraceStr
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.transaction
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import java.io.File

/**
 * 替换规则管理
 */
class ReplaceRuleActivity : VMBaseActivity<ActivityReplaceRuleBinding, ReplaceRuleViewModel>(),
    SearchView.OnQueryTextListener,
    PopupMenu.OnMenuItemClickListener,
    SelectActionBar.CallBack,
    ReplaceRuleAdapter.CallBack {
    override val binding by viewBinding(ActivityReplaceRuleBinding::inflate)
    override val viewModel by viewModels<ReplaceRuleViewModel>()
    private val importRecordKey = "replaceRuleRecordKey"
    private val adapter by lazy { ReplaceRuleAdapter(this, this) }
    private val searchView: SearchView by lazy {
        binding.titleBar.findViewById(R.id.search_view)
    }
    private var groups = arrayListOf<String>()
    private var groupMenu: SubMenu? = null
    private var replaceRuleFlowJob: Job? = null
    private var dataInit = false
    private val qrCodeResult = registerForActivityResult(QrCodeResult()) {
        it ?: return@registerForActivityResult
        showDialogFragment(ImportReplaceRuleDialog(it))
    }
    private val editActivity =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (it.resultCode == RESULT_OK) {
                setResult(RESULT_OK)
            }
        }
    private val importDoc = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            showDialogFragment(ImportReplaceRuleDialog(uri.toString()))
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
                        SourceSharePassphrase.Type.REPLACE_RULE,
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

    private val expressiveState = MutableStateFlow(ReplaceRuleExpressiveState())
    private val expressiveRules = MutableStateFlow<List<ReplaceRule>>(emptyList())
    private val expressiveSelectedIds = MutableStateFlow<Set<String>>(emptySet())

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        useExpressiveUi = AppConfig.isThumbFirstBookshelf
        if (useExpressiveUi) {
            setupExpressiveUi()
            observeReplaceRuleData()
            observeGroupData()
            return
        }
        initRecyclerView()
        initSearchView()
        initSelectActionView()
        observeReplaceRuleData()
        observeGroupData()
    }

    private fun setupExpressiveUi() {
        val isLeftHanded = getPrefBoolean("thumbFirstLeftHanded", false)
        val amoledPureBlack = getPrefBoolean("thumbFirstAmoledBlack", false)
        setContentView(
            androidx.compose.ui.platform.ComposeView(this).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                setContent {
                    val state by expressiveState.collectAsStateWithLifecycle()
                    val rules by expressiveRules.collectAsStateWithLifecycle()
                    val selectedIds by expressiveSelectedIds.collectAsStateWithLifecycle()
                    val uiItems = rules.map { rule ->
                        io.legado.app.ui.compose.components.ManageListItemUi(
                            id = rule.id.toString(),
                            title = rule.name,
                            subtitle = rule.pattern,
                            badge = rule.group?.takeIf { it.isNotBlank() }.orEmpty(),
                            enabled = rule.isEnabled,
                        )
                    }
                    val ruleById = rules.associateBy { it.id.toString() }
                    val selectedRules = { rules.filter { it.id.toString() in selectedIds } }

                    LegadoExpressiveTheme(amoledPureBlack = amoledPureBlack) {
                        io.legado.app.ui.compose.components.ExpressiveManageListScreen(
                            title = getString(R.string.replace_purify),
                            items = uiItems,
                            selectedIds = selectedIds,
                            isLeftHanded = isLeftHanded,
                            searchQuery = state.searchQuery,
                            searchPlaceholder = getString(R.string.replace_purify_search),
                            onSearchQueryChange = { q ->
                                expressiveState.update { it.copy(searchQuery = q) }
                                expressiveSelectedIds.value = emptySet()
                                observeReplaceRuleData(expressiveState.value.buildQueryKey())
                            },
                            groups = state.groups,
                            selectedGroup = state.selectedGroup,
                            onSelectGroup = { group ->
                                expressiveState.update { it.copy(selectedGroup = group) }
                                expressiveSelectedIds.value = emptySet()
                                observeReplaceRuleData(expressiveState.value.buildQueryKey())
                            },
                            onBack = { finish() },
                            onAddClick = {
                                editActivity.launch(ReplaceEditActivity.startIntent(this@ReplaceRuleActivity))
                            },
                            onItemClick = { item -> ruleById[item.id]?.let(::edit) },
                            onToggleSelect = { id ->
                                expressiveSelectedIds.update { cur -> if (id in cur) cur - id else cur + id }
                            },
                            onSelectAll = {
                                expressiveSelectedIds.value = rules.map { it.id.toString() }.toSet()
                            },
                            onInvertSelection = {
                                val allIds = rules.map { it.id.toString() }.toSet()
                                expressiveSelectedIds.update { cur -> allIds - cur }
                            },
                            onClearSelection = { expressiveSelectedIds.value = emptySet() },
                            onToggleEnabled = { item, checked ->
                                ruleById[item.id]?.let { rule ->
                                    viewModel.update(rule.copy(isEnabled = checked))
                                }
                            },
                            onEditItem = { item -> ruleById[item.id]?.let(::edit) },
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
                                val rule = ruleById[item.id] ?: return@ExpressiveManageListScreen
                                when (actionId) {
                                    "top" -> toTop(rule)
                                    "bottom" -> toBottom(rule)
                                    "delete" -> delete(rule)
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
                                    "help" -> showHelp("replaceRuleHelp")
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
                                val picked = selectedRules()
                                if (picked.isEmpty()) return@ExpressiveManageListScreen
                                when (actionId) {
                                    "enable" -> viewModel.enableSelection(picked)
                                    "disable" -> viewModel.disableSelection(picked)
                                    "top" -> viewModel.topSelect(picked)
                                    "bottom" -> viewModel.bottomSelect(picked)
                                    "share" -> shareRules(picked)
                                    "export" -> exportResult.launch {
                                        mode = HandleFileContract.EXPORT
                                        fileData = HandleFileContract.FileData(
                                            "exportReplaceRule.json",
                                            GSON.toJson(ReplacePreviewConfig.withSamples(picked)).toByteArray(),
                                            "application/json",
                                        )
                                    }
                                }
                            },
                            onBatchDelete = {
                                val picked = selectedRules()
                                if (picked.isNotEmpty()) {
                                    alert(titleResource = R.string.draw, messageResource = R.string.sure_del) {
                                        yesButton {
                                            viewModel.delSelection(picked)
                                            expressiveSelectedIds.value = emptySet()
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
        menuInflater.inflate(R.menu.replace_rule, menu)
        return super.onCompatCreateOptionsMenu(menu)
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        if (useExpressiveUi) return false
        groupMenu = menu.findItem(R.id.menu_group)?.subMenu
        menu.findItem(R.id.menu_manual_replace_rule)?.isChecked = AppConfig.manualReplaceRule
        upGroupMenu()
        return super.onPrepareOptionsMenu(menu)
    }

    private fun initRecyclerView() {
        binding.recyclerView.setEdgeEffectColor(primaryColor)
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = adapter
        binding.recyclerView.addItemDecoration(VerticalDivider(this))
        val itemTouchCallback = ItemTouchCallback(adapter)
        itemTouchCallback.isCanDrag = true
        val dragSelectTouchHelper: DragSelectTouchHelper =
            DragSelectTouchHelper(adapter.dragSelectCallback).setSlideArea(16, 50)
        dragSelectTouchHelper.attachToRecyclerView(binding.recyclerView)
        // When this page is opened, it is in selection mode
        dragSelectTouchHelper.activeSlideSelect()

        // Note: need judge selection first, so add ItemTouchHelper after it.
        ItemTouchHelper(itemTouchCallback).attachToRecyclerView(binding.recyclerView)
    }

    private fun initSearchView() {
        searchView.applyTint(primaryTextColor)
        searchView.queryHint = getString(R.string.replace_purify_search)
        searchView.setOnQueryTextListener(this)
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
        alert(titleResource = R.string.draw, messageResource = R.string.sure_del) {
            yesButton { viewModel.delSelection(adapter.selection) }
            noButton()
        }
    }

    private fun initSelectActionView() {
        binding.selectActionBar.setMainActionText(R.string.delete)
        binding.selectActionBar.inflateMenu(R.menu.replace_rule_sel)
        binding.selectActionBar.setOnMenuItemClickListener(this)
        binding.selectActionBar.setCallBack(this)
    }

    private fun observeReplaceRuleData(searchKey: String? = null) {
        dataInit = false
        replaceRuleFlowJob?.cancel()
        replaceRuleFlowJob = lifecycleScope.launch {
            when {
                searchKey.isNullOrEmpty() -> {
                    appDb.replaceRuleDao.flowAll()
                }

                searchKey == getString(R.string.enabled) -> {
                    appDb.replaceRuleDao.flowEnabled()
                }

                searchKey == getString(R.string.disabled) -> {
                    appDb.replaceRuleDao.flowDisabled()
                }

                searchKey == getString(R.string.no_group) -> {
                    appDb.replaceRuleDao.flowNoGroup()
                }

                searchKey.startsWith("group:") -> {
                    val groupName = searchKey.substringAfter("group:")
                    appDb.replaceRuleDao.flowGroupSearch(groupName)
                }

                else -> {
                    appDb.replaceRuleDao.flowSearch("%$searchKey%")
                }
            }.catch {
                AppLog.put("替换规则管理界面更新数据出错", it)
            }.flowOn(IO).conflate().collect {
                if (dataInit) {
                    setResult(RESULT_OK)
                }
                if (useExpressiveUi) {
                    expressiveRules.value = it
                } else {
                    adapter.setItems(it, adapter.diffItemCallBack)
                }
                dataInit = true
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

    private fun observeGroupData() {
        lifecycleScope.launch {
            appDb.replaceRuleDao.flowGroups().collect {
                groups.clear()
                groups.addAll(it)
                expressiveState.update { state -> state.copy(groups = it) }
                upGroupMenu()
            }
        }
    }

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.menu_add_replace_rule ->
                editActivity.launch(ReplaceEditActivity.startIntent(this))

            R.id.menu_group_manage -> showDialogFragment<GroupManageDialog>()
            R.id.menu_manual_replace_rule -> {
                AppConfig.manualReplaceRule = !AppConfig.manualReplaceRule
                item.isChecked = AppConfig.manualReplaceRule
                setResult(RESULT_OK)
                invalidateOptionsMenu()
            }
            R.id.menu_enabled_group -> {
                searchView.setQuery(getString(R.string.enabled), true)
            }

            R.id.menu_disabled_group -> {
                searchView.setQuery(getString(R.string.disabled), true)
            }
            R.id.menu_del_selection -> viewModel.delSelection(adapter.selection)
            R.id.menu_import_onLine -> showImportDialog()
            R.id.menu_import_local -> importDoc.launch {
                mode = HandleFileContract.FILE
                allowExtensions = arrayOf("txt", "json")
            }

            R.id.menu_import_qr -> qrCodeResult.launch()
            R.id.menu_help -> showHelp("replaceRuleHelp")
            R.id.menu_group_null -> {
                searchView.setQuery(getString(R.string.no_group), true)
            }

            else -> if (item.groupId == R.id.replace_group) {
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
            R.id.menu_top_sel -> viewModel.topSelect(adapter.selection)
            R.id.menu_bottom_sel -> viewModel.bottomSelect(adapter.selection)
            R.id.menu_share_source -> shareSelection()
            R.id.menu_export_selection -> exportResult.launch {
                mode = HandleFileContract.EXPORT
                fileData = HandleFileContract.FileData(
                    "exportReplaceRule.json",
                    GSON.toJson(ReplacePreviewConfig.withSamples(adapter.selection)).toByteArray(),
                    "application/json"
                )
            }
        }
        return false
    }

    private fun shareSelection() {
        shareRules(adapter.selection.toList())
    }

    private fun shareRules(rules: List<ReplaceRule>) {
        if (rules.isEmpty()) return
        viewModel.execute(scope = lifecycleScope) {
            File.createTempFile("replaceRule_", ".json", cacheDir).apply {
                writeText(GSON.toJson(ReplacePreviewConfig.withSamples(rules)))
            }
        }.onSuccess {
            share(it)
        }.onError {
            toastOnUi(it.stackTraceStr)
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

    private fun upGroupMenu() = groupMenu?.transaction { menu ->
        menu.removeGroup(R.id.replace_group)
        groups.forEach {
            menu.add(R.id.replace_group, Menu.NONE, Menu.NONE, it)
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
                        ImportReplaceRuleDialog(it)
                    )
                }
            }
            cancelButton()
        }
    }

    override fun onQueryTextChange(newText: String?): Boolean {
        observeReplaceRuleData(newText)
        return false
    }

    override fun onQueryTextSubmit(query: String?): Boolean {
        return false
    }

    override fun onDestroy() {
        super.onDestroy()
        Coroutine.async { ContentProcessor.upReplaceRules() }
    }

    override fun upCountView() {
        binding.selectActionBar.upCountView(
            adapter.selection.size,
            adapter.itemCount
        )
    }

    override fun enable(enable: Boolean, rule: ReplaceRule) {
        setResult(RESULT_OK)
        viewModel.enable(rule.id, enable)
    }

    override fun delete(rule: ReplaceRule) {
        alert(R.string.draw) {
            setMessage(getString(R.string.sure_del) + "\n" + rule.name)
            noButton()
            yesButton {
                setResult(RESULT_OK)
                viewModel.delete(rule)
            }
        }
    }

    override fun edit(rule: ReplaceRule) {
        setResult(RESULT_OK)
        editActivity.launch(ReplaceEditActivity.startIntent(this, rule.id))
    }

    override fun toTop(rule: ReplaceRule) {
        setResult(RESULT_OK)
        viewModel.toTop(rule)
    }

    override fun toBottom(rule: ReplaceRule) {
        setResult(RESULT_OK)
        viewModel.toBottom(rule)
    }

    override fun move(ruleId: Long, targetId: Long, after: Boolean, onFinally: () -> Unit) {
        setResult(RESULT_OK)
        viewModel.move(ruleId, targetId, after, onFinally)
    }

    override fun reload() = observeReplaceRuleData(searchView.query.toString())
}
