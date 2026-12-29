@file:Suppress("FunctionName")

package com.example.ui.screens.board

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.di.BoardServiceLocator
import com.example.shared.board.BoardExpiry
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.pressClickable
import com.example.ui.designsystem.InLoveBorders
import com.example.ui.designsystem.InLoveColors
import com.example.ui.designsystem.InLoveRadii
import com.example.ui.designsystem.InLoveStatusPill
import com.example.ui.designsystem.InLoveSurfaceCard
import com.example.ui.designsystem.InLoveTypography
import com.example.ui.theme.LocalSeasonalTheme
import com.example.ui.theme.MinTouchBox
import com.example.ui.util.AppLanguage
import com.example.ui.viewmodel.InLoveViewModel
import com.example.widget.BoardBitmapRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Home entry to the couple board. Draws nothing unless the user is signed in online and paired. */
@Composable
fun HomeCoupleBoardCard(viewModel: InLoveViewModel, onOpen: () -> Unit) {
  val user by viewModel.currentOnlineUser.collectAsState()
  val rel by viewModel.activeRelationship.collectAsState()
  val lang by viewModel.appLanguage.collectAsState()
  val christmasFrameEnabled by viewModel.christmasHeroFrameEnabled.collectAsState()
  val seasonal = LocalSeasonalTheme.current
  val showFestiveFrame = seasonal.isCozyChristmas && christmasFrameEnabled
  if (boardIdentity(user, rel) == null) return
  val s = remember(lang) { BoardStrings(lang == AppLanguage.EN) }
  val ctx = LocalContext.current
  val relId = rel?.relationshipId.orEmpty()
  val uid = user.uid

  val previewState by produceState<Pair<Bitmap?, Long?>>(initialValue = null to null, relId, uid) {
    value = withContext(Dispatchers.IO) {
      runCatching {
        val cached = BoardServiceLocator.widgetCache(ctx).read() ?: return@runCatching null to null
        val now = System.currentTimeMillis()
        val rem = BoardExpiry.remainingUntilEmptyMs(cached.board, now)
        if (rem == null) return@runCatching null to null
        BoardBitmapRenderer.create(ctx).render(cached.board, now, 220) to rem
      }.getOrElse { null to null }
    }
  }
  val (previewBitmap, remainingMs) = previewState

  InLoveSurfaceCard(
    borderColor = if (showFestiveFrame) seasonal.frameBorderColor else InLoveColors.BorderDelicate,
    containerColor = if (showFestiveFrame) seasonal.goldSubtleBg else androidx.compose.ui.graphics.Color.White.copy(alpha = 0.98f),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(s.title, style = InLoveTypography.SectionHeader)
        Text(s.expiryNote, style = InLoveTypography.CardBody.copy(color = InLoveColors.TextSecondary))
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
          modifier = Modifier.padding(top = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          InLoveStatusPill(
            text = s.widgetSyncHint,
            icon = Icons.Filled.Widgets,
            containerColor = if (showFestiveFrame) seasonal.pineTint else InLoveColors.RoseTint,
            contentColor = if (showFestiveFrame) seasonal.accentHighlight else InLoveColors.RoseHighlight,
            borderColor = if (showFestiveFrame) seasonal.pineAccent.copy(alpha = 0.35f) else InLoveColors.BorderRose,
          )
          if (showFestiveFrame) {
            InLoveStatusPill(
              text = if (lang == AppLanguage.EN) "Festive Pine" else "Khung Noel",
              icon = Icons.Filled.AutoAwesome,
              containerColor = seasonal.goldSubtleBg,
              contentColor = seasonal.accentPrimary,
              borderColor = seasonal.frameBorderColor,
            )
          }
          remainingMs?.let { rem ->
            InLoveStatusPill(
              text = s.countdown(rem),
              containerColor = InLoveColors.SoftBlushCard,
              contentColor = InLoveColors.TextPrimary,
              borderColor = InLoveColors.BorderDelicate,
            )
          }
        }
      }

      previewBitmap?.let { bmp ->
        Image(
          bitmap = bmp.asImageBitmap(),
          contentDescription = s.title,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(InLoveRadii.InputSoft))
            .border(InLoveBorders.Card, InLoveColors.BorderDelicate, RoundedCornerShape(InLoveRadii.InputSoft))
            .pressClickable(onClick = onOpen),
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    PrimaryGradientButton(
      text = s.openBoard,
      onClick = onOpen,
      modifier = Modifier.fillMaxWidth().heightIn(min = MinTouchBox),
    )
  }
}
