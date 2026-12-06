package com.waqar.institute.biometric

import android.content.Context
import androidx.annotation.Keep
import com.example.data.model.StaffMember
import com.example.data.model.PortalRole
import com.example.data.model.UserProfile
import com.google.firebase.Timestamp
import com.google.firebase.firestore.SetOptions
import com.waqar.institute.session.ConcurrentSessionManager
import kotlinx.coroutines.tasks.await
import org.lsposed.lsparanoid.Obfuscate
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Automated Teacher Present/Absent Attendance Sync Engine (`TeacherAttendanceSyncManager.kt`).
 *
 * - Immediately logs "PRESENT" in Cloud Firestore (`attendance/teachers_{date}_{uid}` using the
 *   strict 12-key `isValidAttendanceRecord` schema, and `teacherAttendance/{date}_{uid}`) when a
 *   Teacher passes the 24-Hour Face Biometric Gate.
 * - Automatically marks unverified teachers as "ABSENT" after the configurable daily cutoff time
 *   so the Admin Portal Attendance Telemetry Dashboard reflects real-time compliance.
 */
@Obfuscate
@Keep
object TeacherAttendanceSyncManager {

    private val INSTITUTE_TIME_ZONE: java.util.TimeZone = java.util.TimeZone.getTimeZone("Asia/Kolkata")

    private fun currentIsoDate(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = INSTITUTE_TIME_ZONE }.format(Date())

    private fun currentReadableTime(): String =
        SimpleDateFormat("hh:mm:ss a", Locale.US).apply { timeZone = INSTITUTE_TIME_ZONE }.format(Date())

    sealed class TeacherAttendanceSyncResult {
        data class Synced(val docId: String) : TeacherAttendanceSyncResult()
        data class QueuedOffline(val docId: String, val reason: String) : TeacherAttendanceSyncResult()
        data class Failed(val reason: String) : TeacherAttendanceSyncResult()
    }

    private suspend fun loadVerifiedSessionProfile(context: Context, allowCache: Boolean = false): UserProfile? {
        val authUid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
            ?.trim()
            ?.takeIf(String::isNotBlank)
            ?: return null
        val docRef = com.example.data.firestore.InstituteRepository
            .getConfiguredFirestore(context)
            .collection("users")
            .document(authUid)
        val snapshot = runCatching {
            kotlinx.coroutines.withTimeoutOrNull(4_000L) {
                docRef.get(com.google.firebase.firestore.Source.SERVER).await()
            }
        }.getOrNull() ?: if (allowCache) {
            // Offline attendance marking may use the encrypted persistent cache.
            runCatching {
                docRef.get(com.google.firebase.firestore.Source.CACHE).await()
            }.getOrNull()
        } else {
            null
        } ?: return null
        val profile = snapshot.toObject(UserProfile::class.java) ?: return null
        return profile.takeIf { it.uid == authUid }
    }

    suspend fun markTeacherPresentOnBiometricPass(
        context: Context,
        teacherUid: String,
        teacherName: String,
        cosineSimilarity: Float,
        livenessConfidence: Float
    ): TeacherAttendanceSyncResult {
        if (com.waqar.institute.session.SessionManager.sessionForceLogoutEvent.value != null) {
            return TeacherAttendanceSyncResult.Failed("Active session has been revoked; re-login required.")
        }

        val profile = runCatching { loadVerifiedSessionProfile(context, allowCache = true) }.getOrNull()
            ?: return TeacherAttendanceSyncResult.Failed("Could not verify the active teacher session.")
        if (!profile.supportsRole(PortalRole.TEACHER)) {
            return TeacherAttendanceSyncResult.Failed("The active account is not authorized for teacher attendance.")
        }
        val cleanUid = profile.linkedEntityId.trim().ifBlank { profile.uid }
        if (teacherUid.trim() != cleanUid || cleanUid.isBlank()) {
            return TeacherAttendanceSyncResult.Failed("Teacher identity does not match the verified session.")
        }
        // Defense-in-depth: require real biometric evidence, never constants from a stub caller.
        if (!cosineSimilarity.isFinite() ||
            cosineSimilarity < FaceBiometricVerificationEngine.COSINE_MATCH_THRESHOLD
        ) {
            return TeacherAttendanceSyncResult.Failed("Face biometric match is below the required threshold.")
        }
        if (!livenessConfidence.isFinite() || livenessConfidence <= 0f) {
            return TeacherAttendanceSyncResult.Failed("Liveness verification evidence is missing.")
        }
        val verifiedTeacherName = profile.displayName.trim().ifBlank { "Faculty" }

        val dateIso = currentIsoDate()
        val timeStr = currentReadableTime()
        val docId = "teachers_${dateIso}_$cleanUid".take(80)
        val teacherAttendanceDocId = "${dateIso}_$cleanUid".take(80)
        val hardwareId = ConcurrentSessionManager.resolveHardwareDeviceId(context)
        val nowTs = Timestamp.now()

        val remarks = "Cosine=${"%.4f".format(Locale.US, cosineSimilarity)} • Liveness=${(livenessConfidence * 100).toInt()}% • $timeStr"
        val attendanceDocPayload = mapOf(
            "id" to docId,
            "targetType" to "STAFF",
            "targetId" to cleanUid,
            "targetName" to verifiedTeacherName,
            "batchId" to "FACULTY_24H_GATE",
            "batchName" to "FACULTY_BIOMETRIC_24H_GATE",
            "dateIso" to dateIso,
            "status" to "PRESENT",
            "method" to "BIOMETRIC",
            "remarks" to remarks,
            "markedByUid" to profile.uid,
            "createdAt" to nowTs
        )

        val teacherAttendancePayload = mapOf(
            "id" to teacherAttendanceDocId,
            "teacherId" to cleanUid,
            "teacherUid" to cleanUid,
            "teacherName" to verifiedTeacherName,
            "dateIso" to dateIso,
            "date" to dateIso,
            "checkInTimeIso" to timeStr,
            "checkOutTimeIso" to "",
            "status" to "PRESENT",
            "method" to "MLKIT_FACE_COSINE_24H_GATE",
            "livenessScore" to livenessConfidence,
            "livenessConfidence" to livenessConfidence,
            "cosineSimilarity" to cosineSimilarity,
            "faceVectorHash" to "cos_${"%.4f".format(Locale.US, cosineSimilarity)}",
            "deviceFingerprint" to hardwareId,
            "hardwareDeviceId" to hardwareId,
            "verifiedAtTime" to timeStr,
            "isAutoAbsentCutoff" to false,
            "verifiedByCamera" to true,
            "createdAt" to nowTs,
            "timestamp" to System.currentTimeMillis()
        )

        return try {
            val db = com.example.data.firestore.InstituteRepository.getConfiguredFirestore(context)
            kotlinx.coroutines.withTimeout(8_000L) {
                db.collection("attendance").document(docId).set(attendanceDocPayload, SetOptions.merge()).await()
                db.collection("teacherAttendance").document(teacherAttendanceDocId).set(teacherAttendancePayload, SetOptions.merge()).await()
            }
            TeacherAttendanceSyncResult.Synced(docId)
        } catch (e: Exception) {
            if (e is com.google.firebase.firestore.FirebaseFirestoreException &&
                e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED
            ) {
                return TeacherAttendanceSyncResult.Failed("Cloud permission denied: ${e.localizedMessage ?: "PERMISSION_DENIED"}")
            }
            // Offline or timeout fallback: persist idempotently in Room + WorkManager retry queue
            val queued = runCatching {
                com.waqar.institute.data.repository.OfflineFirstRepository(context.applicationContext)
                    .recordIdempotentAttendance(
                        targetType = "STAFF",
                        targetId = cleanUid,
                        targetName = verifiedTeacherName,
                        batchId = "FACULTY_24H_GATE",
                        batchName = "FACULTY_BIOMETRIC_24H_GATE",
                        dateIso = dateIso,
                        status = "PRESENT",
                        method = "BIOMETRIC",
                        remarks = remarks,
                        markedByUid = profile.uid
                    )
                com.waqar.institute.data.sync.IdempotentSyncManager.enqueueIdempotentMutation(
                    context = context.applicationContext,
                    collectionPath = "teacherAttendance",
                    documentId = teacherAttendanceDocId,
                    payload = teacherAttendancePayload
                )
                com.waqar.institute.workers.InstituteBackgroundSyncWorker.triggerImmediateSyncNow(context.applicationContext)
            }
            if (queued.isSuccess) {
                TeacherAttendanceSyncResult.QueuedOffline(
                    docId = docId,
                    reason = e.localizedMessage ?: "Network unavailable; queued for auto-sync"
                )
            } else {
                TeacherAttendanceSyncResult.Failed(
                    e.localizedMessage ?: "Failed to save or queue teacher attendance"
                )
            }
        }
    }

    /**
     * Evaluates whether the daily cutoff time (default 10:30 AM) has passed and auto-marks
     * any teacher without a "PRESENT" biometric record today as "ABSENT" in Cloud Firestore.
     */
    suspend fun evaluateDailyCutoffAndAutoMarkAbsent(
        context: Context,
        teachers: List<StaffMember>,
        cutoffHour24: Int = 10,
        cutoffMinute: Int = 30
    ): Int {
        val profile = runCatching { loadVerifiedSessionProfile(context) }.getOrNull()
            ?: throw SecurityException("Could not verify the active administrator session.")
        if (!profile.supportsRole(PortalRole.ADMIN)) {
            throw SecurityException("Only a verified administrator can run the attendance cutoff.")
        }
        val nowCal = Calendar.getInstance(INSTITUTE_TIME_ZONE)
        val currentMinutes = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
        val cutoffMinutes = cutoffHour24 * 60 + cutoffMinute
        if (currentMinutes < cutoffMinutes || teachers.isEmpty()) return 0

        val dateIso = currentIsoDate()
        val db = com.example.data.firestore.InstituteRepository.getConfiguredFirestore(context)
        var autoMarkedAbsentCount = 0

        for (teacher in teachers) {
            val cleanUid = teacher.id.trim().ifBlank { continue }
            val docId = "teachers_${dateIso}_$cleanUid"
            val existing = db.collection("attendance").document(docId).get().await()

            if (existing == null || !existing.exists()) {
                val nowTs = Timestamp.now()
                val remarks = "Auto-marked ABSENT: 24-Hour Face Biometric Gate not verified before ${"%02d:%02d".format(Locale.US, cutoffHour24, cutoffMinute)} cutoff"
                val absentAttendancePayload = mapOf(
                    "id" to docId,
                    "targetType" to "STAFF",
                    "targetId" to cleanUid,
                    "targetName" to teacher.fullName.ifBlank { "Faculty" },
                    "batchId" to "FACULTY_24H_GATE",
                    "batchName" to "FACULTY_BIOMETRIC_24H_GATE",
                    "dateIso" to dateIso,
                    "status" to "ABSENT",
                    "method" to "MANUAL",
                    "remarks" to remarks,
                    "markedByUid" to profile.uid,
                    "createdAt" to nowTs
                )

                val absentTeacherPayload = mapOf(
                    "id" to "${dateIso}_$cleanUid",
                    "teacherId" to cleanUid,
                    "teacherUid" to cleanUid,
                    "teacherName" to teacher.fullName,
                    "dateIso" to dateIso,
                    "date" to dateIso,
                    "checkInTimeIso" to "",
                    "checkOutTimeIso" to "",
                    "status" to "ABSENT",
                    "method" to "AUTO_CUTOFF_BIOMETRIC_UNVERIFIED",
                    "livenessScore" to 0.0f,
                    "faceVectorHash" to "",
                    "deviceFingerprint" to "",
                    "remarks" to remarks,
                    "isAutoAbsentCutoff" to true,
                    "verifiedByCamera" to false,
                    "createdAt" to nowTs,
                    "timestamp" to System.currentTimeMillis()
                )

                db.collection("attendance").document(docId).set(absentAttendancePayload, SetOptions.merge()).await()
                db.collection("teacherAttendance").document("${dateIso}_$cleanUid").set(absentTeacherPayload, SetOptions.merge()).await()
                autoMarkedAbsentCount++
            }
        }
        return autoMarkedAbsentCount
    }
}
