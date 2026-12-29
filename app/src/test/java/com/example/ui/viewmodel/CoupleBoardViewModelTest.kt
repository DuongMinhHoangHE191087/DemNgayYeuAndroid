package com.example.ui.viewmodel

import com.example.data.board.FakeCoupleBoardRepository
import com.example.data.board.SendResult
import com.example.shared.board.BoardDoc
import com.example.shared.board.BoardElement
import com.example.shared.board.BoardExpiry
import com.example.shared.board.BoardPolicy
import com.example.shared.board.BoardReaction
import com.example.shared.board.QPoint
import com.example.shared.board.StrokeCodec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CoupleBoardViewModelTest {

    private val t0 = 1_000_000_000_000L
    private val recent = t0 - 1000
    private val sched = TestCoroutineScheduler()
    private val scope = CoroutineScope(UnconfinedTestDispatcher(sched))
    private val repo = FakeCoupleBoardRepository()
    private val pro = MutableStateFlow(false)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher(sched))
    }

    @After
    fun tearDown() {
        scope.cancel()
        Dispatchers.resetMain()
    }

    private fun vm(board: BoardDoc? = null): CoupleBoardViewModel {
        repo.board.value = board
        return CoupleBoardViewModel(repo, "rel", "me", pro) { t0 + sched.currentTime }
    }

    private fun events(vm: CoupleBoardViewModel): List<BoardEvent> {
        val list = mutableListOf<BoardEvent>()
        scope.launch { vm.events.toList(list) }
        return list
    }

    private fun el(at: Long, by: String = "partner") =
        BoardElement(t = "text", by = by, at = at, s = "x", x = 1, y = 1, size = 1, c = "#FFFFFF", f = "hand")

    private fun doc(n: Int, at: Long) = BoardDoc(elements = (0 until n).associate { "e$it" to el(at - it) })

    private val CoupleBoardViewModel.draft get() = state.value.draft

    @Test
    fun undoRedoAndClear() {
        val vm = vm()
        repeat(3) { vm.addText("a$it", 10, 10) }
        assertEquals(3, vm.draft.elements.size)
        repeat(3) { vm.undo() }
        assertEquals(0, vm.draft.elements.size)
        assertFalse(vm.state.value.canUndo)
        assertTrue(vm.state.value.canRedo)
        vm.redo()
        assertEquals(1, vm.draft.elements.size)
        vm.addText("new", 1, 1)
        assertFalse(vm.state.value.canRedo)
    }

    @Test
    fun undoCapIs50() {
        val vm = vm()
        repeat(55) { vm.addText("a$it", 10, 10) }
        repeat(60) { vm.undo() }
        assertEquals(5, vm.draft.elements.size)
        assertFalse(vm.state.value.canUndo)
    }

    @Test
    fun rebaseKeepsBothSides() {
        val base = BoardDoc(elements = mapOf("b1" to el(recent)))
        val vm = vm(base)
        vm.addText("mine", 5, 5)
        val mineId = vm.draft.elements.keys.single { it != "b1" }
        val withP = base.copy(elements = base.elements + ("P" to el(recent)))
        repo.board.value = withP
        assertEquals(setOf("b1", "P", mineId), vm.draft.elements.keys)
        assertTrue(vm.state.value.hasUnsent)
        // the server echoes my edit back: nothing is unsent any more
        repo.board.value = withP.copy(elements = withP.elements + (mineId to vm.draft.elements.getValue(mineId)))
        assertFalse(vm.state.value.hasUnsent)
    }

    @Test
    fun undoAfterPartnerKeepsP() {
        val base = BoardDoc(elements = mapOf("b1" to el(recent)))
        val vm = vm(base)
        vm.addText("A", 5, 5)
        val aId = vm.draft.elements.keys.single { it != "b1" }
        repo.board.value = base.copy(elements = base.elements + ("P" to el(recent)))
        vm.undo()
        assertEquals(setOf("b1", "P"), vm.draft.elements.keys)
        assertFalse(aId in vm.draft.elements)
        vm.addText("B", 6, 6)
        vm.send()
        val patch = repo.sentPatches.single()
        assertTrue(patch.delete.isEmpty())
        assertEquals(1, patch.set.size)
        assertTrue("P" in vm.draft.elements)
    }

    @Test
    fun freeUserPaywall() {
        val vm = vm()
        val ev = events(vm)
        val before = vm.state.value
        vm.setBrush("neon")
        vm.setColor("#FF0000")
        vm.setWidth(5)
        vm.setFrame("hearts")
        vm.setBackground("navy")
        vm.addIcon("💕", 1, 1)
        assertEquals(List(6) { BoardEvent.OpenPaywall }, ev.toList())
        assertEquals(before, vm.state.value)
    }

    @Test
    fun freeChoicesPass() {
        val vm = vm()
        val ev = events(vm)
        vm.setBrush("pen")
        vm.setColor("#ff5c8a")
        vm.setWidth(4)
        vm.setFrame("none")
        vm.addIcon("❤️", 1, 1)
        assertTrue(ev.isEmpty())
        assertEquals("#FF5C8A", vm.state.value.color)
        assertEquals(4, vm.state.value.widthLevel)
        assertEquals("none", vm.draft.frameId)
        assertEquals(1, vm.draft.elements.size)
    }

    @Test
    fun proChoicesAndFrameSend() {
        pro.value = true
        val vm = vm()
        val ev = events(vm)
        vm.setBrush("neon")
        vm.setFrame("hearts")
        vm.addStroke(listOf(QPoint(1, 1), QPoint(50, 60)))
        assertTrue(ev.isEmpty())
        assertEquals("neon", vm.state.value.brush)
        vm.send()
        val patch = repo.sentPatches.single()
        assertEquals("hearts", patch.frameId)
        assertEquals("neon", patch.set.values.single().b)
    }

    @Test
    fun sendOnlyChangedIds() {
        val vm = vm(BoardDoc(elements = mapOf("b1" to el(recent), "b2" to el(recent))))
        vm.addText("hi", 5, 5)
        vm.send()
        val patch = repo.sentPatches.single()
        assertEquals(1, patch.set.size)
        assertEquals("me", patch.set.values.single().by)
        assertTrue(patch.delete.isEmpty())
        assertNull(vm.state.value.message)
        assertFalse(vm.state.value.sending)
    }

    @Test
    fun emptySendIsNoop() {
        val vm = vm()
        vm.send()
        assertTrue(repo.sentPatches.isEmpty())
    }

    @Test
    fun offlineIsQueued() {
        repo.sendResult = SendResult.QUEUED_OFFLINE
        val vm = vm()
        vm.addText("hi", 5, 5)
        vm.send()
        assertEquals(BoardMessage.QUEUED_OFFLINE, vm.state.value.message)
    }

    @Test
    fun failedKeepsHistory() {
        repo.sendResult = SendResult.FAILED
        val vm = vm()
        vm.addText("hi", 5, 5)
        vm.send()
        assertEquals(BoardMessage.SEND_FAILED, vm.state.value.message)
        assertTrue(vm.state.value.canUndo)
        assertFalse(vm.state.value.sending)
    }

    @Test
    fun historyClearedAfterSent() {
        val vm = vm()
        vm.addText("a", 5, 5)
        vm.addText("b", 5, 5)
        vm.undo()
        vm.send()
        assertFalse(vm.state.value.canUndo)
        assertFalse(vm.state.value.canRedo)
    }

    @Test
    fun historyClearedAfterQueued() {
        repo.sendResult = SendResult.QUEUED_OFFLINE
        val vm = vm()
        vm.addText("a", 5, 5)
        vm.addText("b", 5, 5)
        vm.undo()
        vm.send()
        assertFalse(vm.state.value.canUndo)
        assertFalse(vm.state.value.canRedo)
    }

    @Test
    fun fullAt300() {
        val vm = vm(doc(BoardPolicy.MAX_ELEMENTS, recent))
        vm.addText("one more", 5, 5)
        assertEquals(BoardMessage.FULL, vm.state.value.message)
        assertEquals(BoardPolicy.MAX_ELEMENTS, vm.draft.elements.size)
        assertFalse(vm.state.value.canUndo)
    }

    @Test
    fun expired300DoNotBlock() {
        val expired = doc(BoardPolicy.MAX_ELEMENTS, t0 - BoardPolicy.TTL_MS)
        val vm = vm(expired)
        vm.addText("fresh", 5, 5)
        assertNull(vm.state.value.message)
        vm.send()
        val patch = repo.sentPatches.single()
        assertEquals(expired.elements.keys, patch.delete)
        assertEquals(1, patch.set.size)
    }

    @Test
    fun sendDropsExpiredDraftIds() {
        val vm = vm()
        vm.addText("old", 5, 5)
        sched.advanceTimeBy(BoardPolicy.TTL_MS + 10)
        sched.runCurrent()
        vm.send()
        assertTrue(repo.sentPatches.isEmpty())
    }

    @Test
    fun keepsakeFreeGoesToPaywall() {
        val vm = vm(doc(1, recent))
        val ev = events(vm)
        vm.saveKeepsake()
        assertEquals(listOf<BoardEvent>(BoardEvent.OpenPaywall), ev.toList())
        assertNull(vm.state.value.message)
    }

    @Test
    fun keepsakeMessages() {
        pro.value = true
        val vm = vm(doc(1, recent))
        vm.saveKeepsake()
        assertEquals(BoardMessage.KEEPSAKE_SAVED, vm.state.value.message)
        repo.keepsakeResult = Result.failure(IllegalStateException("x"))
        vm.saveKeepsake()
        assertEquals(BoardMessage.KEEPSAKE_FAILED, vm.state.value.message)
        repo.board.value = BoardDoc()
        vm.saveKeepsake()
        assertEquals(BoardMessage.KEEPSAKE_EMPTY, vm.state.value.message)
    }

    @Test
    fun reactToggles() {
        val board = BoardDoc(reactions = mapOf("partner" to BoardReaction("😍", recent)))
        val vm = vm(board)
        assertEquals("😍", vm.state.value.partnerReaction)
        vm.react("❤️")
        assertEquals("❤️", vm.state.value.myReaction)
        vm.react("❤️")
        assertNull(vm.state.value.myReaction)
        assertEquals(listOf<String?>("❤️", null), repo.reactions)
    }

    @Test
    fun eraseAndMove() {
        val vm = vm()
        vm.addText("hi", 100, 100)
        val id = vm.draft.elements.keys.single()
        val original = vm.draft.elements.getValue(id)
        vm.moveElement(id, 300, 400)
        val moved = vm.draft.elements.getValue(id)
        assertEquals(300, moved.x)
        assertEquals(400, moved.y)
        assertEquals(original.by, moved.by)
        assertEquals(original.at, moved.at)
        vm.eraseAt(300, 400)
        assertTrue(vm.draft.elements.isEmpty())
    }

    @Test
    fun moveStroke_translatesPoints_clampsAndKeepsAuthorship() {
        val vm = vm()
        vm.addStroke(listOf(QPoint(100, 100), QPoint(200, 100), QPoint(200, 300)))
        val id = vm.draft.elements.keys.single()
        val original = vm.draft.elements.getValue(id)
        vm.moveElement(id, 50, -20)
        val moved = vm.draft.elements.getValue(id)
        assertEquals(listOf(QPoint(150, 80), QPoint(250, 80), QPoint(250, 280)), StrokeCodec.decode(moved.p!!))
        assertEquals(original.by, moved.by)
        assertEquals(original.at, moved.at)
        vm.moveElement(id, 2000, 2000)
        val clamped = StrokeCodec.decode(vm.draft.elements.getValue(id).p!!)
        assertEquals(1023, clamped.maxOf { it.x })
        assertEquals(1023, clamped.maxOf { it.y })
    }

    @Test
    fun blankTextAndLongTextTrimmed() {
        val vm = vm()
        vm.addText("   ", 1, 1)
        assertTrue(vm.draft.elements.isEmpty())
        vm.addText("x".repeat(500), 1, 1)
        assertEquals(BoardPolicy.MAX_TEXT, vm.draft.elements.values.single().s?.length)
    }

    @Test
    fun alreadyExpiredElementInSnapshotIsHiddenAtOnce() {
        val vm = vm()
        sched.advanceTimeBy(BoardPolicy.TTL_MS + 5000)
        sched.runCurrent()
        // F16: the board arrives with an element that expired long ago; the render clock must catch up first.
        repo.board.value = BoardDoc(elements = mapOf("e" to el(t0 + 1000 - BoardPolicy.TTL_MS)))
        sched.runCurrent()
        assertEquals(t0 + sched.currentTime, vm.renderNowMs.value)
        assertTrue(BoardExpiry.visible(vm.draft, vm.renderNowMs.value).elements.isEmpty())
    }

    @Test
    fun tickerHidesExpired() {
        val vm = vm(BoardDoc(elements = mapOf("e" to el(t0 - BoardPolicy.TTL_MS + 5000))))
        assertEquals(t0, vm.renderNowMs.value)
        sched.advanceTimeBy(5000)
        sched.runCurrent()
        assertEquals(t0, vm.renderNowMs.value)
        assertEquals(1, BoardExpiry.visible(vm.draft, vm.renderNowMs.value).elements.size)
        sched.advanceTimeBy(2)
        sched.runCurrent()
        assertEquals(t0 + 5001, vm.renderNowMs.value)
        assertTrue(BoardExpiry.visible(vm.draft, vm.renderNowMs.value).elements.isEmpty())
    }

    @Test
    fun clearBoard_removesElements_andSupportsUndoAndSend() {
        val vm = vm(BoardDoc(elements = mapOf("e1" to el(recent), "e2" to el(recent))))
        assertEquals(2, vm.draft.elements.size)
        vm.clearBoard()
        assertTrue(vm.draft.elements.isEmpty())
        assertTrue(vm.state.value.canUndo)

        vm.undo()
        assertEquals(2, vm.draft.elements.size)

        vm.redo()
        assertTrue(vm.draft.elements.isEmpty())
        vm.send()
        val patch = repo.sentPatches.single()
        assertEquals(setOf("e1", "e2"), patch.delete)
        assertTrue(patch.set.isEmpty())
    }

    @Test
    fun attributionFor_distinguishesSelfPartnerBothAndNone() {
        val vm = vm(
            BoardDoc(
                elements = mapOf(
                    "mine" to el(recent).copy(by = "me"),
                    "theirs" to el(recent + 500).copy(by = "partner"),
                ),
            ),
        )
        assertEquals(BoardAttribution.BOTH, vm.attributionFor(vm.draft, t0))
        val onlyMine = BoardDoc(elements = mapOf("mine" to el(recent).copy(by = "me")))
        assertEquals(BoardAttribution.MINE, vm.attributionFor(onlyMine, t0))
        val onlyPartner = BoardDoc(elements = mapOf("theirs" to el(recent).copy(by = "partner")))
        assertEquals(BoardAttribution.PARTNER, vm.attributionFor(onlyPartner, t0))
        assertEquals(BoardAttribution.NONE, vm.attributionFor(BoardDoc(), t0))
    }
}
