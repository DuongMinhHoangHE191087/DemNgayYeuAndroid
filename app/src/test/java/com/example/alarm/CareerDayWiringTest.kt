package com.example.alarm

import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.os.Looper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.plan.ReminderKey
import com.example.alarm.plan.ReminderScheduler
import com.example.alarm.plan.fakes.FakeReminderScheduler
import com.example.data.db.AccountDataVault
import com.example.data.db.AppDatabase
import com.example.data.db.InLoveDao
import com.example.data.dossier.CAREER_TYPE
import com.example.data.dossier.CareerDayReconciler
import com.example.data.dossier.CareerDayRows
import com.example.data.dossier.LocalJsonPartnerDossierRepository
import com.example.data.dossier.PartnerDossierRepository
import com.example.data.model.AnniversaryDateEntity
import com.example.data.model.CoupleProfileEntity
import com.example.di.AppServiceLocator
import com.example.shared.dossier.PartnerDossier
import com.example.ui.util.AppLanguage
import com.example.ui.util.LocaleManager
import com.example.ui.viewmodel.InLoveViewModel
import java.io.File
import java.nio.file.Files
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.locks.LockSupport
import kotlin.concurrent.thread
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

// T5b: the CAREER-row reconciler, its lock/epoch discipline and its ViewModel wiring.
// The vault hooks below mirror the ones InLoveViewModel passes to AccountDataVault (same calls, same order).
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CareerDayWiringTest {

  private lateinit var context: Context
  private lateinit var db: AppDatabase
  private lateinit var dir: File
  private lateinit var store: LocalJsonPartnerDossierRepository
  private lateinit var reconciler: CareerDayReconciler
  private val originalZone: TimeZone = TimeZone.getDefault()
  private val stores = mutableListOf<ViewModelStore>()
  private val rscope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private val language = MutableStateFlow(AppLanguage.VI)
  private val rec = Rec()

  private class Rec(val inner: FakeReminderScheduler = FakeReminderScheduler()) : ReminderScheduler by inner {
    val events: MutableList<String> = Collections.synchronizedList(mutableListOf())
    val cancelLog: MutableList<ReminderKey> = Collections.synchronizedList(mutableListOf())
    val resyncs get() = events.count { it == "resync" }

    override fun requestResync() {
      events += "resync"
      inner.requestResync()
    }

    override fun cancel(keys: List<ReminderKey>) {
      if (keys.isNotEmpty()) { cancelLog.addAll(keys); events += "cancel" }
      inner.cancel(keys)
    }
  }

  private class Gate {
    val entered = CompletableDeferred<Unit>()
    val release = CompletableDeferred<Unit>()
  }

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    setScope(AccountDataVault.GUEST)
    TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
    ShadowAlarmManager.setCanScheduleExactAlarms(true)
    db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    injectDatabase(db)
    dir = Files.createTempDirectory("career-dossier").toFile()
    store = LocalJsonPartnerDossierRepository(dossierDir = dir, activeScopeProvider = { activeScope() })
    reconciler = newReconciler()
    AlarmNotificationScheduler.nowMillis = { NOW }
    // A test class that ran earlier in this JVM may have left the process-wide gate held (see tearDown). Name that here, with the looper pumped,
    // instead of letting the first test that needs the gate time out 30 s later.
    check(settleRescheduleGate()) { "rescheduleLock was already held when the test started: an earlier test class leaked it" }
  }

  @After
  fun tearDown() {
    rscope.cancel()
    stores.forEach { it.clear() }
    // A reconciler unit runs under NonCancellable, so it can still be inside the process-wide gate here. A ViewModel's unit resumes on the
    // main looper, which Robolectric drops between tests: the unit then never finishes and the static gate stays held, freezing every later
    // test in this JVM. Pump the looper until the gate frees, BEFORE the database closes, and fail the test that left it held.
    val settled = settleRescheduleGate()
    AlarmNotificationScheduler.nowMillis = { System.currentTimeMillis() }
    injectDatabase(null)
    TimeZone.setDefault(originalZone)
    db.close()
    dir.deleteRecursively()
    check(settled) { "rescheduleLock still held after the test: a career row write never finished" }
  }

  private fun injectDatabase(value: AppDatabase?) {
    val field = AppDatabase::class.java.getDeclaredField("INSTANCE")
    field.isAccessible = true
    field.set(null, value)
  }

  private val dao get() = db.inLoveDao()

  private fun setScope(scope: String) {
    context.getSharedPreferences("inlove_account_scope", Context.MODE_PRIVATE).edit().putString("scope", scope).commit()
  }

  private fun activeScope() = CareerDayReconciler.activeScope(context)

  private fun newReconciler(d: InLoveDao = db.inLoveDao(), repo: PartnerDossierRepository = store) =
    CareerDayReconciler(rscope, d, rec, repo, language, { activeScope() })

  private fun epoch() = AccountDataVault.epoch.get()

  private fun startNow() = runBlocking { assertTrue("start must be accepted", reconciler.start(epoch())) }

  private fun save(occupation: String, extra: (PartnerDossier) -> PartnerDossier = { it }) = runBlocking {
    store.updateDossier { extra(it.copy(occupation = occupation)) }
    Unit
  }

  // Writes [scope]'s dossier file through a second repository, so the main store's flow is untouched.
  private fun seedDossier(scope: String, occupation: String) = runBlocking {
    LocalJsonPartnerDossierRepository(dossierDir = dir, activeScopeProvider = { scope })
      .updateDossier { it.copy(occupation = occupation) }
    Unit
  }

  private fun rows() = runBlocking { dao.getAnniversaryDatesList() }.filter { it.type == CAREER_TYPE }

  private fun keysOf(ids: List<Long>) = ids.flatMap { CareerDayReconciler.keysFor(it) }

  private fun await(what: String, condition: () -> Boolean) {
    // 30 s, not 10 s: the first Robolectric test of the class pays the cold start (measured 10.05 s once).
    val deadline = System.nanoTime() + 30_000_000_000L
    while (true) {
      shadowOf(Looper.getMainLooper()).idle()
      if (condition()) return
      if (System.nanoTime() > deadline) fail("timed out waiting for $what")
      LockSupport.parkNanos(5_000_000L)
    }
  }

  // ponytail: a fixed quiet period for "nothing happens" assertions; replace with a reconciler idle signal if it flakes.
  private fun settle() = Thread.sleep(300)

  private fun atSec(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int): Long =
    Calendar.getInstance().apply { clear(); set(year, month - 1, day, hour, minute, second) }.timeInMillis

  private val NOW get() = atSec(2026, 10, 9, 8, 0, 0)

  private fun mute(row: AnniversaryDateEntity) = runBlocking { dao.updateAnniversaryDate(row.copy(notificationEnabled = false)) }

  private fun pausingInsertDao(real: InLoveDao, gate: Gate): InLoveDao = object : InLoveDao by real {
    private var first = true

    override suspend fun insertAnniversaryDate(item: AnniversaryDateEntity): Long {
      if (first) {
        first = false
        gate.entered.complete(Unit)
        gate.release.await() // after the unit's epoch check, before the real write
      }
      return real.insertAnniversaryDate(item)
    }
  }

  // The first insert fails like a full disk or a locked database would; every later one works.
  private fun throwOnceInsertDao(real: InLoveDao): InLoveDao = object : InLoveDao by real {
    private var first = true

    override suspend fun insertAnniversaryDate(item: AnniversaryDateEntity): Long {
      if (first) {
        first = false
        throw java.io.IOException("disk full")
      }
      return real.insertAnniversaryDate(item)
    }
  }

  // ---- vault hooks mirroring InLoveViewModel ----

  private val afterAdoptHook: suspend (Long, Long) -> Unit = { _, after ->
    reconciler.drain(belowEpoch = after)
    reconciler.start(after)
    reconciler.requestResyncIfCurrent(after) { rec.requestResync() }
  }

  private fun newVault(inBeforeSwitch: suspend () -> Unit = {}) = AccountDataVault(
    context, db,
    beforeSwitch = {
      reconciler.drain()
      inBeforeSwitch()
    },
    afterSwitch = {
      rec.requestResync()
      store.loadCurrentScope()
      reconciler.start(epoch())
    },
    afterAdopt = afterAdoptHook
  )

  // ---- 1-3: save, switch occupation, unchanged save ----

  @Test
  fun savingNurseCreatesCareerRowsAndRequestsOneResync() {
    startNow()

    save("nurse")

    await("two nurse rows") { rows().size == 2 }
    settle()
    assertEquals(setOf("career:nurse_27_02", "career:nurse_12_05"), rows().map { it.description }.toSet())
    assertTrue(rows().all { it.notificationEnabled && it.reminderDaysBefore == 1 && !it.pendingSync })
    assertEquals(1, rec.resyncs)
  }

  @Test
  fun switchingToJournalistCancelsTheOldRowsKeys() {
    startNow()
    save("nurse")
    await("two nurse rows") { rows().size == 2 }
    val oldIds = rows().map { it.id }.sorted()

    save("journalist")

    await("journalist row only") { rows().map { it.description } == listOf("career:journalist_21_06") }
    await("cancel of the old keys") { rec.cancelLog.size == 4 }
    assertEquals(keysOf(oldIds).toSet(), rec.cancelLog.toSet())
  }

  @Test
  fun anUnchangedSaveRequestsNothing() {
    startNow()
    save("nurse")
    await("two nurse rows") { rows().size == 2 }
    settle()
    val before = rec.events.toList()

    save("nurse") { it.copy(freeformLikes = "tea") }
    settle()

    assertEquals(before, rec.events.toList())
  }

  // ---- 4-5b: readiness and the drain ----

  @Test
  fun coldStartDeletesNothingBeforeTheDossierLoadsAndKeepsMutedRows() {
    seedDossier(AccountDataVault.GUEST, "nurse")
    runBlocking { CareerDayRows.sync(dao, "nurse", "VN", "", false, 2026, 1L) { 1L } }
    val ids = rows().map { it.id }.sorted()
    mute(rows().first())
    val mutedId = rows().first { !it.notificationEnabled }.id
    val gate = CompletableDeferred<Unit>()
    val delayed = object : PartnerDossierRepository by store {
      override suspend fun loadCurrentScope(): PartnerDossier {
        gate.await()
        return store.loadCurrentScope()
      }
    }
    reconciler = newReconciler(repo = delayed)

    startNow()
    settle()
    assertEquals("nothing may be deleted before the load", ids, rows().map { it.id }.sorted())

    gate.complete(Unit)
    settle()

    assertEquals(ids, rows().map { it.id }.sorted())
    assertFalse(rows().single { it.id == mutedId }.notificationEnabled)
    assertEquals(emptyList<ReminderKey>(), rec.cancelLog.toList())
  }

  @Test
  fun drainStopsAUnitThatWaitsForTheLoadAndItWritesNothingAfterwards() {
    seedDossier(AccountDataVault.GUEST, "nurse")
    val gate = CompletableDeferred<Unit>()
    val delayed = object : PartnerDossierRepository by store {
      override suspend fun loadCurrentScope(): PartnerDossier {
        gate.await()
        return store.loadCurrentScope()
      }
    }
    reconciler = newReconciler(repo = delayed)
    startNow()

    runBlocking { withTimeout(30_000) { reconciler.drain() } } // bounded: a hold on the gate must fail this test, not freeze the build
    gate.complete(Unit)
    settle()

    assertEquals(emptyList<AnniversaryDateEntity>(), rows())
    assertEquals(0, rec.resyncs)
  }

  // Test 5b. Mutation check: remove withContext(NonCancellable) from the reconciler unit -> this test must fail.
  @Test
  fun drainWaitsForAnInFlightWriteAndCancellationCannotAbortIt() {
    val gate = Gate()
    reconciler = newReconciler(d = pausingInsertDao(dao, gate))
    startNow()
    save("nurse")
    try {
      runBlocking { withTimeout(30_000) { gate.entered.await() } }

      val drained = CoroutineScope(Dispatchers.Default).async { reconciler.drain() }
      settle()
      assertFalse("drain must wait for the in-flight unit", drained.isCompleted)
      rscope.coroutineContext.job.cancelChildren() // cancel the collector directly
      settle()
      assertEquals("the held write has not committed", 0, rows().size)

      gate.release.complete(Unit)
      runBlocking { withTimeout(30_000) { drained.await() } }
    } finally {
      gate.release.complete(Unit) // also on failure, so the process-wide gate is never left held
    }

    assertEquals("the write commits and the unit finishes despite the cancellation", 2, rows().size)
    assertEquals(1, rec.resyncs)
  }

  // ---- 6-7: accounts ----

  @Test
  fun accountBGetsItsOwnRowsWhenItsFieldsMatchAccountA() {
    setScope("acct:a")
    seedDossier("acct:a", "nurse")
    seedDossier("acct:b", "nurse")
    val vault = newVault()
    startNow()
    await("A rows") { rows().size == 2 }
    mute(rows().first())

    runBlocking { vault.switchTo("acct:b") }

    await("B rows") { rows().size == 2 && rows().all { it.notificationEnabled } }
    assertEquals(setOf("career:nurse_27_02", "career:nurse_12_05"), rows().map { it.description }.toSet())
    assertEquals(2, runBlocking { dao.getAnniversaryDatesList() }.size)
  }

  @Test
  fun eachAccountKeepsItsOwnRowsAndMuteAcrossASwitchAndBack() {
    setScope("acct:a")
    seedDossier("acct:a", "nurse")
    seedDossier("acct:b", "journalist")
    val vault = newVault()
    startNow()
    await("A rows") { rows().size == 2 }
    mute(rows().single { it.description == "career:nurse_12_05" })

    runBlocking { vault.switchTo("acct:b") }
    await("B rows") { rows().map { it.description } == listOf("career:journalist_21_06") }

    runBlocking { vault.switchTo("acct:a") }
    await("A rows back") { rows().size == 2 }
    settle()

    assertEquals(setOf("career:nurse_27_02", "career:nurse_12_05"), rows().map { it.description }.toSet())
    assertFalse(rows().single { it.description == "career:nurse_12_05" }.notificationEnabled)
    assertTrue(rows().single { it.description == "career:nurse_27_02" }.notificationEnabled)
  }

  // ---- 8: real alarms ----

  // Mutation check: set reminderDaysBefore back to 3 in CareerDayRows -> this test must fail.
  @Test
  fun aCareerRowArmsAlarmsAtNineTheDayBeforeAndOnTheDay() {
    runBlocking { CareerDayRows.sync(dao, "teacher", "VN", "", false, 2026, 1L) { 1L } }
    val id = rows().single { it.description == "career:teacher_20_11" }.id

    runBlocking { AlarmNotificationScheduler.scheduleAllAnniversariesFromDb(context, dao) }

    val advance = (100000 + id * 10 + 1).toInt()
    val dayOf = (100000 + id * 10 + 2).toInt()
    val alarms = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms
      .map { shadowOf(it.operation).requestCode to it.triggerAtTime }
      .filter { it.first == advance || it.first == dayOf }
      .sortedBy { it.first }
    assertEquals(
      listOf(advance to atSec(2026, 11, 19, 9, 0, 0), dayOf to atSec(2026, 11, 20, 9, 0, 0)),
      alarms
    )
  }

  // ---- 9: adoption ----

  @Test
  fun adoptionDrainsTheGuestCollectorAndTheNewEpochReconcilesFromTheCopiedOccupation() {
    val vault = newVault()
    startNow()
    save("nurse")
    await("guest rows") { rows().size == 2 }
    mute(rows().first())
    val before = rows().associate { it.id to it.notificationEnabled }

    runBlocking { store.adoptWithGuestDossier("acct:new", { vault.currentScope == "acct:new" }) { vault.adoptCurrentInto("acct:new") } }
    settle()

    assertEquals("rows and mute flags are kept", before, rows().associate { it.id to it.notificationEnabled })
    save("journalist")
    await("the new epoch reconciles") { rows().map { it.description } == listOf("career:journalist_21_06") }
  }

  @Test
  fun adoptionWaitsForAnInFlightGuestUnitBeforeStartingTheNewCollector() {
    val gate = Gate()
    reconciler = newReconciler(d = pausingInsertDao(dao, gate))
    val vault = newVault()
    startNow()
    save("nurse")
    runBlocking { gate.entered.await() }

    val adopting = CoroutineScope(Dispatchers.Default).async {
      store.adoptWithGuestDossier("acct:new", { vault.currentScope == "acct:new" }) { vault.adoptCurrentInto("acct:new") }
    }
    settle()
    assertFalse("afterAdopt's drain must not return while the guest unit is held", adopting.isCompleted)

    gate.release.complete(Unit)
    runBlocking { adopting.await() }

    await("the new epoch completes the rows") { rows().size == 2 }
  }

  // ---- 10: stale emission ----

  @Test
  fun aStaleEmissionOfAnotherAccountsDossierChangesNothing() {
    setScope("acct:b")
    seedDossier("acct:b", "journalist")
    startNow()
    await("B row") { rows().size == 1 }
    val rowId = rows().single().id
    settle()
    val events = rec.events.toList()

    runBlocking { store.save(PartnerDossier(scopeId = "acct:a", occupation = "nurse")) }
    settle()

    assertEquals(listOf(rowId), rows().map { it.id })
    assertEquals(events, rec.events.toList())
  }

  // ---- 11: cancellation after the soft-delete commit. Mutation check: remove withContext(NonCancellable) -> must fail. ----

  @Test
  fun cancellationAfterTheSoftDeleteCommitStillCancelsTheRemovedKeys() {
    var armed = false
    val real = dao
    val cancelling = object : InLoveDao by real {
      override suspend fun softDeleteAnniversaryDateById(id: Long, deletedAt: Long) {
        real.softDeleteAnniversaryDateById(id, deletedAt) // commit
        if (armed) {
          rscope.coroutineContext.job.cancelChildren() // cancel the collector
          yield()
        }
      }
    }
    reconciler = newReconciler(d = cancelling)
    startNow()
    save("nurse")
    await("two nurse rows") { rows().size == 2 }
    val ids = rows().map { it.id }.sorted()
    armed = true

    save("other")

    await("the removed keys reach the scheduler") { rec.cancelLog.toSet() == keysOf(ids).toSet() }
    assertEquals(0, rows().size)
  }

  // ---- 12: adoption handoff race ----

  @Test
  fun aStaleAdoptionCallbackNeverReplacesTheCollectorOfANewerSwitch() {
    setScope("acct:a")
    val vault = newVault()
    startNow()
    val e = epoch()
    runBlocking { vault.switchTo("acct:x") } // epoch moves on and its afterSwitch starts the collector
    assertTrue(epoch() > e + 1)

    runBlocking { afterAdoptHook(e, e + 1) }

    assertFalse("a stale epoch is refused", runBlocking { reconciler.start(e + 1) })
    val resyncsBefore = rec.resyncs
    save("nurse")
    await("rows from the surviving collector") { rows().size == 2 }
    settle()
    assertEquals("reconciled exactly once", resyncsBefore + 1, rec.resyncs)
  }

  // ---- 12b: stale resync during a switch ----

  @Test
  fun aStaleAdoptionCallbackDuringASwitchRequestsNoResync() {
    setScope("acct:a")
    val paused = CompletableDeferred<Unit>()
    val release = CompletableDeferred<Unit>()
    val vault = newVault { paused.complete(Unit); release.await() }
    startNow()
    val e0 = epoch()
    val switching = CoroutineScope(Dispatchers.Default).async { vault.switchTo("acct:y") }
    runBlocking { paused.await() } // epoch is e0 + 1 and the transition stamp is -1

    runBlocking {
      afterAdoptHook(e0 - 1, e0) // older epoch
      afterAdoptHook(e0, e0 + 1) // current epoch, but a switch is running
      assertFalse(reconciler.start(e0 + 1))
    }
    assertEquals("no resync from the stale callbacks", 0, rec.resyncs)

    release.complete(Unit)
    runBlocking { switching.await() }
    assertEquals("only the switch's own afterSwitch requests one", 1, rec.resyncs)
  }

  // ---- 13: language ----

  @Test
  fun aLanguageOnlyChangeRetitlesRowsKeepsIdsAndMuteAndRequestsOneResync() {
    startNow()
    save("nurse")
    await("two nurse rows") { rows().size == 2 }
    mute(rows().first())
    val before = rows().associate { it.id to it.notificationEnabled }
    settle()
    val resyncsBefore = rec.resyncs
    val viTitles = rows().map { it.title }.toSet()

    language.value = AppLanguage.EN

    await("English titles") { rows().size == 2 && rows().none { it.title in viTitles } }
    settle()
    assertEquals(before, rows().associate { it.id to it.notificationEnabled })
    assertEquals(resyncsBefore + 1, rec.resyncs)
  }

  // ---- 14: key parity with the ViewModel ----

  @Test
  fun keysForEqualsTheKeysTheViewModelCancelsOnDelete() {
    LocaleManager.saveLanguage(context, AppLanguage.EN)
    val id = runBlocking {
      dao.insertAnniversaryDate(AnniversaryDateEntity(title = "career parity", dateText = "12/05/2026", type = "CUSTOM", syncId = "p1"))
    }
    val vm = newVm()
    vm.clearToast()

    vm.deleteAnniversaryDate(id)
    await("the delete toast") { vm.toastMessage.value?.contains("Date deleted.") == true }

    assertEquals(CareerDayReconciler.keysFor(id), rec.cancelLog.toList())
  }

  // ---- 15: daily path. The row keeps the creation-year dateText; the day-of notice must show this year's date ----

  @Test
  fun dailyCareerNoticeShowsTheOccurrenceYearNotTheStoredOne() {
    AlarmNotificationScheduler.nowMillis = { atSec(2026, 11, 20, 8, 0, 0) }
    val id = runBlocking {
      dao.insertAnniversaryDate(
        AnniversaryDateEntity(title = "Ngày Nhà giáo", dateText = "20/11/2025", type = CAREER_TYPE,
          description = "career:teacher_20_11", syncId = "daily1", updatedAt = NOW)
      )
    }
    runBlocking { ReminderAlarmReceiver.checkAndNotifyTodayAnniversaries(context, dao) }

    val nm = context.getSystemService(NotificationManager::class.java)
    val posted: Notification = checkNotNull(shadowOf(nm).getNotification(AlarmNotificationScheduler.dayOfAlarmId(id).toInt())) {
      "no day-of notice was posted"
    }
    val text = posted.extras.getCharSequence(Notification.EXTRA_BIG_TEXT).toString()
    assertTrue(text, "20/11/2026" in text && "20/11/2025" !in text)
  }

  // ---- 16: a removal writes nothing while the process-wide gate is held, and finishes once it is released ----

  @Test
  fun aRemovalWaitsForTheRescheduleGateBeforeItSoftDeletesOrCancels() {
    startNow()
    save("nurse")
    await("two nurse rows") { rows().size == 2 }
    settle()
    val nurseKeys = rows().map { it.description }.toSet()
    rec.cancelLog.clear()

    runBlocking { AlarmNotificationScheduler.rescheduleLock.lock() }
    try {
      save("teacher") // two VN dates (11/20 and 10/05), so the swap yields two rows
      settle()
      assertEquals("no soft delete while the gate is held", nurseKeys, rows().map { it.description }.toSet())
      assertTrue("no cancel while the gate is held", rec.cancelLog.isEmpty())
    } finally {
      AlarmNotificationScheduler.rescheduleLock.unlock()
    }

    await("the removed nurse keys are cancelled") { rec.cancelLog.size == 4 }
    await("two teacher rows") { rows().size == 2 }
    assertTrue(rows().none { it.description in nurseKeys })
  }

  // ---- 17: two reconcilers for one account (activity replacement) insert each career row once ----

  @Test
  fun twoReconcilersForOneAccountInsertEachCareerRowOnce() {
    save("nurse")
    val gate = Gate()
    val first = newReconciler(d = pausingInsertDao(dao, gate))
    val second = newReconciler()
    try {
      runBlocking { assertTrue("first start must be accepted", first.start(epoch())) }
      runBlocking { withTimeout(30_000) { gate.entered.await() } } // first holds the gate between its read and its first insert
      runBlocking { assertTrue("second start must be accepted", second.start(epoch())) }
      settle()
    } finally {
      gate.release.complete(Unit)
    }
    await("two nurse rows") { rows().size == 2 }
    settle()
    assertEquals("the second reconciler must see the first insert", 2, rows().size)
    assertEquals(2, rows().map { it.description }.toSet().size)
  }

  // ---- 18: round-3 MAJOR: a write already inside the gate in ANOTHER reconciler finishes before the switch swaps rows ----

  @Test
  fun aSwitchWaitsForAnotherReconcilersInFlightCareerWrite() {
    setScope("acct:a")
    save("nurse") // A's dossier. B has no occupation, so B never writes career rows itself.
    val gate = Gate()
    val inFlight = newReconciler(d = pausingInsertDao(dao, gate))
    val vault = newVault()
    var switching: Deferred<*>? = null
    try {
      runBlocking { assertTrue("in-flight start must be accepted", inFlight.start(epoch())) }
      // The switch starts only once A's unit is inside the gate. Starting it earlier lets the epoch flip before the unit
      // runs; the unit then drops at its epoch check, never reaches the gate, and there is nothing for the barrier to wait on.
      runBlocking { withTimeout(30_000) { gate.entered.await() } }
      val s = CoroutineScope(Dispatchers.Default).async { vault.switchTo("acct:b") }
      switching = s
      // Deterministic when the barrier exists: the switch cannot finish while the gate is held. Without it the switch
      // finishes within this window, which is the failure this test is meant to catch.
      val swappedWhileGated = runBlocking { withTimeoutOrNull(3_000) { s.await() } } != null
      assertFalse("the switch swapped rows while A's write was still inside the gate", swappedWhileGated)
    } finally {
      gate.release.complete(Unit) // also on failure, so the process-wide gate is never left held
      switching?.let { s -> runBlocking { withTimeoutOrNull(10_000) { s.await() } } }
    }
    assertTrue("the gate must be free again", settleRescheduleGate())
    assertTrue("A's in-flight career row must not reach B", rows().isEmpty())
  }

  // ---- 19: same scenario, but the TARGET account already holds the same career keys. sync() never de-duplicates, so a stray
  // write from the old account's in-flight reconciler would leave a lasting duplicate there. ----

  @Test
  fun aSwitchNeverLeavesADuplicateCareerRowInAnAccountThatAlreadyHoldsTheKey() {
    // Phase 1: B owns the two nurse rows, then they are stashed by a hook-less switch away from B.
    setScope("acct:b")
    save("nurse")
    startNow()
    await("B's two nurse rows") { rows().size == 2 }
    settle()
    val bKeys = rows().map { it.description }.toSet()
    runBlocking { withTimeout(30_000) { reconciler.drain() } }
    runBlocking { AccountDataVault(context, db).switchTo("acct:a") }
    assertTrue("B's rows are stashed, the live table is A's", rows().isEmpty())

    // Phase 2: A (empty) has an in-flight unit paused inside the gate right before its first insert; then A -> B.
    seedDossier("acct:a", "nurse")
    val gate = Gate()
    val aRepo = LocalJsonPartnerDossierRepository(dossierDir = dir, activeScopeProvider = { "acct:a" })
    val inFlight = newReconciler(d = pausingInsertDao(dao, gate), repo = aRepo)
    val vault = newVault()
    var switching: Deferred<*>? = null
    try {
      runBlocking { assertTrue("in-flight start must be accepted", inFlight.start(epoch())) }
      runBlocking { withTimeout(30_000) { gate.entered.await() } }
      val s = CoroutineScope(Dispatchers.Default).async { vault.switchTo("acct:b") }
      switching = s
      val swappedWhileGated = runBlocking { withTimeoutOrNull(3_000) { s.await() } } != null
      assertFalse("the switch swapped rows while A's write was still inside the gate", swappedWhileGated)
    } finally {
      gate.release.complete(Unit)
      switching?.let { s -> runBlocking { withTimeoutOrNull(10_000) { s.await() } } }
    }
    assertTrue("the gate must be free again", settleRescheduleGate())
    settle() // B's restarted reconciler (afterSwitch) has run; it never de-duplicates, so a stray row would stay
    assertEquals("B's rows are exactly its own, none duplicated", bKeys, rows().map { it.description }.toSet())
    assertEquals("no key may appear twice in B", bKeys.size, rows().size)
  }

  // ---- 20-22: the REAL ViewModel's vault hooks (tests 12/12b run a mirror of them). Each test fails when one hook call is deleted:
  // 20 the post-switch follower restart, 21 the post-adoption follower restart, 22 the pre-switch drain. ----

  private fun newVm(): InLoveViewModel {
    val vmStore = ViewModelStore().also { stores += it }
    val factory = object : ViewModelProvider.Factory {
      @Suppress("UNCHECKED_CAST")
      override fun <T : ViewModel> create(modelClass: Class<T>): T = InLoveViewModel(context as Application, rec) as T
    }
    return ViewModelProvider(vmStore, factory)[InLoveViewModel::class.java]
  }

  // The vault is private inside AuthRepository; this is the ViewModel's own instance, the one carrying the real hooks.
  private fun vaultOf(vm: InLoveViewModel): AccountDataVault {
    val field = vm.authRepo.javaClass.getDeclaredField("vault")
    field.isAccessible = true
    return field.get(vm.authRepo) as AccountDataVault
  }

  private fun saveInVm(occupation: String) {
    runWhilePumping { AppServiceLocator.partnerDossierRepository.updateDossier { it.copy(occupation = occupation) } }
  }

  // A guest ViewModel whose own follower has already written the two nurse rows, so it is provably running and bound to the
  // pre-switch epoch. A late-pumped init start can therefore not mask a deleted restart call.
  private fun guestVmVault(): AccountDataVault {
    LocaleManager.saveLanguage(context, AppLanguage.VI)
    val vm = newVm()
    runWhilePumping { vm.authRepo.restoreJob.join() } // a late session restore could flip the stored scope under the test
    saveInVm("nurse")
    await("the ViewModel's follower writes the guest's two nurse rows") { rows().size == 2 }
    return vaultOf(vm)
  }

  @Test
  fun theViewModelRestartsItsFollowerAfterAnAccountSwitch() {
    val vault = guestVmVault()

    runWhilePumping { vault.switchTo("acct:b") }
    saveInVm("journalist")

    await("the restarted follower writes acct:b's journalist row") { rows().map { it.description } == listOf("career:journalist_21_06") }
    assertTrue("the gate must be free again", settleRescheduleGate())
  }

  @Test
  fun theViewModelRestartsItsFollowerAfterAnAdoption() {
    val vault = guestVmVault()

    runWhilePumping { vault.adoptCurrentInto("acct:b") }
    saveInVm("journalist")

    await("the restarted follower drops the nurse rows and writes the journalist row") { rows().map { it.description } == listOf("career:journalist_21_06") }
    assertTrue("the gate must be free again", settleRescheduleGate())
  }

  @Test
  fun theViewModelsSwitchWaitsForTheRescheduleGateBeforeSwappingRows() {
    val vault = guestVmVault()
    val gate = AlarmNotificationScheduler.rescheduleLock
    var failure: Throwable? = null
    var switching: Thread? = null
    var finishedWhileGated = false
    runWhilePumping { gate.lock() } // a Mutex is not owner-bound, so this thread may release it below
    try {
      val t = thread { try { runBlocking { vault.switchTo("acct:b") } } catch (e: Throwable) { failure = e } }
      switching = t
      // The drain barrier parks the switch while the gate is held. Without the drain, or without its barrier, it finishes in this window.
      finishedWhileGated = pumpWhileAlive(t, 3_000)
    } finally {
      gate.unlock() // also on failure, so the process-wide gate is never left held
      switching?.let {
        check(pumpWhileAlive(it, 10_000)) { "the switch never finished after the gate was released" }
        it.join()
      }
    }
    failure?.let { throw it }
    assertFalse("the switch finished while the reschedule gate was held", finishedWhileGated)
    assertTrue("the gate must be free again", settleRescheduleGate())
  }

  // 23: the adoption hook's last call, requestResyncIfCurrent (tests 12/12b only mirror it). AuthRepository copies the guest dossier to
  // the new account before it adopts, so this test does the same: the restarted follower then finds the occupation already reconciled
  // and changes nothing, and a resync after the baseline can only come from that hook line. Without the copy the follower reads a
  // blank dossier, deletes the rows and raises a resync itself, which would hide a deleted hook line.
  @Test
  fun theViewModelRequestsAResyncAfterAnAdoption() {
    val vault = guestVmVault()
    val repo = AppServiceLocator.partnerDossierRepository as LocalJsonPartnerDossierRepository
    assertTrue("the guest dossier must be copied to acct:b", runWhilePumping { repo.copyGuestDossierIfMissing("acct:b") })
    assertTrue("the gate must be free before the baseline", settleRescheduleGate())
    val before = rec.resyncs

    runWhilePumping { vault.adoptCurrentInto("acct:b") }

    assertTrue("an adoption must request a resync", rec.resyncs > before)
    assertTrue("the gate must be free again", settleRescheduleGate())
  }

  // 24: a failing write (full disk, locked database) must not end the follower: the next dossier save still reconciles.
  // The follower runs in the ViewModel's scope, so an uncaught exception there would also take the app down.
  @Test
  fun aFailingCareerWriteDoesNotEndTheFollower() {
    val r = newReconciler(d = throwOnceInsertDao(dao))
    runBlocking { assertTrue("start must be accepted", r.start(epoch())) }

    save("nurse") // the first insert throws
    settle()
    save("journalist") // a later emission must still be handled

    await("the follower survived and wrote the journalist row") { rows().map { it.description } == listOf("career:journalist_21_06") }
  }

  // 25: switching the region from Vietnam to abroad drops only the Vietnamese day and cancels exactly that row's two keys.
  @Test
  fun leavingVietnamDropsOnlyTheVietnameseNurseDayAndCancelsItsKeys() {
    startNow()
    save("nurse")
    await("two nurse rows") { rows().size == 2 }
    settle()
    val vnId = rows().first { it.description == "career:nurse_27_02" }.id
    rec.cancelLog.clear()

    save("nurse") { it.copy(occasionRegion = "INTL") }

    await("only the international day is left") { rows().map { it.description } == listOf("career:nurse_12_05") }
    await("the removed day's keys are cancelled") { rec.cancelLog.size == 2 }
    assertEquals(keysOf(listOf(vnId)), rec.cancelLog.toList())
  }

  // 26: a dossier that cannot be loaded (unreadable file, full disk) must not crash the ViewModel's scope and must not be read
  // as "no occupation": the follower stops, the saved rows stay and no alarm is cancelled. The store's initial dossier is blank, so a
  // follower that carried on collecting after the failure would delete the nurse rows.
  @Test
  fun aFailingDossierLoadStopsTheFollowerQuietlyAndKeepsTheRows() {
    seedDossier(AccountDataVault.GUEST, "nurse")
    runBlocking { CareerDayRows.sync(dao, "nurse", "VN", "", false, 2026, 1L) { 1L } }
    val ids = rows().map { it.id }.sorted()
    val errors = Collections.synchronizedList(mutableListOf<Throwable>())
    val ownScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, e -> errors += e })
    val failing = object : PartnerDossierRepository by store {
      override suspend fun loadCurrentScope(): PartnerDossier = throw java.io.IOException("disk full")
    }

    runBlocking { assertTrue("start must be accepted", CareerDayReconciler(ownScope, dao, rec, failing, language, { activeScope() }).start(epoch())) }
    settle()
    ownScope.cancel()

    assertEquals("an uncaught exception would take the app down", emptyList<Throwable>(), errors.toList())
    assertEquals(ids, rows().map { it.id }.sorted())
    assertEquals(emptyList<ReminderKey>(), rec.cancelLog.toList())
    assertEquals(0, rec.resyncs)
  }

  // ---- 27-28: the milestone side of the real ViewModel while the profile has no readable start date. ----

  // Ten days before the real clock: every milestone from day 30 on is still ahead, so this date arms alarms. The milestone scheduler
  // keeps its own clock, so the AlarmNotificationScheduler override in setUp does not reach it.
  private val tenDaysAgo get() = System.currentTimeMillis() - 10 * 86_400_000L

  private fun armMilestones() {
    val start = tenDaysAgo
    LoveAnniversaryMilestoneScheduler.scheduleMilestonesFromFirestore(context, start, textOf(start), "An")
  }

  private fun textOf(millis: Long) = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).format(Date(millis))

  // 300000..599999 are milestone alarms; 400001 is the couple-anniversary alarm and 500001 the daily check, which this ViewModel test never arms.
  private fun milestoneCodes(): List<Int> =
    shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms
      .map { shadowOf(it.operation).requestCode }
      .filter { it in 300000..599999 && it != 400001 && it != 500001 }
      .sorted()

  private fun dropAlarms() {
    val manager = context.getSystemService(AlarmManager::class.java)
    shadowOf(manager).scheduledAlarms.toList().forEach { it.operation?.let { op -> manager.cancel(op) } }
  }

  // REPLACE on the single profile row: the ViewModel sees the new anniversary text after the next looper pump.
  private fun saveProfileDate(text: String) = runBlocking {
    dao.insertCoupleProfile(
      CoupleProfileEntity(
        partner1Name = "An", partner1Birthday = "", partner1ProfilePicture = "",
        partner2Name = "Bình", partner2Birthday = "", partner2ProfilePicture = "",
        anniversaryDate = text,
      )
    )
  }

  // Keeps the main looper running for a fixed time, for "nothing happens" assertions on the ViewModel's collectors.
  private fun pumpQuietly(millis: Long) {
    val deadline = System.nanoTime() + millis * 1_000_000L
    while (System.nanoTime() < deadline) {
      shadowOf(Looper.getMainLooper()).idle()
      LockSupport.parkNanos(1_000_000L)
    }
  }

  // 27: while no start date is readable the milestone collector sweeps the milestone alarms once, not on every later emission, and a real
  // date still arms them and re-enables the sweep. Dropping the once-guard fails step 2; dropping its reset (flag stays set after a date) fails step 3.
  @Test
  fun aViewModelWithoutAStartDateSweepsTheMilestoneAlarmsOnlyOnce() {
    LocaleManager.saveLanguage(context, AppLanguage.VI)
    armMilestones()
    assertTrue("the setup must arm some milestone alarms", milestoneCodes().isNotEmpty())

    // Step 1: the first emission has no date ("Hôm nay") and sweeps what was armed before.
    val vm = newVm()
    runWhilePumping { vm.authRepo.restoreJob.join() }
    await("the first no-date emission sweeps the stale milestone alarms") { milestoneCodes().isEmpty() }

    // Step 2: a second no-date emission (unreadable text) must not sweep again, so the alarms armed since stay.
    armMilestones()
    saveProfileDate("abc")
    await("the unreadable text reaches the ViewModel") { vm.anniversaryDate.value == "abc" }
    pumpQuietly(500)
    assertTrue("a second no-date emission swept the milestone alarms again", milestoneCodes().isNotEmpty())

    // Step 3: a real date arms the milestones; clearing it again sweeps them (the date reset the once-guard).
    dropAlarms()
    saveProfileDate(textOf(tenDaysAgo))
    await("a real date arms the milestones") { milestoneCodes().isNotEmpty() }
    saveProfileDate("abc")
    await("clearing the date sweeps the milestones again") { milestoneCodes().isEmpty() }
  }

  // 28: the manual "sync milestones" action says plainly that there is no start date instead of "scheduled 0 notifications",
  // in both app languages; with a real date it still reports the count of what it armed.
  @Test
  fun syncingMilestonesWithoutAStartDateSaysSoAndWithOneReportsTheCount() {
    LocaleManager.saveLanguage(context, AppLanguage.EN)
    val vm = newVm()
    runWhilePumping { vm.authRepo.restoreJob.join() }
    pumpQuietly(300) // let the collectors settle on the initial "no date" state before the manual sync reads it

    vm.syncUpcomingMilestonesFromFirestore()
    assertEquals("No start date yet, so there are no milestones to remind you of.", vm.toastMessage.value)

    vm.clearToast()
    vm.setLanguage(AppLanguage.VI)
    vm.clearToast() // setLanguage shows its own "language switched" toast
    vm.syncUpcomingMilestonesFromFirestore()
    assertEquals("Chưa có ngày bắt đầu yêu nên chưa có cột mốc nào để nhắc.", vm.toastMessage.value)

    vm.clearToast()
    val dateText = textOf(tenDaysAgo) // once: two calls could straddle midnight
    saveProfileDate(dateText)
    await("the date reaches the ViewModel") { vm.anniversaryDate.value == dateText }
    vm.syncUpcomingMilestonesFromFirestore()
    val toast = vm.toastMessage.value.orEmpty()
    assertTrue("with a date the toast reports the count, got: $toast", Regex("^Đã đồng bộ và đặt [1-9]\\d* thông báo cột mốc$").matches(toast))
  }
}
