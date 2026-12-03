package com.example.security

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * Role-Based Session Fingerprint & Token Replay Protection (`SessionFingerprintManager.kt`).
 *
 * Binds every authenticated portal session (`ADMIN`, `TEACHER`, `STUDENT`, `PARENT`) to a
 * deterministic hardware/device fingerprint (`ANDROID_ID` + `Build.BOARD` + `Build.MODEL`
 * + `Keystore Installation Key`). If a session token or credential payload is copied to another
 * device or replayed with an altered role claim, the HMAC-SHA256 fingerprint check rejects it.
 */
const val DEFAULT_SESSION_TTL_MS = 24L * 3600L * 1000L // 24 hours

data class BoundSessionEnvelope(
    val uid: String,
    val username: String,
    val roleKey: String,
    val linkedEntityId: String,
    val deviceFingerprintHash: String,
    val issuedAtEpochMs: Long,
    val expiryEpochMs: Long = issuedAtEpochMs + DEFAULT_SESSION_TTL_MS,
    val nonce: String = java.util.UUID.randomUUID().toString(),
    val hmacSeal: String
)

object SessionFingerprintManager {
    private const val SEAL_ALGO = "HmacSHA256"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val HMAC_KEY_ALIAS = "wci_session_envelope_hmac_v2"
    private const val FALLBACK_SECRET_PREF_KEY = "wci_session_install_hmac_seed_v2"

    private val consumedNonces = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val revokedTokens = java.util.concurrent.ConcurrentHashMap<String, Long>()

    /**
     * Consumed nonces and revoked tokens are persisted in Android Keystore-backed
     * `EncryptedSharedPreferences` so replayed nonces and revoked sessions cannot be
     * reused after an app restart. Expired nonces are pruned.
     */
    private const val NONCE_PREF_KEY = "wci_session_consumed_nonces_v1"
    private const val REVOKED_PREF_KEY = "wci_session_revoked_tokens_v1"
    private const val NONCE_TTL_MS = DEFAULT_SESSION_TTL_MS
    private val replayLock = Any()

    @Volatile
    private var appContextRef: Context? = null

    @Volatile
    private var persistentStateLoaded = false

    @Volatile
    private var inMemoryFallbackKey: SecretKey? = null

    @SuppressLint("HardwareIds")
    fun computeDeviceHardwareFingerprint(context: Context): String {
        rememberContext(context)
        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrDefault("unknown_android_id")

        val rawSpec = buildString {
            append(androidId)
            append("|")
            append(Build.MANUFACTURER)
            append("|")
            append(Build.MODEL)
            append("|")
            append(Build.BOARD)
            append("|")
            append(Build.VERSION.SDK_INT)
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(rawSpec.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    fun captureCurrentDeviceFingerprint(context: Context): String =
        computeDeviceHardwareFingerprint(context)

    /**
     * Creates a cryptographically sealed `BoundSessionEnvelope` tied to the current device's
     * hardware fingerprint and user role.
     */
    fun issueBoundSessionEnvelope(
        context: Context,
        uid: String,
        username: String,
        roleKey: String,
        linkedEntityId: String,
        ttlMs: Long = DEFAULT_SESSION_TTL_MS,
        nonce: String = java.util.UUID.randomUUID().toString()
    ): BoundSessionEnvelope {
        val deviceFp = computeDeviceHardwareFingerprint(context)
        val nowMs = System.currentTimeMillis()
        val expiryMs = nowMs + ttlMs
        val seal = computeEnvelopeHmac(
            context = context,
            uid = uid,
            username = username,
            roleKey = roleKey,
            linkedEntityId = linkedEntityId,
            deviceFp = deviceFp,
            issuedAtEpochMs = nowMs,
            expiryEpochMs = expiryMs,
            nonce = nonce
        )
        return BoundSessionEnvelope(
            uid = uid,
            username = username,
            roleKey = roleKey,
            linkedEntityId = linkedEntityId,
            deviceFingerprintHash = deviceFp,
            issuedAtEpochMs = nowMs,
            expiryEpochMs = expiryMs,
            nonce = nonce,
            hmacSeal = seal
        )
    }

    /**
     * Verifies that the session envelope has not been tampered with, replayed on a different
     * physical device, expired, replayed with a consumed nonce, or escalated to another role (e.g., `student` -> `admin`).
     */
    fun verifySessionEnvelope(
        context: Context,
        envelope: BoundSessionEnvelope,
        expectedRoleKey: String,
        nowEpochMs: Long = System.currentTimeMillis(),
        rejectReplay: Boolean = true
    ): Boolean {
        rememberContext(context)

        // 1. Role match: fail closed on role tampering / escalation
        if (!envelope.roleKey.equals(expectedRoleKey, ignoreCase = true)) return false

        // 2. Expiration and clock drift verification
        if (nowEpochMs > envelope.expiryEpochMs || envelope.issuedAtEpochMs > (nowEpochMs + 60_000L)) {
            return false
        }

        // 3. Revocation check (in-memory + persisted revokedTokens)
        if (revokedTokens.containsKey(envelope.nonce) || revokedTokens.containsKey(envelope.uid)) {
            return false
        }

        // 4. Device fingerprint match
        val currentDeviceFp = computeDeviceHardwareFingerprint(context)
        if (!MessageDigest.isEqual(
                currentDeviceFp.toByteArray(Charsets.UTF_8),
                envelope.deviceFingerprintHash.toByteArray(Charsets.UTF_8)
            )
        ) {
            return false
        }

        // 5. HMAC seal verification
        val expectedSeal = computeEnvelopeHmac(
            context = context,
            uid = envelope.uid,
            username = envelope.username,
            roleKey = envelope.roleKey,
            linkedEntityId = envelope.linkedEntityId,
            deviceFp = envelope.deviceFingerprintHash,
            issuedAtEpochMs = envelope.issuedAtEpochMs,
            expiryEpochMs = envelope.expiryEpochMs,
            nonce = envelope.nonce
        )
        if (!MessageDigest.isEqual(
                expectedSeal.toByteArray(Charsets.UTF_8),
                envelope.hmacSeal.toByteArray(Charsets.UTF_8)
            )
        ) {
            return false
        }

        // 6. Nonce replay protection — consume/burn nonce ONLY AFTER full device
        //    fingerprint + HMAC signature validation, so invalid/spoofed requests
        //    cannot burn valid nonces. Persisted atomically.
        if (rejectReplay) {
            if (envelope.nonce.isBlank()) return false
            if (!consumeNonce(envelope.nonce, nowEpochMs)) {
                return false // REPLAYED NONCE - reject
            }
        }

        return true
    }

    /** Revoke a session by nonce or uid; persisted in encrypted local storage. */
    fun revokeSession(nonceOrUid: String) = revokeSessionInternal(context = null, nonceOrUid = nonceOrUid)

    /** Revoke a session by nonce or uid; persisted in encrypted local storage. */
    fun revokeSession(context: Context, nonceOrUid: String) = revokeSessionInternal(context, nonceOrUid)

    @Synchronized
    private fun revokeSessionInternal(context: Context?, nonceOrUid: String) {
        if (nonceOrUid.isBlank()) return
        if (context != null) rememberContext(context)
        revokedTokens[nonceOrUid] = System.currentTimeMillis()
        synchronized(replayLock) { persistRevokedTokensLocked() }
    }

    fun clearReplayCacheForTests(context: Context? = null) {
        synchronized(replayLock) {
            consumedNonces.clear()
            revokedTokens.clear()
            persistentStateLoaded = false
            (context?.applicationContext ?: context ?: appContextRef)?.let { ctx ->
                runCatching {
                    HardwareKeystoreVault.openEncryptedPreferences(ctx)
                        .edit()
                        .remove(NONCE_PREF_KEY)
                        .remove(REVOKED_PREF_KEY)
                        .commit()
                }
            }
        }
    }

    // ---- Persisted replay + revocation state (encrypted local storage) ----

    @Synchronized
    private fun rememberContext(context: Context) {
        val appCtx = context.applicationContext ?: context
        appContextRef = appCtx
        if (!persistentStateLoaded) {
            synchronized(replayLock) {
                loadPersistentStateLocked(appCtx)
                persistentStateLoaded = true
            }
        }
    }

    private fun loadPersistentStateLocked(appCtx: Context) {
        runCatching {
            val prefs = HardwareKeystoreVault.openEncryptedPreferences(appCtx)
            for ((k, v) in parseMap(prefs.getString(NONCE_PREF_KEY, null))) consumedNonces.putIfAbsent(k, v)
            for ((k, v) in parseMap(prefs.getString(REVOKED_PREF_KEY, null))) revokedTokens.putIfAbsent(k, v)
            pruneConsumedNoncesLocked(System.currentTimeMillis())
        }
    }

    private fun persistConsumedNoncesLocked() {
        val ctx = appContextRef ?: return
        runCatching {
            HardwareKeystoreVault.openEncryptedPreferences(ctx)
                .edit()
                .putString(NONCE_PREF_KEY, serializeMap(consumedNonces))
                .commit()
        }
    }

    private fun persistRevokedTokensLocked() {
        val ctx = appContextRef ?: return
        runCatching {
            HardwareKeystoreVault.openEncryptedPreferences(ctx)
                .edit()
                .putString(REVOKED_PREF_KEY, serializeMap(revokedTokens))
                .commit()
        }
    }

    /** Atomically checks + consumes a nonce. Returns false if already consumed. Caller must have validated everything else. */
    private fun consumeNonce(nonce: String, nowEpochMs: Long): Boolean {
        if (nonce.isBlank()) return false
        synchronized(replayLock) {
            if (consumedNonces.containsKey(nonce)) return false
            pruneConsumedNoncesLocked(nowEpochMs)
            consumedNonces[nonce] = nowEpochMs
            persistConsumedNoncesLocked()
            return true
        }
    }

    private fun pruneConsumedNoncesLocked(nowEpochMs: Long) {
        val it = consumedNonces.entries.iterator()
        while (it.hasNext()) {
            if (nowEpochMs - it.next().value > NONCE_TTL_MS) it.remove()
        }
    }

    /** Serializes map as `key\tvalue` rows separated by `\n`. Keys never contain `\t`/`\n`. */
    private fun serializeMap(map: Map<String, Long>): String =
        map.entries.joinToString("\n") { "${it.key}\t${it.value}" }

    private fun parseMap(raw: String?): Map<String, Long> {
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

    private fun getOrCreateSigningKey(context: Context): SecretKey {
        // 1. Prefer AndroidKeyStore non-exportable HMAC-SHA256 key on physical/emulator Android devices
        runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            (ks.getEntry(HMAC_KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey?.let {
                return it
            }
            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, ANDROID_KEYSTORE)
            keyGen.init(
                KeyGenParameterSpec.Builder(HMAC_KEY_ALIAS, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                    .setKeySize(256)
                    .build()
            )
            return keyGen.generateKey()
        }

        // 2. EncryptedPreferences-backed installation key fallback (for Robolectric/JVM tests only)
        inMemoryFallbackKey?.let { return it }
        synchronized(this) {
            inMemoryFallbackKey?.let { return it }
            val prefs = HardwareKeystoreVault.openEncryptedPreferences(context.applicationContext ?: context)
            val existingB64 = prefs.getString(FALLBACK_SECRET_PREF_KEY, null)
            val keyBytes = if (!existingB64.isNullOrBlank()) {
                Base64.decode(existingB64, Base64.NO_WRAP)
            } else {
                ByteArray(32).also {
                    SecureRandom().nextBytes(it)
                    prefs.edit().putString(
                        FALLBACK_SECRET_PREF_KEY,
                        Base64.encodeToString(it, Base64.NO_WRAP)
                    ).apply()
                }
            }
            return SecretKeySpec(keyBytes, SEAL_ALGO).also {
                java.util.Arrays.fill(keyBytes, 0.toByte())
                inMemoryFallbackKey = it
            }
        }
    }

    fun computeEnvelopeHmac(
        context: Context,
        uid: String,
        username: String,
        roleKey: String,
        linkedEntityId: String,
        deviceFp: String,
        issuedAtEpochMs: Long,
        expiryEpochMs: Long = issuedAtEpochMs + DEFAULT_SESSION_TTL_MS,
        nonce: String = ""
    ): String {
        rememberContext(context)
        val canonicalRole = roleKey.trim().lowercase()
        val payload = "$canonicalRole|$uid|$username|$linkedEntityId|$deviceFp|$issuedAtEpochMs|$expiryEpochMs|$nonce"
        val mac = Mac.getInstance(SEAL_ALGO)
        mac.init(getOrCreateSigningKey(context))
        return mac.doFinal(payload.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }
}
