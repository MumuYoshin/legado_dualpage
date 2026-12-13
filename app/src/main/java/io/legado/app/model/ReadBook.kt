package io.legado.app.model

import android.util.Log
import io.legado.app.BuildConfig
import io.legado.app.constant.AppConst
import io.legado.app.constant.AppLog
import io.legado.app.constant.EventBus
import io.legado.app.constant.PageAnim.scrollPageAnim
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookHighlight
import io.legado.app.data.entities.BookProgress
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.HighlightRule
import io.legado.app.data.entities.ReplaceRule
import io.legado.app.data.entities.ReadRecord
import io.legado.app.data.entities.copyForChapterList
import io.legado.app.data.entities.replaceChapterList
import io.legado.app.data.entities.updateSnapshot
import io.legado.app.data.entities.saveWithCover
import io.legado.app.help.AppWebDav
import io.legado.app.help.HighlightAnchor
import io.legado.app.help.HighlightMatcher
import io.legado.app.help.HighlightRuleMatcher
import io.legado.app.help.HighlightStyle
import io.legado.app.help.HighlightTextBuilder
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.ContentSaveToken
import io.legado.app.help.book.ContentProcessor
import io.legado.app.help.book.isImage
import io.legado.app.help.book.isLocal
import io.legado.app.help.book.isPdf
import io.legado.app.model.localBook.PdfFile
import io.legado.app.ui.book.read.page.findPdfPagePosition
import io.legado.app.help.book.isSameNameAuthor
import io.legado.app.help.book.readSimulating
import io.legado.app.help.book.simulatedTotalChapterNum
import io.legado.app.help.book.update
import io.legado.app.help.book.updateTo
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.help.globalExecutor
import io.legado.app.model.localBook.TextFile
import io.legado.app.model.webBook.WebBook
import io.legado.app.service.BaseReadAloudService
import io.legado.app.service.CacheBookService
import io.legado.app.ui.book.read.page.entities.TextChapter
import io.legado.app.ui.book.read.page.entities.column.ImageColumn
import io.legado.app.ui.book.read.page.entities.TextPage
import io.legado.app.ui.book.read.page.provider.ChapterProvider
import io.legado.app.ui.book.read.page.provider.HighlightSpacing
import io.legado.app.ui.book.read.page.provider.LayoutProgressListener
import io.legado.app.ui.book.read.page.vertical.VerticalPageTurnHelper
import io.legado.app.utils.GSON
import io.legado.app.utils.postEvent
import io.legado.app.utils.putPrefString
import io.legado.app.utils.stackTraceStr
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers.Default
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.min

internal fun resolveHighlightChapterPosition(
    rawPosition: Int,
    sourceTitleLength: Int,
    currentTitleLength: Int
): Int {
    val currentLength = currentTitleLength.coerceAtLeast(0)
    val sourceLength = sourceTitleLength.takeIf { it >= 0 } ?: currentLength
    return (rawPosition - sourceLength).coerceAtLeast(0) + currentLength
}

// ponytail: fixed 64-character anchor; use contextual matching if sources rewrite larger spans.
private const val REFRESH_POSITION_ANCHOR_LENGTH = 64

internal fun resolveLayoutBodyPosition(source: String, position: Int, target: String): Int? {
    if (source == target) return position.coerceIn(0, target.length)
    val sourceParagraphs = source.split('\n')
    val targetParagraphs = target.split('\n')
    // Indentation contributes to chapterPosition. Match the entire body before using
    // paragraph order, so repeated sentences stay in their original paragraph.
    if (sourceParagraphs.size != targetParagraphs.size || sourceParagraphs.indices.any {
            sourceParagraphs[it].trimStart() != targetParagraphs[it].trimStart()
        }) return null
    var sourceStart = 0
    var targetStart = 0
    for (index in sourceParagraphs.indices) {
        val old = sourceParagraphs[index]
        val new = targetParagraphs[index]
        if (position <= sourceStart + old.length) {
            val oldIndent = old.length - old.trimStart().length
            val newIndent = new.length - new.trimStart().length
            val offset = (position - sourceStart - oldIndent).coerceAtLeast(0)
            return targetStart + (newIndent + offset).coerceAtMost(new.length)
        }
        sourceStart += old.length + 1
        targetStart += new.length + 1
    }
    return target.length
}

internal fun resolveReplacePreviewPosition(
    sourceText: String,
    sourceTitleLength: Int,
    sourcePosition: Int,
    previewText: String,
    previewTitleLength: Int,
): Int {
    val sourceTitle = sourceTitleLength.coerceAtLeast(0)
    val previewTitle = previewTitleLength.coerceAtLeast(0)
    val sourceBody = sourceText.drop(sourceTitle)
    val previewBody = previewText.drop(previewTitle)
    val sourceBodyPosition = (sourcePosition - sourceTitle).coerceIn(0, sourceBody.length)
    val anchor = sourceBody.drop(sourceBodyPosition).take(REFRESH_POSITION_ANCHOR_LENGTH)
    val previewBodyPosition = (if (anchor.isEmpty()) {
        sourceBodyPosition.coerceAtMost(previewBody.length)
    } else {
        HighlightAnchor.jumpPos(previewBody, sourceBodyPosition, anchor)
    }).coerceIn(0, previewBody.length)
    return previewTitle + previewBodyPosition
}


@Suppress("MemberVisibilityCanBePrivate")
object ReadBook : CoroutineScope by MainScope() {
    /** Nonzero while the paragraph reader is resumed; scopes delayed speech events to that view. */
    @Volatile var paragraphReaderVisibleSession = 0L

    data class ReplacePreview(
        val sourceChapter: TextChapter,
        val previewChapter: TextChapter,
        val sourcePosition: Int,
        val sourceProgressPosition: Int,
        val chapterPosition: Int,
        val bookUrl: String,
        val chapterIndex: Int,
    )

    private data class ManualReplaceRules(
        val title: List<ReplaceRule>,
        val content: List<ReplaceRule>,
    ) {
        val enabled get() = title.isNotEmpty() || content.isNotEmpty()
    }

    private val prefetchState = PrefetchState()

    private val resetLock = Any()
    private var opening = false
    @Volatile
    private var activeBook: Book? = null

    // Direct assignments (including deletion and TOC redirects) also cross this boundary.
    var book: Book?
        get() = activeBook
        @Synchronized set(value) {
            if (opening || value == null || prefetchState.sessionFor(value.bookUrl) == null ||
                activeBook?.origin != value.origin
            ) {
                opening = false
                prefetchState.reset(value?.bookUrl)
                preDownloadTask?.cancel()
                preDownloadTask = null
                if (value == null || bookSource?.bookSourceUrl != value.origin) bookSource = null
            }
            activeBook = value
        }

    @Synchronized
    internal fun sessionFor(bookUrl: String): ReaderSession? {
        if (opening || activeBook?.bookUrl != bookUrl) return null
        return prefetchState.sessionFor(bookUrl)
    }

    internal fun isCurrent(session: ReaderSession): Boolean =
        prefetchState.isCurrent(session) && activeBook?.bookUrl == session.bookUrl

    @Synchronized
    internal fun withSession(session: ReaderSession, action: () -> Unit) {
        if (isCurrent(session)) action()
    }

    @Synchronized
    internal fun readerRequest(): ReaderRequest? {
        val book = activeBook ?: return null
        val session = sessionFor(book.bookUrl) ?: return null
        val source = bookSource?.takeIf { it.bookSourceUrl == book.origin }
        return ReaderRequest(session, book, source)
    }

    internal class ReaderRequest(val session: ReaderSession, val book: Book, val source: BookSource?)

    var callBack: CallBack? = null
    var highlights: List<BookHighlight> = emptyList()
        private set
    @Volatile
    private var highlightsVersion = 0L
    var highlightRules: List<HighlightRule> = emptyList()
        private set
    private var highlightRulesVersion = 0L
    private var highlightRulesBookUrl: String? = null
    var inBookshelf = false
    var chapterSize = 0
    var simulatedChapterSize = 0
    var durChapterIndex = 0
    var durChapterPos = 0
    var isLocalBook = true
    var chapterChanged = false
    var prevTextChapter: TextChapter? = null
    var curTextChapter: TextChapter? = null
    var nextTextChapter: TextChapter? = null
    @Volatile
    @set:Synchronized
    var bookSource: BookSource? = null
    var msg: String? = null
    private val readRecordLock = Any()
    private var readRecord = ReadRecord()
    private val chapterLoadingJobs = ConcurrentHashMap<Int, Coroutine<*>>()
    private val prevChapterLoadingLock = Mutex()
    private val curChapterLoadingLock = Mutex()
    private val nextChapterLoadingLock = Mutex()
    private var pendingHighlightJump: PendingHighlightJump? = null
    private var pendingHighlightAnchor: PendingHighlightAnchor? = null
    private data class PendingPdfJump(val bookUrl: String, val chapterIndex: Int, val pageIndex: Int)
    private var pendingPdfJump: PendingPdfJump? = null
    var readStartTime: Long = System.currentTimeMillis()

    /* 跳转进度前进度记录 */
    var lastBookProgress: BookProgress? = null

    /* web端阅读进度记录 */
    var webBookProgress: BookProgress? = null

    @Volatile
    private var preDownloadTask: Job? = null
    val downloadedChapters: Set<Int> get() = prefetchState.downloadedSnapshot()
    val downloadFailChapters: Map<Int, Int> get() = prefetchState.failureSnapshot()
    var contentProcessor: ContentProcessor? = null
    val downloadScope = CoroutineScope(SupervisorJob() + IO)
    val preDownloadSemaphore = Semaphore(2)
    val executor = globalExecutor

    // Invalidate the old generation *before* cancellation (which itself triggers callbacks).
    // Do not expose the new session to readers until the book and its source are both ready.
    private fun openSession(book: Book, update: Boolean, startup: Job?, onReady: () -> Unit) {
        val session = synchronized(this) {
            // A cancelled startup must not invalidate a newer session, even for the same URL.
            startup?.ensureActive()
            opening = true
            checkNotNull(prefetchState.reset(book.bookUrl))
        }
        try {
            // May stop CacheBook models; never hold the reader monitor while doing so.
            synchronized(resetLock) {
                if (!prefetchState.isCurrent(session)) return
                releaseAndCancel()
            }
            prepareSession(session, book, update, startup, onReady)
        } finally {
            synchronized(this) {
                // Don't leave a partial session available if initialization failed.
                if (opening && prefetchState.isCurrent(session)) this.book = null
            }
        }
    }

    private fun prepareSession(
        session: ReaderSession, book: Book, update: Boolean, startup: Job?, onReady: () -> Unit,
    ) {
        startup?.ensureActive()
        val count = appDb.bookChapterDao.getChapterCount(session.bookUrl)
        val source = if (book.isLocal) null else appDb.bookSourceDao.getBookSource(book.origin)
        val manual = appDb.bookHighlightDao.getByBook(session.bookUrl)
        val rules = appDb.highlightRuleDao.findEnabledByBook(book.name, book.origin)
        // A cold processor loads replacement rules. Do not hold the reader monitor during IO.
        val processor = ContentProcessor.get(book)
        synchronized(this) {
            startup?.ensureActive()
            if (!prefetchState.isCurrent(session)) return
            check(session.bookUrl == book.bookUrl) { "Book URL changed while opening the reader" }
            synchronized(readRecordLock) {
                if (!update || readRecord.bookName != book.name || readRecord.author != book.author) {
                    if (update) upReadTime()
                    resetReadRecord(book)
                }
                startup?.ensureActive()
                activeBook = book
            }
            contentProcessor = processor
            applyHighlights(manual)
            applyHighlightRules(book, rules)
            chapterSize = count
            simulatedChapterSize = if (book.readSimulating()) book.simulatedTotalChapterNum() else count
            applyBookSource(book, source)
            opening = false
            onReady()
        }
    }

    fun resetData(book: Book) = resetData(book, startup = null)

    internal fun resetData(book: Book, startup: Job?) {
        val positionAnchor = pendingHighlightAnchor
        openSession(book, update = false, startup = startup) {
            durChapterIndex = book.durChapterIndex
            durChapterPos = book.durChapterPos
            isLocalBook = book.isLocal
            clearTextChapter()
            pendingHighlightAnchor = positionAnchor?.takeIf {
                it.waitForLayout &&
                    it.bookUrl == book.bookUrl &&
                    it.chapterIndex == book.durChapterIndex &&
                    it.rawPosition == book.durChapterPos
            }
            callBack?.upContent()
            callBack?.upMenuView()
            callBack?.upPageAnim()
            lastBookProgress = null
            webBookProgress = null
            TextFile.clear()
        }
    }

    private fun manualReplaceRules(book: Book): ManualReplaceRules? {
        if (!AppConfig.manualReplaceRule) return null
        val ids = book.config.manualReplaceRuleIds
        val rules = if (ids.isEmpty()) {
            emptyList()
        } else {
            appDb.replaceRuleDao.findByIds(*ids.toLongArray())
        }
        return ManualReplaceRules(
            title = rules.filter { it.scopeTitle },
            content = rules.filter { it.scopeContent },
        )
    }

    internal fun processChapterContent(book: Book, chapter: BookChapter, content: String) =
        ContentProcessor.get(book).let { processor ->
            val manualRules = manualReplaceRules(book)
            val title = chapter.getDisplayTitle(
                manualRules?.title ?: processor.getTitleReplaceRules(),
                manualRules?.enabled ?: book.getUseReplaceRule(),
                replaceBook = book.toReplaceBook(),
            )
            title to processor.getContent(
                book, chapter, content, includeTitle = false,
                replaceEnabledOverride = manualRules?.enabled,
                titleReplaceRulesOverride = manualRules?.title,
                contentReplaceRulesOverride = manualRules?.content,
            )
        }

    fun loadHighlights(book: Book) = applyHighlights(appDb.bookHighlightDao.getByBook(book.bookUrl))

    private fun applyHighlights(manual: List<BookHighlight>) {
        invalidateHighlightSpacing()
        highlights = manual
        highlightsVersion++
    }

    fun loadHighlightRules(book: Book) =
        applyHighlightRules(book, appDb.highlightRuleDao.findEnabledByBook(book.name, book.origin))

    private fun applyHighlightRules(book: Book, rules: List<HighlightRule>) {
        invalidateHighlightRuleMatches()
        highlightRules = rules
        highlightRulesBookUrl = book.bookUrl
        highlightRulesVersion++
    }

    fun upHighlightRules() {
        book?.let { loadHighlightRules(it) }
        callBack?.upContent(resetPageOffset = false)
    }

    fun ruleMatchesOfChapter(textChapter: TextChapter): List<HighlightRuleMatcher.RuleMatch> {
        val request = readerRequest() ?: return emptyList()
        val currentBook = request.book
        if (highlightRules.isEmpty() || !textChapter.isCompleted) return emptyList()
        if (!textChapter.isForBook(currentBook) || !isActiveTextChapter(textChapter)) {
            return emptyList()
        }
        val version = highlightRulesVersion
        val bookUrl = currentBook.bookUrl
        if (textChapter.highlightRuleMatchesVersion == version &&
            textChapter.highlightRuleMatchesBookUrl == bookUrl
        ) {
            return textChapter.highlightRuleMatches ?: emptyList()
        }
        if (textChapter.highlightRuleMatchesJob?.isActive == true) return emptyList()
        val rules = highlightRules.map {
            HighlightRuleMatcher.Rule(
                it.id,
                it.pattern,
                it.isRegex,
                it.styleObj(),
                it.timeoutMillisecond,
                applyToTitle = it.applyToTitle,
                applyToBody = it.applyToBody
            )
        }
        val chapterBookUrl = textChapter.chapter.bookUrl
        val chapterIndex = textChapter.chapter.index
        lateinit var job: Job
        job = launch(Default, start = CoroutineStart.LAZY) {
            val matchResult = HighlightRuleMatcher.matchDetailed(
                chapterText(textChapter),
                rules,
                shouldContinue = { job.isActive },
                titleLength = textChapter.layoutTitleLength
            )
            withContext(Main) {
                withSession(request.session) {
                    if (highlightRulesVersion != version ||
                        highlightRulesBookUrl != bookUrl ||
                        book?.bookUrl != bookUrl ||
                        textChapter.chapter.bookUrl != chapterBookUrl ||
                        textChapter.chapter.index != chapterIndex ||
                        !textChapter.isCompleted ||
                        !isActiveTextChapter(textChapter) ||
                        textChapter.highlightRuleMatchesJob !== job
                    ) return@withSession
                    textChapter.highlightRuleMatches = if (matchResult.completed) {
                        matchResult.matches
                    } else {
                        emptyList()
                    }
                    textChapter.highlightRuleMatchesVersion = version
                    textChapter.highlightRuleMatchesBookUrl = bookUrl
                    callBack?.upContent(resetPageOffset = false)
                }
            }
        }
        textChapter.highlightRuleMatchesJob = job
        job.invokeOnCompletion {
            if (textChapter.highlightRuleMatchesJob === job) {
                textChapter.highlightRuleMatchesJob = null
            }
        }
        job.start()
        return emptyList()
    }

    private fun chapterText(textChapter: TextChapter): String {
        textChapter.highlightText?.let { return it }
        val cacheResult = textChapter.isCompleted
        val text = HighlightTextBuilder.build(
            textChapter.pages.flatMap { page ->
                page.lines.map { line ->
                    HighlightTextBuilder.LineInput(line.text, line.isParagraphEnd)
                }
            }
        )
        if (cacheResult) textChapter.highlightText = text
        return text
    }

    private fun isActiveTextChapter(textChapter: TextChapter): Boolean {
        return prevTextChapter === textChapter ||
            curTextChapter === textChapter ||
            nextTextChapter === textChapter
    }

    private fun observeHighlightRuleLayout(textChapter: TextChapter) {
        textChapter.setProgressListener(object : LayoutProgressListener {
            override fun onLayoutCompleted() {
                launch { ruleMatchesOfChapter(textChapter) }
            }
        })
        if (textChapter.isCompleted) ruleMatchesOfChapter(textChapter)
    }

    private fun invalidateHighlightRuleMatches() {
        invalidateHighlightSpacing()
        prevTextChapter?.invalidateHighlightRuleMatches()
        curTextChapter?.invalidateHighlightRuleMatches()
        nextTextChapter?.invalidateHighlightRuleMatches()
    }

    private fun invalidateHighlightSpacing() {
        listOfNotNull(prevTextChapter, curTextChapter, nextTextChapter).forEach {
            it.highlightSpacingJob?.cancel()
            it.highlightSpacingJob = null
            it.highlightSpacingRequest = null
        }
    }

    fun highlightRangesOfChapter(chapter: TextChapter): List<HighlightMatcher.Range> {
        val rules = ruleMatchesOfChapter(chapter).map {
            HighlightMatcher.Range(it.start, it.end, it.style, it.applyToTitle, it.applyToBody)
        }
        val titleLength = chapter.layoutTitleLength
        val manual = if (titleLength >= 0) {
            anchoredHighlightsOfChapter(chapter, titleLength).map { (highlight, anchor) ->
                HighlightMatcher.Range(anchor.start + titleLength, anchor.end + titleLength,
                    highlight.styleObj())
            }
        } else emptyList()
        return rules + manual
    }

    private fun highlightLayoutState() = listOf(
        ReadBookConfig.config.copy(), ReadBookConfig.useZhLayout,
        ReadBookConfig.textFullJustify, ReadBookConfig.hangingPunctuation,
        ReadBookConfig.punctuationCompress, AppConfig.adaptSpecialStyle,
        book?.getPageAnim(), book?.getImageStyle(),
        listOf(ChapterProvider.titlePaint, ChapterProvider.titleNumberPaint,
            ChapterProvider.contentPaint).map {
            listOf(it, it.textSize, it.textScaleX, it.textSkewX, it.letterSpacing,
                it.typeface, it.color, it.flags, it.fontFeatureSettings)
        },
        ChapterProvider.viewWidth, ChapterProvider.viewHeight, ChapterProvider.doublePage,
        ChapterProvider.visibleWidth, ChapterProvider.visibleHeight,
        ChapterProvider.paddingLeft, ChapterProvider.paddingTop, ChapterProvider.paddingRight,
        ChapterProvider.paddingBottom,
        ChapterProvider.lineSpacingExtra, ChapterProvider.titleLineSpacingExtra,
        ChapterProvider.paragraphSpacing, ChapterProvider.titleTopSpacing,
        ChapterProvider.titleBottomSpacing, ChapterProvider.indentCharWidth,
    )

    /** Whether styles can be applied to the currently visible, coherent layout. */
    fun upHighlightSpacing(chapter: TextChapter, ranges: List<HighlightMatcher.Range>): Boolean {
        if (chapter.pages.firstOrNull()?.isVertical == true) return true
        val request = readerRequest() ?: return true
        val currentBook = request.book
        val session = request.session
        if (!chapter.isCompleted || chapter.isTransient || !chapter.isForBook(currentBook) ||
            !isActiveTextChapter(chapter)
        ) return true
        if (chapter.highlightSpacingJob?.isActive == true ||
            (chapter.highlightRuleMatchesJob?.isActive == true &&
                chapter.highlightRuleMatchesVersion != highlightRulesVersion)
        ) return false
        if (chapter.highlightSpacing.isEmpty && ranges.none {
                it.style.changesTextMetrics || it.style.resolvedHorizontalPadding != null ||
                    it.style.fill != 0 && it.style.resolvedFillShape == HighlightStyle.FillShape.PILL
            }) return true
        // Always measure from the original advances; measuring the replacement compounds padding.
        val base = chapter.highlightSpacingBase ?: chapter
        // Completed lines receive review columns on Main. Snapshot their advances here.
        val spacing = HighlightSpacing.resolve(base, ranges)
        if (spacing == chapter.highlightSpacing) return true
        val manualVersion = highlightsVersion
        val ruleVersion = highlightRulesVersion
        val bookUrl = currentBook.bookUrl
        val chapterUrl = chapter.chapter.url
        val chapterIndex = chapter.chapter.index
        val contentToken = BookHelp.contentSaveToken(currentBook, chapter.chapter)
        val layoutState = highlightLayoutState()
        lateinit var job: Job
        fun isCurrent() = ReadBook.isCurrent(session) && book === currentBook && book?.bookUrl == bookUrl &&
            chapter.chapter.url == chapterUrl && chapter.chapter.index == chapterIndex &&
            isActiveTextChapter(chapter) && chapter.highlightSpacingJob === job &&
            highlightsVersion == manualVersion && highlightRulesVersion == ruleVersion &&
            BookHelp.isContentSaveCurrent(contentToken)
        job = launch(start = CoroutineStart.LAZY) {
            var retry = false
            try {
                if (!isCurrent() || layoutState != highlightLayoutState()) return@launch
                chapter.highlightSpacingRequest = spacing
                val replacement = if (spacing.isEmpty) base else coroutineScope {
                    val result = base.layoutWithHighlightSpacing(this, spacing)
                        ?: return@coroutineScope null
                    for (page in result.layoutChannel) {
                        ensureActive()
                        if (!isCurrent()) throw CancellationException("Highlight layout was superseded")
                    }
                    result
                } ?: return@launch
                val sameText = withContext(Default) { chapterText(base) == chapterText(replacement) }
                if (!isCurrent()) return@launch
                if (layoutState != highlightLayoutState()) {
                    retry = true
                    return@launch
                }
                check(sameText && base.layoutTitleLength == replacement.layoutTitleLength) {
                    "Highlight spacing changed canonical chapter text"
                }
                if (!replacement.isCompleted) return@launch
                // Review counts can arrive while layout runs without changing highlight versions.
                if (HighlightSpacing.resolve(base, ranges) != spacing) {
                    retry = true
                    return@launch
                }
                replacement.highlightRuleMatches = chapter.highlightRuleMatches
                replacement.highlightRuleMatchesVersion = chapter.highlightRuleMatchesVersion
                replacement.highlightRuleMatchesBookUrl = chapter.highlightRuleMatchesBookUrl
                replacement.manualHighlightAnchors = chapter.manualHighlightAnchors
                replacement.manualHighlightAnchorsVersion = chapter.manualHighlightAnchorsVersion
                replacement.manualHighlightAnchorsTitleLength = chapter.manualHighlightAnchorsTitleLength
                // Publish a complete chapter on Main. Keep the latest durChapterPos, including
                // any user navigation that happened while the replacement was being laid out.
                synchronized(this@ReadBook) {
                    if (!isCurrent()) return@launch
                    if (prevTextChapter === chapter) prevTextChapter = replacement
                    if (curTextChapter === chapter) curTextChapter = replacement
                    if (nextTextChapter === chapter) nextTextChapter = replacement
                    callBack?.upContent(chapterIndex - durChapterIndex, resetPageOffset = false)
                }
                publishTextChapterReady(session, currentBook, replacement, contentToken)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                AppLog.put("Highlight spacing layout failed", error)
            } finally {
                if (chapter.highlightSpacingJob === job) {
                    chapter.highlightSpacingJob = null
                    chapter.highlightSpacingRequest = null
                    if (retry) upHighlightSpacing(chapter, highlightRangesOfChapter(chapter))
                }
            }
        }
        chapter.highlightSpacingJob = job
        job.start()
        return false
    }

    fun highlightsOfChapter(
        chapter: TextChapter,
        layoutTitleLength: Int? = null
    ): List<BookHighlight> {
        val currentBook = book ?: return emptyList()
        val bookChapter = chapter.chapter
        val legacyBound = highlights.filter {
            it.bindLegacyChapter(currentBook, bookChapter, chapter.title)
        }
        if (legacyBound.isNotEmpty()) {
            val legacyTimes = legacyBound.map { it.time }
            executor.execute {
                appDb.bookHighlightDao.bindChapterUrl(legacyTimes, bookChapter.url)
            }
        }
        val chapterHighlights = highlights
            .filter { it.isForChapter(currentBook, bookChapter) }
            .sortedWith(compareBy(BookHighlight::chapterPos, BookHighlight::time))
        val titleLength = layoutTitleLength ?: return chapterHighlights
        val pinned = chapterHighlights.filter { it.pinLayoutTitleLength(titleLength) }
        if (pinned.isNotEmpty()) {
            executor.execute {
                appDb.bookHighlightDao.pinLayoutTitleLength(
                    currentBook.bookUrl,
                    bookChapter.url,
                    titleLength
                )
            }
        }
        return chapterHighlights
    }

    fun anchoredHighlightsOfChapter(
        chapter: TextChapter,
        layoutTitleLength: Int
    ): List<Pair<BookHighlight, HighlightAnchor.Anchor>> {
        val version = highlightsVersion
        if (chapter.isCompleted &&
            chapter.manualHighlightAnchorsVersion == version &&
            chapter.manualHighlightAnchorsTitleLength == layoutTitleLength
        ) {
            return chapter.manualHighlightAnchors.orEmpty()
        }
        val chapterHighlights = highlightsOfChapter(chapter, layoutTitleLength)
        if (!chapter.isCompleted) {
            return chapterHighlights.map { highlight ->
                highlight to HighlightAnchor.Anchor(
                    highlight.bodyStart(layoutTitleLength),
                    highlight.bodyEnd(layoutTitleLength)
                )
            }
        }
        val anchors = if (chapterHighlights.isEmpty()) {
            emptyList()
        } else {
            val bodyText = chapterText(chapter).drop(layoutTitleLength)
            chapterHighlights.mapNotNull { highlight ->
                HighlightAnchor.reanchor(
                    bodyText,
                    highlight.bodyStart(layoutTitleLength),
                    highlight.bodyEnd(layoutTitleLength),
                    highlight.bookText
                )?.let { highlight to it }
            }
        }
        if (highlightsVersion == version) {
            chapter.manualHighlightAnchors = anchors
            chapter.manualHighlightAnchorsTitleLength = layoutTitleLength
            chapter.manualHighlightAnchorsVersion = version
        }
        return anchors
    }

    fun addHighlight(highlight: BookHighlight) {
        appDb.bookHighlightDao.insert(highlight)
        if (!highlight.isForBook(book)) return
        highlights = (highlights.filterNot { it.time == highlight.time } + highlight)
            .sortedWith(
                compareBy(BookHighlight::chapterIndex, BookHighlight::chapterPos, BookHighlight::time)
            )
        highlightsVersion++
        invalidateHighlightSpacing()
        callBack?.upContent(resetPageOffset = false)
    }

    fun updateHighlightStyle(highlight: BookHighlight, style: HighlightStyle) {
        highlight.applyStyle(style)
        val chapter = listOfNotNull(prevTextChapter, curTextChapter, nextTextChapter)
            .firstOrNull { highlight.isForChapter(book, it.chapter) }
        val anchors = chapter?.takeIf { it.layoutTitleLength >= 0 }?.let {
            anchoredHighlightsOfChapter(it, it.layoutTitleLength)
        }.orEmpty()
        val anchor = anchors.firstOrNull { it.first.time == highlight.time }?.second
        // Older versions could stack records on the same range; keep their notes and identities.
        val matching = if (anchor == null) listOf(highlight) else {
            anchors.filter { it.second == anchor }.map { it.first }
        }
        matching.forEach { it.applyStyle(style) }
        updateHighlight(*matching.toTypedArray())
    }

    fun updateHighlight(vararg updatedHighlights: BookHighlight) {
        appDb.bookHighlightDao.update(*updatedHighlights)
        val updated = updatedHighlights.filter { it.isForBook(book) }.associateBy { it.time }
        if (updated.isEmpty()) return
        highlights = highlights.map { updated[it.time] ?: it }
        highlightsVersion++
        invalidateHighlightSpacing()
        callBack?.upContent(resetPageOffset = false)
    }

    fun removeHighlight(highlight: BookHighlight) {
        appDb.bookHighlightDao.delete(highlight)
        if (!highlight.isForBook(book)) return
        highlights = highlights.filter { it.time != highlight.time }
        highlightsVersion++
        invalidateHighlightSpacing()
        callBack?.upContent(resetPageOffset = false)
    }

    fun saveLastHighlightStyle(style: HighlightStyle) {
        appCtx.putPrefString(PreferKey.highlightLastStyle, GSON.toJson(style.normalized()))
    }

    fun upData(book: Book, startup: Job? = null) {
        if (activeBook?.bookUrl != book.bookUrl) return resetData(book, startup)
        openSession(book, update = true, startup = startup) {
            if (durChapterIndex != book.durChapterIndex) {
                durChapterIndex = book.durChapterIndex
                durChapterPos = book.durChapterPos
                clearTextChapter()
            }
            if (curTextChapter?.isCompleted == false) {
                curTextChapter = null
            }
            if (nextTextChapter?.isCompleted == false) {
                nextTextChapter = null
            }
            if (prevTextChapter?.isCompleted == false) {
                prevTextChapter = null
            }
            callBack?.upMenuView()
        }
    }

    private fun applyBookSource(book: Book, source: BookSource?) {
        if (book.isLocal) {
            bookSource = null
            if (book.getImageStyle().isNullOrBlank() && (book.isImage || book.isPdf)) {
                book.setImageStyle(Book.imgStyleFull)
            }
        } else {
            source?.let {
                bookSource = it
                if (book.getImageStyle().isNullOrBlank()) {
                    var imageStyle = it.getContentRule().imageStyle
                    if (imageStyle.isNullOrBlank() && (book.isImage || book.isPdf)) {
                        imageStyle = Book.imgStyleFull
                    }
                    book.setImageStyle(imageStyle)
                    if (imageStyle.equals(Book.imgStyleSingle, true)) {
                        book.setPageAnim(0)
                    }
                }
            } ?: let {
                bookSource = null
            }
        }
    }

    fun upReadBookConfig(book: Book) {
        // The startup job applies the style synchronously on Main before opening the book.
        // Posting UP_CONFIG here could reload the previous book or race the first layout.
        ReadBookConfig.isComic = book.isImage
    }

    fun setProgress(progress: BookProgress) {
        if (BaseReadAloudService.isRun) {
            ReadAloud.detachReadAloudFollow()
        }
        if (progress.durChapterIndex < chapterSize &&
            (durChapterIndex != progress.durChapterIndex
                    || durChapterPos != progress.durChapterPos)
        ) {
            durChapterIndex = progress.durChapterIndex
            durChapterPos = progress.durChapterPos
            saveRead()
            clearTextChapter()
            callBack?.upContent()
            loadContent(resetPageOffset = true)
        }
    }

    //暂时保存跳转前进度
    fun saveCurrentBookProgress() {
        if (lastBookProgress != null) return //避免进度条连续跳转不能覆盖最初的进度记录
        lastBookProgress = book?.let { BookProgress(it) }
    }

    //恢复跳转前进度
    fun restoreLastBookProgress() {
        lastBookProgress?.let {
            setProgress(it)
            lastBookProgress = null
        }
    }

    fun clearTextChapter() {
        clearExpiredChapterLoadingJob(true)
        pendingHighlightJump = null
        pendingHighlightAnchor = null
        pendingPdfJump = null
        invalidateHighlightRuleMatches()
        prevTextChapter = null
        curTextChapter = null
        nextTextChapter = null
    }

    fun preserveCurrentPositionForRefresh() {
        pendingHighlightAnchor = currentPositionAnchor()
        if (BuildConfig.DEBUG) Log.d("ReadPosition",
            "anchor position=$durChapterPos pending=${pendingHighlightAnchor?.rawPosition} " +
                "chapter=${System.identityHashCode(curTextChapter)}")
    }

    fun resourceImageSources(indexes: IntRange): Set<String> =
        listOfNotNull(prevTextChapter, curTextChapter, nextTextChapter)
            .filter { it.chapter.index in indexes }
            .flatMap { chapter -> chapter.pages.flatMap { it.lines }.flatMap { it.columns } }
            .filterIsInstance<ImageColumn>().map { it.src }.toSet()

    @Synchronized
    fun clearResourceChapters(indexes: IntRange) {
        val session = readerRequest()?.session ?: return
        if (durChapterIndex in indexes && curTextChapter != null) preserveCurrentPositionForRefresh()
        preDownloadTask?.cancel()
        listOfNotNull(prevTextChapter, curTextChapter, nextTextChapter)
            .filter { it.chapter.index in indexes }.forEach {
                it.cancelLayout()
                it.invalidateHighlightRuleMatches()
            }
        indexes.forEach { index ->
            chapterLoadingJobs.remove(index)?.cancel()
            prefetchState.invalidate(session, index)
        }
        if (prevTextChapter?.chapter?.index?.let { it in indexes } == true) prevTextChapter = null
        if (curTextChapter?.chapter?.index?.let { it in indexes } == true) curTextChapter = null
        if (nextTextChapter?.chapter?.index?.let { it in indexes } == true) nextTextChapter = null
    }

    fun clearSearchResult() {
        curTextChapter?.clearSearchResult()
        prevTextChapter?.clearSearchResult()
        nextTextChapter?.clearSearchResult()
    }

    fun uploadProgress(toast: Boolean = false, successAction: (() -> Unit)? = null) {
        val request = readerRequest() ?: return
        launch(IO) {
            AppWebDav.uploadBookProgress(request.book, toast) {
                withSession(request.session) { successAction?.invoke() }
            }
            ensureActive()
            if (isCurrent(request.session) && activeBook === request.book) request.book.update()
        }
    }

    /**
     * 同步阅读进度
     * 如果当前进度快于服务器进度或者没有进度进行上传，如果慢与服务器进度则执行传入动作
     */
    fun syncProgress(
        newProgressAction: ((progress: BookProgress) -> Unit)? = null,
        uploadSuccessAction: (() -> Unit)? = null,
        syncSuccessAction: (() -> Unit)? = null
    ) {
        if (!AppConfig.syncBookProgress) return
        val request = readerRequest() ?: return
        val book = request.book
        val session = request.session
        Coroutine.async(this) {
            AppWebDav.getBookProgress(book)
        }.onError {
            AppLog.put("拉取阅读进度失败", it)
        }.onSuccess { progress ->
            if (!isCurrent(session)) return@onSuccess
            if (progress == null || progress.durChapterIndex < book.durChapterIndex ||
                (progress.durChapterIndex == book.durChapterIndex
                        && progress.durChapterPos < book.durChapterPos)
            ) {
                // 服务器没有进度或者进度比服务器快，上传现有进度
                Coroutine.async(this@ReadBook) {
                    AppWebDav.uploadBookProgress(BookProgress(book)) {
                        withSession(session) { uploadSuccessAction?.invoke() }
                    }
                    if (isCurrent(session) && activeBook === book) book.update()
                }
            } else if (progress.durChapterIndex > book.durChapterIndex ||
                progress.durChapterPos > book.durChapterPos
            ) {
                // 进度比服务器慢，执行传入动作
                withSession(session) { newProgressAction?.invoke(progress) }
            } else {
                withSession(session) { syncSuccessAction?.invoke() }
            }
        }
    }

    private fun resetReadRecord(book: Book) {
        readRecord = appDb.readRecordDao.getRecord(AppConst.androidId, book.name, book.author)
            ?: ReadRecord(deviceId = AppConst.androidId, bookName = book.name, author = book.author)
    }

    fun upReadTime() {
        if (!AppConfig.enableReadRecord) {
            return
        }
        val (record, currentBook, elapsed) = synchronized(readRecordLock) {
            val currentBook = book?.copy() ?: return
            // Book details may fill in an author on the existing Book instance.
            if (readRecord.bookName != currentBook.name || readRecord.author != currentBook.author) {
                resetReadRecord(currentBook)
            }
            val now = System.currentTimeMillis()
            val elapsed = (now - readStartTime).coerceAtLeast(0)
            readRecord.readTime += elapsed
            readStartTime = now
            readRecord.lastRead = now
            readRecord.updateSnapshot(currentBook, durChapterIndex, durChapterPos)
            Triple(readRecord.copy(), currentBook, elapsed)
        }
        executor.execute {
            record.saveWithCover(currentBook, elapsed)
        }
    }

    fun upMsg(msg: String?) {
        if (ReadBook.msg != msg) {
            ReadBook.msg = msg
            callBack?.upContent()
        }
    }

    private fun prepareReadAloudPageNavigation(syncReadAloudFollow: Boolean): Boolean {
        val restartReadAloud = ReadAloudManualPagePolicy.shouldRestartFromVisiblePage(
            isReadAloudRunning = BaseReadAloudService.isRun,
            speechDrivenNavigation = syncReadAloudFollow,
            followManualPageTurns = AppConfig.readAloudFollowManualPage,
            followingReadAloudPosition = ReadAloud.followReadAloudPosition
        )
        if (BaseReadAloudService.isRun && !syncReadAloudFollow && !restartReadAloud) {
            ReadAloud.detachReadAloudFollow()
        }
        return restartReadAloud
    }

    fun moveToNextPage(syncReadAloudFollow: Boolean = false): Boolean {
        if (BaseReadAloudService.isRun && !syncReadAloudFollow) {
            ReadAloud.detachReadAloudFollow()
        }
        if (syncReadAloudFollow && !BaseReadAloudService.shouldSyncSpeechNavigation()) {
            return false
        }
        var hasNextPage = false
        curTextChapter?.let {
            val nextPagePos = it.getNextPageLength(durChapterPos)
            if (nextPagePos >= 0) {
                hasNextPage = true
                it.getPage(durPageIndex)?.removePageAloudSpan()
                durChapterPos = nextPagePos
                callBack?.cancelSelect()
                callBack?.upContent()
                saveRead(true)
            }
        }
        return hasNextPage
    }

    fun moveToPrevPage(syncReadAloudFollow: Boolean = false): Boolean {
        if (BaseReadAloudService.isRun && !syncReadAloudFollow) {
            ReadAloud.detachReadAloudFollow()
        }
        if (syncReadAloudFollow && !BaseReadAloudService.shouldSyncSpeechNavigation()) {
            return false
        }
        var hasPrevPage = false
        curTextChapter?.let {
            val prevPagePos = it.getPrevPageLength(durChapterPos)
            if (prevPagePos >= 0) {
                hasPrevPage = true
                durChapterPos = prevPagePos
                callBack?.upContent()
                saveRead(true)
            }
        }
        return hasPrevPage
    }

    fun moveToNextChapter(
        upContent: Boolean,
        upContentInPlace: Boolean = true,
        syncReadAloudFollow: Boolean = false
    ): Boolean {
        if (syncReadAloudFollow && !BaseReadAloudService.shouldSyncSpeechNavigation()) {
            return false
        }
        if (durChapterIndex < simulatedChapterSize - 1) {
            val restartReadAloud = prepareReadAloudPageNavigation(syncReadAloudFollow)
            durChapterPos = 0
            durChapterIndex++
            clearExpiredChapterLoadingJob()
            prevTextChapter?.invalidateHighlightRuleMatches()
            prevTextChapter = curTextChapter
            curTextChapter = nextTextChapter
            nextTextChapter = null
            if (curTextChapter == null) {
                AppLog.putDebug("moveToNextChapter-章节未加载,开始加载")
                if (upContentInPlace) callBack?.upContent()
                loadContent(durChapterIndex, upContent, resetPageOffset = false)
            } else if (upContent && upContentInPlace) {
                AppLog.putDebug("moveToNextChapter-章节已加载,刷新视图")
                callBack?.upContent()
            }
            loadContent(durChapterIndex.plus(1), upContent, false)
            saveRead()
            callBack?.upMenuView()
            AppLog.putDebug("moveToNextChapter-curPageChanged()")
            curPageChanged(
                syncReadAloudFollow = syncReadAloudFollow,
                restartReadAloudFromVisiblePage = restartReadAloud
            )
            return true
        } else {
            AppLog.putDebug("跳转下一章失败,没有下一章")
            return false
        }
    }

    suspend fun moveToNextChapterAwait(
        upContent: Boolean,
        upContentInPlace: Boolean = true,
        syncReadAloudFollow: Boolean = false
    ): Boolean {
        val request = readerRequest() ?: return false
        if (BaseReadAloudService.isRun && !syncReadAloudFollow) {
            ReadAloud.detachReadAloudFollow()
        }
        if (syncReadAloudFollow && !BaseReadAloudService.shouldSyncSpeechNavigation()) {
            return false
        }
        if (durChapterIndex < simulatedChapterSize - 1) {
            durChapterPos = 0
            durChapterIndex++
            clearExpiredChapterLoadingJob()
            prevTextChapter?.invalidateHighlightRuleMatches()
            prevTextChapter = curTextChapter
            curTextChapter = nextTextChapter
            nextTextChapter = null
            if (curTextChapter == null) {
                AppLog.putDebug("moveToNextChapter-章节未加载,开始加载")
                val index = durChapterIndex
                if (upContentInPlace) callBack?.upContentAwait()
                if (!isCurrent(request.session)) return false
                loadContentAwait(request, index, upContent, resetPageOffset = false)
            } else if (upContent && upContentInPlace) {
                AppLog.putDebug("moveToNextChapter-章节已加载,刷新视图")
                callBack?.upContentAwait()
            }
            synchronized(this) {
                if (!isCurrent(request.session)) return false
                loadContent(durChapterIndex.plus(1), upContent, false)
                saveRead()
                callBack?.upMenuView()
                AppLog.putDebug("moveToNextChapter-curPageChanged()")
                curPageChanged(syncReadAloudFollow = syncReadAloudFollow)
            }
            return true
        } else {
            AppLog.putDebug("跳转下一章失败,没有下一章")
            return false
        }
    }

    fun moveToPrevChapter(
        upContent: Boolean,
        toLast: Boolean = true,
        upContentInPlace: Boolean = true,
        syncReadAloudFollow: Boolean = false
    ): Boolean {
        if (syncReadAloudFollow && !BaseReadAloudService.shouldSyncSpeechNavigation()) {
            return false
        }
        if (durChapterIndex > 0) {
            val restartReadAloud = prepareReadAloudPageNavigation(syncReadAloudFollow)
            durChapterPos = if (toLast) prevTextChapter?.lastReadLength ?: Int.MAX_VALUE else 0
            durChapterIndex--
            clearExpiredChapterLoadingJob()
            nextTextChapter?.invalidateHighlightRuleMatches()
            nextTextChapter = curTextChapter
            curTextChapter = prevTextChapter
            prevTextChapter = null
            if (curTextChapter == null) {
                if (upContentInPlace) callBack?.upContent()
                loadContent(durChapterIndex, upContent, resetPageOffset = false)
            } else if (upContent && upContentInPlace) {
                callBack?.upContent()
            }
            loadContent(durChapterIndex.minus(1), upContent, false)
            saveRead()
            callBack?.upMenuView()
            curPageChanged(
                syncReadAloudFollow = syncReadAloudFollow,
                restartReadAloudFromVisiblePage = restartReadAloud
            )
            return true
        } else {
            return false
        }
    }

    fun skipToPage(index: Int, success: (() -> Unit)? = null) {
        if (BaseReadAloudService.isRun) {
            ReadAloud.detachReadAloudFollow()
        }
        durChapterPos = curTextChapter?.getReadLength(index) ?: index
        callBack?.upContent {
            success?.invoke()
        }
        curPageChanged()
        saveRead(true)
    }

    fun setPageIndex(index: Int, syncReadAloudFollow: Boolean = false) {
        if (syncReadAloudFollow && !BaseReadAloudService.shouldSyncSpeechNavigation()) {
            return
        }
        val restartReadAloud = prepareReadAloudPageNavigation(syncReadAloudFollow)
        recycleRecorders(durPageIndex, index)
        durChapterPos = curTextChapter?.getReadLength(index) ?: index
        saveRead(true)
        curPageChanged(
            pageChanged = true,
            syncReadAloudFollow = syncReadAloudFollow,
            restartReadAloudFromVisiblePage = restartReadAloud
        )
    }

    fun recycleRecorders(beforeIndex: Int, afterIndex: Int) {
        if (!AppConfig.optimizeRender) {
            return
        }
        val textChapter = curTextChapter ?: return
        executor.execute {
            if (afterIndex > beforeIndex) {
                textChapter.getPage(afterIndex - 2)?.recycleRecorders()
            }
            if (afterIndex < beforeIndex) {
                textChapter.getPage(afterIndex + 3)?.recycleRecorders()
            }
        }
    }

    fun openChapter(
        index: Int,
        durChapterPos: Int = 0,
        upContent: Boolean = true,
        highlightLayoutTitleLength: Int? = null,
        highlightAnchorText: String? = null,
        pdfPageIndex: Int? = null,
        success: (() -> Unit)? = null
    ) {
        if (BaseReadAloudService.isRun) {
            ReadAloud.detachReadAloudFollow()
        }
        if (index < chapterSize) {
            clearTextChapter()
            if (upContent) callBack?.upContent()
            durChapterIndex = index
            ReadBook.durChapterPos = durChapterPos
            pendingHighlightJump = highlightLayoutTitleLength?.let { sourceTitleLength ->
                book?.let {
                    PendingHighlightJump(
                        it.bookUrl,
                        index,
                        durChapterPos,
                        sourceTitleLength
                    )
                }
            }
            pendingHighlightAnchor = highlightAnchorText?.takeIf(String::isNotEmpty)?.let {
                book?.let { currentBook ->
                    PendingHighlightAnchor(
                        currentBook.bookUrl,
                        index,
                        durChapterPos,
                        highlightLayoutTitleLength ?: -1,
                        it
                    )
                }
            }
            pendingPdfJump = pdfPageIndex?.takeIf { it >= 0 && it / PdfFile.PAGE_SIZE == index }?.let { page ->
                book?.takeIf { it.isPdf }?.let { PendingPdfJump(it.bookUrl, index, page) }
            }
            if (pendingHighlightJump == null) {
                saveRead()
            }
            loadContent(resetPageOffset = true) {
                success?.invoke()
            }
        }
    }

    /**
     * 当前页面变化
     */
    private fun curPageChanged(
        pageChanged: Boolean = false,
        syncReadAloudFollow: Boolean = false,
        restartReadAloudFromVisiblePage: Boolean = false,
        updateReadAloud: Boolean = true
    ) {
        callBack?.pageChanged()
        curTextChapter?.let {
            if (updateReadAloud && BaseReadAloudService.isRun && it.isCompleted) {
                if (!syncReadAloudFollow) {
                    if (!restartReadAloudFromVisiblePage) {
                        ReadAloud.detachReadAloudFollow()
                        return@let
                    }
                }
                if (restartReadAloudFromVisiblePage) {
                    readAloud(!BaseReadAloudService.pause)
                } else {
                    val scrollPageAnim = !(AppConfig.paragraphReadMode && !ReadBookConfig.verticalLayout) && pageAnim() == 3
                    if (scrollPageAnim && pageChanged) {
                        ReadAloud.pause(appCtx)
                    } else {
                        readAloud(!BaseReadAloudService.pause)
                    }
                }
            }
        }
        upReadTime()
        preDownload()
    }

    /**
     * 朗读
     */
    fun readAloud(
        play: Boolean = true,
        startPos: Int = 0,
        rewindToSentenceStart: Boolean = false
    ) {
        book ?: return
        val textChapter = curTextChapter ?: return
        if (textChapter.isCompleted) {
            if (AppConfig.paragraphReadMode && !ReadBookConfig.verticalLayout) {
                if (BaseReadAloudService.isRun && !ReadAloud.followReadAloudPosition) return
                ReadAloud.playParagraph(
                    appCtx, durChapterPos, play = play,
                    preservePlaybackState = BaseReadAloudService.isRun,
                )
            } else {
                ReadAloud.play(
                    appCtx,
                    play,
                    startPos = startPos,
                    rewindToSentenceStart = rewindToSentenceStart
                )
            }
        }
    }

    /**
     * 当前页数
     */
    val durPageIndex: Int
        get() {
            return curTextChapter?.getPageIndexByCharIndex(durChapterPos) ?: durChapterPos
        }

    /**
     * 是否排版到了当前阅读位置
     */
    val isLayoutAvailable inline get() = durPageIndex >= 0

    val isScroll inline get() = pageAnim() == scrollPageAnim

    val contentLoadFinish get() = curTextChapter != null || msg != null

    /**
     * chapterOnDur: 0为当前页,1为下一页,-1为上一页
     */
    fun textChapter(chapterOnDur: Int = 0): TextChapter? {
        return when (chapterOnDur) {
            0 -> curTextChapter
            1 -> nextTextChapter
            -1 -> prevTextChapter
            else -> null
        }
    }

    /**
     * 加载当前章节和前后一章内容
     * @param resetPageOffset 滚动阅读是否重置滚动位置
     * @param success 当前章节加载完成回调
     */
    @Synchronized
    fun loadContent(
        resetPageOffset: Boolean,
        readPositionVersion: Long? = null,
        success: (() -> Unit)? = null,
    ) {
        loadContent(
            durChapterIndex,
            resetPageOffset = resetPageOffset,
            readPositionVersion = readPositionVersion,
            success = { success?.invoke() },
        )
        loadContent(
            durChapterIndex + 1,
            resetPageOffset = resetPageOffset,
            readPositionVersion = readPositionVersion,
        )
        loadContent(
            durChapterIndex - 1,
            resetPageOffset = resetPageOffset,
            readPositionVersion = readPositionVersion,
        )
    }

    @Synchronized
    fun loadOrUpContent(success: (() -> Unit)? = null) {
        if (curTextChapter == null) {
            loadContent(durChapterIndex) {
                success?.invoke()
            }
        } else {
            callBack?.upContent()
        }
        if (nextTextChapter == null) {
            loadContent(durChapterIndex + 1)
        }
        if (prevTextChapter == null) {
            loadContent(durChapterIndex - 1)
        }
    }

    suspend fun buildReplacePreview(sourcePosition: Int): ReplacePreview? {
        val currentBook = book ?: return null
        val sourceChapter = curTextChapter?.takeIf {
            it.isCompleted &&
                it.chapter.index == durChapterIndex &&
                it.chapter.bookUrl == currentBook.bookUrl
        } ?: return null
        val sourceProgressPosition = durChapterPos
        val chapterIndex = durChapterIndex
        return withContext(IO) {
            val chapter = sourceChapter.chapter
            val rawContent = BookHelp.getContent(currentBook, chapter)
                ?: return@withContext null
            val processor = ContentProcessor.get(currentBook)
            val manualRules = manualReplaceRules(currentBook)
            val replaceEnabled = if (manualRules != null) {
                false
            } else {
                !currentBook.getUseReplaceRule()
            }
            val titleRules = manualRules?.let { emptyList<ReplaceRule>() }
                ?: processor.getTitleReplaceRules()
            val displayTitle = chapter.getDisplayTitle(
                titleRules,
                useReplace = replaceEnabled,
                replaceBook = currentBook.toReplaceBook(),
            )
            val contents = processor.getContent(
                currentBook,
                chapter,
                rawContent,
                includeTitle = false,
                replaceEnabledOverride = replaceEnabled,
                titleReplaceRulesOverride = manualRules?.let { emptyList<ReplaceRule>() },
                contentReplaceRulesOverride = manualRules?.let { emptyList<ReplaceRule>() },
            )
            val previewChapter = ChapterProvider.getTextChapterAsync(
                this,
                currentBook,
                chapter,
                displayTitle,
                contents,
                simulatedChapterSize,
                saveChapterData = false,
            )
            try {
                previewChapter.layoutChannel.receiveAsFlow().collect()
                ensureActive()
                val sourceText = chapterText(sourceChapter)
                val previewText = chapterText(previewChapter)
                ReplacePreview(
                    sourceChapter = sourceChapter,
                    previewChapter = previewChapter,
                    sourcePosition = sourcePosition,
                    sourceProgressPosition = sourceProgressPosition,
                    chapterPosition = resolveReplacePreviewPosition(
                        sourceText = sourceText,
                        sourceTitleLength = sourceChapter.layoutTitleLength,
                        sourcePosition = sourcePosition,
                        previewText = previewText,
                        previewTitleLength = previewChapter.layoutTitleLength,
                    ),
                    bookUrl = currentBook.bookUrl,
                    chapterIndex = chapterIndex,
                )
            } catch (e: CancellationException) {
                previewChapter.cancelLayout()
                throw e
            }
        }
    }

    fun isCurrentReplacePreview(preview: ReplacePreview): Boolean {
        return book?.bookUrl == preview.bookUrl &&
            durChapterIndex == preview.chapterIndex &&
            durChapterPos == preview.sourceProgressPosition &&
            curTextChapter === preview.sourceChapter
    }

    /**
     * 加载章节内容
     * @param index 章节序号
     * @param upContent 是否更新视图
     * @param resetPageOffset 滚动阅读是否重置滚动位置
     * @param success 加载完成回调
     */
    fun loadContent(
        index: Int,
        upContent: Boolean = true,
        resetPageOffset: Boolean = false,
        readPositionVersion: Long? = null,
        success: (() -> Unit)? = null,
    ) {
        val request = readerRequest() ?: return
        val book = request.book
        val session = request.session
        Coroutine.async(this) {
            if (!isCurrent(session)) return@async
            val chapter = appDb.bookChapterDao.getChapter(session.bookUrl, index) ?: return@async
            val contentToken = BookHelp.contentSaveToken(book, chapter)
            if (!startLoading(request, chapter, contentToken)) return@async
            try {
                val cached = BookHelp.getContent(book, chapter)
                if (cached != null) {
                    contentLoadFinish(
                        session, book, chapter, cached, upContent, resetPageOffset,
                        readPositionVersion = readPositionVersion,
                        contentToken = contentToken,
                        success = success,
                    )
                } else {
                    download(request, chapter, contentToken, resetPageOffset,
                        readPositionVersion = readPositionVersion, success = success)
                }
            } catch (e: Exception) {
                finishLoading(request, chapter, contentToken)
                throw e
            }
        }.onError {
            AppLog.put("加载正文出错\n${it.localizedMessage}", it)
        }
    }

    suspend fun loadContentAwait(
        index: Int,
        upContent: Boolean = true,
        resetPageOffset: Boolean = false,
        readPositionVersion: Long? = null,
        success: (() -> Unit)? = null,
    ) {
        val request = readerRequest() ?: return
        loadContentAwait(request, index, upContent, resetPageOffset, readPositionVersion, success)
    }

    private suspend fun loadContentAwait(
        request: ReaderRequest,
        index: Int,
        upContent: Boolean,
        resetPageOffset: Boolean,
        readPositionVersion: Long? = null,
        success: (() -> Unit)? = null,
    ) = withContext(IO) {
        val book = request.book
        val session = request.session
        val chapter = appDb.bookChapterDao.getChapter(session.bookUrl, index) ?: return@withContext
        val contentToken = BookHelp.contentSaveToken(book, chapter)
        if (!startLoading(request, chapter, contentToken)) return@withContext
        try {
            val content = BookHelp.getContent(book, chapter) ?: downloadAwait(request, chapter)
            contentLoadFinishAwait(
                session, book, chapter, content, upContent, resetPageOffset,
                readPositionVersion, contentToken,
            )
            withCurrentContent(session, book, contentToken) { success?.invoke() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.put("加载正文出错\n${e.localizedMessage}", e)
        } finally {
            finishLoading(request, chapter, contentToken)
        }
    }

    private suspend fun downloadIndex(request: ReaderRequest, index: Int, chapterCount: Int) {
        val session = request.session
        if (index < 0 || !prefetchState.shouldPrefetch(session, index)) return
        if (index >= chapterCount) {
            upToc(request)
            return
        }
        val book = request.book
        val chapter = appDb.bookChapterDao.getChapter(session.bookUrl, index) ?: return
        val contentToken = BookHelp.contentSaveToken(book, chapter)
        if (BookHelp.hasContent(book, chapter)) {
            markDownloaded(session, book, chapter, contentToken)
        } else {
            delay(1000)
            if (prefetchState.shouldPrefetch(session, index) && startLoading(request, chapter, contentToken)) {
                download(request, chapter, contentToken, false, preDownloadSemaphore)
            }
        }
    }

    private fun download(
        request: ReaderRequest,
        chapter: BookChapter,
        contentToken: ContentSaveToken,
        resetPageOffset: Boolean,
        semaphore: Semaphore? = null,
        readPositionVersion: Long? = null,
        success: (() -> Unit)? = null,
    ) {
        val book = request.book
        val source = request.source
        val session = request.session
        if (!isCurrent(session) || !BookHelp.isContentSaveCurrent(contentToken)) return
        if (source != null) {
            CacheBook.getOrCreate(source, book).download(
                downloadScope, CacheBook.DownloadRequest(book, source, session),
                chapter, contentToken, semaphore,
                resetPageOffset = resetPageOffset,
                readPositionVersion = readPositionVersion,
                success = success,
            )
        } else {
            val msg = if (book.isLocal) "无内容" else "没有书源"
            contentLoadFinish(
                session, book, chapter, "加载正文失败\n$msg",
                resetPageOffset = resetPageOffset,
                readPositionVersion = readPositionVersion,
                contentToken = contentToken,
                success = success,
            )
        }
    }

    private suspend fun downloadAwait(request: ReaderRequest, chapter: BookChapter): String {
        val book = request.book
        val source = request.source
        if (!isCurrent(request.session)) throw CancellationException("Reader session changed")
        if (source != null) {
            return CacheBook.getOrCreate(source, book).downloadAwait(
                chapter, CacheBook.DownloadRequest(book, source, request.session)
            )
        }
        val msg = if (book.isLocal) "无内容" else "没有书源"
        return "加载正文失败\n$msg"
    }

    @Synchronized
    private fun startLoading(request: ReaderRequest, chapter: BookChapter, token: ContentSaveToken): Boolean =
        ownsChapter(request.session, request.book, chapter, token) &&
            prefetchState.startLoading(request.session, chapter.index)

    @Synchronized
    private fun finishLoading(request: ReaderRequest, chapter: BookChapter, token: ContentSaveToken) {
        if (ownsChapter(request.session, request.book, chapter, token)) {
            prefetchState.finishLoading(request.session, chapter.index)
        }
    }

    @Synchronized
    internal fun markDownloaded(session: ReaderSession, book: Book, chapter: BookChapter, token: ContentSaveToken) {
        if (ownsChapter(session, book, chapter, token)) prefetchState.markDownloaded(session, chapter.index)
    }

    @Synchronized
    internal fun recordDownloadFailure(session: ReaderSession, book: Book, chapter: BookChapter, token: ContentSaveToken) {
        if (ownsChapter(session, book, chapter, token)) prefetchState.recordFailure(session, chapter.index)
    }

    private fun ownsChapter(session: ReaderSession, book: Book, chapter: BookChapter, token: ContentSaveToken) =
        chapter.bookUrl == session.bookUrl && isContentCurrent(session, book, token)

    /**
     * 内容加载完成
     */
    @Synchronized
    internal fun contentLoadFinish(
        session: ReaderSession,
        book: Book,
        chapter: BookChapter,
        content: String,
        upContent: Boolean = true,
        resetPageOffset: Boolean,
        canceled: Boolean = false,
        readPositionVersion: Long? = null,
        contentToken: ContentSaveToken,
        success: (() -> Unit)? = null,
    ) {
        if (!ownsChapter(session, book, chapter, contentToken)) return
        prefetchState.finishLoading(session, chapter.index)
        if (canceled || chapter.index !in durChapterIndex - 1..durChapterIndex + 1) {
            return
        }
        // Restoring visual follow during layout must not create a new speech session.
        val updateReadAloud = BaseReadAloudService.shouldSyncSpeechNavigation()
        val shouldResetPageOffset = resetPageOffset &&
            shouldApplyReadPositionReset(readPositionVersion)
        chapterLoadingJobs[chapter.index]?.cancel()
        val job = Coroutine.async(this, start = CoroutineStart.LAZY) {
            ensureContentCurrent(session, book, contentToken)
            val (displayTitle, contents) = processChapterContent(book, chapter, content)
            ensureActive()
            ensureContentCurrent(session, book, contentToken)
            val textChapter = ChapterProvider.getTextChapterAsync(
                this, book, chapter, displayTitle, contents, simulatedChapterSize,
                hasBodyContent = contents.textList.isNotEmpty() &&
                        !content.isContentLoadFailurePlaceholder(),
            )
            when (val offset = chapter.index - durChapterIndex) {
                0 -> curChapterLoadingLock.withLock {
                    withContext(Main) {
                        withCurrentContent(session, book, contentToken) {
                            ensureActive()
                            curTextChapter?.invalidateHighlightRuleMatches()
                            curTextChapter = textChapter
                            observeHighlightRuleLayout(textChapter)
                            callBack?.upMenuView()
                        }
                    }
                    var available = false
                    for (page in textChapter.layoutChannel) {
                        withCurrentContent(session, book, contentToken) {
                            val index = page.index
                            val positionReady = resolvePendingPdfJump(book, textChapter, page) &&
                                resolvePendingHighlightJump(book, textChapter)
                            if (positionReady && !available && page.containPos(durChapterPos)) {
                                if (upContent) {
                                    callBack?.upContent(
                                        offset,
                                        shouldResetPageOffset,
                                        readPositionVersion = readPositionVersion,
                                    )
                                }
                                available = true
                            }
                            if (positionReady && upContent && isScroll) {
                                if (max(index - 3, 0) < durPageIndex) {
                                    callBack?.upContent(offset, false)
                                }
                            }
                            callBack?.onLayoutPageCompleted(index, page)
                        }
                    }
                    withCurrentContent(session, book, contentToken) {
                        finishPendingPdfJump(book, textChapter)
                        val restoredAnchor = resolvePendingHighlightAnchor(book, textChapter)
                        if (upContent) {
                            callBack?.upContent(
                                offset,
                                restoredAnchor || (!available && shouldResetPageOffset),
                                readPositionVersion = readPositionVersion,
                            )
                        }
                        curPageChanged(
                            syncReadAloudFollow = BaseReadAloudService.shouldSyncSpeechNavigation(),
                            updateReadAloud = updateReadAloud
                        )
                        callBack?.contentLoadFinish()
                    }
                }

                -1 -> prevChapterLoadingLock.withLock {
                    withContext(Main) {
                        withCurrentContent(session, book, contentToken) {
                            ensureActive()
                            prevTextChapter?.invalidateHighlightRuleMatches()
                            prevTextChapter = textChapter
                            observeHighlightRuleLayout(textChapter)
                        }
                    }
                    textChapter.layoutChannel.receiveAsFlow().collect {
                        ensureContentCurrent(session, book, contentToken)
                    }
                    withCurrentContent(session, book, contentToken) {
                        if (upContent) {
                            callBack?.upContent(
                                offset,
                                shouldResetPageOffset,
                                readPositionVersion = readPositionVersion,
                            )
                        }
                    }
                }

                1 -> nextChapterLoadingLock.withLock {
                    withContext(Main) {
                        withCurrentContent(session, book, contentToken) {
                            ensureActive()
                            nextTextChapter?.invalidateHighlightRuleMatches()
                            nextTextChapter = textChapter
                            observeHighlightRuleLayout(textChapter)
                        }
                    }
                    for (page in textChapter.layoutChannel) {
                        withCurrentContent(session, book, contentToken) {
                            if (page.index <= 1 && upContent) {
                                callBack?.upContent(
                                    offset,
                                    shouldResetPageOffset,
                                    readPositionVersion = readPositionVersion,
                                )
                            }
                        }
                    }
                }
            }

            publishTextChapterReady(session, book, textChapter, contentToken)
            return@async
        }.onError {
            if (it is CancellationException || !isCurrent(session)) {
                return@onError
            }
            AppLog.put("ChapterProvider ERROR", it)
            appCtx.toastOnUi("ChapterProvider ERROR:\n${it.stackTraceStr}")
        }.onSuccess {
            withCurrentContent(session, book, contentToken) { success?.invoke() }
        }
        chapterLoadingJobs[chapter.index] = job
        job.start()
    }

    private suspend fun contentLoadFinishAwait(
        session: ReaderSession,
        book: Book,
        chapter: BookChapter,
        content: String,
        upContent: Boolean = true,
        resetPageOffset: Boolean,
        readPositionVersion: Long? = null,
        contentToken: ContentSaveToken,
    ) {
        synchronized(this) {
            if (!ownsChapter(session, book, chapter, contentToken)) return
            prefetchState.finishLoading(session, chapter.index)
            if (chapter.index !in durChapterIndex - 1..durChapterIndex + 1) return
        }
        // Restoring visual follow during layout must not create a new speech session.
        val updateReadAloud = BaseReadAloudService.shouldSyncSpeechNavigation()
        val shouldResetPageOffset = resetPageOffset &&
            shouldApplyReadPositionReset(readPositionVersion)
        kotlin.runCatching {
            val (displayTitle, contents) = processChapterContent(book, chapter, content)
            ensureContentCurrent(session, book, contentToken)
            val textChapter = ChapterProvider.getTextChapterAsync(
                this@ReadBook, book, chapter, displayTitle, contents, simulatedChapterSize,
                hasBodyContent = contents.textList.isNotEmpty() &&
                        !content.isContentLoadFailurePlaceholder(),
            )
            when (val offset = chapter.index - durChapterIndex) {
                0 -> {
                    withContext(Main) {
                        withCurrentContent(session, book, contentToken) {
                            curTextChapter?.cancelLayout()
                            curTextChapter = textChapter
                            observeHighlightRuleLayout(textChapter)
                            callBack?.upMenuView()
                        }
                    }
                    var available = false
                    for (page in textChapter.layoutChannel) {
                        withCurrentContent(session, book, contentToken) {
                            val index = page.index
                            val positionReady = resolvePendingPdfJump(book, textChapter, page) &&
                                resolvePendingHighlightJump(book, textChapter)
                            if (positionReady && !available && page.containPos(durChapterPos)) {
                                if (upContent) {
                                    callBack?.upContent(
                                        offset,
                                        shouldResetPageOffset,
                                        readPositionVersion = readPositionVersion,
                                    )
                                }
                                available = true
                            }
                            if (positionReady && upContent && isScroll) {
                                if (max(index - 3, 0) < durPageIndex) {
                                    callBack?.upContent(offset, false)
                                }
                            }
                            callBack?.onLayoutPageCompleted(index, page)
                        }
                    }
                    withCurrentContent(session, book, contentToken) {
                        finishPendingPdfJump(book, textChapter)
                        val restoredAnchor = resolvePendingHighlightAnchor(book, textChapter)
                        if (upContent) {
                            callBack?.upContent(
                                offset,
                                restoredAnchor || (!available && shouldResetPageOffset),
                                readPositionVersion = readPositionVersion,
                            )
                        }
                        curPageChanged(
                            syncReadAloudFollow = BaseReadAloudService.shouldSyncSpeechNavigation(),
                            updateReadAloud = updateReadAloud
                        )
                        callBack?.contentLoadFinish()
                    }
                }

                -1 -> {
                    withContext(Main) {
                        withCurrentContent(session, book, contentToken) {
                            prevTextChapter?.cancelLayout()
                            prevTextChapter = textChapter
                            observeHighlightRuleLayout(textChapter)
                        }
                    }
                    textChapter.layoutChannel.receiveAsFlow().collect {
                        ensureContentCurrent(session, book, contentToken)
                    }
                    withCurrentContent(session, book, contentToken) {
                        if (upContent) {
                            callBack?.upContent(
                                offset,
                                shouldResetPageOffset,
                                readPositionVersion = readPositionVersion,
                            )
                        }
                    }
                }

                1 -> {
                    withContext(Main) {
                        withCurrentContent(session, book, contentToken) {
                            nextTextChapter?.cancelLayout()
                            nextTextChapter = textChapter
                            observeHighlightRuleLayout(textChapter)
                        }
                    }
                    for (page in textChapter.layoutChannel) {
                        withCurrentContent(session, book, contentToken) {
                            if (page.index <= 1 && upContent) {
                                callBack?.upContent(
                                    offset,
                                    shouldResetPageOffset,
                                    readPositionVersion = readPositionVersion,
                                )
                            }
                        }
                    }
                }
            }
            publishTextChapterReady(session, book, textChapter, contentToken)
        }.onFailure {
            if (it !is CancellationException && isCurrent(session)) {
                appCtx.toastOnUi("ChapterProvider ERROR:\n${it.stackTraceStr}")
            }
        }.getOrThrow()
    }

    private suspend fun publishTextChapterReady(
        session: ReaderSession,
        book: Book,
        textChapter: TextChapter,
        token: ContentSaveToken
    ) = withContext(Main.immediate) {
        withCurrentContent(session, book, token) {
            ensureActive()
            if (textChapter.isCompleted && isActiveTextChapter(textChapter)) {
                postEvent(EventBus.TEXT_CHAPTER_READY, textChapter)
            }
        }
    }

    private fun isContentCurrent(session: ReaderSession, book: Book, token: ContentSaveToken) =
        isCurrent(session) && book.bookUrl == session.bookUrl && BookHelp.isContentSaveCurrent(token)

    private fun ensureContentCurrent(session: ReaderSession, book: Book, token: ContentSaveToken) {
        if (!isContentCurrent(session, book, token)) {
            throw CancellationException("Reader session or chapter resources changed")
        }
    }

    // No suspensions under the reader monitor. Revalidate at each layout publication, not
    // just before dispatching to Main: resetData may be running on an IO thread.
    @Synchronized
    private fun withCurrentContent(
        session: ReaderSession,
        book: Book,
        token: ContentSaveToken,
        publish: () -> Unit,
    ) {
        ensureContentCurrent(session, book, token)
        publish()
    }

    /**
     * 预下载时，章节已完，更新目录
     */
    fun upToc() {
        readerRequest()?.let { upToc(it) }
    }

    // Throttle attempts even when a fetch fails or has no new chapters, without changing the book.
    private var lastTocSession: ReaderSession? = null
    private var lastTocAttempt = 0L

    @Synchronized
    private fun upToc(request: ReaderRequest) {
        if (!isCurrent(request.session) || activeBook !== request.book) return
        val bookSource = request.source ?: return
        val book = request.book
        if (!book.canUpdate || chapterSize - durChapterIndex - 1 >= 3) return
        val now = System.currentTimeMillis()
        if (now - book.lastCheckTime < 600000 ||
            (lastTocSession === request.session && now - lastTocAttempt < 600000)
        ) return
        lastTocSession = request.session
        lastTocAttempt = now
        val updated = book.copyForChapterList()
        WebBook.getChapterList(this, bookSource, updated).onSuccess(IO) { chapters ->
            ensureActive()
            if (chapters.size > chapterSize) {
                commitChapterList(request, updated, chapters, loadContent = false)
            }
        }.onError {
            AppLog.put("预下载更新目录失败: ${it.localizedMessage}", it)
        }
    }

    fun rawPageAnim(): Int {
        return book?.getPageAnim() ?: ReadBookConfig.pageAnim
    }

    fun pageAnim(): Int {
        return VerticalPageTurnHelper.effectivePageAnim(
            configuredAnim = rawPageAnim(),
            isVertical = ReadBookConfig.verticalLayout,
            isEInkMode = AppConfig.isEInkMode,
        )
    }

    fun setCharset(charset: String) {
        book?.let { current ->
            callBack?.loadChapterList(current) { this.charset = charset }
        }
    }

    /** Persist background speech without moving the visible reader or replacing its layout. */
    fun saveParagraphSpeechProgress(
        bookUrl: String,
        chapterIndex: Int,
        chapterPosition: Int,
        anchor: Book.ParagraphAnchor
    ) {
        val request = readerRequest()?.takeIf { it.session.bookUrl == bookUrl } ?: return
        if (!AppConfig.paragraphReadMode || ReadBookConfig.verticalLayout || paragraphReaderVisibleSession != 0L) return
        val source = request.source
        val time = System.currentTimeMillis()
        executor.execute {
            if (!isCurrent(request.session) || paragraphReaderVisibleSession != 0L) return@execute
            val book = activeBook?.takeIf { it.bookUrl == bookUrl } ?: return@execute
            runCatching {
                val chapter = appDb.bookChapterDao.getChapter(bookUrl, chapterIndex)
                    ?.takeIf { it.url == anchor.chapterUrl } ?: return@runCatching
                book.lastCheckCount = 0
                book.durChapterTime = time
                book.durChapterIndex = chapterIndex
                book.durChapterPos = chapterPosition
                book.config.paragraphAnchor = anchor
                book.durChapterTitle = chapter.getDisplayTitle(
                    ContentProcessor.get(book).getTitleReplaceRules(),
                    book.getUseReplaceRule(),
                    replaceBook = book.toReplaceBook()
                )
                SourceCallBack.callBackBook(
                    SourceCallBack.SAVE_READ, source, book, chapter, time.toString()
                )
                book.update()
            }.onFailure {
                AppLog.put("保存段落朗读进度信息出错\n$it", it)
            }
        }
    }

    @Synchronized
    fun saveRead(pageChanged: Boolean = false) {
        if (pendingPdfJump?.let { it.bookUrl == book?.bookUrl && it.chapterIndex == durChapterIndex } == true) return
        if (hasPendingHighlightJump()) return
        val request = readerRequest() ?: return
        // The shared writer may still be queued when the reader switches books or pages.
        val durChapterIndex = durChapterIndex
        val durChapterPos = durChapterPos
        val bookSource = request.source
        val durTime = System.currentTimeMillis()
        executor.execute {
            // Preserve the last save of a book we left, but not over a reopened copy.
            val active = prefetchState.sessionFor(request.session.bookUrl)
            if (active != null && active !== request.session) return@execute
            // Same-URL TOC commits publish a new Book without changing the reader session.
            // Never write the pre-refresh chapter count back from a queued progress save.
            val book = if (active === request.session) activeBook ?: return@execute else request.book
            if (book.bookUrl != request.session.bookUrl) return@execute
            kotlin.runCatching {
                book.lastCheckCount = 0
                book.durChapterTime = durTime
                val chapterChanged = book.durChapterIndex != durChapterIndex
                book.durChapterIndex = durChapterIndex
                book.durChapterPos = durChapterPos
                if (!pageChanged || chapterChanged) {
                    appDb.bookChapterDao.getChapter(book.bookUrl, durChapterIndex)?.let {
                        book.durChapterTitle = it.getDisplayTitle(
                            ContentProcessor.get(book).getTitleReplaceRules(),
                            book.getUseReplaceRule(),
                            replaceBook = book.toReplaceBook()
                        )
                        SourceCallBack.callBackBook(SourceCallBack.SAVE_READ, bookSource, book, it, durTime.toString())
                    }
                }
                book.update()
            }.onFailure {
                AppLog.put("保存书籍阅读进度信息出错\n$it", it)
            }
        }
    }

    /**
     * 预下载
     */
    @Synchronized
    private fun preDownload() {
        val request = readerRequest() ?: return
        if (request.book.isLocal) return
        val count = chapterSize
        val index = durChapterIndex
        val limit = AppConfig.preDownloadNum
        preDownloadTask?.cancel()
        preDownloadTask = launch(IO) {
            if (!isCurrent(request.session)) return@launch
            if (limit < 2) {
                upToc(request)
                return@launch
            }
            // Include count as a sentinel for refreshing the TOC at the end of the book.
            val forward = (index + 2)..min(index + limit, count)
            val backward = (index - 2) downTo max(index - min(5, limit), 0)
            request.source?.takeIf { it.supportContentBatch() }?.let { source ->
                preDownloadBatch(request, source, forward + backward, count)
            }
            // A batch may have saved only some chapters; retry the rest individually.
            for (indexes in listOf(forward, backward)) {
                launch {
                    for (i in indexes) {
                        ensureActive()
                        if (!isCurrent(request.session)) break
                        downloadIndex(request, i, count)
                    }
                }
            }
        }
    }

    private suspend fun preDownloadBatch(
        request: ReaderRequest,
        source: BookSource,
        indexes: List<Int>,
        count: Int,
    ) {
        val book = request.book
        val session = request.session
        val batchSize = source.contentBatchSize()
        if (batchSize <= 1) return
        val pending = indexes.mapNotNull { index ->
            currentCoroutineContext().ensureActive()
            if (!isCurrent(session)) return
            if (index >= count || !prefetchState.shouldPrefetch(session, index)) return@mapNotNull null
            val chapter = appDb.bookChapterDao.getChapter(session.bookUrl, index) ?: return@mapNotNull null
            val contentToken = BookHelp.contentSaveToken(book, chapter)
            if (chapter.isVolume || BookHelp.hasContent(book, chapter)) {
                markDownloaded(session, book, chapter, contentToken)
                return@mapNotNull null
            }
            chapter
        }
        if (pending.size < 2 || !isCurrent(session)) return
        val cacheBook = CacheBook.getOrCreate(source, book)
        val download = CacheBook.DownloadRequest(book, source, session)
        pending.chunked(batchSize).forEach { batch ->
            if (batch.size < 2) return@forEach
            currentCoroutineContext().ensureActive()
            if (!isCurrent(session)) return
            cacheBook.downloadBatchAwait(batch, download)
        }
    }

    @Synchronized
    fun cancelPreDownloadTask() {
        if (contentLoadFinish) {
            preDownloadTask?.cancel()
            downloadScope.coroutineContext.cancelChildren()
        }
    }

    // Serialize the commit and its publication without holding the reader monitor during IO.
    private val chapterListLock = Mutex()

    internal suspend fun commitChapterList(
        request: ReaderRequest,
        updated: Book,
        chapters: List<BookChapter>,
        loadContent: Boolean = true,
    ): ReaderSession? = chapterListLock.withLock {
        val context = currentCoroutineContext()
        context.ensureActive()
        val current = request.book
        if (!isCurrent(request.session) || activeBook !== current) return@withLock null
        val redirected = request.session.bookUrl != updated.bookUrl
        replaceChapterList(updated, chapters, writeBook = {
            // The reader may have advanced while the parser was running or Room was busy.
            context.ensureActive()
            if (!isCurrent(request.session) || activeBook !== current) {
                throw CancellationException("Reader changed during TOC refresh")
            }
            check(appDb.bookDao.getBook(request.session.bookUrl)?.origin == current.origin) {
                "书籍已删除或已换源，无法更新目录"
            }
            val title = if (updated.durChapterIndex == current.durChapterIndex) {
                updated.durChapterTitle
            } else current.durChapterTitle
            current.updateTo(updated)
            updated.durChapterTitle = title
            if (redirected) appDb.bookDao.replace(current, updated) else updated.update()
        }) {
            if (redirected) {
                try {
                    BookHelp.updateCacheFolder(current, updated)
                } catch (e: Exception) {
                    // The new URL is already committed; a file move cannot undo it.
                    AppLog.put("目录已更新，迁移书籍缓存失败: ${e.localizedMessage}", e)
                }
            }
            publishChapterList(request, updated, loadContent)
        }
    }

    @Synchronized
    private fun publishChapterList(request: ReaderRequest, updated: Book, loadContent: Boolean): ReaderSession? {
        if (!isCurrent(request.session) || activeBook !== request.book) return null
        // The staged details may have filled in a missing author; identity is the request above.
        applyChapterList(updated, loadContent)
        if (!loadContent && nextTextChapter == null) ReadBook.loadContent(durChapterIndex + 1)
        return sessionFor(updated.bookUrl)
    }

    @Synchronized
    fun onChapterListUpdated(newBook: Book, loadContent: Boolean = true) {
        if (!opening && newBook.isSameNameAuthor(book)) applyChapterList(newBook, loadContent)
    }

    private fun applyChapterList(newBook: Book, loadContent: Boolean) {
        val positionAnchor = if (callBack == null) currentPositionAnchor() else null
        book = newBook
        chapterSize = newBook.totalChapterNum
        simulatedChapterSize = newBook.simulatedTotalChapterNum()
        if (simulatedChapterSize > 0 && durChapterIndex > simulatedChapterSize - 1) {
            durChapterIndex = simulatedChapterSize - 1
        }
        callBack?.upMenuView()
        if (callBack == null) {
            clearTextChapter()
            pendingHighlightAnchor = positionAnchor?.takeIf {
                it.bookUrl == newBook.bookUrl && it.chapterIndex == durChapterIndex
            }
        } else if (loadContent) {
            loadContent(
                resetPageOffset = true,
                readPositionVersion = callBack?.readPositionVersion(),
            )
        }
    }

    private fun shouldApplyReadPositionReset(readPositionVersion: Long?): Boolean {
        return readPositionVersion == null ||
            callBack?.isReadPositionVersionCurrent(readPositionVersion) != false
    }

    private fun clearExpiredChapterLoadingJob(clearAll: Boolean = false) {
        val iterator = chapterLoadingJobs.iterator()
        while (iterator.hasNext()) {
            val (index, job) = iterator.next()
            if (clearAll || index !in durChapterIndex - 1..durChapterIndex + 1) {
                job.cancel()
                iterator.remove()
            }
        }
    }

    private fun resolvePendingPdfJump(layoutBook: Book, textChapter: TextChapter, page: TextPage): Boolean {
        val pending = pendingPdfJump ?: return true
        if (curTextChapter !== textChapter) return false
        if (pending.bookUrl != layoutBook.bookUrl || pending.chapterIndex != textChapter.chapter.index ||
            pending.chapterIndex != durChapterIndex) {
            pendingPdfJump = null
            return true
        }
        val position = findPdfPagePosition(page, pending.pageIndex) ?: return false
        durChapterPos = position
        pendingPdfJump = null
        saveRead()
        return true
    }

    private fun finishPendingPdfJump(layoutBook: Book, textChapter: TextChapter) {
        val pending = pendingPdfJump ?: return
        if (curTextChapter === textChapter && pending.bookUrl == layoutBook.bookUrl &&
            pending.chapterIndex == textChapter.chapter.index) {
            pendingPdfJump = null
            AppLog.put("PDF 目录目标页未能完成排版：${pending.pageIndex + 1}")
        }
    }

    private fun resolvePendingHighlightJump(
        layoutBook: Book,
        textChapter: TextChapter
    ): Boolean {
        if (curTextChapter !== textChapter) return false
        val pending = pendingHighlightJump
            ?: return pendingHighlightAnchor?.waitForLayout != true
        if (pending.bookUrl != layoutBook.bookUrl ||
            pending.chapterIndex != durChapterIndex ||
            pending.chapterIndex != textChapter.chapter.index ||
            pending.rawPosition != durChapterPos
        ) {
            pendingHighlightJump = null
            return true
        }
        val currentTitleLength = textChapter.layoutTitleLength
        if (currentTitleLength < 0) return false
        durChapterPos = resolveHighlightChapterPosition(
            pending.rawPosition,
            pending.sourceTitleLength,
            currentTitleLength
        )
        pendingHighlightJump = null
        saveRead()
        return pendingHighlightAnchor?.waitForLayout != true
    }

    private fun hasPendingHighlightJump(): Boolean {
        val pending = pendingHighlightJump ?: return false
        if (pending.bookUrl == book?.bookUrl &&
            pending.chapterIndex == durChapterIndex &&
            pending.rawPosition == durChapterPos
        ) {
            return true
        }
        pendingHighlightJump = null
        return false
    }

    private fun resolvePendingHighlightAnchor(
        layoutBook: Book,
        textChapter: TextChapter
    ): Boolean {
        val pending = pendingHighlightAnchor ?: return false
        if (curTextChapter !== textChapter) return false
        if (pending.bookUrl != layoutBook.bookUrl ||
            pending.chapterIndex != durChapterIndex ||
            pending.chapterIndex != textChapter.chapter.index
        ) {
            pendingHighlightAnchor = null
            return false
        }
        val currentTitleLength = textChapter.layoutTitleLength.takeIf { it >= 0 } ?: return false
        val expectedPosition = resolveHighlightChapterPosition(
            pending.rawPosition,
            pending.sourceTitleLength,
            currentTitleLength
        )
        pendingHighlightAnchor = null
        val bodyText = chapterText(textChapter).drop(currentTitleLength)
        if (durChapterPos == pending.rawPosition) {
            val layoutPosition = pending.layoutBodyText?.let {
                resolveLayoutBodyPosition(
                    it, pending.rawPosition - pending.sourceTitleLength, bodyText
                )
            }
            if (layoutPosition != null) {
                durChapterPos = if (pending.rawPosition < pending.sourceTitleLength) {
                    pending.rawPosition.coerceIn(0, currentTitleLength)
                } else {
                    currentTitleLength + layoutPosition
                }
                if (BuildConfig.DEBUG) Log.d("ReadPosition",
                    "restore raw=${pending.rawPosition} position=$durChapterPos " +
                        "chapter=${System.identityHashCode(textChapter)}")
                saveRead()
                return true
            }
        }
        if (durChapterPos != expectedPosition) return false
        val bodyPosition = (expectedPosition - currentTitleLength).coerceAtLeast(0)
        durChapterPos = currentTitleLength +
            HighlightAnchor.jumpPos(bodyText, bodyPosition, pending.bookText)
        saveRead()
        return true
    }

    private fun currentPositionAnchor(): PendingHighlightAnchor? {
        val currentBook = book ?: return null
        val textChapter = curTextChapter?.takeIf {
            it.isCompleted &&
                it.chapter.index == durChapterIndex &&
                it.chapter.bookUrl == currentBook.bookUrl
        } ?: return null
        val titleLength = textChapter.layoutTitleLength.takeIf { it >= 0 } ?: return null
        val bodyText = chapterText(textChapter).drop(titleLength)
        val bodyPosition = (durChapterPos - titleLength).coerceAtLeast(0)
        val anchorText = bodyText.drop(bodyPosition).take(REFRESH_POSITION_ANCHOR_LENGTH)
        if (anchorText.isEmpty()) return null
        return PendingHighlightAnchor(
            currentBook.bookUrl,
            durChapterIndex,
            durChapterPos,
            titleLength,
            anchorText,
            waitForLayout = true,
            layoutBodyText = bodyText,
        )
    }

    private data class PendingHighlightJump(
        val bookUrl: String,
        val chapterIndex: Int,
        val rawPosition: Int,
        val sourceTitleLength: Int
    )

    private data class PendingHighlightAnchor(
        val bookUrl: String,
        val chapterIndex: Int,
        val rawPosition: Int,
        val sourceTitleLength: Int,
        val bookText: String,
        val waitForLayout: Boolean = false,
        val layoutBodyText: String? = null,
    )

    /**
     * 注册回调
     */
    fun register(cb: CallBack) {
        callBack?.notifyBookChanged()
        callBack = cb
    }

    /**
     * 取消注册回调
     */
    fun unregister(cb: CallBack): Boolean {
        if (callBack !== cb) return false
        callBack = null
        releaseAndCancel()
        return true
    }

    private fun releaseAndCancel() {
        msg = null
        preDownloadTask?.cancel()
        invalidateHighlightRuleMatches()
        downloadScope.coroutineContext.cancelChildren()
        coroutineContext.cancelChildren()
        ImageProvider.clear()
        clearExpiredChapterLoadingJob(true)
        if (!CacheBookService.isRun) {
            CacheBook.close()
        }
    }

    interface CallBack : LayoutProgressListener {
        fun upMenuView()

        fun loadChapterList(book: Book, configure: Book.() -> Unit = {})

        fun upContent(
            relativePosition: Int = 0,
            resetPageOffset: Boolean = true,
            readPositionVersion: Long? = null,
            success: (() -> Unit)? = null
        )

        fun readPositionVersion(): Long? = null

        fun isReadPositionVersionCurrent(version: Long): Boolean = true

        suspend fun upContentAwait(
            relativePosition: Int = 0,
            resetPageOffset: Boolean = true,
            readPositionVersion: Long? = null,
            success: (() -> Unit)? = null
        )

        fun pageChanged()

        fun contentLoadFinish()

        fun upPageAnim(upRecorder: Boolean = false)

        fun notifyBookChanged()

        fun sureNewProgress(progress: BookProgress)

        fun cancelSelect()
    }

}

internal fun String.isContentLoadFailurePlaceholder(): Boolean =
    startsWith("获取正文失败\n") || startsWith("加载正文失败\n")

internal fun BookHighlight.isForBook(book: Book?): Boolean {
    return book != null && bookUrl == book.bookUrl
}

internal fun BookHighlight.isForChapter(book: Book?, chapter: BookChapter): Boolean {
    return isForBook(book) && book?.bookUrl == chapter.bookUrl && chapterUrl == chapter.url
}

internal fun BookHighlight.bindLegacyChapter(
    book: Book?,
    chapter: BookChapter,
    displayTitle: String = chapter.title
): Boolean {
    if (!isForBook(book) || chapterUrl.isNotBlank()) return false
    if (book?.bookUrl != chapter.bookUrl) return false
    if (chapterIndex != chapter.index) return false
    if (chapterName != chapter.title && chapterName != displayTitle) return false
    chapterUrl = chapter.url
    return true
}

internal fun TextChapter.isForBook(book: Book?): Boolean {
    return book != null && chapter.bookUrl == book.bookUrl
}
