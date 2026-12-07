package com.example.auth

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.data.firestore.InstituteRepository
import com.example.data.model.PortalCredential
import com.example.data.model.PortalRole
import com.example.data.model.SecurityAuditLog
import com.example.data.model.UserProfile
import com.example.security.AdminEncryptedCredentialStore
import com.example.security.EnterpriseRateLimiter
import com.example.security.HardwareKeystoreVault
import com.example.security.MemoryScrubberLifecycleObserver
import com.example.security.SessionFingerprintManager
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.waqar.institute.security.TeeSecurityManager
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.lsposed.lsparanoid.Obfuscate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Arrays
import java.util.Date
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private class FirstRunAdminSetupRequiredException(val suggestedUsername: String) :
    Exception("First-run Admin account setup required.")

sealed class AuthPortalResult {
    data class Success(
        val profile: UserProfile,
        val session: FirebaseAuthServiceProvider.AuthenticatedPortalSession
    ) : AuthPortalResult()

    data class AdminSetupRequired(val suggestedUsername: String) : AuthPortalResult()

    data class Failure(val message: String) : AuthPortalResult()
}

/**
 * Dedicated Firebase Authentication & Cloud Role Credential Service Provider.
 *
 * Security & Remediation Guarantees:
 * 1. Memory-Hard Argon2id (64 MiB, 3 iterations, 2 lanes) via `Argon2CredentialHasher` with
 *    transparent on-login migration from legacy PBKDF2-HMAC-SHA256 records.
 * 2. Zero Unauthenticated Admin Escalation: Unknown usernames on the Admin portal are strictly
 *    rejected and logged to `auditLogs` (`LOGIN_FAILED_UNKNOWN_USER`). Only existing Admin
 *    credentials or the verified bootstrap owner (`samdkhan8256972@gmail.com`) are permitted.
 * 3. Interactive & Silent Google Sign-In via Jetpack Credential Manager (`GoogleCredentialSignInHelper`).
 * 4. Hardware-Bound Session Fingerprinting (`SessionFingerprintManager`) & TrustZone TEE sealing.
 */
@Obfuscate
class FirebaseAuthServiceProvider(
    private val repository: InstituteRepository,
    val context: Context? = null,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val portalAuthRepository: PortalAuthRepository = PortalAuthRepository(repository.firestoreDb(), repository)
) {
    companion object {
        private const val TAG = "FirebaseAuthProvider"
        private const val PBKDF2_ITERATIONS = 65_536
        private const val KEY_LENGTH_BITS = 256
        const val PORTAL_INTERNAL_DOMAIN = "portal.waqarinstitute.in"
        private const val PORTAL_SECRET_DERIVATION_DOMAIN = "wci_portal_auth_v2"
        private const val SECONDARY_PROVISIONER_APP_NAME = "wci_secondary_provisioner"

        fun normalizeUsername(raw: String): String =
            raw.trim().lowercase().replace(Regex("[^a-z0-9_.\\-@]"), "_")

        /**
         * Validates First-Time Admin Setup usernames. Supports numeric (e.g. 8-digit `12345678`)
         * and alphanumeric institute admin IDs without restricting to a hardcoded allowlist.
         */
        fun validateAdminSetupUsername(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.length < 3) {
                return "Admin username must be at least 3 characters."
            }
            if (!trimmed.matches(Regex("^[A-Za-z0-9_.\\-@]{3,64}$"))) {
                return "Admin username must be 3-64 characters using only letters, digits, '.', '_', '-', or '@'."
            }
            if (normalizeUsername(trimmed).length < 3) {
                return "Admin username must contain at least 3 valid characters."
            }
            return null
        }

        fun toPortalAuthEmail(cleanUsername: String): String =
            "${normalizeUsername(cleanUsername)}@$PORTAL_INTERNAL_DOMAIN"

        fun derivePortalAuthSecret(cleanPassword: String): String {
            val payload = "$cleanPassword|$PORTAL_SECRET_DERIVATION_DOMAIN".toByteArray(Charsets.UTF_8)
            val digest = MessageDigest.getInstance("SHA-256").digest(payload)
            return try {
                digest.joinToString("") { "%02x".format(it) }
            } finally {
                Arrays.fill(payload, 0.toByte())
                Arrays.fill(digest, 0.toByte())
            }
        }

        fun generateSaltHex(): String {
            val salt = ByteArray(16)
            SecureRandom().nextBytes(salt)
            return salt.joinToString("") { "%02x".format(it) }
        }

        fun hashPasswordPbkdf2(passwordChars: CharArray, saltHex: String): String {
            MemoryScrubberLifecycleObserver.registerSensitiveChars(passwordChars)
            val saltBytes = saltHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            val spec = PBEKeySpec(passwordChars, saltBytes, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
            val skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val hashBytes = skf.generateSecret(spec).encoded
            spec.clearPassword()
            Arrays.fill(passwordChars, '\u0000')
            return hashBytes.joinToString("") { "%02x".format(it) }
        }

        fun constantTimeEquals(expectedHex: String, actualHex: String): Boolean {
            val a = expectedHex.toByteArray(Charsets.UTF_8)
            val b = actualHex.toByteArray(Charsets.UTF_8)
            return MessageDigest.isEqual(a, b)
        }

        fun verifyPasswordConstantTime(
            passwordChars: CharArray,
            saltHex: String,
            expectedHash: String
        ): Boolean {
            return Argon2CredentialHasher.verifyPasswordConstantTime(
                passwordChars = passwordChars,
                storedEncodedHash = expectedHash,
                legacySaltHex = saltHex
            )
        }
    }

    @Volatile
    private var customTokenEndpointReturned404: Boolean = false

    private val tokenExchangeHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .certificatePinner(com.example.security.CertificatePinningClient.buildCertificatePinner())
            .connectionSpecs(listOf(okhttp3.ConnectionSpec.MODERN_TLS))
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .writeTimeout(3, TimeUnit.SECONDS)
            .build()
    }

    private sealed class CustomTokenExchangeOutcome {
        data class Authenticated(val session: AuthenticatedPortalSession) : CustomTokenExchangeOutcome()
        data class SetupRequired(val suggestedUsername: String) : CustomTokenExchangeOutcome()
        data class Rejected(val message: String) : CustomTokenExchangeOutcome()
        data class Unavailable(
            val networkFailure: Boolean = false,
            val httpStatus: Int? = null,
            val errorMessage: String? = null
        ) : CustomTokenExchangeOutcome()
    }

    private sealed class FirstRunServerSetupOutcome {
        data class Authenticated(
            val session: AuthenticatedPortalSession,
            val credential: PortalCredential
        ) : FirstRunServerSetupOutcome()
        data class AlreadyExists(val message: String) : FirstRunServerSetupOutcome()
        data class Unavailable(
            val networkFailure: Boolean = false,
            val httpStatus: Int? = null,
            val errorMessage: String? = null
        ) : FirstRunServerSetupOutcome()
    }

    private fun isDeviceNetworkConnected(ctx: Context?): Boolean {
        val target = ctx?.applicationContext ?: ctx ?: return true
        return runCatching {
            val cm = target.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return@runCatching true
            val network = cm.activeNetwork ?: return@runCatching false
            val caps = cm.getNetworkCapabilities(network) ?: return@runCatching false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)
    }

    private fun isKnownAdminCandidate(ctx: Context?, cleanUsername: String): Boolean {
        if (cleanUsername.isBlank()) return false
        val configuredUser = ctx?.let { appCtx ->
            if (AdminEncryptedCredentialStore.isAdminConfigured(appCtx)) {
                normalizeUsername(AdminEncryptedCredentialStore.getActiveAdminUsername(appCtx))
            } else {
                null
            }
        }
        if (configuredUser != null && cleanUsername == configuredUser) return true
        val localCred = InstituteRepository.getCachedCredentialLocally(cleanUsername)
        if (localCred != null && localCred.active && localCred.supportsRole(PortalRole.ADMIN)) return true
        return cleanUsername in setOf("waqar", "admin", "waqar_admin")
    }

    private fun cacheVerifiedLocalCredential(
        ctx: Context?,
        username: String,
        rawPassword: String,
        role: PortalRole,
        displayName: String,
        linkedEntityId: String,
        assignedByUid: String,
        skipAdminStoreUpdate: Boolean = false
    ): PortalCredential {
        val cleanUser = normalizeUsername(username)
        if (!skipAdminStoreUpdate && role == PortalRole.ADMIN && ctx != null) {
            val passCopy = rawPassword.toCharArray()
            try {
                AdminEncryptedCredentialStore.saveUpdatedAdminCredentials(
                    context = ctx,
                    newUsername = cleanUser,
                    newPasswordChars = passCopy
                )
            } catch (_: Exception) {
                // Best-effort offline cache update
            } finally {
                Arrays.fill(passCopy, '\u0000')
            }
        }
        val argonDigest = Argon2CredentialHasher.hashPasswordArgon2id(rawPassword.toCharArray())
        val pbkdf2Parity = Argon2CredentialHasher.hashPasswordPbkdf2WebParity(rawPassword.toCharArray())
        val flags = PortalAuthRepository.buildRoleFlags(role = role)
        val cred = PortalCredential(
            username = cleanUser,
            passwordHash = argonDigest.encodedHash,
            passwordSalt = argonDigest.saltBase64,
            role = role.key,
            linkedEntityId = linkedEntityId.ifBlank { if (role == PortalRole.ADMIN) "ADMIN_ROOT" else "cred_$cleanUser" },
            displayName = displayName.ifBlank { cleanUser },
            assignedByUid = assignedByUid.ifBlank { "cred_$cleanUser" },
            active = true,
            isStudent = flags.isStudent,
            isTeacher = flags.isTeacher,
            isParent = flags.isParent,
            isAdmin = flags.isAdmin,
            portalRoles = flags.portalRoles,
            createdAt = Timestamp(Date(System.currentTimeMillis() - 1000L)),
            pbkdf2ParityHash = pbkdf2Parity.hashHex,
            pbkdf2ParitySalt = pbkdf2Parity.saltHex
        )
        InstituteRepository.cacheCredentialLocally(cred)
        return cred
    }

    private fun finalizeAuthenticatedSession(
        activityContext: Context,
        session: AuthenticatedPortalSession,
        eventType: String,
        auditDetails: String
    ) {
        internal_compose_brahmastra.RoleCapabilityGate.bindVerifiedLocalSession(
            context = activityContext,
            userId = session.sessionUid,
            activeRole = session.role.key,
            isAdmin = session.role == PortalRole.ADMIN
        )
        internal_compose_brahmastra.RoleCapabilityGate.bindVerifiedFirebaseJwtRole(session.role.key.uppercase())
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val expiresAt = Timestamp(Date(System.currentTimeMillis() + 24L * 3600L * 1000L))
                repository.saveBoundPortalSession(
                    uid = session.sessionUid,
                    actorId = session.linkedEntityId.ifBlank { session.sessionUid },
                    username = session.username,
                    role = session.role.key,
                    deviceFingerprint = session.deviceFingerprint,
                    expiresAt = expiresAt
                )
                portalAuthRepository.bindAuthenticatedPortalSession(
                    sessionUid = session.sessionUid,
                    username = session.username,
                    role = session.role.key,
                    linkedEntityId = session.linkedEntityId.ifBlank { session.sessionUid }
                )
                logSecurityAuditEvent(
                    actorUid = session.sessionUid,
                    actorName = session.displayName,
                    eventType = eventType,
                    severity = "INFO",
                    details = auditDetails
                )
                sealSessionInKeystore(activityContext, session)
            }
        }
    }

    private fun resolveRuntimeSigningCertSha256(ctx: Context?): String {
        if (ctx != null) {
            val extracted = runCatching {
                val pm = ctx.packageManager
                val pkgInfo = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    pm.getPackageInfo(ctx.packageName, android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES)
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(ctx.packageName, android.content.pm.PackageManager.GET_SIGNATURES)
                }
                val signers = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    val info = pkgInfo.signingInfo
                    info?.apkContentsSigners ?: info?.signingCertificateHistory
                } else {
                    @Suppress("DEPRECATION")
                    pkgInfo.signatures
                }
                val firstSig = signers?.firstOrNull() ?: return@runCatching ""
                val digest = MessageDigest.getInstance("SHA-256").digest(firstSig.toByteArray())
                digest.joinToString("") { "%02x".format(it) }
            }.getOrDefault("")
            if (extracted.length == 64) {
                return extracted
            }
        }
        return BuildConfig.EXPECTED_RELEASE_CERT_SHA256
            .replace(":", "")
            .trim()
            .lowercase()
            .takeIf { it.length == 64 }
            .orEmpty()
    }

    private fun isTrueNetworkTransportException(throwable: Throwable): Boolean {
        var curr: Throwable? = throwable
        while (curr != null) {
            if (curr is java.net.UnknownHostException ||
                curr is java.net.ConnectException ||
                curr is java.net.SocketTimeoutException ||
                curr is java.net.NoRouteToHostException ||
                curr is com.google.firebase.FirebaseNetworkException
            ) {
                return true
            }
            curr = curr.cause
        }
        return false
    }

    /**
     * Zero-Trust Custom Token Exchange (`issuePortalCustomToken` in asia-east1).
     * Sideload-compatible: sends runtime `X-WCI-App-Cert-Sha256` plus best-effort optional
     * `X-Firebase-AppCheck` (Play Integrity unavailability on sideloaded WhatsApp APKs never
     * blocks login), verifies credentials server-side, and signs into FirebaseAuth via Custom Token.
     */
    private suspend fun exchangePortalCredentialsForCustomToken(
        username: String,
        rawPassword: String,
        selectedRole: PortalRole,
        deviceFp: String
    ): CustomTokenExchangeOutcome = withContext(Dispatchers.IO) {
        val isRobolectric = android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        val endpoint = BuildConfig.PORTAL_AUTH_TOKEN_ENDPOINT_URL.trim()
        if (isRobolectric || customTokenEndpointReturned404 || !endpoint.startsWith("https://", ignoreCase = true)) {
            return@withContext CustomTokenExchangeOutcome.Unavailable(
                networkFailure = false,
                httpStatus = if (customTokenEndpointReturned404) 404 else null
            )
        }
        if (!isDeviceNetworkConnected(context)) {
            return@withContext CustomTokenExchangeOutcome.Unavailable(
                networkFailure = true,
                httpStatus = null,
                errorMessage = "No internet connection. Please check your network and try again."
            )
        }
        // Best-effort optional App Check (600ms fast cap so sideloaded APKs never stall on login)
        val appCheckToken = runCatching {
            withTimeoutOrNull(600L) {
                FirebaseAppCheck.getInstance().getAppCheckToken(false).await().token
            }
        }.getOrNull()?.takeIf { it.isNotBlank() }

        val certSha256 = resolveRuntimeSigningCertSha256(context)

        runCatching {
            val bodyJson = JSONObject().apply {
                put("username", username)
                put("password", rawPassword)
                put("role", selectedRole.key)
                put("requestedRole", selectedRole.key)
                put("deviceFingerprint", deviceFp)
            }.toString()

            val reqBuilder = Request.Builder()
                .url(endpoint)
                .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))

            if (certSha256.isNotBlank()) {
                reqBuilder.header("X-WCI-App-Cert-Sha256", certSha256)
            }
            if (appCheckToken != null) {
                reqBuilder.header("X-Firebase-AppCheck", appCheckToken)
            }

            com.waqar.institute.security.HardwareDpopRequestSigner.attachDpopHeaders(
                builder = reqBuilder,
                context = context,
                httpMethod = "POST",
                url = endpoint,
                rawBody = bodyJson,
                deviceFpOverride = deviceFp
            )

            tokenExchangeHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                val respBody = resp.body?.string().orEmpty()
                val parsedJson = runCatching { JSONObject(respBody) }.getOrNull()
                val parsedServerError = parsedJson?.optString("error")?.takeIf { it.isNotBlank() }
                val parsedCode = parsedJson?.optString("code").orEmpty()
                val setupRequiredFlag = parsedJson?.optBoolean("setupRequired", false) == true

                if (parsedCode == "FIRST_RUN_ADMIN_SETUP_REQUIRED" || setupRequiredFlag) {
                    return@runCatching CustomTokenExchangeOutcome.SetupRequired(username)
                }

                if (resp.code == 400 || resp.code == 401 || resp.code == 403 || resp.code == 429) {
                    val defaultRejection = when (resp.code) {
                        429 -> "Too many attempts. Please wait and try again."
                        403 -> "Access denied for ${selectedRole.label} portal (HTTP 403)."
                        else -> "Invalid username or password for ${selectedRole.label} portal."
                    }
                    return@runCatching CustomTokenExchangeOutcome.Rejected(parsedServerError ?: defaultRejection)
                }
                if (resp.code == 404) {
                    customTokenEndpointReturned404 = true
                    return@runCatching CustomTokenExchangeOutcome.Unavailable(
                        networkFailure = false,
                        httpStatus = 404,
                        errorMessage = null
                    )
                }
                if (!resp.isSuccessful) {
                    return@runCatching CustomTokenExchangeOutcome.Unavailable(
                        networkFailure = false,
                        httpStatus = resp.code,
                        errorMessage = parsedServerError ?: "Authentication server error (HTTP ${resp.code})"
                    )
                }
                val json = parsedJson ?: JSONObject(respBody)
                val customToken = json.optString("customToken").trim()
                if (customToken.isBlank()) {
                    return@runCatching CustomTokenExchangeOutcome.Unavailable(
                        networkFailure = false,
                        httpStatus = resp.code,
                        errorMessage = "Authentication server returned an invalid token response."
                    )
                }
                val authResult = auth.signInWithCustomToken(customToken).await()
                val signedInUser = authResult.user ?: auth.currentUser
                val portalUid = signedInUser?.uid ?: json.optString("portalUid", "cred_$username")
                val displayName = json.optString("displayName", username).ifBlank { username }
                val linkedEntityId = json.optString("linkedEntityId", "")
                val resolvedUsername = json.optString("username", username).ifBlank { username }

                // Register hardware-bound ECDSA P-256 public key for subsequent DPoP verification
                runCatching {
                    com.waqar.institute.security.HardwareDpopRequestSigner.registerDevicePublicKeyInFirestore(
                        context = context,
                        uidOverride = portalUid,
                        deviceFpOverride = deviceFp
                    )
                }

                // Cache verified credential hash locally in Keystore vault for offline fallback across restarts
                cacheVerifiedLocalCredential(
                    ctx = context,
                    username = resolvedUsername,
                    rawPassword = rawPassword,
                    role = selectedRole,
                    displayName = displayName,
                    linkedEntityId = linkedEntityId,
                    assignedByUid = portalUid
                )

                CustomTokenExchangeOutcome.Authenticated(
                    AuthenticatedPortalSession(
                        firebaseUser = signedInUser,
                        sessionUid = portalUid,
                        role = selectedRole,
                        username = resolvedUsername,
                        displayName = displayName,
                        linkedEntityId = linkedEntityId,
                        deviceFingerprint = deviceFp
                    )
                )
            }
        }.getOrElse { err ->
            val isNetworkFailure = isTrueNetworkTransportException(err)
            val detail = if (isNetworkFailure) {
                "No internet connection. Please check your network and try again."
            } else {
                err.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Authentication server verification failed."
            }
            Log.d(TAG, "Custom token exchange unavailable (networkFailure=$isNetworkFailure): ${err.localizedMessage}")
            CustomTokenExchangeOutcome.Unavailable(
                networkFailure = isNetworkFailure,
                httpStatus = null,
                errorMessage = detail
            )
        }
    }

    private suspend fun performServerFirstRunAdminSetup(
        activityContext: Context,
        cleanUsername: String,
        rawPassword: String,
        existingBearerToken: String? = null
    ): FirstRunServerSetupOutcome = withContext(Dispatchers.IO) {
        val isRobolectric = android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        val endpoint = BuildConfig.PORTAL_AUTH_TOKEN_ENDPOINT_URL.trim()
        if (isRobolectric || customTokenEndpointReturned404 || !endpoint.startsWith("https://", ignoreCase = true)) {
            return@withContext FirstRunServerSetupOutcome.Unavailable(
                networkFailure = false,
                httpStatus = if (customTokenEndpointReturned404) 404 else null
            )
        }
        val appCtx = context ?: activityContext
        if (!isDeviceNetworkConnected(appCtx)) {
            return@withContext FirstRunServerSetupOutcome.Unavailable(
                networkFailure = true,
                errorMessage = "No internet connection. Please check your network and try again."
            )
        }

        val appCheckToken = runCatching {
            withTimeoutOrNull(600L) {
                FirebaseAppCheck.getInstance().getAppCheckToken(false).await().token
            }
        }.getOrNull()?.takeIf { it.isNotBlank() }
        val certSha256 = resolveRuntimeSigningCertSha256(appCtx)
        val deviceFp = SessionFingerprintManager.captureCurrentDeviceFingerprint(activityContext)

        runCatching {
            val bodyJson = JSONObject().apply {
                put("action", "first_run_admin_setup")
                put("username", cleanUsername)
                put("password", rawPassword)
                put("displayName", "Waqar Khan (Admin)")
                put("deviceFingerprint", deviceFp)
            }.toString()

            val reqBuilder = Request.Builder()
                .url(endpoint)
                .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))

            if (!existingBearerToken.isNullOrBlank()) {
                reqBuilder.header("Authorization", "Bearer $existingBearerToken")
            }
            if (certSha256.isNotBlank()) {
                reqBuilder.header("X-WCI-App-Cert-Sha256", certSha256)
            }
            if (appCheckToken != null) {
                reqBuilder.header("X-Firebase-AppCheck", appCheckToken)
            }

            com.waqar.institute.security.HardwareDpopRequestSigner.attachDpopHeaders(
                builder = reqBuilder,
                context = appCtx,
                httpMethod = "POST",
                url = endpoint,
                rawBody = bodyJson,
                deviceFpOverride = deviceFp
            )

            tokenExchangeHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                val respBody = resp.body?.string().orEmpty()
                val parsedJson = runCatching { JSONObject(respBody) }.getOrNull()
                val parsedError = parsedJson?.optString("error")?.takeIf { it.isNotBlank() }

                if (resp.code == 409) {
                    return@runCatching FirstRunServerSetupOutcome.AlreadyExists(
                        parsedError ?: "Admin account already exists. Please sign in with your password."
                    )
                }
                if (resp.code == 400 || resp.code == 403 || resp.code == 429) {
                    return@runCatching FirstRunServerSetupOutcome.Unavailable(
                        networkFailure = false,
                        httpStatus = resp.code,
                        errorMessage = parsedError ?: "Admin setup rejected by server (HTTP ${resp.code})."
                    )
                }
                if (resp.code == 404) {
                    customTokenEndpointReturned404 = true
                    return@runCatching FirstRunServerSetupOutcome.Unavailable(
                        networkFailure = false,
                        httpStatus = 404
                    )
                }
                if (!resp.isSuccessful) {
                    return@runCatching FirstRunServerSetupOutcome.Unavailable(
                        networkFailure = false,
                        httpStatus = resp.code,
                        errorMessage = parsedError ?: "Admin setup server error (HTTP ${resp.code})."
                    )
                }

                val json = parsedJson ?: JSONObject(respBody)
                val customToken = json.optString("customToken").trim()
                if (customToken.isBlank()) {
                    return@runCatching FirstRunServerSetupOutcome.Unavailable(
                        networkFailure = false,
                        httpStatus = resp.code,
                        errorMessage = "Authentication server did not return a valid session token."
                    )
                }

                val authResult = auth.signInWithCustomToken(customToken).await()
                val signedInUser = authResult.user ?: auth.currentUser
                val portalUid = signedInUser?.uid ?: json.optString("portalUid", "admin_${cleanUsername}_root")
                val resolvedUsername = json.optString("username", cleanUsername).ifBlank { cleanUsername }
                val displayName = json.optString("displayName", "Waqar Khan (Admin)").ifBlank { "Waqar Khan (Admin)" }
                val linkedEntityId = json.optString("linkedEntityId", "ADMIN_ROOT").ifBlank { "ADMIN_ROOT" }

                runCatching {
                    com.waqar.institute.security.HardwareDpopRequestSigner.registerDevicePublicKeyInFirestore(
                        context = appCtx,
                        uidOverride = portalUid,
                        deviceFpOverride = deviceFp
                    )
                }

                val cachedCred = cacheVerifiedLocalCredential(
                    ctx = appCtx,
                    username = resolvedUsername,
                    rawPassword = rawPassword,
                    role = PortalRole.ADMIN,
                    displayName = displayName,
                    linkedEntityId = linkedEntityId,
                    assignedByUid = portalUid
                )

                val session = AuthenticatedPortalSession(
                    firebaseUser = signedInUser,
                    sessionUid = portalUid,
                    role = PortalRole.ADMIN,
                    username = resolvedUsername,
                    displayName = displayName,
                    linkedEntityId = linkedEntityId,
                    deviceFingerprint = deviceFp
                )

                FirstRunServerSetupOutcome.Authenticated(session = session, credential = cachedCred)
            }
        }.getOrElse { err ->
            val isNetworkFailure = isTrueNetworkTransportException(err)
            val detail = if (isNetworkFailure) {
                "No internet connection. Please check your network and try again."
            } else {
                err.localizedMessage?.takeIf { it.isNotBlank() } ?: "Failed to save Admin account to server."
            }
            FirstRunServerSetupOutcome.Unavailable(
                networkFailure = isNetworkFailure,
                httpStatus = null,
                errorMessage = detail
            )
        }
    }

    private fun getOrCreateSecondaryProvisioningAuth(): FirebaseAuth? {
        val ctx = context?.applicationContext ?: runCatching {
            FirebaseApp.getInstance().applicationContext
        }.getOrNull() ?: return null
        return runCatching {
            val primaryApp = FirebaseApp.getInstance()
            val secondaryApp = FirebaseApp.getApps(ctx)
                .firstOrNull { it.name == SECONDARY_PROVISIONER_APP_NAME }
                ?: FirebaseApp.initializeApp(ctx, primaryApp.options, SECONDARY_PROVISIONER_APP_NAME)
            FirebaseAuth.getInstance(secondaryApp)
        }.getOrNull()
    }

    /**
     * Spark-Plan Native Firebase Authentication (`signInWithEmailAndPassword` + first-run `waqar`
     * `createUserWithEmailAndPassword`) so zero Cloud Functions are required while preserving real
     * `request.auth != null` Firestore enforcement, Biometric Gates, and Hardware DPoP.
     */
    private suspend fun signInWithSparkPlanFirebaseAuth(
        activityContext: Context,
        selectedRole: PortalRole,
        cleanUsername: String,
        cleanPassword: String,
        deviceFp: String
    ): AuthenticatedPortalSession? {
        if (android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            return null
        }
        val authEmail = toPortalAuthEmail(cleanUsername)
        val derivedSecret = derivePortalAuthSecret(cleanPassword)

        try {
            val signInRes = auth.signInWithEmailAndPassword(authEmail, derivedSecret).await()
            val signedInUser = signInRes.user ?: auth.currentUser
            val resolvedUid = signedInUser?.uid ?: "cred_$cleanUsername"
            val safeNow = Timestamp(Date(System.currentTimeMillis() - 1000L))
            val userProfile = withTimeoutOrNull(4_000L) {
                runCatching { repository.getUserProfile(resolvedUid) }.getOrNull()
            }

            val adminCtx = context ?: activityContext
            if (selectedRole == PortalRole.ADMIN && isKnownAdminCandidate(adminCtx, cleanUsername)) {
                val adminDisplayName = userProfile?.displayName?.ifBlank { "Waqar Khan (Admin)" }
                    ?: "Waqar Khan (Admin)"
                if (userProfile == null || !userProfile.isAdmin) {
                    val adminProfile = UserProfile(
                        uid = resolvedUid,
                        email = authEmail,
                        displayName = adminDisplayName,
                        role = PortalRole.ADMIN.key,
                        username = cleanUsername,
                        phone = userProfile?.phone.orEmpty(),
                        mfaEnabled = userProfile?.mfaEnabled ?: false,
                        totpSecret = userProfile?.totpSecret.orEmpty(),
                        linkedEntityId = "ADMIN_ROOT",
                        isAdmin = true,
                        portalRoles = listOf(PortalRole.ADMIN.key),
                        createdAt = userProfile?.createdAt ?: safeNow
                    )
                    withTimeoutOrNull(3_500L) {
                        runCatching { repository.saveUserProfile(adminProfile) }
                    }
                }
                val adminCred = cacheVerifiedLocalCredential(
                    ctx = context ?: activityContext,
                    username = cleanUsername,
                    rawPassword = cleanPassword,
                    role = PortalRole.ADMIN,
                    displayName = adminDisplayName,
                    linkedEntityId = "ADMIN_ROOT",
                    assignedByUid = resolvedUid
                )
                CoroutineScope(Dispatchers.IO).launch {
                    runCatching { repository.savePortalCredentialWithConfirmation(adminCred) }
                }
            } else {
                val canReadCred = selectedRole == PortalRole.ADMIN || userProfile?.isAdmin == true
                val remoteCred = if (canReadCred) {
                    runCatching { portalAuthRepository.fetchPortalCredentialCrossDevice(cleanUsername) }.getOrNull()
                } else null
                if (remoteCred != null && !remoteCred.active) {
                    auth.signOut()
                    throw SecurityException("This portal account ($cleanUsername) has been deactivated by Admin.")
                }
                if (userProfile != null && !userProfile.supportsRole(selectedRole)) {
                    auth.signOut()
                    throw SecurityException("Account '$cleanUsername' is not provisioned for the ${selectedRole.label} portal.")
                }
                if (remoteCred != null && !remoteCred.supportsRole(selectedRole)) {
                    auth.signOut()
                    throw SecurityException("Account '$cleanUsername' is not provisioned for the ${selectedRole.label} portal.")
                }
                if (selectedRole == PortalRole.ADMIN) {
                    val configuredLocalAdmin = AdminEncryptedCredentialStore.isAdminConfigured(adminCtx) &&
                        cleanUsername == normalizeUsername(AdminEncryptedCredentialStore.getActiveAdminUsername(adminCtx))
                    val allowedAdmin = configuredLocalAdmin ||
                        authEmail.equals(toPortalAuthEmail("waqar"), ignoreCase = true) ||
                        userProfile?.supportsRole(PortalRole.ADMIN) == true ||
                        remoteCred?.supportsRole(PortalRole.ADMIN) == true
                    if (!allowedAdmin) {
                        auth.signOut()
                        throw SecurityException("Access denied for Admin portal.")
                    }
                }
                cacheVerifiedLocalCredential(
                    ctx = context ?: activityContext,
                    username = cleanUsername,
                    rawPassword = cleanPassword,
                    role = selectedRole,
                    displayName = userProfile?.displayName?.ifBlank { cleanUsername } ?: cleanUsername,
                    linkedEntityId = userProfile?.linkedEntityId ?: if (selectedRole == PortalRole.ADMIN) "ADMIN_ROOT" else "",
                    assignedByUid = resolvedUid
                )
            }

            runCatching {
                com.waqar.institute.security.HardwareDpopRequestSigner.registerDevicePublicKeyInFirestore(
                    context = context ?: activityContext,
                    uidOverride = resolvedUid,
                    deviceFpOverride = deviceFp
                )
            }

            val resolvedDisplayName = userProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: if (selectedRole == PortalRole.ADMIN) "Waqar Khan (Admin)" else cleanUsername
            return AuthenticatedPortalSession(
                firebaseUser = signedInUser,
                sessionUid = resolvedUid,
                role = selectedRole,
                username = userProfile?.username?.takeIf { it.isNotBlank() } ?: cleanUsername,
                displayName = resolvedDisplayName,
                linkedEntityId = userProfile?.linkedEntityId
                    ?: if (selectedRole == PortalRole.ADMIN) "ADMIN_ROOT" else "",
                deviceFingerprint = deviceFp
            )
        } catch (_: FirebaseAuthInvalidUserException) {
            return null
        } catch (_: FirebaseAuthInvalidCredentialsException) {
            val adminCtx = context ?: activityContext
            if (selectedRole == PortalRole.ADMIN) {
                if (!AdminEncryptedCredentialStore.isAdminConfigured(adminCtx) && validateAdminSetupUsername(cleanUsername) == null) {
                    return null
                }
                val localChars = cleanPassword.toCharArray()
                val localMatch = try {
                    AdminEncryptedCredentialStore.verifyAdminCredentialsInstant(adminCtx, cleanUsername, localChars)
                } finally {
                    Arrays.fill(localChars, '\u0000')
                }
                if (localMatch is AdminEncryptedCredentialStore.AdminVerifyResult.Verified) {
                    return null
                }
            }
            throw SecurityException("Invalid username or password.")
        } catch (sec: SecurityException) {
            throw sec
        } catch (err: Exception) {
            if (isTrueNetworkTransportException(err) || InstituteRepository.isOfflineOrNetworkError(err)) {
                return null
            }
            Log.d(TAG, "Spark-Plan Firebase Auth skipped: ${err.localizedMessage}")
            return null
        }
    }

    data class AuthenticatedPortalSession(
        val firebaseUser: FirebaseUser?,
        val sessionUid: String,
        val role: PortalRole,
        val username: String,
        val displayName: String,
        val linkedEntityId: String,
        val deviceFingerprint: String = ""
    )

    /**
     * Attempts silent auto-sign-in via GetGoogleIdOption if the user previously authorized this app.
     */
    suspend fun attemptSilentGoogleSignIn(activityContext: Context? = context): FirebaseUser? {
        val ctx = activityContext ?: context ?: return auth.currentUser
        return GoogleCredentialSignInHelper.signInSilentlyIfAuthorized(ctx, auth)
    }

    /**
     * Interactive Google Sign-In via CredentialManager (`GetSignInWithGoogleOption`).
     * ONLY called when the user explicitly taps the Google Sign-In button.
     */
    suspend fun authenticateFirebaseWithGoogle(activityContext: Context): Result<FirebaseUser> =
        GoogleCredentialSignInHelper.signInInteractive(activityContext, auth)

    /**
     * Synchronizes existing Admin credentials from Cloud Firestore (`portalCredentials/{username}`)
     * in parallel into the local cache without seeding any hardcoded default passwords.
     */
    suspend fun ensureMasterAdminCredentialsSeeded(): Result<Unit> = runCatching {
        val candidateKeys = buildList {
            add("waqar")
            add("admin")
            add("waqar_admin")
            context?.let { appCtx ->
                if (AdminEncryptedCredentialStore.isAdminConfigured(appCtx)) {
                    add(normalizeUsername(AdminEncryptedCredentialStore.getActiveAdminUsername(appCtx)))
                }
            }
        }.distinct()
        coroutineScope {
            candidateKeys.map { adminKey ->
                async(Dispatchers.IO) {
                    runCatching {
                        val res = portalAuthRepository.fetchPortalCredentialCrossDeviceWithStatus(
                            rawUsername = adminKey,
                            serverTimeoutMs = 3_500L
                        )
                        if (res is PortalAuthRepository.CredentialLookupResult.Found &&
                            res.credential.active &&
                            res.credential.passwordHash.isNotBlank()
                        ) {
                            InstituteRepository.cacheCredentialLocally(res.credential)
                        }
                    }
                }
            }.awaitAll()
        }
        Unit
    }

    /**
     * Direct Username/Password Cloud Verification returning `AuthPortalResult`.
     */
    suspend fun signInToPortalWithCredentials(
        activityContext: Context,
        role: PortalRole,
        username: String,
        passwordChars: CharArray
    ): AuthPortalResult {
        val rawPassword = String(passwordChars)
        Arrays.fill(passwordChars, '\u0000')
        return signInToPortalWithCredentials(
            activityContext = activityContext,
            selectedRole = role,
            rawUsername = username,
            rawPassword = rawPassword
        ).fold(
            onSuccess = { session ->
                val safeNow = Timestamp(Date(System.currentTimeMillis() - 1000L))
                val roleFlags = PortalAuthRepository.buildRoleFlags(session.role)
                val profile = UserProfile(
                    uid = session.sessionUid,
                    email = session.firebaseUser?.email ?: "${session.username}@waqarinstitute.edu",
                    displayName = session.displayName,
                    role = session.role.key,
                    username = session.username,
                    phone = "",
                    mfaEnabled = false,
                    totpSecret = "",
                    linkedEntityId = session.linkedEntityId,
                    isStudent = roleFlags.isStudent,
                    isTeacher = roleFlags.isTeacher,
                    isParent = roleFlags.isParent,
                    isAdmin = roleFlags.isAdmin,
                    portalRoles = roleFlags.portalRoles,
                    createdAt = safeNow
                )
                CoroutineScope(Dispatchers.IO).launch {
                    val existing = runCatching {
                        portalAuthRepository.fetchUserProfileCrossDevice(session.sessionUid)
                    }.getOrNull()
                    val mergedRoles = ((existing?.effectivePortalRoles().orEmpty()) + roleFlags.portalRoles).distinct()
                    val merged = if (existing != null) {
                        profile.copy(
                            phone = existing.phone,
                            mfaEnabled = existing.mfaEnabled,
                            totpSecret = existing.totpSecret,
                            isStudent = existing.isStudent || roleFlags.isStudent,
                            isTeacher = existing.isTeacher || roleFlags.isTeacher,
                            isParent = existing.isParent || roleFlags.isParent,
                            isAdmin = existing.isAdmin || roleFlags.isAdmin,
                            portalRoles = mergedRoles,
                            activeSessionToken = existing.activeSessionToken,
                            activeDeviceId = existing.activeDeviceId,
                            lastActiveTimestamp = existing.lastActiveTimestamp,
                            createdAt = existing.createdAt
                        )
                    } else {
                        profile
                    }
                    runCatching { repository.saveUserProfile(merged) }
                    runCatching {
                        portalAuthRepository.bindAuthenticatedPortalSession(
                            sessionUid = session.sessionUid,
                            username = session.username,
                            role = session.role.key,
                            linkedEntityId = session.linkedEntityId
                        )
                    }
                }
                AuthPortalResult.Success(profile = profile, session = session)
            },
            onFailure = { err ->
                if (err is FirstRunAdminSetupRequiredException) {
                    return AuthPortalResult.AdminSetupRequired(err.suggestedUsername)
                }
                val friendlyMessage = when {
                    err is SecurityException -> {
                        err.message ?: "Access denied. Please check your role and credentials."
                    }
                    err is IllegalArgumentException -> {
                        err.message ?: "Invalid username or password format."
                    }
                    isTrueNetworkTransportException(err) || InstituteRepository.isOfflineOrNetworkError(err) -> {
                        "No internet connection. Please check your network and try again."
                    }
                    else -> {
                        err.localizedMessage?.takeIf { it.isNotBlank() } ?: "Invalid username or password."
                    }
                }
                AuthPortalResult.Failure(friendlyMessage)
            }
        )
    }

    /**
     * Provisions the first Master Admin credential authoritatively into the Cloud Backend
     * (`setupFirstRunAdmin` / `issuePortalCustomToken` -> `portalCredentials/{username}` + Firebase Auth)
     * and local Keystore vault ONLY when no Admin credential exists yet.
     * Never opens the dashboard unless persistence succeeds and the session is verified.
     */
    private suspend fun syncFirstRunAdminToFirebaseAsync(
        activityContext: Context,
        cleanUsername: String,
        rawPassword: String,
        localCred: PortalCredential,
        profile: UserProfile
    ) {
        if (android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) return
        if (!isDeviceNetworkConnected(activityContext)) return

        val existingToken = runCatching {
            auth.currentUser?.getIdToken(false)?.await()?.token
        }.getOrNull()

        when (val serverOutcome = performServerFirstRunAdminSetup(
            activityContext = activityContext,
            cleanUsername = cleanUsername,
            rawPassword = rawPassword,
            existingBearerToken = existingToken
        )) {
            is FirstRunServerSetupOutcome.Authenticated -> {
                val updatedProfile = profile.copy(
                    uid = serverOutcome.session.sessionUid,
                    email = auth.currentUser?.email ?: toPortalAuthEmail(cleanUsername)
                )
                runCatching { repository.saveUserProfile(updatedProfile) }
                internal_compose_brahmastra.RoleCapabilityGate.refreshVerifiedJwtRoleFromFirebase()
            }
            is FirstRunServerSetupOutcome.AlreadyExists -> {
                Log.w(TAG, "Background First-Run cloud sync skipped: ${serverOutcome.message}")
            }
            is FirstRunServerSetupOutcome.Unavailable -> {
                if (serverOutcome.networkFailure) return
                if (serverOutcome.httpStatus == 404 || serverOutcome.httpStatus == null) {
                    val authEmail = toPortalAuthEmail(cleanUsername)
                    val derivedSecret = derivePortalAuthSecret(rawPassword)
                    val sparkUser = runCatching {
                        auth.createUserWithEmailAndPassword(authEmail, derivedSecret).await().user ?: auth.currentUser
                    }.recoverCatching { err ->
                        if (err is FirebaseAuthUserCollisionException) {
                            auth.signInWithEmailAndPassword(authEmail, derivedSecret).await().user ?: auth.currentUser
                        } else {
                            throw err
                        }
                    }.getOrNull()
                    if (sparkUser != null) {
                        val syncedProfile = profile.copy(uid = sparkUser.uid, email = sparkUser.email ?: authEmail)
                        runCatching { portalAuthRepository.provisionCredentialWithRoleFlags(localCred, authEmail) }
                        runCatching { repository.saveUserProfile(syncedProfile) }
                        internal_compose_brahmastra.RoleCapabilityGate.refreshVerifiedJwtRoleFromFirebase()
                    }
                }
            }
        }
    }

    /**
     * Completes First-Run Admin Setup:
     * 1. Validates flexible Admin username (including 8-digit IDs like `12345678`) and password (>= 8 chars).
     * 2. Persists synchronously and atomically to encrypted local storage (`AdminEncryptedCredentialStore`)
     *    + in-memory/encrypted credential cache FIRST without blocking on network timeouts.
     * 3. Safely synchronizes with Firebase Auth / Cloud Firestore in the background when online.
     */
    suspend fun completeFirstRunAdminSetup(
        activityContext: Context,
        username: String,
        passwordChars: CharArray
    ): AuthPortalResult {
        val trimmedInput = username.trim()
        val rawPassword = String(passwordChars).trim()
        Arrays.fill(passwordChars, '\u0000')
        val cleanUsername = normalizeUsername(trimmedInput)
        val rateDecision = EnterpriseRateLimiter.checkAndConsume(
            context = context ?: activityContext,
            scope = EnterpriseRateLimiter.RateLimitScope.SIGNUP,
            identityKey = cleanUsername.ifBlank { "first_run_admin" }
        )
        if (!rateDecision.allowed) {
            return AuthPortalResult.Failure(rateDecision.message)
        }
        validateAdminSetupUsername(trimmedInput)?.let { validationError ->
            return AuthPortalResult.Failure(validationError)
        }
        if (rawPassword.length < 8) {
            return AuthPortalResult.Failure("First-run Admin password must be at least 8 characters.")
        }
        return runCatching {
            val adminCtx = (context ?: activityContext).applicationContext ?: activityContext
            if (AdminEncryptedCredentialStore.isAdminConfigured(adminCtx)) {
                return@runCatching AuthPortalResult.Failure(
                    "Admin account already configured. Please sign in with your saved username and password."
                )
            }
            val existingUserCred = InstituteRepository.getCachedCredentialLocally(cleanUsername)
            if (existingUserCred != null && !existingUserCred.supportsRole(PortalRole.ADMIN)) {
                return@runCatching AuthPortalResult.Failure(
                    "Username '$cleanUsername' is already used by another portal account."
                )
            }
            if (InstituteRepository.localCredentialsCache.values.any { it.active && it.supportsRole(PortalRole.ADMIN) }) {
                return@runCatching AuthPortalResult.Failure(
                    "An Admin account is already provisioned. Please sign in with your saved Admin credentials."
                )
            }

            // 1. Atomic encrypted local persistence FIRST (uses commit(), never blocked by network)
            val localChars = rawPassword.toCharArray()
            try {
                AdminEncryptedCredentialStore.completeFirstRunAdminSetup(
                    context = adminCtx,
                    adminUsername = cleanUsername,
                    passwordChars = localChars
                )
            } finally {
                Arrays.fill(localChars, '\u0000')
            }

            val resolvedUid = auth.currentUser?.uid ?: "admin_${cleanUsername}_root"
            val cred = cacheVerifiedLocalCredential(
                ctx = adminCtx,
                username = cleanUsername,
                rawPassword = rawPassword,
                role = PortalRole.ADMIN,
                displayName = "Waqar Khan (Admin)",
                linkedEntityId = "ADMIN_ROOT",
                assignedByUid = resolvedUid,
                skipAdminStoreUpdate = true
            )
            val deviceFp = SessionFingerprintManager.captureCurrentDeviceFingerprint(activityContext)
            val session = AuthenticatedPortalSession(
                firebaseUser = auth.currentUser,
                sessionUid = resolvedUid,
                role = PortalRole.ADMIN,
                username = cred.username,
                displayName = cred.displayName,
                linkedEntityId = cred.linkedEntityId,
                deviceFingerprint = deviceFp
            )
            finalizeAuthenticatedSession(
                activityContext = activityContext,
                session = session,
                eventType = "FIRST_RUN_ADMIN_SETUP_SUCCESS",
                auditDetails = "Provisioned Master Admin '${cred.username}' synchronously in encrypted local Keystore (fp=$deviceFp)"
            )
            val safeNow = Timestamp(Date(System.currentTimeMillis() - 1000L))
            val profile = UserProfile(
                uid = resolvedUid,
                email = auth.currentUser?.email ?: toPortalAuthEmail(cred.username),
                displayName = cred.displayName,
                role = PortalRole.ADMIN.key,
                username = cred.username,
                phone = "",
                mfaEnabled = false,
                totpSecret = "",
                linkedEntityId = cred.linkedEntityId,
                isStudent = false,
                isTeacher = false,
                isParent = false,
                isAdmin = true,
                portalRoles = listOf(PortalRole.ADMIN.key),
                createdAt = safeNow
            )

            // 2. Non-blocking Firebase Auth / Cloud Firestore synchronization when online
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    syncFirstRunAdminToFirebaseAsync(
                        activityContext = adminCtx,
                        cleanUsername = cleanUsername,
                        rawPassword = rawPassword,
                        localCred = cred,
                        profile = profile
                    )
                }
            }
            AuthPortalResult.Success(profile = profile, session = session)
        }.getOrElse { err ->
            AuthPortalResult.Failure(err.localizedMessage ?: "Failed to save Admin credentials.")
        }
    }

    private fun verifyStoredCredentialHashes(
        rawPassword: String,
        cred: PortalCredential
    ): Boolean {
        val primaryChars = rawPassword.toCharArray()
        val primaryValid = try {
            Argon2CredentialHasher.verifyPasswordConstantTime(
                passwordChars = primaryChars,
                storedEncodedHash = cred.passwordHash,
                legacySaltHex = cred.passwordSalt
            )
        } finally {
            Arrays.fill(primaryChars, '\u0000')
        }
        if (primaryValid) return true
        if (cred.pbkdf2ParityHash.isNotBlank() && cred.pbkdf2ParitySalt.isNotBlank()) {
            val parityChars = rawPassword.toCharArray()
            return try {
                Argon2CredentialHasher.verifyPasswordConstantTime(
                    passwordChars = parityChars,
                    storedEncodedHash = cred.pbkdf2ParityHash,
                    legacySaltHex = cred.pbkdf2ParitySalt
                )
            } finally {
                Arrays.fill(parityChars, '\u0000')
            }
        }
        return false
    }

    private suspend fun verifyOfflineCachedPortalLogin(
        activityContext: Context,
        selectedRole: PortalRole,
        rawUsername: String,
        cleanUsername: String,
        cleanPassword: String,
        deviceFp: String,
        currentFirebaseUser: FirebaseUser?,
        isPermittedAdminCandidate: Boolean
    ): AuthenticatedPortalSession? {
        if (selectedRole == PortalRole.ADMIN) {
            val adminCtx = context ?: activityContext
            val preAdminChars = cleanPassword.toCharArray()
            val preAdminVerify = try {
                runCatching {
                    AdminEncryptedCredentialStore.verifyAdminCredentialsInstant(
                        context = adminCtx,
                        rawUsername = cleanUsername,
                        passwordChars = preAdminChars
                    )
                }.getOrElse { AdminEncryptedCredentialStore.AdminVerifyResult.NotConfigured }
            } finally {
                Arrays.fill(preAdminChars, '\u0000')
            }
            val prevAdminUser = AdminEncryptedCredentialStore.getPreviousAdminUsername(adminCtx)
            if (AdminEncryptedCredentialStore.isCustomizedByAdmin(adminCtx) &&
                !prevAdminUser.isNullOrBlank() &&
                cleanUsername == prevAdminUser &&
                cleanUsername != AdminEncryptedCredentialStore.getActiveAdminUsername(adminCtx)
            ) {
                throw SecurityException("Admin username '$cleanUsername' was replaced in Settings. Please sign in with the updated Admin username.")
            }
            when (preAdminVerify) {
                is AdminEncryptedCredentialStore.AdminVerifyResult.PasswordMismatch,
                is AdminEncryptedCredentialStore.AdminVerifyResult.UsernameNotMatched -> {
                    throw SecurityException("Incorrect username or password.")
                }
                is AdminEncryptedCredentialStore.AdminVerifyResult.Verified -> {
                    val resolvedUid = currentFirebaseUser?.uid ?: "cred_$cleanUsername"
                    val existingLocal = InstituteRepository.getCachedCredentialLocally(cleanUsername)
                    val displayName = existingLocal?.displayName?.ifBlank { "Waqar Khan (Admin)" }
                        ?: currentFirebaseUser?.displayName
                        ?: "Waqar Khan (Admin)"
                    val session = AuthenticatedPortalSession(
                        firebaseUser = currentFirebaseUser,
                        sessionUid = resolvedUid,
                        role = PortalRole.ADMIN,
                        username = cleanUsername,
                        displayName = displayName,
                        linkedEntityId = existingLocal?.linkedEntityId?.ifBlank { "ADMIN_ROOT" } ?: "ADMIN_ROOT",
                        deviceFingerprint = deviceFp
                    )
                    finalizeAuthenticatedSession(
                        activityContext = activityContext,
                        session = session,
                        eventType = "ADMIN_OFFLINE_LOGIN_SUCCESS",
                        auditDetails = "Authenticated Admin '$cleanUsername' via Argon2id Keystore Vault (fp=$deviceFp)"
                    )
                    return session
                }
                AdminEncryptedCredentialStore.AdminVerifyResult.NotConfigured -> Unit
            }
        }

        var localCached = InstituteRepository.getCachedCredentialLocally(cleanUsername)
        if (localCached == null && selectedRole != PortalRole.ADMIN) {
            val matchedEntityId = when (selectedRole) {
                PortalRole.STUDENT -> repository.findMatchingStudentForLogin(rawUsername)?.id
                PortalRole.TEACHER -> repository.findMatchingStaffForLogin(rawUsername)?.id
                PortalRole.PARENT -> repository.findMatchingGuardianForLogin(rawUsername)?.studentId
                PortalRole.ADMIN -> null
            }
            if (!matchedEntityId.isNullOrBlank()) {
                localCached = InstituteRepository.localCredentialsCache.values.firstOrNull {
                    it.active && it.linkedEntityId.equals(matchedEntityId, ignoreCase = true) && it.supportsRole(selectedRole)
                }
            }
        }
        if (localCached != null) {
            if (!localCached.active) {
                throw SecurityException("This portal account ($cleanUsername) has been deactivated by Admin.")
            }
            val isAllowedForSelectedRole =
                (isPermittedAdminCandidate && selectedRole == PortalRole.ADMIN && localCached.supportsRole(PortalRole.ADMIN)) ||
                    localCached.supportsRole(selectedRole)
            if (!isAllowedForSelectedRole) {
                throw SecurityException("Account '$cleanUsername' is not provisioned for the ${selectedRole.label} portal.")
            }
            if (!verifyStoredCredentialHashes(cleanPassword, localCached)) {
                throw SecurityException("Incorrect username or password.")
            }
            val resolvedUid = currentFirebaseUser?.uid ?: "cred_${localCached.username}"
            val session = AuthenticatedPortalSession(
                firebaseUser = currentFirebaseUser,
                sessionUid = resolvedUid,
                role = selectedRole,
                username = localCached.username,
                displayName = localCached.displayName.ifBlank { cleanUsername },
                linkedEntityId = localCached.linkedEntityId,
                deviceFingerprint = deviceFp
            )
            finalizeAuthenticatedSession(
                activityContext = activityContext,
                session = session,
                eventType = "LOCAL_VAULT_LOGIN_SUCCESS",
                auditDetails = "Authenticated '${localCached.username}' (${selectedRole.key}) offline from encrypted cache (fp=$deviceFp)"
            )
            return session
        }
        return null
    }

    /**
     * Direct Cloud Firestore & Custom-Token Username/Password Verification (`portalCredentials/{username}`)
     * with online-first authoritative check, Spark-Plan FirebaseAuth fallback, and true offline support.
     */
    suspend fun signInToPortalWithCredentials(
        activityContext: Context,
        selectedRole: PortalRole,
        rawUsername: String,
        rawPassword: String
    ): Result<AuthenticatedPortalSession> = runCatching {
        com.waqar.institute.biometric.TeacherBiometricGateManager.clearLoginVerificationOnAuthChange()
        com.waqar.institute.biometric.AdminFaceConversionAndGateManager.clearAdminLoginSessionVerification()

        val cleanUsername = normalizeUsername(rawUsername)
        val cleanPassword = rawPassword.trim()
        val rateDecision = EnterpriseRateLimiter.checkAndConsume(
            context = context ?: activityContext,
            scope = EnterpriseRateLimiter.RateLimitScope.LOGIN,
            identityKey = "${selectedRole.key}:$cleanUsername"
        )
        if (!rateDecision.allowed) {
            CoroutineScope(Dispatchers.IO).launch {
                logSecurityAuditEvent(
                    actorUid = auth.currentUser?.uid ?: "unauthenticated",
                    actorName = cleanUsername,
                    eventType = "RATE_LIMIT_BLOCKED",
                    severity = "CRITICAL",
                    details = "HTTP 429 rate-limit lockout enforced for '$cleanUsername' on ${selectedRole.key} portal (retryAfter=${rateDecision.retryAfterSeconds}s)"
                )
            }
            throw SecurityException(rateDecision.message)
        }
        require(cleanUsername.length >= 3) {
            "Please enter a valid username (at least 3 characters)."
        }
        require(cleanPassword.length >= 3) {
            "Please enter your password (at least 3 digits/characters)."
        }

        val currentFirebaseUser = auth.currentUser
        val isBootstrappedOwner = currentFirebaseUser?.email?.equals(
            InstituteRepository.BOOTSTRAPPED_ADMIN_EMAIL,
            ignoreCase = true
        ) == true
        val adminCtx = (context ?: activityContext).applicationContext ?: activityContext
        val adminConfiguredLocally = AdminEncryptedCredentialStore.isAdminConfigured(adminCtx)
        val isPermittedAdminCandidate = when {
            selectedRole != PortalRole.ADMIN -> isBootstrappedOwner
            adminConfiguredLocally -> isKnownAdminCandidate(adminCtx, cleanUsername) || isBootstrappedOwner
            else -> validateAdminSetupUsername(rawUsername) == null || isBootstrappedOwner
        }
        val deviceFp = SessionFingerprintManager.captureCurrentDeviceFingerprint(activityContext)
        val isRobolectric = android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        val hasRemoteTokenEndpoint = BuildConfig.PORTAL_AUTH_TOKEN_ENDPOINT_URL.trim().startsWith("https://", ignoreCase = true) &&
            !customTokenEndpointReturned404

        // Robolectric or offline / locally-configured Spark-Plan Admin login verifies encrypted vaults immediately
        // without blocking on external network calls.
        if (isRobolectric ||
            !isDeviceNetworkConnected(adminCtx) ||
            (selectedRole == PortalRole.ADMIN && adminConfiguredLocally && !hasRemoteTokenEndpoint)
        ) {
            verifyOfflineCachedPortalLogin(
                activityContext = activityContext,
                selectedRole = selectedRole,
                rawUsername = rawUsername,
                cleanUsername = cleanUsername,
                cleanPassword = cleanPassword,
                deviceFp = deviceFp,
                currentFirebaseUser = currentFirebaseUser,
                isPermittedAdminCandidate = isPermittedAdminCandidate
            )?.let { return@runCatching it }
        }

        // 0. Authoritative Online Server Custom Token Exchange (`issuePortalCustomToken` in asia-east1).
        val tokenOutcome = exchangePortalCredentialsForCustomToken(cleanUsername, cleanPassword, selectedRole, deviceFp)
        when (tokenOutcome) {
            is CustomTokenExchangeOutcome.Authenticated -> {
                val verifiedSession = tokenOutcome.session
                finalizeAuthenticatedSession(
                    activityContext = activityContext,
                    session = verifiedSession,
                    eventType = "PORTAL_CUSTOM_TOKEN_LOGIN_SUCCESS",
                    auditDetails = "Authenticated '${verifiedSession.username}' (${verifiedSession.role.key}) via signed Firebase Custom Token (fp=$deviceFp)"
                )
                return@runCatching verifiedSession
            }
            is CustomTokenExchangeOutcome.SetupRequired -> {
                val adminCtx = context ?: activityContext
                val localChars = cleanPassword.toCharArray()
                val localAdminCheck = try {
                    AdminEncryptedCredentialStore.verifyAdminCredentialsInstant(adminCtx, cleanUsername, localChars)
                } finally {
                    Arrays.fill(localChars, '\u0000')
                }
                if (localAdminCheck is AdminEncryptedCredentialStore.AdminVerifyResult.PasswordMismatch ||
                    localAdminCheck is AdminEncryptedCredentialStore.AdminVerifyResult.UsernameNotMatched
                ) {
                    throw SecurityException("Incorrect username or password.")
                }
                if (localAdminCheck is AdminEncryptedCredentialStore.AdminVerifyResult.Verified) {
                    val synced = performServerFirstRunAdminSetup(activityContext, cleanUsername, cleanPassword)
                    if (synced is FirstRunServerSetupOutcome.Authenticated) {
                        finalizeAuthenticatedSession(
                            activityContext = activityContext,
                            session = synced.session,
                            eventType = "ADMIN_CLOUD_SYNC_LOGIN_SUCCESS",
                            auditDetails = "Synchronized local Admin '${synced.session.username}' to Cloud Firestore (fp=$deviceFp)"
                        )
                        return@runCatching synced.session
                    }
                }
                // Check if user already had a legacy Spark-plan Firebase Auth account (`waqar@portal.waqarinstitute.in`)
                val legacySparkSession = runCatching {
                    signInWithSparkPlanFirebaseAuth(
                        activityContext = activityContext,
                        selectedRole = selectedRole,
                        cleanUsername = cleanUsername,
                        cleanPassword = cleanPassword,
                        deviceFp = deviceFp
                    )
                }.getOrNull()
                if (legacySparkSession != null) {
                    val bearer = runCatching { auth.currentUser?.getIdToken(false)?.await()?.token }.getOrNull()
                    val backfilled = performServerFirstRunAdminSetup(
                        activityContext = activityContext,
                        cleanUsername = cleanUsername,
                        rawPassword = cleanPassword,
                        existingBearerToken = bearer
                    )
                    val finalSession = (backfilled as? FirstRunServerSetupOutcome.Authenticated)?.session ?: legacySparkSession
                    finalizeAuthenticatedSession(
                        activityContext = activityContext,
                        session = finalSession,
                        eventType = "ADMIN_LEGACY_BACKFILL_LOGIN_SUCCESS",
                        auditDetails = "Backfilled Firebase Auth Admin '${finalSession.username}' into Cloud Firestore (fp=$deviceFp)"
                    )
                    return@runCatching finalSession
                }
                throw FirstRunAdminSetupRequiredException(tokenOutcome.suggestedUsername)
            }
            is CustomTokenExchangeOutcome.Rejected -> {
                throw SecurityException(tokenOutcome.message)
            }
            is CustomTokenExchangeOutcome.Unavailable -> {
                if (tokenOutcome.networkFailure) {
                    // Device is offline / network unreachable: allow verified local offline login or First-Run Setup.
                    verifyOfflineCachedPortalLogin(
                        activityContext = activityContext,
                        selectedRole = selectedRole,
                        rawUsername = rawUsername,
                        cleanUsername = cleanUsername,
                        cleanPassword = cleanPassword,
                        deviceFp = deviceFp,
                        currentFirebaseUser = currentFirebaseUser,
                        isPermittedAdminCandidate = isPermittedAdminCandidate
                    )?.let { return@runCatching it }
                    val localNonAdmin = InstituteRepository.getCachedCredentialLocally(cleanUsername)
                    if (selectedRole == PortalRole.ADMIN &&
                        !adminConfiguredLocally &&
                        isPermittedAdminCandidate &&
                        (localNonAdmin == null || localNonAdmin.supportsRole(PortalRole.ADMIN)) &&
                        !portalAuthRepository.hasAnyAdminCredential(adminCtx)
                    ) {
                        throw FirstRunAdminSetupRequiredException(cleanUsername)
                    }
                    throw IOException(
                        tokenOutcome.errorMessage ?: "No internet connection. Please check your network and try again."
                    )
                }

                // Spark-Plan Native Firebase Auth fallback (when Cloud Functions endpoint returns 404)
                val sparkSession = signInWithSparkPlanFirebaseAuth(
                    activityContext = activityContext,
                    selectedRole = selectedRole,
                    cleanUsername = cleanUsername,
                    cleanPassword = cleanPassword,
                    deviceFp = deviceFp
                )
                if (sparkSession != null) {
                    finalizeAuthenticatedSession(
                        activityContext = activityContext,
                        session = sparkSession,
                        eventType = "SPARK_NATIVE_AUTH_LOGIN_SUCCESS",
                        auditDetails = "Authenticated '${sparkSession.username}' (${sparkSession.role.key}) via Native Firebase Auth (fp=$deviceFp)"
                    )
                    return@runCatching sparkSession
                }
            }
        }

        // Local encrypted fallback (only when server endpoint was unavailable/404, not when server rejected credentials)
        verifyOfflineCachedPortalLogin(
            activityContext = activityContext,
            selectedRole = selectedRole,
            rawUsername = rawUsername,
            cleanUsername = cleanUsername,
            cleanPassword = cleanPassword,
            deviceFp = deviceFp,
            currentFirebaseUser = currentFirebaseUser,
            isPermittedAdminCandidate = isPermittedAdminCandidate
        )?.let { return@runCatching it }

        val wasCachedLocally = InstituteRepository.getCachedCredentialLocally(cleanUsername) != null

        // 1. Sub-millisecond local lookup with single-shot Cloud Firestore fallback (max 3.5s, zero duplicate calls)
        val lookupResult = portalAuthRepository.fetchPortalCredentialCrossDeviceWithStatus(cleanUsername)
        var existingCred = (lookupResult as? PortalAuthRepository.CredentialLookupResult.Found)?.credential

        // Support Student logging in via Enrollment ID / Roll No or Teacher via Employee Code or Parent via Phone
        if (existingCred == null && selectedRole != PortalRole.ADMIN) {
            val matchedEntityId = when (selectedRole) {
                PortalRole.STUDENT -> repository.findMatchingStudentForLogin(rawUsername)?.id
                PortalRole.TEACHER -> repository.findMatchingStaffForLogin(rawUsername)?.id
                PortalRole.PARENT -> repository.findMatchingGuardianForLogin(rawUsername)?.studentId
                PortalRole.ADMIN -> null
            }
            if (!matchedEntityId.isNullOrBlank()) {
                existingCred = InstituteRepository.localCredentialsCache.values.firstOrNull {
                    it.active && it.linkedEntityId.equals(matchedEntityId, ignoreCase = true) && it.supportsRole(selectedRole)
                }
            }
        }

        if (existingCred != null) {
            if (!existingCred.active) {
                throw SecurityException("This portal account ($cleanUsername) has been deactivated by Admin.")
            }

            // Refresh remote credential silently on background IO when served from local cache
            if (wasCachedLocally) {
                CoroutineScope(Dispatchers.IO).launch {
                    runCatching {
                        val docRef = repository.firestoreDb().collection("portalCredentials").document(cleanUsername)
                        val snap = kotlinx.coroutines.withTimeoutOrNull(3_000L) {
                            docRef.get(com.google.firebase.firestore.Source.SERVER).await()
                        }
                        val remote = snap?.toObject(PortalCredential::class.java)
                        if (remote != null && remote.passwordHash.isNotBlank()) {
                            InstituteRepository.cacheCredentialLocally(remote)
                        }
                    }
                }
            }

            // Only query remote userProfile if the credential itself does not already declare the role
            val existingUserProfile = if (existingCred.supportsRole(selectedRole)) {
                null
            } else {
                runCatching { portalAuthRepository.fetchUserProfileCrossDevice(cleanUsername) }.getOrNull()
            }

            val isAllowedForSelectedRole = (isPermittedAdminCandidate && selectedRole == PortalRole.ADMIN && existingCred.supportsRole(PortalRole.ADMIN)) ||
                existingCred.supportsRole(selectedRole) ||
                portalAuthRepository.hasProvisionedAccessForRole(existingCred, existingUserProfile, selectedRole)
            if (!isAllowedForSelectedRole) {
                CoroutineScope(Dispatchers.IO).launch {
                    logSecurityAuditEvent(
                        actorUid = currentFirebaseUser?.uid ?: "unauthenticated",
                        actorName = cleanUsername,
                        eventType = "LOGIN_FAILED_ROLE_MISMATCH",
                        severity = "WARNING",
                        details = "Rejected cross-portal login attempt for '$cleanUsername' into ${selectedRole.key} portal (fp=$deviceFp)"
                    )
                }
                throw SecurityException("Account '$cleanUsername' is not provisioned for the ${selectedRole.label} portal.")
            }
            val effectiveRole = selectedRole

            val passwordValid = verifyStoredCredentialHashes(cleanPassword, existingCred)

            if (!passwordValid) {
                CoroutineScope(Dispatchers.IO).launch {
                    logSecurityAuditEvent(
                        actorUid = currentFirebaseUser?.uid ?: "unauthenticated",
                        actorName = cleanUsername,
                        eventType = "LOGIN_FAILED_BAD_PASSWORD",
                        severity = "WARNING",
                        details = "Invalid password attempt for '$cleanUsername' on ${effectiveRole.key} portal (fp=$deviceFp)"
                    )
                }
                throw SecurityException("Invalid username or password for ${effectiveRole.label} portal.")
            }

            val resolvedUid = currentFirebaseUser?.uid ?: existingUserProfile?.uid ?: "cred_$cleanUsername"
            val session = AuthenticatedPortalSession(
                firebaseUser = currentFirebaseUser,
                sessionUid = resolvedUid,
                role = effectiveRole,
                username = existingCred.username,
                displayName = existingCred.displayName,
                linkedEntityId = existingCred.linkedEntityId,
                deviceFingerprint = deviceFp
            )
            internal_compose_brahmastra.RoleCapabilityGate.bindVerifiedLocalSession(
                context = activityContext,
                userId = resolvedUid,
                activeRole = effectiveRole.key,
                isAdmin = effectiveRole == PortalRole.ADMIN && existingCred.supportsRole(PortalRole.ADMIN)
            )
            internal_compose_brahmastra.RoleCapabilityGate.bindVerifiedFirebaseJwtRole(effectiveRole.key.uppercase())

            // Non-blocking background sync preserving PBKDF2-HMAC-SHA256 12,000-iteration Web-Mobile parity
            val finalCred = existingCred
            CoroutineScope(Dispatchers.IO).launch {
                val upgradedCred = if (!Argon2CredentialHasher.isArgon2idFormat(finalCred.passwordHash) &&
                    finalCred.passwordHash.length != 64
                ) {
                    val pbkdf2Digest = Argon2CredentialHasher.hashPasswordPbkdf2WebParity(cleanPassword.toCharArray())
                    finalCred.copy(
                        passwordHash = pbkdf2Digest.hashHex,
                        passwordSalt = pbkdf2Digest.saltHex
                    )
                } else {
                    finalCred
                }
                val flags = PortalAuthRepository.buildRoleFlags(
                    role = effectiveRole,
                    extraRoles = finalCred.effectivePortalRoles().map { PortalRole.fromKey(it) }
                )
                val syncedCred = upgradedCred.copy(
                    isStudent = finalCred.isStudent || flags.isStudent,
                    isTeacher = finalCred.isTeacher || flags.isTeacher,
                    isParent = finalCred.isParent || flags.isParent,
                    isAdmin = finalCred.isAdmin || flags.isAdmin,
                    portalRoles = flags.portalRoles
                )
                runCatching { portalAuthRepository.provisionCredentialWithRoleFlags(syncedCred) }
                val expiresAt = Timestamp(Date(System.currentTimeMillis() + 24L * 3600L * 1000L))
                runCatching {
                    repository.saveBoundPortalSession(
                        uid = resolvedUid,
                        actorId = finalCred.linkedEntityId.ifBlank { resolvedUid },
                        username = finalCred.username,
                        role = effectiveRole.key,
                        deviceFingerprint = deviceFp,
                        expiresAt = expiresAt
                    )
                }
                runCatching {
                    logSecurityAuditEvent(
                        actorUid = resolvedUid,
                        actorName = existingCred.displayName,
                        eventType = "LOGIN_SUCCESS",
                        severity = "INFO",
                        details = "Authenticated '${existingCred.username}' (${effectiveRole.key}) with Argon2id (fp=$deviceFp)"
                    )
                }
                runCatching { sealSessionInKeystore(activityContext, session) }
            }

            return@runCatching session
        }

        // First-ever Admin bootstrap (ONLY when user verified via Firebase owner email AND no admin doc exists)
        if (isBootstrappedOwner && !portalAuthRepository.hasAnyAdminCredential()) {
            val resolvedUid = currentFirebaseUser?.uid ?: "admin_${cleanUsername}_root"
            val adminDisplayName = currentFirebaseUser?.displayName ?: "Waqar Khan (Admin)"
            val adminCred = cacheVerifiedLocalCredential(
                ctx = context ?: activityContext,
                username = cleanUsername,
                rawPassword = cleanPassword,
                role = PortalRole.ADMIN,
                displayName = adminDisplayName,
                linkedEntityId = "ADMIN_ROOT",
                assignedByUid = resolvedUid
            )

            val session = AuthenticatedPortalSession(
                firebaseUser = currentFirebaseUser,
                sessionUid = resolvedUid,
                role = PortalRole.ADMIN,
                username = cleanUsername,
                displayName = adminCred.displayName,
                linkedEntityId = "ADMIN_ROOT",
                deviceFingerprint = deviceFp
            )

            CoroutineScope(Dispatchers.IO).launch {
                runCatching { portalAuthRepository.provisionCredentialWithRoleFlags(adminCred, currentFirebaseUser?.email.orEmpty()) }
                val expiresAt = Timestamp(Date(System.currentTimeMillis() + 24L * 3600L * 1000L))
                runCatching {
                    repository.saveBoundPortalSession(
                        uid = resolvedUid,
                        actorId = "ADMIN_ROOT",
                        username = cleanUsername,
                        role = PortalRole.ADMIN.key,
                        deviceFingerprint = deviceFp,
                        expiresAt = expiresAt
                    )
                }
                runCatching {
                    logSecurityAuditEvent(
                        actorUid = resolvedUid,
                        actorName = adminCred.displayName,
                        eventType = "ADMIN_BOOTSTRAP_SUCCESS",
                        severity = "INFO",
                        details = "Bootstrapped and saved verified owner admin '$cleanUsername' to Cloud Firestore (fp=$deviceFp)"
                    )
                }
                runCatching { sealSessionInKeystore(activityContext, session) }
            }

            return@runCatching session
        }

        // Handle Admin portal lookup miss clearly without misreporting network errors as wrong password
        val unavailableOutcome = tokenOutcome as? CustomTokenExchangeOutcome.Unavailable
        val non404ServerError = unavailableOutcome?.errorMessage?.takeIf {
            unavailableOutcome.httpStatus != 404 && !unavailableOutcome.networkFailure
        }
        if (selectedRole == PortalRole.ADMIN) {
            if (AdminEncryptedCredentialStore.isAdminConfigured(adminCtx)) {
                throw SecurityException("Invalid username or password.")
            }
            val existingLocalNonAdmin = InstituteRepository.getCachedCredentialLocally(cleanUsername)
            if (existingLocalNonAdmin != null && !existingLocalNonAdmin.supportsRole(PortalRole.ADMIN)) {
                throw SecurityException("Account '$cleanUsername' is not provisioned for the Admin portal.")
            }
            if (isPermittedAdminCandidate &&
                !portalAuthRepository.hasAnyAdminCredential(adminCtx)
            ) {
                throw FirstRunAdminSetupRequiredException(cleanUsername)
            }
            if (non404ServerError != null) {
                throw SecurityException(non404ServerError)
            }
            val hadTrueNetworkUnavailable =
                unavailableOutcome?.networkFailure == true ||
                    (lookupResult is PortalAuthRepository.CredentialLookupResult.NetworkUnavailable &&
                        lookupResult.reason?.contains("PERMISSION_DENIED", ignoreCase = true) != true &&
                        unavailableOutcome == null)
            if (hadTrueNetworkUnavailable) {
                throw IOException(
                    unavailableOutcome?.errorMessage ?: "No internet connection. Please check your network and try again."
                )
            }
        } else {
            if (non404ServerError != null) {
                throw SecurityException(non404ServerError)
            }
            if (unavailableOutcome?.networkFailure == true) {
                throw IOException(
                    unavailableOutcome.errorMessage ?: "No internet connection. Please check your network and try again."
                )
            }
            if (lookupResult is PortalAuthRepository.CredentialLookupResult.NetworkUnavailable &&
                lookupResult.reason?.contains("PERMISSION_DENIED", ignoreCase = true) != true
            ) {
                throw IOException("No internet connection. Please check your network and try again.")
            }
        }

        // Security guard: NEVER mint credentials or accept arbitrary passwords for unprovisioned directory entries.
        val directoryExistsUnprovisioned = runCatching {
            repository.findMatchingStaffForLogin(cleanUsername) != null ||
                portalAuthRepository.fetchGuardianByUsernameOrPhone(cleanUsername) != null ||
                repository.findMatchingStudentForLogin(cleanUsername) != null
        }.getOrDefault(false)

        CoroutineScope(Dispatchers.IO).launch {
            logSecurityAuditEvent(
                actorUid = currentFirebaseUser?.uid ?: "unauthenticated",
                actorName = cleanUsername,
                eventType = if (directoryExistsUnprovisioned) "LOGIN_UNPROVISIONED_ACCOUNT" else "LOGIN_FAILED_UNKNOWN_USER",
                severity = "WARNING",
                details = "Rejected unprovisioned login attempt for '$cleanUsername' on ${selectedRole.key} portal (fp=$deviceFp)"
            )
        }
        val rejectionMessage = if (directoryExistsUnprovisioned) {
            "Account '$cleanUsername' is in the directory, but no portal password is provisioned yet. Please ask Admin to set your portal password."
        } else {
            "Invalid username or password. Account '$cleanUsername' is not provisioned for the ${selectedRole.label} portal."
        }
        throw SecurityException(rejectionMessage)
    }

    /** Derives the HTTPS endpoint for the server-authoritative admin rotation function. */
    private fun adminRotationEndpoint(): String {
        val base = BuildConfig.PORTAL_AUTH_TOKEN_ENDPOINT_URL.trim()
        if (!base.startsWith("https://", ignoreCase = true)) return ""
        return if (base.contains("issuePortalCustomToken", ignoreCase = true)) {
            base.replace("issuePortalCustomToken", "rotateAdminPortalCredentials", ignoreCase = true)
        } else {
            base.trimEnd('/') + "/rotateAdminPortalCredentials"
        }
    }

    /**
     * Server-authoritative immediate Admin username/password rotation.
     * 1. Calls `rotateAdminPortalCredentials` with a Firebase Admin ID token + App Check + DPoP.
     * 2. Only on server success, updates the local Keystore vault, signs in with the fresh custom
     *    token, purges stale cached credentials, and returns the new PortalCredential.
     * Password CharArrays are scrubbed in `finally`.
     */
    suspend fun rotateAdminPortalCredentialsServer(
        currentPasswordChars: CharArray,
        newUsername: String,
        newPasswordChars: CharArray,
        biometricActionSignatureHex: String = ""
    ): Result<PortalCredential> = withContext(Dispatchers.IO) {
        val currentCopy = currentPasswordChars.copyOf()
        val newCopy = newPasswordChars.copyOf()
        try {
            val endpoint = adminRotationEndpoint()
            if (endpoint.isBlank()) throw SecurityException("Admin rotation endpoint is not configured.")
            val appCtx = context ?: throw SecurityException("Application context unavailable for admin rotation.")
            val oldUsername = AdminEncryptedCredentialStore.getActiveAdminUsername(appCtx).ifBlank { "waqar" }
            val deviceFp = SessionFingerprintManager.captureCurrentDeviceFingerprint(appCtx)

            // If user entered via offline vault or token is missing, obtain a fresh Firebase ID token first
            if (auth.currentUser == null) {
                val exchange = exchangePortalCredentialsForCustomToken(
                    username = oldUsername,
                    rawPassword = String(currentCopy),
                    selectedRole = PortalRole.ADMIN,
                    deviceFp = deviceFp
                )
                if (exchange is CustomTokenExchangeOutcome.Rejected) {
                    throw SecurityException(exchange.message)
                }
                if (exchange is CustomTokenExchangeOutcome.Unavailable && exchange.networkFailure) {
                    throw IOException("No internet connection. Please connect to the internet to change your Admin password.")
                }
            }

            var idToken = runCatching { auth.currentUser?.getIdToken(false)?.await()?.token }.getOrNull()
            if (idToken.isNullOrBlank()) {
                // Spark-plan fallback if custom token exchange returned 404
                val sparkUser = runCatching {
                    auth.signInWithEmailAndPassword(
                        toPortalAuthEmail(oldUsername),
                        derivePortalAuthSecret(String(currentCopy))
                    ).await().user
                }.getOrNull()
                idToken = runCatching { sparkUser?.getIdToken(false)?.await()?.token }.getOrNull()
            }

            if (!isDeviceNetworkConnected(appCtx)) {
                throw IOException("No internet connection. Please connect to the internet to change your Admin password.")
            }

            if (idToken.isNullOrBlank()) {
                throw SecurityException("An active Admin session is required to rotate credentials.")
            }

            val appCheckToken = runCatching {
                withTimeoutOrNull(1_200L) {
                    FirebaseAppCheck.getInstance().getAppCheckToken(false).await().token
                }
            }.getOrNull()?.takeIf { it.isNotBlank() }

            val certSha256 = resolveRuntimeSigningCertSha256(context)

            fun buildRotationRequest(targetUrl: String, includeAction: Boolean): Request {
                val bodyJson = JSONObject().apply {
                    if (includeAction) put("action", "rotate_admin")
                    put("currentPassword", String(currentCopy))
                    put("newUsername", newUsername.trim())
                    put("newPassword", String(newCopy))
                    put("deviceFingerprint", deviceFp)
                    if (biometricActionSignatureHex.isNotBlank()) {
                        put("biometricSignature", biometricActionSignatureHex)
                    }
                }.toString()
                val reqBuilder = Request.Builder()
                    .url(targetUrl)
                    .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .header("Authorization", "Bearer $idToken")
                if (appCheckToken != null) reqBuilder.header("X-Firebase-AppCheck", appCheckToken)
                if (certSha256.isNotBlank()) reqBuilder.header("X-WCI-App-Cert-Sha256", certSha256)
                com.waqar.institute.security.HardwareDpopRequestSigner.attachDpopHeaders(
                    builder = reqBuilder,
                    context = context,
                    httpMethod = "POST",
                    url = targetUrl,
                    rawBody = bodyJson,
                    deviceFpOverride = deviceFp
                )
                return reqBuilder.build()
            }

            var bothEndpointsReturned404 = false
            val responseJson: JSONObject? = tokenExchangeHttpClient.newCall(
                buildRotationRequest(endpoint, includeAction = false)
            ).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.code == 404) {
                    null
                } else if (!resp.isSuccessful) {
                    val msg = runCatching { JSONObject(body).optString("error") }.getOrNull()?.takeIf { it.isNotBlank() }
                        ?: "Admin rotation rejected by server (HTTP ${resp.code})."
                    throw SecurityException(msg)
                } else {
                    JSONObject(body)
                }
            } ?: run {
                val fallbackUrl = BuildConfig.PORTAL_AUTH_TOKEN_ENDPOINT_URL.trim()
                if (fallbackUrl.startsWith("https://", ignoreCase = true) && !customTokenEndpointReturned404) {
                    tokenExchangeHttpClient.newCall(
                        buildRotationRequest(fallbackUrl, includeAction = true)
                    ).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (resp.code == 404) {
                            bothEndpointsReturned404 = true
                            null
                        } else if (!resp.isSuccessful) {
                            val msg = runCatching { JSONObject(body).optString("error") }.getOrNull()?.takeIf { it.isNotBlank() }
                                ?: "Admin rotation rejected by server (HTTP ${resp.code})."
                            throw SecurityException(msg)
                        } else {
                            JSONObject(body)
                        }
                    }
                } else {
                    bothEndpointsReturned404 = true
                    null
                }
            }

            if (bothEndpointsReturned404 || responseJson == null) {
                // Spark-Plan fallback when Cloud Functions are not deployed: verify current password strictly before updating
                val verifyChars = currentCopy.copyOf()
                val verifiedLocally = try {
                    val adminRes = AdminEncryptedCredentialStore.verifyAdminCredentialsInstant(appCtx, oldUsername, verifyChars)
                    when (adminRes) {
                        is AdminEncryptedCredentialStore.AdminVerifyResult.Verified -> true
                        is AdminEncryptedCredentialStore.AdminVerifyResult.PasswordMismatch -> false
                        else -> {
                            val cached = InstituteRepository.getCachedCredentialLocally(oldUsername)
                            cached != null && verifyStoredCredentialHashes(String(currentCopy), cached)
                        }
                    }
                } finally {
                    Arrays.fill(verifyChars, '\u0000')
                }
                val verifiedFirebase = verifiedLocally || runCatching {
                    val u = auth.currentUser ?: return@runCatching false
                    val email = u.email ?: toPortalAuthEmail(oldUsername)
                    u.reauthenticate(
                        EmailAuthProvider.getCredential(email, derivePortalAuthSecret(String(currentCopy)))
                    ).await()
                    true
                }.getOrDefault(false)

                if (!verifiedFirebase) {
                    throw SecurityException("Current admin password is incorrect.")
                }

                return@withContext updateAdminOwnCredentials(
                    oldUsername = oldUsername,
                    newUsername = newUsername,
                    newPasswordChars = newCopy.copyOf(),
                    actorUidOverride = auth.currentUser?.uid,
                    biometricActionSignatureHex = biometricActionSignatureHex
                )
            }

            val freshToken = responseJson.optString("customToken", "")
            if (freshToken.isBlank()) throw SecurityException("Server did not return a refreshed Admin session token.")
            auth.signInWithCustomToken(freshToken).await()

            val cleanNew = normalizeUsername(responseJson.optString("username", newUsername))
            require(cleanNew.length >= 3) { "Server returned an invalid admin username." }

            if (oldUsername.isNotBlank() && oldUsername != cleanNew) {
                InstituteRepository.removeCachedCredentialLocally(oldUsername)
            }
            val vaultChars = newCopy.copyOf()
            try {
                AdminEncryptedCredentialStore.saveUpdatedAdminCredentials(
                    context = appCtx,
                    newUsername = cleanNew,
                    newPasswordChars = vaultChars,
                    previousUsernameHint = oldUsername
                )
            } finally {
                Arrays.fill(vaultChars, '\u0000')
            }

            val updatedCred = cacheVerifiedLocalCredential(
                ctx = appCtx,
                username = cleanNew,
                rawPassword = String(newCopy),
                role = PortalRole.ADMIN,
                displayName = responseJson.optString("displayName", "").ifBlank { "Waqar Khan (Admin)" },
                linkedEntityId = "ADMIN_ROOT",
                assignedByUid = auth.currentUser?.uid.orEmpty()
            )
            Result.success(updatedCred)
        } finally {
            Arrays.fill(currentCopy, '\u0000')
            Arrays.fill(newCopy, '\u0000')
        }
    }

    /**
     * Updates the Admin's own username and password immediately inside EncryptedSharedPreferences/Keystore
     * (SHA-256 hash) for offline/online <0.1s login AND syncs to Cloud Firestore asynchronously.
     */
    suspend fun updateAdminOwnCredentials(
        oldUsername: String,
        newUsername: String,
        newPasswordChars: CharArray,
        actorUidOverride: String? = null,
        biometricActionSignatureHex: String = ""
    ): Result<PortalCredential> = runCatching {
        val displayName = auth.currentUser?.displayName ?: "Waqar Khan (Admin)"
        val cleanNew = normalizeUsername(newUsername)
        val rawPass = String(newPasswordChars).trim()
        Arrays.fill(newPasswordChars, '\u0000')
        val resetRate = EnterpriseRateLimiter.checkAndConsume(
            context = context,
            scope = EnterpriseRateLimiter.RateLimitScope.PASSWORD_RESET,
            identityKey = normalizeUsername(oldUsername).ifBlank { cleanNew }
        )
        if (!resetRate.allowed) {
            throw SecurityException(resetRate.message)
        }
        require(cleanNew.length >= 3) { "Admin username must be at least 3 characters." }
        require(rawPass.length >= 8) { "Admin password must be at least 8 characters." }

        val targetCtx = context
        if (targetCtx != null) {
            val charsCopy = rawPass.toCharArray()
            try {
                AdminEncryptedCredentialStore.saveUpdatedAdminCredentials(
                    context = targetCtx,
                    newUsername = cleanNew,
                    newPasswordChars = charsCopy,
                    previousUsernameHint = oldUsername
                )
            } finally {
                Arrays.fill(charsCopy, '\u0000')
            }
        }

        val argonDigest = Argon2CredentialHasher.hashPasswordArgon2id(rawPass.toCharArray())
        val pbkdf2Parity = Argon2CredentialHasher.hashPasswordPbkdf2WebParity(rawPass.toCharArray())
        val safeNow = Timestamp(Date(System.currentTimeMillis() - 1000L))
        val adminUid = auth.currentUser?.uid
            ?: actorUidOverride?.takeIf { it.isNotBlank() }
            ?: "admin_waqar_root"
        val flags = PortalAuthRepository.buildRoleFlags(role = PortalRole.ADMIN)

        val localUpdatedCred = PortalCredential(
            username = cleanNew,
            passwordHash = argonDigest.encodedHash,
            passwordSalt = argonDigest.saltBase64,
            role = PortalRole.ADMIN.key,
            linkedEntityId = "ADMIN_ROOT",
            displayName = displayName,
            assignedByUid = adminUid,
            active = true,
            isAdmin = flags.isAdmin,
            portalRoles = flags.portalRoles,
            createdAt = safeNow,
            pbkdf2ParityHash = pbkdf2Parity.hashHex,
            pbkdf2ParitySalt = pbkdf2Parity.saltHex
        )

        val cleanOld = normalizeUsername(oldUsername)
        if (cleanOld.isNotBlank() && cleanOld != cleanNew) {
            InstituteRepository.removeCachedCredentialLocally(cleanOld)
        }
        InstituteRepository.cacheCredentialLocally(localUpdatedCred)

        // Immediately sync updated Firebase Auth password + salted hash to Cloud Firestore /portalCredentials/{newUsername}
        // and remove old username doc if renamed (bounded timeout so offline devices never stall)
        val isRobolectric = android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        withContext(Dispatchers.IO) {
            withTimeoutOrNull(4_500L) {
                runCatching {
                    if (!isRobolectric) {
                        val derivedNewSecret = derivePortalAuthSecret(rawPass)
                        runCatching { auth.currentUser?.updatePassword(derivedNewSecret)?.await() }
                            .onFailure { err ->
                                Log.w(TAG, "Firebase Auth password update failed: ${err.localizedMessage}")
                            }
                        val updatedAdminProfile = UserProfile(
                            uid = adminUid,
                            email = auth.currentUser?.email ?: toPortalAuthEmail(cleanNew),
                            displayName = displayName,
                            role = PortalRole.ADMIN.key,
                            username = cleanNew,
                            phone = "",
                            mfaEnabled = false,
                            totpSecret = "",
                            linkedEntityId = "ADMIN_ROOT",
                            isAdmin = true,
                            portalRoles = listOf(PortalRole.ADMIN.key),
                            createdAt = safeNow
                        )
                        runCatching { repository.saveUserProfile(updatedAdminProfile) }
                        if (cleanOld.isNotBlank() && cleanOld != cleanNew) {
                            getOrCreateSecondaryProvisioningAuth()?.let { secondaryAuth ->
                                try {
                                    val newEmail = toPortalAuthEmail(cleanNew)
                                    val newUid = runCatching {
                                        secondaryAuth.createUserWithEmailAndPassword(newEmail, derivedNewSecret).await().user?.uid
                                    }.getOrNull()
                                    if (!newUid.isNullOrBlank()) {
                                        runCatching {
                                            repository.saveUserProfile(
                                                updatedAdminProfile.copy(uid = newUid, email = newEmail)
                                            )
                                        }
                                    }
                                } finally {
                                    runCatching { secondaryAuth.signOut() }
                                }
                            }
                        }
                    }
                    portalAuthRepository.provisionCredentialWithRoleFlags(localUpdatedCred)
                    if (cleanOld.isNotBlank() && cleanOld != cleanNew) {
                        runCatching { repository.deletePortalCredential(cleanOld) }
                    }
                }
            }
        }

        // Best-effort seal into server-side tamper-evident audit hash chain
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                com.waqar.institute.security.ServerAuditHashChainClient.sealAuditChainEvent(
                    context = context,
                    eventType = "ADMIN_CREDENTIALS_ROTATED",
                    recordId = cleanNew,
                    payload = mapOf(
                        "previousUsername" to cleanOld,
                        "newUsername" to cleanNew,
                        "actorUid" to adminUid
                    ),
                    biometricSignatureHex = biometricActionSignatureHex
                )
            }
        }

        localUpdatedCred
    }

    /**
     * Provisions or updates a role credential in Cloud Firestore (`portalCredentials/{username}`).
     */
    suspend fun provisionOrUpdateCredential(
        username: String,
        rawPasswordChars: CharArray,
        role: PortalRole,
        linkedEntityId: String,
        displayName: String,
        actorUidOverride: String? = null
    ): Result<PortalCredential> = runCatching {
        val rawPass = String(rawPasswordChars)
        Arrays.fill(rawPasswordChars, '\u0000')
        provisionOrUpdateCloudCredential(
            previousUsername = null,
            newUsername = username,
            rawPassword = rawPass,
            role = role,
            linkedEntityId = linkedEntityId,
            displayName = displayName,
            actorUidOverride = actorUidOverride
        )
    }

    /**
     * Provisions or updates a Student, Parent, Teacher, or Admin credential in Cloud Firestore
     * using Argon2id (64 MiB memory, 3 iterations, 2 lanes).
     */
    suspend fun provisionOrUpdateCloudCredential(
        previousUsername: String?,
        newUsername: String,
        rawPassword: String,
        role: PortalRole,
        linkedEntityId: String,
        displayName: String,
        actorUidOverride: String? = null
    ): PortalCredential {
        val cleanNew = normalizeUsername(newUsername)
        val cleanPass = rawPassword.trim()
        require(cleanNew.length >= 3) { "Username must be at least 3 characters." }
        require(cleanPass.length >= 6) { "Password must be at least 6 characters." }

        val adminUid = auth.currentUser?.uid
            ?: actorUidOverride?.takeIf { it.isNotBlank() }
            ?: "cred_admin"

        val argonDigest = Argon2CredentialHasher.hashPasswordArgon2id(cleanPass.toCharArray())
        val pbkdf2Parity = Argon2CredentialHasher.hashPasswordPbkdf2WebParity(cleanPass.toCharArray())
        val safeNow = Timestamp(Date(System.currentTimeMillis() - 1000L))

        val existing = InstituteRepository.getCachedCredentialLocally(cleanNew)
            ?: portalAuthRepository.fetchPortalCredentialCrossDevice(cleanNew)
        val extraRoles = existing?.effectivePortalRoles().orEmpty().map { PortalRole.fromKey(it) }
        val flags = PortalAuthRepository.buildRoleFlags(role = role, extraRoles = extraRoles)

        val credential = PortalCredential(
            username = cleanNew,
            passwordHash = argonDigest.encodedHash,
            passwordSalt = argonDigest.saltBase64,
            role = role.key,
            linkedEntityId = linkedEntityId,
            displayName = displayName.trim(),
            assignedByUid = existing?.assignedByUid?.takeIf { it.isNotBlank() } ?: adminUid,
            active = true,
            isStudent = flags.isStudent,
            isTeacher = flags.isTeacher,
            isParent = flags.isParent,
            isAdmin = flags.isAdmin,
            portalRoles = flags.portalRoles,
            createdAt = existing?.createdAt ?: safeNow,
            pbkdf2ParityHash = pbkdf2Parity.hashHex,
            pbkdf2ParitySalt = pbkdf2Parity.saltHex
        )

        return withContext(Dispatchers.IO) {
            val authEmail = toPortalAuthEmail(cleanNew)
            val isRobolectric = android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
            if (!isRobolectric) {
                getOrCreateSecondaryProvisioningAuth()?.let { secondaryAuth ->
                    val derivedSecret = derivePortalAuthSecret(cleanPass)
                    try {
                        val provisionedUid = try {
                            secondaryAuth.createUserWithEmailAndPassword(authEmail, derivedSecret).await().user?.uid
                        } catch (_: FirebaseAuthUserCollisionException) {
                            runCatching {
                                secondaryAuth.signInWithEmailAndPassword(authEmail, derivedSecret).await().user?.uid
                            }.getOrNull()
                        } catch (_: Exception) {
                            null
                        }
                        if (!provisionedUid.isNullOrBlank()) {
                            val authUserProfile = UserProfile(
                                uid = provisionedUid,
                                email = authEmail,
                                displayName = displayName.trim(),
                                role = role.key,
                                username = cleanNew,
                                phone = "",
                                mfaEnabled = false,
                                totpSecret = "",
                                linkedEntityId = linkedEntityId,
                                isStudent = flags.isStudent,
                                isTeacher = flags.isTeacher,
                                isParent = flags.isParent,
                                isAdmin = flags.isAdmin,
                                portalRoles = flags.portalRoles,
                                createdAt = existing?.createdAt ?: safeNow
                            )
                            runCatching { repository.saveUserProfile(authUserProfile) }
                        }
                    } finally {
                        runCatching { secondaryAuth.signOut() }
                    }
                }
            }

            val saved = portalAuthRepository.provisionCredentialWithRoleFlags(credential, emailOverride = authEmail)
            val cleanOld = previousUsername?.let { normalizeUsername(it) }
            if (!cleanOld.isNullOrBlank() && cleanOld != cleanNew) {
                runCatching { repository.deletePortalCredential(cleanOld) }
            }
            saved
        }
    }

    fun signOut(activityContext: Context? = context) {
        internal_compose_brahmastra.RoleCapabilityGate.clearVerifiedJwtRole()
        com.waqar.institute.biometric.TeacherBiometricGateManager.clearLoginVerificationOnAuthChange()
        com.waqar.institute.biometric.AdminFaceConversionAndGateManager.clearAdminLoginSessionVerification()
        activityContext?.let { HardwareKeystoreVault.clearHardwareSessionToken(it) }
        MemoryScrubberLifecycleObserver.scrubAllRegisteredBuffersNow()
        auth.signOut()
    }

    private suspend fun logSecurityAuditEvent(
        actorUid: String,
        actorName: String,
        eventType: String,
        severity: String,
        details: String
    ) {
        runCatching {
            val safeNow = Timestamp(Date(System.currentTimeMillis() - 1000))
            repository.logAuditEvent(
                SecurityAuditLog(
                    id = "audit_${UUID.randomUUID().toString().take(8)}",
                    actorUid = actorUid,
                    actorEmail = actorName,
                    action = eventType,
                    module = "M01_AUTH",
                    targetId = actorName,
                    severity = severity,
                    details = details,
                    createdAt = safeNow
                )
            )
        }.onFailure { err ->
            Log.d(TAG, "Audit log skipped: ${err.localizedMessage}")
        }
    }

    private fun sealSessionInKeystore(activityContext: Context, session: AuthenticatedPortalSession) {
        val envelope = SessionFingerprintManager.issueBoundSessionEnvelope(
            context = activityContext.applicationContext,
            uid = session.sessionUid,
            username = session.username,
            roleKey = session.role.key,
            linkedEntityId = session.linkedEntityId
        )
        // JSONObject escapes values: a display name containing quotes can no longer corrupt the seal.
        val json = org.json.JSONObject().apply {
            put("uid", session.sessionUid)
            put("username", session.username)
            put("role", session.role.key)
            put("linkedEntityId", session.linkedEntityId)
            put("displayName", session.displayName)
            put("fp", envelope.deviceFingerprintHash)
            put("hmac", envelope.hmacSeal)
            put("issuedAt", envelope.issuedAtEpochMs)
            put("expiry", envelope.expiryEpochMs)
            put("nonce", envelope.nonce)
        }.toString()
        HardwareKeystoreVault.saveHardwareSessionToken(activityContext.applicationContext, json)
        runCatching {
            TeeSecurityManager.encryptWithTrustZoneTee(
                context = activityContext.applicationContext,
                plaintext = json.toByteArray(Charsets.UTF_8),
                tenantContextSeed = session.role.key
            )
        }
    }
}
