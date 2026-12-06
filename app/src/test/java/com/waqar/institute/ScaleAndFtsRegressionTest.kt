package com.waqar.institute

import com.example.data.local.InstituteLocalDatabase
import com.example.ui.designsystem.toStableImmutableList
import com.waqar.institute.admin.BulkStudentCsvProvisioner
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.StringReader

/**
 * Regression coverage for Phases 28–30:
 * FTS4 query sanitization, bulk CSV parsing/authorization/username allocation, and the
 * snapshot-stable immutable list helper.
 */
class ScaleAndFtsRegressionTest {

    @Test
    fun sanitizeFtsQuery_stripsOperatorsAndCapsTermsAndLength() {
        assertEquals("ravi* kumar*", InstituteLocalDatabase.sanitizeFtsQuery("ravi kumar"))
        assertEquals("python*", InstituteLocalDatabase.sanitizeFtsQuery("\"python\""))
        assertEquals("tally* gst*", InstituteLocalDatabase.sanitizeFtsQuery("tally OR gst"))
        val capped = InstituteLocalDatabase.sanitizeFtsQuery((1..20).joinToString(" ") { "term$it" })
        assertTrue("query must be capped at 64 chars, was ${capped.length}", capped.length <= 64)
        assertEquals(8, capped.split(" ").size)
        assertEquals("", InstituteLocalDatabase.sanitizeFtsQuery("   "))
        assertEquals("", InstituteLocalDatabase.sanitizeFtsQuery("!!!"))
    }

    @Test
    fun csvRowReader_parsesRfc4180QuotedCommasNewlinesAndEscapedQuotes() {
        val csv = "a,b\r\n\"x, y\",\"line1\nline2\"\r\n\"he said \"\"hi\"\"\",z\n"
        val reader = BulkStudentCsvProvisioner.CsvRowReader(BufferedReader(StringReader(csv)), 10_000L)
        assertEquals(listOf("a", "b"), reader.nextRow())
        assertEquals(listOf("x, y", "line1\nline2"), reader.nextRow())
        assertEquals(listOf("he said \"hi\"", "z"), reader.nextRow())
        assertEquals(null, reader.nextRow())
    }

    @Test
    fun csvRowReader_enforcesInputCap() {
        val oversized = "a".repeat(200)
        val reader = BulkStudentCsvProvisioner.CsvRowReader(BufferedReader(StringReader(oversized)), 100L)
        assertThrows(IllegalStateException::class.java) { reader.nextRow() }
    }

    @Test
    fun allocateUniqueUsername_resolvesInBatchAndFirestoreCollisions() = runBlocking {
        val allocatedInBatch = setOf("ravi", "ravi_3")
        val takenInFirestore = setOf("ravi_2")
        val allocated = BulkStudentCsvProvisioner.allocateUniqueUsername(
            base = "ravi",
            allocatedInBatch = allocatedInBatch,
            existsInFirestore = { candidate -> candidate in takenInFirestore }
        )
        assertEquals("ravi_4", allocated)
    }

    @Test
    fun provisioningAuthorizationGuard_failsClosedForNonAdminOrBlankActor() {
        assertThrows(IllegalArgumentException::class.java) {
            BulkStudentCsvProvisioner.validateProvisioningAuthorization(
                adminAuthorized = false,
                actorUid = "uid_admin"
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            BulkStudentCsvProvisioner.validateProvisioningAuthorization(
                adminAuthorized = true,
                actorUid = "   "
            )
        }
        // Authorized Admin passes without throwing.
        BulkStudentCsvProvisioner.validateProvisioningAuthorization(
            adminAuthorized = true,
            actorUid = "uid_admin"
        )
    }

    @Test
    fun toStableImmutableList_returnsPersistentImmutableSnapshot() {
        val original = listOf(1, 2, 3)
        val immutable = original.toStableImmutableList()
        assertEquals(listOf(1, 2, 3), immutable)
        val extended = immutable.add(4)
        // Persistent structure: the original snapshot is never mutated.
        assertEquals(3, immutable.size)
        assertEquals(4, extended.size)
        assertTrue(immutable is kotlinx.collections.immutable.ImmutableList<*>)
    }
}
