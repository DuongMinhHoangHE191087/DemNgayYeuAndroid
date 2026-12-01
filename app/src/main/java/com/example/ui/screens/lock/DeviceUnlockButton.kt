package com.example.ui.screens.lock

import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.ui.components.SecondaryButton
import com.example.ui.theme.MinTouchBox
import com.example.ui.util.findActivity
import com.example.ui.viewmodel.InLoveViewModel
import kotlinx.coroutines.launch

/**
 * "Unlock with fingerprint or face" for the PIN lock screen. Renders nothing unless the user opted in
 * (Settings) and the phone can authenticate; asks once automatically when the screen opens.
 */
@Composable
fun DeviceUnlockButton(isEnglish: Boolean, viewModel: InLoveViewModel) {
  val context = LocalContext.current
  val activity = context.findActivity() as? FragmentActivity ?: return
  val offer = remember { shouldOfferDeviceUnlock(DeviceUnlockPrefs.isEnabled(context), canAuthenticateWithDevice(context)) }
  if (!offer) return
  val scope = rememberCoroutineScope()
  val prompt: () -> Unit = remember(activity) {
    val info = BiometricPrompt.PromptInfo.Builder()
      .setTitle(if (isEnglish) "Unlock InLove" else "Mở khóa InLove")
      .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
      .build()
    val callback = object : BiometricPrompt.AuthenticationCallback() {
      override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
        scope.launch { viewModel.authRepo.unlockWithDeviceAuth() }
      }
    }
    val biometric = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback)
    val show: () -> Unit = { biometric.authenticate(info) }
    show
  }
  LaunchedEffect(Unit) { prompt() }
  SecondaryButton(
    text = if (isEnglish) "Unlock with fingerprint or face" else "Mở khóa bằng vân tay / khuôn mặt",
    onClick = prompt,
    modifier = Modifier.fillMaxWidth().heightIn(min = MinTouchBox),
    testTag = "btn_pin_use_device"
  )
}
