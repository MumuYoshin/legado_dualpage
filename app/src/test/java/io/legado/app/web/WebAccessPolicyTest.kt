package io.legado.app.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebAccessPolicyTest {
    private val allowedHosts = listOf("localhost", "127.0.0.1", "[::1]", "192.168.1.20")

    @Test
    fun `POST requires a token by default except for the dedicated JS validator`() {
        listOf(
            "/saveBook", "/deleteBook", "/saveBookProgress", "/addLocalBook", "/saveReadConfig",
            "/startBookSourceCheck", "/stopBookSourceCheck", "/saveBookSource", "/saveBookSources",
            "/deleteBookSources", "/saveRssSource", "/saveRssSources", "/deleteRssSources",
            "/saveReplaceRule", "/deleteReplaceRule", "/testReplaceRule",
            "/openLegacyReview", "/runLegacyReview", "/futureWrite", "/getJsSourceApiTokenRequired",
        ).forEach { uri -> assertTrue(uri, WebAccessPolicy.requiresTokenForPost(uri)) }
        assertFalse(WebAccessPolicy.requiresTokenForPost("/saveJsSource"))
    }

    @Test
    fun `GET requires a token for sensitive data and new API routes`() {
        listOf(
            "/getBookshelf", "/getChapterList", "/refreshToc", "/getBookContent", "/getReadConfig",
            "/getBookSource", "/getBookSources", "/getRssSource", "/getRssSources", "/getReplaceRules",
            "/getReviewSummary", "/getReviewDetail", "/getReviewReplies", "/cover", "/image",
            "/getBookSourceCheckStates", "/getBookSourcesForManagement", "/getHttpLogs", "/getHttpLog",
            "/futureRead", "/getJsSourceApiTokenRequiredExtra", "/vueExtra/private",
        ).forEach { uri -> assertTrue(uri, WebAccessPolicy.requiresTokenForGet(uri)) }
    }

    @Test
    fun `GET keeps bootstrap review page and bundled assets public`() {
        listOf(
            "/getJsSourceApiTokenRequired", "/legacyReviewPage", "/", "/index.html", "/favicon.ico",
            "/vue/", "/vue/index.html", "/vue/assets/app.js", "/assets/css/app.css",
            "/images/bg.jpg", "/help/index.html", "/uploadBook/",
        ).forEach { uri -> assertFalse(uri, WebAccessPolicy.requiresTokenForGet(uri)) }
    }

    @Test
    fun `CORS accepts loopback and only listed interface addresses across ports`() {
        listOf(
            "http://localhost:5173", "https://LOCALHOST", "http://127.0.0.1",
            "http://[::1]:1122", "https://192.168.1.20:8443/",
        ).forEach { origin ->
            assertEquals(origin, WebAccessPolicy.resolveAllowedCorsOrigin(origin, null, allowedHosts))
        }
        val ipv6 = "https://[::1]"
        assertEquals(ipv6, WebAccessPolicy.resolveAllowedCorsOrigin(ipv6, null, listOf("::1")))
        assertNull(WebAccessPolicy.resolveAllowedCorsOrigin("http://192.168.1.21", null, allowedHosts))
    }

    @Test
    fun `CORS accepts an exact request host without comparing ports`() {
        val origin = "https://reader.example:8443"
        assertEquals(
            origin,
            WebAccessPolicy.resolveAllowedCorsOrigin(origin, "READER.example:1122", allowedHosts),
        )
        val ipv6 = "http://[2001:db8::1]"
        assertEquals(
            ipv6,
            WebAccessPolicy.resolveAllowedCorsOrigin(ipv6, "[2001:db8::1]:1122", allowedHosts),
        )
        listOf(
            null, "reader.example.evil", "user@reader.example", "reader.example/path",
            "reader.example:bad", "reader.example#", "reader.example?",
        ).forEach { host ->
            assertNull(host, WebAccessPolicy.resolveAllowedCorsOrigin(origin, host, allowedHosts))
        }
    }

    @Test
    fun `CORS rejects untrusted malformed and non-origin inputs`() {
        listOf(
            null, "", "null", "*", "//localhost", "http://evil.com", "http://localhost.evil.com",
            "http://localhost@evil.com", "http://evil.com@localhost", "http://@localhost",
            "javascript:alert(1)", "javascript://localhost", "file://localhost", "ftp://localhost",
            "http://localhost/path", "http://localhost/%2F", "http://localhost?x=1",
            "http://localhost/#fragment", "http://localhost:bad", "http://localhost:65536",
            "http://localhost:", "http://[::1", "http://localhost\r\nX-Other: yes",
        ).forEach { origin ->
            assertNull(origin, WebAccessPolicy.resolveAllowedCorsOrigin(origin, "localhost:1122", allowedHosts))
        }
    }
}
