@file:Suppress("FunctionName")

package com.example.ui.screens.board

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.di.BoardServiceLocator
import com.example.shared.board.BoardExpiry
import com.example.ui.designsystem.InLoveSurfaceCard
import com.example.ui.theme.CardBorder
import com.example.ui.theme.Primary
import com.example.ui.theme.TextDarkPlum
import com.example.ui.theme.TextSubtlePlum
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
  if (boardIdentity(user, rel) == null) return
  val s = remember(lang) { BoardStrings(lang == AppLanguage.EN) }
  val ctx = LocalContext.current
  val relId = rel?.relationshipId.orEmpty()
  val uid = user.uid

  val previewBitmap by produceState<Bitmap?>(initialValue = null, relId, uid) {
    value = withContext(Dispatchers.IO) {
      runCatching {
        val cached = BoardServiceLocator.widgetCache(ctx).read() ?: return@runCatching null
        val now = System.currentTimeMillis()
        if (BoardExpiry.visible(cached.board, now).elements.isEmpty()) return@runCatching null
        BoardBitmapRenderer.create(ctx).render(cached.board, now, 220)
      }.getOrNull()
    }
  }

  InLoveSurfaceCard {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(s.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextDarkPlum)
        Text(s.expiryNote, fontSize = 13.sp, color = TextSubtlePlum)
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = Color(0xFFFFF0F5),
          modifier = Modifier.padding(top = 4.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Filled.Widgets,
              contentDescription = null,
              tint = Primary,
              modifier = Modifier.size(14.dp),
            )
            Text(s.widgetSyncHint, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = TextSubtlePlum)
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
            .clip(RoundedCornerShape(14.dp))
            .border(1.5.dp, CardBorder, RoundedCornerShape(14.dp)),
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Button(
      onClick = onOpen,
      colors = ButtonDefaults.buttonColors(containerColor = Primary, contentColor = Color.White),
      shape = RoundedCornerShape(24.dp),
      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
      Text(s.openBoard, fontWeight = FontWeight.SemiBold)
    }
  }
}
