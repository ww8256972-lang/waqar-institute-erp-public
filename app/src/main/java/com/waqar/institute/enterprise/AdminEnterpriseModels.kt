package com.waqar.institute.enterprise

import androidx.annotation.Keep
import com.example.data.model.BatchRecord
import com.example.data.model.StaffMember
import com.example.data.model.StudentRecord
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

// ============================================================================
// ADMIN-ONLY PURE MODELS & CALCULATORS (Part 1: functions 1-30)
// ============================================================================

@Keep
data class DuplicateStudentGroup(
    val matchKey: String = "",
    val matchType: String = "", // PHONE | REGISTRATION | NAME_BATCH
    val studentIds: List<String> = emptyList(),
    val studentNames: List<String> = emptyList()
)

@Keep
data class DocumentExpiryAlert(
    val documentId: String = "",
    val studentId: String = "",
    val documentType: String = "",
    val expiryDateIso: String = "",
    val daysRemaining: Long = 0L,
    val isExpired: Boolean = false
)

@Keep
data class AdminExitClearanceCheck(
    val studentId: String = "",
    val studentName: String = "",
    val totalFeePaise: Long = 0L,
    val paidFeePaise: Long = 0L,
    val feeCleared: Boolean = false,
    val pendingRequirements: Int = 0,
    val clearanceApproved: Boolean = false,
    val blockingReasons: List<String> = emptyList()
)

@Keep
data class TeacherWorkloadRow(
    val teacherUid: String = "",
    val teacherName: String = "",
    val assignedBatchCount: Int = 0,
    val coverageHours: Double = 0.0,
    val labMinutes: Int = 0,
    val workloadScore: Int = 0
)

@Keep
data class TeacherExitClearanceCheck(
    val teacherUid: String = "",
    val teacherName: String = "",
    val unreturnedEquipment: Int = 0,
    val pendingHandovers: Int = 0,
    val approved: Boolean = false,
    val decisionLabel: String = "HOLD",
    val blockingReasons: List<String> = emptyList()
)

/**
 * Deterministic, side-effect-free Admin calculators. Empty input is always safe.
 */
object AdminEnterpriseCalculators {

    private const val ONE_DAY_MS = 86_400_000L
    private val IST: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    private fun istDateFormatter(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = IST
            isLenient = false
        }

    /** Profile-completion percentage across 8 tracked identity fields. */
    fun computeProfileCompletionPercent(summary: StudentOverviewSummary): Int {
        val missing = missingProfileFields(summary)
        return EnterprisePortalCalculators.safePercent((8 - missing.size).toDouble(), 8.0)
    }

    fun missingProfileFields(summary: StudentOverviewSummary): List<String> = buildList {
        if (summary.fullName.isBlank()) add("Full name")
        if (summary.registrationNumber.isBlank()) add("Registration number")
        if (summary.phone.isBlank()) add("Phone")
        if (summary.email.isBlank()) add("Email")
        if (summary.courseName.isBlank()) add("Course")
        if (summary.batchName.isBlank()) add("Batch")
        if (summary.enrollmentDateIso.isBlank()) add("Admission date")
        if (summary.maskedAadhaar == "Not linked") add("Aadhaar link")
    }

    /**
     * Finds students sharing a normalized phone (last 10 digits), registration number, or
     * full name + batch. Pure and deterministic; no student ever sees this result.
     */
    fun detectDuplicateStudents(students: List<StudentRecord>): List<DuplicateStudentGroup> {
        if (students.isEmpty()) return emptyList()
        val groups = mutableListOf<DuplicateStudentGroup>()

        val byPhone = students
            .mapNotNull { stu ->
                val digits = stu.phone.filter { it.isDigit() }
                if (digits.length >= 10) stu to digits.takeLast(10) else null
            }
            .groupBy({ it.second }, { it.first })
        byPhone.filterValues { it.size > 1 }.forEach { (phone, rows) ->
            groups.add(
                DuplicateStudentGroup(
                    matchKey = "PHONE:$phone",
                    matchType = "PHONE",
                    studentIds = rows.map { it.id },
                    studentNames = rows.map { it.fullName }
                )
            )
        }

        val byReg = students
            .filter { it.enrollmentNo.isNotBlank() }
            .groupBy { it.enrollmentNo.trim().lowercase(Locale.US) }
        byReg.filterValues { it.size > 1 }.forEach { (reg, rows) ->
            groups.add(
                DuplicateStudentGroup(
                    matchKey = "REGISTRATION:$reg",
                    matchType = "REGISTRATION",
                    studentIds = rows.map { it.id },
                    studentNames = rows.map { it.fullName }
                )
            )
        }

        val byNameBatch = students
            .filter { it.fullName.isNotBlank() }
            .groupBy { "${it.fullName.trim().lowercase(Locale.US)}|${it.batchName.trim().lowercase(Locale.US)}" }
        byNameBatch.filterValues { it.size > 1 }.forEach { (key, rows) ->
            groups.add(
                DuplicateStudentGroup(
                    matchKey = "NAME_BATCH:$key",
                    matchType = "NAME_BATCH",
                    studentIds = rows.map { it.id },
                    studentNames = rows.map { it.fullName }
                )
            )
        }

        return groups.distinctBy { it.matchKey }
    }

    /**
     * Lists documents already expired or expiring within [withinDays] using a deterministic
     * Asia/Kolkata date parse. Documents without a parseable expiry are skipped.
     */
    fun computeExpiringDocuments(
        documents: List<StudentDocumentRecord>,
        nowMs: Long = System.currentTimeMillis(),
        withinDays: Long = 30L
    ): List<DocumentExpiryAlert> {
        if (documents.isEmpty()) return emptyList()
        val formatter = istDateFormatter()
        val safeWindow = withinDays.coerceIn(0L, 3650L)
        return documents.mapNotNull { doc ->
            val raw = doc.expiryDateIso.trim()
            if (raw.length < 10) return@mapNotNull null
            val expiryMs = runCatching { formatter.parse(raw.take(10))?.time }.getOrNull()
                ?: return@mapNotNull null
            val daysRemaining = (expiryMs - nowMs) / ONE_DAY_MS
            if (daysRemaining > safeWindow) return@mapNotNull null
            DocumentExpiryAlert(
                documentId = doc.id,
                studentId = doc.studentId,
                documentType = doc.documentType,
                expiryDateIso = raw.take(10),
                daysRemaining = daysRemaining,
                isExpired = daysRemaining < 0L
            )
        }.sortedBy { it.daysRemaining }
    }

    /**
     * Evaluates exit clearance from real fee arithmetic and pending requirements.
     */
    fun evaluateExitClearance(        student: StudentRecord,
        pendingRequirements: Int = 0,
        clearanceRecordStatus: String = ""
    ): AdminExitClearanceCheck {
        val feeCleared = student.totalFeePaise <= 0L || student.paidFeePaise >= student.totalFeePaise
        val reasons = mutableListOf<String>()
        if (!feeCleared) {
            val due = (student.totalFeePaise - student.paidFeePaise).coerceAtLeast(0L)
            reasons.add("Outstanding fee balance: \u20B9${due / 100L}")
        }
        if (pendingRequirements > 0) {
            reasons.add("$pendingRequirements pending requirement(s)")
        }
        val normalizedStatus = clearanceRecordStatus.trim().uppercase(Locale.US)
        if (normalizedStatus.isNotEmpty() &&
            normalizedStatus !in setOf("APPROVED", "COMPLETED", "CLEARED")
        ) {
            reasons.add("Exit clearance status is $normalizedStatus")
        }
        return AdminExitClearanceCheck(
            studentId = student.id,
            studentName = student.fullName,
            totalFeePaise = student.totalFeePaise,
            paidFeePaise = student.paidFeePaise,
            feeCleared = feeCleared,
            pendingRequirements = pendingRequirements.coerceAtLeast(0),
            clearanceApproved = reasons.isEmpty(),
            blockingReasons = reasons
        )
    }

    private fun teacherIdentityKeys(teacher: StaffMember): Set<String> = buildSet {
        if (teacher.id.isNotBlank()) add(teacher.id)
        if (teacher.teacherUsername.isNotBlank()) {
            add(teacher.teacherUsername)
            add("cred_${teacher.teacherUsername}")
        }
        if (teacher.employeeCode.isNotBlank()) add(teacher.employeeCode)
    }

    /** Admin-only institute-wide workload (never exposed to teachers). */
    fun computeInstituteTeacherWorkloads(
        teachers: List<StaffMember>,
        batches: List<BatchRecord> = emptyList(),
        academicOps: List<TeacherAcademicOpRecord> = emptyList(),
        classroomOps: List<TeacherClassroomOpRecord> = emptyList()
    ): List<TeacherWorkloadRow> {
        if (teachers.isEmpty()) return emptyList()
        return teachers.filter { it.fullName.isNotBlank() }.map { teacher ->
            val keys = teacherIdentityKeys(teacher)
            val ownAcademic = academicOps.filter { it.teacherUid in keys }
            val ownClassroom = classroomOps.filter { it.teacherUid in keys }
            val assignedBatches = batches.count { batch ->
                batch.teacherId in keys || batch.batchAdminTeacherId in keys ||
                    batch.teacherName.equals(teacher.fullName, true) ||
                    batch.batchAdminTeacherName.equals(teacher.fullName, true)
            }
            val workload = TeacherEnterpriseCalculators.computeOwnWorkload(assignedBatches, ownAcademic, ownClassroom)
            TeacherWorkloadRow(
                teacherUid = teacher.id,
                teacherName = teacher.fullName,
                assignedBatchCount = workload.assignedBatchCount,
                coverageHours = workload.totalCoverageHours,
                labMinutes = workload.labUtilizationMinutes,
                workloadScore = workload.workloadScore
            )
        }.sortedByDescending { it.workloadScore }
    }

    /** Teacher documents expired or expiring within [withinDays] (deterministic IST date math). */
    fun computeExpiringTeacherDocuments(
        records: List<TeacherProfileRecord>,
        nowMs: Long = System.currentTimeMillis(),
        withinDays: Long = 30L
    ): List<DocumentExpiryAlert> {
        val docs = records.filter { it.recordType.equals("DOCUMENT", true) }
        if (docs.isEmpty()) return emptyList()
        val formatter = istDateFormatter()
        val safeWindow = withinDays.coerceIn(0L, 3650L)
        return docs.mapNotNull { rec ->
            val raw = rec.endDateIso.trim()
            if (raw.length < 10) return@mapNotNull null
            val expiryMs = runCatching { formatter.parse(raw.take(10))?.time }.getOrNull()
                ?: return@mapNotNull null
            val daysRemaining = (expiryMs - nowMs) / ONE_DAY_MS
            if (daysRemaining > safeWindow) return@mapNotNull null
            DocumentExpiryAlert(
                documentId = rec.id,
                studentId = rec.teacherUid,
                documentType = rec.title.ifBlank { "Teacher Document" },
                expiryDateIso = raw.take(10),
                daysRemaining = daysRemaining,
                isExpired = daysRemaining < 0L
            )
        }.sortedBy { it.daysRemaining }
    }

    /** Exit clearance from unreturned equipment and pending handovers. */
    fun evaluateTeacherExitClearance(
        teacher: StaffMember,
        classroomOps: List<TeacherClassroomOpRecord>,
        workflowOps: List<TeacherWorkflowOpRecord> = emptyList()
    ): TeacherExitClearanceCheck {
        val keys = teacherIdentityKeys(teacher)
        val issuedQty = classroomOps
            .filter { it.opType.equals("EQUIPMENT_ISSUE", true) && it.teacherUid in keys }
            .sumOf { it.quantity.coerceAtLeast(0) }
        val returnedQty = classroomOps
            .filter { it.opType.equals("EQUIPMENT_RETURN", true) && it.teacherUid in keys }
            .sumOf { it.quantity.coerceAtLeast(0) }
        val unreturned = (issuedQty - returnedQty).coerceAtLeast(0)
        val pendingHandovers = workflowOps.count {
            it.opType.equals("DEPARTMENT_HANDOVER", true) && it.teacherUid in keys &&
                it.status.uppercase(Locale.US) !in setOf("APPROVED", "COMPLETED", "CLEARED")
        }
        val reasons = mutableListOf<String>()
        if (unreturned > 0) reasons.add("$unreturned equipment item(s) not returned")
        if (pendingHandovers > 0) reasons.add("$pendingHandovers pending handover(s)")
        return TeacherExitClearanceCheck(
            teacherUid = teacher.id,
            teacherName = teacher.fullName,
            unreturnedEquipment = unreturned,
            pendingHandovers = pendingHandovers,
            approved = reasons.isEmpty(),
            decisionLabel = if (reasons.isEmpty()) "CLEARED" else "HOLD",
            blockingReasons = reasons
        )
    }
}
