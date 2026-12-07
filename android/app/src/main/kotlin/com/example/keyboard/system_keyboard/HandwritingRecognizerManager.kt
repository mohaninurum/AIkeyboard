package com.example.keyboard.system_keyboard

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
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

class HandwritingRecognizerManager {

    private val remoteModelManager = RemoteModelManager.getInstance()
    private val recognizers = mutableMapOf<String, DigitalInkRecognizer>()
    private val models = mutableMapOf<String, DigitalInkRecognitionModel>()
    private val downloadedTags = mutableSetOf<String>()
    private val downloadingTags = mutableSetOf<String>()
    private val failedTags = mutableSetOf<String>()

    fun resolveLanguageTags(activeLanguage: String, symbolMode: Boolean): List<String> {
        if (symbolMode) {
            return listOf("en-IN", "en")
        }
        return when (activeLanguage) {
            "hi_IN" -> listOf("hi")
            "hinglish" -> listOf("hi-Latn", "en-IN", "en")
            else -> listOf("en-IN", "en")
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
                        "$label handwriting model needs internet once to download (tap Retry)"
                    } else {
                        "$label handwriting model unavailable on this device"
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

        remoteModelManager.isModelDownloaded(model)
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
                } else if (downloadingTags.contains(tag)) {
                    onStatus(
                        HandwritingModelStatus(
                            state = HandwritingModelState.DOWNLOADING,
                            activeTag = tag,
                            message = "Downloading ${languageLabel(activeLanguage, symbolMode)} ($tag) model..."
                        )
                    )
                } else {
                    downloadingTags.add(tag)
                    onStatus(
                        HandwritingModelStatus(
                            state = HandwritingModelState.DOWNLOADING,
                            activeTag = tag,
                            message = "Downloading ${languageLabel(activeLanguage, symbolMode)} ($tag) model..."
                        )
                    )
                    val conditions = DownloadConditions.Builder().build()
                    remoteModelManager.download(model, conditions)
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
                        }
                        .addOnFailureListener {
                            downloadingTags.remove(tag)
                            failedTags.add(tag)
                            tryTagsSequentially(tags, index + 1, activeLanguage, symbolMode, onStatus)
                        }
                }
            }
            .addOnFailureListener {
                tryTagsSequentially(tags, index + 1, activeLanguage, symbolMode, onStatus)
            }
    }

    fun recognize(
        ink: Ink,
        activeLanguage: String,
        symbolMode: Boolean,
        preContext: String,
        writingWidth: Float,
        writingHeight: Float,
        onResult: (candidates: List<String>, usedTag: String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (ink.strokes.isEmpty()) {
            onResult(emptyList(), "")
            return
        }

        val tags = resolveLanguageTags(activeLanguage, symbolMode)
        val readyTag = tags.firstOrNull { downloadedTags.contains(it) && getOrBuildModel(it) != null }
        if (readyTag == null) {
            ensureModelReady(activeLanguage, symbolMode) { status ->
                if (status.state == HandwritingModelState.READY) {
                    runRecognitionWithTag(ink, status.activeTag, symbolMode, preContext, writingWidth, writingHeight, onResult, onError)
                } else {
                    onError(status.message)
                }
            }
            return
        }

        runRecognitionWithTag(ink, readyTag, symbolMode, preContext, writingWidth, writingHeight, onResult, onError)
    }

    private fun runRecognitionWithTag(
        ink: Ink,
        tag: String,
        symbolMode: Boolean,
        preContext: String,
        writingWidth: Float,
        writingHeight: Float,
        onResult: (candidates: List<String>, usedTag: String) -> Unit,
        onError: (String) -> Unit
    ) {
        val model = getOrBuildModel(tag) ?: run {
            onError("Handwriting model unavailable")
            return
        }
        val recognizer = recognizers.getOrPut(tag) {
            DigitalInkRecognition.getClient(
                DigitalInkRecognizerOptions.builder(model).build()
            )
        }
        val context = RecognitionContext.builder()
            .setPreContext(preContext.takeLast(20))
            .setWritingArea(
                WritingArea(
                    writingWidth.coerceAtLeast(100f),
                    writingHeight.coerceAtLeast(100f)
                )
            )
            .build()

        recognizer.recognize(ink, context)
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
                onResult(ranked, tag)
            }
            .addOnFailureListener { err ->
                onError(err.localizedMessage ?: "Recognition failed")
            }
    }

    fun close() {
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
            activeLanguage == "hinglish" -> "Hinglish (EN fallback) Ready • Smart Hindi suggestions"
            activeLanguage == "hi_IN" -> "हिन्दी Handwriting Ready • देवनागरी में लिखें"
            else -> "English Handwriting Ready • Write letters, numbers or symbols"
        }
    }
}
