package com.example.data.board

import com.example.shared.board.BoardDoc
import com.example.shared.board.BoardPatch
import kotlinx.coroutines.flow.Flow

enum class SendResult { SENT, QUEUED_OFFLINE, FAILED }

sealed interface BoardFetch {
    data class Found(val doc: BoardDoc?) : BoardFetch
    data object Denied : BoardFetch
    data object Unavailable : BoardFetch
}

/** The shared couple board. The interface exists so view-model tests can use a fake. */
interface CoupleBoardRepository {
    fun observe(relId: String, uid: String): Flow<BoardDoc?>
    suspend fun send(relId: String, uid: String, patch: BoardPatch): SendResult
    suspend fun react(relId: String, uid: String, emoji: String?)
    suspend fun fetch(relId: String): BoardFetch
    suspend fun saveKeepsake(relId: String): Result<String>
}
