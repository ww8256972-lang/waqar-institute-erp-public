package com.example.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Adversarial tests for EnterpriseInputUploadValidator.
 * Verifies path traversal blocking, executable rejection, magic-byte verification, size limits.
 */
class EnterpriseInputUploadValidatorSecurityTest {

    @Test
    fun `path traversal variants are rejected`() {
        val bad = listOf(
            "../../etc/passwd", "..\\windows\\system32", "../secret", "..", "a/../../b",
            "%2e%2e/", "%2e%2e%2f", "file%2f..%2f", "..%5c", "\u0000.jpg", "/etc/passwd", "\\etc\\passwd",
            "....//etc/passwd"
        )
        for (name in bad) {
            val r = EnterpriseInputUploadValidator.validateAndSanitizeFileName(name)
            // "....//etc/passwd" contains ".." -> rejected; all contain .. or null or leading slash
            assertFalse("Path traversal must be rejected: $name", r.valid)
        }
    }

    @Test
    fun `executable and script extensions are rejected including double extension spoofing`() {
        val bad = listOf("a.exe", "a.sh", "a.bat", "a.apk", "a.dex", "a.so", "a.php", "a.py", "a.js",
            "syllabus.pdf.exe", "photo.jpg.sh", "x.docx.apk", "x.PNG.EXE", "x.jar", "x.msi")
        for (name in bad) {
            assertFalse("Executable must be rejected: $name", EnterpriseInputUploadValidator.validateAndSanitizeFileName(name).valid)
        }
    }

    @Test
    fun `allowed document and image extensions pass`() {
        val good = listOf("a.pdf", "a.png", "a.jpg", "a.jpeg", "a.webp", "a.txt", "a.docx", "a.xlsx", "a.csv", "a.mp4", "a.PDF", "a.Jpg")
        for (name in good) {
            assertTrue("Should allow: $name", EnterpriseInputUploadValidator.validateAndSanitizeFileName(name).valid)
        }
    }

    @Test
    fun `unsupported extension rejected`() {
        assertFalse(EnterpriseInputUploadValidator.validateAndSanitizeFileName("a.xyz").valid)
        assertFalse(EnterpriseInputUploadValidator.validateAndSanitizeFileName("a.tar.gz").valid)
    }

    @Test
    fun `filename sanitization strips dangerous characters`() {
        val r = EnterpriseInputUploadValidator.validateAndSanitizeFileName("a/b\\c:d*e?f\"g<h>i|j.png")
        assertTrue(r.valid)
        assertFalse(r.sanitizedName.contains('/'))
        assertFalse(r.sanitizedName.contains('\\'))
    }

    @Test
    fun `oversized filename rejected`() {
        val long = "a".repeat(300) + ".pdf"
        assertFalse(EnterpriseInputUploadValidator.validateAndSanitizeFileName(long).valid)
    }

    @Test
    fun `magic byte verification rejects spoofed MIME and accepts real images`() {
        // real PNG magic
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0)
        // real JPEG magic
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0, 0)
        // real WebP magic RIFF....WEBP
        val webp = byteArrayOf('R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(), 0,0,0,0, 'W'.code.toByte(),'E'.code.toByte(),'B'.code.toByte(),'P'.code.toByte())
        // spoofed text content with .png name
        val spoofed = "not a real image".toByteArray()
        assertTrue(EnterpriseInputUploadValidator.validateImageMagicBytes(png).valid)
        assertTrue(EnterpriseInputUploadValidator.validateImageMagicBytes(jpeg).valid)
        assertTrue(EnterpriseInputUploadValidator.validateImageMagicBytes(webp).valid)
        assertFalse("Spoofed image must be rejected", EnterpriseInputUploadValidator.validateImageMagicBytes(spoofed).valid)
        assertFalse(EnterpriseInputUploadValidator.validateImageMagicBytes(ByteArray(0)).valid)
    }

    @Test
    fun `unsafe URI schemes and oversized data URIs rejected`() {
        assertFalse(EnterpriseInputUploadValidator.validatePhotoOrAttachmentUri("javascript:alert(1)").valid)
        assertFalse(EnterpriseInputUploadValidator.validatePhotoOrAttachmentUri("file:///etc/passwd").valid)
        assertFalse(EnterpriseInputUploadValidator.validatePhotoOrAttachmentUri("vbscript:msgbox").valid)
        assertFalse(EnterpriseInputUploadValidator.validatePhotoOrAttachmentUri("../secret").valid)
        assertFalse(EnterpriseInputUploadValidator.validatePhotoOrAttachmentUri("data:image/png;base64," + "A".repeat(600_000)).valid)
        // disallowed data mime
        assertFalse(EnterpriseInputUploadValidator.validatePhotoOrAttachmentUri("data:text/html;base64,AAAA").valid)
        assertFalse(EnterpriseInputUploadValidator.validatePhotoOrAttachmentUri("data:image/svg+xml;base64,AAAA").valid)
    }

    @Test
    fun `full data URI validation rejects non-base64 payloads, MIME mismatches, corrupt tails, and PNG dimension bombs`() {
        // Non-base64 inline data:image URI must be rejected (fail closed)
        assertFalse(
            "Non-base64 data: URI must be rejected",
            EnterpriseInputUploadValidator.validatePhotoOrAttachmentUri("data:image/png,<script>alert(1)</script>").valid
        )
        assertFalse(
            "Non-base64 data:image/jpeg URI must be rejected",
            EnterpriseInputUploadValidator.validatePhotoOrAttachmentUri("data:image/jpeg,notbase64").valid
        )

        // MIME header vs decoded magic byte mismatch must be rejected
        assertFalse(
            "PNG MIME with JPEG bytes must be rejected",
            EnterpriseInputUploadValidator.validatePhotoOrAttachmentUri("data:image/png;base64,/9j/4AAQSkZJRg==").valid
        )
        assertFalse(
            "JPEG MIME with PNG bytes must be rejected",
            EnterpriseInputUploadValidator.validatePhotoOrAttachmentUri(
                "data:image/jpeg;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="
            ).valid
        )

        // Valid PNG prefix (>32 chars) followed by corrupted Base64 tail must be rejected
        assertFalse(
            "Corrupt Base64 tail after 32-char prefix must be rejected",
            EnterpriseInputUploadValidator.validatePhotoOrAttachmentUri(
                "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg!!"
            ).valid
        )

        // Oversized decoded PNG dimension in IHDR (20000 x 20000) must be rejected
        val hugePng = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D,
            'I'.code.toByte(), 'H'.code.toByte(), 'D'.code.toByte(), 'R'.code.toByte(),
            0x00, 0x00, 0x4E, 0x20, // 20000 width
            0x00, 0x00, 0x4E, 0x20, // 20000 height
            0x08, 0x06, 0x00, 0x00, 0x00
        )
        val hugePngB64 = java.util.Base64.getEncoder().encodeToString(hugePng)
        assertFalse(
            "PNG IHDR dimension bomb must be rejected",
            EnterpriseInputUploadValidator.validatePhotoOrAttachmentUri("data:image/png;base64,$hugePngB64").valid
        )

        // Genuine tiny PNG and JPEG data URIs must still pass cleanly
        assertTrue(
            "Valid tiny JPEG fixture must pass",
            EnterpriseInputUploadValidator.validatePhotoOrAttachmentUri("data:image/jpeg;base64,/9j/4AAQSkZJRg==").valid
        )
        assertTrue(
            "Valid 1x1 PNG fixture must pass",
            EnterpriseInputUploadValidator.validatePhotoOrAttachmentUri(
                "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="
            ).valid
        )
    }
}
