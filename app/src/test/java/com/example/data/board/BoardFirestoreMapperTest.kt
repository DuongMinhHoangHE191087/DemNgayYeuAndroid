package com.example.data.board

import com.example.shared.board.BoardElement
import com.example.shared.board.BoardPatch
import com.example.shared.board.BoardReaction
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BoardFirestoreMapperTest {

    private val del = Any()
    private val ts = Any()
    private val inc = Any()

    private val stroke = BoardElement(t = "stroke", by = "u1", at = 5L, z = 2, c = "#fff", w = 4, p = "1,2,3,4")
    private val text = BoardElement(t = "text", by = "u2", at = 9L, s = "hi", x = 10, y = 20, size = 18, f = "serif")

    @Test
    fun nullData_isNull() {
        assertNull(BoardFirestoreMapper.fromData(null))
    }

    @Test
    fun elementMap_omitsNulls_andRoundTrips() {
        val m = BoardFirestoreMapper.elementToMap(stroke)
        assertEquals(setOf("t", "by", "at", "z", "c", "w", "p"), m.keys)
        val doc = BoardFirestoreMapper.fromData(mapOf("elements" to mapOf("a" to m)))!!
        assertEquals(stroke, doc.elements["a"])
    }

    @Test
    fun fromData_fullDoc_roundTrips() {
        val data = mapOf<String, Any?>(
            "schema" to 1L,
            "rev" to 7L,
            "updatedBy" to "u1",
            "updatedAt" to Timestamp(1_700_000_000L, 0),
            "frameId" to "wood",
            "background" to "white",
            "elements" to mapOf(
                "a" to BoardFirestoreMapper.elementToMap(stroke),
                "b" to BoardFirestoreMapper.elementToMap(text),
            ),
            "reactions" to mapOf("u2" to mapOf("e" to "heart", "at" to 11L)),
        )
        val doc = BoardFirestoreMapper.fromData(data)!!
        assertEquals(7L, doc.rev)
        assertEquals("u1", doc.updatedBy)
        assertEquals("wood", doc.frameId)
        assertEquals("white", doc.background)
        assertEquals(stroke, doc.elements["a"])
        assertEquals(text, doc.elements["b"])
        assertEquals(BoardReaction("heart", 11L), doc.reactions["u2"])
    }

    @Test
    fun doubleCoordinate_mapsToInt() {
        val raw = mapOf("t" to "text", "by" to "u", "at" to 3.0, "x" to 12.0, "y" to 7L, "size" to 18.0)
        val e = BoardFirestoreMapper.fromData(mapOf("elements" to mapOf("a" to raw)))!!.elements["a"]!!
        assertEquals(12, e.x)
        assertEquals(7, e.y)
        assertEquals(18, e.size)
        assertEquals(3L, e.at)
    }

    @Test
    fun updatedAt_timestampDateAndNull() {
        val fromTs = BoardFirestoreMapper.fromData(mapOf("updatedAt" to Timestamp(1_700_000_000L, 0)))!!
        assertEquals(1_700_000_000_000L, fromTs.updatedAtMs)
        val fromDate = BoardFirestoreMapper.fromData(mapOf("updatedAt" to Date(1234L)))!!
        assertEquals(1234L, fromDate.updatedAtMs)
        assertEquals(0L, BoardFirestoreMapper.fromData(mapOf("updatedAt" to null))!!.updatedAtMs)
        assertEquals(0L, BoardFirestoreMapper.fromData(emptyMap())!!.updatedAtMs)
    }

    @Test
    fun malformedElements_areSkipped() {
        val good = BoardFirestoreMapper.elementToMap(stroke)
        val doc = BoardFirestoreMapper.fromData(
            mapOf(
                "elements" to mapOf(
                    "ok" to good,
                    "noType" to mapOf("by" to "u", "at" to 1L),
                    "badAt" to mapOf("t" to "text", "by" to "u", "at" to "x"),
                    "notMap" to "junk",
                    "nul" to null,
                ),
                "reactions" to mapOf("u1" to mapOf("e" to 5), "u2" to "junk"),
            ),
        )!!
        assertEquals(setOf("ok"), doc.elements.keys)
        assertTrue(doc.reactions.isEmpty())
    }

    @Test
    fun setPayload_setDeleteFrame_paths() {
        val patch = BoardPatch(set = mapOf("a" to stroke), delete = setOf("b"), frameId = "wood")
        val (payload, paths) = BoardFirestoreMapper.setPayload("u1", patch, del, ts, inc)
        assertEquals(
            listOf(
                listOf("schema"), listOf("updatedBy"), listOf("updatedAt"), listOf("rev"),
                listOf("elements", "a"), listOf("elements", "b"), listOf("frameId"),
            ),
            paths,
        )
        assertEquals(1, payload["schema"])
        assertEquals("u1", payload["updatedBy"])
        assertTrue(ts === payload["updatedAt"])
        assertTrue(inc === payload["rev"])
        assertEquals("wood", payload["frameId"])
        assertFalse(payload.containsKey("background"))
        @Suppress("UNCHECKED_CAST")
        val elements = payload["elements"] as Map<String, Any>
        assertEquals(BoardFirestoreMapper.elementToMap(stroke), elements["a"])
        assertTrue(del === elements["b"])
    }

    @Test
    fun setPayload_frameOnly_hasNoElements() {
        val (payload, paths) = BoardFirestoreMapper.setPayload("u1", BoardPatch(background = "black"), del, ts, inc)
        assertFalse(payload.containsKey("elements"))
        assertEquals(listOf("background"), paths.last())
        assertEquals(5, paths.size)
    }

    @Test
    fun reactionPayload_setAndClear() {
        val (p, paths) = BoardFirestoreMapper.reactionPayload("u2", "heart", 42L, del, ts)
        assertEquals(listOf("reactions", "u2"), paths.last())
        @Suppress("UNCHECKED_CAST")
        val r = p["reactions"] as Map<String, Any>
        assertEquals(mapOf("e" to "heart", "at" to 42L), r["u2"])
        val (p2, _) = BoardFirestoreMapper.reactionPayload("u2", null, 42L, del, ts)
        @Suppress("UNCHECKED_CAST")
        assertTrue(del === (p2["reactions"] as Map<String, Any>)["u2"])
    }
}
