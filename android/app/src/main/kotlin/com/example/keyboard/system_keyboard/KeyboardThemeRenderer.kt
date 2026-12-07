package com.example.keyboard.system_keyboard

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import java.io.File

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
            "neon_green" -> preset("neon_green", "#020802", "#020802", false, "#0A1A0A", "#FFFFFF", "#115511", "#39FF14", false)
            "cyberpunk" -> preset("cyberpunk", "#140518", "#2B0033", true, "#260B30", "#FFFFFF", "#4A1A66", "#FF00FF", false)
            "blood_red" -> preset("blood_red", "#110000", "#110000", false, "#220000", "#FFFFFF", "#550000", "#FF0000", false)
            "minimal_light" -> preset("minimal_light", "#EDF1F7", "#EDF1F7", false, "#FFFFFF", "#111827", "#D1D5DB", "#2563EB", true)
            "midnight_oled" -> preset("midnight_oled", "#000000", "#000000", false, "#141414", "#F8FAFC", "#27272A", "#38BDF8", false)
            "sunset_gradient" -> preset("sunset_gradient", "#2C1028", "#4E1D24", true, "#3E1833", "#FFF7ED", "#7C2D53", "#FB923C", false)
            "ocean_wave" -> preset("ocean_wave", "#041C2C", "#0B3954", true, "#0D324D", "#F0F9FF", "#1D5E82", "#22D3EE", false)
            "aurora" -> preset("aurora", "#07191A", "#190B2E", true, "#112A2E", "#ECFDF5", "#265E63", "#34D399", false)
            "rose_gold" -> preset("rose_gold", "#FFF1F2", "#FCE7F3", true, "#FFFFFF", "#4C0519", "#FBCFE8", "#E11D48", true)
            else -> preset("neon_cyan", "#020808", "#020808", false, "#051A1A", "#FFFFFF", "#005555", "#00FFFF", false)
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
            val file = File(config.customBgImagePath)
            if (file.exists()) {
                val bmp = BitmapFactory.decodeFile(file.absolutePath)
                if (bmp != null) {
                    val imgDrawable = BitmapDrawable(context.resources, bmp)
                    val dimAlpha = (config.bgImageDimAlpha.coerceIn(0.1f, 0.9f) * 255).toInt()
                    val overlay = GradientDrawable().apply {
                        setColor(Color.argb(dimAlpha, 0, 0, 0))
                    }
                    return LayerDrawable(arrayOf(imgDrawable, overlay))
                }
            }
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
    ): GradientDrawable {
        val radiusPx = config.keyCornerRadiusDp * density
        val strokePx = ((if (isPressed) config.keyBorderWidthDp + 1.2f else config.keyBorderWidthDp) * density)
            .toInt()
            .coerceAtLeast(1)

        val bg = when {
            isPressed -> adjustAlpha(theme.glowColor, 55)
            isSpecialKey -> if (theme.isLight) Color.parseColor("#DDE4EE") else adjustAlpha(theme.panelSurface, 235)
            else -> if (config.customBgImagePath.isNotBlank()) adjustAlpha(theme.keyBg, 195) else theme.keyBg
        }
        val strokeColor = if (isPressed) theme.glowColor else theme.borderColor

        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(bg)
            setStroke(strokePx, strokeColor)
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
}
