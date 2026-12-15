package io.legado.app.ui.main.my

import android.content.SharedPreferences
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.preference.MultiSelectListPreference
import androidx.preference.PreferenceGroup
import androidx.preference.Preference
import io.legado.app.R
import io.legado.app.base.BaseFragment
import io.legado.app.constant.EventBus
import io.legado.app.constant.PreferKey
import io.legado.app.databinding.FragmentMyConfigBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.help.config.ThemeConfig
import io.legado.app.lib.dialogs.selector
import io.legado.app.lib.prefs.NameListPreference
import io.legado.app.lib.prefs.SwitchPreference
import io.legado.app.lib.prefs.fragment.PreferenceFragment
import io.legado.app.lib.theme.primaryColor
import io.legado.app.service.McpService
import io.legado.app.service.AutoTaskScheduler
import io.legado.app.service.WebService
import io.legado.app.ui.about.checkAppUpdate
import io.legado.app.ui.about.AboutActivity
import io.legado.app.ui.about.ReadRecordActivity
import io.legado.app.ui.autoTask.AutoTaskActivity
import io.legado.app.ui.book.bookmark.AllBookmarkActivity
import io.legado.app.ui.book.source.manage.BookSourceActivity
import io.legado.app.ui.book.toc.rule.TxtTocRuleActivity
import io.legado.app.ui.config.ConfigActivity
import io.legado.app.ui.config.ConfigTag
import io.legado.app.ui.dict.rule.DictRuleActivity
import io.legado.app.ui.file.FileManageActivity
import io.legado.app.ui.main.MainFragmentInterface
import io.legado.app.ui.replace.ReplaceRuleActivity
import io.legado.app.utils.LogUtils
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.getPrefString
import io.legado.app.utils.getPrefStringSet
import io.legado.app.utils.observeEventSticky
import io.legado.app.utils.openUrl
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.putPrefString
import io.legado.app.utils.putPrefStringSet
import io.legado.app.utils.sendToClip
import io.legado.app.utils.setEdgeEffectColor
import io.legado.app.utils.showHelp
import io.legado.app.utils.startActivity
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

private const val PREF_THUMB_FIRST_LEFT_HANDED = "thumbFirstLeftHanded"
private const val PREF_THUMB_FIRST_AMOLED_BLACK = "thumbFirstAmoledBlack"

class MyFragment() : BaseFragment(R.layout.fragment_my_config), MainFragmentInterface {

    constructor(position: Int) : this() {
        val bundle = Bundle()
        bundle.putInt("position", position)
        arguments = bundle
    }

    override val position: Int? get() = arguments?.getInt("position")

    private val binding by viewBinding(FragmentMyConfigBinding::bind)
    private var useExpressiveUi: Boolean = false
    private val expressiveState = MutableStateFlow(MyUiState())

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        useExpressiveUi = AppConfig.isThumbFirstBookshelf
        if (!useExpressiveUi) {
            return super.onCreateView(inflater, container, savedInstanceState)
        }
        refreshExpressiveState()
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val state by expressiveState.collectAsStateWithLifecycle()
                MyExpressiveScreen(
                    uiState = state,
                    onItemClick = ::handleMyItemClick,
                    onWebServiceToggle = ::toggleWebService,
                    onWebServiceAddressAction = ::showWebServiceAddressActions,
                    onMcpServiceToggle = ::toggleMcpService,
                    onMcpServiceAddressAction = ::copyMcpServiceAddress,
                    onAutoTaskServiceToggle = ::toggleAutoTaskService,
                    onSelectThemeMode = ::selectThemeMode,
                    onToggleHiddenInMore = ::toggleHiddenInMore,
                    onHelpClick = { showHelp("appHelp") },
                )
            }
        }
    }

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        if (useExpressiveUi) {
            observeEventSticky<String>(EventBus.WEB_SERVICE) {
                expressiveState.update {
                    it.copy(
                        webServiceRunning = WebService.isRun,
                        webServiceAddress = if (WebService.isRun) WebService.hostAddress else "",
                    )
                }
            }
            observeEventSticky<String>(EventBus.MCP_SERVICE) {
                expressiveState.update {
                    it.copy(
                        mcpServiceRunning = McpService.isRun,
                        mcpServiceAddress = if (McpService.isRun) McpService.hostAddress else "",
                    )
                }
            }
            return
        }
        setSupportToolbar(binding.titleBar.toolbar)
        val fragmentTag = "prefFragment"
        var preferenceFragment = childFragmentManager.findFragmentByTag(fragmentTag)
        if (preferenceFragment == null) preferenceFragment = MyPreferenceFragment()
        childFragmentManager.beginTransaction()
            .replace(R.id.pre_fragment, preferenceFragment, fragmentTag).commit()
    }

    override fun onResume() {
        super.onResume()
        if (useExpressiveUi) {
            refreshExpressiveState()
        }
    }

    override fun onCompatCreateOptionsMenu(menu: Menu) {
        if (useExpressiveUi) return
        menuInflater.inflate(R.menu.main_my, menu)
    }

    override fun onCompatOptionsItemSelected(item: MenuItem) {
        if (useExpressiveUi) return
        when (item.itemId) {
            R.id.menu_help -> showHelp("appHelp")
            R.id.menu_customize_my -> (childFragmentManager.findFragmentByTag("prefFragment")
                as? MyPreferenceFragment)?.showCustomization()
        }
    }

    private fun refreshExpressiveState() {
        val ctx = context ?: return
        val hiddenKeys = ctx.getPrefStringSet(
            PreferKey.myMoreItems,
            DEFAULT_MY_MORE_ITEMS.toMutableSet(),
        )?.toSet() ?: DEFAULT_MY_MORE_ITEMS
        expressiveState.value = MyUiState(
            amoledPureBlack = ctx.getPrefBoolean(PREF_THUMB_FIRST_AMOLED_BLACK, false),
            isLeftHanded = ctx.getPrefBoolean(PREF_THUMB_FIRST_LEFT_HANDED, false),
            themeModeValue = ctx.getPrefString(PreferKey.themeMode, "0") ?: "0",
            webServiceRunning = WebService.isRun,
            webServiceAddress = if (WebService.isRun) WebService.hostAddress else "",
            mcpServiceRunning = McpService.isRun,
            mcpServiceAddress = if (McpService.isRun) McpService.hostAddress else "",
            autoTaskServiceEnabled = ctx.getPrefBoolean(PreferKey.autoTaskService, false),
            hiddenInMoreKeys = hiddenKeys,
        )
    }

    private fun handleMyItemClick(spec: MyItemSpec) {
        when (spec) {
            MyItemSpec.MY_MORE -> startActivity<ConfigActivity> { putExtra("configTag", ConfigTag.MY_MORE) }
            MyItemSpec.CHECK_UPDATE -> checkAppUpdate()
            MyItemSpec.CHECK_BETA_UPDATE -> checkAppUpdate(beta = true)
            MyItemSpec.BOOK_SOURCE_MANAGE -> startActivity<BookSourceActivity>()
            MyItemSpec.AUTO_TASK_MANAGE -> startActivity<AutoTaskActivity>()
            MyItemSpec.REPLACE_MANAGE -> startActivity<ReplaceRuleActivity>()
            MyItemSpec.DICT_RULE_MANAGE -> startActivity<DictRuleActivity>()
            MyItemSpec.TXT_TOC_RULE_MANAGE -> startActivity<TxtTocRuleActivity>()
            MyItemSpec.BOOKMARK -> startActivity<AllBookmarkActivity>()
            MyItemSpec.OTHER_SETTING -> startActivity<ConfigActivity> {
                putExtra("configTag", ConfigTag.OTHER_CONFIG)
            }
            MyItemSpec.WEB_DAV_SETTING -> startActivity<ConfigActivity> {
                putExtra("configTag", ConfigTag.BACKUP_CONFIG)
            }
            MyItemSpec.THEME_SETTING -> startActivity<ConfigActivity> {
                putExtra("configTag", ConfigTag.THEME_CONFIG)
            }
            MyItemSpec.FILE_MANAGE -> startActivity<FileManageActivity>()
            MyItemSpec.READ_RECORD -> startActivity<ReadRecordActivity>()
            MyItemSpec.ABOUT -> startActivity<AboutActivity>()
            MyItemSpec.EXIT -> activity?.finish()
            else -> Unit
        }
    }

    private fun toggleWebService(enabled: Boolean) {
        val ctx = context ?: return
        ctx.putPrefBoolean(PreferKey.webService, enabled)
        if (enabled) {
            WebService.start(ctx)
        } else {
            WebService.stop(ctx)
        }
        expressiveState.update {
            it.copy(
                webServiceRunning = enabled,
                webServiceAddress = if (enabled) WebService.hostAddress else "",
            )
        }
    }

    private fun showWebServiceAddressActions() {
        val ctx = context ?: return
        if (!WebService.isRun) return
        val address = WebService.hostAddress
        ctx.selector(arrayListOf("复制地址", "浏览器打开")) { _, i ->
            when (i) {
                0 -> ctx.sendToClip(address)
                1 -> ctx.openUrl(address)
            }
        }
    }

    private fun toggleMcpService(enabled: Boolean) {
        val ctx = context ?: return
        ctx.putPrefBoolean(PreferKey.mcpService, enabled)
        if (enabled) {
            McpService.start(ctx)
        } else {
            McpService.stop(ctx)
        }
        expressiveState.update {
            it.copy(
                mcpServiceRunning = enabled,
                mcpServiceAddress = if (enabled) McpService.hostAddress else "",
            )
        }
    }

    private fun copyMcpServiceAddress() {
        val ctx = context ?: return
        if (!McpService.isRun) return
        ctx.sendToClip(McpService.hostAddress)
    }

    private fun toggleAutoTaskService(enabled: Boolean) {
        val ctx = context ?: return
        ctx.putPrefBoolean(PreferKey.autoTaskService, enabled)
        val appContext = ctx.applicationContext
        if (enabled) {
            Coroutine.async { AutoTaskScheduler.refresh(appContext) }
        } else {
            AutoTaskScheduler.cancelAll(appContext)
        }
        expressiveState.update { it.copy(autoTaskServiceEnabled = enabled) }
    }

    private fun selectThemeMode(value: String) {
        val ctx = context ?: return
        ctx.putPrefString(PreferKey.themeMode, value)
        expressiveState.update { it.copy(themeModeValue = value) }
        view?.post { ThemeConfig.applyDayNight(ctx) }
    }

    private fun toggleHiddenInMore(key: String, hidden: Boolean) {
        val ctx = context ?: return
        val updated = expressiveState.value.hiddenInMoreKeys.toMutableSet()
        if (hidden) updated.add(key) else updated.remove(key)
        ctx.putPrefStringSet(PreferKey.myMoreItems, updated)
        expressiveState.update { it.copy(hiddenInMoreKeys = updated.toSet()) }
    }


    /**
     * 配置
     */
    class MyPreferenceFragment : PreferenceFragment(),
        SharedPreferences.OnSharedPreferenceChangeListener {

        private val isMore: Boolean
            get() = activity?.intent?.getStringExtra("configTag") == ConfigTag.MY_MORE
        private lateinit var customization: MultiSelectListPreference

        fun showCustomization() = onDisplayPreferenceDialog(customization)

        private fun applyVisibility(group: PreferenceGroup = preferenceScreen) {
            val moreItems = customization.values
            repeat(group.preferenceCount) { index ->
                val preference = group.getPreference(index)
                if (preference is PreferenceGroup) {
                    applyVisibility(preference)
                    preference.isVisible = (0 until preference.preferenceCount)
                        .any { preference.getPreference(it).isVisible }
                } else {
                    preference.isVisible = when (preference.key) {
                        PreferKey.myMoreItems -> false
                        "myMore", "exit" -> !isMore
                        else -> (preference.key in moreItems) == isMore
                    }
                }
            }
        }

        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            putPrefBoolean(PreferKey.webService, WebService.isRun)
            putPrefBoolean(PreferKey.mcpService, McpService.isRun)
            addPreferencesFromResource(R.xml.pref_main)
            if (isMore) activity?.setTitle(R.string.reader_menu_more)
            val available = mutableListOf<Preference>()
            fun collect(group: PreferenceGroup) {
                repeat(group.preferenceCount) { index ->
                    val preference = group.getPreference(index)
                    if (preference is PreferenceGroup) collect(preference)
                    else if (preference.key !in setOf("exit", "myMore")) available.add(preference)
                }
            }
            collect(preferenceScreen)
            customization = MultiSelectListPreference(requireContext()).apply {
                key = PreferKey.myMoreItems
                title = getString(R.string.customize_my)
                dialogTitle = getString(R.string.my_more_items)
                entries = available.map { it.title }.toTypedArray()
                entryValues = available.map { it.key }.toTypedArray()
                setDefaultValue(setOf("check_update", "check_beta_update"))
                isVisible = false
            }
            preferenceScreen.addPreference(customization)
            applyVisibility()
            findPreference<SwitchPreference>("webService")?.onLongClick {
                if (!WebService.isRun) {
                    return@onLongClick false
                }
                context?.selector(arrayListOf("复制地址", "浏览器打开")) { _, i ->
                    when (i) {
                        0 -> context?.sendToClip(it.summary.toString())
                        1 -> context?.openUrl(it.summary.toString())
                    }
                }
                true
            }
            observeEventSticky<String>(EventBus.WEB_SERVICE) {
                findPreference<SwitchPreference>(PreferKey.webService)?.let {
                    it.isChecked = WebService.isRun
                    it.summary = if (WebService.isRun) {
                        WebService.hostAddress
                    } else {
                        getString(R.string.web_service_desc)
                    }
                }
            }
            findPreference<SwitchPreference>(PreferKey.mcpService)?.let {
                it.isChecked = McpService.isRun
                it.summary = if (McpService.isRun) {
                    McpService.hostAddress
                } else {
                    getString(R.string.mcp_service_desc)
                }
                it.onLongClick {
                    if (!McpService.isRun) return@onLongClick false
                    context?.sendToClip(it.summary.toString())
                    true
                }
            }
            observeEventSticky<String>(EventBus.MCP_SERVICE) {
                findPreference<SwitchPreference>(PreferKey.mcpService)?.let {
                    it.isChecked = McpService.isRun
                    it.summary = if (McpService.isRun) {
                        McpService.hostAddress
                    } else {
                        getString(R.string.mcp_service_desc)
                    }
                }
            }
            findPreference<NameListPreference>(PreferKey.themeMode)?.let {
                it.setOnPreferenceChangeListener { _, _ ->
                    view?.post { ThemeConfig.applyDayNight(requireContext()) }
                    true
                }
            }
        }

        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)
            listView.setEdgeEffectColor(primaryColor)
        }

        override fun onResume() {
            super.onResume()
            preferenceManager.sharedPreferences?.registerOnSharedPreferenceChangeListener(this)
            customization.values = preferenceManager.sharedPreferences?.getStringSet(PreferKey.myMoreItems,
                setOf("check_update", "check_beta_update")).orEmpty()
            applyVisibility()
        }

        override fun onPause() {
            preferenceManager.sharedPreferences?.unregisterOnSharedPreferenceChangeListener(this)
            super.onPause()
        }

        override fun onSharedPreferenceChanged(
            sharedPreferences: SharedPreferences?,
            key: String?
        ) {
            when (key) {
                PreferKey.myMoreItems -> {
                    customization.values = sharedPreferences?.getStringSet(key,
                        setOf("check_update", "check_beta_update")).orEmpty()
                    applyVisibility()
                }
                PreferKey.webService -> {
                    if (requireContext().getPrefBoolean("webService")) {
                        WebService.start(requireContext())
                    } else {
                        WebService.stop(requireContext())
                    }
                }

                PreferKey.mcpService -> {
                    if (requireContext().getPrefBoolean(PreferKey.mcpService)) {
                        McpService.start(requireContext())
                    } else {
                        McpService.stop(requireContext())
                    }
                }

                PreferKey.autoTaskService -> {
                    val appContext = requireContext().applicationContext
                    if (appContext.getPrefBoolean(PreferKey.autoTaskService)) {
                        Coroutine.async { AutoTaskScheduler.refresh(appContext) }
                    } else {
                        AutoTaskScheduler.cancelAll(appContext)
                    }
                }

                "recordLog" -> LogUtils.upLevel()
            }
        }

        override fun onPreferenceTreeClick(preference: Preference): Boolean {
            when (preference.key) {
                "myMore" -> startActivity<ConfigActivity> { putExtra("configTag", ConfigTag.MY_MORE) }
                "check_update" -> checkAppUpdate()
                "check_beta_update" -> checkAppUpdate(beta = true)
                "bookSourceManage" -> startActivity<BookSourceActivity>()
                "autoTaskManage" -> startActivity<AutoTaskActivity>()
                "replaceManage" -> startActivity<ReplaceRuleActivity>()
                "dictRuleManage" -> startActivity<DictRuleActivity>()
                "txtTocRuleManage" -> startActivity<TxtTocRuleActivity>()
                "bookmark" -> startActivity<AllBookmarkActivity>()
                "setting" -> startActivity<ConfigActivity> {
                    putExtra("configTag", ConfigTag.OTHER_CONFIG)
                }

                "web_dav_setting" -> startActivity<ConfigActivity> {
                    putExtra("configTag", ConfigTag.BACKUP_CONFIG)
                }

                "theme_setting" -> startActivity<ConfigActivity> {
                    putExtra("configTag", ConfigTag.THEME_CONFIG)
                }

                "fileManage" -> startActivity<FileManageActivity>()
                "readRecord" -> startActivity<ReadRecordActivity>()
                "about" -> startActivity<AboutActivity>()
                "exit" -> activity?.finish()
            }
            return super.onPreferenceTreeClick(preference)
        }


    }
}
