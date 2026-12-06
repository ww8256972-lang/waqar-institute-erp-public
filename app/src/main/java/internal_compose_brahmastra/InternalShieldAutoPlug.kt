package internal_compose_brahmastra

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 6. `internal_compose_brahmastra/InternalShieldAutoPlug.kt`
 * Plug-and-Play Entry Point (`ArmInternalComposeShield()`) and `SecureScreenWrapper { ... }`
 * Composable connecting `HomomorphicLedgerGuard`, `ComposePhantomTouchGuard`,
 * `CodingSandboxCage`, `RoleCapabilityGate`, and `MonotonicCausalityClock`.
 */
object InternalShieldAutoPlug {

    data class InternalShieldSnapshot(
        val armed: Boolean,
        val causalityClockIntact: Boolean,
        val homomorphicSelfTestPassed: Boolean,
        val sandboxAstSelfTestPassed: Boolean,
        val roleGateSelfTestPassed: Boolean = true
    )

    private val armedFlag = AtomicBoolean(false)
    private val ledgerGuard = HomomorphicLedgerGuard()

    fun ArmInternalComposeShield(context: Context? = null): InternalShieldSnapshot {
        MonotonicCausalityClock.recalibrateAnchor()
        val causality = MonotonicCausalityClock.verifyWallClockCausality()
        val persistedRollback = if (context != null) {
            val rollback = MonotonicCausalityClock.hasPersistedClockRollback(context)
            if (!rollback) {
                MonotonicCausalityClock.persistHighWaterMark(context)
            }
            rollback
        } else {
            false
        }

        val m1 = ledgerGuard.maskNonNegativeFeePaise(15_000L, 101L)
        val m2 = ledgerGuard.maskNonNegativeFeePaise(5_000L, 202L)
        val mSum = ledgerGuard.addHomomorphically(m1, m2)
        val homomorphicOk = ledgerGuard.unmaskInteger(mSum) == 20_000L

        val astClean = CodingSandboxCage.scanSourceCodeAst("print('Hello Waqar Institute')").isSafeToExecute
        val astExploitBlocked = !CodingSandboxCage.scanSourceCodeAst("Runtime.getRuntime().exec('su')").isSafeToExecute &&
            !CodingSandboxCage.scanSourceCodeAst("Class.forName(\"x\").getDeclaredMethod(\"y\")").isSafeToExecute

        val forgedStudentToken = RoleCapabilityGate.issueCapabilityToken(
            userId = "u_selftest",
            activeRole = "STUDENT",
            routeId = "selftest_route"
        )
        val roleGateOk = !RoleCapabilityGate.verifyCapabilityToken(
            token = forgedStudentToken,
            requiredRoles = setOf("ADMIN")
        )

        val causalityClockIntact = !causality.clockRollbackTamperDetected && !persistedRollback
        val sandboxAstOk = astClean && astExploitBlocked
        // Armed only when every self-test actually passed (never a hardcoded all-green status).
        val allSelfTestsPassed = causalityClockIntact && homomorphicOk && sandboxAstOk && roleGateOk
        armedFlag.set(allSelfTestsPassed)
        return InternalShieldSnapshot(
            armed = allSelfTestsPassed,
            causalityClockIntact = causalityClockIntact,
            homomorphicSelfTestPassed = homomorphicOk,
            sandboxAstSelfTestPassed = sandboxAstOk,
            roleGateSelfTestPassed = roleGateOk
        )
    }

    fun getLedgerGuard(): HomomorphicLedgerGuard = ledgerGuard

    fun isArmed(): Boolean = armedFlag.get()
}

@Composable
fun SecureScreenWrapper(
    modifier: Modifier = Modifier,
    onOverlayBlocked: ((String) -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .ultraSecureTouchGuard(onBlockedOverlayOrMacro = onOverlayBlocked)
    ) {
        content()
    }
}
