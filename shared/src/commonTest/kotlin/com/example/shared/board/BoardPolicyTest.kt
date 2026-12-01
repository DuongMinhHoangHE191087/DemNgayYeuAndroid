package com.example.shared.board

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BoardPolicyTest {
    private val stroke = BoardElement(t = "stroke", by = "u", at = 1, b = "pen", c = "#FFFFFF", w = 2)

    @Test
    fun constantsMatchSection4() {
        assertEquals(listOf("#FFFFFF", "#FF5C8A", "#FFD166", "#06D6A0", "#4CC9F0", "#B388FF"), BoardPolicy.FREE_COLORS)
        assertEquals(listOf(2, 4), BoardPolicy.FREE_WIDTHS)
        assertEquals(listOf(3, 6, 10, 16, 24), BoardPolicy.STROKE_WIDTH_UNITS)
        assertEquals(listOf(32, 44, 60, 80, 104), BoardPolicy.TEXT_SIZE_UNITS)
        assertEquals(listOf(48, 72, 96, 128, 176), BoardPolicy.ICON_SIZE_UNITS)
        assertEquals(listOf("pen"), BoardPolicy.FREE_BRUSHES)
        assertEquals(listOf("marker", "neon", "chalk"), BoardPolicy.PRO_BRUSHES)
        assertEquals(listOf("hand", "serif"), BoardPolicy.FONTS)
        assertEquals(listOf("chalk_classic", "none"), BoardPolicy.FREE_FRAMES)
        assertEquals(10, BoardPolicy.PRO_FRAMES.size)
        assertEquals(listOf("black"), BoardPolicy.FREE_BACKGROUNDS)
        assertEquals(listOf("slate_green", "navy", "plum", "kraft"), BoardPolicy.PRO_BACKGROUNDS)
        assertEquals("chalk_classic", BoardPolicy.DEFAULT_FRAME)
        assertEquals("black", BoardPolicy.DEFAULT_BACKGROUND)
        assertEquals(
            listOf(300L, 120L, 8192L, 86400000L, 50L, 1023L, 300000L, 300000L, 15000L),
            listOf<Number>(
                BoardPolicy.MAX_ELEMENTS, BoardPolicy.MAX_TEXT, BoardPolicy.MAX_STROKE_B64, BoardPolicy.TTL_MS,
                BoardPolicy.MAX_UNDO, BoardPolicy.COORD_MAX, BoardPolicy.MAX_DOC_BYTES, BoardPolicy.FUTURE_SKEW_MS,
                BoardPolicy.PUSH_COALESCE_MS,
            ).map { it.toLong() },
        )
        assertEquals(listOf("❤️", "😍", "😂"), BoardPolicy.WIDGET_REACTIONS)
    }

    @Test
    fun emojiSetsCountsNoOverlapVs16Kept() {
        assertEquals(24, BoardPolicy.FREE_EMOJI.size)
        assertEquals(126, BoardPolicy.PRO_EMOJI.size)
        assertEquals(150, (BoardPolicy.FREE_EMOJI + BoardPolicy.PRO_EMOJI).toSet().size)
        assertEquals("❤️", BoardPolicy.FREE_EMOJI[0])
        val vs16 = listOf(
            "❣️", "🕊️", "☁️", "🌧️", "❄️", "✈️",
            "🏖️", "🏕️", "🛍️", "🎗️", "🗝️",
        )
        for (k in vs16) assertTrue(k in BoardPolicy.PRO_EMOJI, "missing $k")
        assertEquals("💕", BoardPolicy.PRO_EMOJI[0])
        assertEquals("🎐", BoardPolicy.PRO_EMOJI[125])
    }

    @Test
    fun isProElementPerType() {
        assertFalse(BoardPolicy.isProElement(stroke))
        assertTrue(BoardPolicy.isProElement(stroke.copy(b = "neon")))
        assertTrue(BoardPolicy.isProElement(stroke.copy(c = "#FF0000")))
        assertTrue(BoardPolicy.isProElement(stroke.copy(w = 3)))
        val text = BoardElement(t = "text", by = "u", at = 1, c = "#FF5C8A")
        assertFalse(BoardPolicy.isProElement(text))
        assertTrue(BoardPolicy.isProElement(text.copy(c = "#FF0000")))
        val icon = BoardElement(t = "icon", by = "u", at = 1, k = "❤️")
        assertFalse(BoardPolicy.isProElement(icon))
        assertTrue(BoardPolicy.isProElement(icon.copy(k = "💕")))
        assertFalse(BoardPolicy.isProElement(BoardElement(t = "other", by = "u", at = 1)))
    }

    @Test
    fun isValidEmoji() {
        assertTrue(BoardPolicy.isValidEmoji("🔥"))
        assertTrue(BoardPolicy.isValidEmoji("💕"))
        assertFalse(BoardPolicy.isValidEmoji("❤"))
        assertFalse(BoardPolicy.isValidEmoji("x"))
        assertFalse(BoardPolicy.isValidEmoji(null))
    }

    @Test
    fun nearestFreeColorExactNearestInvalid() {
        assertEquals("#FF5C8A", BoardPolicy.nearestFreeColor("#FF5C8A"))
        assertEquals("#FF5C8A", BoardPolicy.nearestFreeColor("#ff5c8a"))
        assertEquals("#FF5C8A", BoardPolicy.nearestFreeColor("#FF0000"))
        assertEquals("#06D6A0", BoardPolicy.nearestFreeColor("#000000"))
        assertEquals("#4CC9F0", BoardPolicy.nearestFreeColor("#00B0FF"))
        for (bad in listOf("nope", "#FFF", "", null, "#GGGGGG", "#FFFFFF\n")) {
            assertEquals("#FFFFFF", BoardPolicy.nearestFreeColor(bad), "bad=$bad")
        }
    }

    @Test
    fun nearestFreeWidthTieGoesToLowerValue() {
        assertEquals(listOf(2, 2, 2, 4, 4), listOf(1, 2, 3, 4, 5).map { BoardPolicy.nearestFreeWidth(it) })
    }

    @Test
    fun downgradeReturnsNewObjectOrNull() {
        val s = BoardElement(t = "stroke", by = "u", at = 1, b = "neon", c = "#FF0000", w = 5, p = "AAAA")
        val d = assertNotNull(BoardPolicy.downgrade(s))
        assertEquals(BoardElement(t = "stroke", by = "u", at = 1, b = "pen", c = "#FF5C8A", w = 4, p = "AAAA"), d)
        assertEquals("neon", s.b)
        assertFalse(BoardPolicy.isProElement(d))
        val t = BoardElement(t = "text", by = "u", at = 1, s = "hi", c = "#FF0000")
        assertEquals(t.copy(c = "#FF5C8A"), BoardPolicy.downgrade(t))
        assertNull(BoardPolicy.downgrade(BoardElement(t = "icon", by = "u", at = 1, k = "💕")))
        val free = BoardElement(t = "icon", by = "u", at = 1, k = "🔥", x = 1)
        assertEquals(free, BoardPolicy.downgrade(free))
        assertNull(BoardPolicy.downgrade(BoardElement(t = "other", by = "u", at = 1)))
    }

    @Test
    fun framesAndBackgrounds() {
        for (id in BoardPolicy.PRO_FRAMES) {
            assertEquals(listOf(true, true), listOf(BoardPolicy.isProFrame(id), BoardPolicy.isKnownFrame(id)))
        }
        for (id in BoardPolicy.FREE_FRAMES) {
            assertEquals(listOf(false, true), listOf(BoardPolicy.isProFrame(id), BoardPolicy.isKnownFrame(id)))
        }
        assertEquals(listOf(false, false), listOf(BoardPolicy.isProFrame("x"), BoardPolicy.isKnownFrame("x")))
        for (id in BoardPolicy.PRO_BACKGROUNDS) {
            assertEquals(
                listOf(true, true),
                listOf(BoardPolicy.isProBackground(id), BoardPolicy.isKnownBackground(id)),
            )
        }
        assertEquals(
            listOf(false, true),
            listOf(BoardPolicy.isProBackground("black"), BoardPolicy.isKnownBackground("black")),
        )
        assertEquals(
            listOf(false, false),
            listOf(BoardPolicy.isProBackground("x"), BoardPolicy.isKnownBackground("x")),
        )
    }

    @Test
    fun everyFrameHasAStyleMatchingItsTier() {
        for (id in BoardPolicy.FREE_FRAMES) {
            val s = assertNotNull(BoardPolicy.FRAME_STYLES[id], id)
            assertEquals(id, s.id)
            assertFalse(s.pro)
        }
        for (id in BoardPolicy.PRO_FRAMES) {
            val s = assertNotNull(BoardPolicy.FRAME_STYLES[id], id)
            assertEquals(id, s.id)
            assertTrue(s.pro)
        }
        assertEquals(12, BoardPolicy.FRAME_STYLES.size)
    }

    @Test
    fun frameStyleTableValues() {
        val chalk = BoardPolicy.frameStyle("chalk_classic")
        assertEquals(listOf("#8B5E3C", "#C8A27A"), chalk.colors)
        assertEquals(28, chalk.widthUnits)
        assertEquals(10, chalk.cornerUnits)
        assertNull(chalk.motif)
        assertEquals(0, BoardPolicy.frameStyle("none").widthUnits)
        assertTrue(BoardPolicy.frameStyle("none").colors.isEmpty())
        assertEquals("♥", BoardPolicy.frameStyle("hearts").motif)
        assertEquals("★", BoardPolicy.frameStyle("stars").motif)
        assertTrue(BoardPolicy.frameStyle("gold_line").doubleLine)
        assertTrue(BoardPolicy.frameStyle("double_line").doubleLine)
        assertTrue(BoardPolicy.frameStyle("lace").dashed)
        assertEquals(40, BoardPolicy.frameStyle("polaroid").widthUnits)
        assertEquals(listOf("#111111", "#FFFFFF"), BoardPolicy.frameStyle("film").colors)
        assertEquals(listOf("#FF7E5F", "#FEB47B"), BoardPolicy.frameStyle("sunset").colors)
    }

    @Test
    fun frameStyleFallsBackToDefault() {
        assertEquals(BoardPolicy.FRAME_STYLES.getValue("chalk_classic"), BoardPolicy.frameStyle("nope"))
        assertEquals(BoardPolicy.FRAME_STYLES.getValue("chalk_classic"), BoardPolicy.frameStyle(""))
    }

    @Test
    fun everyBackgroundHasAColor() {
        for (id in BoardPolicy.FREE_BACKGROUNDS + BoardPolicy.PRO_BACKGROUNDS) {
            assertNotNull(BoardPolicy.BACKGROUND_COLORS[id], id)
        }
        assertEquals(
            mapOf(
                "black" to "#1B1B1B", "slate_green" to "#2F4F3A", "navy" to "#1B2A49",
                "plum" to "#3D1F3A", "kraft" to "#C9A27E",
            ),
            BoardPolicy.BACKGROUND_COLORS,
        )
        assertEquals("#2F4F3A", BoardPolicy.backgroundColor("slate_green"))
        assertEquals("#1B1B1B", BoardPolicy.backgroundColor("nope"))
    }

    @Test
    fun unitLookupsAreClampedTo1To5() {
        assertEquals(listOf(3, 3, 6, 10, 16, 24, 24), listOf(-1, 1, 2, 3, 4, 5, 9).map { BoardPolicy.strokeWidthUnits(it) })
        assertEquals(listOf(32, 32, 60, 104, 104), listOf(0, 1, 3, 5, 6).map { BoardPolicy.textSizeUnits(it) })
        assertEquals(listOf(48, 48, 96, 176, 176), listOf(0, 1, 3, 5, 6).map { BoardPolicy.iconSizeUnits(it) })
    }
}
