package com.example.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder
import java.util.Locale

data class SmartReplyPrompt(
    val packageName: String,
    val sender: String,
    val message: String,
    val suggestions: List<String>
)

object UltronSmartReplyEngine {

    fun suggestReplies(
        sender: String,
        message: String,
        isSensitiveOtp: Boolean = false,
        category: String = "MESSAGE"
    ): List<String> {
        if (isSensitiveOtp || category == "OTP_FINANCE" || category == "PROMO_SPAM") return emptyList()
        if (message.isBlank()) return emptyList()

        val lower = message.lowercase(Locale.US)
        val banglish = Regex("\\b(kothay|kemon|acho|korcho|ashbe|jabe|parbe|taka|bhai|didi|ami|tumi|ekhon|por|thik|ache)\\b")
            .containsMatchIn(lower)

        return when {
            Regex("\\b(where|location|kothay|reached|pouchhe)\\b").containsMatchIn(lower) -> {
                if (banglish) listOf("Ekhon rastay achi, ektu por pouchhabo.", "Basay achi, tumi kothay?", "5 minute e janachhi.")
                else listOf("On my way, will reach shortly.", "I'm at home right now.", "Will update you in 5 minutes.")
            }
            Regex("\\b(call|phone|talk|free|time)\\b").containsMatchIn(lower) -> {
                if (banglish) listOf("Ekhon busy achi, ektu por call korchi.", "Haan, 10 minute por call koro.", "Message e bolo, ekhon dekchi.")
                else listOf("Busy right now, I'll call you back soon.", "Sure, give me 10 minutes.", "Please text me the details for now.")
            }
            Regex("\\b(meeting|office|work|project|report|file|send|pathao)\\b").containsMatchIn(lower) -> {
                if (banglish) listOf("Thik ache, dekhe pathachhi.", "Ekhon busy, ektu por check korbo.", "Received, update dichhi.")
                else listOf("Got it, checking and sending shortly.", "In a meeting now, will follow up soon.", "Thanks, noted.")
            }
            message.contains("?") -> {
                if (banglish) listOf("Haan, thik ache.", "Ektu por confirm kore janachhi.", "Ekhon busy achi, pore bolchi.")
                else listOf("Yes, sounds good.", "Let me check and confirm shortly.", "Busy right now, will reply soon.")
            }
            else -> {
                if (banglish) listOf("Okay, bujhechi!", "Thanks, ektu por reply dichhi.", "Thik ache.")
                else listOf("Okay, got it!", "Thanks, will get back to you soon.", "Sounds good.")
            }
        }
    }

    /**
     * Play-policy compliant draft opener: opens wa.me (for WhatsApp) or smsto: draft,
     * never auto-sends messages silently.
     */
    suspend fun openReplyDraft(
        context: Context,
        packageName: String,
        sender: String,
        replyText: String
    ): Result<String> = runCatching {
        val (resolved, _) = UltronPhoneControlEngine.resolveContactPhone(context, sender)
        val phone = (resolved ?: sender).filter { it.isDigit() || it == '+' }
        val isWhatsApp = packageName.contains("whatsapp", ignoreCase = true)

        if (isWhatsApp) {
            val digits = phone.filter { it.isDigit() }
            require(digits.length >= 7) { "No phone number found for WhatsApp sender '$sender'." }
            val encoded = URLEncoder.encode(replyText, "UTF-8")
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits?text=$encoded")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Opened WhatsApp draft for $sender."
        } else {
            val smsTarget = if (phone.count { it.isDigit() } >= 3) phone else ""
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$smsTarget")).apply {
                putExtra("sms_body", replyText)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Opened SMS draft for $sender."
        }
    }
}
