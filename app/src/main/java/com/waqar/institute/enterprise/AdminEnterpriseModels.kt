package com.waqar.institute.enterprise

import androidx.annotation.Keep
import com.google.firebase.Timestamp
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

@Keep
data class ParentAdminRecord(
    val id: String = "",
    val parentUid: String = "",
    val parentName: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val recordType: String = "",
    val title: String = "",
    val relationship: String = "",
    val status: String = "PENDING",
    val canViewAttendance: Boolean = false,
    val canViewFees: Boolean = false,
    val canViewExams: Boolean = false,
    val canReceiveAlerts: Boolean = false,
    val remarks: String = "",
    val updatedAt: Timestamp = Timestamp.now()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "parentUid" to parentUid,
        "parentName" to parentName,
        "studentId" to studentId,
        "studentName" to studentName,
        "recordType" to recordType,
        "title" to title,
        "relationship" to relationship,
        "status" to status,
        "canViewAttendance" to canViewAttendance,
        "canViewFees" to canViewFees,
        "canViewExams" to canViewExams,
        "canReceiveAlerts" to canReceiveAlerts,
        "remarks" to remarks,
        "updatedAt" to updatedAt
    )

    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): ParentAdminRecord = ParentAdminRecord(
            id = id,
            parentUid = map["parentUid"] as? String ?: "",
            parentName = map["parentName"] as? String ?: "",
            studentId = map["studentId"] as? String ?: "",
            studentName = map["studentName"] as? String ?: "",
            recordType = map["recordType"] as? String ?: "",
            title = map["title"] as? String ?: "",
            relationship = map["relationship"] as? String ?: "",
            status = map["status"] as? String ?: "PENDING",
            canViewAttendance = map["canViewAttendance"] as? Boolean ?: false,
            canViewFees = map["canViewFees"] as? Boolean ?: false,
            canViewExams = map["canViewExams"] as? Boolean ?: false,
            canReceiveAlerts = map["canReceiveAlerts"] as? Boolean ?: false,
            remarks = map["remarks"] as? String ?: "",
            updatedAt = map["updatedAt"] as? Timestamp ?: Timestamp.now()
        )
    }
}

@Keep
data class ParentServiceRecord(
    val id: String = "",
    val parentUid: String = "",
    val parentName: String = "",
    val studentId: String = "",
    val serviceType: String = "",
    val status: String = "OPEN",
    val adminRemarks: String = "",
    val requestedAt: Timestamp = Timestamp.now(),
    val updatedAt: Timestamp = Timestamp.now()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "parentUid" to parentUid,
        "parentName" to parentName,
        "studentId" to studentId,
        "serviceType" to serviceType,
        "status" to status,
        "adminRemarks" to adminRemarks,
        "requestedAt" to requestedAt,
        "updatedAt" to updatedAt
    )

    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): ParentServiceRecord = ParentServiceRecord(
            id = id,
            parentUid = map["parentUid"] as? String ?: "",
            parentName = map["parentName"] as? String ?: "",
            studentId = map["studentId"] as? String ?: "",
            serviceType = map["serviceType"] as? String ?: "",
            status = map["status"] as? String ?: "OPEN",
            adminRemarks = map["adminRemarks"] as? String ?: "",
            requestedAt = map["requestedAt"] as? Timestamp ?: Timestamp.now(),
            updatedAt = map["updatedAt"] as? Timestamp ?: Timestamp.now()
        )
    }
}

@Keep
data class InstitutionalAdminRecord(
    val id: String = "",
    val recordType: String = "",
    val title: String = "",
    val description: String = "",
    val audience: String = "STAFF",
    val publishedByUid: String = "",
    val status: String = "PUBLISHED",
    val createdAt: Timestamp = Timestamp.now()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "recordType" to recordType,
        "title" to title,
        "description" to description,
        "audience" to audience,
        "publishedByUid" to publishedByUid,
        "status" to status,
        "createdAt" to createdAt
    )

    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): InstitutionalAdminRecord = InstitutionalAdminRecord(
            id = id,
            recordType = map["recordType"] as? String ?: "",
            title = map["title"] as? String ?: "",
            description = map["description"] as? String ?: "",
            audience = map["audience"] as? String ?: "STAFF",
            publishedByUid = map["publishedByUid"] as? String ?: "",
            status = map["status"] as? String ?: "PUBLISHED",
            createdAt = map["createdAt"] as? Timestamp ?: Timestamp.now()
        )
    }
}

@Keep
data class InstitutionalVerificationSummary(
    val studentDocumentsVerified: Int = 0,
    val studentDocumentsTotal: Int = 0,
    val studentAcademicVerified: Int = 0,
    val studentAcademicTotal: Int = 0,
    val teacherProfilesVerified: Int = 0,
    val teacherProfilesTotal: Int = 0,
    val guardianVerified: Int = 0,
    val guardianTotal: Int = 0,
    val inventoryVerified: Int = 0,
    val inventoryTotal: Int = 0,
    val overallVerifiedPercent: Int = 0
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

    /** #80: aggregate real verified vs pending counts across the institute's enterprise collections. */
    fun computeInstitutionalVerificationSummary(
        studentDocuments: List<StudentDocumentRecord> = emptyList(),
        studentAcademicRecords: List<StudentAcademicRecord> = emptyList(),
        teacherProfileRecords: List<TeacherProfileRecord> = emptyList(),
        parentAdminRecords: List<ParentAdminRecord> = emptyList(),
        classroomOps: List<TeacherClassroomOpRecord> = emptyList()
    ): InstitutionalVerificationSummary {
        val docsVerified = studentDocuments.count { it.status.equals("VERIFIED", true) }
        val academicVerified = studentAcademicRecords.count { it.verificationStatus.equals("VERIFIED", true) }
        val teacherVerified = teacherProfileRecords.count { it.verificationStatus.equals("VERIFIED", true) }
        val guardianVerified = parentAdminRecords.count {
            it.recordType.equals("GUARDIAN_IDENTITY", true) && it.status.equals("VERIFIED", true)
        }
        val inventoryRecords = classroomOps.filter { it.opType.equals("INVENTORY_CHECK", true) }
        val inventoryVerified = inventoryRecords.count { it.status.equals("VERIFIED", true) }

        val verifiedTotal = docsVerified + academicVerified + teacherVerified + guardianVerified + inventoryVerified
        val grandTotal = studentDocuments.size + studentAcademicRecords.size + teacherProfileRecords.size +
            parentAdminRecords.size + inventoryRecords.size
        return InstitutionalVerificationSummary(
            studentDocumentsVerified = docsVerified,
            studentDocumentsTotal = studentDocuments.size,
            studentAcademicVerified = academicVerified,
            studentAcademicTotal = studentAcademicRecords.size,
            teacherProfilesVerified = teacherVerified,
            teacherProfilesTotal = teacherProfileRecords.size,
            guardianVerified = guardianVerified,
            guardianTotal = parentAdminRecords.size,
            inventoryVerified = inventoryVerified,
            inventoryTotal = inventoryRecords.size,
            overallVerifiedPercent = EnterprisePortalCalculators.safePercent(
                verifiedTotal.toDouble(),
                grandTotal.toDouble()
            )
        )
    }
}
