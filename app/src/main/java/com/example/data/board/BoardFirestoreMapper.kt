package com.example.data.board

import com.example.shared.board.BoardDoc
import com.example.shared.board.BoardElement
import com.example.shared.board.BoardPatch
import com.example.shared.board.BoardReaction
import com.google.firebase.Timestamp
import java.util.Date

/** Pure map <-> BoardDoc conversion. Sentinels (delete/serverTimestamp/increment) are injected by the caller. */
object BoardFirestoreMapper {

    fun fromData(data: Map<String, Any?>?): BoardDoc? {
        if (data == null) return null
        val d = BoardDoc()
        val elements = LinkedHashMap<String, BoardElement>()
        (data["elements"] as? Map<*, *>)?.forEach { (k, v) ->
            val id = k as? String ?: return@forEach
            parseElement(v as? Map<*, *>)?.let { elements[id] = it }
        }
        val reactions = LinkedHashMap<String, BoardReaction>()
        (data["reactions"] as? Map<*, *>)?.forEach { (k, v) ->
            val uid = k as? String ?: return@forEach
            val m = v as? Map<*, *> ?: return@forEach
            val e = m["e"] as? String ?: return@forEach
            val at = (m["at"] as? Number)?.toLong() ?: return@forEach
            reactions[uid] = BoardReaction(e, at)
        }
        return BoardDoc(
            schema = (data["schema"] as? Number)?.toInt() ?: d.schema,
            rev = (data["rev"] as? Number)?.toLong() ?: d.rev,
            updatedBy = data["updatedBy"] as? String ?: d.updatedBy,
            updatedAtMs = toMs(data["updatedAt"]),
            frameId = data["frameId"] as? String ?: d.frameId,
            background = data["background"] as? String ?: d.background,
            elements = elements,
            reactions = reactions,
        )
    }

    private fun toMs(v: Any?): Long = when (v) {
        is Timestamp -> v.toDate().time
        is Date -> v.time
        else -> 0L
    }

    private fun parseElement(m: Map<*, *>?): BoardElement? {
        if (m == null) return null
        val t = m["t"] as? String ?: return null
        val by = m["by"] as? String ?: return null
        val at = (m["at"] as? Number)?.toLong() ?: return null
        fun str(k: String) = m[k] as? String
        fun int(k: String) = (m[k] as? Number)?.toInt()
        return BoardElement(
            t = t, by = by, at = at,
            z = int("z") ?: 0,
            c = str("c"), w = int("w"), b = str("b"), p = str("p"),
            s = str("s"), x = int("x"), y = int("y"), size = int("size"),
            f = str("f"), k = str("k"), r = int("r"),
        )
    }

    fun elementToMap(e: BoardElement): Map<String, Any> {
        val out = LinkedHashMap<String, Any>()
        out["t"] = e.t
        out["by"] = e.by
        out["at"] = e.at
        out["z"] = e.z
        e.c?.let { out["c"] = it }
        e.w?.let { out["w"] = it }
        e.b?.let { out["b"] = it }
        e.p?.let { out["p"] = it }
        e.s?.let { out["s"] = it }
        e.x?.let { out["x"] = it }
        e.y?.let { out["y"] = it }
        e.size?.let { out["size"] = it }
        e.f?.let { out["f"] = it }
        e.k?.let { out["k"] = it }
        e.r?.let { out["r"] = it }
        return out
    }

    /** Nested payload plus the field paths to merge (set(..., mergeFieldPaths)). */
    fun setPayload(
        uid: String,
        patch: BoardPatch,
        delete: Any,
        serverTimestamp: Any,
        increment: Any,
    ): Pair<Map<String, Any>, List<List<String>>> {
        val payload = LinkedHashMap<String, Any>()
        val paths = mutableListOf<List<String>>()
        payload["schema"] = 1
        paths.add(listOf("schema"))
        payload["updatedBy"] = uid
        paths.add(listOf("updatedBy"))
        payload["updatedAt"] = serverTimestamp
        paths.add(listOf("updatedAt"))
        payload["rev"] = increment
        paths.add(listOf("rev"))
        val elements = LinkedHashMap<String, Any>()
        // A delete wins over a set of the same id, and each path appears once.
        patch.set.forEach { (id, e) ->
            if (id !in patch.delete) {
                elements[id] = elementToMap(e)
                paths.add(listOf("elements", id))
            }
        }
        patch.delete.forEach { id ->
            elements[id] = delete
            paths.add(listOf("elements", id))
        }
        if (elements.isNotEmpty()) payload["elements"] = elements
        patch.frameId?.let {
            payload["frameId"] = it
            paths.add(listOf("frameId"))
        }
        patch.background?.let {
            payload["background"] = it
            paths.add(listOf("background"))
        }
        return payload to paths
    }

    /** emoji == null clears this user's reaction. */
    fun reactionPayload(
        uid: String,
        emoji: String?,
        nowMs: Long,
        delete: Any,
        serverTimestamp: Any,
    ): Pair<Map<String, Any>, List<List<String>>> {
        val payload = LinkedHashMap<String, Any>()
        payload["schema"] = 1
        payload["updatedBy"] = uid
        payload["updatedAt"] = serverTimestamp
        payload["reactions"] = mapOf(
            uid to (if (emoji == null) delete else mapOf("e" to emoji, "at" to nowMs)),
        )
        val paths = listOf(
            listOf("schema"),
            listOf("updatedBy"),
            listOf("updatedAt"),
            listOf("reactions", uid),
        )
        return payload to paths
    }
}
