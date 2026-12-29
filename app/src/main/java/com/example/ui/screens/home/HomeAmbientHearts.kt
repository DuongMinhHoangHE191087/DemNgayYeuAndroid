@file:Suppress("FunctionName")
package com.example.ui.screens.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalReduceMotion
import kotlin.math.sin

private val HEART_COLORS = listOf(
  Color(0xFFFFB6C1).copy(alpha = 0.40f),
  Color(0xFFFFC0CB).copy(alpha = 0.35f),
  Color(0xFFFFD1DC).copy(alpha = 0.42f),
  Color(0xFFF8BBD0).copy(alpha = 0.38f),
  Color(0xFFE1BEE7).copy(alpha = 0.30f),
  Color(0xFFFFE4E1).copy(alpha = 0.45f),
)

private val HEART_PARTICLES = listOf(
  0.10f to 0.15f,
  0.24f to 0.65f,
  0.38f to 0.05f,
  0.52f to 0.85f,
  0.68f to 0.40f,
  0.82f to 0.70f,
  0.92f to 0.25f,
  0.30f to 0.45f,
  0.60f to 0.20f,
)

/**
 * Gentle romantic ambient floating hearts drifting across the home dashboard background.
 * Reads animation progress strictly inside DrawScope for zero per-frame recomposition.
 */
@Composable
fun AmbientFloatingHeartsCanvasContent(modifier: Modifier = Modifier) {
  val infiniteTransition = rememberInfiniteTransition(label = "ambient_hearts")
  val progressState: State<Float> = infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 7000, easing = LinearEasing),
      repeatMode = RepeatMode.Restart
    ),
    label = "drift_progress"
  )
  val reusablePath = remember { Path() }

  Canvas(modifier = modifier) {
    val progress = progressState.value
    for (index in HEART_PARTICLES.indices) {
      val (xFrac, offsetFrac) = HEART_PARTICLES[index]
      val localProg = (progress + offsetFrac) % 1f
      val y = size.height * (1f - localProg)
      val sway = sin((localProg * 3.5 * Math.PI) + index).toFloat() * 18.dp.toPx()
      val x = size.width * xFrac + sway
      val heartSize = (14 + (index % 4) * 4).dp.toPx()
      drawHeartPath(
        path = reusablePath,
        cx = x,
        cy = y,
        size = heartSize,
        color = HEART_COLORS[index % HEART_COLORS.size],
      )
    }
  }
}

private fun DrawScope.drawHeartPath(
  path: Path,
  cx: Float,
  cy: Float,
  size: Float,
  color: Color,
) {
  val half = size / 2f
  val topCurveHeight = size * 0.35f
  path.reset()
  path.moveTo(cx, cy + half * 0.8f)
  path.cubicTo(
    cx - half, cy,
    cx - half, cy - topCurveHeight,
    cx, cy - topCurveHeight * 0.35f,
  )
  path.cubicTo(
    cx + half, cy - topCurveHeight,
    cx + half, cy,
    cx, cy + half * 0.8f,
  )
  path.close()
  drawPath(path = path, color = color)
}

private val SNOW_FLAKES = listOf(
  0.08f to 0.12f,
  0.19f to 0.48f,
  0.29f to 0.82f,
  0.41f to 0.24f,
  0.53f to 0.62f,
  0.64f to 0.14f,
  0.74f to 0.75f,
  0.86f to 0.36f,
  0.94f to 0.68f,
  0.15f to 0.90f,
  0.47f to 0.44f,
  0.79f to 0.08f,
)

/**
 * Reduce-motion-safe subtle snowfall & champagne-gold sparkle overlay for Cozy Christmas mode.
 * Draws static serene snow glints when reduce-motion is active, and zero-recomposition drift otherwise.
 */
@Composable
fun AmbientChristmasSnowCanvas(modifier: Modifier = Modifier) {
  val reduceMotion = LocalReduceMotion.current
  val progressState: State<Float> = if (reduceMotion) {
    remember { androidx.compose.runtime.mutableFloatStateOf(0.25f) }
  } else {
    val infiniteTransition = rememberInfiniteTransition(label = "christmas_snow")
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 10_000, easing = LinearEasing),
        repeatMode = RepeatMode.Restart
      ),
      label = "snow_drift"
    )
  }

  Canvas(modifier = modifier) {
    val progress = progressState.value
    for (index in SNOW_FLAKES.indices) {
      val (xFrac, offsetFrac) = SNOW_FLAKES[index]
      val localProg = if (reduceMotion) offsetFrac else (progress + offsetFrac) % 1f
      val y = size.height * localProg
      val sway = if (reduceMotion) 0f else sin((localProg * 3.0 * Math.PI) + index).toFloat() * 14.dp.toPx()
      val x = size.width * xFrac + sway
      val radius = (2.5f + (index % 3) * 1.4f).dp.toPx()
      val isGoldSpark = index % 4 == 0
      val color = if (isGoldSpark) {
        Color(0xFFE6C260).copy(alpha = 0.55f)
      } else {
        Color.White.copy(alpha = 0.65f)
      }
      drawCircle(color = color, radius = radius, center = Offset(x, y))
    }
  }
}
