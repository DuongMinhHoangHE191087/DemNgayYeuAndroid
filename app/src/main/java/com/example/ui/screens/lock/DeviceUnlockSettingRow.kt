package com.example.ui.screens.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.ui.theme.MinTouchBox
import com.example.ui.theme.Primary

/** Settings switch for [DeviceUnlockPrefs]; hidden when the phone has no fingerprint, face or screen lock. */
@Composable
fun DeviceUnlockSettingRow(isEnglish: Boolean) {
  val context = LocalContext.current
  if (!canAuthenticateWithDevice(context)) return
  var enabled by remember { mutableStateOf(DeviceUnlockPrefs.isEnabled(context)) }
  Row(
    modifier = Modifier.fillMaxWidth().heightIn(min = MinTouchBox),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      text = if (isEnglish) "Unlock with fingerprint or face" else "Mở khóa bằng vân tay / khuôn mặt",
      style = MaterialTheme.typography.bodyMedium,
      modifier = Modifier.weight(1f)
    )
    Switch(
      checked = enabled,
      onCheckedChange = { enabled = it; DeviceUnlockPrefs.setEnabled(context, it) },
      colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Primary),
      modifier = Modifier.testTag("switch_device_unlock")
    )
  }
}
