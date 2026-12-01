package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.edit
import com.example.MainActivity
import com.example.R
import com.example.alarm.LoveAnniversaryMilestoneScheduler
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Widget màn hình chính: số ngày bên nhau. Ngày bắt đầu nằm trong prefs riêng `couple_widget`;
 * 0 nghĩa là chưa có. Vẽ lại mỗi nửa đêm bằng một alarm không chính xác (không cần quyền thêm).
 */
class CoupleWidgetProvider : AppWidgetProvider() {

  override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
    val views = buildViews(context)
    appWidgetIds.forEach { manager.updateAppWidget(it, views) }
    scheduleMidnight(context)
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

    fun save(context: Context, startMillis: Long) {
      prefs(context).edit { putLong(KEY_START, startMillis) }
      refresh(context)
    }

    fun clear(context: Context) {
      prefs(context).edit { clear() }
      refresh(context)
    }

    /** Cùng cách hiểu ngày bắt đầu với scheduler nhắc hẹn: chưa có ngày thật (trống, "Hôm nay", chữ rác) thì widget "chưa bắt đầu". */
    fun saveFrom(context: Context, startMillis: Long, startText: String) {
      if (LoveAnniversaryMilestoneScheduler.hasStartDate(startMillis, startText)) {
        save(context, LoveAnniversaryMilestoneScheduler.parseStartDateMillis(startMillis, startText))
      } else {
        clear(context)
      }
    }

    // The clock of this widget; only tests move it.
    internal var nowMillis: () -> Long = { System.currentTimeMillis() }

    // Same count as ProfileUtils.calculateLoveDays (day 1 = start date), with an injectable clock; 0 if the start is in the future.
    internal fun loveDays(startMillis: Long, now: Long): Int =
      if (startMillis > now) 0 else (TimeUnit.MILLISECONDS.toDays(now - startMillis).toInt() + 1)

    private fun prefs(context: Context) =
      context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun refresh(context: Context) {
      val manager = AppWidgetManager.getInstance(context)
      val ids = manager.getAppWidgetIds(ComponentName(context, CoupleWidgetProvider::class.java))
      if (ids.isEmpty()) return
      val views = buildViews(context)
      ids.forEach { manager.updateAppWidget(it, views) }
      scheduleMidnight(context)
    }

    private fun buildViews(context: Context): RemoteViews {
      val views = RemoteViews(context.packageName, R.layout.widget_couple)
      val days = prefs(context).getLong(KEY_START, 0L).takeIf { it > 0 }?.let { loveDays(it, nowMillis()) } ?: 0
      if (days > 0) {
        views.setViewVisibility(R.id.widget_days, View.VISIBLE)
        views.setTextViewText(R.id.widget_days, days.toString())
        views.setTextViewText(R.id.widget_label, context.getString(R.string.widget_days_label))
      } else {
        views.setViewVisibility(R.id.widget_days, View.GONE)
        views.setTextViewText(R.id.widget_label, context.getString(R.string.widget_signed_out))
      }
      val open = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )
      views.setOnClickPendingIntent(R.id.widget_root, open)
      return views
    }

    private fun alarmManager(context: Context) =
      context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun midnightIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
      context, 0,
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
