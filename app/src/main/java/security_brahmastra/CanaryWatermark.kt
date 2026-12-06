package security_brahmastra

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas

/**
 * 2. `security_brahmastra/CanaryWatermark.kt`
 * Cryptographic Zero-Width Unicode Text Canary & Low-Opacity Diagonal Canvas Watermark.
 */
object CanaryWatermark {

    private const val ZW_ZERO = '\u200B' // Zero-Width Space (bit 0)
    private const val ZW_ONE = '\u200C'  // Zero-Width Non-Joiner (bit 1)
    private const val ZW_SEP = '\u200D'  // Zero-Width Joiner (frame boundary)
    private const val KEYSTORE_ALIAS = "wci_canary_watermark_hmac_v1"

    private val processEphemeralKey: javax.crypto.SecretKey by lazy {
        val raw = ByteArray(32).also { java.security.SecureRandom().nextBytes(it) }
        javax.crypto.spec.SecretKeySpec(raw, "HmacSHA256").also { java.util.Arrays.fill(raw, 0.toByte()) }
    }

    private fun resolveHmacKey(): javax.crypto.SecretKey {
        if (android.os.Build.FINGERPRINT?.equals("robolectric", ignoreCase = true) == true) {
            return processEphemeralKey
        }
        return runCatching {
            val ks = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (!ks.containsAlias(KEYSTORE_ALIAS)) {
                val kg = javax.crypto.KeyGenerator.getInstance(
                    android.security.keystore.KeyProperties.KEY_ALGORITHM_HMAC_SHA256,
                    "AndroidKeyStore"
                )
                kg.init(
                    android.security.keystore.KeyGenParameterSpec.Builder(
                        KEYSTORE_ALIAS,
                        android.security.keystore.KeyProperties.PURPOSE_SIGN or android.security.keystore.KeyProperties.PURPOSE_VERIFY
                    )
                        .setDigests(android.security.keystore.KeyProperties.DIGEST_SHA256)
                        .build()
                )
                kg.generateKey()
            }
            (ks.getKey(KEYSTORE_ALIAS, null) as? javax.crypto.SecretKey) ?: processEphemeralKey
        }.getOrDefault(processEphemeralKey)
    }

    private fun computeTag16(body: String): String {
        val mac = javax.crypto.Mac.getInstance("HmacSHA256")
        mac.init(resolveHmacKey())
        return mac.doFinal("WCI_CANARY_V2|$body".toByteArray(Charsets.UTF_8))
            .take(8)
            .joinToString("") { "%02x".format(it) }
    }

    /**
     * Embeds authenticated invisible zero-width Unicode characters (`\u200B`, `\u200C`, `\u200D`) encoding
     * `studentId|timestampSec|hmac16` at a safe trailing boundary so Devanagari/Unicode clusters are never split.
     */
    fun injectTextCanary(
        text: String,
        studentId: String,
        timestampEpochSec: Long = System.currentTimeMillis() / 1000L
    ): String {
        val cleanStudent = studentId.trim().replace("|", "_").ifBlank { "anon" }
        val body = "$cleanStudent|$timestampEpochSec"
        val payload = "$body|${computeTag16(body)}"
        val bytes = payload.toByteArray(Charsets.UTF_8)
        val encoded = StringBuilder()
        encoded.append(ZW_SEP)
        for (b in bytes) {
            val unsigned = b.toInt() and 0xFF
            for (bit in 7 downTo 0) {
                val isOne = ((unsigned ushr bit) and 1) == 1
                encoded.append(if (isOne) ZW_ONE else ZW_ZERO)
            }
        }
        encoded.append(ZW_SEP)
        return text + encoded.toString()
    }

    /**
     * Extracts and HMAC-verifies the hidden `studentId|timestampSec` canary from a leaked question string.
     */
    fun extractTextCanary(watermarkedText: String): String? {
        // The canary is appended at the end: scan from the tail so zero-width joiners inside
        // the original text (Unicode clusters/emoji) cannot break extraction.
        val secondSep = watermarkedText.lastIndexOf(ZW_SEP)
        if (secondSep < 0) return null
        val firstSep = watermarkedText.lastIndexOf(ZW_SEP, secondSep - 1)
        if (firstSep < 0 || secondSep <= firstSep + 1) return null

        val bits = watermarkedText.substring(firstSep + 1, secondSep)
            .filter { it == ZW_ZERO || it == ZW_ONE }
        if (bits.isEmpty() || bits.length % 8 != 0 || bits.length > 16_384) return null

        val outBytes = ByteArray(bits.length / 8)
        for (i in outBytes.indices) {
            var value = 0
            for (bit in 0 until 8) {
                value = (value shl 1) or if (bits[i * 8 + bit] == ZW_ONE) 1 else 0
            }
            outBytes[i] = value.toByte()
        }
        val decoded = String(outBytes, Charsets.UTF_8)
        val parts = decoded.split('|')
        if (parts.size != 3) return null
        val body = "${parts[0]}|${parts[1]}"
        val expectedTag = computeTag16(body)
        if (!java.security.MessageDigest.isEqual(
                expectedTag.toByteArray(Charsets.UTF_8),
                parts[2].toByteArray(Charsets.UTF_8)
            )
        ) {
            return null
        }
        return body
    }
}

/**
 * Overlays a transparent, pointer-events-none, ultra-low-opacity (0.02f) repeating diagonal
 * watermark across the exam screen so any external camera photo or screenshot reveals the exact leaker.
 */
@Composable
fun MountCanvasCanary(
    studentId: String,
    sessionId: String,
    modifier: Modifier = Modifier
) {
    val tagText = "WCI-CANARY • $studentId • $sessionId"
    val paint = remember {
        android.graphics.Paint().apply {
            color = android.graphics.Color.argb(6, 255, 255, 255) // ~0.023 opacity
            textSize = 28f
            isAntiAlias = true
        }
    }
    Canvas(modifier = modifier.fillMaxSize()) {
        rotate(degrees = -28f) {
            val stepX = 360f
            val stepY = 180f
            var y = -size.height * 0.5f
            while (y < size.height * 1.5f) {
                var x = -size.width * 0.5f
                while (x < size.width * 1.5f) {
                    drawContext.canvas.nativeCanvas.drawText(tagText, x, y, paint)
                    x += stepX
                }
                y += stepY
            }
        }
        drawRect(color = Color.Transparent)
    }
}
