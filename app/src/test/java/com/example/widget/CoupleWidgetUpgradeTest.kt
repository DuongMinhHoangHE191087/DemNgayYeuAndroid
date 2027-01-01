package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.text.Spanned
import android.text.style.TypefaceSpan
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.shared.widget.CoupleWidgetConfig
import com.example.shared.widget.WidgetFontStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoupleWidgetUpgradeTest {
  private lateinit var ctx: Context
  private val day = 24L * 60 * 60 * 1000
  private fun iso(ms: Long) = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(ms))

  @Before
  fun setUp() {
    ctx = ApplicationProvider.getApplicationContext()
    CoupleWidgetStore.clearAll(ctx)
    CoupleWidgetPhoto.delete(ctx)
    CoupleWidgetProvider.clear(ctx)
  }

  @After
  fun tearDown() {
    CoupleWidgetStore.clearAll(ctx)
    CoupleWidgetPhoto.delete(ctx)
    CoupleWidgetProvider.nowMillis = { System.currentTimeMillis() }
  }

  // --- bố cục theo kích thước ---

  @Test
  fun shortWidget_keepsOnlyTheCounter() {
    val fit = CoupleWidgetLayout.fit(160, 60, 1f, names = true, note = true, meta = true, actions = true)
    assertTrue(fit.label)
    assertFalse(fit.names || fit.note || fit.meta || fit.actions)
  }

  @Test
  fun defaultWidget_showsEverything() {
    val fit = CoupleWidgetLayout.fit(320, 170, 1f, names = true, note = true, meta = true, actions = true)
    assertTrue(fit.names && fit.note && fit.meta && fit.actions)
  }

  @Test
  fun bigFont_dropsTheLeastImportantRowsInsteadOfClipping() {
    val fit = CoupleWidgetLayout.fit(320, 170, 1.5f, names = true, note = true, meta = true, actions = true)
    assertTrue(fit.names)
    assertFalse(fit.actions)
  }

  @Test
  fun tallWidget_getsABiggerNumber() {
    assertTrue(CoupleWidgetLayout.fit(320, 260, 1f, true, true, true, true).daysSp > 40f)
  }

  @Test
  fun frameBitmap_keepsTheWidgetShape_andStaysSmall() {
    for ((w, h) in listOf(320 to 170, 160 to 400, 110 to 60, 700 to 500)) {
      val (pw, ph) = CoupleWidgetLayout.bitmapSize(w, h)
      assertEquals(w.toFloat() / h, pw.toFloat() / ph, 0.05f * w / h)
      assertTrue(pw.toLong() * ph <= CoupleWidgetLayout.MAX_BITMAP_PIXELS)
    }
  }

  /** Đo chính widget thật: không cỡ nào được cắt ngang chữ. */
  @Test
  @Config(qualifiers = "vi-port-xhdpi")
  fun realWidget_neverClipsItsText() {
    val now = System.currentTimeMillis()
    CoupleWidgetProvider.save(ctx, now - 1000 * day)
    CoupleWidgetStore.updateCoupleMeta(ctx, "Minh", "Linh", "23/09/2026", "Còn 30 ngày · Tròn 4 Tháng", nextMilestoneDateIso = iso(now + 22 * day))
    for (font in WidgetFontStyle.entries) for (frame in listOf("heart_corners", "polaroid")) {
      CoupleWidgetStore.saveConfig(ctx, CoupleWidgetConfig(customNote = "Mãi bên em nhé!", fontStyle = font, frameId = frame), refreshWidgets = false)
      for ((w, h) in listOf(110 to 40, 160 to 60, 320 to 90, 320 to 110, 160 to 160, 320 to 140, 320 to 170, 320 to 200, 320 to 300, 160 to 200)) {
        val options = Bundle().apply {
          putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, w)
          putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, h)
        }
        val root = CoupleWidgetProvider.buildViews(ctx, options).apply(ctx, FrameLayout(ctx))
        val content = root.findViewById<LinearLayout>(R.id.widget_content)
        content.measure(View.MeasureSpec.makeMeasureSpec(w * 2, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        assertTrue("$font $frame ${w}x$h cần ${content.measuredHeight}px, chỉ có ${h * 2}px", content.measuredHeight <= h * 2)
      }
    }
  }

  // --- đếm ngược tự cập nhật ---

  @Test
  fun countdown_movesWithTheDate() {
    val now = System.currentTimeMillis()
    val target = iso(now + 12 * day)
    assertEquals("Còn 12 ngày · 400 ngày", CoupleWidgetLayout.liveCountdown("Còn 12 ngày · 400 ngày", target, now))
    assertEquals("Còn 3 ngày · 400 ngày", CoupleWidgetLayout.liveCountdown("Còn 12 ngày · 400 ngày", target, now + 9 * day))
    assertEquals("Hôm nay · 400 ngày", CoupleWidgetLayout.liveCountdown("Còn 12 ngày · 400 ngày", target, now + 12 * day))
    assertEquals("Today · 400 days", CoupleWidgetLayout.liveCountdown("In 12d · 400 days", target, now + 12 * day))
    assertEquals("", CoupleWidgetLayout.liveCountdown("Còn 12 ngày · 400 ngày", target, now + 13 * day))
  }

  @Test
  fun countdown_withoutADate_isLeftAlone() {
    assertEquals("Còn 5 ngày · x", CoupleWidgetLayout.liveCountdown("Còn 5 ngày · x", "", 0L))
  }

  // --- ảnh nền ---

  @Test
  fun photo_isDrawnUnderADarkScrim_soWhiteTextStaysReadable() {
    val white = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
    val bmp = CoupleWidgetFrameRenderer.renderFrameBitmap(CoupleWidgetConfig(), 400, 220, white)
    val c = bmp.getPixel(200, 110)
    assertTrue("nền giữa quá sáng: ${Color.red(c)}", Color.red(c) < 150)
  }

  // --- widget thật ---

  private fun place(): Int = shadowOf(AppWidgetManager.getInstance(ctx))
    .createWidget(CoupleWidgetProvider::class.java, R.layout.widget_couple)

  private fun root(id: Int) = shadowOf(AppWidgetManager.getInstance(ctx)).getViewFor(id) as FrameLayout

  @Test
  fun fontChosenInTheStudio_reachesTheHomeScreen() {
    val id = place()
    CoupleWidgetProvider.save(ctx, System.currentTimeMillis() - 9 * day)
    CoupleWidgetStore.saveConfig(ctx, CoupleWidgetConfig(fontStyle = WidgetFontStyle.HANDWRITTEN))
    val text = root(id).findViewById<TextView>(R.id.widget_days).text as Spanned
    assertEquals("cursive", text.getSpans(0, text.length, TypefaceSpan::class.java).single().family)
  }

  @Test
  fun midnightRedraw_movesTheCountdownToo() {
    val id = place()
    val now = System.currentTimeMillis()
    CoupleWidgetProvider.save(ctx, now - 9 * day)
    CoupleWidgetStore.updateCoupleMeta(ctx, "An", "Binh", "", "Còn 5 ngày · Valentine", nextMilestoneDateIso = iso(now + 5 * day))
    val before = root(id).findViewById<TextView>(R.id.widget_meta).text.toString()
    CoupleWidgetProvider.nowMillis = { now + 2 * day }
    CoupleWidgetProvider.updateAll(ctx)
    val meta = root(id).findViewById<TextView>(R.id.widget_meta)
    assertEquals(View.VISIBLE, meta.visibility)
    assertNotEquals(before, meta.text.toString())
    assertTrue(meta.text.toString().startsWith("Còn 3 ngày"))
  }
}
