@file:Suppress("FunctionName")
package com.example.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.SecondaryButton
import com.example.ui.designsystem.InLoveRadii
import com.example.ui.theme.CardBorder
import com.example.ui.theme.MinTouchBox
import com.example.ui.theme.TextDarkPlum
import com.example.update.UpdateNoticeViewModel

/** Notify-only "new version" card: opens the Play Store page, never starts an in-app update. */
@Composable
fun UpdateNoticeCard(
  isEnglish: Boolean,
  vm: UpdateNoticeViewModel,
  launch: (String) -> Boolean,
) {
  val visible by vm.visible.collectAsState()
  if (!visible) return
  val packageName = LocalContext.current.packageName

  Spacer(modifier = Modifier.height(16.dp))
  Card(
    shape = RoundedCornerShape(InLoveRadii.Card),
    colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.98f)),
    border = BorderStroke(1.dp, CardBorder),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("update_notice_card")
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Text(
        text = if (isEnglish) {
          "A new version of InLove: Kỷ Niệm Đôi is out. Update to get the latest version."
        } else {
          "Đã có bản mới của InLove: Kỷ Niệm Đôi. Cập nhật để dùng bản mới nhất."
        },
        fontSize = 14.sp,
        color = TextDarkPlum,
        lineHeight = 20.sp
      )
      Spacer(modifier = Modifier.height(12.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        PrimaryGradientButton(
          text = if (isEnglish) "Update" else "Cập nhật",
          onClick = {
            if (!launch("market://details?id=$packageName")) {
              launch("https://play.google.com/store/apps/details?id=$packageName")
            }
          },
          modifier = Modifier
            .weight(1f)
            .heightIn(min = MinTouchBox),
          testTag = "update_notice_open"
        )
        SecondaryButton(
          text = if (isEnglish) "Close" else "Đóng",
          onClick = vm::close,
          modifier = Modifier
            .weight(1f)
            .heightIn(min = MinTouchBox),
          testTag = "update_notice_close"
        )
      }
    }
  }
}
