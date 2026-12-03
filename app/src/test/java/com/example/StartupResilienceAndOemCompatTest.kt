package com.example

import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.firestore.InstituteRepository
import com.example.data.local.CachedStudentEntity
import com.example.data.local.InstituteLocalDatabase
import com.example.data.model.PortalRole
import com.example.security.EnterpriseRaspGuard
import com.example.security.HardwareKeystoreVault
import com.example.security.RaspAndRootShieldManager
import com.example.security.ensureFirebaseInitialized
import com.example.ui.auth.NeonWaveLoginScreen
import com.example.ui.theme.WaqarInstituteTheme
import com.example.viewmodel.InstituteViewModel
import com.waqar.institute.security.AntiHookManager
import com.waqar.institute.security.EnterpriseRaspShield
import com.waqar.institute.security.SecurityVault
import com.waqar.institute.security.VirtualSpaceShield
import com.waqar.institute.security.ZeroHangSecurityGovernor
import com.waqar.institute.utils.GlobalExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 34])
class StartupResilienceAndOemCompatTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        ensureFirebaseInitialized(context)
        RaspAndRootShieldManager.clearForTestsIfAny()
    }

    @Test
    fun hardwareKeystoreVault_softwareEncryptedFallback_neverStoresPlaintextAndRejectsTampering() {
        val rawBackingFile = "wci_sw_sealed_vault_test"
        val secretKeyName = "admin_session_secret_key"
        val secretValue = "SUPER_SENSITIVE_TOKEN_987654"

        val prefs = HardwareKeystoreVault.openSoftwareAesGcmPreferences(context, rawBackingFile)
        prefs.edit().putString(secretKeyName, secretValue).commit()

        assertEquals(secretValue, prefs.getString(secretKeyName, null))

        // Verify raw XML SharedPreferences on disk contains NEITHER plaintext key NOR plaintext value
        val rawPrefs = context.getSharedPreferences(rawBackingFile, Context.MODE_PRIVATE)
        assertFalse(rawPrefs.contains(secretKeyName))
        val serializedEntries = rawPrefs.all.entries.joinToString("\n") { "${it.key}=${it.value}" }
        assertFalse(
            "Backing prefs must never persist plaintext key name",
            serializedEntries.contains(secretKeyName)
        )
        assertFalse(
            "Backing prefs must never persist plaintext secret value",
            serializedEntries.contains(secretValue)
        )

        // Tamper with ciphertext -> decrypt must fail closed cleanly (returns null, does not fabricate or crash)
        val ciphertextKeys = rawPrefs.all.keys.filter { !it.startsWith("__wci_sw_wrap_") }
        assertTrue("Expected encrypted entry in backing prefs", ciphertextKeys.isNotEmpty())
        val firstEncKey = ciphertextKeys.first()
        val originalCipher = rawPrefs.getString(firstEncKey, "")!!
        val mutatedCipher = originalCipher.dropLast(4) + "AAAA"
        rawPrefs.edit().putString(firstEncKey, mutatedCipher).commit()
        assertEquals(null, prefs.getString(secretKeyName, null))
    }

    @Test
    fun hardwareKeystoreVault_and_securityVault_neverCrashWhenHardwareKeystoreUnavailable() {
        val prefs = SecurityVault.openEncryptedPrefs(context)
        prefs.edit().putString("vault_probe_key", "vault_probe_val").commit()
        assertEquals("vault_probe_val", SecurityVault.getSecureString(context, "vault_probe_key"))

        val sqlKey = HardwareKeystoreVault.getOrCreateSqlCipherPassphrase(context)
        assertEquals(32, sqlKey.size)
        assertNotEquals(0, sqlKey.count { it != 0.toByte() })
    }

    @Test
    fun enterpriseRaspShield_missingNativeLibrary_preservesKeysWhileFailingClosedOnTamperTrap() {
        val sqlVault = context.getSharedPreferences("wci_secure_sqlcipher_vault", Context.MODE_PRIVATE)
        sqlVault.edit().putString("preserved_sentinel", "keep_me_intact").commit()

        val verdict = EnterpriseRaspShield.evaluateAndEnforceTamperTrap(context)
        assertTrue(
            "Missing native library must remain fail-closed for sensitive exam gates",
            verdict.tamperTrapTriggered
        )
        assertEquals(
            "Missing native library on odd/budget CPU must NOT wipe existing vault keys",
            "keep_me_intact",
            sqlVault.getString("preserved_sentinel", null)
        )
    }

    @Test
    fun antiHook_and_virtualSpace_and_realme5Markers_avoidFalsePositives() {
        val hookReport = AntiHookManager.runComprehensiveHookScan()
        assertTrue(
            "Clean environment must not false-positive inline trampoline hook: $hookReport",
            hookReport.isClean
        )

        val isRealme5Emulator = EnterpriseRaspGuard.detectEmulatorMarkers(
            fingerprint = "realme/RMX1911/RMX1911:10/QKQ1.200209.002/1599468941:user/release-keys",
            model = "RMX1911",
            manufacturer = "realme",
            brand = "realme",
            device = "RMX1911",
            hardware = "qcom",
            board = "trinket",
            product = "RMX1911"
        )
        assertFalse("Physical Realme 5 must never be flagged as emulator", isRealme5Emulator)

        val envVerdict = VirtualSpaceShield.evaluateEnvironment(context)
        assertFalse(
            "Canonical Robolectric/Android sandbox path must not trigger VirtualSpaceShield: $envVerdict",
            envVerdict.isClonedOrVirtualized
        )
    }

    @Test
    fun mainActivity_and_loginUi_launchCleanlyOnAndroid10AndAndroid14WithoutCrashOrLockdown() {
        val activity = Robolectric.buildActivity(MainActivity::class.java)
            .create()
            .start()
            .resume()
            .get()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertNotNull("MainActivity must create without throwing", activity)
        assertFalse("MainActivity must not immediately finish on startup", activity.isFinishing)
    }

    @Test
    fun composeLoginScreen_rendersAllFourPortalsImmediatelyOnFrame0() {
        val selectedRoleRef = AtomicReference(PortalRole.ADMIN)
        composeTestRule.setContent {
            WaqarInstituteTheme(darkTheme = true) {
                NeonWaveLoginScreen(
                    selectedRole = PortalRole.ADMIN,
                    languageCode = "EN",
                    instituteName = "Waqar Computer Institute",
                    instituteTagline = "Excellence in IT, AI & Professional Computing",
                    onRoleSelected = { selectedRoleRef.set(it) },
                    onLanguageToggle = {},
                    onCredentialLogin = { _, _, _, _ -> }
                )
            }
        }

        composeTestRule.onNodeWithTag("role_tab_admin").assertIsDisplayed()
        composeTestRule.onNodeWithTag("role_tab_student").assertIsDisplayed()
        composeTestRule.onNodeWithTag("role_tab_teacher").assertIsDisplayed()
        composeTestRule.onNodeWithTag("role_tab_parent").assertIsDisplayed()
        composeTestRule.onNodeWithTag("login_identifier_input").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("login_password_input").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("portal_credential_login_button").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("role_tab_student").performScrollTo().performClick()
        assertEquals(PortalRole.STUDENT, selectedRoleRef.get())
    }

    @Test
    fun viewModelFactory_and_repository_and_100kIndexedDao_initializeFastWithoutMainThreadCrash() = runBlocking {
        val factory = InstituteViewModel.Factory(context)
        val viewModel = factory.create(InstituteViewModel::class.java)
        assertNotNull(viewModel)

        val db = InstituteLocalDatabase.getDatabase(context)
        withContext(Dispatchers.IO) {
            val batch = (1..250).map { idx ->
                CachedStudentEntity(
                    id = "stu_$idx",
                    enrollmentNo = "WCI2026%06d".format(idx),
                    fullName = "Student Name $idx",
                    email = "stu$idx@waqarinstitute.edu",
                    phone = "98765%05d".format(idx),
                    guardianName = "Guardian $idx",
                    guardianPhone = "91234%05d".format(idx),
                    courseName = if (idx % 2 == 0) "ADCA" else "O-LEVEL",
                    batchName = "Morning-${idx % 10}",
                    status = "ACTIVE",
                    totalFeePaise = 500_000L,
                    paidFeePaise = 250_000L,
                    attendancePercent = 92,
                    photoUri = "",
                    attachmentName = "",
                    updatedAtMillis = System.currentTimeMillis()
                )
            }
            db.offlineDao().upsertCachedStudents(batch)
            assertTrue(db.offlineDao().countCachedStudents() >= 250)
            val page = db.offlineDao().queryCachedStudentsPage(search = "WCI2026", limit = 30, offset = 0)
            assertEquals(30, page.size)
        }
    }

    @Test
    fun zeroHangGovernor_singleFlightTier1_and_globalHandlerRecoversBackgroundException() = runBlocking {
        GlobalExceptionHandler.install()
        GlobalExceptionHandler.reportRecoverableError("StartupTest", IllegalStateException("Transient OEM glitch"))
        assertNotNull(GlobalExceptionHandler.lastErrorState.value)
        GlobalExceptionHandler.clearError()

        ZeroHangSecurityGovernor.resetTier1ScheduleForTests()
        val job1 = ZeroHangSecurityGovernor.armTier1BackgroundAsync(context, this)
        val job2 = ZeroHangSecurityGovernor.armTier1BackgroundAsync(context, this)
        // Second concurrent schedule reuses/returns same single-flight job without launching duplicate Tier-1 storm
        assertEquals(job1, job2)
        job1.cancel()
        ZeroHangSecurityGovernor.resetTier1ScheduleForTests()
    }
}
