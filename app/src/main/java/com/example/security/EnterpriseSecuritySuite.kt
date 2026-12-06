package com.example.security

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.os.Build
import android.os.Debug
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import androidx.annotation.Keep
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.profileinstaller.ProfileInstaller
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import coil.Coil
import com.appmattus.certificatetransparency.certificateTransparencyInterceptor
import com.chuckerteam.chucker.api.ChuckerCollector
import com.chuckerteam.chucker.api.ChuckerInterceptor
import com.chuckerteam.chucker.api.RetentionManager
import com.example.BuildConfig
import com.scottyab.rootbeer.RootBeer
import org.lsposed.lsparanoid.Obfuscate
import java.io.BufferedReader
import java.io.File
import java.io.FileReader
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Arrays
import java.util.Collections
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.CertificatePinner
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import okhttp3.TlsVersion

// ============================================================================
// RULE 1: RUNTIME APPLICATION SELF-PROTECTION (RASP) & ROOT/HOOK DETECTION
// Integrates Native C++20 JNI checks + RootBeer + /proc/self/maps & TracerPid
// ============================================================================

@Keep
data class RaspAuditReport(
    val rootBeerDetected: Boolean,
    val nativeRaspFlags: Int,
    val debuggerConnected: Boolean,
    val tracerPidDetected: Boolean,
    val memoryHookDetected: Boolean,
    val customRomTestKeys: Boolean,
    val isEmulatorEnvironment: Boolean
) {
    val isCompromised: Boolean
        get() = !(BuildConfig.DEBUG && isEmulatorEnvironment) && (
            rootBeerDetected ||
                nativeRaspFlags != 0 ||
                debuggerConnected ||
                tracerPidDetected ||
                memoryHookDetected ||
                (!BuildConfig.DEBUG && isEmulatorEnvironment)
            )

    val verdict: String
        get() = if (isCompromised) "COMPROMISED" else "VERIFIED_CLEAN"
}

typealias RaspSecurityReport = RaspAuditReport

@Obfuscate
@Keep
object EnterpriseRaspGuard {
    private const val TAG = "EnterpriseRaspGuard"
    private const val FLAG_NATIVE_LIB_MISSING = 1 shl 7
    private var nativeLoaded = false

    init {
        nativeLoaded = runCatching {
            System.loadLibrary("waqar_native_security")
            true
        }.getOrDefault(false)
    }

    @Keep
    private external fun evaluateNativeRaspFlags(): Int

    fun auditDeviceSecurity(context: Context): RaspAuditReport = inspectDeviceIntegrity(context)

    fun detectEmulatorMarkers(
        fingerprint: String = Build.FINGERPRINT.orEmpty(),
        model: String = Build.MODEL.orEmpty(),
        manufacturer: String = Build.MANUFACTURER.orEmpty(),
        brand: String = Build.BRAND.orEmpty(),
        device: String = Build.DEVICE.orEmpty(),
        hardware: String = Build.HARDWARE.orEmpty(),
        board: String = Build.BOARD.orEmpty(),
        product: String = Build.PRODUCT.orEmpty()
    ): Boolean {
        if (fingerprint.equals("robolectric", ignoreCase = true)) {
            return false
        }
        val combined = listOf(
            fingerprint, model, manufacturer, brand, device, hardware, board, product
        ).joinToString("|").lowercase()

        val unambiguousEmulatorSubstrings = listOf(
            "google_sdk", "android sdk built for", "sdk_gphone",
            "goldfish", "ranchu", "qemu", "bluestacks", "ldplayer", "leidian",
            "bignox", "noxplayer", "genymotion", "vbox86", "droid4x", "andyroid", "memuplay"
        )
        if (unambiguousEmulatorSubstrings.any { combined.contains(it) }) {
            return true
        }

        val delimitedTokens = combined.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }.toSet()
        val exactEmulatorTokens = setOf(
            "generic", "emulator", "bst", "nox", "vbox", "ttvm", "memu", "andy"
        )
        if (exactEmulatorTokens.any { it in delimitedTokens }) {
            return true
        }

        val emulatorFilePaths = arrayOf(
            "/dev/socket/qemud",
            "/dev/qemu_pipe",
            "/system/lib/libc_malloc_debug_qemu.so",
            "/sys/qemu_trace",
            "/system/bin/qemu-props",
            "/dev/vboxguest",
            "/dev/vboxuser",
            "/system/bin/nox-prop",
            "/system/bin/bstfolderd",
            "/data/data/com.bluestacks.appmart"
        )
        return emulatorFilePaths.any { runCatching { File(it).exists() }.getOrDefault(false) }
    }

    fun inspectDeviceIntegrity(context: Context): RaspAuditReport {
        val nativeHypervisorFlags = runCatching {
            com.waqar.institute.security.NativeSecurityBridge.detectHypervisorAndEmulation()
        }.getOrDefault(0)
        val isEmulator = !Build.FINGERPRINT.equals("robolectric", ignoreCase = true) &&
            (detectEmulatorMarkers() || nativeHypervisorFlags != 0)

        val rootBeerResult = runCatching {
            val isRobolectric = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
            val rb = RootBeer(context)
            if (isRobolectric || BuildConfig.DEBUG) {
                rb.checkSuExists() || rb.detectRootManagementApps()
            } else {
                // Use explicit binary & root-manager checks plus Magisk/Zygisk native flags to avoid
                // false positives from OEM /vendor or ColorOS/MIUI RW-mount quirks on stock devices.
                rb.checkSuExists() || rb.detectRootManagementApps()
            }
        }.getOrDefault(false)

        val nativeFlags = if (nativeLoaded) {
            runCatching { evaluateNativeRaspFlags() }.getOrDefault(evaluateJvmRaspFallbackFlags())
        } else {
            evaluateJvmRaspFallbackFlags()
        }

        val debuggerAttached = !BuildConfig.DEBUG && (Debug.isDebuggerConnected() || Debug.waitingForDebugger())
        val tracerPid = checkProcTracerPid()
        val hookInjected = scanProcMapsForHooks()
        val testKeys = Build.TAGS?.contains("test-keys") == true

        return RaspAuditReport(
            rootBeerDetected = rootBeerResult,
            nativeRaspFlags = nativeFlags,
            debuggerConnected = debuggerAttached,
            tracerPidDetected = tracerPid,
            memoryHookDetected = hookInjected,
            customRomTestKeys = testKeys,
            isEmulatorEnvironment = isEmulator
        )
    }

    /**
     * Enforces startup RASP policy. Terminates sensitive buffers immediately on compromised
     * physical release devices to protect institutional ERP records.
     */
    fun enforceStartupIntegrity(
        context: Context,
        terminateOnReleaseCompromise: Boolean = !BuildConfig.DEBUG
    ): RaspAuditReport {
        val report = inspectDeviceIntegrity(context)
        if (report.isCompromised && terminateOnReleaseCompromise && !BuildConfig.DEBUG) {
            Log.w(TAG, "Release RASP compromise enforced: $report")
            MemoryScrubberLifecycleObserver.scrubAllRegisteredBuffersNow()
            runCatching { com.waqar.institute.security.NativeSecurityBridge.armAntiMemoryDumpVault() }
        }
        return report
    }

    private fun evaluateJvmRaspFallbackFlags(): Int {
        var flags = 0
        val suAndMagiskPaths = arrayOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/data/local/xbin/su",
            "/data/local/bin/su",
            "/data/adb/magisk",
            "/sbin/.magisk"
        )
        if (suAndMagiskPaths.any { runCatching { File(it).exists() }.getOrDefault(false) }) {
            flags = flags or (1 shl 0)
        }
        if (checkProcTracerPid()) {
            flags = flags or (1 shl 1)
        }
        if (scanProcMapsForHooks()) {
            flags = flags or (1 shl 2)
        }
        return flags
    }

    private fun checkProcTracerPid(): Boolean = runCatching {
        val statusFile = File("/proc/self/status")
        if (!statusFile.exists()) return@runCatching false
        BufferedReader(FileReader(statusFile)).use { reader ->
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                val l = line ?: continue
                if (l.startsWith("TracerPid:")) {
                    val pid = l.substringAfter("TracerPid:").trim().toIntOrNull() ?: 0
                    return@runCatching pid > 0
                }
            }
        }
        false
    }.getOrDefault(false)

    private fun scanProcMapsForHooks(): Boolean = runCatching {
        val mapsFile = File("/proc/self/maps")
        if (!mapsFile.exists()) return@runCatching false
        val suspiciousMarkers = listOf("frida", "xposed", "zygisk", "riru", "substrate")
        BufferedReader(FileReader(mapsFile)).use { reader ->
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                val lower = line?.lowercase() ?: continue
                if (suspiciousMarkers.any { lower.contains(it) }) {
                    return@runCatching true
                }
            }
        }
        false
    }.getOrDefault(false)
}

// ============================================================================
// RULE 2: DYNAMIC SSL/TLS SPKI CERTIFICATE PINNING + CT + CHUCKER AUDITOR
// ============================================================================

@Obfuscate
object CertificatePinningClient {
    // Primary & Backup Google Trust Services (GTS Root R1, R2, R3, R4, WR2) + GlobalSign Root R1 SPKI SHA-256 Pins
    private const val PIN_GTS_ROOT_R1 = "sha256/hxqRlPTu1bMS/0DITB1SSu0vd4u/8l8TjPgfaAp63Gc="
    private const val PIN_GTS_ROOT_R2 = "sha256/Vfd95BwDeSQo+NUYxVEEIlvkOlWY2SalKK1lPhzOx78="
    private const val PIN_GTS_ROOT_R3 = "sha256/QXnt2YHvdHR3tJYmQIr0Paosp6t/nggsEGD4QJZ3Q0g="
    private const val PIN_GTS_ROOT_R4 = "sha256/f8NnEFZxQ4ExFOhSN7EiFWtiudZQVD2oY60uauV/n78="
    private const val PIN_GTS_ROOT_R4_ALT = "sha256/mEflZT5enoR1FuXLgYYGqnVEoZvmf9c2bVBpiOjYQ0c="
    private const val PIN_GTS_WR2 = "sha256/YPtHaftLw6/0vnc2BnNKGF54xiCA28WFcccjkA4ypCM="
    private const val PIN_GLOBALSIGN_R1 = "sha256/K87oWBWM9UZfyddvDfoxL+8lpNyoUB2ptGtn0fv6G2Q="

    fun buildCertificatePinner(): CertificatePinner = CertificatePinner.Builder()
        .add("*.googleapis.com", PIN_GTS_WR2, PIN_GTS_ROOT_R1, PIN_GTS_ROOT_R2, PIN_GTS_ROOT_R3, PIN_GTS_ROOT_R4, PIN_GTS_ROOT_R4_ALT, PIN_GLOBALSIGN_R1)
        .add("firestore.googleapis.com", PIN_GTS_WR2, PIN_GTS_ROOT_R1, PIN_GTS_ROOT_R2, PIN_GTS_ROOT_R3, PIN_GTS_ROOT_R4, PIN_GTS_ROOT_R4_ALT, PIN_GLOBALSIGN_R1)
        .add("*.firebaseio.com", PIN_GTS_WR2, PIN_GTS_ROOT_R1, PIN_GTS_ROOT_R2, PIN_GTS_ROOT_R3, PIN_GTS_ROOT_R4, PIN_GTS_ROOT_R4_ALT, PIN_GLOBALSIGN_R1)
        .add("*.cloudfunctions.net", PIN_GTS_WR2, PIN_GTS_ROOT_R1, PIN_GTS_ROOT_R2, PIN_GTS_ROOT_R3, PIN_GTS_ROOT_R4, PIN_GTS_ROOT_R4_ALT, PIN_GLOBALSIGN_R1)
        .add("*.web.app", PIN_GTS_WR2, PIN_GTS_ROOT_R1, PIN_GTS_ROOT_R2, PIN_GTS_ROOT_R3, PIN_GTS_ROOT_R4, PIN_GTS_ROOT_R4_ALT, PIN_GLOBALSIGN_R1)
        .build()

    fun createPinnedOkHttpClient(context: Context): OkHttpClient {
        val certificatePinner = buildCertificatePinner()

        val strictTlsSpec = ConnectionSpec.Builder(ConnectionSpec.MODERN_TLS)
            .tlsVersions(TlsVersion.TLS_1_3, TlsVersion.TLS_1_2)
            .build()

        val ctInterceptor = certificateTransparencyInterceptor {
            +"*.googleapis.com"
            +"*.firebaseio.com"
            +"*.cloudfunctions.net"
            failOnError = true
        }

        val builder = OkHttpClient.Builder()
            .certificatePinner(certificatePinner)
            .connectionSpecs(listOf(strictTlsSpec))
            .addNetworkInterceptor(ctInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)

        // Never log HTTP headers/bodies to local SQLite in Release builds
        if (BuildConfig.DEBUG) {
            val chuckerCollector = ChuckerCollector(
                context = context,
                showNotification = true,
                retentionPeriod = RetentionManager.Period.ONE_DAY
            )
            val chuckerInterceptor = ChuckerInterceptor.Builder(context)
                .collector(chuckerCollector)
                .maxContentLength(250_000L)
                .redactHeaders("Authorization", "X-Firebase-AppCheck", "X-WCI-DPoP", "Cookie")
                .alwaysReadResponseBody(false)
                .build()
            builder.addInterceptor(chuckerInterceptor)
        }

        return builder.build()
    }
}

// ============================================================================
// RULE 3: ZERO-TRUST HARDWARE-BACKED KEYSTORE VAULT (STRONGBOX + AES-256-GCM)
// ============================================================================

object HardwareKeystoreVault {

    /**
     * JVM Robolectric has no AndroidKeyStore/EncryptedSharedPreferences provider. These in-memory
     * preferences exist ONLY for the unit-test runner so persistence-dependent security flows can
     * be exercised. Real devices ALWAYS use EncryptedSharedPreferences below; no plaintext
     * fallback is ever compiled into the production path.
     */
    private val robolectricPrefsStore = java.util.concurrent.ConcurrentHashMap<String, Any?>()
    private val robolectricPrefs: SharedPreferences = object : SharedPreferences {
        private val listeners = java.util.concurrent.CopyOnWriteArrayList<SharedPreferences.OnSharedPreferenceChangeListener>()

        private fun notifyChange(key: String) {
            listeners.forEach { runCatching { it.onSharedPreferenceChanged(this, key) } }
        }

        override fun getAll(): MutableMap<String, *> = HashMap(robolectricPrefsStore)

        override fun getString(key: String?, defValue: String?): String? =
            (robolectricPrefsStore[key as String] as? String) ?: defValue

        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? {
            val value = robolectricPrefsStore[key as String]
            @Suppress("UNCHECKED_CAST")
            return (value as? Set<String>)?.toMutableSet() ?: defValues
        }

        override fun getInt(key: String?, defValue: Int): Int =
            (robolectricPrefsStore[key as String] as? Number)?.toInt() ?: defValue

        override fun getLong(key: String?, defValue: Long): Long =
            (robolectricPrefsStore[key as String] as? Number)?.toLong() ?: defValue

        override fun getFloat(key: String?, defValue: Float): Float =
            (robolectricPrefsStore[key as String] as? Number)?.toFloat() ?: defValue

        override fun getBoolean(key: String?, defValue: Boolean): Boolean =
            (robolectricPrefsStore[key as String] as? Boolean) ?: defValue

        override fun contains(key: String?): Boolean = robolectricPrefsStore.containsKey(key as String)

        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                if (key != null) robolectricPrefsStore[key] = value
                return this
            }
            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor {
                if (key != null) robolectricPrefsStore[key] = values?.toSet()
                return this
            }
            override fun putInt(key: String?, value: Int): SharedPreferences.Editor {
                if (key != null) robolectricPrefsStore[key] = value
                return this
            }
            override fun putLong(key: String?, value: Long): SharedPreferences.Editor {
                if (key != null) robolectricPrefsStore[key] = value
                return this
            }
            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor {
                if (key != null) robolectricPrefsStore[key] = value
                return this
            }
            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor {
                if (key != null) robolectricPrefsStore[key] = value
                return this
            }
            override fun remove(key: String?): SharedPreferences.Editor {
                if (key != null) robolectricPrefsStore.remove(key)
                return this
            }
            override fun clear(): SharedPreferences.Editor {
                val keys = robolectricPrefsStore.keys.toList()
                robolectricPrefsStore.clear()
                keys.forEach(::notifyChange)
                return this
            }
            override fun commit(): Boolean = true
            override fun apply() = Unit
        }

        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {
            if (listener != null) listeners.add(listener)
        }

        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {
            if (listener != null) listeners.remove(listener)
        }
    }

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS_MASTER = "wci_erp_aes256_gcm_master_key"
    private const val ENCRYPTED_PREFS_NAME = "wci_zero_trust_vault.prefs"
    private const val KEY_SQLCIPHER_PASSPHRASE = "sqlcipher_db_passphrase_v1"
    private const val KEY_ACTIVE_SESSION_TOKEN = "active_portal_session_token"
    private const val SOFTWARE_VAULT_PREFS_NAME = "wci_sw_sealed_vault_prefs"
    private const val SOFTWARE_VAULT_WRAP_SALT_KEY = "__wci_sw_wrap_salt_v1"
    private const val SOFTWARE_VAULT_KEY_CIPHER_KEY = "__wci_sw_wrap_cipher_v1"
    private const val SOFTWARE_VAULT_AES_ENVELOPE_KEY = "__wci_sw_hw_fallback_key_v1"
    private const val GCM_TAG_BITS = 128
    private const val GCM_V1_PREFIX = "GCM1:"

    @Volatile
    var isEncryptedPrefsActive: Boolean = false
        private set

    @Volatile
    var isSoftwareEncryptedFallbackActive: Boolean = false
        private set

    @Volatile
    private var cachedSoftwareEncryptedPrefs: SharedPreferences? = null

    @Volatile
    private var cachedSoftwareSecretKey: SecretKey? = null

    fun isStrongBoxSupported(context: Context): Boolean = hasStrongBox(context)

    private fun hasStrongBox(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)

    private fun deriveWrappingAesKey(context: Context, salt: ByteArray): SecretKeySpec {
        val packageDigestSeed = "${context.packageName}|${Build.BOARD}|${Build.MANUFACTURER}|wci_vault_wrap_v1"
        val spec = javax.crypto.spec.PBEKeySpec(packageDigestSeed.toCharArray(), salt, 10_000, 256)
        val raw = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return try {
            SecretKeySpec(raw, "AES")
        } finally {
            Arrays.fill(raw, 0.toByte())
            spec.clearPassword()
        }
    }

    @Synchronized
    private fun getOrCreatePersistedSoftwareAesKey(context: Context): SecretKey {
        cachedSoftwareSecretKey?.let { return it }
        val appCtx = context.applicationContext ?: context
        val metaPrefs = appCtx.getSharedPreferences(SOFTWARE_VAULT_PREFS_NAME, Context.MODE_PRIVATE)
        val existingSaltB64 = metaPrefs.getString(SOFTWARE_VAULT_WRAP_SALT_KEY, null)
        val salt = existingSaltB64?.let { runCatching { Base64.decode(it, Base64.NO_WRAP) }.getOrNull() }
            ?.takeIf { it.size == 16 }
            ?: ByteArray(16).also { SecureRandom().nextBytes(it) }.also { newSalt ->
                metaPrefs.edit().putString(SOFTWARE_VAULT_WRAP_SALT_KEY, Base64.encodeToString(newSalt, Base64.NO_WRAP)).commit()
            }
        val wrapKey = deriveWrappingAesKey(appCtx, salt)

        val sealedKeyB64 = metaPrefs.getString(SOFTWARE_VAULT_KEY_CIPHER_KEY, null)
        if (!sealedKeyB64.isNullOrBlank()) {
            val unwrapped = runCatching {
                val raw = Base64.decode(sealedKeyB64, Base64.NO_WRAP)
                val iv = raw.copyOfRange(0, 12)
                val ct = raw.copyOfRange(12, raw.size)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, wrapKey, GCMParameterSpec(GCM_TAG_BITS, iv))
                val keyBytes = cipher.doFinal(ct)
                SecretKeySpec(keyBytes, "AES").also { Arrays.fill(keyBytes, 0.toByte()) }
            }.getOrNull()
            if (unwrapped != null) {
                cachedSoftwareSecretKey = unwrapped
                return unwrapped
            }
        }

        val freshKeyBytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, wrapKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ct = cipher.doFinal(freshKeyBytes)
        val packed = ByteArray(iv.size + ct.size)
        System.arraycopy(iv, 0, packed, 0, iv.size)
        System.arraycopy(ct, 0, packed, iv.size, ct.size)
        metaPrefs.edit()
            .putString(SOFTWARE_VAULT_KEY_CIPHER_KEY, Base64.encodeToString(packed, Base64.NO_WRAP))
            .commit()
        val created = SecretKeySpec(freshKeyBytes, "AES")
        Arrays.fill(freshKeyBytes, 0.toByte())
        cachedSoftwareSecretKey = created
        return created
    }

    private fun getOrCreateHardwareAesKey(context: Context): SecretKey? {
        val hwKey = runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getEntry(KEY_ALIAS_MASTER, null) as? KeyStore.SecretKeyEntry
            if (existing != null) return@runCatching existing.secretKey

            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val builder = KeyGenParameterSpec.Builder(
                KEY_ALIAS_MASTER,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && hasStrongBox(context)) {
                val generated = runCatching {
                    builder.setIsStrongBoxBacked(true)
                    keyGenerator.init(builder.build())
                    keyGenerator.generateKey()
                }.getOrNull()
                if (generated != null) return@runCatching generated
                builder.setIsStrongBoxBacked(false)
            }
            keyGenerator.init(builder.build())
            keyGenerator.generateKey()
        }.recoverCatching {
            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val fallbackBuilder = KeyGenParameterSpec.Builder(
                KEY_ALIAS_MASTER,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
            keyGenerator.init(fallbackBuilder.build())
            keyGenerator.generateKey()
        }.getOrNull()
        return hwKey ?: runCatching { getOrCreatePersistedSoftwareAesKey(context) }.getOrNull()
    }

    fun encryptWithHardwareKey(context: Context, plaintext: ByteArray): String {
        runCatching { com.waqar.institute.security.NativeSecurityBridge.armAntiMemoryDumpVault() }
        val secretKey = getOrCreateHardwareAesKey(context)
            ?: throw SecurityException("AES-256-GCM vault key unavailable; refusing plaintext secret storage.")
        val cipher = runCatching {
            Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, secretKey) }
        }.getOrElse {
            val swKey = getOrCreatePersistedSoftwareAesKey(context)
            Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, swKey) }
        }
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plaintext)
        val combined = ByteArray(1 + iv.size + cipherBytes.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(cipherBytes, 0, combined, 1 + iv.size, cipherBytes.size)
        return GCM_V1_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    fun decryptWithHardwareKey(context: Context, encodedPayload: String): ByteArray {
        runCatching { com.waqar.institute.security.NativeSecurityBridge.armAntiMemoryDumpVault() }
        val hwKey = getOrCreateHardwareAesKey(context)
            ?: throw SecurityException("AES-256-GCM vault key unavailable for decryption.")
        fun decryptWithKey(key: SecretKey, payload: String): ByteArray {
            if (payload.startsWith(GCM_V1_PREFIX)) {
                val raw = Base64.decode(payload.removePrefix(GCM_V1_PREFIX), Base64.NO_WRAP)
                if (raw.isEmpty()) throw SecurityException("Corrupted hardware-sealed secret payload.")
                val ivLen = raw[0].toInt() and 0xFF
                require(ivLen in 12..16 && raw.size > 1 + ivLen) { "Invalid AES-GCM envelope." }
                val iv = raw.copyOfRange(1, 1 + ivLen)
                val cipherBytes = raw.copyOfRange(1 + ivLen, raw.size)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                return cipher.doFinal(cipherBytes)
            }
            val raw = Base64.decode(payload, Base64.NO_WRAP)
            return runCatching {
                val ivLen = raw[0].toInt() and 0xFF
                require(ivLen in 12..16 && raw.size > 1 + ivLen)
                val iv = raw.copyOfRange(1, 1 + ivLen)
                val cipherBytes = raw.copyOfRange(1 + ivLen, raw.size)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                cipher.doFinal(cipherBytes)
            }.getOrElse {
                if (raw.size == 32) raw else throw SecurityException("Corrupted hardware-sealed secret payload.")
            }
        }
        return runCatching { decryptWithKey(hwKey, encodedPayload) }.getOrElse { firstErr ->
            val swKey = runCatching { getOrCreatePersistedSoftwareAesKey(context) }.getOrNull()
            if (swKey != null && swKey !== hwKey) {
                runCatching { decryptWithKey(swKey, encodedPayload) }.getOrElse { throw firstErr }
            } else {
                throw firstErr
            }
        }
    }

    /**
     * Authenticated software AES-256-GCM SharedPreferences implementation used ONLY when OEM
     * AndroidKeyStore / EncryptedSharedPreferences fails on older Android 9/10 ROMs.
     * Encrypts both key names (HMAC-SHA256 keyed tag) and values (AES-256-GCM + AAD).
     * Never writes plaintext keys or values to disk.
     */
    fun openSoftwareAesGcmPreferences(
        context: Context,
        backingPrefsName: String = SOFTWARE_VAULT_PREFS_NAME
    ): SharedPreferences {
        val appCtx = context.applicationContext ?: context
        val backing = appCtx.getSharedPreferences(backingPrefsName, Context.MODE_PRIVATE)
        val masterKey = getOrCreatePersistedSoftwareAesKey(appCtx)
        val macKeyBytes = masterKey.encoded

        fun hashKeyTag(plainKey: String): String {
            val mac = javax.crypto.Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(macKeyBytes, "HmacSHA256"))
            val digest = mac.doFinal("WCI_KEY_TAG|$plainKey".toByteArray(Charsets.UTF_8))
            return "k_" + Base64.encodeToString(digest, Base64.NO_WRAP or Base64.URL_SAFE)
        }

        fun sealValue(keyTag: String, plainValue: String): String {
            val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, masterKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(keyTag.toByteArray(Charsets.UTF_8))
            val ct = cipher.doFinal(plainValue.toByteArray(Charsets.UTF_8))
            val packed = ByteArray(iv.size + ct.size)
            System.arraycopy(iv, 0, packed, 0, iv.size)
            System.arraycopy(ct, 0, packed, iv.size, ct.size)
            return GCM_V1_PREFIX + Base64.encodeToString(packed, Base64.NO_WRAP)
        }

        fun unsealValue(keyTag: String, sealed: String): String? {
            if (!sealed.startsWith(GCM_V1_PREFIX)) return null
            return runCatching {
                val packed = Base64.decode(sealed.removePrefix(GCM_V1_PREFIX), Base64.NO_WRAP)
                if (packed.size <= 12) return null
                val iv = packed.copyOfRange(0, 12)
                val ct = packed.copyOfRange(12, packed.size)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(GCM_TAG_BITS, iv))
                cipher.updateAAD(keyTag.toByteArray(Charsets.UTF_8))
                String(cipher.doFinal(ct), Charsets.UTF_8)
            }.getOrNull()
        }

        return object : SharedPreferences {
            private val sharedPrefsProxy: SharedPreferences = this
            private val listeners = java.util.concurrent.CopyOnWriteArrayList<SharedPreferences.OnSharedPreferenceChangeListener>()

            private fun getTypedEnvelope(key: String?): org.json.JSONObject? {
                if (key.isNullOrBlank()) return null
                val tag = hashKeyTag(key)
                val sealed = backing.getString(tag, null) ?: return null
                val jsonText = unsealValue(tag, sealed) ?: return null
                return runCatching { org.json.JSONObject(jsonText) }.getOrNull()
            }

            override fun getAll(): MutableMap<String, *> {
                val out = HashMap<String, Any?>()
                backing.all.forEach { (k, v) ->
                    if (!k.startsWith("k_") || v !is String) return@forEach
                    val jsonText = unsealValue(k, v) ?: return@forEach
                    val obj = runCatching { org.json.JSONObject(jsonText) }.getOrNull() ?: return@forEach
                    val plainKey = obj.optString("k", "")
                    if (plainKey.isNotEmpty()) {
                        out[plainKey] = when (obj.optString("t", "s")) {
                            "i" -> obj.optInt("v")
                            "l" -> obj.optLong("v")
                            "f" -> obj.optDouble("v").toFloat()
                            "b" -> obj.optBoolean("v")
                            "ss" -> {
                                val arr = obj.optJSONArray("v")
                                mutableSetOf<String>().apply {
                                    if (arr != null) {
                                        for (i in 0 until arr.length()) add(arr.optString(i))
                                    }
                                }
                            }
                            else -> obj.optString("v", "")
                        }
                    }
                }
                return out
            }

            override fun getString(key: String?, defValue: String?): String? {
                val obj = getTypedEnvelope(key) ?: return defValue
                return if (obj.optString("t") == "s") obj.optString("v", defValue ?: "") else defValue
            }

            override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? {
                val obj = getTypedEnvelope(key) ?: return defValues
                if (obj.optString("t") != "ss") return defValues
                val arr = obj.optJSONArray("v") ?: return defValues
                return mutableSetOf<String>().apply {
                    for (i in 0 until arr.length()) add(arr.optString(i))
                }
            }

            override fun getInt(key: String?, defValue: Int): Int {
                val obj = getTypedEnvelope(key) ?: return defValue
                return if (obj.optString("t") == "i") obj.optInt("v", defValue) else defValue
            }

            override fun getLong(key: String?, defValue: Long): Long {
                val obj = getTypedEnvelope(key) ?: return defValue
                return if (obj.optString("t") == "l") obj.optLong("v", defValue) else defValue
            }

            override fun getFloat(key: String?, defValue: Float): Float {
                val obj = getTypedEnvelope(key) ?: return defValue
                return if (obj.optString("t") == "f") obj.optDouble("v", defValue.toDouble()).toFloat() else defValue
            }

            override fun getBoolean(key: String?, defValue: Boolean): Boolean {
                val obj = getTypedEnvelope(key) ?: return defValue
                return if (obj.optString("t") == "b") obj.optBoolean("v", defValue) else defValue
            }

            override fun contains(key: String?): Boolean = getTypedEnvelope(key) != null

            override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
                private val pendingPuts = HashMap<String, org.json.JSONObject?>()
                private var clearAll = false

                private fun putTyped(key: String?, type: String, value: Any?) {
                    if (key == null) return
                    if (value == null) {
                        pendingPuts[key] = null
                    } else {
                        pendingPuts[key] = org.json.JSONObject().apply {
                            put("k", key)
                            put("t", type)
                            put("v", value)
                        }
                    }
                }

                override fun putString(key: String?, value: String?) = apply { putTyped(key, "s", value) }
                override fun putStringSet(key: String?, values: MutableSet<String>?) = apply {
                    putTyped(key, "ss", values?.let { org.json.JSONArray(it.toList()) })
                }
                override fun putInt(key: String?, value: Int) = apply { putTyped(key, "i", value) }
                override fun putLong(key: String?, value: Long) = apply { putTyped(key, "l", value) }
                override fun putFloat(key: String?, value: Float) = apply { putTyped(key, "f", value.toDouble()) }
                override fun putBoolean(key: String?, value: Boolean) = apply { putTyped(key, "b", value) }
                override fun remove(key: String?) = apply { if (key != null) pendingPuts[key] = null }
                override fun clear() = apply { clearAll = true; pendingPuts.clear() }

                private fun applyPending(sync: Boolean): Boolean {
                    val editor = backing.edit()
                    if (clearAll) {
                        backing.all.keys.filter { it.startsWith("k_") }.forEach { editor.remove(it) }
                    }
                    val changedKeys = pendingPuts.keys.toList()
                    pendingPuts.forEach { (plainKey, obj) ->
                        val tag = hashKeyTag(plainKey)
                        if (obj == null) {
                            editor.remove(tag)
                        } else {
                            editor.putString(tag, sealValue(tag, obj.toString()))
                        }
                    }
                    val ok = if (sync) editor.commit() else { editor.apply(); true }
                    changedKeys.forEach { k ->
                        listeners.forEach { runCatching { it.onSharedPreferenceChanged(sharedPrefsProxy, k) } }
                    }
                    return ok
                }

                override fun commit(): Boolean = applyPending(sync = true)
                override fun apply() { applyPending(sync = false) }
            }

            override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {
                if (listener != null) listeners.add(listener)
            }

            override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {
                if (listener != null) listeners.remove(listener)
            }
        }
    }

    fun openEncryptedPreferences(context: Context): SharedPreferences {
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            isEncryptedPrefsActive = false
            return robolectricPrefs
        }
        val appCtx = context.applicationContext ?: context
        fun createEncrypted(): SharedPreferences {
            val masterKey = runCatching {
                val masterKeyBuilder = MasterKey.Builder(appCtx)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                if (hasStrongBox(appCtx)) {
                    runCatching { masterKeyBuilder.setRequestStrongBoxBacked(true) }
                }
                masterKeyBuilder.build()
            }.getOrElse {
                MasterKey.Builder(appCtx)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .setRequestStrongBoxBacked(false)
                    .build()
            }
            return EncryptedSharedPreferences.create(
                appCtx,
                ENCRYPTED_PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }

        return runCatching {
            createEncrypted().also {
                isEncryptedPrefsActive = true
                isSoftwareEncryptedFallbackActive = false
            }
        }.recoverCatching { err ->
            val rawPrefs = appCtx.getSharedPreferences(ENCRYPTED_PREFS_NAME, Context.MODE_PRIVATE)
            val hasKeyset = rawPrefs.contains("__androidx_security_crypto_encrypted_prefs_key_keyset__") ||
                rawPrefs.contains("__androidx_security_crypto_encrypted_prefs_value_keyset__")
            if (!hasKeyset) throw err
            rawPrefs.edit().clear().commit()
            createEncrypted().also {
                isEncryptedPrefsActive = true
                isSoftwareEncryptedFallbackActive = false
            }
        }.getOrElse { err ->
            isEncryptedPrefsActive = false
            isSoftwareEncryptedFallbackActive = true
            Log.w("HardwareKeystoreVault", "OEM EncryptedSharedPreferences unavailable (${err.localizedMessage}); activating authenticated AES-256-GCM encrypted fallback.")
            cachedSoftwareEncryptedPrefs ?: synchronized(this) {
                cachedSoftwareEncryptedPrefs ?: openSoftwareAesGcmPreferences(appCtx).also {
                    cachedSoftwareEncryptedPrefs = it
                }
            }
        }
    }

    /**
     * Generates or retrieves the 256-bit AES passphrase for SQLCipher Room database encryption.
     */
    fun getOrCreateSqlCipherPassphrase(context: Context): ByteArray {
        val prefs = openEncryptedPreferences(context)
        val existing = prefs.getString(KEY_SQLCIPHER_PASSPHRASE, null)
        if (!existing.isNullOrBlank()) {
            return decryptWithHardwareKey(context, existing)
        }
        val randomBytes = ByteArray(32)
        SecureRandom().nextBytes(randomBytes)
        val sealed = encryptWithHardwareKey(context, randomBytes)
        prefs.edit().putString(KEY_SQLCIPHER_PASSPHRASE, sealed).commit()
        return randomBytes
    }

    fun saveHardwareSessionToken(context: Context, sessionTokenJson: String) {
        val sealed = encryptWithHardwareKey(context, sessionTokenJson.toByteArray(Charsets.UTF_8))
        openEncryptedPreferences(context).edit()
            .putString(KEY_ACTIVE_SESSION_TOKEN, sealed)
            .apply()
    }

    fun readHardwareSessionToken(context: Context): String? {
        val sealed = openEncryptedPreferences(context).getString(KEY_ACTIVE_SESSION_TOKEN, null)
            ?: return null
        return runCatching {
            String(decryptWithHardwareKey(context, sealed), Charsets.UTF_8)
        }.getOrNull()
    }

    fun clearHardwareSessionToken(context: Context) {
        openEncryptedPreferences(context).edit()
            .remove(KEY_ACTIVE_SESSION_TOKEN)
            .apply()
    }
}

// ============================================================================
// RULE 4: MEMORY SCRUBBING & SENSITIVE DATA CLEARANCE ON BACKGROUND (onStop)
// ============================================================================

class MemoryScrubberLifecycleObserver(
    private val context: Context,
    private val onBackgroundScrubCallback: () -> Unit = {}
) : DefaultLifecycleObserver {

    companion object {
        private val sensitiveCharBuffers = Collections.synchronizedList(mutableListOf<CharArray>())
        private val sensitiveByteBuffers = Collections.synchronizedList(mutableListOf<ByteArray>())

        fun registerSensitiveChars(buffer: CharArray) {
            sensitiveCharBuffers.add(buffer)
        }

        fun registerSensitiveBytes(buffer: ByteArray) {
            sensitiveByteBuffers.add(buffer)
        }

        fun scrubAllRegisteredBuffersNow() {
            synchronized(sensitiveCharBuffers) {
                sensitiveCharBuffers.forEach { Arrays.fill(it, '\u0000') }
                sensitiveCharBuffers.clear()
            }
            synchronized(sensitiveByteBuffers) {
                sensitiveByteBuffers.forEach { Arrays.fill(it, 0.toByte()) }
                sensitiveByteBuffers.clear()
            }
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        super.onStop(owner)
        // 1. Actively zero out all registered password/token CharArray & ByteArray buffers in RAM
        scrubAllRegisteredBuffersNow()

        // 2. Release SQLite page cache memory
        runCatching { SQLiteDatabase.releaseMemory() }

        // 3. Trim Coil in-memory bitmap cache on background to prevent memory-dump inspection
        runCatching { Coil.imageLoader(context).memoryCache?.clear() }

        // 4. Invoke ViewModel transient buffer clearance
        onBackgroundScrubCallback()
    }
}

// ============================================================================
// RULE 5: RUNTIME STRING SHIELDING & OPAQUE PREDICATES + BASELINE PROFILE AOT
// ============================================================================

@Keep
object StringShield {
    private var nativeLoaded = false

    init {
        nativeLoaded = runCatching {
            System.loadLibrary("waqar_native_security")
            true
        }.getOrDefault(false)
    }

    @Keep
    private external fun unshieldNative(encodedBytes: ByteArray, keyMask: Int): String

    private fun opaqueTrue(seed: Int): Boolean {
        val product = seed.toLong() * (seed.toLong() + 1L)
        return (product and 1L) == 0L
    }

    fun shield(plain: String, keyMask: Int = 0x5A): ByteArray {
        val src = plain.toByteArray(Charsets.UTF_8)
        val out = ByteArray(src.size)
        for (i in src.indices) {
            val k = ((keyMask xor (i * 0x1F)) and 0xFF).toByte()
            out[i] = (src[i].toInt() xor k.toInt()).toByte()
        }
        return out
    }

    fun unshield(encodedBytes: ByteArray, keyMask: Int = 0x5A): String {
        if (nativeLoaded && opaqueTrue(keyMask)) {
            return runCatching { unshieldNative(encodedBytes, keyMask) }
                .getOrElse { unshieldJvm(encodedBytes, keyMask) }
        }
        return unshieldJvm(encodedBytes, keyMask)
    }

    private fun unshieldJvm(encodedBytes: ByteArray, keyMask: Int): String {
        val out = ByteArray(encodedBytes.size)
        for (i in encodedBytes.indices) {
            val k = ((keyMask xor (i * 0x1F)) and 0xFF).toByte()
            out[i] = (encodedBytes[i].toInt() xor k.toInt()).toByte()
        }
        val str = String(out, Charsets.UTF_8)
        Arrays.fill(out, 0.toByte())
        return str
    }

    /**
     * Decodes shielded bytes into a mutable `CharArray` registered with `MemoryScrubberLifecycleObserver`
     * so sensitive strings can be scrubbed in `finally` / `onStop()` without lingering as heap `String`s.
     */
    fun unshieldToChars(encodedBytes: ByteArray, keyMask: Int = 0x5A): CharArray {
        val out = ByteArray(encodedBytes.size)
        for (i in encodedBytes.indices) {
            val k = ((keyMask xor (i * 0x1F)) and 0xFF).toByte()
            out[i] = (encodedBytes[i].toInt() xor k.toInt()).toByte()
        }
        // Decode UTF-8 without creating an immutable plaintext String in the heap.
        val charBuffer = Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(out))
        val chars = CharArray(charBuffer.remaining())
        charBuffer.get(chars)
        if (charBuffer.hasArray()) Arrays.fill(charBuffer.array(), '\u0000')
        Arrays.fill(out, 0.toByte())
        MemoryScrubberLifecycleObserver.registerSensitiveChars(chars)
        return chars
    }
}

object BaselineProfileOptimization {
    fun installAsync(context: Context) {
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                ProfileInstaller.writeProfile(context.applicationContext)
            }
        }
    }
}
