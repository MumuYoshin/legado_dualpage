package io.legado.app.ui.book.info.edit

import android.net.Uri
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.BookType
import io.legado.app.data.entities.Book
import io.legado.app.databinding.ActivityBookInfoEditBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.dialogs.alert
import io.legado.app.help.book.addType
import io.legado.app.help.book.hasEditedNetworkCover
import io.legado.app.help.book.isAudio
import io.legado.app.help.book.isImage
import io.legado.app.help.book.isLocal
import io.legado.app.help.book.isVideo
import io.legado.app.help.book.removeType
import io.legado.app.ui.book.changecover.ChangeCoverDialog
import io.legado.app.ui.book.info.BookInfoEditExpressiveState
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.utils.FileUtils
import io.legado.app.utils.MD5Utils
import io.legado.app.utils.externalFiles
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.inputStream
import io.legado.app.utils.readUri
import io.legado.app.utils.setOnApplyWindowInsetsListenerCompat
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import splitties.init.appCtx
import splitties.views.bottomPadding
import java.io.FileOutputStream

class BookInfoEditActivity :
    VMBaseActivity<ActivityBookInfoEditBinding, BookInfoEditViewModel>(),
    ChangeCoverDialog.CallBack {

    private val selectCover = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            coverChangeTo(uri)
        }
    }

    override val binding by viewBinding(ActivityBookInfoEditBinding::inflate)
    override val viewModel by viewModels<BookInfoEditViewModel>()
    private var useExpressiveUi = false

    override fun usesComposeContentView(): Boolean = AppConfig.isThumbFirstBookshelf
    private val expressiveState = MutableStateFlow(BookInfoEditExpressiveState())

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        useExpressiveUi = AppConfig.isThumbFirstBookshelf
        viewModel.bookData.observe(this) { upView(it) }
        viewModel.saved.observe(this) { saved ->
            if (saved) {
                setResult(RESULT_OK)
                finish()
            }
        }
        if (viewModel.bookData.value == null) {
            intent.getStringExtra("bookUrl")?.let {
                viewModel.loadBook(it)
            }
        }
        if (useExpressiveUi) {
            expressiveState.update {
                it.copy(
                    isLeftHanded = getPrefBoolean("thumbFirstLeftHanded", false),
                    amoledPureBlack = getPrefBoolean("thumbFirstAmoledBlack", false),
                )
            }
            setContentView(
                ComposeView(this).apply {
                    setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                    setContent {
                        val state by expressiveState.collectAsStateWithLifecycle()
                        LegadoExpressiveTheme(amoledPureBlack = state.amoledPureBlack) {
                            BookInfoEditExpressiveScreen(
                                state = state,
                                onBack = { finish() },
                                onNameChange = { v -> expressiveState.update { it.copy(name = v) } },
                                onAuthorChange = { v -> expressiveState.update { it.copy(author = v) } },
                                onTypeChange = { v -> expressiveState.update { it.copy(typeIndex = v) } },
                                onCoverUrlChange = { v -> expressiveState.update { it.copy(coverUrl = v) } },
                                onIntroChange = { v -> expressiveState.update { it.copy(intro = v) } },
                                onChangeCover = {
                                    viewModel.bookData.value?.let {
                                        showDialogFragment(ChangeCoverDialog(it.name, it.author))
                                    }
                                },
                                onSelectLocalCover = {
                                    selectCover.launch { mode = HandleFileContract.IMAGE }
                                },
                                onRefreshCover = {
                                    viewModel.book?.customCoverUrl = expressiveState.value.coverUrl
                                    viewModel.book?.persistedCoverUrl = null
                                },
                                onSave = { saveDataExpressive() },
                            )
                        }
                    }
                },
            )
            return
        }
        initView()
        initEvent()
    }

    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.book_info_edit, menu)
        return super.onCompatCreateOptionsMenu(menu)
    }

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.menu_save -> if (useExpressiveUi) saveDataExpressive() else saveData()
        }
        return super.onCompatOptionsItemSelected(item)
    }

    private fun initView() {
        binding.root.setOnApplyWindowInsetsListenerCompat { view, windowInsets ->
            val typeMask = WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            val insets = windowInsets.getInsets(typeMask)
            view.bottomPadding = insets.bottom
            windowInsets
        }
    }

    private fun initEvent() = binding.run {
        tvChangeCover.setOnClickListener {
            viewModel.bookData.value?.let {
                showDialogFragment(
                    ChangeCoverDialog(it.name, it.author)
                )
            }
        }
        tvSelectCover.setOnClickListener {
            selectCover.launch {
                mode = HandleFileContract.IMAGE
            }
        }
        tvRefreshCover.setOnClickListener {
            viewModel.book?.customCoverUrl = tieCoverUrl.text?.toString()
            viewModel.book?.persistedCoverUrl = null
            upCover()
        }
    }

    private fun upView(book: Book) {
        val spinnerPos = when {
            book.isVideo -> 4
            book.isImage -> 2
            book.isAudio -> 1
            else -> 0
        }
        val cover = book.customCoverUrl?.takeIf { it.isNotEmpty() } ?: book.coverUrl.orEmpty()
        val intro = book.getDisplayIntro().orEmpty()
        if (useExpressiveUi) {
            expressiveState.update {
                it.copy(
                    name = book.name,
                    author = book.author,
                    typeIndex = BookInfoEditExpressiveState.fromBookTypeSelection(spinnerPos),
                    coverUrl = cover,
                    intro = intro,
                )
            }
            return
        }
        binding.run {
            tieBookName.setText(book.name)
            tieBookAuthor.setText(book.author)
            spType.setSelection(spinnerPos)
            tieCoverUrl.setText(cover)
            tieBookIntro.setText(intro)
            upCover()
        }
    }

    private fun upCover() {
        if (useExpressiveUi) return
        viewModel.book?.let {
            binding.ivCover.load(it, false)
        }
    }

    private fun saveDataExpressive() {
        val oldBook = viewModel.book ?: return
        val state = expressiveState.value
        val book = oldBook.copy()
        book.name = state.name
        if (book.name.isBlank()) {
            toastOnUi(R.string.no_book_name)
            return
        }
        book.author = state.author
        val local = if (book.isLocal) BookType.local else 0
        val bookType = when (state.toBookTypeSelection()) {
            4 -> BookType.video or local
            2 -> BookType.image or local
            1 -> BookType.audio or local
            else -> BookType.text or local
        }
        book.removeType(BookType.video, BookType.local, BookType.image, BookType.audio, BookType.text)
        book.addType(bookType)
        val customCoverUrl = state.coverUrl.takeIf { it.isNotEmpty() }
        if (hasEditedNetworkCover(customCoverUrl, book.customCoverUrl, book.coverUrl)) {
            book.persistedCoverUrl = null
        }
        book.customCoverUrl = if (customCoverUrl == book.coverUrl) null else customCoverUrl
        val customIntro = state.intro
        book.customIntro = if (customIntro == book.intro) null else customIntro
        val changed = oldBook.name != book.name || oldBook.author != book.author
        if (changed && AppConfig.bookMetadataSync == "ask") {
            alert(R.string.book_metadata_sync) {
                setMessage(R.string.book_metadata_sync_question)
                positiveButton(R.string.book_metadata_sync_always) { viewModel.saveBook(oldBook, book, true) }
                negativeButton(R.string.book_metadata_sync_never) { viewModel.saveBook(oldBook, book, false) }
                neutralButton(R.string.cancel)
            }
        } else {
            viewModel.saveBook(oldBook, book, AppConfig.bookMetadataSync == "always")
        }
    }

    private fun saveData() = binding.run {
        val oldBook = viewModel.book ?: return@run
        val book = oldBook.copy()
        book.name = tieBookName.text?.toString() ?: ""
        if (book.name.isBlank()) {
            tieBookName.error = getString(R.string.no_book_name)
            return@run
        }
        book.author = tieBookAuthor.text?.toString() ?: ""
        val local = if (book.isLocal) BookType.local else 0
        val bookType = when (spType.selectedItemPosition) {
            4 -> BookType.video or local
            2 -> BookType.image or local
            1 -> BookType.audio or local
            else -> BookType.text or local
        }
        book.removeType(BookType.video, BookType.local, BookType.image, BookType.audio, BookType.text)
        book.addType(bookType)
        val customCoverUrl = tieCoverUrl.text?.toString()?.takeIf { it.isNotEmpty() }
        if (hasEditedNetworkCover(customCoverUrl, book.customCoverUrl, book.coverUrl)) {
            book.persistedCoverUrl = null
        }
        book.customCoverUrl = if (customCoverUrl == book.coverUrl) null else customCoverUrl
        val customIntro = tieBookIntro.text?.toString()
        book.customIntro = if (customIntro == book.intro) null else customIntro
        val changed = oldBook.name != book.name || oldBook.author != book.author
        if (changed && AppConfig.bookMetadataSync == "ask") {
            alert(R.string.book_metadata_sync) {
                setMessage(R.string.book_metadata_sync_question)
                positiveButton(R.string.book_metadata_sync_always) { viewModel.saveBook(oldBook, book, true) }
                negativeButton(R.string.book_metadata_sync_never) { viewModel.saveBook(oldBook, book, false) }
                neutralButton(R.string.cancel)
            }
        } else {
            viewModel.saveBook(oldBook, book, AppConfig.bookMetadataSync == "always")
        }
    }

    override fun coverChangeTo(coverUrl: String) {
        viewModel.book?.customCoverUrl = coverUrl
        viewModel.book?.persistedCoverUrl = null
        if (useExpressiveUi) {
            expressiveState.update { it.copy(coverUrl = coverUrl) }
        } else {
            binding.tieCoverUrl.setText(coverUrl)
            upCover()
        }
    }

    private fun coverChangeTo(uri: Uri) {
        if (uri.scheme?.lowercase() in listOf("http", "https")) {
            coverChangeTo(uri.toString())
            return
        }
        readUri(uri) { fileDoc, inputStream ->
            runCatching {
                inputStream.use {
                    var file = this.externalFiles
                    val suffix = if (fileDoc.name.contains(".9.png", true)) {
                        ".9.png"
                    } else {
                        "." + fileDoc.name.substringAfterLast(".")
                    }
                    val fileName = uri.inputStream(this).getOrThrow().use {
                        MD5Utils.md5Encode(it) + suffix
                    }
                    file = FileUtils.createFileIfNotExist(file, "covers", fileName)
                    FileOutputStream(file).use { outputStream ->
                        inputStream.copyTo(outputStream)
                    }
                    coverChangeTo(file.absolutePath)
                }
            }.onFailure {
                appCtx.toastOnUi(it.localizedMessage)
            }
        }
    }

}
