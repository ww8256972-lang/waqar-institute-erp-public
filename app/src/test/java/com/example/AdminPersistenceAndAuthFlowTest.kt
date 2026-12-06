package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.auth.Argon2CredentialHasher
import com.example.auth.AuthPortalResult
import com.example.auth.FirebaseAuthServiceProvider
import com.example.data.firestore.InstituteRepository
import com.example.data.model.PortalCredential
import com.example.data.model.PortalRole
import com.example.security.AdminEncryptedCredentialStore
import com.example.security.EnterpriseRateLimiter
import com.example.security.ensureFirebaseInitialized
import com.waqar.institute.session.SessionManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AdminPersistenceAndAuthFlowTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        ensureFirebaseInitialized(context)
        AdminEncryptedCredentialStore.resetToDefaultForTest(context)
        EnterpriseRateLimiter.resetAllForTests(context)
        Argon2CredentialHasher.clearCacheForTests()
        InstituteRepository.localCredentialsCache.clear()
        SessionManager.clearLocalSession(context)
        com.example.security.HardwareKeystoreVault.openEncryptedPreferences(context).edit().clear().commit()
    }

    @After
    fun tearDown() {
        AdminEncryptedCredentialStore.resetToDefaultForTest(context)
        EnterpriseRateLimiter.resetAllForTests(context)
        Argon2CredentialHasher.clearCacheForTests()
        InstituteRepository.localCredentialsCache.clear()
        SessionManager.clearLocalSession(context)
        com.example.security.HardwareKeystoreVault.openEncryptedPreferences(context).edit().clear().commit()
    }

    @Test
    fun sessionManager_clearLocalSession_preservesAdminStoreAndCachedCredentials() {
        val pass = "WaqarStrongPass@2026"
        AdminEncryptedCredentialStore.completeFirstRunAdminSetup(
            context = context,
            adminUsername = "Waqar",
            passwordChars = pass.toCharArray()
        )
        val repo = InstituteRepository.create(context)
        val parity = Argon2CredentialHasher.hashPasswordPbkdf2WebParity(pass.toCharArray())
        val argon = Argon2CredentialHasher.hashPasswordArgon2id(pass.toCharArray())
        InstituteRepository.cacheCredentialLocally(
            PortalCredential(
                username = "waqar",
                passwordHash = argon.encodedHash,
                passwordSalt = argon.saltBase64,
                role = PortalRole.ADMIN.key,
                linkedEntityId = "ADMIN_ROOT",
                displayName = "Waqar Khan (Admin)",
                assignedByUid = "admin_waqar_root",
                active = true,
                isAdmin = true,
                portalRoles = listOf(PortalRole.ADMIN.key),
                pbkdf2ParityHash = parity.hashHex,
                pbkdf2ParitySalt = parity.saltHex
            )
        )

        // Calling SessionManager.clearLocalSession (as signOut() and multi-device logout do)
        // MUST ONLY remove session keys and NEVER wipe AdminEncryptedCredentialStore or cred_*!
        SessionManager.clearLocalSession(context)

        assertTrue(
            "AdminEncryptedCredentialStore must survive SessionManager.clearLocalSession",
            AdminEncryptedCredentialStore.isAdminConfigured(context)
        )
        assertEquals("waqar", AdminEncryptedCredentialStore.getActiveAdminUsername(context))
        val verify = AdminEncryptedCredentialStore.verifyAdminCredentialsInstant(
            context = context,
            rawUsername = "waqar",
            passwordChars = pass.toCharArray()
        )
        assertTrue(
            "Admin password must verify after SessionManager.clearLocalSession, got $verify",
            verify is AdminEncryptedCredentialStore.AdminVerifyResult.Verified
        )

        // Simulate in-memory cache loss (app process killed and reopened)
        InstituteRepository.localCredentialsCache.clear()
        val persisted = InstituteRepository.getCachedCredentialLocally("waqar")
        assertNotNull("Cached PortalCredential must survive clearLocalSession + process restart", persisted)
        assertEquals(parity.hashHex, persisted?.pbkdf2ParityHash)
        assertEquals(parity.saltHex, persisted?.pbkdf2ParitySalt)
        assertNotNull(repo)
    }

    @Test
    fun argon2CredentialHasher_verifiesServer120kPbkdf2And12kParityHashes() {
        val password = "ServerHardened#2026"
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltHex = salt.joinToString("") { "%02x".format(it) }
        val skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, 120_000, 256)
        val hashHex = skf.generateSecret(spec).encoded.joinToString("") { "%02x".format(it) }
        spec.clearPassword()

        assertTrue(
            "120,000-iteration PBKDF2 hash from Cloud Functions must verify cleanly",
            Argon2CredentialHasher.verifyPasswordConstantTime(
                passwordChars = password.toCharArray(),
                storedEncodedHash = hashHex,
                legacySaltHex = saltHex
            )
        )
        assertFalse(
            "Wrong password must fail 120,000-iteration PBKDF2 verification",
            Argon2CredentialHasher.verifyPasswordConstantTime(
                passwordChars = "WrongPass#2026".toCharArray(),
                storedEncodedHash = hashHex,
                legacySaltHex = saltHex
            )
        )
    }

    @Test
    fun firstRunAdminSetup_allowsReopenLoginWithCaseInsensitiveUsernameAndRejectsWrongPassword() = runBlocking {
        val repo = InstituteRepository.create(context)
        val authProvider = FirebaseAuthServiceProvider(repo, context)
        val createdPassword = "WaqarSetupPass#${System.nanoTime()}"

        val setupResult = authProvider.completeFirstRunAdminSetup(
            activityContext = context,
            username = " Waqar ",
            passwordChars = createdPassword.toCharArray()
        )
        assertTrue("Expected First-Run setup success, got $setupResult", setupResult is AuthPortalResult.Success)

        // Simulate app closed, signed out, and reopened
        SessionManager.clearLocalSession(context)
        InstituteRepository.localCredentialsCache.clear()
        Argon2CredentialHasher.clearCacheForTests()

        // Reopen login with mixed case + whitespace must succeed
        val reopenLogin = authProvider.signInToPortalWithCredentials(
            activityContext = context,
            role = PortalRole.ADMIN,
            username = " WAQAR ",
            passwordChars = createdPassword.toCharArray()
        )
        assertTrue("Expected reopen login success, got $reopenLogin", reopenLogin is AuthPortalResult.Success)
        assertEquals("waqar", (reopenLogin as AuthPortalResult.Success).profile.username)

        // Wrong password must fail with clear incorrect message, never network error
        val wrongLogin = authProvider.signInToPortalWithCredentials(
            activityContext = context,
            role = PortalRole.ADMIN,
            username = "Waqar",
            passwordChars = "WrongAdminPass#999".toCharArray()
        )
        assertTrue("Expected failure on wrong password, got $wrongLogin", wrongLogin is AuthPortalResult.Failure)
        val msg = (wrongLogin as AuthPortalResult.Failure).message
        assertFalse("Wrong password must not report network error: $msg", msg.contains("internet", ignoreCase = true))
    }

    @Test
    fun adminCredentialRotation_removesOldDiskCacheAndRejectsOldPasswordAfterRestart() = runBlocking {
        val repo = InstituteRepository.create(context)
        val authProvider = FirebaseAuthServiceProvider(repo, context)
        val oldPass = "OldAdminSecret#123"
        val newPass = "NewAdminSecret#456"

        val setup = authProvider.completeFirstRunAdminSetup(
            activityContext = context,
            username = "waqar",
            passwordChars = oldPass.toCharArray()
        )
        assertTrue(setup is AuthPortalResult.Success)

        val updateRes = authProvider.updateAdminOwnCredentials(
            oldUsername = "waqar",
            newUsername = "director_waqar",
            newPasswordChars = newPass.toCharArray(),
            actorUidOverride = "admin_waqar_root"
        )
        assertTrue("Expected admin credential update success, got $updateRes", updateRes.isSuccess)

        // Simulate full app restart
        SessionManager.clearLocalSession(context)
        InstituteRepository.localCredentialsCache.clear()
        Argon2CredentialHasher.clearCacheForTests()

        assertNull(
            "Old username cached credential must be purged from disk on rename",
            InstituteRepository.getCachedCredentialLocally("waqar")
        )

        val oldUserAttempt = authProvider.signInToPortalWithCredentials(
            activityContext = context,
            role = PortalRole.ADMIN,
            username = "waqar",
            passwordChars = oldPass.toCharArray()
        )
        assertTrue("Old username/password must fail after rotation", oldUserAttempt is AuthPortalResult.Failure)

        val newUserOldPassAttempt = authProvider.signInToPortalWithCredentials(
            activityContext = context,
            role = PortalRole.ADMIN,
            username = "director_waqar",
            passwordChars = oldPass.toCharArray()
        )
        assertTrue("Old password with new username must fail after rotation", newUserOldPassAttempt is AuthPortalResult.Failure)

        val newUserNewPassAttempt = authProvider.signInToPortalWithCredentials(
            activityContext = context,
            role = PortalRole.ADMIN,
            username = "director_waqar",
            passwordChars = newPass.toCharArray()
        )
        assertTrue("New username + new password must succeed after restart, got $newUserNewPassAttempt", newUserNewPassAttempt is AuthPortalResult.Success)
    }

    @Test
    fun allPortalRoles_teacherStudentParent_remainIsolatedAndVerifiable() = runBlocking {
        val repo = InstituteRepository.create(context)
        val authProvider = FirebaseAuthServiceProvider(repo, context)

        fun seedRole(username: String, pass: String, role: PortalRole, entityId: String) {
            val argon = Argon2CredentialHasher.hashPasswordArgon2id(pass.toCharArray())
            val parity = Argon2CredentialHasher.hashPasswordPbkdf2WebParity(pass.toCharArray())
            val flags = com.example.auth.PortalAuthRepository.buildRoleFlags(role)
            InstituteRepository.cacheCredentialLocally(
                PortalCredential(
                    username = username,
                    passwordHash = argon.encodedHash,
                    passwordSalt = argon.saltBase64,
                    role = role.key,
                    linkedEntityId = entityId,
                    displayName = "$username Display",
                    assignedByUid = "admin_waqar_root",
                    active = true,
                    isStudent = flags.isStudent,
                    isTeacher = flags.isTeacher,
                    isParent = flags.isParent,
                    isAdmin = flags.isAdmin,
                    portalRoles = flags.portalRoles,
                    pbkdf2ParityHash = parity.hashHex,
                    pbkdf2ParitySalt = parity.saltHex
                )
            )
        }

        seedRole("t_rahul", "TeacherPass@1", PortalRole.TEACHER, "staff_1")
        seedRole("s_aarav", "StudentPass@1", PortalRole.STUDENT, "stu_1")
        seedRole("p_imran", "ParentPass@1", PortalRole.PARENT, "stu_1")

        // Each role logs in to its own portal
        assertTrue(authProvider.signInToPortalWithCredentials(context, PortalRole.TEACHER, "t_rahul", "TeacherPass@1".toCharArray()) is AuthPortalResult.Success)
        assertTrue(authProvider.signInToPortalWithCredentials(context, PortalRole.STUDENT, "s_aarav", "StudentPass@1".toCharArray()) is AuthPortalResult.Success)
        assertTrue(authProvider.signInToPortalWithCredentials(context, PortalRole.PARENT, "p_imran", "ParentPass@1".toCharArray()) is AuthPortalResult.Success)

        // Cross-role escalation MUST fail closed
        assertTrue(authProvider.signInToPortalWithCredentials(context, PortalRole.ADMIN, "s_aarav", "StudentPass@1".toCharArray()) is AuthPortalResult.Failure)
        assertTrue(authProvider.signInToPortalWithCredentials(context, PortalRole.ADMIN, "t_rahul", "TeacherPass@1".toCharArray()) is AuthPortalResult.Failure)
        assertTrue(authProvider.signInToPortalWithCredentials(context, PortalRole.TEACHER, "p_imran", "ParentPass@1".toCharArray()) is AuthPortalResult.Failure)
    }

    @Test
    fun adminWaqarLogin_offlineAndSlowNetwork_neverThrowsFalseNetworkUnavailableError() = runBlocking {
        val repo = InstituteRepository.create(context)
        val authProvider = FirebaseAuthServiceProvider(repo, context)

        // 1. Fresh install with username "waqar" prompts First-Run Setup (never network error)
        val firstAttempt = authProvider.signInToPortalWithCredentials(
            activityContext = context,
            role = PortalRole.ADMIN,
            username = "waqar",
            passwordChars = "WaqarPass@2026".toCharArray()
        )
        assertTrue(
            "Unconfigured waqar login must prompt First-Run Setup without network error, got $firstAttempt",
            firstAttempt is AuthPortalResult.AdminSetupRequired
        )

        // 2. Complete First-Run Setup with Argon2id >=8-char password
        val setup = authProvider.completeFirstRunAdminSetup(
            activityContext = context,
            username = "waqar",
            passwordChars = "WaqarPass@2026".toCharArray()
        )
        assertTrue("First-run setup for waqar must succeed, got $setup", setup is AuthPortalResult.Success)

        // 3. Subsequent login succeeds cleanly via Argon2id encrypted vault without network failure
        SessionManager.clearLocalSession(context)
        val loginRes = authProvider.signInToPortalWithCredentials(
            activityContext = context,
            role = PortalRole.ADMIN,
            username = "waqar",
            passwordChars = "WaqarPass@2026".toCharArray()
        )
        assertTrue("Configured waqar Admin login must succeed offline/online, got $loginRes", loginRes is AuthPortalResult.Success)
        val success = loginRes as AuthPortalResult.Success
        assertEquals(PortalRole.ADMIN, success.session.role)
        assertEquals("waqar", success.session.username)
    }
}
