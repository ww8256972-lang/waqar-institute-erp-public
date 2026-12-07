package com.waqar.institute.exam

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.StringReader
import java.util.zip.ZipInputStream

data class ParsedExcelMcq(
    val question: String,
    val options: List<String>,
    val correctOptionIndex: Int
)

data class ExcelMcqParseResult(
    val questions: List<ParsedExcelMcq>,
    val rejectedRows: Int,
    val errors: List<String>
)

/**
 * Pure-Kotlin unlimited MCQ bank parser for `.xlsx` and `.csv`.
 *
 * `.xlsx` is read with Android's built-in [ZipInputStream] + [XmlPullParser] (no Apache POI,
 * no native code). Hardened against zip bombs and XXE:
 * - 15 MB compressed input cap, 20 MB total decompressed XML cap, 50,000 shared strings.
 * - DTD/entity declarations are rejected and `FEATURE_PROCESS_DOCDECL` is disabled.
 *
 * Supports a tabular layout (`Question | A | B | C | D | Answer`) and a stacked vertical
 * layout (question, 4 options, answer). Answers are fail-closed: an invalid or missing
 * answer rejects the row instead of defaulting to option A.
 */
object ExcelMcqBankParser {

    const val MAX_MCQS = 2_000
    const val MAX_INPUT_BYTES = 15L * 1024 * 1024
    const val MAX_DECOMPRESSED_BYTES = 20L * 1024 * 1024
    const val MAX_SHARED_STRINGS = 50_000
    private const val MAX_ROWS = 20_000
    private const val MAX_ERRORS = 50

    fun parse(input: InputStream, fileName: String = ""): ExcelMcqParseResult {
        val buffered = BufferedInputStream(input)
        buffered.mark(4)
        val magic = ByteArray(4)
        val magicRead = buffered.read(magic)
        buffered.reset()
        val isZip = magicRead == 4 &&
            magic[0] == 'P'.code.toByte() && magic[1] == 'K'.code.toByte()
        val isExcelName = fileName.endsWith(".xlsx", ignoreCase = true)
        return if (isZip || isExcelName) {
            parseXlsx(buffered)
        } else {
            parseCsvInput(buffered)
        }
    }

    // ------------------------------------------------------------------
    // CSV
    // ------------------------------------------------------------------

    private fun parseCsvInput(input: InputStream): ExcelMcqParseResult {
        val bounded = BoundedInputStream(input, MAX_INPUT_BYTES)
        val text = bounded.use { it.readBytes().toString(Charsets.UTF_8) }
        val rows = parseCsvRows(text)
        return parseRows(rows)
    }

    internal fun parseCsvRows(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var fields = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                inQuotes && ch == '"' && i + 1 < text.length && text[i + 1] == '"' -> {
                    field.append('"'); i += 2; continue
                }
                ch == '"' -> inQuotes = !inQuotes
                !inQuotes && ch == ',' -> {
                    fields.add(field.toString()); field.setLength(0)
                }
                !inQuotes && (ch == '\n' || ch == '\r') -> {
                    if (ch == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    fields.add(field.toString()); field.setLength(0)
                    rows.add(fields.toList()); fields = mutableListOf()
                }
                else -> field.append(ch)
            }
            i++
        }
        if (field.isNotEmpty() || fields.isNotEmpty()) {
            fields.add(field.toString())
            rows.add(fields.toList())
        }
        return rows
    }

    // ------------------------------------------------------------------
    // XLSX (ZipInputStream + XmlPullParser)
    // ------------------------------------------------------------------

    private fun parseXlsx(input: InputStream): ExcelMcqParseResult {
        val boundedInput = BoundedInputStream(input, MAX_INPUT_BYTES)
        var sharedStringsXml: String? = null
        var sheetXml: String? = null
        var totalDecompressed = 0L

        ZipInputStream(boundedInput).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name ?: ""
                if (name == "xl/sharedStrings.xml" || name == "xl/worksheets/sheet1.xml") {
                    val remaining = MAX_DECOMPRESSED_BYTES - totalDecompressed
                    if (remaining <= 0L) throw SecurityException("Excel decompressed size cap exceeded.")
                    val content = readEntryBounded(zip, remaining)
                    totalDecompressed += content.size
                    if (name == "xl/sharedStrings.xml") sharedStringsXml = content.toString(Charsets.UTF_8)
                    else sheetXml = content.toString(Charsets.UTF_8)
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val sheet = sheetXml ?: throw IllegalArgumentException("No worksheet found in the Excel file.")
        val shared = sharedStringsXml?.let { parseSharedStrings(it) } ?: emptyList()
        val rows = parseWorksheetRows(sheet, shared)
        return parseRows(rows)
    }

    private fun readEntryBounded(zip: ZipInputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = zip.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) throw SecurityException("Excel decompressed size cap exceeded.")
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    /** Local tag name without any namespace prefix (e.g. `x:row` -> `row`). */
    private fun XmlPullParser.localName(): String = name?.substringAfter(':') ?: ""

    private fun newSafeParser(xml: String): XmlPullParser {
        if (xml.contains("<!DOCTYPE", ignoreCase = true) || xml.contains("<!ENTITY", ignoreCase = true)) {
            throw SecurityException("Excel XML contains a DTD/entity declaration; rejected (XXE).")
        }
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
        parser.setInput(StringReader(xml))
        return parser
    }

    internal fun parseSharedStrings(xml: String): List<String> {
        val parser = newSafeParser(xml)
        val out = mutableListOf<String>()
        var current: StringBuilder? = null
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.localName()) {
                    "si" -> current = StringBuilder()
                    "t" -> current?.append(parser.nextText())
                }
                XmlPullParser.END_TAG -> if (parser.localName() == "si") {
                    current?.let { out.add(it.toString()) }
                    current = null
                    if (out.size >= MAX_SHARED_STRINGS) return out
                }
            }
            event = parser.next()
        }
        return out
    }

    internal fun parseWorksheetRows(xml: String, sharedStrings: List<String>): List<List<String>> {
        val parser = newSafeParser(xml)
        val rows = mutableListOf<List<String>>()
        var currentRow: MutableList<String>? = null
        var cellColumn = -1
        var cellType = ""
        var value: StringBuilder? = null
        var inlineText: StringBuilder? = null
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.localName()) {
                    "row" -> currentRow = mutableListOf()
                    "c" -> {
                        cellColumn = columnIndex(parser.getAttributeValue(null, "r"))
                        cellType = parser.getAttributeValue(null, "t").orEmpty()
                        value = StringBuilder()
                        inlineText = null
                    }
                    "v" -> value?.append(parser.nextText())
                    "is" -> inlineText = StringBuilder()
                    "t" -> if (inlineText != null) inlineText!!.append(parser.nextText())
                }
                XmlPullParser.END_TAG -> when (parser.localName()) {
                    "c" -> {
                        val row = currentRow
                        if (row != null && cellColumn >= 0) {
                            val resolved = when (cellType) {
                                "s" -> sharedStrings.getOrElse(value?.toString()?.trim()?.toIntOrNull() ?: -1) { "" }
                                "inlineStr" -> inlineText?.toString().orEmpty()
                                else -> value?.toString().orEmpty()
                            }
                            while (row.size < cellColumn) row.add("")
                            if (row.size == cellColumn) row.add(resolved) else row[cellColumn] = resolved
                        }
                        value = null
                        inlineText = null
                    }
                    "row" -> {
                        currentRow?.let { rows.add(it.toList()) }
                        currentRow = null
                        if (rows.size >= MAX_ROWS) return rows
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun columnIndex(cellRef: String?): Int {
        if (cellRef.isNullOrBlank()) return -1
        var col = 0
        var sawLetter = false
        for (ch in cellRef) {
            if (ch in 'A'..'Z') {
                col = col * 26 + (ch - 'A' + 1)
                sawLetter = true
            } else {
                break
            }
        }
        return if (sawLetter) col - 1 else -1
    }

    // ------------------------------------------------------------------
    // Unified row pipeline (tabular + stacked layouts)
    // ------------------------------------------------------------------

    internal fun parseRows(rows: List<List<String>>): ExcelMcqParseResult {
        val questions = mutableListOf<ParsedExcelMcq>()
        val errors = mutableListOf<String>()
        var rejected = 0
        var index = 0
        var isFirstContentRow = true

        while (index < rows.size && questions.size < MAX_MCQS) {
            val row = rows[index].map { it.trim() }
            if (row.all { it.isBlank() }) {
                index++
                continue
            }
            if (isFirstContentRow && looksLikeHeader(row)) {
                isFirstContentRow = false
                index++
                continue
            }
            isFirstContentRow = false

            // Layout 1: tabular Question | A | B | C | D | Answer
            val nonBlank = row.filter { it.isNotBlank() }
            if (nonBlank.size >= 6 && row[0].isNotBlank()) {
                val options = listOf(row[1], row[2], row[3], row[4])
                val answerIdx = parseAnswerIndex(row[5], options)
                if (options.any { it.isBlank() } || answerIdx < 0) {
                    rejected++
                    if (errors.size < MAX_ERRORS) errors.add("Row ${index + 1}: invalid options or answer in tabular layout.")
                } else {
                    questions.add(ParsedExcelMcq(row[0], options, answerIdx))
                }
                index++
                continue
            }

            // Layout 2: stacked question, 4 options, answer
            if (row[0].isNotBlank() && index + 5 < rows.size) {
                val optionRows = rows.subList(index + 1, index + 5).map { it.firstOrNull().orEmpty().trim() }
                val answerRow = rows[index + 5].firstOrNull().orEmpty().trim()
                val options = optionRows.map { stripOptionPrefix(it) }
                val answerIdx = parseAnswerIndex(answerRow, options)
                if (options.any { it.isBlank() } || answerIdx < 0) {
                    rejected++
                    if (errors.size < MAX_ERRORS) errors.add("Row ${index + 1}: incomplete stacked MCQ or invalid answer.")
                    index++
                } else {
                    questions.add(ParsedExcelMcq(row[0], options, answerIdx))
                    index += 6
                }
                continue
            }

            rejected++
            if (errors.size < MAX_ERRORS) errors.add("Row ${index + 1}: unrecognized layout.")
            index++
        }
        return ExcelMcqParseResult(questions = questions, rejectedRows = rejected, errors = errors)
    }

    private fun looksLikeHeader(row: List<String>): Boolean {
        // Exact-token match only: a real first question such as
        // "Question number 1?" with an "Option A1" cell must NOT be eaten as a header.
        val cells = row.map { it.trim().lowercase().trimEnd(':') }
        return cells.contains("question") &&
            cells.any { it == "answer" || it.startsWith("option") }
    }

    private fun stripOptionPrefix(raw: String): String =
        raw.replace(Regex("^(?:option\\s*)?[A-Da-d1-4][).:\\-]\\s*"), "").trim()

    /** Fail-closed answer parsing: letter, 1-based number, or exact option text; else -1. */
    internal fun parseAnswerIndex(raw: String, options: List<String>): Int {
        val clean = raw.trim()
            .replace(Regex("(?i)^answer\\s*[:\\-]?\\s*"), "")
            .replace(Regex("(?i)^ans\\s*[:\\-]?\\s*"), "")
            .replace(Regex("(?i)^option\\s*"), "")
            .trim()
        if (clean.isEmpty()) return -1
        when (clean.uppercase()) {
            "A", "1" -> return 0
            "B", "2" -> return 1
            "C", "3" -> return 2
            "D", "4" -> return 3
        }
        val byText = options.indexOfFirst { it.equals(clean, ignoreCase = true) }
        return if (byText in 0..3) byText else -1
    }

    // ------------------------------------------------------------------
    // Bounded stream
    // ------------------------------------------------------------------

    private class BoundedInputStream(
        private val delegate: InputStream,
        private val maxBytes: Long
    ) : InputStream() {
        private var readBytes = 0L

        override fun read(): Int {
            val b = delegate.read()
            if (b >= 0) {
                readBytes++
                if (readBytes > maxBytes) throw SecurityException("Input exceeds the size cap.")
            }
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = delegate.read(b, off, len)
            if (n > 0) {
                readBytes += n
                if (readBytes > maxBytes) throw SecurityException("Input exceeds the size cap.")
            }
            return n
        }

        override fun close() = delegate.close()
    }
}
