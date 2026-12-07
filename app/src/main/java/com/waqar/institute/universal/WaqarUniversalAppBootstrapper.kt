package com.waqar.institute.universal

import android.app.Application
import android.content.Context
import android.util.Log
import com.example.data.firestore.InstituteRepository
import com.example.security.ensureFirebaseInitialized
import com.google.firebase.auth.FirebaseAuth
import com.institute.security.SecurityKit
import com.waqar.institute.utils.GlobalExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Universal OEM-Resilient Application Bootstrapper for Waqar Computer Institute ERP.
 *
 * Designed for 100,000+ student devices across Android 8–15 (Xiaomi, Realme, Vivo, Oppo, Samsung):
 * - Installs GlobalExceptionHandler before any Activity/Service starts.
 * - Ensures FirebaseApp initializes safely (even if default google-services XML was stripped).
 * - Pre-warms named Cloud Firestore instance asynchronously on Dispatchers.IO so Frame 0 renders
 *   immediately without black screen or ANR stalls.
 */
class WaqarUniversalAppBootstrapper : Application() {

    private val bootstrapScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun attachBaseContext(base: Context?) {
        super.attachBaseContext(base)
        base?.let { ctx ->
            runCatching { GlobalExceptionHandler.install() }
                .onFailure { err -> Log.w(TAG, "GlobalExceptionHandler install failed: ${err.localizedMessage}") }
            runCatching { ensureFirebaseInitialized(ctx) }
                .onFailure { err -> Log.w(TAG, "Firebase init failed: ${err.localizedMessage}") }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val appCtx = applicationContext ?: this
        runCatching { GlobalExceptionHandler.install() }
        runCatching { internal_compose_brahmastra.RoleCapabilityGate.bindContext(appCtx) }
        // Instant Application.onCreate(): defer WorkManager/PlayIntegrity/Keystore/Firestore/C++ warm-up
        // completely to background IO/Default so Frame 0 renders in <50ms without ANR or stalls.
        bootstrapScope.launch {
            runCatching { ensureFirebaseInitialized(appCtx) }
                .onFailure { err -> Log.w(TAG, "Background Firebase init failed: ${err.localizedMessage}") }
            runCatching {
                com.waqar.institute.security.PlayIntegrityEnforcer.configureCloudProjectNumber(790218222135L)
            }.onFailure { err -> Log.w(TAG, "Play Integrity config failed: ${err.localizedMessage}") }
            SecurityKit.identityProvider = {
                FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.await()?.token.orEmpty()
            }
            runCatching {
                com.waqar.institute.security.ZeroHangSecurityGovernor.initTier0CriticalSync(appCtx, null, "student", true)
            }.onFailure { err -> Log.w(TAG, "ZeroHang Tier-0 init failed: ${err.localizedMessage}") }
            runCatching { com.waqar.institute.security.SecurityMaintenanceWorker.schedulePeriodic(appCtx) }
                .onFailure { err -> Log.w(TAG, "Security maintenance scheduling failed: ${err.localizedMessage}") }
            runCatching {
                val firestore = InstituteRepository.getConfiguredFirestore(appCtx)
                com.waqar.institute.database.InstituteDatabaseModule.configureOptimizedFirestoreCache(firestore)
            }.onFailure { err ->
                Log.w(TAG, "Deferred Firestore warm-up notice: ${err.localizedMessage}")
            }
            runCatching {
                com.waqar.institute.security.NativeSecurityBridge.armAntiMemoryDumpVault()
            }.onFailure { err ->
                Log.w(TAG, "Anti-memory-dump shield notice: ${err.localizedMessage}")
            }
            runCatching {
                com.example.data.local.InstituteLocalDatabase.warmUpAsync(appCtx)
            }.onFailure { err -> Log.w(TAG, "Local database warm-up failed: ${err.localizedMessage}") }
            runCatching {
                com.waqar.institute.security.ZeroHangSecurityGovernor.armTier1BackgroundAsync(appCtx, bootstrapScope)
            }.onFailure { err -> Log.w(TAG, "ZeroHang Tier-1 arm failed: ${err.localizedMessage}") }
        }
    }

    private companion object {
        const val TAG = "WciBootstrapper"
    }
}
