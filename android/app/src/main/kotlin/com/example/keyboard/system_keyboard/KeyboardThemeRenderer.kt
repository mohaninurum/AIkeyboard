package com.example.keyboard.system_keyboard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import java.io.File
import kotlin.math.roundToInt

data class ResolvedTheme(
    val id: String,
    val keyboardBg: Int,
    val keyboardBgEnd: Int,
    val useGradient: Boolean,
    val keyBg: Int,
    val keyText: Int,
    val borderColor: Int,
    val glowColor: Int,
    val panelSurface: Int,
    val chipBg: Int,
    val mutedText: Int,
    val isLight: Boolean
)

object KeyboardThemeRenderer {

    private var cachedBgPath: String? = null
    private var cachedBgModTime: Long = -1L
    private var cachedBgBitmap: Bitmap? = null

    private fun loadCachedBackgroundBitmap(path: String): Bitmap? {
        return try {
            val file = File(path)
            if (!file.exists()) {
                cachedBgPath = null
                cachedBgBitmap = null
                return null
            }
            val mod = file.lastModified()
            if (cachedBgPath == path && cachedBgModTime == mod && cachedBgBitmap?.isRecycled == false) {
                return cachedBgBitmap
            }
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null
            var sample = 1
            while (boundsOpts.outWidth / sample > 1440 || boundsOpts.outHeight / sample > 1080) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val bmp = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
            if (bmp != null) {
                cachedBgPath = path
                cachedBgModTime = mod
                cachedBgBitmap = bmp
            }
            bmp
        } catch (_: Throwable) {
            null
        }
    }

    fun resolve(config: KeyboardConfig): ResolvedTheme {
        if (config.useCustomTheme) {
            val bg = safeParseColor(config.customBgColor, "#0A0F1E")
            val bgEnd = safeParseColor(config.customBgGradientEnd, "#1C1033")
            val keyBg = safeParseColor(config.customKeyBgColor, "#182238")
            val keyText = safeParseColor(config.customKeyTextColor, "#FFFFFF")
            val border = safeParseColor(config.customBorderColor, "#335588")
            val glow = safeParseColor(config.customGlowColor, "#00E5FF")
            val light = isLightColor(bg)
            return ResolvedTheme(
                id = "custom",
                keyboardBg = bg,
                keyboardBgEnd = bgEnd,
                useGradient = config.useGradientBg,
                keyBg = keyBg,
                keyText = keyText,
                borderColor = border,
                glowColor = glow,
                panelSurface = if (light) Color.parseColor("#E9EEF5") else Color.parseColor("#161B26"),
                chipBg = if (light) Color.parseColor("#D9E2EC") else Color.parseColor("#242C3D"),
                mutedText = if (light) Color.parseColor("#475569") else Color.parseColor("#A0AEC0"),
                isLight = light
            )
        }

        return when (config.theme) {
            "default_standard" -> preset("default_standard", "#1B1C1E", "#1B1C1E", false, "#2D2F33", "#F1F3F4", "#3C4043", "#8AB4F8", false)
            "neon_wave" -> preset("neon_wave", "#050314", "#0E0728", true, "#120E2E", "#F8FAFC", "#2D2363", "#00F5FF", false)
            "pastel_dream" -> preset("pastel_dream", "#FAD2EC", "#BCE7FF", true, "#FFF4FA", "#5B2B6F", "#F3B7DC", "#EC4899", true)
            "neon_cyan" -> preset("neon_cyan", "#020808", "#020808", false, "#051A1A", "#FFFFFF", "#005555", "#00FFFF", false)
            "neon_green" -> preset("neon_green", "#020802", "#020802", false, "#0A1A0A", "#FFFFFF", "#115511", "#39FF14", false)
            "cyberpunk" -> preset("cyberpunk", "#140518", "#2B0033", true, "#260B30", "#FFFFFF", "#4A1A66", "#FF00FF", false)
            "blood_red" -> preset("blood_red", "#110000", "#110000", false, "#220000", "#FFFFFF", "#550000", "#FF0000", false)
            "minimal_light" -> preset("minimal_light", "#EDF1F7", "#EDF1F7", false, "#FFFFFF", "#111827", "#D1D5DB", "#2563EB", true)
            "midnight_oled" -> preset("midnight_oled", "#000000", "#000000", false, "#141414", "#F8FAFC", "#27272A", "#38BDF8", false)
            "sunset_gradient" -> preset("sunset_gradient", "#2C1028", "#4E1D24", true, "#3E1833", "#FFF7ED", "#7C2D53", "#FB923C", false)
            "ocean_wave" -> preset("ocean_wave", "#041C2C", "#0B3954", true, "#0D324D", "#F0F9FF", "#1D5E82", "#22D3EE", false)
            "aurora" -> preset("aurora", "#07191A", "#190B2E", true, "#112A2E", "#ECFDF5", "#265E63", "#34D399", false)
            "rose_gold" -> preset("rose_gold", "#FFF1F2", "#FCE7F3", true, "#FFFFFF", "#4C0519", "#FBCFE8", "#E11D48", true)
            else -> preset("default_standard", "#1B1C1E", "#1B1C1E", false, "#2D2F33", "#F1F3F4", "#3C4043", "#8AB4F8", false)
        }
    }

    private fun preset(
        id: String,
        bg: String,
        bgEnd: String,
        grad: Boolean,
        keyBg: String,
        keyText: String,
        border: String,
        glow: String,
        light: Boolean
    ): ResolvedTheme {
        return ResolvedTheme(
            id = id,
            keyboardBg = Color.parseColor(bg),
            keyboardBgEnd = Color.parseColor(bgEnd),
            useGradient = grad,
            keyBg = Color.parseColor(keyBg),
            keyText = Color.parseColor(keyText),
            borderColor = Color.parseColor(border),
            glowColor = Color.parseColor(glow),
            panelSurface = if (light) Color.parseColor("#E2E8F0") else adjustAlpha(Color.parseColor(keyBg), 220),
            chipBg = if (light) Color.parseColor("#CBD5E1") else adjustAlpha(Color.parseColor(border), 140),
            mutedText = if (light) Color.parseColor("#475569") else Color.parseColor("#94A3B8"),
            isLight = light
        )
    }

    fun buildKeyboardBackground(context: Context, config: KeyboardConfig, theme: ResolvedTheme): Drawable {
        if (config.customBgImagePath.isNotBlank()) {
            val bmp = loadCachedBackgroundBitmap(config.customBgImagePath)
            if (bmp != null) {
                val imgDrawable = BitmapDrawable(context.resources, bmp).apply {
                    gravity = Gravity.FILL
                }
                val dimAlpha = (config.bgImageDimAlpha.coerceIn(0.1f, 0.9f) * 255).toInt()
                val overlay = GradientDrawable().apply {
                    setColor(Color.argb(dimAlpha, 0, 0, 0))
                }
                return LayerDrawable(arrayOf(imgDrawable, overlay))
            }
        }
        if (theme.id == "pastel_dream") {
            return PastelDreamBackgroundDrawable()
        }
        return if (theme.useGradient) {
            GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(theme.keyboardBg, theme.keyboardBgEnd)
            )
        } else {
            GradientDrawable().apply { setColor(theme.keyboardBg) }
        }
    }

    fun createKeyDrawable(
        density: Float,
        config: KeyboardConfig,
        theme: ResolvedTheme,
        isPressed: Boolean,
        isSpecialKey: Boolean = false
    ): Drawable {
        val radiusPx = config.keyCornerRadiusDp * density
        val strokePx = ((if (isPressed) config.keyBorderWidthDp + 1.2f else config.keyBorderWidthDp) * density)
            .toInt()
            .coerceAtLeast(1)

        val baseBg = when {
            isPressed -> adjustAlpha(theme.glowColor, 65)
            isSpecialKey && theme.id == "pastel_dream" -> Color.parseColor("#F9B4D0")
            isSpecialKey -> if (theme.isLight) Color.parseColor("#CBD5E1") else darkenColor(theme.keyBg, 0.65f)
            theme.id == "pastel_dream" -> adjustAlpha(theme.keyBg, 218)
            else -> if (config.customBgImagePath.isNotBlank()) adjustAlpha(theme.keyBg, 200) else theme.keyBg
        }
        val waveActive = if (config.useCustomTheme) {
            config.customWaveEnabled
        } else {
            theme.id == "neon_wave" || config.neonWaveEnabled
        }
        val activeOpacity = if (config.useCustomTheme) config.customWaveKeyOpacity else config.waveKeyOpacity
        val bg = if ((waveActive || config.customBgImagePath.isNotBlank()) && !isPressed) {
            val alpha = (activeOpacity.coerceIn(0.35f, 1.0f) * 255).toInt()
            adjustAlpha(baseBg, alpha)
        } else {
            baseBg
        }
        val strokeColor = if (isPressed) theme.glowColor else theme.borderColor

        val lipColor = when {
            theme.id == "pastel_dream" && isSpecialKey -> Color.parseColor("#EC8EB9")
            theme.id == "pastel_dream" -> Color.parseColor("#E5A7CF")
            theme.isLight -> Color.parseColor("#94A3B8")
            else -> Color.parseColor("#66000000")
        }
        val lip = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(lipColor)
        }
        val face = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(bg)
            setStroke(strokePx, strokeColor)
        }
        val lipOffset = (1.5f * density).roundToInt().coerceAtLeast(1)
        return LayerDrawable(arrayOf(lip, face)).apply {
            setLayerInset(1, 0, 0, 0, lipOffset)
        }
    }

    fun createKeyPreviewDrawable(
        density: Float,
        config: KeyboardConfig,
        theme: ResolvedTheme
    ): Drawable {
        val radiusPx = (config.keyCornerRadiusDp + 4f) * density
        val strokePx = (2f * density).toInt().coerceAtLeast(2)
        val fill = if (theme.isLight) {
            Color.argb(248, 255, 255, 255)
        } else {
            val r = (Color.red(theme.keyBg) * 0.85f + Color.red(theme.glowColor) * 0.15f).roundToInt()
            val g = (Color.green(theme.keyBg) * 0.85f + Color.green(theme.glowColor) * 0.15f).roundToInt()
            val b = (Color.blue(theme.keyBg) * 0.85f + Color.blue(theme.glowColor) * 0.15f).roundToInt()
            Color.argb(246, r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
        }
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(fill)
            setStroke(strokePx, theme.glowColor)
        }
    }

    fun createPillDrawable(fillColor: Int, strokeColor: Int? = null, radiusPx: Float = 40f): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(fillColor)
            if (strokeColor != null) setStroke(2, strokeColor)
        }
    }

    fun resolveTypeface(fontStyle: String): Typeface {
        return when (fontStyle.lowercase()) {
            "serif" -> Typeface.SERIF
            "mono", "monospace" -> Typeface.MONOSPACE
            "bold" -> Typeface.DEFAULT_BOLD
            else -> Typeface.SANS_SERIF
        }
    }

    private fun safeParseColor(hex: String, fallback: String): Int {
        return try {
            Color.parseColor(hex)
        } catch (_: Exception) {
            Color.parseColor(fallback)
        }
    }

    private fun isLightColor(color: Int): Boolean {
        val r = Color.red(color) / 255.0
        val g = Color.green(color) / 255.0
        val b = Color.blue(color) / 255.0
        val lum = 0.299 * r + 0.587 * g + 0.114 * b
        return lum > 0.6
    }

    private fun adjustAlpha(color: Int, alpha: Int): Int {
        return Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
    }

    private fun darkenColor(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).roundToInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).roundToInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(color), r, g, b)
    }
}

private class PastelDreamBackgroundDrawable : Drawable() {
    private var cachedBitmap: Bitmap? = null
    private var cachedW = 0
    private var cachedH = 0
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width()
        val h = b.height()
        if (w <= 0 || h <= 0) return

        if (cachedBitmap == null || cachedW != w || cachedH != h) {
            cachedBitmap = renderBackdrop(w, h)
            cachedW = w
            cachedH = h
        }
        cachedBitmap?.let { canvas.drawBitmap(it, b.left.toFloat(), b.top.toFloat(), bmpPaint) }
    }

    private fun renderBackdrop(w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val wf = w.toFloat()
        val hf = h.toFloat()

        // Soft unicorn pastel rainbow wash matching the screenshot backdrop
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, wf, hf,
                intArrayOf(
                    Color.parseColor("#FBCFE8"),
                    Color.parseColor("#E9D5FF"),
                    Color.parseColor("#C7E8FF"),
                    Color.parseColor("#FCE7F3")
                ),
                floatArrayOf(0f, 0.35f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, wf, hf, basePaint)

        // Glowing bokeh pastel bubbles
        data class Bubble(val rx: Float, val ry: Float, val rr: Float, val color: Int, val rimColor: Int?)
        val bubbles = listOf(
            Bubble(0.18f, 0.14f, 0.22f, Color.argb(120, 255, 255, 255), Color.argb(110, 255, 255, 255)),
            Bubble(0.55f, 0.12f, 0.20f, Color.argb(115, 196, 241, 254), Color.argb(95, 255, 255, 255)),
            Bubble(0.84f, 0.26f, 0.24f, Color.argb(120, 245, 208, 254), Color.argb(115, 255, 255, 255)),
            Bubble(0.76f, 0.62f, 0.28f, Color.argb(130, 240, 171, 252), Color.argb(120, 255, 255, 255)),
            Bubble(0.32f, 0.72f, 0.24f, Color.argb(125, 254, 240, 138), null),
            Bubble(0.14f, 0.56f, 0.18f, Color.argb(120, 251, 207, 232), Color.argb(100, 255, 255, 255)),
            Bubble(0.52f, 0.48f, 0.16f, Color.argb(105, 165, 243, 252), null)
        )
        val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (wf * 0.004f).coerceAtLeast(1.5f)
        }
        val minDim = minOf(wf, hf)
        for (bub in bubbles) {
            val cx = bub.rx * wf
            val cy = bub.ry * hf
            val r = bub.rr * minDim
            bubblePaint.shader = RadialGradient(
                cx, cy, r,
                intArrayOf(Color.argb(35, 255, 255, 255), bub.color, Color.TRANSPARENT),
                floatArrayOf(0f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(cx, cy, r, bubblePaint)
            if (bub.rimColor != null) {
                rimPaint.color = bub.rimColor
                c.drawCircle(cx, cy, r * 0.88f, rimPaint)
            }
        }

        // Cute tiny 4-point white twinkle sparkles
        val sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 255, 255, 255)
            style = Paint.Style.FILL
        }
        val sparkles = listOf(
            0.12f to 0.25f, 0.29f to 0.16f, 0.46f to 0.30f,
            0.66f to 0.18f, 0.88f to 0.42f, 0.72f to 0.82f,
            0.40f to 0.86f, 0.22f to 0.64f, 0.90f to 0.74f
        )
        val sRadius = (minDim * 0.022f).coerceIn(4f, 10f)
        for ((sx, sy) in sparkles) {
            drawFourPointStar(c, sx * wf, sy * hf, sRadius, sparklePaint)
        }
        return bmp
    }

    private fun drawFourPointStar(canvas: Canvas, cx: Float, cy: Float, r: Float, paint: Paint) {
        val inner = r * 0.28f
        val path = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + inner, cy - inner)
            lineTo(cx + r, cy)
            lineTo(cx + inner, cy + inner)
            lineTo(cx, cy + r)
            lineTo(cx - inner, cy + inner)
            lineTo(cx - r, cy)
            lineTo(cx - inner, cy - inner)
            close()
        }
        canvas.drawPath(path, paint)
    }

    override fun setAlpha(alpha: Int) {
        bmpPaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        bmpPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}
