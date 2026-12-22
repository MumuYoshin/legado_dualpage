package io.legado.app.ui

import io.legado.app.ui.autoTask.AutoTaskExpressiveState
import io.legado.app.ui.autoTask.AutoTaskOverlaySlot
import io.legado.app.ui.browser.WebViewExpressiveState
import io.legado.app.ui.code.CodeEditExpressiveState
import io.legado.app.ui.file.FileManageExpressiveState
import io.legado.app.ui.login.LoginExpressiveState
import io.legado.app.ui.qrcode.QrCodeExpressiveState
import io.legado.app.ui.video.VideoPlayerExpressiveState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Tier5AuxiliaryExpressiveStateTest {

    @Test
    fun `auxiliary tool expressive states expose safe defaults and overlay flags`() {
        assertFalse(FileManageExpressiveState().canGoUp)
        assertFalse(AutoTaskExpressiveState().hasActiveOverlay)
        assertTrue(AutoTaskExpressiveState(activeOverlay = AutoTaskOverlaySlot.BATCH_ACTIONS).hasActiveOverlay)
        assertFalse(WebViewExpressiveState().isVerificationMode)
        assertTrue(CodeEditExpressiveState().showSoraActions)
        assertFalse(VideoPlayerExpressiveState().isFavorite)
        assertFalse(LoginExpressiveState().isChecking)
        assertFalse(QrCodeExpressiveState().isLeftHanded)
    }
}
