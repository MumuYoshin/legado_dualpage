package io.legado.app.ui.book.read

import android.content.Context
import android.content.DialogInterface
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import io.legado.app.R
import io.legado.app.base.BaseDialogFragment
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.data.appDb
import io.legado.app.data.entities.ReplaceRule
import io.legado.app.databinding.DialogRecyclerViewBinding
import io.legado.app.databinding.Item1lineTextAndCloseBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.dialogs.alert
import io.legado.app.lib.theme.primaryColor
import io.legado.app.model.ReadBook
import io.legado.app.ui.replace.edit.ReplaceEditActivity
import io.legado.app.utils.setLayout
import io.legado.app.utils.viewbindingdelegate.viewBinding

/**
 * 起效的替换规则
 */
class EffectiveReplacesDialog() : BaseDialogFragment(R.layout.dialog_recycler_view) {
    constructor(ids: List<Long>) : this() {
        arguments = Bundle().apply { putLongArray("sourceRuleIds", ids.toLongArray()) }
    }

    interface Callback {
        fun onEffectiveSourceRulesChanged()
    }

    private val sourceReplacement get() = arguments?.containsKey("sourceRuleIds") == true

    private val binding by viewBinding(DialogRecyclerViewBinding::bind)
    private val viewModel by activityViewModels<ReadBookViewModel>()
    private val adapter by lazy { ReplaceAdapter(requireContext()) }
    private val chineseConvert by lazy { ReplaceRule(0, "繁简转换") }

    private var isEdit = false

    private val editActivity =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (it.resultCode == AppCompatActivity.RESULT_OK) {
                isEdit = true
            }
        }

    private var useExpressiveUi = false
    private val expressiveItems = androidx.compose.runtime.mutableStateOf<List<io.legado.app.ui.book.read.compose.EffectiveReplaceItemUi>>(emptyList())

    override fun onStart() {
        super.onStart()
        if (useExpressiveUi) {
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            dialog?.window?.apply {
                setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
                setDimAmount(0f)
            }
        } else {
            setLayout(0.9f, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        useExpressiveUi = AppConfig.isComposeReaderOverlayEnabled
        if (!useExpressiveUi) {
            return super.onCreateView(inflater, container, savedInstanceState)
        }
        val effectiveReplaceRules = if (sourceReplacement) {
            appDb.replaceRuleDao.findByIds(*arguments!!.getLongArray("sourceRuleIds")!!)
        } else ReadBook.curTextChapter?.effectiveReplaceRules ?: emptyList()
        val initial = buildList {
            effectiveReplaceRules.forEach { rule ->
                add(io.legado.app.ui.book.read.compose.EffectiveReplaceItemUi(id = rule.id, name = rule.name))
            }
            if (!sourceReplacement && AppConfig.chineseConverterType > 0) {
                add(io.legado.app.ui.book.read.compose.EffectiveReplaceItemUi(id = 0L, name = chineseConvert.name, isChineseConvert = true))
            }
        }
        expressiveItems.value = initial
        return androidx.compose.ui.platform.ComposeView(requireContext()).apply {
            setViewCompositionStrategy(androidx.compose.ui.platform.ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                io.legado.app.ui.book.read.compose.EffectiveReplacesExpressiveSheet(
                    isDarkTheme = AppConfig.isReaderNightTheme,
                    items = expressiveItems.value,
                    onEditItem = { item ->
                        if (item.isChineseConvert) {
                            showChineseConvertAlert()
                        } else {
                            editActivity.launch(ReplaceEditActivity.startIntent(requireContext(), item.id))
                        }
                    },
                    onDisableItem = { item ->
                        isEdit = true
                        expressiveItems.value = expressiveItems.value.filterNot {
                            it.id == item.id && it.isChineseConvert == item.isChineseConvert
                        }
                        if (item.isChineseConvert) {
                            AppConfig.chineseConverterType = 0
                        } else {
                            appDb.replaceRuleDao.enable(item.id, false)
                        }
                    },
                    onDismiss = { dismissAllowingStateLoss() },
                )
            }
        }
    }

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        isEdit = savedInstanceState?.getBoolean("isEdit") == true
        if (useExpressiveUi) return
        binding.run {
            toolBar.setBackgroundColor(primaryColor)
            toolBar.setTitle(R.string.effective_replaces)
            recyclerView.layoutManager = LinearLayoutManager(requireContext())
            recyclerView.adapter = adapter
        }
        val effectiveReplaceRules = if (sourceReplacement) {
            appDb.replaceRuleDao.findByIds(*arguments!!.getLongArray("sourceRuleIds")!!)
        } else ReadBook.curTextChapter?.effectiveReplaceRules ?: emptyList()
        if (!sourceReplacement && AppConfig.chineseConverterType > 0) {
            adapter.setItems(effectiveReplaceRules + chineseConvert)
        } else {
            adapter.setItems(effectiveReplaceRules)
        }
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        if (isEdit) {
            if (sourceReplacement) (parentFragment as? Callback)?.onEffectiveSourceRulesChanged()
            else viewModel.replaceRuleChanged()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("isEdit", isEdit)
        super.onSaveInstanceState(outState)
    }
    
    private fun showChineseConvertAlert() {
        alert(titleResource = R.string.chinese_converter) {
            items(resources.getStringArray(R.array.chinese_mode).toList()) { _, i ->
                if (AppConfig.chineseConverterType != i) {
                    AppConfig.chineseConverterType = i
                    isEdit = true
                }
            }
        }
    }

    private inner class ReplaceAdapter(context: Context) :
        RecyclerAdapter<ReplaceRule, Item1lineTextAndCloseBinding>(context) {

        override fun getViewBinding(parent: ViewGroup): Item1lineTextAndCloseBinding {
            return Item1lineTextAndCloseBinding.inflate(inflater, parent, false)
        }

        override fun registerListener(holder: ItemViewHolder, binding: Item1lineTextAndCloseBinding) {
            binding.root.setOnClickListener {
                getItem(holder.layoutPosition)?.let { item ->
                    if (item == chineseConvert) {
                        showChineseConvertAlert()
                        return@let
                    }
                    editActivity.launch(ReplaceEditActivity.startIntent(requireContext(), item.id))
                }
            }
            binding.icClose.setOnClickListener {
                getItem(holder.layoutPosition)?.let { item ->
                    isEdit = true
                    removeItem(holder.layoutPosition)
                    if (item == chineseConvert) {
                        AppConfig.chineseConverterType = 0
                        return@let
                    }
                    item.isEnabled = false
                    appDb.replaceRuleDao.enable(item.id, false)
                }
            }
        }

        override fun convert(
            holder: ItemViewHolder,
            binding: Item1lineTextAndCloseBinding,
            item: ReplaceRule,
            payloads: MutableList<Any>
        ) {
            binding.textView.text = item.name
        }

    }

}
