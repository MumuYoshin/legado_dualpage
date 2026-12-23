package io.legado.app.ui.dict.rule

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.activity.viewModels
import androidx.appcompat.widget.PopupMenu
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.DictRule
import io.legado.app.databinding.ActivityDictRuleBinding
import io.legado.app.databinding.DialogEditTextBinding
import io.legado.app.help.DirectLinkUpload
import io.legado.app.help.SourceSharePassphrase
import io.legado.app.lib.dialogs.alert
import io.legado.app.lib.dialogs.sourceSharePassphraseButton
import io.legado.app.lib.theme.primaryColor
import io.legado.app.ui.association.ImportDictRuleDialog
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.qrcode.QrCodeResult
import io.legado.app.ui.widget.SelectActionBar
import io.legado.app.ui.widget.recycler.DragSelectTouchHelper
import io.legado.app.ui.widget.recycler.ItemTouchCallback
import io.legado.app.ui.widget.recycler.VerticalDivider
import io.legado.app.utils.ACache
import io.legado.app.utils.GSON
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
import io.legado.app.utils.viewbindingdelegate.viewBinding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Unpublished
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.compose.components.ExpressiveManageListScreen
import io.legado.app.ui.compose.components.ManageListItemUi
import io.legado.app.ui.compose.components.ManageOverlayAction
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme
import io.legado.app.utils.getPrefBoolean
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

class DictRuleActivity : VMBaseActivity<ActivityDictRuleBinding, DictRuleViewModel>(),
    PopupMenu.OnMenuItemClickListener,
    SelectActionBar.CallBack,
    DictRuleAdapter.CallBack {

    override val viewModel by viewModels<DictRuleViewModel>()
    override val binding by viewBinding(ActivityDictRuleBinding::inflate)
    private var useExpressiveUi = false

    override fun usesComposeContentView(): Boolean = AppConfig.isThumbFirstBookshelf

    private val expressiveRules = MutableStateFlow<List<DictRule>>(emptyList())
    private val expressiveSearchQuery = MutableStateFlow("")
    private val expressiveSelectedIds = MutableStateFlow<Set<String>>(emptySet())
    private val importRecordKey = "dictRuleUrls"
    private val adapter by lazy { DictRuleAdapter(this, this) }
    private val qrCodeResult = registerForActivityResult(QrCodeResult()) {
        it ?: return@registerForActivityResult
        showDialogFragment(ImportDictRuleDialog(it))
    }
    private val importDoc = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            showDialogFragment(ImportDictRuleDialog(uri.toString()))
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
                        SourceSharePassphrase.Type.DICT_RULE,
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

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        useExpressiveUi = AppConfig.isThumbFirstBookshelf
        if (useExpressiveUi) {
            setupExpressiveUi()
            observeDictRuleData()
            return
        }
        initRecyclerView()
        initSelectActionView()
        observeDictRuleData()
    }

    private fun setupExpressiveUi() {
        val isLeftHanded = getPrefBoolean("thumbFirstLeftHanded", false)
        val amoledPureBlack = getPrefBoolean("thumbFirstAmoledBlack", false)
        setContentView(
            ComposeView(this).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                setContent {
                    val rules by expressiveRules.collectAsStateWithLifecycle()
                    val query by expressiveSearchQuery.collectAsStateWithLifecycle()
                    val selectedIds by expressiveSelectedIds.collectAsStateWithLifecycle()
                    val filtered = if (query.isBlank()) {
                        rules
                    } else {
                        rules.filter {
                            it.name.contains(query, ignoreCase = true) ||
                                it.urlRule.contains(query, ignoreCase = true)
                        }
                    }
                    val uiItems = filtered.map { rule ->
                        ManageListItemUi(
                            id = rule.name,
                            title = rule.name,
                            subtitle = rule.urlRule,
                            enabled = rule.enabled,
                        )
                    }
                    val ruleById = filtered.associateBy { it.name }
                    val selectedRules = { filtered.filter { it.name in selectedIds } }

                    LegadoExpressiveTheme(amoledPureBlack = amoledPureBlack) {
                        ExpressiveManageListScreen(
                            title = getString(R.string.dict_rule),
                            items = uiItems,
                            selectedIds = selectedIds,
                            isLeftHanded = isLeftHanded,
                            searchQuery = query,
                            onSearchQueryChange = { q ->
                                expressiveSearchQuery.value = q
                                expressiveSelectedIds.value = emptySet()
                            },
                            onBack = { finish() },
                            onAddClick = { showDialogFragment<DictRuleEditDialog>() },
                            onItemClick = { item -> ruleById[item.id]?.let(::edit) },
                            onToggleSelect = { id ->
                                expressiveSelectedIds.update { cur ->
                                    if (id in cur) cur - id else cur + id
                                }
                            },
                            onSelectAll = {
                                expressiveSelectedIds.value = filtered.map { it.name }.toSet()
                            },
                            onInvertSelection = {
                                val allIds = filtered.map { it.name }.toSet()
                                expressiveSelectedIds.update { cur -> allIds - cur }
                            },
                            onClearSelection = { expressiveSelectedIds.value = emptySet() },
                            onToggleEnabled = { item, checked ->
                                ruleById[item.id]?.let { rule ->
                                    viewModel.update(rule.copy(enabled = checked))
                                }
                            },
                            onEditItem = { item -> ruleById[item.id]?.let(::edit) },
                            itemMenuActions = listOf(
                                ManageOverlayAction("delete", getString(R.string.delete), Icons.Rounded.DeleteOutline, isDestructive = true),
                            ),
                            onItemMenuAction = { item, actionId ->
                                val rule = ruleById[item.id] ?: return@ExpressiveManageListScreen
                                if (actionId == "delete") delete(rule)
                            },
                            moreActions = listOf(
                                ManageOverlayAction("import_local", getString(R.string.import_local), Icons.Rounded.FileOpen),
                                ManageOverlayAction("import_online", getString(R.string.import_on_line), Icons.Rounded.CloudDownload),
                                ManageOverlayAction("import_qr", getString(R.string.import_by_qr_code), Icons.Rounded.QrCodeScanner),
                                ManageOverlayAction("import_default", getString(R.string.import_default_rule), Icons.Rounded.Restore),
                                ManageOverlayAction("help", getString(R.string.help), Icons.AutoMirrored.Rounded.HelpOutline),
                            ),
                            onMoreAction = { actionId ->
                                when (actionId) {
                                    "import_local" -> importDoc.launch {
                                        mode = HandleFileContract.FILE
                                        allowExtensions = arrayOf("txt", "json")
                                    }
                                    "import_online" -> showImportDialog()
                                    "import_qr" -> qrCodeResult.launch()
                                    "import_default" -> viewModel.importDefault()
                                    "help" -> showHelp("dictRuleHelp")
                                }
                            },
                            batchActions = listOf(
                                ManageOverlayAction("enable", getString(R.string.enable_selection), Icons.Rounded.CheckCircleOutline),
                                ManageOverlayAction("disable", getString(R.string.disable_selection), Icons.Rounded.Unpublished),
                                ManageOverlayAction("share", getString(R.string.share_selected_source), Icons.Rounded.Share),
                                ManageOverlayAction("export", getString(R.string.export_selection), Icons.Rounded.Download),
                            ),
                            onBatchAction = { actionId ->
                                val picked = selectedRules()
                                if (picked.isEmpty()) return@ExpressiveManageListScreen
                                when (actionId) {
                                    "enable" -> viewModel.enableSelection(*picked.toTypedArray())
                                    "disable" -> viewModel.disableSelection(*picked.toTypedArray())
                                    "share" -> shareRules(picked)
                                    "export" -> exportResult.launch {
                                        mode = HandleFileContract.EXPORT
                                        fileData = HandleFileContract.FileData(
                                            "exportDictRule.json",
                                            GSON.toJson(picked).toByteArray(),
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
                                            viewModel.delete(*picked.toTypedArray())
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
        menuInflater.inflate(R.menu.dict_rule, menu)
        return super.onCompatCreateOptionsMenu(menu)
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


    private fun initSelectActionView() {
        binding.selectActionBar.setMainActionText(R.string.delete)
        binding.selectActionBar.inflateMenu(R.menu.dict_rule_sel)
        binding.selectActionBar.setOnMenuItemClickListener(this)
        binding.selectActionBar.setCallBack(this)
    }

    private fun observeDictRuleData() {
        lifecycleScope.launch {
            appDb.dictRuleDao.flowAll().catch {
                AppLog.put("字典规则获取数据失败\n${it.localizedMessage}", it)
            }.flowOn(IO).collect {
                if (useExpressiveUi) {
                    expressiveRules.value = it
                } else {
                    adapter.setItems(it, adapter.diffItemCallBack)
                }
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

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.menu_add -> showDialogFragment<DictRuleEditDialog>()
            R.id.menu_import_local -> importDoc.launch {
                mode = HandleFileContract.FILE
                allowExtensions = arrayOf("txt", "json")
            }

            R.id.menu_import_onLine -> showImportDialog()
            R.id.menu_import_qr -> qrCodeResult.launch()
            R.id.menu_import_default -> viewModel.importDefault()
            R.id.menu_help -> showHelp("dictRuleHelp")
        }
        return super.onCompatOptionsItemSelected(item)
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.menu_enable_selection -> {
                viewModel.enableSelection(*adapter.selection.toTypedArray())
            }

            R.id.menu_disable_selection -> {
                viewModel.disableSelection(*adapter.selection.toTypedArray())
            }

            R.id.menu_share_source -> shareSelection()
            R.id.menu_export_selection -> exportResult.launch {
                mode = HandleFileContract.EXPORT
                fileData = HandleFileContract.FileData(
                    "exportDictRule.json",
                    GSON.toJson(adapter.selection).toByteArray(),
                    "application/json"
                )
            }
        }
        return true
    }

    private fun shareSelection() {
        shareRules(adapter.selection.toList())
    }

    private fun shareRules(rules: List<DictRule>) {
        if (rules.isEmpty()) return
        viewModel.execute(scope = lifecycleScope) {
            File.createTempFile("dictRule_", ".json", cacheDir).apply {
                writeText(GSON.toJson(rules))
            }
        }.onSuccess {
            share(it)
        }.onError {
            toastOnUi(it.stackTraceStr)
        }
    }

    override fun onClickSelectBarMainAction() {
        viewModel.delete(*adapter.selection.toTypedArray())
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

    override fun update(vararg rule: DictRule) {
        viewModel.update(*rule)
    }

    override fun delete(rule: DictRule) {
        alert(R.string.draw) {
            setMessage(getString(R.string.sure_del) + "\n" + rule.name)
            noButton()
            yesButton {
                viewModel.delete(rule)
            }
        }
    }

    override fun edit(rule: DictRule) {
        showDialogFragment(DictRuleEditDialog(rule.name))
    }

    override fun upOrder() {
        viewModel.upSortNumber()
    }

    override fun upCountView() {
        binding.selectActionBar.upCountView(
            adapter.selection.size,
            adapter.itemCount
        )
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
                        ImportDictRuleDialog(it)
                    )
                }
            }
            cancelButton()
        }
    }
}
