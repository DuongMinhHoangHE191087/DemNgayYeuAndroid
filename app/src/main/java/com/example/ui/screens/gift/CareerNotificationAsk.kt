package com.example.ui.screens.gift

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.example.shared.dossier.PartnerDossier

/**
 * What to call right after a dossier is saved: on Android 13+ it asks for the notification permission, but only when the
 * saved job and region will really create a reminder and the permission is not granted yet. The reminders are armed
 * whatever the answer (the callback is empty on purpose); the permission only lets Android show them.
 * Call it from the screen itself, not from the sheet, so the launcher outlives the sheet that closes on save.
 */
@Composable
internal fun rememberAskNotificationAfterSave(): (PartnerDossier) -> Unit {
  val context = LocalContext.current
  // Same guard as MainActivity: a composition without an activity (a preview, a plain host) has no registry to launch from.
  val launcher = if (LocalActivityResultRegistryOwner.current != null) {
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
  } else {
    null
  }
  return { saved ->
    // The explicit SDK check keeps lint's InlinedApi quiet about POST_NOTIFICATIONS (API 33) on this minSdk 24 app.
    if (launcher != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      shouldAskNotificationPermission(
        sdkInt = Build.VERSION.SDK_INT,
        granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
        occupation = saved.occupation,
        region = saved.occasionRegion,
      )
    ) {
      com.example.ads.AppOpenGuard.beforeExternalFlow()
      launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }
}
