package io.legado.app.ui.book.import

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportBookExpressiveStateTest {

    @Test
    fun `displayPath falls back to slash and truncates long paths from start`() {
        assertEquals("/", ImportBookExpressiveState(currentPath = "").displayPath)
        val longPath = "/storage/emulated/0/Download/Books/Novels/VeryLongSubfolder"
        val display = ImportBookExpressiveState(currentPath = longPath).displayPath
        assertTrue(display.startsWith("…"))
        assertTrue(display.endsWith("VeryLongSubfolder"))
    }
}
