package com.example.data.dossier

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AccountDataVault
import com.example.data.db.AppDatabase
import com.example.data.db.InLoveDao
import com.example.data.model.AnniversaryDateEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CareerDayRowsTest {

  private lateinit var db: AppDatabase
  private lateinit var dao: InLoveDao

  @Before
  fun setUp() {
    val context: Context = ApplicationProvider.getApplicationContext()
    context.getSharedPreferences("inlove_account_scope", Context.MODE_PRIVATE).edit()
      .putString("scope", AccountDataVault.scopeOf("alice@x.com")).commit()
    db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    dao = db.inLoveDao()
  }

  @After
  fun tearDown() {
    db.close()
  }

  private fun sync(
    occupation: String,
    region: String = "VN",
    nickname: String = "Em",
    isEnglish: Boolean = false,
    epoch: () -> Long = { 1L },
  ) = runBlocking {
    CareerDayRows.sync(dao, occupation, region, nickname, isEnglish, 2026, 1L, epoch)
  }

  private fun careerRows(): List<AnniversaryDateEntity> =
    runBlocking { dao.getAnniversaryDatesList() }.filter { it.type == "CAREER" }

  @Test
  fun firstInsertNurseVn() {
    val r = sync("nurse")
    val rows = careerRows()
    assertEquals(2, rows.size)
    assertTrue(r.changed)
    assertTrue(r.removedIds.isEmpty())
    rows.forEach {
      assertEquals(1, it.reminderDaysBefore)
      assertTrue(it.isAnnual)
      assertTrue(it.notificationEnabled)
      assertFalse(it.pendingSync)
      assertTrue(it.syncId.isNotBlank())
      assertTrue(it.description.startsWith("career:nurse_"))
    }
    val vn = rows.first { it.description == "career:nurse_27_02" }
    assertEquals("27/02/2026", vn.dateText)
    assertEquals("🩺 Ngày Thầy thuốc Việt Nam - Em", vn.title)
  }

  @Test
  fun blankNicknameOmitsSuffix() {
    sync("journalist", nickname = "")
    assertEquals("📰 Ngày Báo chí Cách mạng Việt Nam", careerRows().single().title)
  }

  @Test
  fun teacherIntlToVnAddsOnly() {
    sync("teacher", region = "INTL")
    assertEquals(1, careerRows().size)
    val r = sync("teacher", region = "VN")
    assertEquals(2, careerRows().size)
    assertTrue(r.changed)
    assertTrue(r.removedIds.isEmpty())
  }

  @Test
  fun languageSwitchChangesTitlesOnlyAndKeepsMute() {
    sync("nurse")
    val muted = careerRows().first()
    runBlocking { dao.updateAnniversaryDate(muted.copy(notificationEnabled = false)) }
    val r = sync("nurse", isEnglish = true)
    assertTrue(r.changed)
    assertTrue(r.removedIds.isEmpty())
    val rows = careerRows()
    assertEquals(2, rows.size)
    assertTrue(rows.all { it.title.endsWith(" - Em") })
    assertTrue(rows.any { it.title.contains("International Nurses Day") })
    assertFalse(rows.first { it.id == muted.id }.notificationEnabled)
  }

  @Test
  fun muteCommittedBetweenReadAndTitleWriteSurvives() {
    sync("nurse")
    // The hook runs on the epoch check just before each title write: it commits a calendar mute after sync read the rows.
    val r = sync("nurse", nickname = "Anh", epoch = {
      runBlocking {
        careerRows().forEach { dao.updateAnniversaryDate(it.copy(notificationEnabled = false)) }
      }
      1L
    })
    assertTrue(r.changed)
    val rows = careerRows()
    assertEquals(2, rows.size)
    assertTrue(rows.all { it.title.endsWith(" - Anh") })
    assertTrue(rows.none { it.notificationEnabled })
  }

  @Test
  fun sameInputsAgainWritesNothing() {
    sync("nurse")
    val before = careerRows()
    val r = sync("nurse")
    assertFalse(r.changed)
    assertTrue(r.removedIds.isEmpty())
    assertEquals(before, careerRows())
  }

  @Test
  fun journalistReplacesNurse() {
    sync("nurse")
    val oldIds = careerRows().map { it.id }.toSet()
    val r = sync("journalist")
    assertTrue(r.changed)
    assertEquals(oldIds, r.removedIds.toSet())
    assertEquals(listOf("career:journalist_21_06"), careerRows().map { it.description })
  }

  @Test
  fun blankOccupationRemovesAll() {
    sync("nurse")
    val r = sync("")
    assertTrue(r.changed)
    assertEquals(2, r.removedIds.size)
    assertTrue(careerRows().isEmpty())
  }

  @Test
  fun neverCreatesOutboxRows() {
    sync("nurse")
    sync("nurse", isEnglish = true)
    sync("journalist")
    sync("")
    assertTrue(runBlocking { dao.getPendingOutboxEntries(100) }.isEmpty())
  }

  @Test
  fun nonCareerRowsUntouched() {
    val loveId = runBlocking {
      dao.insertAnniversaryDate(AnniversaryDateEntity(title = "Love", dateText = "01/01/2024", description = "career:fake"))
    }
    val custom = runBlocking {
      dao.insertAnniversaryDate(AnniversaryDateEntity(title = "Custom", dateText = "02/02/2024", type = "CUSTOM"))
    }
    sync("nurse")
    sync("")
    val ids = runBlocking { dao.getAnniversaryDatesList() }.map { it.id }
    assertTrue(loveId in ids)
    assertTrue(custom in ids)
  }

  @Test
  fun epochChangeStopsInsertsAfterFirstWrite() {
    var calls = 0
    val r = sync("nurse", epoch = { if (++calls >= 2) 2L else 1L })
    assertEquals(1, careerRows().size)
    assertTrue(r.changed)
    assertTrue(r.removedIds.isEmpty())
  }

  @Test
  fun epochChangeReportsOnlyCommittedDeletes() {
    sync("nurse")
    var calls = 0
    // call 1 = insert journalist, call 2 = first delete, call 3 = second delete (blocked)
    val r = sync("journalist", epoch = { if (++calls >= 3) 2L else 1L })
    assertTrue(r.changed)
    assertEquals(1, r.removedIds.size)
    val live = careerRows().map { it.description }
    assertEquals(2, live.size)
    assertTrue("career:journalist_21_06" in live)
  }

  @Test
  fun epochUnchangedBehavesLikeNoFence() {
    var calls = 0
    val r = sync("nurse", epoch = { calls++; 1L })
    assertEquals(2, careerRows().size)
    assertTrue(r.changed)
    assertTrue(calls >= 2)
  }

  @Test
  fun aDuplicateRowOfAWantedKeyIsDroppedAndTheOldestKept() {
    sync("journalist")
    val first = careerRows().single()
    runBlocking { dao.updateAnniversaryDate(first.copy(notificationEnabled = false)) }
    // Two writers racing on one key would leave a second row; the sync must heal it and keep the oldest (it may carry a mute).
    val extraId = runBlocking { dao.insertAnniversaryDate(first.copy(id = 0, syncId = "dup", notificationEnabled = true)) }

    val r = sync("journalist")

    assertTrue(r.changed)
    assertEquals(listOf(extraId), r.removedIds)
    assertEquals(listOf(first.id), careerRows().map { it.id })
    assertFalse(careerRows().single().notificationEnabled)
  }

  @Test
  fun nurseVnToIntlDropsOnlyTheVietnameseDay() {
    sync("nurse")
    val r = sync("nurse", region = "INTL")
    assertTrue(r.changed)
    assertEquals(1, r.removedIds.size)
    assertEquals(listOf("career:nurse_12_05"), careerRows().map { it.description })
  }
}
