package com.example.keyboard.system_keyboard

import android.content.Context
import android.graphics.PointF
import android.util.Log
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.common.sdkinternal.MlKitContext
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizer
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.recognition.Ink
import com.google.mlkit.vision.digitalink.recognition.RecognitionContext
import com.google.mlkit.vision.digitalink.recognition.WritingArea

enum class HandwritingModelState {
    READY,
    DOWNLOADING,
    NEEDS_NETWORK,
    UNSUPPORTED
}

data class HandwritingModelStatus(
    val state: HandwritingModelState,
    val activeTag: String,
    val message: String
)

class HandwritingRecognizerManager(context: Context) {

    private val appContext: Context = context.applicationContext
    private var cachedModelManager: RemoteModelManager? = null
    private val recognizers = mutableMapOf<String, DigitalInkRecognizer>()
    private val models = mutableMapOf<String, DigitalInkRecognitionModel>()
    private val downloadedTags = mutableSetOf<String>()
    private val downloadingTags = mutableSetOf<String>()
    private val failedTags = mutableSetOf<String>()
    private val pendingDownloadListeners = mutableListOf<() -> Unit>()

    private fun getModelManager(): RemoteModelManager? {
        cachedModelManager?.let { return it }
        return try {
            try {
                MlKitContext.initializeIfNeeded(appContext)
            } catch (_: Throwable) {
                // Already initialized by MlKitInitProvider
            }
            RemoteModelManager.getInstance().also { cachedModelManager = it }
        } catch (t: Throwable) {
            Log.e("AIKeyboardHW", "RemoteModelManager init failed", t)
            null
        }
    }

    fun resolveLanguageTags(activeLanguage: String, symbolMode: Boolean): List<String> {
        if (symbolMode) {
            return listOf("en", "en-IN")
        }
        return when (activeLanguage) {
            "hi_IN" -> listOf("hi")
            "hinglish" -> listOf("hi-Latn", "en")
            else -> listOf("en", "en-IN")
        }
    }

    private fun getOrBuildModel(tag: String): DigitalInkRecognitionModel? {
        models[tag]?.let { return it }
        val identifier = try {
            DigitalInkRecognitionModelIdentifier.fromLanguageTag(tag)
        } catch (_: Exception) {
            null
        } ?: return null
        val model = DigitalInkRecognitionModel.builder(identifier).build()
        models[tag] = model
        return model
    }

    fun ensureModelReady(
        activeLanguage: String,
        symbolMode: Boolean,
        forceRetry: Boolean = false,
        onStatus: (HandwritingModelStatus) -> Unit
    ) {
        val candidateTags = resolveLanguageTags(activeLanguage, symbolMode)
        if (forceRetry) {
            failedTags.removeAll(candidateTags.toSet())
        }
        tryTagsSequentially(candidateTags, 0, activeLanguage, symbolMode, onStatus)
    }

    private fun notifyPendingListeners() {
        val copy = pendingDownloadListeners.toList()
        pendingDownloadListeners.clear()
        for (cb in copy) {
            cb()
        }
    }

    private fun tryTagsSequentially(
        tags: List<String>,
        index: Int,
        activeLanguage: String,
        symbolMode: Boolean,
        onStatus: (HandwritingModelStatus) -> Unit
    ) {
        if (index >= tags.size) {
            val label = languageLabel(activeLanguage, symbolMode)
            onStatus(
                HandwritingModelStatus(
                    state = if (failedTags.isNotEmpty()) HandwritingModelState.NEEDS_NETWORK else HandwritingModelState.UNSUPPORTED,
                    activeTag = tags.firstOrNull() ?: "en",
                    message = if (failedTags.isNotEmpty()) {
                        "Offline Word Mode • Connect internet once for Neural AI + हिन्दी"
                    } else {
                        "Offline Word Mode • Basic English recognition active"
                    }
                )
            )
            return
        }

        val tag = tags[index]
        val model = getOrBuildModel(tag)
        if (model == null) {
            tryTagsSequentially(tags, index + 1, activeLanguage, symbolMode, onStatus)
            return
        }

        if (downloadedTags.contains(tag)) {
            onStatus(
                HandwritingModelStatus(
                    state = HandwritingModelState.READY,
                    activeTag = tag,
                    message = readyMessage(tag, activeLanguage, symbolMode)
                )
            )
            return
        }

        val modelManager = getModelManager()
        if (modelManager == null) {
            onStatus(
                HandwritingModelStatus(
                    state = HandwritingModelState.UNSUPPORTED,
                    activeTag = tag,
                    message = "Offline fallback active (write single chars/digits)"
                )
            )
            return
        }

        modelManager.isModelDownloaded(model)
            .addOnSuccessListener { isDownloaded ->
                if (isDownloaded) {
                    downloadedTags.add(tag)
                    failedTags.remove(tag)
                    onStatus(
                        HandwritingModelStatus(
                            state = HandwritingModelState.READY,
                            activeTag = tag,
                            message = readyMessage(tag, activeLanguage, symbolMode)
                        )
                    )
                    notifyPendingListeners()
                } else if (downloadingTags.contains(tag)) {
                    onStatus(
                        HandwritingModelStatus(
                            state = HandwritingModelState.DOWNLOADING,
                            activeTag = tag,
                            message = "Downloading ${languageLabel(activeLanguage, symbolMode)} ($tag)… offline fallback ready"
                        )
                    )
                } else {
                    downloadingTags.add(tag)
                    onStatus(
                        HandwritingModelStatus(
                            state = HandwritingModelState.DOWNLOADING,
                            activeTag = tag,
                            message = "Downloading ${languageLabel(activeLanguage, symbolMode)} ($tag)… offline fallback ready"
                        )
                    )
                    val conditions = DownloadConditions.Builder().build()
                    modelManager.download(model, conditions)
                        .addOnSuccessListener {
                            downloadingTags.remove(tag)
                            downloadedTags.add(tag)
                            failedTags.remove(tag)
                            onStatus(
                                HandwritingModelStatus(
                                    state = HandwritingModelState.READY,
                                    activeTag = tag,
                                    message = readyMessage(tag, activeLanguage, symbolMode)
                                )
                            )
                            notifyPendingListeners()
                        }
                        .addOnFailureListener { err ->
                            Log.w("AIKeyboardHW", "Download failed for $tag: ${err.localizedMessage}")
                            downloadingTags.remove(tag)
                            failedTags.add(tag)
                            tryTagsSequentially(tags, index + 1, activeLanguage, symbolMode, onStatus)
                        }
                }
            }
            .addOnFailureListener { err ->
                Log.w("AIKeyboardHW", "isModelDownloaded failed for $tag: ${err.localizedMessage}")
                tryTagsSequentially(tags, index + 1, activeLanguage, symbolMode, onStatus)
            }
    }

    fun recognize(
        ink: Ink,
        rawStrokes: List<List<PointF>>,
        activeLanguage: String,
        symbolMode: Boolean,
        preContext: String,
        writingWidth: Float,
        writingHeight: Float,
        vocabulary: List<String> = emptyList(),
        onResult: (candidates: List<String>, usedTag: String, isOfflineFallback: Boolean) -> Unit,
        onError: (String) -> Unit
    ) {
        if (ink.strokes.isEmpty()) {
            onResult(emptyList(), "", false)
            return
        }

        val tags = resolveLanguageTags(activeLanguage, symbolMode)
        val readyTag = tags.firstOrNull { downloadedTags.contains(it) && getOrBuildModel(it) != null }
        if (readyTag != null) {
            runRecognitionWithTag(ink, rawStrokes, readyTag, symbolMode, preContext, writingWidth, writingHeight, vocabulary, onResult, onError)
            return
        }

        // Immediate offline multi-char fallback while ML Kit downloads or offline!
        if (activeLanguage != "hi_IN") {
            val localCandidates = LocalStrokeFallbackRecognizer.recognize(rawStrokes, symbolMode, vocabulary)
            if (localCandidates.isNotEmpty()) {
                onResult(localCandidates, "offline", true)
            }
        }

        // Also queue automatic ML Kit re-recognition once the download/check finishes
        pendingDownloadListeners.clear()
        pendingDownloadListeners.add {
            val freshReady = resolveLanguageTags(activeLanguage, symbolMode)
                .firstOrNull { downloadedTags.contains(it) && getOrBuildModel(it) != null }
            if (freshReady != null) {
                runRecognitionWithTag(ink, rawStrokes, freshReady, symbolMode, preContext, writingWidth, writingHeight, vocabulary, onResult, onError)
            }
        }

        ensureModelReady(activeLanguage, symbolMode) { status ->
            if (status.state == HandwritingModelState.READY) {
                runRecognitionWithTag(ink, rawStrokes, status.activeTag, symbolMode, preContext, writingWidth, writingHeight, vocabulary, onResult, onError)
            } else if (activeLanguage == "hi_IN") {
                onError(status.message)
            }
        }
    }

    private fun runRecognitionWithTag(
        ink: Ink,
        rawStrokes: List<List<PointF>>,
        tag: String,
        symbolMode: Boolean,
        preContext: String,
        writingWidth: Float,
        writingHeight: Float,
        vocabulary: List<String>,
        onResult: (candidates: List<String>, usedTag: String, isOfflineFallback: Boolean) -> Unit,
        onError: (String) -> Unit
    ) {
        val model = getOrBuildModel(tag) ?: run {
            onError("Handwriting model unavailable")
            return
        }
        val recognizer = try {
            recognizers.getOrPut(tag) {
                DigitalInkRecognition.getClient(
                    DigitalInkRecognizerOptions.builder(model).build()
                )
            }
        } catch (t: Throwable) {
            Log.e("AIKeyboardHW", "DigitalInkRecognition.getClient failed", t)
            onError(t.localizedMessage ?: "Handwriting recognizer unavailable")
            return
        }

        val recognizeTask = if (writingWidth > 50f && writingHeight > 50f) {
            val ctx = RecognitionContext.builder()
                .setPreContext(preContext.takeLast(20))
                .setWritingArea(WritingArea(writingWidth, writingHeight))
                .build()
            recognizer.recognize(ink, ctx)
        } else {
            recognizer.recognize(ink)
        }

        recognizeTask
            .addOnSuccessListener { result ->
                val raw = result.candidates.mapNotNull { candidate ->
                    val text = candidate.text.trim()
                    if (text.isEmpty()) null else text
                }.distinct()

                val ranked = if (symbolMode) {
                    val numericOrSymbol = raw.filter { item ->
                        item.any { ch -> ch.isDigit() || !ch.isLetterOrDigit() }
                    }
                    val others = raw.filterNot { item -> item in numericOrSymbol }
                    (numericOrSymbol + others).take(6)
                } else {
                    raw.take(6)
                }
                if (ranked.isNotEmpty()) {
                    onResult(ranked, tag, false)
                }
            }
            .addOnFailureListener { err ->
                Log.w("AIKeyboardHW", "recognize failed ($tag): ${err.localizedMessage}")
                val fallback = LocalStrokeFallbackRecognizer.recognize(rawStrokes, symbolMode, vocabulary)
                if (fallback.isNotEmpty()) {
                    onResult(fallback, "offline", true)
                } else {
                    onError(err.localizedMessage ?: "Recognition failed")
                }
            }
    }

    fun close() {
        pendingDownloadListeners.clear()
        for (client in recognizers.values) {
            try {
                client.close()
            } catch (_: Exception) {
            }
        }
        recognizers.clear()
    }

    private fun languageLabel(activeLanguage: String, symbolMode: Boolean): String {
        if (symbolMode) return "123 & Symbols"
        return when (activeLanguage) {
            "hi_IN" -> "Hindi"
            "hinglish" -> "Hinglish"
            else -> "English"
        }
    }

    private fun readyMessage(tag: String, activeLanguage: String, symbolMode: Boolean): String {
        if (symbolMode) return "123 & Symbols Ready • Draw digits or punctuation"
        return when {
            activeLanguage == "hinglish" && tag == "hi-Latn" -> "Hinglish (hi-Latn) Ready • Write naturally"
            activeLanguage == "hinglish" -> "Hinglish (EN) Ready • Smart Hindi suggestions"
            activeLanguage == "hi_IN" -> "हिन्दी Handwriting Ready • देवनागरी में लिखें"
            else -> "English Handwriting Ready • Write letters, words or numbers"
        }
    }
}
