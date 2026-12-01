package com.example.push

import com.example.data.board.BoardFetch
import com.example.data.board.BoardWidgetCache
import com.example.data.board.CoupleBoardRepository
import com.example.data.board.FakeCoupleBoardRepository
import com.example.shared.board.BoardDoc
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BoardPushHandlerTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val cache by lazy { BoardWidgetCache(tmp.root) { "u1" } }
    private val cacheFile by lazy { File(tmp.root, "board/widget_board.json") }
    private val doc = BoardDoc(rev = 2, updatedBy = "u2")
    private val fake = FakeCoupleBoardRepository()
    private var refreshes = 0
    private val notified = mutableListOf<String>()

    private fun handler(repo: CoupleBoardRepository? = fake) =
        BoardPushHandler(repo, cache, { refreshes++ }, { notified += it })

    private fun push(vararg extra: Pair<String, String>) =
        mapOf("type" to "board", "relId" to "r1", "kind" to "board") + extra

    @Test
    fun wrongTypeDoesNothing() = runTest {
        fake.fetchResult = BoardFetch.Found(doc)
        handler().handle(push("type" to "other"), "u1")
        assertEquals(0, refreshes)
        assertEquals(emptyList<String>(), notified)
        assertFalse(cacheFile.exists())
    }

    @Test
    fun silentRefreshesWithoutNotify() = runTest {
        fake.fetchResult = BoardFetch.Found(doc)
        handler().handle(push("silent" to "1"), "u1")
        assertEquals(1, refreshes)
        assertEquals(emptyList<String>(), notified)
        assertNotNull(cache.read())
    }

    @Test
    fun normalFetchesWritesRefreshesNotifies() = runTest {
        fake.fetchResult = BoardFetch.Found(doc)
        handler().handle(push(), "u1")
        assertEquals(doc, cache.read()?.board)
        assertEquals(1, refreshes)
        assertEquals(listOf("board"), notified)
    }

    @Test
    fun nullUidDoesNothing() = runTest {
        fake.fetchResult = BoardFetch.Found(doc)
        handler().handle(push(), null)
        assertEquals(0, refreshes)
        assertEquals(emptyList<String>(), notified)
        assertFalse(cacheFile.exists())
    }

    @Test
    fun signOutDuringFetchWritesNothing() = runTest {
        val clearing = object : CoupleBoardRepository by fake {
            override suspend fun fetch(relId: String): BoardFetch {
                cache.clear()
                return BoardFetch.Found(doc)
            }
        }
        handler(clearing).handle(push(), "u1")
        assertFalse(cacheFile.exists())
        assertEquals(0, refreshes)
        assertEquals(emptyList<String>(), notified)
    }

    @Test
    fun deniedOldRelClearsOnlyThatCache() = runTest {
        assertEquals(true, cache.writeIfCurrent(cache.generation(), "cur", "u1", doc))
        fake.fetchResult = BoardFetch.Denied
        handler().handle(push("relId" to "old"), "u1")
        assertNotNull(cache.read())
        assertEquals(1, refreshes)
        handler().handle(push("relId" to "cur"), "u1")
        assertNull(cache.read())
        assertEquals(2, refreshes)
        assertEquals(emptyList<String>(), notified)
    }

    @Test
    fun unavailableSkipsWriteAndNotifiesUnlessSilent() = runTest {
        fake.fetchResult = BoardFetch.Unavailable
        handler().handle(push(), "u1")
        handler(null).handle(push("kind" to "reaction"), "u1")
        handler().handle(push("silent" to "1"), "u1")
        assertEquals(listOf("board", "reaction"), notified)
        assertEquals(0, refreshes)
        assertFalse(cacheFile.exists())
    }
}
