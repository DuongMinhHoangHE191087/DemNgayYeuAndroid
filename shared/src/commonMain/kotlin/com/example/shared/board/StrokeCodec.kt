package com.example.shared.board

import kotlin.io.encoding.Base64
import kotlin.math.roundToInt

data class QPoint(val x: Int, val y: Int)

/** Stroke points on a 0..1023 grid <-> zigzag-varint deltas, base64. Same bytes in JS and Swift (golden vectors). */
object StrokeCodec {
    private const val COORD_MAX = 1023
    private const val MAX_B64 = 8192
    private const val MAX_POINTS = 8192

    fun quantize(v: Float, extent: Float): Int {
        if (extent <= 0f) return 0
        return (v / extent * COORD_MAX).roundToInt().coerceIn(0, COORD_MAX)
    }

    /** Iterative Ramer-Douglas-Peucker. Keeps first and last. */
    fun simplify(points: List<QPoint>, epsilon: Double): List<QPoint> {
        if (points.size < 3) return points
        val keep = BooleanArray(points.size)
        keep[0] = true
        keep[points.size - 1] = true
        val stack = ArrayDeque<IntArray>()
        stack.addLast(intArrayOf(0, points.size - 1))
        val eps2 = epsilon * epsilon
        while (stack.isNotEmpty()) {
            val range = stack.removeLast()
            val lo = range[0]
            val hi = range[1]
            if (hi - lo < 2) continue
            val a = points[lo]
            val b = points[hi]
            val dx = (b.x - a.x).toDouble()
            val dy = (b.y - a.y).toDouble()
            val len2 = dx * dx + dy * dy
            var best = -1.0
            var bestIdx = -1
            for (i in lo + 1 until hi) {
                val px = (points[i].x - a.x).toDouble()
                val py = (points[i].y - a.y).toDouble()
                // squared distance to the segment a-b (to point a when it is degenerate)
                // (projection clamped to the segment; the in-segment case stays exact for collinear integer points)
                val dot = px * dx + py * dy
                val d2 = when {
                    len2 == 0.0 || dot <= 0.0 -> px * px + py * py
                    dot >= len2 -> (px - dx) * (px - dx) + (py - dy) * (py - dy)
                    else -> {
                        val cross = dx * py - dy * px
                        cross * cross / len2
                    }
                }
                if (d2 > best) {
                    best = d2
                    bestIdx = i
                }
            }
            if (bestIdx >= 0 && best > eps2) {
                keep[bestIdx] = true
                stack.addLast(intArrayOf(lo, bestIdx))
                stack.addLast(intArrayOf(bestIdx, hi))
            }
        }
        return points.filterIndexed { i, _ -> keep[i] }
    }

    fun encode(points: List<QPoint>, epsilon: Double = 2.0): String {
        val clean = ArrayList<QPoint>(points.size)
        for (p in points) {
            val q = QPoint(p.x.coerceIn(0, COORD_MAX), p.y.coerceIn(0, COORD_MAX))
            if (clean.isEmpty() || clean.last() != q) clean.add(q)
        }
        var eps = epsilon
        var current = simplify(clean, eps)
        var out = write(current)
        var retries = 0
        while (out.length > MAX_B64 && retries < 6) {
            eps *= 2
            current = simplify(clean, eps)
            out = write(current)
            retries++
        }
        while (out.length > MAX_B64 && current.size > 2) {
            val last = current.size - 1
            current = current.filterIndexed { i, _ -> i == 0 || i == last || (i - 1) % 2 == 0 }
            out = write(current)
        }
        return out
    }

    /** Empty list on any malformed input; never throws. */
    fun decode(p: String): List<QPoint> =
        try {
            read(Base64.Default.decode(p))
        } catch (e: Exception) {
            emptyList()
        }

    private fun write(points: List<QPoint>): String {
        val out = ArrayList<Byte>(points.size * 4 + 4)
        putVarint(out, points.size)
        var px = 0
        var py = 0
        points.forEachIndexed { i, pt ->
            val dx = if (i == 0) pt.x else pt.x - px
            val dy = if (i == 0) pt.y else pt.y - py
            putVarint(out, zigzag(dx))
            putVarint(out, zigzag(dy))
            px = pt.x
            py = pt.y
        }
        return Base64.Default.encode(out.toByteArray())
    }

    private fun zigzag(n: Int): Int = (n shl 1) xor (n shr 31)

    private fun putVarint(out: MutableList<Byte>, value: Int) {
        var v = value
        while ((v and 0x7F.inv()) != 0) {
            out.add(((v and 0x7F) or 0x80).toByte())
            v = v ushr 7
        }
        out.add(v.toByte())
    }

    private fun read(bytes: ByteArray): List<QPoint> {
        var pos = 0
        // null on a truncated or over-long varint
        fun varint(): Int? {
            var result = 0L
            var shift = 0
            while (pos < bytes.size && shift < 35) {
                val b = bytes[pos++].toInt() and 0xFF
                result = result or ((b and 0x7F).toLong() shl shift)
                if ((b and 0x80) == 0) return if (result <= Int.MAX_VALUE) result.toInt() else null
                shift += 7
            }
            return null
        }
        val count = varint() ?: return emptyList()
        if (count > MAX_POINTS || count > bytes.size) return emptyList()
        val result = ArrayList<QPoint>(count)
        var x = 0
        var y = 0
        for (i in 0 until count) {
            val zx = varint() ?: return emptyList()
            val zy = varint() ?: return emptyList()
            val dx = (zx ushr 1) xor -(zx and 1)
            val dy = (zy ushr 1) xor -(zy and 1)
            x = if (i == 0) dx else x + dx
            y = if (i == 0) dy else y + dy
            if (x !in 0..COORD_MAX || y !in 0..COORD_MAX) return emptyList()
            result.add(QPoint(x, y))
        }
        if (pos != bytes.size) return emptyList()
        return result
    }
}
