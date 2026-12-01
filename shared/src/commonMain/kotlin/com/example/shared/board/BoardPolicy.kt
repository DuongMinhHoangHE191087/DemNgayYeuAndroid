package com.example.shared.board

/** Frame drawn around the board. `widthUnits`/`cornerUnits` are board units (1/1024); `motif` is repeated along the border. */
data class BoardFrameStyle(
    val id: String,
    val pro: Boolean,
    val colors: List<String>,
    val widthUnits: Int,
    val dashed: Boolean,
    val doubleLine: Boolean,
    val cornerUnits: Int,
    val motif: String?,
)

/**
 * Constants and Pro rules of the couple board. MUST match firebase/functions/src/board/boardPolicy.js
 * (names, values, behaviour); a parity test compares them. Each list stays on ONE line.
 */
object BoardPolicy {
    val FREE_COLORS = listOf("#FFFFFF", "#FF5C8A", "#FFD166", "#06D6A0", "#4CC9F0", "#B388FF")
    val FREE_WIDTHS = listOf(2, 4)
    val STROKE_WIDTH_UNITS = listOf(3, 6, 10, 16, 24)
    val TEXT_SIZE_UNITS = listOf(32, 44, 60, 80, 104)
    val ICON_SIZE_UNITS = listOf(48, 72, 96, 128, 176)
    val FREE_BRUSHES = listOf("pen")
    val PRO_BRUSHES = listOf("marker", "neon", "chalk")
    val FONTS = listOf("hand", "serif")
    val FREE_FRAMES = listOf("chalk_classic", "none")
    val PRO_FRAMES = listOf("hearts", "polaroid", "gold_line", "neon_pink", "lace", "stars", "film", "washi", "double_line", "sunset")
    val FREE_BACKGROUNDS = listOf("black")
    val PRO_BACKGROUNDS = listOf("slate_green", "navy", "plum", "kraft")
    const val DEFAULT_FRAME = "chalk_classic"
    const val DEFAULT_BACKGROUND = "black"
    const val MAX_ELEMENTS = 300
    const val MAX_TEXT = 120
    const val MAX_STROKE_B64 = 8192
    const val TTL_MS = 86400000L
    const val MAX_UNDO = 50
    const val COORD_MAX = 1023
    const val MAX_DOC_BYTES = 300000
    const val FUTURE_SKEW_MS = 300000L
    const val PUSH_COALESCE_MS = 15000L
    val WIDGET_REACTIONS = listOf("❤️", "😍", "😂")
    val FREE_EMOJI = listOf("❤️", "😍", "😘", "😚", "😂", "😊", "😢", "😡", "👍", "👏", "🙏", "🔥", "✨", "🌹", "🎁", "🎂", "🍀", "☕", "🍕", "🌙", "⭐", "🎵", "💋", "🤗")
    val PRO_EMOJI = listOf("💕", "💞", "💓", "💗", "💖", "💘", "💝", "💟", "❣️", "💌", "💑", "💏", "💍", "💐", "🌷", "🌸", "🌺", "🌻", "🦋", "🕊️", "💒", "😁", "😆", "😅", "🤣", "😉", "😇", "🙂", "🙃", "😋", "😛", "😜", "😝", "😏", "🤐", "🤔", "😴", "😔", "😭", "😳", "🤠", "😎", "🍰", "🍮", "🍫", "🍬", "🍭", "🍩", "🍪", "🍓", "🍒", "🍑", "🍉", "🍦", "🍜", "🍣", "🍔", "🍟", "🍿", "🍵", "🍷", "🥂", "🍾", "🌞", "🌈", "☁️", "🌧️", "❄️", "⛄", "🌊", "🌴", "🌵", "🍁", "🍂", "🌼", "🌛", "🌟", "💫", "⚡", "🌍", "🐶", "🐱", "🐰", "🐻", "🎉", "🎊", "🎈", "🎀", "🎶", "🎸", "🎮", "🎬", "📷", "📚", "✈️", "🚗", "🏖️", "🏕️", "⚽", "🏀", "🎯", "🎨", "🎲", "🛍️", "🎡", "💯", "💢", "💤", "💦", "💨", "💥", "✅", "❌", "❓", "❗", "🔔", "🎗️", "🏆", "🥇", "👑", "💎", "🔑", "🗝️", "⏰", "📍", "🎐")

    val FRAME_STYLES: Map<String, BoardFrameStyle> = listOf(
        BoardFrameStyle("chalk_classic", false, listOf("#8B5E3C", "#C8A27A"), 28, false, false, 10, null),
        BoardFrameStyle("none", false, emptyList(), 0, false, false, 0, null),
        BoardFrameStyle("hearts", true, listOf("#FF5C8A"), 18, false, false, 16, "♥"),
        BoardFrameStyle("polaroid", true, listOf("#FFFFFF"), 40, false, false, 4, null),
        BoardFrameStyle("gold_line", true, listOf("#D4AF37"), 10, false, true, 6, null),
        BoardFrameStyle("neon_pink", true, listOf("#FF2E88"), 12, false, false, 20, null),
        BoardFrameStyle("lace", true, listOf("#F8E1E7"), 20, true, false, 12, null),
        BoardFrameStyle("stars", true, listOf("#FFD166"), 16, false, false, 12, "★"),
        BoardFrameStyle("film", true, listOf("#111111", "#FFFFFF"), 36, true, false, 0, null),
        BoardFrameStyle("washi", true, listOf("#B5EAD7", "#FFDAC1"), 22, true, false, 0, null),
        BoardFrameStyle("double_line", true, listOf("#FFFFFF"), 8, false, true, 8, null),
        BoardFrameStyle("sunset", true, listOf("#FF7E5F", "#FEB47B"), 24, false, false, 14, null),
    ).associateBy { it.id }

    val BACKGROUND_COLORS: Map<String, String> = mapOf(
        "black" to "#1B1B1B",
        "slate_green" to "#2F4F3A",
        "navy" to "#1B2A49",
        "plum" to "#3D1F3A",
        "kraft" to "#C9A27E",
    )

    fun frameStyle(id: String): BoardFrameStyle = FRAME_STYLES[id] ?: FRAME_STYLES.getValue(DEFAULT_FRAME)

    fun backgroundColor(id: String): String = BACKGROUND_COLORS[id] ?: BACKGROUND_COLORS.getValue(DEFAULT_BACKGROUND)

    /** Size lookups: `w`/`size` is the 1..5 step chosen in the UI; out-of-range values are clamped. */
    fun strokeWidthUnits(w: Int): Int = STROKE_WIDTH_UNITS[w.coerceIn(1, 5) - 1]

    fun textSizeUnits(size: Int): Int = TEXT_SIZE_UNITS[size.coerceIn(1, 5) - 1]

    fun iconSizeUnits(size: Int): Int = ICON_SIZE_UNITS[size.coerceIn(1, 5) - 1]

    fun isValidEmoji(k: String?): Boolean = k in FREE_EMOJI || k in PRO_EMOJI

    fun isProElement(e: BoardElement): Boolean = when (e.t) {
        BoardElementType.STROKE -> e.b !in FREE_BRUSHES || e.c !in FREE_COLORS || e.w !in FREE_WIDTHS
        BoardElementType.TEXT -> e.c !in FREE_COLORS
        BoardElementType.ICON -> e.k !in FREE_EMOJI
        else -> false
    }

    private val HEX = Regex("^#([0-9a-fA-F]{6})$")

    private fun rgb(hex: String?): IntArray? {
        val m = HEX.matchEntire(hex ?: return null) ?: return null
        val n = m.groupValues[1].toInt(16)
        return intArrayOf((n shr 16) and 255, (n shr 8) and 255, n and 255)
    }

    /** Nearest free color by Euclidean RGB distance; invalid hex gives #FFFFFF; a tie keeps the earlier list entry. */
    fun nearestFreeColor(hex: String?): String {
        val a = rgb(hex) ?: return "#FFFFFF"
        var best = FREE_COLORS[0]
        var bestD = Long.MAX_VALUE
        for (c in FREE_COLORS) {
            val b = rgb(c)!!
            var d = 0L
            for (i in 0..2) d += ((a[i] - b[i]) * (a[i] - b[i])).toLong()
            if (d < bestD) {
                bestD = d
                best = c
            }
        }
        return best
    }

    /** Nearest free width; a tie goes to the lower value (3 -> 2). */
    fun nearestFreeWidth(w: Int): Int {
        var best = FREE_WIDTHS[0]
        for (f in FREE_WIDTHS) if (kotlin.math.abs(f - w) < kotlin.math.abs(best - w)) best = f
        return best
    }

    /** Copy lowered to the free tier, or null when the element must be dropped (Pro icon or unknown type). */
    fun downgrade(e: BoardElement): BoardElement? = when (e.t) {
        BoardElementType.STROKE -> e.copy(b = "pen", c = nearestFreeColor(e.c), w = nearestFreeWidth(e.w ?: 0))
        BoardElementType.TEXT -> e.copy(c = nearestFreeColor(e.c))
        BoardElementType.ICON -> if (e.k in FREE_EMOJI) e.copy() else null
        else -> null
    }

    fun isProFrame(id: String): Boolean = id in PRO_FRAMES

    fun isProBackground(id: String): Boolean = id in PRO_BACKGROUNDS

    fun isKnownFrame(id: String): Boolean = id in FREE_FRAMES || isProFrame(id)

    fun isKnownBackground(id: String): Boolean = id in FREE_BACKGROUNDS || isProBackground(id)
}
