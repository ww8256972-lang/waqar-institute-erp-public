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

    @Keep
    private external fun nativeEnterMicroVmExamSandbox(): Boolean

    fun activateIsolatedExamMicroVm(): Boolean {
        if (!nativeLoaded) return false
        val ok = runCatching { nativeEnterMicroVmExamSandbox() }.getOrDefault(false)
        isSandboxActive = ok
        return ok
    }

    fun runSandboxedIntegrityCheck(payload: ByteArray, rollingSeed: Long): Boolean {
        if (payload.isEmpty() || payload.size > MAX_SANDBOX_PAYLOAD_BYTES) return false
        return runCatching {
            com.waqar.institute.security.BinaryVirtualizationBridge.executeVirtualizedCheck(payload, rollingSeed)
        }.getOrDefault(false)
    }
}
