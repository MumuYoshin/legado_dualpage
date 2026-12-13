package io.legado.app.ui.compose

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpressiveUiPolicyTest {

    @Test
    fun `compose reader overlay follows bookshelf style when unset`() {
        assertFalse(ExpressiveUiPolicy.isComposeReaderOverlayEnabled(bookGroupStyle = 0, explicitPreference = null))
        assertFalse(ExpressiveUiPolicy.isComposeReaderOverlayEnabled(bookGroupStyle = 1, explicitPreference = null))
        assertTrue(ExpressiveUiPolicy.isComposeReaderOverlayEnabled(bookGroupStyle = 2, explicitPreference = null))
    }

    @Test
    fun `explicit reader overlay preference overrides bookshelf style independently`() {
        assertTrue(ExpressiveUiPolicy.isComposeReaderOverlayEnabled(bookGroupStyle = 0, explicitPreference = true))
        assertTrue(ExpressiveUiPolicy.isComposeReaderOverlayEnabled(bookGroupStyle = 1, explicitPreference = true))
        assertFalse(ExpressiveUiPolicy.isComposeReaderOverlayEnabled(bookGroupStyle = 2, explicitPreference = false))
    }
}
