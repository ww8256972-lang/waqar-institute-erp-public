package com.waqar.institute.security

import androidx.annotation.Keep
import org.lsposed.lsparanoid.Obfuscate

/**
 * JNI Bridge into the C++20 Custom Stack-Based VM Bytecode Interpreter (`VmBytecodeInterpreter.cpp`).
 *
 * Verifies critical session, exam, and attestation payloads inside an obfuscated native VM
 * with dynamic opcode mutation and a rolling 64-bit XOR stream cipher.
 *
 * FAIL CLOSED: if the native integrity library failed to load, verification returns false.
 * The previous tautological XOR-and-reverse-XOR JVM fallback (which always returned true
 * for non-empty payloads) has been removed.
 */
@Obfuscate
@Keep
object BinaryVirtualizationBridge {
    private var isNativeLoaded: Boolean = runCatching {
        System.loadLibrary("waqar_native_security")
        true
    }.getOrDefault(false)

    @Keep
    external fun executeVirtualizedCheck(payload: ByteArray, rollingSeed: Long): Boolean

    fun verifyCriticalPayloadInVm(
        payload: ByteArray,
        rollingSeed: Long = (System.nanoTime() xor 0x5743492026L)
    ): Boolean {
        if (payload.isEmpty()) return false
        if (!isNativeLoaded) {
            // FAIL CLOSED: native integrity library unavailable; no tautological JVM fallback.
            return false
        }
        return runCatching { executeVirtualizedCheck(payload, rollingSeed) }
            .getOrDefault(false)
    }

    fun verifySessionBinding(userId: String, portalRole: String, tokenNonce: String): Boolean {
        val raw = "$userId|$portalRole|$tokenNonce|WCI_2026".toByteArray(Charsets.UTF_8)
        val seed = (userId.hashCode().toLong() shl 32) xor portalRole.hashCode().toLong() xor 0x9E3779B97F4A7C15UL.toLong()
        return verifyCriticalPayloadInVm(raw, seed)
    }
}
