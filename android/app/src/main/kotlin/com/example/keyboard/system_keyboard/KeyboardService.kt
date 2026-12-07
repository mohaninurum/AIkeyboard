package com.example.keyboard.system_keyboard

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.PointF
import android.graphics.RectF
import android.inputmethodservice.InputMethodService
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.Toast
import java.util.concurrent.Executors
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat

class KeyboardService : InputMethodService() {

    private lateinit var keyboardView: ComposeKeyboardView
    private lateinit var prefs: KeyboardPreferences
    private lateinit var typingEngine: TypingEngine
    private lateinit var gifRepository: GifRepository

    private var clipboardManager: ClipboardManager? = null
    private var lastSpaceTime: Long = 0
    private var currentComposingWord = ""
    private var handwritingComposingActive = false
    private var handwritingComposingText = ""
    private var lastSuggestionKey: String? = null

    private val learningExecutor = Executors.newSingleThreadExecutor()
    private val romanTailRegex = Regex("""([a-zA-Z]+)$""")
    private val tokenRegex = Regex("""([^\s]+)$""")
    private val prevWordSpaceRegex = Regex("""([a-zA-Z\u0900-\u097F]+)\s+[^\s]+$""")
    private val prevWordTrailingRegex = Regex("""([a-zA-Z\u0900-\u097F]+)\s+$""")

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        captureClipboardIfSafe()
    }

    override fun onCreate() {
        super.onCreate()
        prefs = KeyboardPreferences(this)
        typingEngine = TypingEngine(prefs)
        gifRepository = GifRepository(this, prefs)

        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboardManager?.addPrimaryClipChangedListener(clipListener)
        captureClipboardIfSafe()
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        lastSuggestionKey = null
        if (!restarting) {
            handwritingComposingActive = false
            handwritingComposingText = ""
        }
        if (this::keyboardView.isInitialized) {
            if (!restarting) {
                keyboardView.clearHandwritingCanvasAfterCommit()
            }
            keyboardView.updateEditorInfo(attribute)
            currentInputConnection?.let {
                updateCapsState(it)
            }
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        lastSuggestionKey = null
        if (!restarting) {
            handwritingComposingActive = false
            handwritingComposingText = ""
        }
        if (this::keyboardView.isInitialized) {
            if (!restarting) {
                keyboardView.clearHandwritingCanvasAfterCommit()
            }
            keyboardView.updateEditorInfo(info)
            currentInputConnection?.let {
                updateCapsState(it)
                checkSuggestions(it)
            }
        }
    }

    override fun onDestroy() {
        clipboardManager?.removePrimaryClipChangedListener(clipListener)
        learningExecutor.shutdown()
        if (this::keyboardView.isInitialized) {
            keyboardView.releaseHandwritingResources()
        }
        super.onDestroy()
    }

    private fun captureClipboardIfSafe() {
        try {
            if (PrivacyGuard.isPasswordOrSensitiveField(currentInputEditorInfo)) return
            val cm = clipboardManager ?: return
            if (!cm.hasPrimaryClip()) return
            val clip = cm.primaryClip ?: return
            if (clip.itemCount == 0) return
            val text = clip.getItemAt(0).coerceToText(this)?.toString() ?: return
            if (PrivacyGuard.isSensitiveClip(clip.description, text)) return
            prefs.addClipboardText(text)
        } catch (_: Throwable) {
            // Ignore restricted background clipboard reads on Android 10-16
        }
    }

    override fun onCreateInputView(): View {
        keyboardView = ComposeKeyboardView(this) { key ->
            handleKey(key)
        }
        keyboardView.layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        )
        return keyboardView
    }

    fun handleKey(key: String) {
        val ic: InputConnection = currentInputConnection ?: return
        if (handwritingComposingActive && key !in setOf("⇧", "SHIFT", "abc", "!#1", "123", "=\\<")) {
            ic.finishComposingText()
            handwritingComposingActive = false
            handwritingComposingText = ""
        }

        when (key) {
            "⌫", "DEL" -> {
                ic.deleteSurroundingText(1, 0)
            }
            "🔍", "ENTER", "↵", "➤", "✓", "⇥", "➔", "return" -> {
                commitHinglishWordBeforeCursor(ic)
                val actionId = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_UNSPECIFIED
                if (actionId == EditorInfo.IME_ACTION_SEARCH ||
                    actionId == EditorInfo.IME_ACTION_SEND ||
                    actionId == EditorInfo.IME_ACTION_DONE ||
                    actionId == EditorInfo.IME_ACTION_NEXT ||
                    actionId == EditorInfo.IME_ACTION_GO
                ) {
                    ic.performEditorAction(actionId)
                } else {
                    ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
                    ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
                }
            }
            "SPACE", "space", "English(India)" -> {
                handleSpacePress(ic)
            }
            "⇧", "SHIFT", "abc", "!#1", "123", "=\\<" -> {
                // Handled internally by ComposeKeyboardView
            }
            "🌐" -> {
                if (this::keyboardView.isInitialized) {
                    keyboardView.cycleLanguage()
                } else {
                    showImePicker()
                }
            }
            "﹀" -> {
                requestHideSelf(0)
            }
            else -> {
                if (key in setOf(".", ",", "?", "!", "।", "॥")) {
                    commitHinglishWordBeforeCursor(ic)
                }
                ic.commitText(key, 1)
            }
        }

        updateCapsState(ic)
        checkSuggestions(ic)
    }

    private fun commitHinglishWordBeforeCursor(ic: InputConnection) {
        if (!this::keyboardView.isInitialized || keyboardView.inputFieldType != ComposeKeyboardView.InputFieldType.NORMAL) return
        if (prefs.getConfig().activeLanguage != "hinglish") return
        val textBefore = ic.getTextBeforeCursor(40, 0)?.toString() ?: return
        val match = romanTailRegex.find(textBefore) ?: return
        val roman = match.value
        val hindi = typingEngine.transliterateRomanToHindi(roman)
        if (hindi.isNotEmpty() && hindi != roman) {
            ic.deleteSurroundingText(roman.length, 0)
            ic.commitText(hindi, 1)
        }
    }

    private fun handleSpacePress(ic: InputConnection) {
        val textBefore = ic.getTextBeforeCursor(40, 0)?.toString() ?: ""

        // Double space -> period
        val now = System.currentTimeMillis()
        if (now - lastSpaceTime < 450 && textBefore.endsWith(" ") && !textBefore.endsWith(". ")) {
            ic.deleteSurroundingText(1, 0)
            ic.commitText(". ", 1)
            lastSpaceTime = 0
            return
        }

        // Check shortcut or auto-correct for word just before cursor
        val tokenMatch = tokenRegex.find(textBefore)
        if (tokenMatch != null) {
            val token = tokenMatch.value
            val prevMatch = prevWordSpaceRegex.find(textBefore)
            val prevWord = prevMatch?.groupValues?.getOrNull(1)
            val replacement = if (this::keyboardView.isInitialized && keyboardView.inputFieldType != ComposeKeyboardView.InputFieldType.NORMAL) {
                null
            } else {
                typingEngine.getAutoCorrectOnSpace(token)
            }
            val finalWord = if (replacement != null && replacement != token) replacement else token

            if (!PrivacyGuard.isPasswordOrSensitiveField(currentInputEditorInfo)) {
                learningExecutor.execute {
                    prefs.incrementWordFrequency(finalWord)
                    if (prevWord != null) {
                        prefs.recordWordTransition(prevWord, finalWord)
                    }
                }
            }
            if (replacement != null && replacement != token) {
                ic.deleteSurroundingText(token.length, 0)
                ic.commitText("$replacement ", 1)
                lastSpaceTime = now
                return
            }
        }

        ic.commitText(" ", 1)
        lastSpaceTime = now
    }

    private fun showImePicker() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                switchToNextInputMethod(false)
            } else {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showInputMethodPicker()
            }
        } catch (_: Exception) {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
        }
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        currentInputConnection?.let {
            updateCapsState(it)
            checkSuggestions(it)
        }
    }

    private fun checkSuggestions(ic: InputConnection) {
        if (!this::keyboardView.isInitialized) return
        if (handwritingComposingActive) return
        if (PrivacyGuard.isPasswordOrSensitiveField(currentInputEditorInfo) ||
            keyboardView.inputFieldType == ComposeKeyboardView.InputFieldType.PASSWORD
        ) {
            currentComposingWord = ""
            keyboardView.updateSuggestions(emptyList())
            return
        }

        if (keyboardView.inputFieldType == ComposeKeyboardView.InputFieldType.EMAIL) {
            currentComposingWord = ""
            keyboardView.updateRichSuggestions(
                SuggestionResult(words = listOf("@gmail.com", "@yahoo.com", "@outlook.com", ".com", ".in"))
            )
            return
        }

        if (keyboardView.inputFieldType == ComposeKeyboardView.InputFieldType.URL) {
            currentComposingWord = ""
            keyboardView.updateRichSuggestions(
                SuggestionResult(words = listOf("https://", "www.", ".com", ".in"))
            )
            return
        }

        if (keyboardView.inputFieldType == ComposeKeyboardView.InputFieldType.NUMBER ||
            keyboardView.inputFieldType == ComposeKeyboardView.InputFieldType.PHONE ||
            keyboardView.inputFieldType == ComposeKeyboardView.InputFieldType.DATETIME
        ) {
            currentComposingWord = ""
            keyboardView.updateSuggestions(emptyList())
            return
        }

        val textBefore = ic.getTextBeforeCursor(60, 0)?.toString() ?: ""
        val key = "${keyboardView.inputFieldType}|${prefs.getConfig().activeLanguage}|$textBefore"
        if (key == lastSuggestionKey) return
        lastSuggestionKey = key

        val wordMatch = tokenRegex.find(textBefore)
        currentComposingWord = wordMatch?.value ?: ""

        val result = typingEngine.getSuggestions(textBefore)
        val convGifs = gifRepository.suggestForConversation(textBefore)
        keyboardView.updateRichSuggestions(result, convGifs)
    }

    fun handleSwipePath(points: List<PointF>, keyBounds: Map<String, RectF>) {
        val ic = currentInputConnection ?: return
        val candidates = typingEngine.decodeSwipePath(points, keyBounds)
        if (candidates.isEmpty()) return

        val rawTop = candidates.first()
        val topWord = if (prefs.getConfig().activeLanguage == "hinglish" && rawTop.all { it in 'a'..'z' || it in 'A'..'Z' }) {
            typingEngine.transliterateRomanToHindi(rawTop)
        } else rawTop
        val textBefore = ic.getTextBeforeCursor(2, 0)?.toString() ?: ""
        val needsSpaceBefore = textBefore.isNotEmpty() && !textBefore.endsWith(" ") && !textBefore.endsWith("\n")
        val finalWord = if (textBefore.isEmpty() || textBefore.endsWith(". ") || textBefore.endsWith("\n")) {
            topWord.replaceFirstChar { it.titlecase() }
        } else topWord

        ic.commitText((if (needsSpaceBefore) " " else "") + "$finalWord ", 1)
        currentComposingWord = ""
        keyboardView.updateRichSuggestions(SuggestionResult(words = candidates.drop(1)))
    }

    fun commitSuggestion(word: String) {
        val ic = currentInputConnection ?: return
        val isPassword = PrivacyGuard.isPasswordOrSensitiveField(currentInputEditorInfo)
        val suffix = if (this::keyboardView.isInitialized &&
            (keyboardView.inputFieldType == ComposeKeyboardView.InputFieldType.EMAIL ||
                keyboardView.inputFieldType == ComposeKeyboardView.InputFieldType.URL ||
                ((handwritingComposingActive || keyboardView.isHandwritingSymbolMode()) && word.length == 1 && !word[0].isLetterOrDigit()) ||
                (keyboardView.isHandwritingSymbolMode() && word.length == 1))
        ) "" else " "

        if (handwritingComposingActive) {
            ic.commitText("$word$suffix", 1)
            handwritingComposingActive = false
            handwritingComposingText = ""
            if (this::keyboardView.isInitialized) {
                keyboardView.clearHandwritingCanvasAfterCommit()
            }
            if (!isPassword) {
                learningExecutor.execute {
                    prefs.incrementWordFrequency(word)
                }
            }
            currentComposingWord = ""
            lastSuggestionKey = null
            checkSuggestions(ic)
            return
        }

        val beforeBeforeComposing = ic.getTextBeforeCursor(80, 0)?.toString() ?: ""
        if (currentComposingWord.isNotEmpty()) {
            ic.deleteSurroundingText(currentComposingWord.length, 0)
        }
        val prevBase = if (currentComposingWord.isNotEmpty()) {
            beforeBeforeComposing.dropLast(currentComposingWord.length)
        } else {
            beforeBeforeComposing
        }
        val prevWord = prevWordTrailingRegex.find(prevBase)?.groupValues?.getOrNull(1)

        ic.commitText("$word$suffix", 1)
        if (!isPassword) {
            learningExecutor.execute {
                prefs.incrementWordFrequency(word)
                if (prevWord != null) {
                    prefs.recordWordTransition(prevWord, word)
                }
            }
        }
        currentComposingWord = ""
        checkSuggestions(ic)
    }

    fun setHandwritingComposing(topCandidate: String, mlKitCandidates: List<String>) {
        val ic = currentInputConnection ?: return
        if (topCandidate.isEmpty()) {
            cancelHandwritingComposing()
            return
        }

        ic.setComposingText(topCandidate, 1)
        handwritingComposingActive = true
        handwritingComposingText = topCandidate

        if (!this::keyboardView.isInitialized) return
        val isSensitive = PrivacyGuard.isPasswordOrSensitiveField(currentInputEditorInfo) ||
            keyboardView.inputFieldType == ComposeKeyboardView.InputFieldType.PASSWORD
        if (isSensitive) {
            keyboardView.updateSuggestions(emptyList())
            return
        }

        val cfg = prefs.getConfig()
        val merged = LinkedHashSet<String>()
        merged.add(topCandidate)
        if (cfg.activeLanguage == "hinglish" && topCandidate.any { it in 'a'..'z' || it in 'A'..'Z' }) {
            val hindiTranslit = typingEngine.transliterateRomanToHindi(topCandidate.lowercase())
            if (hindiTranslit.isNotEmpty() && hindiTranslit != topCandidate) {
                merged.add(hindiTranslit)
            }
        }
        mlKitCandidates.forEach { if (it.isNotEmpty()) merged.add(it) }

        val textBeforeAll = ic.getTextBeforeCursor(60, 0)?.toString() ?: ""
        val engineRes = typingEngine.getSuggestions(textBeforeAll)
        engineRes.words.forEach { if (it.isNotEmpty()) merged.add(it) }

        val emojis = if (cfg.emojiPredictionEnabled) {
            EmojiRepository.predictEmojisForText(topCandidate)
        } else {
            emptyList()
        }
        keyboardView.updateRichSuggestions(
            SuggestionResult(
                words = merged.take(6),
                emojis = emojis.take(2),
                detectedLanguage = cfg.activeLanguage
            )
        )
    }

    fun finalizeHandwritingComposing(addSpace: Boolean) {
        val ic = currentInputConnection ?: return
        val committed = handwritingComposingText
        if (handwritingComposingActive) {
            ic.finishComposingText()
            handwritingComposingActive = false
            handwritingComposingText = ""
            if (committed.isNotBlank() && !PrivacyGuard.isPasswordOrSensitiveField(currentInputEditorInfo)) {
                learningExecutor.execute {
                    prefs.incrementWordFrequency(committed.trim())
                }
            }
        }
        if (addSpace) {
            ic.commitText(" ", 1)
        }
        lastSuggestionKey = null
        updateCapsState(ic)
        checkSuggestions(ic)
    }

    fun cancelHandwritingComposing() {
        val ic = currentInputConnection ?: return
        if (handwritingComposingActive) {
            ic.setComposingText("", 1)
            ic.finishComposingText()
            handwritingComposingActive = false
            handwritingComposingText = ""
        }
        lastSuggestionKey = null
        checkSuggestions(ic)
    }

    fun getHandwritingPreContext(): String {
        val ic = currentInputConnection ?: return ""
        val raw = ic.getTextBeforeCursor(40, 0)?.toString() ?: ""
        val base = if (handwritingComposingActive && handwritingComposingText.isNotEmpty() && raw.endsWith(handwritingComposingText)) {
            raw.dropLast(handwritingComposingText.length)
        } else {
            raw
        }
        return base.takeLast(20)
    }

    fun getHandwritingVocabulary(): List<String> {
        return typingEngine.activeVocabulary(prefs.getConfig().activeLanguage)
    }

    fun insertText(text: String) {
        val ic = currentInputConnection ?: return
        ic.commitText(text, 1)
        updateCapsState(ic)
    }

    fun applyHindiMatra(base: String, combined: String) {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(16, 0)?.toString() ?: ""
        if (base.isNotEmpty() && before.endsWith(base)) {
            ic.deleteSurroundingText(base.length, 0)
        }
        ic.commitText(combined, 1)
        lastSuggestionKey = null
        checkSuggestions(ic)
    }

    fun moveCursor(delta: Int) {
        val ic = currentInputConnection ?: return
        val code = if (delta > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    fun getCurrentTextForAi(): String {
        val ic = currentInputConnection ?: return ""
        val before = ic.getTextBeforeCursor(350, 0)?.toString() ?: ""
        val after = ic.getTextAfterCursor(100, 0)?.toString() ?: ""
        return (before + after).trim()
    }

    fun replaceCurrentSentence(newText: String) {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(350, 0)?.toString() ?: ""
        if (before.isEmpty()) {
            ic.commitText(newText, 1)
            return
        }
        // Replace up to last newline or sentence boundary, or all of `before` if short
        val boundary = maxOf(before.lastIndexOf('\n'), before.lastIndexOf(". "))
        val charsToDelete = if (boundary >= 0 && before.length - boundary < 220) {
            before.length - boundary - (if (before[boundary] == '.') 2 else 1)
        } else {
            before.length
        }
        if (charsToDelete > 0) {
            ic.deleteSurroundingText(charsToDelete, 0)
        }
        ic.commitText(newText, 1)
    }

    private fun updateCapsState(ic: InputConnection) {
        if (!this::keyboardView.isInitialized) return
        val textBefore = ic.getTextBeforeCursor(2, 0) ?: ""
        val shouldCaps = textBefore.isEmpty() ||
            textBefore.endsWith(". ") ||
            textBefore.endsWith("? ") ||
            textBefore.endsWith("! ") ||
            textBefore.endsWith("\n")
        keyboardView.setAutoCaps(shouldCaps)
    }

    fun sendGif(gifUrl: String, isSticker: Boolean = false) {
        val ic = currentInputConnection ?: return
        Toast.makeText(this, if (isSticker) "Sending sticker..." else "Sending GIF...", Toast.LENGTH_SHORT).show()

        Thread {
            try {
                val file = gifRepository.getOrDownloadMediaFile(gifUrl, isSticker)
                val mimeType = when (file.extension.lowercase()) {
                    "webp" -> "image/webp"
                    "png" -> "image/png"
                    else -> "image/gif"
                }

                Handler(Looper.getMainLooper()).post {
                    val uri = FileProvider.getUriForFile(
                        this@KeyboardService,
                        "com.example.keyboard.fileprovider",
                        file
                    )
                    val description = ClipDescription(if (isSticker) "Sticker" else "GIF", arrayOf(mimeType))
                    val info = InputContentInfoCompat(uri, description, null)
                    val editorInfo = currentInputEditorInfo
                    val mimeTypes = EditorInfoCompat.getContentMimeTypes(editorInfo)

                    val supported = mimeTypes.any {
                        ClipDescription.compareMimeTypes(it, mimeType) ||
                            ClipDescription.compareMimeTypes(it, "image/*")
                    }

                    if (supported) {
                        val success = InputConnectionCompat.commitContent(
                            ic,
                            editorInfo,
                            info,
                            InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,
                            null
                        )
                        if (!success) {
                            fallbackShareMedia(uri, mimeType)
                        }
                    } else {
                        fallbackShareMedia(uri, mimeType)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(this@KeyboardService, "Failed to load media", Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }

    private fun fallbackShareMedia(uri: Uri, mimeType: String) {
        try {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(shareIntent, "Share GIF / Sticker").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(chooser)
        } catch (_: Exception) {
            Toast.makeText(this, "GIF not supported in this text field", Toast.LENGTH_SHORT).show()
        }
    }
}
