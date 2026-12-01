package com.example.ui.screens.lock

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DeviceUnlockTest {
  @Test
  fun offersOnlyWhenEnabledAndDeviceCanAuthenticate() {
    assertTrue(shouldOfferDeviceUnlock(enabled = true, canAuthenticate = true))
    assertFalse(shouldOfferDeviceUnlock(enabled = true, canAuthenticate = false))
    assertFalse(shouldOfferDeviceUnlock(enabled = false, canAuthenticate = true))
    assertFalse(shouldOfferDeviceUnlock(enabled = false, canAuthenticate = false))
  }

  @Test
  fun prefsDefaultOffAndRoundTrip() {
    val context: Context = ApplicationProvider.getApplicationContext()
    context.getSharedPreferences("device_unlock", Context.MODE_PRIVATE).edit().clear().commit()
    assertFalse(DeviceUnlockPrefs.isEnabled(context))
    DeviceUnlockPrefs.setEnabled(context, true)
    assertTrue(DeviceUnlockPrefs.isEnabled(context))
    DeviceUnlockPrefs.setEnabled(context, false)
    assertEquals(false, DeviceUnlockPrefs.isEnabled(context))
  }
}
