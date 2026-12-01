package com.example.shared.board

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.random.Random

/** One board element. Stroke: c/w/b/p. Text: s/x/y/size/c/f. Icon: k/x/y/size/r. */
@Serializable
data class BoardElement(
    val t: String,
    val by: String,
    val at: Long,
    val z: Int = 0,
    val c: String? = null,
    val w: Int? = null,
    val b: String? = null,
    val p: String? = null,
    val s: String? = null,
    val x: Int? = null,
    val y: Int? = null,
    val size: Int? = null,
    val f: String? = null,
    val k: String? = null,
    val r: Int? = null,
)

object BoardElementType {
    const val STROKE = "stroke"
    const val TEXT = "text"
    const val ICON = "icon"
}

@Serializable
data class BoardReaction(val e: String, val at: Long)

@Serializable
data class BoardDoc(
    val schema: Int = 1,
    val rev: Long = 0,
    val updatedBy: String = "",
    val updatedAtMs: Long = 0,
    val frameId: String = "chalk_classic",
    val background: String = "black",
    val elements: Map<String, BoardElement> = emptyMap(),
    val reactions: Map<String, BoardReaction> = emptyMap(),
)

data class BoardPatch(
    val set: Map<String, BoardElement> = emptyMap(),
    val delete: Set<String> = emptySet(),
    val frameId: String? = null,
    val background: String? = null,
) {
    val isEmpty: Boolean
        get() = set.isEmpty() && delete.isEmpty() && frameId == null && background == null
}

object BoardJson {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    fun encode(doc: BoardDoc): String = json.encodeToString(BoardDoc.serializer(), doc)

    /** Returns null on any failure. */
    fun decode(text: String): BoardDoc? =
        try {
            json.decodeFromString(BoardDoc.serializer(), text)
        } catch (e: Exception) {
            null
        }
}

object BoardIds {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
    const val LENGTH = 12

    fun newId(random: Random = Random.Default): String =
        buildString(LENGTH) { repeat(LENGTH) { append(ALPHABET[random.nextInt(ALPHABET.length)]) } }
}
