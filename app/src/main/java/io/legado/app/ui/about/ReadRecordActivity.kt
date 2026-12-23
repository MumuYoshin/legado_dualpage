package io.legado.app.ui.about

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.view.Menu
import android.view.MenuItem
import android.view.ViewGroup
import android.widget.ImageView
import androidx.appcompat.widget.SearchView
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.bumptech.glide.request.RequestOptions
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.base.BaseActivity
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.ReadRecordShow
import io.legado.app.data.entities.ReadRecordAuthors
import io.legado.app.databinding.ActivityReadRecordBinding
import io.legado.app.databinding.ItemReadRecordDisplayBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.LocalConfig
import io.legado.app.help.book.ReadRecordCoverCache
import io.legado.app.help.glide.ImageLoader
import io.legado.app.help.glide.OkHttpModelLoader
import io.legado.app.lib.dialogs.alert
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.backgroundColor
import io.legado.app.ui.book.search.SearchActivity
import io.legado.app.utils.applyNavigationBarPadding
import io.legado.app.utils.applyTint
import io.legado.app.utils.cnCompare
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.dpToPx
import io.legado.app.utils.getCompatDrawable
import io.legado.app.utils.getInt
import io.legado.app.utils.getPrefString
import io.legado.app.utils.putInt
import io.legado.app.utils.startActivityForBook
import io.legado.app.utils.showDialogFragment
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.os.bundleOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

private const val PREF_THUMB_FIRST_LEFT_HANDED = "thumbFirstLeftHanded"
private const val PREF_THUMB_FIRST_AMOLED_BLACK = "thumbFirstAmoledBlack"

internal fun formatDuring(mss: Long, useDays: Boolean = false, showSeconds: Boolean = true): String {
    val totalHours = mss / (1000 * 60 * 60)
    val days = if (useDays) totalHours / 24 else 0
    val hours = if (useDays) totalHours % 24 else totalHours
    val minutes = mss % (1000 * 60 * 60) / (1000 * 60)
    val seconds = mss % (1000 * 60) / 1000
    val h = if (hours > 0) "${hours}小时" else ""
    val d = if (days > 0) "${days}天" else ""
    val m = if (minutes > 0) "${minutes}分钟" else ""
    val s = if (showSeconds && seconds > 0) "${seconds}秒" else ""
    return "$d$h$m$s".ifBlank { if (showSeconds) "0秒" else "0分钟" }
}

class ReadRecordActivity : BaseActivity<ActivityReadRecordBinding>() {

    private val adapter by lazy { RecordAdapter(this) }
    private var dataJob: Job? = null
    private var booksByIdentity: Map<Pair<String, String>, Book> = emptyMap()
    private var recordsById: Map<String, ReadRecordShow> = emptyMap()
    private var useExpressiveUi: Boolean = false

    override fun usesComposeContentView(): Boolean = AppConfig.isThumbFirstBookshelf
    private val expressiveState = MutableStateFlow(ReadRecordUiState())
    private val expressiveDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private var sortMode
        get() = LocalConfig.getInt("readRecordSort")
        set(value) {
            LocalConfig.putInt("readRecordSort", value)
        }
    private val searchView: SearchView by lazy {
        binding.titleBar.findViewById(R.id.search_view)
    }

    override val binding by viewBinding(ActivityReadRecordBinding::inflate)

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        useExpressiveUi = AppConfig.isThumbFirstBookshelf
        if (useExpressiveUi) {
            setContentView(
                ComposeView(this).apply {
                    setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                    setContent {
                        val state by expressiveState.collectAsStateWithLifecycle()
                        ReadRecordExpressiveScreen(
                            uiState = state,
                            onBack = { finish() },
                            onSearchQueryChange = { query ->
                                expressiveState.update { it.copy(searchQuery = query) }
                                initData(query)
                            },
                            onSelectSortMode = { mode ->
                                sortMode = mode
                                initData(expressiveState.value.searchQuery)
                            },
                            onToggleEnableRecord = { enabled ->
                                AppConfig.enableReadRecord = enabled
                                expressiveState.update { it.copy(enableReadRecord = enabled) }
                            },
                            onToggleUseDays = { enabled ->
                                AppConfig.readRecordUseDays = enabled
                                initData(expressiveState.value.searchQuery)
                            },
                            onToggleShowSeconds = { enabled ->
                                AppConfig.readRecordShowSeconds = enabled
                                initData(expressiveState.value.searchQuery)
                            },
                            onClearAll = { clearRecords() },
                            onItemClick = { item -> openReadRecordBook(item.bookName, item.rawAuthor) },
                            onItemLongClick = { item ->
                                showDialogFragment(ReadRecordEditDialog().apply {
                                    arguments = bundleOf("bookName" to item.bookName, "author" to item.rawAuthor)
                                })
                            },
                            onItemDelete = { item ->
                                recordsById[item.id]?.let { record ->
                                    sureDelRecord(record)
                                }
                            },
                        )
                    }
                },
            )
            return
        }
        initView()
    }

    override fun onResume() {
        super.onResume()
        initData(if (useExpressiveUi) expressiveState.value.searchQuery else null)
    }

    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        if (useExpressiveUi) return false
        menuInflater.inflate(R.menu.book_read_record, menu)
        return super.onCompatCreateOptionsMenu(menu)
    }

    override fun onMenuOpened(featureId: Int, menu: Menu): Boolean {
        menu.findItem(R.id.menu_enable_record)?.isChecked = AppConfig.enableReadRecord
        menu.findItem(R.id.menu_simple_layout)?.isChecked = AppConfig.readRecordSimpleLayout
        menu.findItem(R.id.menu_use_days)?.isChecked = AppConfig.readRecordUseDays
        menu.findItem(R.id.menu_show_seconds)?.isChecked = AppConfig.readRecordShowSeconds
        menu.findItem(R.id.menu_fixed_card)?.isChecked = AppConfig.readRecordFixedCard
        when (sortMode) {
            1 -> menu.findItem(R.id.menu_sort_read_long)?.isChecked = true
            2 -> menu.findItem(R.id.menu_sort_read_time)?.isChecked = true
            else -> menu.findItem(R.id.menu_sort_name)?.isChecked = true
        }
        return super.onMenuOpened(featureId, menu)
    }

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.menu_sort_name -> {
                sortMode = 0
                item.isChecked = true
                initData()
            }

            R.id.menu_sort_read_long -> {
                sortMode = 1
                item.isChecked = true
                initData()
            }

            R.id.menu_sort_read_time -> {
                sortMode = 2
                item.isChecked = true
                initData()
            }

            R.id.menu_enable_record -> {
                AppConfig.enableReadRecord = !item.isChecked
            }

            R.id.menu_simple_layout -> {
                AppConfig.readRecordSimpleLayout = !AppConfig.readRecordSimpleLayout
                if (AppConfig.readRecordFixedCard) initData() else recreate()
            }

            R.id.menu_use_days -> {
                AppConfig.readRecordUseDays = !AppConfig.readRecordUseDays
                initData()
            }

            R.id.menu_show_seconds -> {
                AppConfig.readRecordShowSeconds = !AppConfig.readRecordShowSeconds
                initData()
            }

            R.id.menu_fixed_card -> {
                AppConfig.readRecordFixedCard = !AppConfig.readRecordFixedCard
                recreate()
            }

            R.id.menu_clear_record -> clearRecords()
        }
        return super.onCompatOptionsItemSelected(item)
    }

    private fun initView() {
        val background = backgroundColor
        binding.enhancedSummary.root.setCardBackgroundColor(
            if (ColorUtils.isColorLight(background)) background
            else ColorUtils.blendColors(background, Color.WHITE, 0.08f),
        )
        initSearchView()
        binding.tvBookName.setText(R.string.all_read_time)
        binding.tvRemove.setOnClickListener {
            clearRecords()
        }
        if (!AppConfig.readRecordFixedCard && !AppConfig.readRecordSimpleLayout) {
            (binding.enhancedSummary.root.parent as ViewGroup).removeView(binding.enhancedSummary.root)
            adapter.addHeaderView { binding.enhancedSummary }
        }
        binding.recyclerView.adapter = adapter
        binding.recyclerView.applyNavigationBarPadding()
    }

    private fun initSearchView() {
        searchView.applyTint(primaryTextColor)
        searchView.isSubmitButtonEnabled = true
        searchView.queryHint = getString(R.string.search)
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String): Boolean {
                searchView.clearFocus()
                return false
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                initData(newText)
                return false
            }
        })
    }

    private fun initData(searchKey: String? = if (useExpressiveUi) expressiveState.value.searchQuery else searchView.query?.toString()) {
        dataJob?.cancel()
        dataJob = lifecycleScope.launch {
            val (allRecords, readRecords, books) = withContext(IO) {
                val bookshelf = appDb.bookDao.all.sortedBy { it.durChapterTime }
                    .associateBy { it.name to it.author }
                val all = appDb.readRecordDao.allShow
                val filtered = if (searchKey.isNullOrBlank()) all
                    else appDb.readRecordDao.search(searchKey)
                val sorted = filtered.let { records ->
                    when (sortMode) {
                        1 -> records.sortedByDescending { it.readTime }
                        2 -> records.sortedByDescending { it.lastRead }
                        else -> records.sortedWith { o1, o2 ->
                            o1.bookName.cnCompare(o2.bookName).takeIf { it != 0 }
                                ?: o1.displayAuthor.cnCompare(o2.displayAuthor)
                        }
                    }
                }
                Triple(all, sorted, bookshelf)
            }
            booksByIdentity = books
            if (useExpressiveUi) {
                val useDays = AppConfig.readRecordUseDays
                val showSeconds = AppConfig.readRecordShowSeconds
                val (totalCount, totalDuration) = summarizeReadRecordDurations(
                    durationsMillis = allRecords.map { it.readTime },
                    useDays = useDays,
                    showSeconds = showSeconds,
                )
                val mappedRecords = LinkedHashMap<String, ReadRecordShow>(readRecords.size)
                val uiItems = readRecords.mapIndexed { index, record ->
                    val id = "${record.bookName}\u0000${record.author}\u0000$index"
                    mappedRecords[id] = record
                    val author = if (record.hasCombinedAuthors) {
                        getString(R.string.read_record_legacy_authors, record.displayAuthor)
                    } else {
                        record.displayAuthor.ifBlank { getString(R.string.read_record_no_author) }
                    }
                    val chapter = books[record.bookName to record.author]?.durChapterTitle
                        ?.takeIf { it.isNotBlank() }
                        ?: record.lastChapterTitle?.takeIf { it.isNotBlank() }
                        ?: ""
                    ReadRecordItemUi(
                        id = id,
                        bookName = record.bookName,
                        rawAuthor = record.author,
                        displayAuthor = author,
                        chapterTitle = chapter,
                        durationLabel = formatDuring(record.readTime, useDays, showSeconds),
                        lastReadLabel = if (record.lastRead > 0) expressiveDateFormat.format(record.lastRead) else "",
                    )
                }
                recordsById = mappedRecords
                expressiveState.value = ReadRecordUiState(
                    amoledPureBlack = getPrefBoolean(PREF_THUMB_FIRST_AMOLED_BLACK, false),
                    isLeftHanded = getPrefBoolean(PREF_THUMB_FIRST_LEFT_HANDED, false),
                    totalBookCount = totalCount,
                    totalDurationLabel = totalDuration,
                    searchQuery = searchKey.orEmpty(),
                    sortMode = sortMode,
                    enableReadRecord = AppConfig.enableReadRecord,
                    useDays = useDays,
                    showSeconds = showSeconds,
                    items = uiItems,
                )
                return@launch
            }
            val simple = AppConfig.readRecordSimpleLayout
            binding.compactSummary.isVisible = simple
            binding.enhancedSummary.root.isVisible = !simple
            binding.tvReadingTime.text = formatDuring(
                allRecords.sumOf { it.readTime }, AppConfig.readRecordUseDays, AppConfig.readRecordShowSeconds,
            )
            binding.tvEmpty.isVisible = readRecords.isEmpty()
            bindSummary(allRecords)
            adapter.setItems(readRecords)
        }
    }

    internal fun onRecordMetadataSaved() = initData()

    private fun openReadRecordBook(bookName: String, rawAuthor: String) {
        lifecycleScope.launch {
            val book = withContext(IO) {
                appDb.bookDao.findByName(bookName)
                    .filter { it.author == rawAuthor }
                    .maxByOrNull { it.durChapterTime }
            }
            if (book == null) {
                SearchActivity.start(this@ReadRecordActivity, bookName)
            } else {
                startActivityForBook(book)
            }
        }
    }

    private fun sureDelRecord(item: ReadRecordShow) {
        alert(R.string.delete) {
            val author = item.displayAuthor.ifBlank { getString(R.string.read_record_no_author) }
            setMessage(getString(R.string.sure_del_any, "${item.bookName} · $author"))
            yesButton {
                lifecycleScope.launch {
                    withContext(IO) {
                        appDb.readRecordDao.deleteByBook(item.bookName, item.author)
                        ReadRecordCoverCache.prune()
                    }
                    initData()
                }
            }
            noButton()
            if (item.hasCombinedAuthors && ReadRecordAuthors.decode(item.author).size > 1) {
                neutralButton(R.string.read_record_remove_author) { removeAuthorFromRecord(item) }
            }
        }
    }

    private fun removeAuthorFromRecord(item: ReadRecordShow) {
        val authors = ReadRecordAuthors.decode(item.author).toList()
        alert(R.string.read_record_remove_author) {
            items(authors) { _, index ->
                val removedAuthor = authors[index]
                alert(R.string.read_record_remove_author) {
                    setMessage(getString(R.string.read_record_remove_author_confirm, removedAuthor))
                    yesButton {
                        lifecycleScope.launch {
                            withContext(IO) {
                                appDb.readRecordDao.removeLegacyAuthor(item.bookName, item.author, removedAuthor)
                                ReadRecordCoverCache.prune()
                            }
                            initData()
                        }
                    }
                    noButton()
                }
            }
            noButton()
        }
    }

    private fun bindSummary(records: List<ReadRecordShow>) {
        val count = records.size.toString()
        val label = getString(R.string.read_record_book_count, records.size)
        binding.enhancedSummary.tvBookCount.text = SpannableString(label).apply {
            val start = label.indexOf(count)
            if (start >= 0) {
                setSpan(ForegroundColorSpan(accentColor), start, start + count.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(RelativeSizeSpan(1.4f), start, start + count.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        binding.enhancedSummary.tvTotalDuration.text = getString(
            R.string.read_record_total_duration,
            formatDuring(records.sumOf { it.readTime }, AppConfig.readRecordUseDays, AppConfig.readRecordShowSeconds),
        )
        val top = records.sortedByDescending { it.readTime }.take(3)
        with(binding.enhancedSummary) {
            listOf(coverFirst, coverSecond, coverThird).forEachIndexed { index, image ->
                val record = top.getOrNull(index)
                image.isVisible = record != null
                if (record != null && !AppConfig.readRecordSimpleLayout) loadCover(image, record)
            }
        }
    }

    private fun loadCover(image: ImageView, record: ReadRecordShow) {
        val placeholder = getCompatDrawable(R.drawable.read_record_cover_placeholder)
        val fallback = getPrefString(if (AppConfig.isNightTheme) PreferKey.readRecordCoverDark else PreferKey.readRecordCover)
        val fallbackRequest = ImageLoader.load(this, fallback)
            .error(placeholder)
            .transform(CenterCrop(), RoundedCorners(4.dpToPx()))
        val book = booksByIdentity[record.bookName to record.author]
        val cover = book?.getDisplayCover()?.takeIf { it.isNotBlank() } ?: record.coverUrl
        var options = RequestOptions().set(
            OkHttpModelLoader.loadOnlyWifiOption, AppConfig.loadCoverOnlyWifi,
        )
        book?.getCoverSourceOrigin()?.let {
            options = options.set(OkHttpModelLoader.sourceOriginOption, it)
        }
        image.contentDescription = record.bookName
        ImageLoader.load(this, cover)
            .apply(options)
            .placeholder(placeholder)
            .error(ImageLoader.load(this, record.coverUrl)
                .apply(options)
                .error(fallbackRequest)
                .transform(CenterCrop(), RoundedCorners(4.dpToPx())))
            .transform(CenterCrop(), RoundedCorners(4.dpToPx()))
            .into(image)
    }

    private fun clearRecords() {
        alert(R.string.delete, R.string.sure_del) {
            yesButton {
                lifecycleScope.launch {
                    withContext(IO) {
                        appDb.readRecordDao.clear()
                        ReadRecordCoverCache.prune()
                    }
                    initData()
                }
            }
            noButton()
        }
    }

    inner class RecordAdapter(context: Context) :
        RecyclerAdapter<ReadRecordShow, ItemReadRecordDisplayBinding>(context) {

        private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

        override fun getViewBinding(parent: ViewGroup): ItemReadRecordDisplayBinding {
            return ItemReadRecordDisplayBinding.inflate(inflater, parent, false)
        }

        override fun convert(
            holder: ItemViewHolder,
            binding: ItemReadRecordDisplayBinding,
            item: ReadRecordShow,
            payloads: MutableList<Any>,
        ) {
            val author = if (item.hasCombinedAuthors) {
                getString(R.string.read_record_legacy_authors, item.displayAuthor)
            } else {
                item.displayAuthor.ifBlank { getString(R.string.read_record_no_author) }
            }
            binding.compact.root.isVisible = AppConfig.readRecordSimpleLayout
            binding.enhanced.root.isVisible = !AppConfig.readRecordSimpleLayout
            binding.compact.apply {
                tvBookName.text = item.bookName
                tvAuthor.isVisible = true
                tvAuthor.text = context.getString(R.string.author_show, author)
                tvReadingTime.text = formatDuring(item.readTime, AppConfig.readRecordUseDays, AppConfig.readRecordShowSeconds)
                if (item.lastRead > 0) {
                    tvLastReadTime.text = dateFormat.format(item.lastRead)
                } else {
                    tvLastReadTime.text = ""
                }
            }
            if (!AppConfig.readRecordSimpleLayout) {
                binding.enhanced.apply {
                    tvBookName.text = item.bookName
                    tvAuthor.text = author
                    tvChapter.text = booksByIdentity[item.bookName to item.author]?.durChapterTitle
                        ?.takeIf { it.isNotBlank() }
                        ?: item.lastChapterTitle?.takeIf { it.isNotBlank() }
                        ?: getString(R.string.read_record_no_chapter)
                    tvReadingTime.text = formatDuring(item.readTime, AppConfig.readRecordUseDays, AppConfig.readRecordShowSeconds)
                    tvLastReadTime.text = if (item.lastRead > 0) dateFormat.format(item.lastRead) else ""
                    loadCover(ivCover, item)
                }
            }
        }

        override fun registerListener(holder: ItemViewHolder, binding: ItemReadRecordDisplayBinding) {
            binding.apply {
                root.setOnLongClickListener {
                    val item = getItemByLayoutPosition(holder.layoutPosition) ?: return@setOnLongClickListener false
                    showDialogFragment(ReadRecordEditDialog().apply {
                        arguments = bundleOf("bookName" to item.bookName, "author" to item.author)
                    })
                    true
                }
                root.setOnClickListener {
                    val item = getItemByLayoutPosition(holder.layoutPosition) ?: return@setOnClickListener
                    lifecycleScope.launch {
                        val book = withContext(IO) {
                            appDb.bookDao.findByName(item.bookName)
                                .filter { it.author == item.author }
                                .maxByOrNull { it.durChapterTime }
                        }
                        if (book == null) {
                            SearchActivity.start(this@ReadRecordActivity, item.bookName)
                        } else {
                            startActivityForBook(book)
                        }
                    }
                }
                compact.tvRemove.setOnClickListener {
                    getItemByLayoutPosition(holder.layoutPosition)?.let { item ->
                        sureDelAlert(item)
                    }
                }
                enhanced.ivRemove.setOnClickListener {
                    getItemByLayoutPosition(holder.layoutPosition)?.let { item ->
                        sureDelAlert(item)
                    }
                }
            }
        }

        private fun sureDelAlert(item: ReadRecordShow) {
            alert(R.string.delete) {
                val author = item.displayAuthor.ifBlank { getString(R.string.read_record_no_author) }
                setMessage(getString(R.string.sure_del_any, "${item.bookName} · $author"))
                yesButton {
                    lifecycleScope.launch {
                        withContext(IO) {
                            appDb.readRecordDao.deleteByBook(item.bookName, item.author)
                            ReadRecordCoverCache.prune()
                        }
                        initData()
                    }
                }
                noButton()
                if (item.hasCombinedAuthors && ReadRecordAuthors.decode(item.author).size > 1) {
                    neutralButton(R.string.read_record_remove_author) { removeAuthorAlert(item) }
                }
            }
        }

        private fun removeAuthorAlert(item: ReadRecordShow) {
            val authors = ReadRecordAuthors.decode(item.author).toList()
            alert(R.string.read_record_remove_author) {
                items(authors) { _, index ->
                    val removedAuthor = authors[index]
                    alert(R.string.read_record_remove_author) {
                        setMessage(getString(R.string.read_record_remove_author_confirm, removedAuthor))
                        yesButton {
                            lifecycleScope.launch {
                                withContext(IO) {
                                    appDb.readRecordDao.removeLegacyAuthor(item.bookName, item.author, removedAuthor)
                                    ReadRecordCoverCache.prune()
                                }
                                initData()
                            }
                        }
                        noButton()
                    }
                }
                noButton()
            }
        }

    }

}
