package com.waqar.institute.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.annotation.Keep
import com.example.security.MemoryScrubberLifecycleObserver
import java.security.KeyStore
import java.util.Arrays
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * ARM TrustZone & Trusted Execution Environment (TEE) / StrongBox Hardware Security Manager.
 *
 * Implements AndroidKeyStore AES-256-GCM encryption and hardware-backed HMAC derivation.
 * Native rolling/code state is never treated as a hardware secret or cryptographic key.
 */
@Keep
object TeeSecurityManager {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TEE_KEY_ALIAS = "wci_trustzone_tee_aes256_gcm_key_v1"
    private const val HARDWARE_HMAC_KEY_ALIAS = "wci_tee_hardware_hmac_key_v1"
    private const val GCM_TAG_LENGTH_BITS = 128
    private var nativeLoaded = false

    init {
        nativeLoaded = runCatching {
            System.loadLibrary("waqar_native_security")
            true
        }.recoverCatching {
            System.loadLibrary("native-security")
            true
        }.recoverCatching {
            System.loadLibrary("wci_native_security")
            true
        }.getOrDefault(false)
    }

    fun deriveHardwareBoundKey(seed: ByteArray): ByteArray {
        require(seed.isNotEmpty()) { "Hardware key derivation requires non-empty input." }
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val key = (keyStore.getEntry(HARDWARE_HMAC_KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
            ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, ANDROID_KEYSTORE).run {
                init(
                    KeyGenParameterSpec.Builder(
                        HARDWARE_HMAC_KEY_ALIAS,
                        KeyProperties.PURPOSE_SIGN
                    )
                        .setKeySize(256)
                        .setDigests(KeyProperties.DIGEST_SHA256)
                        .build()
                )
                generateKey()
            }
        val keyInfo = runCatching {
            SecretKeyFactory.getInstance(key.algorithm, ANDROID_KEYSTORE)
                .getKeySpec(key, KeyInfo::class.java) as KeyInfo
        }.getOrElse {
            throw SecurityException("Unable to verify hardware-backed HMAC key.", it)
        }
        @Suppress("DEPRECATION")
        if (!keyInfo.isInsideSecureHardware) {
            throw SecurityException("Hardware-backed HMAC key is unavailable; refusing software derivation.")
        }
        return Mac.getInstance("HmacSHA256").run {
            init(key)
            doFinal(seed)
        }
    }

    @Keep
    @Deprecated("Native rolling state is obfuscation only and is not key material.")
    external fun deriveTrustZoneBoundKeyMask(hardwareSeed: ByteArray): ByteArray

    data class HardwareKeyAttestation(
        val keyAlias: String,
        val isInsideSecureHardware: Boolean,
        val isStrongBoxBacked: Boolean,
        val blockMode: String,
        val keySizeBits: Int
    )

    fun hasStrongBoxHardware(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)

    /**
     * Generates or loads the hardware-backed AES-256-GCM key inside ARM TrustZone TEE / StrongBox.
     */
    fun getOrCreateTeeMasterKey(context: Context, requireUserAuth: Boolean = false): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existingEntry = keyStore.getEntry(TEE_KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existingEntry != null) {
            if (requireUserAuth) {
                val keyInfo = runCatching {
                    val factory = SecretKeyFactory.getInstance(
                        existingEntry.secretKey.algorithm,
                        ANDROID_KEYSTORE
                    )
                    factory.getKeySpec(existingEntry.secretKey, KeyInfo::class.java) as KeyInfo
                }.getOrElse {
                    throw SecurityException("Unable to verify TEE user-authentication posture.", it)
                }
                if (!keyInfo.isUserAuthenticationRequired) {
                    throw SecurityException(
                        "Existing TEE key is not user-authenticated; refusing authentication fallback."
                    )
                }
            }
            return existingEntry.secretKey
        }

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val specBuilder = KeyGenParameterSpec.Builder(
            TEE_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)

        if (requireUserAuth) {
            specBuilder.setUserAuthenticationRequired(true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                specBuilder.setUserAuthenticationParameters(
                    300,
                    KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL
                )
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && hasStrongBoxHardware(context)) {
            val strongBoxKey = runCatching {
                specBuilder.setIsStrongBoxBacked(true)
                keyGenerator.init(specBuilder.build())
                keyGenerator.generateKey()
            }.getOrNull()
            if (strongBoxKey != null) return strongBoxKey
            specBuilder.setIsStrongBoxBacked(false)
        }

        return runCatching {
            keyGenerator.init(specBuilder.build())
            keyGenerator.generateKey()
        }.getOrElse { error ->
            if (requireUserAuth) {
                throw SecurityException(
                    "TEE user-authenticated key generation is unavailable; refusing insecure fallback.",
                    error
                )
            }
            throw error
        }
    }

    /**
     * Inspects whether the active key resides inside isolated ARM TrustZone TEE / StrongBox hardware.
     */
    fun inspectHardwareKeyAttestation(context: Context): HardwareKeyAttestation = runCatching {
        val secretKey = getOrCreateTeeMasterKey(context)
        val factory = SecretKeyFactory.getInstance(secretKey.algorithm, ANDROID_KEYSTORE)
        val keyInfo = factory.getKeySpec(secretKey, KeyInfo::class.java) as KeyInfo
        @Suppress("DEPRECATION")
        val insideHardware = keyInfo.isInsideSecureHardware
        // Report the ACTUAL key security level, never mere StrongBox availability.
        val strongBoxBacked = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            keyInfo.securityLevel == KeyProperties.SECURITY_LEVEL_STRONGBOX
        } else {
            false
        }
        HardwareKeyAttestation(
            keyAlias = TEE_KEY_ALIAS,
            isInsideSecureHardware = insideHardware,
            isStrongBoxBacked = strongBoxBacked,
            blockMode = KeyProperties.BLOCK_MODE_GCM,
            keySizeBits = keyInfo.keySize
        )
    }.getOrElse {
        HardwareKeyAttestation(
            keyAlias = TEE_KEY_ALIAS,
            isInsideSecureHardware = false,
            isStrongBoxBacked = false, // unknown on failure: never claim StrongBox
            blockMode = KeyProperties.BLOCK_MODE_GCM,
            keySizeBits = 256
        )
    }

    /**
     * Seals sensitive multi-tenant credentials or master keys using AndroidKeyStore AES-256-GCM.
     * Tenant context is bound as AAD; native rolling state is not part of the trust anchor.
     */
    fun encryptWithTrustZoneTee(
        context: Context,
        plaintext: ByteArray,
        tenantContextSeed: String = "WCI_ENTERPRISE_TENANT_V1"
    ): String {
        MemoryScrubberLifecycleObserver.registerSensitiveBytes(plaintext)
        val secretKey = getOrCreateTeeMasterKey(context)
        val aad = tenantContextSeed.toByteArray(Charsets.UTF_8)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        cipher.updateAAD(aad)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext)

        val payload = ByteArray(1 + iv.size + ciphertext.size)
        payload[0] = iv.size.toByte()
        System.arraycopy(iv, 0, payload, 1, iv.size)
        System.arraycopy(ciphertext, 0, payload, 1 + iv.size, ciphertext.size)
        Arrays.fill(aad, 0.toByte())
        return Base64.encodeToString(payload, Base64.NO_WRAP)
    }

    /**
     * Unseals an AndroidKeyStore AES-256-GCM payload, verifying its 128-bit tag and tenant AAD.
     */
    fun decryptWithTrustZoneTee(
        context: Context,
        encodedPayload: String,
        tenantContextSeed: String = "WCI_ENTERPRISE_TENANT_V1"
    ): ByteArray {
        val raw = Base64.decode(encodedPayload, Base64.NO_WRAP)
        val secretKey = getOrCreateTeeMasterKey(context)
        val aad = tenantContextSeed.toByteArray(Charsets.UTF_8)

        val ivLen = raw[0].toInt() and 0xFF
        val iv = raw.copyOfRange(1, 1 + ivLen)
        val cipherBytes = raw.copyOfRange(1 + ivLen, raw.size)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        cipher.updateAAD(aad)
        val decrypted = cipher.doFinal(cipherBytes)
        Arrays.fill(aad, 0.toByte())
        MemoryScrubberLifecycleObserver.registerSensitiveBytes(decrypted)
        return decrypted
    }
}
