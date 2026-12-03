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
            runCatching { ensureFirebaseInitialized(ctx) }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val appCtx = applicationContext ?: this
        runCatching { GlobalExceptionHandler.install() }
        // Instant Application.onCreate(): defer WorkManager/PlayIntegrity/Keystore/Firestore/C++ warm-up
        // completely to background IO so Frame 0 renders without ANR or 2s blue screen stalls.
        bootstrapScope.launch {
            runCatching { ensureFirebaseInitialized(appCtx) }
            runCatching {
                com.waqar.institute.security.PlayIntegrityEnforcer.configureCloudProjectNumber(790218222135L)
            }
            SecurityKit.identityProvider = {
                FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.await()?.token.orEmpty()
            }
            runCatching {
                com.waqar.institute.security.ZeroHangSecurityGovernor.initTier0CriticalSync(appCtx, null, "student", true)
            }
            runCatching { com.waqar.institute.security.SecurityMaintenanceWorker.schedulePeriodic(appCtx) }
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
            }
            runCatching {
                com.waqar.institute.security.ZeroHangSecurityGovernor.armTier1BackgroundAsync(appCtx, bootstrapScope)
            }
        }
    }

    private companion object {
        const val TAG = "WciBootstrapper"
    }
}
