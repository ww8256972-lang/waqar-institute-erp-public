package com.waqar.institute.enterprise

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.PortalRole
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

data class TeacherEnterpriseUiState(
    val isLoading: Boolean = false,
    val uid: String = "",
    val role: PortalRole = PortalRole.TEACHER,
    val profileRecords: List<TeacherProfileRecord> = emptyList(),
    val academicOps: List<TeacherAcademicOpRecord> = emptyList(),
    val classroomOps: List<TeacherClassroomOpRecord> = emptyList(),
    val workflowOps: List<TeacherWorkflowOpRecord> = emptyList(),
    val performanceRecords: List<TeacherPerformanceRecord> = emptyList(),
    val statusMessage: String? = null
)

/**
 * Teacher Portal Part 1 state holder (functions 1-25).
 *
 * - Teacher/Admin role required for every action.
 * - Practical/Viva evaluations are restricted to the assigned-batch student set supplied
 *   by the caller (already scoped by `TeacherScopeMatcher` in `InstituteViewModel`).
 * - Initial workflow statuses are forced; a teacher can never self-approve.
 */
class TeacherEnterpriseViewModel : ViewModel() {

    private val repository = TeacherEnterpriseRepository()

    private val _uiState = MutableStateFlow(TeacherEnterpriseUiState())
    val uiState: StateFlow<TeacherEnterpriseUiState> = _uiState.asStateFlow()

    private var loaderJob: Job? = null

    init {
        registerInstance(this)
    }

    fun isTeacherOrAdmin(role: PortalRole): Boolean =
        role == PortalRole.TEACHER || role == PortalRole.ADMIN

    fun requireTeacherOrAdmin(role: PortalRole) {
        require(isTeacherOrAdmin(role)) { "Teacher or Admin role required." }
    }

    fun bind(uid: String, role: PortalRole) {
        if (uid.isBlank() || !isTeacherOrAdmin(role)) {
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
                val profile = repository.loadOwnProfileRecords(uid)
                val academic = repository.loadOwnAcademicOps(uid)
                val classroom = repository.loadOwnClassroomOps(uid)
                val workflow = repository.loadOwnWorkflowOps(uid)
                val performance = repository.loadOwnPerformanceRecords(uid)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        profileRecords = profile,
                        academicOps = academic,
                        classroomOps = classroom,
                        workflowOps = workflow,
                        performanceRecords = performance
                    )
                }
            }
        }
    }

    fun postStatus(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    // ------------------------------------------------------------------
    // Academic management (functions 11, 12, 14, 17, 18, 19, 20)
    // ------------------------------------------------------------------

    fun submitLessonPlan(batchId: String, batchName: String, subject: String, topic: String, dateIso: String, notes: String) =
        submitAcademicOp("LESSON_PLAN", batchId, batchName, subject, "", topic, dateIso, 0.0, "", "", notes)

    fun logTeachingCoverage(batchId: String, batchName: String, subject: String, chapterName: String, hours: String, dateIso: String) {
        val parsedHours = hours.toDoubleOrNull()
        if (parsedHours == null || !parsedHours.isFinite() || parsedHours <= 0.0) {
            postStatus("Enter valid teaching hours (greater than 0).")
            return
        }
        submitAcademicOp("COVERAGE", batchId, batchName, subject, chapterName, "", dateIso, parsedHours, "", "", "")
    }

    fun submitSubjectCompletion(batchId: String, batchName: String, subject: String, notes: String) =
        submitAcademicOp("SUBJECT_COMPLETION", batchId, batchName, subject, "", "", todayIso(), 0.0, "", "", notes)

    fun submitInternalModeration(batchId: String, batchName: String, subject: String, notes: String) =
        submitAcademicOp("INTERNAL_MODERATION", batchId, batchName, subject, "", "", todayIso(), 0.0, "", "", notes)

    fun logRemedialFollowUp(batchId: String, batchName: String, studentId: String, studentName: String, notes: String) =
        submitAcademicOp("REMEDIAL_FOLLOWUP", batchId, batchName, "", "", "", todayIso(), 0.0, studentId, studentName, notes)

    fun logIntervention(batchId: String, batchName: String, studentId: String, studentName: String, notes: String) =
        submitAcademicOp("INTERVENTION", batchId, batchName, "", "", "", todayIso(), 0.0, studentId, studentName, notes)

    fun submitSyllabusVerification(batchId: String, batchName: String, subject: String, notes: String) =
        submitAcademicOp("SYLLABUS_VERIFICATION", batchId, batchName, subject, "", "", todayIso(), 0.0, "", "", notes)

    private fun submitAcademicOp(
        opType: String,
        batchId: String,
        batchName: String,
        subject: String,
        chapterName: String,
        topic: String,
        dateIso: String,
        hours: Double,
        studentId: String,
        studentName: String,
        notes: String
    ) {
        if (!isTeacherOrAdmin(_uiState.value.role)) {
            postStatus("Teacher role required.")
            return
        }
        if (batchId.isBlank()) {
            postStatus("Select one of your assigned batches first.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val record = TeacherAcademicOpRecord(
                teacherUid = _uiState.value.uid,
                opType = opType,
                batchId = batchId,
                batchName = batchName,
                subject = subject,
                chapterName = chapterName,
                topic = topic,
                dateIso = dateIso.ifBlank { todayIso() },
                hours = hours,
                studentId = studentId,
                studentName = studentName,
                notes = notes,
                status = TeacherEnterpriseRepository.forcedAcademicStatus(opType)
            )
            val res = repository.createAcademicOp(record)
            withContext(Dispatchers.Main.immediate) {
                res.onSuccess {
                    postStatus("$opType submitted (${TeacherEnterpriseRepository.forcedAcademicStatus(opType)}).")
                    loadAll()
                }.onFailure { postStatus("Submission failed: ${it.localizedMessage ?: "unknown error"}") }
            }
        }
    }

    // ------------------------------------------------------------------
    // Practical / Viva evaluations (functions 15, 16) -> studentAcademicRecords
    // ------------------------------------------------------------------

    fun submitPracticalEvaluation(
        studentId: String,
        studentName: String,
        allowedStudentIds: Set<String>,
        subject: String,
        obtainedScore: String,
        maxScore: String,
        remarks: String
    ) = submitStudentEvaluation(studentId, studentName, allowedStudentIds, subject, obtainedScore, maxScore, remarks, isPractical = true)

    fun submitVivaEvaluation(
        studentId: String,
        studentName: String,
        allowedStudentIds: Set<String>,
        subject: String,
        obtainedScore: String,
        maxScore: String,
        remarks: String
    ) = submitStudentEvaluation(studentId, studentName, allowedStudentIds, subject, obtainedScore, maxScore, remarks, isPractical = false)

    private fun submitStudentEvaluation(
        studentId: String,
        studentName: String,
        allowedStudentIds: Set<String>,
        subject: String,
        obtainedScore: String,
        maxScore: String,
        remarks: String,
        isPractical: Boolean
    ) {
        if (!isTeacherOrAdmin(_uiState.value.role)) {
            postStatus("Teacher role required.")
            return
        }
        if (studentId.isBlank() || studentId !in allowedStudentIds) {
            postStatus("Selected student is not in your assigned batches.")
            return
        }
        val obtained = obtainedScore.toDoubleOrNull()
        val max = maxScore.toDoubleOrNull()
        if (obtained == null || max == null || !max.isFinite() || max <= 0.0 || obtained < 0.0 || obtained > max) {
            postStatus("Enter a valid score between 0 and the maximum.")
            return
        }
        if (subject.isBlank()) {
            postStatus("Subject is required.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val student = TeacherEnterpriseRepository.StudentRecordRef(studentId, studentName)
            val res = if (isPractical) {
                repository.submitPracticalEvaluation(student, subject, obtained, max, remarks)
            } else {
                repository.submitVivaEvaluation(student, subject, obtained, max, remarks)
            }
            withContext(Dispatchers.Main.immediate) {
                res.onSuccess {
                    postStatus("${if (isPractical) "Practical" else "Viva"} evaluation saved to the Student Portal.")
                }.onFailure { postStatus("Evaluation failed: ${it.localizedMessage ?: "unknown error"}") }
            }
        }
    }

    // ------------------------------------------------------------------
    // Classroom & Lab Part A (functions 21-25)
    // ------------------------------------------------------------------

    fun requestClassroomBooking(room: String, dateIso: String, timeSlot: String, purpose: String) =
        submitClassroomOp(
            TeacherClassroomOpRecord(
                opType = "CLASSROOM_BOOKING",
                roomOrLabName = room,
                dateIso = dateIso,
                timeSlot = timeSlot,
                purpose = purpose
            )
        )

    fun requestLabBooking(labName: String, pcCount: String, dateIso: String, timeSlot: String) {
        val pcs = pcCount.toIntOrNull()
        if (pcs == null || pcs <= 0) {
            postStatus("Enter a valid PC count.")
            return
        }
        submitClassroomOp(
            TeacherClassroomOpRecord(
                opType = "LAB_BOOKING",
                roomOrLabName = labName,
                pcCount = pcs,
                dateIso = dateIso,
                timeSlot = timeSlot
            )
        )
    }

    fun logEquipmentIssue(itemName: String, quantity: String, batchName: String, dateIso: String) {
        val qty = quantity.toIntOrNull()
        if (qty == null || qty <= 0) {
            postStatus("Enter a valid quantity.")
            return
        }
        submitClassroomOp(
            TeacherClassroomOpRecord(
                opType = "EQUIPMENT_ISSUE",
                itemName = itemName,
                quantity = qty,
                batchName = batchName,
                dateIso = dateIso
            )
        )
    }

    fun logEquipmentReturn(itemName: String, quantity: String, conditionNotes: String) {
        val qty = quantity.toIntOrNull()
        if (qty == null || qty <= 0) {
            postStatus("Enter a valid quantity.")
            return
        }
        submitClassroomOp(
            TeacherClassroomOpRecord(
                opType = "EQUIPMENT_RETURN",
                itemName = itemName,
                quantity = qty,
                conditionNotes = conditionNotes,
                dateIso = todayIso()
            )
        )
    }

    fun requestMaintenance(room: String, issueDescription: String, priority: String) =
        submitClassroomOp(
            TeacherClassroomOpRecord(
                opType = "MAINTENANCE_REQUEST",
                roomOrLabName = room,
                purpose = issueDescription,
                priority = priority,
                dateIso = todayIso()
            )
        )

    private fun submitClassroomOp(base: TeacherClassroomOpRecord) {
        if (!isTeacherOrAdmin(_uiState.value.role)) {
            postStatus("Teacher role required.")
            return
        }
        if (base.roomOrLabName.isBlank() && base.itemName.isBlank()) {
            postStatus("Room/lab or equipment item is required.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val record = base.copy(
                teacherUid = _uiState.value.uid,
                status = TeacherEnterpriseRepository.forcedClassroomStatus(base.opType)
            )
            val res = repository.createClassroomOp(record)
            withContext(Dispatchers.Main.immediate) {
                res.onSuccess {
                    postStatus("${base.opType} recorded (${TeacherEnterpriseRepository.forcedClassroomStatus(base.opType)}).")
                    loadAll()
                }.onFailure { postStatus("Operation failed: ${it.localizedMessage ?: "unknown error"}") }
            }
        }
    }

    // ------------------------------------------------------------------
    // Classroom & Lab Part B (functions 26-30)
    // ------------------------------------------------------------------

    fun logClassroomIncident(room: String, batchName: String, severity: String, description: String) =
        submitClassroomOp(
            TeacherClassroomOpRecord(
                opType = "INCIDENT",
                roomOrLabName = room,
                batchName = batchName,
                priority = severity.ifBlank { "MEDIUM" },
                purpose = description,
                dateIso = todayIso()
            )
        )

    fun logStudentConduct(
        studentId: String,
        studentName: String,
        allowedStudentIds: Set<String>,
        batchName: String,
        note: String
    ) {
        if (studentId.isBlank() || studentId !in allowedStudentIds) {
            postStatus("Selected student is not in your assigned batches.")
            return
        }
        submitClassroomOp(
            TeacherClassroomOpRecord(
                opType = "STUDENT_CONDUCT",
                studentId = studentId,
                studentName = studentName,
                batchName = batchName,
                purpose = note,
                dateIso = todayIso()
            )
        )
    }

    fun submitInventoryCheck(room: String, itemsChecked: String, discrepancies: String) =
        submitClassroomOp(
            TeacherClassroomOpRecord(
                opType = "INVENTORY_CHECK",
                roomOrLabName = room,
                purpose = "Items checked: $itemsChecked | Discrepancies: $discrepancies",
                dateIso = todayIso()
            )
        )

    fun logLabUtilization(labName: String, batchName: String, pcsUsed: String, durationMins: String) {
        val pcs = pcsUsed.toIntOrNull()
        val mins = durationMins.toIntOrNull()
        if (pcs == null || pcs <= 0 || mins == null || mins <= 0) {
            postStatus("Enter a valid PC count and duration in minutes.")
            return
        }
        submitClassroomOp(
            TeacherClassroomOpRecord(
                opType = "LAB_UTILIZATION",
                roomOrLabName = labName,
                batchName = batchName,
                pcCount = pcs,
                durationMinutes = mins,
                dateIso = todayIso()
            )
        )
    }

    fun requestTeachingResource(resourceName: String, purpose: String) =
        submitClassroomOp(
            TeacherClassroomOpRecord(
                opType = "RESOURCE_REQUEST",
                itemName = resourceName,
                purpose = purpose,
                dateIso = todayIso()
            )
        )

    // ------------------------------------------------------------------
    // Teacher workflow (functions 31-40) and PD log (44)
    // ------------------------------------------------------------------

    fun submitWorkRequest(title: String, description: String, priority: String = "MEDIUM") =
        submitWorkflowOp("WORK_REQUEST", title, description, priority = priority)

    fun submitAdminTaskUpdate(taskTitle: String, progressNote: String) =
        submitWorkflowOp("ADMIN_TASK_UPDATE", taskTitle, progressNote)

    fun escalateTask(taskTitle: String, reason: String) =
        submitWorkflowOp("TASK_ESCALATION", taskTitle, reason, priority = "HIGH")

    fun submitDepartmentHandover(title: String, checklistNotes: String) =
        submitWorkflowOp("DEPARTMENT_HANDOVER", title, checklistNotes)

    fun requestSubstitution(dateIso: String, batchName: String, proposedSubstitute: String, reason: String) =
        submitWorkflowOp(
            "SUBSTITUTION_REQUEST",
            "Substitution request $dateIso",
            reason,
            batchName = batchName,
            dateIso = dateIso,
            proposedSubstitute = proposedSubstitute
        )

    fun reportCalendarConflict(title: String, description: String, dateIso: String) =
        submitWorkflowOp("CALENDAR_CONFLICT", title, description, dateIso = dateIso, priority = "HIGH")

    fun logMeetingMinutes(title: String, minutes: String) =
        submitWorkflowOp("MEETING_MINUTES", title, minutes)

    fun acknowledgeCircular(circularTitle: String, note: String) =
        submitWorkflowOp("CIRCULAR_ACK", circularTitle, note)

    fun raiseInternalHelpdesk(title: String, description: String, priority: String = "MEDIUM") =
        submitWorkflowOp("INTERNAL_HELPDESK", title, description, priority = priority)

    fun raiseGrievance(title: String, description: String) =
        submitWorkflowOp("GRIEVANCE", title, description, priority = "HIGH")

    fun logPdRecord(title: String, description: String) =
        submitWorkflowOp("PD_RECORD", title, description)

    private fun submitWorkflowOp(
        opType: String,
        title: String,
        description: String,
        batchName: String = "",
        dateIso: String = "",
        priority: String = "MEDIUM",
        proposedSubstitute: String = ""
    ) {
        if (!isTeacherOrAdmin(_uiState.value.role)) {
            postStatus("Teacher role required.")
            return
        }
        if (title.isBlank()) {
            postStatus("A title is required.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val record = TeacherWorkflowOpRecord(
                teacherUid = _uiState.value.uid,
                opType = opType,
                title = title,
                description = description,
                batchName = batchName,
                dateIso = dateIso.ifBlank { todayIso() },
                priority = priority,
                proposedSubstitute = proposedSubstitute,
                status = TeacherEnterpriseRepository.forcedWorkflowStatus(opType)
            )
            val res = repository.createWorkflowOp(record)
            withContext(Dispatchers.Main.immediate) {
                res.onSuccess {
                    postStatus("$opType submitted (${TeacherEnterpriseRepository.forcedWorkflowStatus(opType)}).")
                    loadAll()
                }.onFailure { postStatus("Submission failed: ${it.localizedMessage ?: "unknown error"}") }
            }
        }
    }

    /** #48: own workload only - from this teacher's batches, coverage and lab logs. */
    fun computeWorkload(assignedBatchCount: Int): TeacherWorkloadSummary =
        TeacherEnterpriseCalculators.computeOwnWorkload(
            assignedBatchCount = assignedBatchCount,
            academicOps = _uiState.value.academicOps,
            classroomOps = _uiState.value.classroomOps
        )

    fun clearAll() {
        loaderJob?.cancel()
        loaderJob = null
        _uiState.value = TeacherEnterpriseUiState()
    }

    override fun onCleared() {
        clearAll()
        unregisterInstance(this)
        super.onCleared()
    }

    companion object {
        private val activeInstances: MutableSet<TeacherEnterpriseViewModel> =
            Collections.synchronizedSet(Collections.newSetFromMap(WeakHashMap()))

        internal fun registerInstance(vm: TeacherEnterpriseViewModel) {
            activeInstances.add(vm)
        }

        internal fun unregisterInstance(vm: TeacherEnterpriseViewModel) {
            activeInstances.remove(vm)
        }

        /** Clears cached teacher data for every live instance; wired into sign-out. */
        fun clearAll() {
            val snapshot = synchronized(activeInstances) { activeInstances.toList() }
            snapshot.forEach { it.clearAll() }
        }

        private fun todayIso(): String =
            java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
    }
}
