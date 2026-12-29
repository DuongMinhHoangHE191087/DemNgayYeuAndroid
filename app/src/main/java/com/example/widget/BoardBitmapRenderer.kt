package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.DiscretePathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.LruCache
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toColorInt
import androidx.core.graphics.withRotation
import com.example.R
import com.example.shared.board.BoardDoc
import com.example.shared.board.BoardElement
import com.example.shared.board.BoardElementType
import com.example.shared.board.BoardExpiry
import com.example.shared.board.BoardFrameStyle
import com.example.shared.board.BoardPolicy
import com.example.shared.board.StrokeCodec

/**
 * Draws a [BoardDoc] on a canvas (board units 0..1024 scaled to sizePx). Shared by the widget
 * ([render]) and the editor (which calls [draw] on its own canvas).
 */
class BoardBitmapRenderer(private val hand: Typeface, private val serif: Typeface) {

    // Reusable drawing objects + caches eliminate per-stroke Path/Paint/FloatArray/BlurMaskFilter churn.
    private val strokePath = Path()
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val neonGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val chalkEffect = DiscretePathEffect(3f, 1.5f)
    private val blurFilters = HashMap<Int, BlurMaskFilter>(16)
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.argb(26, 255, 255, 255)
    }

    @Synchronized
    fun render(doc: BoardDoc, nowMs: Long, sizePx: Int): Bitmap {
        val size = sizePx.coerceIn(MIN_PX, MAX_PX)
        val bmp = createBitmap(size, size)
        draw(Canvas(bmp), doc, nowMs, size)
        return bmp
    }

    @Synchronized
    fun draw(canvas: Canvas, doc: BoardDoc, nowMs: Long, sizePx: Int) {
        val s = sizePx / 1024f
        canvas.drawColor(parse(BoardPolicy.backgroundColor(doc.background)))
        if (doc.background == "slate_green") {
            drawSubtleGrid(canvas, sizePx.toFloat(), s)
        }
        val visible = BoardExpiry.visible(doc, nowMs)
        for ((_, e) in BoardExpiry.ordered(visible)) {
            when (e.t) {
                BoardElementType.STROKE -> drawStroke(canvas, e, s)
                BoardElementType.TEXT -> drawText(canvas, e, s)
                BoardElementType.ICON -> drawIcon(canvas, e, s)
            }
        }
        drawFrame(canvas, BoardPolicy.frameStyle(doc.frameId), sizePx.toFloat(), s)
    }

    private fun drawSubtleGrid(canvas: Canvas, size: Float, s: Float) {
        val step = 64f * s
        if (step < 6f) return
        gridPaint.strokeWidth = s.coerceAtLeast(1f)
        var pos = step
        while (pos < size) {
            canvas.drawLine(pos, 0f, pos, size, gridPaint)
            canvas.drawLine(0f, pos, size, pos, gridPaint)
            pos += step
        }
    }

    private fun blurFilterFor(radiusPx: Float): BlurMaskFilter {
        val key = (radiusPx * 4f).toInt().coerceAtLeast(4)
        return blurFilters.getOrPut(key) {
            BlurMaskFilter((key / 4f).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
        }
    }

    private fun decodePackedPoints(encoded: String): IntArray? {
        decodedStrokeCache.get(encoded)?.let { return it }
        val pts = StrokeCodec.decode(encoded)
        if (pts.isEmpty()) return null
        val packed = IntArray(pts.size * 2)
        for (i in pts.indices) {
            packed[i * 2] = pts[i].x
            packed[i * 2 + 1] = pts[i].y
        }
        decodedStrokeCache.put(encoded, packed)
        return packed
    }

    private fun drawStroke(canvas: Canvas, e: BoardElement, s: Float) {
        val packed = decodePackedPoints(e.p ?: return) ?: return
        val count = packed.size ushr 1
        if (count == 0) return

        val width = (BoardPolicy.strokeWidthUnits(e.w ?: 1) * s).coerceAtLeast(1f)
        val color = parse(e.c)
        val path = strokePath
        path.rewind()

        val x0 = packed[0] * s
        val y0 = packed[1] * s
        path.moveTo(x0, y0)
        if (count == 1) {
            path.lineTo(x0, y0)
        } else {
            var px = x0
            var py = y0
            for (i in 1 until count) {
                val nx = packed[i * 2] * s
                val ny = packed[i * 2 + 1] * s
                path.quadTo(px, py, (px + nx) * 0.5f, (py + ny) * 0.5f)
                px = nx
                py = ny
            }
            path.lineTo(px, py)
        }

        val paint = strokePaint
        paint.pathEffect = null
        paint.maskFilter = null
        paint.alpha = 255
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = width
        paint.color = color

        when (e.b) {
            "marker" -> {
                paint.strokeCap = Paint.Cap.SQUARE
                paint.strokeWidth = width * 1.6f
                paint.alpha = 0x99
                canvas.drawPath(path, paint)
            }
            "neon" -> {
                neonGlowPaint.color = color
                neonGlowPaint.strokeWidth = width * 2.2f
                neonGlowPaint.maskFilter = blurFilterFor(width * 1.5f)
                canvas.drawPath(path, neonGlowPaint)
                paint.color = Color.WHITE
                paint.strokeWidth = (width * 0.4f).coerceAtLeast(1f)
                canvas.drawPath(path, paint)
            }
            "chalk" -> {
                paint.pathEffect = chalkEffect
                paint.alpha = 0xCC
                canvas.drawPath(path, paint)
            }
            else -> canvas.drawPath(path, paint)
        }
    }

    private fun configureLabelPaint(color: Int, px: Float, face: Typeface): Paint {
        labelPaint.color = color
        labelPaint.textSize = px
        labelPaint.typeface = face
        return labelPaint
    }

    /** Baseline so the glyphs are vertically centred on y. */
    private fun baseline(y: Float, p: Paint): Float = y - (p.ascent() + p.descent()) / 2f

    private fun drawText(canvas: Canvas, e: BoardElement, s: Float) {
        val text = e.s ?: return
        val x = (e.x ?: return) * s
        val y = (e.y ?: return) * s
        val p = configureLabelPaint(parse(e.c), BoardPolicy.textSizeUnits(e.size ?: 1) * s, if (e.f == "serif") serif else hand)
        canvas.drawText(text, x, baseline(y, p), p)
    }

    private fun drawIcon(canvas: Canvas, e: BoardElement, s: Float) {
        val k = e.k ?: return
        val x = (e.x ?: return) * s
        val y = (e.y ?: return) * s
        val p = configureLabelPaint(Color.WHITE, BoardPolicy.iconSizeUnits(e.size ?: 1) * s, Typeface.DEFAULT)
        canvas.withRotation((e.r ?: 0).toFloat(), x, y) { drawText(k, x, baseline(y, p), p) }
    }

    private fun drawFrame(canvas: Canvas, f: BoardFrameStyle, size: Float, s: Float) {
        if (f.widthUnits <= 0 || f.colors.isEmpty()) return
        val w = f.widthUnits * s
        val half = w / 2f
        val rect = RectF(half, half, size - half, size - half)
        val corner = f.cornerUnits * s
        val base = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = w
            color = parse(f.colors[0])
        }
        when {
            f.id == "sunset" -> {
                base.shader = LinearGradient(0f, 0f, size, size, parse(f.colors[0]), parse(f.colors[1]), Shader.TileMode.CLAMP)
                canvas.drawRoundRect(rect, corner, corner, base)
            }
            f.id == "neon_pink" -> {
                val glow = Paint(base).apply {
                    strokeWidth = w * 1.8f
                    maskFilter = BlurMaskFilter((w * 1.2f).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
                }
                canvas.drawRoundRect(rect, corner, corner, glow)
                canvas.drawRoundRect(rect, corner, corner, base)
            }
            f.dashed && f.colors.size >= 2 -> {
                canvas.drawRoundRect(rect, corner, corner, base) // film / washi: base band + dashes on top
                val dash = Paint(base).apply {
                    color = parse(f.colors[1])
                    pathEffect = DashPathEffect(floatArrayOf(w, w), 0f)
                }
                canvas.drawRoundRect(rect, corner, corner, dash)
            }
            f.dashed -> {
                base.pathEffect = DashPathEffect(floatArrayOf(w, w * 0.8f), 0f)
                canvas.drawRoundRect(rect, corner, corner, base)
            }
            else -> {
                canvas.drawRoundRect(rect, corner, corner, base)
                if (f.colors.size >= 2) { // chalk_classic: a thin lighter inner line
                    val inner = Paint(base).apply {
                        strokeWidth = (w / 3f).coerceAtLeast(1f)
                        color = parse(f.colors[1])
                    }
                    canvas.drawRoundRect(rect, corner, corner, inner)
                }
            }
        }
        if (f.doubleLine) {
            val gap = w * 2f
            val r2 = RectF(rect.left + gap, rect.top + gap, rect.right - gap, rect.bottom - gap)
            if (r2.width() > 0f && r2.height() > 0f) {
                canvas.drawRoundRect(r2, corner, corner, Paint(base).apply { shader = null })
            }
        }
        f.motif?.let { drawMotif(canvas, it, rect, w, parse(f.colors[0])) }
    }

    /** Glyphs every 2x frame width along the border rectangle. */
    private fun drawMotif(canvas: Canvas, motif: String, rect: RectF, w: Float, color: Int) {
        val p = configureLabelPaint(color, w * 1.2f, Typeface.DEFAULT)
        val step = (w * 2f).coerceAtLeast(4f)
        val wd = rect.width()
        val ht = rect.height()
        val perimeter = 2f * (wd + ht)
        var t = 0f
        while (t < perimeter) {
            val x: Float
            val y: Float
            when {
                t < wd -> { x = rect.left + t; y = rect.top }
                t < wd + ht -> { x = rect.right; y = rect.top + (t - wd) }
                t < 2 * wd + ht -> { x = rect.right - (t - wd - ht); y = rect.bottom }
                else -> { x = rect.left; y = rect.bottom - (t - 2 * wd - ht) }
            }
            canvas.drawText(motif, x, baseline(y, p), p)
            t += step
        }
    }

    private fun parse(hex: String?): Int =
        try {
            (hex ?: "#FFFFFF").toColorInt()
        } catch (e: Exception) { // null or malformed colour from the peer: draw white, never crash the widget
            Color.WHITE
        }

    companion object {
        private const val MIN_PX = 64
        private const val MAX_PX = 720
        private val decodedStrokeCache = LruCache<String, IntArray>(512)

        fun create(ctx: Context): BoardBitmapRenderer =
            BoardBitmapRenderer(font(ctx, R.font.dancing_script), font(ctx, R.font.lora_regular))

        private fun font(ctx: Context, id: Int): Typeface =
            try {
                ResourcesCompat.getFont(ctx, id) ?: Typeface.DEFAULT
            } catch (e: Exception) {
                Typeface.DEFAULT
            }
    }
}
