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
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Badge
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
import com.example.data.model.StaffMember
import com.example.ui.designsystem.GlassCard
import com.example.ui.designsystem.JetBrainsMono
import com.example.ui.designsystem.LocalRolePalette
import com.example.ui.designsystem.ShimmerButton
import com.example.ui.designsystem.WciColors
import com.example.viewmodel.InstituteUiState
import com.waqar.institute.enterprise.AdminEnterpriseCalculators
import com.waqar.institute.enterprise.AdminEnterpriseViewModel
import com.waqar.institute.enterprise.TeacherEnterpriseCalculators
import java.util.Locale

// ============================================================================
// Shared Part-2 Admin building blocks (file-private)
// ============================================================================

private data class A2FieldSpec(val key: String, val label: String, val optional: Boolean = false)

private data class ADecisionRequest(
    val kind: String, // academic | classroom | workflow
    val recordId: String,
    val label: String,
    val status: String
)

@Composable
private fun A2HubHeader(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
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
private fun A2FunctionCard(number: Int, title: String, content: @Composable ColumnScope.() -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .background(LocalRolePalette.current.tagBackground, RoundedCornerShape(999.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    "A$number",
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
private fun A2Row(label: String, value: String) {
    if (value.isBlank()) return
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textSecondary))
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, color = WciColors.textPrimary))
    }
}

@Composable
private fun A2Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textMuted))
}

@Composable
private fun A2Chip(label: String, color: Color = WciColors.Info) {
    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = color, fontWeight = FontWeight.Bold))
    }
}

@Composable
private fun A2Progress(label: String, percent: Int) {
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
private fun A2TeacherSelector(staff: List<StaffMember>, selected: StaffMember?, onSelect: (StaffMember) -> Unit) {
    if (staff.isEmpty()) {
        A2Hint("No teachers registered yet.")
        return
    }
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        staff.take(30).forEach { st ->
            com.example.ui.designsystem.LiquidPill(text = st.fullName, selected = selected?.id == st.id, onClick = { onSelect(st) })
        }
    }
}

@Composable
private fun A2FormDialog(
    title: String,
    fields: List<A2FieldSpec>,
    onDismiss: () -> Unit,
    onSubmit: (Map<String, String>) -> Unit
) {
    var values by remember(fields) { mutableStateOf(fields.associate { it.key to "" }) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WciColors.elevatedSurface,
        title = { Text(title, color = WciColors.textPrimary) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                text = "Save",
                enabled = fields.filterNot { it.optional }.all { !values[it.key].isNullOrBlank() },
                onClick = {
                    onSubmit(values)
                    onDismiss()
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = WciColors.textSecondary, fontWeight = FontWeight.Bold) } }
    )
}

@Composable
private fun ADecisionDialog(request: ADecisionRequest, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var remarks by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WciColors.elevatedSurface,
        title = { Text("${request.label} (${request.status})", color = WciColors.textPrimary) },
        text = {
            OutlinedTextField(
                value = remarks,
                onValueChange = { remarks = it },
                label = { Text("Admin Remarks") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            ShimmerButton(
                text = "Confirm ${request.status}",
                onClick = {
                    onConfirm(remarks)
                    onDismiss()
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = WciColors.textSecondary) } }
    )
}

// ============================================================================
// Hub A04: Teacher Administration (Admin functions 31-40)
// ============================================================================

@Composable
fun AdminTeacherAdminHub(state: InstituteUiState, modifier: Modifier = Modifier) {
    val adminVm: AdminEnterpriseViewModel = viewModel()
    val portal by adminVm.uiState.collectAsState()
    LaunchedEffect(state.userProfile?.uid, state.activePortalRole) {
        val uid = state.userProfile?.uid.orEmpty()
        if (uid.isNotBlank()) adminVm.bind(uid, state.activePortalRole)
    }
    val staff = state.staff
    var selectedTeacher by remember(staff) { mutableStateOf(staff.firstOrNull()) }
    var activeDialog by remember { mutableStateOf<String?>(null) }
    var decision by remember { mutableStateOf<ADecisionRequest?>(null) }

    val workloadRows = remember(staff, state.batches, portal.teacherAcademicOps, portal.teacherClassroomOps) {
        AdminEnterpriseCalculators.computeInstituteTeacherWorkloads(
            teachers = staff,
            batches = state.batches,
            academicOps = portal.teacherAcademicOps,
            classroomOps = portal.teacherClassroomOps
        )
    }
    val expiryAlerts = remember(portal.teacherProfileRecords) {
        AdminEnterpriseCalculators.computeExpiringTeacherDocuments(portal.teacherProfileRecords)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { A2HubHeader("Teacher Administration", "Admin master control over HR, workload and clearance", Icons.Default.Badge) }
        portal.statusMessage?.let { msg -> item { Text(msg, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.Info)) } }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Teacher selector", style = MaterialTheme.typography.labelLarge.copy(color = WciColors.textSecondary))
                A2TeacherSelector(staff, selectedTeacher) { selectedTeacher = it }
            }
        }
        item {
            A2FunctionCard(31, "Teacher Profile Completion Monitoring") {
                if (staff.isEmpty()) {
                    A2Hint("No teachers registered.")
                } else {
                    staff.take(10).forEach { st ->
                        val summary = TeacherEnterpriseCalculators.computeProfileSummary(
                            portal.teacherProfileRecords.filter { it.teacherUid == st.id }
                        )
                        A2Progress(
                            "${st.fullName} • ${summary.verificationPosture}",
                            TeacherEnterpriseCalculators.computeProfileCompletion(st, null)
                        )
                    }
                }
            }
        }
        item {
            A2FunctionCard(32, "Teacher Qualification Verification") {
                TeacherProfileRows(portal.teacherProfileRecords.filter { it.recordType.equals("QUALIFICATION", true) }, adminVm)
                ShimmerButton(text = "Add / Verify Qualification", enabled = selectedTeacher != null, onClick = { activeDialog = "QUALIFICATION" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            A2FunctionCard(33, "Teacher Experience Verification") {
                TeacherProfileRows(portal.teacherProfileRecords.filter { it.recordType.equals("EXPERIENCE", true) }, adminVm)
                ShimmerButton(text = "Add / Verify Experience", enabled = selectedTeacher != null, onClick = { activeDialog = "EXPERIENCE" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            A2FunctionCard(34, "Teacher Document Expiry Management") {
                if (expiryAlerts.isEmpty()) {
                    A2Hint("No expired or soon-expiring teacher documents.")
                } else {
                    expiryAlerts.forEach { alert ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${alert.documentType} • ${alert.expiryDateIso}", style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary), modifier = Modifier.weight(1f))
                            A2Chip(if (alert.isExpired) "EXPIRED" else "${alert.daysRemaining}d left", if (alert.isExpired) WciColors.Danger else WciColors.Warning)
                        }
                    }
                }
                ShimmerButton(text = "Add / Renew Teacher Document", enabled = selectedTeacher != null, onClick = { activeDialog = "DOCUMENT" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            A2FunctionCard(35, "Teacher Contract Administration") {
                TeacherProfileRows(portal.teacherProfileRecords.filter { it.recordType.equals("CONTRACT", true) }, adminVm)
                ShimmerButton(text = "Add / Update Contract", enabled = selectedTeacher != null, onClick = { activeDialog = "CONTRACT" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            A2FunctionCard(36, "Teacher Employment History Management") {
                TeacherProfileRows(portal.teacherProfileRecords.filter { it.recordType.equals("EMPLOYMENT", true) }, adminVm)
                ShimmerButton(text = "Add Employment Entry", enabled = selectedTeacher != null, onClick = { activeDialog = "EMPLOYMENT" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            A2FunctionCard(37, "Teacher Service Book Management") {
                TeacherProfileRows(portal.teacherProfileRecords.filter { it.recordType.equals("SERVICE_BOOK", true) }, adminVm)
                ShimmerButton(text = "Append Service Book Entry", enabled = selectedTeacher != null, onClick = { activeDialog = "SERVICE_BOOK" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            A2FunctionCard(38, "Teacher Profile Correction Approval") {
                val pending = portal.teacherWorkflowOps.filter {
                    it.opType.equals("WORK_REQUEST", true) || it.opType.equals("DEPARTMENT_HANDOVER", true)
                }
                if (pending.isEmpty()) {
                    A2Hint("No teacher profile correction/work requests.")
                } else {
                    pending.take(10).forEach { rec ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${rec.title} • ${rec.status}", style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary), modifier = Modifier.weight(1f))
                            TextButton(onClick = { decision = ADecisionRequest("workflow", rec.id, rec.title, "APPROVED") }) { Text("Approve", color = WciColors.Success) }
                            TextButton(onClick = { decision = ADecisionRequest("workflow", rec.id, rec.title, "REJECTED") }) { Text("Reject", color = WciColors.Danger) }
                        }
                    }
                }
            }
        }
        item {
            A2FunctionCard(39, "Teacher Workload Administration") {
                A2Hint("Admin-only institute-wide aggregation.")
                if (workloadRows.isEmpty()) {
                    A2Hint("No teachers to aggregate.")
                } else {
                    workloadRows.forEach { row ->
                        A2Row(row.teacherName, "Batches ${row.assignedBatchCount} • ${"%.1f".format(Locale.US, row.coverageHours)}h • ${row.labMinutes}m lab")
                        A2Progress("Workload score", row.workloadScore)
                    }
                }
            }
        }
        item {
            A2FunctionCard(40, "Teacher Exit Clearance Approval") {
                if (staff.isEmpty()) {
                    A2Hint("No teachers registered.")
                } else {
                    staff.take(10).forEach { st ->
                        val check = AdminEnterpriseCalculators.evaluateTeacherExitClearance(
                            teacher = st,
                            classroomOps = portal.teacherClassroomOps,
                            workflowOps = portal.teacherWorkflowOps
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(st.fullName, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary, fontWeight = FontWeight.Bold))
                                Text(
                                    if (check.blockingReasons.isEmpty()) "No blocking items" else check.blockingReasons.joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall.copy(color = if (check.approved) WciColors.Success else WciColors.Danger)
                                )
                            }
                            A2Chip(check.decisionLabel, if (check.approved) WciColors.Success else WciColors.Warning)
                            TextButton(onClick = { decision = ADecisionRequest("clearance", st.id, st.fullName, "CLEARED") }) { Text("Approve") }
                            TextButton(onClick = { decision = ADecisionRequest("clearance", st.id, st.fullName, "HOLD") }) { Text("Hold", color = WciColors.Warning) }
                        }
                    }
                }
            }
        }
    }

    val teacher = selectedTeacher
    when (activeDialog) {
        "QUALIFICATION", "EXPERIENCE", "CONTRACT", "EMPLOYMENT", "SERVICE_BOOK", "DOCUMENT" -> if (teacher != null) {
            val type = activeDialog.orEmpty()
            A2FormDialog(
                title = "Teacher $type",
                fields = listOf(
                    A2FieldSpec("title", "Title / Role"),
                    A2FieldSpec("org", "Organization / Institution", optional = true),
                    A2FieldSpec("number", "Document Number", optional = true),
                    A2FieldSpec("start", "Start Date (YYYY-MM-DD)", optional = true),
                    A2FieldSpec("end", "End / Expiry Date (YYYY-MM-DD)", optional = true)
                ),
                onDismiss = { activeDialog = null }
            ) { v ->
                adminVm.saveTeacherProfileRecord(
                    teacherUid = teacher.id,
                    recordType = type,
                    title = v["title"].orEmpty(),
                    organization = v["org"].orEmpty(),
                    documentNumber = v["number"].orEmpty(),
                    startDateIso = v["start"].orEmpty(),
                    endDateIso = v["end"].orEmpty()
                )
            }
        }
    }

    decision?.let { req ->
        ADecisionDialog(
            request = req,
            onDismiss = { decision = null }
        ) { remarks ->
            when (req.kind) {
                "workflow" -> adminVm.approveTeacherWorkflowRecord(req.recordId, req.status == "APPROVED", remarks)
                "clearance" -> adminVm.saveTeacherExitClearance(req.recordId, req.label, req.status == "CLEARED", remarks)
            }
        }
    }
}

@Composable
private fun TeacherProfileRows(records: List<com.waqar.institute.enterprise.TeacherProfileRecord>, adminVm: AdminEnterpriseViewModel) {
    if (records.isEmpty()) {
        A2Hint("No records yet.")
        return
    }
    records.take(10).forEach { rec ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(rec.title, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary, fontWeight = FontWeight.Bold))
                Text(
                    "${rec.organization}${if (rec.startDateIso.isBlank()) "" else " • ${rec.startDateIso}${if (rec.endDateIso.isBlank()) "" else " → ${rec.endDateIso}"}"}",
                    style = MaterialTheme.typography.labelSmall.copy(color = WciColors.textMuted)
                )
            }
            A2Chip(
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
// Hub A05: Academic & Classroom Control (Admin functions 41-50)
// ============================================================================

@Composable
fun AdminAcademicClassroomControlHub(state: InstituteUiState, modifier: Modifier = Modifier) {
    val adminVm: AdminEnterpriseViewModel = viewModel()
    val portal by adminVm.uiState.collectAsState()
    LaunchedEffect(state.userProfile?.uid, state.activePortalRole) {
        val uid = state.userProfile?.uid.orEmpty()
        if (uid.isNotBlank()) adminVm.bind(uid, state.activePortalRole)
    }
    var decision by remember { mutableStateOf<ADecisionRequest?>(null) }

    fun academicOf(type: String) = portal.teacherAcademicOps.filter { it.opType.equals(type, true) }
    fun classroomOf(vararg types: String) = portal.teacherClassroomOps.filter { op -> types.any { op.opType.equals(it, true) } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { A2HubHeader("Academic & Classroom Control", "Admin approvals over teacher academic and classroom operations", Icons.Default.Analytics) }
        portal.statusMessage?.let { msg -> item { Text(msg, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.Info)) } }

        item {
            A2FunctionCard(41, "Lesson Plan Approval") {
                AcademicRows(academicOf("LESSON_PLAN")) { rec, status ->
                    decision = ADecisionRequest("academic", rec.id, rec.subject.ifBlank { "Lesson plan" }, status)
                }
            }
        }
        item {
            A2FunctionCard(42, "Teaching Coverage Monitoring") {
                if (academicOf("COVERAGE").isEmpty()) {
                    A2Hint("No coverage entries logged yet.")
                } else {
                    academicOf("COVERAGE").take(15).forEach { rec ->
                        A2Row("${rec.subject} • ${rec.chapterName}", "${"%.1f".format(Locale.US, rec.hours)}h • ${rec.teacherUid.take(10)}")
                    }
                }
            }
        }
        item {
            A2FunctionCard(43, "Subject Completion Verification") {
                AcademicRows(academicOf("SUBJECT_COMPLETION")) { rec, status ->
                    decision = ADecisionRequest("academic", rec.id, rec.subject, status)
                }
            }
        }
        item {
            A2FunctionCard(44, "Practical Evaluation Moderation") {
                StudentAcademicRows(portal.academicRecords.filter { it.recordType.equals("PRACTICAL", true) }) { rec, verified ->
                    adminVm.verifyAcademicRecord(rec.id, verified)
                }
            }
        }
        item {
            A2FunctionCard(45, "Viva Assessment Moderation") {
                StudentAcademicRows(portal.academicRecords.filter { it.recordType.equals("VIVA", true) }) { rec, verified ->
                    adminVm.verifyAcademicRecord(rec.id, verified)
                }
            }
        }
        item {
            A2FunctionCard(46, "Internal Assessment Approval") {
                AcademicRows(academicOf("INTERNAL_MODERATION")) { rec, status ->
                    decision = ADecisionRequest("academic", rec.id, "Internal moderation", status)
                }
                StudentAcademicRows(portal.academicRecords.filter { it.recordType.equals("INTERNAL", true) }) { rec, verified ->
                    adminVm.verifyAcademicRecord(rec.id, verified)
                }
            }
        }
        item {
            A2FunctionCard(47, "Academic Intervention Approval") {
                AcademicRows(academicOf("INTERVENTION") + academicOf("REMEDIAL_FOLLOWUP")) { rec, status ->
                    decision = ADecisionRequest("academic", rec.id, rec.opType, status)
                }
            }
        }
        item {
            A2FunctionCard(48, "Syllabus Completion Approval") {
                AcademicRows(academicOf("SYLLABUS_VERIFICATION")) { rec, status ->
                    decision = ADecisionRequest("academic", rec.id, rec.subject, status)
                }
            }
        }
        item {
            A2FunctionCard(49, "Classroom Resource Allocation") {
                val rows = classroomOf("CLASSROOM_BOOKING", "LAB_BOOKING", "RESOURCE_REQUEST")
                if (rows.isEmpty()) {
                    A2Hint("No classroom/lab/resource requests.")
                } else {
                    rows.take(10).forEach { rec ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${rec.opType} • ${rec.roomOrLabName.ifBlank { rec.itemName }} • ${rec.dateIso}", style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary), modifier = Modifier.weight(1f))
                            A2Chip(rec.status, if (rec.status.equals("ALLOCATED", true)) WciColors.Success else WciColors.Warning)
                            TextButton(onClick = { decision = ADecisionRequest("classroom", rec.id, rec.opType, "ALLOCATED") }) { Text("Allocate") }
                            TextButton(onClick = { decision = ADecisionRequest("classroom", rec.id, rec.opType, "REJECTED") }) { Text("Reject", color = WciColors.Danger) }
                        }
                    }
                }
            }
        }
        item {
            A2FunctionCard(50, "Lab Equipment Administration") {
                val rows = classroomOf("EQUIPMENT_ISSUE", "EQUIPMENT_RETURN", "MAINTENANCE_REQUEST")
                if (rows.isEmpty()) {
                    A2Hint("No equipment or maintenance records.")
                } else {
                    rows.take(10).forEach { rec ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${rec.opType} • ${rec.itemName.ifBlank { rec.roomOrLabName }} x${rec.quantity}", style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary), modifier = Modifier.weight(1f))
                            A2Chip(rec.status, WciColors.Info)
                            TextButton(onClick = { decision = ADecisionRequest("classroom", rec.id, rec.opType, "VERIFIED") }) { Text("Verify") }
                            TextButton(onClick = { decision = ADecisionRequest("classroom", rec.id, rec.opType, "RESOLVED") }) { Text("Resolve") }
                        }
                    }
                }
            }
        }
    }

    decision?.let { req ->
        ADecisionDialog(
            request = req,
            onDismiss = { decision = null }
        ) { remarks ->
            when (req.kind) {
                "academic" -> adminVm.decideTeacherAcademicRecord(
                    req.recordId,
                    approve = req.status != "REJECTED",
                    remarks = remarks,
                    verified = req.status == "VERIFIED"
                )
                "classroom" -> adminVm.decideTeacherClassroomRecord(req.recordId, req.status, remarks)
            }
        }
    }
}

@Composable
private fun AcademicRows(
    records: List<com.waqar.institute.enterprise.TeacherAcademicOpRecord>,
    onDecision: (com.waqar.institute.enterprise.TeacherAcademicOpRecord, String) -> Unit
) {
    if (records.isEmpty()) {
        A2Hint("No matching records.")
        return
    }
    records.take(10).forEach { rec ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${rec.subject.ifBlank { rec.opType }} • ${rec.dateIso}", style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary, fontWeight = FontWeight.Bold))
                Text(rec.notes.take(80), style = MaterialTheme.typography.labelSmall.copy(color = WciColors.textMuted))
            }
            A2Chip(
                rec.status,
                when (rec.status.uppercase(Locale.US)) {
                    "APPROVED", "VERIFIED" -> WciColors.Success
                    "REJECTED" -> WciColors.Danger
                    else -> WciColors.Warning
                }
            )
            TextButton(onClick = { onDecision(rec, "APPROVED") }) { Text("Approve") }
            TextButton(onClick = { onDecision(rec, "REJECTED") }) { Text("Reject", color = WciColors.Danger) }
        }
    }
}

@Composable
private fun StudentAcademicRows(
    records: List<com.waqar.institute.enterprise.StudentAcademicRecord>,
    onVerify: (com.waqar.institute.enterprise.StudentAcademicRecord, Boolean) -> Unit
) {
    if (records.isEmpty()) {
        A2Hint("No matching student academic records.")
        return
    }
    records.take(10).forEach { rec ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${rec.subject} • ${rec.recordType}", style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary, fontWeight = FontWeight.Bold))
                Text("${rec.obtainedScore}/${rec.maxScore} • ${rec.remarks.take(60)}", style = MaterialTheme.typography.labelSmall.copy(color = WciColors.textMuted))
            }
            A2Chip(rec.verificationStatus, if (rec.verificationStatus.equals("VERIFIED", true)) WciColors.Success else WciColors.Warning)
            TextButton(onClick = { onVerify(rec, true) }) { Text("Verify") }
            TextButton(onClick = { onVerify(rec, false) }) { Text("Reject", color = WciColors.Danger) }
        }
    }
}
