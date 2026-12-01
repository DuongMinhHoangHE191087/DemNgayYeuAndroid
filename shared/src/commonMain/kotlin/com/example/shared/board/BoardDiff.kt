package com.example.shared.board

/** Pure patch maths for the couple board: what changed, apply it, replay it on a newer base. */
object BoardDiff {
    /** `base == null` is an empty board. frameId/background are set only when they differ. */
    fun diff(base: BoardDoc?, draft: BoardDoc): BoardPatch {
        val b = base ?: BoardDoc()
        return BoardPatch(
            set = draft.elements.filter { (id, e) -> b.elements[id] != e },
            delete = b.elements.keys.filter { it !in draft.elements }.toSet(),
            frameId = draft.frameId.takeIf { it != b.frameId },
            background = draft.background.takeIf { it != b.background },
        )
    }

    /** Deleting an id that is already gone is harmless. */
    fun apply(base: BoardDoc?, patch: BoardPatch): BoardDoc {
        val b = base ?: BoardDoc()
        return b.copy(
            frameId = patch.frameId ?: b.frameId,
            background = patch.background ?: b.background,
            elements = (b.elements - patch.delete) + patch.set,
        )
    }

    /** Replays my edits (oldBase -> doc) on top of newBase. Used for the draft and every undo/redo snapshot. */
    fun rebase(oldBase: BoardDoc?, newBase: BoardDoc?, doc: BoardDoc): BoardDoc =
        apply(newBase, diff(oldBase, doc))

    fun nextZ(doc: BoardDoc): Int = (doc.elements.values.maxOfOrNull { it.z } ?: -1) + 1
}
