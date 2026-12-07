package com.waqar.institute.security

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.data.firestore.InstituteRepository
import com.example.ota.OtaDynamicManager
import com.example.security.SessionFingerprintManager
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.Source
import com.waqar.institute.updater.GitHubOtaUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Layer 4 — Central Remote Kill-Switch & 1-Tap Compromised Device Revocation Guard
 * (`DeviceRevocationGuard.kt`).
 *
 * Enforces two non-dismissible security lockdown conditions on app startup and `ON_RESUME`:
 * 1. **Force Update Kill-Switch**: Compares `BuildConfig.VERSION_CODE` against Firebase Remote Config
 *    `min_supported_version_code`. Outdated/vulnerable APKs are locked behind a Force Update screen
 *    pointing directly to `GitHubOtaUpdater`.
 * 2. **Compromised Device Revocation**: Queries Cloud Firestore `/revoked_devices/{deviceFingerprint}`
 *    for `revoked == true`. Revoked devices are immediately signed out and locked out.
 */
object DeviceRevocationGuard {

    private const val TAG = "DeviceRevocationGuard"

    sealed class DeviceLockdownState {
        data object Allowed : DeviceLockdownState()

        data class ForceUpdateRequired(
            val currentVersionCode: Int,
            val minSupportedVersionCode: Long,
            val latestReleaseInfo: GitHubOtaUpdater.GitHubReleaseInfo? = null
        ) : DeviceLockdownState()

        data class DeviceRevoked(
            val deviceFingerprint: String,
            val reason: String,
            val revokedAtMs: Long = 0L
        ) : DeviceLockdownState()

        /**
         * FAIL-CLOSED / restricted state: revocation cannot be verified because the
         * device fingerprint is missing OR the revocation lookup failed / timed out.
         * NOT `Allowed`. Sensitive actions should be restricted.
         */
        data class RevocationUnverified(
            val reason: String,
            val deviceFingerprint: String = ""
        ) : DeviceLockdownState()
    }

    data class RevokedDeviceEntry(
        val deviceFingerprint: String,
        val revoked: Boolean,
        val reason: String,
        val revokedByUid: String,
        val updatedAtMs: Long
    )

    private val _lockdownState = MutableStateFlow<DeviceLockdownState>(DeviceLockdownState.Allowed)
    val lockdownState: StateFlow<DeviceLockdownState> = _lockdownState.asStateFlow()

    /**
     * Pure version comparator for Force-Update kill-switch checks and deterministic unit testing.
     */
    fun isForceUpdateRequired(
        currentVersionCode: Int,
        minSupportedVersionCode: Long
    ): Boolean = minSupportedVersionCode > 0L && currentVersionCode.toLong() < minSupportedVersionCode

    /**
     * Pure revocation document evaluator for deterministic unit testing.
     */
    fun evaluateRevocationDocument(
        deviceFingerprint: String,
        revoked: Boolean,
        reason: String?,
        revokedAtMs: Long = 0L
    ): DeviceLockdownState {
        return if (revoked) {
            DeviceLockdownState.DeviceRevoked(
                deviceFingerprint = deviceFingerprint,
                reason = reason?.takeIf { it.isNotBlank() }
                    ?: "This device has been revoked by the Institute Administrator.",
                revokedAtMs = revokedAtMs
            )
        } else {
            DeviceLockdownState.Allowed
        }
    }

    /**
     * Only CONFIRMED device revocations (`DeviceRevoked`) trigger `RevokedDeviceLockdownScreen` and
     * secret purging. Transient network timeouts/offline errors (`RevocationUnverified`) allow
     * offline-first portal use while background re-verification runs silently.
     */
    fun shouldShowRevocationLockdown(state: DeviceLockdownState): Boolean =
        state is DeviceLockdownState.DeviceRevoked

    private const val ALLOWED_RECHECK_COOLDOWN_MS = 30_000L
    private const val BACKGROUND_RETRY_DELAY_MS = 15_000L
    private const val PREF_KEY_DEVICE_REVOKED = "wci_device_revoked_persisted_v1"
    private const val PREF_KEY_DEVICE_REVOKED_REASON = "wci_device_revoked_reason_v1"
    private const val PREF_KEY_DEVICE_REVOKED_AT_MS = "wci_device_revoked_at_ms_v1"
    private const val PREF_KEY_DEVICE_REVOKED_FP = "wci_device_revoked_fp_v1"

    private val evaluateMutex = Mutex()
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var backgroundRetryJob: Job? = null

    @Volatile
    private var lastAllowedCheckEpochMs: Long = 0L

    private fun isNetworkAvailable(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return@runCatching true
        val net = cm.activeNetwork ?: return@runCatching false
        val caps = cm.getNetworkCapabilities(net) ?: return@runCatching false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(true)

    private fun scheduleSilentBackgroundReverification(context: Context) {
        val appCtx = context.applicationContext ?: context
        if (backgroundRetryJob?.isActive == true) return
        backgroundRetryJob = backgroundScope.launch {
            // Bounded backoff while the revocation state stays unverified: 15s, 30s, 45s,
            // 60s, 75s (~3.75 min total), stopping as soon as a check resolves Allowed or
            // a confirmed revocation.
            var attempt = 0
            while (attempt < 5 &&
                _lockdownState.value is DeviceLockdownState.RevocationUnverified
            ) {
                attempt++
                delay(BACKGROUND_RETRY_DELAY_MS * attempt)
                if (isNetworkAvailable(appCtx) && FirebaseAuth.getInstance().currentUser != null) {
                    runCatching { evaluateStartupAndResume(appCtx) }
                }
            }
        }
    }

    private fun readPersistedRevocation(context: Context): DeviceLockdownState.DeviceRevoked? {
        return runCatching {
            val prefs = com.example.security.HardwareKeystoreVault.openEncryptedPreferences(context.applicationContext ?: context)
            if (!prefs.getBoolean(PREF_KEY_DEVICE_REVOKED, false)) return@runCatching null
            DeviceLockdownState.DeviceRevoked(
                deviceFingerprint = prefs.getString(PREF_KEY_DEVICE_REVOKED_FP, "").orEmpty(),
                reason = prefs.getString(PREF_KEY_DEVICE_REVOKED_REASON, null)
                    ?: "This device has been revoked by the Institute Administrator.",
                revokedAtMs = prefs.getLong(PREF_KEY_DEVICE_REVOKED_AT_MS, 0L)
            )
        }.getOrNull()
    }

    private fun persistRevocation(context: Context, state: DeviceLockdownState.DeviceRevoked) {
        runCatching {
            com.example.security.HardwareKeystoreVault.openEncryptedPreferences(context.applicationContext ?: context)
                .edit()
                .putBoolean(PREF_KEY_DEVICE_REVOKED, true)
                .putString(PREF_KEY_DEVICE_REVOKED_FP, state.deviceFingerprint)
                .putString(PREF_KEY_DEVICE_REVOKED_REASON, state.reason)
                .putLong(PREF_KEY_DEVICE_REVOKED_AT_MS, state.revokedAtMs)
                .commit()
        }
    }

    /**
     * Removes locally cached authority material after a device revocation:
     * the Keystore-backed Admin credential vault and the sealed hardware session token.
     */
    private fun purgeLocalSecretsOnRevocation(context: Context) {
        val appCtx = context.applicationContext ?: context
        runCatching {
            val purged = com.example.security.AdminEncryptedCredentialStore
                .purgeAdminCredentialsOnRevocation(appCtx)
            if (!purged) Log.w(TAG, "Admin credential purge was not persisted")
        }.onFailure { err ->
            Log.w(TAG, "Admin credential purge failed: ${err.localizedMessage}")
        }
        runCatching {
            com.example.security.HardwareKeystoreVault.clearHardwareSessionToken(appCtx)
        }.onFailure { err ->
            Log.w(TAG, "Hardware session token clear failed: ${err.localizedMessage}")
        }
    }

    /**
     * Runs both Remote Config `min_supported_version_code` check and Firestore `/revoked_devices/{fp}`
     * check. Safe to call on app launch and `ON_RESUME`.
     */
    suspend fun evaluateStartupAndResume(context: Context): DeviceLockdownState = withContext(Dispatchers.IO) {
        val isRobolectric = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        if (isRobolectric) {
            return@withContext _lockdownState.value
        }

        val appCtx = context.applicationContext ?: context
        evaluateMutex.withLock {
            readPersistedRevocation(appCtx)?.let { persistedRevoked ->
                runCatching { FirebaseAuth.getInstance().signOut() }
                runCatching { com.waqar.institute.session.SessionManager.clearLocalSession(appCtx) }
                runCatching { MemoryScrubberManager.scrubAllRegisteredBuffers() }
                purgeLocalSecretsOnRevocation(appCtx)
                _lockdownState.value = persistedRevoked
                return@withLock persistedRevoked
            }

            val nowMs = System.currentTimeMillis()
            if (_lockdownState.value is DeviceLockdownState.Allowed &&
                lastAllowedCheckEpochMs > 0L &&
                (nowMs - lastAllowedCheckEpochMs) < ALLOWED_RECHECK_COOLDOWN_MS
            ) {
                return@withLock DeviceLockdownState.Allowed
            }

            // 1. Remote Config Force-Update Kill-Switch
            val otaConfig = runCatching {
                withTimeoutOrNull(4_000L) { OtaDynamicManager.initializeAndFetchOtaConfig() }
            }.getOrNull()

            if (otaConfig != null && isForceUpdateRequired(BuildConfig.VERSION_CODE, otaConfig.minSupportedVersionCode)) {
                val latestRelease = runCatching { GitHubOtaUpdater.checkForUpdate() }.getOrNull()
                val forceState = DeviceLockdownState.ForceUpdateRequired(
                    currentVersionCode = BuildConfig.VERSION_CODE,
                    minSupportedVersionCode = otaConfig.minSupportedVersionCode,
                    latestReleaseInfo = latestRelease
                )
                _lockdownState.value = forceState
                return@withLock forceState
            }

            // 2. Cloud Firestore Compromised Device Revocation Check (when authenticated)
            val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
            val deviceFp = runCatching {
                SessionFingerprintManager.captureCurrentDeviceFingerprint(appCtx)
            }.getOrDefault("")

            if (deviceFp.isBlank()) {
                Log.w(TAG, "Device fingerprint unavailable; deferring revocation verification.")
                val unverified = DeviceLockdownState.RevocationUnverified(
                    reason = "Device fingerprint unavailable; device revocation check deferred.",
                    deviceFingerprint = ""
                )
                _lockdownState.value = unverified
                return@withLock unverified
            }

            if (currentUser != null) {
                val safeFp = deviceFp.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(120)
                val docRef = InstituteRepository.getConfiguredFirestore(appCtx)
                    .collection("revoked_devices")
                    .document(safeFp)
                // Strictly separate CONFIRMED revocation (`revoked == true`) from transient network timeout/offline.
                val lookup: RevocationLookup = try {
                    withTimeoutOrNull(5_000L) {
                        val snap = docRef.get(Source.SERVER).await()
                        if (snap.exists() && snap.getBoolean("revoked") == true) {
                            val reason = snap.getString("reason")
                                ?: "Device access was revoked by the Institute Administrator."
                            val updatedMs = snap.getLong("updatedAtMs") ?: System.currentTimeMillis()
                            RevocationLookup.Revoked(
                                deviceFingerprint = safeFp,
                                reason = reason,
                                revokedAtMs = updatedMs
                            )
                        } else {
                            RevocationLookup.NotRevoked
                        }
                    } ?: run {
                        // Server timed out; check local Firestore cache for a confirmed revocation before deferring.
                        val cachedSnap = runCatching {
                            withTimeoutOrNull(500L) { docRef.get(Source.CACHE).await() }
                        }.getOrNull()
                        if (cachedSnap != null && cachedSnap.exists() && cachedSnap.getBoolean("revoked") == true) {
                            RevocationLookup.Revoked(
                                deviceFingerprint = safeFp,
                                reason = cachedSnap.getString("reason")
                                    ?: "Device access was revoked by the Institute Administrator.",
                                revokedAtMs = cachedSnap.getLong("updatedAtMs") ?: System.currentTimeMillis()
                            )
                        } else {
                            RevocationLookup.Unavailable("Revocation lookup timed out.")
                        }
                    }
                } catch (err: Throwable) {
                    Log.w(TAG, "Revocation lookup transient error: ${err.localizedMessage}")
                    val cachedSnap = runCatching {
                        withTimeoutOrNull(500L) { docRef.get(Source.CACHE).await() }
                    }.getOrNull()
                    if (cachedSnap != null && cachedSnap.exists() && cachedSnap.getBoolean("revoked") == true) {
                        RevocationLookup.Revoked(
                            deviceFingerprint = safeFp,
                            reason = cachedSnap.getString("reason")
                                ?: "Device access was revoked by the Institute Administrator.",
                            revokedAtMs = cachedSnap.getLong("updatedAtMs") ?: System.currentTimeMillis()
                        )
                    } else {
                        RevocationLookup.Unavailable(err.localizedMessage ?: "Revocation lookup failed.")
                    }
                }

                when (lookup) {
                    is RevocationLookup.Revoked -> {
                        val revokedState = DeviceLockdownState.DeviceRevoked(
                            deviceFingerprint = lookup.deviceFingerprint,
                            reason = lookup.reason,
                            revokedAtMs = lookup.revokedAtMs
                        )
                        persistRevocation(appCtx, revokedState)
                        runCatching { FirebaseAuth.getInstance().signOut() }
                        runCatching { com.waqar.institute.session.SessionManager.clearLocalSession(appCtx) }
                        runCatching { MemoryScrubberManager.scrubAllRegisteredBuffers() }
                        purgeLocalSecretsOnRevocation(appCtx)
                        _lockdownState.value = revokedState
                        return@withLock revokedState
                    }
                    is RevocationLookup.Unavailable -> {
                        // Transient offline/timeout: NEVER lock out or wipe Admin credentials; log and retry quietly.
                        Log.w(TAG, "Deferring revocation verification (transient): ${lookup.reason}")
                        val deferred = DeviceLockdownState.RevocationUnverified(
                            reason = "Revocation check deferred: ${lookup.reason}",
                            deviceFingerprint = safeFp
                        )
                        _lockdownState.value = deferred
                        scheduleSilentBackgroundReverification(appCtx)
                        return@withLock deferred
                    }
                    RevocationLookup.NotRevoked -> {
                        backgroundRetryJob?.cancel()
                    }
                }
            }

            lastAllowedCheckEpochMs = System.currentTimeMillis()
            _lockdownState.value = DeviceLockdownState.Allowed
            DeviceLockdownState.Allowed
        }
    }

    private sealed class RevocationLookup {
        data class Revoked(
            val deviceFingerprint: String,
            val reason: String,
            val revokedAtMs: Long
        ) : RevocationLookup()
        data object NotRevoked : RevocationLookup()
        data class Unavailable(val reason: String) : RevocationLookup()
    }

    /**
     * Admin 1-Tap Compromised Device Revocation: writes `/revoked_devices/{deviceFp}` with `revoked = true`.
     */
    suspend fun revokeDevice(
        deviceFingerprint: String,
        reason: String,
        adminUid: String
    ): Result<RevokedDeviceEntry> = withContext(Dispatchers.IO) {
        runCatching {
            val safeFp = deviceFingerprint.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_").take(120)
            require(safeFp.length >= 4) { "Invalid device fingerprint." }
            val nowMs = System.currentTimeMillis()
            val entry = RevokedDeviceEntry(
                deviceFingerprint = safeFp,
                revoked = true,
                reason = reason.trim().ifBlank { "Compromised device revoked by Admin" },
                revokedByUid = adminUid.ifBlank { "admin_root" },
                updatedAtMs = nowMs
            )
            val data = mapOf(
                "deviceFingerprint" to entry.deviceFingerprint,
                "revoked" to true,
                "reason" to entry.reason,
                "revokedByUid" to entry.revokedByUid,
                "updatedAtMs" to entry.updatedAtMs,
                "updatedAt" to Timestamp.now()
            )
            InstituteRepository.getConfiguredFirestore()
                .collection("revoked_devices")
                .document(safeFp)
                .set(data)
                .await()
            entry
        }
    }

    /**
     * Admin 1-Tap Device Unrevoke: sets `revoked = false` in `/revoked_devices/{deviceFp}`.
     */
    suspend fun unrevokeDevice(
        deviceFingerprint: String,
        adminUid: String
    ): Result<RevokedDeviceEntry> = withContext(Dispatchers.IO) {
        runCatching {
            val safeFp = deviceFingerprint.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_").take(120)
            require(safeFp.length >= 4) { "Invalid device fingerprint." }
            val nowMs = System.currentTimeMillis()
            val entry = RevokedDeviceEntry(
                deviceFingerprint = safeFp,
                revoked = false,
                reason = "Restored by Admin",
                revokedByUid = adminUid.ifBlank { "admin_root" },
                updatedAtMs = nowMs
            )
            val data = mapOf(
                "deviceFingerprint" to entry.deviceFingerprint,
                "revoked" to false,
                "reason" to entry.reason,
                "revokedByUid" to entry.revokedByUid,
                "updatedAtMs" to entry.updatedAtMs,
                "updatedAt" to Timestamp.now()
            )
            InstituteRepository.getConfiguredFirestore()
                .collection("revoked_devices")
                .document(safeFp)
                .set(data)
                .await()
            entry
        }
    }

    /**
     * Loads the list of currently tracked revoked devices from Firestore (Admin-only).
     */
    suspend fun fetchRevokedDevices(): List<RevokedDeviceEntry> = withContext(Dispatchers.IO) {
        runCatching {
            val snap = InstituteRepository.getConfiguredFirestore()
                .collection("revoked_devices")
                .limit(100)
                .get()
                .await()
            snap.documents.map { doc ->
                RevokedDeviceEntry(
                    deviceFingerprint = doc.getString("deviceFingerprint") ?: doc.id,
                    revoked = doc.getBoolean("revoked") == true,
                    reason = doc.getString("reason").orEmpty(),
                    revokedByUid = doc.getString("revokedByUid").orEmpty(),
                    updatedAtMs = doc.getLong("updatedAtMs") ?: 0L
                )
            }.sortedByDescending { it.updatedAtMs }
        }.getOrDefault(emptyList())
    }

    internal fun resetForTests() {
        backgroundRetryJob?.cancel()
        backgroundRetryJob = null
        lastAllowedCheckEpochMs = 0L
        _lockdownState.value = DeviceLockdownState.Allowed
    }
}
