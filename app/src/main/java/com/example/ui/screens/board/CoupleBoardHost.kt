@file:Suppress("FunctionName")

package com.example.ui.screens.board

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel as boardViewModel
import com.example.data.model.OnlineRelationshipEntity
import com.example.data.model.OnlineUserEntity
import com.example.data.repository.OnlineCoupleRepository
import com.example.di.AppServiceLocator
import com.example.di.BoardServiceLocator
import com.example.shared.monetization.SacredZone
import com.example.ui.components.AppDialog
import com.example.ui.designsystem.InLoveColors
import com.example.ui.designsystem.InLoveSpacing
import com.example.ui.theme.TextDarkPlum
import com.example.ui.util.AppLanguage
import com.example.ui.viewmodel.CoupleBoardViewModel
import com.example.ui.viewmodel.InLoveViewModel

/** The signed-in uid and active relationship id, or null when the board cannot be used. */
internal fun boardIdentity(user: OnlineUserEntity, rel: OnlineRelationshipEntity?): Pair<String, String>? =
  if (user.uid.isBlank() || user.uid == OnlineCoupleRepository.GUEST_UID || rel == null) null else user.uid to rel.relationshipId

/** Full-screen couple-board dialog (same AppDialog pattern as the pairing screen). Shown ads-free (sacred zone). */
@Composable
fun CoupleBoardHost(viewModel: InLoveViewModel, onDismiss: () -> Unit) {
  val user by viewModel.currentOnlineUser.collectAsState()
  val rel by viewModel.activeRelationship.collectAsState()
  val isVip by viewModel.isVip.collectAsState()
  val lang by viewModel.appLanguage.collectAsState()
  val ctx = LocalContext.current
  val repo = remember(ctx) { BoardServiceLocator.repository(ctx) }
  val id = boardIdentity(user, rel)
  val s = remember(lang) { BoardStrings(lang == AppLanguage.EN) }

  DisposableEffect(Unit) {
    AppServiceLocator.adsManager.enterSacredZone(SacredZone.COUPLE_BOARD)
    onDispose { AppServiceLocator.adsManager.exitSacredZone(SacredZone.COUPLE_BOARD) }
  }

  AppDialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true),
  ) {
    Surface(Modifier.fillMaxSize(), color = InLoveColors.ScreenSurface) {
      if (id == null || repo == null) {
        Column(
          Modifier.fillMaxSize().padding(InLoveSpacing.Xl),
          verticalArrangement = Arrangement.spacedBy(InLoveSpacing.Md, Alignment.CenterVertically),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(s.notPaired, color = TextDarkPlum)
          Button(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(s.close) }
        }
      } else {
        val (uid, relId) = id
        // The VM is scoped to this dialog: closing it clears the store, which stops the live board listener.
        // ponytail: an unsent draft is lost on close; move the store up if drafts must survive.
        val owner = remember(relId, uid) {
          object : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() }
        }
        DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
        val board = boardViewModel<CoupleBoardViewModel>(viewModelStoreOwner = owner, key = "board_${relId}_$uid") {
          CoupleBoardViewModel(repo, relId, uid, viewModel.isVip)
        }
        CoupleBoardScreen(
          vm = board,
          isPro = isVip,
          en = lang == AppLanguage.EN,
          onClose = onDismiss,
          onProLocked = { viewModel.setVipDialogVisible(true) },
        )
      }
    }
  }
}
