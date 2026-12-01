package com.example.shared.board

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BoardExpiryTest {
    private val ttl = 1000L

    private fun el(at: Long, z: Int = 0) = BoardElement(t = "icon", by = "u", at = at, z = z, k = "❤️", x = 100, y = 100, size = 1)

    @Test
    fun visibleBoundaryExactlyTtlIsGone() {
        val doc = BoardDoc(
            elements = mapOf("old" to el(1000), "new" to el(1001)),
            reactions = mapOf("u1" to BoardReaction("❤️", 1000), "u2" to BoardReaction("😍", 1001)),
        )
        val v = BoardExpiry.visible(doc, nowMs = 2000, ttlMs = ttl)
        assertEquals(setOf("new"), v.elements.keys)
        assertEquals(setOf("u2"), v.reactions.keys)
    }

    @Test
    fun expiredIdsAtOrOverBoundary() {
        val doc = BoardDoc(elements = mapOf("a" to el(999), "b" to el(1000), "c" to el(1001)))
        assertEquals(setOf("a", "b"), BoardExpiry.expiredIds(doc, 2000, ttl))
    }

    @Test
    fun nextExpiryPicksEarliestFutureAcrossElementsAndReactions() {
        val doc = BoardDoc(
            elements = mapOf("a" to el(500), "b" to el(1500)),
            reactions = mapOf("u" to BoardReaction("❤️", 1200)),
        )
        // expiries: 1500 (<= now, ignored), 2200 (reaction), 2500
        assertEquals(2200L, BoardExpiry.nextExpiryMs(doc, 2000, ttl))
    }

    @Test
    fun nextExpiryNullWhenEmptyOrAllExpired() {
        assertNull(BoardExpiry.nextExpiryMs(BoardDoc(), 2000, ttl))
        assertNull(BoardExpiry.nextExpiryMs(BoardDoc(elements = mapOf("a" to el(500))), 2000, ttl))
    }

    @Test
    fun orderedByZThenAtThenId() {
        val doc = BoardDoc(elements = mapOf("b" to el(5, 1), "a" to el(5, 1), "c" to el(1, 1), "d" to el(9, 0)))
        assertEquals(listOf("d", "c", "a", "b"), BoardExpiry.ordered(doc).map { it.first })
    }

    @Test
    fun hitPicksTopZ() {
        val doc = BoardDoc(elements = mapOf("low" to el(1, 0), "high" to el(2, 5)))
        assertEquals("high", BoardHitTest.hit(doc, 100, 100))
    }

    @Test
    fun missReturnsNull() {
        val doc = BoardDoc(elements = mapOf("a" to el(1)))
        assertNull(BoardHitTest.hit(doc, 900, 900))
        assertNull(BoardHitTest.hit(BoardDoc(), 0, 0))
    }

    @Test
    fun strokeHitUsesSegmentDistance() {
        val p = StrokeCodec.encode(listOf(QPoint(100, 100), QPoint(300, 100)))
        val s = BoardElement(t = "stroke", by = "u", at = 1, c = "#FFFFFF", w = 1, b = "pen", p = p)
        val doc = BoardDoc(elements = mapOf("s" to s))
        assertEquals("s", BoardHitTest.hit(doc, 200, 120)) // 20 <= 24 + 3/2
        assertNull(BoardHitTest.hit(doc, 200, 140)) // 40 > 25.5
        assertNull(BoardHitTest.hit(doc, 400, 100)) // beyond the end
    }

    @Test
    fun textHitUsesCentredBox() {
        val t = BoardElement(t = "text", by = "u", at = 1, s = "abcd", x = 500, y = 500, size = 1) // 32 units
        val doc = BoardDoc(elements = mapOf("t" to t))
        // half width = 4 * 32 * 0.55 / 2 + 24 = 59.2
        assertEquals("t", BoardHitTest.hit(doc, 555, 500))
        assertNull(BoardHitTest.hit(doc, 565, 500))
    }
}
