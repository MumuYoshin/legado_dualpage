package io.legado.app.ui.book.read

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import io.legado.app.R
import io.legado.app.base.BaseViewModel
import io.legado.app.constant.AppLog
import io.legado.app.constant.BookType
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookProgress
import io.legado.app.data.entities.copyForChapterList
import io.legado.app.data.entities.replaceBookAfterSourceChange
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.AppWebDav
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.ContentProcessor
import io.legado.app.help.book.ResourceThemeGeneration
import io.legado.app.help.book.refreshBookResources
import io.legado.app.help.book.isLocal
import io.legado.app.help.book.isLocalModified
import io.legado.app.help.book.removeType
import io.legado.app.help.book.simulatedTotalChapterNum
import io.legado.app.help.config.AppConfig
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.model.ImageProvider
import io.legado.app.model.CacheBook
import io.legado.app.model.ReadAloud
import io.legado.app.model.ReadBook
import io.legado.app.model.ReaderSession
import io.legado.app.model.SourceCallBack
import io.legado.app.model.localBook.LocalBook
import io.legado.app.model.webBook.WebBook
import io.legado.app.service.BaseReadAloudService
import io.legado.app.ui.book.read.page.entities.TextChapter
import io.legado.app.ui.book.searchContent.SearchResult
import io.legado.app.ui.book.searchContent.ContentSearchAnchorException
import io.legado.app.ui.book.searchContent.resolveContentSearchMatch
import io.legado.app.ui.book.toc.TocActivityResult
import io.legado.app.utils.GSON
import io.legado.app.utils.DocumentUtils
import io.legado.app.utils.FileUtils
import io.legado.app.utils.isContentScheme
import io.legado.app.utils.mapParallelSafe
import io.legado.app.utils.postEvent
import io.legado.app.utils.runOnUI
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onEmpty
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.take
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream

data class ReaderSourceReimport(val bookUrl: String, val sourceUrl: String, val json: String)

/**
 * 阅读界面数据处理
 */
class ReadBookViewModel(application: Application) : BaseViewModel(application) {
    val permissionDenialLiveData = MutableLiveData<Int>()
    @Volatile
    var isInitFinish = false
    var searchContentQuery = ""
    var searchResultList: List<SearchResult>? = null
    var searchResultIndex: Int = 0
    private var changeSourceCoroutine: Coroutine<*>? = null
    private var resourceRefreshCoroutine: Coroutine<*>? = null
    val resourceRefreshing = MutableLiveData(false)
    val pendingSourceReimport = MutableLiveData<ReaderSourceReimport?>()
    internal var sourceReimportLoading = false
        private set

    init {
        AppConfig.detectClickArea()
    }

    /** Called from the Activity's startup job, including when the ViewModel survives recreation. */
    suspend fun initData(intent: Intent, applyStyle: () -> Unit) {
        try {
            val bookUrl = intent.getStringExtra("bookUrl")
            val inBookshelf = intent.getBooleanExtra("inBookshelf", true)
            val readAloud = intent.getBooleanExtra("readAloud", false)
            val hasHighlightTarget = intent.hasExtra(TocActivityResult.EXTRA_HIGHLIGHT_LAYOUT_TITLE_LENGTH)
            val chapterChanged = intent.getBooleanExtra("chapterChanged", false) || hasHighlightTarget
            val found = openReaderBook(
                lookup = {
                    if (bookUrl.isNullOrEmpty()) appDb.bookDao.lastReadBook
                    else appDb.bookDao.getBook(bookUrl)
                },
                configure = ReadBook::upReadBookConfig,
                applyStyle = applyStyle,
            ) { book ->
                initBook(book, inBookshelf, chapterChanged, readAloud) {
                    openInitialChapter(intent, hasHighlightTarget)
                    ReadBook.saveRead()
                }
            }
            if (!found) {
                ReadBook.upMsg(context.getString(R.string.no_book))
                AppLog.put("未找到书籍\nbookUrl:$bookUrl")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            val msg = "初始化数据失败\n${e.localizedMessage}"
            ReadBook.upMsg(msg)
            AppLog.put(msg, e)
        }
    }

    private fun openInitialChapter(intent: Intent, hasHighlightTarget: Boolean) {
        val index = intent.getIntExtra("index", -1)
        val chapterPos = intent.getIntExtra("chapterPos", -1)
        val highlightLayoutTitleLength = intent.takeIf { hasHighlightTarget }
            ?.getIntExtra(TocActivityResult.EXTRA_HIGHLIGHT_LAYOUT_TITLE_LENGTH, -1)
        val highlightAnchorText = intent.takeIf { hasHighlightTarget }
            ?.getStringExtra(TocActivityResult.EXTRA_HIGHLIGHT_ANCHOR_TEXT)
        if (index >= 0 && chapterPos >= 0) { //从目录定位正文，有进度传递
            if (hasHighlightTarget) {
                intent.removeExtra(TocActivityResult.EXTRA_HIGHLIGHT_LAYOUT_TITLE_LENGTH)
                intent.removeExtra(TocActivityResult.EXTRA_HIGHLIGHT_ANCHOR_TEXT)
                intent.removeExtra("index")
                intent.removeExtra("chapterPos")
            }
            ReadBook.saveCurrentBookProgress() //启用恢复进度提示
            openChapter(index, chapterPos, highlightLayoutTitleLength, highlightAnchorText)
        }
    }

    private suspend fun initBook(
        book: Book,
        inBookshelf: Boolean,
        chapterChanged: Boolean,
        readAloud: Boolean,
        onReady: () -> Unit,
    ) {
        val scope = CoroutineScope(currentCoroutineContext())
        val startup = scope.coroutineContext.job
        val isSameBook = ReadBook.book?.bookUrl == book.bookUrl
        if (isSameBook) {
            ReadBook.upData(book, startup)
        } else {
            ReadBook.resetData(book, startup)
        }
        startup.ensureActive()
        val request = ReadBook.readerRequest()?.takeIf { it.book === book } ?: return
        ReadBook.withSession(request.session) {
            startup.ensureActive()
            ReadBook.inBookshelf = inBookshelf
            ReadBook.chapterChanged = chapterChanged
        }
        if (book.isLocal && !checkLocalBookFileExist(book, startup)) return
        if (readAloud) ReadAloud.preparePlayback()
        // Without a source, initialization falls through to autoChangeSource, not a TOC write.
        val needsChapters = (book.isLocal || request.source != null) &&
            (ReadBook.chapterSize == 0 || book.isLocalModified())
        val candidate = if (needsChapters) book.copyForChapterList() else book
        if (!book.isLocal && book.tocUrl.isEmpty() && !loadBookInfo(request, candidate)) {
            return
        }
        startup.ensureActive()
        if (!ReadBook.isCurrent(request.session)) return
        val session = if (needsChapters) {
            loadChapterListAwait(request, candidate) ?: return
        } else request.session
        // Publish readiness, request content and consume one-shot intent extras together on Main.
        // A replacement or destroy cancels this dispatch even if a blocking IO call just returned.
        withContext(Main) {
            ReadBook.withSession(session) {
                val active = ReadBook.book ?: return@withSession
                isInitFinish = true
                ReadBook.upMsg(null)
                if (!isSameBook) {
                    ReadBook.loadContent(
                        resetPageOffset = true,
                        readPositionVersion = ReadBook.callBack?.readPositionVersion(),
                    ) {
                        request.source?.let {
                            SourceCallBack.callBackBook(SourceCallBack.START_READ, it, active, ReadBook.curTextChapter?.chapter)
                        }
                    }
                } else {
                    ReadBook.loadOrUpContent {
                        request.source?.let {
                            SourceCallBack.callBackBook(SourceCallBack.START_READ, it, active, ReadBook.curTextChapter?.chapter)
                        }
                    }
                }
                if (ReadBook.chapterChanged) {
                    // 有章节跳转不同步阅读进度
                    ReadBook.chapterChanged = false
                } else if (!(isSameBook && BaseReadAloudService.isRun) && ReadBook.inBookshelf) {
                    if (AppConfig.syncBookProgressPlus) {
                        ReadBook.syncProgress({ progress -> ReadBook.callBack?.sureNewProgress(progress) })
                    } else {
                        syncBookProgress(active, scope)
                    }
                }
                if (!active.isLocal && ReadBook.bookSource == null) {
                    autoChangeSource(scope, active.name, active.author)
                }
                onReady()
            }
        }
    }

    private fun checkLocalBookFileExist(book: Book, startup: Job): Boolean {
        try {
            LocalBook.getBookInputStream(book).use {}
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            startup.ensureActive()
            ReadBook.upMsg("打开本地书籍出错: ${e.localizedMessage}")
            if (e is SecurityException || e is FileNotFoundException) {
                permissionDenialLiveData.postValue(0)
            }
            return false
        }
    }

    /**
     * 加载详情页
     */
    private suspend fun loadBookInfo(request: ReadBook.ReaderRequest, book: Book): Boolean {
        val source = request.source ?: return true
        try {
            WebBook.getBookInfoAwait(source, book, canReName = false)
            return true
        } catch (e: Throwable) {
            currentCoroutineContext().ensureActive()
            ReadBook.withSession(request.session) {
                ReadBook.upMsg("详情页出错: ${e.localizedMessage}")
            }
            return false
        }
    }

    /**
     * 加载目录
     */
    fun loadChapterList(book: Book, configure: Book.() -> Unit = {}) {
        val request = ReadBook.readerRequest()?.takeIf { it.book === book } ?: return
        execute {
            val updated = book.copyForChapterList().apply(configure)
            val session = loadChapterListAwait(request, updated) ?: return@execute
            ReadBook.withSession(session) { ReadBook.upMsg(null) }
        }
    }

    private suspend fun loadChapterListAwait(
        request: ReadBook.ReaderRequest,
        updated: Book,
    ): ReaderSession? {
        val local = request.book.isLocal
        try {
            val chapters = if (local) {
                LocalBook.getChapterList(updated)
            } else {
                val source = request.source
                    ?: throw NoStackTraceException(context.getString(R.string.error_no_source))
                WebBook.getChapterListAwait(source, updated, true).getOrThrow()
            }
            currentCoroutineContext().ensureActive()
            return ReadBook.commitChapterList(request, updated, chapters)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            AppLog.put("LoadTocError:${e.localizedMessage}", e)
            ReadBook.withSession(request.session) {
                if (local && (e is SecurityException || e is FileNotFoundException)) {
                    permissionDenialLiveData.postValue(1)
                } else {
                    val error = if (local) {
                        "LoadTocError:${e.localizedMessage}"
                    } else {
                        context.getString(R.string.error_load_toc)
                    }
                    ReadBook.upMsg(error)
                }
            }
            return null
        }
    }

    /**
     * 同步进度
     */
    fun syncBookProgress(
        book: Book,
        scope: CoroutineScope = viewModelScope,
        alertSync: ((progress: BookProgress) -> Unit)? = null
    ) {
        if (!AppConfig.syncBookProgress) return
        val session = ReadBook.sessionFor(book.bookUrl) ?: return
        execute(scope) {
            AppWebDav.getBookProgress(book)
        }.onError {
            AppLog.put("拉取阅读进度失败《${book.name}》\n${it.localizedMessage}", it)
        }.onSuccess { progress ->
            progress ?: return@onSuccess
            if (progress.durChapterIndex == book.durChapterIndex && progress.durChapterPos == book.durChapterPos) {
                return@onSuccess
            }
            if (progress.durChapterIndex < book.durChapterIndex ||
                (progress.durChapterIndex == book.durChapterIndex
                        && progress.durChapterPos < book.durChapterPos)
            ) {
                ReadBook.withSession(session) { alertSync?.invoke(progress) }
            } else if (progress.durChapterIndex < book.simulatedTotalChapterNum()) {
                ReadBook.withSession(session) {
                    ReadBook.setProgress(progress)
                    AppLog.put("自动同步阅读进度成功《${book.name}》 ${progress.durChapterTitle}")
                    context.toastOnUi("已同步最新阅读进度")
                }
            }
        }
    }

    /**
     * 换源
     */
    fun changeTo(book: Book, toc: List<BookChapter>, onSuccess: () -> Unit = {}) {
        changeTo(viewModelScope, book, toc, onSuccess)
    }

    private fun changeTo(
        scope: CoroutineScope, book: Book, toc: List<BookChapter>, onSuccess: () -> Unit,
    ) {
        scope.ensureActive()
        changeSourceCoroutine?.cancel()
        changeSourceCoroutine = execute(scope) {
            val oldBook = ReadBook.book
            val replacement = book.copyForChapterList()
            oldBook?.copyForChapterList()?.migrateTo(replacement, toc)
            replacement.removeType(BookType.updateError)
            currentCoroutineContext().ensureActive()
            replaceBookAfterSourceChange(oldBook, replacement, toc, clearActiveReader = false)
            currentCoroutineContext().ensureActive()
            ReadBook.upReadTime()
            ReadBook.resetData(replacement, currentCoroutineContext().job)
            currentCoroutineContext().ensureActive()
            ReadBook.upMsg(null)
            ReadBook.loadContent(resetPageOffset = true)
        }.onSuccess {
            onSuccess()
            postEvent(EventBus.SOURCE_CHANGED, book.bookUrl)
        }.onError {
            AppLog.put("换源失败\n$it", it, true)
        }
    }

    /**
     * 自动换源
     */
    private fun autoChangeSource(scope: CoroutineScope, name: String, author: String) {
        if (!AppConfig.autoChangeSource) return
        // Both search and migration belong to this startup, not the retained ViewModel.
        execute(scope) {
            val sources = appDb.bookSourceDao.allTextEnabledPart
            currentCoroutineContext().ensureActive()
            flow {
                for (source in sources) {
                    source.getBookSource()?.let {
                        emit(it)
                    }
                }
            }.onStart {
                ReadBook.upMsg(context.getString(R.string.source_auto_changing))
            }.mapParallelSafe(AppConfig.threadCount) { source ->
                val book = WebBook.preciseSearchAwait(source, name, author).getOrThrow()
                if (book.tocUrl.isEmpty()) {
                    WebBook.getBookInfoAwait(source, book)
                }
                val toc = WebBook.getChapterListAwait(source, book).getOrThrow()
                val chapter = toc.getOrElse(book.durChapterIndex) {
                    toc.last()
                }
                val nextChapter = toc.getOrElse(chapter.index) {
                    toc.first()
                }
                WebBook.getContentAwait(
                    bookSource = source,
                    book = book,
                    bookChapter = chapter,
                    nextChapterUrl = nextChapter.url
                )
                book to toc
            }.take(1).onEach { (book, toc) ->
                changeTo(scope, book, toc) {}
            }.onEmpty {
                throw NoStackTraceException("没有合适书源")
            }.onCompletion {
                currentCoroutineContext().ensureActive()
                ReadBook.upMsg(null)
            }.catch {
                AppLog.put("自动换源失败\n${it.localizedMessage}", it)
                context.toastOnUi("自动换源失败\n${it.localizedMessage}")
            }.collect()
        }
    }

    fun openChapter(
        index: Int,
        durChapterPos: Int = 0,
        highlightLayoutTitleLength: Int? = null,
        highlightAnchorText: String? = null,
        pdfPageIndex: Int? = null,
        success: (() -> Unit)? = null
    ) {
        ReadBook.openChapter(
            index,
            durChapterPos,
            highlightLayoutTitleLength = highlightLayoutTitleLength,
            highlightAnchorText = highlightAnchorText,
            pdfPageIndex = pdfPageIndex,
            success = success
        )
    }

    fun removeFromBookshelf(success: (() -> Unit)?) {
        val book = ReadBook.book
        Coroutine.async {
            book?.delete()
        }.onSuccess {
            success?.invoke()
        }
    }

    fun prepareSourceReimport() {
        val book = ReadBook.book?.takeUnless { it.isLocal } ?: return
        if (sourceReimportLoading || pendingSourceReimport.value != null) return
        val bookUrl = book.bookUrl
        val sourceUrl = book.origin
        sourceReimportLoading = true
        execute {
            appDb.bookSourceDao.getBookSource(sourceUrl)?.let { GSON.toJson(it) }
        }.onSuccess { json ->
            if (ReadBook.book?.bookUrl != bookUrl || ReadBook.book?.origin != sourceUrl) {
                return@onSuccess
            }
            if (json == null) context.toastOnUi(R.string.error_no_source)
            else pendingSourceReimport.value = ReaderSourceReimport(bookUrl, sourceUrl, json)
        }.onError {
            context.toastOnUi(it.localizedMessage)
        }.onFinally {
            sourceReimportLoading = false
        }
    }

    fun upBookSource(success: (() -> Unit)?) {
        val request = ReadBook.readerRequest() ?: return
        execute {
            appDb.bookSourceDao.getBookSource(request.book.origin)
        }.onSuccess { source ->
            ReadBook.withSession(request.session) {
                ReadBook.bookSource = source
                success?.invoke()
            }
        }
    }

    fun refreshContentDur(book: Book) {
        val session = ReadBook.sessionFor(book.bookUrl) ?: return
        val index = ReadBook.durChapterIndex
        execute {
            appDb.bookChapterDao.getChapter(book.bookUrl, index)
                ?.let { chapter ->
                    BookHelp.delContent(book, chapter)
                    CacheBook.invalidateChapters(book.bookUrl, index..index)
                    withContext(Main) {
                        ReadBook.withSession(session) {
                            ReadBook.clearResourceChapters(index..index)
                            ReadBook.loadContent(index, resetPageOffset = false)
                        }
                    }
                }
        }
    }

    fun resourceThemeChanged(book: Book): Boolean {
        val index = if (ReadBook.book?.bookUrl == book.bookUrl) ReadBook.durChapterIndex else book.durChapterIndex
        val chapter = appDb.bookChapterDao.getChapter(book.bookUrl, index) ?: return false
        return BookHelp.resourcesOutdated(book, chapter)
    }

    fun refreshResources(book: Book, includePreloaded: Boolean) {
        val request = ReadBook.readerRequest()?.takeIf { it.session.bookUrl == book.bookUrl } ?: return
        val session = request.session
        val source = request.source ?: return
        val currentIndex = ReadBook.durChapterIndex
        val before = if (includePreloaded) maxOf(1, minOf(5, AppConfig.preDownloadNum)) else 0
        val after = if (includePreloaded) maxOf(1, AppConfig.preDownloadNum) else 0
        val indexes = maxOf(0, currentIndex - before)..minOf(ReadBook.chapterSize - 1, currentIndex + after)
        val oldImages = ReadBook.resourceImageSources(indexes)
        val generation = ResourceThemeGeneration.current()
        val previousRefresh = resourceRefreshCoroutine
        val refresh = executeLazy {
            val chapters = appDb.bookChapterDao.getChapterList(book.bookUrl, indexes.first, indexes.last)
                .filterNot { it.isVolume }
            refreshBookResources(source, book,
                chapters.sortedBy { kotlin.math.abs(it.index - currentIndex) }, oldImages, generation,
                onPublished = {
                    CacheBook.invalidateChapters(book.bookUrl, indexes)
                    ReadBook.withSession(session) {
                        ReadBook.clearResourceChapters(indexes)
                        ReadBook.callBack?.upContent()
                        if (ReadBook.durChapterIndex in indexes) ReadBook.loadContent(false)
                    }
                }) {
                ReadBook.isCurrent(session)
            }
        }.onError {
            AppLog.put("刷新资源失败\n${it.localizedMessage}", it, true)
        }
        resourceRefreshCoroutine = refresh
        refresh.invokeOnCompletion {
            runOnUI {
                if (resourceRefreshCoroutine === refresh) {
                    resourceRefreshCoroutine = null
                    resourceRefreshing.value = false
                }
            }
        }
        resourceRefreshing.value = true
        previousRefresh?.cancel()
        refresh.start()
    }

    fun refreshContentAfter(book: Book) {
        val session = ReadBook.sessionFor(book.bookUrl) ?: return
        val indexes = ReadBook.durChapterIndex until book.totalChapterNum
        execute {
            appDb.bookChapterDao.getChapterList(
                book.bookUrl,
                indexes.first,
                book.totalChapterNum
            ).forEach { chapter ->
                BookHelp.delContent(book, chapter)
            }
            CacheBook.invalidateChapters(book.bookUrl, indexes)
            withContext(Main) {
                ReadBook.withSession(session) {
                    ReadBook.clearResourceChapters(indexes)
                    ReadBook.loadContent(false)
                }
            }
        }
    }

    fun refreshContentAll(book: Book) {
        val session = ReadBook.sessionFor(book.bookUrl) ?: return
        execute {
            BookHelp.clearCache(book)
            ReadBook.withSession(session) { ReadBook.loadContent(false) }
        }
    }

    /**
     * 保存内容
     */
    fun saveContent(book: Book, content: String) {
        val session = ReadBook.sessionFor(book.bookUrl) ?: return
        val index = ReadBook.durChapterIndex
        execute {
            appDb.bookChapterDao.getChapter(session.bookUrl, index)
                ?.let { chapter ->
                    BookHelp.saveText(book, chapter, content)
                    ReadBook.withSession(session) { ReadBook.loadContent(index, resetPageOffset = false) }
                }
        }
    }

    /**
     * 反转内容
     */
    fun reverseContent(book: Book) {
        val session = ReadBook.sessionFor(book.bookUrl) ?: return
        val chapterIndex = ReadBook.durChapterIndex
        execute {
            val chapter = appDb.bookChapterDao.getChapter(book.bookUrl, chapterIndex)
                ?: return@execute
            if (BookHelp.reverseContent(book, chapter)) {
                ReadBook.withSession(session) {
                    if (ReadBook.durChapterIndex == chapterIndex) {
                        ReadBook.loadContent(chapterIndex, resetPageOffset = false)
                    }
                }
            }
        }
    }

    /**
     * 内容搜索跳转
     */
    fun searchResultPositions(
        textChapter: TextChapter,
        searchResult: SearchResult
    ): Array<Int> {
        // calculate search result's pageIndex
        val pages = textChapter.pages
        if (searchResult.contentAnchor != null && (!textChapter.isCompleted || pages.isEmpty() ||
                textChapter.chapter.index != searchResult.chapterIndex)) {
            throw ContentSearchAnchorException()
        }
        val content = textChapter.getContent()
        var queryLength = searchContentQuery.length

        var index: Int
        if (searchResult.contentAnchor != null) {
            val match = resolveContentSearchMatch(searchResult, content, textChapter.layoutTitleLength)
                ?: throw ContentSearchAnchorException()
            index = match.first
            queryLength = match.last + 1 - match.first
        } else if (searchResult.isRegex) {
            val regex = Regex(searchContentQuery)
            val matches = regex.findAll(content)
            val match = matches.elementAtOrNull(searchResult.resultCountWithinChapter)
            queryLength = match?.value?.length ?: 0
            index = match?.range?.first ?: -1
        } else {
            var count = 0
            index = content.indexOf(searchContentQuery)
            while (count != searchResult.resultCountWithinChapter) {
                index = content.indexOf(searchContentQuery, index + queryLength)
                count += 1
            }
        }
        val contentPosition = index
        val pageIndex = contentSearchPageIndex(pages.map { it.text.length }, contentPosition)
        var length = pages.take(pageIndex + 1).sumOf { it.text.length }

        // calculate search result's lineIndex
        val currentPage = pages[pageIndex]
        val curTextLines = currentPage.lines
        if (searchResult.contentAnchor != null && curTextLines.isEmpty()) throw ContentSearchAnchorException()
        var lineIndex = 0
        var curLine = curTextLines[lineIndex]
        length = length - currentPage.text.length + curLine.text.length
        if (curLine.isParagraphEnd) length++
        while (length <= contentPosition && lineIndex + 1 < curTextLines.size) {
            lineIndex += 1
            curLine = curTextLines[lineIndex]
            length += curLine.text.length
            if (curLine.isParagraphEnd) length++
        }

        // charIndex
        val currentLine = currentPage.lines[lineIndex]
        var curLineLength = currentLine.text.length
        if (currentLine.isParagraphEnd) curLineLength++
        length -= curLineLength

        val charIndex = contentPosition - length
        var addLine = 0
        var charIndex2 = 0
        // change line
        if ((charIndex + queryLength) > curLineLength) {
            addLine = 1
            charIndex2 = charIndex + queryLength - curLineLength - 1
        }
        // changePage
        if ((lineIndex + addLine + 1) > currentPage.lines.size) {
            addLine = -1
            charIndex2 = charIndex + queryLength - curLineLength - 1
        }
        return arrayOf(pageIndex, lineIndex, charIndex, addLine, charIndex2, queryLength)
    }

    /**
     * 翻转删除重复标题
     */
    fun reverseRemoveSameTitle() {
        execute {
            val book = ReadBook.book ?: return@execute
            val textChapter = ReadBook.curTextChapter ?: return@execute
            BookHelp.setRemoveSameTitle(
                book, textChapter.chapter, !textChapter.sameTitleRemoved
            )
            ReadBook.loadContent(ReadBook.durChapterIndex)
        }
    }

    /**
     * 刷新图片
     */
    fun refreshImage(src: String) {
        val book = ReadBook.book ?: return
        execute {
            ImageProvider.clearImage(book, src)
        }.onSuccess {
            if (ReadBook.book?.bookUrl == book.bookUrl) {
                ReadBook.loadContent(false)
            }
        }
    }

    /**
     * 保存图片
     */
    fun saveImage(src: String?, uri: Uri) {
        src ?: return
        val book = ReadBook.book ?: return
        execute {
            val image = BookHelp.getImage(book, src)
            FileInputStream(image).use { input ->
                if (uri.isContentScheme()) {
                    DocumentFile.fromTreeUri(context, uri)?.let { doc ->
                        val imageDoc = DocumentUtils.createFileIfNotExist(doc, image.name)!!
                        context.contentResolver.openOutputStream(imageDoc.uri)!!.use { output ->
                            input.copyTo(output)
                        }
                    }
                } else {
                    val dir = File(uri.path ?: uri.toString())
                    val file = FileUtils.createFileIfNotExist(dir, image.name)
                    FileOutputStream(file).use { output ->
                        input.copyTo(output)
                    }
                }
            }
        }.onError {
            AppLog.put("保存图片出错\n${it.localizedMessage}", it)
            context.toastOnUi("保存图片出错\n${it.localizedMessage}")
        }
    }

    /**
     * 替换规则变化
     */
    fun replaceRuleChanged() {
        execute {
            ReadBook.book?.let {
                ContentProcessor.get(it.name, it.origin).upReplaceRules()
                ReadBook.clearTextChapter()
                ReadBook.loadContent(resetPageOffset = false)
            }
        }
    }

    fun disableSource() {
        execute {
            ReadBook.bookSource?.let {
                it.enabled = false
                appDb.bookSourceDao.update(it)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (BaseReadAloudService.isRun && BaseReadAloudService.pause) {
            ReadAloud.stop(context)
        }
    }

}
