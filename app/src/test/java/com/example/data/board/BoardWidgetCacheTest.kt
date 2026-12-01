package com.example.data.board

import com.example.shared.board.BoardDoc
import com.example.shared.board.BoardElement
import com.example.shared.board.BoardReaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BoardWidgetCacheTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private var uid: String? = "u1"
    private val doc = BoardDoc(
        rev = 3,
        updatedBy = "u1",
        updatedAtMs = 99L,
        frameId = "wood",
        elements = mapOf("a" to BoardElement(t = "text", by = "u1", at = 1L, s = "hi", x = 1, y = 2, size = 18)),
        reactions = mapOf("u2" to BoardReaction("heart", 5L)),
    )

    private fun cache() = BoardWidgetCache(tmp.root) { uid }
    private val cacheFile get() = File(tmp.root, "board/widget_board.json")

    @Test
    fun roundTrip() {
        val c = cache()
        assertTrue(c.writeIfCurrent(c.generation(), "r1", "u1", doc))
        assertEquals(BoardWidgetCache.Cached("r1", "u1", doc), c.read())
    }

    @Test
    fun olderServerTimestamp_doesNotOverwriteNewer() {
        val c = cache()
        val newer = doc.copy(updatedAtMs = 200L)
        assertTrue(c.writeIfCurrent(c.generation(), "r1", "u1", newer))
        // F14: a delayed push fetch carries an older server time than the listener's snapshot.
        assertFalse(c.writeIfCurrent(c.generation(), "r1", "u1", doc.copy(updatedAtMs = 100L, rev = 1)))
        assertEquals(newer, c.read()?.board)
        // Same time, a pending local write (no server time yet) and another relationship are all accepted.
        assertTrue(c.writeIfCurrent(c.generation(), "r1", "u1", newer.copy(rev = 4)))
        assertTrue(c.writeIfCurrent(c.generation(), "r1", "u1", doc.copy(updatedAtMs = 0L)))
        assertTrue(c.writeIfCurrent(c.generation(), "r1", "u1", newer))
        assertTrue(c.writeIfCurrent(c.generation(), "r2", "u1", doc.copy(updatedAtMs = 50L)))
    }

    @Test
    fun emptyCache_readsNull() {
        assertNull(cache().read())
    }

    @Test
    fun corruptFile_readsNull() {
        cacheFile.parentFile!!.mkdirs()
        cacheFile.writeText("{not json")
        assertNull(cache().read())
    }

    @Test
    fun staleGeneration_notWritten() {
        val c = cache()
        val gen = c.generation()
        c.clear()
        assertEquals(gen + 1, c.generation())
        assertFalse(c.writeIfCurrent(gen, "r1", "u1", doc))
        assertFalse(cacheFile.exists())
        assertNull(c.read())
    }

    @Test
    fun otherSignedInUid_notWritten() {
        val c = cache()
        uid = "u2"
        assertFalse(c.writeIfCurrent(c.generation(), "r1", "u1", doc))
        assertFalse(cacheFile.exists())
    }

    @Test
    fun cachedUidMismatch_readsNull() {
        val c = cache()
        assertTrue(c.writeIfCurrent(c.generation(), "r1", "u1", doc))
        uid = "u2"
        assertNull(c.read())
        uid = null
        assertNull(c.read())
    }

    @Test
    fun clearOtherRel_keepsFile_soLiveWritersStillWrite() {
        val c = cache()
        assertTrue(c.writeIfCurrent(c.generation(), "r2", "u1", doc))
        val gen = c.generation()
        c.clear("r1")
        assertEquals("r2", c.read()?.relId)
        // (return value only: Robolectric on Windows cannot rename over an existing file, so no read-back of the overwrite)
        assertTrue(c.writeIfCurrent(gen, "r2", "u1", doc.copy(rev = 4)))
    }

    @Test
    fun clearRel_withNoFile_stillRejectsPendingWriterForThatRel() {
        val c = cache()
        val gen = c.generation() // a fetch authorized before unpair captured this
        c.clear("r1")
        assertFalse(c.writeIfCurrent(gen, "r1", "u1", doc))
        assertFalse(cacheFile.exists())
        // a writer that starts after the clear (any rel) works
        assertTrue(c.writeIfCurrent(c.generation(), "r2", "u1", doc))
    }

    @Test
    fun clearRel_withNoFile_keepsOtherRelListenerWriting() {
        val c = cache()
        val r2Gen = c.generation() // r2's listener captured this
        c.clear("r1")
        assertTrue(c.writeIfCurrent(r2Gen, "r2", "u1", doc))
        assertEquals("r2", c.read()?.relId)
    }

    @Test
    fun clearRel_rejectsInFlightWriteOfThatRel_whileFileHoldsOtherRel() {
        val c = cache()
        assertTrue(c.writeIfCurrent(c.generation(), "r2", "u1", doc))
        val r1Gen = c.generation()
        c.clear("r1")
        assertFalse(c.writeIfCurrent(r1Gen, "r1", "u1", doc))
        assertEquals("r2", c.read()?.relId)
    }

    @Test
    fun clearAll_rejectsAllOldGens_forEveryRel() {
        val c = cache()
        val gen = c.generation()
        c.clear("r1")
        c.clear()
        assertFalse(c.writeIfCurrent(gen, "r2", "u1", doc))
        assertFalse(c.writeIfCurrent(gen, "r1", "u1", doc))
        assertTrue(c.writeIfCurrent(c.generation(), "r1", "u1", doc))
    }

    @Test
    fun clearRel_withCorruptFile_stillRejectsPendingWriterForThatRel() {
        val c = cache()
        cacheFile.parentFile!!.mkdirs()
        cacheFile.writeText("{not json")
        val gen = c.generation()
        c.clear("r1")
        assertFalse(c.writeIfCurrent(gen, "r1", "u1", doc))
    }

    @Test
    fun clearSameRel_bumpsGen() {
        val c = cache()
        assertTrue(c.writeIfCurrent(c.generation(), "r1", "u1", doc))
        val gen = c.generation()
        c.clear("r1")
        assertEquals(gen + 1, c.generation())
        assertFalse(c.writeIfCurrent(gen, "r1", "u1", doc))
    }

    @Test
    fun clearSameRel_andClearAll_delete() {
        val c = cache()
        assertTrue(c.writeIfCurrent(c.generation(), "r1", "u1", doc))
        c.clear("r1")
        assertNull(c.read())
        assertTrue(c.writeIfCurrent(c.generation(), "r1", "u1", doc))
        c.clear()
        assertFalse(cacheFile.exists())
        assertNull(c.read())
    }
}
