package com.waqar.institute.enterprise

import com.example.data.firestore.InstituteRepository
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

/**
 * Admin-scoped enterprise data access (functions 1-30).
 *
 * Reads are Admin-only (Firestore rules grant `isAdmin()` full access to the Phase 31
 * collections) and bounded to 50 documents. Writes are sanitized upstream and enforced
 * server-side by `firestore.rules`.
 */
class AdminEnterpriseRepository(
    private val db: FirebaseFirestore = InstituteRepository.getConfiguredFirestore(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    // ---------------------------------------------------------------------
    // Reads
    // ---------------------------------------------------------------------

    suspend fun loadDocuments(): List<StudentDocumentRecord> =
        queryAll(COLLECTION_DOCUMENTS) { snap -> StudentDocumentRecord.fromMap(snap.id, snap.data.orEmpty()) }

    suspend fun loadServiceRecords(): List<StudentServiceRecord> =
        queryAll(COLLECTION_SERVICES) { snap -> StudentServiceRecord.fromMap(snap.id, snap.data.orEmpty()) }

    suspend fun loadAcademicRecords(): List<StudentAcademicRecord> =
        queryAll(COLLECTION_ACADEMIC) { snap -> StudentAcademicRecord.fromMap(snap.id, snap.data.orEmpty()) }

    suspend fun loadInfoRecords(): List<StudentInfoRecord> =
        queryAll(COLLECTION_INFO) { snap -> StudentInfoRecord.fromMap(snap.id, snap.data.orEmpty()) }

    suspend fun loadTeacherProfileRecords(): List<TeacherProfileRecord> =
        queryAll(COLLECTION_TEACHER_PROFILE) { snap -> TeacherProfileRecord.fromMap(snap.id, snap.data.orEmpty()) }

    suspend fun loadTeacherAcademicOps(): List<TeacherAcademicOpRecord> =
        queryAll(COLLECTION_TEACHER_ACADEMIC) { snap -> TeacherAcademicOpRecord.fromMap(snap.id, snap.data.orEmpty()) }

    suspend fun loadTeacherClassroomOps(): List<TeacherClassroomOpRecord> =
        queryAll(COLLECTION_TEACHER_CLASSROOM) { snap -> TeacherClassroomOpRecord.fromMap(snap.id, snap.data.orEmpty()) }

    suspend fun loadTeacherWorkflowOps(): List<TeacherWorkflowOpRecord> =
        queryAll(COLLECTION_TEACHER_WORKFLOW) { snap -> TeacherWorkflowOpRecord.fromMap(snap.id, snap.data.orEmpty()) }

    suspend fun loadTeacherPerformanceRecords(): List<TeacherPerformanceRecord> =
        queryAll(COLLECTION_TEACHER_PERFORMANCE) { snap -> TeacherPerformanceRecord.fromMap(snap.id, snap.data.orEmpty()) }

    suspend fun loadParentAdminRecords(): List<ParentAdminRecord> =
        queryAll(COLLECTION_PARENT_ADMIN) { snap -> ParentAdminRecord.fromMap(snap.id, snap.data.orEmpty()) }

    suspend fun loadParentServiceRecords(): List<ParentServiceRecord> =
        queryAll(COLLECTION_PARENT_SERVICE) { snap -> ParentServiceRecord.fromMap(snap.id, snap.data.orEmpty()) }

    suspend fun loadInstitutionalAdminRecords(): List<InstitutionalAdminRecord> =
        queryAll(COLLECTION_INSTITUTIONAL) { snap -> InstitutionalAdminRecord.fromMap(snap.id, snap.data.orEmpty()) }

    private suspend fun <T> queryAll(collection: String, mapper: (DocumentSnapshot) -> T): List<T> {
        return try {
            db.collection(collection)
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
    // Writes (Admin-only per firestore.rules)
    // ---------------------------------------------------------------------

    suspend fun upsertDocument(record: StudentDocumentRecord): Result<Unit> = writeGuarded(COLLECTION_DOCUMENTS) {
        require(record.id.isNotBlank()) { "Document id is required." }
        db.collection(COLLECTION_DOCUMENTS).document(record.id).set(record.toMap()).await()
    }

    suspend fun updateDocumentStatus(documentId: String, status: String, remarks: String): Result<Unit> =
        writeGuarded(COLLECTION_DOCUMENTS) {
            require(documentId.isNotBlank()) { "Document id is required." }
            db.collection(COLLECTION_DOCUMENTS).document(documentId).set(
                mapOf(
                    "status" to status,
                    "remarks" to remarks,
                    "updatedAt" to com.google.firebase.Timestamp.now()
                ),
                SetOptions.merge()
            ).await()
        }

    suspend fun upsertServiceRecord(record: StudentServiceRecord): Result<Unit> = writeGuarded(COLLECTION_SERVICES) {
        require(record.id.isNotBlank()) { "Service record id is required." }
        db.collection(COLLECTION_SERVICES).document(record.id).set(record.toMap()).await()
    }

    suspend fun updateServiceStatus(recordId: String, status: String, adminRemarks: String): Result<Unit> =
        writeGuarded(COLLECTION_SERVICES) {
            require(recordId.isNotBlank()) { "Service record id is required." }
            db.collection(COLLECTION_SERVICES).document(recordId).set(
                mapOf(
                    "status" to status,
                    "adminRemarks" to adminRemarks,
                    "updatedAt" to com.google.firebase.Timestamp.now()
                ),
                SetOptions.merge()
            ).await()
        }

    suspend fun upsertInfoRecord(record: StudentInfoRecord): Result<Unit> = writeGuarded(COLLECTION_INFO) {
        require(record.id.isNotBlank()) { "Info record id is required." }
        db.collection(COLLECTION_INFO).document(record.id).set(record.toMap()).await()
    }

    suspend fun updateAcademicVerification(recordId: String, verificationStatus: String): Result<Unit> =
        writeGuarded(COLLECTION_ACADEMIC) {
            require(recordId.isNotBlank()) { "Academic record id is required." }
            db.collection(COLLECTION_ACADEMIC).document(recordId).set(
                mapOf("verificationStatus" to verificationStatus),
                SetOptions.merge()
            ).await()
        }

    suspend fun upsertTeacherProfileRecord(record: TeacherProfileRecord): Result<Unit> =
        writeGuarded(COLLECTION_TEACHER_PROFILE) {
            require(record.id.isNotBlank()) { "Teacher profile record id is required." }
            require(record.teacherUid.isNotBlank()) { "Teacher UID is required." }
            db.collection(COLLECTION_TEACHER_PROFILE).document(record.id).set(record.toMap()).await()
        }

    suspend fun upsertTeacherPerformanceRecord(record: TeacherPerformanceRecord): Result<Unit> =
        writeGuarded(COLLECTION_TEACHER_PERFORMANCE) {
            require(record.id.isNotBlank()) { "Teacher performance record id is required." }
            require(record.teacherUid.isNotBlank()) { "Teacher UID is required." }
            db.collection(COLLECTION_TEACHER_PERFORMANCE).document(record.id).set(record.toMap()).await()
        }

    suspend fun updateTeacherAcademicStatus(recordId: String, status: String, adminRemarks: String): Result<Unit> =
        writeGuarded(COLLECTION_TEACHER_ACADEMIC) {
            require(recordId.isNotBlank()) { "Teacher academic record id is required." }
            db.collection(COLLECTION_TEACHER_ACADEMIC).document(recordId).set(
                mapOf("status" to status, "adminRemarks" to adminRemarks, "updatedAt" to com.google.firebase.Timestamp.now()),
                SetOptions.merge()
            ).await()
        }

    suspend fun updateTeacherClassroomStatus(recordId: String, status: String, adminRemarks: String): Result<Unit> =
        writeGuarded(COLLECTION_TEACHER_CLASSROOM) {
            require(recordId.isNotBlank()) { "Teacher classroom record id is required." }
            db.collection(COLLECTION_TEACHER_CLASSROOM).document(recordId).set(
                mapOf("status" to status, "adminRemarks" to adminRemarks, "updatedAt" to com.google.firebase.Timestamp.now()),
                SetOptions.merge()
            ).await()
        }

    suspend fun updateTeacherWorkflowStatus(recordId: String, status: String, adminRemarks: String): Result<Unit> =
        writeGuarded(COLLECTION_TEACHER_WORKFLOW) {
            require(recordId.isNotBlank()) { "Teacher workflow record id is required." }
            db.collection(COLLECTION_TEACHER_WORKFLOW).document(recordId).set(
                mapOf("status" to status, "adminRemarks" to adminRemarks, "updatedAt" to com.google.firebase.Timestamp.now()),
                SetOptions.merge()
            ).await()
        }

    suspend fun upsertParentAdminRecord(record: ParentAdminRecord): Result<Unit> =
        writeGuarded(COLLECTION_PARENT_ADMIN) {
            require(record.id.isNotBlank()) { "Parent admin record id is required." }
            require(record.parentUid.isNotBlank()) { "Parent UID is required." }
            db.collection(COLLECTION_PARENT_ADMIN).document(record.id).set(record.toMap()).await()
        }

    suspend fun upsertParentServiceRecord(record: ParentServiceRecord): Result<Unit> =
        writeGuarded(COLLECTION_PARENT_SERVICE) {
            require(record.id.isNotBlank()) { "Parent service record id is required." }
            require(record.parentUid.isNotBlank()) { "Parent UID is required." }
            db.collection(COLLECTION_PARENT_SERVICE).document(record.id).set(record.toMap()).await()
        }

    suspend fun updateParentServiceStatus(recordId: String, status: String, adminRemarks: String): Result<Unit> =
        writeGuarded(COLLECTION_PARENT_SERVICE) {
            require(recordId.isNotBlank()) { "Parent service record id is required." }
            db.collection(COLLECTION_PARENT_SERVICE).document(recordId).set(
                mapOf("status" to status, "adminRemarks" to adminRemarks, "updatedAt" to com.google.firebase.Timestamp.now()),
                SetOptions.merge()
            ).await()
        }

    suspend fun upsertInstitutionalAdminRecord(record: InstitutionalAdminRecord): Result<Unit> =
        writeGuarded(COLLECTION_INSTITUTIONAL) {
            require(record.id.isNotBlank()) { "Institutional record id is required." }
            db.collection(COLLECTION_INSTITUTIONAL).document(record.id).set(record.toMap()).await()
        }

    suspend fun upsertCalendarEvent(event: AcademicCalendarEvent): Result<Unit> =
        writeGuarded(COLLECTION_CALENDAR) {
            require(event.id.isNotBlank()) { "Calendar event id is required." }
            db.collection(COLLECTION_CALENDAR).document(event.id).set(event.toMap()).await()
        }

    private fun requireUid(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw SecurityException("Admin authentication required.")

    /**
     * Maps a student record id to that student's portal auth uid so Admin-written records appear
     * in the student's own (ownerUid-scoped) portal lists.
     */
    suspend fun resolveStudentPortalUid(studentRecordId: String): String {
        if (studentRecordId.isBlank()) return ""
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

    private suspend fun writeGuarded(collection: String, block: suspend () -> Unit): Result<Unit> =
        runCatching {
            requireUid()
            block()
        }.recoverCatching { err ->
            handleFirestoreError(err, OperationType.WRITE, collection, auth)
        }

    companion object {
        const val MAX_PAGE: Long = 50L
        const val COLLECTION_DOCUMENTS = "studentDocuments"
        const val COLLECTION_SERVICES = "studentServiceRecords"
        const val COLLECTION_ACADEMIC = "studentAcademicRecords"
        const val COLLECTION_INFO = "studentInfoRecords"
        const val COLLECTION_TEACHER_PROFILE = "teacherProfileRecords"
        const val COLLECTION_TEACHER_ACADEMIC = "teacherAcademicOps"
        const val COLLECTION_TEACHER_CLASSROOM = "teacherClassroomOps"
        const val COLLECTION_TEACHER_WORKFLOW = "teacherWorkflowOps"
        const val COLLECTION_TEACHER_PERFORMANCE = "teacherPerformanceRecords"
        const val COLLECTION_PARENT_ADMIN = "parentAdminRecords"
        const val COLLECTION_PARENT_SERVICE = "parentServiceRecords"
        const val COLLECTION_INSTITUTIONAL = "institutionalAdminRecords"
        const val COLLECTION_CALENDAR = "academicCalendarEvents"

        fun newRecordId(prefix: String): String =
            "${prefix}_${java.util.UUID.randomUUID().toString().replace("-", "").take(14)}"
    }
}
