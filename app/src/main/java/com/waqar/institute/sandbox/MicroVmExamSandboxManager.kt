package com.waqar.institute.sandbox

import androidx.annotation.Keep
import org.lsposed.lsparanoid.Obfuscate

@Obfuscate
@Keep
object MicroVmExamSandboxManager {
    sealed class ActivationResult {
        object Activated : ActivationResult()
        data class Failed(val reason: String) : ActivationResult()
    }

    private val nativeLoadFailure: String?

    init {
        nativeLoadFailure = runCatching {
            System.loadLibrary("waqar_native_security")
            null
        }.exceptionOrNull()?.let { "Required native exam sandbox is unavailable: ${it.localizedMessage ?: "native library load failed"}" }
    }

    @Keep
    private external fun nativeEnterMicroVmExamSandbox(): Boolean

    fun activateIsolatedExamMicroVm(): ActivationResult {
        nativeLoadFailure?.let { return ActivationResult.Failed(it) }
        return try {
            if (nativeEnterMicroVmExamSandbox()) {
                ActivationResult.Activated
            } else {
                ActivationResult.Failed("Native exam sandbox activation was rejected.")
            }
        } catch (error: UnsatisfiedLinkError) {
            ActivationResult.Failed("Native exam sandbox activation failed: ${error.localizedMessage ?: "native entry point unavailable"}")
        } catch (error: SecurityException) {
            ActivationResult.Failed("Native exam sandbox activation failed: ${error.localizedMessage ?: "security restriction"}")
        } catch (error: Exception) {
            ActivationResult.Failed("Native exam sandbox activation failed: ${error.localizedMessage ?: "unexpected native error"}")
        }
    }
}
