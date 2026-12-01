package com.example.ui.screens

import android.Manifest
import android.app.Application
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.settleRescheduleGate
import com.example.data.db.AppDatabase
import com.example.ui.testing.NoNetworkImagesRule
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.util.AppLanguage
import com.example.ui.viewmodel.InLoveViewModel
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Saving the partner dossier from the real GiftScreen: a job that has a reminder day asks Android for the notification
// permission (Android 13+); a save without a job stays silent. The reminders are armed either way, so only the ask is checked here.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [34])
class GiftDossierNotificationAskTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  @get:Rule val noNetwork = NoNetworkImagesRule()

  private val app get() = ApplicationProvider.getApplicationContext<Application>()
  private lateinit var db: AppDatabase
  private val viewModelStore = ViewModelStore()

  @Before
  fun setUp() {
    db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).allowMainThreadQueries().build()
    injectDatabase(db)
    // Not granted yet, whatever the default of this Robolectric version is.
    shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
  }

  @After
  fun tearDown() {
    viewModelStore.clear() // cancels viewModelScope BEFORE the database is closed
    // The ViewModel's career follower may still be inside the process-wide reschedule gate; its write needs the main looper, which Robolectric
    // drops between tests. Pump it until the gate frees (BEFORE the database closes) and fail this test if it never does.
    val settled = settleRescheduleGate()
    injectDatabase(null)
    db.close()
    check(settled) { "rescheduleLock still held after the test: a career row write never finished" }
  }

  // InLoveViewModel reaches Room through AppDatabase.getDatabase(context); setting the INSTANCE field is how it gets the in-memory test database.
  private fun injectDatabase(value: AppDatabase?) {
    val field = AppDatabase::class.java.getDeclaredField("INSTANCE")
    field.isAccessible = true
    field.set(null, value)
  }

  private fun showDossierSheet(): InLoveViewModel {
    // A factory of its own on purpose: AndroidViewModelFactory.getInstance() keeps the FIRST Application of the JVM, so a later test would
    // get the Application, and with it the AppServiceLocator state (the dossier the earlier test saved), of an earlier test.
    val viewModel = ViewModelProvider(viewModelStore, ViewModelProvider.AndroidViewModelFactory(app))[InLoveViewModel::class.java]
    // Precondition of both tests: a dossier that was never saved has no job.
    assertEquals("", viewModel.partnerDossier.value.occupation)
    viewModel.setLanguage(AppLanguage.VI)
    composeTestRule.setContent { MyApplicationTheme { GiftScreen(viewModel) } }
    viewModel.openPartnerDossierSheet()
    return viewModel
  }

  // The ViewModel closes the sheet once the save is through: proves the click really saved, so "no ask" is not just "nothing happened".
  private fun awaitSaved(viewModel: InLoveViewModel) {
    composeTestRule.waitUntil(15_000) {
      shadowOf(Looper.getMainLooper()).idle()
      !viewModel.showPartnerDossierSheet.value
    }
  }

  private fun requestedPermissions(): List<String> =
    shadowOf(composeTestRule.activity).lastRequestedPermission?.requestedPermissions?.toList().orEmpty()

  @Test
  fun savingAJobThatHasADayAsksForTheNotificationPermission() {
    val viewModel = showDossierSheet()

    composeTestRule.onNodeWithTag("dossier_occupation_teacher").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("btn_save_partner_dossier").performClick()
    awaitSaved(viewModel)

    assertEquals(listOf(Manifest.permission.POST_NOTIFICATIONS), requestedPermissions())
  }

  @Test
  fun savingWithoutAJobDoesNotAsk() {
    val viewModel = showDossierSheet()

    composeTestRule.onNodeWithTag("btn_save_partner_dossier").performClick()
    awaitSaved(viewModel)

    assertEquals(emptyList<String>(), requestedPermissions())
  }
}
