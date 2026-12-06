package com.example.attendance

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.location.Location
import android.os.Build
import android.util.Base64
import android.view.WindowManager
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Anti-Proxy Geofenced Dynamic QR Attendance Engine (`AntiProxyAttendanceManager.kt`).
 *
 * Implements:
 * 1. Dynamic 15-Second Rolling QR Code Generator with HMAC-SHA256 cryptographic signature
 *    so any QR code older than the 15-second window is immediately rejected as expired.
 * 2. GPS Geofencing Location Validator (`FusedLocationProviderClient`) enforcing a 100-meter
 *    radius lock against Waqar Computer Institute's coordinates and blocking Fake GPS / Mock Location apps.
 * 3. Screenshot & Screen-Sharing Prevention (`WindowManager.LayoutParams.FLAG_SECURE`) on QR screens.
 */
data class RollingQrAttendanceToken(
    val batchId: String,
    val batchName: String,
    val timeWindowIndex: Long,
    val expiresInSeconds: Int,
    val nonceHex: String,
    val hmacSignature: String,
    val rawQrPayload: String,
    val qrBitmap: Bitmap?,
    val statusMessage: String? = null
)

sealed class GeofenceVerificationResult {
    data class VerifiedInsideCampus(
        val distanceMeters: Float,
        val latitude: Double,
        val longitude: Double
    ) : GeofenceVerificationResult()

    data class BlockedMockLocation(val message: String) : GeofenceVerificationResult()
    data class BlockedOutsideGeofence(
        val distanceMeters: Float,
        val allowedRadiusMeters: Float,
        val message: String
    ) : GeofenceVerificationResult()

    data class LocationUnavailable(val message: String) : GeofenceVerificationResult()
}

object AntiProxyAttendanceManager {
    private const val QR_WINDOW_MILLIS = 15_000L
    private const val QR_SIGNING_KEY_PREF = "server_attendance_qr_signing_key_v1"
    private const val REDEEMED_NONCE_PREFIX = "attendance_qr_redeemed|"
    private val replayLock = Any()
    const val DEFAULT_INSTITUTE_LAT = 26.538162
    const val DEFAULT_INSTITUTE_LNG = 80.484187
    const val DEFAULT_GEOFENCE_RADIUS_METERS = 50.0f

    /**
     * Stores a server-provisioned rolling QR signing secret in encrypted preferences.
     * The secret must be delivered over an authenticated server channel and never embedded in the APK.
     */
    fun configureServerProvisionedQrSigningKey(context: Context, key: ByteArray): Boolean {
        if (key.size < 32) return false
        val encoded = Base64.encodeToString(key, Base64.NO_WRAP)
        val prefs = com.example.security.HardwareKeystoreVault.openEncryptedPreferences(
            context.applicationContext ?: context
        )
        return prefs.edit().putString(QR_SIGNING_KEY_PREF, encoded).commit()
    }

    /**
     * Enables or disables `FLAG_SECURE` on the active Activity window to block screenshots,
     * WhatsApp forwarding, and screen recording while the dynamic QR code is visible.
     */
    fun setAttendanceScreenCaptureShield(activity: Activity?, enabled: Boolean) {
        val window = activity?.window ?: return
        if (enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    /**
     * Emits a fresh `RollingQrAttendanceToken` every second, rotating the cryptographic QR payload
     * every 15 seconds (`QR_WINDOW_MILLIS`).
     */
    fun observeRollingQrCode(
        context: Context,
        batchId: String,
        batchName: String,
        qrSizePx: Int = 360
    ): Flow<RollingQrAttendanceToken> = flow {
        var cachedWindow = -1L
        var cachedNonce = ""
        var cachedSig = ""
        var cachedPayload = ""
        var cachedBitmap: Bitmap? = null
        var cachedStatus: String? = null

        while (true) {
            val nowMs = System.currentTimeMillis()
            val windowIndex = nowMs / QR_WINDOW_MILLIS
            val elapsedInWindowSec = ((nowMs % QR_WINDOW_MILLIS) / 1000L).toInt()
            val remainingSec = (15 - elapsedInWindowSec).coerceIn(1, 15)

            if (windowIndex != cachedWindow) {
                cachedWindow = windowIndex
                cachedNonce = generateRandomNonceHex()
                val signing = runCatching {
                    computeHmacSha256(context, "$batchId|$windowIndex|$cachedNonce")
                }
                cachedSig = signing.getOrNull().orEmpty()
                cachedPayload = if (cachedSig.isNotBlank()) {
                    "WCI-QR|$batchId|$windowIndex|$cachedNonce|$cachedSig"
                } else ""
                cachedBitmap = cachedPayload.takeIf { it.isNotBlank() }?.let {
                    renderDeterministicQrBitmap(it, qrSizePx)
                }
                cachedStatus = signing.exceptionOrNull()?.let {
                    "Attendance QR unavailable: server signing key is not provisioned."
                }
            }

            emit(
                RollingQrAttendanceToken(
                    batchId = batchId,
                    batchName = batchName,
                    timeWindowIndex = windowIndex,
                    expiresInSeconds = remainingSec,
                    nonceHex = cachedNonce,
                    hmacSignature = cachedSig,
                    rawQrPayload = cachedPayload,
                    qrBitmap = cachedBitmap,
                    statusMessage = cachedStatus
                )
            )
            delay(1000L)
        }

    }

    /**
     * Validates a scanned QR payload against the current 15-second cryptographic window
     * (the current window only; the server additionally tolerates the immediately previous
     * window for network latency), rejects oversized/malformed payloads, and blocks replays.
     */
    fun verifyScannedQrPayload(
        context: Context,
        rawQrPayload: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Result<String> = runCatching {
        require(rawQrPayload.length in 16..512) {
            "Invalid QR Code length. Please scan the official Waqar Institute Dynamic QR."
        }
        val parts = rawQrPayload.trim().split("|")
        require(parts.size == 5 && parts[0] == "WCI-QR") {
            "Invalid QR Code format. Please scan the official Waqar Institute Dynamic QR."
        }
        val batchId = parts[1]
        require(batchId.matches(Regex("^[A-Za-z0-9._-]{1,80}$"))) {
            "Malformed QR batch identifier."
        }
        val scannedWindow = parts[2].toLongOrNull()
            ?: throw SecurityException("Corrupted QR timestamp window.")
        val nonce = parts[3]
        val providedSig = parts[4]
        require(providedSig.matches(Regex("^[a-fA-F0-9]{64}$"))) {
            "Malformed QR signature."
        }

        val currentWindow = nowEpochMs / QR_WINDOW_MILLIS
        val windowDelta = currentWindow - scannedWindow
        if (windowDelta != 0L) {
            throw SecurityException("QR Code is expired or from a prior window. Attendance is blocked.")
        }

        if (!nonce.matches(Regex("^[a-fA-F0-9]{16}$"))) {
            throw SecurityException("Malformed QR nonce.")
        }
        val expectedSig = computeHmacSha256(context, "$batchId|$scannedWindow|$nonce")
        val matches = MessageDigest.isEqual(
            expectedSig.lowercase().toByteArray(Charsets.UTF_8),
            providedSig.trim().lowercase().toByteArray(Charsets.UTF_8)
        )
        if (!matches) {
            throw SecurityException("QR Cryptographic Signature Mismatch! Tampered QR code rejected.")
        }

        synchronized(replayLock) {
            val prefs = openQrPrefs(context)
            val cutoff = nowEpochMs - (QR_WINDOW_MILLIS * 2L)
            prefs.all.forEach { (key, value) ->
                if (!key.startsWith(REDEEMED_NONCE_PREFIX)) return@forEach
                val timestamp = (value as? Number)?.toLong() ?: 0L
                if (timestamp < cutoff) prefs.edit().remove(key).apply()
            }
            val replayKey = "$REDEEMED_NONCE_PREFIX$batchId|$scannedWindow|$nonce"
            if (prefs.contains(replayKey)) {
                throw SecurityException("QR Code Already Redeemed! Replay proxy attendance is blocked.")
            }
            if (!prefs.edit().putLong(replayKey, nowEpochMs).commit()) {
                throw SecurityException("Unable to persist QR replay protection; attendance is blocked.")
            }
        }
        batchId
    }

    /**
     * Verifies the student's live GPS coordinates using `FusedLocationProviderClient`,
     * blocks Mock Location / Fake GPS apps, and enforces a 100-meter radius geofence.
     */
    @SuppressLint("MissingPermission")
    suspend fun verifyStudentCampusGeofence(
        context: Context,
        campusLat: Double = DEFAULT_INSTITUTE_LAT,
        campusLng: Double = DEFAULT_INSTITUTE_LNG,
        maxRadiusMeters: Float = DEFAULT_GEOFENCE_RADIUS_METERS
    ): GeofenceVerificationResult {
        return try {
            val fusedClient = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()
            val location: Location? = runCatching {
                fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token).await()
            }.getOrNull() ?: runCatching {
                fusedClient.lastLocation.await()
            }.getOrNull()

            if (location == null) {
                return GeofenceVerificationResult.LocationUnavailable(
                    "GPS fix unavailable. Ensure Location Services are turned ON inside the institute."
                )
            }

            if (isLocationMocked(location)) {
                return GeofenceVerificationResult.BlockedMockLocation(
                    "SECURITY LOCKDOWN: Fake GPS / Mock Location Provider detected! Attendance blocked."
                )
            }

            // Reject vague or stale fixes: the geofence radius is 50 m, so a 1 km accuracy fix
            // proves nothing, and a cached fix may be from another location entirely.
            val accuracy = location.accuracy
            if (!accuracy.isFinite() || accuracy > 100f) {
                return GeofenceVerificationResult.LocationUnavailable(
                    "GPS accuracy too low (${accuracy.toInt()}m). Move to an open area and retry."
                )
            }
            val ageMs = (android.os.SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos) / 1_000_000L
            if (ageMs > 60_000L || ageMs < 0L) {
                return GeofenceVerificationResult.LocationUnavailable(
                    "GPS fix is stale (${ageMs}ms old). Acquire a fresh location and retry."
                )
            }

            val distanceResults = FloatArray(1)
            Location.distanceBetween(
                campusLat,
                campusLng,
                location.latitude,
                location.longitude,
                distanceResults
            )
            val distanceMeters = distanceResults[0]

            if (distanceMeters <= maxRadiusMeters) {
                GeofenceVerificationResult.VerifiedInsideCampus(
                    distanceMeters = distanceMeters,
                    latitude = location.latitude,
                    longitude = location.longitude
                )
            } else {
                GeofenceVerificationResult.BlockedOutsideGeofence(
                    distanceMeters = distanceMeters,
                    allowedRadiusMeters = maxRadiusMeters,
                    message = "Geofence Violation: You are ${distanceMeters.toInt()}m away from Waqar Computer Institute (Allowed: ${maxRadiusMeters.toInt()}m)."
                )
            }
        } catch (e: Exception) {
            GeofenceVerificationResult.LocationUnavailable(
                "Geofence check error: ${e.localizedMessage ?: "Location permission required"}"
            )
        }
    }

    @Suppress("DEPRECATION")
    fun isLocationMocked(location: Location): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            location.isMock
        } else {
            location.isFromMockProvider
        }
    }

    private fun generateRandomNonceHex(): String {
        val bytes = ByteArray(8)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun openQrPrefs(context: Context) =
        com.example.security.HardwareKeystoreVault.openEncryptedPreferences(
            context.applicationContext ?: context
        )

    private fun computeHmacSha256(context: Context, data: String): String {
        val encodedKey = openQrPrefs(context).getString(QR_SIGNING_KEY_PREF, null)
            ?: throw SecurityException("Server-provisioned attendance QR signing key is missing.")
        val key = runCatching { Base64.decode(encodedKey, Base64.NO_WRAP) }.getOrElse {
            throw SecurityException("Attendance QR signing key is malformed.", it)
        }
        if (key.size < 32) throw SecurityException("Attendance QR signing key is invalid.")
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        val raw = mac.doFinal(data.toByteArray(Charsets.UTF_8))
        java.util.Arrays.fill(key, 0.toByte())
        return raw.joinToString("") { "%02x".format(it) }
    }

    fun generateQrBitmap(payload: String, sizePx: Int = 360): Bitmap =
        com.waqar.institute.certificate.CertificateQrGenerator.generateScannableQrBitmap(
            content = payload,
            sizePx = sizePx
        )

    private fun renderDeterministicQrBitmap(payload: String, sizePx: Int): Bitmap? = runCatching {
        generateQrBitmap(payload, sizePx)
    }.getOrNull()
}
