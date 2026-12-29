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
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.edit
import com.example.MainActivity
import com.example.R
import com.example.alarm.LoveAnniversaryMilestoneScheduler
import com.example.ui.util.WidgetActionRouter
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Widget màn hình chính: đếm ngày bên nhau với theme & khung trang trí tùy chỉnh,
 * lời nhắn tự viết và thanh phím tắt mở nhanh các tính năng của InLove.
 */
class CoupleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { appWidgetId ->
            val options = runCatching { manager.getAppWidgetOptions(appWidgetId) }.getOrNull()
            manager.updateAppWidget(appWidgetId, buildViews(context, options))
        }
        scheduleMidnight(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?,
    ) {
        manager.updateAppWidget(appWidgetId, buildViews(context, newOptions))
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_MIDNIGHT) refresh(context) else super.onReceive(context, intent)
    }

    override fun onDisabled(context: Context) {
        alarmManager(context).cancel(midnightIntent(context))
    }

    companion object {
        internal const val ACTION_MIDNIGHT = "com.example.inlove.ACTION_WIDGET_MIDNIGHT"
        private const val PREFS = "couple_widget"
        private const val KEY_START = "start_millis"
        private val ACTION_SLOT_IDS = intArrayOf(
            R.id.widget_action_0,
            R.id.widget_action_1,
            R.id.widget_action_2,
            R.id.widget_action_3,
        )

        fun save(context: Context, startMillis: Long) {
            prefs(context).edit { putLong(KEY_START, startMillis) }
            refresh(context)
        }

        fun clear(context: Context) {
            prefs(context).edit { clear() }
            refresh(context)
        }

        fun updateAll(context: Context) {
            refresh(context)
        }

        /** Cùng cách hiểu ngày bắt đầu với scheduler nhắc hẹn: chưa có ngày thật thì widget ở trạng thái chờ. */
        fun saveFrom(context: Context, startMillis: Long, startText: String) {
            if (LoveAnniversaryMilestoneScheduler.hasStartDate(startMillis, startText)) {
                save(context, LoveAnniversaryMilestoneScheduler.parseStartDateMillis(startMillis, startText))
            } else {
                clear(context)
            }
        }

        internal var nowMillis: () -> Long = { System.currentTimeMillis() }

        internal fun loveDays(startMillis: Long, now: Long): Int =
            if (startMillis > now) 0 else (TimeUnit.MILLISECONDS.toDays(now - startMillis).toInt() + 1)

        private fun prefs(context: Context) =
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        private fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, CoupleWidgetProvider::class.java))
            if (ids.isEmpty()) return
            ids.forEach { appWidgetId ->
                val options = runCatching { manager.getAppWidgetOptions(appWidgetId) }.getOrNull()
                manager.updateAppWidget(appWidgetId, buildViews(context, options))
            }
            scheduleMidnight(context)
        }

        internal fun buildViews(context: Context, options: Bundle? = null): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_couple)
            val config = CoupleWidgetStore.loadConfig(context)
            val meta = CoupleWidgetStore.loadMeta(context)
            val theme = config.resolvedTheme()
            val primaryColor = CoupleWidgetFrameRenderer.parseHexColor(theme.primaryTextHex, Color.parseColor("#240619"))
            val secondaryColor = CoupleWidgetFrameRenderer.parseHexColor(theme.secondaryTextHex, Color.parseColor("#632948"))
            val accentColor = CoupleWidgetFrameRenderer.parseHexColor(config.resolvedAccentHex(), Color.parseColor("#E91E63"))

            val widthDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 320)?.takeIf { it > 0 } ?: 320
            val heightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 170)?.takeIf { it > 0 } ?: 170
            runCatching {
                CoupleWidgetFrameRenderer.renderFrameBitmap(
                    config = config,
                    widthPx = (widthDp * 2).coerceIn(320, 840),
                    heightPx = (heightDp * 2).coerceIn(180, 480),
                )
            }.onSuccess { bmp ->
                views.setImageViewBitmap(R.id.widget_frame_bg, bmp)
            }

            views.setTextColor(R.id.widget_days, primaryColor)
            views.setTextColor(R.id.widget_label, secondaryColor)
            views.setTextColor(R.id.widget_couple_names, accentColor)
            views.setTextColor(R.id.widget_custom_note, primaryColor)
            views.setTextColor(R.id.widget_meta, secondaryColor)

            val days = currentLoveDays(context)
            if (days > 0) {
                views.setViewVisibility(R.id.widget_days, View.VISIBLE)
                views.setTextViewText(R.id.widget_days, days.toString())
                views.setTextViewText(R.id.widget_label, context.getString(R.string.widget_days_label))
            } else {
                views.setViewVisibility(R.id.widget_days, View.GONE)
                views.setTextViewText(R.id.widget_label, context.getString(R.string.widget_signed_out))
            }

            val names = meta.formattedNames()
            if (config.showCoupleNames && names.isNotEmpty()) {
                views.setViewVisibility(R.id.widget_couple_names, View.VISIBLE)
                views.setTextViewText(R.id.widget_couple_names, names)
            } else {
                views.setViewVisibility(R.id.widget_couple_names, View.GONE)
            }

            if (config.customNote.isNotBlank()) {
                views.setViewVisibility(R.id.widget_custom_note, View.VISIBLE)
                views.setTextViewText(R.id.widget_custom_note, "“${config.customNote}”")
            } else {
                views.setViewVisibility(R.id.widget_custom_note, View.GONE)
            }

            val metaParts = buildList {
                if (config.showStartDate && meta.startDateText.isNotBlank()) add(meta.startDateText)
                if (config.showNextMilestone && meta.nextMilestoneText.isNotBlank()) add(meta.nextMilestoneText)
            }
            if (metaParts.isNotEmpty() && days > 0) {
                views.setViewVisibility(R.id.widget_meta, View.VISIBLE)
                views.setTextViewText(R.id.widget_meta, metaParts.joinToString(" • "))
            } else {
                views.setViewVisibility(R.id.widget_meta, View.GONE)
            }

            val isEng = Locale.getDefault().language == "en"
            val actions = if (config.showQuickActions) config.quickActions else emptyList()
            if (actions.isNotEmpty()) {
                views.setViewVisibility(R.id.widget_actions_row, View.VISIBLE)
                ACTION_SLOT_IDS.forEachIndexed { idx, viewId ->
                    val action = actions.getOrNull(idx)
                    if (action != null) {
                        views.setViewVisibility(viewId, View.VISIBLE)
                        views.setTextViewText(viewId, "${action.emoji} ${if (isEng) action.labelEn else action.labelVi}")
                        views.setTextColor(viewId, accentColor)
                        val actionIntent = Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            putExtra(WidgetActionRouter.EXTRA_WIDGET_ACTION, action.actionKey)
                        }
                        val pending = PendingIntent.getActivity(
                            context,
                            200 + idx,
                            actionIntent,
                            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                        )
                        views.setOnClickPendingIntent(viewId, pending)
                    } else {
                        views.setViewVisibility(viewId, View.GONE)
                    }
                }
            } else {
                views.setViewVisibility(R.id.widget_actions_row, View.GONE)
            }

            val open = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.widget_root, open)
            return views
        }

        internal fun currentLoveDays(context: Context, nowMs: Long = nowMillis()): Int =
            prefs(context).getLong(KEY_START, 0L).takeIf { it > 0 }?.let { loveDays(it, nowMs) } ?: 0

        private fun alarmManager(context: Context) =
            context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        private fun midnightIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, CoupleWidgetProvider::class.java).setAction(ACTION_MIDNIGHT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private fun scheduleMidnight(context: Context) {
            val next = Calendar.getInstance().apply {
                timeInMillis = nowMillis()
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.DAY_OF_YEAR, 1)
            }.timeInMillis
            alarmManager(context).set(AlarmManager.RTC, next, midnightIntent(context))
        }
    }
}
