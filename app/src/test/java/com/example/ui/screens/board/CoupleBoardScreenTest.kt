package com.example.ui.screens.board

// T24: the couple-board editor. A view model on the in-memory fake repository, no Firebase.
// The Home card test uses a real InLoveViewModel on an in-memory Room database (a guest = not paired).
import android.app.Application
import android.os.Looper
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.board.FakeCoupleBoardRepository
import com.example.data.db.AppDatabase
import com.example.data.model.OnlineRelationshipEntity
import com.example.data.model.OnlineUserEntity
import com.example.data.repository.OnlineCoupleRepository
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.CoupleBoardViewModel
import com.example.ui.viewmodel.InLoveViewModel
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [34])
class CoupleBoardScreenTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val viewModelStore = ViewModelStore()
  private var db: AppDatabase? = null

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<Application>()
    db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    injectDatabase(db)
  }

  @After
  fun tearDown() {
    viewModelStore.clear()
    injectDatabase(null)
    db?.close()
  }

  private fun injectDatabase(value: AppDatabase?) {
    val field = AppDatabase::class.java.getDeclaredField("INSTANCE")
    field.isAccessible = true
    field.set(null, value)
  }

  private fun boardVm() = CoupleBoardViewModel(FakeCoupleBoardRepository(), "rel1", "me", MutableStateFlow(false))

  @Test
  fun `screen shows title and a disabled send`() {
    val vm = boardVm()
    composeTestRule.setContent {
      MyApplicationTheme { CoupleBoardScreen(vm, isPro = false, en = true, onClose = {}, onProLocked = {}) }
    }

    composeTestRule.onNodeWithText("Couple Board").assertExists()
    composeTestRule.onNodeWithText("Send").assertIsNotEnabled()
    composeTestRule.onNodeWithText("The board is empty. Leave your partner a note!").assertExists()
  }

  @Test
  fun `locked brush asks for Pro and keeps the pen`() {
    val vm = boardVm()
    var locked = 0
    composeTestRule.setContent {
      MyApplicationTheme { CoupleBoardScreen(vm, isPro = false, en = true, onClose = {}, onProLocked = { locked++ }) }
    }

    composeTestRule.onNodeWithText("Neon").performScrollTo().performClick()

    assertEquals(1, locked)
    assertEquals("pen", vm.state.value.brush)
  }

  @Test
  fun `a free brush needs no Pro`() {
    val vm = boardVm()
    var locked = 0
    composeTestRule.setContent {
      MyApplicationTheme { CoupleBoardScreen(vm, isPro = false, en = true, onClose = {}, onProLocked = { locked++ }) }
    }

    composeTestRule.onNodeWithText("Ink").performScrollTo().performClick()

    assertEquals(0, locked)
  }

  @Test
  fun `home card is hidden when not paired`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = ViewModelProvider(viewModelStore, ViewModelProvider.AndroidViewModelFactory.getInstance(app))[InLoveViewModel::class.java]
    composeTestRule.setContent {
      MyApplicationTheme { HomeCoupleBoardCard(vm, onOpen = {}) }
    }
    shadowOf(Looper.getMainLooper()).idle()

    composeTestRule.onAllNodesWithText("Open board").assertCountEquals(0)
    composeTestRule.onAllNodesWithText("Mở bảng đen").assertCountEquals(0)
  }

  @Test
  fun `identity needs a real uid and a relationship`() {
    val me = OnlineUserEntity(uid = "u1", coupleCode = "C1")
    val rel = OnlineRelationshipEntity(relationshipId = "r1", user1 = "u1", user2 = "u2", startDate = 0L)

    assertEquals("u1" to "r1", boardIdentity(me, rel))
    assertNull(boardIdentity(me, null))
    assertNull(boardIdentity(me.copy(uid = OnlineCoupleRepository.GUEST_UID), rel))
    assertNull(boardIdentity(me.copy(uid = ""), rel))
  }
}
