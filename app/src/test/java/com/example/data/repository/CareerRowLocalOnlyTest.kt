package com.example.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AppDatabase
import com.example.data.dossier.CAREER_TYPE
import com.example.data.model.AnniversaryDateEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** CAREER rows are derived from the local dossier, so editing them must never reach sync_outbox. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CareerRowLocalOnlyTest {

  private lateinit var db: AppDatabase
  private lateinit var repo: InLoveRepository

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
      .allowMainThreadQueries().build()
    repo = InLoveRepository(db.inLoveDao(), context)
  }

  @After
  fun tearDown() {
    db.close()
  }

  // Inserted through the DAO so the seed itself leaves no outbox entry.
  private suspend fun seed(type: String): AnniversaryDateEntity {
    val item = AnniversaryDateEntity(
      title = "row-$type", dateText = "01/06/2026", type = type, createdAt = 1L, syncId = "sync-$type"
    )
    val id = db.inLoveDao().insertAnniversaryDate(item)
    return item.copy(id = id)
  }

  private suspend fun outboxSize() = db.inLoveDao().getPendingOutboxEntries().size
  private suspend fun live() = db.inLoveDao().getAllAnniversaryDates().first()

  @Test
  fun careerToggleNotification_updatesRow_butQueuesNothing() = runBlocking {
    val row = seed(CAREER_TYPE)
    repo.toggleAnniversaryNotification(row)

    assert(live().single().notificationEnabled != row.notificationEnabled) { "toggle must persist locally" }
    assert(outboxSize() == 0) { "CAREER row must not be queued for sync" }
  }

  @Test
  fun careerDelete_softDeletesRow_butQueuesNothing() = runBlocking {
    val row = seed(CAREER_TYPE)
    repo.deleteAnniversaryDate(row.id)

    assert(live().isEmpty()) { "deleted CAREER row must be hidden locally" }
    assert(outboxSize() == 0) { "CAREER delete must not queue a tombstone" }
  }

  @Test
  fun loveToggleAndDelete_stillQueueOutbox() = runBlocking {
    val row = seed("LOVE")
    repo.toggleAnniversaryNotification(row)
    assert(outboxSize() == 1) { "LOVE update must queue one entry" }

    repo.deleteAnniversaryDate(row.id)
    val queued = db.inLoveDao().getPendingOutboxEntries()
    assert(queued.size == 1) { "LOVE delete must replace the queued UPSERT, not add a second entry" }
    assert(queued.single().operation == "DELETE") { "the surviving entry must be the tombstone" }
  }
}
