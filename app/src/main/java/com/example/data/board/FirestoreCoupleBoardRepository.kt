package com.example.data.board

import com.example.data.cloud.CloudFunctionsClient
import com.example.shared.board.BoardDoc
import com.example.shared.board.BoardPatch
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/** Function-typed Firestore boundary so [FirestoreCoupleBoardRepository] is testable without the SDK. */
internal class BoardFirestoreOps(
    val setMerge: suspend (path: String, data: Map<String, Any>, fieldPaths: List<List<String>>) -> Unit,
    val listen: (path: String, onData: (Map<String, Any?>?) -> Unit, onError: (Throwable) -> Unit) -> () -> Unit,
    val getServer: suspend (path: String) -> Map<String, Any?>?,
    val isPermissionDenied: (Throwable) -> Boolean,
    val delete: Any,
    val serverTimestamp: () -> Any,
    val increment: (Long) -> Any,
) {
    companion object {
        fun real(db: FirebaseFirestore): BoardFirestoreOps = BoardFirestoreOps(
            setMerge = { path, data, paths ->
                db.document(path)
                    .set(data, SetOptions.mergeFieldPaths(paths.map { FieldPath.of(*it.toTypedArray()) }))
                    .await()
            },
            listen = { path, onData, onError ->
                val registration = db.document(path).addSnapshotListener { snap, err ->
                    if (err != null) onError(err) else onData(snap?.takeIf { it.exists() }?.data)
                }
                registration::remove
            },
            getServer = { path ->
                val snap = db.document(path).get(Source.SERVER).await()
                if (snap.exists()) snap.data else null
            },
            isPermissionDenied = { e ->
                (e as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
            },
            delete = FieldValue.delete(),
            serverTimestamp = { FieldValue.serverTimestamp() },
            increment = { FieldValue.increment(it) },
        )
    }
}

internal class FirestoreCoupleBoardRepository(
    private val ops: BoardFirestoreOps,
    private val functions: CloudFunctionsClient,
    private val cache: BoardWidgetCache,
    private val onCached: () -> Unit = {},
    private val nowMs: () -> Long = System::currentTimeMillis,
) : CoupleBoardRepository {

    private fun path(relId: String) = "relationships/$relId/board/current"

    override fun observe(relId: String, uid: String): Flow<BoardDoc?> = callbackFlow {
        val gen = cache.generation()
        val remove = ops.listen(
            path(relId),
            { data ->
                val doc = BoardFirestoreMapper.fromData(data)
                if (doc != null && cache.writeIfCurrent(gen, relId, uid, doc)) onCached()
                trySend(doc)
            },
            { e ->
                if (ops.isPermissionDenied(e)) {
                    cache.clear(onlyRelId = relId)
                    onCached()
                }
                close()
            },
        )
        awaitClose { remove() }
    }

    override suspend fun send(relId: String, uid: String, patch: BoardPatch): SendResult {
        val (payload, paths) = BoardFirestoreMapper.setPayload(
            uid, patch, ops.delete, ops.serverTimestamp(), ops.increment(1),
        )
        return write(relId, payload, paths)
    }

    override suspend fun react(relId: String, uid: String, emoji: String?) {
        val (payload, paths) = BoardFirestoreMapper.reactionPayload(
            uid, emoji, nowMs(), ops.delete, ops.serverTimestamp(),
        )
        write(relId, payload, paths)
    }

    override suspend fun fetch(relId: String): BoardFetch =
        try {
            BoardFetch.Found(BoardFirestoreMapper.fromData(ops.getServer(path(relId))))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // No cache fallback: a cached read could resurrect a board the user can no longer see.
            if (ops.isPermissionDenied(e)) BoardFetch.Denied else BoardFetch.Unavailable
        }

    override suspend fun saveKeepsake(relId: String): Result<String> =
        try {
            val id = functions.call("saveBoardKeepsake", mapOf("relId" to relId))["id"] as? String
            if (id.isNullOrBlank()) Result.failure(IllegalStateException("saveBoardKeepsake returned no id"))
            else Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    /** Timeout means the SDK keeps the write queued and may commit it later: report QUEUED_OFFLINE. */
    private suspend fun write(
        relId: String,
        payload: Map<String, Any>,
        paths: List<List<String>>,
    ): SendResult =
        try {
            val done = withTimeoutOrNull(SEND_TIMEOUT_MS) { ops.setMerge(path(relId), payload, paths) }
            if (done == null) SendResult.QUEUED_OFFLINE else SendResult.SENT
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SendResult.FAILED
        }

    private companion object {
        const val SEND_TIMEOUT_MS = 5000L
    }
}
