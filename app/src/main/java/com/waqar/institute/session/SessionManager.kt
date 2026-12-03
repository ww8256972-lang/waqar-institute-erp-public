package com.waqar.institute.session

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.data.firestore.InstituteRepository
import com.example.data.model.PortalRole
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Date
import java.util.UUID

/**
 * Encrypted Single-Device Session Manager & Real-Time Force-Logout Enforcer (`SessionManager.kt`).
 *
 * Tracks active session fields in Cloud Firestore (`activeSessionToken`, `lastActiveTimestamp`,
 * `activeDeviceId`) on both `sessions/single_dev_{username}` and `users/{uid}`:
 * - Generates a unique `activeSessionToken` per login and persists it in EncryptedSharedPreferences.
 * - Runs all Firestore updates and snapshot listeners strictly on `Dispatchers.IO` (never blocking Main).
 * - Immediately forces logout with `"Session expired: Logged in from another device"` if another
 *   device replaces the active session token in Firestore.
 */
object SessionManager {

    private const val TAG = "SessionManager"
    private const val ENCRYPTED_PREFS_NAME = "wci_encrypted_session_store"
    private const val KEY_ACTIVE_TOKEN = "active_session_token"
    private const val KEY_ACTIVE_USER = "active_username"
    private const val KEY_ACTIVE_UID = "active_uid"
    private const val KEY_ACTIVE_DEVICE_ID = "active_device_id"
    private const val KEY_CONFIRMED_SESSION_TOKEN = "confirmed_session_token"
    private const val KEY_CONFIRMED_AT_EPOCH_MS = "confirmed_session_at_epoch_ms"
    private const val KEY_CONFIRMED_AT_ELAPSED_MS = "confirmed_session_at_elapsed_ms"
    private const val OFFLINE_GRACE_PERIOD_MS = 24 * 60 * 60 * 1000L
    const val FORCED_LOGOUT_MESSAGE = "Session expired: Logged in from another device"

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var activeListener: ListenerRegistration? = null

    @Volatile
    private var watchSetupJob: Job? = null

    private val _sessionForceLogoutEvent = MutableStateFlow<String?>(null)
    val sessionForceLogoutEvent: StateFlow<String?> = _sessionForceLogoutEvent.asStateFlow()

    @Volatile
    private var inMemoryToken: String? = null

    @Volatile
    private var inMemoryUsername: String? = null

    @Volatile
    private var sessionContext: Context? = null

    @Volatile
    private var invalidatedSessionToken: String? = null

    private fun openEncryptedPrefs(context: Context): SharedPreferences {
        return com.example.security.HardwareKeystoreVault.openEncryptedPreferences(context)
    }

    fun getLocalSessionToken(context: Context): String {
        sessionContext = context.applicationContext
        inMemoryToken?.takeIf { it.isNotBlank() }?.let { return it }
        return runCatching {
            openEncryptedPrefs(context).getString(KEY_ACTIVE_TOKEN, "").orEmpty()
        }.getOrDefault("").also { if (it.isNotBlank()) inMemoryToken = it }
    }

    private fun saveLocalSession(
        context: Context,
        token: String,
        username: String,
        uid: String,
        deviceId: String
    ) {
        val persisted = openEncryptedPrefs(context).edit()
            .putString(KEY_ACTIVE_TOKEN, token)
            .putString(KEY_ACTIVE_USER, username)
            .putString(KEY_ACTIVE_UID, uid)
            .putString(KEY_ACTIVE_DEVICE_ID, deviceId)
            .commit()
        if (!persisted) {
            throw IllegalStateException("Unable to persist the encrypted local session.")
        }
        inMemoryToken = token
        inMemoryUsername = username
        sessionContext = context.applicationContext
        invalidatedSessionToken = null
    }

    private fun markServerSessionConfirmed(context: Context, token: String) {
        val confirmedAt = System.currentTimeMillis()
        val persisted = runCatching {
            openEncryptedPrefs(context).edit()
                .putString(KEY_CONFIRMED_SESSION_TOKEN, token)
                .putLong(KEY_CONFIRMED_AT_EPOCH_MS, confirmedAt)
                .putLong(KEY_CONFIRMED_AT_ELAPSED_MS, SystemClock.elapsedRealtime())
                .commit()
        }.getOrElse { error ->
            Log.e(TAG, "Unable to persist server-confirmed session state.", error)
            false
        }
        if (!persisted) {
            Log.e(TAG, "Unable to persist server-confirmed session state.")
        }
    }

    fun clearLocalSession(context: Context? = null) {
        stopSessionWatcher()
        val prefsContext = context?.applicationContext ?: sessionContext
        val tokenToInvalidate = inMemoryToken
            ?: prefsContext?.let { getLocalSessionToken(it) }
        invalidatedSessionToken = tokenToInvalidate?.takeIf { it.isNotBlank() }
        inMemoryToken = null
        inMemoryUsername = null
        if (prefsContext != null) {
            val cleared = runCatching {
                openEncryptedPrefs(prefsContext).edit()
                    .remove(KEY_ACTIVE_TOKEN)
                    .remove(KEY_ACTIVE_USER)
                    .remove(KEY_ACTIVE_UID)
                    .remove(KEY_ACTIVE_DEVICE_ID)
                    .remove(KEY_CONFIRMED_SESSION_TOKEN)
                    .remove(KEY_CONFIRMED_AT_EPOCH_MS)
                    .remove(KEY_CONFIRMED_AT_ELAPSED_MS)
                    .commit()
            }.getOrElse { error ->
                Log.e(TAG, "Unable to clear encrypted local session.", error)
                false
            }
            if (cleared) sessionContext = null
            else Log.e(TAG, "Unable to clear encrypted local session.")
        }
    }

    fun clearForceLogoutNotice() {
        _sessionForceLogoutEvent.value = null
    }

    fun stopSessionWatcher() {
        watchSetupJob?.cancel()
        watchSetupJob = null
        activeListener?.remove()
        activeListener = null
    }

    /**
     * Generates a fresh `activeSessionToken`, saves it in encrypted storage, syncs it to
     * Firestore (`sessions/single_dev_{username}` and `users/{uid}`) on `Dispatchers.IO`, and
     * listens in real time for another device overwriting the token.
     */
    fun startEnforcingSession(
        context: Context,
        firestore: FirebaseFirestore,
        username: String,
        uid: String,
        role: PortalRole,
        onForceLogout: (reason: String) -> Unit
    ) {
        val cleanUser = username.trim().lowercase().replace(Regex("[^a-z0-9_\\-.]"), "_")
        if (cleanUser.isBlank()) return

        stopSessionWatcher()
        _sessionForceLogoutEvent.value = null

        val appCtx = context.applicationContext
        val deviceId = ConcurrentSessionManager.resolveHardwareDeviceId(appCtx)
        val newSessionToken = "${UUID.randomUUID()}_${System.currentTimeMillis()}"
        val sessionDocId = "single_dev_$cleanUser"
        val effectiveUid = uid.ifBlank { "cred_$cleanUser" }

        // Save token synchronously to encrypted prefs before network sync
        saveLocalSession(
            context = appCtx,
            token = newSessionToken,
            username = cleanUser,
            uid = effectiveUid,
            deviceId = deviceId
        )

        watchSetupJob = ioScope.launch {
            val loginEpochMs = System.currentTimeMillis()
            val safeNow = Timestamp(Date(loginEpochMs))
            val sessionPayload = mapOf(
                "sessionId" to sessionDocId,
                "uid" to effectiveUid,
                "username" to cleanUser,
                "role" to role.key,
                "deviceName" to "DEV:$deviceId | ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".take(115),
                "platform" to "Android ${android.os.Build.VERSION.RELEASE}",
                "active" to true,
                "activeSessionToken" to newSessionToken,
                "activeDeviceId" to deviceId,
                "lastActiveTimestamp" to safeNow,
                "createdAt" to safeNow
            )

            // 1. Write active session token to Firestore BEFORE attaching listener so we don't race against old token
            runCatching {
                val synced = withTimeoutOrNull(4_000L) {
                    firestore.collection("sessions").document(sessionDocId)
                        .set(sessionPayload, SetOptions.merge())
                        .await()
                    true
                } ?: false
                if (synced) markServerSessionConfirmed(appCtx, newSessionToken)
            }.onFailure { err ->
                Log.w(TAG, "Deferred offline session sync for $cleanUser: ${err.localizedMessage}")
            }

            // Also mirror activeSessionToken onto users/{effectiveUid} if user profile doc exists
            runCatching {
                val userSessionFields = mapOf(
                    "activeSessionToken" to newSessionToken,
                    "activeDeviceId" to deviceId,
                    "lastActiveTimestamp" to safeNow
                )
                withTimeoutOrNull(3_000L) {
                    val userRef = firestore.collection("users").document(effectiveUid)
                    val snap = userRef.get().await()
                    if (snap.exists()) {
                        userRef.set(userSessionFields, SetOptions.merge()).await()
                    }
                }
            }

            // 2. Attach lightweight non-blocking snapshot listener on Dispatchers.IO
            val docRef = firestore.collection("sessions").document(sessionDocId)
            activeListener = docRef.addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "Session watcher offline/transient notice for $cleanUser: ${err.localizedMessage}")
                    return@addSnapshotListener
                }
                if (snap == null || !snap.exists()) return@addSnapshotListener
                // Skip local unconfirmed pending writes or stale offline cache snapshots
                if (snap.metadata.hasPendingWrites() || snap.metadata.isFromCache) return@addSnapshotListener

                val remoteToken = snap.getString("activeSessionToken").orEmpty()
                val isActive = snap.getBoolean("active") ?: true
                val expectedToken = inMemoryToken ?: getLocalSessionToken(appCtx)

                if (remoteToken == expectedToken) {
                    if (expectedToken.isNotBlank()) markServerSessionConfirmed(appCtx, expectedToken)
                    return@addSnapshotListener
                }

                val tokenMismatch =
                    expectedToken.isNotBlank() &&
                    remoteToken.isNotBlank() &&
                    remoteToken != expectedToken

                val revokedByAdmin = !isActive

                if (tokenMismatch || revokedByAdmin) {
                    val reason = if (tokenMismatch) {
                        FORCED_LOGOUT_MESSAGE
                    } else {
                        "Session expired: Your session was revoked by the Institute Administrator."
                    }
                    Log.w(TAG, "Force logout triggered for $cleanUser: $reason")
                    clearLocalSession(appCtx)
                    _sessionForceLogoutEvent.value = reason
                    ioScope.launch(Dispatchers.Main) {
                        onForceLogout(reason)
                    }
                }
            }
        }
    }

    /**
     * Allows a server-confirmed local session offline only for a bounded grace period.
     */
    fun hasValidLocalSession(context: Context?): Boolean {
        if (_sessionForceLogoutEvent.value != null) return false
        if (context == null) return false
        sessionContext = context.applicationContext
        return runCatching {
            val prefs = openEncryptedPrefs(context.applicationContext)
            val token = prefs.getString(KEY_ACTIVE_TOKEN, "").orEmpty()
            val confirmedToken = prefs.getString(KEY_CONFIRMED_SESSION_TOKEN, "").orEmpty()
            val confirmedAt = prefs.getLong(KEY_CONFIRMED_AT_EPOCH_MS, 0L)
            val confirmedElapsed = prefs.getLong(KEY_CONFIRMED_AT_ELAPSED_MS, 0L)
            val now = System.currentTimeMillis()
            val elapsedNow = SystemClock.elapsedRealtime()
            token.isNotBlank() &&
                token != invalidatedSessionToken &&
                token == confirmedToken &&
                confirmedAt > 0L &&
                confirmedElapsed > 0L &&
                now >= confirmedAt &&
                now - confirmedAt <= OFFLINE_GRACE_PERIOD_MS &&
                elapsedNow >= confirmedElapsed &&
                elapsedNow - confirmedElapsed <= OFFLINE_GRACE_PERIOD_MS
        }.getOrElse { error ->
            Log.e(TAG, "Unable to validate encrypted offline session state.", error)
            false
        }
    }
}
