package com.example.keyboard.system_keyboard

import android.content.ClipDescription
import android.os.Build
import android.text.InputType
import android.view.inputmethod.EditorInfo

object PrivacyGuard {

    private val cardPattern = Regex("""\b(?:\d[ -]*?){13,19}\b""")
    private val cvvLabelPattern = Regex("""\b(?:cvv|cvc|pin|otp|password|passcode|secret|api[_-]?key)\b""", RegexOption.IGNORE_CASE)
    private val bearerOrKeyPattern = Regex("""\b(?:sk-[A-Za-z0-9]{16,}|AIza[0-9A-Za-z\-_]{20,})\b""")

    fun isPasswordOrSensitiveField(info: EditorInfo?): Boolean {
        if (info == null) return false
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        val inputClass = info.inputType and InputType.TYPE_MASK_CLASS

        val isPasswordVariation = when (inputClass) {
            InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
        if (isPasswordVariation) return true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if ((info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0) {
                return true
            }
        }

        val hint = (info.hintText?.toString() ?: "").lowercase()
        val fieldName = (info.fieldName?.toString() ?: "").lowercase()
        val combined = "$hint $fieldName"
        if (combined.contains("password") ||
            combined.contains("passcode") ||
            combined.contains("card number") ||
            combined.contains("cvv") ||
            combined.contains("cvc") ||
            combined.contains("credit card") ||
            combined.contains("debit card") ||
            combined.contains("pin code") ||
            combined.contains("ssn")
        ) {
            return true
        }
        return false
    }

    fun isSensitiveClip(description: ClipDescription?, text: String): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && description != null) {
            val isSensitive = description.extras?.getBoolean("android.content.extra.IS_SENSITIVE", false) ?: false
            if (isSensitive) return true
        }
        return containsSensitiveData(text)
    }

    fun containsSensitiveData(text: String): Boolean {
        if (text.isBlank()) return false
        if (cardPattern.containsMatchIn(text)) return true
        if (bearerOrKeyPattern.containsMatchIn(text)) return true
        if (cvvLabelPattern.containsMatchIn(text) && text.any { it.isDigit() }) return true
        return false
    }

    fun sanitizeForAi(text: String, info: EditorInfo?): String? {
        if (isPasswordOrSensitiveField(info)) return null
        if (containsSensitiveData(text)) return null
        return text
    }

    fun detectAppContext(info: EditorInfo?): String {
        val pkg = info?.packageName?.lowercase() ?: return "General"
        return when {
            pkg.contains("whatsapp") -> "WhatsApp"
            pkg.contains("instagram") -> "Instagram"
            pkg.contains("telegram") -> "Telegram"
            pkg.contains("gmail") || pkg.contains("outlook") || pkg.contains("mail") -> "Email"
            pkg.contains("snapchat") -> "Snapchat"
            pkg.contains("twitter") || pkg.contains("x.android") -> "X / Twitter"
            pkg.contains("linkedin") -> "LinkedIn"
            pkg.contains("slack") || pkg.contains("teams") -> "Work Chat"
            else -> "General"
        }
    }
}
