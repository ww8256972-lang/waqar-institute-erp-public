package com.institute.security.net

import com.institute.security.SecurityConfig
import com.institute.security.device.DpopSigner
import kotlinx.coroutines.runBlocking
import okhttp3.CertificatePinner
import okhttp3.ConnectionSpec
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.TlsVersion
import java.net.URI
import java.util.concurrent.TimeUnit

object SecureHttp {

    fun buildPinnedClient(cfg: SecurityConfig): OkHttpClient {
        val uri = runCatching { URI(cfg.gatewayBaseUrl.trim()) }.getOrNull()
        val host = uri?.host?.lowercase()
        val isLocal = host == "localhost" || host == "127.0.0.1" || host == "10.0.2.2"
        if (!isLocal && uri != null && !uri.scheme.equals("https", ignoreCase = true)) {
            throw SecurityException("SecureHttp requires HTTPS for non-local gatewayBaseUrl")
        }

        val pinnerBuilder = CertificatePinner.Builder()
        val validPins = cfg.tlsPins
            .map { it.trim() }
            .filter { it.startsWith("sha256/") || it.startsWith("sha1/") }
        if (!isLocal && !host.isNullOrBlank()) {
            require(validPins.isNotEmpty()) { "SecureHttp requires at least one SPKI pin for $host" }
            validPins.forEach { pin ->
                pinnerBuilder.add(host, pin)
            }
        }
        val tlsSpec = ConnectionSpec.Builder(ConnectionSpec.MODERN_TLS)
            .tlsVersions(TlsVersion.TLS_1_3, TlsVersion.TLS_1_2)
            .build()
        return OkHttpClient.Builder()
            .connectionSpecs(if (isLocal) listOf(tlsSpec, ConnectionSpec.CLEARTEXT) else listOf(tlsSpec))
            .certificatePinner(pinnerBuilder.build())
            .callTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    fun build(cfg: SecurityConfig): OkHttpClient {
        return buildPinnedClient(cfg)
            .newBuilder()
            .addInterceptor(DpopInterceptor())
            .callTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}

class DpopInterceptor(
    private val tokenProvider: suspend () -> String = { SessionManager.accessToken() },
    private val proofProvider: (method: String, url: String, accessToken: String?) -> String = { method, url, accessToken ->
        DpopSigner.proof(method, url, accessToken)
    },
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val orig = chain.request()
        val path = orig.url.encodedPath
        val htu = orig.url.newBuilder().query(null).fragment(null).build().toString()

        if (path.startsWith("/v1/session/") || path.startsWith("/v1/device/")) {
            return chain.proceed(
                orig.newBuilder()
                    .header("DPoP", proofProvider(orig.method, htu, null))
                    .build(),
            )
        }

        val token = runBlocking { tokenProvider() }
        val response = chain.proceed(
            orig.newBuilder()
                .header("Authorization", "DPoP $token")
                .header("DPoP", proofProvider(orig.method, htu, token))
                .build(),
        )
        // A rejected token must never stay cached: force a fresh device exchange next time.
        if (response.code == 401) {
            SessionManager.clear()
        }
        return response
    }
}
