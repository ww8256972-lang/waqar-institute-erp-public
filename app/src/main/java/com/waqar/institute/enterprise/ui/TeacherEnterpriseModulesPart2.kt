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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import com.example.ui.designsystem.GlassCard
import com.example.ui.designsystem.JetBrainsMono
import com.example.ui.designsystem.LocalRolePalette
import com.example.ui.designsystem.ShimmerButton
import com.example.ui.designsystem.WciColors
import com.example.viewmodel.InstituteUiState
import com.waqar.institute.enterprise.TeacherEnterpriseCalculators
import com.waqar.institute.enterprise.TeacherEnterpriseViewModel
import com.waqar.institute.enterprise.TeacherPerformanceRecord
import com.waqar.institute.enterprise.TeacherWorkflowOpRecord
import java.util.Locale

// ============================================================================
// Part 2 shared building blocks (file-private to avoid clashing with Part 1)
// ============================================================================

private data class T2FieldSpec(val key: String, val label: String, val optional: Boolean = false)

@Composable
private fun T2HubHeader(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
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
private fun T2FunctionCard(number: Int, title: String, content: @Composable ColumnScope.() -> Unit) {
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
private fun T2Row(label: String, value: String) {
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
private fun T2Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textMuted))
}

@Composable
private fun T2Chip(label: String, color: Color = WciColors.Info) {
    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = color, fontWeight = FontWeight.Bold))
    }
}

@Composable
private fun T2FormDialog(
    title: String,
    fields: List<T2FieldSpec>,
    onDismiss: () -> Unit,
    onSubmit: (Map<String, String>) -> Unit
) {
    var values by remember(fields) { mutableStateOf(fields.associate { it.key to "" }) }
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
                        value = values[spec.key].orEmpty(),
                        onValueChange = { raw -> values = values + (spec.key to raw) },
                        label = { Text("${spec.label}${if (spec.optional) " (optional)" else " *"}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            ShimmerButton(
                text = "Submit",
                enabled = fields.filterNot { it.optional }.all { !values[it.key].isNullOrBlank() },
                onClick = {
                    onSubmit(values)
                    onDismiss()
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = WciColors.textSecondary, fontWeight = FontWeight.Bold) }
        }
    )
}

@Composable
private fun WorkflowHistory(records: List<TeacherWorkflowOpRecord>, emptyText: String) {
    if (records.isEmpty()) {
        T2Hint(emptyText)
        return
    }
    records.sortedByDescending { it.updatedAt.toDate() }.take(5).forEach { rec ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(rec.title, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary, fontWeight = FontWeight.Bold))
                Text(
                    "${rec.dateIso}${if (rec.adminRemarks.isBlank()) "" else " • Admin: ${rec.adminRemarks}"}",
                    style = MaterialTheme.typography.labelSmall.copy(color = WciColors.textMuted)
                )
            }
            T2Chip(
                rec.status,
                when (rec.status.uppercase(Locale.US)) {
                    "APPROVED", "VERIFIED", "RESOLVED", "CLEARED" -> WciColors.Success
                    "REJECTED" -> WciColors.Danger
                    "ESCALATED" -> WciColors.Warning
                    else -> WciColors.Info
                }
            )
        }
    }
}

@Composable
private fun PerformanceList(records: List<TeacherPerformanceRecord>, emptyText: String) {
    if (records.isEmpty()) {
        T2Hint(emptyText)
        return
    }
    records.sortedByDescending { it.updatedAt.toDate() }.forEach { rec ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(rec.title, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary, fontWeight = FontWeight.Bold))
                if (rec.summary.isNotBlank()) Text(rec.summary, style = MaterialTheme.typography.labelSmall.copy(color = WciColors.textSecondary))
                Text(
                    "${rec.periodLabel}${if (rec.periodLabel.isBlank()) "" else " • "}${rec.status}",
                    style = MaterialTheme.typography.labelSmall.copy(color = WciColors.textMuted)
                )
            }
            if (rec.scorePercent > 0) T2Chip("${rec.scorePercent}%", WciColors.Success)
        }
    }
}

// ============================================================================
// Hub T04: Teacher Workflow (functions 31-40)
// ============================================================================

@Composable
fun TeacherWorkflowHub(state: InstituteUiState, modifier: Modifier = Modifier) {
    val teacherVm: TeacherEnterpriseViewModel = viewModel()
    val portal by teacherVm.uiState.collectAsState()
    LaunchedEffect(state.userProfile?.uid, state.activePortalRole) {
        val uid = state.userProfile?.uid.orEmpty()
        if (uid.isNotBlank()) teacherVm.bind(uid, state.activePortalRole)
    }
    var activeDialog by remember { mutableStateOf<String?>(null) }

    fun opsOf(type: String): List<TeacherWorkflowOpRecord> =
        portal.workflowOps.filter { it.opType.equals(type, true) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { T2HubHeader("Teacher Workflow", "Requests, handovers, substitutions and grievances", Icons.Default.WorkOutline) }
        portal.statusMessage?.let { msg ->
            item { Text(msg, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.Info)) }
        }

        item {
            T2FunctionCard(31, "Teacher Work Request") {
                WorkflowHistory(opsOf("WORK_REQUEST"), "No work request submitted yet.")
                ShimmerButton(text = "Submit Work Request", onClick = { activeDialog = "WORK_REQUEST" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            T2FunctionCard(32, "Administrative Task Management") {
                WorkflowHistory(opsOf("ADMIN_TASK_UPDATE"), "No Admin-assigned task update yet.")
                ShimmerButton(text = "Post Task Progress", onClick = { activeDialog = "ADMIN_TASK_UPDATE" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            T2FunctionCard(33, "Task Escalation") {
                WorkflowHistory(opsOf("TASK_ESCALATION"), "No escalation raised.")
                ShimmerButton(text = "Escalate Task", onClick = { activeDialog = "TASK_ESCALATION" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            T2FunctionCard(34, "Department Handover") {
                WorkflowHistory(opsOf("DEPARTMENT_HANDOVER"), "No handover submitted.")
                ShimmerButton(text = "Submit Handover", onClick = { activeDialog = "DEPARTMENT_HANDOVER" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            T2FunctionCard(35, "Teacher Substitution Management") {
                WorkflowHistory(opsOf("SUBSTITUTION_REQUEST"), "No substitution request submitted.")
                ShimmerButton(text = "Request Substitution", onClick = { activeDialog = "SUBSTITUTION_REQUEST" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            T2FunctionCard(36, "Academic Calendar Conflict Reporting") {
                WorkflowHistory(opsOf("CALENDAR_CONFLICT"), "No calendar conflict reported.")
                ShimmerButton(text = "Report Conflict", onClick = { activeDialog = "CALENDAR_CONFLICT" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            T2FunctionCard(37, "Teacher Meeting Minutes") {
                WorkflowHistory(opsOf("MEETING_MINUTES"), "No meeting minutes logged.")
                ShimmerButton(text = "Log Meeting Minutes", onClick = { activeDialog = "MEETING_MINUTES" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            T2FunctionCard(38, "Department Circular Acknowledgement") {
                WorkflowHistory(opsOf("CIRCULAR_ACK"), "No circular acknowledged.")
                ShimmerButton(text = "Acknowledge Circular", onClick = { activeDialog = "CIRCULAR_ACK" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            T2FunctionCard(39, "Teacher Internal Helpdesk") {
                WorkflowHistory(opsOf("INTERNAL_HELPDESK"), "No helpdesk ticket raised.")
                ShimmerButton(text = "Raise Helpdesk Ticket", onClick = { activeDialog = "INTERNAL_HELPDESK" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            T2FunctionCard(40, "Teacher Grievance Tracking") {
                WorkflowHistory(opsOf("GRIEVANCE"), "No grievance submitted.")
                ShimmerButton(text = "Submit Grievance", onClick = { activeDialog = "GRIEVANCE" }, modifier = Modifier.fillMaxWidth())
            }
        }
    }

    when (activeDialog) {
        "WORK_REQUEST" -> T2FormDialog(
            title = "Teacher Work Request",
            fields = listOf(T2FieldSpec("title", "Request Title"), T2FieldSpec("description", "Details"), T2FieldSpec("priority", "Priority (LOW/MEDIUM/HIGH)", optional = true)),
            onDismiss = { activeDialog = null }
        ) { v -> teacherVm.submitWorkRequest(v["title"].orEmpty(), v["description"].orEmpty(), v["priority"].orEmpty().ifBlank { "MEDIUM" }) }
        "ADMIN_TASK_UPDATE" -> T2FormDialog(
            title = "Administrative Task Update",
            fields = listOf(T2FieldSpec("task", "Task Title"), T2FieldSpec("note", "Progress Note")),
            onDismiss = { activeDialog = null }
        ) { v -> teacherVm.submitAdminTaskUpdate(v["task"].orEmpty(), v["note"].orEmpty()) }
        "TASK_ESCALATION" -> T2FormDialog(
            title = "Task Escalation",
            fields = listOf(T2FieldSpec("task", "Task Title"), T2FieldSpec("reason", "Escalation Reason")),
            onDismiss = { activeDialog = null }
        ) { v -> teacherVm.escalateTask(v["task"].orEmpty(), v["reason"].orEmpty()) }
        "DEPARTMENT_HANDOVER" -> T2FormDialog(
            title = "Department Handover",
            fields = listOf(T2FieldSpec("title", "Handover Title"), T2FieldSpec("checklist", "Checklist Notes")),
            onDismiss = { activeDialog = null }
        ) { v -> teacherVm.submitDepartmentHandover(v["title"].orEmpty(), v["checklist"].orEmpty()) }
        "SUBSTITUTION_REQUEST" -> T2FormDialog(
            title = "Teacher Substitution Request",
            fields = listOf(
                T2FieldSpec("date", "Date (YYYY-MM-DD)"),
                T2FieldSpec("batch", "Batch Name"),
                T2FieldSpec("substitute", "Proposed Substitute"),
                T2FieldSpec("reason", "Reason")
            ),
            onDismiss = { activeDialog = null }
        ) { v -> teacherVm.requestSubstitution(v["date"].orEmpty(), v["batch"].orEmpty(), v["substitute"].orEmpty(), v["reason"].orEmpty()) }
        "CALENDAR_CONFLICT" -> T2FormDialog(
            title = "Academic Calendar Conflict",
            fields = listOf(T2FieldSpec("title", "Conflict Title"), T2FieldSpec("description", "Details"), T2FieldSpec("date", "Date (YYYY-MM-DD)")),
            onDismiss = { activeDialog = null }
        ) { v -> teacherVm.reportCalendarConflict(v["title"].orEmpty(), v["description"].orEmpty(), v["date"].orEmpty()) }
        "MEETING_MINUTES" -> T2FormDialog(
            title = "Meeting Minutes",
            fields = listOf(T2FieldSpec("title", "Meeting Title"), T2FieldSpec("minutes", "Minutes")),
            onDismiss = { activeDialog = null }
        ) { v -> teacherVm.logMeetingMinutes(v["title"].orEmpty(), v["minutes"].orEmpty()) }
        "CIRCULAR_ACK" -> T2FormDialog(
            title = "Circular Acknowledgement",
            fields = listOf(T2FieldSpec("circular", "Circular Title"), T2FieldSpec("note", "Note", optional = true)),
            onDismiss = { activeDialog = null }
        ) { v -> teacherVm.acknowledgeCircular(v["circular"].orEmpty(), v["note"].orEmpty()) }
        "INTERNAL_HELPDESK" -> T2FormDialog(
            title = "Internal Helpdesk Ticket",
            fields = listOf(T2FieldSpec("title", "Subject"), T2FieldSpec("description", "Issue Details"), T2FieldSpec("priority", "Priority (LOW/MEDIUM/HIGH)", optional = true)),
            onDismiss = { activeDialog = null }
        ) { v -> teacherVm.raiseInternalHelpdesk(v["title"].orEmpty(), v["description"].orEmpty(), v["priority"].orEmpty().ifBlank { "MEDIUM" }) }
        "GRIEVANCE" -> T2FormDialog(
            title = "Teacher Grievance",
            fields = listOf(T2FieldSpec("title", "Grievance Subject"), T2FieldSpec("description", "Details (visible to Admin only)")),
            onDismiss = { activeDialog = null }
        ) { v -> teacherVm.raiseGrievance(v["title"].orEmpty(), v["description"].orEmpty()) }
    }
}

// ============================================================================
// Hub T05: Performance & Development (functions 41-50, own teacher only)
// ============================================================================

@Composable
fun TeacherPerformanceDevHub(state: InstituteUiState, modifier: Modifier = Modifier) {
    val teacherVm: TeacherEnterpriseViewModel = viewModel()
    val portal by teacherVm.uiState.collectAsState()
    LaunchedEffect(state.userProfile?.uid, state.activePortalRole) {
        val uid = state.userProfile?.uid.orEmpty()
        if (uid.isNotBlank()) teacherVm.bind(uid, state.activePortalRole)
    }
    var activeDialog by remember { mutableStateOf<String?>(null) }

    fun perfOf(type: String): List<TeacherPerformanceRecord> =
        portal.performanceRecords.filter { it.recordType.equals(type, true) }

    val workload = teacherVm.computeWorkload(state.batches.size)
    val verification = TeacherEnterpriseCalculators.computeProfileSummary(portal.profileRecords)
    val pdLogs = portal.workflowOps.filter { it.opType.equals("PD_RECORD", true) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { T2HubHeader("Performance & Development", "Own-teacher records only • Admin-managed HR is read-only", Icons.Default.Analytics) }

        item { T2FunctionCard(41, "Teaching Quality Evaluation") { PerformanceList(perfOf("QUALITY_EVAL"), "No quality evaluation published by Admin yet.") } }
        item {
            T2FunctionCard(42, "Student Feedback Reports") {
                T2Hint("Only Admin-published anonymized aggregates are shown - never raw student names or UIDs.")
                PerformanceList(perfOf("FEEDBACK_SUMMARY"), "No anonymized feedback summary published yet.")
            }
        }
        item { T2FunctionCard(43, "Teacher Performance Review") { PerformanceList(perfOf("PERFORMANCE_REVIEW"), "No performance review published yet.") } }
        item {
            T2FunctionCard(44, "Professional Development Records") {
                PerformanceList(perfOf("TRAINING"), "No verified PD record yet.")
                WorkflowHistory(pdLogs, "No PD completion log submitted.")
                ShimmerButton(text = "Log PD Completion", onClick = { activeDialog = "PD_RECORD" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item { T2FunctionCard(45, "Teacher Training Records") { PerformanceList(perfOf("TRAINING"), "No training records published yet.") } }
        item { T2FunctionCard(46, "Teaching Observation Reports") { PerformanceList(perfOf("OBSERVATION"), "No observation report published yet.") } }
        item { T2FunctionCard(47, "Academic Improvement Plans") { PerformanceList(perfOf("IMPROVEMENT_PLAN"), "No improvement plan published yet.") } }
        item {
            T2FunctionCard(48, "Teacher Workload Analysis") {
                T2Row("Assigned Batches", workload.assignedBatchCount.toString())
                T2Row("Coverage Hours", "%.1f".format(Locale.US, workload.totalCoverageHours))
                T2Row("Lab Utilization", "${workload.labUtilizationMinutes} min")
                T2Row("Lesson Plans", workload.lessonPlanCount.toString())
                T2Row("Workload Score", "${workload.workloadScore}/100")
                T2Hint("Computed only from your own assigned batches, coverage and lab logs.")
            }
        }
        item {
            T2FunctionCard(49, "Teacher Record Verification") {
                T2Row("Verification Posture", verification.verificationPosture)
                T2Row("Verified Records", verification.verifiedRecords.toString())
                T2Row("Pending Records", verification.pendingRecords.toString())
                T2Row("Rejected Records", verification.rejectedRecords.toString())
                T2Hint("Aggregated from your own Admin-managed profile records.")
            }
        }
        item {
            T2FunctionCard(50, "Teacher Exit Clearance") {
                PerformanceList(perfOf("EXIT_CLEARANCE"), "Active Teacher - no exit clearance in progress.")
            }
        }
    }

    if (activeDialog == "PD_RECORD") {
        T2FormDialog(
            title = "Professional Development Completion Log",
            fields = listOf(T2FieldSpec("title", "Course / Workshop Title"), T2FieldSpec("description", "Completion Details")),
            onDismiss = { activeDialog = null }
        ) { v -> teacherVm.logPdRecord(v["title"].orEmpty(), v["description"].orEmpty()) }
    }
}
