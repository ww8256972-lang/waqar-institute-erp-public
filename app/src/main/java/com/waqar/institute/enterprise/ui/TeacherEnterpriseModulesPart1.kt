package com.waqar.institute.enterprise.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.BatchRecord
import com.example.data.model.PortalRole
import com.example.data.model.StudentRecord
import com.example.ui.designsystem.EmptyStateCard
import com.example.ui.designsystem.GlassCard
import com.example.ui.designsystem.JetBrainsMono
import com.example.ui.designsystem.LocalRolePalette
import com.example.ui.designsystem.ShimmerButton
import com.example.ui.designsystem.WciColors
import com.example.viewmodel.InstituteUiState
import com.waqar.institute.enterprise.ChapterTeachingProgressItem
import com.waqar.institute.enterprise.TeacherEnterpriseCalculators
import com.waqar.institute.enterprise.TeacherEnterpriseViewModel
import com.waqar.institute.enterprise.TeacherProfileRecord
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ============================================================================
// Shared teacher building blocks
// ============================================================================

private fun teacherTodayIso(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

private fun teacherShortDate(value: Date?): String =
    if (value == null) "" else SimpleDateFormat("dd MMM yyyy", Locale.US).format(value)

@Composable
private fun TeacherHubHeader(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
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
private fun TeacherFunctionCard(number: Int, title: String, content: @Composable ColumnScope.() -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .background(LocalRolePalette.current.tagBackground, RoundedCornerShape(999.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    "T$number",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.ExtraBold,
                        color = LocalRolePalette.current.start
                    )
                )
            }
            Text(title, style = MaterialTheme.typography.titleSmall.copy(color = WciColors.textPrimary, fontWeight = FontWeight.ExtraBold))
        }
        Spacer(modifier = Modifier.height(6.dp))
        content()
    }
}

@Composable
private fun TeacherInfoRow(label: String, value: String) {
    if (value.isBlank()) return
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textSecondary))
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, color = WciColors.textPrimary)
        )
    }
}

@Composable
private fun TeacherStatusChip(label: String, color: Color = WciColors.Info) {
    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = color, fontWeight = FontWeight.Bold))
    }
}

@Composable
private fun TeacherHint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textMuted))
}

@Composable
private fun TeacherProgress(label: String, percent: Int) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textSecondary))
            Text("$percent%", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, color = WciColors.Success, fontWeight = FontWeight.Bold))
        }
        LinearProgressIndicator(
            progress = { percent.coerceIn(0, 100) / 100f },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = WciColors.Success,
            trackColor = WciColors.cardInnerSurface
        )
    }
}

@Composable
private fun TeacherBatchSelector(batches: List<BatchRecord>, selected: BatchRecord?, onSelect: (BatchRecord) -> Unit) {
    if (batches.isEmpty()) {
        TeacherHint("No batch is assigned to you yet. Contact the Admin.")
        return
    }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        batches.forEach { batch ->
            com.example.ui.designsystem.LiquidPill(
                text = batch.name,
                selected = selected?.id == batch.id,
                onClick = { onSelect(batch) }
            )
        }
    }
}

@Composable
private fun TeacherStudentSelector(students: List<StudentRecord>, selected: StudentRecord?, onSelect: (StudentRecord) -> Unit) {
    if (students.isEmpty()) {
        TeacherHint("No student is enrolled in your assigned batches yet.")
        return
    }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        students.take(25).forEach { stu ->
            com.example.ui.designsystem.LiquidPill(
                text = stu.fullName,
                selected = selected?.id == stu.id,
                onClick = { onSelect(stu) }
            )
        }
    }
}

private data class TeacherFieldSpec(val key: String, val label: String, val numeric: Boolean = false, val optional: Boolean = false)

@Composable
private fun TeacherOpFormDialog(
    title: String,
    fields: List<TeacherFieldSpec>,
    submitLabel: String = "Submit",
    onDismiss: () -> Unit,
    onSubmit: (Map<String, String>) -> Unit
) {
    val values = remember(fields) {
        mutableStateOf(fields.associate { spec ->
            spec.key to if (spec.key.contains("date", true)) teacherTodayIso() else ""
        })
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WciColors.elevatedSurface,
        title = { Text(title, color = WciColors.textPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                fields.forEach { spec ->
                    OutlinedTextField(
                        value = values.value[spec.key].orEmpty(),
                        onValueChange = { raw ->
                            val clean = if (spec.numeric) raw.filter { it.isDigit() || it == '.' } else raw
                            values.value = values.value + (spec.key to clean)
                        },
                        label = { Text("${spec.label}${if (spec.optional) " (optional)" else " *"}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            val valid = fields.filterNot { it.optional }.all { !values.value[it.key].isNullOrBlank() }
            ShimmerButton(
                text = submitLabel,
                enabled = valid,
                onClick = {
                    onSubmit(values.value.toMap())
                    onDismiss()
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = WciColors.textSecondary, fontWeight = FontWeight.Bold) }
        }
    )
}

// ============================================================================
// Hub T01: Professional Profile (functions 1-10, HR read-only)
// ============================================================================

@Composable
fun TeacherProfessionalProfileHub(state: InstituteUiState, modifier: Modifier = Modifier) {
    val teacherVm: TeacherEnterpriseViewModel = viewModel()
    val portal by teacherVm.uiState.collectAsState()
    LaunchedEffect(state.userProfile?.uid, state.activePortalRole) {
        val uid = state.userProfile?.uid.orEmpty()
        if (uid.isNotBlank()) teacherVm.bind(uid, state.activePortalRole)
    }
    val linkedId = state.userProfile?.linkedEntityId.orEmpty()
    val loginName = state.userProfile?.username.orEmpty()
    val displayName = state.userProfile?.displayName.orEmpty()
    val staff = state.staff.firstOrNull {
        (linkedId.isNotBlank() && it.id.equals(linkedId, true)) ||
            (loginName.isNotBlank() && it.teacherUsername.equals(loginName, true)) ||
            (displayName.isNotBlank() && it.fullName.equals(displayName, true))
    }
    val profile = state.userProfile
    val completion = TeacherEnterpriseCalculators.computeProfileCompletion(staff, profile)
    val summary = TeacherEnterpriseCalculators.computeProfileSummary(portal.profileRecords)

    fun recordsOf(type: String): List<TeacherProfileRecord> =
        portal.profileRecords.filter { it.recordType.equals(type, true) }.sortedByDescending { it.updatedAt.toDate() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { TeacherHubHeader("Professional Profile", "HR, contracts and verification are Admin-managed (read-only)", Icons.Default.Badge) }
        item {
            TeacherFunctionCard(1, "Teacher Profile Overview") {
                TeacherInfoRow("Name", staff?.fullName ?: profile?.displayName.orEmpty())
                TeacherInfoRow("Employee Code", staff?.employeeCode.orEmpty())
                TeacherInfoRow("Designation", staff?.designation.orEmpty())
                TeacherInfoRow("Department", staff?.department.orEmpty())
                TeacherInfoRow("Login", staff?.teacherUsername?.let { "@$it" }.orEmpty())
                TeacherProgress("Profile Completion", completion)
            }
        }
        item {
            TeacherFunctionCard(2, "Teacher Qualification Records") { ProfileRecordList(recordsOf("QUALIFICATION"), "No qualification record published by Admin yet.") }
        }
        item {
            TeacherFunctionCard(3, "Teacher Experience Records") { ProfileRecordList(recordsOf("EXPERIENCE"), "No experience record published by Admin yet.") }
        }
        item {
            TeacherFunctionCard(4, "Teacher Document Verification Status") { ProfileRecordList(recordsOf("DOCUMENT"), "No document verification record yet.") }
        }
        item {
            TeacherFunctionCard(5, "Teacher Contract Information") {
                ProfileRecordList(recordsOf("CONTRACT"), "No contract has been published.")
                TeacherHint("Contracts are created and edited only by the Institute Administration.")
            }
        }
        item {
            TeacherFunctionCard(6, "Teacher Employment History") { ProfileRecordList(recordsOf("EMPLOYMENT"), "No employment history published yet.") }
        }
        item {
            TeacherFunctionCard(7, "Teacher Digital Service Book") {
                val all = portal.profileRecords.sortedByDescending { it.startDateIso.ifBlank { it.updatedAt.toDate().toString() } }
                if (all.isEmpty()) {
                    TeacherHint("The digital service book is empty until Admin publishes your records.")
                } else {
                    all.forEach { rec ->
                        TeacherInfoRow(
                            "${rec.recordType} • ${rec.startDateIso.ifBlank { teacherShortDate(rec.updatedAt.toDate()) }}",
                            "${rec.title}${if (rec.endDateIso.isBlank()) "" else " → ${rec.endDateIso}"} [${rec.verificationStatus}]"
                        )
                    }
                }
            }
        }
        item {
            TeacherFunctionCard(8, "Teacher Profile Verification") {
                TeacherInfoRow("Verification Posture", summary.verificationPosture)
                TeacherInfoRow("Verified", summary.verifiedRecords.toString())
                TeacherInfoRow("Pending", summary.pendingRecords.toString())
                TeacherInfoRow("Rejected", summary.rejectedRecords.toString())
                if (summary.activeContractLabel.isNotBlank()) TeacherInfoRow("Active Contract", summary.activeContractLabel)
                if (summary.employmentTenureLabel.isNotBlank()) TeacherInfoRow("Tenure", summary.employmentTenureLabel)
            }
        }
        item {
            TeacherFunctionCard(9, "Teacher Document Locker") {
                val docs = recordsOf("DOCUMENT")
                if (docs.isEmpty()) {
                    TeacherHint("No documents tracked by the Institute yet.")
                } else {
                    docs.forEach { doc ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(doc.title, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary, fontWeight = FontWeight.Bold))
                                Text(
                                    "No: ${doc.documentNumber.ifBlank { "N/A" }} • Expiry: ${doc.endDateIso.ifBlank { "N/A" }}",
                                    style = MaterialTheme.typography.labelSmall.copy(color = WciColors.textMuted)
                                )
                            }
                            TeacherStatusChip(
                                doc.verificationStatus,
                                if (doc.verificationStatus.equals("VERIFIED", true)) WciColors.Success else WciColors.Warning
                            )
                        }
                    }
                }
            }
        }
        item {
            TeacherFunctionCard(10, "Teacher Account Activity History") {
                if (state.teacherAttendance.isEmpty() && state.sessions.isEmpty()) {
                    TeacherHint("No recent activity recorded yet.")
                } else {
                    state.teacherAttendance.take(20).forEach { rec ->
                        TeacherInfoRow("${rec.dateIso} • ${rec.status}", "In ${rec.checkInTimeIso.ifBlank { "--" }} Out ${rec.checkOutTimeIso.ifBlank { "--" }}")
                    }
                    state.sessions.take(20).forEach { session ->
                        TeacherInfoRow(teacherShortDate(session.createdAt.toDate()), "${session.deviceName} • active=${session.active}")
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileRecordList(records: List<TeacherProfileRecord>, emptyText: String) {
    if (records.isEmpty()) {
        TeacherHint(emptyText)
        return
    }
    records.forEach { rec ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(rec.title, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary, fontWeight = FontWeight.Bold))
                Text(
                    "${rec.organization}${if (rec.startDateIso.isBlank()) "" else " • ${rec.startDateIso}${if (rec.endDateIso.isBlank()) "" else " → ${rec.endDateIso}"}"}",
                    style = MaterialTheme.typography.labelSmall.copy(color = WciColors.textMuted)
                )
                if (rec.remarks.isNotBlank()) Text(rec.remarks, style = MaterialTheme.typography.labelSmall.copy(color = WciColors.textSecondary))
            }
            TeacherStatusChip(
                rec.verificationStatus,
                when (rec.verificationStatus.uppercase(Locale.US)) {
                    "VERIFIED" -> WciColors.Success
                    "REJECTED" -> WciColors.Danger
                    else -> WciColors.Warning
                }
            )
        }
    }
}

// ============================================================================
// Hub T02: Academic Management (functions 11-20, assigned batches, no self-approval)
// ============================================================================

@Composable
fun TeacherAcademicManagementHub(state: InstituteUiState, modifier: Modifier = Modifier) {
    val teacherVm: TeacherEnterpriseViewModel = viewModel()
    val portal by teacherVm.uiState.collectAsState()
    LaunchedEffect(state.userProfile?.uid, state.activePortalRole) {
        val uid = state.userProfile?.uid.orEmpty()
        if (uid.isNotBlank()) teacherVm.bind(uid, state.activePortalRole)
    }

    val batches = state.batches
    var selectedBatch by remember(batches) { mutableStateOf(batches.firstOrNull()) }
    val students = state.students
    var selectedStudent by remember(students) { mutableStateOf(students.firstOrNull()) }
    val allowedStudentIds = remember(students) { students.map { it.id }.toSet() }
    var activeDialog by remember { mutableStateOf<String?>(null) }

    val lessonPlans = portal.academicOps.filter { it.opType.equals("LESSON_PLAN", true) }
    val coverage = portal.academicOps.filter { it.opType.equals("COVERAGE", true) }
    val chapterProgress: List<ChapterTeachingProgressItem> =
        TeacherEnterpriseCalculators.computeChapterProgress(coverage, lessonPlans)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { TeacherHubHeader("Academic Management", "Assigned batches only • Admin approval required", Icons.Default.Assignment) }
        portal.statusMessage?.let { msg ->
            item { Text(msg, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.Info)) }
        }
        if (batches.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Assignment,
                    title = "No assigned batches",
                    subtitle = "Academic management becomes available once the Admin assigns you a batch."
                )
            }
        } else {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Select Assigned Batch", style = MaterialTheme.typography.labelLarge.copy(color = WciColors.textSecondary, fontWeight = FontWeight.Bold))
                    Spacer(modifier = Modifier.height(6.dp))
                    TeacherBatchSelector(batches = batches, selected = selectedBatch, onSelect = { selectedBatch = it })
                }
            }
        }

        item {
            TeacherFunctionCard(11, "Lesson Plan Management") {
                OpHistory(lessonPlans, "No lesson plan submitted yet.")
                ShimmerButton(
                    text = "New Lesson Plan",
                    enabled = selectedBatch != null,
                    onClick = { activeDialog = "LESSON_PLAN" },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        item {
            TeacherFunctionCard(12, "Teaching Coverage Register") {
                OpHistory(coverage, "No teaching coverage logged yet.")
                ShimmerButton(
                    text = "Log Coverage",
                    enabled = selectedBatch != null,
                    onClick = { activeDialog = "COVERAGE" },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        item {
            TeacherFunctionCard(13, "Chapter-Wise Teaching Progress") {
                if (chapterProgress.isEmpty()) {
                    TeacherHint("Progress is computed from your logged coverage and lesson plans - nothing yet.")
                } else {
                    chapterProgress.forEach { item ->
                        TeacherProgress("${item.subject} • ${item.chapterName} (${"%.1f".format(Locale.US, item.coverageHours)}h, ${item.plannedSessions} plans)", item.progressPercent)
                    }
                }
            }
        }
        item {
            TeacherFunctionCard(14, "Subject Completion Management") {
                OpHistory(portal.academicOps.filter { it.opType.equals("SUBJECT_COMPLETION", true) }, "No subject completion claim submitted yet.")
                ShimmerButton(text = "Submit Completion Claim", enabled = selectedBatch != null, onClick = { activeDialog = "SUBJECT_COMPLETION" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            TeacherFunctionCard(15, "Practical Evaluation Register") {
                TeacherStudentSelector(students = students, selected = selectedStudent, onSelect = { selectedStudent = it })
                TeacherHint("Submitted evaluations are written to the student's portal academic records.")
                ShimmerButton(
                    text = "Evaluate Practical",
                    enabled = selectedStudent != null && allowedStudentIds.isNotEmpty(),
                    onClick = { activeDialog = "PRACTICAL" },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        item {
            TeacherFunctionCard(16, "Viva Evaluation Register") {
                TeacherStudentSelector(students = students, selected = selectedStudent, onSelect = { selectedStudent = it })
                TeacherHint("Submitted viva scores are written to the student's portal academic records.")
                ShimmerButton(
                    text = "Evaluate Viva",
                    enabled = selectedStudent != null && allowedStudentIds.isNotEmpty(),
                    onClick = { activeDialog = "VIVA" },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        item {
            TeacherFunctionCard(17, "Internal Assessment Moderation") {
                OpHistory(portal.academicOps.filter { it.opType.equals("INTERNAL_MODERATION", true) }, "No moderation submitted yet.")
                ShimmerButton(text = "Submit Moderation", enabled = selectedBatch != null, onClick = { activeDialog = "INTERNAL_MODERATION" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            TeacherFunctionCard(18, "Student Remedial Follow-Up") {
                TeacherStudentSelector(students = students, selected = selectedStudent, onSelect = { selectedStudent = it })
                OpHistory(portal.academicOps.filter { it.opType.equals("REMEDIAL_FOLLOWUP", true) }, "No remedial session logged yet.")
                ShimmerButton(text = "Log Remedial Session", enabled = selectedStudent != null, onClick = { activeDialog = "REMEDIAL" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            TeacherFunctionCard(19, "Academic Intervention Tracking") {
                TeacherStudentSelector(students = students, selected = selectedStudent, onSelect = { selectedStudent = it })
                OpHistory(portal.academicOps.filter { it.opType.equals("INTERVENTION", true) }, "No intervention plan logged yet.")
                ShimmerButton(text = "Log Intervention Plan", enabled = selectedStudent != null, onClick = { activeDialog = "INTERVENTION" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            TeacherFunctionCard(20, "Syllabus Completion Verification") {
                OpHistory(portal.academicOps.filter { it.opType.equals("SYLLABUS_VERIFICATION", true) }, "No syllabus verification request submitted yet.")
                ShimmerButton(text = "Request Syllabus Verification", enabled = selectedBatch != null, onClick = { activeDialog = "SYLLABUS_VERIFICATION" }, modifier = Modifier.fillMaxWidth())
            }
        }
    }

    val batchId = selectedBatch?.id.orEmpty()
    val batchName = selectedBatch?.name.orEmpty()
    when (activeDialog) {
        "LESSON_PLAN" -> TeacherOpFormDialog(
            title = "New Lesson Plan",
            fields = listOf(
                TeacherFieldSpec("subject", "Subject"),
                TeacherFieldSpec("topic", "Topic"),
                TeacherFieldSpec("date", "Date (YYYY-MM-DD)"),
                TeacherFieldSpec("notes", "Notes", optional = true)
            ),
            onDismiss = { activeDialog = null }
        ) { values ->
            teacherVm.submitLessonPlan(batchId, batchName, values["subject"].orEmpty(), values["topic"].orEmpty(), values["date"].orEmpty(), values["notes"].orEmpty())
        }
        "COVERAGE" -> TeacherOpFormDialog(
            title = "Log Teaching Coverage",
            fields = listOf(
                TeacherFieldSpec("subject", "Subject"),
                TeacherFieldSpec("chapter", "Chapter"),
                TeacherFieldSpec("hours", "Hours", numeric = true),
                TeacherFieldSpec("date", "Date (YYYY-MM-DD)")
            ),
            onDismiss = { activeDialog = null }
        ) { values ->
            teacherVm.logTeachingCoverage(batchId, batchName, values["subject"].orEmpty(), values["chapter"].orEmpty(), values["hours"].orEmpty(), values["date"].orEmpty())
        }
        "SUBJECT_COMPLETION" -> TeacherOpFormDialog(
            title = "Subject Completion Claim",
            fields = listOf(TeacherFieldSpec("subject", "Subject"), TeacherFieldSpec("notes", "Notes", optional = true)),
            onDismiss = { activeDialog = null }
        ) { values -> teacherVm.submitSubjectCompletion(batchId, batchName, values["subject"].orEmpty(), values["notes"].orEmpty()) }
        "INTERNAL_MODERATION" -> TeacherOpFormDialog(
            title = "Internal Assessment Moderation",
            fields = listOf(TeacherFieldSpec("subject", "Subject"), TeacherFieldSpec("notes", "Moderation Notes")),
            onDismiss = { activeDialog = null }
        ) { values -> teacherVm.submitInternalModeration(batchId, batchName, values["subject"].orEmpty(), values["notes"].orEmpty()) }
        "PRACTICAL", "VIVA" -> {
            val isPractical = activeDialog == "PRACTICAL"
            val stu = selectedStudent
            TeacherOpFormDialog(
                title = if (isPractical) "Practical Evaluation" else "Viva Evaluation",
                fields = listOf(
                    TeacherFieldSpec("subject", "Subject"),
                    TeacherFieldSpec("obtained", "Obtained Score", numeric = true),
                    TeacherFieldSpec("max", "Maximum Score", numeric = true),
                    TeacherFieldSpec("remarks", "Remarks", optional = true)
                ),
                onDismiss = { activeDialog = null }
            ) { values ->
                if (stu != null) {
                    if (isPractical) {
                        teacherVm.submitPracticalEvaluation(stu.id, stu.fullName, allowedStudentIds, values["subject"].orEmpty(), values["obtained"].orEmpty(), values["max"].orEmpty(), values["remarks"].orEmpty())
                    } else {
                        teacherVm.submitVivaEvaluation(stu.id, stu.fullName, allowedStudentIds, values["subject"].orEmpty(), values["obtained"].orEmpty(), values["max"].orEmpty(), values["remarks"].orEmpty())
                    }
                }
            }
        }
        "REMEDIAL" -> {
            val stu = selectedStudent
            TeacherOpFormDialog(
                title = "Remedial Follow-Up",
                fields = listOf(TeacherFieldSpec("notes", "Session Notes")),
                onDismiss = { activeDialog = null }
            ) { values -> if (stu != null) teacherVm.logRemedialFollowUp(batchId, batchName, stu.id, stu.fullName, values["notes"].orEmpty()) }
        }
        "INTERVENTION" -> {
            val stu = selectedStudent
            TeacherOpFormDialog(
                title = "Academic Intervention Plan",
                fields = listOf(TeacherFieldSpec("notes", "Intervention Details")),
                onDismiss = { activeDialog = null }
            ) { values -> if (stu != null) teacherVm.logIntervention(batchId, batchName, stu.id, stu.fullName, values["notes"].orEmpty()) }
        }
        "SYLLABUS_VERIFICATION" -> TeacherOpFormDialog(
            title = "Syllabus Completion Verification",
            fields = listOf(TeacherFieldSpec("subject", "Subject"), TeacherFieldSpec("notes", "Notes", optional = true)),
            onDismiss = { activeDialog = null }
        ) { values -> teacherVm.submitSyllabusVerification(batchId, batchName, values["subject"].orEmpty(), values["notes"].orEmpty()) }
    }
}

@Composable
private fun OpHistory(records: List<com.waqar.institute.enterprise.TeacherAcademicOpRecord>, emptyText: String) {
    if (records.isEmpty()) {
        TeacherHint(emptyText)
        return
    }
    records.sortedByDescending { it.createdAt.toDate() }.take(5).forEach { rec ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${rec.subject.ifBlank { rec.studentName }.ifBlank { rec.opType }} • ${rec.dateIso}",
                style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary),
                modifier = Modifier.weight(1f)
            )
            TeacherStatusChip(
                rec.status,
                when (rec.status.uppercase(Locale.US)) {
                    "APPROVED", "VERIFIED" -> WciColors.Success
                    "REJECTED" -> WciColors.Danger
                    else -> WciColors.Warning
                }
            )
        }
    }
}

// ============================================================================
// Hub T03: Classroom & Lab - Part A (functions 21-25)
// ============================================================================

@Composable
fun TeacherClassroomLabPart1Hub(state: InstituteUiState, modifier: Modifier = Modifier) {
    val teacherVm: TeacherEnterpriseViewModel = viewModel()
    val portal by teacherVm.uiState.collectAsState()
    LaunchedEffect(state.userProfile?.uid, state.activePortalRole) {
        val uid = state.userProfile?.uid.orEmpty()
        if (uid.isNotBlank()) teacherVm.bind(uid, state.activePortalRole)
    }
    var activeDialog by remember { mutableStateOf<String?>(null) }
    val students = state.students
    var conductStudent by remember(students) { mutableStateOf(students.firstOrNull()) }
    val allowedStudentIds = remember(students) { students.map { it.id }.toSet() }

    fun opsOf(type: String) = portal.classroomOps.filter { it.opType.equals(type, true) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { TeacherHubHeader("Classroom & Lab - Part A", "Bookings and equipment registers (Admin allocates)", Icons.Default.Computer) }
        portal.statusMessage?.let { msg ->
            item { Text(msg, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.Info)) }
        }
        item {
            TeacherFunctionCard(21, "Classroom Resource Booking") {
                ClassroomHistory(opsOf("CLASSROOM_BOOKING"))
                ShimmerButton(text = "Request Classroom", onClick = { activeDialog = "CLASSROOM_BOOKING" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            TeacherFunctionCard(22, "Computer Lab Resource Booking") {
                ClassroomHistory(opsOf("LAB_BOOKING"))
                ShimmerButton(text = "Request Lab", onClick = { activeDialog = "LAB_BOOKING" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            TeacherFunctionCard(23, "Lab Equipment Issue Register") {
                ClassroomHistory(opsOf("EQUIPMENT_ISSUE"))
                ShimmerButton(text = "Log Equipment Issue", onClick = { activeDialog = "EQUIPMENT_ISSUE" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            TeacherFunctionCard(24, "Equipment Return Verification") {
                ClassroomHistory(opsOf("EQUIPMENT_RETURN"))
                ShimmerButton(text = "Log Equipment Return", onClick = { activeDialog = "EQUIPMENT_RETURN" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            TeacherFunctionCard(25, "Classroom Maintenance Requests") {
                ClassroomHistory(opsOf("MAINTENANCE_REQUEST"))
                ShimmerButton(text = "Request Maintenance", onClick = { activeDialog = "MAINTENANCE_REQUEST" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            TeacherFunctionCard(26, "Classroom Incident Register") {
                ClassroomHistory(opsOf("INCIDENT"))
                ShimmerButton(text = "Log Incident", onClick = { activeDialog = "INCIDENT" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            TeacherFunctionCard(27, "Student Classroom Conduct Records") {
                TeacherStudentSelector(students = students, selected = conductStudent, onSelect = { conductStudent = it })
                ClassroomHistory(opsOf("STUDENT_CONDUCT"))
                ShimmerButton(
                    text = "Log Conduct Note",
                    enabled = conductStudent != null && allowedStudentIds.isNotEmpty(),
                    onClick = { activeDialog = "STUDENT_CONDUCT" },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        item {
            TeacherFunctionCard(28, "Classroom Inventory Verification") {
                ClassroomHistory(opsOf("INVENTORY_CHECK"))
                ShimmerButton(text = "Submit Inventory Check", onClick = { activeDialog = "INVENTORY_CHECK" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            TeacherFunctionCard(29, "Lab Session Utilization Register") {
                ClassroomHistory(opsOf("LAB_UTILIZATION"))
                ShimmerButton(text = "Log Lab Utilization", onClick = { activeDialog = "LAB_UTILIZATION" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            TeacherFunctionCard(30, "Teaching Resource Management") {
                TeacherHint("Admin-allocated resources are shown through your request status below.")
                ClassroomHistory(opsOf("RESOURCE_REQUEST"))
                ShimmerButton(text = "Request Teaching Resource", onClick = { activeDialog = "RESOURCE_REQUEST" }, modifier = Modifier.fillMaxWidth())
            }
        }
    }

    when (activeDialog) {
        "CLASSROOM_BOOKING" -> TeacherOpFormDialog(
            title = "Classroom Booking Request",
            fields = listOf(
                TeacherFieldSpec("room", "Classroom"),
                TeacherFieldSpec("date", "Date (YYYY-MM-DD)"),
                TeacherFieldSpec("slot", "Time Slot"),
                TeacherFieldSpec("purpose", "Purpose")
            ),
            onDismiss = { activeDialog = null }
        ) { v -> teacherVm.requestClassroomBooking(v["room"].orEmpty(), v["date"].orEmpty(), v["slot"].orEmpty(), v["purpose"].orEmpty()) }
        "LAB_BOOKING" -> TeacherOpFormDialog(
            title = "Computer Lab Booking Request",
            fields = listOf(
                TeacherFieldSpec("lab", "Lab Name"),
                TeacherFieldSpec("pcs", "PC Count", numeric = true),
                TeacherFieldSpec("date", "Date (YYYY-MM-DD)"),
                TeacherFieldSpec("slot", "Time Slot")
            ),
            onDismiss = { activeDialog = null }
        ) { v -> teacherVm.requestLabBooking(v["lab"].orEmpty(), v["pcs"].orEmpty(), v["date"].orEmpty(), v["slot"].orEmpty()) }
        "EQUIPMENT_ISSUE" -> TeacherOpFormDialog(
            title = "Log Equipment Issue",
            fields = listOf(
                TeacherFieldSpec("item", "Equipment Item"),
                TeacherFieldSpec("qty", "Quantity", numeric = true),
                TeacherFieldSpec("batch", "Batch Name", optional = true),
                TeacherFieldSpec("date", "Date (YYYY-MM-DD)")
            ),
            onDismiss = { activeDialog = null }
        ) { v -> teacherVm.logEquipmentIssue(v["item"].orEmpty(), v["qty"].orEmpty(), v["batch"].orEmpty(), v["date"].orEmpty()) }
        "EQUIPMENT_RETURN" -> TeacherOpFormDialog(
            title = "Equipment Return",
            fields = listOf(
                TeacherFieldSpec("item", "Equipment Item"),
                TeacherFieldSpec("qty", "Quantity", numeric = true),
                TeacherFieldSpec("condition", "Condition Notes", optional = true)
            ),
            onDismiss = { activeDialog = null }
        ) { v -> teacherVm.logEquipmentReturn(v["item"].orEmpty(), v["qty"].orEmpty(), v["condition"].orEmpty()) }
        "MAINTENANCE_REQUEST" -> TeacherOpFormDialog(
            title = "Classroom Maintenance Request",
            fields = listOf(
                TeacherFieldSpec("room", "Room / Lab"),
                TeacherFieldSpec("issue", "Issue Description"),
                TeacherFieldSpec("priority", "Priority (LOW/MEDIUM/HIGH)", optional = true)
            ),
            onDismiss = { activeDialog = null }
        ) { v -> teacherVm.requestMaintenance(v["room"].orEmpty(), v["issue"].orEmpty(), v["priority"].orEmpty().ifBlank { "MEDIUM" }) }
        "INCIDENT" -> TeacherOpFormDialog(
            title = "Classroom Incident",
            fields = listOf(
                TeacherFieldSpec("room", "Room / Lab"),
                TeacherFieldSpec("batch", "Batch Name", optional = true),
                TeacherFieldSpec("severity", "Severity (LOW/MEDIUM/HIGH)", optional = true),
                TeacherFieldSpec("description", "Incident Description")
            ),
            onDismiss = { activeDialog = null }
        ) { v ->
            teacherVm.logClassroomIncident(
                v["room"].orEmpty(), v["batch"].orEmpty(),
                v["severity"].orEmpty().ifBlank { "MEDIUM" }, v["description"].orEmpty()
            )
        }
        "STUDENT_CONDUCT" -> TeacherOpFormDialog(
            title = "Student Conduct Note",
            fields = listOf(
                TeacherFieldSpec("batch", "Batch Name", optional = true),
                TeacherFieldSpec("note", "Conduct Note")
            ),
            onDismiss = { activeDialog = null }
        ) { v ->
            val stu = conductStudent
            if (stu != null) {
                teacherVm.logStudentConduct(stu.id, stu.fullName, allowedStudentIds, v["batch"].orEmpty(), v["note"].orEmpty())
            }
        }
        "INVENTORY_CHECK" -> TeacherOpFormDialog(
            title = "Classroom Inventory Verification",
            fields = listOf(
                TeacherFieldSpec("room", "Room / Lab"),
                TeacherFieldSpec("items", "Items Checked"),
                TeacherFieldSpec("discrepancies", "Discrepancies", optional = true)
            ),
            onDismiss = { activeDialog = null }
        ) { v -> teacherVm.submitInventoryCheck(v["room"].orEmpty(), v["items"].orEmpty(), v["discrepancies"].orEmpty()) }
        "LAB_UTILIZATION" -> TeacherOpFormDialog(
            title = "Lab Session Utilization",
            fields = listOf(
                TeacherFieldSpec("lab", "Lab Name"),
                TeacherFieldSpec("batch", "Batch Name", optional = true),
                TeacherFieldSpec("pcs", "PCs Used", numeric = true),
                TeacherFieldSpec("mins", "Duration (minutes)", numeric = true)
            ),
            onDismiss = { activeDialog = null }
        ) { v ->
            teacherVm.logLabUtilization(
                v["lab"].orEmpty(), v["batch"].orEmpty(), v["pcs"].orEmpty(), v["mins"].orEmpty()
            )
        }
        "RESOURCE_REQUEST" -> TeacherOpFormDialog(
            title = "Teaching Resource Request",
            fields = listOf(
                TeacherFieldSpec("resource", "Resource Name"),
                TeacherFieldSpec("purpose", "Purpose")
            ),
            onDismiss = { activeDialog = null }
        ) { v -> teacherVm.requestTeachingResource(v["resource"].orEmpty(), v["purpose"].orEmpty()) }
    }
}

@Composable
private fun ClassroomHistory(records: List<com.waqar.institute.enterprise.TeacherClassroomOpRecord>) {
    if (records.isEmpty()) {
        TeacherHint("No entries recorded yet.")
        return
    }
    records.sortedByDescending { it.updatedAt.toDate() }.take(5).forEach { rec ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${rec.roomOrLabName.ifBlank { rec.itemName }} • ${rec.dateIso}",
                style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary),
                modifier = Modifier.weight(1f)
            )
            TeacherStatusChip(
                rec.status,
                when (rec.status.uppercase(Locale.US)) {
                    "APPROVED", "ALLOCATED", "RETURNED" -> WciColors.Success
                    "REJECTED" -> WciColors.Danger
                    else -> WciColors.Warning
                }
            )
        }
    }
}