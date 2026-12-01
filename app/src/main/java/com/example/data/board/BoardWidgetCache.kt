package com.example.data.board

import android.util.AtomicFile
import com.example.shared.board.BoardDoc
import com.example.shared.board.BoardJson
import org.json.JSONObject
import java.io.File
import java.util.concurrent.atomic.AtomicLong

/**
 * Last-seen board for the widget, in dir/board/widget_board.json. One instance per process: the generation
 * counter is what stops a late fetch/listen result from repopulating the cache after sign-out or unpair.
 */
class BoardWidgetCache(
    private val dir: File,
    private val currentUid: () -> String?,
) {
    data class Cached(val relId: String, val uid: String, val board: BoardDoc)

    private val generation = AtomicLong(0)

    // Counter value at the last full clear / at each relationship's last selective clear. A write captured with
    // gen below either mark is stale; a selective clear of r1 therefore never invalidates r2's listener.
    private var fullClearGen = 0L
    private val relClearGen = HashMap<String, Long>()
    private val file = AtomicFile(File(File(dir, "board"), "widget_board.json"))

    fun generation(): Long = generation.get()

    /** Writes only if no clear happened since [gen] was captured and [uid] is still signed in. */
    @Synchronized
    fun writeIfCurrent(gen: Long, relId: String, uid: String, doc: BoardDoc): Boolean {
        if (gen < fullClearGen || gen < (relClearGen[relId] ?: 0L) || currentUid() != uid) return false
        // Server time (set by clients and by the sanitizer alike) only moves forward: a delayed fetch must not
        // replace a newer listener snapshot. 0 = a pending local write with no server time yet, always accepted.
        val have = readRaw()
        if (have != null && have.relId == relId && have.uid == uid &&
            doc.updatedAtMs > 0 && doc.updatedAtMs < have.board.updatedAtMs
        ) {
            return false
        }
        val text = try {
            JSONObject()
                .put("relId", relId)
                .put("uid", uid)
                .put("board", JSONObject(BoardJson.encode(doc)))
                .toString()
        } catch (e: Exception) {
            return false
        }
        file.baseFile.parentFile?.mkdirs()
        val out = try {
            file.startWrite()
        } catch (e: java.io.IOException) {
            return false
        }
        return try {
            out.write(text.toByteArray(Charsets.UTF_8))
            file.finishWrite(out)
            true
        } catch (e: java.io.IOException) {
            file.failWrite(out)
            false
        }
    }

    /** Null when missing, corrupt, or written for another uid. */
    fun read(): Cached? {
        val c = readRaw() ?: return null
        return if (c.uid == currentUid()) c else null
    }

    /**
     * Full clear (no [onlyRelId]) rejects every write captured before it. A selective clear rejects only writes for
     * that relationship captured before it (even with no cache file) and deletes the file unless it holds ANOTHER
     * relationship, so that relationship's live writer keeps working.
     */
    @Synchronized
    fun clear(onlyRelId: String? = null) {
        val now = generation.incrementAndGet()
        if (onlyRelId == null) {
            fullClearGen = now
            relClearGen.clear()
        } else {
            relClearGen[onlyRelId] = now
            val cached = readRaw()
            if (cached != null && cached.relId != onlyRelId) return
        }
        file.delete()
    }

    private fun readRaw(): Cached? {
        if (!file.baseFile.exists()) return null
        return try {
            val o = JSONObject(String(file.readFully(), Charsets.UTF_8))
            val board = BoardJson.decode(o.getJSONObject("board").toString()) ?: return null
            Cached(o.getString("relId"), o.getString("uid"), board)
        } catch (e: Exception) {
            null
        }
    }
}
