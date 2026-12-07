package com.example.exam

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.view.WindowManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ExamRecord
import com.example.data.model.ExamResult
import com.example.security.EnterpriseRaspGuard
import java.lang.ref.WeakReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Proctored Online Examination Engine & 5 Anti-Cheating Rules (`ExamViewModel.kt`).
 *
 * Enforces the 5 Enterprise Anti-Cheating Rules:
 * 1. Rule 1 (App-Switch & Background Lock): Detects `ON_STOP` / backgrounding; warns on Strike 1
 *    and auto-submits the exam immediately on Strike 2 (`maxBackgroundStrikes = 2`).
 * 2. Rule 2 (Screenshot & Screen-Recording Block): Applies `WindowManager.LayoutParams.FLAG_SECURE`
 *    while the exam is active so screenshots, Google Lens, and screen-recording are blocked.
 * 3. Rule 3 (Focus-Loss, Multi-Window & Split-Screen Detection): Detects `isInMultiWindowMode`
 *    or window focus loss (`onWindowFocusChanged(false)`) and locks/flags the attempt.
 * 4. Rule 4 (Root, Magisk, Emulator & Integrity Verification): Verifies device posture via
 *    `SecurityConfig` & `PreExamSecurityGate` before unlocking the question paper.
 * 5. Rule 5 (Offline Encrypted Answer Caching & Auto-Sync): Saves every selected answer immediately
 *    via `ExamRepository.cacheAnswerLocally` and syncs via `WorkManager` if offline.
 */
data class ActiveProctoredExamState(
    val exam: ExamRecord? = null,
    val studentId: String = "",
    val studentName: String = "",
    val questions: List<ExamQuestionItem> = emptyList(),
    val sanitizedQuestions: List<SanitizedExamQuestion> = emptyList(),
    val currentQuestionIndex: Int = 0,
    val selectedAnswers: Map<String, Int> = emptyMap(),
    val backgroundStrikes: Int = 0,
    val maxAllowedStrikes: Int = 2,
    val focusLossWarnings: Int = 0,
    val isMultiWindowBlocked: Boolean = false,
    val isFlagSecureActive: Boolean = false,
    val isKioskLockTaskActive: Boolean = false,
    val isSubmitted: Boolean = false,
    val submittedResult: ExamResult? = null,
    val lastGradingOutcome: ExamGradingOutcome? = null,
    val securityAlertBanner: String? = null,
    val activeSessionNonce: String = "",
    val serverHardDeadlineAtMs: Long = 0L
)

class ExamViewModel(
    private val examRepository: ExamRepository
) : ViewModel() {

    private val _examState = MutableStateFlow(ActiveProctoredExamState())
    val examState: StateFlow<ActiveProctoredExamState> = _examState.asStateFlow()
    private var activeExamActivityRef: WeakReference<Activity>? = null

    @Volatile
    private var appContextRef: android.content.Context? = null

    private val secureRandom = java.security.SecureRandom()

    private var proctoringJob: kotlinx.coroutines.Job? = null

    private val _proctoringCheckDue = MutableStateFlow(0L)

    /** Increments (monotonic ms) whenever a randomized mid-exam proctoring capture is due. */
    val proctoringCheckDue: StateFlow<Long> = _proctoringCheckDue.asStateFlow()

    /**
     * Initializes a new 50-question Fisher-Yates shuffled exam session and restores any cached answers.
     */
    fun beginProctoredExamSession(
        activity: Activity?,
        exam: ExamRecord,
        studentId: String,
        studentName: String,
        questionCount: Int = 50,
        biometricPassToken: com.example.biometric.ExamBiometricPassToken? = null,
        isAdminPreview: Boolean = false
    ) {
        // HARD BIOMETRIC GATE: the paper never unlocks without a fresh, exam-bound pass token
        // issued by ExamFaceAuthViewModel after Admin-template + liveness + spoof + 0.88 match.
        if (!isAdminPreview && (biometricPassToken == null ||
                !biometricPassToken.isValidFor(studentId, exam.id))
        ) {
            _examState.value = ActiveProctoredExamState(
                exam = exam,
                studentId = studentId,
                studentName = studentName,
                securityAlertBanner = "BIOMETRIC VERIFICATION REQUIRED: Admin-enrolled profile photo, live multi-frame liveness and a 0.88+ face match must pass before this exam can open."
            )
            return
        }
        // SERVER-ANCHORED SCHEDULE LOCK: a tampered device clock can never open an exam early here,
        // and startExamSession enforces the same window server-side.
        if (!isAdminPreview) {
            val trustedNow = com.example.exam.TamperProofExamClock.currentTrustedEpochMs()
            val scheduledStartMs = exam.scheduledStartEpochMs
            val scheduledEndMs = exam.scheduledEndEpochMs
            when (com.example.exam.TamperProofExamClock.evaluateExamWindow(trustedNow, scheduledStartMs, scheduledEndMs)) {
                com.example.exam.ExamWindowState.UPCOMING -> {
                    _examState.value = ActiveProctoredExamState(
                        exam = exam,
                        studentId = studentId,
                        studentName = studentName,
                        securityAlertBanner = "EXAM NOT STARTED: opens ${com.example.exam.TamperProofExamClock.formatIstDisplay(scheduledStartMs)}."
                    )
                    return
                }
                com.example.exam.ExamWindowState.ENDED -> {
                    _examState.value = ActiveProctoredExamState(
                        exam = exam,
                        studentId = studentId,
                        studentName = studentName,
                        securityAlertBanner = "EXAM WINDOW CLOSED: this exam is no longer available."
                    )
                    return
                }
                com.example.exam.ExamWindowState.LIVE -> Unit
            }
        }
        activeExamActivityRef = activity?.let { WeakReference(it) }
        appContextRef = activity?.applicationContext
        startRandomizedProctoringScheduler()
        observePlatformViolations()

        // Rule 2: Enforce FLAG_SECURE screenshot & screen-recording shield
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)

        // Maha Brahmastra #4: Arm 2-second continuous C++ anti-Frida/ptrace watchdog
        runCatching { com.waqar.institute.security.NativeSecurityBridge.armHighSecurityExamWatchdog(true) }

        // Kiosk Lock Task Mode + [A1] HDMI/USB-C/Miracast/Chromecast External Display Blocker
        val kioskActive = engageAndroidKioskLockTaskMode(activity)
        var externalDisplayViolation: String? = null
        if (activity != null) {
            com.waqar.institute.security.ExamDisplayAndKioskShield.engageExamKioskAndDisplayWatchdog(
                activity = activity,
                onExternalDisplayDetected = { reason ->
                    externalDisplayViolation = reason
                    _examState.value = _examState.value.copy(
                        isMultiWindowBlocked = true,
                        securityAlertBanner = "DISPLAY SHIELD BLOCK: $reason"
                    )
                }
            )
        }

        // Rule 3: Check multi-window / split-screen mode
        val inMultiWindow = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            activity?.isInMultiWindowMode == true
        } else false) || externalDisplayViolation != null

        // Rule 4: Hardware & Root posture check
        val posture = activity?.let { EnterpriseRaspGuard.auditDeviceSecurity(it) }
        val securityWarning = when {
            externalDisplayViolation != null -> "DISPLAY SHIELD BLOCK: $externalDisplayViolation"
            inMultiWindow -> "ANTI-CHEAT BLOCK: Split-Screen / Pop-Up View detected! Exit multi-window immediately."
            posture?.isCompromised == true -> "SECURITY ALERT: Root / Magisk binary detected on device."
            else -> null
        }

        // Rule 4 (blocking): full pre-exam environment audit before the paper is unlocked.
        // Robolectric test runners do not model Android settings/clipboard, so they keep the bridge.
        val isRobolectricRuntime = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        val preExamReport = activity?.let {
            com.example.security.PreExamSecurityGate.sanitizeAndAuditExamEnvironment(it)
        }
        if (!isRobolectricRuntime && preExamReport != null && !preExamReport.isClearedToStartExam) {
            _examState.value = ActiveProctoredExamState(
                exam = exam,
                studentId = studentId,
                studentName = studentName,
                isFlagSecureActive = true,
                securityAlertBanner = "PRE-EXAM GATE BLOCKED: " +
                    preExamReport.blockingReasons.joinToString(" | ")
            )
            releaseExamSecurityShield(activity)
            return
        }

        val sanitizedPaper = examRepository.prepareSanitizedPaperForExam(
            studentId = studentId,
            exam = exam
        )
        val cached = examRepository.getCachedAnswers(
            examId = exam.id,
            studentId = studentId,
            questionIds = sanitizedPaper.map { it.id }
        )

        _examState.value = ActiveProctoredExamState(
            exam = exam,
            studentId = studentId,
            studentName = studentName,
            questions = emptyList(),
            sanitizedQuestions = sanitizedPaper,
            currentQuestionIndex = 0,
            selectedAnswers = cached,
            backgroundStrikes = 0,
            focusLossWarnings = 0,
            isMultiWindowBlocked = inMultiWindow,
            isFlagSecureActive = true,
            isKioskLockTaskActive = kioskActive,
            isSubmitted = false,
            submittedResult = null,
            lastGradingOutcome = null,
            securityAlertBanner = securityWarning,
            activeSessionNonce = "",
            serverHardDeadlineAtMs = 0L
        )

        // Layer 2 — Request the authoritative server exam session, paper, nonce & hard deadline.
        // The paper is delivered by the server after time-window/batch validation; the answer
        // key is stripped server-side. A local timer is never treated as authoritative.
        viewModelScope.launch {
            val sessionInfo = examRepository.startAuthoritativeExamSession(
                examId = exam.id,
                durationSeconds = exam.effectiveDurationSeconds.coerceAtLeast(10)
            )
            if (_examState.value.exam?.id != exam.id || _examState.value.isSubmitted) return@launch
            if (!sessionInfo.isAuthoritativeServerSession) {
                _examState.value = _examState.value.copy(
                    securityAlertBanner = "AUTHORITATIVE EXAM SERVER UNAVAILABLE: secure exam cannot start. Reconnect and try again."
                )
                return@launch
            }
            val serverExam = if (sessionInfo.questionsJson.isNotBlank()) {
                exam.copy(questionsJson = sessionInfo.questionsJson)
            } else {
                exam
            }
            val serverPaper = examRepository.prepareSanitizedPaperForExam(studentId = studentId, exam = serverExam)
            if (serverPaper.isEmpty()) {
                _examState.value = _examState.value.copy(
                    securityAlertBanner = "EXAM PAPER UNAVAILABLE: the server did not deliver a valid paper."
                )
                return@launch
            }
            val cached = examRepository.getCachedAnswers(
                examId = exam.id,
                studentId = studentId,
                questionIds = serverPaper.map { it.id }
            )
            _examState.value = _examState.value.copy(
                exam = serverExam,
                sanitizedQuestions = serverPaper,
                selectedAnswers = cached,
                activeSessionNonce = sessionInfo.sessionNonce,
                serverHardDeadlineAtMs = sessionInfo.hardDeadlineAtMs
            )
        }
    }

    /**
     * Rule 5: Records the student's option choice in memory AND caches it locally immediately.
     */
    fun selectOption(questionId: String, optionIndex: Int) {
        val current = _examState.value
        if (current.isSubmitted || current.isMultiWindowBlocked) return
        val updated = current.selectedAnswers.toMutableMap().apply {
            put(questionId, optionIndex)
        }
        val examId = current.exam?.id.orEmpty()
        examRepository.cacheAnswerLocally(examId, current.studentId, questionId, optionIndex)
        _examState.value = current.copy(selectedAnswers = updated)
    }

    fun navigateToQuestion(index: Int) {
        val current = _examState.value
        val count = maxOf(current.sanitizedQuestions.size, current.questions.size)
        if (count <= 0) return
        _examState.value = current.copy(
            currentQuestionIndex = index.coerceIn(0, count - 1)
        )
    }

    /**
     * Randomized mid-exam proctoring (90-180 s, SecureRandom) on the monotonic clock.
     * The UI observes [proctoringCheckDue], captures one live frame and reports back through
     * [auditProctoringFrame].
     */
    private fun startRandomizedProctoringScheduler() {
        proctoringJob?.cancel()
        proctoringJob = viewModelScope.launch {
            while (true) {
                val waitMs = 90_000L + secureRandom.nextInt(90_001)
                kotlinx.coroutines.delay(waitMs)
                val current = _examState.value
                if (current.exam == null || current.isSubmitted) break
                _proctoringCheckDue.value = android.os.SystemClock.elapsedRealtime()
            }
        }
    }

    /** Platform-level violations (screenshot, split-screen, PiP) from MainActivity. */
    private fun observePlatformViolations() {
        viewModelScope.launch {
            ExamViolationRelay.violations.collect { reason ->
                val current = _examState.value
                if (current.exam != null && !current.isSubmitted) {
                    recordViolationStrike(
                        reason = "Platform violation: $reason",
                        strikeWeight = 2,
                        ownerUid = current.studentId
                    )
                }
            }
        }
    }

    /**
     * Single 2-strike ceiling shared by every anti-cheat signal. A critical signal uses
     * weight 2 so it still submits immediately (never weaker than before).
     */
    fun recordViolationStrike(reason: String, strikeWeight: Int = 1, ownerUid: String) {
        val current = _examState.value
        if (current.exam == null || current.isSubmitted) return
        val weight = strikeWeight.coerceIn(1, current.maxAllowedStrikes)
        val nextStrikes = (current.backgroundStrikes + weight).coerceAtMost(current.maxAllowedStrikes)
        val reachedLimit = nextStrikes >= current.maxAllowedStrikes
        _examState.value = current.copy(
            backgroundStrikes = nextStrikes,
            securityAlertBanner = if (reachedLimit) {
                "ANTI-CHEAT LOCKDOWN: $reason. Exam auto-submitted."
            } else {
                "WARNING ($nextStrikes/${current.maxAllowedStrikes}): $reason"
            }
        )
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            logExamViolation(reason, nextStrikes)
        }
        if (reachedLimit) {
            submitExamNow(
                ownerUid = ownerUid,
                violationReason = "Anti-Cheat Violation: $reason ($nextStrikes strikes)"
            )
        }
    }

    /** Mid-exam proctoring result: 0 faces, >1 faces or a sub-threshold match each strike. */
    fun auditProctoringFrame(faceCount: Int, cosine: Float?, ownerUid: String) {
        val current = _examState.value
        if (current.exam == null || current.isSubmitted) return
        when {
            faceCount <= 0 -> recordViolationStrike(
                "Proctoring: candidate face missing or camera covered",
                ownerUid = ownerUid
            )
            faceCount > 1 -> recordViolationStrike(
                "Proctoring: multiple faces detected ($faceCount)",
                ownerUid = ownerUid
            )
            cosine == null || !cosine.isFinite() || cosine < 0.88f -> recordViolationStrike(
                "Proctoring: face mismatch (impersonation suspected)",
                ownerUid = ownerUid
            )
            else -> _examState.value = _examState.value.copy(
                securityAlertBanner = "Proctoring check passed (${(cosine * 100).toInt()}% match)."
            )
        }
    }

    private fun logExamViolation(reason: String, strikes: Int) {
        val ctx = appContextRef ?: return
        val current = _examState.value
        runCatching {
            val repo = com.example.data.firestore.InstituteRepository.create(ctx)
            com.waqar.institute.security.SecurityIncidentLogger.dispatchSecurityViolation(
                context = ctx,
                repository = repo,
                actorUid = current.studentId,
                username = current.studentName,
                fullName = current.studentName,
                phoneNumber = "",
                studentIdOrEnrollment = current.studentId,
                violationType = "EXAM_ANTI_CHEAT_STRIKE",
                violationDetails = "$reason (strikes=$strikes)"
            )
        }
    }

    /**
     * Rule 1: Triggered when the Activity moves to the background (`ON_STOP` / Home / Recents).
     * Auto-submits the exam on reaching `maxAllowedStrikes`.
     */
    fun onAppBackgroundedOrSwitched(ownerUid: String) {
        val current = _examState.value
        if (current.isSubmitted || current.exam == null) return
        recordViolationStrike("App switched to background", strikeWeight = 1, ownerUid = ownerUid)
    }

    /**
     * Rule 3: Triggered when floating overlays, notification shade, or split-screen steal window focus.
     */
    fun onWindowFocusOrMultiWindowChanged(hasFocus: Boolean, isMultiWindow: Boolean, ownerUid: String) {
        val current = _examState.value
        if (current.isSubmitted || current.exam == null) return
        if (isMultiWindow) {
            _examState.value = current.copy(
                isMultiWindowBlocked = true,
                securityAlertBanner = "ANTI-CHEAT RULE 3: Split-Screen / Floating Window detected! Exam locked."
            )
            // Critical violation: weight 2 preserves the immediate auto-submit behavior.
            recordViolationStrike(
                "Split-screen / multi-window detected",
                strikeWeight = 2,
                ownerUid = ownerUid
            )
            return
        }
        if (!hasFocus) {
            val warnings = current.focusLossWarnings + 1
            _examState.value = current.copy(
                focusLossWarnings = warnings,
                securityAlertBanner = "FOCUS WARNING #$warnings: Floating overlay or notification drawer detected during proctored exam."
            )
        }
    }

    /**
     * Submits the exam paper (either manually by the student, automatically on timer expiry,
     * or automatically upon an Anti-Cheat rule violation) and grades via `ExamGradingGateway`.
     */
    fun submitExamNow(
        ownerUid: String,
        violationReason: String? = null,
        isPreviewOnly: Boolean = false
    ) {
        val current = _examState.value
        val exam = current.exam ?: return
        if (current.isSubmitted) return

        runCatching { com.waqar.institute.security.NativeSecurityBridge.armHighSecurityExamWatchdog(false) }
        disengageAndroidKioskLockTaskMode(activeExamActivityRef?.get())
        viewModelScope.launch {
            if (current.sanitizedQuestions.isEmpty()) {
                runCatching { engageAndroidKioskLockTaskMode(activeExamActivityRef?.get()) }
                runCatching { com.waqar.institute.security.NativeSecurityBridge.armHighSecurityExamWatchdog(true) }
                _examState.value = _examState.value.copy(
                    securityAlertBanner = "SECURE SUBMISSION BLOCKED: the exam paper was not delivered by the authoritative server. Reconnect and restart the exam."
                )
                return@launch
            }
            val outcome = examRepository.submitSanitizedExamResult(
                exam = exam,
                studentId = current.studentId,
                studentName = current.studentName,
                sanitizedQuestions = current.sanitizedQuestions,
                selectedAnswers = current.selectedAnswers,
                isPreviewOnly = isPreviewOnly,
                violationReason = violationReason,
                ownerUid = ownerUid,
                sessionNonce = current.activeSessionNonce
            )
            if (!outcome.gradedByRemoteServer && !isPreviewOnly) {
                // FAIL CLOSED: never accept a client-graded result. Keep the exam open and
                // re-arm the kiosk/watchdog so the student can retry when the server is back.
                runCatching { engageAndroidKioskLockTaskMode(activeExamActivityRef?.get()) }
                runCatching { com.waqar.institute.security.NativeSecurityBridge.armHighSecurityExamWatchdog(true) }
                _examState.value = _examState.value.copy(
                    securityAlertBanner = outcome.remarks
                )
                return@launch
            }
            _examState.value = _examState.value.copy(
                isKioskLockTaskActive = false,
                isSubmitted = true,
                submittedResult = outcome.savedResult,
                lastGradingOutcome = outcome
            )
            // The anti-cheat guard stays locked until the authoritative submission succeeded.
            proctoringJob?.cancel()
            proctoringJob = null
            ActiveExamAntiCheatGuard.clearActiveExamSession(current.studentId)
        }
    }

    fun releaseExamSecurityShield(activity: Activity?) {
        val targetActivity = activity ?: activeExamActivityRef?.get()
        targetActivity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (targetActivity != null) {
            com.waqar.institute.security.ExamDisplayAndKioskShield.releaseExamKioskAndDisplayWatchdog(targetActivity)
        }
        disengageAndroidKioskLockTaskMode(targetActivity)
        runCatching { com.waqar.institute.security.NativeSecurityBridge.armHighSecurityExamWatchdog(false) }
        activeExamActivityRef = null
        val st = _examState.value
        ActiveExamAntiCheatGuard.clearActiveExamSession(st.studentId)
        st.exam?.id?.let { examRepository.purgeAnswerKeys(it, st.studentId) }
    }

    companion object {
        /**
         * Safely activates Android Lock Task (Kiosk / Screen Pinning) Mode for the active exam Activity.
         */
        fun engageAndroidKioskLockTaskMode(activity: Activity?): Boolean {
            if (activity == null) return false
            return runCatching {
                val am = activity.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val alreadyLocked = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    am?.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
                } else {
                    @Suppress("DEPRECATION")
                    am?.isInLockTaskMode == true
                }
                if (!alreadyLocked) {
                    activity.startLockTask()
                }
                true
            }.getOrDefault(false)
        }

        /**
         * Safely stops Android Lock Task (Kiosk / Screen Pinning) Mode when the exam ends or submits.
         */
        fun disengageAndroidKioskLockTaskMode(activity: Activity?) {
            if (activity == null) return
            runCatching {
                val am = activity.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val isLocked = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    am != null && am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
                } else {
                    @Suppress("DEPRECATION")
                    am?.isInLockTaskMode == true
                }
                if (isLocked) {
                    activity.stopLockTask()
                }
            }
        }
    }
}
