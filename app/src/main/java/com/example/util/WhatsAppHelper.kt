package com.example.util

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.domain.CoachingCalculators

object WhatsAppHelper {

    fun normalizeIndianPhone(raw: String): String? {
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return null
        return when {
            digits.length == 10 -> "91$digits"
            digits.length == 11 && digits.startsWith("0") -> "91${digits.substring(1)}"
            digits.length in 11..15 -> digits
            else -> null
        }
    }

    fun buildAbsentMessage(studentName: String, dateIso: String): String {
        val hindiDate = DateUtils.formatHindiDate(dateIso)
        return "नमस्ते, मैं ${AppConfig.TEACHER_NAME} बोल रहा हूँ। $hindiDate को $studentName कोचिंग में अनुपस्थित (अब्सेंट) रहा/रही। कृपया न आने का कारण बताएं। धन्यवाद।"
    }

    fun buildFeeMessage(
        studentName: String,
        monthKey: String,
        totalAmount: Long,
        paidAmount: Long,
        dueDateIso: String,
        overdueDays: Int
    ): String {
        val monthLabel = DateUtils.formatHindiMonth(monthKey)
        val dueLabel = DateUtils.formatHindiDate(dueDateIso)
        val pending = (totalAmount - paidAmount).coerceAtLeast(0L)
        val amountText = CoachingCalculators.formatRupees(totalAmount)
        val pendingText = CoachingCalculators.formatRupees(pending)
        return buildString {
            append("नमस्ते, मैं ${AppConfig.TEACHER_NAME} बोल रहा हूँ।\n")
            append("छात्र: $studentName\n")
            append("महीना: $monthLabel\n")
            append("कुल फीस: $amountText\n")
            if (paidAmount > 0L) {
                append("जमा: ${CoachingCalculators.formatRupees(paidAmount)}\n")
            }
            if (pending > 0L) {
                append("बाकी फीस: $pendingText\n")
                append("अंतिम तिथि: $dueLabel\n")
                if (overdueDays > 0) {
                    append("यह फीस $overdueDays दिन देरी (ओवरड्यू) हो चुकी है। कृपया जल्द जमा करें।\n")
                } else {
                    append("कृपया समय पर फीस जमा करें।\n")
                }
            } else {
                append("स्थिति: पूरी फीस जमा हो चुकी है।\n")
            }
            append("धन्यवाद — ${AppConfig.BRAND_NAME} कोचिंग।")
        }
    }

    fun buildInviteMessage(studentName: String, token: String): String {
        val link = TokenUtils.buildInviteLink(token)
        return buildString {
            append("नमस्ते, ${AppConfig.TEACHER_NAME} की कोचिंग ऐप में $studentName की हाज़िरी, फीस, टेस्ट अंक और सूचनाएं देखने के लिए यह निजी लिंक है:\n\n")
            append("लिंक: $link\n")
            append("निजी कोड: $token\n\n")
            append("कैसे जुड़ें:\n")
            append("1. 'विवेक कोचिंग' ऐप खोलें और अपने Google खाते से लॉगिन करें।\n")
            append("2. ऊपर दिया लिंक या कोड पेस्ट करके 'जुड़ें' दबाएं।\n\n")
            append("कृपया यह लिंक किसी और को न भेजें।")
        }
    }

    /**
     * Opens WhatsApp chat with pre-filled message for a phone number,
     * falling back to system share sheet if no handler exists.
     * Returns true if an activity was launched.
     */
    fun openWhatsApp(context: Context, rawPhone: String, message: String): Boolean {
        val phone = normalizeIndianPhone(rawPhone)
        val uri = if (phone != null) {
            Uri.parse("https://wa.me/$phone?text=${Uri.encode(message)}")
        } else {
            Uri.parse("https://wa.me/?text=${Uri.encode(message)}")
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            shareText(context, message)
        }
    }

    fun shareText(context: Context, message: String, chooserTitle: String = "संदेश भेजें"): Boolean {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(chooser)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    }
}
