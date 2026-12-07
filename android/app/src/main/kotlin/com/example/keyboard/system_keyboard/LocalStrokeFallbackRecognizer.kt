package com.example.keyboard.system_keyboard

import android.graphics.PointF
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Lightweight offline $P-style point-cloud fallback recognizer for single characters,
 * digits, and common punctuation when ML Kit models are still downloading or offline.
 */
object LocalStrokeFallbackRecognizer {

    private data class NormPoint(val x: Float, val y: Float)
    private data class Template(val label: String, val isNumericOrSymbol: Boolean, val points: List<NormPoint>)

    private const val SAMPLE_COUNT = 24

    private val templates: List<Template> by lazy { buildTemplates() }

    fun recognize(strokes: List<List<PointF>>, symbolMode: Boolean): List<String> {
        if (strokes.isEmpty()) return emptyList()

        val rawPoints = ArrayList<List<NormPoint>>(strokes.size)
        for (s in strokes) {
            val pts = s.map { NormPoint(it.x, it.y) }
            if (pts.isNotEmpty()) rawPoints.add(pts)
        }
        if (rawPoints.isEmpty()) return emptyList()

        val candidateCloud = normalizeStrokes(rawPoints)
        if (candidateCloud.isEmpty()) return emptyList()

        val pool = if (symbolMode) {
            templates.filter { it.isNumericOrSymbol }
        } else {
            templates
        }

        val bestPerLabel = mutableMapOf<String, Float>()
        for (tpl in pool) {
            val dist = min(cloudDistance(candidateCloud, tpl.points), cloudDistance(tpl.points, candidateCloud))
            val prev = bestPerLabel[tpl.label]
            if (prev == null || dist < prev) {
                bestPerLabel[tpl.label] = dist
            }
        }

        return bestPerLabel.entries
            .sortedBy { it.value }
            .take(5)
            .map { it.key }
    }

    private fun cloudDistance(a: List<NormPoint>, b: List<NormPoint>): Float {
        val n = min(a.size, b.size)
        val matched = BooleanArray(n)
        var sum = 0f
        for (i in 0 until n) {
            var minDist = Float.MAX_VALUE
            var minIdx = -1
            val pa = a[i]
            for (j in 0 until n) {
                if (matched[j]) continue
                val pb = b[j]
                val d = hypot((pa.x - pb.x).toDouble(), (pa.y - pb.y).toDouble()).toFloat()
                if (d < minDist) {
                    minDist = d
                    minIdx = j
                }
            }
            if (minIdx >= 0) matched[minIdx] = true
            sum += minDist
        }
        return sum / max(1, n)
    }

    private fun normalizeStrokes(strokes: List<List<NormPoint>>): List<NormPoint> {
        val sampled = ArrayList<NormPoint>(SAMPLE_COUNT)
        var totalLen = 0f
        for (s in strokes) {
            for (i in 1 until s.size) {
                totalLen += hypot((s[i].x - s[i - 1].x).toDouble(), (s[i].y - s[i - 1].y).toDouble()).toFloat()
            }
        }
        if (totalLen < 2f) {
            val first = strokes.first().first()
            return List(SAMPLE_COUNT) { NormPoint(0f, 0f) }.also {
                val _unused = first
            }
        }

        val step = totalLen / (SAMPLE_COUNT - 1)
        for (s in strokes) {
            if (s.size == 1) {
                sampled.add(s[0])
                continue
            }
            sampled.add(s[0])
            var acc = 0f
            var prev = s[0]
            var i = 1
            while (i < s.size && sampled.size < SAMPLE_COUNT) {
                val cur = s[i]
                val d = hypot((cur.x - prev.x).toDouble(), (cur.y - prev.y).toDouble()).toFloat()
                if (acc + d >= step && d > 0.0001f) {
                    val t = (step - acc) / d
                    val nx = prev.x + t * (cur.x - prev.x)
                    val ny = prev.y + t * (cur.y - prev.y)
                    val np = NormPoint(nx, ny)
                    sampled.add(np)
                    prev = np
                    acc = 0f
                } else {
                    acc += d
                    prev = cur
                    i++
                }
            }
        }
        while (sampled.size < SAMPLE_COUNT) {
            sampled.add(sampled.last())
        }
        val trimmed = sampled.take(SAMPLE_COUNT)

        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (p in trimmed) {
            if (p.x < minX) minX = p.x
            if (p.x > maxX) maxX = p.x
            if (p.y < minY) minY = p.y
            if (p.y > maxY) maxY = p.y
        }
        val scale = max(maxX - minX, maxY - minY).coerceAtLeast(1f)
        val cx = (minX + maxX) * 0.5f
        val cy = (minY + maxY) * 0.5f
        return trimmed.map { NormPoint((it.x - cx) / scale, (it.y - cy) / scale) }
    }

    private fun tpl(label: String, sym: Boolean, vararg paths: List<Pair<Float, Float>>): Template {
        val raw = paths.map { p -> p.map { NormPoint(it.first, it.second) } }
        return Template(label, sym, normalizeStrokes(raw))
    }

    private fun buildTemplates(): List<Template> = listOf(
        // Digits 0-9
        tpl("0", true, listOf(0.5f to 0f, 0.1f to 0.25f, 0.1f to 0.75f, 0.5f to 1f, 0.9f to 0.75f, 0.9f to 0.25f, 0.5f to 0f)),
        tpl("1", true, listOf(0.5f to 0f, 0.5f to 1f)),
        tpl("1", true, listOf(0.25f to 0.2f, 0.5f to 0f, 0.5f to 1f)),
        tpl("2", true, listOf(0.15f to 0.2f, 0.5f to 0f, 0.85f to 0.25f, 0.5f to 0.6f, 0.1f to 1f, 0.9f to 1f)),
        tpl("3", true, listOf(0.15f to 0.15f, 0.6f to 0f, 0.85f to 0.25f, 0.45f to 0.5f, 0.85f to 0.75f, 0.55f to 1f, 0.15f to 0.85f)),
        tpl("4", true, listOf(0.7f to 0f, 0.1f to 0.65f, 0.9f to 0.65f), listOf(0.7f to 0f, 0.7f to 1f)),
        tpl("5", true, listOf(0.85f to 0f, 0.2f to 0f, 0.2f to 0.45f, 0.75f to 0.5f, 0.85f to 0.8f, 0.5f to 1f, 0.15f to 0.85f)),
        tpl("6", true, listOf(0.75f to 0.05f, 0.25f to 0.35f, 0.15f to 0.8f, 0.55f to 1f, 0.85f to 0.75f, 0.5f to 0.52f, 0.18f to 0.72f)),
        tpl("7", true, listOf(0.1f to 0f, 0.9f to 0f, 0.4f to 1f)),
        tpl("8", true, listOf(0.5f to 0.48f, 0.18f to 0.2f, 0.5f to 0f, 0.82f to 0.2f, 0.5f to 0.48f, 0.15f to 0.78f, 0.5f to 1f, 0.85f to 0.78f, 0.5f to 0.48f)),
        tpl("9", true, listOf(0.8f to 0.3f, 0.5f to 0f, 0.18f to 0.25f, 0.5f to 0.5f, 0.82f to 0.3f, 0.75f to 1f)),

        // Punctuation & Symbols
        tpl("+", true, listOf(0.5f to 0.1f, 0.5f to 0.9f), listOf(0.1f to 0.5f, 0.9f to 0.5f)),
        tpl("-", true, listOf(0.1f to 0.5f, 0.9f to 0.5f)),
        tpl("/", true, listOf(0.85f to 0.05f, 0.15f to 0.95f)),
        tpl("?", true, listOf(0.2f to 0.2f, 0.55f to 0f, 0.85f to 0.22f, 0.5f to 0.55f, 0.5f to 0.75f), listOf(0.5f to 0.95f, 0.5f to 1f)),
        tpl("!", true, listOf(0.5f to 0f, 0.5f to 0.72f), listOf(0.5f to 0.95f, 0.5f to 1f)),
        tpl("@", true, listOf(0.65f to 0.55f, 0.4f to 0.6f, 0.4f to 0.35f, 0.65f to 0.35f, 0.65f to 0.65f, 0.9f to 0.5f, 0.7f to 0.1f, 0.2f to 0.15f, 0.1f to 0.65f, 0.45f to 0.95f, 0.85f to 0.85f)),
        tpl(".", true, listOf(0.45f to 0.85f, 0.55f to 0.92f)),

        // Common English Letters (Lower & Upper)
        tpl("a", false, listOf(0.75f to 0.35f, 0.3f to 0.3f, 0.15f to 0.7f, 0.45f to 0.95f, 0.75f to 0.65f, 0.8f to 0.3f, 0.82f to 0.95f)),
        tpl("A", false, listOf(0.1f to 1f, 0.5f to 0f, 0.9f to 1f), listOf(0.25f to 0.6f, 0.75f to 0.6f)),
        tpl("b", false, listOf(0.2f to 0f, 0.2f to 1f, 0.7f to 0.95f, 0.85f to 0.65f, 0.55f to 0.45f, 0.2f to 0.65f)),
        tpl("c", false, listOf(0.8f to 0.25f, 0.4f to 0.1f, 0.15f to 0.5f, 0.4f to 0.9f, 0.85f to 0.8f)),
        tpl("d", false, listOf(0.8f to 0.5f, 0.4f to 0.4f, 0.15f to 0.7f, 0.45f to 0.98f, 0.8f to 0.75f, 0.8f to 0f, 0.8f to 1f)),
        tpl("e", false, listOf(0.2f to 0.55f, 0.85f to 0.5f, 0.75f to 0.2f, 0.35f to 0.15f, 0.15f to 0.55f, 0.4f to 0.9f, 0.85f to 0.82f)),
        tpl("f", false, listOf(0.75f to 0.1f, 0.45f to 0f, 0.4f to 1f), listOf(0.2f to 0.45f, 0.7f to 0.45f)),
        tpl("g", false, listOf(0.75f to 0.2f, 0.35f to 0.15f, 0.2f to 0.45f, 0.5f to 0.65f, 0.8f to 0.35f, 0.8f to 0.9f, 0.45f to 1f, 0.2f to 0.85f)),
        tpl("h", false, listOf(0.2f to 0f, 0.2f to 1f), listOf(0.2f to 0.6f, 0.55f to 0.42f, 0.8f to 0.6f, 0.8f to 1f)),
        tpl("H", false, listOf(0.2f to 0f, 0.2f to 1f), listOf(0.8f to 0f, 0.8f to 1f), listOf(0.2f to 0.5f, 0.8f to 0.5f)),
        tpl("i", false, listOf(0.5f to 0.35f, 0.5f to 1f), listOf(0.5f to 0.05f, 0.5f to 0.12f)),
        tpl("j", false, listOf(0.6f to 0.3f, 0.6f to 0.9f, 0.3f to 1f, 0.15f to 0.85f), listOf(0.6f to 0.05f, 0.6f to 0.12f)),
        tpl("k", false, listOf(0.2f to 0f, 0.2f to 1f), listOf(0.8f to 0.3f, 0.2f to 0.65f, 0.85f to 1f)),
        tpl("l", false, listOf(0.5f to 0f, 0.5f to 0.95f, 0.7f to 1f)),
        tpl("m", false, listOf(0.1f to 0.95f, 0.15f to 0.35f, 0.4f to 0.4f, 0.5f to 0.95f, 0.65f to 0.35f, 0.85f to 0.4f, 0.9f to 0.95f)),
        tpl("n", false, listOf(0.2f to 0.95f, 0.25f to 0.35f, 0.65f to 0.35f, 0.8f to 0.6f, 0.8f to 0.95f)),
        tpl("o", false, listOf(0.5f to 0.15f, 0.15f to 0.5f, 0.5f to 0.9f, 0.85f to 0.5f, 0.5f to 0.15f)),
        tpl("p", false, listOf(0.2f to 0.2f, 0.2f to 1f), listOf(0.2f to 0.25f, 0.75f to 0.25f, 0.85f to 0.5f, 0.65f to 0.68f, 0.2f to 0.68f)),
        tpl("q", false, listOf(0.75f to 0.2f, 0.35f to 0.15f, 0.15f to 0.45f, 0.45f to 0.65f, 0.75f to 0.35f, 0.75f to 1f, 0.9f to 0.85f)),
        tpl("r", false, listOf(0.25f to 0.95f, 0.25f to 0.35f, 0.5f to 0.3f, 0.8f to 0.4f)),
        tpl("s", false, listOf(0.8f to 0.2f, 0.45f to 0.1f, 0.2f to 0.3f, 0.5f to 0.52f, 0.8f to 0.75f, 0.45f to 0.95f, 0.15f to 0.82f)),
        tpl("t", false, listOf(0.45f to 0f, 0.45f to 0.9f, 0.75f to 0.95f), listOf(0.2f to 0.35f, 0.75f to 0.35f)),
        tpl("u", false, listOf(0.2f to 0.2f, 0.2f to 0.8f, 0.5f to 0.95f, 0.8f to 0.75f, 0.8f to 0.2f, 0.82f to 0.95f)),
        tpl("v", false, listOf(0.15f to 0.2f, 0.5f to 0.95f, 0.85f to 0.2f)),
        tpl("w", false, listOf(0.1f to 0.2f, 0.3f to 0.95f, 0.5f to 0.4f, 0.7f to 0.95f, 0.9f to 0.2f)),
        tpl("x", false, listOf(0.15f to 0.2f, 0.85f to 0.95f), listOf(0.85f to 0.2f, 0.15f to 0.95f)),
        tpl("y", false, listOf(0.2f to 0.15f, 0.5f to 0.6f), listOf(0.85f to 0.15f, 0.35f to 1f)),
        tpl("z", false, listOf(0.15f to 0.2f, 0.85f to 0.2f, 0.15f to 0.95f, 0.85f to 0.95f))
    )
}
