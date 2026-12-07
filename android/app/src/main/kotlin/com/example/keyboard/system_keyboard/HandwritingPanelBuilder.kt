package com.example.keyboard.system_keyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.google.mlkit.vision.digitalink.recognition.Ink

interface HandwritingHost : KeyboardPanelHost {
    val handwritingManager: HandwritingRecognizerManager
    fun onHandwritingStrokesRecognized(topCandidate: String, allCandidates: List<String>)
    fun onHandwritingFinalize(addSpace: Boolean)
    fun onHandwritingCancelComposing()
    fun getHandwritingPreContext(): String
    fun getHandwritingVocabulary(): List<String>
    fun onHandwritingBackspaceKey()
    fun onHandwritingEnterKey()
    fun showNumberSymbolSuggestions()
}

object HandwritingPanelBuilder {

    class HandwritingPanelState {
        var symbolMode: Boolean = false
        var statusText: String = "Preparing handwriting..."
        var isReady: Boolean = false
        var needsNetwork: Boolean = false
        var hasPendingComposing: Boolean = false
        var activeCanvas: HandwritingCanvasView? = null
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val QUICK_NUM_SYMBOLS = listOf(
        "1", "2", "3", "4", "5", "6", "7", "8", "9", "0",
        "@", "#", "$", "%", "&", "*", "+", "-", "=", "?", "!", ".", ","
    )

    fun buildPanel(
        context: Context,
        host: HandwritingHost,
        state: HandwritingPanelState
    ): View {
        val theme = host.resolvedTheme
        val config = host.keyboardConfig
        val activeLang = config.activeLanguage

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
            setPadding(dp(context, 4), dp(context, 2), dp(context, 4), dp(context, 4))
        }

        // Top canvas box with floating status chip (left) and Undo / Clear / Done pills (right)
        val padFrame = FrameLayout(context).apply {
            background = KeyboardThemeRenderer.createPillDrawable(
                theme.panelSurface,
                theme.borderColor,
                dp(context, 14).toFloat()
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply {
                setMargins(dp(context, 2), dp(context, 2), dp(context, 2), dp(context, 6))
            }
        }

        val statusView = TextView(context).apply {
            text = state.statusText
            textSize = 11f
            setTextColor(if (state.needsNetwork) Color.parseColor("#FBBF24") else theme.mutedText)
            setPadding(dp(context, 10), dp(context, 6), dp(context, 10), dp(context, 4))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.START
            )
        }

        val previewChip = TextView(context).apply {
            text = ""
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(theme.glowColor)
            background = KeyboardThemeRenderer.createPillDrawable(
                theme.chipBg,
                theme.glowColor,
                dp(context, 10).toFloat()
            )
            setPadding(dp(context, 10), dp(context, 3), dp(context, 10), dp(context, 3))
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.START
            ).apply {
                setMargins(dp(context, 10), dp(context, 26), 0, 0)
            }
        }

        val retryBtn = TextView(context).apply {
            text = "↻ Retry Download"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(theme.glowColor)
            background = KeyboardThemeRenderer.createPillDrawable(
                theme.chipBg,
                theme.glowColor,
                dp(context, 10).toFloat()
            )
            setPadding(dp(context, 8), dp(context, 4), dp(context, 8), dp(context, 4))
            visibility = if (state.needsNetwork) View.VISIBLE else View.GONE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.END
            ).apply {
                setMargins(0, 0, dp(context, 8), dp(context, 8))
            }
        }

        var recognizeRunnable: Runnable? = null
        var autoCommitRunnable: Runnable? = null
        var canvasViewRef: HandwritingCanvasView? = null

        fun cancelPendingTimers() {
            recognizeRunnable?.let { mainHandler.removeCallbacks(it) }
            autoCommitRunnable?.let { mainHandler.removeCallbacks(it) }
        }

        fun runRecognitionNow() {
            val canvas = canvasViewRef ?: return
            val ink = canvas.buildInk()
            if (ink.strokes.isEmpty()) {
                previewChip.visibility = View.GONE
                if (state.hasPendingComposing) {
                    state.hasPendingComposing = false
                    host.onHandwritingCancelComposing()
                }
                if (state.symbolMode) {
                    host.showNumberSymbolSuggestions()
                }
                return
            }

            val preContext = host.getHandwritingPreContext()
            val canvasW = if (canvas.width > 0) canvas.width.toFloat() else context.resources.displayMetrics.widthPixels.toFloat()
            val canvasH = if (canvas.height > 0) canvas.height.toFloat() else dp(context, 180).toFloat()
            host.handwritingManager.recognize(
                ink = ink,
                rawStrokes = canvas.getRawStrokes(),
                activeLanguage = config.activeLanguage,
                symbolMode = state.symbolMode,
                preContext = preContext,
                writingWidth = canvasW,
                writingHeight = canvasH,
                vocabulary = host.getHandwritingVocabulary(),
                onResult = { candidates, _, isOfflineFallback ->
                    if (!canvas.hasStrokes()) return@recognize
                    val top = candidates.firstOrNull() ?: return@recognize
                    state.hasPendingComposing = true
                    previewChip.text = if (isOfflineFallback) "✍ $top (offline)" else "✍ $top"
                    previewChip.visibility = View.VISIBLE
                    host.onHandwritingStrokesRecognized(top, candidates)

                    autoCommitRunnable?.let { mainHandler.removeCallbacks(it) }
                    autoCommitRunnable = Runnable {
                        if (state.hasPendingComposing && canvas.hasStrokes()) {
                            state.hasPendingComposing = false
                            previewChip.visibility = View.GONE
                            host.onHandwritingFinalize(addSpace = false)
                            canvas.clearAll()
                        }
                    }
                    mainHandler.postDelayed(autoCommitRunnable!!, 3200L)
                },
                onError = { errMsg ->
                    statusView.text = errMsg
                }
            )
        }

        fun scheduleRecognition() {
            cancelPendingTimers()
            recognizeRunnable = Runnable { runRecognitionNow() }
            mainHandler.postDelayed(recognizeRunnable!!, 500L)
        }

        fun undoLastStroke() {
            val canvas = canvasViewRef ?: return
            cancelPendingTimers()
            if (!canvas.undoLastStroke()) return
            if (canvas.hasStrokes()) {
                runRecognitionNow()
            } else {
                previewChip.visibility = View.GONE
                state.hasPendingComposing = false
                host.onHandwritingCancelComposing()
                if (state.symbolMode) {
                    host.showNumberSymbolSuggestions()
                }
            }
        }

        fun clearCanvasAndComposing() {
            val canvas = canvasViewRef ?: return
            cancelPendingTimers()
            canvas.clearAll()
            previewChip.visibility = View.GONE
            if (state.hasPendingComposing) {
                state.hasPendingComposing = false
                host.onHandwritingCancelComposing()
            }
            if (state.symbolMode) {
                host.showNumberSymbolSuggestions()
            }
        }

        fun commitAndClearCanvas(addSpace: Boolean) {
            val canvas = canvasViewRef
            cancelPendingTimers()
            previewChip.visibility = View.GONE
            if (state.hasPendingComposing) {
                state.hasPendingComposing = false
                host.onHandwritingFinalize(addSpace = addSpace)
            } else if (addSpace) {
                host.insertTextToEditor(" ")
            }
            canvas?.clearAll()
        }

        val canvasView = HandwritingCanvasView(
            context = context,
            strokeColor = if (theme.isLight) Color.parseColor("#0F172A") else theme.glowColor,
            guideColor = theme.borderColor,
            hintColor = theme.mutedText,
            hintText = when {
                state.symbolMode -> "✍ Write numbers (123) or symbols (@#\$?!+)"
                activeLang == "hi_IN" -> "✍ यहाँ हिन्दी लिखें (उँगली या स्टाइलस से)"
                activeLang == "hinglish" -> "✍ Write Hinglish / English (e.g. kaise ho)"
                else -> "✍ Write with finger or stylus here"
            },
            onStrokeStarted = {
                cancelPendingTimers()
            },
            onStrokeCompleted = {
                scheduleRecognition()
            }
        ).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        canvasViewRef = canvasView
        state.activeCanvas = canvasView

        padFrame.addView(canvasView)
        padFrame.addView(statusView)
        padFrame.addView(previewChip)
        padFrame.addView(retryBtn)

        // Floating top-right action bar: Undo | Clear | Commit
        val actionRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END
            ).apply {
                setMargins(0, dp(context, 6), dp(context, 6), 0)
            }
        }

        fun makeActionPill(label: String, highlight: Boolean = false, onClick: () -> Unit): TextView {
            return TextView(context).apply {
                text = label
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (highlight) theme.glowColor else theme.keyText)
                background = KeyboardThemeRenderer.createPillDrawable(
                    if (highlight) theme.chipBg else theme.keyBg,
                    if (highlight) theme.glowColor else theme.borderColor,
                    dp(context, 12).toFloat()
                )
                setPadding(dp(context, 10), dp(context, 5), dp(context, 10), dp(context, 5))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(dp(context, 4), 0, 0, 0)
                }
                setOnClickListener {
                    host.performTapFeedback(it)
                    onClick()
                }
            }
        }

        actionRow.addView(makeActionPill("↶ Undo") { undoLastStroke() })
        actionRow.addView(makeActionPill("Clear") { clearCanvasAndComposing() })
        actionRow.addView(makeActionPill("✓", highlight = true) { commitAndClearCanvas(addSpace = false) })
        padFrame.addView(actionRow)

        retryBtn.setOnClickListener {
            host.performTapFeedback(it)
            retryBtn.visibility = View.GONE
            statusView.text = "Retrying model download..."
            host.handwritingManager.ensureModelReady(config.activeLanguage, state.symbolMode, forceRetry = true) { st ->
                state.statusText = st.message
                state.isReady = st.state == HandwritingModelState.READY
                state.needsNetwork = st.state == HandwritingModelState.NEEDS_NETWORK
                statusView.text = st.message
                statusView.setTextColor(if (state.needsNetwork) Color.parseColor("#FBBF24") else theme.mutedText)
                retryBtn.visibility = if (state.needsNetwork) View.VISIBLE else View.GONE
            }
        }

        host.handwritingManager.ensureModelReady(config.activeLanguage, state.symbolMode) { st ->
            state.statusText = st.message
            state.isReady = st.state == HandwritingModelState.READY
            state.needsNetwork = st.state == HandwritingModelState.NEEDS_NETWORK
            statusView.text = st.message
            statusView.setTextColor(if (state.needsNetwork) Color.parseColor("#FBBF24") else theme.mutedText)
            retryBtn.visibility = if (state.needsNetwork) View.VISIBLE else View.GONE
        }

        root.addView(padFrame)

        // Bottom control row matching Gboard-style handwriting controls
        val bottomRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(context, 46)
            )
        }

        fun makeBottomBtn(
            label: String,
            weight: Float,
            isSpecial: Boolean,
            accent: Boolean = false
        ): Button {
            return Button(context).apply {
                text = label
                textSize = if (label.length > 4) 13.5f else 15.5f
                typeface = KeyboardThemeRenderer.resolveTypeface(config.fontStyle)
                setTextColor(if (accent) theme.glowColor else theme.keyText)
                background = KeyboardThemeRenderer.createKeyDrawable(
                    context.resources.displayMetrics.density,
                    config,
                    theme,
                    isPressed = accent,
                    isSpecialKey = isSpecial
                )
                stateListAnimator = null
                isAllCaps = false
                setPadding(dp(context, 4), 0, dp(context, 4), 0)
                minWidth = 0
                minimumWidth = 0
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, weight).apply {
                    setMargins(dp(context, 2), dp(context, 1), dp(context, 2), dp(context, 1))
                }
            }
        }

        val symBtn = makeBottomBtn(
            if (state.symbolMode) "ABC" else "?123",
            weight = 1.25f,
            isSpecial = true,
            accent = state.symbolMode
        ).apply {
            setOnClickListener {
                host.performTapFeedback(it)
                if (state.hasPendingComposing) {
                    commitAndClearCanvas(addSpace = false)
                }
                state.symbolMode = !state.symbolMode
                if (state.symbolMode) {
                    host.showNumberSymbolSuggestions()
                }
                host.rebuildUi()
            }
        }

        val kbdBtn = makeBottomBtn("⌨", weight = 1.0f, isSpecial = true).apply {
            setOnClickListener {
                host.performTapFeedback(it)
                if (state.hasPendingComposing) {
                    state.hasPendingComposing = false
                    host.onHandwritingFinalize(addSpace = false)
                }
                cancelPendingTimers()
                host.switchPanel(KeyboardPanelMode.ALPHA)
            }
        }

        val langBtn = makeBottomBtn("🌐", weight = 1.0f, isSpecial = true).apply {
            setOnClickListener {
                host.performTapFeedback(it)
                if (state.hasPendingComposing) {
                    commitAndClearCanvas(addSpace = false)
                }
                state.symbolMode = false
                host.cycleLanguage()
            }
        }

        val spaceLabel = when {
            state.symbolMode -> "123 & Symbols ✍"
            activeLang == "hi_IN" -> "हिन्दी ✍"
            activeLang == "hinglish" -> "Hinglish ✍"
            else -> "English ✍"
        }
        val spaceBtn = makeBottomBtn(spaceLabel, weight = 3.1f, isSpecial = false).apply {
            setOnClickListener {
                host.performTapFeedback(it)
                commitAndClearCanvas(addSpace = true)
            }
        }

        var eraseRepeatRunnable: Runnable? = null
        val eraseBtn = makeBottomBtn("⌫", weight = 1.15f, isSpecial = true).apply {
            setOnTouchListener { v, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        host.performTapFeedback(v)
                        val canvas = canvasViewRef
                        if (canvas != null && canvas.hasStrokes()) {
                            undoLastStroke()
                        } else {
                            host.onHandwritingBackspaceKey()
                            eraseRepeatRunnable = object : Runnable {
                                override fun run() {
                                    host.onHandwritingBackspaceKey()
                                    mainHandler.postDelayed(this, 60L)
                                }
                            }
                            mainHandler.postDelayed(eraseRepeatRunnable!!, 380L)
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        eraseRepeatRunnable?.let { mainHandler.removeCallbacks(it) }
                        eraseRepeatRunnable = null
                    }
                }
                true
            }
        }

        val enterBtn = makeBottomBtn("↵", weight = 1.25f, isSpecial = true, accent = true).apply {
            setOnClickListener {
                host.performTapFeedback(it)
                cancelPendingTimers()
                if (state.hasPendingComposing) {
                    state.hasPendingComposing = false
                    host.onHandwritingFinalize(addSpace = false)
                }
                canvasViewRef?.clearAll()
                host.onHandwritingEnterKey()
            }
        }

        bottomRow.addView(symBtn)
        bottomRow.addView(kbdBtn)
        bottomRow.addView(langBtn)
        bottomRow.addView(spaceBtn)
        bottomRow.addView(eraseBtn)
        bottomRow.addView(enterBtn)
        root.addView(bottomRow)

        if (state.symbolMode) {
            host.showNumberSymbolSuggestions()
        }

        return root
    }

    fun quickNumberSymbols(): List<String> = QUICK_NUM_SYMBOLS

    private fun dp(context: Context, value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }
}

class HandwritingCanvasView(
    context: Context,
    private val strokeColor: Int,
    guideColor: Int,
    private val hintColor: Int,
    private val hintText: String,
    private val onStrokeStarted: () -> Unit,
    private val onStrokeCompleted: () -> Unit
) : View(context) {

    private data class StrokeRecord(
        val path: Path,
        val mlKitStroke: Ink.Stroke,
        val rawPoints: List<PointF>,
        val isStylus: Boolean
    )

    private val strokes = mutableListOf<StrokeRecord>()
    private var activePath: Path? = null
    private var activeStrokeBuilder: Ink.Stroke.Builder? = null
    private var activeRawPoints: MutableList<PointF>? = null
    private var activeIsStylus = false
    private var lastX = 0f
    private var lastY = 0f

    private val density = resources.displayMetrics.density
    private val fingerStrokePx = 4.2f * density
    private val stylusStrokePx = 3.0f * density

    private val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = strokeColor
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = strokeColor
        alpha = 65
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = guideColor
        alpha = 130
        style = Paint.Style.STROKE
        strokeWidth = 1.3f * density
        pathEffect = DashPathEffect(floatArrayOf(10f * density, 8f * density), 0f)
    }

    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = hintColor
        alpha = 160
        textSize = 13.5f * resources.displayMetrics.scaledDensity
        textAlign = Paint.Align.CENTER
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        val t = System.currentTimeMillis()

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                onStrokeStarted()
                activeIsStylus = event.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS
                activePath = Path().apply { moveTo(x, y) }
                activeStrokeBuilder = Ink.Stroke.builder().apply {
                    addPoint(Ink.Point.create(x, y, t))
                }
                activeRawPoints = mutableListOf(PointF(x, y))
                lastX = x
                lastY = y
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val path = activePath ?: return true
                val builder = activeStrokeBuilder ?: return true
                val midX = (lastX + x) * 0.5f
                val midY = (lastY + y) * 0.5f
                path.quadTo(lastX, lastY, midX, midY)
                builder.addPoint(Ink.Point.create(x, y, t))
                activeRawPoints?.add(PointF(x, y))
                lastX = x
                lastY = y
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val path = activePath
                val builder = activeStrokeBuilder
                val pts = activeRawPoints
                if (path != null && builder != null && pts != null) {
                    path.lineTo(x, y)
                    builder.addPoint(Ink.Point.create(x, y, t))
                    pts.add(PointF(x, y))
                    strokes.add(StrokeRecord(path, builder.build(), pts, activeIsStylus))
                }
                activePath = null
                activeStrokeBuilder = null
                activeRawPoints = null
                invalidate()
                if (event.actionMasked == MotionEvent.ACTION_UP) {
                    onStrokeCompleted()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return

        // Writing baseline guide at ~72% height
        val guideY = height * 0.72f
        val pad = 16f * density
        canvas.drawLine(pad, guideY, width - pad, guideY, guidePaint)

        if (strokes.isEmpty() && activePath == null) {
            canvas.drawText(hintText, width * 0.5f, height * 0.52f, hintPaint)
        }

        for (record in strokes) {
            val baseW = if (record.isStylus) stylusStrokePx else fingerStrokePx
            glowPaint.strokeWidth = baseW * 2.4f
            inkPaint.strokeWidth = baseW
            canvas.drawPath(record.path, glowPaint)
            canvas.drawPath(record.path, inkPaint)
        }

        activePath?.let { path ->
            val baseW = if (activeIsStylus) stylusStrokePx else fingerStrokePx
            glowPaint.strokeWidth = baseW * 2.4f
            inkPaint.strokeWidth = baseW
            canvas.drawPath(path, glowPaint)
            canvas.drawPath(path, inkPaint)
        }
    }

    fun hasStrokes(): Boolean = strokes.isNotEmpty()

    fun undoLastStroke(): Boolean {
        if (strokes.isEmpty()) return false
        strokes.removeAt(strokes.lastIndex)
        invalidate()
        return true
    }

    fun clearAll() {
        strokes.clear()
        activePath = null
        activeStrokeBuilder = null
        activeRawPoints = null
        invalidate()
    }

    fun getRawStrokes(): List<List<PointF>> = strokes.map { it.rawPoints }

    fun buildInk(): Ink {
        val builder = Ink.builder()
        for (record in strokes) {
            builder.addStroke(record.mlKitStroke)
        }
        return builder.build()
    }
}
