package com.waqar.institute.enterprise

import com.example.data.firestore.FirestoreOperationException
import com.example.data.firestore.InstituteRepository
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

/**
 * Read-only data access for the Student enterprise hubs.
 *
 * Every student-facing query is owner-scoped (`whereEqualTo("ownerUid", uid)`) and bounded
 * (`limit(50)`, matching `isBoundedListQuery(50)` in `firestore.rules`).
 * Write helpers are Admin/Teacher-only and are enforced by Firestore rules; the Student
 * ViewModel never exposes them.
 */
class EnterprisePortalRepository(
    private val db: FirebaseFirestore = InstituteRepository.getConfiguredFirestore(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    // ---------------------------------------------------------------------
    // Read-only Student queries
    // ---------------------------------------------------------------------

    suspend fun loadOwnedDocuments(uid: String): List<StudentDocumentRecord> =
        queryOwned("studentDocuments", uid) { snap -> StudentDocumentRecord.fromMap(snap.id, snap.data.orEmpty()) }

    suspend fun loadOwnedAcademicRecords(uid: String): List<StudentAcademicRecord> =
        queryOwned("studentAcademicRecords", uid) { snap -> StudentAcademicRecord.fromMap(snap.id, snap.data.orEmpty()) }

    suspend fun loadOwnedServiceRecords(uid: String): List<StudentServiceRecord> =
        queryOwned("studentServiceRecords", uid) { snap -> StudentServiceRecord.fromMap(snap.id, snap.data.orEmpty()) }

    suspend fun loadOwnedInfoRecords(uid: String): List<StudentInfoRecord> =
        queryOwned("studentInfoRecords", uid) { snap -> StudentInfoRecord.fromMap(snap.id, snap.data.orEmpty()) }

    /** Institute-wide calendar is readable by any signed-in member. */
    suspend fun loadAcademicCalendar(): List<AcademicCalendarEvent> {
        return try {
            db.collection(COLLECTION_CALENDAR)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(MAX_PAGE)
                .get()
                .await()
                .documents
                .map { snap -> AcademicCalendarEvent.fromMap(snap.id, snap.data.orEmpty()) }
        } catch (e: Exception) {
            if (InstituteRepository.isOfflineOrNetworkError(e)) {
                emptyList()
            } else {
                handleFirestoreError(e, OperationType.LIST, COLLECTION_CALENDAR, auth)
            }
        }
    }

    private suspend fun <T> queryOwned(
        collection: String,
        uid: String,
        mapper: (DocumentSnapshot) -> T
    ): List<T> {
        require(uid.isNotBlank()) { "Authenticated UID is required." }
        return try {
            db.collection(collection)
                .whereEqualTo("ownerUid", uid)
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
    // Admin/Teacher write paths (Phases 32-36). Firestore rules enforce roles;
    // these are intentionally NOT exposed through the Student ViewModel.
    // ---------------------------------------------------------------------

    suspend fun upsertStudentDocument(record: StudentDocumentRecord): Result<Unit> =
        writeGuarded(COLLECTION_DOCUMENTS, record.id) {
            db.collection(COLLECTION_DOCUMENTS).document(record.id).set(record.toMap()).await()
        }

    suspend fun upsertAcademicRecord(record: StudentAcademicRecord): Result<Unit> =
        writeGuarded(COLLECTION_ACADEMIC, record.id) {
            db.collection(COLLECTION_ACADEMIC).document(record.id).set(record.toMap()).await()
        }

    suspend fun upsertServiceRecord(record: StudentServiceRecord): Result<Unit> =
        writeGuarded(COLLECTION_SERVICES, record.id) {
            db.collection(COLLECTION_SERVICES).document(record.id).set(record.toMap()).await()
        }

    suspend fun upsertInfoRecord(record: StudentInfoRecord): Result<Unit> =
        writeGuarded(COLLECTION_INFO, record.id) {
            db.collection(COLLECTION_INFO).document(record.id).set(record.toMap()).await()
        }

    suspend fun upsertCalendarEvent(event: AcademicCalendarEvent): Result<Unit> =
        writeGuarded(COLLECTION_CALENDAR, event.id) {
            db.collection(COLLECTION_CALENDAR).document(event.id).set(event.toMap()).await()
        }

    private suspend fun writeGuarded(collection: String, documentId: String, block: suspend () -> Unit): Result<Unit> =
        runCatching {
            require(documentId.isNotBlank()) { "Document id is required for $collection." }
            block()
        }.recoverCatching { err ->
            if (err is FirestoreOperationException) throw err
            handleFirestoreError(err, OperationType.WRITE, "$collection/$documentId", auth)
        }

    companion object {
        const val MAX_PAGE: Long = 50L
        const val COLLECTION_DOCUMENTS = "studentDocuments"
        const val COLLECTION_ACADEMIC = "studentAcademicRecords"
        const val COLLECTION_SERVICES = "studentServiceRecords"
        const val COLLECTION_INFO = "studentInfoRecords"
        const val COLLECTION_CALENDAR = "academicCalendarEvents"
    }
}
