package com.example.security

import android.content.Context
import org.lsposed.lsparanoid.Obfuscate
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

/**
 * Standards-compliant RFC 6238 Time-Based One-Time Password (TOTP) Validator
 * using HMAC-SHA1 / HMAC-SHA256 / HMAC-SHA512, 30-second time steps, and a ±1 step drift window.
 *
 * Includes replay protection: a code accepted once cannot be reused within the same time window.
 */
@Obfuscate
object Rfc6238TotpValidator {
    private const val TIME_STEP_SECONDS = 30L
    private const val CODE_DIGITS = 6
    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    /** Supported RFC 6238 MAC algorithms. */
    enum class MacAlgorithm(val macName: String) {
        HMAC_SHA1("HmacSHA1"),
        HMAC_SHA256("HmacSHA256"),
        HMAC_SHA512("HmacSHA512")
    }

    /**
     * Replay cache: (secretFingerprint|counter|code) -> acceptedAtEpochMs.
     *
     * Kept in memory AND, when a [Context] is supplied to [verifyCode], persisted in
     * Android Keystore-backed `EncryptedSharedPreferences` so replay protection survives
     * app restarts. Expired entries are pruned on every check.
     */
    private val usedCodes = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private const val REPLAY_TTL_MS = TIME_STEP_SECONDS * 1000L * 3L // cover drift window
    private const val REPLAY_PREF_KEY = "rfc6238_totp_consumed_v1"
    private const val LOCKOUT_PREF_KEY = "rfc6238_totp_lockout_v1"
    private const val MAX_FAILED_ATTEMPTS = 5
    private const val LOCKOUT_DURATION_MS = 300_000L // 5 minutes
    private val KNOWN_PLACEHOLDER_SECRETS = setOf("JBSWY3DPEHPK3PXP", "WCI2026TOTP")

    /** True for shipped/example secrets that are permanently revoked and must be re-enrolled. */
    fun isKnownPlaceholderSecret(secret: String): Boolean =
        secret.trim().uppercase() in KNOWN_PLACEHOLDER_SECRETS
    private data class LockoutState(val failures: Int, val lockedUntilMs: Long)
    private val lockoutStates = java.util.concurrent.ConcurrentHashMap<String, LockoutState>()
    private val replayLock = Any()
    @Volatile
    private var lastContextRef: Context? = null

    fun generateBase32Secret(byteLength: Int = 20): String {
        val randomBytes = ByteArray(byteLength).also { SecureRandom().nextBytes(it) }
        val output = StringBuilder()
        var buffer = 0
        var bitsLeft = 0
        for (b in randomBytes) {
            buffer = (buffer shl 8) or (b.toInt() and 0xFF)
            bitsLeft += 8
            while (bitsLeft >= 5) {
                val index = (buffer shr (bitsLeft - 5)) and 0x1F
                output.append(BASE32_ALPHABET[index])
                bitsLeft -= 5
            }
        }
        if (bitsLeft > 0) {
            val index = (buffer shl (5 - bitsLeft)) and 0x1F
            output.append(BASE32_ALPHABET[index])
        }
        return output.toString()
    }

    fun verifyCode(
        base32Secret: String,
        userCode: String,
        nowEpochMillis: Long = System.currentTimeMillis(),
        window: LongRange = -1L..1L,
        algorithm: MacAlgorithm = MacAlgorithm.HMAC_SHA1,
        rejectReplay: Boolean = true,
        context: Context? = null
    ): Boolean {
        val normalizedSecret = base32Secret.trim().uppercase()
        if (normalizedSecret in KNOWN_PLACEHOLDER_SECRETS) return false
        val cleanCode = userCode.trim()
        if (cleanCode.length != CODE_DIGITS || !cleanCode.all { it.isDigit() }) return false
        val secretBytes = decodeBase32(normalizedSecret)
        if (secretBytes.isEmpty()) return false

        try {
            val secretFingerprint = sha256Hex(secretBytes)
            synchronized(replayLock) {
                if (context != null) {
                    loadPersistedLockout(context).forEach { (k, v) -> lockoutStates.putIfAbsent(k, v) }
                }
                val currentLock = lockoutStates[secretFingerprint]
                if (currentLock != null && nowEpochMillis < currentLock.lockedUntilMs) {
                    return false
                }
            }

            val currentCounter = (nowEpochMillis / 1000L) / TIME_STEP_SECONDS
            val userCodeBytes = cleanCode.toByteArray(Charsets.UTF_8)

            // find matching counter for replay keying
            var matchedCounter: Long? = null
            for (offset in window) {
                val candidate = generateHotp(secretBytes, currentCounter + offset, CODE_DIGITS, algorithm)
                if (MessageDigest.isEqual(candidate.toByteArray(Charsets.UTF_8), userCodeBytes)) {
                    matchedCounter = currentCounter + offset
                    break
                }
            }
            if (matchedCounter == null) {
                synchronized(replayLock) {
                    val prev = lockoutStates[secretFingerprint]
                    val activePrev = if (prev != null && prev.lockedUntilMs > 0L && nowEpochMillis >= prev.lockedUntilMs) null else prev
                    val nextFailures = (activePrev?.failures ?: 0) + 1
                    val lockedUntil = if (nextFailures >= MAX_FAILED_ATTEMPTS) nowEpochMillis + LOCKOUT_DURATION_MS else 0L
                    lockoutStates[secretFingerprint] = LockoutState(nextFailures, lockedUntil)
                    if (context != null) savePersistedLockout(context)
                }
                return false
            }

            synchronized(replayLock) {
                if (rejectReplay) {
                    val replayKey = "$secretFingerprint|$matchedCounter|$cleanCode"
                    val cutoff = nowEpochMillis - REPLAY_TTL_MS
                    if (context != null) {
                        lastContextRef = context.applicationContext ?: context
                        val persisted = loadPersistedReplay(context)
                        for ((k, v) in persisted) usedCodes.putIfAbsent(k, v)
                    }
                    pruneExpiredReplay(cutoff)
                    val prev = usedCodes.putIfAbsent(replayKey, nowEpochMillis)
                    if (prev != null) {
                        return false // REPLAYED CODE - reject
                    }
                    if (context != null) savePersistedReplay(context)
                }
                if (lockoutStates.remove(secretFingerprint) != null && context != null) {
                    savePersistedLockout(context)
                }
            }
            return true
        } finally {
            java.util.Arrays.fill(secretBytes, 0.toByte())
        }
    }

    fun generateCurrentCode(
        base32Secret: String,
        nowEpochMillis: Long = System.currentTimeMillis(),
        algorithm: MacAlgorithm = MacAlgorithm.HMAC_SHA1
    ): String {
        val secretBytes = decodeBase32(base32Secret)
        if (secretBytes.isEmpty()) return ""
        return try {
            val currentCounter = (nowEpochMillis / 1000L) / TIME_STEP_SECONDS
            generateHotp(secretBytes, currentCounter, CODE_DIGITS, algorithm)
        } finally {
            java.util.Arrays.fill(secretBytes, 0.toByte())
        }
    }

    private fun generateHotp(secret: ByteArray, counter: Long, digits: Int, algorithm: MacAlgorithm): String {
        val counterBytes = ByteBuffer.allocate(8).putLong(counter).array()
        val mac = Mac.getInstance(algorithm.macName)
        mac.init(SecretKeySpec(secret, algorithm.macName))
        val hash = mac.doFinal(counterBytes)

        val offset = hash[hash.size - 1].toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)

        val otp = binary % 10.0.pow(digits).toInt()
        return otp.toString().padStart(digits, '0')
    }

    private fun sha256Hex(data: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(data)
        return digest.joinToString("") { "%02x".format(it) }
    }

    /** Resets replay and lockout caches (for tests). */
    fun clearReplayCacheForTests(context: Context? = null) {
        synchronized(replayLock) {
            usedCodes.clear()
            lockoutStates.clear()
            (context?.applicationContext ?: context ?: lastContextRef)?.let { ctx ->
                runCatching {
                    HardwareKeystoreVault.openEncryptedPreferences(ctx)
                        .edit()
                        .remove(REPLAY_PREF_KEY)
                        .remove(LOCKOUT_PREF_KEY)
                        .commit()
                }
            }
        }
    }

    private fun pruneExpiredReplay(cutoffEpochMs: Long) {
        val it = usedCodes.entries.iterator()
        while (it.hasNext()) {
            if (it.next().value < cutoffEpochMs) it.remove()
        }
    }

    /** Serializes map as `key\tvalue` rows separated by `\n`. Keys never contain `\t`/`\n`. */
    private fun serializeReplay(map: Map<String, Long>): String =
        map.entries.joinToString("\n") { "${it.key}\t${it.value}" }

    private fun parseReplay(raw: String?): Map<String, Long> {
        if (raw.isNullOrEmpty()) return emptyMap()
        val out = HashMap<String, Long>()
        for (line in raw.split('\n')) {
            if (line.isEmpty()) continue
            val tab = line.lastIndexOf('\t')
            if (tab <= 0) continue
            val value = line.substring(tab + 1).toLongOrNull() ?: continue
            out[line.substring(0, tab)] = value
        }
        return out
    }

    private fun replayPrefs(context: Context): android.content.SharedPreferences =
        HardwareKeystoreVault.openEncryptedPreferences(context.applicationContext ?: context)

    /** Loads persisted consumed codes from encrypted local storage. */
    private fun loadPersistedReplay(context: Context): Map<String, Long> = runCatching {
        parseReplay(replayPrefs(context).getString(REPLAY_PREF_KEY, null))
    }.getOrDefault(emptyMap())

    /** Persists current consumed codes + timestamps in encrypted local storage. */
    private fun savePersistedReplay(context: Context) {
        runCatching {
            replayPrefs(context).edit()
                .putString(REPLAY_PREF_KEY, serializeReplay(usedCodes))
                .commit()
        }
    }

    private fun loadPersistedLockout(context: Context): Map<String, LockoutState> = runCatching {
        val raw = replayPrefs(context).getString(LOCKOUT_PREF_KEY, null) ?: return@runCatching emptyMap()
        val out = HashMap<String, LockoutState>()
        for (line in raw.split('\n')) {
            if (line.isEmpty()) continue
            val parts = line.split('\t')
            if (parts.size != 3) continue
            val failures = parts[1].toIntOrNull() ?: continue
            val lockedUntil = parts[2].toLongOrNull() ?: continue
            out[parts[0]] = LockoutState(failures, lockedUntil)
        }
        out
    }.getOrDefault(emptyMap())

    private fun savePersistedLockout(context: Context) {
        runCatching {
            val serialized = lockoutStates.entries.joinToString("\n") {
                "${it.key}\t${it.value.failures}\t${it.value.lockedUntilMs}"
            }
            replayPrefs(context).edit()
                .putString(LOCKOUT_PREF_KEY, serialized)
                .commit()
        }
    }

    private fun decodeBase32(input: String): ByteArray {
        // RFC 4648: tolerate only human formatting (whitespace/dashes/padding); reject anything
        // else instead of silently dropping characters and weakening the secret.
        val clean = input.uppercase()
            .filterNot { it.isWhitespace() || it == '-' }
            .trimEnd('=')
        if (clean.isEmpty()) return ByteArray(0)
        if (clean.any { it !in BASE32_ALPHABET }) return ByteArray(0)
        val output = ArrayList<Byte>(clean.length * 5 / 8)
        var buffer = 0
        var bitsLeft = 0
        for (ch in clean) {
            val value = BASE32_ALPHABET.indexOf(ch)
            if (value < 0) continue
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                output.add(((buffer shr (bitsLeft - 8)) and 0xFF).toByte())
                bitsLeft -= 8
            }
        }
        return output.toByteArray()
    }
}
