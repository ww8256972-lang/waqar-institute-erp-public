package com.waqar.institute.sandbox

import androidx.annotation.Keep
import org.lsposed.lsparanoid.Obfuscate

@Obfuscate
@Keep
object MicroVmExamSandboxManager {
    private const val MAX_SANDBOX_PAYLOAD_BYTES = 65_536
    private var nativeLoaded = false

    @Volatile
    var isSandboxActive: Boolean = false
        private set

    init {
        nativeLoaded = runCatching {
            System.loadLibrary("waqar_native_security")
            true
        }.getOrDefault(false)
    }

    sealed class ActivationResult {
        object Activated : ActivationResult()
        data class Failed(val reason: String) : ActivationResult()
    }

    @Keep
    private external fun nativeEnterMicroVmExamSandbox(): Boolean

    fun activateIsolatedExamMicroVm(): Boolean {
        if (!nativeLoaded) return false
        val ok = runCatching { nativeEnterMicroVmExamSandbox() }.getOrDefault(false)
        isSandboxActive = ok
        return ok
    }

    fun activateIsolatedExamMicroVmResult(): ActivationResult {
        if (!nativeLoaded) {
            return ActivationResult.Failed("Native exam micro-VM library unavailable.")
        }
        val ok = activateIsolatedExamMicroVm()
        return if (ok) {
            ActivationResult.Activated
        } else {
            ActivationResult.Failed("Native exam micro-VM sandbox activation failed.")
        }
    }

    fun runSandboxedIntegrityCheck(payload: ByteArray, rollingSeed: Long): Boolean {
        if (payload.isEmpty() || payload.size > MAX_SANDBOX_PAYLOAD_BYTES) return false
        return runCatching {
            com.waqar.institute.security.BinaryVirtualizationBridge.executeVirtualizedCheck(payload, rollingSeed)
        }.getOrDefault(false)
    }
}
