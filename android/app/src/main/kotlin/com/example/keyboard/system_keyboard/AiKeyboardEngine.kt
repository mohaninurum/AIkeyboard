package com.example.keyboard.system_keyboard

import android.util.LruCache
import android.view.inputmethod.EditorInfo
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

enum class AiFeatureMode {
    SMART_REPLY,
    FIX_GRAMMAR,
    REWRITE_TONE,
    TRANSLATE,
    SHORTEN,
    EXPAND,
    MESSAGE_GENERATOR,
    EMOJI_SUGGEST
}

data class AiResponse(
    val results: List<String>,
    val usedCloud: Boolean,
    val note: String? = null
)

class AiKeyboardEngine(private val prefs: KeyboardPreferences) {

    private val cache = LruCache<String, List<String>>(40)

    fun process(
        mode: AiFeatureMode,
        inputText: String,
        toneOrTarget: String,
        editorInfo: EditorInfo?,
        onComplete: (AiResponse) -> Unit
    ) {
        val cfg = prefs.getConfig()

        // Privacy Guard: Never transmit passwords, card numbers, or sensitive fields to cloud AI
        val safeText = PrivacyGuard.sanitizeForAi(inputText, editorInfo)
        if (safeText == null) {
            onComplete(
                AiResponse(
                    results = emptyList(),
                    usedCloud = false,
                    note = "Blocked by Privacy Shield: sensitive or password field detected."
                )
            )
            return
        }

        val appContext = PrivacyGuard.detectAppContext(editorInfo)
        val cacheKey = "${mode.name}|${toneOrTarget}|$appContext|${safeText.trim()}"
        cache.get(cacheKey)?.let { cached ->
            onComplete(AiResponse(cached, usedCloud = false, note = "Cached"))
            return
        }

        val canUseCloud = !cfg.incognitoMode &&
            cfg.aiCloudEnabled &&
            cfg.aiProvider != "offline" &&
            cfg.aiApiKey.isNotBlank()

        if (!canUseCloud) {
            val offlineResults = runOffline(mode, safeText, toneOrTarget, appContext)
            cache.put(cacheKey, offlineResults)
            onComplete(
                AiResponse(
                    results = offlineResults,
                    usedCloud = false,
                    note = if (cfg.incognitoMode) "Incognito active (Offline AI)" else "Offline Smart Engine"
                )
            )
            return
        }

        Thread {
            try {
                val prompt = buildPrompt(mode, safeText, toneOrTarget, appContext)
                val cloudList = callCloudLlm(cfg, prompt)
                if (cloudList.isNotEmpty()) {
                    cache.put(cacheKey, cloudList)
                    onComplete(AiResponse(cloudList, usedCloud = true))
                } else {
                    val fallback = runOffline(mode, safeText, toneOrTarget, appContext)
                    onComplete(AiResponse(fallback, usedCloud = false, note = "Used offline fallback"))
                }
            } catch (e: Exception) {
                val fallback = runOffline(mode, safeText, toneOrTarget, appContext)
                onComplete(
                    AiResponse(
                        results = fallback,
                        usedCloud = false,
                        note = "Offline fallback (${e.message?.take(40) ?: "network error"})"
                    )
                )
            }
        }.start()
    }

    private fun buildPrompt(mode: AiFeatureMode, text: String, option: String, appContext: String): String {
        val contextNote = "Target app: $appContext. Return ONLY a JSON array of 3 concise options (or 1 corrected option where appropriate), with no markdown fences."
        return when (mode) {
            AiFeatureMode.SMART_REPLY ->
                "$contextNote Generate 3 natural, smart reply options for this message or conversation context: \"$text\""
            AiFeatureMode.FIX_GRAMMAR ->
                "Fix all spelling, grammar, and punctuation errors while preserving original meaning. Return ONLY a JSON array with 1-2 corrected versions: \"$text\""
            AiFeatureMode.REWRITE_TONE ->
                "$contextNote Rewrite this message in a $option tone: \"$text\""
            AiFeatureMode.TRANSLATE ->
                "Translate this text accurately into $option. Return ONLY a JSON array with the translated text: \"$text\""
            AiFeatureMode.SHORTEN ->
                "Make this message shorter and punchier while keeping key meaning. Return ONLY a JSON array of 2 short versions: \"$text\""
            AiFeatureMode.EXPAND ->
                "Expand this brief note into 2 polished, complete sentences: \"$text\""
            AiFeatureMode.MESSAGE_GENERATOR ->
                "Generate 3 ready-to-send $appContext messages for this goal/topic ($option): \"$text\". Return ONLY a JSON array."
            AiFeatureMode.EMOJI_SUGGEST ->
                "Suggest 3 expressive emoji combinations matching this message. Return ONLY a JSON array of emoji strings: \"$text\""
        }
    }

    private fun callCloudLlm(cfg: KeyboardConfig, prompt: String): List<String> {
        val rawText = when (cfg.aiProvider.lowercase()) {
            "gemini" -> callGemini(cfg.aiApiKey, cfg.aiModel.ifBlank { "gemini-2.0-flash" }, prompt)
            "groq" -> callOpenAiCompatible(
                baseUrl = "https://api.groq.com/openai/v1/chat/completions",
                apiKey = cfg.aiApiKey,
                model = cfg.aiModel.ifBlank { "llama-3.1-8b-instant" },
                prompt = prompt
            )
            else -> callOpenAiCompatible(
                baseUrl = cfg.aiBaseUrl.ifBlank { "https://api.openai.com/v1/chat/completions" },
                apiKey = cfg.aiApiKey,
                model = cfg.aiModel.ifBlank { "gpt-4o-mini" },
                prompt = prompt
            )
        }
        return parseModelArray(rawText)
    }

    private fun callGemini(apiKey: String, model: String, prompt: String): String {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey")
        val body = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().put("text", prompt))
                    })
                })
            })
        }
        val response = postJson(url, body.toString(), null)
        val json = JSONObject(response)
        return json.getJSONArray("candidates")
            .getJSONObject(0)
            .getJSONObject("content")
            .getJSONArray("parts")
            .getJSONObject(0)
            .getString("text")
    }

    private fun callOpenAiCompatible(baseUrl: String, apiKey: String, model: String, prompt: String): String {
        val url = URL(baseUrl)
        val body = JSONObject().apply {
            put("model", model)
            put("temperature", 0.7)
            put("messages", JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", "You are a concise keyboard writing assistant. Always reply with a JSON array of strings."))
                put(JSONObject().put("role", "user").put("content", prompt))
            })
        }
        val response = postJson(url, body.toString(), "Bearer $apiKey")
        val json = JSONObject(response)
        return json.getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .getString("content")
    }

    private fun postJson(url: URL, payload: String, authHeader: String?): String {
        val conn = url.openConnection() as HttpURLConnection
        conn.connectTimeout = 9000
        conn.readTimeout = 12000
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json")
        if (authHeader != null) {
            conn.setRequestProperty("Authorization", authHeader)
        }
        OutputStreamWriter(conn.outputStream).use { it.write(payload) }
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        val text = stream.bufferedReader().use { it.readText() }
        if (conn.responseCode !in 200..299) {
            throw RuntimeException("HTTP ${conn.responseCode}")
        }
        return text
    }

    private fun parseModelArray(raw: String): List<String> {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        return try {
            val arr = JSONArray(cleaned)
            val list = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val s = arr.optString(i).trim()
                if (s.isNotEmpty()) list.add(s)
            }
            list
        } catch (_: Exception) {
            cleaned.lines()
                .map { it.trim().replace(Regex("""^[\d\-\*\.\)]+\s*"""), "").trim('"') }
                .filter { it.isNotEmpty() }
                .take(4)
        }
    }

    // --- Fast Offline Rule-Based AI Engine ---
    fun runOffline(mode: AiFeatureMode, text: String, option: String, appContext: String): List<String> {
        val clean = text.trim()
        return when (mode) {
            AiFeatureMode.FIX_GRAMMAR -> listOf(fixGrammarOffline(clean))
            AiFeatureMode.SMART_REPLY -> generateSmartRepliesOffline(clean)
            AiFeatureMode.REWRITE_TONE -> rewriteToneOffline(clean, option)
            AiFeatureMode.TRANSLATE -> listOf(translateOffline(clean, option))
            AiFeatureMode.SHORTEN -> shortenOffline(clean)
            AiFeatureMode.EXPAND -> expandOffline(clean)
            AiFeatureMode.MESSAGE_GENERATOR -> generateAppMessageOffline(clean, option.ifBlank { appContext })
            AiFeatureMode.EMOJI_SUGGEST -> suggestEmojisOffline(clean)
        }
    }

    private fun fixGrammarOffline(input: String): String {
        if (input.isBlank()) return ""
        var out = input.replace(Regex("""\s+"""), " ").trim()
        val replacements = mapOf(
            Regex("""\bi\b""") to "I",
            Regex("""\bim\b""", RegexOption.IGNORE_CASE) to "I'm",
            Regex("""\bdont\b""", RegexOption.IGNORE_CASE) to "don't",
            Regex("""\bcant\b""", RegexOption.IGNORE_CASE) to "can't",
            Regex("""\bwont\b""", RegexOption.IGNORE_CASE) to "won't",
            Regex("""\bdidnt\b""", RegexOption.IGNORE_CASE) to "didn't",
            Regex("""\bive\b""", RegexOption.IGNORE_CASE) to "I've",
            Regex("""\byoure\b""", RegexOption.IGNORE_CASE) to "you're",
            Regex("""\bteh\b""", RegexOption.IGNORE_CASE) to "the",
            Regex("""\brecieve\b""", RegexOption.IGNORE_CASE) to "receive",
            Regex("""\btommorow\b""", RegexOption.IGNORE_CASE) to "tomorrow",
            Regex("""\bdefinately\b""", RegexOption.IGNORE_CASE) to "definitely",
            Regex("""\bbecuase\b""", RegexOption.IGNORE_CASE) to "because",
            Regex("""\bplz\b""", RegexOption.IGNORE_CASE) to "please",
            Regex("""\bthx\b""", RegexOption.IGNORE_CASE) to "thanks",
            Regex("""\bu\b""") to "you"
        )
        for ((pattern, repl) in replacements) {
            out = pattern.replace(out, repl)
        }
        out = out.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        if (!out.endsWith(".") && !out.endsWith("!") && !out.endsWith("?")) {
            out += "."
        }
        return out
    }

    private fun generateSmartRepliesOffline(context: String): List<String> {
        val lower = context.lowercase()
        return when {
            lower.isEmpty() -> listOf(
                "Hey! How's your day going? 😊",
                "On my way! Give me 10 mins 🚗",
                "Sounds like a plan! 👍"
            )
            lower.contains("how are") || lower.contains("kaise") || lower.contains("what's up") || lower.contains("wyd") -> listOf(
                "Doing great! Just staying busy — how about you? 😊",
                "All good here! What's the plan today?",
                "Surviving on coffee and good vibes ☕✨"
            )
            lower.contains("thank") || lower.contains("shukriya") || lower.contains("appreciate") -> listOf(
                "You're very welcome! Anytime 😊",
                "Happy to help! 🙌",
                "No worries at all!"
            )
            lower.contains("sorry") || lower.contains("apolog") || lower.contains("late") -> listOf(
                "No worries at all, completely understand!",
                "It's totally fine, take your time 👍",
                "All good! Let's catch up soon."
            )
            lower.contains("birthday") || lower.contains("bday") || lower.contains("congrats") -> listOf(
                "Thank you so much!! 🥳🎉",
                "Means a lot, truly appreciate it! ❤️",
                "Thank you! Let's celebrate soon 🎂✨"
            )
            lower.contains("meet") || lower.contains("call") || lower.contains("time") || lower.contains("free") -> listOf(
                "Yes, I'm free! Does 5 PM work for you?",
                "Let me check my schedule and confirm in 5 mins.",
                "Sure! Send me a call whenever you're ready 📞"
            )
            lower.endsWith("?") -> listOf(
                "Yes, definitely! 👍",
                "Let me double-check and get back to you shortly.",
                "Sounds good to me — let's do it!"
            )
            else -> listOf(
                "Got it, thanks for letting me know! 👍",
                "Sounds great! Keep me posted ✨",
                "Haha love that 😂🔥"
            )
        }
    }

    private fun rewriteToneOffline(input: String, tone: String): List<String> {
        val base = fixGrammarOffline(input).removeSuffix(".")
        if (base.isEmpty()) return listOf("Type a message first to rewrite it in $tone tone!")
        return when (tone.lowercase()) {
            "professional", "formal" -> listOf(
                "Hello, $base. Please let me know your thoughts at your convenience.",
                "Hi there, I wanted to share an update: $base. Thank you for your time.",
                "Kindly note that $base. Best regards."
            )
            "casual" -> listOf(
                "Hey, just a heads up — $base 👍",
                "Yo! $base, let me know what you think!",
                "Quick note: $base 😊"
            )
            "friendly" -> listOf(
                "Hey friend! 😊 Just wanted to say $base ✨",
                "Hope you're having an awesome day! $base 💛",
                "Aww, $base! Talk soon 🌟"
            )
            "funny", "savage" -> listOf(
                "Plot twist: $base 😂💀",
                "Not to be dramatic, but $base 👀🔥",
                "Breaking news: $base (you're welcome 😎)"
            )
            "polite" -> listOf(
                "Could you please note: $base? Thank you so much!",
                "If you don't mind, $base. Really appreciate it 🙏"
            )
            else -> listOf("$base ✨", "Just to clarify: $base.")
        }
    }

    private fun translateOffline(input: String, targetLang: String): String {
        val lower = input.lowercase().trim()
        val phrasebook = mapOf(
            "hindi" to mapOf(
                "hello" to "नमस्ते",
                "hi" to "नमस्ते",
                "how are you" to "आप कैसे हैं?",
                "good morning" to "सुप्रभात!",
                "good night" to "शुभ रात्रि!",
                "thank you" to "धन्यवाद!",
                "thanks" to "शुक्रिया!",
                "i love you" to "मैं तुमसे प्यार करता हूँ ❤️",
                "sorry" to "माफ़ कीजिए",
                "ok" to "ठीक है"
            ),
            "hinglish" to mapOf(
                "hello" to "Namaste / Hi!",
                "how are you" to "Kaise ho aap?",
                "good morning" to "Subah bakhair / Good morning!",
                "good night" to "Shubh ratri / Good night!",
                "thank you" to "Bahut shukriya!",
                "sorry" to "Maaf karna yaar",
                "i am on my way" to "Main bas aa raha hoon"
            ),
            "spanish" to mapOf(
                "hello" to "¡Hola!",
                "how are you" to "¿Cómo estás?",
                "good morning" to "¡Buenos días!",
                "good night" to "¡Buenas noches!",
                "thank you" to "¡Muchas gracias!",
                "sorry" to "Lo siento",
                "i love you" to "Te quiero mucho ❤️"
            ),
            "french" to mapOf(
                "hello" to "Bonjour !",
                "how are you" to "Comment allez-vous ?",
                "good morning" to "Bonjour !",
                "good night" to "Bonne nuit !",
                "thank you" to "Merci beaucoup !",
                "sorry" to "Désolé(e)",
                "i love you" to "Je t'aime ❤️"
            )
        )
        val langMap = phrasebook[targetLang.lowercase()]
        if (langMap != null && langMap.containsKey(lower)) {
            return langMap[lower]!!
        }
        return "[$targetLang] $input (Add an AI API key in AI Studio for full neural translation)"
    }

    private fun shortenOffline(input: String): List<String> {
        if (input.isEmpty()) return emptyList()
        val stripped = input
            .replace(Regex("""\b(actually|basically|literally|just|really|very|kind of|sort of|in order to)\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        val words = stripped.split(" ")
        val ultraShort = if (words.size > 10) words.take(9).joinToString(" ") + "..." else stripped
        return listOf(stripped, ultraShort).distinct()
    }

    private fun expandOffline(input: String): List<String> {
        val base = input.trim()
        if (base.isEmpty()) return emptyList()
        return listOf(
            "Hi! Just wanted to follow up regarding \"$base\". Please let me know when you get a chance to review this.",
            "Hey there! Hope you're doing well. Regarding $base — I'd love to hear your thoughts and finalize the next steps."
        )
    }

    private fun generateAppMessageOffline(topic: String, app: String): List<String> {
        val subject = topic.ifBlank { "catching up" }
        return when (app.lowercase()) {
            "whatsapp" -> listOf(
                "Hey! Quick ping about $subject 😊 Let me know when you're free!",
                "Hi! Just checking in on $subject 👍",
                "Heyyo! Any update on $subject? 👀"
            )
            "instagram" -> listOf(
                "Obsessed with this! ✨🔥 ($subject)",
                "Wait this is iconic 😂💯 #vibes",
                "Sending major love for $subject 🫶✨"
            )
            "telegram" -> listOf(
                "Hey, sharing an update on $subject 🚀",
                "Quick note regarding $subject — let's sync soon!"
            )
            "email" -> listOf(
                "Hi,\n\nI hope this email finds you well. I am writing regarding $subject.\n\nBest regards,",
                "Hello,\n\nThank you for your time. Could you please share an update on $subject?\n\nThanks,"
            )
            else -> generateSmartRepliesOffline(subject)
        }
    }

    private fun suggestEmojisOffline(input: String): List<String> {
        val predicted = EmojiRepository.predictEmojisForText(input)
        return if (predicted.isNotEmpty()) {
            listOf(predicted.joinToString(""), predicted.take(2).joinToString(" "), "✨🔥💯")
        } else {
            listOf("😊👍✨", "😂🔥💯", "🫶🌟")
        }
    }
}
