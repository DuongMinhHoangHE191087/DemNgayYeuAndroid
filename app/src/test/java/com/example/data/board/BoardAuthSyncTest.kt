package com.example.data.board

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BoardAuthSyncTest {

    private val log = mutableListOf<String>()
    private var cached: String? = null

    private fun TestScope.sync(deleteToken: suspend () -> Unit = { log += "delete" }) = BoardAuthSync(
        scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        register = { log += "register:$it" },
        deleteToken = deleteToken,
        clearCache = { log += "clear:$it" },
        refreshWidget = { log += "refresh" },
        cachedRelId = { cached },
    )

    @Test
    fun initialUid_registers() = runTest {
        sync().onAuth("A")
        assertEquals(listOf("register:A"), log)
    }

    @Test
    fun initialNull_doesNothing() = runTest {
        sync().onAuth(null)
        assertEquals(emptyList<String>(), log)
    }

    @Test
    fun sameUidTwice_doesNothingMore() = runTest {
        val s = sync()
        s.onAuth("A")
        s.onAuth("A")
        assertEquals(listOf("register:A"), log)
    }

    @Test
    fun aToB_deletesClearsRefreshesRegistersB() = runTest {
        val s = sync()
        s.onAuth("A")
        log.clear()
        s.onAuth("B")
        assertEquals(listOf("clear:null", "refresh", "delete", "register:B"), log)
    }

    @Test
    fun aToNull_cleansWithoutRegister() = runTest {
        val s = sync()
        s.onAuth("A")
        log.clear()
        s.onAuth(null)
        assertEquals(listOf("clear:null", "refresh", "delete"), log)
    }

    @Test
    fun nullToA_registers() = runTest {
        val s = sync()
        s.onAuth(null)
        s.onAuth("A")
        assertEquals(listOf("register:A"), log)
    }

    @Test
    fun failingStep_doesNotStopLaterSteps() = runTest {
        val s = sync(deleteToken = { error("offline") })
        s.onAuth("A")
        log.clear()
        s.onAuth("B")
        assertEquals(listOf("clear:null", "refresh", "register:B"), log)
    }

    @Test
    fun relChange_toDifferentId_clears() = runTest {
        cached = "r1"
        sync().onRelationship("r2")
        assertEquals(listOf("clear:null", "refresh"), log)
    }

    @Test
    fun relThenNull_clearsThatRelAndRefreshes() = runTest {
        val s = sync()
        s.onRelationship("r1")
        s.onRelationship(null)
        assertEquals(listOf("clear:r1", "refresh"), log)
    }

    @Test
    fun nullFirst_isNoOp() = runTest {
        sync().onRelationship(null)
        assertEquals(emptyList<String>(), log)
    }

    @Test
    fun nullTwice_clearsOnlyOnce() = runTest {
        val s = sync()
        s.onRelationship("r1")
        s.onRelationship(null)
        s.onRelationship(null)
        assertEquals(listOf("clear:r1", "refresh"), log)
    }

    @Test
    fun r1ToR2ToNull_clearsR2() = runTest {
        val s = sync()
        s.onRelationship("r1")
        s.onRelationship("r2")
        s.onRelationship(null)
        assertEquals(listOf("clear:r1", "refresh", "clear:r2", "refresh"), log)
    }

    @Test
    fun unpair_failingClear_stillRefreshes() = runTest {
        val s = BoardAuthSync(
            scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
            register = {},
            deleteToken = {},
            clearCache = { error("disk") },
            refreshWidget = { log += "refresh" },
            cachedRelId = { null },
        )
        s.onRelationship("r1")
        s.onRelationship(null)
        assertEquals(listOf("refresh"), log)
    }

    @Test
    fun relSame_orNothingCached_doesNotClearFullCache() = runTest {
        cached = "r1"
        val s = sync()
        s.onRelationship("r1")
        cached = null
        s.onRelationship("r2")
        // F12: only the previous relationship is invalidated, never the whole cache.
        assertEquals(listOf("clear:r1", "refresh"), log)
    }

    @Test
    fun directSwitch_withEmptyCache_invalidatesPrevious() = runTest {
        val s = sync()
        s.onRelationship("r1")
        s.onRelationship("r2")
        assertEquals(listOf("clear:r1", "refresh"), log)
    }

    @Test
    fun hangingTokenDelete_doesNotDelayLocalClearOrRelationshipWork() = runTest {
        val gate = CompletableDeferred<Unit>()
        val s = sync(deleteToken = { gate.await(); log += "delete" })
        s.onAuth("A")
        log.clear()
        s.onAuth("B")
        // F11: cache + widget are cleared although the token delete is still pending.
        assertEquals(listOf("clear:null", "refresh"), log)
        s.onRelationship("r1")
        s.onRelationship(null)
        assertEquals(listOf("clear:null", "refresh", "clear:r1", "refresh"), log)
        gate.complete(Unit)
        assertEquals(listOf("clear:null", "refresh", "clear:r1", "refresh", "delete", "register:B"), log)
    }

    @Test
    fun register_skippedWhenAccountChangedMeanwhile() = runTest {
        val gate = CompletableDeferred<Unit>()
        val s = sync(deleteToken = { gate.await(); log += "delete" })
        s.onAuth("A")
        log.clear()
        s.onAuth("B")
        s.onAuth(null)
        gate.complete(Unit)
        assertEquals(false, log.contains("register:B"))
    }
}
