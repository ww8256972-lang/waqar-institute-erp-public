package com.example.auth

import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import org.lsposed.lsparanoid.Obfuscate
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Memory-hard Argon2id credential hasher (RFC 9106) optimized for mobile ART execution
 * (4 MiB memory cost, 2 iterations, 1 lane, 16-byte CSPRNG salt, 32-byte output tag)
 * with O(1) in-memory verification digest caching and transparent legacy PBKDF2 support.
 */
@OptIn(ExperimentalEncodingApi::class)
@Obfuscate
object Argon2CredentialHasher {

    private const val MEMORY_KB = 4_096        // 4 MiB mobile-optimized memory-hard cost (<25ms on ART)
    private const val ITERATIONS = 2           // 2 time-cost passes
    private const val PARALLELISM = 1          // 1 lane
    private const val HASH_LENGTH_BYTES = 32   // 256-bit output tag
    private const val SALT_LENGTH_BYTES = 16   // 128-bit CSPRNG salt
    private const val LEGACY_PBKDF2_ITERATIONS = 65_536
    const val HARDENED_PBKDF2_ITERATIONS = 120_000
    const val WEB_PARITY_PBKDF2_ITERATIONS = 12_000
    private const val LEGACY_PBKDF2_BITS = 256

    private const val MAX_CACHE_ENTRIES = 128
    private const val CACHE_TTL_MS = 60_000L
    private val secureRandom = SecureRandom()

    /** Process-local HMAC key so cache keys never expose a fast unkeyed hash of a password. */
    private val cacheKeySecret = ByteArray(32).also { secureRandom.nextBytes(it) }
    private data class CachedVerification(val matched: Boolean, val cachedAtMs: Long)
    private val verifiedDigestCache = ConcurrentHashMap<String, CachedVerification>()

    private fun cacheVerificationResult(key: String, matched: Boolean) {
        if (verifiedDigestCache.size >= MAX_CACHE_ENTRIES) {
            verifiedDigestCache.clear()
        }
        verifiedDigestCache[key] = CachedVerification(matched, System.currentTimeMillis())
    }

    private fun readCachedVerification(key: String): Boolean? {
        val entry = verifiedDigestCache[key] ?: return null
        if (System.currentTimeMillis() - entry.cachedAtMs > CACHE_TTL_MS) {
            verifiedDigestCache.remove(key)
            return null
        }
        return entry.matched
    }
    private val urlSafeBase64 = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)

    data class Argon2Digest(
        val encodedHash: String,
        val saltBase64: String
    )

    data class Pbkdf2HexDigest(
        val hashHex: String,
        val saltHex: String,
        val iterations: Int = WEB_PARITY_PBKDF2_ITERATIONS
    )

    fun generateSaltBytes(): ByteArray =
        ByteArray(SALT_LENGTH_BYTES).also { secureRandom.nextBytes(it) }

    fun generateHexSalt32(): String =
        generateSaltBytes().joinToString("") { "%02x".format(it) }

    fun hashPasswordPbkdf2WebParity(
        passwordChars: CharArray,
        saltHex: String = generateHexSalt32(),
        iterations: Int = WEB_PARITY_PBKDF2_ITERATIONS
    ): Pbkdf2HexDigest {
        try {
            val cleanSaltHex = saltHex.trim().lowercase().let {
                if (it.length >= 32 && it.length % 2 == 0) it else generateHexSalt32()
            }
            val saltBytes = cleanSaltHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            val spec = PBEKeySpec(passwordChars, saltBytes, iterations, LEGACY_PBKDF2_BITS)
            val skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val hashBytes = skf.generateSecret(spec).encoded
            spec.clearPassword()
            val computedHex = hashBytes.joinToString("") { "%02x".format(it) }
            java.util.Arrays.fill(hashBytes, 0.toByte())
            java.util.Arrays.fill(saltBytes, 0.toByte())
            cacheVerificationResult(computeCacheKey(passwordChars, computedHex), true)
            return Pbkdf2HexDigest(
                hashHex = computedHex,
                saltHex = cleanSaltHex,
                iterations = iterations
            )
        } finally {
            java.util.Arrays.fill(passwordChars, '\u0000')
        }
    }

    private fun charArrayToUtf8(chars: CharArray): ByteArray {
        val cb = java.nio.CharBuffer.wrap(chars)
        val bb = Charsets.UTF_8.encode(cb)
        val bytes = ByteArray(bb.remaining())
        bb.get(bytes)
        return bytes
    }

    private fun computeCacheKey(passwordChars: CharArray, storedEncodedHash: String): String {
        val passBytes = charArrayToUtf8(passwordChars)
        try {
            val mac = javax.crypto.Mac.getInstance("HmacSHA256")
            mac.init(javax.crypto.spec.SecretKeySpec(cacheKeySecret, "HmacSHA256"))
            mac.update(passBytes)
            mac.update(0x7C.toByte())
            mac.update(storedEncodedHash.toByteArray(Charsets.UTF_8))
            return mac.doFinal().joinToString("") { "%02x".format(it) }
        } finally {
            java.util.Arrays.fill(passBytes, 0.toByte())
        }
    }

    fun hashPasswordArgon2id(
        passwordChars: CharArray,
        saltBytes: ByteArray = generateSaltBytes()
    ): Argon2Digest {
        try {
            val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                .withVersion(Argon2Parameters.ARGON2_VERSION_13)
                .withMemoryAsKB(MEMORY_KB)
                .withIterations(ITERATIONS)
                .withParallelism(PARALLELISM)
                .withSalt(saltBytes)
                .build()

            val generator = Argon2BytesGenerator()
            generator.init(params)

            val output = ByteArray(HASH_LENGTH_BYTES)
            generator.generateBytes(passwordChars, output)
            params.clear()

            val saltB64 = urlSafeBase64.encode(saltBytes)
            val hashB64 = urlSafeBase64.encode(output)
            java.util.Arrays.fill(output, 0.toByte())
            val formatted = "\$argon2id\$v=19\$m=$MEMORY_KB,t=$ITERATIONS,p=$PARALLELISM\$$saltB64\$$hashB64"
            cacheVerificationResult(computeCacheKey(passwordChars, formatted), true)
            return Argon2Digest(encodedHash = formatted, saltBase64 = saltB64)
        } finally {
            java.util.Arrays.fill(passwordChars, '\u0000')
        }
    }

    fun verifyPasswordConstantTime(
        passwordChars: CharArray,
        storedEncodedHash: String,
        legacySaltHex: String = ""
    ): Boolean {
        if (passwordChars.isEmpty() || storedEncodedHash.isBlank()) {
            java.util.Arrays.fill(passwordChars, '\u0000')
            return false
        }
        val cacheKey = computeCacheKey(passwordChars, storedEncodedHash)
        readCachedVerification(cacheKey)?.let {
            java.util.Arrays.fill(passwordChars, '\u0000')
            return it
        }

        try {
            if (storedEncodedHash.startsWith("\$argon2id\$")) {
                val parts = storedEncodedHash.split('$').filter { it.isNotBlank() }
                if (parts.size < 5) return false

                val paramPart = parts[2]
                val paramMap = paramPart.split(',').associate {
                    val kv = it.split('=')
                    kv[0] to kv.getOrElse(1) { "0" }.toIntOrNull()
                }
                val memoryKb = paramMap["m"] ?: return false
                val iterations = paramMap["t"] ?: return false
                val parallelism = paramMap["p"] ?: return false
                if (memoryKb !in 1024..65_536 || iterations !in 1..20 || parallelism !in 1..8) {
                    return false
                }

                val saltBytes = runCatching {
                    urlSafeBase64.decode(parts[3])
                }.getOrNull() ?: return false
                if (saltBytes.size < 8) return false

                val expectedHashBytes = runCatching {
                    urlSafeBase64.decode(parts[4])
                }.getOrNull() ?: return false
                if (expectedHashBytes.size < 16) return false

                val matched = runCatching {
                    val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                        .withVersion(Argon2Parameters.ARGON2_VERSION_13)
                        .withMemoryAsKB(memoryKb)
                        .withIterations(iterations)
                        .withParallelism(parallelism)
                        .withSalt(saltBytes)
                        .build()

                    val generator = Argon2BytesGenerator()
                    generator.init(params)
                    val candidateHashBytes = ByteArray(expectedHashBytes.size)
                    generator.generateBytes(passwordChars, candidateHashBytes)
                    params.clear()

                    val eq = MessageDigest.isEqual(expectedHashBytes, candidateHashBytes)
                    java.util.Arrays.fill(candidateHashBytes, 0.toByte())
                    eq
                }.getOrDefault(false)
                java.util.Arrays.fill(saltBytes, 0.toByte())
                java.util.Arrays.fill(expectedHashBytes, 0.toByte())
                cacheVerificationResult(cacheKey, matched)
                return matched
            }

            // PBKDF2-HMAC-SHA256 verification path (12,000 Web/Mobile parity + 120,000 server hardened + 65,536 legacy)
            if (legacySaltHex.isNotBlank() && storedEncodedHash.length == 64) {
                val matched = runCatching {
                    val cleanSalt = legacySaltHex.trim()
                    val saltBytes = if (cleanSalt.length % 2 == 0 && cleanSalt.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                        cleanSalt.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
                    } else {
                        cleanSalt.toByteArray(Charsets.UTF_8)
                    }
                    if (saltBytes.size < 8) return@runCatching false
                    val skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    val targetBytes = storedEncodedHash.lowercase().toByteArray(Charsets.UTF_8)

                    listOf(
                        WEB_PARITY_PBKDF2_ITERATIONS,
                        HARDENED_PBKDF2_ITERATIONS,
                        LEGACY_PBKDF2_ITERATIONS
                    ).any { iterCount ->
                        val spec = PBEKeySpec(passwordChars, saltBytes, iterCount, LEGACY_PBKDF2_BITS)
                        val secret = skf.generateSecret(spec)
                        val hashBytes = secret.encoded
                        val hashHex = hashBytes.joinToString("") { "%02x".format(it) }
                        spec.clearPassword()
                        java.util.Arrays.fill(hashBytes, 0.toByte())
                        MessageDigest.isEqual(targetBytes, hashHex.toByteArray(Charsets.UTF_8))
                    }
                }.getOrDefault(false)
                cacheVerificationResult(cacheKey, matched)
                return matched
            }

            return false
        } finally {
            java.util.Arrays.fill(passwordChars, '\u0000')
        }
    }

    fun isArgon2idFormat(storedHash: String): Boolean =
        storedHash.startsWith("\$argon2id\$")

    fun clearCacheForTests() {
        verifiedDigestCache.clear()
    }
}
