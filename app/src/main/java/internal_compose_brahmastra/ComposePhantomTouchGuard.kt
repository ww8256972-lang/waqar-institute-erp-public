package internal_compose_brahmastra

import android.os.Build
import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInteropFilter

/**
 * 2. `internal_compose_brahmastra/ComposePhantomTouchGuard.kt`
 * Jetpack Compose `Modifier.ultraSecureTouchGuard()` that inspects raw `MotionEvent` flags
 * (`FLAG_WINDOW_IS_OBSCURED` and `FLAG_WINDOW_IS_PARTIALLY_OBSCURED`) to block floating
 * overlay apps (floating AI/screen-share overlays) and validates elliptical finger touch geometry.
 */
object ComposePhantomTouchGuard {

    data class TouchSecurityAudit(
        val allowed: Boolean,
        val obscuredByOverlay: Boolean,
        val syntheticMacroSuspected: Boolean,
        val reason: String
    )

    @Volatile
    private var lastDownMonoMs: Long = 0L
    @Volatile
    private var rapidAutoClickStreak: Int = 0
    private const val MIN_HUMAN_TAP_INTERVAL_MS = 18L

    fun evaluateMotionEventFlagsAndGeometry(
        motionFlags: Int,
        touchMajorPx: Float = 18f,
        touchMinorPx: Float = 14f,
        pressure: Float = 0.45f
    ): TouchSecurityAudit {
        val isObscured = (motionFlags and MotionEvent.FLAG_WINDOW_IS_OBSCURED) != 0 ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                (motionFlags and MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED) != 0)
        if (isObscured) {
            return TouchSecurityAudit(
                allowed = false,
                obscuredByOverlay = true,
                syntheticMacroSuspected = false,
                reason = "BLOCKED_OVERLAY_TAPJACKING"
            )
        }
        // Android framework MotionEvent.FLAG_IS_ACCESSIBILITY_EVENT / FLAG_IS_GENERATED_BY_ACCESSIBILITY_SERVICE (0x800)
        val a11yInjected = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            (motionFlags and 0x800) != 0
        if (a11yInjected) {
            return TouchSecurityAudit(
                allowed = false,
                obscuredByOverlay = false,
                syntheticMacroSuspected = true,
                reason = "BLOCKED_ACCESSIBILITY_SYNTHETIC_TOUCH"
            )
        }
        val nonFiniteGeometry = !touchMajorPx.isFinite() || !touchMinorPx.isFinite() || !pressure.isFinite()
        val zeroContactArea = nonFiniteGeometry || (touchMajorPx <= 0f && touchMinorPx <= 0f && pressure <= 0f)
        if (zeroContactArea) {
            return TouchSecurityAudit(
                allowed = false,
                obscuredByOverlay = false,
                syntheticMacroSuspected = true,
                reason = "BLOCKED_ZERO_AREA_SYNTHETIC_CLICK"
            )
        }
        return TouchSecurityAudit(
            allowed = true,
            obscuredByOverlay = false,
            syntheticMacroSuspected = false,
            reason = "GENUINE_TOUCH_VERIFIED"
        )
    }

    fun evaluateLiveMotionEvent(event: MotionEvent): TouchSecurityAudit {
        val isFingerDown = event.actionMasked == MotionEvent.ACTION_DOWN &&
            event.pointerCount > 0 &&
            event.getToolType(0) == MotionEvent.TOOL_TYPE_FINGER
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            val nowMono = runCatching { SystemClock.elapsedRealtime() }.getOrElse { System.nanoTime() / 1_000_000L }
            val dt = nowMono - lastDownMonoMs
            if (lastDownMonoMs > 0L && dt in 0 until MIN_HUMAN_TAP_INTERVAL_MS) {
                rapidAutoClickStreak++
                if (rapidAutoClickStreak >= 4) {
                    lastDownMonoMs = nowMono
                    return TouchSecurityAudit(
                        allowed = false,
                        obscuredByOverlay = false,
                        syntheticMacroSuspected = true,
                        reason = "BLOCKED_IMPOSSIBLE_CADENCE_AUTOCLICKER"
                    )
                }
            } else {
                rapidAutoClickStreak = 0
            }
            lastDownMonoMs = nowMono
        }
        return evaluateMotionEventFlagsAndGeometry(
            motionFlags = event.flags,
            touchMajorPx = if (isFingerDown) event.touchMajor else 18f,
            touchMinorPx = if (isFingerDown) event.touchMinor else 14f,
            pressure = if (isFingerDown) event.pressure else 0.45f
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
fun Modifier.ultraSecureTouchGuard(
    onBlockedOverlayOrMacro: ((String) -> Unit)? = null
): Modifier = this.pointerInteropFilter { event ->
    val verdict = ComposePhantomTouchGuard.evaluateLiveMotionEvent(event)
    if (!verdict.allowed) {
        onBlockedOverlayOrMacro?.invoke(verdict.reason)
        true // Consume and block the obscured/synthetic touch event
    } else {
        false // Allow normal Compose propagation
    }
}
