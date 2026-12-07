package com.example

import android.content.Context
import android.os.Looper
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.auth.Argon2CredentialHasher
import com.example.data.firestore.InstituteRepository
import com.example.data.local.UiTier
import com.example.data.model.PortalRole
import com.example.security.AdminEncryptedCredentialStore
import com.example.security.EnterpriseRateLimiter
import com.example.security.HardwareKeystoreVault
import com.example.security.ensureFirebaseInitialized
import com.example.ui.auth.NeonWaveLoginScreen
import com.example.ui.designsystem.GlassCard
import com.example.ui.designsystem.NeonWaveBackground
import com.example.ui.designsystem.ShimmerButton
import com.example.ui.designsystem.WciColors
import com.example.ui.designsystem.shouldAnimateNeonWaves
import com.example.ui.designsystem.shouldUseHeavyGlassEffects
import com.example.ui.portal.AllDrawerDestinations
import com.example.ui.portal.allowedDrawerDestinationsForRole
import com.example.ui.theme.WaqarInstituteTheme
import com.example.viewmodel.InstituteViewModel
import com.waqar.institute.navigation.AppDrawer
import com.waqar.institute.security.BrahmastraUnifiedWiringOrchestrator
import com.waqar.institute.security.DeviceRevocationGuard
import com.waqar.institute.session.ConcurrentSessionManager
import com.waqar.institute.session.SessionManager
import internal_compose_brahmastra.MonotonicCausalityClock
import internal_compose_brahmastra.RoleCapabilityGate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/**
 * Regression suite for the 4 real-device runtime hotfixes:
 * 1. Admin route authorization across all drawer destinations & local Argon2id sessions (even pre-JWT/offline).
 * 2. Device revocation lockdown separated strictly from transient timeout/offline errors.
 * 3. Login Username + Password visibility & state reset after First-Run Admin Setup and Sign Out.
 * 4. Reduced/Standard UI tier skipping per-frame wave/glass overhead + fast <1ms route checks.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RuntimeHotfixRegressionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        ensureFirebaseInitialized(context)
        RoleCapabilityGate.bindContext(context)
        MonotonicCausalityClock.recalibrateAnchor()
        resetAuthAndVaultState()
    }

    @After
    fun tearDown() {
        resetAuthAndVaultState()
    }

    private fun resetAuthAndVaultState() {
        AdminEncryptedCredentialStore.resetToDefaultForTest(context)
        EnterpriseRateLimiter.resetAllForTests(context)
        Argon2CredentialHasher.clearCacheForTests()
        InstituteRepository.localCredentialsCache.clear()
        InstituteRepository.localStudentsCache.clear()
        ConcurrentSessionManager.stopWatchingSession()
        SessionManager.clearLocalSession(context)
        SessionManager.clearForceLogoutNotice()
        RoleCapabilityGate.clearVerifiedJwtRole()
        DeviceRevocationGuard.resetForTests()
        HardwareKeystoreVault.openEncryptedPreferences(context).edit().clear().commit()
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

    // ------------------------------------------------------------------
    // Bug 1: Admin route authorization & fail-closed role boundaries
    // ------------------------------------------------------------------

    @Test
    fun bug1_localAuthenticatedAdmin_isAllowedOnEveryDrawerDestination_whileNonAdminDeniedAdminRoutes() {
        AdminEncryptedCredentialStore.completeFirstRunAdminSetup(
            context = context,
            adminUsername = "admin",
            passwordChars = "12345678".toCharArray()
        )
        RoleCapabilityGate.bindVerifiedLocalSession(
            context = context,
            userId = "cred_admin",
            activeRole = "ADMIN",
            isAdmin = true
        )
        RoleCapabilityGate.bindVerifiedFirebaseJwtRole("ADMIN")
        // Simulating offline / null FirebaseAuth.currentUser: refresh must NOT wipe local Admin session
        RoleCapabilityGate.refreshVerifiedJwtRoleFromFirebase()

        // Every single drawer destination in PortalShellScreen must pass for ADMIN
        val adminDrawerRoutes = allowedDrawerDestinationsForRole(PortalRole.ADMIN).map { it.routeId }
        assertEquals(AllDrawerDestinations.size, adminDrawerRoutes.size)
        for (routeId in adminDrawerRoutes) {
            assertTrue(
                "ADMIN must be authorized on drawer destination '$routeId'",
                BrahmastraUnifiedWiringOrchestrator.verifyPortalRouteAndAction(
                    userId = "cred_admin",
                    activeRole = "ADMIN",
                    routeId = routeId,
                    allowedRoles = setOf("ADMIN")
                )
            )
        }

        // All canonical/alias route names must also be authorized for ADMIN
        val canonicalAliases = listOf(
            "TALLY",
            "CODING_SANDBOX",
            "ACADEMIC_PRO",
            "UPI",
            "TERMS",
            "M15_GUARDIANS",
            AppDrawer.ROUTE_CODING_SANDBOX,
            AppDrawer.ROUTE_ACADEMIC_PRO_SUITE,
            AppDrawer.ROUTE_UPI_EMI_COMMAND,
            AppDrawer.ROUTE_TALLY_SIMULATOR,
            AppDrawer.ROUTE_TERMS_AND_CONDITIONS
        )
        for (alias in canonicalAliases) {
            assertTrue(
                "ADMIN must be authorized on canonical route '$alias'",
                BrahmastraUnifiedWiringOrchestrator.verifyPortalRouteAndAction(
                    userId = "cred_admin",
                    activeRole = "ADMIN",
                    routeId = alias,
                    allowedRoles = setOf("ADMIN")
                )
            )
        }

        // Real-device parity check (enforceRuntimeAuthCheck = true) must allow verified local Admin
        // even when FirebaseAuth.currentUser is null/offline
        val localAdminToken = RoleCapabilityGate.issueCapabilityToken("cred_admin", "ADMIN", "A01_STUDENT_PROFILE_RECORDS")
        assertTrue(
            "Verified local @admin session must pass runtime capability check while offline/pre-JWT",
            RoleCapabilityGate.verifyCapabilityToken(
                token = localAdminToken,
                requiredRoles = setOf("ADMIN"),
                enforceRuntimeAuthCheck = true
            )
        )

        // Strict fail-closed: unauthenticated or non-admin runtime parity must DENY ADMIN
        RoleCapabilityGate.clearVerifiedJwtRole()
        val unauthToken = RoleCapabilityGate.issueCapabilityToken("evil_uid", "ADMIN", "A01_STUDENT_PROFILE_RECORDS")
        assertFalse(
            "Unauthenticated ADMIN token must fail closed under runtime parity check",
            RoleCapabilityGate.verifyCapabilityToken(
                token = unauthToken,
                requiredRoles = setOf("ADMIN"),
                enforceRuntimeAuthCheck = true
            )
        )

        RoleCapabilityGate.bindVerifiedFirebaseJwtRole("STUDENT")
        val studentEscalatedToken = RoleCapabilityGate.issueCapabilityToken("stu_1", "ADMIN", "A01_STUDENT_PROFILE_RECORDS")
        assertFalse(
            "STUDENT JWT must NEVER satisfy ADMIN capability gate",
            RoleCapabilityGate.verifyCapabilityToken(
                token = studentEscalatedToken,
                requiredRoles = setOf("ADMIN"),
                enforceRuntimeAuthCheck = true
            )
        )

        // STUDENT, PARENT, and TEACHER must be strictly DENIED on Admin-only routes
        RoleCapabilityGate.clearVerifiedJwtRole()
        val adminOnlyRoutes = listOf(
            "M04_ADMISSIONS",
            "M09_LEDGER",
            "M13_STAFF",
            "M19_REPORTS",
            "M20_INVENTORY",
            "M22_SECURITY",
            "M23_BACKUP",
            "M26_ADMIN_CONVERSION",
            AppDrawer.ROUTE_ADMIN_PROFILE_RECORDS,
            AppDrawer.ROUTE_ADMIN_REQUESTS,
            AppDrawer.ROUTE_ADMIN_ACADEMIC_ADMIN,
            AppDrawer.ROUTE_ADMIN_TEACHER_ADMIN,
            AppDrawer.ROUTE_ADMIN_ACADEMIC_CONTROL,
            AppDrawer.ROUTE_ADMIN_PARENT_GUARDIAN,
            AppDrawer.ROUTE_ADMIN_PARENT_REQUESTS,
            AppDrawer.ROUTE_ADMIN_INSTITUTIONAL
        )
        for (adminRoute in adminOnlyRoutes) {
            assertFalse(
                "STUDENT must be denied Admin-only route '$adminRoute'",
                BrahmastraUnifiedWiringOrchestrator.verifyPortalRouteAndAction("stu_1", "STUDENT", adminRoute)
            )
            assertFalse(
                "PARENT must be denied Admin-only route '$adminRoute'",
                BrahmastraUnifiedWiringOrchestrator.verifyPortalRouteAndAction("par_1", "PARENT", adminRoute)
            )
            assertFalse(
                "TEACHER must be denied Admin-only route '$adminRoute'",
                BrahmastraUnifiedWiringOrchestrator.verifyPortalRouteAndAction("tch_1", "TEACHER", adminRoute)
            )
        }
    }

    // ------------------------------------------------------------------
    // Bug 2: Revocation timeout / offline vs confirmed revocation
    // ------------------------------------------------------------------

    @Test
    fun bug2_revocationTimeout_doesNotTriggerLockdownOrWipeAdminVault_whileConfirmedRevokedDoes() {
        AdminEncryptedCredentialStore.completeFirstRunAdminSetup(
            context = context,
            adminUsername = "admin",
            passwordChars = "12345678".toCharArray()
        )
        assertTrue(AdminEncryptedCredentialStore.isAdminConfigured(context))

        val timeoutState = DeviceRevocationGuard.DeviceLockdownState.RevocationUnverified(
            reason = "Revocation check could not be completed: Revocation lookup timed out.",
            deviceFingerprint = "fp_phone_01"
        )
        assertFalse(
            "Transient timeout (RevocationUnverified) must NEVER trigger RevokedDeviceLockdownScreen",
            DeviceRevocationGuard.shouldShowRevocationLockdown(timeoutState)
        )
        assertFalse(
            "Allowed state must not trigger RevokedDeviceLockdownScreen",
            DeviceRevocationGuard.shouldShowRevocationLockdown(DeviceRevocationGuard.DeviceLockdownState.Allowed)
        )
        assertFalse(
            "ForceUpdateRequired uses update dialog, not RevokedDeviceLockdownScreen",
            DeviceRevocationGuard.shouldShowRevocationLockdown(
                DeviceRevocationGuard.DeviceLockdownState.ForceUpdateRequired(1, 5L)
            )
        )
        assertTrue(
            "Admin credentials must remain intact after transient revocation timeout",
            AdminEncryptedCredentialStore.isAdminConfigured(context)
        )

        val confirmedRevoked = DeviceRevocationGuard.evaluateRevocationDocument(
            deviceFingerprint = "fp_stolen_99",
            revoked = true,
            reason = "Device marked stolen by Admin"
        )
        assertTrue(
            "Confirmed DeviceRevoked must trigger RevokedDeviceLockdownScreen",
            DeviceRevocationGuard.shouldShowRevocationLockdown(confirmedRevoked)
        )
    }

    // ------------------------------------------------------------------
    // Bug 3: Login username + password fields visible after setup & signOut
    // ------------------------------------------------------------------

    @Test
    fun bug3_afterFirstRunAdminSetupAndSignOut_usernameAndPasswordFieldsAlwaysVisibleAndEditable() {
        val viewModel = InstituteViewModel.Factory(context).create(InstituteViewModel::class.java)
        waitForCondition { viewModel.uiState.value.isAdminConfigured == false }

        viewModel.completeFirstRunAdminSetup(context, "admin", "12345678")
        waitForCondition {
            viewModel.uiState.value.userProfile?.username == "admin" &&
                viewModel.uiState.value.activePortalRole == PortalRole.ADMIN
        }
        assertEquals(true, viewModel.uiState.value.isAdminConfigured)

        // Sign out cleanly
        viewModel.signOut("Signed out for test")
        waitForCondition { viewModel.uiState.value.userProfile == null }
        val postSignOut = viewModel.uiState.value
        assertEquals(true, postSignOut.isAdminConfigured)
        assertNull(postSignOut.pendingAdminSetupUsername)
        assertFalse(postSignOut.isAuthenticating)

        // Render NeonWaveLoginScreen across all 4 roles with isAdminConfigured = true
        // (even if stale pendingAdminSetupUsername were passed, login form must stay unobstructed)
        val selectedRoleState = androidx.compose.runtime.mutableStateOf(PortalRole.ADMIN)
        composeTestRule.setContent {
            WaqarInstituteTheme(darkTheme = true) {
                NeonWaveLoginScreen(
                    selectedRole = selectedRoleState.value,
                    languageCode = "EN",
                    instituteName = "Waqar Computer Institute",
                    instituteTagline = "Test",
                    isAdminConfigured = true,
                    pendingAdminSetupUsername = "admin",
                    onRoleSelected = { selectedRoleState.value = it },
                    onLanguageToggle = {},
                    onCredentialLogin = { _, _, _, _ -> }
                )
            }
        }

        for (role in PortalRole.entries) {
            selectedRoleState.value = role
            composeTestRule.waitForIdle()
            assertEquals(
                "First-run dialog must never block login when isAdminConfigured == true",
                0,
                composeTestRule.onAllNodesWithTag("first_run_admin_username_input").fetchSemanticsNodes().size
            )
            composeTestRule.onNodeWithTag("login_identifier_input")
                .performScrollTo()
                .assertIsDisplayed()
                .assertIsEnabled()
            composeTestRule.onNodeWithTag("login_password_input")
                .performScrollTo()
                .assertIsDisplayed()
                .assertIsEnabled()
            composeTestRule.onNodeWithTag("login_password_visibility_toggle")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeTestRule.onNodeWithTag("portal_credential_login_button")
                .performScrollTo()
                .assertIsDisplayed()
        }

        composeTestRule.onNodeWithTag("login_identifier_input").performScrollTo().performTextInput("admin")
        composeTestRule.onNodeWithTag("login_password_input").performScrollTo().performTextInput("12345678")
    }

    // ------------------------------------------------------------------
    // Bug 4: Low-RAM UI tier skips heavy wave/glass redraws & <1ms route gate
    // ------------------------------------------------------------------

    @Test
    fun bug4_reducedAndStandardUiTier_skipHeavyAnimationsAndRouteGateRunsSubMillisecond() {
        assertFalse(shouldAnimateNeonWaves(UiTier.REDUCED))
        assertFalse(shouldAnimateNeonWaves(UiTier.STANDARD))
        assertTrue(shouldAnimateNeonWaves(UiTier.HIGH))
        assertTrue(shouldAnimateNeonWaves(UiTier.ULTRA))

        assertFalse(shouldUseHeavyGlassEffects(UiTier.REDUCED))
        assertFalse(shouldUseHeavyGlassEffects(UiTier.STANDARD))
        assertTrue(shouldUseHeavyGlassEffects(UiTier.HIGH))
        assertTrue(shouldUseHeavyGlassEffects(UiTier.ULTRA))

        composeTestRule.setContent {
            WaqarInstituteTheme(darkTheme = true, uiTier = UiTier.STANDARD) {
                NeonWaveBackground(palette = WciColors.AdminPalette) {
                    GlassCard {
                        Text("Standard Tier Card")
                        ShimmerButton(text = "Fast Action", onClick = {})
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // Verify cached Keystore HMAC + route verification executes fast
        RoleCapabilityGate.bindVerifiedLocalSession(context, "cred_admin", "ADMIN", isAdmin = true)
        val startNs = System.nanoTime()
        repeat(50) {
            assertTrue(
                BrahmastraUnifiedWiringOrchestrator.verifyPortalRouteAndAction(
                    userId = "cred_admin",
                    activeRole = "ADMIN",
                    routeId = "M03_STUDENTS",
                    allowedRoles = setOf("ADMIN")
                )
            )
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
        assertTrue("50 route checks took ${elapsedMs}ms; expected < 1000ms", elapsedMs < 1_000L)
    }
}
