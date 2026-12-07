package com.example.keyboard.system_keyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.animation.AccelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.hypot

class ComposeKeyboardView(
    context: Context,
    private val keyPressListener: (String) -> Unit
) : FrameLayout(context), HandwritingHost {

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
        isClickable = false
        isFocusable = false
    }

    private val neonWaveOverlay = NeonWaveOverlayView(context).apply {
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        isClickable = false
        isFocusable = false
    }

    private val buttons = mutableListOf<Button>()
    private val matraButtons = mutableListOf<Pair<Button, String>>()
    private var matraScrollRef: HorizontalScrollView? = null
    private var activeMatraBase: String? = null
    private val alphaKeyBounds = mutableMapOf<String, RectF>()
    private val keyCenters = mutableMapOf<Button, PointF>()
    private var cachedPreviewBg: android.graphics.drawable.Drawable? = null
    private var cachedNormalState: android.graphics.drawable.Drawable.ConstantState? = null
    private var cachedPressedState: android.graphics.drawable.Drawable.ConstantState? = null
    private var cachedSpecialNormalState: android.graphics.drawable.Drawable.ConstantState? = null
    private var cachedSpecialPressedState: android.graphics.drawable.Drawable.ConstantState? = null
    private var lastSuggestionSignature: String? = null
    private var keysContainer: LinearLayout? = null

    private val repeatHandler = Handler(Looper.getMainLooper())
    private var deleteRunnable: Runnable? = null

    private var isSymbolMode = false
    private var symbolPage = 0
    private var isCaps = false
    private var isCapsLock = false
    private var lastShiftTapMs = 0L
    private var spaceTouchDownX = 0f
    private var spaceLastCursorX = 0f
    private var spaceMovedCursor = false
    private var currentPanel = KeyboardPanelMode.ALPHA

    enum class InputFieldType {
        NORMAL, NUMBER, PHONE, DATETIME, EMAIL, URL, PASSWORD
    }

    var inputFieldType: InputFieldType = InputFieldType.NORMAL
        private set
    private var imeActionType: Int = EditorInfo.IME_ACTION_UNSPECIFIED
    private var forceAlphaOverride = false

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
    private val handwritingState = HandwritingPanelBuilder.HandwritingPanelState()
    override val handwritingManager = HandwritingRecognizerManager(context)

    private var soundPool: SoundPool? = null
    private val soundMap = mutableMapOf<String, Int>()
    private val keyPreviewBadge = TextView(context).apply {
        gravity = Gravity.CENTER
        textSize = 28f
        typeface = Typeface.DEFAULT_BOLD
        isClickable = false
        isFocusable = false
        visibility = View.GONE
    }
    private val previewRootLoc = IntArray(2)
    private val previewBtnLoc = IntArray(2)
    private val hidePreviewRunnable = Runnable { fadeOutKeyPreview() }
    private var bottomInsetPx = 0
    private val cachedVibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
    private val hasCachedVibrator: Boolean by lazy { cachedVibrator?.hasVibrator() == true }
    private val vibrationEffects: Array<VibrationEffect?> by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            arrayOf(
                VibrationEffect.createOneShot(8L, VibrationEffect.DEFAULT_AMPLITUDE),
                VibrationEffect.createOneShot(14L, VibrationEffect.DEFAULT_AMPLITUDE),
                VibrationEffect.createOneShot(25L, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } else {
            arrayOfNulls(3)
        }
    }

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
        listOf("!", "@", "#", "$", "%", "^", "&", "*", "(", ")"),
        listOf("=\\<", ".", ",", "?", "'", "\"", ":", ";", "⌫")
    )
    private val symbolRowsPage2 = listOf(
        listOf("~", "`", "|", "•", "√", "π", "÷", "×", "{", "}"),
        listOf("©", "®", "™", "✓", "[", "]", "<", ">", "\\"),
        listOf("123", "°", "§", "¶", "∆", "—", "…", "¡", "⌫")
    )

    init {
        addView(neonWaveOverlay)
        addView(rootColumn)
        addView(swipeOverlay)
        addView(keyPreviewBadge, LayoutParams(dp(44), dp(52), Gravity.TOP or Gravity.START))
        keyPreviewBadge.elevation = dp(10).toFloat()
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
        return inputFieldType == InputFieldType.NORMAL &&
            config.activeLanguage == "hi_IN" &&
            !isSymbolMode &&
            !internalSearchActive
    }

    private fun isNumericPadLayout(): Boolean {
        return (inputFieldType == InputFieldType.NUMBER ||
            inputFieldType == InputFieldType.PHONE ||
            inputFieldType == InputFieldType.DATETIME) &&
            !forceAlphaOverride &&
            !isSymbolMode &&
            !internalSearchActive
    }

    fun updateEditorInfo(info: EditorInfo?) {
        val rawType = info?.inputType ?: InputType.TYPE_CLASS_TEXT
        val inputClass = rawType and InputType.TYPE_MASK_CLASS
        val variation = rawType and InputType.TYPE_MASK_VARIATION
        val hintLower = (info?.hintText?.toString() ?: "").lowercase()
        val labelLower = (info?.label?.toString() ?: "").lowercase()

        val nextFieldType = when {
            inputClass == InputType.TYPE_CLASS_PHONE -> InputFieldType.PHONE
            inputClass == InputType.TYPE_CLASS_DATETIME -> InputFieldType.DATETIME
            inputClass == InputType.TYPE_CLASS_NUMBER -> InputFieldType.NUMBER
            PrivacyGuard.isPasswordOrSensitiveField(info) -> InputFieldType.PASSWORD
            inputClass == InputType.TYPE_CLASS_TEXT &&
                (variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                    variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS ||
                    hintLower.contains("email") ||
                    hintLower.contains("e-mail") ||
                    labelLower.contains("email")) -> InputFieldType.EMAIL
            inputClass == InputType.TYPE_CLASS_TEXT &&
                (variation == InputType.TYPE_TEXT_VARIATION_URI ||
                    hintLower.contains("website") ||
                    hintLower.contains("url")) -> InputFieldType.URL
            else -> InputFieldType.NORMAL
        }
        val nextImeAction = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        val latestConfig = prefs.getConfig()

        if (nextFieldType == inputFieldType &&
            nextImeAction == imeActionType &&
            latestConfig == config &&
            (currentPanel == KeyboardPanelMode.ALPHA || (currentPanel == KeyboardPanelMode.HANDWRITING && nextFieldType != InputFieldType.PASSWORD)) &&
            !isSymbolMode &&
            !forceAlphaOverride &&
            buttons.isNotEmpty()
        ) {
            return
        }

        inputFieldType = nextFieldType
        imeActionType = nextImeAction
        forceAlphaOverride = false
        isSymbolMode = false
        symbolPage = 0
        if (currentPanel != KeyboardPanelMode.HANDWRITING || nextFieldType != InputFieldType.NORMAL) {
            currentPanel = KeyboardPanelMode.ALPHA
        }
        buildLayout()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val baseHeight = config.keyboardHeightDp.coerceIn(260f, 410f)
        val desiredHeightDp = when {
            currentPanel != KeyboardPanelMode.ALPHA || internalSearchActive -> (baseHeight + 36f).coerceIn(310f, 440f)
            isHindiLayout() -> (baseHeight + 46f).coerceIn(340f, 460f)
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
        if (!config.autoCapsEnabled || isHindiLayout() || isCapsLock) return
        if (isCaps != caps && currentPanel == KeyboardPanelMode.ALPHA && !isSymbolMode) {
            isCaps = caps
            updateCapsUI()
        }
    }

    private fun updateCapsUI() {
        val hindi = isHindiLayout()
        for (btn in buttons) {
            val text = btn.text.toString()
            if (!hindi && text.length == 1 && text[0].isLetter() && text !in setOf("⇧", "⇪", "⌫")) {
                btn.text = if (isCaps || isCapsLock) text.uppercase() else text.lowercase()
            } else if (text == "⇧" || text == "⇪") {
                btn.text = if (!hindi && isCapsLock) "⇪" else "⇧"
                btn.setTextColor(if (isCaps || isCapsLock) theme.glowColor else theme.keyText)
            }
        }
    }

    fun updateSuggestions(words: List<String>) {
        updateRichSuggestions(SuggestionResult(words = words))
    }

    fun updateRichSuggestions(result: SuggestionResult, conversationGifs: List<GifItem> = emptyList()) {
        if (internalSearchActive || (currentPanel != KeyboardPanelMode.ALPHA && currentPanel != KeyboardPanelMode.HANDWRITING)) return

        val hasContent = result.words.isNotEmpty() || result.emojis.isNotEmpty() || conversationGifs.isNotEmpty()
        if (!hasContent) {
            lastSuggestionSignature = null
            suggestionScroll?.visibility = GONE
            toolbarLayoutContainer?.visibility = VISIBLE
            return
        }

        val sig = "${result.words}|${result.autoCorrectReplacement}|${result.emojis}|${result.detectedLanguage}|${conversationGifs.size}"
        if (sig == lastSuggestionSignature && suggestionScroll?.visibility == VISIBLE) {
            return
        }
        lastSuggestionSignature = sig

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

    private fun refreshCachedDrawables() {
        val density = resources.displayMetrics.density
        cachedPreviewBg = KeyboardThemeRenderer.createKeyPreviewDrawable(density, config, theme)
        cachedNormalState = KeyboardThemeRenderer.createKeyDrawable(density, config, theme, isPressed = false, isSpecialKey = false).constantState
        cachedPressedState = KeyboardThemeRenderer.createKeyDrawable(density, config, theme, isPressed = true, isSpecialKey = false).constantState
        cachedSpecialNormalState = KeyboardThemeRenderer.createKeyDrawable(density, config, theme, isPressed = false, isSpecialKey = true).constantState
        cachedSpecialPressedState = KeyboardThemeRenderer.createKeyDrawable(density, config, theme, isPressed = true, isSpecialKey = true).constantState
    }

    private fun configureActiveWave() {
        if (config.useCustomTheme) {
            neonWaveOverlay.configure(
                color1Hex = config.customWaveColor1,
                color2Hex = config.customWaveColor2,
                color3Hex = config.customWaveColor3,
                waveStyle = config.customWaveStyle,
                duration = config.customWaveDurationMs,
                radiusDp = config.customWaveRadiusDp,
                cornerRadiusPx = config.keyCornerRadiusDp * resources.displayMetrics.density
            )
        } else {
            neonWaveOverlay.configure(
                color1Hex = config.waveColor1,
                color2Hex = config.waveColor2,
                color3Hex = config.waveColor3,
                waveStyle = config.waveStyle,
                duration = config.waveDurationMs,
                radiusDp = config.waveRadiusDp,
                cornerRadiusPx = config.keyCornerRadiusDp * resources.displayMetrics.density
            )
        }
    }

    fun updateTheme() {
        config = prefs.getConfig()
        theme = KeyboardThemeRenderer.resolve(config)
        background = KeyboardThemeRenderer.buildKeyboardBackground(context, config, theme)
        swipeOverlay.setGlowColor(theme.glowColor)
        configureActiveWave()
        refreshCachedDrawables()

        for (btn in buttons) {
            val txt = btn.text.toString()
            val special = isSpecialKeyLabel(txt)
            btn.background = obtainKeyDrawable(isPressed = false, isSpecialKey = special)
            btn.setTextColor(
                when {
                    isHindiLayout() && txt == "व्यं" -> theme.glowColor
                    txt == "@" -> theme.glowColor
                    else -> theme.keyText
                }
            )
            btn.typeface = KeyboardThemeRenderer.resolveTypeface(config.fontStyle)
        }
        updateCapsUI()
    }

    private fun obtainKeyDrawable(isPressed: Boolean, isSpecialKey: Boolean): android.graphics.drawable.Drawable {
        val state = when {
            isSpecialKey && isPressed -> cachedSpecialPressedState
            isSpecialKey -> cachedSpecialNormalState
            isPressed -> cachedPressedState
            else -> cachedNormalState
        }
        return state?.newDrawable()?.mutate()
            ?: KeyboardThemeRenderer.createKeyDrawable(resources.displayMetrics.density, config, theme, isPressed, isSpecialKey)
    }

    private fun buildLayout() {
        config = prefs.getConfig()
        theme = KeyboardThemeRenderer.resolve(config)
        background = KeyboardThemeRenderer.buildKeyboardBackground(context, config, theme)
        swipeOverlay.setGlowColor(theme.glowColor)
        configureActiveWave()
        refreshCachedDrawables()
        lastSuggestionSignature = null

        rootColumn.removeAllViews()
        buttons.clear()
        matraButtons.clear()
        matraScrollRef = null
        if (!isHindiLayout()) {
            activeMatraBase = null
        }
        alphaKeyBounds.clear()
        keyCenters.clear()

        // --- TOP BAR (Toolbar + Suggestions or Internal Search Bar) ---
        if (internalSearchActive) {
            rootColumn.addView(buildInternalSearchBar())
            buildAlphaKeys(rootColumn)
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
            "✍" to KeyboardPanelMode.HANDWRITING,
            "🙂" to KeyboardPanelMode.EMOJI,
            "GIF" to KeyboardPanelMode.GIF,
            "🎭" to KeyboardPanelMode.STICKERS,
            "📋" to KeyboardPanelMode.CLIPBOARD
        )

        for ((icon, mode) in toolbarEntries) {
            val active = currentPanel == mode
            val btn = Button(context).apply {
                text = icon
                textSize = if (icon == "GIF") 12.5f else 16f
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
                    if (currentPanel == KeyboardPanelMode.HANDWRITING && mode != KeyboardPanelMode.HANDWRITING && handwritingState.hasPendingComposing) {
                        handwritingState.hasPendingComposing = false
                        (context as? KeyboardService)?.finalizeHandwritingComposing(addSpace = false)
                    }
                    currentPanel = mode
                    buildLayout()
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
            KeyboardPanelMode.HANDWRITING -> rootColumn.addView(HandwritingPanelBuilder.buildPanel(context, this, handwritingState))
            KeyboardPanelMode.AI -> rootColumn.addView(PanelBuilders.buildAiPanel(context, this, aiState))
            KeyboardPanelMode.EMOJI -> rootColumn.addView(PanelBuilders.buildEmojiPanel(context, this, emojiState))
            KeyboardPanelMode.GIF -> rootColumn.addView(PanelBuilders.buildGifPanel(context, this, gifState, isStickerMode = false))
            KeyboardPanelMode.STICKERS -> rootColumn.addView(PanelBuilders.buildGifPanel(context, this, gifState, isStickerMode = true))
            KeyboardPanelMode.CLIPBOARD -> rootColumn.addView(PanelBuilders.buildClipboardPanel(context, this, clipboardState))
            KeyboardPanelMode.FUN -> rootColumn.addView(PanelBuilders.buildFunPanel(context, this, funState))
            KeyboardPanelMode.QUICK_SETTINGS -> rootColumn.addView(PanelBuilders.buildQuickSettingsPanel(context, this))
        }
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
        val numericPad = isNumericPadLayout()

        val actionLabel = when {
            internalSearchActive -> "🔍"
            imeActionType == EditorInfo.IME_ACTION_SEARCH -> "🔍"
            imeActionType == EditorInfo.IME_ACTION_SEND -> "➤"
            imeActionType == EditorInfo.IME_ACTION_DONE -> "✓"
            imeActionType == EditorInfo.IME_ACTION_NEXT -> "⇥"
            imeActionType == EditorInfo.IME_ACTION_GO -> "➔"
            else -> "↵"
        }

        if (numericPad) {
            val padRows = when (inputFieldType) {
                InputFieldType.PHONE -> listOf(
                    listOf("1", "2", "3", "+"),
                    listOf("4", "5", "6", "-"),
                    listOf("7", "8", "9", "⌫"),
                    listOf("*", "0", "#", actionLabel)
                )
                InputFieldType.DATETIME -> listOf(
                    listOf("1", "2", "3", "/"),
                    listOf("4", "5", "6", ":"),
                    listOf("7", "8", "9", "⌫"),
                    listOf("-", "0", ".", actionLabel)
                )
                else -> listOf(
                    listOf("1", "2", "3", "-"),
                    listOf("4", "5", "6", ","),
                    listOf("7", "8", "9", "⌫"),
                    listOf("abc", "0", ".", actionLabel)
                )
            }
            val spacingPx = dp(config.keySpacingDp.toInt().coerceIn(2, 6))
            val density = resources.displayMetrics.density
            for (row in padRows) {
                val rowLayout = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                        setMargins(0, dp(3), 0, dp(3))
                    }
                }
                for ((idx, key) in row.withIndex()) {
                    val isRightCol = idx == row.lastIndex
                    val special = isRightCol || key == "abc" || key == "*" || key == "#"
                    val button = Button(context).apply {
                        text = key
                        isAllCaps = false
                        setTextColor(theme.keyText)
                        typeface = KeyboardThemeRenderer.resolveTypeface(config.fontStyle)
                        background = obtainKeyDrawable(isPressed = false, isSpecialKey = special)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, if (key == "abc") 14f else 22f)
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                            setMargins(spacingPx, 0, spacingPx, 0)
                        }
                        stateListAnimator = null
                        setPadding(0, 0, 0, 0)
                        minWidth = 0
                        minimumWidth = 0
                        minHeight = 0
                        minimumHeight = 0
                        setOnTouchListener { v, event ->
                            handleKeyTouch(v as Button, key, event, special, "space")
                        }
                    }
                    buttons.add(button)
                    rowLayout.addView(button)
                }
                container.addView(rowLayout)
            }
            parent.addView(container)
            captureKeyBounds(container)
            return
        }

        if (config.showNumberRow) {
            keys.add(if (hindiActive && isCaps) hindiNumberRow else numberRow)
        }
        if (hindiActive) {
            // Dedicated always-accessible Matra & modifier strip showing live combinations for the last consonant
            val matraHeightPx = dp(40)
            val matraScroll = HorizontalScrollView(context).apply {
                isHorizontalScrollBarEnabled = false
                isFillViewport = true
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, matraHeightPx).apply {
                    setMargins(0, dp(2), 0, dp(4))
                }
            }
            matraScrollRef = matraScroll
            val matraRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, matraHeightPx)
            }
            for (matra in hindiMatraStrip) {
                val mBtn = Button(context).apply {
                    text = combineMatra(activeMatraBase, matra)
                    isAllCaps = false
                    setTextColor(theme.glowColor)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                    typeface = Typeface.DEFAULT_BOLD
                    background = obtainKeyDrawable(isPressed = false, isSpecialKey = true)
                    stateListAnimator = null
                    setPadding(dp(4), 0, dp(4), 0)
                    minWidth = 0
                    minimumWidth = 0
                    minHeight = 0
                    minimumHeight = 0
                    layoutParams = LinearLayout.LayoutParams(dp(42), dp(35)).apply {
                        setMargins(dp(2), 0, dp(2), 0)
                    }
                    setOnTouchListener { v, event ->
                        val b = v as Button
                        when (event.action) {
                            MotionEvent.ACTION_DOWN -> {
                                performTapFeedback(b)
                                b.background = obtainKeyDrawable(isPressed = true, isSpecialKey = true)
                                triggerNeonWaveFromButton(b)
                                showKeyPreview(b)
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                b.background = obtainKeyDrawable(isPressed = false, isSpecialKey = true)
                                hideKeyPreview()
                                if (event.action == MotionEvent.ACTION_UP) {
                                    handleMatraTap(matra)
                                }
                            }
                        }
                        true
                    }
                }
                matraButtons.add(mBtn to matra)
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

        val spaceLabel = when {
            internalSearchActive -> "search space"
            hindiActive -> "हिन्दी"
            inputFieldType == InputFieldType.NORMAL && config.activeLanguage == "hinglish" -> "Hinglish → हि"
            else -> "space"
        }
        val returnLabel = actionLabel
        val bottomRow = when {
            inputFieldType == InputFieldType.EMAIL && !internalSearchActive -> listOf(
                if (isSymbolMode) "abc" else "123",
                "@",
                spaceLabel,
                ".",
                returnLabel
            )
            inputFieldType == InputFieldType.URL && !internalSearchActive -> listOf(
                if (isSymbolMode) "abc" else "123",
                "/",
                spaceLabel,
                ".",
                returnLabel
            )
            else -> listOf(
                if (isSymbolMode) "abc" else "123",
                "🌐",
                ",",
                spaceLabel,
                ".",
                returnLabel
            )
        }
        keys.add(bottomRow)

        val spacingPx = dp(config.keySpacingDp.toInt().coerceIn(2, 6))
        val density = resources.displayMetrics.density

        for ((rowIdx, row) in keys.withIndex()) {
            val isBottomRow = rowIdx == keys.lastIndex
            val isStaggeredNineRow = !hindiActive && !isBottomRow && row.size == 9
            val isStaggeredSevenRow = !hindiActive && !isBottomRow && row.size == 9 &&
                (row.first() == "⇧" || row.first() == "=\\<" || row.first() == "123" || row.first() == "!#1")
            val isNineLetterMiddleRow = isStaggeredNineRow && !isStaggeredSevenRow

            val rowLayout = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                    setMargins(0, dp(3), 0, dp(3))
                }
            }

            if (isNineLetterMiddleRow) {
                rowLayout.addView(View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.5f)
                })
            }

            for ((keyIdx, key) in row.withIndex()) {
                // Add gap spacer after Shift and before Backspace in Row 3 (matching screenshot)
                if (isStaggeredSevenRow && keyIdx == row.lastIndex) {
                    rowLayout.addView(View(context).apply {
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.2f)
                    })
                }

                val special = isSpecialKeyLabel(key)
                val displayText = if (hindiActive && key == "⇧") (if (isCaps) "व्यं" else "स्वर") else key
                val button = Button(context).apply {
                    text = displayText
                    isAllCaps = false
                    setTextColor(
                        when {
                            hindiActive && key == "⇧" && isCaps -> theme.glowColor
                            key == "@" -> theme.glowColor
                            else -> theme.keyText
                        }
                    )
                    typeface = KeyboardThemeRenderer.resolveTypeface(config.fontStyle)
                    background = obtainKeyDrawable(isPressed = false, isSpecialKey = special)

                    val baseSp = config.keyTextSizeSp.coerceIn(14f, 24f)
                    when {
                        key == "⇧" && hindiActive -> setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        key.length > 2 && !hindiActive -> setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                        key == "123" || key == "!#1" || key == "abc" || key == "=\\<" -> setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                        key == "⇧" -> setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                        key == "🌐" -> setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                        key == actionLabel -> setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f)
                        hindiActive -> setTextSize(TypedValue.COMPLEX_UNIT_SP, (baseSp - 1.5f).coerceIn(13.5f, 20f))
                        else -> setTextSize(TypedValue.COMPLEX_UNIT_SP, baseSp)
                    }

                    val weight = when {
                        isBottomRow && key == spaceLabel && (inputFieldType == InputFieldType.EMAIL || inputFieldType == InputFieldType.URL) && !internalSearchActive -> 4.0f
                        isBottomRow && key == spaceLabel -> 3.8f
                        isBottomRow && (key == "123" || key == "abc") -> 1.25f
                        isBottomRow && (key == "🌐" || key == "@" || key == "/") -> 1.05f
                        isBottomRow && (key == "," || key == ".") -> 0.85f
                        isBottomRow && key == returnLabel -> 1.55f
                        isStaggeredSevenRow && (keyIdx == 0 || keyIdx == row.lastIndex) -> 1.3f
                        hindiActive && (key == "⇧" || key == "⌫") -> 1.0f
                        else -> 1.0f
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

                if (isStaggeredSevenRow && keyIdx == 0) {
                    rowLayout.addView(View(context).apply {
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.2f)
                    })
                }
            }

            if (isNineLetterMiddleRow) {
                rowLayout.addView(View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.5f)
                })
            }

            container.addView(rowLayout)
        }

        parent.addView(container)
        captureKeyBounds(container)
    }

    private fun captureKeyBounds(container: LinearLayout) {
        container.post {
            alphaKeyBounds.clear()
            keyCenters.clear()
            val rects = mutableListOf<RectF>()
            val rootLoc = IntArray(2)
            this@ComposeKeyboardView.getLocationInWindow(rootLoc)
            val loc = IntArray(2)
            for (b in buttons) {
                b.getLocationInWindow(loc)
                val left = (loc[0] - rootLoc[0]).toFloat()
                val top = (loc[1] - rootLoc[1]).toFloat()
                val rect = RectF(left, top, left + b.width, top + b.height)
                rects.add(rect)
                keyCenters[b] = PointF(rect.centerX(), rect.centerY())
                val txt = b.text.toString()
                if (txt.length == 1 && txt[0].isLetter()) {
                    alphaKeyBounds[txt.lowercase()] = rect
                }
            }
            neonWaveOverlay.setKeyRects(rects, config.keyCornerRadiusDp * resources.displayMetrics.density)
        }
    }

    private fun triggerNeonWaveFromButton(btn: Button) {
        val waveEnabled = if (config.useCustomTheme) {
            config.customWaveEnabled
        } else {
            theme.id == "neon_wave" || config.neonWaveEnabled
        }
        if (!waveEnabled) return
        val center = keyCenters[btn]
        if (center != null) {
            neonWaveOverlay.triggerWave(center.x, center.y)
        } else {
            val loc = IntArray(2)
            val rootLoc = IntArray(2)
            btn.getLocationInWindow(loc)
            getLocationInWindow(rootLoc)
            neonWaveOverlay.triggerWave(
                (loc[0] - rootLoc[0]) + btn.width / 2f,
                (loc[1] - rootLoc[1]) + btn.height / 2f
            )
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
                            hideKeyPreview(immediate = true)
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
                        for (b in buttons) {
                            b.background = obtainKeyDrawable(isPressed = false, isSpecialKey = isSpecialKeyLabel(b.text.toString()))
                            b.setTextColor(theme.keyText)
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
                btn.background = obtainKeyDrawable(isPressed = true, isSpecialKey = special)
                btn.setTextColor(theme.glowColor)
                btn.animate().cancel()
                btn.scaleX = 1.05f
                btn.scaleY = 1.05f
                triggerNeonWaveFromButton(btn)
                showKeyPreview(btn)

                if (rawKey == spaceLabel) {
                    spaceTouchDownX = event.x
                    spaceLastCursorX = event.x
                    spaceMovedCursor = false
                } else if (rawKey == "⌫" || rawKey == "DEL") {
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
            MotionEvent.ACTION_MOVE -> {
                if (rawKey == spaceLabel && !internalSearchActive) {
                    if (!spaceMovedCursor && abs(event.x - spaceTouchDownX) > dp(18)) {
                        spaceMovedCursor = true
                    }
                    if (spaceMovedCursor) {
                        val stepPx = dp(14).toFloat()
                        if (event.x - spaceLastCursorX >= stepPx) {
                            (context as? KeyboardService)?.moveCursor(1)
                            spaceLastCursorX += stepPx
                        } else if (spaceLastCursorX - event.x >= stepPx) {
                            (context as? KeyboardService)?.moveCursor(-1)
                            spaceLastCursorX -= stepPx
                        }
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                btn.background = obtainKeyDrawable(isPressed = false, isSpecialKey = special)
                btn.setTextColor(theme.keyText)
                btn.animate().scaleX(1.0f).scaleY(1.0f).setDuration(70).start()
                hideKeyPreview()

                if (rawKey == "⌫" || rawKey == "DEL") {
                    deleteRunnable?.let { repeatHandler.removeCallbacks(it) }
                    deleteRunnable = null
                } else if (event.action == MotionEvent.ACTION_UP) {
                    val label = btn.text.toString()
                    if (rawKey == spaceLabel && spaceMovedCursor) {
                        spaceMovedCursor = false
                    } else if (label == spaceLabel && abs(event.x - btn.width / 2f) > btn.width * 0.42f && !internalSearchActive) {
                        cycleLanguage()
                    } else if (label == "🌐") {
                        cycleLanguage()
                    } else if (label == "return" || label == "search") {
                        handleInternalKey(if (internalSearchActive) "🔍" else "↵")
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
                "!#1", "123", "abc", "=\\<" -> toggleSymbolMode(key)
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

        if (key == "!#1" || key == "123" || key == "abc" || key == "=\\<") {
            if (key == "abc" && (inputFieldType == InputFieldType.NUMBER || inputFieldType == InputFieldType.PHONE || inputFieldType == InputFieldType.DATETIME) && !isSymbolMode) {
                forceAlphaOverride = true
                buildLayout()
                return
            }
            toggleSymbolMode(key)
            return
        }
        if (key == "⇧" || key == "⇪" || key == "SHIFT" || key == "स्वर" || key == "व्यं") {
            if (isHindiLayout()) {
                isCapsLock = false
                isCaps = !isCaps
                buildLayout()
            } else {
                val now = System.currentTimeMillis()
                if (isCapsLock) {
                    isCapsLock = false
                    isCaps = false
                } else if (isCaps && now - lastShiftTapMs < 360L) {
                    isCapsLock = true
                    isCaps = true
                } else {
                    isCaps = !isCaps
                }
                lastShiftTapMs = now
                updateCapsUI()
            }
            return
        }

        if (isCaps && !isCapsLock && key.length == 1 && !isSymbolMode && !isHindiLayout() && !isSpecialKeyLabel(key)) {
            keyPressListener(key)
            isCaps = false
            updateCapsUI()
            return
        }

        if (isHindiLayout()) {
            if (isHindiBaseLetter(key)) {
                activeMatraBase = key
                refreshMatraStrip()
            } else if (key == "⌫" || key == "DEL" || key == "SPACE" || key == "↵" || key in setOf("।", "॥", ".", ",", "?", "!")) {
                if (activeMatraBase != null) {
                    activeMatraBase = null
                    refreshMatraStrip()
                }
            }
        }

        keyPressListener(key)
    }

    private fun isHindiBaseLetter(key: String): Boolean {
        if (key in setOf("क्ष", "त्र", "ज्ञ", "श्र")) return true
        if (key.length == 1 && (key[0] in '\u0915'..'\u0939' || key[0] in '\u0958'..'\u095F')) return true
        if (key.length == 2 && (key[0] in '\u0915'..'\u0939') && key[1] == '\u093C') return true
        return false
    }

    private fun combineMatra(base: String?, matra: String): String {
        if (base == null) return matra
        return when (matra) {
            "र्" -> "र्$base"
            "्र" -> "${base}्र"
            "ऽ", "।", "॥", "य़" -> matra
            else -> "$base$matra"
        }
    }

    private fun refreshMatraStrip() {
        for ((btn, rawMatra) in matraButtons) {
            btn.text = combineMatra(activeMatraBase, rawMatra)
        }
        matraScrollRef?.scrollTo(0, 0)
    }

    private fun handleMatraTap(rawMatra: String) {
        val base = activeMatraBase
        val combined = combineMatra(base, rawMatra)
        if (base != null && combined != rawMatra) {
            (context as? KeyboardService)?.applyHindiMatra(base, combined)
        } else {
            keyPressListener(rawMatra)
        }
        activeMatraBase = null
        refreshMatraStrip()
    }

    private fun toggleSymbolMode(key: String) {
        when (key) {
            "!#1", "123" -> {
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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasCachedVibrator) {
                val idx = when (config.hapticStrength) {
                    1 -> 0
                    3 -> 2
                    else -> 1
                }
                val effect = vibrationEffects[idx]
                if (effect != null) {
                    cachedVibrator?.vibrate(effect)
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
        val spaceLabel = when {
            internalSearchActive -> "search space"
            isHindiLayout() -> "हिन्दी"
            config.activeLanguage == "hinglish" -> "Hinglish → हि"
            else -> "space"
        }
        if (text.isEmpty() || isSpecialKeyLabel(text) || text == spaceLabel) return

        repeatHandler.removeCallbacks(hidePreviewRunnable)
        keyPreviewBadge.animate().cancel()

        val popupWidth = (btn.width * 1.42f).toInt().coerceAtLeast(dp(44))
        val popupHeight = (btn.height * 1.38f).toInt().coerceAtLeast(dp(50))
        val lp = keyPreviewBadge.layoutParams as LayoutParams
        if (lp.width != popupWidth || lp.height != popupHeight) {
            lp.width = popupWidth
            lp.height = popupHeight
            keyPreviewBadge.layoutParams = lp
        }

        keyPreviewBadge.text = text
        keyPreviewBadge.setTextColor(theme.keyText)
        keyPreviewBadge.typeface = KeyboardThemeRenderer.resolveTypeface(config.fontStyle)
        keyPreviewBadge.background = cachedPreviewBg?.constantState?.newDrawable()?.mutate()
            ?: KeyboardThemeRenderer.createKeyPreviewDrawable(resources.displayMetrics.density, config, theme)

        getLocationInWindow(previewRootLoc)
        btn.getLocationInWindow(previewBtnLoc)
        val relX = previewBtnLoc[0] - previewRootLoc[0]
        val relY = previewBtnLoc[1] - previewRootLoc[1]
        val maxX = (width - popupWidth - dp(2)).coerceAtLeast(dp(2))
        val maxY = (height - popupHeight - dp(2)).coerceAtLeast(dp(2))
        val x = (relX - (popupWidth - btn.width) / 2).coerceIn(dp(2), maxX)
        val y = (relY - popupHeight + dp(4)).coerceIn(dp(2), maxY)

        keyPreviewBadge.translationX = x.toFloat()
        keyPreviewBadge.translationY = y.toFloat()
        keyPreviewBadge.alpha = 1f
        keyPreviewBadge.scaleX = 1f
        keyPreviewBadge.scaleY = 1f
        keyPreviewBadge.visibility = View.VISIBLE
        keyPreviewBadge.bringToFront()
    }

    private fun hideKeyPreview(immediate: Boolean = false) {
        repeatHandler.removeCallbacks(hidePreviewRunnable)
        if (immediate) {
            keyPreviewBadge.animate().cancel()
            keyPreviewBadge.visibility = View.GONE
        } else {
            // Ultra-brief post-release flash then snap away immediately
            repeatHandler.postDelayed(hidePreviewRunnable, 28L)
        }
    }

    private fun fadeOutKeyPreview() {
        if (keyPreviewBadge.visibility != View.VISIBLE) return
        keyPreviewBadge.animate().cancel()
        keyPreviewBadge.animate()
            .alpha(0f)
            .scaleX(0.94f)
            .scaleY(0.94f)
            .setDuration(22)
            .setInterpolator(AccelerateInterpolator())
            .withEndAction {
                keyPreviewBadge.visibility = View.GONE
                keyPreviewBadge.alpha = 1f
                keyPreviewBadge.scaleX = 1f
                keyPreviewBadge.scaleY = 1f
            }
            .start()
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

    override fun onHandwritingStrokesRecognized(topCandidate: String, allCandidates: List<String>) {
        (context as? KeyboardService)?.setHandwritingComposing(topCandidate, allCandidates)
    }

    override fun onHandwritingFinalize(addSpace: Boolean) {
        (context as? KeyboardService)?.finalizeHandwritingComposing(addSpace)
    }

    override fun onHandwritingCancelComposing() {
        (context as? KeyboardService)?.cancelHandwritingComposing()
    }

    override fun getHandwritingPreContext(): String {
        return (context as? KeyboardService)?.getHandwritingPreContext() ?: ""
    }

    override fun getHandwritingVocabulary(): List<String> {
        return (context as? KeyboardService)?.getHandwritingVocabulary() ?: emptyList()
    }

    override fun onHandwritingBackspaceKey() {
        (context as? KeyboardService)?.handleKey("⌫")
    }

    override fun onHandwritingEnterKey() {
        (context as? KeyboardService)?.handleKey("↵")
    }

    override fun showNumberSymbolSuggestions() {
        updateRichSuggestions(SuggestionResult(words = HandwritingPanelBuilder.quickNumberSymbols()))
    }

    fun clearHandwritingCanvasAfterCommit() {
        handwritingState.hasPendingComposing = false
        handwritingState.activeCanvas?.clearAll()
    }

    fun isHandwritingSymbolMode(): Boolean {
        return currentPanel == KeyboardPanelMode.HANDWRITING && handwritingState.symbolMode
    }

    fun releaseHandwritingResources() {
        handwritingManager.close()
    }

    override fun cycleLanguage() {
        val supported = listOf("en_IN", "hinglish", "hi_IN")
        val enabled = config.enabledLanguages.filter { it in supported }.ifEmpty { supported }
        val idx = enabled.indexOf(config.activeLanguage)
        val next = enabled[(idx + 1) % enabled.size]
        if (next == "hi_IN") isCaps = false
        prefs.setString("activeLanguage", next)
        buildLayout()
        android.widget.Toast.makeText(context, "Language: ${languageLabel(next)}", android.widget.Toast.LENGTH_SHORT).show()
    }

    private fun languageLabel(code: String): String {
        return when (code) {
            "en_IN" -> "English"
            "hinglish" -> "Hinglish → हिन्दी"
            "hi_IN" -> "हिन्दी / Hindi"
            else -> "English"
        }
    }

    private fun isSpecialKeyLabel(key: String): Boolean {
        return key in setOf("⇧", "⇪", "स्वर", "व्यं", "⌫", "!#1", "123", "abc", "=\\<", "🌐", "😊", "﹀", "↵", "➤", "✓", "⇥", "➔", "return", "search", "🔍")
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

private class NeonWaveOverlayView(context: Context) : View(context) {

    private data class NearbyKeyGlow(
        val rect: RectF,
        val dist: Float,
        val radialFalloff: Float,
        val color: Int
    )

    private data class WavePulse(
        val cx: Float,
        val cy: Float,
        val startMs: Long,
        val maxRadius: Float,
        val style: String,
        val nearbyKeys: List<NearbyKeyGlow>
    )

    private val pulses = mutableListOf<WavePulse>()
    private var keyRects: List<RectF> = emptyList()
    private var haloCornerPx = 18f
    private var durationMs = 800f
    private var radiusDp = 145f
    private var waveStyle = "radial"
    private var waveC1 = Color.parseColor("#00F5FF")
    private var waveC2 = Color.parseColor("#7B61FF")
    private var waveC3 = Color.parseColor("#FF2CF5")
    private var lastColorKey = ""

    private val density = resources.displayMetrics.density
    private val minRadiusPx = 24f * density
    private val bandWidthPx = 52f * density
    private val rowTolerancePx = 40f * density
    private val beamHalfThicknessPx = 26f * density
    private val haloOutsetPx = 2f * density

    private val waveGradientPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val beamHPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val beamVPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val rainbowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val underKeyGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }

    init {
        rebuildUnitShaders()
    }

    fun configure(
        color1Hex: String,
        color2Hex: String,
        color3Hex: String,
        waveStyle: String,
        duration: Float,
        radiusDp: Float,
        cornerRadiusPx: Float
    ) {
        durationMs = duration.coerceIn(450f, 1600f)
        this.radiusDp = radiusDp.coerceIn(80f, 240f)
        this.waveStyle = waveStyle
        haloCornerPx = cornerRadiusPx + haloOutsetPx
        val key = "$color1Hex|$color2Hex|$color3Hex"
        if (key != lastColorKey) {
            lastColorKey = key
            waveC1 = parseColorSafe(color1Hex, "#00F5FF")
            waveC2 = parseColorSafe(color2Hex, "#7B61FF")
            waveC3 = parseColorSafe(color3Hex, "#FF2CF5")
            rebuildUnitShaders()
        }
    }

    private fun rebuildUnitShaders() {
        val c1 = waveC1
        val c2 = waveC2
        val c3 = waveC3
        waveGradientPaint.shader = RadialGradient(
            0f, 0f, 1f,
            intArrayOf(
                Color.argb(55, Color.red(c1), Color.green(c1), Color.blue(c1)),
                Color.argb(150, Color.red(c2), Color.green(c2), Color.blue(c2)),
                Color.argb(225, Color.red(c1), Color.green(c1), Color.blue(c1)),
                Color.argb(120, Color.red(c3), Color.green(c3), Color.blue(c3)),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.35f, 0.68f, 0.88f, 1f),
            Shader.TileMode.CLAMP
        )
        ringPaint.shader = RadialGradient(
            0f, 0f, 1f,
            intArrayOf(
                Color.TRANSPARENT,
                Color.argb(25, Color.red(c2), Color.green(c2), Color.blue(c2)),
                Color.argb(240, Color.red(c1), Color.green(c1), Color.blue(c1)),
                Color.argb(190, Color.red(c3), Color.green(c3), Color.blue(c3)),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.56f, 0.78f, 0.90f, 1f),
            Shader.TileMode.CLAMP
        )
        beamHPaint.shader = LinearGradient(
            -1f, 0f, 1f, 0f,
            intArrayOf(
                Color.TRANSPARENT,
                Color.argb(175, Color.red(c3), Color.green(c3), Color.blue(c3)),
                Color.argb(235, Color.red(c1), Color.green(c1), Color.blue(c1)),
                Color.argb(175, Color.red(c2), Color.green(c2), Color.blue(c2)),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.22f, 0.50f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        beamVPaint.shader = LinearGradient(
            0f, -1f, 0f, 1f,
            intArrayOf(
                Color.TRANSPARENT,
                Color.argb(175, Color.red(c3), Color.green(c3), Color.blue(c3)),
                Color.argb(235, Color.red(c1), Color.green(c1), Color.blue(c1)),
                Color.argb(175, Color.red(c2), Color.green(c2), Color.blue(c2)),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.22f, 0.50f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        rainbowPaint.shader = RadialGradient(
            0f, 0f, 1f,
            intArrayOf(
                Color.argb(120, 0, 245, 255),
                Color.argb(190, 123, 97, 255),
                Color.argb(225, 255, 44, 245),
                Color.argb(180, 255, 196, 0),
                Color.argb(130, 57, 255, 20),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.26f, 0.50f, 0.72f, 0.88f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    private fun parseColorSafe(hex: String, fallback: String): Int {
        return try {
            Color.parseColor(hex)
        } catch (_: Exception) {
            Color.parseColor(fallback)
        }
    }

    fun setKeyRects(rects: List<RectF>, cornerRadiusPx: Float) {
        keyRects = rects
        haloCornerPx = cornerRadiusPx + haloOutsetPx
    }

    fun triggerWave(cx: Float, cy: Float) {
        val style = waveStyle
        val localMaxRadius = radiusDp * density
        val nearby = ArrayList<NearbyKeyGlow>(14)
        for (rect in keyRects) {
            val dx = abs(rect.centerX() - cx)
            val dy = abs(rect.centerY() - cy)
            val dist = when (style) {
                "horizontal" -> {
                    if (dy > rowTolerancePx) continue
                    dx
                }
                "cross" -> {
                    if (dx > rowTolerancePx && dy > rowTolerancePx) continue
                    maxOf(dx, dy)
                }
                else -> hypot(dx.toDouble(), dy.toDouble()).toFloat()
            }
            if (dist <= localMaxRadius) {
                val expanded = RectF(
                    rect.left - haloOutsetPx,
                    rect.top - haloOutsetPx,
                    rect.right + haloOutsetPx,
                    rect.bottom + haloOutsetPx
                )
                val ratio = (dist / localMaxRadius).coerceIn(0f, 1f)
                val color = if (style == "rainbow") {
                    Color.HSVToColor(floatArrayOf((ratio * 300f + 185f) % 360f, 0.92f, 1f))
                } else {
                    blendNeonGradient(ratio)
                }
                nearby.add(NearbyKeyGlow(expanded, dist, 1f - ratio, color))
            }
        }
        pulses.add(WavePulse(cx, cy, SystemClock.uptimeMillis(), localMaxRadius, style, nearby))
        if (pulses.size > 3) {
            pulses.removeAt(0)
        }
        postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (pulses.isEmpty()) return

        val now = SystemClock.uptimeMillis()
        val iter = pulses.iterator()

        while (iter.hasNext()) {
            val p = iter.next()
            val elapsed = (now - p.startMs).toFloat()
            if (elapsed >= durationMs) {
                iter.remove()
                continue
            }

            val t = (elapsed / durationMs).coerceIn(0f, 1f)
            val eased = 1f - (1f - t) * (1f - t) * (1f - t)
            val outerRadius = minRadiusPx + eased * (p.maxRadius - minRadiusPx)
            val fade = ((1f - t) * (1f - t * 0.35f)).coerceIn(0f, 1f)
            val alphaInt = (255 * fade).toInt().coerceIn(0, 255)

            when (p.style) {
                "ring" -> {
                    canvas.save()
                    canvas.translate(p.cx, p.cy)
                    canvas.scale(outerRadius, outerRadius)
                    ringPaint.alpha = alphaInt
                    canvas.drawCircle(0f, 0f, 1f, ringPaint)
                    canvas.restore()
                }
                "horizontal" -> {
                    canvas.save()
                    canvas.translate(p.cx, p.cy)
                    canvas.scale(outerRadius * 1.15f, beamHalfThicknessPx * (1.1f - t * 0.25f))
                    beamHPaint.alpha = alphaInt
                    canvas.drawRect(-1f, -1f, 1f, 1f, beamHPaint)
                    canvas.restore()
                }
                "cross" -> {
                    val armThickness = beamHalfThicknessPx * 0.85f * (1.1f - t * 0.25f)
                    canvas.save()
                    canvas.translate(p.cx, p.cy)
                    canvas.scale(outerRadius, armThickness)
                    beamHPaint.alpha = alphaInt
                    canvas.drawRect(-1f, -1f, 1f, 1f, beamHPaint)
                    canvas.restore()

                    canvas.save()
                    canvas.translate(p.cx, p.cy)
                    canvas.scale(armThickness, outerRadius * 0.85f)
                    beamVPaint.alpha = alphaInt
                    canvas.drawRect(-1f, -1f, 1f, 1f, beamVPaint)
                    canvas.restore()
                }
                "rainbow" -> {
                    canvas.save()
                    canvas.translate(p.cx, p.cy)
                    canvas.scale(outerRadius, outerRadius)
                    rainbowPaint.alpha = alphaInt
                    canvas.drawCircle(0f, 0f, 1f, rainbowPaint)
                    canvas.restore()
                }
                else -> {
                    canvas.save()
                    canvas.translate(p.cx, p.cy)
                    canvas.scale(outerRadius, outerRadius)
                    waveGradientPaint.alpha = alphaInt
                    canvas.drawCircle(0f, 0f, 1f, waveGradientPaint)
                    canvas.restore()
                }
            }

            val crestRatio = if (p.style == "ring") 0.82f else 0.68f
            val localBand = if (p.style == "ring") bandWidthPx * 0.62f else bandWidthPx
            val crestRadius = outerRadius * crestRatio
            for (nk in p.nearbyKeys) {
                val diff = abs(nk.dist - crestRadius)
                if (diff < localBand) {
                    val strength = (1f - diff / localBand) * fade * nk.radialFalloff
                    underKeyGlowPaint.color = nk.color
                    underKeyGlowPaint.alpha = (220 * strength).toInt()
                    canvas.drawRoundRect(nk.rect, haloCornerPx, haloCornerPx, underKeyGlowPaint)
                }
            }
        }

        if (pulses.isNotEmpty()) {
            postInvalidateOnAnimation()
        }
    }

    private fun blendNeonGradient(ratio: Float): Int {
        return if (ratio < 0.5f) {
            val k = ratio * 2f
            Color.rgb(
                (Color.red(waveC1) + (Color.red(waveC2) - Color.red(waveC1)) * k).toInt(),
                (Color.green(waveC1) + (Color.green(waveC2) - Color.green(waveC1)) * k).toInt(),
                (Color.blue(waveC1) + (Color.blue(waveC2) - Color.blue(waveC1)) * k).toInt()
            )
        } else {
            val k = (ratio - 0.5f) * 2f
            Color.rgb(
                (Color.red(waveC2) + (Color.red(waveC3) - Color.red(waveC2)) * k).toInt(),
                (Color.green(waveC2) + (Color.green(waveC3) - Color.green(waveC2)) * k).toInt(),
                (Color.blue(waveC2) + (Color.blue(waveC3) - Color.blue(waveC2)) * k).toInt()
            )
        }
    }
}
