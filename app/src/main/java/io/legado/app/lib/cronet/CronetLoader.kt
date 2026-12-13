package io.legado.app.lib.cronet

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import androidx.annotation.Keep
import io.legado.app.BuildConfig
import io.legado.app.constant.AppLog
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.help.http.Cronet
import io.legado.app.utils.DebugLog
import kotlinx.coroutines.Dispatchers
import org.chromium.net.CronetEngine
import org.json.JSONObject
import splitties.init.appCtx
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean

internal class CronetDownloadState {
    private val lock = Any()
    private val running = AtomicBoolean(false)
    private var completion = CountDownLatch(0)

    val isRunning: Boolean
        get() = running.get()

    fun tryStart(): Boolean = synchronized(lock) {
        if (!running.compareAndSet(false, true)) {
            false
        } else {
            completion = CountDownLatch(1)
            true
        }
    }

    fun awaitCompletion() {
        val current = synchronized(lock) { completion }
        current.await()
    }

    fun finish() {
        synchronized(lock) {
            running.set(false)
            completion.countDown()
        }
    }
}

@Suppress("ConstPropertyName")
@Keep
object CronetLoader : CronetEngine.Builder.LibraryLoader(), Cronet.LoaderInterface {
    private const val soVersion = BuildConfig.Cronet_Version
    private const val soName = "libcronet.$soVersion.so"
    private val cpuAbi = getCpuAbi(appCtx)
    private val soUrl = "https://storage.googleapis.com/chromium-cronet/android/" +
        "$soVersion/Release/cronet/libs/$cpuAbi/$soName"
    private val componentDir = appCtx.getDir("cronet", Context.MODE_PRIVATE)
    private val soFile = File(componentDir, "$cpuAbi/$soName")
    private val installer = try {
        val metadata = appCtx.assets.open("cronet.json").bufferedReader().use {
            JSONObject(it.readText())
        }
        require(metadata.getString("version") == soVersion) { "Cronet version mismatch" }
        CronetBinaryInstaller(soFile, metadata.getString(cpuAbi))
    } catch (e: Exception) {
        AppLog.put("Cronet 校验信息无效：$soVersion / $cpuAbi", e)
        null
    }

    private val downloadState = CronetDownloadState()
    val download: Boolean
        get() = downloadState.isRunning

    private var cacheInstall = false
    private val installRetry = AtomicBoolean(false)

    override fun install(): Boolean {
        while (true) {
            synchronized(this) {
                // Check the state under the same lock that starts a download, but never
                // hold that lock while waiting for the worker.
                if (!downloadState.isRunning) {
                    if (!cacheInstall) cacheInstall = verifyInstalled()
                    return cacheInstall
                }
            }
            downloadState.awaitCompletion()
        }
    }

    private fun verifyInstalled(): Boolean {
        val binary = installer ?: return false
        return try {
            binary.isInstalled()
        } catch (e: Exception) {
            AppLog.put("Cronet 文件校验失败：$soFile", e)
            false
        }
    }

    /** Retry one failed dynamic library install in the current process. */
    internal fun installWithRetry(): Boolean {
        if (install()) {
            installRetry.set(false)
            return true
        }
        if (!installRetry.compareAndSet(false, true)) {
            return install()
        }
        preDownload()
        val installed = install()
        if (installed) {
            installRetry.set(false)
        }
        return installed
    }

    @Synchronized
    override fun preDownload() {
        val binary = installer ?: return
        if (downloadState.isRunning) return
        // Recheck the actual file before native loading, even after a cached install().
        cacheInstall = verifyInstalled()
        if (cacheInstall || !downloadState.tryStart()) return

        try {
            if (soFile.exists()) {
                AppLog.put("Cronet 本地文件未通过校验，保留原文件并重新下载：$soFile")
            }
            // A caller waiting for completion must not block the dispatcher doing the work.
            Coroutine.async(executeContext = Dispatchers.IO) {
                binary.install(::downloadTo)
            }.onError { error ->
                AppLog.put("Cronet 下载安装失败：$soFile", error)
            }.invokeOnCompletion { downloadState.finish() }
        } catch (e: Throwable) {
            downloadState.finish()
            throw e
        }
    }

    private fun downloadTo(output: OutputStream) {
        val connection = URL(soUrl).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) {
                throw IOException("Cronet download returned HTTP $status: $soUrl")
            }
            connection.inputStream.use { it.copyTo(output, 32 * 1024) }
        } finally {
            connection.disconnect()
        }
    }

    @SuppressLint("UnsafeDynamicallyLoadedCode")
    override fun loadLibrary(libName: String) {
        try {
            System.loadLibrary(libName)
        } catch (e: UnsatisfiedLinkError) {
            if (libName.contains("cronet") && installer != null) {
                preDownload()
                downloadState.awaitCompletion()
                if (install()) {
                    System.load(soFile.absolutePath)
                    deleteHistoryFiles()
                    return
                }
            }
            throw e
        }
    }

    // Keep the previous ABI/version until the replacement has actually loaded.
    private fun deleteHistoryFiles() {
        val legacyCache = File(appCtx.cacheDir, "so_download")
        for (dir in listOf(componentDir, legacyCache)) {
            dir.walkBottomUp().onFail { file, error ->
                AppLog.put("Cronet 无法读取目录：$file", error)
            }.forEach { file ->
                val oldLibrary = file.isFile && file != soFile &&
                    file.name.startsWith("libcronet.") && file.name.endsWith(".so")
                val emptyDir = file.isDirectory && file != dir && file != soFile.parentFile &&
                    file.list()?.isEmpty() == true
                if ((oldLibrary || emptyDir) && !file.delete()) {
                    AppLog.put("Cronet 无法清理历史文件：$file")
                }
            }
        }
    }

    @SuppressLint("DiscouragedPrivateApi")
    private fun getCpuAbi(context: Context): String {
        try {
            val abiField = ApplicationInfo::class.java.getDeclaredField("primaryCpuAbi")
            abiField.isAccessible = true
            val abi = abiField.get(context.applicationInfo) as String?
            if (!abi.isNullOrEmpty()) return abi
        } catch (e: Exception) {
            DebugLog.w(javaClass.simpleName, "Cannot read primaryCpuAbi; using supported ABI", e)
        }
        return Build.SUPPORTED_ABIS.first()
    }
}
