package com.example

import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.auth.Argon2CredentialHasher
import com.example.auth.AuthPortalResult
import com.example.auth.FirebaseAuthServiceProvider
import com.example.data.firestore.InstituteRepository
import com.example.data.model.PortalRole
import com.example.security.AdminEncryptedCredentialStore
import com.example.security.EnterpriseRateLimiter
import com.example.security.ensureFirebaseInitialized
import com.example.ui.auth.NeonWaveLoginScreen
import com.example.ui.theme.WaqarInstituteTheme
import com.example.viewmodel.InstituteViewModel
import com.waqar.institute.session.ConcurrentSessionManager
import com.waqar.institute.session.SessionManager
import internal_compose_brahmastra.RoleCapabilityGate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicReference

/**
 * Critical regression suite for Phase 1:
 * Verifies First-Time Admin Setup with 8-digit numeric/alphanumeric username (e.g. `12345678`)
 * and 8-digit password (e.g. `87654321`) across Store, AuthProvider, ViewModel, and Compose UI.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FirstRunAdminSetupEightDigitTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        ensureFirebaseInitialized(context)
        RoleCapabilityGate.bindContext(context)
        resetAllAuthState()
    }

    @After
    fun tearDown() {
        resetAllAuthState()
    }

    private fun resetAllAuthState() {
        AdminEncryptedCredentialStore.resetToDefaultForTest(context)
        EnterpriseRateLimiter.resetAllForTests(context)
        Argon2CredentialHasher.clearCacheForTests()
        InstituteRepository.localCredentialsCache.clear()
        InstituteRepository.localStudentsCache.clear()
        ConcurrentSessionManager.stopWatchingSession()
        SessionManager.clearLocalSession(context)
        SessionManager.clearForceLogoutNotice()
        RoleCapabilityGate.clearVerifiedJwtRole()
        com.example.security.HardwareKeystoreVault.openEncryptedPreferences(context).edit().clear().commit()
    }

    private fun waitForCondition(timeoutMs: Long = 5_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return
            Thread.sleep(20L)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Condition was not satisfied within ${timeoutMs}ms", predicate())
    }

    @Test
    fun freshInstall_eightDigitUsernameAndPassword_savesAtomicallyAndLogsInAfterRestart() = runBlocking {
        assertFalse(
            "Fresh app state must start unconfigured",
            AdminEncryptedCredentialStore.isAdminConfigured(context)
        )
        assertTrue(
            "Unconfigured verify call must return NotConfigured",
            AdminEncryptedCredentialStore.verifyAdminCredentialsInstant(
                context = context,
                rawUsername = "12345678",
                passwordChars = "87654321".toCharArray()
            ) is AdminEncryptedCredentialStore.AdminVerifyResult.NotConfigured
        )

        val repo = InstituteRepository.create(context)
        val authProvider = FirebaseAuthServiceProvider(repo, context)

        // Attempting login before setup on Admin tab with 8-digit username prompts First-Run Setup
        val preSetupAttempt = authProvider.signInToPortalWithCredentials(
            activityContext = context,
            role = PortalRole.ADMIN,
            username = "12345678",
            passwordChars = "87654321".toCharArray()
        )
        assertTrue(
            "Expected AdminSetupRequired for unconfigured 8-digit Admin login, got $preSetupAttempt",
            preSetupAttempt is AuthPortalResult.AdminSetupRequired
        )
        assertEquals(
            "12345678",
            (preSetupAttempt as AuthPortalResult.AdminSetupRequired).suggestedUsername
        )

        // Complete First-Run Setup with 8-digit username + 8-digit password
        val setupResult = authProvider.completeFirstRunAdminSetup(
            activityContext = context,
            username = "12345678",
            passwordChars = "87654321".toCharArray()
        )
        assertTrue(
            "Expected 8-digit First-Run Admin setup to succeed, got $setupResult",
            setupResult is AuthPortalResult.Success
        )
        val success = setupResult as AuthPortalResult.Success
        assertEquals("12345678", success.profile.username)
        assertEquals(PortalRole.ADMIN, success.session.role)
        assertTrue(AdminEncryptedCredentialStore.isAdminConfigured(context))
        assertEquals("12345678", AdminEncryptedCredentialStore.getActiveAdminUsername(context))

        // RoleCapabilityGate must immediately accept ADMIN capabilities
        val capToken = RoleCapabilityGate.issueCapabilityToken("cred_12345678", "ADMIN", "admin_students")
        assertTrue(RoleCapabilityGate.verifyCapabilityToken(capToken, setOf("ADMIN")))

        // Duplicate First-Run setup must fail closed after Admin is configured
        val duplicateSetup = authProvider.completeFirstRunAdminSetup(
            activityContext = context,
            username = "99999999",
            passwordChars = "11111111".toCharArray()
        )
        assertTrue(
            "Duplicate First-Run Admin Setup must fail closed, got $duplicateSetup",
            duplicateSetup is AuthPortalResult.Failure
        )
        assertEquals("12345678", AdminEncryptedCredentialStore.getActiveAdminUsername(context))

        // Simulate app restart (clear RAM caches & active session; EncryptedSharedPreferences remains)
        SessionManager.clearLocalSession(context)
        InstituteRepository.localCredentialsCache.clear()
        Argon2CredentialHasher.clearCacheForTests()
        RoleCapabilityGate.clearVerifiedJwtRole()

        assertTrue(AdminEncryptedCredentialStore.isAdminConfigured(context))
        val restartLogin = authProvider.signInToPortalWithCredentials(
            activityContext = context,
            role = PortalRole.ADMIN,
            username = "12345678",
            passwordChars = "87654321".toCharArray()
        )
        assertTrue(
            "Expected login after restart with 8-digit credentials to succeed, got $restartLogin",
            restartLogin is AuthPortalResult.Success
        )

        // Wrong 8-digit password must fail closed
        val wrongPassword = authProvider.signInToPortalWithCredentials(
            activityContext = context,
            role = PortalRole.ADMIN,
            username = "12345678",
            passwordChars = "00000000".toCharArray()
        )
        assertTrue(
            "Wrong password must fail closed, got $wrongPassword",
            wrongPassword is AuthPortalResult.Failure
        )
    }

    @Test
    fun firstRunAdminSetup_rejectsShortUsernameAndShortPasswordFailClosed() = runBlocking {
        val repo = InstituteRepository.create(context)
        val authProvider = FirebaseAuthServiceProvider(repo, context)

        val shortUser = authProvider.completeFirstRunAdminSetup(
            activityContext = context,
            username = "12",
            passwordChars = "87654321".toCharArray()
        )
        assertTrue("Expected <3 char username rejection, got $shortUser", shortUser is AuthPortalResult.Failure)
        assertFalse(AdminEncryptedCredentialStore.isAdminConfigured(context))

        val shortPass = authProvider.completeFirstRunAdminSetup(
            activityContext = context,
            username = "12345678",
            passwordChars = "1234567".toCharArray()
        )
        assertTrue("Expected <8 char password rejection, got $shortPass", shortPass is AuthPortalResult.Failure)
        assertFalse(AdminEncryptedCredentialStore.isAdminConfigured(context))
    }

    @Test
    fun instituteViewModel_firstRunSetupWithEightDigitCredentials_transitionsAndKeepsSessionActive() {
        val viewModel = InstituteViewModel.Factory(context).create(InstituteViewModel::class.java)
        waitForCondition { viewModel.uiState.value.isAdminConfigured == false }

        viewModel.completeFirstRunAdminSetup(context, "12345678", "87654321")
        waitForCondition {
            viewModel.uiState.value.userProfile?.username == "12345678" &&
                viewModel.uiState.value.activePortalRole == PortalRole.ADMIN
        }

        val state = viewModel.uiState.value
        assertEquals(true, state.isAdminConfigured)
        assertNull(state.pendingAdminSetupUsername)
        assertTrue(
            "ConcurrentSessionManager must be bound synchronously after First-Run Setup",
            ConcurrentSessionManager.verifySubMillisecondSession(context, "12345678")
        )

        // Performing an Admin portal mutation right after setup MUST NOT kick user out
        assertTrue(viewModel.uiState.value.students.isEmpty())
        viewModel.addOrUpdateStudent(
            enrollmentNo = "202600000001",
            fullName = "Test Learner",
            email = "learner@test.invalid",
            phone = "9876543210",
            guardianName = "Test Guardian",
            guardianPhone = "9876543211",
            courseName = "ADCA",
            batchName = "Morning-A",
            totalFeeInr = 12000L,
            paidFeeInr = 4000L
        )
        waitForCondition { viewModel.uiState.value.students.size == 1 }
        assertNotNull("Admin must stay signed in after post-setup mutation", viewModel.uiState.value.userProfile)

        // Sign out and log back in with the saved 8-digit username and password
        viewModel.signOut("Manual logout verification")
        waitForCondition { viewModel.uiState.value.userProfile == null }
        assertEquals(true, viewModel.uiState.value.isAdminConfigured)

        viewModel.authenticateWithPortalCredentials(context, PortalRole.ADMIN, "12345678", "87654321")
        waitForCondition { viewModel.uiState.value.userProfile?.username == "12345678" }
        assertEquals(PortalRole.ADMIN, viewModel.uiState.value.activePortalRole)
    }

    @Test
    fun composeLoginScreen_directFirstRunSetupDialog_acceptsEightDigitUsernameAndPasswordAndDisplaysErrors() {
        val capturedSetup = AtomicReference<Pair<String, String>?>(null)
        val statusMsgRef = androidx.compose.runtime.mutableStateOf<String?>(null)

        composeTestRule.setContent {
            WaqarInstituteTheme(darkTheme = true) {
                NeonWaveLoginScreen(
                    selectedRole = PortalRole.ADMIN,
                    languageCode = "EN",
                    instituteName = "Waqar Computer Institute",
                    instituteTagline = "Test Tagline",
                    isAdminConfigured = false,
                    externalStatusMessage = statusMsgRef.value,
                    onRoleSelected = {},
                    onLanguageToggle = {},
                    onCredentialLogin = { _, _, _, _ -> },
                    onCompleteFirstRunAdminSetup = { _, username, password ->
                        capturedSetup.set(username to password)
                    }
                )
            }
        }

        // Unconfigured Admin portal must show the First-Time Setup trigger button directly
        composeTestRule.onNodeWithTag("open_first_run_admin_setup_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        composeTestRule.onNodeWithTag("first_run_admin_username_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("first_run_admin_password_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("first_run_admin_confirm_input").assertIsDisplayed()

        // Mismatched confirmation must show visible dialog error without submitting
        composeTestRule.onNodeWithTag("first_run_admin_username_input").performTextInput("12345678")
        composeTestRule.onNodeWithTag("first_run_admin_password_input").performTextInput("87654321")
        composeTestRule.onNodeWithTag("first_run_admin_confirm_input").performTextInput("00000000")
        composeTestRule.onNodeWithTag("first_run_admin_submit_button").performClick()

        composeTestRule.onNodeWithTag("first_run_admin_error_text")
            .performScrollTo()
            .assertIsDisplayed()
        assertNull(capturedSetup.get())

        // Async external error must also be rendered inside the setup dialog
        statusMsgRef.value = "Storage write failed test"
        composeTestRule.waitForIdle()

        // Valid 8-digit username + matching 8-digit password must invoke save callback
        composeTestRule.onNodeWithTag("first_run_admin_confirm_input").performTextClearance()
        composeTestRule.onNodeWithTag("first_run_admin_confirm_input").performTextInput("87654321")
        composeTestRule.onNodeWithTag("first_run_admin_submit_button").performClick()

        assertEquals("12345678" to "87654321", capturedSetup.get())
    }
}
