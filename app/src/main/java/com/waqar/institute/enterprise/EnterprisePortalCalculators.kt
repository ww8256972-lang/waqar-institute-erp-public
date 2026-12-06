package com.waqar.institute.enterprise

import com.example.data.model.AttendanceRecord
import com.example.data.model.BatchRecord
import com.example.data.model.CourseRecord
import com.example.data.model.ExamResult
import com.example.data.model.StaffMember
import com.example.data.model.StudentRecord
import com.example.data.model.UserProfile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pure, deterministic calculators for the Student read-only enterprise hubs.
 * Every function is side-effect free and safe for empty input, NaN and division by zero.
 */
object EnterprisePortalCalculators {

    const val TIER_BEGINNER = "BEGINNER"
    const val TIER_INTERMEDIATE = "INTERMEDIATE"
    const val TIER_PROFICIENT = "PROFICIENT"
    const val TIER_ADVANCED = "ADVANCED"

    const val MIN_ELIGIBLE_ATTENDANCE_PERCENT = 75
    private const val GAP_SCORE_THRESHOLD = 60.0
    private const val GAP_COVERAGE_THRESHOLD = 50
    private const val PASS_PERCENT = 40.0

    private fun dateIso(value: Date?): String =
        if (value == null) "" else SimpleDateFormat("yyyy-MM-dd", Locale.US).format(value)

    fun safePercent(numerator: Double, denominator: Double): Int {
        if (!numerator.isFinite() || !denominator.isFinite() || denominator <= 0.0) return 0
        val pct = (numerator / denominator) * 100.0
        if (!pct.isFinite()) return 0
        return pct.roundToInt().coerceIn(0, 100)
    }

    fun safeAverage(values: List<Double>): Double {
        val finite = values.filter { it.isFinite() }
        if (finite.isEmpty()) return 0.0
        return finite.average().coerceAtLeast(0.0)
    }

    /** Masks Aadhaar to last-4 form; accepts a full number, a masked label or an "Aadhaar: ..." segment. */
    fun maskAadhaar(raw: String): String {
        val segment = raw.substringAfter("Aadhaar", raw)
        val digits = segment.filter { it.isDigit() }
        return when {
            digits.length >= 12 -> "XXXX-XXXX-${digits.takeLast(4)}"
            digits.length == 4 -> "XXXX-XXXX-$digits"
            else -> "Not linked"
        }
    }

    fun computeOverviewSummary(
        student: StudentRecord?,
        profile: UserProfile?,
        documents: List<StudentDocumentRecord>,
        course: CourseRecord?,
        batch: BatchRecord?,
        assignedTeacher: StaffMember?,
        academicSessionLabel: String,
        linkedDeviceCount: Int
    ): StudentOverviewSummary {
        val verified = documents.count { it.status.equals("VERIFIED", ignoreCase = true) }
        val pending = documents.count { it.status.equals("PENDING", ignoreCase = true) }
        val rejected = documents.count { it.status.equals("REJECTED", ignoreCase = true) }
        val posture = when {
            documents.isEmpty() -> "PENDING"
            rejected > 0 -> "ACTION_REQUIRED"
            pending > 0 -> "PARTIAL"
            verified == documents.size -> "VERIFIED"
            else -> "PARTIAL"
        }
        return StudentOverviewSummary(
            fullName = student?.fullName ?: profile?.displayName.orEmpty(),
            registrationNumber = student?.enrollmentNo.orEmpty(),
            maskedAadhaar = maskAadhaar(student?.attachmentName.orEmpty()),
            phone = student?.phone?.ifBlank { profile?.phone.orEmpty() }.orEmpty(),
            email = student?.email?.ifBlank { profile?.email.orEmpty() }.orEmpty(),
            accountStatus = student?.status ?: if (profile != null) "ACTIVE" else "UNLINKED",
            courseName = student?.courseName?.ifBlank { course?.title.orEmpty() }.orEmpty(),
            batchName = student?.batchName?.ifBlank { batch?.name.orEmpty() }.orEmpty(),
            enrollmentDateIso = dateIso(student?.createdAt?.toDate()),
            assignedTeacherName = assignedTeacher?.fullName
                ?: batch?.batchAdminTeacherName?.ifBlank { batch?.teacherName.orEmpty() }.orEmpty(),
            assignedTeacherSubject = assignedTeacher?.let { "${it.designation} (${it.department})" }
                ?: batch?.courseName.orEmpty(),
            academicSessionLabel = academicSessionLabel,
            mfaEnabled = profile?.mfaEnabled == true,
            linkedDeviceCount = linkedDeviceCount.coerceAtLeast(0),
            verifiedDocuments = verified,
            pendingDocuments = pending,
            rejectedDocuments = rejected,
            verificationPosture = posture
        )
    }

    /** Per-subject chapter completion percentage from CHAPTER records. */
    fun computeSubjectProgress(records: List<StudentAcademicRecord>): Map<String, Int> {
        return records
            .filter { it.recordType.equals("CHAPTER", ignoreCase = true) && it.subject.isNotBlank() }
            .groupBy { it.subject.trim() }
            .mapValues { (_, rows) ->
                val completed = rows.count { it.chapterStatus.equals("COMPLETED", ignoreCase = true) }
                safePercent(completed.toDouble(), rows.size.toDouble())
            }
    }

    /** Completed chapters / total chapters across every subject. */
    fun computeSyllabusCoverage(records: List<StudentAcademicRecord>): Int {
        val chapters = records.filter { it.recordType.equals("CHAPTER", ignoreCase = true) }
        if (chapters.isEmpty()) return 0
        val completed = chapters.count { it.chapterStatus.equals("COMPLETED", ignoreCase = true) }
        return safePercent(completed.toDouble(), chapters.size.toDouble())
    }

    fun tierForScore(scorePercent: Int): String = when {
        scorePercent >= 85 -> TIER_ADVANCED
        scorePercent >= 70 -> TIER_PROFICIENT
        scorePercent >= 50 -> TIER_INTERMEDIATE
        else -> TIER_BEGINNER
    }

    /** Skill tier per subject from practical + viva + internal + assignment scores, plus exams. */
    fun computeSkillMatrix(
        records: List<StudentAcademicRecord>,
        examResults: List<ExamResult> = emptyList()
    ): List<SkillCompetencyItem> {
        val scored = records.filter {
            it.maxScore > 0.0 && it.subject.isNotBlank() &&
                it.recordType.uppercase() in setOf("PRACTICAL", "VIVA", "INTERNAL", "ASSIGNMENT")
        }
        val items = scored.groupBy { it.subject.trim() }
            .map { (subject, rows) ->
                val score = safeAverage(rows.map { it.scorePercent })
                val pct = score.roundToInt().coerceIn(0, 100)
                SkillCompetencyItem(skillName = subject, scorePercent = pct, tier = tierForScore(pct))
            }
            .sortedByDescending { it.scorePercent }
            .toMutableList()

        val examPercents = examResults.mapNotNull { res ->
            if (res.totalMarks > 0) safePercent(res.marksObtained.toDouble(), res.totalMarks.toDouble()).toDouble() else null
        }
        if (examPercents.isNotEmpty()) {
            val pct = safeAverage(examPercents).roundToInt().coerceIn(0, 100)
            items.add(SkillCompetencyItem(skillName = "Examinations", scorePercent = pct, tier = tierForScore(pct)))
        }
        return items
    }

    /** Weak subjects/chapters: score below 60% or coverage below 50%. */
    fun detectAcademicGaps(records: List<StudentAcademicRecord>): List<AcademicGapItem> {
        val chapters = records.filter { it.recordType.equals("CHAPTER", ignoreCase = true) }
        val scored = records.filter { it.maxScore > 0.0 }
        val subjects = (chapters.map { it.subject } + scored.map { it.subject })
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        return subjects.mapNotNull { subject ->
            val subjectChapters = chapters.filter { it.subject.trim().equals(subject, true) }
            val coverage = if (subjectChapters.isEmpty()) {
                0
            } else {
                safePercent(
                    subjectChapters.count { it.chapterStatus.equals("COMPLETED", true) }.toDouble(),
                    subjectChapters.size.toDouble()
                )
            }
            val score = safeAverage(scored.filter { it.subject.trim().equals(subject, true) }.map { it.scorePercent })
            val lowScore = scored.any { it.subject.trim().equals(subject, true) } && score < GAP_SCORE_THRESHOLD
            val lowCoverage = subjectChapters.isNotEmpty() && coverage < GAP_COVERAGE_THRESHOLD
            if (!lowScore && !lowCoverage) return@mapNotNull null
            val reason = when {
                lowScore && lowCoverage -> "Low score and low syllabus coverage"
                lowScore -> "Average score below ${GAP_SCORE_THRESHOLD.toInt()}%"
                else -> "Syllabus coverage below $GAP_COVERAGE_THRESHOLD%"
            }
            AcademicGapItem(
                subject = subject,
                reason = reason,
                scorePercent = score.roundToInt().coerceIn(0, 100),
                coveragePercent = coverage
            )
        }.sortedBy { it.scorePercent }
    }

    fun computePerformanceSummary(
        records: List<StudentAcademicRecord>,
        examResults: List<ExamResult> = emptyList()
    ): AcademicPerformanceSummary {
        val recordPercents = records.filter { it.maxScore > 0.0 }.map { it.scorePercent }
        val examPercents = examResults.mapNotNull {
            if (it.totalMarks > 0) safePercent(it.marksObtained.toDouble(), it.totalMarks.toDouble()).toDouble() else null
        }
        val all = recordPercents + examPercents
        val passed = all.count { it >= PASS_PERCENT }
        val bySubject = records.filter { it.maxScore > 0.0 && it.subject.isNotBlank() }
            .groupBy { it.subject.trim() }
            .mapValues { (_, rows) -> safeAverage(rows.map { it.scorePercent }) }
            .filterValues { it > 0.0 }
        return AcademicPerformanceSummary(
            overallAveragePercent = safeAverage(all).roundToInt().coerceIn(0, 100),
            totalAssessments = all.size,
            passedAssessments = passed,
            failedAssessments = all.size - passed,
            bestSubject = bySubject.maxByOrNull { it.value }?.key.orEmpty(),
            weakestSubject = bySubject.minByOrNull { it.value }?.key.orEmpty()
        )
    }

    fun computeEligibility(
        attendancePercent: Int,
        examPassed: Boolean,
        feeCleared: Boolean
    ): AcademicEligibilitySummary {
        val reasons = mutableListOf<String>()
        val safeAttendance = attendancePercent.coerceIn(0, 100)
        if (safeAttendance < MIN_ELIGIBLE_ATTENDANCE_PERCENT) {
            reasons.add("Attendance $safeAttendance% is below the $MIN_ELIGIBLE_ATTENDANCE_PERCENT% requirement")
        }
        if (!examPassed) reasons.add("No passed examination recorded")
        if (!feeCleared) reasons.add("Outstanding fee balance")
        return AcademicEligibilitySummary(
            attendancePercent = safeAttendance,
            examPassed = examPassed,
            feeCleared = feeCleared,
            eligible = reasons.isEmpty(),
            reasons = reasons
        )
    }

    fun computeAttendancePercent(records: List<AttendanceRecord>): Int {
        val studentRows = records.filter {
            it.targetType.equals("STUDENT", ignoreCase = true)
        }
        if (studentRows.isEmpty()) return 0
        val attended = studentRows.count {
            it.status.equals("PRESENT", true) || it.status.equals("LATE", true)
        }
        return safePercent(attended.toDouble(), studentRows.size.toDouble())
    }

    /** Weighted completion: syllabus 50%, exams 30%, practical/viva 20%. */
    fun computeCourseCompletion(
        records: List<StudentAcademicRecord>,
        examResults: List<ExamResult> = emptyList()
    ): Int {
        val coverage = computeSyllabusCoverage(records).toDouble()
        val examAvg = safeAverage(
            examResults.mapNotNull {
                if (it.totalMarks > 0) safePercent(it.marksObtained.toDouble(), it.totalMarks.toDouble()).toDouble() else null
            }
        )
        val practicalAvg = safeAverage(
            records.filter {
                it.maxScore > 0.0 && it.recordType.uppercase() in setOf("PRACTICAL", "VIVA")
            }.map { it.scorePercent }
        )
        val weighted = coverage * 0.5 + examAvg * 0.3 + practicalAvg * 0.2
        if (!weighted.isFinite()) return 0
        return weighted.roundToInt().coerceIn(0, 100)
    }

    /** Chronological (newest first) timeline merging exams, academic records, milestones and info records. */
    fun buildAcademicTimeline(
        records: List<StudentAcademicRecord>,
        examResults: List<ExamResult> = emptyList(),
        infoRecords: List<StudentInfoRecord> = emptyList()
    ): List<AcademicTimelineEntry> {
        val entries = mutableListOf<AcademicTimelineEntry>()
        records.forEach { row ->
            entries.add(
                AcademicTimelineEntry(
                    dateIso = dateIso(row.recordedAt.toDate()).ifBlank { row.evaluatedDateIso },
                    title = row.title.ifBlank { "${row.recordType}: ${row.subject}" },
                    detail = if (row.maxScore > 0.0) {
                        "${row.obtainedScore.toInt()}/${row.maxScore.toInt()} (${row.scorePercent.roundToInt()}%) ${row.remarks}".trim()
                    } else {
                        row.remarks
                    },
                    category = row.recordType.ifBlank { "ACADEMIC" }
                )
            )
        }
        examResults.forEach { res ->
            entries.add(
                AcademicTimelineEntry(
                    dateIso = dateIso(res.createdAt.toDate()),
                    title = res.examTitle.ifBlank { "Examination" },
                    detail = "${res.marksObtained}/${res.totalMarks} • ${res.grade} • ${res.status}",
                    category = "EXAM"
                )
            )
        }
        infoRecords.forEach { info ->
            entries.add(
                AcademicTimelineEntry(
                    dateIso = dateIso(info.updatedAt.toDate()),
                    title = info.title.ifBlank { info.infoType },
                    detail = info.description,
                    category = info.infoType.ifBlank { "INFO" }
                )
            )
        }
        return entries
            .filter { it.title.isNotBlank() || it.detail.isNotBlank() }
            .sortedByDescending { it.dateIso }
    }
}
