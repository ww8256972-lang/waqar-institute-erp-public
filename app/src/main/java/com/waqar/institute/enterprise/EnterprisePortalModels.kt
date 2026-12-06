package com.waqar.institute.enterprise

import androidx.annotation.Keep
import com.google.firebase.Timestamp

// ============================================================================
// STORED RECORDS (Firestore-backed; Student is strictly READ-ONLY on all of them)
// ============================================================================

@Keep
data class StudentDocumentRecord(
    val id: String = "",
    val ownerUid: String = "",
    val studentId: String = "",
    val documentType: String = "",
    val documentNumber: String = "",
    val issueDateIso: String = "",
    val expiryDateIso: String = "",
    val status: String = "PENDING",
    val remarks: String = "",
    val updatedAt: Timestamp = Timestamp.now()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "ownerUid" to ownerUid,
        "studentId" to studentId,
        "documentType" to documentType,
        "documentNumber" to documentNumber,
        "issueDateIso" to issueDateIso,
        "expiryDateIso" to expiryDateIso,
        "status" to status,
        "remarks" to remarks,
        "updatedAt" to updatedAt
    )

    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): StudentDocumentRecord = StudentDocumentRecord(
            id = id,
            ownerUid = map["ownerUid"] as? String ?: "",
            studentId = map["studentId"] as? String ?: "",
            documentType = map["documentType"] as? String ?: "",
            documentNumber = map["documentNumber"] as? String ?: "",
            issueDateIso = map["issueDateIso"] as? String ?: "",
            expiryDateIso = map["expiryDateIso"] as? String ?: "",
            status = map["status"] as? String ?: "PENDING",
            remarks = map["remarks"] as? String ?: "",
            updatedAt = map["updatedAt"] as? Timestamp ?: Timestamp.now()
        )
    }
}

@Keep
data class StudentAcademicRecord(
    val id: String = "",
    val ownerUid: String = "",
    val studentId: String = "",
    val subject: String = "",
    val recordType: String = "CHAPTER",
    val chapterName: String = "",
    val chapterStatus: String = "NOT_STARTED",
    val title: String = "",
    val obtainedScore: Double = 0.0,
    val maxScore: Double = 0.0,
    val remarks: String = "",
    val evaluatedBy: String = "",
    val evaluatedDateIso: String = "",
    val verificationStatus: String = "PENDING",
    val recordedAt: Timestamp = Timestamp.now()
) {
    val scorePercent: Double
        get() = if (maxScore > 0.0 && obtainedScore.isFinite() && maxScore.isFinite()) {
            ((obtainedScore / maxScore) * 100.0).coerceIn(0.0, 100.0)
        } else {
            0.0
        }

    fun toMap(): Map<String, Any> = mapOf(
        "ownerUid" to ownerUid,
        "studentId" to studentId,
        "subject" to subject,
        "recordType" to recordType,
        "chapterName" to chapterName,
        "chapterStatus" to chapterStatus,
        "title" to title,
        "obtainedScore" to obtainedScore,
        "maxScore" to maxScore,
        "remarks" to remarks,
        "evaluatedBy" to evaluatedBy,
        "evaluatedDateIso" to evaluatedDateIso,
        "verificationStatus" to verificationStatus,
        "recordedAt" to recordedAt
    )

    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): StudentAcademicRecord = StudentAcademicRecord(
            id = id,
            ownerUid = map["ownerUid"] as? String ?: "",
            studentId = map["studentId"] as? String ?: "",
            subject = map["subject"] as? String ?: "",
            recordType = map["recordType"] as? String ?: "CHAPTER",
            chapterName = map["chapterName"] as? String ?: "",
            chapterStatus = map["chapterStatus"] as? String ?: "NOT_STARTED",
            title = map["title"] as? String ?: "",
            obtainedScore = (map["obtainedScore"] as? Number)?.toDouble() ?: 0.0,
            maxScore = (map["maxScore"] as? Number)?.toDouble() ?: 0.0,
            remarks = map["remarks"] as? String ?: "",
            evaluatedBy = map["evaluatedBy"] as? String ?: "",
            evaluatedDateIso = map["evaluatedDateIso"] as? String ?: "",
            verificationStatus = map["verificationStatus"] as? String ?: "PENDING",
            recordedAt = map["recordedAt"] as? Timestamp ?: Timestamp.now()
        )
    }
}

@Keep
data class StudentServiceRecord(
    val id: String = "",
    val ownerUid: String = "",
    val studentId: String = "",
    val serviceType: String = "",
    val status: String = "OPEN",
    val adminRemarks: String = "",
    val requestedAt: Timestamp = Timestamp.now(),
    val updatedAt: Timestamp = Timestamp.now()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "ownerUid" to ownerUid,
        "studentId" to studentId,
        "serviceType" to serviceType,
        "status" to status,
        "adminRemarks" to adminRemarks,
        "requestedAt" to requestedAt,
        "updatedAt" to updatedAt
    )

    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): StudentServiceRecord = StudentServiceRecord(
            id = id,
            ownerUid = map["ownerUid"] as? String ?: "",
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
data class StudentInfoRecord(
    val id: String = "",
    val ownerUid: String = "",
    val studentId: String = "",
    val infoType: String = "",
    val title: String = "",
    val description: String = "",
    val status: String = "",
    val progressPercent: Int = 0,
    val isPublicRecognition: Boolean = false,
    val referenceId: String = "",
    val updatedAt: Timestamp = Timestamp.now()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "ownerUid" to ownerUid,
        "studentId" to studentId,
        "infoType" to infoType,
        "title" to title,
        "description" to description,
        "status" to status,
        "progressPercent" to progressPercent.coerceIn(0, 100),
        "isPublicRecognition" to isPublicRecognition,
        "referenceId" to referenceId,
        "updatedAt" to updatedAt
    )

    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): StudentInfoRecord = StudentInfoRecord(
            id = id,
            ownerUid = map["ownerUid"] as? String ?: "",
            studentId = map["studentId"] as? String ?: "",
            infoType = map["infoType"] as? String ?: "",
            title = map["title"] as? String ?: "",
            description = map["description"] as? String ?: "",
            status = map["status"] as? String ?: "",
            progressPercent = (map["progressPercent"] as? Number)?.toInt()?.coerceIn(0, 100) ?: 0,
            isPublicRecognition = map["isPublicRecognition"] as? Boolean ?: false,
            referenceId = map["referenceId"] as? String ?: "",
            updatedAt = map["updatedAt"] as? Timestamp ?: Timestamp.now()
        )
    }
}

@Keep
data class AcademicCalendarEvent(
    val id: String = "",
    val title: String = "",
    val eventType: String = "EVENT",
    val startDateIso: String = "",
    val endDateIso: String = "",
    val description: String = "",
    val audience: String = "ALL",
    val createdAt: Timestamp = Timestamp.now()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "title" to title,
        "eventType" to eventType,
        "startDateIso" to startDateIso,
        "endDateIso" to endDateIso,
        "description" to description,
        "audience" to audience,
        "createdAt" to createdAt
    )

    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): AcademicCalendarEvent = AcademicCalendarEvent(
            id = id,
            title = map["title"] as? String ?: "",
            eventType = map["eventType"] as? String ?: "EVENT",
            startDateIso = map["startDateIso"] as? String ?: "",
            endDateIso = map["endDateIso"] as? String ?: "",
            description = map["description"] as? String ?: "",
            audience = map["audience"] as? String ?: "ALL",
            createdAt = map["createdAt"] as? Timestamp ?: Timestamp.now()
        )
    }
}

// ============================================================================
// PURE COMPUTED SUMMARY MODELS (never persisted)
// ============================================================================

@Keep
data class StudentOverviewSummary(
    val fullName: String = "",
    val registrationNumber: String = "",
    val maskedAadhaar: String = "Not linked",
    val phone: String = "",
    val email: String = "",
    val accountStatus: String = "",
    val courseName: String = "",
    val batchName: String = "",
    val enrollmentDateIso: String = "",
    val assignedTeacherName: String = "",
    val assignedTeacherSubject: String = "",
    val academicSessionLabel: String = "",
    val mfaEnabled: Boolean = false,
    val linkedDeviceCount: Int = 0,
    val verifiedDocuments: Int = 0,
    val pendingDocuments: Int = 0,
    val rejectedDocuments: Int = 0,
    val verificationPosture: String = "PENDING"
)

@Keep
data class SkillCompetencyItem(
    val skillName: String = "",
    val scorePercent: Int = 0,
    val tier: String = "BEGINNER"
)

@Keep
data class AcademicGapItem(
    val subject: String = "",
    val reason: String = "",
    val scorePercent: Int = 0,
    val coveragePercent: Int = 0
)

@Keep
data class AcademicPerformanceSummary(
    val overallAveragePercent: Int = 0,
    val totalAssessments: Int = 0,
    val passedAssessments: Int = 0,
    val failedAssessments: Int = 0,
    val bestSubject: String = "",
    val weakestSubject: String = ""
)

@Keep
data class AcademicEligibilitySummary(
    val attendancePercent: Int = 0,
    val examPassed: Boolean = false,
    val feeCleared: Boolean = false,
    val eligible: Boolean = false,
    val reasons: List<String> = emptyList()
)

@Keep
data class AcademicTimelineEntry(
    val dateIso: String = "",
    val title: String = "",
    val detail: String = "",
    val category: String = "ACADEMIC"
)
