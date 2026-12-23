package io.legado.app.ui.compose

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpressiveUiPolicyTest {

    @Test
    fun `thumb-first expressive bookshelf is always enabled after legacy retirement`() {
        assertTrue(ExpressiveUiPolicy.isThumbFirstBookshelf(0))
        assertTrue(ExpressiveUiPolicy.isThumbFirstBookshelf(1))
        assertTrue(ExpressiveUiPolicy.isThumbFirstBookshelf(2))
    }

    @Test
    fun `compose reader overlay is always enabled after legacy ReadMenu retirement`() {
        assertTrue(ExpressiveUiPolicy.isComposeReaderOverlayEnabled(bookGroupStyle = 0, explicitPreference = null))
        assertTrue(ExpressiveUiPolicy.isComposeReaderOverlayEnabled(bookGroupStyle = 1, explicitPreference = false))
        assertTrue(ExpressiveUiPolicy.isComposeReaderOverlayEnabled(bookGroupStyle = 2, explicitPreference = true))
    }
}
