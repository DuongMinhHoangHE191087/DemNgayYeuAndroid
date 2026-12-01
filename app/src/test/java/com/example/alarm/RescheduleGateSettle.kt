package com.example.alarm

import android.os.Looper
import kotlinx.coroutines.runBlocking
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.locks.LockSupport
import kotlin.concurrent.thread

// A career-row write still in flight at test end resumes on the paused main looper and keeps the process-wide reschedule gate held for every later test. Pump the looper until the gate is free; false means it never freed.
internal fun settleRescheduleGate(): Boolean {
  val deadline = System.nanoTime() + 5_000_000_000L
  while (AlarmNotificationScheduler.rescheduleLock.isLocked) {
    if (System.nanoTime() > deadline) return false
    shadowOf(Looper.getMainLooper()).idle()
    LockSupport.parkNanos(1_000_000L)
  }
  return true
}

// Keeps the paused main looper running while [worker] works. True once the worker has ended, false when [millis] ran out first.
internal fun pumpWhileAlive(worker: Thread, millis: Long): Boolean {
  val deadline = System.nanoTime() + millis * 1_000_000L
  while (worker.isAlive) {
    if (System.nanoTime() > deadline) return false
    shadowOf(Looper.getMainLooper()).idle()
    LockSupport.parkNanos(1_000_000L)
  }
  return true
}

// A vault switch or adoption can drain a collector that runs on the main looper. A plain runBlocking on the test thread would freeze that looper and hang, so the suspend block runs on a worker while this thread keeps the looper going.
internal fun <T> runWhilePumping(block: suspend () -> T): T {
  var outcome: Result<T>? = null
  val worker = thread { outcome = runCatching { runBlocking { block() } } }
  check(pumpWhileAlive(worker, 10_000)) { "timed out waiting for a suspend block on a worker thread" }
  worker.join()
  return outcome!!.getOrThrow()
}
