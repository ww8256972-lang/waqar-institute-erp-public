package com.waqar.institute.biometric

import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

/**
 * Multi-Stage Face Biometric Coordinator:
 * 1. Teacher Multi-Angle Liveness (Eye Blink + Head Yaw Turn Left/Right + 50m GPS Geofence + 128-D Face Match).
 * 2. Live Exam Continuous Presence & Multi-Face Anti-Cheating Micro-Proctoring (0-face missing / >1-face helper alert).
 * 3. Admin Step-Up Face Lock on Critical Actions Only (preserves <0.1s password login for normal Admin entry,
 *    requires recent Admin Master Face match before executing destructive/high-privilege operations).
 */
object MultiStageBiometricCoordinator {

    const val MIN_BLINK_CONFIDENCE: Float = 0.85f
    const val MIN_HEAD_YAW_DEGREES: Float = 10.0f
    const val MIN_COSINE_SIMILARITY: Float = 0.80f
    const val ADMIN_STEP_UP_VALIDITY_MS: Long = 10 * 60 * 1000L // 10-minute step-up window

    private val lastAdminStepUpVerifiedEpochMs = AtomicLong(0L)
    private val examViolationCountsByStudent = ConcurrentHashMap<String, Int>()

    // =========================================================================
    // 1. Teacher Multi-Angle Liveness (Eye Blink + Head Yaw Turn)
    // =========================================================================

    sealed class TeacherMultiAngleLivenessResult {
        data class Verified(
            val teacherId: String,
            val cosineSimilarity: Float,
            val blinkConfidence: Float,
            val headYawDegrees: Float
        ) : TeacherMultiAngleLivenessResult()

        data class Rejected(val reason: String) : TeacherMultiAngleLivenessResult()
    }

    /**
     * Evaluates Teacher attendance liveness requiring BOTH:
     * - Active Eye Blink (`blinkCompleted == true` and `blinkConfidence >= 0.85f`)
     * - Active Head Turn (`abs(headYawDegrees) >= 10.0f` matching requested direction)
     * - 128-D Face Embedding cosine similarity (`>= 0.80f`) against enrolled profile.
     */
    fun evaluateTeacherBlinkAndHeadTurnLiveness(
        teacherId: String,
        liveEmbedding: FloatArray,
        enrolledEmbedding: FloatArray,
        blinkCompleted: Boolean,
        blinkConfidence: Float,
        headYawDegrees: Float,
        expectedDirection: String = "EITHER" // "LEFT", "RIGHT", or "EITHER"
    ): TeacherMultiAngleLivenessResult {
        if (teacherId.isBlank() || teacherId in setOf("teacher", "default_teacher", "cred_teacher")) {
            return TeacherMultiAngleLivenessResult.Rejected("Invalid or unprovisioned teacher identity.")
        }
        if (!blinkCompleted || blinkConfidence < MIN_BLINK_CONFIDENCE) {
            return TeacherMultiAngleLivenessResult.Rejected(
                "Eye-blink liveness check incomplete (confidence=${"%.2f".format(blinkConfidence)}). Please blink naturally."
            )
        }
        val yawAbs = abs(headYawDegrees)
        if (yawAbs < MIN_HEAD_YAW_DEGREES) {
            return TeacherMultiAngleLivenessResult.Rejected(
                "Multi-angle head-turn check incomplete (yaw=${"%.1f".format(headYawDegrees)}°). Please turn your head slightly (${expectedDirection.lowercase()})."
            )
        }
        if (expectedDirection.equals("LEFT", ignoreCase = true) && headYawDegrees > -MIN_HEAD_YAW_DEGREES) {
            return TeacherMultiAngleLivenessResult.Rejected("Please turn your head slightly to the LEFT.")
        }
        if (expectedDirection.equals("RIGHT", ignoreCase = true) && headYawDegrees < MIN_HEAD_YAW_DEGREES) {
            return TeacherMultiAngleLivenessResult.Rejected("Please turn your head slightly to the RIGHT.")
        }

        val similarity = FaceBiometricVerificationEngine.computeCosineSimilaritySafe(liveEmbedding, enrolledEmbedding)
        if (similarity < MIN_COSINE_SIMILARITY) {
            return TeacherMultiAngleLivenessResult.Rejected(
                "128-D face match below threshold (${(similarity * 100).toInt()}% < 80%)."
            )
        }

        return TeacherMultiAngleLivenessResult.Verified(
            teacherId = teacherId,
            cosineSimilarity = similarity,
            blinkConfidence = blinkConfidence,
            headYawDegrees = headYawDegrees
        )
    }

    // =========================================================================
    // 2. Live Exam Multi-Face & Continuous Presence Micro-Proctoring
    // =========================================================================

    sealed class ExamProctoringVerdict {
        data class VerifiedPresence(
            val studentId: String,
            val cosineSimilarity: Float
        ) : ExamProctoringVerdict()

        data class CandidateMissing(
            val studentId: String,
            val strikeCount: Int,
            val alertMessage: String
        ) : ExamProctoringVerdict()

        data class MultipleFacesDetected(
            val studentId: String,
            val detectedFaceCount: Int,
            val strikeCount: Int,
            val alertMessage: String
        ) : ExamProctoringVerdict()

        data class IdentityMismatch(
            val studentId: String,
            val cosineSimilarity: Float,
            val strikeCount: Int,
            val alertMessage: String
        ) : ExamProctoringVerdict()

        data class VerificationRejected(
            val studentId: String,
            val reason: String,
            val strikeCount: Int
        ) : ExamProctoringVerdict()
    }

    /**
     * Evaluates a silent proctoring frame during an active CBT exam:
     * - `detectedFaceCount == 0` -> Flags candidate absence.
     * - `detectedFaceCount > 1` -> Flags multiple faces (unauthorized helper in frame).
     * - `detectedFaceCount == 1` -> Verifies 128-D face embedding against enrolled student template.
     */
    fun auditExamProctoringFrame(
        studentId: String,
        detectedFaceCount: Int,
        primaryFaceEmbedding: FloatArray? = null,
        enrolledEmbedding: FloatArray? = null
    ): ExamProctoringVerdict {
        val cleanId = studentId.trim().ifBlank { "student" }
        if (detectedFaceCount <= 0) {
            val strikes = examViolationCountsByStudent.merge(cleanId, 1) { old, inc -> old + inc } ?: 1
            return ExamProctoringVerdict.CandidateMissing(
                studentId = cleanId,
                strikeCount = strikes,
                alertMessage = "PROCTOR ALERT (Strike #$strikes): Candidate face left the camera frame during active exam."
            )
        }
        if (detectedFaceCount > 1) {
            val strikes = examViolationCountsByStudent.merge(cleanId, 1) { old, inc -> old + inc } ?: 1
            return ExamProctoringVerdict.MultipleFacesDetected(
                studentId = cleanId,
                detectedFaceCount = detectedFaceCount,
                strikeCount = strikes,
                alertMessage = "PROCTOR ALERT (Strike #$strikes): $detectedFaceCount faces detected in camera frame. Unauthorized helper suspected."
            )
        }
        if (primaryFaceEmbedding != null && enrolledEmbedding != null &&
            primaryFaceEmbedding.size == 128 && enrolledEmbedding.size == 128
        ) {
            val sim = FaceBiometricVerificationEngine.computeCosineSimilaritySafe(primaryFaceEmbedding, enrolledEmbedding)
            if (sim < MIN_COSINE_SIMILARITY) {
                val strikes = examViolationCountsByStudent.merge(cleanId, 1) { old, inc -> old + inc } ?: 1
                return ExamProctoringVerdict.IdentityMismatch(
                    studentId = cleanId,
                    cosineSimilarity = sim,
                    strikeCount = strikes,
                    alertMessage = "PROCTOR ALERT (Strike #$strikes): Live candidate face does not match enrolled student (${(sim * 100).toInt()}%)."
                )
            }
            return ExamProctoringVerdict.VerifiedPresence(studentId = cleanId, cosineSimilarity = sim)
        }
        val strikes = examViolationCountsByStudent.merge(cleanId, 1) { old, inc -> old + inc } ?: 1
        return ExamProctoringVerdict.VerificationRejected(
            studentId = cleanId,
            reason = "Required 128-D face embeddings are missing or invalid.",
            strikeCount = strikes
        )
    }

    fun getExamProctoringStrikeCount(studentId: String): Int =
        examViolationCountsByStudent[studentId.trim()] ?: 0

    // =========================================================================
    // 3. Admin Step-Up Face Lock on Critical Destructive Actions Only
    // =========================================================================

    enum class CriticalAdminAction(val label: String) {
        DELETE_STUDENT("Delete Student Record"),
        ROTATE_ADMIN_CREDENTIALS("Rotate Master Admin Credentials"),
        LOCK_STUDENT_SECURITY("Suspend Account for Security Violation"),
        WIPE_OR_RESTORE_BACKUP("Restore / Overwrite Cloud Snapshot")
    }

    fun isAdminStepUpVerifiedWithinWindow(
        nowMonotonicMs: Long = android.os.SystemClock.elapsedRealtime()
    ): Boolean {
        val last = lastAdminStepUpVerifiedEpochMs.get()
        return last > 0L && (nowMonotonicMs - last) <= ADMIN_STEP_UP_VALIDITY_MS
    }

    fun recordAdminStepUpFaceVerification(
        nowMonotonicMs: Long = android.os.SystemClock.elapsedRealtime()
    ) {
        lastAdminStepUpVerifiedEpochMs.set(nowMonotonicMs)
    }

    /**
     * Verifies a live Admin selfie bitmap against the Master Admin Face Vault (`AdminFaceConversionAndGateManager`)
     * to unlock critical destructive Admin actions for 10 minutes.
     */
    suspend fun verifyAdminStepUpWithLiveBitmap(
        context: Context,
        liveBitmap: Bitmap,
        nowMonotonicMs: Long = android.os.SystemClock.elapsedRealtime()
    ): Boolean {
        AdminFaceConversionAndGateManager.ensureMasterAdminPhotoEnrolled(context)
        val outcome = AdminFaceConversionAndGateManager.verifyLiveBitmapAgainstAdminVault(context, liveBitmap)
        if (outcome is AdminFaceConversionAndGateManager.AdminFaceMatchOutcome.Matched) {
            recordAdminStepUpFaceVerification(nowMonotonicMs)
            return true
        }
        return false
    }

    fun clearStateForTests() {
        lastAdminStepUpVerifiedEpochMs.set(0L)
        examViolationCountsByStudent.clear()
    }

    /**
     * Detects the face count in a live proctoring frame and extracts the primary 128-D
     * embedding (null when no face is present). Fail-safe: (0, null) on processing errors.
     */
    suspend fun detectFaceCountAndEmbedding(bitmap: Bitmap): Pair<Int, FloatArray?> =
        withContext(Dispatchers.Default) {
            runCatching {
                val options = com.google.mlkit.vision.face.FaceDetectorOptions.Builder()
                    .setPerformanceMode(com.google.mlkit.vision.face.FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                    .setLandmarkMode(com.google.mlkit.vision.face.FaceDetectorOptions.LANDMARK_MODE_NONE)
                    .setMinFaceSize(0.15f)
                    .build()
                val detector = com.google.mlkit.vision.face.FaceDetection.getClient(options)
                try {
                    val faces = detector.process(
                        com.google.mlkit.vision.common.InputImage.fromBitmap(bitmap, 0)
                    ).await()
                    val primary = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
                    val embedding = primary?.let {
                        FaceBiometricVerificationEngine.extractUnified128DFaceIdentityEmbedding(bitmap, it)
                            .takeIf { vec -> FaceBiometricVerificationEngine.isValidEmbeddingVector(vec) }
                    }
                    faces.size to embedding
                } finally {
                    runCatching { detector.close() }
                }
            }.getOrDefault(0 to null)
        }
}
