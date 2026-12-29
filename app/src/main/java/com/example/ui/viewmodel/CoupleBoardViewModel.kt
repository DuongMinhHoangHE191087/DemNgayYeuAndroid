package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.board.CoupleBoardRepository
import com.example.data.board.SendResult
import com.example.shared.board.BoardDiff
import com.example.shared.board.BoardDoc
import com.example.shared.board.BoardElement
import com.example.shared.board.BoardElementType
import com.example.shared.board.BoardExpiry
import com.example.shared.board.BoardHitTest
import com.example.shared.board.BoardIds
import com.example.shared.board.BoardPolicy
import com.example.shared.board.QPoint
import com.example.shared.board.StrokeCodec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class BoardTool { PEN, ERASER, TEXT, ICON, MOVE }

enum class BoardMessage { QUEUED_OFFLINE, SEND_FAILED, FULL, KEEPSAKE_SAVED, KEEPSAKE_FAILED, KEEPSAKE_EMPTY }

enum class BoardAttribution { NONE, MINE, PARTNER, BOTH }

sealed interface BoardEvent {
    data object OpenPaywall : BoardEvent
}

data class CoupleBoardUiState(
    val base: BoardDoc? = null,
    val draft: BoardDoc = BoardDoc(),
    val tool: BoardTool = BoardTool.PEN,
    val color: String = "#FFFFFF",
    val widthLevel: Int = 2,
    val brush: String = "pen",
    val textSize: Int = 3,
    val iconSize: Int = 3,
    val font: String = "hand",
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val hasUnsent: Boolean = false,
    val sending: Boolean = false,
    val message: BoardMessage? = null,
    val myReaction: String? = null,
    val partnerReaction: String? = null,
)

class CoupleBoardViewModel(
    private val repo: CoupleBoardRepository,
    private val relId: String,
    private val uid: String,
    private val isPro: StateFlow<Boolean>,
    private val nowMs: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val _state = MutableStateFlow(CoupleBoardUiState())
    val state: StateFlow<CoupleBoardUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<BoardEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<BoardEvent> = _events.asSharedFlow()

    private val _renderNowMs = MutableStateFlow(nowMs())

    /** The clock the UI draws with; ticks just after the next element or reaction expires. */
    val renderNowMs: StateFlow<Long> = _renderNowMs.asStateFlow()

    // Newest last; every snapshot is rebased on each server snapshot so undo cannot delete partner content.
    private var undo = emptyList<BoardDoc>()
    private var redo = emptyList<BoardDoc>()

    // ---- tool settings ----

    fun setTool(tool: BoardTool) = _state.update { it.copy(tool = tool) }

    fun setColor(hex: String) {
        val c = hex.uppercase()
        if (!HEX.matches(c) || blocked(c !in BoardPolicy.FREE_COLORS)) return
        _state.update { it.copy(color = c) }
    }

    fun setWidth(level: Int) {
        val w = level.coerceIn(1, 5)
        if (blocked(w !in BoardPolicy.FREE_WIDTHS)) return
        _state.update { it.copy(widthLevel = w) }
    }

    fun setBrush(id: String) {
        if (id !in BoardPolicy.FREE_BRUSHES + BoardPolicy.PRO_BRUSHES || blocked(id !in BoardPolicy.FREE_BRUSHES)) return
        _state.update { it.copy(brush = id) }
    }

    fun setFont(id: String) {
        if (id in BoardPolicy.FONTS) _state.update { it.copy(font = id) }
    }

    fun setTextSize(size: Int) = _state.update { it.copy(textSize = size.coerceIn(1, 5)) }

    fun setIconSize(size: Int) = _state.update { it.copy(iconSize = size.coerceIn(1, 5)) }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    // ---- mutations ----

    fun addStroke(points: List<QPoint>) {
        if (points.isEmpty()) return
        val s = _state.value
        addElement { z, at ->
            BoardElement(
                t = BoardElementType.STROKE, by = uid, at = at, z = z,
                c = s.color, w = s.widthLevel, b = s.brush, p = StrokeCodec.encode(points),
            )
        }
    }

    fun addText(text: String, x: Int, y: Int) {
        val t = text.trim().take(BoardPolicy.MAX_TEXT)
        if (t.isBlank()) return
        val s = _state.value
        addElement { z, at ->
            BoardElement(
                t = BoardElementType.TEXT, by = uid, at = at, z = z,
                s = t, x = x.coord(), y = y.coord(), size = s.textSize, c = s.color, f = s.font,
            )
        }
    }

    fun addIcon(emoji: String, x: Int, y: Int) {
        if (!BoardPolicy.isValidEmoji(emoji) || blocked(emoji !in BoardPolicy.FREE_EMOJI)) return
        val s = _state.value
        addElement { z, at ->
            BoardElement(
                t = BoardElementType.ICON, by = uid, at = at, z = z,
                k = emoji, x = x.coord(), y = y.coord(), size = s.iconSize,
            )
        }
    }

    fun eraseAt(x: Int, y: Int) {
        val d = _state.value.draft
        val id = BoardHitTest.hit(BoardExpiry.visible(d, nowMs()), x, y) ?: return
        commit(d.copy(elements = d.elements - id))
    }

    /** Clears all currently visible elements into the undo stack. */
    fun clearBoard() {
        val d = _state.value.draft
        val visibleKeys = BoardExpiry.visible(d, nowMs()).elements.keys
        if (visibleKeys.isEmpty()) return
        commit(d.copy(elements = d.elements - visibleKeys))
    }

    fun attributionFor(doc: BoardDoc, now: Long): BoardAttribution {
        val elements = BoardExpiry.visible(doc, now).elements.values
        if (elements.isEmpty()) return BoardAttribution.NONE
        var hasMine = false
        var hasPartner = false
        for (e in elements) {
            if (e.by == uid) hasMine = true else hasPartner = true
            if (hasMine && hasPartner) return BoardAttribution.BOTH
        }
        return if (hasMine) BoardAttribution.MINE else BoardAttribution.PARTNER
    }

    /** Text/icons: [x],[y] is the new position. Strokes have no x/y: [x],[y] is the drag delta applied to every point. */
    fun moveElement(id: String, x: Int, y: Int) {
        val d = _state.value.draft
        val e = d.elements[id] ?: return
        val moved = if (e.x != null && e.y != null) {
            e.copy(x = x.coord(), y = y.coord())
        } else {
            val pts = e.p?.let(StrokeCodec::decode).orEmpty()
            if (pts.isEmpty()) return
            e.copy(p = StrokeCodec.encode(pts.map { QPoint((it.x + x).coord(), (it.y + y).coord()) }))
        }
        if (moved == e) return
        commit(d.copy(elements = d.elements + (id to moved)))
    }

    fun setFrame(id: String) {
        val d = _state.value.draft
        if (!BoardPolicy.isKnownFrame(id) || id == d.frameId || blocked(BoardPolicy.isProFrame(id))) return
        commit(d.copy(frameId = id))
    }

    fun setBackground(id: String) {
        val d = _state.value.draft
        if (!BoardPolicy.isKnownBackground(id) || id == d.background || blocked(BoardPolicy.isProBackground(id))) return
        commit(d.copy(background = id))
    }

    fun undo() {
        val prev = undo.lastOrNull() ?: return
        redo = (redo + _state.value.draft).takeLast(BoardPolicy.MAX_UNDO)
        undo = undo.dropLast(1)
        setDraft(prev)
    }

    fun redo() {
        val next = redo.lastOrNull() ?: return
        undo = (undo + _state.value.draft).takeLast(BoardPolicy.MAX_UNDO)
        redo = redo.dropLast(1)
        setDraft(next)
    }

    // ---- send, react, keepsake ----

    fun send() {
        val s = _state.value
        if (s.sending) return
        val now = nowMs()
        val raw = BoardDiff.diff(s.base, s.draft)
        // Expired content never goes up; expired stored elements are deleted to free the rules' 300-element cap.
        val patch = raw.copy(
            set = raw.set - BoardExpiry.expiredIds(s.draft, now),
            delete = raw.delete + BoardExpiry.expiredIds(s.base ?: BoardDoc(), now),
        )
        if (patch.isEmpty) return
        _state.update { it.copy(sending = true) }
        viewModelScope.launch {
            val result = try {
                repo.send(relId, uid, patch)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SendResult.FAILED
            }
            if (result != SendResult.FAILED) {
                // Sent edits are part of the base now; undoing them would be a new edit, not an undo.
                undo = emptyList()
                redo = emptyList()
            }
            val message = when (result) {
                SendResult.SENT -> null
                SendResult.QUEUED_OFFLINE -> BoardMessage.QUEUED_OFFLINE
                SendResult.FAILED -> BoardMessage.SEND_FAILED
            }
            _state.update { derive(it.copy(sending = false, message = message)) }
        }
    }

    fun react(emoji: String) {
        if (!BoardPolicy.isValidEmoji(emoji)) return
        val next = if (_state.value.myReaction == emoji) null else emoji
        _state.update { it.copy(myReaction = next) }
        viewModelScope.launch { repo.react(relId, uid, next) }
    }

    fun saveKeepsake() {
        if (blocked(true)) return
        if (BoardExpiry.visible(_state.value.base ?: BoardDoc(), nowMs()).elements.isEmpty()) {
            _state.update { it.copy(message = BoardMessage.KEEPSAKE_EMPTY) }
            return
        }
        viewModelScope.launch {
            val ok = try {
                repo.saveKeepsake(relId).isSuccess
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
            _state.update { it.copy(message = if (ok) BoardMessage.KEEPSAKE_SAVED else BoardMessage.KEEPSAKE_FAILED) }
        }
    }

    // ---- internals ----

    /** True (and OpenPaywall emitted) when a Pro choice is attempted by a free user. */
    private fun blocked(requiresPro: Boolean): Boolean {
        if (!requiresPro || isPro.value) return false
        _events.tryEmit(BoardEvent.OpenPaywall)
        return true
    }

    private fun Int.coord() = coerceIn(0, BoardPolicy.COORD_MAX)

    private fun addElement(make: (z: Int, at: Long) -> BoardElement) {
        val d = _state.value.draft
        val now = nowMs()
        if (BoardExpiry.visible(d, now).elements.size >= BoardPolicy.MAX_ELEMENTS) {
            _state.update { it.copy(message = BoardMessage.FULL) }
            return
        }
        val raw = make(BoardDiff.nextZ(d), now)
        // A Pro choice kept after the plan lapsed is lowered to the free tier, as the rules would reject it.
        val e = (if (!isPro.value && BoardPolicy.isProElement(raw)) BoardPolicy.downgrade(raw) else raw) ?: return
        commit(d.copy(elements = d.elements + (BoardIds.newId() to e)))
    }

    private fun commit(next: BoardDoc) {
        undo = (undo + _state.value.draft).takeLast(BoardPolicy.MAX_UNDO)
        redo = emptyList()
        setDraft(next)
    }

    private fun setDraft(d: BoardDoc) = _state.update { derive(it.copy(draft = d)) }

    private fun derive(s: CoupleBoardUiState) = s.copy(
        canUndo = undo.isNotEmpty(),
        canRedo = redo.isNotEmpty(),
        hasUnsent = !BoardDiff.diff(s.base, s.draft).isEmpty,
    )

    private fun onSnapshot(newBase: BoardDoc?) {
        val s = _state.value
        val old = s.base
        val unsent = !BoardDiff.diff(old, s.draft).isEmpty
        val draft = if (unsent) BoardDiff.rebase(old, newBase, s.draft) else newBase ?: BoardDoc()
        undo = undo.map { BoardDiff.rebase(old, newBase, it) }
        redo = redo.map { BoardDiff.rebase(old, newBase, it) }
        _state.value = derive(s.copy(base = newBase, draft = draft)).withReactions(newBase)
    }

    private fun CoupleBoardUiState.withReactions(base: BoardDoc?): CoupleBoardUiState {
        val r = base?.let { BoardExpiry.visible(it, nowMs()).reactions }.orEmpty()
        return copy(myReaction = r[uid]?.e, partnerReaction = r.entries.firstOrNull { it.key != uid }?.value?.e)
    }

    init {
        viewModelScope.launch { repo.observe(relId, uid).collect { onSnapshot(it) } }
        viewModelScope.launch {
            _state.map { it.draft }.distinctUntilChanged().collectLatest { d ->
                // Catch the render clock up first, so an element that is already expired is hidden now.
                _renderNowMs.value = nowMs()
                while (true) {
                    val cur = nowMs()
                    val next = BoardExpiry.nextExpiryMs(d, cur) ?: break
                    val waitMs = minOf(next + 1 - cur, COUNTDOWN_TICK_MS).coerceAtLeast(100L)
                    delay(waitMs)
                    _renderNowMs.value = nowMs()
                    _state.update { it.withReactions(it.base) }
                }
            }
        }
    }

    private companion object {
        val HEX = Regex("^#[0-9A-F]{6}$")
        const val COUNTDOWN_TICK_MS = 60_000L
    }
}
