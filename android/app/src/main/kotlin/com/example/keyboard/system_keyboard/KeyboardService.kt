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

    override fun onDestroy() {
        clipboardManager?.removePrimaryClipChangedListener(clipListener)
        super.onDestroy()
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

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        if (this::keyboardView.isInitialized) {
            keyboardView.updateTheme()
            currentInputConnection?.let {
                updateCapsState(it)
                checkSuggestions(it)
            }
        }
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
        } catch (_: Exception) {
            // Ignore restricted background clipboard reads on Android 10+
        }
    }

    private fun handleKey(key: String) {
        val ic: InputConnection = currentInputConnection ?: return

        when (key) {
            "⌫", "DEL" -> {
                ic.deleteSurroundingText(1, 0)
            }
            "🔍", "ENTER", "↵" -> {
                val actionId = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_UNSPECIFIED
                if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_GO) {
                    ic.performEditorAction(actionId)
                } else {
                    ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
                    ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
                }
            }
            "SPACE", "English(India)" -> {
                handleSpacePress(ic)
            }
            "⇧", "SHIFT", "abc", "!#1", "=\\<" -> {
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
                ic.commitText(key, 1)
            }
        }

        updateCapsState(ic)
        checkSuggestions(ic)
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
        val tokenMatch = Regex("""([^\s]+)$""").find(textBefore)
        if (tokenMatch != null) {
            val token = tokenMatch.value
            val prevMatch = Regex("""([a-zA-Z\u0900-\u097F]+)\s+[^\s]+$""").find(textBefore)
            val prevWord = prevMatch?.groupValues?.getOrNull(1)
            val replacement = typingEngine.getAutoCorrectOnSpace(token)
            val finalWord = if (replacement != null && replacement != token) replacement else token

            if (!PrivacyGuard.isPasswordOrSensitiveField(currentInputEditorInfo)) {
                prefs.incrementWordFrequency(finalWord)
                if (prevWord != null) {
                    prefs.recordWordTransition(prevWord, finalWord)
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
        if (PrivacyGuard.isPasswordOrSensitiveField(currentInputEditorInfo)) {
            currentComposingWord = ""
            keyboardView.updateSuggestions(emptyList())
            return
        }

        val textBefore = ic.getTextBeforeCursor(60, 0)?.toString() ?: ""
        val wordMatch = Regex("""([^\s]+)$""").find(textBefore)
        currentComposingWord = wordMatch?.value ?: ""

        val result = typingEngine.getSuggestions(textBefore)
        val convGifs = gifRepository.suggestForConversation(textBefore)
        keyboardView.updateRichSuggestions(result, convGifs)
    }

    fun handleSwipePath(points: List<PointF>, keyBounds: Map<String, RectF>) {
        val ic = currentInputConnection ?: return
        val candidates = typingEngine.decodeSwipePath(points, keyBounds)
        if (candidates.isEmpty()) return

        val topWord = candidates.first()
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
        val beforeBeforeComposing = ic.getTextBeforeCursor(80, 0)?.toString() ?: ""
        if (currentComposingWord.isNotEmpty()) {
            ic.deleteSurroundingText(currentComposingWord.length, 0)
        }
        val prevBase = if (currentComposingWord.isNotEmpty()) {
            beforeBeforeComposing.dropLast(currentComposingWord.length)
        } else {
            beforeBeforeComposing
        }
        val prevWord = Regex("""([a-zA-Z\u0900-\u097F]+)\s+$""").find(prevBase)?.groupValues?.getOrNull(1)

        ic.commitText("$word ", 1)
        if (!PrivacyGuard.isPasswordOrSensitiveField(currentInputEditorInfo)) {
            prefs.incrementWordFrequency(word)
            if (prevWord != null) {
                prefs.recordWordTransition(prevWord, word)
            }
        }
        currentComposingWord = ""
        checkSuggestions(ic)
    }

    fun insertText(text: String) {
        val ic = currentInputConnection ?: return
        ic.commitText(text, 1)
        updateCapsState(ic)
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
