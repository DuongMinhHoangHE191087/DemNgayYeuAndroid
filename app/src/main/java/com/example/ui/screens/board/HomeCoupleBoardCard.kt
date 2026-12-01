@file:Suppress("FunctionName")

package com.example.ui.screens.board

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.designsystem.InLoveSurfaceCard
import com.example.ui.theme.TextDarkPlum
import com.example.ui.theme.TextSubtlePlum
import com.example.ui.util.AppLanguage
import com.example.ui.viewmodel.InLoveViewModel

/** Home entry to the couple board. Draws nothing unless the user is signed in online and paired. */
@Composable
fun HomeCoupleBoardCard(viewModel: InLoveViewModel, onOpen: () -> Unit) {
  val user by viewModel.currentOnlineUser.collectAsState()
  val rel by viewModel.activeRelationship.collectAsState()
  val lang by viewModel.appLanguage.collectAsState()
  if (boardIdentity(user, rel) == null) return
  val s = remember(lang) { BoardStrings(lang == AppLanguage.EN) }
  // ponytail: no live thumbnail; add when asked.
  InLoveSurfaceCard {
    Text(s.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextDarkPlum)
    Text(s.expiryNote, fontSize = 13.sp, color = TextSubtlePlum)
    Button(onClick = onOpen, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(s.openBoard) }
  }
}
