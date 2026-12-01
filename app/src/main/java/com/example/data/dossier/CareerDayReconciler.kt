package com.example.data.dossier

import android.content.Context
import android.util.Log
import com.example.alarm.AlarmNotificationScheduler
import com.example.alarm.plan.ReminderKey
import com.example.alarm.plan.ReminderScheduler
import com.example.data.db.AccountDataVault
import com.example.data.db.InLoveDao
import com.example.shared.dossier.PartnerDossier
import com.example.ui.util.AppLanguage
import java.util.Calendar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Keeps the CAREER anniversary rows of the ACTIVE account in step with its dossier (occupation, region, nickname)
 * and the app language. One collector per account epoch; a scope switch drains it before the rows are swapped (R11).
 *
 * Lock order: the vault mutex -> [lock] -> AlarmNotificationScheduler.rescheduleLock (drain runs inside the vault's beforeSwitch).
 * Nothing here takes the vault mutex, and nothing under rescheduleLock takes [lock] or the vault mutex.
 * [lock] is held for a whole unit of work, so [drain] and [requestResyncIfCurrent] wait for an in-flight write.
 */
class CareerDayReconciler(
  private val scope: CoroutineScope,
  private val dao: InLoveDao,
  private val scheduler: ReminderScheduler,
  private val store: PartnerDossierRepository,
  private val language: StateFlow<AppLanguage>,
  private val currentScope: () -> String,
  private val currentEpoch: () -> Long = { AccountDataVault.epoch.get() },
  private val transitionStamp: () -> Long = { AccountDataVault.transitionStamp() },
) {
  private val lock = Mutex()
  private var collector: Job? = null
  private var boundEpoch = Long.MIN_VALUE

  /** Binds a collector to [epoch]. False when [epoch] is already stale or a scope switch is running. */
  suspend fun start(epoch: Long): Boolean = lock.withLock {
    if (currentEpoch() != epoch || transitionStamp() == -1L) return@withLock false
    if (collector?.isActive == true && boundEpoch == epoch) return@withLock true
    collector?.cancel()
    boundEpoch = epoch
    collector = scope.launch { follow(epoch) }
    true
  }

  /**
   * Stops the collector bound to an epoch below [belowEpoch] and returns once no unit of it is running or can start.
   * A collector bound to a newer epoch (started by a switch that overtook the caller) is left alone.
   * Also waits out a unit of ANOTHER reconciler (activity replacement) that already passed its epoch check inside the
   * gate: its write then lands before the caller's row swap, and every later unit sees the new epoch and stops.
   */
  suspend fun drain(belowEpoch: Long = Long.MAX_VALUE) {
    val job = lock.withLock { if (boundEpoch < belowEpoch) collector?.also { it.cancel() } else null }
    job?.join()
    AlarmNotificationScheduler.rescheduleLock.withLock { } // round-3 MAJOR: taken with [lock] released, so no cycle
  }

  /** Runs [request] (non-blocking) only while [epoch] is current and no scope switch is running. */
  suspend fun requestResyncIfCurrent(epoch: Long, request: () -> Unit) = lock.withLock {
    if (currentEpoch() == epoch && transitionStamp() != -1L) request()
  }

  private suspend fun follow(epoch: Long) {
    // Nothing is read or deleted before the dossier is loaded. A failed load stops the follower: the store's initial dossier
    // is blank, and collecting it would read "no occupation" and delete the saved rows. The next scope switch restarts it.
    try {
      store.loadCurrentScope()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "career rows not synced; the dossier could not be loaded", e)
      return
    }
    combine(store.dossier, language) { d, l -> d to l }.collect { (d, l) ->
      // A failed write (disk full, DB closed) must not end the follower: this scope has no exception handler, so the
      // exception would crash the app and the next dossier change would find nobody listening.
      try {
        unit(epoch, d, l)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w(TAG, "career rows not synced; will retry on the next change", e)
      }
    }
  }

  private suspend fun unit(epoch: Long, d: PartnerDossier, lang: AppLanguage) = lock.withLock {
    currentCoroutineContext().ensureActive() // Mutex.lock can succeed on its fast path for a cancelled caller
    if (boundEpoch != epoch || currentEpoch() != epoch || transitionStamp() == -1L) return@withLock
    if (norm(d.scopeId) != norm(currentScope())) return@withLock // stale emission of another account's dossier
    withContext(NonCancellable) { // a started write is finished and its alarms cancelled even if the collector is cancelled
      // Under the gate: a resync that already read a removed row finishes first; one that starts later sees it deleted.
      val r = AlarmNotificationScheduler.rescheduleLock.withLock {
        val result = CareerDayRows.sync(
          dao, d.occupation, d.occasionRegion, d.nickname, lang == AppLanguage.EN,
          Calendar.getInstance().get(Calendar.YEAR), epoch, currentEpoch
        )
        if (result.removedIds.isNotEmpty()) scheduler.cancel(result.removedIds.flatMap { keysFor(it) })
        result
      }
      if (r.changed) scheduler.requestResync()
    }
  }

  companion object {
    private const val TAG = "CareerDayReconciler"

    fun keysFor(id: Long): List<ReminderKey> = listOf(ReminderKey.Advance(id), ReminderKey.DayOf(id))

    private fun norm(s: String) = s.trim().ifBlank { AccountDataVault.GUEST }

    /** The account scope in force now (same prefs the vault writes). */
    fun activeScope(context: Context): String =
      context.applicationContext.getSharedPreferences("inlove_account_scope", Context.MODE_PRIVATE)
        .getString("scope", null) ?: AccountDataVault.GUEST
  }
}
