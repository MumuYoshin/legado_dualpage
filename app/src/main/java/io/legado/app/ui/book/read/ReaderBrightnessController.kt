package io.legado.app.ui.book.read

import android.app.Activity
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.provider.Settings
import android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.utils.buildMainHandler
import io.legado.app.utils.getPrefBoolean

/**
 * Standalone reader screen-brightness controller decoupled from legacy XML [ReadMenu].
 *
 * Manages window brightness override, system auto-brightness preference, and the
 * high-sunlight [Settings.System.SCREEN_BRIGHTNESS] observer lifecycle.
 */
class ReaderBrightnessController(
    private val activityProvider: () -> Activity?,
    private val context: Context,
) {
    constructor(activity: Activity) : this({ activity }, activity)

    private var contentObserver: ContentObserver? = null

    fun isBrightnessAuto(): Boolean {
        val showBrightnessView = context.getPrefBoolean(PreferKey.showBrightnessView, true)
        return context.getPrefBoolean("brightnessAuto", true) || !showBrightnessView
    }

    fun applyCurrentBrightness() {
        setScreenBrightness(AppConfig.readBrightness.toFloat())
    }

    fun setScreenBrightness(value: Float) {
        val activity = activityProvider() ?: return
        fun setBrightness(brightnessValue: Float) {
            val params = activity.window.attributes
            params.screenBrightness = brightnessValue
            activity.window.attributes = params
        }

        val autoBrightness = BRIGHTNESS_OVERRIDE_NONE
        if (isBrightnessAuto() || value == autoBrightness) {
            unregisterObserver()
            setBrightness(autoBrightness)
            return
        }
        val brightness = if (value < 1f) 0.004f else value / 255f
        val isSunMax = brightness == 1f && getCurrentBrightness(context) == 255
        if (isSunMax) {
            unregisterObserver()
            val observer = object : ContentObserver(buildMainHandler()) {
                override fun onChange(selfChange: Boolean, uri: Uri?) {
                    super.onChange(selfChange, uri)
                    if (contentObserver == null) return
                    if (uri == Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS)) {
                        val sysBrightness = getCurrentBrightness(context)
                        when {
                            sysBrightness < 200 -> {
                                setBrightness(brightness)
                                unregisterObserver()
                            }
                            sysBrightness < 255 -> setBrightness(brightness)
                            else -> setBrightness(autoBrightness)
                        }
                    }
                }
            }
            contentObserver = observer
            val brightnessUri = Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS)
            context.contentResolver.registerContentObserver(brightnessUri, false, observer)
            setBrightness(autoBrightness)
        } else {
            unregisterObserver()
            setBrightness(brightness)
        }
    }

    fun release() {
        unregisterObserver()
    }

    private fun unregisterObserver() {
        contentObserver?.let {
            runCatching { context.contentResolver.unregisterContentObserver(it) }
            contentObserver = null
        }
    }

    private fun getCurrentBrightness(context: Context): Int {
        return try {
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
            )
        } catch (_: Settings.SettingNotFoundException) {
            -1
        }
    }
}
