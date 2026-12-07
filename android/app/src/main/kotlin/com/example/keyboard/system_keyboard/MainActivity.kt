package com.example.keyboard.system_keyboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import java.io.File

class MainActivity : FlutterActivity() {
    private val CHANNEL = "com.example.keyboard/settings"
    private var soundPool: SoundPool? = null
    private val soundMap = mutableMapOf<String, Int>()
    private lateinit var prefs: KeyboardPreferences

    private var prewarmHandwritingManager: HandwritingRecognizerManager? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = KeyboardPreferences(this)
        initSoundPool()
        prewarmHandwritingManager = HandwritingRecognizerManager(this).also { mgr ->
            mgr.ensureModelReady("en_IN", symbolMode = false) {}
        }
    }

    override fun onDestroy() {
        soundPool?.release()
        soundPool = null
        prewarmHandwritingManager?.close()
        prewarmHandwritingManager = null
        super.onDestroy()
    }

    private fun initSoundPool() {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(5)
            .setAudioAttributes(audioAttributes)
            .build()

        soundPool?.let { pool ->
            soundMap["default"] = pool.load(this, R.raw.click, 1)
            soundMap["mechanical"] = pool.load(this, R.raw.mechanical, 1)
            soundMap["typewriter"] = pool.load(this, R.raw.typewriter, 1)
            soundMap["water_drop"] = pool.load(this, R.raw.water, 1)
            soundMap["wood"] = pool.load(this, R.raw.wood, 1)
        }
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL).setMethodCallHandler { call, result ->
            when (call.method) {
                "openKeyboardSettings" -> {
                    try {
                        startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        result.success(true)
                    } catch (e: Exception) {
                        result.error("OPEN_FAILED", e.message, null)
                    }
                }
                "showInputMethodPicker" -> {
                    try {
                        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                        imm.showInputMethodPicker()
                        result.success(true)
                    } catch (e: Exception) {
                        result.error("PICKER_FAILED", e.message, null)
                    }
                }
                "getKeyboardStatus" -> {
                    try {
                        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                        val enabled = imm.enabledInputMethodList.any { it.packageName == packageName }
                        val defaultIme = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) ?: ""
                        val selected = defaultIme.startsWith(packageName)
                        result.success(mapOf("isEnabled" to enabled, "isSelected" to selected))
                    } catch (_: Throwable) {
                        result.success(mapOf("isEnabled" to false, "isSelected" to false))
                    }
                }
                "setTheme" -> {
                    val themeName = call.argument<String>("themeName") ?: "neon_cyan"
                    prefs.setTheme(themeName)
                    result.success(true)
                }
                "setSound" -> {
                    val soundName = call.argument<String>("soundName") ?: "default"
                    prefs.setString("sound", soundName)
                    result.success(true)
                }
                "setSoundEnabled" -> {
                    val enabled = call.argument<Boolean>("enabled") ?: true
                    prefs.setBoolean("soundEnabled", enabled)
                    result.success(true)
                }
                "setHapticEnabled" -> {
                    val enabled = call.argument<Boolean>("enabled") ?: true
                    prefs.setBoolean("hapticEnabled", enabled)
                    result.success(true)
                }
                "getSettings" -> {
                    result.success(prefs.toMap())
                }
                "updateSettings" -> {
                    val map = call.arguments as? Map<String, Any?> ?: emptyMap()
                    prefs.updateFromMap(map)
                    result.success(true)
                }
                "playDemoSound" -> {
                    val soundName = call.argument<String>("soundName") ?: "default"
                    if (soundName != "none") {
                        val soundId = soundMap[soundName] ?: soundMap["default"]
                        if (soundId != null) {
                            val vol = prefs.getConfig().soundVolume.coerceIn(0.1f, 1.0f)
                            soundPool?.play(soundId, vol, vol, 1, 0, 1.0f)
                        }
                    }
                    result.success(true)
                }
                "saveCustomBgImage" -> {
                    val sourcePath = call.argument<String>("sourcePath") ?: ""
                    if (sourcePath.isBlank()) {
                        result.error("INVALID_PATH", "Empty image path", null)
                    } else {
                        try {
                            val src = File(sourcePath)
                            val dest = File(filesDir, "custom_keyboard_bg.png")
                            src.copyTo(dest, overwrite = true)
                            prefs.setString("customBgImagePath", dest.absolutePath)
                            prefs.setBoolean("useCustomTheme", true)
                            result.success(dest.absolutePath)
                        } catch (e: Exception) {
                            result.error("COPY_FAILED", e.message, null)
                        }
                    }
                }
                "clearCustomBgImage" -> {
                    val dest = File(filesDir, "custom_keyboard_bg.png")
                    if (dest.exists()) dest.delete()
                    prefs.setString("customBgImagePath", "")
                    result.success(true)
                }
                // --- Clipboard ---
                "getClipboardHistory" -> {
                    val list = prefs.getClipboardHistory().map {
                        mapOf("id" to it.id, "text" to it.text, "timestamp" to it.timestamp, "pinned" to it.pinned)
                    }
                    result.success(list)
                }
                "addClipboardItem" -> {
                    val text = call.argument<String>("text") ?: ""
                    prefs.addClipboardText(text)
                    result.success(true)
                }
                "togglePinClipboard" -> {
                    val id = call.argument<String>("id") ?: ""
                    prefs.togglePinClipboard(id)
                    result.success(true)
                }
                "deleteClipboardItem" -> {
                    val id = call.argument<String>("id") ?: ""
                    prefs.deleteClipboardEntry(id)
                    result.success(true)
                }
                "clearClipboardHistory" -> {
                    val keepPinned = call.argument<Boolean>("keepPinned") ?: true
                    prefs.clearClipboardHistory(keepPinned)
                    result.success(true)
                }
                "copyToSystemClipboard" -> {
                    val text = call.argument<String>("text") ?: ""
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Smart Keyboard", text))
                    prefs.addClipboardText(text)
                    result.success(true)
                }
                // --- Templates & Shortcuts ---
                "getTemplates" -> {
                    val list = prefs.getTemplates().map {
                        mapOf("id" to it.id, "title" to it.title, "content" to it.content, "category" to it.category)
                    }
                    result.success(list)
                }
                "saveTemplates" -> {
                    val raw = call.arguments as? List<Map<String, Any?>> ?: emptyList()
                    val parsed = raw.map {
                        TemplateEntry(
                            id = it["id"]?.toString() ?: System.currentTimeMillis().toString(),
                            title = it["title"]?.toString() ?: "",
                            content = it["content"]?.toString() ?: "",
                            category = it["category"]?.toString() ?: "General"
                        )
                    }
                    prefs.saveTemplates(parsed)
                    result.success(true)
                }
                "getShortcuts" -> {
                    result.success(prefs.getShortcuts())
                }
                "saveShortcuts" -> {
                    val raw = call.arguments as? Map<String, Any?> ?: emptyMap()
                    val clean = raw.entries.associate { it.key to (it.value?.toString() ?: "") }
                    prefs.saveShortcuts(clean)
                    result.success(true)
                }
                // --- Custom Dictionary ---
                "getCustomDictionary" -> {
                    result.success(prefs.getCustomDictionary())
                }
                "addCustomWord" -> {
                    val word = call.argument<String>("word") ?: ""
                    prefs.addCustomWord(word)
                    result.success(true)
                }
                "removeCustomWord" -> {
                    val word = call.argument<String>("word") ?: ""
                    prefs.removeCustomWord(word)
                    result.success(true)
                }
                // --- Emoji & GIFs ---
                "getEmojiData" -> {
                    result.success(
                        mapOf(
                            "recent" to prefs.getRecentEmojis(),
                            "favorites" to prefs.getFavoriteEmojis(),
                            "customCombos" to prefs.getCustomEmojiCombos(),
                            "trending" to EmojiRepository.trendingEmojis,
                            "curatedCombos" to EmojiRepository.curatedCombos
                        )
                    )
                }
                "toggleFavoriteEmoji" -> {
                    val emoji = call.argument<String>("emoji") ?: ""
                    result.success(prefs.toggleFavoriteEmoji(emoji))
                }
                "saveCustomEmojiCombos" -> {
                    val list = (call.arguments as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                    prefs.saveCustomEmojiCombos(list)
                    result.success(true)
                }
                "getGifData" -> {
                    result.success(
                        mapOf(
                            "recent" to prefs.getRecentGifs(),
                            "favorites" to prefs.getFavoriteGifs(),
                            "usageCounts" to prefs.getGifUsageCounts()
                        )
                    )
                }
                "toggleFavoriteGif" -> {
                    val url = call.argument<String>("url") ?: ""
                    result.success(prefs.toggleFavoriteGif(url))
                }
                "recordGifUse" -> {
                    val url = call.argument<String>("url") ?: ""
                    prefs.recordGifUse(url)
                    result.success(true)
                }
                // --- Privacy Wipe ---
                "clearAllUserData" -> {
                    prefs.clearAllUserData()
                    File(cacheDir, "gifs").deleteRecursively()
                    File(cacheDir, "stickers").deleteRecursively()
                    result.success(true)
                }
                else -> result.notImplemented()
            }
        }
    }
}
