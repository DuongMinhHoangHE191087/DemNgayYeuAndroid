@file:Suppress("FunctionName")
package com.example.ui.screens.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.pressClickable
import com.example.ui.designsystem.InLoveBorders
import com.example.ui.designsystem.InLoveColors
import com.example.ui.theme.InLoveFonts
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.LocalSeasonalTheme
import com.example.ui.theme.TextDarkPlum
import com.example.ui.theme.TextSubtlePlum
import kotlin.math.cos
import kotlin.math.sin

/**
 * Large circular Days-in-Love counter with zero-recomposition DrawScope aura sweep.
 */
@Composable
fun HomeDaysCounterHero(
  loveDays: Int,
  loveTitle: String,
  daysInLoveLabel: String,
  isEnglish: Boolean,
  counterBoxSize: Dp,
  counterSurfaceSize: Dp,
  daysTitleFontSize: TextUnit,
  daysCountFontSize: TextUnit,
  daysCountLineHeight: TextUnit,
  daysInLoveLabelSize: TextUnit,
  onCounterClick: () -> Unit,
  onEditTitleClick: () -> Unit,
  christmasFrameEnabled: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val seasonal = LocalSeasonalTheme.current
  val reduceMotion = LocalReduceMotion.current
  val showFestiveFrame = seasonal.isCozyChristmas && christmasFrameEnabled
  val counterAuraAngle: State<Float> = if (reduceMotion) {
    androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
  } else {
    val infiniteTransition = rememberInfiniteTransition(label = "counter_aura")
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(
        animation = tween(12000, easing = LinearEasing),
        repeatMode = RepeatMode.Restart
      ),
      label = "counter_aura_angle"
    )
  }
  val animatedLoveDays: State<Int> = animateIntAsState(
    targetValue = loveDays,
    animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
    label = "animated_love_days"
  )

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .size(counterBoxSize)
      .clip(CircleShape)
      .pressClickable(onClick = onCounterClick)
      .testTag("love_circle_days_counter")
  ) {
    // Read animated angle inside Canvas DrawScope to avoid per-frame recompositions.
    Canvas(modifier = Modifier.fillMaxSize()) {
      val strokeWidth = 5.dp.toPx()
      val ringRadius = size.minDimension / 2 - strokeWidth / 2
      drawCircle(
        color = if (showFestiveFrame) seasonal.pineAccent.copy(alpha = 0.25f) else Color(0xFFFFE4EE).copy(alpha = 0.85f),
        radius = ringRadius,
        style = Stroke(width = strokeWidth)
      )
      drawArc(
        brush = Brush.sweepGradient(
          if (showFestiveFrame) {
            listOf(
              seasonal.pineAccent,
              seasonal.goldAccent,
              seasonal.accentPrimary,
              seasonal.goldAccent,
              seasonal.pineAccent,
            )
          } else {
            listOf(
              Color(0xFFFFB6C1),
              Color(0xFFFF4081),
              Color(0xFFFF80AB),
              Color(0xFFF48FB1),
              Color(0xFFFFB6C1)
            )
          }
        ),
        startAngle = counterAuraAngle.value,
        sweepAngle = 280f,
        useCenter = false,
        style = Stroke(width = strokeWidth + 2.dp.toPx(), cap = StrokeCap.Round)
      )
      if (showFestiveFrame) {
        // Subtle pine needles & champagne gold berry glints spaced evenly around the hero ring
        val cx = size.width / 2f
        val cy = size.height / 2f
        for (i in 0 until 8) {
          val rad = (i * 45.0) * Math.PI / 180.0
          val px = cx + (ringRadius - 1.dp.toPx()) * cos(rad).toFloat()
          val py = cy + (ringRadius - 1.dp.toPx()) * sin(rad).toFloat()
          drawCircle(
            color = if (i % 2 == 0) seasonal.goldAccent else seasonal.accentPrimary,
            radius = if (i % 2 == 0) 3.5.dp.toPx() else 2.8.dp.toPx(),
            center = Offset(px, py),
          )
        }
      }
    }

    Surface(
      shape = CircleShape,
      color = if (showFestiveFrame) seasonal.goldSubtleBg else Color.White.copy(alpha = 0.98f),
      shadowElevation = 8.dp,
      border = BorderStroke(
        width = if (showFestiveFrame) 1.5.dp else InLoveBorders.Hairline,
        color = if (showFestiveFrame) seasonal.frameBorderColor else InLoveColors.BorderRose,
      ),
      modifier = Modifier.size(counterSurfaceSize)
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxSize()
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier
            .widthIn(max = counterSurfaceSize - 24.dp)
            .clip(RoundedCornerShape(8.dp))
            .pressClickable(onClick = onEditTitleClick)
            .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
          Text(
            text = loveTitle,
            fontFamily = InLoveFonts.DisplaySerif,
            fontSize = daysTitleFontSize,
            fontWeight = FontWeight.Bold,
            color = InLoveColors.RoseHighlight,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
          )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Text(
          text = "${animatedLoveDays.value}",
          style = TextStyle(
            fontFamily = InLoveFonts.DisplaySerif,
            fontSize = daysCountFontSize,
            lineHeight = daysCountLineHeight,
            letterSpacing = (-1.2).sp,
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum",
            color = TextDarkPlum,
          )
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
          text = daysInLoveLabel,
          fontSize = daysInLoveLabelSize,
          fontWeight = FontWeight.SemiBold,
          color = TextSubtlePlum
        )
      }
    }
  }
}
