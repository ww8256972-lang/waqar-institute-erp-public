package com.waqar.institute.enterprise.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.designsystem.EmptyStateCard
import com.example.ui.designsystem.GlassCard
import com.example.ui.designsystem.JetBrainsMono
import com.example.ui.designsystem.LocalRolePalette
import com.example.ui.designsystem.WciColors
import com.example.util.DocumentExportHelper
import com.example.viewmodel.InstituteUiState
import com.waqar.institute.enterprise.AcademicCalendarEvent
import com.waqar.institute.enterprise.EnterprisePortalCalculators
import com.waqar.institute.enterprise.EnterprisePortalViewModel
import com.waqar.institute.enterprise.StudentAcademicRecord
import com.waqar.institute.enterprise.StudentDocumentRecord
import com.waqar.institute.enterprise.StudentInfoRecord
import com.waqar.institute.enterprise.StudentServiceRecord
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ============================================================================
// Shared building blocks
// ============================================================================

private fun shortDate(value: Date?): String =
    if (value == null) "" else SimpleDateFormat("dd MMM yyyy", Locale.US).format(value)

private fun serviceStatusColor(status: String): Color = when (status.uppercase(Locale.US)) {
    "APPROVED", "COMPLETED" -> WciColors.Success
    "REJECTED" -> WciColors.Danger
    "IN_REVIEW" -> WciColors.Warning
    else -> WciColors.Info
}

private fun documentStatusColor(status: String): Color = when (status.uppercase(Locale.US)) {
    "VERIFIED" -> WciColors.Success
    "REJECTED" -> WciColors.Danger
    else -> WciColors.Warning
}

@Composable
private fun HubHeader(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    GlassCard(modifier = Modifier.fillMaxWidth(), strongSurface = true) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(imageVector = icon, contentDescription = title, tint = LocalRolePalette.current.start)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(color = WciColors.textPrimary, fontWeight = FontWeight.ExtraBold))
                Text(subtitle, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textMuted))
            }
        }
    }
}

@Composable
private fun FunctionCard(
    number: Int,
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .background(LocalRolePalette.current.tagBackground, RoundedCornerShape(999.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    "#$number",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.ExtraBold,
                        color = LocalRolePalette.current.start
                    )
                )
            }
            Text(
                title,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = WciColors.textPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        content()
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    if (value.isBlank()) return
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textSecondary))
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                color = WciColors.textPrimary
            )
        )
    }
}

@Composable
private fun StatusChip(label: String, color: Color = WciColors.Info) {
    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = color, fontWeight = FontWeight.Bold))
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textMuted))
}

@Composable
private fun PercentBar(label: String, percent: Int) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textSecondary))
            Text(
                "$percent%",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, color = WciColors.Success, fontWeight = FontWeight.Bold)
            )
        }
        LinearProgressIndicator(
            progress = { percent.coerceIn(0, 100) / 100f },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = WciColors.Success,
            trackColor = WciColors.cardInnerSurface
        )
    }
}

private fun documentStatusList(documents: List<StudentDocumentRecord>) =
    documents.sortedByDescending { it.updatedAt.toDate() }

private fun academicOf(records: List<StudentAcademicRecord>, type: String) =
    records.filter { it.recordType.equals(type, ignoreCase = true) }

private fun infoOf(records: List<StudentInfoRecord>, type: String) =
    records.filter { it.infoType.equals(type, ignoreCase = true) }

// ============================================================================
// Hub 1: My Academic Overview (functions 1-10, view only)
// ============================================================================

@Composable
fun StudentAcademicOverviewHub(state: InstituteUiState, modifier: Modifier = Modifier) {
    val enterpriseVm: EnterprisePortalViewModel = viewModel()
    val portal by enterpriseVm.uiState.collectAsState()
    LaunchedEffect(state.userProfile?.uid, state.activePortalRole) {
        val uid = state.userProfile?.uid.orEmpty()
        if (uid.isNotBlank()) enterpriseVm.bind(uid, state.activePortalRole)
    }
    val student = state.students.firstOrNull()
    val course = state.courses.firstOrNull { it.id == student?.courseId || it.title.equals(student?.courseName ?: "", true) }
    val batch = state.batches.firstOrNull { it.id == student?.batchId || it.name.equals(student?.batchName ?: "", true) }
    val teacher = state.staff.firstOrNull {
        it.id == batch?.teacherId || it.id == batch?.batchAdminTeacherId || it.fullName.equals(batch?.teacherName ?: "", true)
    }
    val overview = EnterprisePortalCalculators.computeOverviewSummary(
        student = student,
        profile = state.userProfile,
        documents = portal.documents,
        course = course,
        batch = batch,
        assignedTeacher = teacher,
        academicSessionLabel = state.preferences.academicSession,
        linkedDeviceCount = state.sessions.size
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { HubHeader("My Academic Overview", "View-only profile, course, batch and verification status", Icons.Default.Person) }

        item {
            FunctionCard(1, "Student Profile Overview") {
                InfoRow("Full Name", overview.fullName)
                InfoRow("Registration No", overview.registrationNumber)
                InfoRow("Aadhaar", overview.maskedAadhaar)
                InfoRow("Phone", overview.phone)
                InfoRow("Email", overview.email)
                InfoRow("Status", overview.accountStatus)
            }
        }
        item {
            FunctionCard(2, "Student Enrollment Details") {
                InfoRow("Admission Date", overview.enrollmentDateIso)
                InfoRow("Registration Number", overview.registrationNumber)
                InfoRow("Enrollment Status", overview.accountStatus)
                InfoRow("Fee Plan", "Total ${inr(student?.totalFeePaise ?: 0L)} • Paid ${inr(student?.paidFeePaise ?: 0L)} • Due ${inr(student?.dueFeePaise ?: 0L)}")
            }
        }
        item {
            FunctionCard(3, "Student ID Details") {
                val idDocs = portal.documents.filter { it.documentType.uppercase(Locale.US).contains("ID") }
                if (idDocs.isEmpty()) {
                    Hint("No ID card record published by the Institute yet.")
                } else {
                    idDocs.forEach { doc ->
                        InfoRow("ID Number", doc.documentNumber)
                        InfoRow("Issued", doc.issueDateIso)
                        InfoRow("Expiry", doc.expiryDateIso)
                        InfoRow("Renewal Status", doc.status)
                    }
                }
            }
        }
        item {
            FunctionCard(4, "Course Information") {
                InfoRow("Course", overview.courseName)
                InfoRow("Code", course?.code.orEmpty())
                InfoRow("Category", course?.category.orEmpty())
                InfoRow("Duration", course?.let { "${it.durationMonths} months" }.orEmpty())
                if (!course?.syllabusSummary.isNullOrBlank()) Hint(course.syllabusSummary)
            }
        }
        item {
            FunctionCard(5, "Batch Information") {
                InfoRow("Batch", overview.batchName)
                InfoRow("Schedule", batch?.let { "${it.daysOfWeek} ${it.startTime}-${it.endTime}" }.orEmpty())
                InfoRow("Room", batch?.roomName.orEmpty())
                InfoRow("Capacity", batch?.let { "${it.capacity} seats" }.orEmpty())
            }
        }
        item {
            FunctionCard(6, "Assigned Teacher Details") {
                InfoRow("Faculty", overview.assignedTeacherName)
                InfoRow("Subject / Department", overview.assignedTeacherSubject)
                Hint("Only public faculty details are shown (no personal contact or salary data).")
            }
        }
        item {
            FunctionCard(7, "Academic Session Details") {
                InfoRow("Current Session", overview.academicSessionLabel)
                val terms = portal.calendarEvents.filter { it.eventType.equals("TERM", true) || it.eventType.equals("SESSION", true) }
                if (terms.isEmpty()) {
                    Hint("Session start/end dates have not been published by the Institute.")
                } else {
                    terms.forEach { term ->
                        InfoRow(term.title.ifBlank { "Term" }, "${term.startDateIso} → ${term.endDateIso}")
                    }
                }
            }
        }
        item {
            FunctionCard(8, "Student Document Status") {
                val docs = documentStatusList(portal.documents)
                if (docs.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.Info,
                        title = "No documents tracked yet",
                        subtitle = "Documents uploaded and verified by the Institute Administration will appear here."
                    )
                } else {
                    docs.forEach { doc ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(doc.documentType.ifBlank { "Document" }, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary, fontWeight = FontWeight.Bold))
                                Text(
                                    "Expiry: ${doc.expiryDateIso.ifBlank { "N/A" }} • ${shortDate(doc.updatedAt.toDate())}",
                                    style = MaterialTheme.typography.labelSmall.copy(color = WciColors.textMuted)
                                )
                            }
                            StatusChip(doc.status, documentStatusColor(doc.status))
                        }
                    }
                }
            }
        }
        item {
            FunctionCard(9, "Student Verification Status") {
                InfoRow("Verification Posture", overview.verificationPosture)
                InfoRow("Verified Documents", overview.verifiedDocuments.toString())
                InfoRow("Pending Documents", overview.pendingDocuments.toString())
                InfoRow("Rejected Documents", overview.rejectedDocuments.toString())
            }
        }
        item {
            FunctionCard(10, "Student Account Status") {
                InfoRow("Account State", overview.accountStatus)
                InfoRow("MFA Enabled", if (overview.mfaEnabled) "Yes" else "No")
                InfoRow("Linked Devices", overview.linkedDeviceCount.toString())
                Hint("Read-only: account changes are handled by the Institute Administration.")
            }
        }
    }
}

// ============================================================================
// Hub 2: Academic Records (functions 11-20, view only)
// ============================================================================

@Composable
fun StudentAcademicRecordsHub(state: InstituteUiState, modifier: Modifier = Modifier) {
    val enterpriseVm: EnterprisePortalViewModel = viewModel()
    val portal by enterpriseVm.uiState.collectAsState()
    LaunchedEffect(state.userProfile?.uid, state.activePortalRole) {
        val uid = state.userProfile?.uid.orEmpty()
        if (uid.isNotBlank()) enterpriseVm.bind(uid, state.activePortalRole)
    }
    val records = portal.academicRecords
    val subjectProgress = EnterprisePortalCalculators.computeSubjectProgress(records)
    val coverage = EnterprisePortalCalculators.computeSyllabusCoverage(records)
    val skillMatrix = EnterprisePortalCalculators.computeSkillMatrix(records, state.examResults)
    val gaps = EnterprisePortalCalculators.detectAcademicGaps(records)
    val chapters = academicOf(records, "CHAPTER")
    val milestones = academicOf(records, "MILESTONE")

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { HubHeader("Academic Records", "View-only subject progress, practicals, viva and skill matrix", Icons.Default.MenuBook) }

        item {
            FunctionCard(11, "Subject-Wise Learning Progress") {
                if (subjectProgress.isEmpty()) Hint("No subject progress recorded yet.") else
                    subjectProgress.forEach { (subject, pct) -> PercentBar(subject, pct) }
            }
        }
        item {
            FunctionCard(12, "Chapter Completion Status") {
                if (chapters.isEmpty()) Hint("No chapter records published yet.") else
                    chapters.forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${row.subject}: ${row.chapterName.ifBlank { row.title }}",
                                style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary),
                                modifier = Modifier.weight(1f)
                            )
                            StatusChip(
                                row.chapterStatus,
                                if (row.chapterStatus.equals("COMPLETED", true)) WciColors.Success else WciColors.Warning
                            )
                        }
                    }
            }
        }
        item {
            FunctionCard(13, "Practical Work Evaluation History") {
                val practicals = academicOf(records, "PRACTICAL")
                if (practicals.isEmpty()) Hint("No practical evaluations recorded yet.") else
                    practicals.forEach { row ->
                        InfoRow(row.title.ifBlank { row.subject }, "${row.obtainedScore.toInt()}/${row.maxScore.toInt()} • ${row.remarks}")
                    }
            }
        }
        item {
            FunctionCard(14, "Practical Lab Record Book") {
                val labs = records.filter { it.recordType.equals("LAB", true) || it.title.contains("lab", true) }
                if (labs.isEmpty()) Hint("No lab record entries yet.") else
                    labs.forEach { row ->
                        InfoRow(row.title.ifBlank { row.subject }, "${row.chapterStatus} • Verified by ${row.evaluatedBy.ifBlank { "Pending" }}")
                    }
            }
        }
        item {
            FunctionCard(15, "Viva Assessment History") {
                val vivas = academicOf(records, "VIVA")
                if (vivas.isEmpty()) Hint("No viva assessments recorded yet.") else
                    vivas.forEach { row -> InfoRow("${row.subject} ${row.evaluatedDateIso}".trim(), "${row.obtainedScore.toInt()}/${row.maxScore.toInt()} • ${row.remarks}") }
            }
        }
        item {
            FunctionCard(16, "Internal Assessment History") {
                val internals = academicOf(records, "INTERNAL")
                if (internals.isEmpty()) Hint("No internal assessments recorded yet.") else
                    internals.forEach { row -> InfoRow(row.title.ifBlank { row.subject }, "${row.scorePercent.toInt()}% • ${row.remarks}") }
            }
        }
        item {
            FunctionCard(17, "Skill Competency Matrix") {
                if (skillMatrix.isEmpty()) Hint("No competency scores available yet.") else
                    skillMatrix.forEach { item ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${item.skillName} • ${item.scorePercent}%", style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary))
                            StatusChip(
                                item.tier,
                                when (item.tier) {
                                    EnterprisePortalCalculators.TIER_ADVANCED -> WciColors.Success
                                    EnterprisePortalCalculators.TIER_PROFICIENT -> WciColors.Info
                                    EnterprisePortalCalculators.TIER_INTERMEDIATE -> WciColors.Warning
                                    else -> WciColors.Danger
                                }
                            )
                        }
                    }
            }
        }
        item {
            FunctionCard(18, "Learning Milestone History") {
                if (milestones.isEmpty()) Hint("No learning milestones published yet.") else
                    milestones.forEach { row ->
                        InfoRow(row.title.ifBlank { row.subject }, "${row.chapterStatus} • ${shortDate(row.recordedAt.toDate())}")
                    }
            }
        }
        item {
            FunctionCard(19, "Syllabus Coverage Report") {
                PercentBar("Overall Coverage", coverage)
                InfoRow("Chapters Completed", chapters.count { it.chapterStatus.equals("COMPLETED", true) }.toString())
                InfoRow("Chapters Tracked", chapters.size.toString())
            }
        }
        item {
            FunctionCard(20, "Academic Gap Report") {
                if (gaps.isEmpty()) {
                    Hint("No academic gaps detected (score and coverage thresholds met).")
                } else {
                    gaps.forEach { gap ->
                        InfoRow(gap.subject, "${gap.reason} • Score ${gap.scorePercent}% • Coverage ${gap.coveragePercent}%")
                    }
                }
            }
        }
    }
}

// ============================================================================
// Hub 3: Academic Performance (functions 21-30, view only)
// ============================================================================

@Composable
fun StudentAcademicPerformanceHub(state: InstituteUiState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val enterpriseVm: EnterprisePortalViewModel = viewModel()
    val portal by enterpriseVm.uiState.collectAsState()
    LaunchedEffect(state.userProfile?.uid, state.activePortalRole) {
        val uid = state.userProfile?.uid.orEmpty()
        if (uid.isNotBlank()) enterpriseVm.bind(uid, state.activePortalRole)
    }
    val student = state.students.firstOrNull()
    val records = portal.academicRecords
    val exams = state.examResults
    val summary = EnterprisePortalCalculators.computePerformanceSummary(records, exams)
    val attendancePercent = EnterprisePortalCalculators.computeAttendancePercent(state.attendance)
        .takeIf { it > 0 } ?: (student?.attendancePercent ?: 0)
    val examPassed = exams.any { it.totalMarks > 0 && it.marksObtained * 100 / it.totalMarks >= 40 }
    val feeCleared = (student?.dueFeePaise ?: 0L) <= 0L
    val eligibility = EnterprisePortalCalculators.computeEligibility(attendancePercent, examPassed, feeCleared)
    val completion = EnterprisePortalCalculators.computeCourseCompletion(records, exams)
    val timeline = EnterprisePortalCalculators.buildAcademicTimeline(records, exams, portal.infoRecords)
    val practicals = academicOf(records, "PRACTICAL")

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { HubHeader("Academic Performance", "View-only performance, eligibility, timeline and transcript", Icons.Default.Assessment) }

        item {
            FunctionCard(21, "Academic Performance Overview") {
                InfoRow("Overall Average", "${summary.overallAveragePercent}%")
                InfoRow("Assessments", summary.totalAssessments.toString())
                InfoRow("Passed / Failed", "${summary.passedAssessments} / ${summary.failedAssessments}")
            }
        }
        item {
            FunctionCard(22, "Subject-Wise Performance History") {
                val scored = records.filter { it.maxScore > 0.0 }.sortedBy { it.recordedAt.toDate() }
                if (scored.isEmpty()) Hint("No scored academic records yet.") else
                    scored.forEach { row ->
                        InfoRow("${row.subject} • ${shortDate(row.recordedAt.toDate())}", "${row.scorePercent.toInt()}%")
                    }
            }
        }
        item {
            FunctionCard(23, "Examination Performance History") {
                if (exams.isEmpty()) Hint("No server-graded exam results yet.") else
                    exams.forEach { res ->
                        InfoRow(res.examTitle.ifBlank { "Exam" }, "${res.marksObtained}/${res.totalMarks} • ${res.grade} • ${res.status}")
                    }
            }
        }
        item {
            FunctionCard(24, "Assignment Evaluation History") {
                val assignments = academicOf(records, "ASSIGNMENT")
                if (assignments.isEmpty()) Hint("No assignment evaluations yet.") else
                    assignments.forEach { row -> InfoRow(row.title.ifBlank { row.subject }, "${row.scorePercent.toInt()}% • ${row.remarks}") }
            }
        }
        item {
            FunctionCard(25, "Practical Assessment Reports") {
                if (practicals.isEmpty()) {
                    Hint("No practical assessments recorded yet.")
                } else {
                    val avg = EnterprisePortalCalculators.safeAverage(practicals.map { it.scorePercent })
                    InfoRow("Practical Average", "${avg.toInt()}%")
                    InfoRow("Completed", practicals.count { it.chapterStatus.equals("COMPLETED", true) }.toString())
                    InfoRow("Total", practicals.size.toString())
                }
            }
        }
        item {
            FunctionCard(26, "Academic Progress Timeline") {
                if (timeline.isEmpty()) Hint("No academic activity recorded yet.") else
                    timeline.take(25).forEach { entry ->
                        InfoRow("${entry.dateIso} • ${entry.category}", "${entry.title}${if (entry.detail.isBlank()) "" else " - ${entry.detail}"}")
                    }
            }
        }
        item {
            FunctionCard(27, "Course Completion Status") {
                PercentBar("Weighted Completion", completion)
                Hint("Weighted from syllabus coverage (50%), examinations (30%) and practical/viva (20%).")
            }
        }
        item {
            FunctionCard(28, "Academic Eligibility Status") {
                StatusChip(if (eligibility.eligible) "ELIGIBLE" else "NOT ELIGIBLE", if (eligibility.eligible) WciColors.Success else WciColors.Danger)
                Spacer(modifier = Modifier.height(4.dp))
                InfoRow("Attendance", "${eligibility.attendancePercent}%")
                InfoRow("Exam Passed", if (eligibility.examPassed) "Yes" else "No")
                InfoRow("Fee Cleared", if (eligibility.feeCleared) "Yes" else "No")
                eligibility.reasons.forEach { Hint("• $it") }
            }
        }
        item {
            FunctionCard(29, "Student Achievement Records") {
                val achievements = infoOf(portal.infoRecords, "ACHIEVEMENT")
                if (achievements.isEmpty()) Hint("No Admin-verified achievements yet.") else
                    achievements.forEach { row -> InfoRow(row.title, "${row.description} • ${row.status}") }
            }
        }
        item {
            FunctionCard(30, "Academic Transcript") {
                if (records.isEmpty() && exams.isEmpty()) {
                    Hint("No transcript data available yet.")
                } else {
                    records.filter { it.maxScore > 0.0 }.forEach { row ->
                        InfoRow(row.subject, "${row.title.ifBlank { row.recordType }} • ${row.scorePercent.toInt()}%")
                    }
                    exams.forEach { res ->
                        InfoRow(res.examTitle.ifBlank { "Exam" }, "${res.marksObtained}/${res.totalMarks} • ${res.grade}")
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    com.example.ui.designsystem.ShimmerButton(
                        text = "Share Read-Only Transcript",
                        onClick = {
                            val transcript = buildString {
                                appendLine("WAQAR COMPUTER INSTITUTE - ACADEMIC TRANSCRIPT")
                                appendLine("Student: ${student?.fullName.orEmpty()} (${student?.enrollmentNo.orEmpty()})")
                                appendLine("Generated: ${shortDate(Date())}")
                                records.filter { it.maxScore > 0.0 }.forEach { row ->
                                    appendLine("${row.subject} | ${row.recordType} | ${row.title} | ${row.obtainedScore}/${row.maxScore}")
                                }
                                exams.forEach { res ->
                                    appendLine("EXAM | ${res.examTitle} | ${res.marksObtained}/${res.totalMarks} | ${res.grade}")
                                }
                            }
                            DocumentExportHelper.exportAndShareTextOrJson(
                                context = context,
                                fileName = "Transcript_${student?.enrollmentNo.orEmpty().ifBlank { "student" }}.txt",
                                mimeType = "text/plain",
                                content = transcript
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

// ============================================================================
// Hub 4: Student Services - view only (functions 31-40, Admin-managed status)
// ============================================================================

private val SERVICE_FUNCTIONS = listOf(
    31 to ("HELPDESK_TICKET" to "Helpdesk Ticket Status"),
    32 to ("COMPLAINT" to "Complaint Status"),
    33 to ("RE_EVALUATION" to "Re-Evaluation Request Status"),
    34 to ("EXAM_CORRECTION" to "Examination Correction Status"),
    35 to ("ATTENDANCE_DISPUTE" to "Attendance Dispute Status"),
    36 to ("DOCUMENT_REISSUE" to "Document Request Status"),
    37 to ("TRANSFER_CERTIFICATE" to "Transfer Certificate Status"),
    38 to ("BONAFIDE_CERTIFICATE" to "Bonafide Certificate Status"),
    39 to ("COURSE_WITHDRAWAL" to "Course Withdrawal Status"),
    40 to ("BATCH_CHANGE" to "Batch Change Status")
)

@Composable
fun StudentServicesViewOnlyHub(state: InstituteUiState, modifier: Modifier = Modifier) {
    val enterpriseVm: EnterprisePortalViewModel = viewModel()
    val portal by enterpriseVm.uiState.collectAsState()
    LaunchedEffect(state.userProfile?.uid, state.activePortalRole) {
        val uid = state.userProfile?.uid.orEmpty()
        if (uid.isNotBlank()) enterpriseVm.bind(uid, state.activePortalRole)
    }
    val services = portal.serviceRecords

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { HubHeader("Student Services", "Admin-managed request status - view only", Icons.Default.SupportAgent) }
        item {
            Hint("Requests are raised and processed by the Institute Administration. Students can only view their status here.")
        }
        for ((number, pair) in SERVICE_FUNCTIONS) {
            val (serviceType, label) = pair
            item(key = "service_$number") {
                FunctionCard(number, label) {
                    val matches = services.filter { it.serviceType.equals(serviceType, true) }
                        .sortedByDescending { it.updatedAt.toDate() }
                    if (matches.isEmpty()) {
                        Hint("No $serviceType record published yet.")
                    } else {
                        matches.forEach { row ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(shortDate(row.updatedAt.toDate()), style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textSecondary))
                                StatusChip(row.status, serviceStatusColor(row.status))
                            }
                            if (row.adminRemarks.isNotBlank()) Hint("Admin remarks: ${row.adminRemarks}")
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// Hub 5: Student Information (functions 41-50, view only)
// ============================================================================

@Composable
fun StudentInformationHub(state: InstituteUiState, modifier: Modifier = Modifier) {
    val enterpriseVm: EnterprisePortalViewModel = viewModel()
    val portal by enterpriseVm.uiState.collectAsState()
    LaunchedEffect(state.userProfile?.uid, state.activePortalRole) {
        val uid = state.userProfile?.uid.orEmpty()
        if (uid.isNotBlank()) enterpriseVm.bind(uid, state.activePortalRole)
    }
    val student = state.students.firstOrNull()
    val attendancePercent = EnterprisePortalCalculators.computeAttendancePercent(state.attendance)
        .takeIf { it > 0 } ?: (student?.attendancePercent ?: 0)
    val calendar: List<AcademicCalendarEvent> = portal.calendarEvents
    val services: List<StudentServiceRecord> = portal.serviceRecords
    val cert = state.certificates.firstOrNull {
        it.studentId == student?.id || it.studentName.equals(student?.fullName ?: "", true)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { HubHeader("Student Information", "View-only attendance, notices, calendar and history", Icons.Default.Info) }

        item {
            FunctionCard(41, "Student Attendance History") {
                PercentBar("Attendance", attendancePercent)
                if (state.attendance.isEmpty()) {
                    Hint("No attendance records yet.")
                } else {
                    state.attendance.sortedByDescending { it.createdAt.toDate() }.take(20).forEach { row ->
                        InfoRow("${row.dateIso} • ${row.batchName.ifBlank { "General" }}", "${row.status} (${row.method})")
                    }
                }
            }
        }
        item {
            FunctionCard(42, "Student Notice Board") {
                if (state.announcements.isEmpty()) {
                    Hint("No notices published yet.")
                } else {
                    state.announcements.take(15).forEach { notice ->
                        InfoRow(notice.title, "${notice.priority} • ${shortDate(notice.createdAt.toDate())}")
                        if (notice.body.isNotBlank()) Hint(notice.body)
                    }
                }
            }
        }
        item {
            FunctionCard(43, "Notice Acknowledgement Status") {
                val acks = infoOf(portal.infoRecords, "NOTICE_ACK")
                if (acks.isEmpty()) Hint("No acknowledgement records yet.") else
                    acks.forEach { row -> InfoRow(row.title, "${row.status} • ${shortDate(row.updatedAt.toDate())}") }
            }
        }
        item {
            FunctionCard(44, "Academic Calendar") {
                if (calendar.isEmpty()) {
                    Hint("No calendar events published by the Institute yet.")
                } else {
                    calendar.take(25).forEach { event ->
                        InfoRow("${event.startDateIso}${if (event.endDateIso.isBlank()) "" else " → ${event.endDateIso}"} • ${event.eventType}", event.title)
                        if (event.description.isNotBlank()) Hint(event.description)
                    }
                }
            }
        }
        item {
            FunctionCard(45, "Student Participation History") {
                val rows = infoOf(portal.infoRecords, "PARTICIPATION")
                if (rows.isEmpty()) Hint("No participation records yet.") else
                    rows.forEach { row -> InfoRow(row.title, "${row.description} • ${row.status}") }
            }
        }
        item {
            FunctionCard(46, "Student Recognition Wall") {
                val rows = infoOf(portal.infoRecords, "RECOGNITION")
                if (rows.isEmpty()) Hint("No Institute recognitions yet.") else
                    rows.forEach { row -> InfoRow(row.title, "${row.description} • ${row.status}") }
            }
        }
        item {
            FunctionCard(47, "Student Goal Progress") {
                val rows = infoOf(portal.infoRecords, "GOAL")
                if (rows.isEmpty()) Hint("No goals tracked yet.") else
                    rows.forEach { row ->
                        PercentBar(row.title.ifBlank { "Goal" }, row.progressPercent)
                        if (row.description.isNotBlank()) Hint(row.description)
                    }
            }
        }
        item {
            FunctionCard(48, "Student Activity History") {
                val rows = infoOf(portal.infoRecords, "ACTIVITY")
                if (rows.isEmpty()) Hint("No activity records yet.") else
                    rows.sortedByDescending { it.updatedAt.toDate() }
                        .forEach { row -> InfoRow("${shortDate(row.updatedAt.toDate())} • ${row.title}", row.description) }
            }
        }
        item {
            FunctionCard(49, "Student Service History") {
                if (services.isEmpty()) {
                    Hint("No service history yet.")
                } else {
                    services.sortedByDescending { it.updatedAt.toDate() }.forEach { row ->
                        InfoRow("${shortDate(row.updatedAt.toDate())} • ${row.serviceType}", row.status)
                    }
                }
            }
        }
        item {
            FunctionCard(50, "Alumni Status Information") {
                if (student?.status.equals("ALUMNI", true)) {
                    InfoRow("Status", "ALUMNI")
                    InfoRow("Batch", student?.batchName.orEmpty())
                    InfoRow("Course", student?.courseName.orEmpty())
                    InfoRow("Certificate Ref", cert?.serialNo.orEmpty().ifBlank { "Pending issuance" })
                } else {
                    InfoRow("Status", "Active Student")
                    Hint("Alumni details appear after the Institute Administration converts the record.")
                }
            }
        }
    }
}

private fun inr(paise: Long): String = "\u20B9${paise / 100L}"
