package com.waqar.institute.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VerifiedUser
import com.example.data.model.PortalRole
import com.example.ui.designsystem.WciColors
import com.example.ui.portal.ModuleDestination

/**
 * Dynamic Side Navigation Drawer Provider for the 100% Offline Coding, Testing & Learning Lab
 * Module (`M25_CODING_SANDBOX`), Pro Academic Suite (`M26_ACADEMIC_PRO_SUITE`),
 * UPI & Auto-EMI Vault (`M27_UPI_EMI_COMMAND`), Tally Practice Simulator (`M28_TALLY_SIMULATOR`),
 * and Terms & Conditions (`M29_TERMS_AND_CONDITIONS` — strictly LAST item across all 4 portals).
 */
object AppDrawer {

    const val ROUTE_CODING_SANDBOX: String = "M25_CODING_SANDBOX"
    const val TITLE_CODING_SANDBOX_HINDI: String = "Coding, Testing & Learning Lab"
    const val SHORT_LABEL_CODING_SANDBOX: String = "Coding Lab"

    const val ROUTE_ACADEMIC_PRO_SUITE: String = "M26_ACADEMIC_PRO_SUITE"
    const val TITLE_ACADEMIC_PRO_SUITE: String = "QR+Face, Lab PC, ID PDF & Typing Arena"
    const val SHORT_LABEL_ACADEMIC_PRO_SUITE: String = "Pro Lab"

    const val ROUTE_UPI_EMI_COMMAND: String = "M27_UPI_EMI_COMMAND"
    const val TITLE_UPI_EMI_COMMAND: String = "Zero-Fee UPI & Auto-EMI Vault"
    const val SHORT_LABEL_UPI_EMI_COMMAND: String = "UPI & EMI"

    const val ROUTE_TALLY_SIMULATOR: String = "M28_TALLY_SIMULATOR"
    const val TITLE_TALLY_SIMULATOR: String = "Tally Practice Simulator"
    const val SHORT_LABEL_TALLY_SIMULATOR: String = "Tally Lab"

    const val ROUTE_TERMS_AND_CONDITIONS: String = "M29_TERMS_AND_CONDITIONS"
    const val TITLE_TERMS_AND_CONDITIONS: String = "Terms & Conditions"
    const val SHORT_LABEL_TERMS_AND_CONDITIONS: String = "Terms"

    // Student read-only enterprise hubs (50 view-only functions)
    const val ROUTE_STUDENT_OVERVIEW: String = "S01_ACADEMIC_OVERVIEW"
    const val ROUTE_STUDENT_RECORDS: String = "S02_ACADEMIC_RECORDS"
    const val ROUTE_STUDENT_PERFORMANCE: String = "S03_ACADEMIC_PERFORMANCE"
    const val ROUTE_STUDENT_SERVICES: String = "S04_STUDENT_SERVICES"
    const val ROUTE_STUDENT_INFORMATION: String = "S05_STUDENT_INFORMATION"

    // Teacher enterprise hubs (Part 1: functions 1-25)
    const val ROUTE_TEACHER_PROFILE: String = "T01_PROFESSIONAL_PROFILE"
    const val ROUTE_TEACHER_ACADEMIC: String = "T02_ACADEMIC_MANAGEMENT"
    const val ROUTE_TEACHER_CLASSROOM: String = "T03_CLASSROOM_LAB"
    const val ROUTE_TEACHER_WORKFLOW: String = "T04_TEACHER_WORKFLOW"
    const val ROUTE_TEACHER_PERFORMANCE: String = "T05_PERFORMANCE_DEVELOPMENT"

    // Admin enterprise hubs (Part 1: functions 1-30)
    const val ROUTE_ADMIN_PROFILE_RECORDS: String = "A01_STUDENT_PROFILE_RECORDS"
    const val ROUTE_ADMIN_REQUESTS: String = "A02_STUDENT_REQUESTS_APPROVALS"
    const val ROUTE_ADMIN_ACADEMIC_ADMIN: String = "A03_STUDENT_ACADEMIC_ADMIN"
    const val ROUTE_ADMIN_TEACHER_ADMIN: String = "A04_TEACHER_ADMINISTRATION"
    const val ROUTE_ADMIN_ACADEMIC_CONTROL: String = "A05_ACADEMIC_CLASSROOM_CONTROL"
    const val ROUTE_ADMIN_PARENT_GUARDIAN: String = "A06_PARENT_GUARDIAN_ADMIN"
    const val ROUTE_ADMIN_PARENT_REQUESTS: String = "A07_PARENT_REQUESTS_COMMUNICATION"
    const val ROUTE_ADMIN_INSTITUTIONAL: String = "A08_INSTITUTIONAL_ADMINISTRATION"

    val codingSandboxDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_CODING_SANDBOX,
        title = TITLE_CODING_SANDBOX_HINDI,
        shortLabel = SHORT_LABEL_CODING_SANDBOX,
        category = "Academics",
        icon = Icons.Default.Terminal,
        accentStart = WciColors.SuccessNeon,
        accentEnd = WciColors.Info
    )

    val academicProSuiteDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_ACADEMIC_PRO_SUITE,
        title = TITLE_ACADEMIC_PRO_SUITE,
        shortLabel = SHORT_LABEL_ACADEMIC_PRO_SUITE,
        category = "Academics",
        icon = Icons.Default.VerifiedUser,
        accentStart = WciColors.Info,
        accentEnd = WciColors.SuccessNeon
    )

    val upiAutoEmiVaultDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_UPI_EMI_COMMAND,
        title = TITLE_UPI_EMI_COMMAND,
        shortLabel = SHORT_LABEL_UPI_EMI_COMMAND,
        category = "Finance",
        icon = Icons.Default.VerifiedUser,
        accentStart = WciColors.SuccessNeon,
        accentEnd = WciColors.PurpleVibrant
    )

    val tallyPracticeSimulatorDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_TALLY_SIMULATOR,
        title = TITLE_TALLY_SIMULATOR,
        shortLabel = SHORT_LABEL_TALLY_SIMULATOR,
        category = "Practice",
        icon = Icons.Default.AccountBalance,
        accentStart = WciColors.ScannerTeal,
        accentEnd = WciColors.SuccessNeon
    )

    val termsAndConditionsDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_TERMS_AND_CONDITIONS,
        title = TITLE_TERMS_AND_CONDITIONS,
        shortLabel = SHORT_LABEL_TERMS_AND_CONDITIONS,
        category = "Legal",
        icon = Icons.Default.Gavel,
        accentStart = WciColors.Info,
        accentEnd = WciColors.IndigoDeep
    )

    val studentOverviewDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_STUDENT_OVERVIEW,
        title = "My Academic Overview",
        shortLabel = "Overview",
        category = "Student Portal",
        icon = Icons.Default.Person,
        accentStart = WciColors.Info,
        accentEnd = WciColors.SuccessNeon
    )

    val studentRecordsDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_STUDENT_RECORDS,
        title = "Academic Records",
        shortLabel = "Records",
        category = "Student Portal",
        icon = Icons.Default.MenuBook,
        accentStart = WciColors.SuccessNeon,
        accentEnd = WciColors.ScannerTeal
    )

    val studentPerformanceDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_STUDENT_PERFORMANCE,
        title = "Academic Performance",
        shortLabel = "Performance",
        category = "Student Portal",
        icon = Icons.Default.Assessment,
        accentStart = WciColors.PurpleVibrant,
        accentEnd = WciColors.NeonOrchid
    )

    val studentServicesDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_STUDENT_SERVICES,
        title = "Student Services",
        shortLabel = "Services",
        category = "Student Portal",
        icon = Icons.Default.SupportAgent,
        accentStart = WciColors.Warning,
        accentEnd = WciColors.IndigoAccent
    )

    val studentInformationDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_STUDENT_INFORMATION,
        title = "Student Information",
        shortLabel = "Information",
        category = "Student Portal",
        icon = Icons.Default.Info,
        accentStart = WciColors.NeonPinkCoral,
        accentEnd = WciColors.PurpleVibrant
    )

    val teacherProfileDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_TEACHER_PROFILE,
        title = "Professional Profile",
        shortLabel = "Profile",
        category = "Teacher Portal",
        icon = Icons.Default.Badge,
        accentStart = WciColors.SuccessNeon,
        accentEnd = WciColors.ScannerTeal
    )

    val teacherAcademicDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_TEACHER_ACADEMIC,
        title = "Academic Management",
        shortLabel = "Academics",
        category = "Teacher Portal",
        icon = Icons.Default.Assignment,
        accentStart = WciColors.Info,
        accentEnd = WciColors.IndigoAccent
    )

    val teacherClassroomDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_TEACHER_CLASSROOM,
        title = "Classroom & Lab",
        shortLabel = "Classroom",
        category = "Teacher Portal",
        icon = Icons.Default.Computer,
        accentStart = WciColors.Warning,
        accentEnd = WciColors.PurpleVibrant
    )

    val teacherWorkflowDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_TEACHER_WORKFLOW,
        title = "Teacher Workflow",
        shortLabel = "Workflow",
        category = "Teacher Portal",
        icon = Icons.Default.Assignment,
        accentStart = WciColors.NeonOrchid,
        accentEnd = WciColors.Info
    )

    val teacherPerformanceDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_TEACHER_PERFORMANCE,
        title = "Performance & Development",
        shortLabel = "Performance",
        category = "Teacher Portal",
        icon = Icons.Default.Assessment,
        accentStart = WciColors.SuccessNeon,
        accentEnd = WciColors.IndigoAccent
    )

    val adminProfileRecordsDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_ADMIN_PROFILE_RECORDS,
        title = "Student Profile & Records",
        shortLabel = "Records",
        category = "Admin Enterprise",
        icon = Icons.Default.FolderShared,
        accentStart = WciColors.Info,
        accentEnd = WciColors.SuccessNeon
    )

    val adminRequestsDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_ADMIN_REQUESTS,
        title = "Student Requests & Approvals",
        shortLabel = "Approvals",
        category = "Admin Enterprise",
        icon = Icons.Default.SupportAgent,
        accentStart = WciColors.Warning,
        accentEnd = WciColors.PurpleVibrant
    )

    val adminAcademicAdminDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_ADMIN_ACADEMIC_ADMIN,
        title = "Student Academic Administration",
        shortLabel = "Academics",
        category = "Admin Enterprise",
        icon = Icons.Default.Assessment,
        accentStart = WciColors.PurpleVibrant,
        accentEnd = WciColors.IndigoDeep
    )

    val adminTeacherAdminDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_ADMIN_TEACHER_ADMIN,
        title = "Teacher Administration",
        shortLabel = "Teachers",
        category = "Admin Enterprise",
        icon = Icons.Default.Badge,
        accentStart = WciColors.SuccessNeon,
        accentEnd = WciColors.ScannerTeal
    )

    val adminAcademicControlDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_ADMIN_ACADEMIC_CONTROL,
        title = "Academic & Classroom Control",
        shortLabel = "Control",
        category = "Admin Enterprise",
        icon = Icons.Default.Assessment,
        accentStart = WciColors.Warning,
        accentEnd = WciColors.NeonOrchid
    )

    val adminParentGuardianDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_ADMIN_PARENT_GUARDIAN,
        title = "Parent & Guardian Administration",
        shortLabel = "Guardians",
        category = "Admin Enterprise",
        icon = Icons.Default.Groups,
        accentStart = WciColors.NeonPinkCoral,
        accentEnd = WciColors.PurpleVibrant
    )

    val adminParentRequestsDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_ADMIN_PARENT_REQUESTS,
        title = "Parent Requests & Communication",
        shortLabel = "Parent Desk",
        category = "Admin Enterprise",
        icon = Icons.Default.SupportAgent,
        accentStart = WciColors.Info,
        accentEnd = WciColors.SuccessNeon
    )

    val adminInstitutionalDestination: ModuleDestination = ModuleDestination(
        routeId = ROUTE_ADMIN_INSTITUTIONAL,
        title = "Institutional Administration",
        shortLabel = "Institution",
        category = "Admin Enterprise",
        icon = Icons.Default.AccountBalance,
        accentStart = WciColors.SuccessNeon,
        accentEnd = WciColors.Warning
    )

    val supportedRoles: Set<PortalRole> = setOf(
        PortalRole.ADMIN,
        PortalRole.TEACHER,
        PortalRole.STUDENT,
        PortalRole.PARENT
    )

    fun isSupportedForRole(role: PortalRole): Boolean = role in supportedRoles
}
