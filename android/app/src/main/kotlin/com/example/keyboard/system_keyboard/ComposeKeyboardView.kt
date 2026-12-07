package com.example.keyboard.system_keyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.animation.AccelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.hypot

class ComposeKeyboardView(
    context: Context,
    private val keyPressListener: (String) -> Unit
) : FrameLayout(context), KeyboardPanelHost {

    override val prefs = KeyboardPreferences(context)
    override val gifRepository = GifRepository(context, prefs)
    override val aiEngine = AiKeyboardEngine(prefs)

    private var config: KeyboardConfig = prefs.getConfig()
    private var theme: ResolvedTheme = KeyboardThemeRenderer.resolve(config)

    override val resolvedTheme: ResolvedTheme get() = theme
    override val keyboardConfig: KeyboardConfig get() = config
    override val currentEditorInfo: EditorInfo?
        get() = (context as? KeyboardService)?.currentInputEditorInfo

    private val rootColumn = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
    }

    private val swipeOverlay = SwipeOverlayView(context).apply {
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
    }

    private val buttons = mutableListOf<Button>()
    private val alphaKeyBounds = mutableMapOf<String, RectF>()
    private var keysContainer: LinearLayout? = null

    private val repeatHandler = Handler(Looper.getMainLooper())
    private var deleteRunnable: Runnable? = null

    private var isSymbolMode = false
    private var symbolPage = 0
    private var isCaps = false
    private var currentPanel = KeyboardPanelMode.ALPHA

    private var topContainer: FrameLayout? = null
    private var toolbarLayoutContainer: LinearLayout? = null
    private var suggestionScroll: HorizontalScrollView? = null
    private var suggestionContainer: LinearLayout? = null

    // Internal search state (lets user type into Emoji / GIF / AI search using the keyboard itself)
    private var internalSearchActive = false
    private var internalSearchPlaceholder = ""
    private var internalSearchQuery = ""
    private var internalSearchCallback: ((String) -> Unit)? = null
    private var returnPanelAfterSearch: KeyboardPanelMode = KeyboardPanelMode.ALPHA

    // Panel states preserved across switches
    private val aiState = PanelBuilders.AiPanelState()
    private val emojiState = PanelBuilders.EmojiPanelState()
    private val gifState = PanelBuilders.GifPanelState()
    private val clipboardState = PanelBuilders.ClipboardPanelState()
    private val funState = PanelBuilders.FunPanelState()

    private var soundPool: SoundPool? = null
    private val soundMap = mutableMapOf<String, Int>()
    private var keyPreviewPopup: PopupWindow? = null
    private var keyPreviewText: TextView? = null
    private var bottomInsetPx = 0

    // Swipe typing gesture tracking
    private val swipePoints = mutableListOf<PointF>()
    private var isSwipeGesture = false
    private var downX = 0f
    private var downY = 0f

    private val numberRow = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
    private val hindiNumberRow = listOf("१", "२", "३", "४", "५", "६", "७", "८", "९", "०")
    private val hindiMatraStrip = listOf(
        "ा", "ि", "ी", "ु", "ू", "ृ", "ॄ", "े", "ै", "ो", "ौ", "ॉ", "ॅ",
        "ं", "ँ", "ः", "्", "र्", "्र", "़", "ऽ", "।", "॥", "य़"
    )
    private val hindiConsonantRows = listOf(
        listOf("क", "ख", "ग", "घ", "च", "छ", "ज", "झ", "ट", "ठ", "ड"),
        listOf("ढ", "ण", "त", "थ", "द", "ध", "न", "प", "फ", "ब", "भ"),
        listOf("⇧", "म", "य", "र", "ल", "व", "श", "ष", "स", "ह", "⌫")
    )
    private val hindiVowelRows = listOf(
        listOf("अ", "आ", "इ", "ई", "उ", "ऊ", "ऋ", "ॠ", "ए", "ऐ", "ओ"),
        listOf("औ", "अं", "अः", "ऑ", "ऍ", "क्ष", "त्र", "ज्ञ", "श्र", "ड़", "ढ़"),
        listOf("⇧", "ङ", "ञ", "क़", "ख़", "ग़", "ज़", "फ़", "ॐ", "।", "⌫")
    )
    private val alphaRows = listOf(
        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
        listOf("⇧", "z", "x", "c", "v", "b", "n", "m", "⌫")
    )
    private val symbolRowsPage1 = listOf(
        listOf("+", "-", "×", "÷", "=", "/", "_", "€", "£", "₹"),
        listOf("!", "@", "#", "$", "%", "^", "&", "*", "("),
        listOf("=\\<", ")", "'", "\"", ":", ";", ",", "?", "⌫")
    )
    private val symbolRowsPage2 = listOf(
        listOf("~", "`", "|", "•", "√", "π", "÷", "×", "{", "}"),
        listOf("©", "®", "™", "✓", "[", "]", "<", ">", "\\"),
        listOf("!#1", "°", "§", "¶", "∆", "—", "…", "¡", "⌫")
    )

    init {
        addView(rootColumn)
        addView(swipeOverlay)
        initSoundPool()
        applyPadding()

        setOnApplyWindowInsetsListener { _, insets ->
            bottomInsetPx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.navigationBars() or WindowInsets.Type.systemBars()).bottom
            } else {
                @Suppress("DEPRECATION")
                insets.systemWindowInsetBottom
            }
            applyPadding()
            requestLayout()
            insets
        }
        buildLayout()
    }

    private fun applyPadding() {
        val padH = dp(4)
        val padTop = dp(4)
        val padBot = dp(4) + bottomInsetPx
        rootColumn.setPadding(padH, padTop, padH, padBot)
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
            soundMap["default"] = pool.load(context, R.raw.click, 1)
            soundMap["mechanical"] = pool.load(context, R.raw.mechanical, 1)
            soundMap["typewriter"] = pool.load(context, R.raw.typewriter, 1)
            soundMap["water_drop"] = pool.load(context, R.raw.water, 1)
            soundMap["wood"] = pool.load(context, R.raw.wood, 1)
        }
    }

    private fun isHindiLayout(): Boolean {
        return config.activeLanguage == "hi_IN" && !isSymbolMode && !internalSearchActive
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val baseHeight = config.keyboardHeightDp.coerceIn(260f, 410f)
        val desiredHeightDp = when {
            currentPanel != KeyboardPanelMode.ALPHA || internalSearchActive -> (baseHeight + 36f).coerceIn(310f, 440f)
            isHindiLayout() -> (baseHeight + 28f).coerceIn(300f, 440f)
            else -> baseHeight
        }
        val heightPx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            desiredHeightDp,
            resources.displayMetrics
        ).toInt()
        val customHeightMeasureSpec = MeasureSpec.makeMeasureSpec(heightPx + bottomInsetPx, MeasureSpec.EXACTLY)
        super.onMeasure(widthMeasureSpec, customHeightMeasureSpec)
    }

    fun setAutoCaps(caps: Boolean) {
        if (!config.autoCapsEnabled || isHindiLayout()) return
        if (isCaps != caps && currentPanel == KeyboardPanelMode.ALPHA && !isSymbolMode) {
            isCaps = caps
            updateCapsUI()
        }
    }

    private fun updateCapsUI() {
        val hindi = isHindiLayout()
        for (btn in buttons) {
            val text = btn.text.toString()
            if (!hindi && text.length == 1 && text[0].isLetter() && text != "⇧" && text != "⌫") {
                btn.text = if (isCaps) text.uppercase() else text.lowercase()
            } else if (text == "⇧") {
                btn.setTextColor(if (isCaps) theme.glowColor else theme.keyText)
            }
        }
    }

    fun updateSuggestions(words: List<String>) {
        updateRichSuggestions(SuggestionResult(words = words))
    }

    fun updateRichSuggestions(result: SuggestionResult, conversationGifs: List<GifItem> = emptyList()) {
        if (internalSearchActive || currentPanel != KeyboardPanelMode.ALPHA) return

        val hasContent = result.words.isNotEmpty() || result.emojis.isNotEmpty() || conversationGifs.isNotEmpty()
        if (!hasContent) {
            suggestionScroll?.visibility = GONE
            toolbarLayoutContainer?.visibility = VISIBLE
            return
        }

        toolbarLayoutContainer?.visibility = GONE
        suggestionScroll?.visibility = VISIBLE
        suggestionContainer?.removeAllViews()

        // Back-to-toolbar quick button
        val backChip = TextView(context).apply {
            text = "⋮"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(theme.mutedText)
            setPadding(dp(10), 0, dp(10), 0)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT)
            setOnClickListener {
                suggestionScroll?.visibility = GONE
                toolbarLayoutContainer?.visibility = VISIBLE
            }
        }
        suggestionContainer?.addView(backChip)

        // Subtle auto-detected language badge
        if (result.detectedLanguage != null) {
            val tag = when (result.detectedLanguage) {
                "hinglish" -> "HING"
                "hi_IN" -> "HI"
                "es_ES" -> "ES"
                "fr_FR" -> "FR"
                else -> "EN"
            }
            val langChip = TextView(context).apply {
                text = tag
                textSize = 10f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(theme.glowColor)
                background = KeyboardThemeRenderer.createPillDrawable(theme.chipBg, theme.borderColor, dp(10).toFloat())
                setPadding(dp(6), dp(2), dp(6), dp(2))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    setMargins(dp(2), 0, dp(4), 0)
                }
            }
            suggestionContainer?.addView(langChip)
        }

        // Word suggestions
        for ((index, word) in result.words.withIndex()) {
            val isAuto = index == 0 && result.autoCorrectReplacement != null && word.equals(result.autoCorrectReplacement, ignoreCase = true)
            val btn = Button(context).apply {
                text = if (isAuto) "✓ $word" else word
                textSize = 14.5f
                typeface = if (isAuto) Typeface.DEFAULT_BOLD else KeyboardThemeRenderer.resolveTypeface(config.fontStyle)
                setTextColor(if (isAuto) theme.glowColor else theme.keyText)
                background = if (isAuto) {
                    KeyboardThemeRenderer.createPillDrawable(theme.chipBg, theme.glowColor, dp(14).toFloat())
                } else {
                    ColorDrawable(Color.TRANSPARENT)
                }
                setPadding(dp(12), 0, dp(12), 0)
                minWidth = 0
                minimumWidth = 0
                isAllCaps = false
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT).apply {
                    if (isAuto) setMargins(dp(2), dp(4), dp(2), dp(4))
                }
                setOnClickListener {
                    performTapFeedback(it)
                    (context as? KeyboardService)?.commitSuggestion(word)
                }
            }
            suggestionContainer?.addView(btn)

            val sep = View(context).apply {
                layoutParams = LinearLayout.LayoutParams(2, LinearLayout.LayoutParams.MATCH_PARENT).apply {
                    setMargins(dp(4), dp(10), dp(4), dp(10))
                }
                setBackgroundColor(theme.borderColor)
            }
            suggestionContainer?.addView(sep)
        }

        // Predicted Emojis
        for (emoji in result.emojis) {
            val eBtn = TextView(context).apply {
                text = emoji
                textSize = 20f
                gravity = Gravity.CENTER
                setPadding(dp(8), 0, dp(8), 0)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT)
                setOnClickListener {
                    performTapFeedback(it)
                    prefs.recordEmojiUse(emoji)
                    insertTextToEditor(emoji)
                }
            }
            suggestionContainer?.addView(eBtn)
        }

        // Conversation GIF suggestion chip
        if (conversationGifs.isNotEmpty()) {
            val gifChip = TextView(context).apply {
                text = "🎬 GIF"
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(theme.glowColor)
                background = KeyboardThemeRenderer.createPillDrawable(theme.chipBg, theme.glowColor, dp(14).toFloat())
                setPadding(dp(10), dp(2), dp(10), dp(2))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT).apply {
                    setMargins(dp(6), dp(4), dp(4), dp(4))
                }
                setOnClickListener {
                    performTapFeedback(it)
                    gifState.items = conversationGifs
                    gifState.loadedKey = "conv"
                    gifState.searchQuery = ""
                    currentPanel = KeyboardPanelMode.GIF
                    buildLayout()
                }
            }
            suggestionContainer?.addView(gifChip)
        }
    }

    fun updateTheme() {
        config = prefs.getConfig()
        theme = KeyboardThemeRenderer.resolve(config)
        background = KeyboardThemeRenderer.buildKeyboardBackground(context, config, theme)
        swipeOverlay.setGlowColor(theme.glowColor)

        val density = resources.displayMetrics.density
        for (btn in buttons) {
            val txt = btn.text.toString()
            val special = isSpecialKeyLabel(txt)
            btn.background = KeyboardThemeRenderer.createKeyDrawable(density, config, theme, isPressed = false, isSpecialKey = special)
            btn.setTextColor(theme.keyText)
            btn.typeface = KeyboardThemeRenderer.resolveTypeface(config.fontStyle)
        }
        updateCapsUI()
    }

    private fun buildLayout() {
        config = prefs.getConfig()
        theme = KeyboardThemeRenderer.resolve(config)
        background = KeyboardThemeRenderer.buildKeyboardBackground(context, config, theme)
        swipeOverlay.setGlowColor(theme.glowColor)

        rootColumn.removeAllViews()
        buttons.clear()
        alphaKeyBounds.clear()

        // --- TOP BAR (Toolbar + Suggestions or Internal Search Bar) ---
        if (internalSearchActive) {
            rootColumn.addView(buildInternalSearchBar())
            buildAlphaKeys(rootColumn)
            updateTheme()
            return
        }

        topContainer = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.85f).apply {
                setMargins(0, dp(2), 0, dp(6))
            }
        }

        toolbarLayoutContainer = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }

        suggestionScroll = HorizontalScrollView(context).apply {
            layoutParams = FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
            isHorizontalScrollBarEnabled = false
            visibility = GONE
        }
        suggestionContainer = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT)
        }
        suggestionScroll?.addView(suggestionContainer)

        topContainer?.addView(toolbarLayoutContainer)
        topContainer?.addView(suggestionScroll)
        rootColumn.addView(topContainer)

        val toolbarEntries = listOf(
            "⌨" to KeyboardPanelMode.ALPHA,
            "✨" to KeyboardPanelMode.AI,
            "🙂" to KeyboardPanelMode.EMOJI,
            "GIF" to KeyboardPanelMode.GIF,
            "🎭" to KeyboardPanelMode.STICKERS,
            "📋" to KeyboardPanelMode.CLIPBOARD,
            "💬" to KeyboardPanelMode.FUN,
            "🎨" to KeyboardPanelMode.QUICK_SETTINGS
        )

        for ((icon, mode) in toolbarEntries) {
            val active = currentPanel == mode
            val btn = Button(context).apply {
                text = icon
                textSize = if (icon == "GIF") 13f else 17f
                typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (active) theme.glowColor else theme.mutedText)
                background = if (active) {
                    KeyboardThemeRenderer.createPillDrawable(theme.chipBg, theme.glowColor, dp(16).toFloat())
                } else {
                    ColorDrawable(Color.TRANSPARENT)
                }
                stateListAnimator = null
                setPadding(0, 0, 0, 0)
                minWidth = 0
                minimumWidth = 0
                isAllCaps = false
                layoutParams = LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
                setOnClickListener {
                    performTapFeedback(it)
                    if (mode == KeyboardPanelMode.AI && currentPanel != KeyboardPanelMode.AI) {
                        currentPanel = mode
                        PanelBuilders.triggerAiRun(context, this@ComposeKeyboardView, aiState)
                    } else {
                        currentPanel = mode
                        buildLayout()
                    }
                }
            }
            toolbarLayoutContainer?.addView(btn)
        }

        // Privacy Shield badge when Incognito or Sensitive field
        val isSensitive = PrivacyGuard.isPasswordOrSensitiveField(currentEditorInfo)
        if (config.incognitoMode || isSensitive) {
            val shield = TextView(context).apply {
                text = if (isSensitive) "🔒" else "🕵"
                textSize = 14f
                gravity = Gravity.CENTER
                setPadding(dp(4), 0, dp(4), 0)
                setOnClickListener {
                    android.widget.Toast.makeText(
                        context,
                        if (isSensitive) "Privacy Shield: Password/payment field protected" else "Incognito Mode active",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            }
            toolbarLayoutContainer?.addView(shield)
        }

        when (currentPanel) {
            KeyboardPanelMode.ALPHA -> buildAlphaKeys(rootColumn)
            KeyboardPanelMode.AI -> rootColumn.addView(PanelBuilders.buildAiPanel(context, this, aiState))
            KeyboardPanelMode.EMOJI -> rootColumn.addView(PanelBuilders.buildEmojiPanel(context, this, emojiState))
            KeyboardPanelMode.GIF -> rootColumn.addView(PanelBuilders.buildGifPanel(context, this, gifState, isStickerMode = false))
            KeyboardPanelMode.STICKERS -> rootColumn.addView(PanelBuilders.buildGifPanel(context, this, gifState, isStickerMode = true))
            KeyboardPanelMode.CLIPBOARD -> rootColumn.addView(PanelBuilders.buildClipboardPanel(context, this, clipboardState))
            KeyboardPanelMode.FUN -> rootColumn.addView(PanelBuilders.buildFunPanel(context, this, funState))
            KeyboardPanelMode.QUICK_SETTINGS -> rootColumn.addView(PanelBuilders.buildQuickSettingsPanel(context, this))
        }

        updateTheme()
    }

    private fun buildInternalSearchBar(): View {
        val bar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = KeyboardThemeRenderer.createPillDrawable(theme.panelSurface, theme.glowColor, dp(12).toFloat())
            setPadding(dp(10), dp(4), dp(8), dp(4))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42)).apply {
                setMargins(dp(4), dp(2), dp(4), dp(6))
            }
        }
        val queryView = TextView(context).apply {
            text = if (internalSearchQuery.isEmpty()) internalSearchPlaceholder else internalSearchQuery
            textSize = 14f
            setTextColor(if (internalSearchQuery.isEmpty()) theme.mutedText else theme.keyText)
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val doneBtn = TextView(context).apply {
            text = "Done ✓"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(theme.glowColor)
            setPadding(dp(10), dp(4), dp(6), dp(4))
            setOnClickListener {
                closeInternalSearch()
            }
        }
        bar.addView(queryView)
        bar.addView(doneBtn)
        return bar
    }

    private fun buildAlphaKeys(parent: LinearLayout) {
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 5.2f)
        }
        keysContainer = container

        val keys = mutableListOf<List<String>>()
        val hindiActive = isHindiLayout()
        if (config.showNumberRow) {
            keys.add(if (hindiActive && isCaps) hindiNumberRow else numberRow)
        }
        if (hindiActive) {
            // Dedicated always-accessible Matra & modifier strip
            val matraScroll = HorizontalScrollView(context).apply {
                isHorizontalScrollBarEnabled = false
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.85f).apply {
                    setMargins(0, dp(1), 0, dp(3))
                }
            }
            val matraRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val density = resources.displayMetrics.density
            for (matra in hindiMatraStrip) {
                val mBtn = Button(context).apply {
                    text = matra
                    isAllCaps = false
                    setTextColor(theme.glowColor)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                    typeface = Typeface.DEFAULT_BOLD
                    background = KeyboardThemeRenderer.createKeyDrawable(density, config, theme, isPressed = false, isSpecialKey = true)
                    stateListAnimator = null
                    setPadding(0, 0, 0, 0)
                    minWidth = 0
                    minimumWidth = 0
                    minHeight = 0
                    minimumHeight = 0
                    layoutParams = LinearLayout.LayoutParams(dp(34), LinearLayout.LayoutParams.MATCH_PARENT).apply {
                        setMargins(dp(2), 0, dp(2), 0)
                    }
                    setOnTouchListener { v, event ->
                        val b = v as Button
                        when (event.action) {
                            MotionEvent.ACTION_DOWN -> {
                                performTapFeedback(b)
                                b.background = KeyboardThemeRenderer.createKeyDrawable(density, config, theme, isPressed = true, isSpecialKey = true)
                                showKeyPreview(b)
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                b.background = KeyboardThemeRenderer.createKeyDrawable(density, config, theme, isPressed = false, isSpecialKey = true)
                                hideKeyPreview()
                                if (event.action == MotionEvent.ACTION_UP) {
                                    keyPressListener(matra)
                                }
                            }
                        }
                        true
                    }
                }
                matraRow.addView(mBtn)
            }
            matraScroll.addView(matraRow)
            container.addView(matraScroll)
        }

        if (isSymbolMode) {
            keys.addAll(if (symbolPage == 0) symbolRowsPage1 else symbolRowsPage2)
        } else if (hindiActive) {
            keys.addAll(if (isCaps) hindiVowelRows else hindiConsonantRows)
        } else {
            val processedAlpha = alphaRows.map { row ->
                row.map { key ->
                    if (key.length == 1 && isCaps) key.uppercase() else key
                }
            }
            keys.addAll(processedAlpha)
        }

        val spaceLabel = if (internalSearchActive) "Search Space" else languageLabel(config.activeLanguage)
        val bottomRow = listOf(
            if (isSymbolMode) "abc" else "!#1",
            "🌐",
            ",",
            spaceLabel,
            if (hindiActive) "।" else ".",
            "﹀",
            if (internalSearchActive) "🔍" else "↵"
        )
        keys.add(bottomRow)

        val spacingPx = dp(config.keySpacingDp.toInt().coerceIn(1, 6))
        val density = resources.displayMetrics.density

        for (row in keys) {
            val rowLayout = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                    setMargins(0, dp(2), 0, dp(2))
                }
            }

            for (key in row) {
                val special = isSpecialKeyLabel(key)
                val displayText = if (hindiActive && key == "⇧") (if (isCaps) "व्यं" else "स्वर") else key
                val button = Button(context).apply {
                    text = displayText
                    isAllCaps = false
                    setTextColor(if (hindiActive && key == "⇧" && isCaps) theme.glowColor else theme.keyText)
                    typeface = KeyboardThemeRenderer.resolveTypeface(config.fontStyle)
                    background = KeyboardThemeRenderer.createKeyDrawable(density, config, theme, isPressed = false, isSpecialKey = special)

                    val baseSp = config.keyTextSizeSp.coerceIn(14f, 24f)
                    when {
                        key == "⇧" && hindiActive -> setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        key.length > 2 && !hindiActive -> setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        key == "!#1" || key == "abc" || key == "=\\<" || key == "Search Space" || key == spaceLabel -> setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                        key == "⇧" -> setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                        hindiActive -> setTextSize(TypedValue.COMPLEX_UNIT_SP, (baseSp - 1.5f).coerceIn(13.5f, 20f))
                        else -> setTextSize(TypedValue.COMPLEX_UNIT_SP, baseSp)
                    }

                    val weight = when (key.lowercase()) {
                        spaceLabel.lowercase(), "space" -> 4.0f
                        "↵", "🔍", "⇧", "⌫", "!#1", "abc", "=\\<" -> 1.5f
                        "🌐", "﹀" -> 1.0f
                        else -> 1f
                    }

                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, weight).apply {
                        setMargins(spacingPx, 0, spacingPx, 0)
                    }
                    stateListAnimator = null
                    setPadding(0, 0, 0, 0)
                    minWidth = 0
                    minimumWidth = 0
                    minHeight = 0
                    minimumHeight = 0

                    setOnTouchListener { v, event ->
                        handleKeyTouch(v as Button, key, event, special, spaceLabel)
                    }
                }
                buttons.add(button)
                rowLayout.addView(button)
            }
            container.addView(rowLayout)
        }

        parent.addView(container)

        // Capture alpha key bounding boxes after layout for Swipe Typing
        container.post {
            alphaKeyBounds.clear()
            for (b in buttons) {
                val txt = b.text.toString()
                if (txt.length == 1 && txt[0].isLetter()) {
                    val loc = IntArray(2)
                    val rootLoc = IntArray(2)
                    b.getLocationInWindow(loc)
                    this@ComposeKeyboardView.getLocationInWindow(rootLoc)
                    val left = (loc[0] - rootLoc[0]).toFloat()
                    val top = (loc[1] - rootLoc[1]).toFloat()
                    alphaKeyBounds[txt.lowercase()] = RectF(left, top, left + b.width, top + b.height)
                }
            }
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val canSwipe = config.swipeTypingEnabled &&
            currentPanel == KeyboardPanelMode.ALPHA &&
            !isSymbolMode &&
            !isHindiLayout() &&
            !internalSearchActive &&
            alphaKeyBounds.isNotEmpty()

        if (canSwipe) {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    swipePoints.clear()
                    isSwipeGesture = false
                    downX = ev.x
                    downY = ev.y
                    if (isPointInAlphaKeys(ev.x, ev.y)) {
                        swipePoints.add(PointF(ev.x, ev.y))
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    if (swipePoints.isNotEmpty()) {
                        val dist = hypot((ev.x - downX).toDouble(), (ev.y - downY).toDouble())
                        if (dist > dp(28)) {
                            isSwipeGesture = true
                            hideKeyPreview()
                            swipePoints.add(PointF(ev.x, ev.y))
                            swipeOverlay.updateTrail(swipePoints)
                            return true
                        }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (isSwipeGesture) {
                        swipeOverlay.clearTrail()
                        if (ev.actionMasked == MotionEvent.ACTION_UP) {
                            (context as? KeyboardService)?.handleSwipePath(swipePoints.toList(), alphaKeyBounds)
                        }
                        swipePoints.clear()
                        isSwipeGesture = false
                        // Reset pressed state on all buttons
                        val density = resources.displayMetrics.density
                        for (b in buttons) {
                            b.background = KeyboardThemeRenderer.createKeyDrawable(density, config, theme, false, isSpecialKeyLabel(b.text.toString()))
                            b.setTextColor(theme.keyText)
                            b.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
                            b.scaleX = 1f
                            b.scaleY = 1f
                        }
                        return true
                    }
                    swipePoints.clear()
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun isPointInAlphaKeys(x: Float, y: Float): Boolean {
        return alphaKeyBounds.values.any { it.contains(x, y) }
    }

    private fun handleKeyTouch(
        btn: Button,
        rawKey: String,
        event: MotionEvent,
        special: Boolean,
        spaceLabel: String
    ): Boolean {
        val density = resources.displayMetrics.density
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                performTapFeedback(btn)
                btn.background = KeyboardThemeRenderer.createKeyDrawable(density, config, theme, isPressed = true, isSpecialKey = special)
                btn.setTextColor(theme.glowColor)
                btn.setShadowLayer(18f, 0f, 0f, theme.glowColor)
                btn.animate().scaleX(1.06f).scaleY(1.06f).setDuration(45).start()
                showKeyPreview(btn)

                if (rawKey == "⌫" || rawKey == "DEL") {
                    handleInternalKey(btn.text.toString())
                    deleteRunnable = object : Runnable {
                        override fun run() {
                            handleInternalKey(btn.text.toString())
                            repeatHandler.postDelayed(this, 50)
                        }
                    }
                    repeatHandler.postDelayed(deleteRunnable!!, 380)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                btn.background = KeyboardThemeRenderer.createKeyDrawable(density, config, theme, isPressed = false, isSpecialKey = special)
                btn.setTextColor(theme.keyText)
                btn.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
                btn.animate().scaleX(1.0f).scaleY(1.0f).setDuration(90).start()
                hideKeyPreview()

                if (rawKey == "⌫" || rawKey == "DEL") {
                    deleteRunnable?.let { repeatHandler.removeCallbacks(it) }
                    deleteRunnable = null
                } else if (event.action == MotionEvent.ACTION_UP) {
                    val label = btn.text.toString()
                    if (label == spaceLabel && abs(event.x - btn.width / 2f) > btn.width * 0.42f && !internalSearchActive) {
                        cycleLanguage()
                    } else {
                        handleInternalKey(if (label == spaceLabel) "SPACE" else label)
                    }
                }
            }
        }
        return true
    }

    private fun handleInternalKey(key: String) {
        if (internalSearchActive) {
            when (key) {
                "⌫", "DEL" -> {
                    if (internalSearchQuery.isNotEmpty()) {
                        internalSearchQuery = internalSearchQuery.dropLast(1)
                        internalSearchCallback?.invoke(internalSearchQuery)
                        buildLayout()
                    }
                }
                "SPACE" -> {
                    internalSearchQuery += " "
                    internalSearchCallback?.invoke(internalSearchQuery)
                    buildLayout()
                }
                "🔍", "↵", "ENTER" -> {
                    closeInternalSearch()
                }
                "!#1", "abc", "=\\<" -> toggleSymbolMode(key)
                "⇧", "SHIFT" -> {
                    isCaps = !isCaps
                    updateCapsUI()
                }
                "﹀" -> (context as? KeyboardService)?.requestHideSelf(0)
                "🌐" -> cycleLanguage()
                else -> {
                    internalSearchQuery += key
                    if (isCaps && key.length == 1) {
                        isCaps = false
                        updateCapsUI()
                    }
                    internalSearchCallback?.invoke(internalSearchQuery)
                    buildLayout()
                }
            }
            return
        }

        if (key == "!#1" || key == "abc" || key == "=\\<") {
            toggleSymbolMode(key)
            return
        }
        if (key == "⇧" || key == "SHIFT" || key == "स्वर" || key == "व्यं") {
            isCaps = !isCaps
            if (isHindiLayout()) {
                buildLayout()
            } else {
                updateCapsUI()
            }
            return
        }

        if (isCaps && key.length == 1 && !isSymbolMode && !isHindiLayout()) {
            keyPressListener(key)
            isCaps = false
            updateCapsUI()
            return
        }

        keyPressListener(key)
    }

    private fun toggleSymbolMode(key: String) {
        when (key) {
            "!#1" -> {
                isSymbolMode = true
                symbolPage = 0
            }
            "=\\<" -> {
                isSymbolMode = true
                symbolPage = 1
            }
            "abc" -> {
                isSymbolMode = false
                symbolPage = 0
            }
        }
        buildLayout()
    }

    override fun performTapFeedback(view: View) {
        if (config.hapticEnabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    vm?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
                val duration = when (config.hapticStrength) {
                    1 -> 8L
                    3 -> 25L
                    else -> 14L
                }
                if (vibrator?.hasVibrator() == true) {
                    vibrator.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                }
            } else {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
        }
        playKeySound()
    }

    private fun playKeySound() {
        if (!config.soundEnabled || config.sound == "none") return
        val soundId = soundMap[config.sound] ?: soundMap["default"] ?: return
        val vol = config.soundVolume.coerceIn(0.1f, 1.0f)
        soundPool?.play(soundId, vol, vol, 1, 0, 1.0f)
    }

    private fun showKeyPreview(btn: Button) {
        val text = btn.text.toString()
        val spaceLabel = if (internalSearchActive) "Search Space" else languageLabel(config.activeLanguage)
        if (isSpecialKeyLabel(text) || text == spaceLabel) return

        if (keyPreviewPopup == null) {
            keyPreviewText = TextView(context).apply {
                gravity = Gravity.CENTER
                textSize = 32f
                typeface = Typeface.DEFAULT_BOLD
            }
            keyPreviewPopup = PopupWindow(keyPreviewText, LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                isTouchable = false
                isClippingEnabled = false
                elevation = 16f
            }
        }

        keyPreviewText?.text = text
        keyPreviewText?.setTextColor(theme.keyText)
        val density = resources.displayMetrics.density
        keyPreviewText?.background = KeyboardThemeRenderer.createKeyDrawable(density, config, theme, isPressed = true)

        val popupWidth = (btn.width * 1.45).toInt().coerceAtLeast(dp(42))
        val popupHeight = (btn.height * 1.65).toInt().coerceAtLeast(dp(54))
        keyPreviewPopup?.width = popupWidth
        keyPreviewPopup?.height = popupHeight

        val loc = IntArray(2)
        btn.getLocationInWindow(loc)
        val x = loc[0] - (popupWidth - btn.width) / 2
        val y = loc[1] - popupHeight + (btn.height / 4)

        if (keyPreviewPopup?.isShowing == true) {
            keyPreviewPopup?.update(x, y, popupWidth, popupHeight)
            keyPreviewText?.animate()?.cancel()
            keyPreviewText?.alpha = 1f
            keyPreviewText?.scaleX = 1f
            keyPreviewText?.scaleY = 1f
        } else {
            keyPreviewText?.alpha = 0f
            keyPreviewText?.scaleX = 0.6f
            keyPreviewText?.scaleY = 0.6f
            keyPreviewPopup?.showAtLocation(btn, Gravity.NO_GRAVITY, x, y)
            keyPreviewText?.animate()
                ?.alpha(1f)?.scaleX(1f)?.scaleY(1f)
                ?.setDuration(85)
                ?.setInterpolator(OvershootInterpolator())
                ?.start()
        }
    }

    private fun hideKeyPreview() {
        if (keyPreviewPopup?.isShowing == true) {
            keyPreviewText?.animate()?.cancel()
            keyPreviewText?.animate()
                ?.alpha(0f)?.scaleX(0.85f)?.scaleY(0.85f)
                ?.setDuration(80)
                ?.setInterpolator(AccelerateInterpolator())
                ?.withEndAction { keyPreviewPopup?.dismiss() }
                ?.start()
        }
    }

    // --- KeyboardPanelHost Implementation ---
    override fun getCurrentTextContext(): String {
        return (context as? KeyboardService)?.getCurrentTextForAi() ?: ""
    }

    override fun insertTextToEditor(text: String) {
        (context as? KeyboardService)?.insertText(text)
    }

    override fun replaceCurrentSentenceOrInsert(text: String) {
        (context as? KeyboardService)?.replaceCurrentSentence(text)
    }

    override fun sendMediaUrl(url: String, isSticker: Boolean) {
        (context as? KeyboardService)?.sendGif(url, isSticker)
    }

    override fun openInternalSearch(placeholder: String, initialQuery: String, onQueryChanged: (String) -> Unit) {
        returnPanelAfterSearch = currentPanel
        internalSearchActive = true
        internalSearchPlaceholder = placeholder
        internalSearchQuery = initialQuery
        internalSearchCallback = onQueryChanged
        buildLayout()
    }

    override fun closeInternalSearch() {
        if (!internalSearchActive) return
        internalSearchActive = false
        currentPanel = returnPanelAfterSearch
        if (currentPanel == KeyboardPanelMode.AI) {
            PanelBuilders.triggerAiRun(context, this, aiState)
        } else {
            buildLayout()
        }
    }

    override fun isInternalSearchActive(): Boolean = internalSearchActive

    override fun rebuildUi() {
        buildLayout()
    }

    override fun switchPanel(panel: KeyboardPanelMode) {
        currentPanel = panel
        buildLayout()
    }

    override fun cycleLanguage() {
        val enabled = config.enabledLanguages.ifEmpty { listOf("en_IN", "hinglish", "hi_IN") }
        val idx = enabled.indexOf(config.activeLanguage)
        val next = enabled[(idx + 1) % enabled.size]
        if (next == "hi_IN") isCaps = false
        prefs.setString("activeLanguage", next)
        buildLayout()
        android.widget.Toast.makeText(context, "Language: ${languageLabel(next)}", android.widget.Toast.LENGTH_SHORT).show()
    }

    private fun languageLabel(code: String): String {
        return when (code) {
            "en_IN" -> "English (IN)"
            "en_US" -> "English (US)"
            "hinglish" -> "Hinglish"
            "hi_IN" -> "हिन्दी / Hindi"
            "es_ES" -> "Español"
            "fr_FR" -> "Français"
            else -> code
        }
    }

    private fun isSpecialKeyLabel(key: String): Boolean {
        return key in setOf("⇧", "स्वर", "व्यं", "⌫", "!#1", "abc", "=\\<", "🌐", "﹀", "↵", "🔍")
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }
}

private class SwipeOverlayView(context: Context) : View(context) {
    private val path = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.CYAN
        style = Paint.Style.STROKE
        strokeWidth = 10f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        alpha = 180
    }

    fun setGlowColor(color: Int) {
        paint.color = color
        paint.alpha = 185
        invalidate()
    }

    fun updateTrail(points: List<PointF>) {
        path.reset()
        if (points.isNotEmpty()) {
            path.moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                path.lineTo(points[i].x, points[i].y)
            }
        }
        invalidate()
    }

    fun clearTrail() {
        path.reset()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!path.isEmpty) {
            canvas.drawPath(path, paint)
        }
    }
}
