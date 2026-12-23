package io.legado.app.ui.book.bookmark

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.Bookmark
import io.legado.app.databinding.ActivityAllBookmarkBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.utils.applyNavigationBarPadding
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.startActivityForBook
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PREF_THUMB_FIRST_LEFT_HANDED = "thumbFirstLeftHanded"
private const val PREF_THUMB_FIRST_AMOLED_BLACK = "thumbFirstAmoledBlack"

/**
 * 所有书签
 */
class AllBookmarkActivity : VMBaseActivity<ActivityAllBookmarkBinding, AllBookmarkViewModel>(),
    BookmarkAdapter.Callback {

    override val viewModel by viewModels<AllBookmarkViewModel>()
    override val binding by viewBinding(ActivityAllBookmarkBinding::inflate)
    private val adapter by lazy {
        BookmarkAdapter(this, this)
    }
    private var useExpressiveUi: Boolean = false

    override fun usesComposeContentView(): Boolean = AppConfig.isThumbFirstBookshelf
    private val expressiveBookmarks = MutableStateFlow<List<Bookmark>>(emptyList())
    private val exportDir = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            when (it.requestCode) {
                1 -> viewModel.exportBookmark(uri)
                2 -> viewModel.exportBookmarkMd(uri)
            }
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        useExpressiveUi = AppConfig.isThumbFirstBookshelf
        if (useExpressiveUi) {
            setContentView(
                ComposeView(this).apply {
                    setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                    setContent {
                        val bookmarks by expressiveBookmarks.collectAsStateWithLifecycle()
                        AllBookmarkExpressiveScreen(
                            bookmarks = bookmarks,
                            amoledPureBlack = getPrefBoolean(PREF_THUMB_FIRST_AMOLED_BLACK, false),
                            isLeftHanded = getPrefBoolean(PREF_THUMB_FIRST_LEFT_HANDED, false),
                            onBack = { finish() },
                            onExportJson = { exportDir.launch { requestCode = 1 } },
                            onExportMarkdown = { exportDir.launch { requestCode = 2 } },
                            onBookmarkClick = ::onItemClick,
                            onBookmarkLongClick = { bm, pos -> onItemLongClick(bm, pos) },
                        )
                    }
                },
            )
        } else {
            initView()
        }
        lifecycleScope.launch {
            appDb.bookmarkDao.flowAll().catch {
                AppLog.put("所有书签界面获取数据失败\n${it.localizedMessage}", it)
            }.flowOn(IO).collect {
                if (useExpressiveUi) {
                    expressiveBookmarks.value = it
                } else {
                    adapter.setItems(it)
                }
            }
        }
    }

    private fun initView() {
        binding.recyclerView.addItemDecoration(BookmarkDecoration(adapter))
        binding.recyclerView.adapter = adapter
        binding.recyclerView.applyNavigationBarPadding()
    }

    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        if (useExpressiveUi) return false
        menuInflater.inflate(R.menu.bookmark, menu)
        return super.onCompatCreateOptionsMenu(menu)
    }

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        if (useExpressiveUi) return false
        when (item.itemId) {
            R.id.menu_export -> exportDir.launch {
                requestCode = 1
            }

            R.id.menu_export_md -> exportDir.launch {
                requestCode = 2
            }
        }
        return super.onCompatOptionsItemSelected(item)
    }

    override fun onItemClick(bookmark: Bookmark, position: Int) {
        lifecycleScope.launch {
            val book = withContext(IO) {
                appDb.bookDao.getBook(bookmark.bookName, bookmark.bookAuthor)
            }
            if (book == null) {
                showDialogFragment(BookmarkDialog(bookmark, position))
            } else {
                startActivityForBook(book) {
                    putExtra("index", bookmark.chapterIndex)
                    putExtra("chapterPos", bookmark.chapterPos)
                }
            }
        }
    }

    override fun onItemLongClick(bookmark: Bookmark, position: Int): Boolean {
        showDialogFragment(BookmarkDialog(bookmark, position))
        return true
    }

}