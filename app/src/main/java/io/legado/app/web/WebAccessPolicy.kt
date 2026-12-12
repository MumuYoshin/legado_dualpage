package io.legado.app.web

import java.net.URI
import java.net.URISyntaxException

object WebAccessPolicy {
    private val publicAssetDirectories = listOf("/assets/", "/help/", "/images/", "/uploadBook/", "/vue/")

    // /saveJsSource 单独校验令牌、请求类型和正文大小。
    fun requiresTokenForPost(uri: String): Boolean = uri != "/saveJsSource"

    fun requiresTokenForGet(uri: String): Boolean = when (uri) {
        "/getJsSourceApiTokenRequired", "/legacyReviewPage",
        "/", "/index.html", "/favicon.ico" -> false
        else -> publicAssetDirectories.none { uri.startsWith(it) }
    }

    fun resolveAllowedCorsOrigin(
        origin: String?,
        requestHostHeader: String?,
        allowedHosts: Collection<String>,
    ): String? {
        if (origin == null) return null
        val host = parseHost(origin, allowRootPath = true) ?: return null
        if (allowedHosts.any { normalizeHost(it) == host }) return origin
        if (requestHostHeader == null) return null
        val requestHost = parseHost("http://$requestHostHeader", allowRootPath = false)
        return origin.takeIf { host == requestHost }
    }

    private fun parseHost(value: String, allowRootPath: Boolean): String? {
        val uri = try {
            URI(value)
        } catch (_: URISyntaxException) {
            return null
        }
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return null
        if (uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null) return null
        if (uri.rawPath != "" && !(allowRootPath && uri.rawPath == "/")) return null
        if (uri.rawAuthority?.endsWith(':') == true || uri.port !in -1..65535) return null
        return uri.host?.let(::normalizeHost)
    }

    private fun normalizeHost(host: String): String = host.removeSurrounding("[", "]").lowercase()
}
