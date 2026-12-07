package com.waqar.institute.enterprise

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.PortalRole
import com.example.security.EnterpriseInputUploadValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Collections
import java.util.WeakHashMap

data class AdminEnterpriseUiState(
    val isLoading: Boolean = false,
    val uid: String = "",
    val role: PortalRole = PortalRole.ADMIN,
    val documents: List<StudentDocumentRecord> = emptyList(),
    val serviceRecords: List<StudentServiceRecord> = emptyList(),
    val academicRecords: List<StudentAcademicRecord> = emptyList(),
    val infoRecords: List<StudentInfoRecord> = emptyList(),
    val teacherProfileRecords: List<TeacherProfileRecord> = emptyList(),
    val teacherAcademicOps: List<TeacherAcademicOpRecord> = emptyList(),
    val teacherClassroomOps: List<TeacherClassroomOpRecord> = emptyList(),
    val teacherWorkflowOps: List<TeacherWorkflowOpRecord> = emptyList(),
    val teacherPerformanceRecords: List<TeacherPerformanceRecord> = emptyList(),
    val parentAdminRecords: List<ParentAdminRecord> = emptyList(),
    val parentServiceRecords: List<ParentServiceRecord> = emptyList(),
    val institutionalAdminRecords: List<InstitutionalAdminRecord> = emptyList(),
    val statusMessage: String? = null
)

/**
 * Admin Portal Part 1 state holder (functions 1-30).
 *
 * Every read and write requires the Admin role. Writes sanitize free-text through
 * [EnterpriseInputUploadValidator]; Firestore rules remain the server authority.
 */
class AdminEnterpriseViewModel : ViewModel() {

    private val repository = AdminEnterpriseRepository()

    private val _uiState = MutableStateFlow(AdminEnterpriseUiState())
    val uiState: StateFlow<AdminEnterpriseUiState> = _uiState.asStateFlow()

    private var loaderJob: Job? = null

    init {
        registerInstance(this)
    }

    fun isAdmin(role: PortalRole): Boolean = role == PortalRole.ADMIN

    fun requireAdmin(role: PortalRole) {
        require(isAdmin(role)) { "Admin role required." }
    }

    fun bind(uid: String, role: PortalRole) {
        if (uid.isBlank() || !isAdmin(role)) {
            clearAll()
            return
        }
        _uiState.update { it.copy(uid = uid, role = role) }
        loadAll()
    }

    fun loadAll() {
        val uid = _uiState.value.uid
        if (uid.isBlank()) return
        loaderJob?.cancel()
        loaderJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, statusMessage = null) }
            withContext(Dispatchers.IO) {
                val docs = repository.loadDocuments()
                val services = repository.loadServiceRecords()
                val academic = repository.loadAcademicRecords()
                val info = repository.loadInfoRecords()
                val teacherProfile = repository.loadTeacherProfileRecords()
                val teacherAcademic = repository.loadTeacherAcademicOps()
                val teacherClassroom = repository.loadTeacherClassroomOps()
                val teacherWorkflow = repository.loadTeacherWorkflowOps()
                val teacherPerformance = repository.loadTeacherPerformanceRecords()
                val parentAdmin = repository.loadParentAdminRecords()
                val parentService = repository.loadParentServiceRecords()
                val institutional = repository.loadInstitutionalAdminRecords()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        documents = docs,
                        serviceRecords = services,
                        academicRecords = academic,
                        infoRecords = info,
                        teacherProfileRecords = teacherProfile,
                        teacherAcademicOps = teacherAcademic,
                        teacherClassroomOps = teacherClassroom,
                        teacherWorkflowOps = teacherWorkflow,
                        teacherPerformanceRecords = teacherPerformance,
                        parentAdminRecords = parentAdmin,
                        parentServiceRecords = parentService,
                        institutionalAdminRecords = institutional
                    )
                }
            }
        }
    }

    fun postStatus(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    private fun sanitize(raw: String, maxLength: Int): String =
        EnterpriseInputUploadValidator.sanitizeGeneralText(raw, maxLength)

    private fun runAdminWrite(label: String, block: suspend () -> Result<Unit>) {
        if (!isAdmin(_uiState.value.role)) {
            postStatus("Admin role required.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val res = block()
            withContext(Dispatchers.Main.immediate) {
                res.onSuccess {
                    postStatus("$label saved.")
                    loadAll()
                }.onFailure { postStatus("$label failed: ${it.localizedMessage ?: "unknown error"}") }
            }
        }
    }

    // ------------------------------------------------------------------
    // A01: Student Profile & Records (1-10)
    // ------------------------------------------------------------------

    fun saveDocument(studentId: String, documentType: String, documentNumber: String, issueIso: String, expiryIso: String, remarks: String) {
        runAdminWrite("Student document") {
            val owner = repository.resolveStudentPortalUid(studentId)
            repository.upsertDocument(
                StudentDocumentRecord(
                    id = AdminEnterpriseRepository.newRecordId("doc"),
                    ownerUid = owner,
                    studentId = studentId,
                    documentType = sanitize(documentType, 60),
                    documentNumber = sanitize(documentNumber, 80),
                    issueDateIso = sanitize(issueIso, 25),
                    expiryDateIso = sanitize(expiryIso, 25),
                    status = "PENDING",
                    remarks = sanitize(remarks, 300)
                )
            )
        }
    }

    fun verifyDocument(documentId: String, verified: Boolean, remarks: String) {
        runAdminWrite("Document verification") {
            repository.updateDocumentStatus(
                documentId = documentId,
                status = if (verified) "VERIFIED" else "REJECTED",
                remarks = sanitize(remarks, 300)
            )
        }
    }

    fun renewIdCard(studentId: String, issueIso: String, expiryIso: String) {
        runAdminWrite("ID card renewal") {
            val owner = repository.resolveStudentPortalUid(studentId)
            repository.upsertDocument(
                StudentDocumentRecord(
                    id = AdminEnterpriseRepository.newRecordId("idc"),
                    ownerUid = owner,
                    studentId = studentId,
                    documentType = "ID_CARD",
                    documentNumber = "WCI-ID-${System.currentTimeMillis() % 1_000_000}",
                    issueDateIso = sanitize(issueIso, 25),
                    expiryDateIso = sanitize(expiryIso, 25),
                    status = "VERIFIED",
                    remarks = "Renewed by Admin"
                )
            )
        }
    }

    fun approveProfileChange(recordId: String, approve: Boolean, remarks: String) =
        updateServiceRequest(recordId, if (approve) "APPROVED" else "REJECTED", remarks)

    fun applyInfoCorrection(studentId: String, fieldName: String, correctedValue: String, remarks: String) {
        runAdminWrite("Personal information correction") {
            val owner = repository.resolveStudentPortalUid(studentId)
            repository.upsertInfoRecord(
                StudentInfoRecord(
                    id = AdminEnterpriseRepository.newRecordId("cor"),
                    ownerUid = owner,
                    studentId = studentId,
                    infoType = "INFO_CORRECTION",
                    title = "Corrected ${sanitize(fieldName, 40)}",
                    description = "${sanitize(correctedValue, 200)}${if (remarks.isBlank()) "" else " • ${sanitize(remarks, 200)}"}",
                    status = "COMPLETED"
                )
            )
        }
    }

    fun approveIdReissue(recordId: String, approve: Boolean, remarks: String) =
        updateServiceRequest(recordId, if (approve) "APPROVED" else "REJECTED", remarks)

    fun recordEmergencyContact(studentId: String, contactName: String, contactPhone: String, relation: String) {
        runAdminWrite("Emergency contact") {
            val owner = repository.resolveStudentPortalUid(studentId)
            repository.upsertInfoRecord(
                StudentInfoRecord(
                    id = AdminEnterpriseRepository.newRecordId("emg"),
                    ownerUid = owner,
                    studentId = studentId,
                    infoType = "EMERGENCY_CONTACT",
                    title = sanitize(contactName, 80),
                    description = "${sanitize(contactPhone, 30)} • ${sanitize(relation, 40)}",
                    status = "VERIFIED"
                )
            )
        }
    }

    // ------------------------------------------------------------------
    // A02: Student Requests & Approvals (11-20)
    // ------------------------------------------------------------------

    fun createServiceRequest(serviceType: String, studentId: String, studentName: String) {
        runAdminWrite("Service request") {
            val owner = repository.resolveStudentPortalUid(studentId)
            repository.upsertServiceRecord(
                StudentServiceRecord(
                    id = AdminEnterpriseRepository.newRecordId("svc"),
                    ownerUid = owner,
                    studentId = studentId,
                    serviceType = sanitize(serviceType, 60).uppercase(),
                    status = "OPEN",
                    adminRemarks = "Created by Admin for ${sanitize(studentName, 80)}"
                )
            )
        }
    }

    fun updateServiceRequest(recordId: String, status: String, remarks: String) {
        val allowed = setOf("OPEN", "IN_REVIEW", "APPROVED", "REJECTED", "COMPLETED")
        val cleanStatus = status.uppercase()
        if (cleanStatus !in allowed) {
            postStatus("Invalid service status.")
            return
        }
        runAdminWrite("Service request update") {
            repository.updateServiceStatus(recordId, cleanStatus, sanitize(remarks, 300))
        }
    }

    // ------------------------------------------------------------------
    // A03: Student Academic Administration (21-30)
    // ------------------------------------------------------------------

    fun verifyEligibility(studentId: String, eligible: Boolean, reasons: List<String>) {
        runAdminWrite("Eligibility verification") {
            val owner = repository.resolveStudentPortalUid(studentId)
            repository.upsertInfoRecord(
                StudentInfoRecord(
                    id = AdminEnterpriseRepository.newRecordId("elg"),
                    ownerUid = owner,
                    studentId = studentId,
                    infoType = "ELIGIBILITY_VERIFICATION",
                    title = if (eligible) "Eligible" else "Not Eligible",
                    description = reasons.joinToString("; ").take(300),
                    status = "VERIFIED"
                )
            )
        }
    }

    fun recordCourseCompletion(studentId: String, completionPercent: Int) {
        runAdminWrite("Course completion") {
            val owner = repository.resolveStudentPortalUid(studentId)
            repository.upsertInfoRecord(
                StudentInfoRecord(
                    id = AdminEnterpriseRepository.newRecordId("cmp"),
                    ownerUid = owner,
                    studentId = studentId,
                    infoType = "COURSE_COMPLETION",
                    title = "Course Completion Verified",
                    description = "Admin verified $completionPercent% completion",
                    status = "COMPLETED",
                    progressPercent = completionPercent.coerceIn(0, 100)
                )
            )
        }
    }

    fun managePendingRequirement(studentId: String, title: String, resolved: Boolean) {
        runAdminWrite("Pending requirement") {
            val owner = repository.resolveStudentPortalUid(studentId)
            repository.upsertInfoRecord(
                StudentInfoRecord(
                    id = AdminEnterpriseRepository.newRecordId("req"),
                    ownerUid = owner,
                    studentId = studentId,
                    infoType = "PENDING_REQUIREMENT",
                    title = sanitize(title, 100),
                    status = if (resolved) "RESOLVED" else "OPEN",
                    progressPercent = if (resolved) 100 else 0
                )
            )
        }
    }

    fun verifyAcademicRecord(recordId: String, verified: Boolean) {
        runAdminWrite("Academic record verification") {
            repository.updateAcademicVerification(recordId, if (verified) "VERIFIED" else "REJECTED")
        }
    }

    fun approveDataCorrection(recordId: String, approve: Boolean, remarks: String) =
        updateServiceRequest(recordId, if (approve) "APPROVED" else "REJECTED", remarks)

    fun verifyAchievement(studentId: String, title: String, description: String, isRecognition: Boolean) {
        runAdminWrite("Achievement verification") {
            val owner = repository.resolveStudentPortalUid(studentId)
            repository.upsertInfoRecord(
                StudentInfoRecord(
                    id = AdminEnterpriseRepository.newRecordId("ach"),
                    ownerUid = owner,
                    studentId = studentId,
                    infoType = if (isRecognition) "RECOGNITION" else "ACHIEVEMENT",
                    title = sanitize(title, 100),
                    description = sanitize(description, 240),
                    status = "VERIFIED",
                    isPublicRecognition = isRecognition
                )
            )
        }
    }

    fun approveExitClearance(studentId: String, approved: Boolean, remarks: String) {
        runAdminWrite("Exit clearance") {
            val owner = repository.resolveStudentPortalUid(studentId)
            repository.upsertInfoRecord(
                StudentInfoRecord(
                    id = AdminEnterpriseRepository.newRecordId("ext"),
                    ownerUid = owner,
                    studentId = studentId,
                    infoType = "EXIT_CLEARANCE",
                    title = if (approved) "Exit Clearance Approved" else "Exit Clearance Rejected",
                    description = sanitize(remarks, 240),
                    status = if (approved) "APPROVED" else "REJECTED"
                )
            )
        }
    }

    // ------------------------------------------------------------------
    // A04: Teacher Administration (31-40)
    // ------------------------------------------------------------------

    fun saveTeacherProfileRecord(
        teacherUid: String,
        recordType: String,
        title: String,
        organization: String = "",
        documentNumber: String = "",
        startDateIso: String = "",
        endDateIso: String = "",
        verificationStatus: String = "PENDING"
    ) {
        if (teacherUid.isBlank()) {
            postStatus("Select a teacher first.")
            return
        }
        val allowedStatus = setOf("PENDING", "VERIFIED", "REJECTED")
        val cleanStatus = verificationStatus.uppercase().let { if (it in allowedStatus) it else "PENDING" }
        runAdminWrite("Teacher ${recordType.lowercase()} record") {
            repository.upsertTeacherProfileRecord(
                TeacherProfileRecord(
                    id = AdminEnterpriseRepository.newRecordId("tpr"),
                    teacherUid = teacherUid,
                    recordType = recordType.uppercase(),
                    title = sanitize(title, 120),
                    organization = sanitize(organization, 120),
                    documentNumber = sanitize(documentNumber, 80),
                    startDateIso = sanitize(startDateIso, 25),
                    endDateIso = sanitize(endDateIso, 25),
                    verificationStatus = cleanStatus
                )
            )
        }
    }

    fun approveTeacherWorkflowRecord(recordId: String, approve: Boolean, remarks: String) {
        runAdminWrite("Teacher workflow decision") {
            repository.updateTeacherWorkflowStatus(
                recordId,
                if (approve) "APPROVED" else "REJECTED",
                sanitize(remarks, 300)
            )
        }
    }

    fun saveTeacherExitClearance(teacherUid: String, teacherName: String, cleared: Boolean, remarks: String) {
        if (teacherUid.isBlank()) {
            postStatus("Select a teacher first.")
            return
        }
        runAdminWrite("Teacher exit clearance") {
            repository.upsertTeacherPerformanceRecord(
                TeacherPerformanceRecord(
                    id = AdminEnterpriseRepository.newRecordId("tex"),
                    teacherUid = teacherUid,
                    recordType = "EXIT_CLEARANCE",
                    title = if (cleared) "Exit Clearance Cleared" else "Exit Clearance On Hold",
                    summary = "${sanitize(remarks, 200)} • ${sanitize(teacherName, 80)}",
                    status = if (cleared) "CLEARED" else "HOLD",
                    periodLabel = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US).format(java.util.Date())
                )
            )
        }
    }

    // ------------------------------------------------------------------
    // A05: Academic & Classroom Control (41-50)
    // ------------------------------------------------------------------

    fun decideTeacherAcademicRecord(recordId: String, approve: Boolean, remarks: String, verified: Boolean = false) {
        val status = when {
            approve && verified -> "VERIFIED"
            approve -> "APPROVED"
            else -> "REJECTED"
        }
        runAdminWrite("Teacher academic decision") {
            repository.updateTeacherAcademicStatus(recordId, status, sanitize(remarks, 300))
        }
    }

    fun decideTeacherClassroomRecord(recordId: String, status: String, remarks: String) {
        val allowed = setOf(
            "ALLOCATED", "REJECTED", "VERIFIED", "RESOLVED", "INVESTIGATING", "DISCREPANCY_FLAGGED"
        )
        val clean = status.uppercase()
        if (clean !in allowed) {
            postStatus("Invalid classroom decision.")
            return
        }
        runAdminWrite("Teacher classroom decision") {
            repository.updateTeacherClassroomStatus(recordId, clean, sanitize(remarks, 300))
        }
    }

    // ------------------------------------------------------------------
    // A06: Parent & Guardian Administration (51-60)
    // ------------------------------------------------------------------

    fun saveParentAdminRecord(
        parentUid: String,
        parentName: String,
        studentId: String = "",
        studentName: String = "",
        recordType: String,
        title: String,
        relationship: String = "",
        status: String = "PENDING",
        canViewAttendance: Boolean = false,
        canViewFees: Boolean = false,
        canViewExams: Boolean = false,
        canReceiveAlerts: Boolean = false,
        remarks: String = ""
    ) {
        if (parentUid.isBlank()) {
            postStatus("Parent UID is required.")
            return
        }
        runAdminWrite("Guardian ${recordType.lowercase()}") {
            repository.upsertParentAdminRecord(
                ParentAdminRecord(
                    id = AdminEnterpriseRepository.newRecordId("par"),
                    parentUid = parentUid,
                    parentName = sanitize(parentName, 80),
                    studentId = studentId,
                    studentName = sanitize(studentName, 80),
                    recordType = recordType.uppercase(),
                    title = sanitize(title, 120),
                    relationship = sanitize(relationship, 40),
                    status = status.uppercase(),
                    canViewAttendance = canViewAttendance,
                    canViewFees = canViewFees,
                    canViewExams = canViewExams,
                    canReceiveAlerts = canReceiveAlerts,
                    remarks = sanitize(remarks, 300)
                )
            )
        }
    }

    // ------------------------------------------------------------------
    // A07: Parent Requests & Communication (61-70)
    // ------------------------------------------------------------------

    fun createParentServiceRecord(parentUid: String, parentName: String, studentId: String, serviceType: String) {
        if (parentUid.isBlank()) {
            postStatus("Parent UID is required.")
            return
        }
        runAdminWrite("Parent service record") {
            repository.upsertParentServiceRecord(
                ParentServiceRecord(
                    id = AdminEnterpriseRepository.newRecordId("psv"),
                    parentUid = parentUid,
                    parentName = sanitize(parentName, 80),
                    studentId = studentId,
                    serviceType = sanitize(serviceType, 60).uppercase(),
                    status = "OPEN",
                    adminRemarks = "Created by Admin"
                )
            )
        }
    }

    fun updateParentServiceStatus(recordId: String, status: String, remarks: String) {
        val allowed = setOf("OPEN", "IN_REVIEW", "APPROVED", "RESOLVED", "REJECTED")
        val clean = status.uppercase()
        if (clean !in allowed) {
            postStatus("Invalid parent service status.")
            return
        }
        runAdminWrite("Parent service update") {
            repository.updateParentServiceStatus(recordId, clean, sanitize(remarks, 300))
        }
    }

    // ------------------------------------------------------------------
    // A08: Institutional Administration (71-80)
    // ------------------------------------------------------------------

    fun updateTeacherWorkflowDecision(recordId: String, status: String, remarks: String) {
        val allowed = setOf("IN_REVIEW", "RESOLVED", "REJECTED", "APPROVED")
        val clean = status.uppercase()
        if (clean !in allowed) {
            postStatus("Invalid workflow status.")
            return
        }
        runAdminWrite("Workflow decision") {
            repository.updateTeacherWorkflowStatus(recordId, clean, sanitize(remarks, 300))
        }
    }

    fun publishAcademicCalendarEvent(
        title: String,
        eventType: String,
        startDateIso: String,
        endDateIso: String,
        description: String
    ) {
        runAdminWrite("Academic calendar event") {
            repository.upsertCalendarEvent(
                AcademicCalendarEvent(
                    id = AdminEnterpriseRepository.newRecordId("cal"),
                    title = sanitize(title, 120),
                    eventType = sanitize(eventType, 30).uppercase().ifBlank { "EVENT" },
                    startDateIso = sanitize(startDateIso, 25),
                    endDateIso = sanitize(endDateIso, 25),
                    description = sanitize(description, 300),
                    audience = "ALL"
                )
            )
        }
    }

    fun publishInstitutionalCircular(title: String, description: String, audience: String = "STAFF") {
        runAdminWrite("Institutional circular") {
            repository.upsertInstitutionalAdminRecord(
                InstitutionalAdminRecord(
                    id = AdminEnterpriseRepository.newRecordId("ins"),
                    recordType = "DEPARTMENT_CIRCULAR",
                    title = sanitize(title, 120),
                    description = sanitize(description, 400),
                    audience = sanitize(audience, 30).uppercase().ifBlank { "STAFF" },
                    publishedByUid = _uiState.value.uid
                )
            )
        }
    }

    fun clearAll() {
        loaderJob?.cancel()
        loaderJob = null
        _uiState.value = AdminEnterpriseUiState()
    }

    override fun onCleared() {
        clearAll()
        unregisterInstance(this)
        super.onCleared()
    }

    companion object {
        private val activeInstances: MutableSet<AdminEnterpriseViewModel> =
            Collections.synchronizedSet(Collections.newSetFromMap(WeakHashMap()))

        internal fun registerInstance(vm: AdminEnterpriseViewModel) {
            activeInstances.add(vm)
        }

        internal fun unregisterInstance(vm: AdminEnterpriseViewModel) {
            activeInstances.remove(vm)
        }

        /** Clears cached Admin data for every live instance; wired into sign-out. */
        fun clearAll() {
            val snapshot = synchronized(activeInstances) { activeInstances.toList() }
            snapshot.forEach { it.clearAll() }
        }
    }
}
