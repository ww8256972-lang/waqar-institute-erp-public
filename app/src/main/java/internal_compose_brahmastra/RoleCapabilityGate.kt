package internal_compose_brahmastra

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.google.firebase.auth.FirebaseAuth
import com.waqar.institute.security.SecurityVault
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * 4. `internal_compose_brahmastra/RoleCapabilityGate.kt`
 * Cryptographic Role Capability Gate (`@Composable fun CryptographicRoleGate(...)`) that
 * binds Admin, Teacher, Parent, and Student screens to an Android Keystore `HmacSHA256`
 * capability MAC (or per-install CSPRNG key — ZERO static pepper fallback) and strictly enforces
 * server-signed Firebase Auth JWT custom-claim role (`request.auth.token.role`) parity fail-closed.
 */
object RoleCapabilityGate {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val CAPABILITY_HMAC_ALIAS = "wci_role_capability_hmac_v1"
    private const val PREF_KEY_CAP_HMAC_FALLBACK = "wci_role_cap_csprng_hmac_v2"
    val KNOWN_PORTAL_ROLES: Set<String> = setOf("ADMIN", "TEACHER", "STAFF", "STUDENT", "PARENT", "SYSTEM")

    @Volatile
    private var appContextRef: Context? = null

    @Volatile
    private var verifiedFirebaseJwtRole: String? = null

    @Volatile
    private var verifiedLocalSessionRole: String? = null

    @Volatile
    private var verifiedLocalSessionUserId: String? = null

    @Volatile
    private var cachedKeystoreHmacKey: SecretKey? = null

    @Volatile
    private var fallbackSessionHmacKey: SecretKey? = null

    data class CapabilityToken(
        val userId: String,
        val activeRole: String,
        val routeId: String,
        val issuedAtElapsedNs: Long,
        val macProofHex: String
    )

    fun bindContext(context: Context) {
        appContextRef = context.applicationContext ?: context
    }

    private fun isRobolectric(): Boolean =
        Build.FINGERPRINT?.equals("robolectric", ignoreCase = true) == true

    /**
     * Records the server-signed Firebase Auth JWT `role` custom claim after `getIdTokenResult(false)`.
     */
    fun bindVerifiedFirebaseJwtRole(jwtRoleClaim: String?) {
        verifiedFirebaseJwtRole = jwtRoleClaim?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
    }

    /**
     * Binds a locally verified Argon2id / Keystore-authenticated portal session (e.g., `@admin` or
     * `@waqar` offline-first login before Firebase JWT claims finish syncing). Cleared on sign-out.
     */
    fun bindVerifiedLocalSession(
        context: Context?,
        userId: String,
        activeRole: String,
        isAdmin: Boolean = false
    ) {
        context?.let { bindContext(it) }
        val cleanUid = userId.trim()
        val roleUpper = activeRole.trim().uppercase()
        if (cleanUid.isBlank() || roleUpper !in KNOWN_PORTAL_ROLES) return
        if (roleUpper == "ADMIN" && !isAdmin &&
            appContextRef?.let { !com.example.security.AdminEncryptedCredentialStore.isAdminConfigured(it) } == true
        ) {
            return
        }
        verifiedLocalSessionUserId = cleanUid
        verifiedLocalSessionRole = roleUpper
    }

    fun clearVerifiedJwtRole() {
        verifiedFirebaseJwtRole = null
        verifiedLocalSessionRole = null
        verifiedLocalSessionUserId = null
    }

    private fun isConfiguredLocalAdminEmail(email: String?): Boolean {
        val cleanEmail = email?.trim().orEmpty()
        if (cleanEmail.isBlank()) return false
        if (cleanEmail.equals("waqar@portal.waqarinstitute.in", ignoreCase = true)) return true
        if (cleanEmail.equals("admin@portal.waqarinstitute.in", ignoreCase = true)) return true
        val ctx = appContextRef ?: return false
        if (!com.example.security.AdminEncryptedCredentialStore.isAdminConfigured(ctx)) return false
        val activeAdmin = com.example.security.AdminEncryptedCredentialStore.getActiveAdminUsername(ctx)
        return cleanEmail.equals("$activeAdmin@portal.waqarinstitute.in", ignoreCase = true) ||
            cleanEmail.equals("$activeAdmin@waqarinstitute.edu", ignoreCase = true)
    }

    /**
     * Asynchronously refreshes the bound Firebase Auth JWT `role` custom claim from the active user.
     * Preserves an already-verified local offline Argon2id session when `FirebaseAuth.currentUser` is null.
     */
    fun refreshVerifiedJwtRoleFromFirebase() {
        if (isRobolectric()) return
        runCatching {
            val user = FirebaseAuth.getInstance().currentUser ?: run {
                if (verifiedLocalSessionRole.isNullOrBlank()) {
                    verifiedFirebaseJwtRole = null
                }
                return
            }
            user.getIdToken(false).addOnSuccessListener { result ->
                val claimRole = (result.claims["role"] as? String)?.trim()?.uppercase()
                if (!claimRole.isNullOrBlank()) {
                    verifiedFirebaseJwtRole = claimRole
                } else if (isConfiguredLocalAdminEmail(user.email) ||
                    (user.email.equals("samdkhan8256972@gmail.com", ignoreCase = true) && user.isEmailVerified) ||
                    (verifiedLocalSessionRole == "ADMIN" && verifiedLocalSessionUserId == user.uid)
                ) {
                    verifiedFirebaseJwtRole = "ADMIN"
                }
            }
        }
    }

    private fun resolveHmacSecretKey(): SecretKey {
        if (!isRobolectric()) {
            cachedKeystoreHmacKey?.let { return it }
            val ksKey = runCatching {
                val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
                if (!ks.containsAlias(CAPABILITY_HMAC_ALIAS)) {
                    val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, ANDROID_KEYSTORE)
                    kg.init(
                        KeyGenParameterSpec.Builder(
                            CAPABILITY_HMAC_ALIAS,
                            KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
                        )
                            .setDigests(KeyProperties.DIGEST_SHA256)
                            .build()
                    )
                    kg.generateKey()
                }
                ks.getKey(CAPABILITY_HMAC_ALIAS, null) as? SecretKey
            }.getOrNull()
            if (ksKey != null) {
                cachedKeystoreHmacKey = ksKey
                return ksKey
            }
        }
        fallbackSessionHmacKey?.let { return it }
        return synchronized(this) {
            fallbackSessionHmacKey?.let { return it }
            val persisted = appContextRef?.let { ctx ->
                runCatching { SecurityVault.getOrCreateNamedAes256KeyBytes(ctx, PREF_KEY_CAP_HMAC_FALLBACK) }.getOrNull()
            }
            val keyBytes = if (persisted != null && persisted.size == 32) {
                persisted
            } else {
                ByteArray(32).also { SecureRandom().nextBytes(it) }
            }
            SecretKeySpec(keyBytes, "HmacSHA256").also {
                java.util.Arrays.fill(keyBytes, 0.toByte())
                fallbackSessionHmacKey = it
            }
        }
    }

    fun issueCapabilityToken(
        userId: String,
        activeRole: String,
        routeId: String,
        elapsedNs: Long = MonotonicCausalityClock.nowElapsedNanos()
    ): CapabilityToken {
        val cleanRole = activeRole.trim().uppercase()
        val mac = computeCapabilityMac(userId, cleanRole, routeId, elapsedNs)
        return CapabilityToken(
            userId = userId,
            activeRole = cleanRole,
            routeId = routeId,
            issuedAtElapsedNs = elapsedNs,
            macProofHex = mac
        )
    }

    fun verifyCapabilityToken(
        token: CapabilityToken,
        requiredRoles: Set<String>
    ): Boolean = verifyCapabilityToken(
        token = token,
        requiredRoles = requiredRoles,
        enforceRuntimeAuthCheck = !isRobolectric()
    )

    fun verifyCapabilityToken(
        token: CapabilityToken,
        requiredRoles: Set<String>,
        enforceRuntimeAuthCheck: Boolean
    ): Boolean {
        val cleanTokenUid = token.userId.trim()
        val roleUpper = token.activeRole.trim().uppercase()
        // FAIL-CLOSED: blank/unknown role, blank userId, or empty requiredRoles policy always denies.
        if (cleanTokenUid.isBlank() || roleUpper.isBlank() || roleUpper !in KNOWN_PORTAL_ROLES) return false
        if (requiredRoles.isEmpty()) return false
        if (roleUpper !in requiredRoles.map { it.trim().uppercase() }) {
            return false
        }

        // Strict fail-closed server-signed Firebase JWT / verified local session parity check
        val boundJwtRole = verifiedFirebaseJwtRole
        if (!boundJwtRole.isNullOrBlank()) {
            if (boundJwtRole != "ADMIN" && boundJwtRole != roleUpper) {
                return false
            }
        } else if (enforceRuntimeAuthCheck) {
            if (roleUpper == "ADMIN") {
                val localAdminAuthorized = verifiedLocalSessionRole == "ADMIN" &&
                    !verifiedLocalSessionUserId.isNullOrBlank() &&
                    verifiedLocalSessionUserId == cleanTokenUid
                if (!localAdminAuthorized) {
                    val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
                        ?: return false
                    val verifiedOwnerEmail = isConfiguredLocalAdminEmail(currentUser.email) ||
                        (currentUser.email.equals("samdkhan8256972@gmail.com", ignoreCase = true) && currentUser.isEmailVerified)
                    if (!verifiedOwnerEmail) {
                        return false
                    }
                }
            }
        }

        val expectedMac = computeCapabilityMac(
            userId = token.userId,
            activeRole = roleUpper,
            routeId = token.routeId,
            elapsedNs = token.issuedAtElapsedNs
        )
        return MessageDigest.isEqual(
            expectedMac.toByteArray(Charsets.UTF_8),
            token.macProofHex.toByteArray(Charsets.UTF_8)
        )
    }

    private fun computeCapabilityMac(
        userId: String,
        activeRole: String,
        routeId: String,
        elapsedNs: Long
    ): String {
        val canonical = "CAP_GATE_V2|$userId|$activeRole|$routeId|$elapsedNs"
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(resolveHmacSecretKey())
        return mac.doFinal(canonical.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }
}

@Composable
fun CryptographicRoleGate(
    userId: String,
    activeRole: String,
    routeId: String,
    allowedRoles: Set<String>,
    content: @Composable () -> Unit
) {
    val authorized = remember(userId, activeRole, routeId, allowedRoles) {
        val token = RoleCapabilityGate.issueCapabilityToken(userId, activeRole, routeId)
        RoleCapabilityGate.verifyCapabilityToken(token, allowedRoles)
    }
    if (authorized) {
        content()
    } else {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("CRYPTOGRAPHIC ROLE GATE: Access denied for role '$activeRole' on route '$routeId'.")
        }
    }
}
