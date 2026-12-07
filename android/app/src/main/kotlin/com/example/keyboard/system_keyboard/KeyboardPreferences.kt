package com.example.keyboard.system_keyboard

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class ClipboardEntry(
    val id: String,
    val text: String,
    val timestamp: Long,
    val pinned: Boolean = false
)

data class TemplateEntry(
    val id: String,
    val title: String,
    val content: String,
    val category: String
)

data class KeyboardConfig(
    val theme: String,
    val useCustomTheme: Boolean,
    val customBgColor: String,
    val customBgGradientEnd: String,
    val useGradientBg: Boolean,
    val customKeyBgColor: String,
    val customKeyTextColor: String,
    val customBorderColor: String,
    val customGlowColor: String,
    val keyCornerRadiusDp: Float,
    val keyBorderWidthDp: Float,
    val keySpacingDp: Float,
    val keyboardHeightDp: Float,
    val keyTextSizeSp: Float,
    val fontStyle: String,
    val customBgImagePath: String,
    val bgImageDimAlpha: Float,
    val neonWaveEnabled: Boolean,
    val waveStyle: String,
    val waveColor1: String,
    val waveColor2: String,
    val waveColor3: String,
    val waveDurationMs: Float,
    val waveRadiusDp: Float,
    val waveKeyOpacity: Float,
    val customWaveEnabled: Boolean,
    val customWaveStyle: String,
    val customWaveColor1: String,
    val customWaveColor2: String,
    val customWaveColor3: String,
    val customWaveDurationMs: Float,
    val customWaveRadiusDp: Float,
    val customWaveKeyOpacity: Float,
    val sound: String,
    val soundEnabled: Boolean,
    val soundVolume: Float,
    val hapticEnabled: Boolean,
    val hapticStrength: Int,
    val showNumberRow: Boolean,
    val activeLanguage: String,
    val autoDetectLanguage: Boolean,
    val enabledLanguages: List<String>,
    val autoCorrectEnabled: Boolean,
    val autoCapsEnabled: Boolean,
    val nextWordPredictionEnabled: Boolean,
    val swipeTypingEnabled: Boolean,
    val emojiPredictionEnabled: Boolean,
    val aiProvider: String,
    val aiApiKey: String,
    val aiModel: String,
    val aiBaseUrl: String,
    val targetTranslateLang: String,
    val giphyApiKey: String,
    val tenorApiKey: String,
    val incognitoMode: Boolean,
    val aiCloudEnabled: Boolean,
    val clipboardCaptureEnabled: Boolean,
    val learnFromTyping: Boolean,
    val appLanguage: String,
    val appLanguageChosen: Boolean
)

class KeyboardPreferences(private val context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile private var cachedConfig: KeyboardConfig? = null
    @Volatile private var cachedShortcuts: Map<String, String>? = null
    @Volatile private var cachedCustomDict: List<String>? = null
    @Volatile private var cachedWordFreqs: MutableMap<String, Int>? = null
    @Volatile private var cachedBigramsRoot: JSONObject? = null
    @Volatile var vocabVersion: Int = 0
        private set

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        cachedConfig = null
        when (key) {
            "shortcuts" -> cachedShortcuts = null
            "customDictionary" -> {
                cachedCustomDict = null
                vocabVersion++
            }
            "wordFrequencies" -> cachedWordFreqs = null
            "learnedBigrams" -> cachedBigramsRoot = null
        }
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
    }

    companion object {
        const val PREFS_NAME = "KeyboardSettings"
        private const val MAX_CLIPBOARD_ITEMS = 40
        private const val MAX_RECENT_EMOJIS = 32
        private const val MAX_RECENT_GIFS = 30
        val SUPPORTED_LANGUAGES = listOf("en_IN", "hinglish", "hi_IN")
    }

    fun getConfig(): KeyboardConfig {
        cachedConfig?.let { return it }
        val rawLang = prefs.getString("activeLanguage", "en_IN") ?: "en_IN"
        val normalizedLang = if (rawLang in SUPPORTED_LANGUAGES) rawLang else "en_IN"
        val rawEnabled = getStringList("enabledLanguages", SUPPORTED_LANGUAGES)
            .filter { it in SUPPORTED_LANGUAGES }
            .ifEmpty { SUPPORTED_LANGUAGES }
        val cfg = KeyboardConfig(
            theme = prefs.getString("theme", "default_standard") ?: "default_standard",
            useCustomTheme = prefs.getBoolean("useCustomTheme", false),
            customBgColor = prefs.getString("customBgColor", "#0A0F1E") ?: "#0A0F1E",
            customBgGradientEnd = prefs.getString("customBgGradientEnd", "#1C1033") ?: "#1C1033",
            useGradientBg = prefs.getBoolean("useGradientBg", false),
            customKeyBgColor = prefs.getString("customKeyBgColor", "#182238") ?: "#182238",
            customKeyTextColor = prefs.getString("customKeyTextColor", "#FFFFFF") ?: "#FFFFFF",
            customBorderColor = prefs.getString("customBorderColor", "#335588") ?: "#335588",
            customGlowColor = prefs.getString("customGlowColor", "#00E5FF") ?: "#00E5FF",
            keyCornerRadiusDp = prefs.getFloat("keyCornerRadiusDp", 8f),
            keyBorderWidthDp = prefs.getFloat("keyBorderWidthDp", 1f),
            keySpacingDp = prefs.getFloat("keySpacingDp", 2.5f),
            keyboardHeightDp = prefs.getFloat("keyboardHeightDp", 320f),
            keyTextSizeSp = prefs.getFloat("keyTextSizeSp", 19f),
            fontStyle = prefs.getString("fontStyle", "sans") ?: "sans",
            customBgImagePath = prefs.getString("customBgImagePath", "") ?: "",
            bgImageDimAlpha = prefs.getFloat("bgImageDimAlpha", 0.55f),
            neonWaveEnabled = prefs.getBoolean("neonWaveEnabled", false),
            waveStyle = prefs.getString("waveStyle", "radial") ?: "radial",
            waveColor1 = prefs.getString("waveColor1", "#00F5FF") ?: "#00F5FF",
            waveColor2 = prefs.getString("waveColor2", "#7B61FF") ?: "#7B61FF",
            waveColor3 = prefs.getString("waveColor3", "#FF2CF5") ?: "#FF2CF5",
            waveDurationMs = prefs.getFloat("waveDurationMs", 800f),
            waveRadiusDp = prefs.getFloat("waveRadiusDp", 145f),
            waveKeyOpacity = prefs.getFloat("waveKeyOpacity", 0.72f),
            customWaveEnabled = prefs.getBoolean("customWaveEnabled", false),
            customWaveStyle = prefs.getString("customWaveStyle", "radial") ?: "radial",
            customWaveColor1 = prefs.getString("customWaveColor1", "#00E5FF") ?: "#00E5FF",
            customWaveColor2 = prefs.getString("customWaveColor2", "#7B61FF") ?: "#7B61FF",
            customWaveColor3 = prefs.getString("customWaveColor3", "#FF2CF5") ?: "#FF2CF5",
            customWaveDurationMs = prefs.getFloat("customWaveDurationMs", 750f),
            customWaveRadiusDp = prefs.getFloat("customWaveRadiusDp", 140f),
            customWaveKeyOpacity = prefs.getFloat("customWaveKeyOpacity", 0.78f),
            sound = prefs.getString("sound", "default") ?: "default",
            soundEnabled = prefs.getBoolean("soundEnabled", true),
            soundVolume = prefs.getFloat("soundVolume", 1.0f),
            hapticEnabled = prefs.getBoolean("hapticEnabled", true),
            hapticStrength = prefs.getInt("hapticStrength", 2),
            showNumberRow = prefs.getBoolean("showNumberRow", true),
            activeLanguage = normalizedLang,
            autoDetectLanguage = prefs.getBoolean("autoDetectLanguage", true),
            enabledLanguages = rawEnabled,
            autoCorrectEnabled = prefs.getBoolean("autoCorrectEnabled", true),
            autoCapsEnabled = prefs.getBoolean("autoCapsEnabled", true),
            nextWordPredictionEnabled = prefs.getBoolean("nextWordPredictionEnabled", true),
            swipeTypingEnabled = prefs.getBoolean("swipeTypingEnabled", true),
            emojiPredictionEnabled = prefs.getBoolean("emojiPredictionEnabled", true),
            aiProvider = prefs.getString("aiProvider", "offline") ?: "offline",
            aiApiKey = prefs.getString("aiApiKey", "") ?: "",
            aiModel = prefs.getString("aiModel", "gemini-2.0-flash") ?: "gemini-2.0-flash",
            aiBaseUrl = prefs.getString("aiBaseUrl", "") ?: "",
            targetTranslateLang = prefs.getString("targetTranslateLang", "Hindi") ?: "Hindi",
            giphyApiKey = prefs.getString("giphyApiKey", "") ?: "",
            tenorApiKey = prefs.getString("tenorApiKey", "") ?: "",
            incognitoMode = prefs.getBoolean("incognitoMode", false),
            aiCloudEnabled = prefs.getBoolean("aiCloudEnabled", true),
            clipboardCaptureEnabled = prefs.getBoolean("clipboardCaptureEnabled", true),
            learnFromTyping = prefs.getBoolean("learnFromTyping", true),
            appLanguage = prefs.getString("appLanguage", "en") ?: "en",
            appLanguageChosen = prefs.getBoolean("appLanguageChosen", false)
        )
        cachedConfig = cfg
        return cfg
    }

    fun toMap(): Map<String, Any> {
        val c = getConfig()
        return mapOf(
            "theme" to c.theme,
            "useCustomTheme" to c.useCustomTheme,
            "customBgColor" to c.customBgColor,
            "customBgGradientEnd" to c.customBgGradientEnd,
            "useGradientBg" to c.useGradientBg,
            "customKeyBgColor" to c.customKeyBgColor,
            "customKeyTextColor" to c.customKeyTextColor,
            "customBorderColor" to c.customBorderColor,
            "customGlowColor" to c.customGlowColor,
            "keyCornerRadiusDp" to c.keyCornerRadiusDp.toDouble(),
            "keyBorderWidthDp" to c.keyBorderWidthDp.toDouble(),
            "keySpacingDp" to c.keySpacingDp.toDouble(),
            "keyboardHeightDp" to c.keyboardHeightDp.toDouble(),
            "keyTextSizeSp" to c.keyTextSizeSp.toDouble(),
            "fontStyle" to c.fontStyle,
            "customBgImagePath" to c.customBgImagePath,
            "bgImageDimAlpha" to c.bgImageDimAlpha.toDouble(),
            "neonWaveEnabled" to c.neonWaveEnabled,
            "waveStyle" to c.waveStyle,
            "waveColor1" to c.waveColor1,
            "waveColor2" to c.waveColor2,
            "waveColor3" to c.waveColor3,
            "waveDurationMs" to c.waveDurationMs.toDouble(),
            "waveRadiusDp" to c.waveRadiusDp.toDouble(),
            "waveKeyOpacity" to c.waveKeyOpacity.toDouble(),
            "customWaveEnabled" to c.customWaveEnabled,
            "customWaveStyle" to c.customWaveStyle,
            "customWaveColor1" to c.customWaveColor1,
            "customWaveColor2" to c.customWaveColor2,
            "customWaveColor3" to c.customWaveColor3,
            "customWaveDurationMs" to c.customWaveDurationMs.toDouble(),
            "customWaveRadiusDp" to c.customWaveRadiusDp.toDouble(),
            "customWaveKeyOpacity" to c.customWaveKeyOpacity.toDouble(),
            "sound" to c.sound,
            "soundEnabled" to c.soundEnabled,
            "soundVolume" to c.soundVolume.toDouble(),
            "hapticEnabled" to c.hapticEnabled,
            "hapticStrength" to c.hapticStrength,
            "showNumberRow" to c.showNumberRow,
            "activeLanguage" to c.activeLanguage,
            "autoDetectLanguage" to c.autoDetectLanguage,
            "enabledLanguages" to c.enabledLanguages,
            "autoCorrectEnabled" to c.autoCorrectEnabled,
            "autoCapsEnabled" to c.autoCapsEnabled,
            "nextWordPredictionEnabled" to c.nextWordPredictionEnabled,
            "swipeTypingEnabled" to c.swipeTypingEnabled,
            "emojiPredictionEnabled" to c.emojiPredictionEnabled,
            "aiProvider" to c.aiProvider,
            "aiApiKey" to c.aiApiKey,
            "aiModel" to c.aiModel,
            "aiBaseUrl" to c.aiBaseUrl,
            "targetTranslateLang" to c.targetTranslateLang,
            "giphyApiKey" to c.giphyApiKey,
            "tenorApiKey" to c.tenorApiKey,
            "incognitoMode" to c.incognitoMode,
            "aiCloudEnabled" to c.aiCloudEnabled,
            "clipboardCaptureEnabled" to c.clipboardCaptureEnabled,
            "learnFromTyping" to c.learnFromTyping,
            "appLanguage" to c.appLanguage,
            "appLanguageChosen" to c.appLanguageChosen
        )
    }

    fun updateFromMap(map: Map<String, Any?>) {
        val editor = prefs.edit()
        for ((key, value) in map) {
            when (value) {
                is Boolean -> editor.putBoolean(key, value)
                is String -> editor.putString(key, value)
                is Int -> {
                    if (key == "hapticStrength") editor.putInt(key, value)
                    else editor.putFloat(key, value.toFloat())
                }
                is Double -> editor.putFloat(key, value.toFloat())
                is Float -> editor.putFloat(key, value)
                is List<*> -> {
                    val arr = JSONArray()
                    value.forEach { item -> if (item != null) arr.put(item.toString()) }
                    editor.putString(key, arr.toString())
                }
            }
        }
        editor.apply()
    }

    fun setTheme(themeName: String) {
        prefs.edit()
            .putString("theme", themeName)
            .putBoolean("useCustomTheme", false)
            .putBoolean("neonWaveEnabled", themeName == "neon_wave")
            .apply()
    }

    fun setBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    fun setString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    fun setFloat(key: String, value: Float) {
        prefs.edit().putFloat(key, value).apply()
    }

    // --- String Lists ---
    fun getStringList(key: String, defaults: List<String> = emptyList()): List<String> {
        val raw = prefs.getString(key, null) ?: return defaults
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val item = arr.optString(i)
                if (item.isNotEmpty()) list.add(item)
            }
            list
        } catch (_: Exception) {
            defaults
        }
    }

    fun saveStringList(key: String, list: List<String>) {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    // --- Recent & Favorite Emojis ---
    fun getRecentEmojis(): List<String> {
        return getStringList(
            "recentEmojis",
            listOf("👍", "❤️", "😂", "🔥", "✨", "🙏", "😊", "💯", "🥳", "😍", "👏", "😎")
        )
    }

    fun recordEmojiUse(emoji: String) {
        if (getConfig().incognitoMode) return
        val current = getRecentEmojis().toMutableList()
        current.remove(emoji)
        current.add(0, emoji)
        if (current.size > MAX_RECENT_EMOJIS) {
            saveStringList("recentEmojis", current.take(MAX_RECENT_EMOJIS))
        } else {
            saveStringList("recentEmojis", current)
        }
    }

    fun getFavoriteEmojis(): List<String> =
        getStringList("favoriteEmojis", listOf("❤️", "😂", "🔥", "✨", "💯", "🫶"))

    fun toggleFavoriteEmoji(emoji: String): Boolean {
        val current = getFavoriteEmojis().toMutableList()
        val added = if (current.contains(emoji)) {
            current.remove(emoji)
            false
        } else {
            current.add(0, emoji)
            true
        }
        saveStringList("favoriteEmojis", current)
        return added
    }

    fun getCustomEmojiCombos(): List<String> =
        getStringList("customEmojiCombos", listOf("😂💀", "✨🔥💯", "🥺👉👈", "❤️‍🔥🫶"))

    fun saveCustomEmojiCombos(combos: List<String>) = saveStringList("customEmojiCombos", combos)

    // --- GIF Recent / Favorites / Usage ---
    fun getRecentGifs(): List<String> = getStringList("recentGifs", emptyList())

    fun recordGifUse(url: String) {
        if (!getConfig().incognitoMode) {
            val current = getRecentGifs().toMutableList()
            current.remove(url)
            current.add(0, url)
            saveStringList("recentGifs", current.take(MAX_RECENT_GIFS))
        }
        val counts = getGifUsageCounts().toMutableMap()
        counts[url] = (counts[url] ?: 0) + 1
        saveIntMap("gifUsageCounts", counts)
    }

    fun getFavoriteGifs(): List<String> = getStringList("favoriteGifs", emptyList())

    fun toggleFavoriteGif(url: String): Boolean {
        val current = getFavoriteGifs().toMutableList()
        val added = if (current.contains(url)) {
            current.remove(url)
            false
        } else {
            current.add(0, url)
            true
        }
        saveStringList("favoriteGifs", current)
        return added
    }

    fun getGifUsageCounts(): Map<String, Int> = getIntMap("gifUsageCounts")

    // --- Custom Dictionary & Learned Word Frequencies ---
    fun getCustomDictionary(): List<String> {
        cachedCustomDict?.let { return it }
        val list = getStringList("customDictionary", emptyList())
        cachedCustomDict = list
        return list
    }

    fun addCustomWord(word: String) {
        val clean = word.trim()
        if (clean.isEmpty()) return
        val list = getCustomDictionary().toMutableList()
        if (!list.any { it.equals(clean, ignoreCase = true) }) {
            list.add(0, clean)
            cachedCustomDict = list
            vocabVersion++
            saveStringList("customDictionary", list)
        }
    }

    fun removeCustomWord(word: String) {
        val list = getCustomDictionary().filterNot { it.equals(word, ignoreCase = true) }
        cachedCustomDict = list
        vocabVersion++
        saveStringList("customDictionary", list)
    }

    fun getWordFrequencies(): Map<String, Int> {
        cachedWordFreqs?.let { return it }
        val map = getIntMap("wordFrequencies").toMutableMap()
        cachedWordFreqs = map
        return map
    }

    fun incrementWordFrequency(word: String) {
        val cfg = getConfig()
        if (cfg.incognitoMode || !cfg.learnFromTyping) return
        val clean = word.trim().lowercase()
        if (clean.length < 2 || clean.length > 24) return
        val map = (cachedWordFreqs ?: getIntMap("wordFrequencies").toMutableMap())
        map[clean] = (map[clean] ?: 0) + 1
        if (map.size > 400) {
            val trimmed = map.entries.sortedByDescending { it.value }.take(300).associate { it.key to it.value }.toMutableMap()
            cachedWordFreqs = trimmed
            saveIntMap("wordFrequencies", trimmed)
        } else {
            cachedWordFreqs = map
            saveIntMap("wordFrequencies", map)
        }
    }

    private fun getOrLoadBigramsRoot(): JSONObject {
        cachedBigramsRoot?.let { return it }
        val root = try {
            JSONObject(prefs.getString("learnedBigrams", "{}") ?: "{}")
        } catch (_: Exception) {
            JSONObject()
        }
        cachedBigramsRoot = root
        return root
    }

    fun recordWordTransition(prevWord: String, nextWord: String) {
        val cfg = getConfig()
        if (cfg.incognitoMode || !cfg.learnFromTyping) return
        val prev = prevWord.trim().lowercase()
        val next = nextWord.trim().lowercase()
        if (prev.length < 2 || next.length < 2 || prev.length > 24 || next.length > 24) return

        val root = getOrLoadBigramsRoot()
        val inner = root.optJSONObject(prev) ?: JSONObject()
        inner.put(next, inner.optInt(next, 0) + 1)

        if (inner.length() > 8) {
            val top = mutableListOf<Pair<String, Int>>()
            val ks = inner.keys()
            while (ks.hasNext()) {
                val k = ks.next()
                top.add(k to inner.optInt(k, 0))
            }
            val pruned = JSONObject()
            top.sortedByDescending { it.second }.take(6).forEach { pruned.put(it.first, it.second) }
            root.put(prev, pruned)
        } else {
            root.put(prev, inner)
        }

        if (root.length() > 220) {
            val keysToRemove = mutableListOf<String>()
            val ks = root.keys()
            var count = 0
            while (ks.hasNext()) {
                val k = ks.next()
                if (count < root.length() - 200) keysToRemove.add(k)
                count++
            }
            keysToRemove.forEach { root.remove(it) }
        }
        prefs.edit().putString("learnedBigrams", root.toString()).apply()
    }

    fun getLearnedNextWords(prevWord: String): List<String> {
        val prev = prevWord.trim().lowercase()
        if (prev.isEmpty()) return emptyList()
        return try {
            val root = getOrLoadBigramsRoot()
            val inner = root.optJSONObject(prev) ?: return emptyList()
            val list = mutableListOf<Pair<String, Int>>()
            val ks = inner.keys()
            while (ks.hasNext()) {
                val k = ks.next()
                list.add(k to inner.optInt(k, 0))
            }
            list.sortedByDescending { it.second }.map { it.first }
        } catch (_: Exception) {
            emptyList()
        }
    }

    // --- Quick Shortcuts ---
    fun getShortcuts(): Map<String, String> {
        cachedShortcuts?.let { return it }
        val raw = prefs.getString("shortcuts", null)
        val result = if (raw == null) {
            mapOf(
                "/gm" to "Good morning! Have a wonderful day ☀️",
                "/gn" to "Good night! Sweet dreams 🌙✨",
                "/omw" to "On my way! Be there soon 🚗",
                "/ty" to "Thank you so much! 🙏",
                "/brb" to "Be right back in a few minutes!",
                "/addr" to "Let me share my location shortly.",
                "/mail" to "Best regards,\nSent via Smart Keyboard"
            )
        } else {
            try {
                val obj = JSONObject(raw)
                val map = linkedMapOf<String, String>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    map[k] = obj.optString(k)
                }
                map
            } catch (_: Exception) {
                emptyMap()
            }
        }
        cachedShortcuts = result
        return result
    }

    fun saveShortcuts(shortcuts: Map<String, String>) {
        cachedShortcuts = shortcuts
        val obj = JSONObject()
        shortcuts.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString("shortcuts", obj.toString()).apply()
    }

    // --- Templates ---
    fun getTemplates(): List<TemplateEntry> {
        val raw = prefs.getString("templates", null)
        if (raw == null) {
            return listOf(
                TemplateEntry("t1", "Meeting Follow-up", "Hi! Following up on our discussion earlier. Let me know your thoughts when you have a moment.", "Work"),
                TemplateEntry("t2", "Running Late", "Hey, running about 10 minutes behind schedule. Will be there shortly!", "Personal"),
                TemplateEntry("t3", "Professional Thanks", "Thank you for your prompt response. I truly appreciate your help!", "Email"),
                TemplateEntry("t4", "Leave Request", "Hi Team, I would like to request leave for today due to a personal commitment. I will stay reachable for urgent items.", "Email"),
                TemplateEntry("t5", "Polite Decline", "Thank you so much for thinking of me! Unfortunately, I won't be able to make it this time.", "Personal")
            )
        }
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<TemplateEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    TemplateEntry(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        content = o.optString("content"),
                        category = o.optString("category", "General")
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveTemplates(templates: List<TemplateEntry>) {
        val arr = JSONArray()
        templates.forEach { t ->
            val o = JSONObject()
            o.put("id", t.id)
            o.put("title", t.title)
            o.put("content", t.content)
            o.put("category", t.category)
            arr.put(o)
        }
        prefs.edit().putString("templates", arr.toString()).apply()
    }

    // --- Clipboard History ---
    fun getClipboardHistory(): List<ClipboardEntry> {
        val raw = prefs.getString("clipboardHistory", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<ClipboardEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    ClipboardEntry(
                        id = o.optString("id"),
                        text = o.optString("text"),
                        timestamp = o.optLong("timestamp"),
                        pinned = o.optBoolean("pinned", false)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addClipboardText(text: String) {
        val cfg = getConfig()
        if (cfg.incognitoMode || !cfg.clipboardCaptureEnabled) return
        if (PrivacyGuard.containsSensitiveData(text)) return
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > 2000) return

        val existing = getClipboardHistory().toMutableList()
        val existingPinned = existing.firstOrNull { it.text == trimmed }?.pinned ?: false
        existing.removeAll { it.text == trimmed }
        existing.add(
            0,
            ClipboardEntry(
                id = System.currentTimeMillis().toString(),
                text = trimmed,
                timestamp = System.currentTimeMillis(),
                pinned = existingPinned
            )
        )
        // Keep pinned items + most recent unpinned items up to MAX_CLIPBOARD_ITEMS
        val pinned = existing.filter { it.pinned }
        val unpinned = existing.filter { !it.pinned }.take((MAX_CLIPBOARD_ITEMS - pinned.size).coerceAtLeast(10))
        saveClipboardHistory(pinned + unpinned)
    }

    fun togglePinClipboard(id: String) {
        val updated = getClipboardHistory().map {
            if (it.id == id) it.copy(pinned = !it.pinned) else it
        }.sortedByDescending { it.pinned }
        saveClipboardHistory(updated)
    }

    fun deleteClipboardEntry(id: String) {
        val updated = getClipboardHistory().filterNot { it.id == id }
        saveClipboardHistory(updated)
    }

    fun clearClipboardHistory(keepPinned: Boolean = true) {
        if (keepPinned) {
            saveClipboardHistory(getClipboardHistory().filter { it.pinned })
        } else {
            saveClipboardHistory(emptyList())
        }
    }

    private fun saveClipboardHistory(entries: List<ClipboardEntry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            val o = JSONObject()
            o.put("id", e.id)
            o.put("text", e.text)
            o.put("timestamp", e.timestamp)
            o.put("pinned", e.pinned)
            arr.put(o)
        }
        prefs.edit().putString("clipboardHistory", arr.toString()).apply()
    }

    // --- Privacy Data Wipe ---
    fun clearAllUserData() {
        cachedWordFreqs = null
        cachedBigramsRoot = null
        prefs.edit()
            .remove("clipboardHistory")
            .remove("recentEmojis")
            .remove("recentGifs")
            .remove("gifUsageCounts")
            .remove("wordFrequencies")
            .remove("learnedBigrams")
            .apply()
    }

    private fun getIntMap(key: String): Map<String, Int> {
        val raw = prefs.getString(key, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                result[k] = obj.optInt(k, 0)
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun saveIntMap(key: String, map: Map<String, Int>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(key, obj.toString()).apply()
    }
}
