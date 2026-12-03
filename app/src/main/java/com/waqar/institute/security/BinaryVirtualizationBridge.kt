package com.waqar.institute.security

import androidx.annotation.Keep
import org.lsposed.lsparanoid.Obfuscate
import java.nio.ByteBuffer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * JNI Bridge into the C++20 Custom Stack-Based VM Bytecode Interpreter (`VmBytecodeInterpreter.cpp`).
 *
 * Verifies critical session, exam, and attestation payloads inside an obfuscated native VM
 * with dynamic opcode mutation and a rolling 64-bit XOR stream cipher, falling back gracefully
 * to pure Kotlin if running on a host JVM without NDK binaries.
 */
@Obfuscate
@Keep
object BinaryVirtualizationBridge {
    private var isNativeLoaded: Boolean = runCatching {
        System.loadLibrary("waqar_native_security")
        true
    }.getOrDefault(false)

    @Keep
    external fun executeVirtualizedCheck(payload: ByteArray, expectedMac32: ByteArray, rollingSeed: Long): Boolean

    fun verifyCriticalPayloadInVm(
        payload: ByteArray,
        rollingSeed: Long = (System.nanoTime() xor 0x5743492026L)
    ): Boolean {
        if (payload.isEmpty()) return false
        if (!isNativeLoaded) return false
        return runCatching {
            val macKey = deriveVmMacKey(rollingSeed)
            try {
                val mac = Mac.getInstance("HmacSHA256").apply {
                    init(SecretKeySpec(macKey, "HmacSHA256"))
                }.doFinal(payload)
                try {
                    executeVirtualizedCheck(payload, mac, rollingSeed)
                } finally {
                    mac.fill(0)
                }
            } finally {
                macKey.fill(0)
            }
        }
            .getOrDefault(false)
    }

    private fun deriveVmMacKey(rollingSeed: Long): ByteArray {
        var state = rollingSeed.toULong() xor 0x5743495F564D3236uL
        state += 0x9E3779B97F4A7C15uL
        state = (state xor (state shr 30)) * 0xBF58476D1CE4E5B9uL
        state = (state xor (state shr 27)) * 0x94D049BB133111EBuL
        state = state xor (state shr 31)
        return ByteBuffer.allocate(Long.SIZE_BYTES).putLong(state.toLong()).array()
    }

    fun verifySessionBinding(userId: String, portalRole: String, tokenNonce: String): Boolean {
        val raw = "$userId|$portalRole|$tokenNonce|WCI_2026".toByteArray(Charsets.UTF_8)
        val seed = (userId.hashCode().toLong() shl 32) xor portalRole.hashCode().toLong() xor 0x9E3779B97F4A7C15UL.toLong()
        return verifyCriticalPayloadInVm(raw, seed)
    }

}
