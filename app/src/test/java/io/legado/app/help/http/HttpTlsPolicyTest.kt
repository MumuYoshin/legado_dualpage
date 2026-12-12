package io.legado.app.help.http

import io.legado.app.model.analyzeRule.AnalyzeUrl
import io.legado.app.model.analyzeRule.buildRequestClient
import io.legado.app.utils.GSONStrict
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class HttpTlsPolicyTest {

    @Test
    fun sharedClientUsesStandardTls() {
        val client = buildBaseOkHttpClient(useDefaultCronet = false)

        assertSame(OkHttpClient().hostnameVerifier, client.hostnameVerifier)
        assertSecureTls(client)
    }

    @Test
    fun missingOrFalseOptInPreservesTlsEvenWithOtherOptions() {
        val base = buildBaseOkHttpClient(useDefaultCronet = false)
        for (optIn in listOf(null, false)) {
            assertSame(base, requestClient(base, optIn))
            val derived = requestClient(base, optIn, readTimeoutMillis = 5_000)

            assertEquals(5_000, derived.readTimeoutMillis)
            assertSecureTls(derived)
            assertSame(base.hostnameVerifier, derived.hostnameVerifier)
            assertSame(base.x509TrustManager, derived.x509TrustManager)
            assertEquals(base.interceptors, derived.interceptors)
        }
    }

    @Test
    fun explicitOptInBypassesCronetAndChangesOnlyTheRequestClient() {
        val fakeCronet = okhttp3.Interceptor { chain -> chain.proceed(chain.request()) }
        val base = buildBaseOkHttpClient(cronetInterceptor = fakeCronet, useDefaultCronet = false)
        val derived = buildRequestClient(
            baseClient = base,
            readTimeoutMillis = null,
            callTimeoutMillis = null,
            followRedirects = null,
            targetHost = null,
            dnsAddresses = null,
            interceptorToRemove = fakeCronet,
            unsafeTls = true,
        )

        assertNotSame(base, derived)
        assertSame(SSLHelper.unsafeHostnameVerifier, derived.hostnameVerifier)
        assertSame(SSLHelper.unsafeTrustManager, derived.x509TrustManager)
        assertSame(SSLHelper.unsafeSSLSocketFactory, derived.sslSocketFactory)
        assertFalse(derived.interceptors.contains(fakeCronet))
        assertTrue(base.interceptors.contains(fakeCronet))
        assertSecureTls(base)
    }

    @Test
    fun ignoreSslUsesBooleanOptionParsingAndDefaultsToNoOptIn() {
        fun parse(json: String) = GSONStrict.fromJson(json, AnalyzeUrl.UrlOption::class.java)
            .getIgnoreSsl()

        assertNull(parse("{}"))
        assertNull(parse("""{"ignoreSsl":null}"""))
        assertNull(parse("""{"ignoreSsl":"yes"}"""))
        assertNull(parse("""{"ignoreSsl":2}"""))
        assertEquals(false, parse("""{"ignoreSsl":false}"""))
        assertEquals(false, parse("""{"ignoreSsl":"0"}"""))
        assertEquals(true, parse("""{"ignoreSsl":true}"""))
        assertEquals(true, parse("""{"ignoreSsl":" TRUE "}"""))
        assertEquals(true, parse("""{"ignoreSsl":1}"""))
    }

    private fun assertSecureTls(client: OkHttpClient) {
        assertNotNull(client.x509TrustManager)
        assertNotSame(SSLHelper.unsafeHostnameVerifier, client.hostnameVerifier)
        assertNotSame(SSLHelper.unsafeTrustManager, client.x509TrustManager)
        assertNotSame(SSLHelper.unsafeSSLSocketFactory, client.sslSocketFactory)
    }

    private fun requestClient(
        base: OkHttpClient,
        unsafeTls: Boolean?,
        readTimeoutMillis: Long? = null,
    ): OkHttpClient = buildRequestClient(
        baseClient = base,
        readTimeoutMillis = readTimeoutMillis,
        callTimeoutMillis = null,
        followRedirects = null,
        targetHost = null,
        dnsAddresses = null,
        unsafeTls = unsafeTls,
    )
}
