package com.example.shared.board

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BoardDiffTest {
    private fun el(by: String, at: Long, z: Int = 0) =
        BoardElement(t = "text", by = by, at = at, z = z, s = "hi", x = 10, y = 10, size = 2, c = "#FFFFFF")

    private fun doc(vararg e: Pair<String, BoardElement>) = BoardDoc(elements = mapOf(*e))

    @Test
    fun diffFindsSetDeleteAndSettings() {
        val base = doc("a" to el("u", 1), "b" to el("u", 2))
        val draft = base.copy(
            elements = mapOf("b" to el("u", 2).copy(s = "changed"), "c" to el("u", 3)),
            frameId = "hearts",
        )
        val p = BoardDiff.diff(base, draft)
        assertEquals(setOf("b", "c"), p.set.keys)
        assertEquals(setOf("a"), p.delete)
        assertEquals("hearts", p.frameId)
        assertNull(p.background)
    }

    @Test
    fun identicalDocsGiveEmptyPatch() {
        val d = doc("a" to el("u", 1))
        assertTrue(BoardDiff.diff(d, d).isEmpty)
    }

    @Test
    fun nullBaseIsEmptyBoard() {
        val d = doc("a" to el("u", 1))
        assertEquals(setOf("a"), BoardDiff.diff(null, d).set.keys)
        assertEquals(d.elements, BoardDiff.apply(null, BoardDiff.diff(null, d)).elements)
    }

    @Test
    fun applyRoundTrips() {
        val base = doc("a" to el("u", 1))
        val draft = base.copy(elements = mapOf("b" to el("u", 2)), background = "navy")
        val out = BoardDiff.apply(base, BoardDiff.diff(base, draft))
        assertEquals(draft.elements, out.elements)
        assertEquals("navy", out.background)
        assertEquals(base.frameId, out.frameId)
    }

    @Test
    fun rebaseKeepsPartnerAndMyUnsentElement() {
        val oldBase = doc("a" to el("me", 1))
        val newBase = doc("a" to el("me", 1), "p" to el("partner", 2))
        val draft = doc("a" to el("me", 1), "m" to el("me", 3))
        val out = BoardDiff.rebase(oldBase, newBase, draft)
        assertEquals(setOf("a", "p", "m"), out.elements.keys)
    }

    @Test
    fun deleteOfAlreadyDeletedIdIsHarmless() {
        val oldBase = doc("a" to el("me", 1), "b" to el("me", 2))
        val newBase = doc("b" to el("me", 2)) // partner already deleted "a"
        val draft = doc("b" to el("me", 2)) // I deleted "a" too
        val out = BoardDiff.rebase(oldBase, newBase, draft)
        assertEquals(setOf("b"), out.elements.keys)
    }

    @Test
    fun nextZ() {
        assertEquals(0, BoardDiff.nextZ(BoardDoc()))
        assertEquals(8, BoardDiff.nextZ(doc("a" to el("u", 1, z = 3), "b" to el("u", 2, z = 7))))
    }
}
