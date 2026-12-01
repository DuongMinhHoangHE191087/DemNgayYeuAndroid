package com.example.shared.board

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StrokeCodecTest {
    @Test
    fun goldenVectors() {
        assertEquals("AwAAFAAAFA==", StrokeCodec.encode(listOf(QPoint(0, 0), QPoint(10, 0), QPoint(10, 10)), 0.0))
        assertEquals("Av4P/g8tAA==", StrokeCodec.encode(listOf(QPoint(1023, 1023), QPoint(1000, 1023)), 0.0))
        assertEquals("AA==", StrokeCodec.encode(emptyList()))
    }

    @Test
    fun goldenVectors_decode() {
        assertEquals(listOf(QPoint(0, 0), QPoint(10, 0), QPoint(10, 10)), StrokeCodec.decode("AwAAFAAAFA=="))
        assertEquals(listOf(QPoint(1023, 1023), QPoint(1000, 1023)), StrokeCodec.decode("Av4P/g8tAA=="))
        assertEquals(emptyList(), StrokeCodec.decode("AA=="))
    }

    @Test
    fun randomWalk_roundTripsToSimplified() {
        val random = Random(42)
        var x = 512
        var y = 512
        val walk = List(500) {
            x = (x + random.nextInt(-9, 10)).coerceIn(0, 1023)
            y = (y + random.nextInt(-9, 10)).coerceIn(0, 1023)
            QPoint(x, y)
        }
        val deduped = walk.filterIndexed { i, p -> i == 0 || walk[i - 1] != p }
        val expected = StrokeCodec.simplify(deduped, 2.0)
        assertEquals(expected, StrokeCodec.decode(StrokeCodec.encode(walk)))
    }

    @Test
    fun straightLine_simplifiesToTwoPoints() {
        val line = List(100) { QPoint(it * 10, it * 10) }
        assertEquals(listOf(line.first(), line.last()), StrokeCodec.simplify(line, 0.0))
        assertEquals(2, StrokeCodec.decode(StrokeCodec.encode(line)).size)
    }

    @Test
    fun malformedInput_decodesToEmpty() {
        assertEquals(emptyList(), StrokeCodec.decode("!!!"))
        assertEquals(emptyList(), StrokeCodec.decode(""))
        assertEquals(emptyList(), StrokeCodec.decode("Aw==")) // count 3, no points
        assertEquals(emptyList(), StrokeCodec.decode("AgAA")) // count 2, only one point
        assertEquals(emptyList(), StrokeCodec.decode("AQAAAA==")) // trailing byte
    }

    @Test
    fun hugeStroke_fitsInLimit() {
        val random = Random(7)
        val pts = List(20_000) { QPoint(random.nextInt(0, 1024), random.nextInt(0, 1024)) }
        val encoded = StrokeCodec.encode(pts)
        assertTrue(encoded.length <= 8192)
        assertTrue(StrokeCodec.decode(encoded).size >= 2)
    }

    @Test
    fun quantize_roundsAndClamps() {
        assertEquals(0, StrokeCodec.quantize(0f, 100f))
        assertEquals(1023, StrokeCodec.quantize(100f, 100f))
        assertEquals(1023, StrokeCodec.quantize(500f, 100f))
        assertEquals(0, StrokeCodec.quantize(-5f, 100f))
        assertEquals(0, StrokeCodec.quantize(50f, 0f))
        assertEquals(512, StrokeCodec.quantize(50f, 100f)) // 511.5 rounds up
    }

    @Test
    fun simplify_outAndBack_measuresDistanceToSegment() {
        val pts = listOf(QPoint(0, 0), QPoint(1023, 0), QPoint(1, 0))
        assertEquals(pts, StrokeCodec.simplify(pts, 2.0))
    }

    @Test
    fun simplify_keepsEndsAndShortInputs() {
        val two = listOf(QPoint(0, 0), QPoint(5, 5))
        assertEquals(two, StrokeCodec.simplify(two, 2.0))
        val bent = listOf(QPoint(0, 0), QPoint(50, 40), QPoint(100, 0))
        assertEquals(bent, StrokeCodec.simplify(bent, 2.0))
        assertEquals(listOf(QPoint(0, 0), QPoint(100, 0)), StrokeCodec.simplify(bent, 100.0))
    }
}
