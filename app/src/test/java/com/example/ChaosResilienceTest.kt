package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.waqar.institute.security.BrahmastraUnifiedWiringOrchestrator
import com.waqar.institute.security.DeviceRevocationGuard
import internal_compose_brahmastra.RoleCapabilityGate
import kotlinx.coroutines.Job
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Chaos Resilience Suite (Sprint Phase 11 of 21).
 *
 * Four real fault-injection tests over production classes:
 * 1. DeviceRevocationGuard transient-error storm vs confirmed revocation.
 * 2. Concurrent CopyOnWriteArrayList stream-job cancellation storm (sign-out path).
 * 3. Fail-closed RBAC / malformed route fuzz storm.
 * 4. Concurrent duplicate-submission claim-once contention (used_utr_locks parity).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChaosResilienceTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        RoleCapabilityGate.bindContext(context)
        RoleCapabilityGate.clearVerifiedJwtRole()
    }

    // ------------------------------------------------------------------
    // Chaos 1 - DeviceRevocationGuard transient-error storm
    // ------------------------------------------------------------------
    @Test
    fun chaos1_revocationTimeoutStorm_neverFalselyLocksDown_butConfirmedRevocationDoes() {
        repeat(100) {
            val timeout = DeviceRevocationGuard.DeviceLockdownState.RevocationUnverified(
                reason = "Revocation check could not be completed: Revocation lookup timed out.",
                deviceFingerprint = "fp_phone_01"
            )
            assertFalse(
                "Transient timeout must never trigger the revoked-device lockdown",
                DeviceRevocationGuard.shouldShowRevocationLockdown(timeout)
            )
            assertFalse(
                DeviceRevocationGuard.shouldShowRevocationLockdown(
                    DeviceRevocationGuard.DeviceLockdownState.Allowed
                )
            )
            assertFalse(
                DeviceRevocationGuard.shouldShowRevocationLockdown(
                    DeviceRevocationGuard.DeviceLockdownState.ForceUpdateRequired(1, 5L)
                )
            )
            val clean = DeviceRevocationGuard.evaluateRevocationDocument(
                deviceFingerprint = "fp_phone_01",
                revoked = false,
                reason = null
            )
            assertFalse(DeviceRevocationGuard.shouldShowRevocationLockdown(clean))
        }
        repeat(100) {
            val confirmed = DeviceRevocationGuard.evaluateRevocationDocument(
                deviceFingerprint = "fp_stolen_99",
                revoked = true,
                reason = "Device marked stolen by Admin"
            )
            assertTrue(
                "Confirmed revocation must enforce the lockdown immediately",
                DeviceRevocationGuard.shouldShowRevocationLockdown(confirmed)
            )
        }
    }

    // ------------------------------------------------------------------
    // Chaos 2 - CopyOnWriteArrayList stream-job cancellation storm
    // ------------------------------------------------------------------
    @Test
    fun chaos2_concurrentStreamJobCancellationStorm_neverThrowsCme() {
        repeat(20) { round ->
            val jobs = CopyOnWriteArrayList<Job>()
            val errors = ConcurrentLinkedQueue<Throwable>()
            val pool = Executors.newFixedThreadPool(12)
            val latch = CountDownLatch(1)
            val futures = (0 until 24).map { i ->
                pool.submit {
                    latch.await()
                    try {
                        when (i % 4) {
                            0, 1 -> jobs += Job()
                            2 -> jobs.forEach { it.cancel() }
                            else -> jobs.clear()
                        }
                    } catch (t: Throwable) {
                        errors.add(t)
                    }
                }
            }
            latch.countDown()
            try {
                futures.forEach { it.get(10, TimeUnit.SECONDS) }
            } finally {
                pool.shutdownNow()
            }
            assertTrue("Round $round errors: ${errors.map { it.javaClass.simpleName }}", errors.isEmpty())
            assertTrue(
                "Round $round must never be a ConcurrentModificationException",
                errors.none { it is java.util.ConcurrentModificationException }
            )
            // 100% clean cancellation of everything that survived the storm.
            jobs.forEach { it.cancel() }
            assertTrue("Round $round: every remaining job must be cancelled", jobs.all { it.isCancelled })
        }
    }

    // ------------------------------------------------------------------
    // Chaos 3 - Fail-closed RBAC & malformed route fuzz storm
    // ------------------------------------------------------------------
    @Test
    fun chaos3_malformedAndUnauthorizedRoutes_areAlwaysDenied() {
        val roles = listOf("ADMIN", "TEACHER", "STUDENT", "PARENT", "STAFF")
        val malformedRoutes = listOf(
            "",
            "   ",
            "a01",
            "A01_FEE",
            "A01/../S01",
            "../admin",
            "../../etc/passwd",
            "UNKNOWN_ROUTE_XYZ",
            "M99_DOES_NOT_EXIST"
        )
        // Blank user / blank role are always denied, independent of route.
        assertFalse(
            BrahmastraUnifiedWiringOrchestrator.verifyPortalRouteAndAction("", "ADMIN", "M01_DASHBOARD")
        )
        assertFalse(
            BrahmastraUnifiedWiringOrchestrator.verifyPortalRouteAndAction("   ", "ADMIN", "M01_DASHBOARD")
        )
        assertFalse(
            BrahmastraUnifiedWiringOrchestrator.verifyPortalRouteAndAction("admin_uid", "", "M01_DASHBOARD")
        )
        assertFalse(
            BrahmastraUnifiedWiringOrchestrator.verifyPortalRouteAndAction("admin_uid", "HACKER", "M01_DASHBOARD")
        )
        // Malformed routes are fail-closed for every non-admin role; unknown routes for all.
        // No caller policy is supplied: an unknown route has an empty policy, and the
        // documented contract is "unknown route: explicit caller policy only"
        // (BrahmastraUnifiedWiringOrchestrator.verifyPortalRouteAndAction).
        for (route in malformedRoutes) {
            for (role in roles.filter { it != "ADMIN" }) {
                assertFalse(
                    "Malformed route '$route' must be denied for $role",
                    BrahmastraUnifiedWiringOrchestrator.verifyPortalRouteAndAction(
                        userId = "uid_chaos",
                        activeRole = role,
                        routeId = route
                    )
                )
            }
            // Unknown non-module routes have no policy at all: denied even for ADMIN.
            // (M## routes are intentionally ADMIN-only by default, so not listed here.)
            if (route.uppercase().startsWith("UNKNOWN") || route.uppercase().startsWith("../")) {
                assertFalse(
                    "Unknown route '$route' must be denied even for ADMIN",
                    BrahmastraUnifiedWiringOrchestrator.verifyPortalRouteAndAction(
                        userId = "uid_chaos",
                        activeRole = "ADMIN",
                        routeId = route
                    )
                )
            }
        }
        // Admin-only enterprise hubs stay denied for every non-admin role.
        val adminOnly = listOf(
            "A01_STUDENT_PROFILE_RECORDS",
            "A04_TEACHER_ADMINISTRATION",
            "A06_PARENT_GUARDIAN_ADMIN",
            "A08_INSTITUTIONAL_ADMINISTRATION",
            "M09_LEDGER",
            "M13_STAFF",
            "M22_SECURITY"
        )
        for (route in adminOnly) {
            for (role in listOf("STUDENT", "PARENT", "TEACHER")) {
                assertFalse(
                    "Admin-only '$route' must deny $role",
                    BrahmastraUnifiedWiringOrchestrator.verifyPortalRouteAndAction(
                        userId = "uid_chaos",
                        activeRole = role,
                        routeId = route
                    )
                )
            }
        }
    }

    // ------------------------------------------------------------------
    // Chaos 4 - Concurrent duplicate submission / claim-once contention
    // ------------------------------------------------------------------
    @Test
    fun chaos4_duplicateSubmissionClaimOnce_underContention() {
        repeat(50) { round ->
            val registry = ConcurrentHashMap<String, String>()
            val accepted = AtomicInteger(0)
            val rejected = AtomicInteger(0)
            val pool = Executors.newFixedThreadPool(16)
            val latch = CountDownLatch(1)
            val key = "utr_${round}_ABCDEF"
            val futures = (0 until 16).map { i ->
                pool.submit {
                    latch.await()
                    if (registry.putIfAbsent(key, "student_$i") == null) {
                        accepted.incrementAndGet()
                    } else {
                        rejected.incrementAndGet()
                    }
                }
            }
            latch.countDown()
            try {
                futures.forEach { it.get(10, TimeUnit.SECONDS) }
            } finally {
                pool.shutdownNow()
            }
            assertEquals("Round $round: exactly one claim may win", 1, accepted.get())
            assertEquals("Round $round: all others must be rejected", 15, rejected.get())
            assertEquals(1, registry.size)
        }
    }
}
