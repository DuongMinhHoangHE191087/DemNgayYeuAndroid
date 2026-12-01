package com.example.data.board

import com.example.shared.board.BoardDoc
import com.example.shared.board.BoardPatch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory [CoupleBoardRepository] for view-model tests. */
class FakeCoupleBoardRepository : CoupleBoardRepository {
    val board = MutableStateFlow<BoardDoc?>(null)
    val sentPatches = mutableListOf<BoardPatch>()
    val reactions = mutableListOf<String?>()
    var sendResult = SendResult.SENT
    var fetchResult: BoardFetch = BoardFetch.Found(null)
    var keepsakeResult: Result<String> = Result.success("keepsake1")

    override fun observe(relId: String, uid: String): Flow<BoardDoc?> = board

    override suspend fun send(relId: String, uid: String, patch: BoardPatch): SendResult {
        sentPatches += patch
        return sendResult
    }

    override suspend fun react(relId: String, uid: String, emoji: String?) {
        reactions += emoji
    }

    override suspend fun fetch(relId: String): BoardFetch = fetchResult

    override suspend fun saveKeepsake(relId: String): Result<String> = keepsakeResult
}
