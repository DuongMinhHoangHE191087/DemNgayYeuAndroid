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

    /** Iterative Ramer-Douglas-Peucker with primitive IntArray stack. Keeps first and last. */
    fun simplify(points: List<QPoint>, epsilon: Double): List<QPoint> {
        val n = points.size
        if (n < 3) return points
        val keep = BooleanArray(n)
        keep[0] = true
        keep[n - 1] = true
        var stack = IntArray(64)
        var top = 0
        stack[top++] = 0
        stack[top++] = n - 1
        val eps2 = epsilon * epsilon
        while (top > 0) {
            val hi = stack[--top]
            val lo = stack[--top]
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
                if (top + 4 > stack.size) {
                    stack = stack.copyOf(stack.size * 2)
                }
                stack[top++] = lo
                stack[top++] = bestIdx
                stack[top++] = bestIdx
                stack[top++] = hi
            }
        }
        val kept = ArrayList<QPoint>(n)
        for (i in 0 until n) if (keep[i]) kept.add(points[i])
        return kept
    }

    fun encode(points: List<QPoint>, epsilon: Double = 2.0): String {
        val clean = ArrayList<QPoint>(points.size)
        for (p in points) {
            val q = if (p.x in 0..COORD_MAX && p.y in 0..COORD_MAX) p
            else QPoint(p.x.coerceIn(0, COORD_MAX), p.y.coerceIn(0, COORD_MAX))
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
        val buf = ByteArray(points.size * 6 + 5)
        var pos = putVarint(buf, 0, points.size)
        var px = 0
        var py = 0
        for (i in points.indices) {
            val pt = points[i]
            val dx = if (i == 0) pt.x else pt.x - px
            val dy = if (i == 0) pt.y else pt.y - py
            pos = putVarint(buf, pos, zigzag(dx))
            pos = putVarint(buf, pos, zigzag(dy))
            px = pt.x
            py = pt.y
        }
        return Base64.Default.encode(buf, 0, pos)
    }

    private fun zigzag(n: Int): Int = (n shl 1) xor (n shr 31)

    private fun putVarint(buf: ByteArray, start: Int, value: Int): Int {
        var pos = start
        var v = value
        while ((v and 0x7F.inv()) != 0) {
            buf[pos++] = ((v and 0x7F) or 0x80).toByte()
            v = v ushr 7
        }
        buf[pos++] = v.toByte()
        return pos
    }

    private fun read(bytes: ByteArray): List<QPoint> {
        var pos = 0
        val len = bytes.size
        // Unboxed varint decoder: advances `pos` inline so decode() creates zero IntRef/Integer objects.
        var count = 0L
        var cShift = 0
        var cDone = false
        while (pos < len && cShift < 35) {
            val b = bytes[pos++].toInt() and 0xFF
            count = count or ((b and 0x7F).toLong() shl cShift)
            if ((b and 0x80) == 0) {
                cDone = count <= Int.MAX_VALUE
                break
            }
            cShift += 7
        }
        if (!cDone) return emptyList()
        val countInt = count.toInt()
        if (countInt > MAX_POINTS || countInt > len) return emptyList()
        val result = ArrayList<QPoint>(countInt)
        var x = 0
        var y = 0
        for (i in 0 until countInt) {
            var zxL = 0L
            var xShift = 0
            var xOk = false
            while (pos < len && xShift < 35) {
                val b = bytes[pos++].toInt() and 0xFF
                zxL = zxL or ((b and 0x7F).toLong() shl xShift)
                if ((b and 0x80) == 0) {
                    xOk = zxL <= Int.MAX_VALUE
                    break
                }
                xShift += 7
            }
            if (!xOk) return emptyList()
            var zyL = 0L
            var yShift = 0
            var yOk = false
            while (pos < len && yShift < 35) {
                val b = bytes[pos++].toInt() and 0xFF
                zyL = zyL or ((b and 0x7F).toLong() shl yShift)
                if ((b and 0x80) == 0) {
                    yOk = zyL <= Int.MAX_VALUE
                    break
                }
                yShift += 7
            }
            if (!yOk) return emptyList()
            val zx = zxL.toInt()
            val zy = zyL.toInt()
            val dx = (zx ushr 1) xor -(zx and 1)
            val dy = (zy ushr 1) xor -(zy and 1)
            x = if (i == 0) dx else x + dx
            y = if (i == 0) dy else y + dy
            if (x !in 0..COORD_MAX || y !in 0..COORD_MAX) return emptyList()
            result.add(QPoint(x, y))
        }
        if (pos != len) return emptyList()
        return result
    }
}
