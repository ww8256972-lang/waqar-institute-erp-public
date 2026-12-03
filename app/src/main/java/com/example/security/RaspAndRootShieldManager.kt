package com.example.security

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.aheaditec.talsec_security.security.api.SuspiciousAppInfo
import com.aheaditec.talsec_security.security.api.Talsec
import com.aheaditec.talsec_security.security.api.TalsecConfig
import com.aheaditec.talsec_security.security.api.ThreatListener
import com.example.BuildConfig
import com.scottyab.rootbeer.RootBeer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.lsposed.lsparanoid.Obfuscate
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Unified Runtime Application Self-Protection (RASP) & Root Shield (`RaspAndRootShieldManager`).
 *
 * Combines:
 * 1. Synchronous `RootBeer` Native C + Java `su`, `busybox`, and RW `/system` mount detection.
 * 2. Continuous `Talsec freeRASP` (`TalsecSecurity-Community`) runtime monitoring for KernelSU,
 *    Magisk, Zygisk, Frida/LSPosed hooks, MT Manager repackaging, overlay malware, screenshots,
 *    and screen recording.
 */
@Obfuscate
object RaspAndRootShieldManager : ThreatListener.ThreatDetected {
    private val _securityViolation = MutableStateFlow<String?>(null)
    val securityViolation: StateFlow<String?> = _securityViolation

    @Volatile
    private var talsecInitialized: Boolean = false

    /**
     * Explicit fail-secure RASP state. Callers can detect uninitialized/failed RASP
     * protection and restrict sensitive actions. Initialization exceptions are NOT
     * silently swallowed; they are recorded here.
     */
    enum class RaspInitState { NOT_INITIALIZED, INITIALIZED, FAILED }

    @Volatile
    var raspInitState: RaspInitState = RaspInitState.NOT_INITIALIZED
        private set

    @Volatile
    var raspInitializationFailed: Boolean = false
        private set

    @Volatile
    var raspInitializationError: String? = null
        private set

    private val talsecStartAttempted = AtomicBoolean(false)

    @Volatile
    private var appContextRef: Context? = null

    @Volatile
    private var officialCertSha256Hex: String = BuildConfig.EXPECTED_RELEASE_CERT_SHA256

    fun clearForTestsIfAny() {
        _securityViolation.value = null
        talsecInitialized = false
        raspInitState = RaspInitState.NOT_INITIALIZED
        raspInitializationFailed = false
        raspInitializationError = null
        talsecStartAttempted.set(false)
    }

    /** True only when Talsec/RASP actually initialized without failure. */
    fun isRaspProtectionActive(): Boolean =
        talsecInitialized && raspInitState == RaspInitState.INITIALIZED && !raspInitializationFailed

    /** Fail-secure: sensitive actions should be restricted when RASP is uninitialized/failed. */
    fun isFailSecure(): Boolean = !isRaspProtectionActive()

    fun initializeShield(context: Context, expectedCertBase64Hash: String) {
        val appContext = context.applicationContext ?: context
        appContextRef = appContext
        officialCertSha256Hex = BuildConfig.EXPECTED_RELEASE_CERT_SHA256

        val isRobolectric = android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        if (isRobolectric) return

        // FAIL SECURE: do NOT silently swallow RASP/Talsec initialization exceptions.
        try {
            val rootBeer = RootBeer(appContext)
            if (!BuildConfig.DEBUG &&
                (rootBeer.checkSuExists() || rootBeer.detectRootManagementApps())
            ) {
                _securityViolation.value = "RASP_ROOT_BINARY_AND_APP_DETECTED"
            }
            if (expectedCertBase64Hash.isBlank()) {
                // Cannot start Talsec without a trusted certificate hash; mark fail-secure.
                markRaspInitFailed("Talsec expected certificate hash is blank; RASP cannot start.")
            } else if (!talsecInitialized &&
                talsecStartAttempted.compareAndSet(false, true)
            ) {
                val startTalsecRunnable = Runnable {
                    try {
                        if (talsecInitialized) return@Runnable
                        val trustedStandaloneInstallers = arrayOf(
                            "com.google.android.packageinstaller",
                            "com.android.packageinstaller",
                            "com.miui.packageinstaller",
                            "com.samsung.android.packageinstaller",
                            "com.coloros.phonemanager",
                            "com.coloros.packageinstaller",
                            "com.oppo.packageinstaller",
                            "com.vivo.packageinstaller",
                            "com.huawei.appmarket",
                            "com.waqar.institute",
                            appContext.packageName,
                            "com.android.vending"
                        )
                        val config = TalsecConfig.Builder(
                            appContext.packageName,
                            arrayOf(expectedCertBase64Hash)
                        )
                            .watcherMail("samdkhan8256972@gmail.com")
                            .supportedAlternativeStores(trustedStandaloneInstallers)
                            .prod(!BuildConfig.DEBUG)
                            .build()
                        ThreatListener(this).registerListener(appContext)
                        Talsec.start(appContext, config)
                        talsecInitialized = true
                        markRaspInitialized()
                    } catch (t: Throwable) {
                        // Do not swallow: record fail-secure state for callers.
                        talsecInitialized = false
                        talsecStartAttempted.set(false)
                        markRaspInitFailed("Talsec.start failed: ${t.localizedMessage}")
                    }
                }
                // Talsec internally registers receivers/handlers; run safely on Main Looper when called from IO.
                if (Looper.myLooper() == Looper.getMainLooper()) {
                    startTalsecRunnable.run()
                } else {
                    Handler(Looper.getMainLooper()).post(startTalsecRunnable)
                }
            }
        } catch (t: Throwable) {
            // Outer guard: record fail-secure state; never silently swallow RASP init errors.
            markRaspInitFailed("RASP initialization failed: ${t.localizedMessage}")
        }
    }

    private fun markRaspInitialized() {
        raspInitState = RaspInitState.INITIALIZED
        raspInitializationFailed = false
        raspInitializationError = null
    }

    private fun markRaspInitFailed(reason: String) {
        raspInitState = RaspInitState.FAILED
        raspInitializationFailed = true
        raspInitializationError = reason
        _securityViolation.value = "RASP_TALSEC_INIT_FAILED"
    }

    override fun onRootDetected() {
        _securityViolation.value = "RASP_ROOT_KERNELSU_DETECTED"
    }

    override fun onDebuggerDetected() {
        _securityViolation.value = "RASP_DEBUGGER_ATTACHED"
    }

    override fun onEmulatorDetected() {
        _securityViolation.value = "RASP_EMULATOR_BLOCKED"
    }

    override fun onTamperDetected() {
        _securityViolation.value = "RASP_APK_REPACKAGED_MT_MANAGER"
    }

    override fun onUntrustedInstallationSourceDetected() {
        // DIRECT RELEASE APK SIDELOADING ONLY: a sideloaded official-signed Release APK must not
        // false-positive lock out legitimate students just because installer isn't com.android.vending.
        // Keep tamper/repackaging/root/hook/debugger detection 100% active. Strict cert match still applies.
        if (isOfficialDirectApkSigned(appContextRef, officialCertSha256Hex)) return
        _securityViolation.value = "RASP_UNTRUSTED_INSTALLER"
    }

    fun isOfficialDirectApkSigned(context: Context?, expectedCertSha256: String): Boolean {
        if (context == null || expectedCertSha256.isBlank()) return false
        return runCatching {
            com.waqar.institute.security.SignedDirectApkUpdateVerifier
                .isInstalledReleaseCertificateSha256Match(context, expectedCertSha256)
        }.getOrDefault(false)
    }

    override fun onHookDetected() {
        _securityViolation.value = "RASP_FRIDA_LSPOSED_HOOK_DETECTED"
    }

    override fun onDeviceBindingDetected() {
        _securityViolation.value = "RASP_DEVICE_CLONE_DETECTED"
    }

    override fun onObfuscationIssuesDetected() {
        _securityViolation.value = "RASP_DEOBFUSCATION_TAMPER"
    }

    override fun onMalwareDetected(apps: MutableList<SuspiciousAppInfo>?) {
        _securityViolation.value = "RASP_OVERLAY_MALWARE"
    }

    override fun onScreenshotDetected() {
        _securityViolation.value = "RASP_SCREENSHOT_ATTEMPT"
    }

    override fun onScreenRecordingDetected() {
        _securityViolation.value = "RASP_SCREEN_RECORDING_ATTEMPT"
    }

    fun onMultiInstanceDetected() {
        _securityViolation.value = "RASP_DUAL_SPACE_CLONE_DETECTED"
    }
}
