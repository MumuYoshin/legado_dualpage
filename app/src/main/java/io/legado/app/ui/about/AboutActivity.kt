package io.legado.app.ui.about

import android.os.Bundle
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.Menu
import android.view.MenuItem
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.constant.AppConst.appInfo
import io.legado.app.databinding.ActivityAboutBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.filletBackground
import io.legado.app.ui.widget.dialog.TextDialog
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.openUrl
import io.legado.app.utils.share
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.viewbindingdelegate.viewBinding

private const val PREF_THUMB_FIRST_LEFT_HANDED = "thumbFirstLeftHanded"
private const val PREF_THUMB_FIRST_AMOLED_BLACK = "thumbFirstAmoledBlack"

class AboutActivity : BaseActivity<ActivityAboutBinding>() {

    override val binding by viewBinding(ActivityAboutBinding::inflate)
    private var useExpressiveUi: Boolean = false

    override fun usesComposeContentView(): Boolean = AppConfig.isThumbFirstBookshelf

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        useExpressiveUi = AppConfig.isThumbFirstBookshelf
        if (useExpressiveUi) {
            setContentView(
                ComposeView(this).apply {
                    setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                    setContent {
                        AboutExpressiveScreen(
                            versionName = appInfo.versionName,
                            amoledPureBlack = getPrefBoolean(PREF_THUMB_FIRST_AMOLED_BLACK, false),
                            isLeftHanded = getPrefBoolean(PREF_THUMB_FIRST_LEFT_HANDED, false),
                            onBack = { finish() },
                            onRate = { openUrl("market://details?id=$packageName") },
                            onShare = {
                                share(
                                    getString(R.string.app_share_description),
                                    getString(R.string.app_name),
                                )
                            },
                            onAction = ::handleAboutAction,
                        )
                    }
                },
            )
            return
        }
        binding.llAbout.background = filletBackground
        val fTag = "aboutFragment"
        var aboutFragment = supportFragmentManager.findFragmentByTag(fTag)
        if (aboutFragment == null) aboutFragment = AboutFragment()
        supportFragmentManager.beginTransaction()
            .replace(R.id.fl_fragment, aboutFragment, fTag)
            .commit()
        binding.tvAppSummary.post {
            kotlin.runCatching {
                val span = ForegroundColorSpan(accentColor)
                val spannableString = SpannableString(binding.tvAppSummary.text)
                val gzh = getString(R.string.legado_gzh)
                val start = spannableString.indexOf(gzh)
                spannableString.setSpan(
                    span, start, start + gzh.length,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                binding.tvAppSummary.text = spannableString
            }
        }
    }

    private fun handleAboutAction(action: AboutAction) {
        when (action) {
            AboutAction.CONTRIBUTORS -> openUrl(getString(R.string.contributors_url))
            AboutAction.UPDATE_LOG -> showMdFile(getString(R.string.update_log), "updateLog.md")
            AboutAction.CHECK_UPDATE -> checkAppUpdate()
            AboutAction.CHECK_BETA_UPDATE -> checkAppUpdate(beta = true)
            AboutAction.CRASH_LOG -> showDialogFragment<CrashLogsDialog>()
            AboutAction.SAVE_LOG -> AboutFragment().saveLog()
            AboutAction.CREATE_HEAP_DUMP -> AboutFragment().createHeapDump()
            AboutAction.PRIVACY_POLICY -> showMdFile(getString(R.string.privacy_policy), "privacyPolicy.md")
            AboutAction.LICENSE -> showMdFile(getString(R.string.license), "LICENSE.md")
            AboutAction.DISCLAIMER -> showMdFile(getString(R.string.disclaimer), "disclaimer.md")
        }
    }

    private fun showMdFile(title: String, fileName: String) {
        val mdText = String(assets.open(fileName).readBytes())
        showDialogFragment(TextDialog(title, mdText, TextDialog.Mode.MD))
    }

    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        if (useExpressiveUi) return false
        menuInflater.inflate(R.menu.about, menu)
        return super.onCompatCreateOptionsMenu(menu)
    }

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        if (useExpressiveUi) return false
        when (item.itemId) {
            R.id.menu_scoring -> openUrl("market://details?id=$packageName")
            R.id.menu_share_it -> share(
                getString(R.string.app_share_description),
                getString(R.string.app_name)
            )
        }
        return super.onCompatOptionsItemSelected(item)
    }

}
