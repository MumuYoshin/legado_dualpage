package io.legado.app.ui.book.bookmark

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.BaseDialogFragment
import io.legado.app.data.appDb
import io.legado.app.data.entities.Bookmark
import io.legado.app.databinding.DialogBookmarkBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.primaryColor
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.setLayout
import io.legado.app.utils.viewbindingdelegate.viewBinding
import io.legado.app.utils.visible
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PREF_BOOKMARK_AMOLED_BLACK = "thumbFirstAmoledBlack"

class BookmarkDialog() : BaseDialogFragment(R.layout.dialog_bookmark, true) {

    constructor(bookmark: Bookmark, editPos: Int = -1) : this() {
        arguments = Bundle().apply {
            putInt("editPos", editPos)
            putParcelable("bookmark", bookmark)
        }
    }

    private val binding by viewBinding(DialogBookmarkBinding::bind)
    private var useExpressiveUi: Boolean = false

    override fun onStart() {
        super.onStart()
        setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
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
        val isFromReader = activity is ReadBookActivity
        useExpressiveUi = if (isFromReader) {
            AppConfig.isComposeReaderOverlayEnabled
        } else {
            AppConfig.isThumbFirstBookshelf
        }
        if (!useExpressiveUi) {
            return super.onCreateView(inflater, container, savedInstanceState)
        }
        val args = arguments
        @Suppress("DEPRECATION")
        val bookmark = args?.getParcelable<Bookmark>("bookmark")
        if (bookmark == null) {
            dismiss()
            return View(requireContext())
        }
        val editPos = args.getInt("editPos", -1)
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                BookmarkEditOverlaySheet(
                    chapterName = bookmark.chapterName,
                    initialBookText = bookmark.bookText,
                    initialContent = bookmark.content,
                    canDelete = editPos >= 0,
                    useEyeCareTheme = isFromReader,
                    isDarkTheme = AppConfig.isNightTheme,
                    amoledPureBlack = requireContext().getPrefBoolean(PREF_BOOKMARK_AMOLED_BLACK, false),
                    onSave = { bookText, content ->
                        bookmark.bookText = bookText
                        bookmark.content = content
                        lifecycleScope.launch {
                            withContext(IO) {
                                appDb.bookmarkDao.insert(bookmark)
                            }
                            dismiss()
                        }
                    },
                    onDelete = {
                        lifecycleScope.launch {
                            withContext(IO) {
                                appDb.bookmarkDao.delete(bookmark)
                            }
                            dismiss()
                        }
                    },
                    onDismiss = { dismiss() },
                )
            }
        }
    }

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        if (useExpressiveUi) return
        binding.toolBar.setBackgroundColor(primaryColor)
        val arguments = arguments ?: let {
            dismiss()
            return
        }

        @Suppress("DEPRECATION")
        val bookmark = arguments.getParcelable<Bookmark>("bookmark")
        bookmark ?: let {
            dismiss()
            return
        }
        val editPos = arguments.getInt("editPos", -1)
        binding.tvFooterLeft.visible(editPos >= 0)
        binding.run {
            tvChapterName.text = bookmark.chapterName
            editBookText.setText(bookmark.bookText)
            editContent.setText(bookmark.content)
            tvCancel.setOnClickListener {
                dismiss()
            }
            tvOk.setOnClickListener {
                bookmark.bookText = editBookText.text?.toString() ?: ""
                bookmark.content = editContent.text?.toString() ?: ""
                lifecycleScope.launch {
                    withContext(IO) {
                        appDb.bookmarkDao.insert(bookmark)
                    }
                    dismiss()
                }
            }
            tvFooterLeft.setOnClickListener {
                lifecycleScope.launch {
                    withContext(IO) {
                        appDb.bookmarkDao.delete(bookmark)
                    }
                    dismiss()
                }
            }
        }
    }

}