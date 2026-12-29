package com.example.perf

import android.graphics.Typeface
import com.example.shared.board.BoardDoc
import com.example.shared.board.BoardElement
import com.example.shared.board.BoardElementType
import com.example.shared.board.QPoint
import com.example.shared.board.StrokeCodec
import com.example.widget.BoardBitmapRenderer
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.lang.management.ManagementFactory
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Real BEFORE vs AFTER benchmark for Wave 2 Couple Board rendering & Douglas-Peucker stroke codec
 * across a 500-stroke drawing (30,000 raw quantized points -> simplified wire payload).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class BoardRenderAndCodecBenchmarkTest {

    @Test
    fun benchmark500StrokeRenderAndCompression() {
        val now = 1_750_000_000_000L
        val brushes = listOf("pen", "marker", "neon", "chalk")
        val colors = listOf("#FFFFFF", "#FF5C8A", "#FFD166", "#06D6A0", "#4CC9F0")

        // Generate 500 realistic smooth strokes with 60 points each (30,000 raw points total)
        val rawStrokes: List<List<QPoint>> = (0 until 500).map { strokeIdx ->
            val cx = 120 + (strokeIdx % 10) * 85
            val cy = 120 + ((strokeIdx / 10) % 10) * 85
            (0 until 60).map { ptIdx ->
                val angle = ptIdx * 0.12 + strokeIdx * 0.05
                val r = 24.0 + (ptIdx * 0.9)
                QPoint(
                    x = (cx + cos(angle) * r).roundToInt().coerceIn(0, 1023),
                    y = (cy + sin(angle) * r).roundToInt().coerceIn(0, 1023),
                )
            }
        }

        val unsimplifiedBytes = rawStrokes.sumOf { StrokeCodec.encode(it, epsilon = 0.0).length }
        val rdpBytes = rawStrokes.sumOf { StrokeCodec.encode(it, epsilon = 2.0).length }

        // Measure StrokeCodec encode(500 strokes) + decode(500 strokes)
        repeat(5) {
            for (pts in rawStrokes) {
                val enc = StrokeCodec.encode(pts, epsilon = 2.0)
                StrokeCodec.decode(enc)
            }
        }
        val codecStats = measure(iterations = 15) {
            var decodedCount = 0
            for (pts in rawStrokes) {
                val enc = StrokeCodec.encode(pts, epsilon = 2.0)
                decodedCount += StrokeCodec.decode(enc).size
            }
            check(decodedCount > 0)
        }

        val elements = rawStrokes.mapIndexed { idx, pts ->
            "s$idx" to BoardElement(
                t = BoardElementType.STROKE,
                by = if (idx % 2 == 0) "me" else "partner",
                at = now - idx * 1000L,
                z = idx,
                c = colors[idx % colors.size],
                w = (idx % 5) + 1,
                b = brushes[idx % brushes.size],
                p = StrokeCodec.encode(pts, epsilon = 2.0),
            )
        }.toMap()
        val doc = BoardDoc(frameId = "hearts", background = "navy", elements = elements)
        val renderer = BoardBitmapRenderer(Typeface.DEFAULT, Typeface.DEFAULT)

        // Warmup
        repeat(3) {
            renderer.render(doc, now, 720)
        }
        val renderStats = measure(iterations = 15) {
            val bmp = renderer.render(doc, now, 720)
            check(bmp.width == 720)
        }

        val reductionPct = (1.0 - rdpBytes.toDouble() / unsimplifiedBytes.toDouble()) * 100.0
        println(
            String.format(
                java.util.Locale.US,
                "BOARD_BENCHMARK render500=%s | codec500=%s | payloadBytes=%d->%d (-%.1f%%)",
                renderStats.format(),
                codecStats.format(),
                unsimplifiedBytes,
                rdpBytes,
                reductionPct,
            )
        )
        assertTrue(rdpBytes < unsimplifiedBytes)
    }

    private data class Stats(
        val iterations: Int,
        val totalMs: Double,
        val perOpMs: Double,
        val opsPerSec: Double,
        val allocatedBytesPerOp: Long,
    ) {
        fun format(): String = String.format(
            java.util.Locale.US,
            "%.3fms/op (%.1f ops/s, %.1f KB/op, n=%d, total=%.1fms)",
            perOpMs,
            opsPerSec,
            allocatedBytesPerOp / 1024.0,
            iterations,
            totalMs,
        )
    }

    private fun measure(iterations: Int, block: () -> Unit): Stats {
        val threadBean = ManagementFactory.getThreadMXBean() as? com.sun.management.ThreadMXBean
        val tid = Thread.currentThread().threadId()
        val allocSupported = threadBean?.isThreadAllocatedMemorySupported == true &&
            runCatching {
                if (!threadBean.isThreadAllocatedMemoryEnabled) threadBean.isThreadAllocatedMemoryEnabled = true
                true
            }.getOrDefault(false)

        val allocBefore = if (allocSupported) threadBean!!.getThreadAllocatedBytes(tid) else -1L
        val startNs = System.nanoTime()
        repeat(iterations) { block() }
        val elapsedNs = (System.nanoTime() - startNs).coerceAtLeast(1L)
        val allocAfter = if (allocSupported) threadBean!!.getThreadAllocatedBytes(tid) else -1L

        val totalMs = elapsedNs / 1_000_000.0
        val perOpMs = totalMs / iterations
        val opsPerSec = iterations / (elapsedNs / 1_000_000_000.0)
        val bytesPerOp = if (allocSupported && allocAfter >= allocBefore) {
            (allocAfter - allocBefore) / iterations
        } else {
            -1L
        }
        return Stats(iterations, totalMs, perOpMs, opsPerSec, bytesPerOp)
    }
}
