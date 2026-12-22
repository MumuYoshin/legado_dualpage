package io.legado.app.ui.book.info

/**
 * Pure UI state for the Thumb-First Expressive BookInfo screen.
 * Keeps Android / Room dependencies out of JVM tests.
 */
data class BookInfoExpressiveState(
    val bookUrl: String = "",
    val name: String = "",
    val author: String = "",
    val originName: String = "",
    val latestChapterTitle: String = "",
    val tocSummary: String = "",
    val groupName: String = "",
    val intro: String = "",
    val kinds: List<String> = emptyList(),
    val coverUrl: String? = null,
    val inBookshelf: Boolean = false,
    val isLocal: Boolean = false,
    val isWebFile: Boolean = false,
    val isLoading: Boolean = false,
    val canChangeSource: Boolean = true,
    val introExpanded: Boolean = false,
    val isLeftHanded: Boolean = false,
    val amoledPureBlack: Boolean = false,
) {
    val displayTitle: String
        get() = name.ifBlank { "未命名書籍" }

    val hasIntro: Boolean
        get() = intro.isNotBlank()

    val canToggleIntro: Boolean
        get() = intro.length > INTRO_COLLAPSE_THRESHOLD || intro.count { it == '\n' } >= 4

    companion object {
        const val INTRO_COLLAPSE_THRESHOLD = 140

        fun splitKinds(raw: String?): List<String> {
            if (raw.isNullOrBlank()) return emptyList()
            return raw.split(',', '，', '|', '/', '、')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(8)
        }
    }
}

/**
 * Pure state validation for BookInfoEditExpressiveScreen.
 */
data class BookInfoEditExpressiveState(
    val name: String = "",
    val author: String = "",
    val typeIndex: Int = 0, // 0=text, 1=audio, 2=image, 3=video
    val coverUrl: String = "",
    val intro: String = "",
    val isLeftHanded: Boolean = false,
    val amoledPureBlack: Boolean = false,
) {
    val canSave: Boolean
        get() = name.isNotBlank()

    fun toBookTypeSelection(): Int = when (typeIndex) {
        3 -> 4
        2 -> 2
        1 -> 1
        else -> 0
    }

    companion object {
        fun fromBookTypeSelection(spinnerPos: Int): Int = when (spinnerPos) {
            4 -> 3
            2 -> 2
            1 -> 1
            else -> 0
        }
    }
}
