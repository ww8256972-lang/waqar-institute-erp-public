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
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.SupportAgent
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.designsystem.EmptyStateCard
import com.example.ui.designsystem.GlassCard
import com.example.ui.designsystem.JetBrainsMono
import com.example.ui.designsystem.LocalRolePalette
import com.example.ui.designsystem.ShimmerButton
import com.example.ui.designsystem.WciColors
import com.example.util.DocumentExportHelper
import com.example.viewmodel.InstituteUiState
import com.example.viewmodel.InstituteViewModel
import com.waqar.institute.enterprise.AdminEnterpriseCalculators
import com.waqar.institute.enterprise.AdminEnterpriseViewModel
import com.waqar.institute.enterprise.EnterprisePortalCalculators
import com.waqar.institute.enterprise.StudentAcademicRecord
import com.waqar.institute.enterprise.StudentServiceRecord
import java.util.Locale

// ============================================================================
// Shared Admin building blocks (file-private)
// ============================================================================

private data class AFieldSpec(val key: String, val label: String, val optional: Boolean = false)

@Composable
private fun AHubHeader(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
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
private fun AFunctionCard(number: Int, title: String, content: @Composable ColumnScope.() -> Unit) {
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
private fun ARow(label: String, value: String) {
    if (value.isBlank()) return
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textSecondary))
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, color = WciColors.textPrimary))
    }
}

@Composable
private fun AHint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textMuted))
}

@Composable
private fun AChip(label: String, color: Color = WciColors.Info) {
    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = color, fontWeight = FontWeight.Bold))
    }
}

@Composable
private fun AFormDialog(
    title: String,
    fields: List<AFieldSpec>,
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
private fun ARemarkDialog(
    title: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var remarks by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WciColors.elevatedSurface,
        title = { Text(title, color = WciColors.textPrimary) },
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
                text = confirmLabel,
                onClick = {
                    onConfirm(remarks)
                    onDismiss()
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = WciColors.textSecondary) } }
    )
}

@Composable
private fun AStudentSelector(students: List<com.example.data.model.StudentRecord>, selected: com.example.data.model.StudentRecord?, onSelect: (com.example.data.model.StudentRecord) -> Unit) {
    if (students.isEmpty()) {
        AHint("No students enrolled yet.")
        return
    }
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        students.take(30).forEach { stu ->
            com.example.ui.designsystem.LiquidPill(text = stu.fullName, selected = selected?.id == stu.id, onClick = { onSelect(stu) })
        }
    }
}

@Composable
private fun AProgress(label: String, percent: Int) {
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

private fun serviceStatusColor(status: String): Color = when (status.uppercase(Locale.US)) {
    "APPROVED", "COMPLETED" -> WciColors.Success
    "REJECTED" -> WciColors.Danger
    "IN_REVIEW" -> WciColors.Warning
    else -> WciColors.Info
}

private fun adminHasPassedExam(state: InstituteUiState, studentId: String, studentName: String): Boolean =
    state.examResults.any { res ->
        (res.studentId == studentId || res.studentName.equals(studentName, true)) &&
            res.totalMarks > 0 && (res.marksObtained * 100 / res.totalMarks) >= 40
    }

// ============================================================================
// Hub A01: Student Profile & Records (Admin functions 1-10)
// ============================================================================

@Composable
fun AdminStudentProfileRecordsHub(state: InstituteUiState, viewModel: InstituteViewModel, modifier: Modifier = Modifier) {
    val adminVm: AdminEnterpriseViewModel = viewModel()
    val portal by adminVm.uiState.collectAsState()
    LaunchedEffect(state.userProfile?.uid, state.activePortalRole) {
        val uid = state.userProfile?.uid.orEmpty()
        if (uid.isNotBlank()) adminVm.bind(uid, state.activePortalRole)
    }
    val students = state.students
    var selectedStudent by remember(students) { mutableStateOf(students.firstOrNull()) }
    var activeDialog by remember { mutableStateOf<String?>(null) }

    val completionRows = remember(students, portal.documents, state.courses, state.batches) {
        students.map { stu ->
            val summary = EnterprisePortalCalculators.computeOverviewSummary(
                student = stu,
                profile = null,
                documents = portal.documents.filter { it.studentId == stu.id },
                course = state.courses.firstOrNull { it.id == stu.courseId || it.title.equals(stu.courseName, true) },
                batch = state.batches.firstOrNull { it.id == stu.batchId || it.name.equals(stu.batchName, true) },
                assignedTeacher = null,
                academicSessionLabel = state.preferences.academicSession,
                linkedDeviceCount = 0
            )
            Triple(stu, AdminEnterpriseCalculators.computeProfileCompletionPercent(summary), AdminEnterpriseCalculators.missingProfileFields(summary))
        }
    }
    val expiryAlerts = remember(portal.documents) { AdminEnterpriseCalculators.computeExpiringDocuments(portal.documents) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { AHubHeader("Student Profile & Records", "Admin master control - all writes are Admin-only", Icons.Default.FolderShared) }
        portal.statusMessage?.let { msg -> item { Text(msg, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.Info)) } }

        item {
            AFunctionCard(1, "Student Profile Completion Tracker") {
                if (completionRows.isEmpty()) {
                    EmptyStateCard(icon = Icons.Default.FolderShared, title = "No students yet", subtitle = "Admit students first to track profile completion.")
                } else {
                    completionRows.take(10).forEach { (stu, pct, missing) ->
                        AProgress(stu.fullName, pct)
                        if (missing.isNotEmpty()) AHint("Missing: ${missing.joinToString()}")
                    }
                }
            }
        }
        item {
            AFunctionCard(2, "Student Profile Management") {
                AStudentSelector(students, selectedStudent) { selectedStudent = it }
                ShimmerButton(
                    text = "Edit Selected Profile",
                    enabled = selectedStudent != null,
                    onClick = { activeDialog = "EDIT_PROFILE" },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        item {
            AFunctionCard(3, "Student Profile Change Approval") {
                ServiceRows(portal.serviceRecords.filter { it.serviceType.equals("PROFILE_CHANGE", true) }, adminVm)
                ShimmerButton(text = "Create Profile Change Request", enabled = selectedStudent != null, onClick = {
                    selectedStudent?.let { adminVm.createServiceRequest("PROFILE_CHANGE", it.id, it.fullName) }
                }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            AFunctionCard(4, "Student Personal Information Correction") {
                ShimmerButton(text = "Apply Verified Correction", enabled = selectedStudent != null, onClick = { activeDialog = "INFO_CORRECTION" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            AFunctionCard(5, "Student Digital Locker Administration") {
                DocumentRows(portal.documents, adminVm, showActions = false)
                ShimmerButton(text = "Add Document", enabled = selectedStudent != null, onClick = { activeDialog = "ADD_DOCUMENT" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            AFunctionCard(6, "Student Document Verification") {
                DocumentRows(portal.documents, adminVm, showActions = true)
            }
        }
        item {
            AFunctionCard(7, "Student Document Expiry Monitoring") {
                if (expiryAlerts.isEmpty()) {
                    AHint("No expired or soon-expiring documents.")
                } else {
                    expiryAlerts.forEach { alert ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${alert.documentType} • ${alert.expiryDateIso}", style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary), modifier = Modifier.weight(1f))
                            AChip(
                                if (alert.isExpired) "EXPIRED" else "${alert.daysRemaining}d left",
                                if (alert.isExpired) WciColors.Danger else WciColors.Warning
                            )
                        }
                    }
                }
            }
        }
        item {
            AFunctionCard(8, "Student ID Renewal Management") {
                ShimmerButton(text = "Issue / Renew ID Card", enabled = selectedStudent != null, onClick = { activeDialog = "RENEW_ID" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            AFunctionCard(9, "Student ID Reissue Approval") {
                ServiceRows(portal.serviceRecords.filter { it.serviceType.equals("ID_REISSUE", true) }, adminVm)
            }
        }
        item {
            AFunctionCard(10, "Student Emergency Contact Verification") {
                portal.infoRecords.filter { it.infoType.equals("EMERGENCY_CONTACT", true) }.forEach { rec ->
                    ARow(rec.title, "${rec.description} • ${rec.status}")
                }
                ShimmerButton(text = "Record Emergency Contact", enabled = selectedStudent != null, onClick = { activeDialog = "EMERGENCY_CONTACT" }, modifier = Modifier.fillMaxWidth())
            }
        }
    }

    val stu = selectedStudent
    when (activeDialog) {
        "EDIT_PROFILE" -> if (stu != null) {
            AFormDialog(
                title = "Edit Student Profile",
                fields = listOf(
                    AFieldSpec("fullName", "Full Name"),
                    AFieldSpec("phone", "Phone"),
                    AFieldSpec("email", "Email", optional = true),
                    AFieldSpec("courseName", "Course Name"),
                    AFieldSpec("batchName", "Batch Name"),
                    AFieldSpec("status", "Status (ACTIVE/ON_LEAVE/ALUMNI)")
                ),
                onDismiss = { activeDialog = null }
            ) { v ->
                viewModel.addOrUpdateStudent(
                    existingId = stu.id,
                    enrollmentNo = stu.enrollmentNo,
                    fullName = v["fullName"].orEmpty(),
                    email = v["email"].orEmpty(),
                    phone = v["phone"].orEmpty(),
                    guardianName = stu.guardianName,
                    guardianPhone = stu.guardianPhone,
                    courseName = v["courseName"].orEmpty(),
                    batchName = v["batchName"].orEmpty(),
                    status = v["status"].orEmpty().ifBlank { stu.status },
                    totalFeeInr = stu.totalFeePaise / 100L,
                    paidFeeInr = stu.paidFeePaise / 100L,
                    attendancePercent = stu.attendancePercent,
                    photoUri = stu.photoUri,
                    attachmentName = stu.attachmentName
                )
            }
        }
        "INFO_CORRECTION" -> if (stu != null) {
            AFormDialog(
                title = "Apply Information Correction",
                fields = listOf(AFieldSpec("field", "Field Name"), AFieldSpec("value", "Corrected Value"), AFieldSpec("remarks", "Remarks", optional = true)),
                onDismiss = { activeDialog = null }
            ) { v -> adminVm.applyInfoCorrection(stu.id, v["field"].orEmpty(), v["value"].orEmpty(), v["remarks"].orEmpty()) }
        }
        "ADD_DOCUMENT" -> if (stu != null) {
            AFormDialog(
                title = "Add Student Document",
                fields = listOf(
                    AFieldSpec("type", "Document Type (ID_CARD/MARKSHEET/CERTIFICATE)"),
                    AFieldSpec("number", "Document Number"),
                    AFieldSpec("issue", "Issue Date (YYYY-MM-DD)"),
                    AFieldSpec("expiry", "Expiry Date (YYYY-MM-DD)", optional = true),
                    AFieldSpec("remarks", "Remarks", optional = true)
                ),
                onDismiss = { activeDialog = null }
            ) { v ->
                adminVm.saveDocument(stu.id, v["type"].orEmpty(), v["number"].orEmpty(), v["issue"].orEmpty(), v["expiry"].orEmpty(), v["remarks"].orEmpty())
            }
        }
        "RENEW_ID" -> if (stu != null) {
            AFormDialog(
                title = "Issue / Renew Student ID Card",
                fields = listOf(AFieldSpec("issue", "Issue Date (YYYY-MM-DD)"), AFieldSpec("expiry", "Expiry Date (YYYY-MM-DD)")),
                onDismiss = { activeDialog = null }
            ) { v -> adminVm.renewIdCard(stu.id, v["issue"].orEmpty(), v["expiry"].orEmpty()) }
        }
        "EMERGENCY_CONTACT" -> if (stu != null) {
            AFormDialog(
                title = "Emergency Contact",
                fields = listOf(AFieldSpec("name", "Contact Name"), AFieldSpec("phone", "Contact Phone"), AFieldSpec("relation", "Relation")),
                onDismiss = { activeDialog = null }
            ) { v -> adminVm.recordEmergencyContact(stu.id, v["name"].orEmpty(), v["phone"].orEmpty(), v["relation"].orEmpty()) }
        }
    }
}

@Composable
private fun DocumentRows(documents: List<com.waqar.institute.enterprise.StudentDocumentRecord>, adminVm: AdminEnterpriseViewModel, showActions: Boolean) {
    if (documents.isEmpty()) {
        AHint("No documents in the locker yet.")
        return
    }
    documents.take(10).forEach { doc ->
        var verifyAction by remember(doc.id) { mutableStateOf<Boolean?>(null) }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${doc.documentType} • ${doc.documentNumber}", style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary, fontWeight = FontWeight.Bold))
                Text("Expiry: ${doc.expiryDateIso.ifBlank { "N/A" }}", style = MaterialTheme.typography.labelSmall.copy(color = WciColors.textMuted))
            }
            AChip(
                doc.status,
                when (doc.status.uppercase(Locale.US)) {
                    "VERIFIED" -> WciColors.Success
                    "REJECTED" -> WciColors.Danger
                    else -> WciColors.Warning
                }
            )
            if (showActions) {
                TextButton(onClick = { verifyAction = true }) { Text("Verify", color = WciColors.Success) }
                TextButton(onClick = { verifyAction = false }) { Text("Reject", color = WciColors.Danger) }
            }
        }
        verifyAction?.let { verified ->
            ARemarkDialog(
                title = if (verified) "Verify Document" else "Reject Document",
                confirmLabel = if (verified) "Verify" else "Reject",
                onDismiss = { verifyAction = null }
            ) { remarks -> adminVm.verifyDocument(doc.id, verified, remarks) }
        }
    }
}

@Composable
private fun ServiceRows(records: List<StudentServiceRecord>, adminVm: AdminEnterpriseViewModel) {
    if (records.isEmpty()) {
        AHint("No matching service records.")
        return
    }
    records.take(10).forEach { rec ->
        var actionStatus by remember(rec.id) { mutableStateOf<String?>(null) }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(rec.serviceType, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary, fontWeight = FontWeight.Bold))
                Text(rec.adminRemarks.ifBlank { "Updated ${rec.updatedAt.toDate()}" }, style = MaterialTheme.typography.labelSmall.copy(color = WciColors.textMuted))
            }
            AChip(rec.status, serviceStatusColor(rec.status))
            TextButton(onClick = { actionStatus = "APPROVED" }) { Text("Approve", color = WciColors.Success) }
            TextButton(onClick = { actionStatus = "REJECTED" }) { Text("Reject", color = WciColors.Danger) }
        }
        actionStatus?.let { status ->
            ARemarkDialog(
                title = "Mark $status",
                confirmLabel = status,
                onDismiss = { actionStatus = null }
            ) { remarks -> adminVm.updateServiceRequest(rec.id, status, remarks) }
        }
    }
}

// ============================================================================
// Hub A02: Student Requests & Approvals (Admin functions 11-20)
// ============================================================================

private val ADMIN_SERVICE_TYPES = listOf(
    11 to ("ID_RENEWAL" to "Student ID Renewal Requests"),
    12 to ("INFO_CORRECTION" to "Student Information Correction Requests"),
    13 to ("DOCUMENT_REISSUE" to "Student Document Reissue Requests"),
    14 to ("TRANSFER_CERTIFICATE" to "Student Transfer Certificate Requests"),
    15 to ("BONAFIDE_CERTIFICATE" to "Student Bonafide Certificate Requests"),
    16 to ("COURSE_WITHDRAWAL" to "Student Course Withdrawal Requests"),
    17 to ("BATCH_CHANGE" to "Student Batch Change Requests"),
    18 to ("RE_EVALUATION" to "Student Re-Evaluation Requests"),
    19 to ("EXAM_CORRECTION" to "Student Examination Correction Requests"),
    20 to ("ATTENDANCE_DISPUTE" to "Student Attendance Dispute Requests")
)

@Composable
fun AdminStudentRequestsApprovalsHub(state: InstituteUiState, modifier: Modifier = Modifier) {
    val adminVm: AdminEnterpriseViewModel = viewModel()
    val portal by adminVm.uiState.collectAsState()
    LaunchedEffect(state.userProfile?.uid, state.activePortalRole) {
        val uid = state.userProfile?.uid.orEmpty()
        if (uid.isNotBlank()) adminVm.bind(uid, state.activePortalRole)
    }
    val students = state.students
    var selectedStudent by remember(students) { mutableStateOf(students.firstOrNull()) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { AHubHeader("Student Requests & Approvals", "Admin creates, tracks, approves or rejects - live-synced to Student Portal", Icons.Default.SupportAgent) }
        portal.statusMessage?.let { msg -> item { Text(msg, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.Info)) } }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Student for new requests", style = MaterialTheme.typography.labelLarge.copy(color = WciColors.textSecondary))
                AStudentSelector(students, selectedStudent) { selectedStudent = it }
            }
        }
        for ((number, pair) in ADMIN_SERVICE_TYPES) {
            val (serviceType, label) = pair
            item(key = "admin_service_$number") {
                AFunctionCard(number, label) {
                    ServiceRows(portal.serviceRecords.filter { it.serviceType.equals(serviceType, true) }, adminVm)
                    ShimmerButton(
                        text = "Create $serviceType Request",
                        enabled = selectedStudent != null,
                        onClick = { selectedStudent?.let { adminVm.createServiceRequest(serviceType, it.id, it.fullName) } },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

// ============================================================================
// Hub A03: Student Academic Administration (Admin functions 21-30)
// ============================================================================

@Composable
fun AdminStudentAcademicAdminHub(state: InstituteUiState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val adminVm: AdminEnterpriseViewModel = viewModel()
    val portal by adminVm.uiState.collectAsState()
    LaunchedEffect(state.userProfile?.uid, state.activePortalRole) {
        val uid = state.userProfile?.uid.orEmpty()
        if (uid.isNotBlank()) adminVm.bind(uid, state.activePortalRole)
    }
    val students = state.students
    var selectedStudent by remember(students) { mutableStateOf(students.firstOrNull()) }
    var activeDialog by remember { mutableStateOf<String?>(null) }
    var exitTarget by remember { mutableStateOf<com.example.data.model.StudentRecord?>(null) }

    val academicByStudent = remember(portal.academicRecords) { portal.academicRecords.groupBy { it.studentId } }
    val pendingRequirementsByStudent = remember(portal.infoRecords) {
        portal.infoRecords.filter { it.infoType.equals("PENDING_REQUIREMENT", true) && !it.status.equals("RESOLVED", true) }
            .groupBy { it.studentId }
    }
    val duplicateGroups = remember(students) { AdminEnterpriseCalculators.detectDuplicateStudents(students) }
    val gapRows = remember(students, academicByStudent) {
        students.mapNotNull { stu ->
            val gaps = EnterprisePortalCalculators.detectAcademicGaps(academicByStudent[stu.id].orEmpty())
            if (gaps.isEmpty()) null else stu to gaps
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { AHubHeader("Student Academic Administration", "Admin-only verification, duplicates and exit clearance", Icons.Default.Analytics) }
        portal.statusMessage?.let { msg -> item { Text(msg, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.Info)) } }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Student selector", style = MaterialTheme.typography.labelLarge.copy(color = WciColors.textSecondary))
                AStudentSelector(students, selectedStudent) { selectedStudent = it }
            }
        }
        item {
            AFunctionCard(21, "Student Academic Eligibility Management") {
                students.take(10).forEach { stu ->
                    val att = stu.attendancePercent.coerceIn(0, 100)
                    val examPassed = adminHasPassedExam(state, stu.id, stu.fullName)
                    val feeCleared = stu.dueFeePaise <= 0L
                    val eligibility = EnterprisePortalCalculators.computeEligibility(att, examPassed, feeCleared)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stu.fullName, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary, fontWeight = FontWeight.Bold))
                            Text(
                                "Att ${eligibility.attendancePercent}% • Exam ${if (examPassed) "OK" else "No"} • Fee ${if (feeCleared) "Clear" else "Due"}",
                                style = MaterialTheme.typography.labelSmall.copy(color = WciColors.textMuted)
                            )
                        }
                        AChip(if (eligibility.eligible) "ELIGIBLE" else "BLOCKED", if (eligibility.eligible) WciColors.Success else WciColors.Danger)
                        TextButton(onClick = { adminVm.verifyEligibility(stu.id, eligibility.eligible, eligibility.reasons) }) { Text("Verify") }
                    }
                }
            }
        }
        item {
            AFunctionCard(22, "Course Completion Verification") {
                students.take(10).forEach { stu ->
                    val completion = EnterprisePortalCalculators.computeCourseCompletion(
                        records = academicByStudent[stu.id].orEmpty(),
                        examResults = state.examResults.filter { it.studentId == stu.id || it.studentName.equals(stu.fullName, true) }
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(stu.fullName, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary), modifier = Modifier.weight(1f))
                        AChip("$completion%", WciColors.Info)
                        TextButton(onClick = { adminVm.recordCourseCompletion(stu.id, completion) }) { Text("Record") }
                    }
                }
            }
        }
        item {
            AFunctionCard(23, "Student Pending Requirement Management") {
                val pending = portal.infoRecords.filter { it.infoType.equals("PENDING_REQUIREMENT", true) }
                if (pending.isEmpty()) {
                    AHint("No pending requirement items.")
                } else {
                    pending.take(10).forEach { rec ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(rec.title, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary), modifier = Modifier.weight(1f))
                            AChip(rec.status, if (rec.status.equals("RESOLVED", true)) WciColors.Success else WciColors.Warning)
                            if (!rec.status.equals("RESOLVED", true)) {
                                TextButton(onClick = { adminVm.managePendingRequirement(rec.studentId, rec.title, true) }) { Text("Resolve") }
                            }
                        }
                    }
                }
                ShimmerButton(text = "Add Pending Requirement", enabled = selectedStudent != null, onClick = { activeDialog = "PENDING_REQ" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            AFunctionCard(24, "Academic Transcript Generation") {
                ShimmerButton(text = "Generate Transcript PDF", enabled = selectedStudent != null, onClick = { activeDialog = "TRANSCRIPT" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            AFunctionCard(25, "Student Academic Record Verification") {
                if (portal.academicRecords.isEmpty()) {
                    AHint("No academic records yet.")
                } else {
                    portal.academicRecords.take(10).forEach { rec ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${rec.subject} • ${rec.recordType}", style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary, fontWeight = FontWeight.Bold))
                                Text("${rec.obtainedScore}/${rec.maxScore} • ${rec.evaluatedBy}", style = MaterialTheme.typography.labelSmall.copy(color = WciColors.textMuted))
                            }
                            AChip(
                                rec.verificationStatus,
                                if (rec.verificationStatus.equals("VERIFIED", true)) WciColors.Success else WciColors.Warning
                            )
                            TextButton(onClick = { adminVm.verifyAcademicRecord(rec.id, true) }) { Text("Verify") }
                            TextButton(onClick = { adminVm.verifyAcademicRecord(rec.id, false) }) { Text("Reject", color = WciColors.Danger) }
                        }
                    }
                }
            }
        }
        item {
            AFunctionCard(26, "Duplicate Student Record Detection") {
                if (duplicateGroups.isEmpty()) {
                    AHint("No duplicate groups detected.")
                } else {
                    duplicateGroups.forEach { group ->
                        ARow(group.matchType, group.studentNames.joinToString(" | "))
                        AHint(group.matchKey)
                    }
                }
            }
        }
        item {
            AFunctionCard(27, "Student Data Correction Approval") {
                ServiceRows(portal.serviceRecords.filter { it.serviceType.equals("DATA_CORRECTION", true) }, adminVm)
            }
        }
        item {
            AFunctionCard(28, "Student Academic Gap Monitoring") {
                if (gapRows.isEmpty()) {
                    AHint("No students currently flagged for academic gaps.")
                } else {
                    gapRows.take(10).forEach { (stu, gaps) ->
                        ARow(stu.fullName, "${gaps.size} gap(s)")
                        gaps.take(3).forEach { gap -> AHint("• ${gap.subject}: ${gap.reason}") }
                    }
                }
            }
        }
        item {
            AFunctionCard(29, "Student Achievement Verification") {
                portal.infoRecords.filter {
                    it.infoType.equals("ACHIEVEMENT", true) || it.infoType.equals("RECOGNITION", true)
                }.take(10).forEach { rec -> ARow(rec.title, "${rec.infoType} • ${rec.status}") }
                ShimmerButton(text = "Verify Achievement / Recognition", enabled = selectedStudent != null, onClick = { activeDialog = "ACHIEVEMENT" }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            AFunctionCard(30, "Student Exit Clearance Management") {
                students.take(10).forEach { stu ->
                    val check = AdminEnterpriseCalculators.evaluateExitClearance(
                        student = stu,
                        pendingRequirements = pendingRequirementsByStudent[stu.id]?.size ?: 0
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stu.fullName, style = MaterialTheme.typography.bodySmall.copy(color = WciColors.textPrimary, fontWeight = FontWeight.Bold))
                            if (check.blockingReasons.isNotEmpty()) {
                                Text(check.blockingReasons.joinToString(" • "), style = MaterialTheme.typography.labelSmall.copy(color = WciColors.Danger))
                            } else {
                                Text("Fee clear • no pending requirements", style = MaterialTheme.typography.labelSmall.copy(color = WciColors.Success))
                            }
                        }
                        AChip(if (check.clearanceApproved) "READY" else "BLOCKED", if (check.clearanceApproved) WciColors.Success else WciColors.Danger)
                        TextButton(onClick = { exitTarget = stu }) { Text("Manage") }
                    }
                }
            }
        }
    }

    val stu = selectedStudent
    when (activeDialog) {
        "PENDING_REQ" -> if (stu != null) {
            AFormDialog(
                title = "Add Pending Requirement",
                fields = listOf(AFieldSpec("title", "Requirement Title")),
                onDismiss = { activeDialog = null }
            ) { v -> adminVm.managePendingRequirement(stu.id, v["title"].orEmpty(), false) }
        }
        "TRANSCRIPT" -> if (stu != null) {
            AFormDialog(
                title = "Generate Academic Transcript",
                fields = listOf(AFieldSpec("institute", "Institute Name")),
                onDismiss = { activeDialog = null }
            ) { v ->
                val examLines = state.examResults
                    .filter { it.studentId == stu.id || it.studentName.equals(stu.fullName, true) }
                    .map { "EXAM | ${it.examTitle} | ${it.marksObtained}/${it.totalMarks} | ${it.grade} | ${it.status}" }
                val academicLines = academicByStudent[stu.id].orEmpty().map {
                    "RECORD | ${it.subject} | ${it.recordType} | ${it.obtainedScore}/${it.maxScore} | ${it.verificationStatus}"
                }
                DocumentExportHelper.exportAndShareTranscriptPdf(
                    context = context,
                    instituteName = v["institute"].orEmpty().ifBlank { "WAQAR COMPUTER INSTITUTE" },
                    studentName = stu.fullName,
                    enrollmentNo = stu.enrollmentNo,
                    lines = examLines + academicLines
                )
            }
        }
        "ACHIEVEMENT" -> if (stu != null) {
            AFormDialog(
                title = "Verify Achievement",
                fields = listOf(
                    AFieldSpec("title", "Achievement Title"),
                    AFieldSpec("description", "Description", optional = true),
                    AFieldSpec("type", "Type (ACHIEVEMENT/RECOGNITION)", optional = true)
                ),
                onDismiss = { activeDialog = null }
            ) { v ->
                adminVm.verifyAchievement(
                    stu.id,
                    v["title"].orEmpty(),
                    v["description"].orEmpty(),
                    v["type"].orEmpty().equals("RECOGNITION", true)
                )
            }
        }
    }

    exitTarget?.let { target ->
        val check = AdminEnterpriseCalculators.evaluateExitClearance(target, pendingRequirementsByStudent[target.id]?.size ?: 0)
        AlertDialog(
            onDismissRequest = { exitTarget = null },
            containerColor = WciColors.elevatedSurface,
            title = { Text("Exit Clearance • ${target.fullName}", color = WciColors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ARow("Total Fee", "\u20B9${check.totalFeePaise / 100L}")
                    ARow("Paid", "\u20B9${check.paidFeePaise / 100L}")
                    ARow("Pending Requirements", check.pendingRequirements.toString())
                    if (check.blockingReasons.isEmpty()) {
                        AHint("All checks passed. Approval will publish the clearance record.")
                    } else {
                        check.blockingReasons.forEach { AHint("• $it") }
                    }
                }
            },
            confirmButton = {
                ShimmerButton(
                    text = "Approve Clearance",
                    enabled = check.clearanceApproved,
                    onClick = {
                        adminVm.approveExitClearance(target.id, true, "Exit clearance approved by Admin")
                        exitTarget = null
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { exitTarget = null }) { Text("Close", color = WciColors.textSecondary) }
            }
        )
    }
}
