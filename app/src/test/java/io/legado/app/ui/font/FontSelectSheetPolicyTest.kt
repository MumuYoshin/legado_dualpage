package io.legado.app.ui.font

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FontSelectSheetPolicyTest {

    @Test
    fun isFontItemSelected_matchesFullPathOrFileName() {
        assertFalse(isFontItemSelected("", "/fonts/Noto.ttf", "Noto.ttf"))
        assertTrue(isFontItemSelected("/fonts/Noto.ttf", "/fonts/Noto.ttf", "Noto.ttf"))
        assertTrue(isFontItemSelected("/other/dir/Noto.ttf", "/fonts/Noto.ttf", "Noto.ttf"))
        assertTrue(isFontItemSelected("Noto.ttf", "/fonts/Noto.ttf", "Noto.ttf"))
        assertFalse(isFontItemSelected("/fonts/Other.ttf", "/fonts/Noto.ttf", "Noto.ttf"))
    }
}
