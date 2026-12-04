package com.waqar.institute.security

import internal_compose_brahmastra.HomomorphicLedgerGuard
import internal_compose_brahmastra.InternalShieldAutoPlug
import math_brahmastra_native.MathShieldConnector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import security_brahmastra.CanaryWatermark
import security_brahmastra.PowChallenge
import security_brahmastra.SecurityBridge

@RunWith(RobolectricTestRunner::class)
class Phase6BridgeAndHardeningTest {

    @Test
    fun internalShieldAutoPlug_armsAndPassesAllSelfTests() {
        val ctx = RuntimeEnvironment.getApplication()
        val snap = InternalShieldAutoPlug.ArmInternalComposeShield(ctx)
        assertTrue(snap.armed)
        assertTrue(snap.homomorphicSelfTestPassed)
        assertTrue(snap.sandboxAstSelfTestPassed)
        assertTrue(snap.roleGateSelfTestPassed)
    }

    @Test(expected = IllegalArgumentException::class)
    fun homomorphicLedgerGuard_rejectsNegativeFeePaise() {
        val guard = HomomorphicLedgerGuard()
        guard.maskNonNegativeFeePaise(-100L, 42L)
    }

    @Test
    fun mathShieldConnector_signAndVerifyEnvelopeRoundTrip() {
        val ctx = RuntimeEnvironment.getApplication()
        val state = MathShieldConnector.armMathBrahmastra(ctx)
        assertTrue(state.shamirShareCount >= 3)
        val envelope = MathShieldConnector.signWithMathShield("""{"feePaise":50000}""")
        assertTrue(MathShieldConnector.verifySignedEnvelope(envelope))
        MathShieldConnector.scrubSessionState()
    }

    @Test
    fun securityBridge_freshNoncePowAndHashChainAndCanary() {
        val ctx = RuntimeEnvironment.getApplication()
        val session = SecurityBridge.initBrahmastraShield("stu_p6", "STUDENT", "sess_p6", ctx)
        assertEquals("stu_p6", CanaryWatermark.extractTextCanary(session.canarySample)?.substringBefore("|"))
        SecurityBridge.recordAnsweredQuestionInChain("Q1", 1, ctx)
        assertTrue(SecurityBridge.verifyHashChainIntegrity())

        val nonce = PowChallenge.issueChallengeNonce()
        assertTrue(PowChallenge.isIssuedNonceValid(nonce))

        val wrapped = SecurityBridge.wrapExamSubmissionWithFreshNonce("""{"exam":"p6"}""", powDifficulty = 2)
        assertTrue(PowChallenge.verifyPoWHeader(wrapped.powHeaderValue, minDifficulty = 2))
    }
}
