package com.example.security

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Behavioral security tests covering Phase 1A fail-closed fixes (existing-API surface;
 * additional restart/mock/Phase-1B tests are added alongside their APIs).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase1SecurityHardeningTddTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        Rfc6238TotpValidator.clearReplayCacheForTests()
        SessionFingerprintManager.clearReplayCacheForTests()
        RaspAndRootShieldManager.clearForTestsIfAny()
    }

    @After
    fun tearDown() {
        Rfc6238TotpValidator.clearReplayCacheForTests()
        SessionFingerprintManager.clearReplayCacheForTests()
        RaspAndRootShieldManager.clearForTestsIfAny()
    }

    @Test
    fun `fix1 institute view model assigns no predictable placeholder TOTP secret when unprovisioned`() {
        val candidatePaths = listOf(
            "app/src/main/java/com/example/viewmodel/InstituteViewModel.kt",
            "src/main/java/com/example/viewmodel/InstituteViewModel.kt"
        )
        val vmFile = candidatePaths.map { File(it) }.first { it.exists() }
        val text = vmFile.readText()
        assertFalse(
            "InstituteViewModel must not assign JBSWY3DPEHPK3PXP fallback",
            text.contains("JBSWY3DPEHPK3PXP")
        )
        assertFalse(
            "InstituteViewModel must not default new/unprovisioned profiles to WCI2026TOTP",
            text.contains("?: \"WCI2026TOTP\"")
        )
    }

    @Test
    fun `fix2 totp replay persists in encrypted prefs and 0-arg clearReplayCacheForTests clears persisted storage`() {
        val secret = Rfc6238TotpValidator.generateBase32Secret(20)
        val now = 1_700_000_000_000L
        val code = Rfc6238TotpValidator.generateCurrentCode(secret, now)

        assertTrue(Rfc6238TotpValidator.verifyCode(secret, code, now, context = context))
        assertFalse(Rfc6238TotpValidator.verifyCode(secret, code, now, context = context))

        val persisted = HardwareKeystoreVault.openEncryptedPreferences(context)
            .getString("rfc6238_totp_consumed_v1", null)
        assertNotNull("Consumed TOTP entry must be persisted in encrypted prefs", persisted)
        assertTrue("Persisted replay blob must not be empty", !persisted.isNullOrBlank())

        // Test isolation: 0-arg reset after context-backed verify must clear persisted storage too
        Rfc6238TotpValidator.clearReplayCacheForTests()
        assertTrue(
            "Same code should verify again after full test cache clear",
            Rfc6238TotpValidator.verifyCode(secret, code, now, context = context)
        )
    }

    @Test
    fun `fix3 and fix4 spoofed HMAC or mismatched device fingerprint never consumes valid session nonce and revocations persist`() {
        val env = SessionFingerprintManager.issueBoundSessionEnvelope(
            context = context,
            uid = "student-42",
            username = "ali",
            roleKey = "student",
            linkedEntityId = "S-42"
        )

        // Spoofed HMAC must fail without burning env.nonce
        assertFalse(
            SessionFingerprintManager.verifySessionEnvelope(
                context = context,
                envelope = env.copy(hmacSeal = "f".repeat(64)),
                expectedRoleKey = "student"
            )
        )

        // Mismatched device fingerprint must fail without burning env.nonce
        assertFalse(
            SessionFingerprintManager.verifySessionEnvelope(
                context = context,
                envelope = env.copy(deviceFingerprintHash = "0".repeat(32)),
                expectedRoleKey = "student"
            )
        )

        // Wrong role escalation must fail without burning env.nonce
        assertFalse(
            SessionFingerprintManager.verifySessionEnvelope(
                context = context,
                envelope = env,
                expectedRoleKey = "admin"
            )
        )

        // Legitimate envelope still verifies because valid nonce was NOT burned by spoofed attempts
        assertTrue(
            "Valid nonce must remain unconsumed after failed HMAC/fingerprint/role attempts",
            SessionFingerprintManager.verifySessionEnvelope(
                context = context,
                envelope = env,
                expectedRoleKey = "student"
            )
        )

        // Immediate replay of consumed valid nonce must fail
        assertFalse(
            "Replayed consumed nonce must be rejected",
            SessionFingerprintManager.verifySessionEnvelope(
                context = context,
                envelope = env,
                expectedRoleKey = "student"
            )
        )

        // Revocation persists in encrypted preferences
        SessionFingerprintManager.revokeSession(context, "student-42")
        val prefs = HardwareKeystoreVault.openEncryptedPreferences(context)
        val persistedNonces = prefs.getString("sfm_consumed_nonces_v1", null).orEmpty()
        val persistedRevoked = prefs.getString("sfm_revoked_tokens_v1", null).orEmpty()
        assertTrue("Consumed nonce must be persisted", persistedNonces.contains(env.nonce))
        assertTrue("Revoked token must be persisted", persistedRevoked.contains("student-42"))
    }

    @Test
    fun `fix8 rasp shield starts uninitialized in fail-secure state`() {
        RaspAndRootShieldManager.clearForTestsIfAny()
        assertFalse(RaspAndRootShieldManager.isRaspProtectionActive())
        assertTrue(RaspAndRootShieldManager.isFailSecure())
    }
}
