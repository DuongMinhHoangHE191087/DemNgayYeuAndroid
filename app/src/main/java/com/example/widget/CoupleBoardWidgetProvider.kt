package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.board.BoardWidgetCache
import com.example.di.BoardServiceLocator
import com.example.shared.board.BoardExpiry
import com.example.shared.board.BoardPolicy
import com.example.shared.board.BoardReaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Home-screen widget that shows the last-seen couple board (from [BoardWidgetCache]) with three quick
 * reactions. An inexact alarm redraws it when the oldest drawing/reaction expires, so a quiet board
 * still drops stale content.
 */
class CoupleBoardWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        render(context, manager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        render(context, manager, intArrayOf(appWidgetId))
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_EXPIRY -> refresh(context)
            ACTION_REACT -> react(context, intent.getStringExtra(EXTRA_EMOJI))
            else -> super.onReceive(context, intent)
        }
    }

    override fun onDisabled(context: Context) {
        alarmManager(context).cancel(expiryIntent(context))
    }

    private fun react(context: Context, emoji: String?) {
        if (emoji == null || emoji !in BoardPolicy.WIDGET_REACTIONS) return
        val app = context.applicationContext
        val pending: android.content.BroadcastReceiver.PendingResult? = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                sendReaction(app, emoji)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "widget reaction failed", e)
            } finally {
                pending?.finish()
            }
        }
    }

    companion object {
        internal const val ACTION_REACT = "com.example.inlove.ACTION_BOARD_REACT"
        internal const val ACTION_EXPIRY = "com.example.inlove.ACTION_BOARD_EXPIRY"
        internal const val EXTRA_EMOJI = "emoji"
        private const val TAG = "CoupleBoardWidget"
        private const val REACT_TIMEOUT_MS = 8000L
        private const val MAX_BITMAP_PX = 720
        private const val DEFAULT_WIDTH_DP = 180
        private const val EXPIRY_SLACK_MS = 1000L
        private const val REQ_EXPIRY = 99
        private const val REQ_REACT = 100
        private const val REQ_OPEN = 98

        // The clock of this widget; only tests move it.
        internal var nowMillis: () -> Long = { System.currentTimeMillis() }

        // One refresh at a time: the last one to publish is also the last one to have read the cache.
        internal val renderLock = Any()

        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, CoupleBoardWidgetProvider::class.java))
            if (ids.isEmpty()) return
            render(context, manager, ids)
        }

        private fun render(context: Context, manager: AppWidgetManager, ids: IntArray) = synchronized(renderLock) {
            val cached = BoardServiceLocator.widgetCache(context).read()
            val now = nowMillis()
            ids.forEach {
                val widthDp = manager.getAppWidgetOptions(it)
                    .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
                    .takeIf { dp -> dp > 0 } ?: DEFAULT_WIDTH_DP
                val px = (widthDp * context.resources.displayMetrics.density).toInt().coerceAtMost(MAX_BITMAP_PX)
                manager.updateAppWidget(it, buildViews(context, cached, now, px))
            }
            scheduleExpiry(context, cached, now)
        }

        internal fun buildViews(
            context: Context,
            cached: BoardWidgetCache.Cached?,
            nowMs: Long,
            sizePx: Int,
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_couple_board)
            if (cached != null) {
                views.setImageViewBitmap(
                    R.id.board_image,
                    BoardBitmapRenderer.create(context).render(cached.board, nowMs, sizePx),
                )
                views.setViewVisibility(R.id.board_image, View.VISIBLE)
                views.setViewVisibility(R.id.board_placeholder, View.GONE)
                views.setViewVisibility(R.id.board_reactions, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.board_image, View.GONE)
                views.setViewVisibility(R.id.board_placeholder, View.VISIBLE)
                views.setViewVisibility(R.id.board_reactions, View.GONE)
                views.setTextViewText(R.id.board_placeholder, placeholderText(context))
            }
            val ids = intArrayOf(R.id.board_react_0, R.id.board_react_1, R.id.board_react_2)
            BoardPolicy.WIDGET_REACTIONS.forEachIndexed { i, emoji ->
                views.setTextViewText(ids[i], emoji)
                views.setOnClickPendingIntent(ids[i], reactIntent(context, i, emoji))
            }
            val open = PendingIntent.getActivity(
                context, REQ_OPEN,
                Intent(context, MainActivity::class.java).putExtra("target_tab", "board"),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.board_image, open)
            views.setOnClickPendingIntent(R.id.board_placeholder, open)
            return views
        }

        // Same language source as CoupleWidgetProvider (the context's resource configuration).
        private fun placeholderText(context: Context): String =
            if (context.resources.configuration.locales[0].language == "vi") {
                "Ghép đôi online để dùng Bảng Đen"
            } else {
                "Pair online to use the board"
            }

        internal fun reactIntent(context: Context, index: Int, emoji: String): PendingIntent =
            PendingIntent.getBroadcast(
                context, REQ_REACT + index,
                Intent(context, CoupleBoardWidgetProvider::class.java).setAction(ACTION_REACT).putExtra(EXTRA_EMOJI, emoji),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        private fun alarmManager(context: Context) =
            context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        private fun expiryIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, REQ_EXPIRY,
            Intent(context, CoupleBoardWidgetProvider::class.java).setAction(ACTION_EXPIRY),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        /** Inexact alarm at the next expiry; cancelled when there is no cache or nothing left to expire. */
        internal fun scheduleExpiry(context: Context, cached: BoardWidgetCache.Cached?, nowMs: Long) {
            val next = cached?.let { BoardExpiry.nextExpiryMs(it.board, nowMs) }
            if (next != null) {
                alarmManager(context).set(AlarmManager.RTC, next + EXPIRY_SLACK_MS, expiryIntent(context))
            } else {
                alarmManager(context).cancel(expiryIntent(context))
            }
        }

        private suspend fun sendReaction(app: Context, emoji: String) {
            val cache = BoardServiceLocator.widgetCache(app)
            val gen = cache.generation()
            val c = cache.read() ?: return
            val repo = BoardServiceLocator.repository(app) ?: return
            // A timeout means the SDK keeps the write queued; show the reaction either way.
            withTimeoutOrNull(REACT_TIMEOUT_MS) { repo.react(c.relId, c.uid, emoji) }
            // Re-read: the listener may have cached a newer board while the write was in flight.
            val latest = cache.read()?.takeIf { it.relId == c.relId } ?: return
            val reactions = latest.board.reactions + (c.uid to BoardReaction(emoji, nowMillis()))
            cache.writeIfCurrent(gen, c.relId, c.uid, latest.board.copy(reactions = reactions))
            refresh(app)
        }
    }
}
