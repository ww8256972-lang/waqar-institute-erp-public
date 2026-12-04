package com.waqar.institute.security

import android.app.Activity
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display

/**
 * [A1] Exam Kiosk Lock-Task + HDMI / USB-C / Miracast / Chromecast Screen-Cast Blocker.
 *
 * Engages Android Screen Pinning (`startLockTask()`) during proctored CBT exams and listens
 * for any non-default physical or virtual presentation display (`Display.DEFAULT_DISPLAY`),
 * immediately notifying the CBT player to lock/flag the session if mirroring is attempted.
 */
object ExamDisplayAndKioskShield {
    @Volatile
    private var displayListener: DisplayManager.DisplayListener? = null

    fun hasExternalOrVirtualDisplay(context: Context): Boolean {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager ?: return false
        return dm.displays.any { d ->
            d.displayId != Display.DEFAULT_DISPLAY && d.state != Display.STATE_OFF
        }
    }

    fun isMultiWindowOrPipActive(activity: Activity): Boolean {
        val multiWindow = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching { activity.isInMultiWindowMode }.getOrDefault(false)
        } else {
            false
        }
        val pip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { activity.isInPictureInPictureMode }.getOrDefault(false)
        } else {
            false
        }
        return multiWindow || pip
    }

    fun engageExamKioskAndDisplayWatchdog(
        activity: Activity,
        onExternalDisplayDetected: (String) -> Unit
    ) {
        runCatching { com.example.security.PreExamSecurityGate.scrubSystemClipboard(activity) }
        runCatching { activity.startLockTask() }
        if (isMultiWindowOrPipActive(activity)) {
            onExternalDisplayDetected("Split-screen / Picture-in-Picture mode is blocked during exams.")
        }
        val dm = activity.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager ?: return
        // Unregister any stale listener before registering a fresh one
        displayListener?.let { old -> runCatching { dm.unregisterDisplayListener(old) } }

        if (hasExternalOrVirtualDisplay(activity)) {
            onExternalDisplayDetected("External HDMI / USB-C / Wireless Cast display detected. Exam locked.")
        }

        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) {
                if (displayId != Display.DEFAULT_DISPLAY) {
                    val name = dm.getDisplay(displayId)?.name ?: "External Display #$displayId"
                    onExternalDisplayDetected("Blocked screen cast / HDMI mirror: $name")
                }
            }

            override fun onDisplayRemoved(displayId: Int) = Unit

            override fun onDisplayChanged(displayId: Int) {
                if (displayId != Display.DEFAULT_DISPLAY && hasExternalOrVirtualDisplay(activity)) {
                    onExternalDisplayDetected("Active external presentation display detected during exam.")
                }
            }
        }
        displayListener = listener
        runCatching { dm.registerDisplayListener(listener, Handler(Looper.getMainLooper())) }
    }

    fun releaseExamKioskAndDisplayWatchdog(activity: Activity) {
        val dm = activity.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        displayListener?.let { listener ->
            runCatching { dm?.unregisterDisplayListener(listener) }
        }
        displayListener = null
        runCatching { activity.stopLockTask() }
    }
}
