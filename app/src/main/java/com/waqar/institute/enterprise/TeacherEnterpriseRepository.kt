package com.waqar.institute.enterprise

import com.example.data.firestore.InstituteRepository
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.security.EnterpriseInputUploadValidator
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Teacher-scoped enterprise data access (functions 1-25).
 *
 * - Reads are strictly `teacherUid == currentUid` and bounded to 50 documents.
 * - Teacher writes force the initial workflow status (never APPROVED/VERIFIED).
 * - Practical/Viva evaluations write real `studentAcademicRecords` documents so the
 *   Student Portal (Phase 31) displays them.
 */
class TeacherEnterpriseRepository(
    private val db: FirebaseFirestore = InstituteRepository.getConfiguredFirestore(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    // ---------------------------------------------------------------------
    // Reads (own teacher records only)
    // ---------------------------------------------------------------------

    suspend fun loadOwnProfileRecords(uid: String): List<TeacherProfileRecord> =
        queryOwned(COLLECTION_PROFILE, uid) { snap -> TeacherProfileRecord.fromMap(snap.id, snap.data.orEmpty()) }

    suspend fun loadOwnAcademicOps(uid: String): List<TeacherAcademicOpRecord> =
        queryOwned(COLLECTION_ACADEMIC_OPS, uid) { snap -> TeacherAcademicOpRecord.fromMap(snap.id, snap.data.orEmpty()) }

    suspend fun loadOwnClassroomOps(uid: String): List<TeacherClassroomOpRecord> =
        queryOwned(COLLECTION_CLASSROOM_OPS, uid) { snap -> TeacherClassroomOpRecord.fromMap(snap.id, snap.data.orEmpty()) }

    suspend fun loadOwnWorkflowOps(uid: String): List<TeacherWorkflowOpRecord> =
        queryOwned(COLLECTION_WORKFLOW_OPS, uid) { snap -> TeacherWorkflowOpRecord.fromMap(snap.id, snap.data.orEmpty()) }

    suspend fun loadOwnPerformanceRecords(uid: String): List<TeacherPerformanceRecord> =
        queryOwned(COLLECTION_PERFORMANCE, uid) { snap -> TeacherPerformanceRecord.fromMap(snap.id, snap.data.orEmpty()) }

    private suspend fun <T> queryOwned(
        collection: String,
        uid: String,
        mapper: (DocumentSnapshot) -> T
    ): List<T> {
        require(uid.isNotBlank()) { "Authenticated teacher UID is required." }
        return try {
            db.collection(collection)
                .whereEqualTo("teacherUid", uid)
                .limit(MAX_PAGE)
                .get()
                .await()
                .documents
                .map(mapper)
        } catch (e: Exception) {
            if (InstituteRepository.isOfflineOrNetworkError(e)) {
                emptyList()
            } else {
                handleFirestoreError(e, OperationType.LIST, collection, auth)
            }
        }
    }

    // ---------------------------------------------------------------------
    // Teacher writes (forced initial status; self-approval impossible)
    // ---------------------------------------------------------------------

    suspend fun createAcademicOp(record: TeacherAcademicOpRecord): Result<String> = writeGuarded {
        val uid = requireUid()
        val forcedStatus = forcedAcademicStatus(record.opType)
        val clean = record.copy(
            id = record.id.ifBlank { newId("tac") },
            teacherUid = uid,
            status = forcedStatus,
            adminRemarks = "",
            createdAt = record.createdAt,
            updatedAt = com.google.firebase.Timestamp.now()
        )
        db.collection(COLLECTION_ACADEMIC_OPS).document(clean.id).set(clean.toMap()).await()
        clean.id
    }

    suspend fun createClassroomOp(record: TeacherClassroomOpRecord): Result<String> = writeGuarded {
        val uid = requireUid()
        val forcedStatus = forcedClassroomStatus(record.opType)
        val clean = record.copy(
            id = record.id.ifBlank { newId("tcr") },
            teacherUid = uid,
            status = forcedStatus,
            adminRemarks = "",
            updatedAt = com.google.firebase.Timestamp.now()
        )
        db.collection(COLLECTION_CLASSROOM_OPS).document(clean.id).set(clean.toMap()).await()
        clean.id
    }

    suspend fun createWorkflowOp(record: TeacherWorkflowOpRecord): Result<String> = writeGuarded {
        val uid = requireUid()
        val forcedStatus = forcedWorkflowStatus(record.opType)
        val clean = record.copy(
            id = record.id.ifBlank { newId("twf") },
            teacherUid = uid,
            status = forcedStatus,
            adminRemarks = "",
            updatedAt = com.google.firebase.Timestamp.now()
        )
        db.collection(COLLECTION_WORKFLOW_OPS).document(clean.id).set(clean.toMap()).await()
        clean.id
    }

    /**
     * Writes a practical evaluation (#15) into `studentAcademicRecords` for an assigned-batch
     * student. The student is validated against [allowedStudentIds] by the ViewModel.
     */
    suspend fun submitPracticalEvaluation(
        student: StudentRecordRef,
        subject: String,
        obtainedScore: Double,
        maxScore: Double,
        remarks: String
    ): Result<String> = writeGuarded {
        writeStudentEvaluation(student, subject, obtainedScore, maxScore, remarks, recordType = "PRACTICAL")
    }

    /** Writes a viva evaluation (#16) into `studentAcademicRecords`. */
    suspend fun submitVivaEvaluation(
        student: StudentRecordRef,
        subject: String,
        obtainedScore: Double,
        maxScore: Double,
        remarks: String
    ): Result<String> = writeGuarded {
        writeStudentEvaluation(student, subject, obtainedScore, maxScore, remarks, recordType = "VIVA")
    }

    private suspend fun writeStudentEvaluation(
        student: StudentRecordRef,
        subject: String,
        obtainedScore: Double,
        maxScore: Double,
        remarks: String,
        recordType: String
    ): String {
        require(maxScore > 0.0) { "Maximum score must be greater than zero." }
        require(obtainedScore.isFinite() && obtainedScore >= 0.0 && obtainedScore <= maxScore) {
            "Obtained score must be between 0 and the maximum score."
        }
        val uid = requireUid()
        val recordId = newId("sar")
        val ownerUid = resolveStudentPortalUid(student.studentId)
        val record = StudentAcademicRecord(
            id = recordId,
            ownerUid = ownerUid,
            studentId = student.studentId,
            subject = sanitize(subject, 80),
            recordType = recordType,
            chapterName = "",
            chapterStatus = "COMPLETED",
            title = "$recordType Evaluation",
            obtainedScore = obtainedScore,
            maxScore = maxScore,
            remarks = sanitize(remarks, 400),
            evaluatedBy = uid,
            evaluatedDateIso = todayIso(),
            recordedAt = com.google.firebase.Timestamp.now()
        )
        db.collection(COLLECTION_STUDENT_ACADEMIC).document(recordId).set(record.toMap()).await()
        return recordId
    }

    /** Best-effort mapping from a student record id to that student's portal auth uid. */
    private suspend fun resolveStudentPortalUid(studentRecordId: String): String {
        return try {
            val snap = db.collection("users")
                .whereEqualTo("linkedEntityId", studentRecordId)
                .limit(1)
                .get()
                .await()
            snap.documents.firstOrNull()?.id ?: studentRecordId
        } catch (e: Exception) {
            if (InstituteRepository.isOfflineOrNetworkError(e)) studentRecordId
            else handleFirestoreError(e, OperationType.LIST, "users", auth)
        }
    }

    private fun requireUid(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw SecurityException("Teacher authentication required.")

    private suspend fun <T> writeGuarded(block: suspend () -> T): Result<T> = runCatching { block() }

    companion object {
        const val MAX_PAGE: Long = 50L
        const val COLLECTION_PROFILE = "teacherProfileRecords"
        const val COLLECTION_ACADEMIC_OPS = "teacherAcademicOps"
        const val COLLECTION_CLASSROOM_OPS = "teacherClassroomOps"
        const val COLLECTION_WORKFLOW_OPS = "teacherWorkflowOps"
        const val COLLECTION_PERFORMANCE = "teacherPerformanceRecords"
        const val COLLECTION_STUDENT_ACADEMIC = "studentAcademicRecords"

        // Mirror the Firestore rule allow-lists: a teacher can never submit a final state.
        val TEACHER_ACADEMIC_STATUSES = setOf("PENDING_APPROVAL", "PENDING_VERIFICATION", "LOGGED", "OPEN", "IN_PROGRESS")
        val TEACHER_CLASSROOM_STATUSES = setOf("REQUESTED", "ISSUED", "RETURNED_LOGGED", "OPEN", "LOGGED", "PENDING_VERIFICATION")
        val TEACHER_WORKFLOW_STATUSES = setOf("PENDING_APPROVAL", "PENDING_VERIFICATION", "OPEN", "ESCALATED", "LOGGED", "ACKNOWLEDGED")

        fun forcedAcademicStatus(opType: String): String = when (opType.uppercase()) {
            "LESSON_PLAN" -> "PENDING_APPROVAL"
            "SUBJECT_COMPLETION" -> "PENDING_VERIFICATION"
            "INTERNAL_MODERATION" -> "PENDING_APPROVAL"
            "SYLLABUS_VERIFICATION" -> "PENDING_APPROVAL"
            "REMEDIAL_FOLLOWUP" -> "LOGGED"
            "INTERVENTION" -> "OPEN"
            else -> "LOGGED" // COVERAGE and any future logging op
        }

        fun forcedClassroomStatus(opType: String): String = when (opType.uppercase()) {
            "CLASSROOM_BOOKING", "LAB_BOOKING", "RESOURCE_REQUEST" -> "REQUESTED"
            "EQUIPMENT_ISSUE" -> "ISSUED"
            "EQUIPMENT_RETURN" -> "RETURNED_LOGGED"
            "STUDENT_CONDUCT", "LAB_UTILIZATION" -> "LOGGED"
            "INVENTORY_CHECK" -> "PENDING_VERIFICATION"
            else -> "OPEN" // MAINTENANCE_REQUEST, INCIDENT
        }

        fun forcedWorkflowStatus(opType: String): String = when (opType.uppercase()) {
            "WORK_REQUEST", "DEPARTMENT_HANDOVER", "SUBSTITUTION_REQUEST" -> "PENDING_APPROVAL"
            "PD_RECORD" -> "PENDING_VERIFICATION"
            "TASK_ESCALATION" -> "ESCALATED"
            "ADMIN_TASK_UPDATE", "MEETING_MINUTES" -> "LOGGED"
            "CIRCULAR_ACK" -> "ACKNOWLEDGED"
            else -> "OPEN" // CALENDAR_CONFLICT, INTERNAL_HELPDESK, GRIEVANCE
        }

        private fun newId(prefix: String): String =
            "${prefix}_${java.util.UUID.randomUUID().toString().replace("-", "").take(14)}"

        private fun todayIso(): String =
            java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())

        private fun sanitize(raw: String, maxLength: Int): String =
            EnterpriseInputUploadValidator.sanitizeGeneralText(raw, maxLength)
    }

    /** Minimal student reference (id + display name) used for evaluation writes. */
    data class StudentRecordRef(
        val studentId: String,
        val studentName: String
    )
}
