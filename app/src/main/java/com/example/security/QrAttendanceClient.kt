package com.example.security

import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.HttpsCallableResult
import kotlinx.coroutines.tasks.await

/**
 * Client for the server-authoritative QR attendance redemption (`markQrAttendance`).
 * The device only relays the scanned payload and optional geofence coordinates; the
 * Cloud Function verifies the rolling HMAC window, identity, batch and anti-replay
 * and writes the attendance record with the Admin SDK.
 */
object QrAttendanceClient {
    private const val FUNCTION_NAME = "markQrAttendance"

    data class MarkOutcome(
        val attendanceId: String,
        val alreadyMarked: Boolean,
        val status: String
    )

    suspend fun mark(
        qrPayload: String,
        latitude: Double? = null,
        longitude: Double? = null
    ): MarkOutcome {
        val functions: FirebaseFunctions = FirebaseFunctions.getInstance("asia-east1")
        val callable = functions.getHttpsCallable(FUNCTION_NAME)
        val payload = mutableMapOf<String, Any>("qrPayload" to qrPayload)
        if (latitude != null && longitude != null) {
            payload["latitude"] = latitude
            payload["longitude"] = longitude
        }
        val result: HttpsCallableResult = callable.call(payload).await()
        val data = result.getData() as? Map<*, *> ?: throw IllegalStateException("Empty attendance response")
        return MarkOutcome(
            attendanceId = data["attendanceId"]?.toString().orEmpty(),
            alreadyMarked = data["alreadyMarked"] == true,
            status = data["status"]?.toString().orEmpty().ifBlank { "PRESENT" }
        )
    }
}
