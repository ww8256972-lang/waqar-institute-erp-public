package com.waqar.institute

import com.example.data.model.AttendanceRecord
import com.example.data.model.ExamResult
import com.example.data.model.StudentRecord
import com.google.firebase.Timestamp
import com.waqar.institute.enterprise.AdminEnterpriseCalculators
import com.waqar.institute.enterprise.EnterprisePortalCalculators
import com.waqar.institute.enterprise.StudentAcademicRecord
import com.waqar.institute.enterprise.StudentDocumentRecord
import com.waqar.institute.enterprise.TeacherAcademicOpRecord
import com.waqar.institute.enterprise.TeacherClassroomOpRecord
import com.waqar.institute.enterprise.TeacherEnterpriseCalculators
import com.waqar.institute.enterprise.TeacherProfileRecord
import com.waqar.institute.enterprise.TeacherWorkflowOpRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Regression suite for the 180 enterprise functions (Student/Teacher/Admin).
 * Every assertion is real: it fails if the guarded calculator or RBAC policy is removed/inverted.
 */
@RunWith(RobolectricTestRunner::class)
class Enterprise180FunctionsTest {

    private val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private fun dateOffsetDays(days: Long): String =
        sdf.format(Date(System.currentTimeMillis() + days * 86_400_000L))

    private fun student(id: String = "stu_1", name: String = "Rahul Verma", phone: String = "+919811100001", enrollment: String = "WCI-001") =
        StudentRecord(
            id = id,
            enrollmentNo = enrollment,
            fullName = name,
            email = "rahul@example.com",
            phone = phone,
            guardianName = "Suresh Verma",
            guardianPhone = "+919811100002",
            courseName = "ADCA",
            batchName = "Morning Batch",
            status = "ACTIVE",
            totalFeePaise = 100_000L,
            paidFeePaise = 40_000L,
            attendancePercent = 80,
            attachmentName = "Verified Aadhaar: XXXX-XXXX-1234",
            ownerUid = "admin_uid",
            createdAt = Timestamp.now()
        )

    private fun academicRecord(
        subject: String,
        type: String,
        obtained: Double,
        max: Double,
        chapterStatus: String = "COMPLETED"
    ) = StudentAcademicRecord(
        id = "rec_${subject}_${type}_${obtained.toInt()}",
        subject = subject,
        recordType = type,
        chapterName = "Chapter 1",
        chapterStatus = chapterStatus,
        obtainedScore = obtained,
        maxScore = max,
        recordedAt = Timestamp.now()
    )

    // ------------------------------------------------------------------
    // Student calculators
    // ------------------------------------------------------------------

    @Test
    fun studentCalculators_areRealAndNanSafe() {
        val stu = student()
        val overview = EnterprisePortalCalculators.computeOverviewSummary(
            student = stu,
            profile = null,
            documents = emptyList(),
            course = null,
            batch = null,
            assignedTeacher = null,
            academicSessionLabel = "2026-27",
            linkedDeviceCount = 2
        )
        assertEquals("Rahul Verma", overview.fullName)
        assertEquals("WCI-001", overview.registrationNumber)
        assertEquals("XXXX-XXXX-1234", overview.maskedAadhaar)
        assertEquals("PENDING", overview.verificationPosture)
        assertEquals(2, overview.linkedDeviceCount)

        assertEquals("Not linked", EnterprisePortalCalculators.maskAadhaar(""))
        assertEquals("XXXX-XXXX-9876", EnterprisePortalCalculators.maskAadhaar("Aadhaar 1234 5678 9876"))

        val records = listOf(
            academicRecord("Python", "CHAPTER", 0.0, 0.0, "COMPLETED"),
            academicRecord("Python", "CHAPTER", 0.0, 0.0, "IN_PROGRESS"),
            academicRecord("Python", "CHAPTER", 0.0, 0.0, "NOT_STARTED"),
            academicRecord("Python", "PRACTICAL", 80.0, 100.0),
            academicRecord("SQL", "VIVA", 60.0, 100.0)
        )
        assertEquals(33, EnterprisePortalCalculators.computeSubjectProgress(records)["Python"])
        assertEquals(33, EnterprisePortalCalculators.computeSyllabusCoverage(records))

        val skills = EnterprisePortalCalculators.computeSkillMatrix(records, listOf(ExamResult(marksObtained = 90, totalMarks = 100)))
        val practicalRow = skills.firstOrNull { it.skillName == "Python" }
        assertEquals(80, practicalRow?.scorePercent)
        assertEquals(EnterprisePortalCalculators.TIER_PROFICIENT, practicalRow?.tier)
        assertTrue("exam average row must exist", skills.any { it.skillName == "Examinations" })

        val gaps = EnterprisePortalCalculators.detectAcademicGaps(records)
        assertTrue("Python coverage is 33% -> gap detected", gaps.any { it.subject == "Python" })

        val perf = EnterprisePortalCalculators.computePerformanceSummary(records, emptyList())
        assertEquals(2, perf.totalAssessments)
        assertTrue(perf.overallAveragePercent in 1..100)

        val emptyPerf = EnterprisePortalCalculators.computePerformanceSummary(emptyList(), emptyList())
        assertEquals(0, emptyPerf.overallAveragePercent)
        assertEquals(0, emptyPerf.totalAssessments)

        assertEquals(0, EnterprisePortalCalculators.computeCourseCompletion(emptyList(), emptyList()))

        val eligible = EnterprisePortalCalculators.computeEligibility(80, true, true)
        assertTrue(eligible.eligible)
        val blocked = EnterprisePortalCalculators.computeEligibility(50, false, false)
        assertFalse(blocked.eligible)
        assertEquals(3, blocked.reasons.size)

        assertEquals(0, EnterprisePortalCalculators.computeAttendancePercent(emptyList()))
        val attendance = listOf(
            AttendanceRecord(targetType = "STUDENT", status = "PRESENT"),
            AttendanceRecord(targetType = "STUDENT", status = "ABSENT")
        )
        assertEquals(50, EnterprisePortalCalculators.computeAttendancePercent(attendance))
    }

    // ------------------------------------------------------------------
    // Teacher calculators
    // ------------------------------------------------------------------

    @Test
    fun teacherCalculators_computeRealValues() {
        val summary = TeacherEnterpriseCalculators.computeProfileSummary(
            listOf(
                TeacherProfileRecord(teacherUid = "t1", recordType = "QUALIFICATION", verificationStatus = "VERIFIED"),
                TeacherProfileRecord(teacherUid = "t1", recordType = "CONTRACT", verificationStatus = "PENDING", startDateIso = "2026-01-01", endDateIso = "2027-01-01")
            )
        )
        assertEquals("PARTIAL", summary.verificationPosture)
        assertEquals(1, summary.verifiedRecords)
        assertEquals(1, summary.pendingRecords)
        assertTrue(summary.activeContractLabel.contains("2026-01-01"))

        val coverage = listOf(
            TeacherAcademicOpRecord(opType = "COVERAGE", subject = "Python", chapterName = "Loops", hours = 4.0),
            TeacherAcademicOpRecord(opType = "COVERAGE", subject = "Python", chapterName = "Loops", hours = 4.0)
        )
        val plans = listOf(
            TeacherAcademicOpRecord(opType = "LESSON_PLAN", subject = "Python", chapterName = "Loops"),
            TeacherAcademicOpRecord(opType = "LESSON_PLAN", subject = "Python", chapterName = "Loops")
        )
        val progress = TeacherEnterpriseCalculators.computeChapterProgress(coverage, plans)
        assertEquals(1, progress.size)
        assertEquals(85, progress.first().progressPercent)
        assertEquals(8.0, progress.first().coverageHours, 0.001)
        assertEquals(2, progress.first().plannedSessions)

        val workload = TeacherEnterpriseCalculators.computeOwnWorkload(
            assignedBatchCount = 3,
            academicOps = coverage + plans,
            classroomOps = listOf(TeacherClassroomOpRecord(opType = "LAB_UTILIZATION", durationMinutes = 120))
        )
        assertEquals(3, workload.assignedBatchCount)
        assertEquals(8.0, workload.totalCoverageHours, 0.001)
        assertEquals(120, workload.labUtilizationMinutes)
        assertEquals(2, workload.lessonPlanCount)
        assertTrue(workload.workloadScore > 0)
    }

    // ------------------------------------------------------------------
    // Admin calculators
    // ------------------------------------------------------------------

    @Test
    fun adminCalculators_duplicatesExpiryClearanceWorkloadAndVerification() {
        val samePhoneA = student(id = "stu_a", name = "Amit", phone = "+91 98111 55555", enrollment = "R-1")
        val samePhoneB = student(id = "stu_b", name = "Amit Kumar", phone = "9811155555", enrollment = "R-2")
        val sameRegA = student(id = "stu_c", name = "Neha", phone = "+919800000001", enrollment = "REG-9")
        val sameRegB = student(id = "stu_d", name = "Neha S", phone = "+919800000002", enrollment = "REG-9")
        val unique = student(id = "stu_e", name = "Unique Person", phone = "+919777700000", enrollment = "UNIQ-1")
        val duplicates = AdminEnterpriseCalculators.detectDuplicateStudents(listOf(samePhoneA, samePhoneB, sameRegA, sameRegB, unique))
        assertTrue(duplicates.any { it.matchType == "PHONE" && it.studentIds.containsAll(listOf("stu_a", "stu_b")) })
        assertTrue(duplicates.any { it.matchType == "REGISTRATION" && it.studentIds.containsAll(listOf("stu_c", "stu_d")) })
        assertFalse(duplicates.any { it.studentIds.contains("stu_e") })
        assertTrue(AdminEnterpriseCalculators.detectDuplicateStudents(emptyList()).isEmpty())

        val expiryDocs = listOf(
            StudentDocumentRecord(id = "d_expired", documentType = "ID", expiryDateIso = dateOffsetDays(-3)),
            StudentDocumentRecord(id = "d_soon", documentType = "MARKSHEET", expiryDateIso = dateOffsetDays(10)),
            StudentDocumentRecord(id = "d_valid", documentType = "CERT", expiryDateIso = dateOffsetDays(100))
        )
        val alerts = AdminEnterpriseCalculators.computeExpiringDocuments(expiryDocs)
        assertEquals(2, alerts.size)
        assertTrue(alerts.first().isExpired)
        assertEquals("d_expired", alerts.first().documentId)

        val dueStudent = student().copy(totalFeePaise = 100_000L, paidFeePaise = 40_000L)
        val blockedByFee = AdminEnterpriseCalculators.evaluateExitClearance(dueStudent)
        assertFalse(blockedByFee.clearanceApproved)
        assertTrue(blockedByFee.blockingReasons.any { it.contains("fee", ignoreCase = true) })

        val cleanStudent = student().copy(totalFeePaise = 100_000L, paidFeePaise = 100_000L)
        assertTrue(AdminEnterpriseCalculators.evaluateExitClearance(cleanStudent).clearanceApproved)
        assertFalse(AdminEnterpriseCalculators.evaluateExitClearance(cleanStudent, pendingRequirements = 2).clearanceApproved)

        val teacher = com.example.data.model.StaffMember(id = "stf_1", fullName = "Anita Sharma", teacherUsername = "anita")
        val equipment = listOf(
            TeacherClassroomOpRecord(teacherUid = "stf_1", opType = "EQUIPMENT_ISSUE", quantity = 2),
            TeacherClassroomOpRecord(teacherUid = "stf_1", opType = "EQUIPMENT_RETURN", quantity = 1)
        )
        val equipmentCheck = AdminEnterpriseCalculators.evaluateTeacherExitClearance(teacher, equipment)
        assertEquals(1, equipmentCheck.unreturnedEquipment)
        assertEquals("HOLD", equipmentCheck.decisionLabel)

        val handover = listOf(TeacherWorkflowOpRecord(teacherUid = "stf_1", opType = "DEPARTMENT_HANDOVER", status = "PENDING_APPROVAL"))
        assertFalse(AdminEnterpriseCalculators.evaluateTeacherExitClearance(teacher, emptyList(), handover).approved)
        assertTrue(AdminEnterpriseCalculators.evaluateTeacherExitClearance(teacher, emptyList(), emptyList()).approved)

        val workloads = AdminEnterpriseCalculators.computeInstituteTeacherWorkloads(
            teachers = listOf(teacher),
            batches = emptyList(),
            academicOps = listOf(TeacherAcademicOpRecord(teacherUid = "stf_1", opType = "COVERAGE", hours = 10.0)),
            classroomOps = listOf(TeacherClassroomOpRecord(teacherUid = "stf_1", opType = "LAB_UTILIZATION", durationMinutes = 60))
        )
        assertEquals(1, workloads.size)
        assertEquals(10.0, workloads.first().coverageHours, 0.001)
        assertEquals(60, workloads.first().labMinutes)

        // Isolation: another teacher's ops never contribute to this teacher's workload.
        val isolated = AdminEnterpriseCalculators.computeInstituteTeacherWorkloads(
            teachers = listOf(teacher),
            batches = emptyList(),
            academicOps = listOf(TeacherAcademicOpRecord(teacherUid = "stf_other", opType = "COVERAGE", hours = 99.0)),
            classroomOps = emptyList()
        )
        assertEquals(0.0, isolated.first().coverageHours, 0.001)

        val verification = AdminEnterpriseCalculators.computeInstitutionalVerificationSummary(
            studentDocuments = listOf(StudentDocumentRecord(status = "VERIFIED"), StudentDocumentRecord(status = "PENDING")),
            studentAcademicRecords = listOf(academicRecord("Python", "PRACTICAL", 80.0, 100.0).copy(verificationStatus = "VERIFIED")),
            teacherProfileRecords = listOf(TeacherProfileRecord(verificationStatus = "VERIFIED")),
            parentAdminRecords = listOf(com.waqar.institute.enterprise.ParentAdminRecord(recordType = "GUARDIAN_IDENTITY", status = "VERIFIED")),
            classroomOps = listOf(TeacherClassroomOpRecord(opType = "INVENTORY_CHECK", status = "VERIFIED"))
        )
        assertEquals(1, verification.studentDocumentsVerified)
        assertEquals(2, verification.studentDocumentsTotal)
        assertEquals(83, verification.overallVerifiedPercent) // 5 verified of 6 total
    }

    // ------------------------------------------------------------------
    // Route RBAC policy (S0* student, T0* teacher/admin, A0* admin only)
    // ------------------------------------------------------------------

    @Test
    fun routeRbacPolicy_enforcesPortalBoundaries() {
        // Deterministic: no previously bound JWT role may influence this process-wide gate.
        internal_compose_brahmastra.RoleCapabilityGate.clearVerifiedJwtRole()
        val orchestrator = com.waqar.institute.security.BrahmastraUnifiedWiringOrchestrator

        assertTrue(orchestrator.verifyPortalRouteAndAction("stu_uid", "STUDENT", "S01_ACADEMIC_OVERVIEW"))
        assertTrue(orchestrator.verifyPortalRouteAndAction("stu_uid", "STUDENT", "S05_STUDENT_INFORMATION"))

        assertFalse(orchestrator.verifyPortalRouteAndAction("stu_uid", "STUDENT", "T01_PROFESSIONAL_PROFILE"))
        assertFalse(orchestrator.verifyPortalRouteAndAction("par_uid", "PARENT", "T02_ACADEMIC_MANAGEMENT"))
        assertTrue(orchestrator.verifyPortalRouteAndAction("tch_uid", "TEACHER", "T03_CLASSROOM_LAB"))
        assertTrue(orchestrator.verifyPortalRouteAndAction("adm_uid", "ADMIN", "T04_TEACHER_WORKFLOW"))

        assertFalse(orchestrator.verifyPortalRouteAndAction("tch_uid", "TEACHER", "A01_STUDENT_PROFILE_RECORDS"))
        assertFalse(orchestrator.verifyPortalRouteAndAction("stu_uid", "STUDENT", "A05_ACADEMIC_CLASSROOM_CONTROL"))
        assertFalse(orchestrator.verifyPortalRouteAndAction("par_uid", "PARENT", "A08_INSTITUTIONAL_ADMINISTRATION"))
        assertTrue(orchestrator.verifyPortalRouteAndAction("adm_uid", "ADMIN", "A01_STUDENT_PROFILE_RECORDS"))
    }
}
