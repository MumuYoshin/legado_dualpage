package io.legado.app.ui.book.changecover

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.widget.Toolbar
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle.State.STARTED
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import io.legado.app.R
import io.legado.app.base.BaseDialogFragment
import io.legado.app.data.entities.SearchBook
import io.legado.app.databinding.DialogChangeCoverBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.primaryColor
import io.legado.app.utils.applyTint
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.setLayout
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val PREF_CHANGE_COVER_AMOLED_BLACK = "thumbFirstAmoledBlack"

/**
 * 换封面
 */
class ChangeCoverDialog() : BaseDialogFragment(R.layout.dialog_change_cover),
    Toolbar.OnMenuItemClickListener,
    CoverAdapter.CallBack {

    constructor(name: String, author: String) : this() {
        arguments = Bundle().apply {
            putString("name", name)
            putString("author", author)
        }
    }

    private val binding by viewBinding(DialogChangeCoverBinding::bind)
    private val callBack: CallBack? get() = activity as? CallBack
    private val viewModel: ChangeCoverViewModel by viewModels()
    private val adapter by lazy { CoverAdapter(requireContext(), this) }
    private var useExpressiveUi: Boolean = false
    private val expressiveItems = MutableStateFlow<List<SearchBook>>(emptyList())
    private val expressiveSearchState = MutableStateFlow(0)

    private val startStopMenuItem: MenuItem?
        get() = binding.toolBar.menu.findItem(R.id.menu_start_stop)

    override fun onStart() {
        super.onStart()
        setLayout(1f, ViewGroup.LayoutParams.MATCH_PARENT)
        if (useExpressiveUi) {
            dialog?.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setDimAmount(0f)
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        useExpressiveUi = AppConfig.isThumbFirstBookshelf
        if (!useExpressiveUi) {
            return super.onCreateView(inflater, container, savedInstanceState)
        }
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val items by expressiveItems.collectAsStateWithLifecycle()
                val searchState by expressiveSearchState.collectAsStateWithLifecycle()
                ChangeCoverExpressiveSheet(
                    items = items,
                    searchState = searchState,
                    amoledPureBlack = requireContext().getPrefBoolean(PREF_CHANGE_COVER_AMOLED_BLACK, false),
                    onSelectCover = ::changeTo,
                    onStartOrStopSearch = { viewModel.startOrStopSearch() },
                    onDismiss = { dismissAllowingStateLoss() },
                )
            }
        }
    }

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        viewModel.initData(arguments)
        if (useExpressiveUi) {
            initData()
            return
        }
        binding.toolBar.setBackgroundColor(primaryColor)
        binding.toolBar.setTitle(R.string.change_cover_source)
        initMenu()
        initView()
        initData()
    }

    private fun initMenu() {
        binding.toolBar.inflateMenu(R.menu.change_cover)
        binding.toolBar.menu.applyTint(requireContext())
        binding.toolBar.setOnMenuItemClickListener(this)
    }

    private fun initView() {
        binding.recyclerView.layoutManager = GridLayoutManager(requireContext(), 3)
        binding.recyclerView.adapter = adapter
    }

    private fun initData() {
        lifecycleScope.launch {
            lifecycle.currentStateFlow.first { it.isAtLeast(STARTED) }
            viewModel.dataFlow.conflate().collect {
                if (useExpressiveUi) {
                    expressiveItems.value = it
                } else {
                    adapter.setItems(it)
                }
                delay(1000)
            }
        }
    }

    override fun observeLiveBus() {
        super.observeLiveBus()
        viewModel.searchStateData.observe(viewLifecycleOwner) {
            if (useExpressiveUi) {
                expressiveSearchState.value = it
                return@observe
            }
            binding.refreshProgressBar.isAutoLoading = it == 1
            when (it) {
                1 -> {
                    startStopMenuItem?.let { item ->
                        item.setIcon(R.drawable.ic_stop_black_24dp)
                        item.setTitle(R.string.stop)
                    }
                }
                0 -> {
                    startStopMenuItem?.let { item ->
                        item.setIcon(R.drawable.ic_refresh_black_24dp)
                        item.setTitle(R.string.refresh)
                    }
                }
                2 -> {
                    startStopMenuItem?.let { item ->
                        item.setIcon(R.drawable.ic_play_outline_24dp)
                        item.setTitle(R.string.resume)
                    }
                }
            }
            binding.toolBar.menu.applyTint(requireContext())
        }

    }

    override fun onMenuItemClick(item: MenuItem?): Boolean {
        when (item?.itemId) {
            R.id.menu_start_stop -> viewModel.startOrStopSearch()
        }
        return false
    }

    override fun changeTo(coverUrl: String) {
        callBack?.coverChangeTo(coverUrl)
        dismissAllowingStateLoss()
    }

    interface CallBack {
        fun coverChangeTo(coverUrl: String)
    }
}