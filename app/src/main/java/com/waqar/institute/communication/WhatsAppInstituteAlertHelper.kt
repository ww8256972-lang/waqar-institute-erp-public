package com.waqar.institute.communication

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * [C2] 1-Tap WhatsApp Fee Reminder, 4-Month Auto-EMI, Absent Alert & Exam Result Dispatcher.
 */
object WhatsAppInstituteAlertHelper {
    private const val SECURE_NOTIFICATION =
        "Waqar Computer Institute: You have a new update. Sign in to the official app to view details securely."

    @Suppress("UNUSED_PARAMETER")
    fun sendWhatsAppMessage(context: Context, rawPhone: String, message: String): Boolean {
        val digits = rawPhone.filter { it.isDigit() }.take(15)
        if (digits.length < 10) return false
        val phoneWithCc = if (digits.length == 10) "91$digits" else digits
        // Uri.encode is the correct form encoding for wa.me (URLEncoder turns spaces into '+').
        val encoded = Uri.encode(SECURE_NOTIFICATION)
        val uri = Uri.parse("https://wa.me/$phoneWithCc?text=$encoded")
        return runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            true
        }.getOrDefault(false)
    }

    fun sendExamResultAlert(
        context: Context,
        guardianPhone: String,
        studentName: String,
        examTitle: String,
        marks: Int,
        total: Int,
        pct: String,
        grade: String
    ): Boolean = sendWhatsAppMessage(
        context = context,
        rawPhone = guardianPhone,
        message = ""
    )

    fun sendFeeOrAutoEmiAlert(
        context: Context,
        guardianPhone: String,
        studentName: String,
        amountInr: Long,
        dueDateIso: String
    ): Boolean = sendWhatsAppMessage(
        context = context,
        rawPhone = guardianPhone,
        message = ""
    )

    fun sendAbsentAlert(
        context: Context,
        guardianPhone: String,
        studentName: String,
        batchName: String,
        dateIso: String
    ): Boolean = sendWhatsAppMessage(
        context = context,
        rawPhone = guardianPhone,
        message = ""
    )
}
