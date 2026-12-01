package com.example.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.db.AccountDataVault
import com.example.data.db.AppDatabase
import com.example.data.db.InLoveDao
import com.example.data.repository.visibleAnniversaryDatesList
import com.example.data.seed.HolidayDates
import com.example.ui.util.AppLanguage
import com.example.ui.util.LocaleManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderAlarmReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action ?: ACTION_REMINDER_ALARM
    Log.d(TAG, "onReceive triggered with action: $action")
    if (action != ACTION_DAILY_ANNIVERSARY_CHECK && isSetByAnotherAccount(context, intent)) {
      Log.i(TAG, "Dropped alarm set by another account")
      return
    }
    if (action == ACTION_ANNIVERSARY_ALARM && !AlarmNotificationScheduler.anniversaryNotificationsEnabled(context)) {
      Log.i(TAG, "Dropped anniversary alarm: anniversary notifications are off")
      return
    }

    when (action) {
      ACTION_DAILY_ANNIVERSARY_CHECK -> {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
          try {
            Log.d(TAG, "Executing daily morning anniversary check...")
            // Re-arm tomorrow's check first, so a failure below cannot stop the daily cycle.
            AlarmNotificationScheduler.scheduleDailyMorningCheck(context)
            val dao = AppDatabase.getDatabase(context).inLoveDao()
            // Refresh before the check, so a stale legacy row cannot post on the wrong day.
            HolidayDates.refreshExisting(dao, AlarmNotificationScheduler.today())
            checkAndNotifyTodayAnniversaries(context, dao)
            // Annual alarms are one-shot: scheduling again rolls them on to next year.
            AlarmNotificationScheduler.scheduleAllAnniversariesFromDb(context, dao)
          } catch (e: Exception) {
            Log.e(TAG, "Error in daily anniversary check: ${e.message}", e)
          } finally {
            pendingResult.finish()
          }
        }
      }

      ACTION_SNOOZE -> {
        val title = intent.getStringExtra(EXTRA_TITLE) ?: tr(context, "Nhắc nhở tình yêu ❤️", "Love reminder ❤️")
        val message = intent.getStringExtra(EXTRA_MESSAGE) ?: tr(context, "Đã đến thời gian kỷ niệm đặc biệt của hai bạn!", "A special moment for the two of you has arrived!")
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, System.currentTimeMillis())
        val snoozeMillis = System.currentTimeMillis() + 60 * 60 * 1000L // 1 hour later
        AlarmNotificationScheduler.scheduleAlarm(
          context = context,
          reminderId = reminderId,
          title = title,
          message = message,
          triggerAtMillis = snoozeMillis
        )
        // Dismiss current notification
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(reminderId.toInt())
      }

      ACTION_ANNIVERSARY_ALARM, ACTION_REMINDER_ALARM -> {
        val title = intent.getStringExtra(EXTRA_TITLE) ?: tr(context, "Nhắc nhở tình yêu ❤️", "Love reminder ❤️")
        val message = intent.getStringExtra(EXTRA_MESSAGE) ?: tr(context, "Đã đến thời gian kỷ niệm đặc biệt của hai bạn!", "A special moment for the two of you has arrived!")
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, System.currentTimeMillis())
        val targetTab = intent.getStringExtra(EXTRA_TARGET_TAB) ?: "calendar"
        val channelId = intent.getStringExtra(EXTRA_CHANNEL_ID) ?: CHANNEL_ANNIVERSARIES_ID

        showNotification(
          context = context,
          title = title,
          message = message,
          notificationId = reminderId.toInt(),
          channelId = channelId,
          targetTab = targetTab
        )
      }

      else -> {
        val title = intent.getStringExtra(EXTRA_TITLE) ?: tr(context, "Nhắc nhở tình yêu ❤️", "Love reminder ❤️")
        val message = intent.getStringExtra(EXTRA_MESSAGE) ?: tr(context, "Đã đến thời gian kỷ niệm đặc biệt của hai bạn!", "A special moment for the two of you has arrived!")
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, System.currentTimeMillis())
        showNotification(context, title, message, reminderId.toInt())
      }
    }
  }

  /** Alarms with no owner were scheduled before owners were recorded; switch-out cancels them with their rows. */
  private fun isSetByAnotherAccount(context: Context, intent: Intent): Boolean {
    val owner = intent.getStringExtra(EXTRA_OWNER) ?: return false
    return owner != AccountDataVault.currentToken(context)
  }

  companion object {
    private const val TAG = "ReminderAlarmReceiver"

    /** Posts today's day-of notice for each anniversary whose day and month match today; the slot is shared with its day-of alarm. */
    internal suspend fun checkAndNotifyTodayAnniversaries(context: Context, dao: InLoveDao) {
      try {
        if (!AlarmNotificationScheduler.anniversaryNotificationsEnabled(context)) return
        val disabledCadence = AlarmNotificationScheduler.disabledCadenceKeys(dao)
        if (AlarmNotificationScheduler.CADENCE_EXACT_DAY in disabledCadence) return
        val today = AlarmNotificationScheduler.today()
        for (ann in dao.visibleAnniversaryDatesList().filter { it.notificationEnabled }) {
          val (day, month, year) = AlarmNotificationScheduler.parseDateToMonthDayYear(ann.dateText) ?: continue
          if (day != today.dayOfMonth || month != today.monthValue) continue
          // A one-off date from another year is not today's occurrence.
          if (!ann.isAnnual && year != null && year != today.year) continue
          val shownDate = CareerDisplayDate.onOccurrence(ann, today)
          val (title, message) = AlarmNotificationScheduler.dayOfTexts(ann.title, shownDate, AlarmNotificationScheduler.isEnglish(context))
          showNotification(
            context = context,
            title = title,
            message = message,
            notificationId = AlarmNotificationScheduler.dayOfAlarmId(ann.id).toInt(),
            channelId = CHANNEL_ANNIVERSARIES_ID,
            targetTab = "calendar"
          )
        }
      } catch (e: Exception) {
        Log.e(TAG, "Failed checkAndNotifyTodayAnniversaries", e)
      }
    }

    const val ACTION_REMINDER_ALARM = "com.example.inlove.ACTION_REMINDER_ALARM"
    const val ACTION_ANNIVERSARY_ALARM = "com.example.inlove.ACTION_ANNIVERSARY_ALARM"
    const val ACTION_DAILY_ANNIVERSARY_CHECK = "com.example.inlove.ACTION_DAILY_ANNIVERSARY_CHECK"
    const val ACTION_SNOOZE = "com.example.inlove.ACTION_SNOOZE"

    const val CHANNEL_ANNIVERSARIES_ID = "love_anniversaries_channel"
    const val CHANNEL_REMINDERS_ID = "love_reminders_channel"
    const val CHANNEL_ANNIVERSARIES_SILENT_ID = "love_anniversaries_silent_channel"
    const val CHANNEL_REMINDERS_SILENT_ID = "love_reminders_silent_channel"

    internal fun resolveChannelId(requestedChannelId: String, soundEnabled: Boolean): String {
      if (soundEnabled) {
        return when (requestedChannelId) {
          CHANNEL_ANNIVERSARIES_SILENT_ID -> CHANNEL_ANNIVERSARIES_ID
          CHANNEL_REMINDERS_SILENT_ID -> CHANNEL_REMINDERS_ID
          else -> requestedChannelId
        }
      }
      return when (requestedChannelId) {
        CHANNEL_ANNIVERSARIES_ID, CHANNEL_ANNIVERSARIES_SILENT_ID -> CHANNEL_ANNIVERSARIES_SILENT_ID
        else -> CHANNEL_REMINDERS_SILENT_ID
      }
    }

    private fun ensureNotificationChannels(
      context: Context,
      notificationManager: NotificationManager,
      soundEnabled: Boolean,
    ) {
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
      if (soundEnabled) {
        val anniversaryChannel = NotificationChannel(
          CHANNEL_ANNIVERSARIES_ID,
          tr(context, "Kỷ niệm & Ngày đặc biệt ❤️", "Anniversaries & Special Days ❤️"),
          NotificationManager.IMPORTANCE_HIGH
        ).apply {
          description = tr(context, "Thông báo nhắc nhở ngày kỷ niệm tình yêu và các cột mốc đặc biệt", "Reminders for love anniversaries and special milestones")
          enableLights(true)
          lightColor = Color.rgb(255, 64, 129) // Pink accent
          enableVibration(true)
          vibrationPattern = longArrayOf(0, 300, 150, 300) // Romantic double heartbeat rhythm
        }
        notificationManager.createNotificationChannel(anniversaryChannel)

        val remindersChannel = NotificationChannel(
          CHANNEL_REMINDERS_ID,
          tr(context, "Nhắc hẹn & Báo thức", "Reminders & Alarms"),
          NotificationManager.IMPORTANCE_HIGH
        ).apply {
          description = tr(context, "Chuông báo thức hẹn hò và chuẩn bị quà tặng", "Alarms for dates and gift preparation")
          enableLights(true)
          lightColor = Color.rgb(255, 138, 101)
          enableVibration(true)
        }
        notificationManager.createNotificationChannel(remindersChannel)
      } else {
        val silentAnniversaryChannel = NotificationChannel(
          CHANNEL_ANNIVERSARIES_SILENT_ID,
          tr(context, "Kỷ niệm & Ngày đặc biệt (Im lặng)", "Anniversaries & Special Days (Silent)"),
          NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
          description = tr(context, "Thông báo im lặng nhắc nhở ngày kỷ niệm tình yêu", "Silent reminders for love anniversaries and special milestones")
          enableLights(true)
          lightColor = Color.rgb(255, 64, 129)
          setSound(null, null)
          enableVibration(false)
        }
        notificationManager.createNotificationChannel(silentAnniversaryChannel)

        val silentRemindersChannel = NotificationChannel(
          CHANNEL_REMINDERS_SILENT_ID,
          tr(context, "Nhắc hẹn & Báo thức (Im lặng)", "Reminders & Alarms (Silent)"),
          NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
          description = tr(context, "Thông báo im lặng nhắc hẹn hò và chuẩn bị quà tặng", "Silent reminders for dates and gift preparation")
          enableLights(true)
          lightColor = Color.rgb(255, 138, 101)
          setSound(null, null)
          enableVibration(false)
        }
        notificationManager.createNotificationChannel(silentRemindersChannel)
      }
    }

    const val EXTRA_TITLE = "extra_reminder_title"
    const val EXTRA_MESSAGE = "extra_reminder_message"
    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_TARGET_TAB = "extra_target_tab"
    const val EXTRA_CHANNEL_ID = "extra_channel_id"
    // Account token that scheduled the alarm (AccountDataVault.currentToken); other accounts' alarms are dropped.
    const val EXTRA_OWNER = "extra_owner_token"

    /** The receiver has no Compose state, so it reads the language the app saved. */
    private fun tr(context: Context, vi: String, en: String) =
      if (LocaleManager.getInitialLanguage(context) == AppLanguage.EN) en else vi

    fun showNotification(
      context: Context,
      title: String,
      message: String,
      notificationId: Int = 1001,
      channelId: String = CHANNEL_ANNIVERSARIES_ID,
      targetTab: String = "calendar"
    ) {
      val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      val soundEnabled = LocaleManager.isSoundEnabled(context)
      val effectiveChannelId = resolveChannelId(channelId, soundEnabled)
      ensureNotificationChannels(context, notificationManager, soundEnabled)

      val launchIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra("from_notification", true)
        putExtra("target_tab", targetTab)
        putExtra("notification_id", notificationId)
      }

      val pendingIntent = PendingIntent.getActivity(
        context,
        notificationId,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )

      // Snooze PendingIntent for 1 hour later
      val snoozeIntent = Intent(context, ReminderAlarmReceiver::class.java).apply {
        action = ACTION_SNOOZE
        putExtra(EXTRA_TITLE, title)
        putExtra(EXTRA_MESSAGE, message)
        putExtra(EXTRA_REMINDER_ID, notificationId.toLong())
        putExtra(EXTRA_OWNER, AccountDataVault.currentToken(context))
      }
      val snoozePendingIntent = PendingIntent.getBroadcast(
        context,
        notificationId + 500000,
        snoozeIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )

      val builder = NotificationCompat.Builder(context, effectiveChannelId)
        .setSmallIcon(R.drawable.ic_stat_heart)
        .setContentTitle(title)
        .setContentText(message)
        .setStyle(NotificationCompat.BigTextStyle().bigText(message))
        .setPriority(if (soundEnabled) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setAutoCancel(true)
        .setSilent(!soundEnabled)
        .setColor(0xFFFF4081.toInt())
        .setContentIntent(pendingIntent)
        .addAction(
          R.drawable.ic_launcher_foreground,
          tr(context, "Mở InLove ❤️", "Open InLove ❤️"),
          pendingIntent
        )
        .addAction(
          R.drawable.ic_launcher_foreground,
          tr(context, "Nhắc lại sau 1h ⏰", "Snooze 1h ⏰"),
          snoozePendingIntent
        )

      if (soundEnabled) {
        val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        builder
          .setSound(defaultSoundUri)
          .setVibrate(longArrayOf(0, 300, 150, 300))
      } else {
        builder
          .setSound(null)
          .setVibrate(null)
          .setDefaults(0)
      }

      notificationManager.notify(notificationId, builder.build())
    }
  }
}
