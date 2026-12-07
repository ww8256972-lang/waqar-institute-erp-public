package com.waqar.institute

import com.example.biometric.ExamBiometricPassToken
import com.example.exam.ExamWindowState
import com.example.exam.TamperProofExamClock
import com.waqar.institute.exam.ExcelMcqBankParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Regression coverage for Phases 38-41: Excel/CSV MCQ parsing, IST exam scheduling math and
 * the exam biometric pass token. Every assertion fails if its guard is removed.
 */
@RunWith(RobolectricTestRunner::class)
class ExamBiometricScheduleExcelTest {

    private fun escapeXml(raw: String): String =
        raw.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun rowXml(rowNum: Int, values: List<String>): String {
        val cells = values.mapIndexed { idx, value ->
            val col = ('A' + idx)
            """<c r="$col$rowNum" t="inlineStr"><is><t>${escapeXml(value)}</t></is></c>"""
        }.joinToString("")
        return """<row r="$rowNum">$cells</row>"""
    }

    private fun sheetXml(rows: List<List<String>>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { idx, row -> append(rowXml(idx + 1, row)) }
        append("</sheetData></worksheet>")
    }

    private fun buildXlsx(sheet: String): ByteArray {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zip ->
            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            zip.write(sheet.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        return bos.toByteArray()
    }

    private fun tabularRows(count: Int): List<List<String>> = (1..count).map { i ->
        val answer = listOf("A", "B", "C", "D")[(i - 1) % 4]
        listOf("Question number $i?", "Option A$i", "Option B$i", "Option C$i", "Option D$i", answer)
    }

    @Test
    fun xlsxParser_handles50And200TabularMcqs_andRejectsInvalidAnswers() {
        val fifty = ExcelMcqBankParser.parse(ByteArrayInputStream(buildXlsx(sheetXml(tabularRows(50)))))
        assertEquals(50, fifty.questions.size)
        assertEquals(0, fifty.rejectedRows)
        assertEquals(0, fifty.questions.first().correctOptionIndex)
        assertEquals(1, fifty.questions[1].correctOptionIndex)

        val twoHundred = ExcelMcqBankParser.parse(ByteArrayInputStream(buildXlsx(sheetXml(tabularRows(200)))))
        assertEquals(200, twoHundred.questions.size)

        val withInvalid = tabularRows(3).toMutableList().apply {
            this[1] = listOf("Bad answer?", "A1", "B1", "C1", "D1", "E")
            this[2] = listOf("Missing option?", "A3", "", "C3", "D3", "A")
        }
        val invalid = ExcelMcqBankParser.parse(ByteArrayInputStream(buildXlsx(sheetXml(withInvalid))))
        assertEquals(1, invalid.questions.size)
        assertEquals(2, invalid.rejectedRows)
        assertTrue(invalid.errors.isNotEmpty())
    }

    @Test
    fun xlsxParser_supportsStackedVerticalLayout_andSkipsHeaderRow() {
        val rows = listOf(
            listOf("Question", "Option A", "Option B", "Option C", "Option D", "Answer"),
            listOf("What is RAM?"),
            listOf("A) Random Access Memory"),
            listOf("B) Read Access Memory"),
            listOf("C) Rapid Access Module"),
            listOf("D) Runtime Access Memory"),
            listOf("Answer: A")
        )
        val result = ExcelMcqBankParser.parse(ByteArrayInputStream(buildXlsx(sheetXml(rows))))
        assertEquals(1, result.questions.size)
        assertEquals(0, result.questions.first().correctOptionIndex)
        assertEquals("Random Access Memory", result.questions.first().options[0])
    }

    @Test
    fun csvParser_parsesQuotedCommas_andFailsClosedOnBadAnswer() {
        val csv = "What is 2+2?,\"Four, exactly\",Five,Six,Seven,A\nWhat is CPU?,ALU,GPU,PSU,RAM,?\n"
        val result = ExcelMcqBankParser.parse(ByteArrayInputStream(csv.toByteArray()), "bank.csv")
        assertEquals(1, result.questions.size)
        assertEquals("Four, exactly", result.questions.first().options[0])
        assertEquals(1, result.rejectedRows)
    }

    @Test
    fun xlsxParser_enforcesZipBombCap() {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zip ->
            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            val chunk = ByteArray(64 * 1024) { 'A'.code.toByte() }
            // > 20 MB decompressed from a tiny compressed stream.
            repeat(321) { zip.write(chunk) }
            zip.closeEntry()
        }
        assertThrows(SecurityException::class.java) {
            ExcelMcqBankParser.parse(ByteArrayInputStream(bos.toByteArray()))
        }
    }

    @Test
    fun xlsxParser_rejectsDtdAndEntityDeclarations() {
        val evilSheet = """<?xml version="1.0"?><!DOCTYPE foo [<!ENTITY xxe SYSTEM "file:///etc/passwd">]><worksheet><sheetData/></worksheet>"""
        assertThrows(SecurityException::class.java) {
            ExcelMcqBankParser.parse(ByteArrayInputStream(buildXlsx(evilSheet)))
        }
    }

    @Test
    fun istClock_convertsAndRejectsImpossibleDates_andEvaluatesWindow() {
        val epoch = TamperProofExamClock.istDateTimeToEpochMs(2026, 12, 28, 22, 0)
        assertTrue("28 Dec 2026 22:00 IST must be a valid epoch", epoch > 0L)
        assertEquals("28 Dec 2026, 10:00 PM IST", TamperProofExamClock.formatIstDisplay(epoch))

        assertEquals(0L, TamperProofExamClock.istDateTimeToEpochMs(2026, 2, 31, 10, 0))
        assertEquals(0L, TamperProofExamClock.istDateTimeToEpochMs(2026, 13, 1, 10, 0))
        assertEquals(0L, TamperProofExamClock.istDateTimeToEpochMs(2026, 12, 1, 24, 0))

        assertEquals(ExamWindowState.UPCOMING, TamperProofExamClock.evaluateExamWindow(1_000L, 2_000L, 5_000L))
        assertEquals(ExamWindowState.LIVE, TamperProofExamClock.evaluateExamWindow(3_000L, 2_000L, 5_000L))
        assertEquals(ExamWindowState.ENDED, TamperProofExamClock.evaluateExamWindow(6_000L, 2_000L, 5_000L))
        assertEquals(ExamWindowState.LIVE, TamperProofExamClock.evaluateExamWindow(3_000L, 0L, 0L))

        val twoDaysFourHours = ((2L * 24L + 4L) * 3600L + 15L * 60L + 9L) * 1000L
        assertEquals("2d 04:15:09", TamperProofExamClock.formatCountdownDdHhMmSs(twoDaysFourHours))
        assertEquals("00:05:12", TamperProofExamClock.formatCountdownDdHhMmSs((5L * 60L + 12L) * 1000L))
        assertEquals("00:00:00", TamperProofExamClock.formatCountdownDdHhMmSs(-500L))
    }

    @Test
    fun examBiometricPassToken_bindsStudentExamAndExpiresAfter120s() {
        val token = ExamBiometricPassToken(
            studentId = "stu_1",
            examId = "exm_1",
            verifiedElapsedMs = 1_000L,
            cosineScore = 0.9f,
            challengePassed = true
        )
        assertTrue(token.isValidFor("stu_1", "exm_1", 1_000L + 119_999L))
        assertFalse(token.isValidFor("stu_1", "exm_1", 1_000L + 120_001L))
        assertFalse(token.isValidFor("stu_2", "exm_1", 2_000L))
        assertFalse(token.isValidFor("stu_1", "exm_2", 2_000L))
        assertFalse(token.copy(cosineScore = 0.5f).isValidFor("stu_1", "exm_1", 2_000L))
        assertFalse(token.copy(challengePassed = false).isValidFor("stu_1", "exm_1", 2_000L))
        assertFalse(token.isValidFor("stu_1", "exm_1", 500L)) // before issue time
    }
}
