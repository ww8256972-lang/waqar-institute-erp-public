package com.waqar.institute.admin

import com.example.data.model.PortalRole
import com.example.data.model.StudentRecord
import com.example.data.model.UsernameAlias
import com.example.security.EnterpriseInputUploadValidator
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.UUID

/**
 * Structured outcome of a bulk CSV provisioning run.
 */
data class BulkProvisionResult(
    val totalRows: Int,
    val provisionedCount: Int,
    val skippedDuplicates: Int,
    val failedRows: Int,
    val errors: List<String>
) {
    fun summaryMessage(): String =
        "Bulk CSV: $provisionedCount provisioned, $skippedDuplicates duplicates skipped, " +
            "$failedRows failed of $totalRows rows." +
            errors.firstOrNull()?.let { " First error: $it" }.orEmpty()
}

/**
 * Bounded, collision-free bulk student provisioner for Admin CSV imports.
 *
 * - Streams the CSV (RFC 4180 quoted fields) with a 20 MB / 100,000-row cap.
 * - Sanitizes every field through [EnterpriseInputUploadValidator].
 * - Generates a unique username per student (in-batch set + live `usernames/{username}` check).
 * - Chunks writes at 150 students (2 ops each = 300 ops) so a Firestore `WriteBatch`
 *   never approaches its 500-operation hard limit.
 * - Requires explicit Admin authorization; Firestore rules remain the server authority.
 * - Never fabricates rows: output is derived strictly from the supplied CSV.
 */
object BulkStudentCsvProvisioner {

    const val MAX_CSV_CHARS: Long = 20L * 1024L * 1024L
    const val MAX_ROWS: Int = 100_000
    const val MAX_STUDENTS_PER_BATCH: Int = 150
    const val MAX_BATCH_OPS: Int = 450
    private const val MAX_ERRORS = 50
    private const val MAX_USERNAME_ATTEMPTS = 1_000

    private val REQUIRED_COLUMNS = listOf("fullname", "phone", "coursename", "batchname")

    suspend fun provision(
        input: InputStream,
        db: FirebaseFirestore,
        adminAuthorized: Boolean,
        actorUid: String
    ): BulkProvisionResult = withContext(Dispatchers.IO) {
        validateProvisioningAuthorization(adminAuthorized, actorUid)

        val reader = BufferedReader(InputStreamReader(input, Charsets.UTF_8))
        val csv = CsvRowReader(reader, MAX_CSV_CHARS)
        try {
            val headerRow = csv.nextRow()
                ?: return@withContext BulkProvisionResult(0, 0, 0, 0, listOf("CSV is empty."))
            val headerIndex = HashMap<String, Int>()
            headerRow.forEachIndexed { idx, raw ->
                val normalized = raw.trim().lowercase().replace(Regex("[^a-z0-9]"), "")
                if (normalized.isNotEmpty()) headerIndex.putIfAbsent(normalized, idx)
            }
            val missing = REQUIRED_COLUMNS.filter { it !in headerIndex }
            if (missing.isNotEmpty()) {
                return@withContext BulkProvisionResult(
                    0, 0, 0, 0,
                    listOf("Missing required CSV column(s): ${missing.joinToString()}")
                )
            }
            fun cell(row: List<String>, column: String): String {
                val idx = headerIndex[column] ?: return ""
                return row.getOrElse(idx) { "" }
            }

            var totalRows = 0
            var provisioned = 0
            var skipped = 0
            var failed = 0
            val errors = mutableListOf<String>()
            val allocatedUsernames = HashSet<String>()
            val seenRegistrationNumbers = HashSet<String>()

            var batch = db.batch()
            var batchOps = 0
            var batchStudents = 0

            suspend fun commitBatch() {
                if (batchOps == 0) return
                batch.commit().await()
                provisioned += batchStudents
                batch = db.batch()
                batchOps = 0
                batchStudents = 0
            }

            while (true) {
                val row = csv.nextRow() ?: break
                if (row.all { it.isBlank() }) continue
                totalRows++
                if (totalRows > MAX_ROWS) {
                    throw IllegalStateException("CSV exceeds the $MAX_ROWS row cap.")
                }
                val rowNo = totalRows + 1
                try {
                    val fullName = sanitize(cell(row, "fullname"), 100)
                    val phone = sanitize(cell(row, "phone"), 30)
                    val courseName = sanitize(cell(row, "coursename"), 120)
                    val batchName = sanitize(cell(row, "batchname"), 100)
                    val registrationNumber = sanitize(cell(row, "registrationnumber"), 40)

                    require(fullName.length >= 2) { "fullName is required (min 2 characters)." }
                    require(phone.isNotBlank()) { "phone is required." }
                    require(courseName.isNotBlank()) { "courseName is required." }
                    require(batchName.isNotBlank()) { "batchName is required." }

                    if (registrationNumber.isNotBlank() && !seenRegistrationNumbers.add(registrationNumber.lowercase())) {
                        skipped++
                        continue
                    }

                    val baseUsername = com.example.auth.FirebaseAuthServiceProvider
                        .normalizeUsername(fullName)
                        .ifBlank { "student" }
                        .take(40)
                    val candidate = allocateUniqueUsername(
                        base = baseUsername,
                        allocatedInBatch = allocatedUsernames,
                        existsInFirestore = { name ->
                            db.collection("usernames").document(name).get().await().exists()
                        }
                    )
                    allocatedUsernames.add(candidate)

                    val now = Timestamp.now()
                    val studentId = "stu_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                    val record = StudentRecord(
                        id = studentId,
                        enrollmentNo = registrationNumber.ifBlank {
                            "WCI-${System.currentTimeMillis() % 100_000}-$totalRows"
                        },
                        fullName = fullName,
                        email = "",
                        phone = phone,
                        guardianName = "",
                        guardianPhone = "",
                        courseId = "crs_${courseName.lowercase().replace(Regex("[^a-z0-9]"), "").take(8)}",
                        courseName = courseName,
                        batchId = "bat_${batchName.lowercase().replace(Regex("[^a-z0-9]"), "").take(8)}",
                        batchName = batchName,
                        status = "ACTIVE",
                        totalFeePaise = 0L,
                        paidFeePaise = 0L,
                        attendancePercent = 100,
                        photoUri = "",
                        attachmentName = "",
                        ownerUid = actorUid,
                        createdAt = now
                    )
                    // Placeholder owner id until the real Firebase Auth account is created by the
                    // existing credential-provisioning flow (matches the `cred_` convention).
                    val alias = UsernameAlias(
                        username = candidate,
                        uid = "cred_$candidate",
                        role = PortalRole.STUDENT.key,
                        email = "",
                        createdAt = now
                    )

                    batch.set(db.collection("students").document(studentId), record.toMap())
                    batch.set(db.collection("usernames").document(candidate), alias.toMap())
                    batchOps += 2
                    batchStudents++
                    if (batchStudents >= MAX_STUDENTS_PER_BATCH || batchOps >= MAX_BATCH_OPS) {
                        commitBatch()
                    }
                } catch (t: Throwable) {
                    failed++
                    if (errors.size < MAX_ERRORS) {
                        errors.add("Row $rowNo: ${t.localizedMessage ?: t.javaClass.simpleName}")
                    }
                }
            }
            commitBatch()
            BulkProvisionResult(
                totalRows = totalRows,
                provisionedCount = provisioned,
                skippedDuplicates = skipped,
                failedRows = failed,
                errors = errors
            )
        } finally {
            runCatching { reader.close() }
        }
    }

    private fun sanitize(raw: String, maxLength: Int): String =
        EnterpriseInputUploadValidator.sanitizeGeneralText(raw, maxLength)

    /** Fail-closed authorization guard shared by the ViewModel entrypoint and this utility. */
    internal fun validateProvisioningAuthorization(adminAuthorized: Boolean, actorUid: String) {
        require(adminAuthorized) { "Admin authorization is required for bulk student provisioning." }
        require(actorUid.isNotBlank()) { "Authenticated Admin UID is required." }
    }

    /**
     * Allocates a unique username: the sanitized base, then `base_2`, `base_3`, ... while the
     * candidate is already used in this CSV batch or already exists in Firestore.
     */
    internal suspend fun allocateUniqueUsername(
        base: String,
        allocatedInBatch: Set<String>,
        existsInFirestore: suspend (String) -> Boolean
    ): String {
        val cleanBase = base.take(40).ifBlank { "student" }
        var candidate = cleanBase
        var attempt = 1
        while (candidate in allocatedInBatch || existsInFirestore(candidate)) {
            attempt++
            if (attempt > MAX_USERNAME_ATTEMPTS) {
                throw IllegalStateException("Unable to allocate a unique username for '$cleanBase'.")
            }
            candidate = "${cleanBase.take(34)}_$attempt"
        }
        return candidate
    }

    /**
     * Streaming RFC 4180 row reader: quoted fields may contain commas, newlines and `""` escapes.
     * Enforces the total input cap while reading.
     */
    internal class CsvRowReader(
        private val reader: BufferedReader,
        private val maxChars: Long
    ) {
        private var consumed = 0L
        private var eof = false
        private var lookahead = NO_PEEK

        private fun readRaw(): Int {
            if (eof) return -1
            val c = reader.read()
            if (c == -1) {
                eof = true
                return -1
            }
            consumed++
            if (consumed > maxChars) {
                throw IllegalStateException("CSV input exceeds the ${maxChars / (1024 * 1024)} MB cap.")
            }
            return c
        }

        private fun read(): Int {
            if (lookahead != NO_PEEK) {
                val c = lookahead
                lookahead = NO_PEEK
                return c
            }
            return readRaw()
        }

        private fun peek(): Int {
            if (lookahead == NO_PEEK) lookahead = readRaw()
            return lookahead
        }

        fun nextRow(): List<String>? {
            val fields = mutableListOf<String>()
            val field = StringBuilder()
            var inQuotes = false
            var sawAny = false
            while (true) {
                val c = read()
                if (c == -1) {
                    if (inQuotes) throw IllegalStateException("Unterminated quoted CSV field.")
                    if (!sawAny) return null
                    fields.add(field.toString())
                    return fields
                }
                sawAny = true
                val ch = c.toChar()
                if (inQuotes) {
                    if (ch == '"') {
                        if (peek() == '"'.code) {
                            read()
                            field.append('"')
                        } else {
                            inQuotes = false
                        }
                    } else {
                        field.append(ch)
                    }
                } else {
                    when (ch) {
                        '"' -> inQuotes = true
                        ',' -> {
                            fields.add(field.toString())
                            field.setLength(0)
                        }
                        '\r' -> {
                            if (peek() == '\n'.code) read()
                            fields.add(field.toString())
                            return fields
                        }
                        '\n' -> {
                            fields.add(field.toString())
                            return fields
                        }
                        else -> field.append(ch)
                    }
                }
            }
        }

        private companion object {
            const val NO_PEEK = Int.MIN_VALUE
        }
    }
}
