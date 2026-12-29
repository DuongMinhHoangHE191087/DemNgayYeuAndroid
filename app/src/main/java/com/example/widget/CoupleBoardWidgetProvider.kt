package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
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
import com.example.shared.widget.CoupleWidgetConfig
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
        BoardWidgetExpiryWorker.cancel(context)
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
            val open = PendingIntent.getActivity(
                context, REQ_OPEN,
                Intent(context, MainActivity::class.java).putExtra("target_tab", "board"),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val config = CoupleWidgetStore.loadConfig(context)
            val visibleBoard = cached?.let { BoardExpiry.visible(it.board, nowMs) }
            val showFallbackCounter =
                cached != null &&
                    visibleBoard != null &&
                    visibleBoard.elements.isEmpty() &&
                    config.fallbackToLoveDaysOnExpiry

            when {
                cached == null -> {
                    views.setViewVisibility(R.id.board_image, View.GONE)
                    views.setViewVisibility(R.id.board_meta_badge, View.GONE)
                    views.setViewVisibility(R.id.board_fallback_counter, View.GONE)
                    views.setViewVisibility(R.id.board_placeholder, View.VISIBLE)
                    views.setViewVisibility(R.id.board_reactions, View.GONE)
                    views.setTextViewText(R.id.board_placeholder, placeholderText(context))
                }
                showFallbackCounter -> {
                    bindFallbackLoveDaysViews(
                        context = context,
                        views = views,
                        config = config,
                        nowMs = nowMs,
                        sizePx = sizePx,
                    )
                    views.setViewVisibility(R.id.board_image, View.GONE)
                    views.setViewVisibility(R.id.board_meta_badge, View.GONE)
                    views.setViewVisibility(R.id.board_placeholder, View.GONE)
                    views.setViewVisibility(R.id.board_reactions, View.GONE)
                    views.setViewVisibility(R.id.board_fallback_counter, View.VISIBLE)
                }
                else -> {
                    views.setImageViewBitmap(
                        R.id.board_image,
                        BoardBitmapRenderer.create(context).render(cached.board, nowMs, sizePx),
                    )
                    views.setViewVisibility(R.id.board_image, View.VISIBLE)
                    views.setViewVisibility(R.id.board_placeholder, View.GONE)
                    views.setViewVisibility(R.id.board_fallback_counter, View.GONE)
                    views.setViewVisibility(R.id.board_reactions, View.VISIBLE)
                    val remainingMs = BoardExpiry.remainingUntilEmptyMs(cached.board, nowMs)
                    if (remainingMs != null && visibleBoard != null && visibleBoard.elements.isNotEmpty()) {
                        val badge = formatActiveBadge(context, visibleBoard, cached.uid, remainingMs)
                        views.setTextViewText(R.id.board_meta_badge, badge)
                        views.setViewVisibility(R.id.board_meta_badge, View.VISIBLE)
                    } else {
                        views.setViewVisibility(R.id.board_meta_badge, View.GONE)
                    }
                }
            }
            val ids = intArrayOf(R.id.board_react_0, R.id.board_react_1, R.id.board_react_2)
            BoardPolicy.WIDGET_REACTIONS.forEachIndexed { i, emoji ->
                views.setTextViewText(ids[i], emoji)
                views.setOnClickPendingIntent(ids[i], reactIntent(context, i, emoji))
            }
            views.setOnClickPendingIntent(R.id.board_image, open)
            views.setOnClickPendingIntent(R.id.board_placeholder, open)
            views.setOnClickPendingIntent(R.id.board_fallback_counter, open)
            return views
        }

        private fun bindFallbackLoveDaysViews(
            context: Context,
            views: RemoteViews,
            config: CoupleWidgetConfig,
            nowMs: Long,
            sizePx: Int,
        ) {
            val clean = config.sanitized()
            val theme = clean.resolvedTheme()
            val primaryColor = CoupleWidgetFrameRenderer.parseHexColor(theme.primaryTextHex, Color.parseColor("#240619"))
            val secondaryColor = CoupleWidgetFrameRenderer.parseHexColor(theme.secondaryTextHex, Color.parseColor("#632948"))
            val accentColor = CoupleWidgetFrameRenderer.parseHexColor(clean.resolvedAccentHex(), Color.parseColor("#E91E63"))
            val bgWidth = sizePx.coerceIn(320, 840)
            val bgHeight = (bgWidth * 0.62f).toInt().coerceIn(200, 480)
            runCatching {
                CoupleWidgetFrameRenderer.renderFrameBitmap(
                    config = clean,
                    widthPx = bgWidth,
                    heightPx = bgHeight,
                )
            }.onSuccess { bmp ->
                views.setImageViewBitmap(R.id.board_fallback_bg, bmp)
            }

            views.setTextColor(R.id.board_fallback_names, accentColor)
            views.setTextColor(R.id.board_fallback_days, primaryColor)
            views.setTextColor(R.id.board_fallback_label, secondaryColor)
            views.setTextColor(R.id.board_fallback_meta, secondaryColor)
            views.setTextColor(R.id.board_fallback_badge, accentColor)

            val meta = CoupleWidgetStore.loadMeta(context)
            val names = meta.formattedNames()
            if (clean.showCoupleNames && names.isNotEmpty()) {
                views.setViewVisibility(R.id.board_fallback_names, View.VISIBLE)
                views.setTextViewText(R.id.board_fallback_names, names)
            } else {
                views.setViewVisibility(R.id.board_fallback_names, View.GONE)
            }

            val days = CoupleWidgetProvider.currentLoveDays(context, nowMs)
            if (days > 0) {
                views.setViewVisibility(R.id.board_fallback_days, View.VISIBLE)
                views.setTextViewText(R.id.board_fallback_days, days.toString())
                views.setTextViewText(R.id.board_fallback_label, context.getString(R.string.widget_days_label))
            } else {
                views.setViewVisibility(R.id.board_fallback_days, View.GONE)
                views.setTextViewText(R.id.board_fallback_label, context.getString(R.string.widget_signed_out))
            }

            val metaParts = buildList {
                if (clean.showStartDate && meta.startDateText.isNotBlank()) add(meta.startDateText)
                if (clean.showNextMilestone && meta.nextMilestoneText.isNotBlank()) add(meta.nextMilestoneText)
            }
            if (metaParts.isNotEmpty() && days > 0) {
                views.setViewVisibility(R.id.board_fallback_meta, View.VISIBLE)
                views.setTextViewText(R.id.board_fallback_meta, metaParts.joinToString(" • "))
            } else {
                views.setViewVisibility(R.id.board_fallback_meta, View.GONE)
            }

            val expiredBadge = if (isVi(context)) {
                "24h kết thúc · Nhấn để vẽ lại"
            } else {
                "24h expired · Tap to draw"
            }
            views.setTextViewText(R.id.board_fallback_badge, expiredBadge)
        }

        private fun formatActiveBadge(
            context: Context,
            visibleBoard: com.example.shared.board.BoardDoc,
            myUid: String,
            remainingMs: Long,
        ): String {
            val totalMinutes = ((remainingMs + 59_999L) / 60_000L).coerceAtLeast(1L)
            val hours = totalMinutes / 60L
            val mins = totalMinutes % 60L
            val vi = isVi(context)
            val countdown = when {
                hours > 0L -> if (vi) "${hours}g" else "${hours}h"
                else -> if (vi) "${mins}p" else "${mins}m"
            }
            val latest = visibleBoard.elements.values.maxByOrNull { it.at }
            val author = when {
                latest == null -> if (vi) "Bảng Đôi" else "Board"
                latest.by == myUid -> if (vi) "Bạn vẽ" else "You"
                else -> if (vi) "Người ấy" else "Partner"
            }
            return "$author · $countdown"
        }

        private fun isVi(context: Context): Boolean =
            context.resources.configuration.locales[0].language == "vi"

        // Same language source as CoupleWidgetProvider (the context's resource configuration).
        private fun placeholderText(context: Context): String =
            if (isVi(context)) {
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

        /** Schedules both an AlarmManager broadcast and a WorkManager fallback refresh at expiry. */
        internal fun scheduleExpiry(context: Context, cached: BoardWidgetCache.Cached?, nowMs: Long) {
            val next = cached?.let { BoardExpiry.nextExpiryMs(it.board, nowMs) }
            if (next != null) {
                alarmManager(context).set(AlarmManager.RTC, next + EXPIRY_SLACK_MS, expiryIntent(context))
                val delayMs = (next - nowMs).coerceAtLeast(0L) + EXPIRY_SLACK_MS
                BoardWidgetExpiryWorker.schedule(context, delayMs)
            } else {
                alarmManager(context).cancel(expiryIntent(context))
                BoardWidgetExpiryWorker.cancel(context)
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
