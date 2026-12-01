package com.example.shared.board

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BoardModelsTest {
    private val stroke = BoardElement(t = BoardElementType.STROKE, by = "u1", at = 100L, z = 1, c = "#FFFFFF", w = 2, b = "pen", p = "AA==")
    private val text = BoardElement(t = BoardElementType.TEXT, by = "u2", at = 200L, s = "Anh yêu em", x = 10, y = 20, size = 3, c = "#FF5C8A", f = "hand")
    private val icon = BoardElement(t = BoardElementType.ICON, by = "u1", at = 300L, k = "❤️", x = 500, y = 600, size = 2, r = 15)

    @Test
    fun roundTrip_oneElementOfEachType() {
        val doc = BoardDoc(
            rev = 7, updatedBy = "u1", updatedAtMs = 999L, frameId = "hearts", background = "navy",
            elements = mapOf("a" to stroke, "b" to text, "c" to icon),
            reactions = mapOf("u1" to BoardReaction("😍", 123L)),
        )
        assertEquals(doc, BoardJson.decode(BoardJson.encode(doc)))
    }

    @Test
    fun nullFields_areOmitted() {
        val json = BoardJson.encode(BoardDoc(elements = mapOf("a" to icon)))
        assertFalse(json.contains("null"))
        assertFalse(json.contains("\"w\""))
        assertTrue(json.contains("\"k\""))
    }

    @Test
    fun unknownKeys_areIgnored() {
        val doc = BoardJson.decode("""{"rev":3,"future":{"x":1},"elements":{"a":{"t":"icon","by":"u","at":1,"k":"🔥","zzz":5}}}""")
        assertNotNull(doc)
        assertEquals(3L, doc.rev)
        assertEquals("🔥", doc.elements["a"]?.k)
    }

    @Test
    fun garbage_decodesToNull() {
        assertNull(BoardJson.decode("not json"))
        assertNull(BoardJson.decode(""))
        assertNull(BoardJson.decode("""{"rev":"abc"}"""))
    }

    @Test
    fun newId_has12AlphanumericChars_andSeededIdsDiffer() {
        val random = Random(1)
        val a = BoardIds.newId(random)
        val b = BoardIds.newId(random)
        val regex = Regex("^[A-Za-z0-9]{12}$")
        assertEquals(12, a.length)
        assertTrue(regex.matches(a))
        assertTrue(regex.matches(b))
        assertNotEquals(a, b)
        assertTrue(regex.matches(BoardIds.newId()))
    }

    @Test
    fun patch_isEmpty_onlyWhenNothingSet() {
        assertTrue(BoardPatch().isEmpty)
        assertFalse(BoardPatch(delete = setOf("a")).isEmpty)
        assertFalse(BoardPatch(frameId = "none").isEmpty)
        assertFalse(BoardPatch(background = "navy").isEmpty)
        assertFalse(BoardPatch(set = mapOf("a" to icon)).isEmpty)
    }
}
