package com.example.widget

import android.graphics.Color
import android.graphics.Typeface
import androidx.test.core.app.ApplicationProvider
import com.example.shared.board.BoardDoc
import com.example.shared.board.BoardElement
import com.example.shared.board.BoardElementType
import com.example.shared.board.BoardPolicy
import com.example.shared.board.QPoint
import com.example.shared.board.StrokeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class BoardBitmapRendererTest {
    private val renderer = BoardBitmapRenderer(Typeface.DEFAULT, Typeface.DEFAULT)
    private val bg = Color.parseColor("#1B1B1B")
    private val now = 1_000_000L

    private fun doc(vararg e: BoardElement) = BoardDoc(
        frameId = "none",
        elements = e.mapIndexed { i, el -> "id$i" to el }.toMap(),
    )

    private fun penLine(at: Long) = BoardElement(
        t = BoardElementType.STROKE, by = "u", at = at, c = "#FFFFFF", w = 5, b = "pen",
        p = StrokeCodec.encode(listOf(QPoint(100, 512), QPoint(900, 512))),
    )

    @Test
    fun empty_board_is_background() {
        val bmp = renderer.render(doc(), now, 256)
        assertEquals(bg, bmp.getPixel(128, 128))
    }

    @Test
    fun pen_stroke_marks_center() {
        val bmp = renderer.render(doc(penLine(now)), now, 256)
        assertNotEquals(bg, bmp.getPixel(128, 128))
    }

    @Test
    fun expired_element_not_drawn() {
        val old = now - 2 * BoardPolicy.TTL_MS
        val bmp = renderer.render(doc(penLine(old)), now, 256)
        assertEquals(bg, bmp.getPixel(128, 128))
    }

    @Test
    fun size_is_capped_at_720() {
        val bmp = renderer.render(doc(), now, 2000)
        assertEquals(720, bmp.width)
        assertEquals(720, bmp.height)
    }

    @Test
    fun vietnamese_text_does_not_throw() {
        val text = BoardElement(
            t = BoardElementType.TEXT, by = "u", at = now, c = "#FFFFFF", s = "Anh yêu em nhiều lắm",
            x = 512, y = 512, size = 3, f = "hand",
        )
        val icon = BoardElement(t = BoardElementType.ICON, by = "u", at = now, k = "❤️", x = 300, y = 300, size = 2, r = 15)
        val d = doc(text, icon).copy(frameId = "hearts")
        val bmp = BoardBitmapRenderer.create(ApplicationProvider.getApplicationContext()).render(d, now, 300)
        assertNotNull(bmp)
        println("A32: Vietnamese text rendered with Dancing Script under Robolectric without exception (glyph shapes not asserted)")
    }

    @Test
    fun every_brush_and_frame_draws() {
        val strokes = listOf("pen", "marker", "neon", "chalk").map { penLine(now).copy(b = it) }
        BoardPolicy.FRAME_STYLES.keys.forEach { f ->
            val bmp = renderer.render(doc(*strokes.toTypedArray()).copy(frameId = f), now, 200)
            assertNotNull(bmp)
        }
    }
}
