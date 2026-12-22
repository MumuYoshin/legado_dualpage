package io.legado.app.ui.dict

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.text.method.LinkMovementMethod
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.textclassifier.TextClassifier
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.text.HtmlCompat
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.bumptech.glide.request.RequestOptions
import com.google.android.material.tabs.TabLayout
import io.legado.app.R
import io.legado.app.base.BaseDialogFragment
import io.legado.app.data.entities.DictRule
import io.legado.app.databinding.DialogDictBinding
import io.legado.app.help.GlideImageGetter
import io.legado.app.help.TextViewTagHandler
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.backgroundColor
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.widget.dialog.PhotoDialog
import io.legado.app.utils.dpToPx
import io.legado.app.utils.getPrefBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import io.legado.app.utils.setHtml
import io.legado.app.utils.setLayout
import io.legado.app.utils.setMarkdown
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.viewbindingdelegate.viewBinding
import io.noties.markwon.Markwon
import io.noties.markwon.ext.tables.TablePlugin
import io.noties.markwon.html.HtmlPlugin
import io.noties.markwon.image.glide.GlideImagesPlugin
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 词典
 */
class DictDialog() : BaseDialogFragment(R.layout.dialog_dict) {

    constructor(word: String) : this() {
        arguments = Bundle().apply {
            putString("word", word)
        }
    }

    private val viewModel by viewModels<DictViewModel>()
    private val binding by viewBinding(DialogDictBinding::bind)
    private var word: String? = null
    private val imgAvailableWidth by lazy {
        val textView = binding.tvDict
        textView.width - textView.paddingLeft - textView.paddingRight
    }
    private var initGetter = false
    private val glideImageGetter by lazy {
        initGetter = true
        GlideImageGetter(
            requireContext(),
            binding.tvDict,
            this@DictDialog.lifecycle,
            imgAvailableWidth
        )
    }

    private var useExpressiveUi = false
    private val expressiveState = MutableStateFlow(DictExpressiveState())
    private var expressiveRules: List<DictRule> = emptyList()

    override fun onStart() {
        super.onStart()
        if (useExpressiveUi) {
            setLayout(1f, ViewGroup.LayoutParams.MATCH_PARENT)
            dialog?.window?.setDimAmount(0f)
            dialog?.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        } else {
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        val isFromReader = activity is ReadBookActivity
        useExpressiveUi = if (isFromReader) {
            AppConfig.isComposeReaderOverlayEnabled
        } else {
            AppConfig.isThumbFirstBookshelf
        }
        if (!useExpressiveUi) {
            return super.onCreateView(inflater, container, savedInstanceState)
        }
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val state by expressiveState.collectAsStateWithLifecycle()
                DictExpressiveSheet(
                    state = state,
                    useEyeCareTheme = isFromReader,
                    isDarkTheme = AppConfig.isNightTheme,
                    onSelectTab = { index -> queryExpressiveTab(index) },
                    onDismiss = { dismissAllowingStateLoss() },
                )
            }
        }
    }

    private fun queryExpressiveTab(index: Int) {
        val rule = expressiveRules.getOrNull(index) ?: return
        val targetWord = word ?: return
        expressiveState.update { it.copy(selectedTabIndex = index, isLoading = true) }
        viewModel.dict(rule, targetWord) { raw ->
            val plain = HtmlCompat.fromHtml(raw, HtmlCompat.FROM_HTML_MODE_LEGACY).toString().trim()
            expressiveState.update { it.copy(isLoading = false, contentText = plain) }
        }
    }

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        word = arguments?.getString("word")
        if (word.isNullOrEmpty()) {
            toastOnUi(R.string.cannot_empty)
            dismiss()
            return
        }
        if (useExpressiveUi) {
            expressiveState.update {
                it.copy(
                    word = word.orEmpty(),
                    amoledPureBlack = requireContext().getPrefBoolean("thumbFirstAmoledBlack", false),
                    isLoading = true,
                )
            }
            viewModel.initData { rules ->
                expressiveRules = rules
                expressiveState.update {
                    it.copy(
                        tabNames = rules.map { r -> r.name },
                        isLoading = rules.isNotEmpty(),
                    )
                }
                if (rules.isNotEmpty()) {
                    queryExpressiveTab(0)
                }
            }
            return
        }
        binding.tvDict.movementMethod = LinkMovementMethod()
        binding.tabLayout.setBackgroundColor(backgroundColor)
        binding.tabLayout.setSelectedTabIndicatorColor(accentColor)
        binding.tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabReselected(tab: TabLayout.Tab) {
            }

            override fun onTabUnselected(tab: TabLayout.Tab) {
            }

            override fun onTabSelected(tab: TabLayout.Tab) {
                val dictRule = tab.tag as DictRule
                binding.rotateLoading.visible()
                viewModel.dict(dictRule, word!!) {
                    binding.rotateLoading.inVisible()
                    val contentTrimS = it.trimStart()
                    if (contentTrimS.startsWith("<md>")) {
                        val lastIndex = contentTrimS.lastIndexOf("<")
                        if (lastIndex < 4) {
                            binding.tvDict.text = contentTrimS
                            return@dict
                        }
                        val mark = contentTrimS.substring(4, lastIndex)
                        viewLifecycleOwner.lifecycleScope.launch {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                binding.tvDict.setTextClassifier(TextClassifier.NO_OP)
                            }
                            val markwon: Markwon
                            val markdown = withContext(IO) {
                                markwon = Markwon.builder(requireContext())
                                    .usePlugin(
                                        GlideImagesPlugin.create(
                                            Glide.with(requireContext())
                                                .applyDefaultRequestOptions(
                                                    RequestOptions()
                                                        .override(imgAvailableWidth)
                                                        .encodeQuality(88)
                                                )
                                        )
                                    )
                                    .usePlugin(HtmlPlugin.create())
                                    .usePlugin(TablePlugin.create(requireContext()))
                                    .build()
                                markwon.toMarkdown(mark)
                            }
                            binding.tvDict.setMarkdown(
                                markwon,
                                markdown,
                                imgOnLongClickListener = { source ->
                                    showDialogFragment(PhotoDialog(source))
                                }
                            )
                        }
                        return@dict
                    }
                    val textViewTagHandler = TextViewTagHandler(object : TextViewTagHandler.OnButtonClickListener {
                        override fun onButtonClick(name: String, click: String) {
                            viewModel.onButtonClick(dictRule, "button $name", click)
                        }
                    })
                    binding.tvDict.setHtml(
                        it,
                        glideImageGetter,
                        textViewTagHandler,
                        imgOnLongClickListener = { source ->
                            showDialogFragment(PhotoDialog(source))
                        },
                        imgOnClickListener = { click  ->
                            viewModel.onButtonClick(dictRule, "image", click)
                        }
                    )
                }
            }
        })
        viewModel.initData {
            it.forEach { d  ->
                binding.tabLayout.addTab(binding.tabLayout.newTab().apply {
                    text = d.name
                    tag = d
                })
            }
            setupTabLayoutMode(it.size)
        }
    }

    //根据已启用词典数动态选取布局
    private fun setupTabLayoutMode(dictCount: Int) {
        if (dictCount <= 4) {
            binding.tabLayout.tabMode = TabLayout.MODE_FIXED
            binding.tabLayout.tabGravity = TabLayout.GRAVITY_FILL
        } else {
            binding.tabLayout.tabMode = TabLayout.MODE_SCROLLABLE
            binding.tabLayout.tabGravity = TabLayout.GRAVITY_CENTER
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        if (initGetter) {
            glideImageGetter.clear()
        }
    }
}
