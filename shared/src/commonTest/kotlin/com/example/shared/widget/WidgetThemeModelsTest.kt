package com.example.shared.widget

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WidgetThemeModelsTest {

    @Test
    fun configSanitizesBoundsAndUnknownValues() {
        val raw = CoupleWidgetConfig(
            themeId = "unknown_theme",
            frameId = "unknown_frame",
            customAccentHex = "not-hex",
            cornerRadiusDp = 99,
            backgroundOpacity = 0.1f,
            customNote = "  Anh yêu em\nnhiều lắm  " + "x".repeat(100),
            quickActions = listOf(
                WidgetQuickActionId.GIFTS,
                WidgetQuickActionId.GIFTS,
                WidgetQuickActionId.BOARD,
                WidgetQuickActionId.CALENDAR,
                WidgetQuickActionId.HOME,
                WidgetQuickActionId.ADD_MEMORY,
            ),
        )
        val clean = raw.sanitized()
        assertEquals(WidgetThemePreset.BLUSH_BLOOM.id, clean.themeId)
        assertEquals(WidgetFrameStyle.HEART_CORNERS.id, clean.frameId)
        assertNull(clean.customAccentHex)
        assertEquals(CoupleWidgetConfig.MAX_CORNER_DP, clean.cornerRadiusDp)
        assertEquals(CoupleWidgetConfig.MIN_OPACITY, clean.backgroundOpacity)
        assertFalse(clean.customNote.contains('\n'))
        assertEquals(CoupleWidgetConfig.MAX_NOTE_LENGTH, clean.customNote.length)
        assertEquals(4, clean.quickActions.size)
    }

    @Test
    fun jsonRoundTripPreservesCustomThemeAndNote() {
        val original = CoupleWidgetConfig(
            themeId = WidgetThemePreset.MIDNIGHT_NEON.id,
            frameId = WidgetFrameStyle.NEON_GLOW.id,
            fontStyle = WidgetFontStyle.HANDWRITTEN,
            customAccentHex = "#ff4fa3",
            cornerRadiusDp = 24,
            backgroundOpacity = 0.9f,
            customNote = "Mãi bên nhau nhé!",
            showQuickActions = true,
            quickActions = listOf(WidgetQuickActionId.ADD_MEMORY, WidgetQuickActionId.GIFTS),
        )
        val encoded = CoupleWidgetConfigJson.encode(original)
        val decoded = CoupleWidgetConfigJson.decodeOrDefault(encoded)
        assertEquals(WidgetThemePreset.MIDNIGHT_NEON.id, decoded.themeId)
        assertEquals(WidgetFrameStyle.NEON_GLOW.id, decoded.frameId)
        assertEquals("#FF4FA3", decoded.customAccentHex)
        assertEquals("Mãi bên nhau nhé!", decoded.customNote)
        assertTrue(decoded.resolvedTheme().isDark)
        assertEquals(2, decoded.quickActions.size)
    }
}
