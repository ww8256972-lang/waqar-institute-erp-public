package com.example.security

import android.content.Context
import androidx.annotation.Keep
import com.waqar.institute.security.NativeSecurityBridge as WaqarNativeSecurityBridge
import org.lsposed.lsparanoid.Obfuscate

/**
 * Dynamic JNI `RegisterNatives` Bridge (`com.example.security.NativeSecurityBridge`).
 *
 * All native methods in this object are bound dynamically inside C++20 `JNI_OnLoad`
 * (`app/src/main/cpp/native-security.cpp`) with `-fvisibility=hidden -s -flto`,
 * leaving zero exported `Java_com_example_...` symbols in `.dynsym` when inspected
 * in IDA Pro, Ghidra, or MT Manager.
 */
@Obfuscate
@Keep
object NativeSecurityBridge {
    private var nativeLoaded = false

    init {
        nativeLoaded = runCatching {
            System.loadLibrary("waqar_native_security")
            true
        }.getOrDefault(false)
    }

    @Keep
    @JvmStatic
    external fun verifyEnvironmentIntegrity(context: Context): Boolean

    @Keep
    @JvmStatic
    external fun deriveKeyMaterial(): ByteArray

    fun isEnvironmentIntact(context: Context): Boolean {
        return if (nativeLoaded) {
            runCatching { verifyEnvironmentIntegrity(context.applicationContext) }
                .getOrDefault(false)
        } else {
            WaqarNativeSecurityBridge.initializeDefenseGradeSecurity(context).apkSignatureIntact
        }
    }

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val FALLBACK_MASK_ALIAS = "wci_native_bridge_hw_mask_v1"

    fun getHardwareDerivedKeyMask(): ByteArray {
        val ks = java.security.KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val secretKey = (ks.getEntry(FALLBACK_MASK_ALIAS, null) as? java.security.KeyStore.SecretKeyEntry)?.secretKey
            ?: javax.crypto.KeyGenerator.getInstance(
                android.security.keystore.KeyProperties.KEY_ALGORITHM_HMAC_SHA256,
                ANDROID_KEYSTORE
            ).run {
                init(
                    android.security.keystore.KeyGenParameterSpec.Builder(
                        FALLBACK_MASK_ALIAS,
                        android.security.keystore.KeyProperties.PURPOSE_SIGN
                    )
                        .setKeySize(256)
                        .setDigests(android.security.keystore.KeyProperties.DIGEST_SHA256)
                        .build()
                )
                generateKey()
            }
        val keyInfo = runCatching {
            javax.crypto.SecretKeyFactory.getInstance(secretKey.algorithm, ANDROID_KEYSTORE)
                .getKeySpec(secretKey, android.security.keystore.KeyInfo::class.java) as android.security.keystore.KeyInfo
        }.getOrElse {
            throw SecurityException("Unable to verify hardware-backed HMAC key.", it)
        }
        @Suppress("DEPRECATION")
        if (!keyInfo.isInsideSecureHardware) {
            throw SecurityException("Hardware-backed HMAC key is unavailable; refusing an ephemeral mask.")
        }
        val mac = javax.crypto.Mac.getInstance("HmacSHA256")
        mac.init(secretKey)
        return mac.doFinal(
            "${android.os.Build.BOARD}|${android.os.Build.HARDWARE}|${android.os.Build.MODEL}"
                .toByteArray(Charsets.UTF_8)
        )
    }
}
