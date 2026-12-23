package io.legado.app.ui.highlight

import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Unpublished
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.VerticalAlignTop

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.widget.PopupMenu
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.isGone
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme
import io.legado.app.utils.getPrefBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.HighlightRule
import io.legado.app.data.entities.HighlightRuleFile
import io.legado.app.databinding.ActivityHighlightRuleBinding
import io.legado.app.databinding.DialogEditTextBinding
import io.legado.app.help.DirectLinkUpload
import io.legado.app.lib.dialogs.alert
import io.legado.app.lib.theme.primaryColor
import io.legado.app.model.ReadBook
import io.legado.app.ui.association.ImportHighlightRuleDialog
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.highlight.edit.HighlightRuleEditDialog
import io.legado.app.ui.widget.SelectActionBar
import io.legado.app.ui.widget.recycler.DragSelectTouchHelper
import io.legado.app.ui.widget.recycler.ItemTouchCallback
import io.legado.app.ui.widget.recycler.VerticalDivider
import io.legado.app.utils.GSON
import io.legado.app.utils.isAbsUrl
import io.legado.app.utils.sendToClip
import io.legado.app.utils.share
import io.legado.app.utils.stackTraceStr
import io.legado.app.utils.setEdgeEffectColor
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

class HighlightRuleActivity :
    VMBaseActivity<ActivityHighlightRuleBinding, HighlightRuleViewModel>(),
    PopupMenu.OnMenuItemClickListener,
    SelectActionBar.CallBack,
    HighlightRuleAdapter.CallBack {

    override val binding by viewBinding(ActivityHighlightRuleBinding::inflate)
    override val viewModel by viewModels<HighlightRuleViewModel>()
    private val adapter by lazy { HighlightRuleAdapter(this, this) }
    private val importDoc = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri -> showDialogFragment(ImportHighlightRuleDialog(uri.toString())) }
    }
    private val exportResult = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            val url = uri.toString()
            alert(R.string.export_success) {
                if (url.isAbsUrl()) {
                    setMessage(DirectLinkUpload.getSummary())
                }
                val alertBinding = DialogEditTextBinding.inflate(layoutInflater).apply {
                    editView.hint = getString(R.string.path)
                    editView.setText(url)
                }
                customView { alertBinding.root }
                okButton { sendToClip(url) }
            }
        }
    }
    private var allRules: List<HighlightRule> = emptyList()
    private var activeGroup: String? = null

    private var useExpressiveUi = false

    override fun usesComposeContentView(): Boolean = AppConfig.isThumbFirstBookshelf

    private val expressiveRules = MutableStateFlow<List<HighlightRule>>(emptyList())
    private val expressiveSearchQuery = MutableStateFlow("")
    private val expressiveSelectedGroup = MutableStateFlow("")
    private val expressiveSelectedIds = MutableStateFlow<Set<String>>(emptySet())

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        useExpressiveUi = AppConfig.isThumbFirstBookshelf
        if (useExpressiveUi) {
            setupExpressiveUi()
            observeData()
            return
        }
        initRecyclerView()
        initSelectActionView()
        observeData()
    }

    private fun setupExpressiveUi() {
        val isLeftHanded = getPrefBoolean("thumbFirstLeftHanded", false)
        val amoledPureBlack = getPrefBoolean("thumbFirstAmoledBlack", false)
        setContentView(
            androidx.compose.ui.platform.ComposeView(this).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                setContent {
                    val rules by expressiveRules.collectAsStateWithLifecycle()
                    val query by expressiveSearchQuery.collectAsStateWithLifecycle()
                    val selectedGroup by expressiveSelectedGroup.collectAsStateWithLifecycle()
                    val selectedIds by expressiveSelectedIds.collectAsStateWithLifecycle()
                    val groups = rules.mapNotNull { it.group?.takeIf { g -> g.isNotBlank() } }.distinct()
                    val filtered = rules.filter { rule ->
                        val groupMatch = selectedGroup.isBlank() || rule.group == selectedGroup
                        val queryMatch = query.isBlank() ||
                            rule.getDisplayName().contains(query, ignoreCase = true) ||
                            rule.pattern.contains(query, ignoreCase = true)
                        groupMatch && queryMatch
                    }
                    val uiItems = filtered.map { rule ->
                        io.legado.app.ui.compose.components.ManageListItemUi(
                            id = rule.id.toString(),
                            title = rule.getDisplayName(),
                            subtitle = rule.pattern,
                            badge = rule.group?.takeIf { it.isNotBlank() }.orEmpty(),
                            enabled = rule.isEnabled,
                        )
                    }
                    val ruleById = filtered.associateBy { it.id.toString() }
                    val selectedRules = { filtered.filter { it.id.toString() in selectedIds } }

                    LegadoExpressiveTheme(amoledPureBlack = amoledPureBlack) {
                        io.legado.app.ui.compose.components.ExpressiveManageListScreen(
                            title = getString(R.string.highlight_rule),
                            items = uiItems,
                            selectedIds = selectedIds,
                            isLeftHanded = isLeftHanded,
                            searchQuery = query,
                            onSearchQueryChange = { q ->
                                expressiveSearchQuery.value = q
                                expressiveSelectedIds.value = emptySet()
                            },
                            groups = groups,
                            selectedGroup = selectedGroup,
                            onSelectGroup = { g ->
                                expressiveSelectedGroup.value = g
                                expressiveSelectedIds.value = emptySet()
                            },
                            onBack = { finish() },
                            onAddClick = {
                                showDialogFragment(HighlightRuleEditDialog.create(pattern = ""))
                            },
                            onItemClick = { item -> ruleById[item.id]?.let(::edit) },
                            onToggleSelect = { id ->
                                expressiveSelectedIds.update { cur -> if (id in cur) cur - id else cur + id }
                            },
                            onSelectAll = {
                                expressiveSelectedIds.value = filtered.map { it.id.toString() }.toSet()
                            },
                            onInvertSelection = {
                                val allIds = filtered.map { it.id.toString() }.toSet()
                                expressiveSelectedIds.update { cur -> allIds - cur }
                            },
                            onClearSelection = { expressiveSelectedIds.value = emptySet() },
                            onToggleEnabled = { item, checked ->
                                ruleById[item.id]?.let { rule -> update(rule.copy(isEnabled = checked)) }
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
                                    "export_all",
                                    getString(R.string.export_selection),
                                    androidx.compose.material.icons.Icons.Rounded.Download,
                                ),
                            ),
                            onMoreAction = { actionId ->
                                when (actionId) {
                                    "group_manage" -> showDialogFragment<HighlightGroupManageDialog>()
                                    "import_local" -> importDoc.launch {
                                        mode = HandleFileContract.FILE
                                        allowExtensions = arrayOf("json")
                                    }
                                    "export_all" -> exportRules(allRules)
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
                                    "enable" -> viewModel.enableSelection(picked, true).onSuccess { ReadBook.upHighlightRules() }
                                    "disable" -> viewModel.enableSelection(picked, false).onSuccess { ReadBook.upHighlightRules() }
                                    "top" -> viewModel.moveSelection(picked, true).onSuccess { ReadBook.upHighlightRules() }
                                    "bottom" -> viewModel.moveSelection(picked, false).onSuccess { ReadBook.upHighlightRules() }
                                    "share" -> shareRules(picked)
                                    "export" -> exportRules(picked)
                                }
                            },
                            onBatchDelete = {
                                val picked = selectedRules()
                                if (picked.isNotEmpty()) {
                                    alert(titleResource = R.string.highlight_rule, messageResource = R.string.sure_del) {
                                        noButton()
                                        yesButton {
                                            viewModel.delete(*picked.toTypedArray())
                                                .onSuccess { ReadBook.upHighlightRules() }
                                            expressiveSelectedIds.value = emptySet()
                                        }
                                    }
                                }
                            },
                        )
                    }
                }
            },
        )
    }

    private fun initRecyclerView() {
        binding.recyclerView.setEdgeEffectColor(primaryColor)
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = adapter
        binding.recyclerView.addItemDecoration(VerticalDivider(this))
        val itemTouchCallback = ItemTouchCallback(adapter).apply { isCanDrag = true }
        DragSelectTouchHelper(adapter.dragSelectCallback)
            .setSlideArea(16, 50)
            .also { helper ->
                helper.attachToRecyclerView(binding.recyclerView)
                helper.activeSlideSelect()
            }
        ItemTouchHelper(itemTouchCallback).attachToRecyclerView(binding.recyclerView)
    }

    private fun initSelectActionView() {
        binding.selectActionBar.setMainActionText(R.string.delete)
        binding.selectActionBar.inflateMenu(R.menu.replace_rule_sel)?.apply {
            findItem(R.id.menu_add_group)?.isVisible = false
            findItem(R.id.menu_remove_group)?.isVisible = false
        }
        binding.selectActionBar.setOnMenuItemClickListener(this)
        binding.selectActionBar.setCallBack(this)
    }

    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        if (useExpressiveUi) return false
        menuInflater.inflate(R.menu.highlight_rule, menu)
        return super.onCompatCreateOptionsMenu(menu)
    }

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.menu_add_highlight_rule) {
            showDialogFragment(HighlightRuleEditDialog.create(pattern = ""))
            return true
        }
        if (item.itemId == R.id.menu_import_local) {
            importDoc.launch {
                mode = HandleFileContract.FILE
                allowExtensions = arrayOf("json")
            }
            return true
        }
        if (item.itemId == R.id.menu_export_all) {
            exportRules(allRules)
            return true
        }
        if (item.itemId == R.id.menu_highlight_group_manage) {
            showDialogFragment<HighlightGroupManageDialog>()
            return true
        }
        if (item.itemId == R.id.menu_highlight_group_filter) {
            showGroupFilter()
            return true
        }
        return super.onCompatOptionsItemSelected(item)
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        val selection = adapter.selection
        when (item.itemId) {
            R.id.menu_enable_selection ->
                viewModel.enableSelection(selection, true).onSuccess { ReadBook.upHighlightRules() }
            R.id.menu_disable_selection ->
                viewModel.enableSelection(selection, false).onSuccess { ReadBook.upHighlightRules() }
            R.id.menu_top_sel ->
                viewModel.moveSelection(selection, true).onSuccess { ReadBook.upHighlightRules() }
            R.id.menu_bottom_sel ->
                viewModel.moveSelection(selection, false).onSuccess { ReadBook.upHighlightRules() }
            R.id.menu_export_selection -> exportRules(selection)
            R.id.menu_share_source -> shareRules(selection)
        }
        return true
    }

    override fun selectAll(selectAll: Boolean) {
        if (selectAll) adapter.selectAll() else adapter.revertSelection()
    }

    override fun revertSelection() = adapter.revertSelection()

    override fun onClickSelectBarMainAction() {
        alert(titleResource = R.string.highlight_rule, messageResource = R.string.sure_del) {
            noButton()
            yesButton {
                viewModel.delete(*adapter.selection.toTypedArray())
                    .onSuccess { ReadBook.upHighlightRules() }
            }
        }
    }

    private fun exportRules(rules: List<HighlightRule>) {
        if (rules.isEmpty()) {
            toastOnUi(R.string.highlight_rule_empty)
            return
        }
        exportResult.launch {
            mode = HandleFileContract.EXPORT
            fileData = HandleFileContract.FileData(
                "HighlightRules.json",
                GSON.toJson(
                    HighlightRuleFile(type = HighlightRuleFile.TYPE, rules = rules)
                ).toByteArray(),
                "application/json"
            )
        }
    }

    private fun shareRules(rules: List<HighlightRule>) {
        if (rules.isEmpty()) return
        val selected = rules.toList()
        viewModel.execute(scope = lifecycleScope) {
            File.createTempFile("highlightRules_", ".json", cacheDir).apply {
                writeText(GSON.toJson(HighlightRuleFile(type = HighlightRuleFile.TYPE, rules = selected)))
            }
        }.onSuccess {
            share(it)
        }.onError {
            toastOnUi(it.stackTraceStr)
        }
    }

    private fun observeData() {
        lifecycleScope.launch {
            appDb.highlightRuleDao.flowAll()
                .catch { AppLog.put("高亮规则界面更新数据出错", it) }
                .flowOn(IO)
                .conflate()
                .collect { rules ->
                    allRules = rules
                    if (useExpressiveUi) {
                        expressiveRules.value = rules
                    } else {
                        renderRules()
                    }
                }
        }
    }

    private fun renderRules() {
        if (activeGroup != null && activeGroup != UNGROUPED &&
            allRules.none { it.group == activeGroup }) {
            activeGroup = null
        }
        val rules = when (val group = activeGroup) {
            null -> allRules
            UNGROUPED -> allRules.filter { it.group.isNullOrBlank() }
            else -> allRules.filter { it.group == group }
        }
        binding.tvEmptyMsg.isGone = rules.isNotEmpty()
        adapter.setItems(rules, adapter.diffItemCallBack)
    }

    private fun showGroupFilter() {
        lifecycleScope.launch(IO) {
            val groups = appDb.highlightRuleDao.flowGroups().first()
            val choices = listOf(GroupChoice(getString(R.string.all), null),
                GroupChoice(getString(R.string.no_group), UNGROUPED)) +
                groups.map { GroupChoice("[$it]", it) }
            launch(kotlinx.coroutines.Dispatchers.Main) {
                alert(titleResource = R.string.highlight_rule_group_filter) {
                    items(choices) { _, choice, _ ->
                        activeGroup = choice.value
                        renderRules()
                    }
                }
            }
        }
    }

    override fun update(vararg rule: HighlightRule) {
        viewModel.update(*rule).onSuccess { ReadBook.upHighlightRules() }
    }

    override fun delete(rule: HighlightRule) {
        alert(R.string.highlight_rule) {
            setMessage(getString(R.string.sure_del) + "\n" + rule.getDisplayName())
            noButton()
            yesButton {
                viewModel.delete(rule).onSuccess { ReadBook.upHighlightRules() }
            }
        }
    }

    override fun edit(rule: HighlightRule) {
        showDialogFragment(HighlightRuleEditDialog.edit(rule.id))
    }

    override fun toTop(rule: HighlightRule) {
        viewModel.toTop(rule).onSuccess { ReadBook.upHighlightRules() }
    }

    override fun toBottom(rule: HighlightRule) {
        viewModel.toBottom(rule).onSuccess { ReadBook.upHighlightRules() }
    }

    override fun upCountView() {
        if (!useExpressiveUi) {
            binding.selectActionBar.upCountView(adapter.selection.size, adapter.itemCount)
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

    private data class GroupChoice(val title: String, val value: String?) {
        override fun toString() = title
    }

    private companion object {
        const val UNGROUPED = "\u0000"
    }
}
