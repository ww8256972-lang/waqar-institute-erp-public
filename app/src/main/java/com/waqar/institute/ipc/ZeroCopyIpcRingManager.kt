package com.waqar.institute.ipc

import androidx.annotation.Keep
import org.lsposed.lsparanoid.Obfuscate

@Obfuscate
@Keep
object ZeroCopyIpcRingManager {
    private var nativeLoaded = false

    init {
        nativeLoaded = runCatching {
            System.loadLibrary("waqar_native_security")
            true
        }.getOrDefault(false)
    }

    @Keep
    private external fun nativePublishZeroCopyFrame(frameBytes: ByteArray): Long

    private const val MAX_IPC_FRAME_BYTES = 64 * 1024

    fun publishPortalEventZeroCopy(portalTag: String, eventSummary: String): Long {
        if (!nativeLoaded) return -1L
        val payload = "$portalTag|${eventSummary.take(4096)}|${System.nanoTime()}".toByteArray(Charsets.UTF_8)
        if (payload.size > MAX_IPC_FRAME_BYTES) return -1L
        return runCatching { nativePublishZeroCopyFrame(payload) }.getOrDefault(-1L)
    }
}
