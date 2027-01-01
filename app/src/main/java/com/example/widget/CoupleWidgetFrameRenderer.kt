package com.example.widget

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.example.shared.widget.CoupleWidgetConfig
import com.example.shared.widget.WidgetFrameStyle
import kotlin.math.max
import kotlin.math.min

/**
 * Renders the home-screen widget background + decorative frame onto a bounded off-screen [Bitmap]
 * so all 8 themes and 7 frames look crisp on any launcher density without RemoteViews XML bloat.
 */
object CoupleWidgetFrameRenderer {
    private const val MAX_WIDTH_PX = 840
    private const val MAX_HEIGHT_PX = 900
    private const val MIN_WIDTH_PX = 120
    private const val MIN_HEIGHT_PX = 80

    fun renderFrameBitmap(
        config: CoupleWidgetConfig,
        widthPx: Int = 640,
        heightPx: Int = 340,
        photo: Bitmap? = null,
    ): Bitmap {
        val clean = config.sanitized()
        val w = widthPx.coerceIn(MIN_WIDTH_PX, MAX_WIDTH_PX)
        val h = heightPx.coerceIn(MIN_HEIGHT_PX, MAX_HEIGHT_PX)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val theme = clean.resolvedTheme()
        val startColor = parseHexColor(theme.bgStartHex, Color.parseColor("#FFF8FA"))
        val midColor = parseHexColor(theme.bgMidHex, Color.parseColor("#FFEAF1"))
        val endColor = parseHexColor(theme.bgEndHex, Color.parseColor("#FFDCE8"))
        val accentColor = parseHexColor(clean.resolvedAccentHex(), Color.parseColor("#E91E63"))
        val alpha = (clean.backgroundOpacity * 255f).toInt().coerceIn(140, 255)
        val densityScale = w / 320f
        val radiusPx = (clean.cornerRadiusDp * densityScale).coerceIn(12f, min(w, h) * 0.36f)
        val outerInset = 4f * densityScale
        val cardRect = RectF(outerInset, outerInset, w - outerInset, h - outerInset)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                w.toFloat(),
                h.toFloat(),
                intArrayOf(
                    withAlpha(startColor, alpha),
                    withAlpha(midColor, alpha),
                    withAlpha(endColor, alpha),
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(cardRect, radiusPx, radiusPx, bgPaint)
        if (photo != null) drawPhoto(canvas, photo, cardRect, radiusPx)

        drawFrameDecoration(
            canvas = canvas,
            frame = clean.resolvedFrame(),
            rect = cardRect,
            radius = radiusPx,
            accentColor = accentColor,
            isDark = theme.isDark,
            scale = densityScale,
        )
        return bitmap
    }

    private fun drawFrameDecoration(
        canvas: Canvas,
        frame: WidgetFrameStyle,
        rect: RectF,
        radius: Float,
        accentColor: Int,
        isDark: Boolean,
        scale: Float,
    ) {
        when (frame) {
            WidgetFrameStyle.NONE -> {
                val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1.4f * scale
                    color = withAlpha(accentColor, if (isDark) 110 else 65)
                }
                canvas.drawRoundRect(rect, radius, radius, stroke)
            }
            WidgetFrameStyle.DOUBLE_GOLD -> {
                val gold = Color.parseColor("#D4A15F")
                val outer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2.4f * scale
                    color = withAlpha(gold, 220)
                }
                val inner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1.1f * scale
                    color = withAlpha(accentColor, 170)
                }
                canvas.drawRoundRect(rect, radius, radius, outer)
                val insetRect = inset(rect, 5.5f * scale)
                canvas.drawRoundRect(insetRect, (radius - 4f * scale).coerceAtLeast(6f), (radius - 4f * scale).coerceAtLeast(6f), inner)
            }
            WidgetFrameStyle.POLAROID -> {
                val paper = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 6f * scale
                    color = withAlpha(Color.WHITE, if (isDark) 235 else 248)
                }
                val shadowTint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1.5f * scale
                    color = withAlpha(accentColor, 110)
                }
                canvas.drawRoundRect(inset(rect, 3f * scale), radius * 0.65f, radius * 0.65f, paper)
                canvas.drawRoundRect(inset(rect, 7f * scale), radius * 0.5f, radius * 0.5f, shadowTint)
                val bottomStrip = RectF(rect.left + 8f * scale, rect.bottom - 18f * scale, rect.right - 8f * scale, rect.bottom - 4f * scale)
                val stripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(Color.WHITE, if (isDark) 45 else 155)
                }
                canvas.drawRoundRect(bottomStrip, 6f * scale, 6f * scale, stripPaint)
            }
            WidgetFrameStyle.NEON_GLOW -> {
                val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 5.5f * scale
                    color = withAlpha(accentColor, 95)
                }
                val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2.2f * scale
                    color = withAlpha(accentColor, 245)
                }
                canvas.drawRoundRect(inset(rect, 2f * scale), radius, radius, glow)
                canvas.drawRoundRect(inset(rect, 2f * scale), radius, radius, core)
            }
            WidgetFrameStyle.DASHED_STITCH -> {
                val stitch = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2f * scale
                    color = withAlpha(accentColor, 185)
                    pathEffect = DashPathEffect(floatArrayOf(8f * scale, 5f * scale), 0f)
                }
                canvas.drawRoundRect(inset(rect, 5f * scale), (radius - 4f * scale).coerceAtLeast(6f), (radius - 4f * scale).coerceAtLeast(6f), stitch)
            }
            WidgetFrameStyle.HEART_CORNERS -> {
                val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2f * scale
                    color = withAlpha(accentColor, 155)
                }
                canvas.drawRoundRect(inset(rect, 2f * scale), radius, radius, border)
                val heartFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = withAlpha(accentColor, 215)
                }
                val hs = 7.5f * scale
                drawMiniHeart(canvas, rect.left + 16f * scale, rect.top + 16f * scale, hs, heartFill)
                drawMiniHeart(canvas, rect.right - 16f * scale, rect.top + 16f * scale, hs, heartFill)
                drawMiniHeart(canvas, rect.left + 16f * scale, rect.bottom - 16f * scale, hs, heartFill)
                drawMiniHeart(canvas, rect.right - 16f * scale, rect.bottom - 16f * scale, hs, heartFill)
            }
            WidgetFrameStyle.STAMP_POSTAGE -> {
                val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2f * scale
                    color = withAlpha(accentColor, 165)
                }
                val dots = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 3.2f * scale
                    color = withAlpha(accentColor, 145)
                    pathEffect = DashPathEffect(floatArrayOf(2f * scale, 7f * scale), 0f)
                }
                canvas.drawRoundRect(inset(rect, 3f * scale), radius * 0.45f, radius * 0.45f, dots)
                canvas.drawRoundRect(inset(rect, 7f * scale), radius * 0.35f, radius * 0.35f, border)
            }
        }
    }

    /** Ảnh cắt giữa cho vừa khung, phủ lớp tối để chữ trắng luôn đọc được kể cả trên ảnh sáng. */
    private fun drawPhoto(canvas: Canvas, photo: Bitmap, rect: RectF, radius: Float) {
        val scale = max(rect.width() / photo.width, rect.height() / photo.height)
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(rect.centerX() - photo.width * scale / 2f, rect.centerY() - photo.height * scale / 2f)
        }
        val image = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(matrix) }
        }
        canvas.drawRoundRect(rect, radius, radius, image)
        val scrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, rect.top, 0f, rect.bottom,
                Color.argb(120, 20, 4, 14), Color.argb(175, 20, 4, 14), Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(rect, radius, radius, scrim)
    }

    private fun drawMiniHeart(canvas: Canvas, cx: Float, cy: Float, size: Float, paint: Paint) {
        val path = Path().apply {
            moveTo(cx, cy + size * 0.5f)
            cubicTo(cx - size * 1.1f, cy - size * 0.1f, cx - size * 0.6f, cy - size * 0.9f, cx, cy - size * 0.35f)
            cubicTo(cx + size * 0.6f, cy - size * 0.9f, cx + size * 1.1f, cy - size * 0.1f, cx, cy + size * 0.5f)
            close()
        }
        canvas.drawPath(path, paint)
    }

    private fun inset(rect: RectF, delta: Float): RectF =
        RectF(rect.left + delta, rect.top + delta, rect.right - delta, rect.bottom - delta)

    internal fun parseHexColor(hex: String?, fallback: Int): Int {
        val trimmed = hex?.trim().orEmpty()
        if (trimmed.isEmpty()) return fallback
        return runCatching { Color.parseColor(trimmed) }.getOrDefault(fallback)
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}
