package com.example.biometric

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.waqar.institute.biometric.BiometricScreenSpoofDetector
import com.waqar.institute.biometric.FaceBiometricVerificationEngine
import com.waqar.institute.biometric.FaceLivenessManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * One-shot proof that the signed-in student passed the authoritative exam face gate.
 * Bound to the exact (studentId, examId) pair, valid for [ExamFaceAuthViewModel.PASS_TOKEN_TTL_MS]
 * on the monotonic clock, and cleared when the exam exits.
 */
data class ExamBiometricPassToken(
    val studentId: String,
    val examId: String,
    val verifiedElapsedMs: Long,
    val cosineScore: Float,
    val challengePassed: Boolean
) {
    fun isValidFor(
        targetStudentId: String,
        targetExamId: String,
        nowElapsedMs: Long = SystemClock.elapsedRealtime()
    ): Boolean {
        if (!challengePassed) return false
        if (!cosineScore.isFinite() || cosineScore < ExamFaceAuthViewModel.MIN_EXAM_FACE_COSINE) return false
        if (!studentId.equals(targetStudentId, ignoreCase = true) || examId != targetExamId) return false
        if (nowElapsedMs < verifiedElapsedMs) return false
        return (nowElapsedMs - verifiedElapsedMs) <= ExamFaceAuthViewModel.PASS_TOKEN_TTL_MS
    }
}

sealed class FaceVerificationGateStatus {
    data object Idle : FaceVerificationGateStatus()
    data object ScanningFace : FaceVerificationGateStatus()
    data class VerifiedMatch(val similarityPercent: Int) : FaceVerificationGateStatus()
    data class BlockedMismatch(val errorMessage: String) : FaceVerificationGateStatus()
}

class ExamFaceAuthViewModel : ViewModel() {

    companion object {
        /** Strict authoritative match threshold against the Admin-enrolled profile photo. */
        const val MIN_EXAM_FACE_COSINE = 0.88f
        /** Pass-token lifetime on the monotonic clock. */
        const val PASS_TOKEN_TTL_MS = 120_000L
        /** Multi-frame liveness needs at least this many live camera frames. */
        const val MIN_LIVENESS_FRAMES = 3
    }

    private val _status = MutableStateFlow<FaceVerificationGateStatus>(FaceVerificationGateStatus.Idle)
    val status: StateFlow<FaceVerificationGateStatus> = _status.asStateFlow()

    private val _passToken = MutableStateFlow<ExamBiometricPassToken?>(null)
    val passToken: StateFlow<ExamBiometricPassToken?> = _passToken.asStateFlow()

    /** Drops any issued pass token (exam exit, sign-out or a new attempt). */
    fun clearPassToken() {
        _passToken.value = null
    }

    /**
     * Legacy single-frame gate kept for existing callers/tests: a null selfie always blocks.
     */
    fun verifyStudentFaceForExam(
        context: Context,
        studentId: String,
        admissionPhotoDataUri: String,
        liveSelfieBitmap: Bitmap?,
        onVerifiedSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _status.value = FaceVerificationGateStatus.ScanningFace
            if (liveSelfieBitmap == null) {
                _status.value = FaceVerificationGateStatus.BlockedMismatch(
                    "Live front-camera selfie capture is required to unlock this proctored exam."
                )
                return@launch
            }

            val result = StudentFaceEnrollmentManager.verifyLiveSelfieAgainstStudent(
                context = context,
                studentId = studentId,
                admissionPhotoDataUri = admissionPhotoDataUri,
                liveSelfieBitmap = liveSelfieBitmap
            )
            result.fold(
                onSuccess = { similarity ->
                    val pct = (similarity * 100f).toInt().coerceIn(0, 100)
                    _status.value = FaceVerificationGateStatus.VerifiedMatch(similarityPercent = pct)
                    onVerifiedSuccess()
                },
                onFailure = { err ->
                    _status.value = FaceVerificationGateStatus.BlockedMismatch(
                        err.localizedMessage ?: "Biometric Face Mismatch: Only the registered student can take this exam."
                    )
                }
            )
        }
    }

    /**
     * Authoritative multi-stage exam gate. In order:
     * 1. Admin-enrolled `studentFaceVault/{studentId}` template exists and is valid (fail closed).
     * 2. Screen/print spoof detection passes on the latest live frame.
     * 3. Multi-frame active liveness passes (ordered open -> closed -> open blink + randomized
     *    direction-specific head turn).
     * 4. Cosine similarity against the Admin template is >= [MIN_EXAM_FACE_COSINE] (NaN/zero-norm safe).
     * On success emits an [ExamBiometricPassToken] valid only for this student and exam.
     */
    fun verifyStudentFaceForExam(
        context: Context,
        studentId: String,
        examId: String,
        liveFrames: List<Bitmap>,
        requiredHeadTurnDirection: String = "EITHER",
        onVerifiedSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _passToken.value = null
            _status.value = FaceVerificationGateStatus.ScanningFace
            if (studentId.isBlank() || examId.isBlank()) {
                failGate("Missing student or exam identity; the exam remains locked.")
                return@launch
            }
            if (liveFrames.size < MIN_LIVENESS_FRAMES) {
                failGate("At least $MIN_LIVENESS_FRAMES live camera frames are required (got ${liveFrames.size}).")
                return@launch
            }
            if (liveFrames.any { it.isRecycled || it.width <= 0 || it.height <= 0 }) {
                failGate("Invalid camera frame captured. Please retry.")
                return@launch
            }

            // Gate 1: authoritative Admin-enrolled template.
            val template = withContext(Dispatchers.IO) {
                StudentFaceEnrollmentManager.fetchAuthoritativeTemplateForStudent(context, studentId)
            }
            if (template == null) {
                failGate("No Admin-enrolled profile photo template for this student. Ask Admin to upload your profile photo.")
                return@launch
            }

            // Gate 2: screen/print spoof detection on the latest frame.
            val spoof = BiometricScreenSpoofDetector.analyzeFrameForScreenOrPrintSpoof(liveFrames.last(), context)
            if (!spoof.isGenuinePhysicalFace) {
                failGate("Spoof blocked: ${spoof.reason}")
                return@launch
            }

            // Gate 3: multi-frame active liveness (blink + head turn) with the master embedding.
            val verdict = withContext(Dispatchers.Default) {
                FaceLivenessManager.evaluateBitmapFrameSeries(
                    frames = liveFrames,
                    enrolledMasterEmbedding = template.embedding,
                    requireHeadTurnDirection = requiredHeadTurnDirection,
                    matchThreshold = MIN_EXAM_FACE_COSINE
                )
            }
            when (verdict) {
                is FaceLivenessManager.LivenessSequenceVerdict.Failed -> {
                    failGate(verdict.message)
                    return@launch
                }
                is FaceLivenessManager.LivenessSequenceVerdict.Passed -> {
                    // Gate 4: strict authoritative cosine match (NaN/zero-norm fail closed).
                    val cosine = FaceBiometricVerificationEngine.computeCosineSimilaritySafe(
                        verdict.fusedEmbedding128D,
                        template.embedding
                    )
                    if (!cosine.isFinite() || cosine < MIN_EXAM_FACE_COSINE) {
                        failGate(
                            "Face mismatch (${(cosine * 100).toInt()}% < ${(MIN_EXAM_FACE_COSINE * 100).toInt()}%). " +
                                "Only the registered student can take this exam."
                        )
                        return@launch
                    }
                    val nowElapsed = SystemClock.elapsedRealtime()
                    _passToken.value = ExamBiometricPassToken(
                        studentId = studentId,
                        examId = examId,
                        verifiedElapsedMs = nowElapsed,
                        cosineScore = cosine,
                        challengePassed = true
                    )
                    _status.value = FaceVerificationGateStatus.VerifiedMatch(
                        similarityPercent = (cosine * 100).toInt().coerceIn(0, 100)
                    )
                    onVerifiedSuccess()
                }
            }
        }
    }

    private fun failGate(message: String) {
        _passToken.value = null
        _status.value = FaceVerificationGateStatus.BlockedMismatch(message)
    }
}
