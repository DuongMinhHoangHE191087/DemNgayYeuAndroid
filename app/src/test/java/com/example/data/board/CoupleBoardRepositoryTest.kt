package com.example.data.board

import com.example.data.cloud.fakes.FakeCloudFunctionsClient
import com.example.shared.board.BoardDoc
import com.example.shared.board.BoardElement
import com.example.shared.board.BoardPatch
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Robolectric only because BoardWidgetCache uses android.util.AtomicFile.
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CoupleBoardRepositoryTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val path = "relationships/r1/board/current"
    private val del = "DEL"
    private val stamp = "TS"

    private class Rec {
        val sets = mutableListOf<Triple<String, Map<String, Any>, List<List<String>>>>()
        var gate: CompletableDeferred<Unit>? = null
        var setError: Throwable? = null
        var server: suspend (String) -> Map<String, Any?>? = { null }
        var onData: ((Map<String, Any?>?) -> Unit)? = null
        var onError: ((Throwable) -> Unit)? = null
        var removed = 0
    }

    private val rec = Rec()
    private val ops = BoardFirestoreOps(
        setMerge = { p, d, f ->
            rec.sets += Triple(p, d, f)
            rec.setError?.let { throw it }
            rec.gate?.await()
        },
        listen = { _, onData, onError ->
            rec.onData = onData
            rec.onError = onError
            val remover: () -> Unit = { rec.removed++ }
            remover
        },
        getServer = { rec.server(it) },
        isPermissionDenied = { it is SecurityException },
        delete = del,
        serverTimestamp = { stamp },
        increment = { "INC$it" },
    )

    private var cached = 0
    private val cache by lazy { BoardWidgetCache(tmp.root) { "u1" } }
    private val functions = FakeCloudFunctionsClient()
    private val repo by lazy { FirestoreCoupleBoardRepository(ops, functions, cache, { cached++ }, { 1234L }) }

    private val el = BoardElement(t = "text", by = "u1", at = 1L, s = "hi", x = 1, y = 2, size = 18)

    @Test
    fun sendPayload() = runTest {
        val r = repo.send("r1", "u1", BoardPatch(set = mapOf("a" to el), delete = setOf("b"), frameId = "wood"))
        assertEquals(SendResult.SENT, r)
        val (p, data, paths) = rec.sets.single()
        assertEquals(path, p)
        assertEquals(
            mapOf(
                "schema" to 1,
                "updatedBy" to "u1",
                "updatedAt" to stamp,
                "rev" to "INC1",
                "elements" to mapOf("a" to BoardFirestoreMapper.elementToMap(el), "b" to del),
                "frameId" to "wood",
            ),
            data,
        )
        assertEquals(
            listOf(
                listOf("schema"), listOf("updatedBy"), listOf("updatedAt"), listOf("rev"),
                listOf("elements", "a"), listOf("elements", "b"), listOf("frameId"),
            ),
            paths,
        )
    }

    @Test
    fun reactClear() = runTest {
        repo.react("r1", "u1", null)
        val (p, data, paths) = rec.sets.single()
        assertEquals(path, p)
        assertEquals(mapOf("u1" to del), data["reactions"])
        assertTrue(listOf("reactions", "u1") in paths)
    }

    @Test
    fun sendFails() = runTest {
        rec.setError = IllegalStateException("boom")
        assertEquals(SendResult.FAILED, repo.send("r1", "u1", BoardPatch(frameId = "x")))
    }

    @Test
    fun sendTimeoutQueues() = runTest {
        val gate = CompletableDeferred<Unit>()
        rec.gate = gate
        assertEquals(SendResult.QUEUED_OFFLINE, repo.send("r1", "u1", BoardPatch(frameId = "x")))
        assertEquals(5000L, currentTime)
        gate.complete(Unit) // late completion changes nothing
        runCurrent()
        assertEquals(1, rec.sets.size)
    }

    @Test
    fun cancelRemovesListener() = runTest {
        val seen = mutableListOf<BoardDoc?>()
        val job = launch { repo.observe("r1", "u1").toList(seen) }
        runCurrent()
        rec.onData!!(null)
        runCurrent()
        assertEquals(listOf<BoardDoc?>(null), seen)
        assertEquals(0, rec.removed)
        job.cancel()
        runCurrent()
        assertEquals(1, rec.removed)
    }

    @Test
    fun fetchOutcomes() = runTest {
        rec.server = { mapOf("rev" to 2L) }
        assertEquals(BoardFetch.Found(BoardDoc(rev = 2)), repo.fetch("r1"))
        rec.server = { null }
        assertEquals(BoardFetch.Found(null), repo.fetch("r1"))
        rec.server = { throw SecurityException("denied") }
        assertEquals(BoardFetch.Denied, repo.fetch("r1"))
        rec.server = { throw IllegalStateException("offline") }
        assertEquals(BoardFetch.Unavailable, repo.fetch("r1"))
    }

    @Test
    fun deniedListenerClearsCache() = runTest {
        val job = collecting()
        rec.onData!!(mapOf("rev" to 2L))
        assertEquals(2L, cache.read()?.board?.rev)
        assertEquals(1, cached)
        rec.onError!!(SecurityException("denied"))
        runCurrent()
        assertNull(cache.read())
        assertEquals(2, cached)
        assertTrue(job.isCompleted)
    }

    @Test
    fun staleSnapshotNotCached() = runTest {
        val job = collecting()
        cache.clear()
        rec.onData!!(mapOf("rev" to 2L))
        assertNull(cache.read())
        assertEquals(0, cached)
        job.cancel()
    }

    @Test
    fun oldRelDeniedClear_doesNotStopLiveListenerCaching() = runTest {
        val job = collecting()
        rec.onData!!(mapOf("rev" to 2L))
        assertEquals(1, cached)
        // BoardPushHandler: an OLD relationship's denied fetch
        cache.clear(onlyRelId = "oldRel")
        rec.onData!!(mapOf("rev" to 3L))
        // onCached fires only when writeIfCurrent succeeded (no read-back: Robolectric on Windows cannot overwrite)
        assertEquals(2, cached)
        assertEquals("r1", cache.read()?.relId)
        job.cancel()
    }

    @Test
    fun keepsakeId() = runTest {
        functions.enqueue(mapOf("id" to "k9"))
        assertEquals("k9", repo.saveKeepsake("r1").getOrNull())
        assertEquals(mapOf("relId" to "r1"), functions.calls.single().data)
        functions.enqueue(emptyMap())
        assertTrue(repo.saveKeepsake("r1").isFailure)
    }

    private fun TestScope.collecting() = launch { repo.observe("r1", "u1").collect { } }.also { runCurrent() }
}
