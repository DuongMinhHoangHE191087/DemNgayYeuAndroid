package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.shared.widget.CoupleWidgetConfig
import com.example.shared.widget.WidgetFontStyle
import com.example.shared.widget.WidgetFrameStyle
import com.example.shared.widget.WidgetQuickActionId
import com.example.shared.widget.WidgetThemePreset
import com.example.ui.util.WidgetActionRouter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CoupleWidgetStudioTest {

    private lateinit var ctx: Context

    @Before
    fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        CoupleWidgetStore.clearAll(ctx)
        CoupleWidgetProvider.clear(ctx)
    }

    @After
    fun tearDown() {
        CoupleWidgetStore.clearAll(ctx)
        CoupleWidgetProvider.nowMillis = { System.currentTimeMillis() }
    }

    @Test
    fun storeRoundtripsThemeFrameNoteAndQuickActionsSafely() {
        val raw = CoupleWidgetConfig(
            themeId = WidgetThemePreset.MIDNIGHT_NEON.id,
            frameId = WidgetFrameStyle.NEON_GLOW.id,
            fontStyle = WidgetFontStyle.HANDWRITTEN,
            customAccentHex = "#ff4fa3",
            cornerRadiusDp = 99,
            backgroundOpacity = 0.2f,
            customNote = "Line1\nLine2 " + "x".repeat(120),
            quickActions = listOf(
                WidgetQuickActionId.ADD_MEMORY,
                WidgetQuickActionId.GIFTS,
                WidgetQuickActionId.BOARD,
                WidgetQuickActionId.CALENDAR,
                WidgetQuickActionId.HOME,
            ),
        )
        CoupleWidgetStore.saveConfig(ctx, raw, refreshWidgets = false)
        val loaded = CoupleWidgetStore.loadConfig(ctx)

        assertEquals(WidgetThemePreset.MIDNIGHT_NEON.id, loaded.themeId)
        assertEquals(WidgetFrameStyle.NEON_GLOW.id, loaded.frameId)
        assertEquals("#FF4FA3", loaded.customAccentHex)
        assertEquals(CoupleWidgetConfig.MAX_CORNER_DP, loaded.cornerRadiusDp)
        assertEquals(CoupleWidgetConfig.MIN_OPACITY, loaded.backgroundOpacity, 0.001f)
        assertEquals(CoupleWidgetConfig.MAX_NOTE_LENGTH, loaded.customNote.length)
        assertTrue(!loaded.customNote.contains('\n'))
        assertEquals(CoupleWidgetConfig.MAX_QUICK_ACTIONS, loaded.quickActions.size)
    }

    @Test
    fun frameRendererProducesBitmapsForAllThemesAndFrames() {
        for (preset in WidgetThemePreset.entries) {
            for (frame in WidgetFrameStyle.entries) {
                val cfg = CoupleWidgetConfig(themeId = preset.id, frameId = frame.id)
                val bmp = CoupleWidgetFrameRenderer.renderFrameBitmap(cfg, widthPx = 400, heightPx = 220)
                assertNotNull(bmp)
                assertEquals(400, bmp.width)
                assertEquals(220, bmp.height)
            }
        }
    }

    @Test
    fun buildViewsRendersCustomNoteNamesAndQuickActions() {
        val widgetId = shadowOf(AppWidgetManager.getInstance(ctx))
            .createWidget(CoupleWidgetProvider::class.java, R.layout.widget_couple)
        CoupleWidgetProvider.save(ctx, System.currentTimeMillis() - 9L * 24 * 60 * 60 * 1000)
        CoupleWidgetStore.updateCoupleMeta(
            ctx,
            boyName = "Hoàng",
            girlName = "Minh",
            startDateText = "01/01/2026",
            nextMilestoneText = "Còn 5 ngày · 100 ngày",
            refreshWidgets = false,
        )
        CoupleWidgetStore.saveConfig(
            ctx,
            CoupleWidgetConfig(
                themeId = WidgetThemePreset.ROSE_GOLD_LUXE.id,
                frameId = WidgetFrameStyle.DOUBLE_GOLD.id,
                customNote = "Luôn bên nhau nhé!",
                showCoupleNames = true,
                showStartDate = true,
                showNextMilestone = true,
                showQuickActions = true,
                quickActions = listOf(WidgetQuickActionId.ADD_MEMORY, WidgetQuickActionId.GIFTS),
            ),
            refreshWidgets = true,
        )

        val root = shadowOf(AppWidgetManager.getInstance(ctx)).getViewFor(widgetId) as FrameLayout
        val names = root.findViewById<TextView>(R.id.widget_couple_names)
        val note = root.findViewById<TextView>(R.id.widget_custom_note)
        val meta = root.findViewById<TextView>(R.id.widget_meta)
        val action0 = root.findViewById<TextView>(R.id.widget_action_0)
        val action2 = root.findViewById<TextView>(R.id.widget_action_2)

        assertEquals(View.VISIBLE, names.visibility)
        assertTrue(names.text.toString().contains("Hoàng"))
        assertEquals(View.VISIBLE, note.visibility)
        assertTrue(note.text.toString().contains("Luôn bên nhau"))
        assertEquals(View.VISIBLE, meta.visibility)
        assertEquals(View.VISIBLE, action0.visibility)
        assertEquals(View.GONE, action2.visibility)
    }

    @Test
    fun widgetActionRouterParsesQuickActionExtras() {
        val intent = Intent().putExtra(WidgetActionRouter.EXTRA_WIDGET_ACTION, "gifts")
        assertEquals(WidgetQuickActionId.GIFTS, WidgetActionRouter.parseAction(intent))
    }
}
