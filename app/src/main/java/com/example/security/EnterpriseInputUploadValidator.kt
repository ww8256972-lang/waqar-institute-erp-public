package com.example.security

import android.os.Build
import java.util.Locale

/**
 * Enterprise Input Schema, Path Traversal & Upload Security Validator (PDF Sections 7 & 8).
 *
 * Enforces:
 * - Strict MIME / extension allowlisting for student/staff portraits and study material attachments.
 * - Explicit rejection of executable payloads (`.exe`, `.sh`, `.bat`, `.cmd`, `.apk`, `.dex`, `.so`, `.elf`, `.js`, `.jsp`, `.php`, `.py`).
 * - Path traversal prevention (`..`, `../`, `..\`, `%2e%2e`, null bytes `\u0000`).
 * - Maximum size limits on inline `data:` URIs and text fields.
 * - Safe filename sanitization before storage or metadata persistence.
 */
object EnterpriseInputUploadValidator {

    const val MAX_INLINE_DATA_URI_CHARS: Int = 512_000 // ~384 KB binary payload cap for Firestore-safe inline portraits
    const val MAX_FILENAME_LENGTH: Int = 200

    /** Maximum decoded byte size for an inline data-URI image. */
    const val MAX_DECODED_IMAGE_BYTES: Int = 384_000
    /** Maximum width/height (pixels) accepted for inline images. */
    const val MAX_IMAGE_DIMENSION: Int = 12_000
    private val BASE64_STRICT_PATTERN = Regex("^[A-Za-z0-9+/]*={0,2}$")

    private val ALLOWED_IMAGE_MIMES = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp"
    )

    private val ALLOWED_DOCUMENT_EXTENSIONS = setOf(
        "pdf", "png", "jpg", "jpeg", "webp", "txt", "doc", "docx", "ppt", "pptx", "xls", "xlsx", "csv", "mp4"
    )

    private val FORBIDDEN_EXECUTABLE_EXTENSIONS = setOf(
        "exe", "dll", "so", "dex", "apk", "aab", "jar", "class",
        "sh", "bash", "bat", "cmd", "ps1", "vbs", "js", "mjs",
        "php", "jsp", "jspx", "asp", "aspx", "py", "rb", "pl", "cgi", "elf", "msi", "scr"
    )

    data class UploadValidationResult(
        val valid: Boolean,
        val sanitizedName: String,
        val reason: String
    )

    /**
     * Validates and sanitizes an uploaded file name or attachment label.
     * Rejects path traversal sequences (`..`, `/`, `\`, `%2e%2e`, null bytes) and executable extensions.
     */
    fun validateAndSanitizeFileName(rawFileName: String): UploadValidationResult {
        val trimmed = rawFileName.trim()
        if (trimmed.isEmpty()) {
            return UploadValidationResult(valid = true, sanitizedName = "", reason = "Empty filename allowed")
        }
        if (trimmed.length > MAX_FILENAME_LENGTH) {
            return UploadValidationResult(
                valid = false,
                sanitizedName = "",
                reason = "Attachment filename exceeds maximum length ($MAX_FILENAME_LENGTH chars)."
            )
        }
        val lower = trimmed.lowercase(Locale.US)
        if (trimmed.contains('\u0000') ||
            lower.contains("..") ||
            lower.contains("%2e%2e") ||
            lower.contains("%2f") ||
            lower.contains("%5c") ||
            trimmed.startsWith("/") ||
            trimmed.startsWith("\\")
        ) {
            return UploadValidationResult(
                valid = false,
                sanitizedName = "",
                reason = "Path traversal sequence detected in filename."
            )
        }

        // Check extension if file-like (ignore verified Aadhaar badge strings like "Verified Aadhaar: XXXX-XXXX-1234")
        if (!trimmed.startsWith("Verified Aadhaar:") && trimmed.contains('.')) {
            val ext = lower.substringAfterLast('.', "").trim()
            if (ext in FORBIDDEN_EXECUTABLE_EXTENSIONS) {
                return UploadValidationResult(
                    valid = false,
                    sanitizedName = "",
                    reason = "Executable or script file extension '.$ext' is strictly prohibited."
                )
            }
            // Reject double-extension spoofing such as "syllabus.pdf.exe" or "photo.jpg.sh"
            val parts = lower.split('.').drop(1)
            if (parts.any { it in FORBIDDEN_EXECUTABLE_EXTENSIONS }) {
                return UploadValidationResult(
                    valid = false,
                    sanitizedName = "",
                    reason = "Disguised double-extension executable payload is prohibited."
                )
            }
            if (ext.isNotEmpty() && ext !in ALLOWED_DOCUMENT_EXTENSIONS) {
                return UploadValidationResult(
                    valid = false,
                    sanitizedName = "",
                    reason = "Unsupported file extension '.$ext'."
                )
            }
        }

        val sanitized = trimmed
            .replace(Regex("[\\\\/:*?\"<>|\\x00-\\x1F]"), "_")
            .take(MAX_FILENAME_LENGTH)
        return UploadValidationResult(valid = true, sanitizedName = sanitized, reason = "OK")
    }

    /**
     * Validates actual file content magic bytes against allowed image types.
     * Rejects spoofed MIME/extension where bytes don't match a real JPEG/PNG/WebP image.
     */
    fun validateImageMagicBytes(data: ByteArray): UploadValidationResult {
        if (data.isEmpty()) {
            return UploadValidationResult(valid = false, sanitizedName = "", reason = "Empty file content.")
        }
        val type = detectImageTypeFromMagic(data)
            ?: return UploadValidationResult(valid = false, sanitizedName = "", reason = "Content magic bytes do not match a valid JPEG/PNG/WebP image.")
        return UploadValidationResult(valid = true, sanitizedName = "", reason = "Magic bytes verified: $type")
    }

    /** Returns detected image type from magic bytes, or null. */
    fun detectImageTypeFromMagic(data: ByteArray): String? {
        if (data.size < 4) return null
        // JPEG: FF D8 FF
        if (data[0] == 0xFF.toByte() && data[1] == 0xD8.toByte() && data[2] == 0xFF.toByte()) return "image/jpeg"
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (data.size >= 8 && data[0] == 0x89.toByte() && data[1] == 0x50.toByte() && data[2] == 0x4E.toByte() && data[3] == 0x47.toByte() &&
            data[4] == 0x0D.toByte() && data[5] == 0x0A.toByte() && data[6] == 0x1A.toByte() && data[7] == 0x0A.toByte()) return "image/png"
        // WebP: RIFF....WEBP
        if (data.size >= 12 && data[0] == 'R'.code.toByte() && data[1] == 'I'.code.toByte() && data[2] == 'F'.code.toByte() && data[3] == 'F'.code.toByte() &&
            data[8] == 'W'.code.toByte() && data[9] == 'E'.code.toByte() && data[10] == 'B'.code.toByte() && data[11] == 'P'.code.toByte()) return "image/webp"
        return null
    }

    /**
     * Validates a portrait photo URI (`data:image/...;base64,...`, `content://...`, `https://...`, or empty).
     */
    fun validatePhotoOrAttachmentUri(rawUri: String): UploadValidationResult {
        val trimmed = rawUri.trim()
        if (trimmed.isEmpty()) {
            return UploadValidationResult(valid = true, sanitizedName = "", reason = "Empty URI allowed")
        }
        if (trimmed.length > MAX_INLINE_DATA_URI_CHARS) {
            return UploadValidationResult(
                valid = false,
                sanitizedName = "",
                reason = "Upload payload exceeds maximum permitted size (${MAX_INLINE_DATA_URI_CHARS} bytes)."
            )
        }
        val lower = trimmed.lowercase(Locale.US)
        if (trimmed.contains('\u0000') || lower.contains("../") || lower.contains("..\\") || lower.contains("%2e%2e")) {
            return UploadValidationResult(
                valid = false,
                sanitizedName = "",
                reason = "Path traversal sequence detected in URI."
            )
        }
        if (lower.startsWith("javascript:") || lower.startsWith("vbscript:") || lower.startsWith("file://")) {
            return UploadValidationResult(
                valid = false,
                sanitizedName = "",
                reason = "Unsafe URI scheme is strictly prohibited."
            )
        }
        if (lower.startsWith("data:")) {
            val mimeHeader = lower.substringAfter("data:").substringBefore(";").substringBefore(",")
            if (mimeHeader !in ALLOWED_IMAGE_MIMES) {
                return UploadValidationResult(
                    valid = false,
                    sanitizedName = "",
                    reason = "Disallowed inline data URI MIME type '$mimeHeader'. Only JPEG, PNG, and WebP images are permitted."
                )
            }
            val base64Marker = ";base64,"
            val markerIdx = lower.indexOf(base64Marker)
            if (markerIdx >= 0) {
                // Validate the FULL inline Base64 payload, not a 32-char prefix:
                // full payload size bound + strict decoding integrity + image magic bytes + format bounds.
                val base64Payload = trimmed.substring(markerIdx + base64Marker.length).trim()
                if (base64Payload.isEmpty()) {
                    return UploadValidationResult(valid = false, sanitizedName = "", reason = "Empty inline data-URI Base64 payload.")
                }
                val rawBytes = decodeBase64Strict(base64Payload)
                    ?: return UploadValidationResult(
                        valid = false,
                        sanitizedName = "",
                        reason = "Inline data-URI Base64 payload failed strict decoding integrity check."
                    )
                if (rawBytes.isEmpty() || rawBytes.size > MAX_DECODED_IMAGE_BYTES) {
                    return UploadValidationResult(
                        valid = false,
                        sanitizedName = "",
                        reason = "Inline data-URI image payload size out of bounds (max $MAX_DECODED_IMAGE_BYTES bytes)."
                    )
                }
                val magicCheck = validateImageMagicBytes(rawBytes)
                if (!magicCheck.valid) {
                    return UploadValidationResult(
                        valid = false,
                        sanitizedName = "",
                        reason = "Data URI payload magic bytes do not match expected image type."
                    )
                }
                val detectedMime = detectImageTypeFromMagic(rawBytes)
                val expectedMime = if (mimeHeader == "image/jpg") "image/jpeg" else mimeHeader
                if (detectedMime != expectedMime) {
                    return UploadValidationResult(
                        valid = false,
                        sanitizedName = "",
                        reason = "Data URI MIME type '$mimeHeader' does not match decoded image magic bytes '$detectedMime'."
                    )
                }
                val formatCheck = checkImageFormatBounds(rawBytes)
                if (!formatCheck.valid) {
                    return UploadValidationResult(valid = false, sanitizedName = "", reason = formatCheck.reason)
                }
            } else {
                return UploadValidationResult(
                    valid = false,
                    sanitizedName = "",
                    reason = "Inline data URI must use ;base64, encoding."
                )
            }
        }
        return UploadValidationResult(valid = true, sanitizedName = trimmed, reason = "OK")
    }

    /** Strict RFC 4648 Base64 decoding; rejects illegal chars, bad length, and misplaced padding. */
    @android.annotation.SuppressLint("NewApi")
    private fun decodeBase64Strict(payload: String): ByteArray? {
        if (payload.isEmpty()) return null
        // Length must be a multiple of 4 for strict padded Base64.
        if (payload.length % 4 != 0) return null
        if (!BASE64_STRICT_PATTERN.matches(payload)) return null
        val padIndex = payload.indexOf('=')
        if (padIndex >= 0) {
            if (payload.substring(padIndex).any { it != '=' }) return null
            if (payload.length - padIndex > 2) return null
        }
        return try {
            if (Build.VERSION.SDK_INT == 0 || Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                java.util.Base64.getDecoder().decode(payload)
            } else {
                android.util.Base64.decode(payload, android.util.Base64.NO_WRAP)
            }
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    /** Validates image format bounds beyond magic bytes (minimal sizes + safe dimensions + container length). */
    private fun checkImageFormatBounds(data: ByteArray): UploadValidationResult {
        val type = detectImageTypeFromMagic(data) ?: return UploadValidationResult(false, "", "Unknown image format.")
        when (type) {
            "image/jpeg" -> {
                if (data.size < 4) return UploadValidationResult(false, "", "JPEG payload too small.")
            }
            "image/png" -> {
                // PNG signature(8) + length(4) + "IHDR"(4) + width(4) + height(4)
                if (data.size < 24) return UploadValidationResult(false, "", "PNG payload too small for IHDR.")
                if (data[12] != 'I'.code.toByte() || data[13] != 'H'.code.toByte() ||
                    data[14] != 'D'.code.toByte() || data[15] != 'R'.code.toByte()
                ) return UploadValidationResult(false, "", "PNG missing IHDR chunk.")
                val width = readInt32BigEndian(data, 16)
                val height = readInt32BigEndian(data, 20)
                if (width <= 0 || height <= 0) return UploadValidationResult(false, "", "PNG non-positive dimensions.")
                if (width > MAX_IMAGE_DIMENSION || height > MAX_IMAGE_DIMENSION) {
                    return UploadValidationResult(false, "", "PNG dimensions exceed safe bound ($MAX_IMAGE_DIMENSION).")
                }
            }
            "image/webp" -> {
                if (data.size < 12) return UploadValidationResult(false, "", "WebP payload too small for RIFF header.")
                val riffChunkSize = readInt32LittleEndian(data, 4)
                if (riffChunkSize < 4 || (8L + riffChunkSize) > data.size.toLong()) {
                    return UploadValidationResult(false, "", "WebP RIFF chunk length exceeds payload bounds.")
                }
            }
        }
        return UploadValidationResult(valid = true, sanitizedName = "", reason = "OK")
    }

    private fun readInt32BigEndian(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 24) or
            ((data[offset + 1].toInt() and 0xFF) shl 16) or
            ((data[offset + 2].toInt() and 0xFF) shl 8) or
            (data[offset + 3].toInt() and 0xFF)

    private fun readInt32LittleEndian(data: ByteArray, offset: Int): Int =
        (data[offset].toInt() and 0xFF) or
            ((data[offset + 1].toInt() and 0xFF) shl 8) or
            ((data[offset + 2].toInt() and 0xFF) shl 16) or
            ((data[offset + 3].toInt() and 0xFF) shl 24)

    /**
     * Neutralizes CSV/Excel formula injection (DDE / CWE-1236) by prefixing an apostrophe
     * if the trimmed value starts with `=`, `+`, `-`, `@`, `\t`, or `\r`.
     */
    fun sanitizeCsvCell(raw: String): String {
        val cleaned = raw.replace("\u0000", "").trimEnd()
        if (cleaned.isEmpty()) return ""
        val firstNonSpace = cleaned.trimStart().firstOrNull() ?: return cleaned
        return if (firstNonSpace in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$cleaned"
        } else {
            cleaned
        }
    }

    /**
     * Strips null bytes and ASCII control characters (except `\n` and `\t`) and bounds length.
     */
    fun sanitizeGeneralText(raw: String, maxLength: Int = 2000): String =
        raw.replace(Regex("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\x7F]"), "")
            .trim()
            .take(maxLength)

    fun validateUpiVpa(vpa: String): Boolean =
        Regex("^[a-zA-Z0-9.\\-_]{2,64}@[a-zA-Z0-9.\\-]{2,64}$").matches(vpa.trim())

    fun validateUpiAmountPaise(amountPaise: Long, maxPaise: Long = 1_000_000_000L): Boolean =
        amountPaise in 1L..maxPaise
}
