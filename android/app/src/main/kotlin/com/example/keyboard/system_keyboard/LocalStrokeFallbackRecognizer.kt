package com.example.keyboard.system_keyboard

import android.graphics.PointF
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Multi-character offline handwriting recognizer using horizontal character segmentation,
 * $P + ordered trajectory + aspect-ratio + stroke-count scoring, and dictionary beam snap.
 */
object LocalStrokeFallbackRecognizer {

    private data class NormPoint(val x: Float, val y: Float)

    private data class Template(
        val label: String,
        val isNumericOrSymbol: Boolean,
        val strokeCount: Int,
        val aspect: Float,
        val points: List<NormPoint>
    )

    private data class CharScore(val ch: String, val dist: Float)

    private const val SAMPLE_COUNT = 24
    private val templates: List<Template> by lazy { buildTemplates() }

    fun recognize(
        strokes: List<List<PointF>>,
        symbolMode: Boolean,
        vocabulary: List<String> = emptyList()
    ): List<String> {
        if (strokes.isEmpty()) return emptyList()

        val groups = segmentIntoCharacterGroups(strokes)
        if (groups.isEmpty()) return emptyList()

        val slotResults = ArrayList<List<CharScore>>(groups.size)
        for (group in groups) {
            val scores = scoreSingleCharacter(group, symbolMode)
            if (scores.isNotEmpty()) {
                slotResults.add(scores)
            }
        }
        if (slotResults.isEmpty()) return emptyList()

        val rawWord = slotResults.joinToString("") { it.first().ch }
        val results = LinkedHashSet<String>()

        if (slotResults.size == 1) {
            slotResults.first().forEach { results.add(it.ch) }
            return results.take(6)
        }

        // Multi-character word: snap against vocabulary using top-4 candidates per character slot
        if (!symbolMode && vocabulary.isNotEmpty()) {
            val beamMatches = matchVocabulary(slotResults, vocabulary)
            results.addAll(beamMatches)
        }

        results.add(rawWord)

        // Add runner-up single-letter variants around uncertain character slots
        for (idx in slotResults.indices) {
            val alt = slotResults[idx].getOrNull(1)?.ch ?: continue
            val variant = buildString {
                for (j in slotResults.indices) {
                    append(if (j == idx) alt else slotResults[j].first().ch)
                }
            }
            results.add(variant)
        }

        return results.take(6)
    }

    private fun matchVocabulary(
        slots: List<List<CharScore>>,
        vocabulary: List<String>
    ): List<String> {
        val len = slots.size
        val matched = ArrayList<Pair<String, Float>>()

        for (word in vocabulary) {
            if (word.length != len) continue
            var totalDist = 0f
            var valid = true
            for (i in 0 until len) {
                val targetCh = word[i].lowercaseChar().toString()
                val slotMatch = slots[i].firstOrNull { it.ch.lowercase() == targetCh }
                if (slotMatch == null) {
                    valid = false
                    break
                }
                totalDist += slotMatch.dist
            }
            if (valid) {
                matched.add(word to totalDist)
            }
        }
        return matched.sortedBy { it.second }.take(3).map { it.first }
    }

    private data class StrokeBox(
        val points: List<NormPoint>,
        val minX: Float,
        val maxX: Float,
        val minY: Float,
        val maxY: Float
    ) {
        val width: Float get() = (maxX - minX).coerceAtLeast(1f)
        val height: Float get() = (maxY - minY).coerceAtLeast(1f)
    }

    private fun segmentIntoCharacterGroups(rawStrokes: List<List<PointF>>): List<List<List<NormPoint>>> {
        val splitStrokes = ArrayList<StrokeBox>(rawStrokes.size)

        var globalMinY = Float.MAX_VALUE
        var globalMaxY = -Float.MAX_VALUE
        for (s in rawStrokes) {
            for (p in s) {
                if (p.y < globalMinY) globalMinY = p.y
                if (p.y > globalMaxY) globalMaxY = p.y
            }
        }
        val estimatedLineH = (globalMaxY - globalMinY).coerceAtLeast(48f)

        for (s in rawStrokes) {
            if (s.isEmpty()) continue
            val pts = s.map { NormPoint(it.x, it.y) }
            val box = makeBox(pts)

            // If a single continuous stroke spans wide cursive width, split cleanly into character chunks
            if (box.width > max(box.height, estimatedLineH * 0.65f) * 1.6f && pts.size >= 14) {
                val approxChars = (box.width / (max(box.height, estimatedLineH * 0.65f) * 0.78f))
                    .roundToInt()
                    .coerceIn(2, 8)
                val stepW = box.width / approxChars
                for (c in 0 until approxChars) {
                    val left = box.minX + c * stepW - stepW * 0.08f
                    val right = box.minX + (c + 1) * stepW + stepW * 0.08f
                    val slice = pts.filter { it.x in left..right }
                    if (slice.size >= 2) {
                        splitStrokes.add(makeBox(slice))
                    }
                }
            } else {
                splitStrokes.add(box)
            }
        }

        if (splitStrokes.isEmpty()) return emptyList()

        // Sort strokes left-to-right to cluster overlapping/multi-stroke characters together
        val sorted = splitStrokes.sortedBy { it.minX }
        val groups = ArrayList<MutableList<StrokeBox>>()

        var curGroup = mutableListOf(sorted.first())
        var gMinX = sorted.first().minX
        var gMaxX = sorted.first().maxX

        for (idx in 1 until sorted.size) {
            val s = sorted[idx]
            val gWidth = (gMaxX - gMinX).coerceAtLeast(1f)
            val overlap = min(gMaxX, s.maxX) - max(gMinX, s.minX)
            val isSmallModifier = s.width < estimatedLineH * 0.45f && s.height < estimatedLineH * 0.35f
            val centerInsideGroup = ((s.minX + s.maxX) * 0.5f) in (gMinX - estimatedLineH * 0.15f)..(gMaxX + estimatedLineH * 0.15f)
            val overlapsEnough = overlap > min(gWidth, s.width) * 0.22f

            if (overlapsEnough || (isSmallModifier && centerInsideGroup)) {
                curGroup.add(s)
                gMinX = min(gMinX, s.minX)
                gMaxX = max(gMaxX, s.maxX)
            } else {
                groups.add(curGroup)
                curGroup = mutableListOf(s)
                gMinX = s.minX
                gMaxX = s.maxX
            }
        }
        groups.add(curGroup)

        return groups.map { grp -> grp.map { it.points } }
    }

    private fun makeBox(pts: List<NormPoint>): StrokeBox {
        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (p in pts) {
            if (p.x < minX) minX = p.x
            if (p.x > maxX) maxX = p.x
            if (p.y < minY) minY = p.y
            if (p.y > maxY) maxY = p.y
        }
        return StrokeBox(pts, minX, maxX, minY, maxY)
    }

    private fun scoreSingleCharacter(group: List<List<NormPoint>>, symbolMode: Boolean): List<CharScore> {
        val (candidateCloud, candAspect) = normalizeStrokes(group)
        if (candidateCloud.isEmpty()) return emptyList()
        val candStrokeCount = group.size

        val pool = if (symbolMode) {
            templates.filter { it.isNumericOrSymbol }
        } else {
            templates
        }

        val bestPerLabel = mutableMapOf<String, Float>()
        for (tpl in pool) {
            val cloudDist = min(
                cloudDistance(candidateCloud, tpl.points),
                cloudDistance(tpl.points, candidateCloud)
            )
            val orderedDist = if (candStrokeCount == 1 && tpl.strokeCount == 1) {
                orderedDistance(candidateCloud, tpl.points)
            } else {
                cloudDist
            }
            val aspectPenalty = abs(candAspect - tpl.aspect).coerceAtMost(1.5f) * 0.22f
            val strokePenalty = abs(candStrokeCount - tpl.strokeCount).coerceAtMost(2) * 0.08f
            val totalScore = (cloudDist * 0.62f) + (orderedDist * 0.38f) + aspectPenalty + strokePenalty

            val prev = bestPerLabel[tpl.label]
            if (prev == null || totalScore < prev) {
                bestPerLabel[tpl.label] = totalScore
            }
        }

        return bestPerLabel.entries
            .sortedBy { it.value }
            .take(5)
            .map { CharScore(it.key, it.value) }
    }

    private fun orderedDistance(a: List<NormPoint>, b: List<NormPoint>): Float {
        val n = min(a.size, b.size)
        var sum = 0f
        for (i in 0 until n) {
            sum += hypot((a[i].x - b[i].x).toDouble(), (a[i].y - b[i].y).toDouble()).toFloat()
        }
        return sum / max(1, n)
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

    private fun normalizeStrokes(strokes: List<List<NormPoint>>): Pair<List<NormPoint>, Float> {
        val sampled = ArrayList<NormPoint>(SAMPLE_COUNT)
        var totalLen = 0f
        for (s in strokes) {
            for (i in 1 until s.size) {
                totalLen += hypot((s[i].x - s[i - 1].x).toDouble(), (s[i].y - s[i - 1].y).toDouble()).toFloat()
            }
        }
        if (totalLen < 2f) {
            return List(SAMPLE_COUNT) { NormPoint(0f, 0f) } to 1.0f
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
                    val np = NormPoint(prev.x + t * (cur.x - prev.x), prev.y + t * (cur.y - prev.y))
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
        val w = (maxX - minX).coerceAtLeast(1f)
        val h = (maxY - minY).coerceAtLeast(1f)
        val scale = max(w, h)
        val aspect = (w / h).coerceIn(0.15f, 4.0f)
        val cx = (minX + maxX) * 0.5f
        val cy = (minY + maxY) * 0.5f
        val norm = trimmed.map { NormPoint((it.x - cx) / scale, (it.y - cy) / scale) }
        return norm to aspect
    }

    private fun tpl(label: String, sym: Boolean, vararg paths: List<Pair<Float, Float>>): Template {
        val raw = paths.map { p -> p.map { NormPoint(it.first, it.second) } }
        val (norm, aspect) = normalizeStrokes(raw)
        return Template(label, sym, raw.size, aspect, norm)
    }

    private fun buildTemplates(): List<Template> = listOf(
        // Digits 0-9
        tpl("0", true, listOf(0.5f to 0f, 0.15f to 0.25f, 0.15f to 0.75f, 0.5f to 1f, 0.85f to 0.75f, 0.85f to 0.25f, 0.5f to 0f)),
        tpl("1", true, listOf(0.5f to 0f, 0.5f to 1f)),
        tpl("1", true, listOf(0.3f to 0.2f, 0.5f to 0f, 0.5f to 1f)),
        tpl("2", true, listOf(0.15f to 0.2f, 0.5f to 0f, 0.85f to 0.25f, 0.5f to 0.6f, 0.1f to 1f, 0.9f to 1f)),
        tpl("3", true, listOf(0.15f to 0.15f, 0.6f to 0f, 0.85f to 0.25f, 0.45f to 0.5f, 0.85f to 0.75f, 0.55f to 1f, 0.15f to 0.85f)),
        tpl("4", true, listOf(0.7f to 0f, 0.1f to 0.65f, 0.9f to 0.65f), listOf(0.7f to 0f, 0.7f to 1f)),
        tpl("4", true, listOf(0.2f to 0f, 0.2f to 0.6f, 0.85f to 0.6f), listOf(0.7f to 0f, 0.7f to 1f)),
        tpl("5", true, listOf(0.85f to 0f, 0.2f to 0f, 0.2f to 0.45f, 0.75f to 0.5f, 0.85f to 0.8f, 0.5f to 1f, 0.15f to 0.85f)),
        tpl("6", true, listOf(0.75f to 0.05f, 0.25f to 0.35f, 0.15f to 0.8f, 0.55f to 1f, 0.85f to 0.75f, 0.5f to 0.52f, 0.18f to 0.72f)),
        tpl("7", true, listOf(0.1f to 0f, 0.9f to 0f, 0.4f to 1f)),
        tpl("8", true, listOf(0.5f to 0.48f, 0.18f to 0.2f, 0.5f to 0f, 0.82f to 0.2f, 0.5f to 0.48f, 0.15f to 0.78f, 0.5f to 1f, 0.85f to 0.78f, 0.5f to 0.48f)),
        tpl("9", true, listOf(0.8f to 0.3f, 0.5f to 0f, 0.18f to 0.25f, 0.5f to 0.5f, 0.82f to 0.3f, 0.75f to 1f)),

        // Symbols
        tpl("+", true, listOf(0.5f to 0.1f, 0.5f to 0.9f), listOf(0.1f to 0.5f, 0.9f to 0.5f)),
        tpl("-", true, listOf(0.1f to 0.5f, 0.9f to 0.5f)),
        tpl("/", true, listOf(0.85f to 0.05f, 0.15f to 0.95f)),
        tpl("?", true, listOf(0.2f to 0.2f, 0.55f to 0f, 0.85f to 0.22f, 0.5f to 0.55f, 0.5f to 0.75f), listOf(0.5f to 0.95f, 0.5f to 1f)),
        tpl("!", true, listOf(0.5f to 0f, 0.5f to 0.72f), listOf(0.5f to 0.95f, 0.5f to 1f)),
        tpl("@", true, listOf(0.65f to 0.55f, 0.4f to 0.6f, 0.4f to 0.35f, 0.65f to 0.35f, 0.65f to 0.65f, 0.9f to 0.5f, 0.7f to 0.1f, 0.2f to 0.15f, 0.1f to 0.65f, 0.45f to 0.95f, 0.85f to 0.85f)),
        tpl(".", true, listOf(0.45f to 0.85f, 0.55f to 0.92f)),

        // Letters (Lowercase & Uppercase)
        tpl("a", false, listOf(0.75f to 0.35f, 0.3f to 0.3f, 0.15f to 0.7f, 0.45f to 0.95f, 0.75f to 0.65f, 0.8f to 0.3f, 0.82f to 0.95f)),
        tpl("a", false, listOf(0.25f to 0.2f, 0.7f to 0.2f, 0.8f to 0.95f, 0.3f to 0.95f, 0.2f to 0.6f, 0.8f to 0.55f)),
        tpl("A", false, listOf(0.1f to 1f, 0.5f to 0f, 0.9f to 1f), listOf(0.25f to 0.6f, 0.75f to 0.6f)),
        tpl("b", false, listOf(0.2f to 0f, 0.2f to 1f, 0.7f to 0.95f, 0.85f to 0.65f, 0.55f to 0.45f, 0.2f to 0.65f)),
        tpl("B", false, listOf(0.2f to 0f, 0.2f to 1f), listOf(0.2f to 0f, 0.75f to 0.1f, 0.7f to 0.45f, 0.2f to 0.5f, 0.8f to 0.65f, 0.7f to 0.98f, 0.2f to 1f)),
        tpl("c", false, listOf(0.8f to 0.25f, 0.4f to 0.1f, 0.15f to 0.5f, 0.4f to 0.9f, 0.85f to 0.8f)),
        tpl("d", false, listOf(0.8f to 0.5f, 0.4f to 0.4f, 0.15f to 0.7f, 0.45f to 0.98f, 0.8f to 0.75f, 0.8f to 0f, 0.8f to 1f)),
        tpl("D", false, listOf(0.2f to 0f, 0.2f to 1f), listOf(0.2f to 0f, 0.85f to 0.35f, 0.85f to 0.7f, 0.2f to 1f)),
        tpl("e", false, listOf(0.2f to 0.55f, 0.85f to 0.5f, 0.75f to 0.2f, 0.35f to 0.15f, 0.15f to 0.55f, 0.4f to 0.9f, 0.85f to 0.82f)),
        tpl("E", false, listOf(0.8f to 0f, 0.2f to 0f, 0.2f to 1f, 0.8f to 1f), listOf(0.2f to 0.5f, 0.7f to 0.5f)),
        tpl("f", false, listOf(0.75f to 0.1f, 0.45f to 0f, 0.4f to 1f), listOf(0.2f to 0.45f, 0.7f to 0.45f)),
        tpl("F", false, listOf(0.2f to 0f, 0.2f to 1f), listOf(0.2f to 0f, 0.85f to 0f), listOf(0.2f to 0.48f, 0.7f to 0.48f)),
        tpl("g", false, listOf(0.75f to 0.2f, 0.35f to 0.15f, 0.2f to 0.45f, 0.5f to 0.65f, 0.8f to 0.35f, 0.8f to 0.9f, 0.45f to 1f, 0.2f to 0.85f)),
        tpl("G", false, listOf(0.8f to 0.2f, 0.45f to 0f, 0.15f to 0.45f, 0.45f to 1f, 0.85f to 0.8f, 0.85f to 0.55f, 0.55f to 0.55f)),
        tpl("h", false, listOf(0.2f to 0f, 0.2f to 1f), listOf(0.2f to 0.6f, 0.55f to 0.42f, 0.8f to 0.6f, 0.8f to 1f)),
        tpl("h", false, listOf(0.2f to 0f, 0.2f to 1f, 0.25f to 0.55f, 0.6f to 0.45f, 0.8f to 0.65f, 0.8f to 1f)),
        tpl("H", false, listOf(0.2f to 0f, 0.2f to 1f), listOf(0.8f to 0f, 0.8f to 1f), listOf(0.2f to 0.5f, 0.8f to 0.5f)),
        tpl("i", false, listOf(0.5f to 0.35f, 0.5f to 1f), listOf(0.5f to 0.05f, 0.5f to 0.12f)),
        tpl("I", false, listOf(0.5f to 0f, 0.5f to 1f)),
        tpl("j", false, listOf(0.6f to 0.3f, 0.6f to 0.9f, 0.3f to 1f, 0.15f to 0.85f), listOf(0.6f to 0.05f, 0.6f to 0.12f)),
        tpl("J", false, listOf(0.7f to 0f, 0.7f to 0.85f, 0.4f to 1f, 0.18f to 0.8f)),
        tpl("k", false, listOf(0.2f to 0f, 0.2f to 1f), listOf(0.8f to 0.3f, 0.2f to 0.65f, 0.85f to 1f)),
        tpl("l", false, listOf(0.45f to 0f, 0.45f to 0.92f, 0.7f to 1f)),
        tpl("L", false, listOf(0.2f to 0f, 0.2f to 1f, 0.85f to 1f)),
        tpl("m", false, listOf(0.1f to 0.95f, 0.15f to 0.35f, 0.4f to 0.4f, 0.5f to 0.95f, 0.65f to 0.35f, 0.85f to 0.4f, 0.9f to 0.95f)),
        tpl("M", false, listOf(0.1f to 1f, 0.2f to 0f, 0.5f to 0.65f, 0.8f to 0f, 0.9f to 1f)),
        tpl("n", false, listOf(0.2f to 0.95f, 0.25f to 0.35f, 0.65f to 0.35f, 0.8f to 0.6f, 0.8f to 0.95f)),
        tpl("N", false, listOf(0.15f to 1f, 0.2f to 0f, 0.8f to 1f, 0.85f to 0f)),
        tpl("o", false, listOf(0.5f to 0.15f, 0.15f to 0.5f, 0.5f to 0.9f, 0.85f to 0.5f, 0.5f to 0.15f)),
        tpl("p", false, listOf(0.2f to 0.2f, 0.2f to 1f), listOf(0.2f to 0.25f, 0.75f to 0.25f, 0.85f to 0.5f, 0.65f to 0.68f, 0.2f to 0.68f)),
        tpl("q", false, listOf(0.75f to 0.2f, 0.35f to 0.15f, 0.15f to 0.45f, 0.45f to 0.65f, 0.75f to 0.35f, 0.75f to 1f, 0.9f to 0.85f)),
        tpl("r", false, listOf(0.25f to 0.95f, 0.25f to 0.35f, 0.5f to 0.3f, 0.8f to 0.4f)),
        tpl("R", false, listOf(0.2f to 0f, 0.2f to 1f), listOf(0.2f to 0f, 0.75f to 0.15f, 0.7f to 0.45f, 0.2f to 0.5f, 0.85f to 1f)),
        tpl("s", false, listOf(0.8f to 0.2f, 0.45f to 0.1f, 0.2f to 0.3f, 0.5f to 0.52f, 0.8f to 0.75f, 0.45f to 0.95f, 0.15f to 0.82f)),
        tpl("t", false, listOf(0.45f to 0f, 0.45f to 0.9f, 0.75f to 0.95f), listOf(0.2f to 0.35f, 0.75f to 0.35f)),
        tpl("T", false, listOf(0.1f to 0.1f, 0.9f to 0.1f), listOf(0.5f to 0.1f, 0.5f to 1f)),
        tpl("u", false, listOf(0.2f to 0.2f, 0.2f to 0.8f, 0.5f to 0.95f, 0.8f to 0.75f, 0.8f to 0.2f, 0.82f to 0.95f)),
        tpl("U", false, listOf(0.15f to 0.1f, 0.2f to 0.85f, 0.5f to 1f, 0.8f to 0.85f, 0.85f to 0.1f)),
        tpl("v", false, listOf(0.15f to 0.2f, 0.5f to 0.95f, 0.85f to 0.2f)),
        tpl("w", false, listOf(0.1f to 0.2f, 0.3f to 0.95f, 0.5f to 0.4f, 0.7f to 0.95f, 0.9f to 0.2f)),
        tpl("x", false, listOf(0.15f to 0.2f, 0.85f to 0.95f), listOf(0.85f to 0.2f, 0.15f to 0.95f)),
        tpl("y", false, listOf(0.2f to 0.15f, 0.5f to 0.6f), listOf(0.85f to 0.15f, 0.35f to 1f)),
        tpl("z", false, listOf(0.15f to 0.2f, 0.85f to 0.2f, 0.15f to 0.95f, 0.85f to 0.95f))
    )
}
