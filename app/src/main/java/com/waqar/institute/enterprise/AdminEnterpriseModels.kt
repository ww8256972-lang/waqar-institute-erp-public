package com.waqar.institute.enterprise

import androidx.annotation.Keep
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
}
