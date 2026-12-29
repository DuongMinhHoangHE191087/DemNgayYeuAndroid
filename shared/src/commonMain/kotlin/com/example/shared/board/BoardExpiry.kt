package com.example.shared.board

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object BoardExpiry {
    /** Keeps elements and reactions with `at > nowMs - ttlMs` (exactly ttl old is gone). */
    fun visible(doc: BoardDoc, nowMs: Long, ttlMs: Long = BoardPolicy.TTL_MS): BoardDoc {
        val cutoff = nowMs - ttlMs
        return doc.copy(
            elements = doc.elements.filterValues { it.at > cutoff },
            reactions = doc.reactions.filterValues { it.at > cutoff },
        )
    }

    fun expiredIds(doc: BoardDoc, nowMs: Long, ttlMs: Long = BoardPolicy.TTL_MS): Set<String> {
        val cutoff = nowMs - ttlMs
        return doc.elements.filterValues { it.at <= cutoff }.keys
    }

    /** Smallest `at + ttlMs` strictly after nowMs over elements and reactions; null when none. */
    fun nextExpiryMs(doc: BoardDoc, nowMs: Long, ttlMs: Long = BoardPolicy.TTL_MS): Long? =
        (doc.elements.values.map { it.at } + doc.reactions.values.map { it.at })
            .map { it + ttlMs }
            .filter { it > nowMs }
            .minOrNull()

    /** True when at least one drawing element is still within the 24h TTL window. */
    fun hasActiveElements(doc: BoardDoc, nowMs: Long, ttlMs: Long = BoardPolicy.TTL_MS): Boolean {
        val cutoff = nowMs - ttlMs
        return doc.elements.values.any { it.at > cutoff }
    }

    /** Remaining milliseconds until the newest element expires (null when no active elements). */
    fun remainingUntilEmptyMs(doc: BoardDoc, nowMs: Long, ttlMs: Long = BoardPolicy.TTL_MS): Long? {
        val cutoff = nowMs - ttlMs
        var maxAt = Long.MIN_VALUE
        for (e in doc.elements.values) {
            if (e.at > cutoff && e.at > maxAt) maxAt = e.at
        }
        return if (maxAt == Long.MIN_VALUE) null else (maxAt + ttlMs - nowMs).coerceAtLeast(0L)
    }

    /** Draw order: z, then at, then id. */
    fun ordered(doc: BoardDoc): List<Pair<String, BoardElement>> =
        doc.elements.entries
            .sortedWith(compareBy<Map.Entry<String, BoardElement>>({ it.value.z }, { it.value.at }, { it.key }))
            .map { it.key to it.value }
}

object BoardHitTest {
    /** Topmost element (reverse draw order) whose shape is within `radius` board units of (x, y). */
    fun hit(doc: BoardDoc, x: Int, y: Int, radius: Int = 24): String? =
        BoardExpiry.ordered(doc).asReversed().firstOrNull { (_, e) -> hits(e, x, y, radius) }?.first

    private fun hits(e: BoardElement, x: Int, y: Int, radius: Int): Boolean = when (e.t) {
        BoardElementType.STROKE -> hitsStroke(e, x, y, radius)
        BoardElementType.TEXT -> {
            val ex = e.x
            val ey = e.y
            if (ex == null || ey == null) {
                false
            } else {
                val size = BoardPolicy.textSizeUnits(e.size ?: 1)
                val halfW = (e.s?.length ?: 0) * size * 0.55 / 2 + radius
                abs(x - ex) <= halfW && abs(y - ey) <= size / 2.0 + radius
            }
        }
        BoardElementType.ICON -> {
            val ex = e.x
            val ey = e.y
            if (ex == null || ey == null) {
                false
            } else {
                val half = BoardPolicy.iconSizeUnits(e.size ?: 1) / 2.0 + radius
                abs(x - ex) <= half && abs(y - ey) <= half
            }
        }
        else -> false
    }

    private fun hitsStroke(e: BoardElement, x: Int, y: Int, radius: Int): Boolean {
        val pts = StrokeCodec.decode(e.p ?: return false)
        if (pts.isEmpty()) return false
        val limit = radius + BoardPolicy.strokeWidthUnits(e.w ?: 1) / 2.0
        if (pts.size == 1) return dist(x, y, pts[0], pts[0]) <= limit
        for (i in 0 until pts.size - 1) if (dist(x, y, pts[i], pts[i + 1]) <= limit) return true
        return false
    }

    /** Distance from (px, py) to the segment a-b (to a when degenerate). */
    private fun dist(px: Int, py: Int, a: QPoint, b: QPoint): Double {
        val dx = (b.x - a.x).toDouble()
        val dy = (b.y - a.y).toDouble()
        val len2 = dx * dx + dy * dy
        val t = if (len2 == 0.0) 0.0 else max(0.0, min(1.0, ((px - a.x) * dx + (py - a.y) * dy) / len2))
        val cx = a.x + t * dx
        val cy = a.y + t * dy
        return kotlin.math.hypot(px - cx, py - cy)
    }
}
