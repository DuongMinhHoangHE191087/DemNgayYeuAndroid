package com.example.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Fallback WorkManager worker that refreshes [CoupleBoardWidgetProvider] when a
 * 24-hour whiteboard element expires, even if Doze or AlarmManager delayed the
 * primary broadcast alarm.
 */
class BoardWidgetExpiryWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        CoupleBoardWidgetProvider.refresh(applicationContext)
        return Result.success()
    }

    companion object {
        const val WORK_NAME: String = "couple_board_expiry_refresh"

        fun schedule(context: Context, delayMs: Long) {
            val safeDelay = delayMs.coerceAtLeast(1_000L)
            val request = OneTimeWorkRequestBuilder<BoardWidgetExpiryWorker>()
                .setInitialDelay(safeDelay, TimeUnit.MILLISECONDS)
                .build()
            runCatching {
                WorkManager.getInstance(context).enqueueUniqueWork(
                    WORK_NAME,
                    ExistingWorkPolicy.REPLACE,
                    request,
                )
            }
        }

        fun cancel(context: Context) {
            runCatching {
                WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
            }
        }
    }
}
