package com.example.keyboard.system_keyboard

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

interface KeyboardPanelHost {
    val prefs: KeyboardPreferences
    val gifRepository: GifRepository
    val aiEngine: AiKeyboardEngine
    val resolvedTheme: ResolvedTheme
    val keyboardConfig: KeyboardConfig
    val currentEditorInfo: EditorInfo?

    fun getCurrentTextContext(): String
    fun insertTextToEditor(text: String)
    fun replaceCurrentSentenceOrInsert(text: String)
    fun sendMediaUrl(url: String, isSticker: Boolean)
    fun openInternalSearch(placeholder: String, initialQuery: String, onQueryChanged: (String) -> Unit)
    fun closeInternalSearch()
    fun isInternalSearchActive(): Boolean
    fun rebuildUi()
    fun switchPanel(panel: KeyboardPanelMode)
    fun performTapFeedback(view: View)
    fun cycleLanguage()
}

enum class KeyboardPanelMode {
    ALPHA,
    HANDWRITING,
    AI,
    EMOJI,
    GIF,
    STICKERS,
    CLIPBOARD,
    FUN,
    QUICK_SETTINGS
}

object PanelBuilders {

    private val mainHandler = Handler(Looper.getMainLooper())

    // --- 1. AI ASSISTANT PANEL ---
    class AiPanelState {
        var selectedMode: AiFeatureMode = AiFeatureMode.SMART_REPLY
        var selectedTone: String = "Friendly"
        var selectedLang: String = "Hindi"
        var selectedApp: String = "WhatsApp"
        var customPrompt: String = ""
        var isLoading: Boolean = false
        var lastResults: List<String> = emptyList()
        var statusNote: String? = null
        var usedCloud: Boolean = false
    }

    fun buildAiPanel(context: Context, host: KeyboardPanelHost, state: AiPanelState): View {
        val theme = host.resolvedTheme
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 5.2f)
            setPadding(12, 4, 12, 6)
        }

        // Top action chips
        val actions = listOf(
            AiFeatureMode.SMART_REPLY to "✨ Smart Reply",
            AiFeatureMode.FIX_GRAMMAR to "✓ Fix Grammar",
            AiFeatureMode.REWRITE_TONE to "🎭 Tone",
            AiFeatureMode.TRANSLATE to "🌐 Translate",
            AiFeatureMode.SHORTEN to "✂ Shorten",
            AiFeatureMode.EXPAND to "➕ Expand",
            AiFeatureMode.MESSAGE_GENERATOR to "💬 App Msg",
            AiFeatureMode.EMOJI_SUGGEST to "😊 Emojis"
        )

        val actionScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 36)).apply {
                bottomMargin = dp(context, 6)
            }
        }
        val actionRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        for ((mode, label) in actions) {
            val active = state.selectedMode == mode
            val chip = createChip(context, label, active, theme) {
                host.performTapFeedback(it)
                state.selectedMode = mode
                triggerAiRun(context, host, state)
            }
            actionRow.addView(chip)
        }
        actionScroll.addView(actionRow)
        root.addView(actionScroll)

        // Secondary option bar (Tone / Language / App) or Custom Prompt bar
        val subRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 34)).apply {
                bottomMargin = dp(context, 6)
            }
        }

        val optionsScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        }
        val optionsInner = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }

        when (state.selectedMode) {
            AiFeatureMode.REWRITE_TONE -> {
                listOf("Professional", "Casual", "Friendly", "Funny", "Formal", "Savage", "Polite").forEach { tone ->
                    optionsInner.addView(createChip(context, tone, state.selectedTone == tone, theme) {
                        state.selectedTone = tone
                        triggerAiRun(context, host, state)
                    })
                }
            }
            AiFeatureMode.TRANSLATE -> {
                listOf("Hindi", "Hinglish", "Spanish", "French", "German", "Arabic").forEach { lang ->
                    optionsInner.addView(createChip(context, lang, state.selectedLang == lang, theme) {
                        state.selectedLang = lang
                        triggerAiRun(context, host, state)
                    })
                }
            }
            AiFeatureMode.MESSAGE_GENERATOR -> {
                listOf("WhatsApp", "Instagram", "Telegram", "Email").forEach { app ->
                    optionsInner.addView(createChip(context, app, state.selectedApp == app, theme) {
                        state.selectedApp = app
                        triggerAiRun(context, host, state)
                    })
                }
            }
            else -> {
                val promptLabel = if (state.customPrompt.isBlank()) "🔍 Tap to type custom AI prompt..." else "Prompt: ${state.customPrompt}"
                val promptBtn = createChip(context, promptLabel, state.customPrompt.isNotBlank(), theme) {
                    host.openInternalSearch("Type AI prompt or message...", state.customPrompt) { q ->
                        state.customPrompt = q
                    }
                }
                optionsInner.addView(promptBtn)
            }
        }
        optionsScroll.addView(optionsInner)
        subRow.addView(optionsScroll)

        val runBtn = createChip(context, "▶ Run", true, theme) {
            host.closeInternalSearch()
            triggerAiRun(context, host, state)
        }
        subRow.addView(runBtn)
        root.addView(subRow)

        // Status / Privacy / Source banner
        val sensitive = PrivacyGuard.isPasswordOrSensitiveField(host.currentEditorInfo)
        val statusText = when {
            sensitive -> "🛡 Privacy Shield Active: AI disabled on password/payment fields"
            state.statusNote != null -> "${if (state.usedCloud) "☁️ Cloud AI" else "⚡ ${state.statusNote}"}"
            else -> if (host.keyboardConfig.aiApiKey.isNotBlank() && host.keyboardConfig.aiCloudEnabled) "☁️ Cloud AI Ready" else "⚡ Offline Smart AI Ready"
        }
        val statusView = TextView(context).apply {
            text = statusText
            textSize = 11f
            setTextColor(theme.mutedText)
            setPadding(4, 0, 4, 6)
        }
        root.addView(statusView)

        // Results area
        if (state.isLoading) {
            val loaderBox = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            }
            loaderBox.addView(ProgressBar(context))
            loaderBox.addView(TextView(context).apply {
                text = "Thinking..."
                setTextColor(theme.mutedText)
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding(0, 8, 0, 0)
            })
            root.addView(loaderBox)
        } else {
            val scroll = ScrollView(context).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            }
            val listLayout = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

            if (state.lastResults.isEmpty()) {
                val emptyText = if (sensitive) {
                    "Sensitive input field detected. AI never reads passwords or card numbers."
                } else {
                    "Type in your chat or tap ▶ Run to generate AI suggestions."
                }
                listLayout.addView(TextView(context).apply {
                    text = emptyText
                    setTextColor(theme.mutedText)
                    textSize = 13f
                    gravity = Gravity.CENTER
                    setPadding(16, 28, 16, 16)
                })
            } else {
                for (result in state.lastResults) {
                    val card = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = KeyboardThemeRenderer.createPillDrawable(theme.panelSurface, theme.borderColor, dp(context, 12).toFloat())
                        setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                            bottomMargin = dp(context, 8)
                        }
                    }
                    val tv = TextView(context).apply {
                        text = result
                        setTextColor(theme.keyText)
                        textSize = 13.5f
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    val actionTag = TextView(context).apply {
                        text = if (state.selectedMode == AiFeatureMode.FIX_GRAMMAR ||
                            state.selectedMode == AiFeatureMode.REWRITE_TONE ||
                            state.selectedMode == AiFeatureMode.SHORTEN ||
                            state.selectedMode == AiFeatureMode.EXPAND ||
                            state.selectedMode == AiFeatureMode.TRANSLATE
                        ) "Replace" else "Insert"
                        textSize = 11f
                        setTextColor(theme.glowColor)
                        typeface = Typeface.DEFAULT_BOLD
                        setPadding(12, 4, 4, 4)
                    }
                    card.addView(tv)
                    card.addView(actionTag)
                    card.setOnClickListener {
                        host.performTapFeedback(it)
                        if (actionTag.text == "Replace" && state.customPrompt.isBlank()) {
                            host.replaceCurrentSentenceOrInsert(result)
                        } else {
                            host.insertTextToEditor(result)
                        }
                    }
                    listLayout.addView(card)
                }
            }
            scroll.addView(listLayout)
            root.addView(scroll)
        }

        return root
    }

    fun triggerAiRun(context: Context, host: KeyboardPanelHost, state: AiPanelState) {
        val option = when (state.selectedMode) {
            AiFeatureMode.REWRITE_TONE -> state.selectedTone
            AiFeatureMode.TRANSLATE -> state.selectedLang
            AiFeatureMode.MESSAGE_GENERATOR -> state.selectedApp
            else -> ""
        }
        val contextText = state.customPrompt.ifBlank {
            host.getCurrentTextContext().ifBlank {
                host.prefs.getClipboardHistory().firstOrNull()?.text ?: ""
            }
        }
        state.isLoading = true
        host.rebuildUi()

        host.aiEngine.process(state.selectedMode, contextText, option, host.currentEditorInfo) { resp ->
            mainHandler.post {
                state.isLoading = false
                state.lastResults = resp.results
                state.usedCloud = resp.usedCloud
                state.statusNote = resp.note
                host.rebuildUi()
            }
        }
    }

    // --- 2. ADVANCED EMOJI PANEL ---
    class EmojiPanelState {
        var currentCategory: String = "🙂"
        var searchQuery: String = ""
        var comboDraft: String = ""
        var buildingCombo: Boolean = false
    }

    fun buildEmojiPanel(context: Context, host: KeyboardPanelHost, state: EmojiPanelState): View {
        val theme = host.resolvedTheme
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 5.2f)
            setPadding(8, 2, 8, 4)
        }

        // Search + Custom Combo Bar
        val topBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 34)).apply {
                bottomMargin = dp(context, 6)
            }
        }
        val searchBtn = TextView(context).apply {
            text = if (state.searchQuery.isBlank()) "🔍 Search emojis..." else "🔍 ${state.searchQuery}"
            textSize = 13f
            setTextColor(if (state.searchQuery.isBlank()) theme.mutedText else theme.keyText)
            gravity = Gravity.CENTER_VERTICAL
            background = KeyboardThemeRenderer.createPillDrawable(theme.panelSurface, theme.borderColor, dp(context, 16).toFloat())
            setPadding(dp(context, 12), 0, dp(context, 12), 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                rightMargin = dp(context, 6)
            }
            setOnClickListener {
                host.openInternalSearch("Search emojis...", state.searchQuery) { q ->
                    state.searchQuery = q
                }
            }
        }
        topBar.addView(searchBtn)

        if (state.searchQuery.isNotBlank()) {
            topBar.addView(createChip(context, "✕", false, theme) {
                state.searchQuery = ""
                host.closeInternalSearch()
                host.rebuildUi()
            })
        } else {
            topBar.addView(createChip(context, if (state.buildingCombo) "Save Combo" else "+ Combo", state.buildingCombo, theme) {
                if (state.buildingCombo) {
                    if (state.comboDraft.isNotBlank()) {
                        val list = host.prefs.getCustomEmojiCombos().toMutableList()
                        list.remove(state.comboDraft)
                        list.add(0, state.comboDraft)
                        host.prefs.saveCustomEmojiCombos(list)
                        Toast.makeText(context, "Combo saved!", Toast.LENGTH_SHORT).show()
                    }
                    state.comboDraft = ""
                    state.buildingCombo = false
                    state.currentCategory = "🧩"
                } else {
                    state.buildingCombo = true
                    state.comboDraft = ""
                }
                host.rebuildUi()
            })
        }
        root.addView(topBar)

        if (state.buildingCombo) {
            val draftBar = TextView(context).apply {
                text = if (state.comboDraft.isEmpty()) "Tap emojis below to build combo, then tap Save Combo" else "Combo: ${state.comboDraft}"
                textSize = 14f
                setTextColor(theme.glowColor)
                gravity = Gravity.CENTER
                setPadding(8, 4, 8, 6)
            }
            root.addView(draftBar)
        }

        // Category tabs (when not searching)
        if (state.searchQuery.isBlank()) {
            val catRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 32)).apply {
                    bottomMargin = dp(context, 4)
                }
            }
            for (icon in EmojiRepository.categories) {
                val active = icon == state.currentCategory
                val tab = TextView(context).apply {
                    text = icon
                    gravity = Gravity.CENTER
                    textSize = 16f
                    background = if (active) KeyboardThemeRenderer.createPillDrawable(theme.chipBg, theme.glowColor, dp(context, 10).toFloat()) else ColorDrawable(Color.TRANSPARENT)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                    setOnClickListener {
                        host.performTapFeedback(it)
                        state.currentCategory = icon
                        host.rebuildUi()
                    }
                }
                catRow.addView(tab)
            }
            root.addView(catRow)
        }

        val emojis = if (state.searchQuery.isNotBlank()) {
            EmojiRepository.searchEmojis(state.searchQuery)
        } else {
            EmojiRepository.getEmojisForCategory(state.currentCategory, host.prefs)
        }

        if (emojis.isEmpty()) {
            root.addView(TextView(context).apply {
                text = "No emojis found for \"${state.searchQuery}\""
                setTextColor(theme.mutedText)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            })
            return root
        }

        val cols = if (state.currentCategory == "🧩" && state.searchQuery.isBlank()) 4 else 7
        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val grid = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        for (row in emojis.chunked(cols)) {
            val rowLayout = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    setMargins(0, 4, 0, 4)
                }
            }
            for (emoji in row) {
                val btn = Button(context).apply {
                    text = emoji
                    textSize = if (cols == 4) 20f else 25f
                    background = ColorDrawable(Color.TRANSPARENT)
                    stateListAnimator = null
                    setPadding(0, 6, 0, 6)
                    minWidth = 0
                    minimumWidth = 0
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    setOnClickListener { v ->
                        host.performTapFeedback(v)
                        v.animate().scaleX(1.25f).scaleY(1.25f).setDuration(60).withEndAction {
                            v.animate().scaleX(1f).scaleY(1f).setDuration(80).start()
                        }.start()
                        if (state.buildingCombo) {
                            state.comboDraft += emoji
                            host.rebuildUi()
                        } else {
                            host.prefs.recordEmojiUse(emoji)
                            host.insertTextToEditor(emoji)
                        }
                    }
                    setOnLongClickListener {
                        val fav = host.prefs.toggleFavoriteEmoji(emoji)
                        Toast.makeText(context, if (fav) "Added $emoji to Favorites" else "Removed from Favorites", Toast.LENGTH_SHORT).show()
                        true
                    }
                }
                rowLayout.addView(btn)
            }
            repeat(cols - row.size) {
                rowLayout.addView(View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
            }
            grid.addView(rowLayout)
        }
        scroll.addView(grid)
        root.addView(scroll)
        return root
    }

    // --- 3. GIF & STICKER DISCOVERY PANEL ---
    class GifPanelState {
        var currentCategory: String = "Trending"
        var currentStickerCategory: String = "Trending Stickers"
        var searchQuery: String = ""
        var items: List<GifItem> = emptyList()
        var isLoading: Boolean = false
        var errorNote: String? = null
        var loadedKey: String = ""
    }

    fun buildGifPanel(context: Context, host: KeyboardPanelHost, state: GifPanelState, isStickerMode: Boolean): View {
        val theme = host.resolvedTheme
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 5.2f)
            setPadding(8, 2, 8, 4)
        }

        // Top search bar
        val searchRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 34)).apply {
                bottomMargin = dp(context, 6)
            }
        }
        val searchLabel = if (state.searchQuery.isBlank()) {
            if (isStickerMode) "🔍 Search stickers..." else "🔍 Search trending GIFs, memes..."
        } else {
            "🔍 ${state.searchQuery}"
        }
        val searchBox = TextView(context).apply {
            text = searchLabel
            textSize = 13f
            setTextColor(if (state.searchQuery.isBlank()) theme.mutedText else theme.keyText)
            gravity = Gravity.CENTER_VERTICAL
            background = KeyboardThemeRenderer.createPillDrawable(theme.panelSurface, theme.borderColor, dp(context, 16).toFloat())
            setPadding(dp(context, 12), 0, dp(context, 12), 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                rightMargin = dp(context, 6)
            }
            setOnClickListener {
                host.openInternalSearch("Search GIFs & memes...", state.searchQuery) { q ->
                    state.searchQuery = q
                    state.loadedKey = ""
                }
            }
        }
        searchRow.addView(searchBox)
        if (state.searchQuery.isNotBlank()) {
            searchRow.addView(createChip(context, "✕", false, theme) {
                state.searchQuery = ""
                state.loadedKey = ""
                host.closeInternalSearch()
                loadGifItems(host, state, isStickerMode)
            })
        }
        root.addView(searchRow)

        // Category pills
        val categories = if (isStickerMode) GifRepository.stickerCategories else GifRepository.gifCategories
        val activeCat = if (isStickerMode) state.currentStickerCategory else state.currentCategory
        val catScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 32)).apply {
                bottomMargin = dp(context, 6)
            }
        }
        val catRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        for (cat in categories) {
            catRow.addView(createChip(context, cat, state.searchQuery.isBlank() && cat == activeCat, theme) {
                host.performTapFeedback(it)
                state.searchQuery = ""
                if (isStickerMode) state.currentStickerCategory = cat else state.currentCategory = cat
                state.loadedKey = ""
                loadGifItems(host, state, isStickerMode)
            })
        }
        catScroll.addView(catRow)
        root.addView(catScroll)

        // Load data if needed
        val expectedKey = "${isStickerMode}|$activeCat|${state.searchQuery}"
        if (state.loadedKey != expectedKey && !state.isLoading) {
            loadGifItems(host, state, isStickerMode)
        }

        if (!state.errorNote.isNullOrBlank()) {
            root.addView(TextView(context).apply {
                text = state.errorNote
                textSize = 11f
                setTextColor(theme.mutedText)
                setPadding(4, 0, 4, 4)
            })
        }

        if (state.isLoading) {
            val box = LinearLayout(context).apply {
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            }
            box.addView(ProgressBar(context))
            root.addView(box)
            return root
        }

        if (state.items.isEmpty()) {
            val emptyBox = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            }
            emptyBox.addView(TextView(context).apply {
                text = if (activeCat == "Favorites") "Tap ❤️ on any GIF or sticker to save it here!" else "No GIFs found. Try another keyword."
                setTextColor(theme.mutedText)
                gravity = Gravity.CENTER
                setPadding(16, 16, 16, 8)
            })
            emptyBox.addView(createChip(context, "↻ Retry", true, theme) {
                state.loadedKey = ""
                loadGifItems(host, state, isStickerMode)
            })
            root.addView(emptyBox)
            return root
        }

        val cols = if (isStickerMode) 3 else 2
        val itemHeight = if (isStickerMode) dp(context, 92) else dp(context, 108)
        val favSet = host.prefs.getFavoriteGifs().toSet()

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val grid = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        for (rowItems in state.items.chunked(cols)) {
            val rowLayout = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, itemHeight).apply {
                    bottomMargin = dp(context, 6)
                }
            }
            for (gif in rowItems) {
                val card = FrameLayout(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                        setMargins(dp(context, 3), 0, dp(context, 3), 0)
                    }
                    background = KeyboardThemeRenderer.createPillDrawable(theme.panelSurface, theme.borderColor, dp(context, 10).toFloat())
                    clipToOutline = true
                }

                val img = ImageView(context).apply {
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                    scaleType = if (isStickerMode) ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP
                    Glide.with(context)
                        .asGif()
                        .load(gif.url)
                        .diskCacheStrategy(DiskCacheStrategy.ALL)
                        .into(this)
                }
                card.addView(img)

                // Title badge bottom-left
                val titleBadge = TextView(context).apply {
                    text = gif.title
                    textSize = 10f
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setTextColor(Color.WHITE)
                    setBackgroundColor(Color.parseColor("#88000000"))
                    setPadding(8, 3, 8, 3)
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
                }
                card.addView(titleBadge)

                // Favorite heart button top-right
                val isFav = favSet.contains(gif.url)
                val favBtn = TextView(context).apply {
                    text = if (isFav) "❤️" else "🤍"
                    textSize = 14f
                    setBackgroundColor(Color.parseColor("#66000000"))
                    setPadding(8, 4, 8, 4)
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END)
                    setOnClickListener {
                        host.performTapFeedback(it)
                        val added = host.prefs.toggleFavoriteGif(gif.url)
                        text = if (added) "❤️" else "🤍"
                    }
                }
                card.addView(favBtn)

                card.setOnClickListener {
                    host.performTapFeedback(it)
                    host.prefs.recordGifUse(gif.url)
                    host.sendMediaUrl(gif.url, gif.isSticker)
                }

                rowLayout.addView(card)
            }
            repeat(cols - rowItems.size) {
                rowLayout.addView(View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                })
            }
            grid.addView(rowLayout)
        }

        scroll.addView(grid)
        root.addView(scroll)
        return root
    }

    private fun loadGifItems(host: KeyboardPanelHost, state: GifPanelState, isStickerMode: Boolean) {
        val activeCat = if (isStickerMode) state.currentStickerCategory else state.currentCategory
        val key = "${isStickerMode}|$activeCat|${state.searchQuery}"
        state.loadedKey = key
        state.errorNote = null

        if (state.searchQuery.isNotBlank()) {
            state.isLoading = true
            host.rebuildUi()
            host.gifRepository.search(state.searchQuery, isStickerMode) { results, note ->
                mainHandler.post {
                    state.isLoading = false
                    state.items = results
                    state.errorNote = note
                    host.rebuildUi()
                }
            }
            return
        }

        if (activeCat == "Trending" || activeCat == "Trending Stickers") {
            val instant = host.gifRepository.getItemsForCategory(activeCat, isStickerMode)
            state.items = instant
            if (host.keyboardConfig.giphyApiKey.isNotBlank() || host.keyboardConfig.tenorApiKey.isNotBlank()) {
                host.gifRepository.fetchTrendingRemote(isStickerMode) { results, note ->
                    mainHandler.post {
                        state.items = results
                        state.errorNote = note
                        host.rebuildUi()
                    }
                }
            }
            return
        }

        state.items = host.gifRepository.getItemsForCategory(activeCat, isStickerMode)
    }

    // --- 4. CLIPBOARD, TEMPLATES & QUICK PRODUCTIVITY PANEL ---
    class ClipboardPanelState {
        var tab: String = "Clipboard"
    }

    fun buildClipboardPanel(context: Context, host: KeyboardPanelHost, state: ClipboardPanelState): View {
        val theme = host.resolvedTheme
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 5.2f)
            setPadding(10, 4, 10, 6)
        }

        // Sub-tabs + Quick Date/Time chips
        val tabRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 34)).apply {
                bottomMargin = dp(context, 6)
            }
        }
        listOf("Clipboard", "Templates", "Shortcuts").forEach { tab ->
            tabRow.addView(createChip(context, tab, state.tab == tab, theme) {
                state.tab = tab
                host.rebuildUi()
            })
        }
        tabRow.addView(View(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        })
        tabRow.addView(createChip(context, "📅 Date", false, theme) {
            host.insertTextToEditor(SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date()))
        })
        tabRow.addView(createChip(context, "⏰ Time", false, theme) {
            host.insertTextToEditor(SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date()))
        })
        root.addView(tabRow)

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        when (state.tab) {
            "Clipboard" -> {
                val clips = host.prefs.getClipboardHistory()
                if (clips.isEmpty()) {
                    list.addView(TextView(context).apply {
                        text = "Clipboard is empty. Copy any text to see it here (sensitive data is automatically skipped)."
                        setTextColor(theme.mutedText)
                        gravity = Gravity.CENTER
                        setPadding(16, 24, 16, 16)
                    })
                } else {
                    val clearBtn = createChip(context, "🗑 Clear Unpinned", false, theme) {
                        host.prefs.clearClipboardHistory(keepPinned = true)
                        host.rebuildUi()
                    }
                    list.addView(clearBtn.apply {
                        (layoutParams as? LinearLayout.LayoutParams)?.bottomMargin = dp(context, 6)
                    })
                    for (clip in clips) {
                        val card = LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            background = KeyboardThemeRenderer.createPillDrawable(theme.panelSurface, theme.borderColor, dp(context, 10).toFloat())
                            setPadding(dp(context, 10), dp(context, 8), dp(context, 10), dp(context, 8))
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                                bottomMargin = dp(context, 6)
                            }
                        }
                        val textView = TextView(context).apply {
                            text = clip.text
                            maxLines = 2
                            ellipsize = TextUtils.TruncateAt.END
                            setTextColor(theme.keyText)
                            textSize = 13f
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                            setOnClickListener {
                                host.performTapFeedback(it)
                                host.insertTextToEditor(clip.text)
                            }
                        }
                        val pinBtn = TextView(context).apply {
                            text = if (clip.pinned) "📌" else "📍"
                            textSize = 15f
                            setPadding(10, 4, 10, 4)
                            setOnClickListener {
                                host.prefs.togglePinClipboard(clip.id)
                                host.rebuildUi()
                            }
                        }
                        val delBtn = TextView(context).apply {
                            text = "✕"
                            textSize = 14f
                            setTextColor(theme.mutedText)
                            setPadding(8, 4, 4, 4)
                            setOnClickListener {
                                host.prefs.deleteClipboardEntry(clip.id)
                                host.rebuildUi()
                            }
                        }
                        card.addView(textView)
                        card.addView(pinBtn)
                        card.addView(delBtn)
                        list.addView(card)
                    }
                }
            }
            "Templates" -> {
                for (tpl in host.prefs.getTemplates()) {
                    val card = LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        background = KeyboardThemeRenderer.createPillDrawable(theme.panelSurface, theme.borderColor, dp(context, 10).toFloat())
                        setPadding(dp(context, 10), dp(context, 8), dp(context, 10), dp(context, 8))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                            bottomMargin = dp(context, 6)
                        }
                        setOnClickListener {
                            host.performTapFeedback(it)
                            host.insertTextToEditor(tpl.content)
                        }
                    }
                    card.addView(TextView(context).apply {
                        text = "${tpl.title} • ${tpl.category}"
                        textSize = 12f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(theme.glowColor)
                    })
                    card.addView(TextView(context).apply {
                        text = tpl.content
                        textSize = 13f
                        maxLines = 2
                        ellipsize = TextUtils.TruncateAt.END
                        setTextColor(theme.keyText)
                    })
                    list.addView(card)
                }
            }
            "Shortcuts" -> {
                for ((trigger, expansion) in host.prefs.getShortcuts()) {
                    val card = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = KeyboardThemeRenderer.createPillDrawable(theme.panelSurface, theme.borderColor, dp(context, 10).toFloat())
                        setPadding(dp(context, 10), dp(context, 8), dp(context, 10), dp(context, 8))
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                            bottomMargin = dp(context, 6)
                        }
                        setOnClickListener {
                            host.performTapFeedback(it)
                            host.insertTextToEditor(expansion)
                        }
                    }
                    card.addView(TextView(context).apply {
                        text = trigger
                        textSize = 13f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(theme.glowColor)
                        setPadding(0, 0, 12, 0)
                    })
                    card.addView(TextView(context).apply {
                        text = expansion
                        textSize = 13f
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        setTextColor(theme.keyText)
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    list.addView(card)
                }
            }
        }

        scroll.addView(list)
        root.addView(scroll)
        return root
    }

    // --- 5. FUN & ENTERTAINMENT REPLIES PANEL ---
    class FunPanelState {
        var category: String = "Funny Replies"
    }

    fun buildFunPanel(context: Context, host: KeyboardPanelHost, state: FunPanelState): View {
        val theme = host.resolvedTheme
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 5.2f)
            setPadding(10, 4, 10, 6)
        }

        val catScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 34)).apply {
                bottomMargin = dp(context, 6)
            }
        }
        val catRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        for (cat in FunContentRepository.categories.keys) {
            catRow.addView(createChip(context, cat, state.category == cat, theme) {
                host.performTapFeedback(it)
                state.category = cat
                host.rebuildUi()
            })
        }
        catScroll.addView(catRow)
        root.addView(catScroll)

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val items = FunContentRepository.categories[state.category] ?: emptyList()

        for (line in items) {
            val card = TextView(context).apply {
                text = line
                textSize = 13.5f
                setTextColor(theme.keyText)
                background = KeyboardThemeRenderer.createPillDrawable(theme.panelSurface, theme.borderColor, dp(context, 10).toFloat())
                setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(context, 6)
                }
                setOnClickListener {
                    host.performTapFeedback(it)
                    host.insertTextToEditor(line)
                }
            }
            list.addView(card)
        }
        scroll.addView(list)
        root.addView(scroll)
        return root
    }

    // --- 6. QUICK CUSTOMIZE / PRIVACY SETTINGS PANEL ---
    fun buildQuickSettingsPanel(context: Context, host: KeyboardPanelHost): View {
        val theme = host.resolvedTheme
        val cfg = host.keyboardConfig
        val root = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 5.2f)
            setPadding(12, 4, 12, 6)
        }
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        // Quick Theme Pills
        col.addView(TextView(context).apply {
            text = "Quick Themes"
            textSize = 12f
            setTextColor(theme.mutedText)
            setPadding(2, 2, 2, 6)
        })
        val themeScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 34)).apply {
                bottomMargin = dp(context, 8)
            }
        }
        val themeRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val presets = listOf(
            "default_standard" to "Default",
            "neon_wave" to "Neon Wave",
            "neon_cyan" to "Neon Cyan",
            "neon_green" to "Neon Green",
            "cyberpunk" to "Cyberpunk",
            "blood_red" to "Blood Red",
            "minimal_light" to "Light",
            "midnight_oled" to "OLED",
            "sunset_gradient" to "Sunset",
            "ocean_wave" to "Ocean",
            "aurora" to "Aurora",
            "rose_gold" to "Rose Gold"
        )
        for ((id, label) in presets) {
            themeRow.addView(createChip(context, label, !cfg.useCustomTheme && cfg.theme == id, theme) {
                host.prefs.setTheme(id)
                host.rebuildUi()
            })
        }
        themeScroll.addView(themeRow)
        col.addView(themeScroll)

        // Toggle Grid (2 columns)
        val toggles = listOf(
            Triple("🔢 Number Row", cfg.showNumberRow) {
                host.prefs.setBoolean("showNumberRow", !cfg.showNumberRow)
                host.rebuildUi()
            },
            Triple("✓ Auto-Correct", cfg.autoCorrectEnabled) {
                host.prefs.setBoolean("autoCorrectEnabled", !cfg.autoCorrectEnabled)
                host.rebuildUi()
            },
            Triple("〰 Swipe Typing", cfg.swipeTypingEnabled) {
                host.prefs.setBoolean("swipeTypingEnabled", !cfg.swipeTypingEnabled)
                host.rebuildUi()
            },
            Triple("🔊 Key Sound", cfg.soundEnabled) {
                host.prefs.setBoolean("soundEnabled", !cfg.soundEnabled)
                host.rebuildUi()
            },
            Triple("📳 Vibration", cfg.hapticEnabled) {
                host.prefs.setBoolean("hapticEnabled", !cfg.hapticEnabled)
                host.rebuildUi()
            },
            Triple("🕵 Incognito Mode", cfg.incognitoMode) {
                host.prefs.setBoolean("incognitoMode", !cfg.incognitoMode)
                host.rebuildUi()
            }
        )

        for (pair in toggles.chunked(2)) {
            val r = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 38)).apply {
                    bottomMargin = dp(context, 6)
                }
            }
            for ((label, enabled, onClick) in pair) {
                val pill = TextView(context).apply {
                    text = "$label: ${if (enabled) "ON" else "OFF"}"
                    textSize = 12f
                    gravity = Gravity.CENTER
                    setTextColor(if (enabled) theme.glowColor else theme.mutedText)
                    background = KeyboardThemeRenderer.createPillDrawable(theme.panelSurface, if (enabled) theme.glowColor else theme.borderColor, dp(context, 10).toFloat())
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                        setMargins(4, 0, 4, 0)
                    }
                    setOnClickListener {
                        host.performTapFeedback(it)
                        onClick()
                    }
                }
                r.addView(pill)
            }
            col.addView(r)
        }

        // Height + Language + Open Companion App row
        val bottomRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 38)).apply {
                topMargin = dp(context, 4)
            }
        }
        bottomRow.addView(createChip(context, "↕ Height -", false, theme) {
            host.prefs.setFloat("keyboardHeightDp", (cfg.keyboardHeightDp - 20f).coerceIn(260f, 400f))
            host.rebuildUi()
        })
        bottomRow.addView(createChip(context, "↕ Height +", false, theme) {
            host.prefs.setFloat("keyboardHeightDp", (cfg.keyboardHeightDp + 20f).coerceIn(260f, 400f))
            host.rebuildUi()
        })
        bottomRow.addView(createChip(context, "🌐 Lang", false, theme) {
            host.cycleLanguage()
        })
        bottomRow.addView(createChip(context, "⚙ Studio", true, theme) {
            val intent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        })
        col.addView(bottomRow)

        root.addView(col)
        return root
    }

    private fun createChip(
        context: Context,
        label: String,
        active: Boolean,
        theme: ResolvedTheme,
        onClick: (View) -> Unit
    ): TextView {
        return TextView(context).apply {
            text = label
            textSize = 12f
            gravity = Gravity.CENTER
            typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            setTextColor(if (active) theme.glowColor else theme.keyText)
            background = KeyboardThemeRenderer.createPillDrawable(
                if (active) theme.chipBg else theme.panelSurface,
                if (active) theme.glowColor else theme.borderColor,
                dp(context, 16).toFloat()
            )
            setPadding(dp(context, 12), dp(context, 6), dp(context, 12), dp(context, 6))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT).apply {
                rightMargin = dp(context, 6)
            }
            setOnClickListener(onClick)
        }
    }

    private fun dp(context: Context, value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }
}
