package com.waqar.institute.enterprise

import androidx.annotation.Keep
import com.example.data.model.StaffMember
import com.example.data.model.UserProfile
import com.google.firebase.Timestamp

// ============================================================================
// STORED RECORDS (Admin-managed HR is READ-ONLY for the Teacher)
// ============================================================================

@Keep
data class TeacherProfileRecord(
    val id: String = "",
    val teacherUid: String = "",
    val recordType: String = "", // QUALIFICATION | EXPERIENCE | DOCUMENT | CONTRACT | EMPLOYMENT
    val title: String = "",
    val organization: String = "",
    val documentNumber: String = "",
    val startDateIso: String = "",
    val endDateIso: String = "",
    val verificationStatus: String = "PENDING", // PENDING | VERIFIED | REJECTED
    val remarks: String = "",
    val updatedAt: Timestamp = Timestamp.now()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "teacherUid" to teacherUid,
        "recordType" to recordType,
        "title" to title,
        "organization" to organization,
        "documentNumber" to documentNumber,
        "startDateIso" to startDateIso,
        "endDateIso" to endDateIso,
        "verificationStatus" to verificationStatus,
        "remarks" to remarks,
        "updatedAt" to updatedAt
    )

    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): TeacherProfileRecord = TeacherProfileRecord(
            id = id,
            teacherUid = map["teacherUid"] as? String ?: "",
            recordType = map["recordType"] as? String ?: "",
            title = map["title"] as? String ?: "",
            organization = map["organization"] as? String ?: "",
            documentNumber = map["documentNumber"] as? String ?: "",
            startDateIso = map["startDateIso"] as? String ?: "",
            endDateIso = map["endDateIso"] as? String ?: "",
            verificationStatus = map["verificationStatus"] as? String ?: "PENDING",
            remarks = map["remarks"] as? String ?: "",
            updatedAt = map["updatedAt"] as? Timestamp ?: Timestamp.now()
        )
    }
}

@Keep
data class TeacherAcademicOpRecord(
    val id: String = "",
    val teacherUid: String = "",
    val opType: String = "",
    val batchId: String = "",
    val batchName: String = "",
    val subject: String = "",
    val chapterName: String = "",
    val topic: String = "",
    val dateIso: String = "",
    val hours: Double = 0.0,
    val studentId: String = "",
    val studentName: String = "",
    val notes: String = "",
    val status: String = "PENDING_APPROVAL",
    val adminRemarks: String = "",
    val createdAt: Timestamp = Timestamp.now(),
    val updatedAt: Timestamp = Timestamp.now()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "teacherUid" to teacherUid,
        "opType" to opType,
        "batchId" to batchId,
        "batchName" to batchName,
        "subject" to subject,
        "chapterName" to chapterName,
        "topic" to topic,
        "dateIso" to dateIso,
        "hours" to hours,
        "studentId" to studentId,
        "studentName" to studentName,
        "notes" to notes,
        "status" to status,
        "adminRemarks" to adminRemarks,
        "createdAt" to createdAt,
        "updatedAt" to updatedAt
    )

    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): TeacherAcademicOpRecord = TeacherAcademicOpRecord(
            id = id,
            teacherUid = map["teacherUid"] as? String ?: "",
            opType = map["opType"] as? String ?: "",
            batchId = map["batchId"] as? String ?: "",
            batchName = map["batchName"] as? String ?: "",
            subject = map["subject"] as? String ?: "",
            chapterName = map["chapterName"] as? String ?: "",
            topic = map["topic"] as? String ?: "",
            dateIso = map["dateIso"] as? String ?: "",
            hours = (map["hours"] as? Number)?.toDouble() ?: 0.0,
            studentId = map["studentId"] as? String ?: "",
            studentName = map["studentName"] as? String ?: "",
            notes = map["notes"] as? String ?: "",
            status = map["status"] as? String ?: "PENDING_APPROVAL",
            adminRemarks = map["adminRemarks"] as? String ?: "",
            createdAt = map["createdAt"] as? Timestamp ?: Timestamp.now(),
            updatedAt = map["updatedAt"] as? Timestamp ?: Timestamp.now()
        )
    }
}

@Keep
data class TeacherClassroomOpRecord(
    val id: String = "",
    val teacherUid: String = "",
    val opType: String = "",
    val roomOrLabName: String = "",
    val pcCount: Int = 0,
    val durationMinutes: Int = 0,
    val studentId: String = "",
    val studentName: String = "",
    val itemName: String = "",
    val quantity: Int = 0,
    val batchName: String = "",
    val dateIso: String = "",
    val timeSlot: String = "",
    val purpose: String = "",
    val conditionNotes: String = "",
    val priority: String = "MEDIUM",
    val status: String = "OPEN",
    val adminRemarks: String = "",
    val createdAt: Timestamp = Timestamp.now(),
    val updatedAt: Timestamp = Timestamp.now()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "teacherUid" to teacherUid,
        "opType" to opType,
        "roomOrLabName" to roomOrLabName,
        "pcCount" to pcCount,
        "durationMinutes" to durationMinutes,
        "studentId" to studentId,
        "studentName" to studentName,
        "itemName" to itemName,
        "quantity" to quantity,
        "batchName" to batchName,
        "dateIso" to dateIso,
        "timeSlot" to timeSlot,
        "purpose" to purpose,
        "conditionNotes" to conditionNotes,
        "priority" to priority,
        "status" to status,
        "adminRemarks" to adminRemarks,
        "createdAt" to createdAt,
        "updatedAt" to updatedAt
    )

    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): TeacherClassroomOpRecord = TeacherClassroomOpRecord(
            id = id,
            teacherUid = map["teacherUid"] as? String ?: "",
            opType = map["opType"] as? String ?: "",
            roomOrLabName = map["roomOrLabName"] as? String ?: "",
            pcCount = (map["pcCount"] as? Number)?.toInt() ?: 0,
            durationMinutes = (map["durationMinutes"] as? Number)?.toInt() ?: 0,
            studentId = map["studentId"] as? String ?: "",
            studentName = map["studentName"] as? String ?: "",
            itemName = map["itemName"] as? String ?: "",
            quantity = (map["quantity"] as? Number)?.toInt() ?: 0,
            batchName = map["batchName"] as? String ?: "",
            dateIso = map["dateIso"] as? String ?: "",
            timeSlot = map["timeSlot"] as? String ?: "",
            purpose = map["purpose"] as? String ?: "",
            conditionNotes = map["conditionNotes"] as? String ?: "",
            priority = map["priority"] as? String ?: "MEDIUM",
            status = map["status"] as? String ?: "OPEN",
            adminRemarks = map["adminRemarks"] as? String ?: "",
            createdAt = map["createdAt"] as? Timestamp ?: Timestamp.now(),
            updatedAt = map["updatedAt"] as? Timestamp ?: Timestamp.now()
        )
    }
}

// ============================================================================
// PURE COMPUTED MODELS
// ============================================================================

@Keep
data class TeacherProfileSummary(
    val completionPercent: Int = 0,
    val verifiedRecords: Int = 0,
    val pendingRecords: Int = 0,
    val rejectedRecords: Int = 0,
    val verificationPosture: String = "PENDING",
    val activeContractLabel: String = "",
    val employmentTenureLabel: String = ""
)

@Keep
data class ChapterTeachingProgressItem(
    val subject: String = "",
    val chapterName: String = "",
    val coverageHours: Double = 0.0,
    val plannedSessions: Int = 0,
    val progressPercent: Int = 0
)

@Keep
data class TeacherWorkflowOpRecord(
    val id: String = "",
    val teacherUid: String = "",
    val opType: String = "",
    val title: String = "",
    val description: String = "",
    val batchId: String = "",
    val batchName: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val dateIso: String = "",
    val priority: String = "MEDIUM",
    val proposedSubstitute: String = "",
    val status: String = "OPEN",
    val adminRemarks: String = "",
    val createdAt: Timestamp = Timestamp.now(),
    val updatedAt: Timestamp = Timestamp.now()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "teacherUid" to teacherUid,
        "opType" to opType,
        "title" to title,
        "description" to description,
        "batchId" to batchId,
        "batchName" to batchName,
        "studentId" to studentId,
        "studentName" to studentName,
        "dateIso" to dateIso,
        "priority" to priority,
        "proposedSubstitute" to proposedSubstitute,
        "status" to status,
        "adminRemarks" to adminRemarks,
        "createdAt" to createdAt,
        "updatedAt" to updatedAt
    )

    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): TeacherWorkflowOpRecord = TeacherWorkflowOpRecord(
            id = id,
            teacherUid = map["teacherUid"] as? String ?: "",
            opType = map["opType"] as? String ?: "",
            title = map["title"] as? String ?: "",
            description = map["description"] as? String ?: "",
            batchId = map["batchId"] as? String ?: "",
            batchName = map["batchName"] as? String ?: "",
            studentId = map["studentId"] as? String ?: "",
            studentName = map["studentName"] as? String ?: "",
            dateIso = map["dateIso"] as? String ?: "",
            priority = map["priority"] as? String ?: "MEDIUM",
            proposedSubstitute = map["proposedSubstitute"] as? String ?: "",
            status = map["status"] as? String ?: "OPEN",
            adminRemarks = map["adminRemarks"] as? String ?: "",
            createdAt = map["createdAt"] as? Timestamp ?: Timestamp.now(),
            updatedAt = map["updatedAt"] as? Timestamp ?: Timestamp.now()
        )
    }
}

@Keep
data class TeacherPerformanceRecord(
    val id: String = "",
    val teacherUid: String = "",
    val recordType: String = "",
    val title: String = "",
    val summary: String = "",
    val scorePercent: Int = 0,
    val periodLabel: String = "",
    val status: String = "PUBLISHED",
    val updatedAt: Timestamp = Timestamp.now()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "teacherUid" to teacherUid,
        "recordType" to recordType,
        "title" to title,
        "summary" to summary,
        "scorePercent" to scorePercent,
        "periodLabel" to periodLabel,
        "status" to status,
        "updatedAt" to updatedAt
    )

    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): TeacherPerformanceRecord = TeacherPerformanceRecord(
            id = id,
            teacherUid = map["teacherUid"] as? String ?: "",
            recordType = map["recordType"] as? String ?: "",
            title = map["title"] as? String ?: "",
            summary = map["summary"] as? String ?: "",
            scorePercent = (map["scorePercent"] as? Number)?.toInt()?.coerceIn(0, 100) ?: 0,
            periodLabel = map["periodLabel"] as? String ?: "",
            status = map["status"] as? String ?: "PUBLISHED",
            updatedAt = map["updatedAt"] as? Timestamp ?: Timestamp.now()
        )
    }
}

@Keep
data class TeacherWorkloadSummary(
    val assignedBatchCount: Int = 0,
    val totalCoverageHours: Double = 0.0,
    val labUtilizationMinutes: Int = 0,
    val lessonPlanCount: Int = 0,
    val workloadScore: Int = 0
)

/**
 * Pure teacher-side logic (profile completion, verification posture, chapter progress).
 */
object TeacherEnterpriseCalculators {

    fun computeProfileCompletion(staff: StaffMember?, profile: UserProfile?): Int {
        val checks = listOf(
            !staff?.fullName.isNullOrBlank() || !profile?.displayName.isNullOrBlank(),
            !staff?.employeeCode.isNullOrBlank(),
            !staff?.phone.isNullOrBlank() || !profile?.phone.isNullOrBlank(),
            !staff?.email.isNullOrBlank() || !profile?.email.isNullOrBlank(),
            !staff?.designation.isNullOrBlank(),
            !staff?.department.isNullOrBlank(),
            !staff?.photoUri.isNullOrBlank(),
            !staff?.teacherUsername.isNullOrBlank()
        )
        val passed = checks.count { it }
        return EnterprisePortalCalculators.safePercent(passed.toDouble(), checks.size.toDouble())
    }

    fun computeProfileSummary(records: List<TeacherProfileRecord>): TeacherProfileSummary {
        val verified = records.count { it.verificationStatus.equals("VERIFIED", true) }
        val pending = records.count { it.verificationStatus.equals("PENDING", true) }
        val rejected = records.count { it.verificationStatus.equals("REJECTED", true) }
        val posture = when {
            records.isEmpty() -> "PENDING"
            rejected > 0 -> "ACTION_REQUIRED"
            pending > 0 -> "PARTIAL"
            verified == records.size -> "VERIFIED"
            else -> "PARTIAL"
        }
        val contract = records
            .filter { it.recordType.equals("CONTRACT", true) }
            .maxByOrNull { it.updatedAt.toDate() }
        val employment = records.filter { it.recordType.equals("EMPLOYMENT", true) }
        return TeacherProfileSummary(
            completionPercent = EnterprisePortalCalculators.safePercent(
                (verified + pending).toDouble(),
                records.size.toDouble().coerceAtLeast(1.0)
            ),
            verifiedRecords = verified,
            pendingRecords = pending,
            rejectedRecords = rejected,
            verificationPosture = posture,
            activeContractLabel = contract?.let {
                "${it.title.ifBlank { "Contract" }}: ${it.startDateIso} → ${it.endDateIso.ifBlank { "Open" }}"
            }.orEmpty(),
            employmentTenureLabel = if (employment.isEmpty()) {
                ""
            } else {
                "${employment.size} tenure record(s) since ${employment.minByOrNull { it.startDateIso }?.startDateIso.orEmpty()}"
            }
        )
    }

    /**
     * Deterministic chapter progress: each logged coverage hour counts as work, each approved
     * lesson plan adds a planned session. No dummy percentages.
     */
    fun computeChapterProgress(
        coverage: List<TeacherAcademicOpRecord>,
        lessonPlans: List<TeacherAcademicOpRecord> = emptyList()
    ): List<ChapterTeachingProgressItem> {
        val coverageByKey = coverage
            .filter { it.opType.equals("COVERAGE", true) && it.subject.isNotBlank() }
            .groupBy { it.subject.trim() to it.chapterName.trim() }
        val plansByKey = lessonPlans
            .filter { it.opType.equals("LESSON_PLAN", true) && it.subject.isNotBlank() }
            .groupBy { it.subject.trim() to (it.chapterName.ifBlank { it.topic }).trim() }

        return coverageByKey.map { (key, rows) ->
            val hours = rows.sumOf { it.hours.coerceAtLeast(0.0) }
            val planned = plansByKey[key]?.size ?: 0
            // 8 logged hours or 4 planned sessions map to 100% for that chapter.
            val hourScore = (hours / 8.0).coerceIn(0.0, 1.0)
            val planScore = (planned / 4.0).coerceIn(0.0, 1.0)
            val pct = EnterprisePortalCalculators.safePercent(
                (hourScore * 0.7 + planScore * 0.3),
                1.0
            )
            ChapterTeachingProgressItem(
                subject = key.first,
                chapterName = key.second.ifBlank { "General" },
                coverageHours = hours,
                plannedSessions = planned,
                progressPercent = pct
            )
        }.sortedByDescending { it.progressPercent }
    }

    /**
     * Own workload only: derived exclusively from the signed-in teacher's assigned batch count,
     * own coverage logs and own lab utilization records (never another teacher's data).
     */
    fun computeOwnWorkload(
        assignedBatchCount: Int,
        academicOps: List<TeacherAcademicOpRecord>,
        classroomOps: List<TeacherClassroomOpRecord>
    ): TeacherWorkloadSummary {
        val coverageHours = academicOps
            .filter { it.opType.equals("COVERAGE", true) }
            .sumOf { it.hours.coerceAtLeast(0.0) }
        val labMinutes = classroomOps
            .filter { it.opType.equals("LAB_UTILIZATION", true) }
            .sumOf { it.durationMinutes.coerceAtLeast(0) }
        val lessonPlans = academicOps.count { it.opType.equals("LESSON_PLAN", true) }
        val score = ((coverageHours / 40.0) * 50.0 + (labMinutes / 600.0) * 30.0 + (lessonPlans / 10.0) * 20.0)
            .coerceIn(0.0, 100.0)
        return TeacherWorkloadSummary(
            assignedBatchCount = assignedBatchCount.coerceAtLeast(0),
            totalCoverageHours = coverageHours,
            labUtilizationMinutes = labMinutes,
            lessonPlanCount = lessonPlans,
            workloadScore = if (score.isFinite()) score.toInt().coerceIn(0, 100) else 0
        )
    }
}
