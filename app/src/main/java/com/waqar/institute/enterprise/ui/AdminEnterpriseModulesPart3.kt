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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.designsystem.GlassCard
import com.example.ui.designsystem.JetBrainsMono
import com.example.ui.designsystem.LocalRolePalette
import com.example.ui.designsystem.ShimmerButton
import com.example.ui.designsystem.WciColors
import com.example.viewmodel.InstituteUiState
import com.example.viewmodel.InstituteViewModel
import com.waqar.institute.enterprise.AdminEnterpriseCalculators
import com.waqar.institute.enterprise.AdminEnterpriseViewModel
import com.waqar.institute.enterprise.ParentAdminRecord
import com.waqar.institute.enterprise.ParentServiceRecord
import java.util.Locale

// ============================================================================
// Shared Part-3 Admin building blocks (file-private)
// ============================================================================

private data class A3FieldSpec(val key: String, val label: String, val optional: Boolean = false)

@Composable
private fun A3HubHeader(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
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
private fun A3FunctionCard(number: Int, title: String, content: @Composable ColumnScope.() -> Unit) {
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
private fun A3Row(label: String, value: String) {
    if (value.isBlank()) return
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textSecondary))
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, color = WciColors.textPrimary))
    }
}

@Composable
private fun A3Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textMuted))
}

@Composable
private fun A3Chip(label: String, color: Color = WciColors.Info) {
    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = color, fontWeight = FontWeight.Bold))
    }
}

@Composable
private fun A3Progress(label: String, percent: Int) {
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
private fun A3FormDialog(
    title: String,
    fields: List<A3FieldSpec>,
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

private fun parentStatusColor(status: String): Color = when (status.uppercase(Locale.US)) {
    "VERIFIED", "APPROVED", "RESOLVED" -> WciColors.Success
    "REJECTED", "REVOKED", "SUSPENDED" -> WciColors.Danger
    else -> WciColors.Warning
}

@Composable
private fun ParentRecordRows(records: List<ParentAdminRecord>, type: String, adminVm: AdminEnterpriseViewModel) {
    val rows = records.filter { it.recordType.equals(type, true) }
    if (rows.isEmpty()) {
        A3Hint("No $type records yet.")
        return
    }
    rows.take(10).forEach { rec ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${rec.parentName} → ${rec.studentName.ifBlank { "General" }}", style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary, fontWeight = FontWeight.Bold))
                Text(rec.title.ifBlank { rec.relationship }, style = MaterialTheme.typography.labelSmall.copy(color = WciColors.textMuted))
            }
            A3Chip(rec.status, parentStatusColor(rec.status))
            if (rec.status.uppercase(Locale.US) in setOf("PENDING", "APPROVED")) {
                TextButton(onClick = { adminVm.saveParentAdminRecord(rec.parentUid, rec.parentName, rec.studentId, rec.studentName, type, rec.title, rec.relationship, "VERIFIED") }) {
                    Text("Verify", color = WciColors.Success)
                }
                TextButton(onClick = { adminVm.saveParentAdminRecord(rec.parentUid, rec.parentName, rec.studentId, rec.studentName, type, rec.title, rec.relationship, "REJECTED") }) {
                    Text("Reject", color = WciColors.Danger)
                }
            }
        }
    }
}

@Composable
private fun ParentServiceRows(records: List<ParentServiceRecord>, type: String, adminVm: AdminEnterpriseViewModel, decision: (ParentServiceRecord, String) -> Unit) {
    val rows = records.filter { it.serviceType.equals(type, true) }
    if (rows.isEmpty()) {
        A3Hint("No $type records yet.")
        return
    }
    rows.take(10).forEach { rec ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("${rec.parentName} • ${rec.adminRemarks.take(40)}", style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary), modifier = Modifier.weight(1f))
            A3Chip(rec.status, parentStatusColor(rec.status))
            TextButton(onClick = { decision(rec, "APPROVED") }) { Text("Approve") }
            TextButton(onClick = { decision(rec, "REJECTED") }) { Text("Reject", color = WciColors.Danger) }
        }
    }
}

// ============================================================================
// Hub A06: Parent & Guardian Administration (Admin functions 51-60)
// ============================================================================

@Composable
fun AdminParentGuardianHub(state: InstituteUiState, viewModel: InstituteViewModel, modifier: Modifier = Modifier) {
    val adminVm: AdminEnterpriseViewModel = viewModel()
    val portal by adminVm.uiState.collectAsState()
    LaunchedEffect(state.userProfile?.uid, state.activePortalRole) {
        val uid = state.userProfile?.uid.orEmpty()
        if (uid.isNotBlank()) adminVm.bind(uid, state.activePortalRole)
    }
    var activeDialog by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { A3HubHeader("Parent & Guardian Administration", "Admin-only guardian linking and verification - parents can never self-link", Icons.Default.FamilyRestroom) }
        portal.statusMessage?.let { msg -> item { Text(msg, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.Info)) } }

        item {
            A3FunctionCard(51, "Guardian Identity Verification") {
                ParentRecordRows(portal.parentAdminRecords, "GUARDIAN_IDENTITY", adminVm)
                ShimmerButton(text = "Record Guardian Identity", onClick = { activeDialog = "GUARDIAN_IDENTITY" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            A3FunctionCard(52, "Multiple Guardian Management") {
                if (state.guardians.isEmpty()) {
                    A3Hint("No guardian links yet.")
                } else {
                    state.guardians.take(10).forEach { g -> A3Row("${g.guardianName} (${g.relation})", "of ${g.studentName}") }
                }
                ShimmerButton(text = "Link Guardian & Parent Login", onClick = { activeDialog = "MULTI_GUARDIAN" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            A3FunctionCard(53, "Guardian Relationship Verification") {
                ParentRecordRows(portal.parentAdminRecords, "RELATIONSHIP_VERIFICATION", adminVm)
                ShimmerButton(text = "Record Relationship Check", onClick = { activeDialog = "RELATIONSHIP_VERIFICATION" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            A3FunctionCard(54, "Authorized Guardian Approval") {
                ParentRecordRows(portal.parentAdminRecords, "AUTHORIZED_GUARDIAN", adminVm)
                ShimmerButton(text = "Authorize Guardian", onClick = { activeDialog = "AUTHORIZED_GUARDIAN" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            A3FunctionCard(55, "Family Student Linking") {
                ParentRecordRows(portal.parentAdminRecords, "FAMILY_LINK", adminVm)
                ShimmerButton(text = "Link Guardian to Student", onClick = { activeDialog = "FAMILY_LINK" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            A3FunctionCard(56, "Guardian Access Permission Management") {
                ParentRecordRows(portal.parentAdminRecords, "ACCESS_PERMISSION", adminVm)
                ShimmerButton(text = "Configure Read Permissions", onClick = { activeDialog = "ACCESS_PERMISSION" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            A3FunctionCard(57, "Guardian Contact Change Approval") {
                ParentRecordRows(portal.parentAdminRecords, "CONTACT_CHANGE", adminVm)
            }
        }
        item {
            A3FunctionCard(58, "Parent Account Verification") {
                ParentRecordRows(portal.parentAdminRecords, "ACCOUNT_VERIFICATION", adminVm)
                ShimmerButton(text = "Record Account Verification", onClick = { activeDialog = "ACCOUNT_VERIFICATION" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            A3FunctionCard(59, "Parent Access History") {
                val parentLogs = remember(state.auditLogs) {
                    state.auditLogs.filter {
                        it.actorEmail.contains("parent", ignoreCase = true) || it.action.contains("PARENT", ignoreCase = true)
                    }.take(50)
                }
                if (parentLogs.isEmpty()) {
                    A3Hint("No parent activity in the bounded audit log yet.")
                } else {
                    parentLogs.forEach { log -> A3Row(log.action, "${log.actorEmail.substringBefore("@")} • ${log.severity}") }
                }
                A3Hint("Bounded to the 50 most recent Admin-readable audit entries.")
            }
        }
        item {
            A3FunctionCard(60, "Guardian Account Security Management") {
                ParentRecordRows(portal.parentAdminRecords, "SECURITY_ACTION", adminVm)
                state.sessions.take(10).forEach { sess ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${sess.deviceName} • active=${sess.active}", style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary), modifier = Modifier.weight(1f))
                        if (sess.active) TextButton(onClick = { viewModel.revokeSession(sess) }) { Text("Revoke", color = WciColors.Danger) }
                    }
                }
                ShimmerButton(text = "Log Security Action", onClick = { activeDialog = "SECURITY_ACTION" }, modifier = Modifier.fillMaxWidth())
            }
        }
    }

    when (activeDialog) {
        "GUARDIAN_IDENTITY", "RELATIONSHIP_VERIFICATION", "AUTHORIZED_GUARDIAN", "FAMILY_LINK", "CONTACT_CHANGE", "ACCOUNT_VERIFICATION", "SECURITY_ACTION" -> {
            val type = activeDialog.orEmpty()
            A3FormDialog(
                title = "Guardian $type",
                fields = listOf(
                    A3FieldSpec("parentUid", "Parent Auth UID"),
                    A3FieldSpec("parentName", "Parent Name"),
                    A3FieldSpec("studentId", "Student Record ID", optional = true),
                    A3FieldSpec("studentName", "Student Name", optional = true),
                    A3FieldSpec("title", "Title / Note", optional = true),
                    A3FieldSpec("relationship", "Relationship (Father/Mother/Guardian)", optional = true),
                    A3FieldSpec("status", "Status (PENDING/VERIFIED/APPROVED/REVOKED/SUSPENDED)", optional = true)
                ),
                onDismiss = { activeDialog = null }
            ) { v ->
                adminVm.saveParentAdminRecord(
                    parentUid = v["parentUid"].orEmpty(),
                    parentName = v["parentName"].orEmpty(),
                    studentId = v["studentId"].orEmpty(),
                    studentName = v["studentName"].orEmpty(),
                    recordType = type,
                    title = v["title"].orEmpty(),
                    relationship = v["relationship"].orEmpty(),
                    status = v["status"].orEmpty().ifBlank { "PENDING" }
                )
            }
        }
        "MULTI_GUARDIAN" -> {
            var guardianName by remember { mutableStateOf("") }
            var phone by remember { mutableStateOf("") }
            var studentName by remember { mutableStateOf(state.students.firstOrNull()?.fullName ?: "") }
            var parentUsername by remember { mutableStateOf("") }
            var parentPassword by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = WciColors.elevatedSurface,
                title = { Text("Link Guardian & Provision Parent Login", color = WciColors.textPrimary) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = guardianName, onValueChange = { guardianName = it }, label = { Text("Guardian Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Guardian Phone *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = studentName, onValueChange = { studentName = it }, label = { Text("Linked Student Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = parentUsername, onValueChange = { parentUsername = it }, label = { Text("Parent Username *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(
                            value = parentPassword,
                            onValueChange = { parentPassword = it },
                            label = { Text("Parent Password (10+ chars, upper/lower/number/symbol) *") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    ShimmerButton(
                        text = "Save Guardian & Login",
                        enabled = guardianName.isNotBlank() && phone.isNotBlank() && studentName.isNotBlank() &&
                            parentUsername.length >= 3 && parentPassword.length >= 10,
                        onClick = {
                            viewModel.saveGuardianLink(
                                guardianName = guardianName,
                                phone = phone,
                                email = "",
                                relation = "Guardian",
                                studentName = studentName,
                                ptmNotes = "Linked by Admin",
                                parentUsername = parentUsername,
                                parentPassword = parentPassword
                            )
                            adminVm.saveParentAdminRecord(
                                parentUid = "cred_$parentUsername",
                                parentName = guardianName,
                                studentId = state.students.firstOrNull { it.fullName.equals(studentName, true) }?.id.orEmpty(),
                                studentName = studentName,
                                recordType = "FAMILY_LINK",
                                title = "Guardian linked by Admin",
                                relationship = "Guardian",
                                status = "VERIFIED"
                            )
                            activeDialog = null
                        }
                    )
                },
                dismissButton = { TextButton(onClick = { activeDialog = null }) { Text("Cancel", color = WciColors.textSecondary) } }
            )
        }
        "ACCESS_PERMISSION" -> AccessPermissionDialog(
            onDismiss = { activeDialog = null },
            onSubmit = { parentUid, parentName, canAtt, canFees, canExams, canAlerts ->
                adminVm.saveParentAdminRecord(
                    parentUid = parentUid,
                    parentName = parentName,
                    recordType = "ACCESS_PERMISSION",
                    title = "Read permissions",
                    status = "VERIFIED",
                    canViewAttendance = canAtt,
                    canViewFees = canFees,
                    canViewExams = canExams,
                    canReceiveAlerts = canAlerts
                )
            }
        )
    }
}

@Composable
private fun AccessPermissionDialog(onDismiss: () -> Unit, onSubmit: (String, String, Boolean, Boolean, Boolean, Boolean) -> Unit) {
    var parentUid by remember { mutableStateOf("") }
    var parentName by remember { mutableStateOf("") }
    var canAttendance by remember { mutableStateOf(true) }
    var canFees by remember { mutableStateOf(false) }
    var canExams by remember { mutableStateOf(true) }
    var canAlerts by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WciColors.elevatedSurface,
        title = { Text("Guardian Read Permissions", color = WciColors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = parentUid, onValueChange = { parentUid = it }, label = { Text("Parent Auth UID *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = parentName, onValueChange = { parentName = it }, label = { Text("Parent Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                PermissionCheck("View Attendance", canAttendance) { canAttendance = it }
                PermissionCheck("View Fees", canFees) { canFees = it }
                PermissionCheck("View Exams", canExams) { canExams = it }
                PermissionCheck("Receive Alerts", canAlerts) { canAlerts = it }
            }
        },
        confirmButton = {
            ShimmerButton(
                text = "Save Permissions",
                enabled = parentUid.isNotBlank() && parentName.isNotBlank(),
                onClick = {
                    onSubmit(parentUid, parentName, canAttendance, canFees, canExams, canAlerts)
                    onDismiss()
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = WciColors.textSecondary) } }
    )
}

@Composable
private fun PermissionCheck(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary))
    }
}

// ============================================================================
// Hub A07: Parent Requests & Communication (Admin functions 61-70)
// ============================================================================

private val PARENT_SERVICE_TYPES = listOf(
    61 to ("PARENT_HELPDESK" to "Parent Helpdesk Administration"),
    62 to ("COMPLAINT_ESCALATION" to "Parent Complaint Escalation"),
    63 to ("APPOINTMENT" to "Parent Appointment Administration"),
    64 to ("TEACHER_MEETING" to "Teacher Meeting Approval"),
    65 to ("MEETING_RESCHEDULE" to "Meeting Rescheduling Management"),
    66 to ("PARENT_FEEDBACK" to "Parent Feedback Administration"),
    67 to ("INFO_CORRECTION" to "Parent Information Correction Approval"),
    68 to ("DOCUMENT_VERIFICATION" to "Parent Document Verification"),
    69 to ("DIGITAL_CONSENT" to "Digital Consent Administration"),
    70 to ("TRIP_PERMISSION" to "Educational Trip Permission Approval")
)

@Composable
fun AdminParentRequestsCommHub(state: InstituteUiState, modifier: Modifier = Modifier) {
    val adminVm: AdminEnterpriseViewModel = viewModel()
    val portal by adminVm.uiState.collectAsState()
    LaunchedEffect(state.userProfile?.uid, state.activePortalRole) {
        val uid = state.userProfile?.uid.orEmpty()
        if (uid.isNotBlank()) adminVm.bind(uid, state.activePortalRole)
    }
    var activeDialog by remember { mutableStateOf<String?>(null) }
    var decision by remember { mutableStateOf<Pair<ParentServiceRecord, String>?>(null) }
    var createType by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { A3HubHeader("Parent Requests & Communication", "Admin manages every parent request and consent", Icons.Default.SupportAgent) }
        portal.statusMessage?.let { msg -> item { Text(msg, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.Info)) } }
        for ((number, pair) in PARENT_SERVICE_TYPES) {
            val (serviceType, label) = pair
            item(key = "parent_service_$number") {
                A3FunctionCard(number, label) {
                    ParentServiceRows(portal.parentServiceRecords, serviceType, adminVm) { rec, status -> decision = rec to status }
                    ShimmerButton(
                        text = "Create $serviceType",
                        onClick = { createType = serviceType },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    createType?.let { type ->
        A3FormDialog(
            title = "Create $type",
            fields = listOf(A3FieldSpec("uid", "Parent Auth UID"), A3FieldSpec("name", "Parent Name"), A3FieldSpec("studentId", "Student Record ID", optional = true)),
            onDismiss = { createType = null }
        ) { v -> adminVm.createParentServiceRecord(v["uid"].orEmpty(), v["name"].orEmpty(), v["studentId"].orEmpty(), type) }
    }

    decision?.let { (rec, status) ->
        A3FormDialog(
            title = "${rec.serviceType} → $status",
            fields = listOf(A3FieldSpec("remarks", "Admin Remarks", optional = true)),
            onDismiss = { decision = null }
        ) { v -> adminVm.updateParentServiceStatus(rec.id, status, v["remarks"].orEmpty()) }
    }
}

// ============================================================================
// Hub A08: Institutional Administration (Admin functions 71-80)
// ============================================================================

@Composable
fun AdminInstitutionalAdminHub(state: InstituteUiState, modifier: Modifier = Modifier) {
    val adminVm: AdminEnterpriseViewModel = viewModel()
    val portal by adminVm.uiState.collectAsState()
    LaunchedEffect(state.userProfile?.uid, state.activePortalRole) {
        val uid = state.userProfile?.uid.orEmpty()
        if (uid.isNotBlank()) adminVm.bind(uid, state.activePortalRole)
    }
    var activeDialog by remember { mutableStateOf<String?>(null) }
    var workflowDecision by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var classroomDecision by remember { mutableStateOf<Triple<String, String, String>?>(null) }

    val verification = remember(
        portal.documents, portal.academicRecords, portal.teacherProfileRecords,
        portal.parentAdminRecords, portal.teacherClassroomOps
    ) {
        AdminEnterpriseCalculators.computeInstitutionalVerificationSummary(
            studentDocuments = portal.documents,
            studentAcademicRecords = portal.academicRecords,
            teacherProfileRecords = portal.teacherProfileRecords,
            parentAdminRecords = portal.parentAdminRecords,
            classroomOps = portal.teacherClassroomOps
        )
    }
    val pendingWorkflows = portal.teacherWorkflowOps.filter {
        it.opType in setOf("GRIEVANCE", "DEPARTMENT_HANDOVER", "SUBSTITUTION_REQUEST", "CALENDAR_CONFLICT")
    }
    val incidents = portal.teacherClassroomOps.filter { it.opType.equals("INCIDENT", true) }
    val inventoryChecks = portal.teacherClassroomOps.filter { it.opType.equals("INVENTORY_CHECK", true) }
    val labOps = portal.teacherClassroomOps.filter { it.opType.equals("LAB_UTILIZATION", true) || it.opType.equals("LAB_BOOKING", true) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { A3HubHeader("Institutional Administration", "Workflow decisions, circulars and institute-wide verification", Icons.Default.AccountBalance) }
        portal.statusMessage?.let { msg -> item { Text(msg, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.Info)) } }

        item {
            A3FunctionCard(71, "Student Service Request Monitoring") {
                val services = portal.serviceRecords
                if (services.isEmpty()) {
                    A3Hint("No student service requests yet.")
                } else {
                    services.groupBy { it.status.uppercase(Locale.US) }.forEach { (status, rows) -> A3Row(status, rows.size.toString()) }
                    services.take(10).forEach { rec -> A3Row(rec.serviceType, rec.status) }
                }
            }
        }
        item {
            A3FunctionCard(72, "Teacher Grievance Administration") {
                WorkflowRows(pendingWorkflows.filter { it.opType.equals("GRIEVANCE", true) }) { rec, status ->
                    workflowDecision = Triple(rec.id, status, rec.title)
                }
            }
        }
        item {
            A3FunctionCard(73, "Department Handover Approval") {
                WorkflowRows(pendingWorkflows.filter { it.opType.equals("DEPARTMENT_HANDOVER", true) }) { rec, status ->
                    workflowDecision = Triple(rec.id, status, rec.title)
                }
            }
        }
        item {
            A3FunctionCard(74, "Teacher Substitution Approval") {
                WorkflowRows(pendingWorkflows.filter { it.opType.equals("SUBSTITUTION_REQUEST", true) }) { rec, status ->
                    workflowDecision = Triple(rec.id, status, rec.title)
                }
            }
        }
        item {
            A3FunctionCard(75, "Academic Calendar Conflict Management") {
                WorkflowRows(pendingWorkflows.filter { it.opType.equals("CALENDAR_CONFLICT", true) }) { rec, status ->
                    workflowDecision = Triple(rec.id, status, rec.title)
                }
                ShimmerButton(text = "Publish Academic Calendar Event", onClick = { activeDialog = "CALENDAR" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            A3FunctionCard(76, "Classroom Incident Monitoring") {
                if (incidents.isEmpty()) {
                    A3Hint("No classroom incidents logged.")
                } else {
                    incidents.take(10).forEach { rec ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${rec.roomOrLabName} • ${rec.purpose.take(40)}", style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary), modifier = Modifier.weight(1f))
                            A3Chip(rec.status, parentStatusColor(rec.status))
                            TextButton(onClick = { classroomDecision = Triple(rec.id, "INVESTIGATING", rec.purpose) }) { Text("Investigate") }
                            TextButton(onClick = { classroomDecision = Triple(rec.id, "RESOLVED", rec.purpose) }) { Text("Resolve") }
                        }
                    }
                }
            }
        }
        item {
            A3FunctionCard(77, "Classroom Inventory Verification") {
                if (inventoryChecks.isEmpty()) {
                    A3Hint("No inventory checks submitted.")
                } else {
                    inventoryChecks.take(10).forEach { rec ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${rec.roomOrLabName} • ${rec.dateIso}", style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary), modifier = Modifier.weight(1f))
                            A3Chip(rec.status, parentStatusColor(rec.status))
                            TextButton(onClick = { classroomDecision = Triple(rec.id, "VERIFIED", "Inventory verified") }) { Text("Verify") }
                            TextButton(onClick = { classroomDecision = Triple(rec.id, "DISCREPANCY_FLAGGED", "Discrepancy") }) { Text("Flag") }
                        }
                    }
                }
            }
        }
        item {
            A3FunctionCard(78, "Lab Session Administration") {
                if (labOps.isEmpty()) {
                    A3Hint("No lab sessions recorded.")
                } else {
                    labOps.take(10).forEach { rec ->
                        A3Row("${rec.opType} • ${rec.roomOrLabName}", "${rec.pcCount} PCs • ${rec.durationMinutes} min • ${rec.status}")
                    }
                }
            }
        }
        item {
            A3FunctionCard(79, "Department Circular Management") {
                val circulars = portal.institutionalAdminRecords.filter { it.recordType.equals("DEPARTMENT_CIRCULAR", true) }
                if (circulars.isEmpty()) {
                    A3Hint("No departmental circular published.")
                } else {
                    circulars.take(10).forEach { c -> A3Row(c.title, "${c.audience} • ${c.status}") }
                }
                val acks = portal.teacherWorkflowOps.filter { it.opType.equals("CIRCULAR_ACK", true) }
                A3Row("Teacher acknowledgements", acks.size.toString())
                ShimmerButton(text = "Publish Department Circular", onClick = { activeDialog = "CIRCULAR" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            A3FunctionCard(80, "Institutional Record Verification") {
                A3Progress("Overall verified", verification.overallVerifiedPercent)
                A3Row("Student Documents", "${verification.studentDocumentsVerified}/${verification.studentDocumentsTotal}")
                A3Row("Student Academic", "${verification.studentAcademicVerified}/${verification.studentAcademicTotal}")
                A3Row("Teacher Profiles", "${verification.teacherProfilesVerified}/${verification.teacherProfilesTotal}")
                A3Row("Guardian Identities", "${verification.guardianVerified}/${verification.guardianTotal}")
                A3Row("Inventory Checks", "${verification.inventoryVerified}/${verification.inventoryTotal}")
            }
        }
    }

    when (activeDialog) {
        "CALENDAR" -> A3FormDialog(
            title = "Publish Academic Calendar Event",
            fields = listOf(
                A3FieldSpec("title", "Event Title"),
                A3FieldSpec("type", "Type (EXAM/HOLIDAY/EVENT/TERM)", optional = true),
                A3FieldSpec("start", "Start Date (YYYY-MM-DD)"),
                A3FieldSpec("end", "End Date (YYYY-MM-DD)", optional = true),
                A3FieldSpec("description", "Description", optional = true)
            ),
            onDismiss = { activeDialog = null }
        ) { v ->
            adminVm.publishAcademicCalendarEvent(
                v["title"].orEmpty(), v["type"].orEmpty().ifBlank { "EVENT" },
                v["start"].orEmpty(), v["end"].orEmpty(), v["description"].orEmpty()
            )
        }
        "CIRCULAR" -> A3FormDialog(
            title = "Publish Department Circular",
            fields = listOf(A3FieldSpec("title", "Circular Title"), A3FieldSpec("description", "Circular Body")),
            onDismiss = { activeDialog = null }
        ) { v -> adminVm.publishInstitutionalCircular(v["title"].orEmpty(), v["description"].orEmpty()) }
    }

    workflowDecision?.let { (recordId, status, label) ->
        A3FormDialog(
            title = "$label → $status",
            fields = listOf(A3FieldSpec("remarks", "Admin Remarks", optional = true)),
            onDismiss = { workflowDecision = null }
        ) { v -> adminVm.updateTeacherWorkflowDecision(recordId, status, v["remarks"].orEmpty()) }
    }

    classroomDecision?.let { (recordId, status, label) ->
        A3FormDialog(
            title = "$label → $status",
            fields = listOf(A3FieldSpec("remarks", "Admin Remarks", optional = true)),
            onDismiss = { classroomDecision = null }
        ) { v -> adminVm.decideTeacherClassroomRecord(recordId, status, v["remarks"].orEmpty()) }
    }
}

@Composable
private fun WorkflowRows(
    records: List<com.waqar.institute.enterprise.TeacherWorkflowOpRecord>,
    onDecision: (com.waqar.institute.enterprise.TeacherWorkflowOpRecord, String) -> Unit
) {
    if (records.isEmpty()) {
        A3Hint("No matching workflow records.")
        return
    }
    records.take(10).forEach { rec ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(rec.title, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary, fontWeight = FontWeight.Bold))
                Text(rec.description.take(60), style = MaterialTheme.typography.labelSmall.copy(color = WciColors.textMuted))
            }
            A3Chip(rec.status, parentStatusColor(rec.status))
            TextButton(onClick = { onDecision(rec, "RESOLVED") }) { Text("Resolve") }
            TextButton(onClick = { onDecision(rec, "REJECTED") }) { Text("Reject", color = WciColors.Danger) }
        }
    }
}
