package com.example.ui.screens.lock

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.core.content.edit

/** Opt-in flag for unlocking the PIN screen with the phone's own lock (fingerprint, face or screen lock). */
object DeviceUnlockPrefs {
  private const val FILE = "device_unlock"
  private const val KEY = "enabled"

  fun isEnabled(context: Context): Boolean =
    context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY, false)

  fun setEnabled(context: Context, enabled: Boolean) {
    context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit { putBoolean(KEY, enabled) } // apply() by default
  }
}

fun shouldOfferDeviceUnlock(enabled: Boolean, canAuthenticate: Boolean): Boolean = enabled && canAuthenticate

/** True when the phone has a fingerprint, face or screen lock set up. */
fun canAuthenticateWithDevice(context: Context): Boolean =
  BiometricManager.from(context).canAuthenticate(BIOMETRIC_WEAK or DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS
