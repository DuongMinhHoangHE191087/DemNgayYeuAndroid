package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.TypefaceSpan
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.edit
import com.example.MainActivity
import com.example.R
import com.example.alarm.LoveAnniversaryMilestoneScheduler
import com.example.shared.widget.WidgetFontStyle
import com.example.shared.widget.WidgetFrameStyle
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
        when (intent.action) {
            // Đổi giờ hoặc múi giờ: số ngày và lần hẹn nửa đêm đều phải tính lại.
            ACTION_MIDNIGHT, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> refresh(context)
            else -> super.onReceive(context, intent)
        }
    }

    override fun onDisabled(context: Context) {
        alarmManager(context).cancel(midnightIntent(context))
    }

    companion object {
        internal const val ACTION_MIDNIGHT = "com.example.inlove.ACTION_WIDGET_MIDNIGHT"
        private const val PREFS = "couple_widget"
        private const val KEY_START = "start_millis"
        internal const val PHOTO_SECONDARY_TEXT = 0xFFFFE3EC.toInt()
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
            val days = currentLoveDays(context)
            // Chưa có ngày yêu (chưa đăng nhập, đã chia tay) thì không để lộ ảnh riêng tư ra màn hình chính.
            val photo = if (days > 0) CoupleWidgetPhoto.load(context) else null
            val primaryColor = if (photo != null) Color.WHITE
            else CoupleWidgetFrameRenderer.parseHexColor(theme.primaryTextHex, Color.parseColor("#240619"))
            val secondaryColor = if (photo != null) PHOTO_SECONDARY_TEXT
            else CoupleWidgetFrameRenderer.parseHexColor(theme.secondaryTextHex, Color.parseColor("#632948"))
            val frameAccent = CoupleWidgetFrameRenderer.parseHexColor(config.resolvedAccentHex(), Color.parseColor("#E91E63"))
            val accentColor = if (photo != null) Color.WHITE else frameAccent

            val (widthDp, heightDp) = currentSizeDp(context, options)
            val (bitmapW, bitmapH) = CoupleWidgetLayout.bitmapSize(widthDp, heightDp)
            runCatching {
                CoupleWidgetFrameRenderer.renderFrameBitmap(config, bitmapW, bitmapH, photo)
            }.onSuccess { bmp ->
                views.setImageViewBitmap(R.id.widget_frame_bg, bmp)
            }

            views.setTextColor(R.id.widget_days, primaryColor)
            views.setTextColor(R.id.widget_label, secondaryColor)
            views.setTextColor(R.id.widget_couple_names, accentColor)
            views.setTextColor(R.id.widget_custom_note, primaryColor)
            views.setTextColor(R.id.widget_meta, secondaryColor)

            val names = meta.formattedNames()
            val metaText = buildList {
                // Widget hẹp chỉ đủ chỗ cho một ý: ưu tiên đếm ngược.
                val roomForDate = widthDp >= 220 || !config.showNextMilestone || meta.nextMilestoneText.isBlank()
                if (config.showStartDate && roomForDate && meta.startDateText.isNotBlank()) add(meta.startDateText)
                if (config.showNextMilestone) {
                    add(CoupleWidgetLayout.liveCountdown(meta.nextMilestoneText, meta.nextMilestoneDateIso, nowMillis()))
                }
            }.filter { it.isNotBlank() }.joinToString(" • ")
            val fit = CoupleWidgetLayout.fit(
                widthDp, heightDp, context.resources.configuration.fontScale,
                names = config.showCoupleNames && names.isNotEmpty(),
                note = config.customNote.isNotBlank(),
                meta = metaText.isNotEmpty() && days > 0,
                actions = config.showQuickActions && config.quickActions.isNotEmpty(),
                digits = days.toString().length,
                bottomStrip = config.resolvedFrame() == WidgetFrameStyle.POLAROID,
            )
            val density = context.resources.displayMetrics.density
            // Khung góc trái tim có hình ở hai góc dưới: thu hàng phím tắt vào để không đè lên nhau.
            val side = ((if (fit.actions && config.resolvedFrame() == WidgetFrameStyle.HEART_CORNERS) 28 else 12) * density).toInt()
            views.setViewPadding(R.id.widget_content, side, (fit.padTopDp * density).toInt(), side, (fit.padBottomDp * density).toInt())
            // Chưa có ngày yêu thì nhãn là lời mời mở app, luôn phải hiện.
            views.setViewVisibility(R.id.widget_label, if (fit.label || days <= 0) View.VISIBLE else View.GONE)
            if (days > 0) {
                views.setViewVisibility(R.id.widget_days, View.VISIBLE)
                views.setTextViewText(R.id.widget_days, styledDays(days, config.fontStyle))
                views.setTextViewTextSize(R.id.widget_days, TypedValue.COMPLEX_UNIT_SP, fit.daysSp)
                views.setTextViewText(R.id.widget_label, context.getString(R.string.widget_days_label))
            } else {
                views.setViewVisibility(R.id.widget_days, View.GONE)
                views.setTextViewText(R.id.widget_label, context.getString(R.string.widget_signed_out))
            }

            if (fit.names) {
                views.setViewVisibility(R.id.widget_couple_names, View.VISIBLE)
                views.setTextViewText(R.id.widget_couple_names, names)
            } else {
                views.setViewVisibility(R.id.widget_couple_names, View.GONE)
            }

            if (fit.note) {
                views.setViewVisibility(R.id.widget_custom_note, View.VISIBLE)
                views.setTextViewText(R.id.widget_custom_note, "“${config.customNote}”")
            } else {
                views.setViewVisibility(R.id.widget_custom_note, View.GONE)
            }

            if (fit.meta) {
                views.setViewVisibility(R.id.widget_meta, View.VISIBLE)
                views.setTextViewText(R.id.widget_meta, metaText)
            } else {
                views.setViewVisibility(R.id.widget_meta, View.GONE)
            }

            val isEng = Locale.getDefault().language == "en"
            val actions = if (fit.actions) config.quickActions else emptyList()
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

        /** Launcher báo hai cặp cỡ: dọc = MIN_WIDTH x MAX_HEIGHT, ngang = MAX_WIDTH x MIN_HEIGHT. */
        private fun currentSizeDp(context: Context, options: Bundle?): Pair<Int, Int> {
            val landscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            fun dp(key: String, fallback: Int) = options?.getInt(key, 0)?.takeIf { it > 0 } ?: fallback
            return if (landscape) {
                dp(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 320) to dp(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 170)
            } else {
                dp(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 320) to dp(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 170)
            }
        }

        /** Launcher chỉ vẽ được phông hệ thống, nên kiểu chữ trong Widget Studio quy về họ phông gần nhất. */
        private fun styledDays(days: Int, font: WidgetFontStyle): CharSequence {
            val family = when (font) {
                WidgetFontStyle.EDITORIAL_SERIF -> "serif"
                WidgetFontStyle.HANDWRITTEN -> "cursive"
                WidgetFontStyle.MODERN_SANS -> return days.toString()
            }
            return SpannableString(days.toString()).apply { setSpan(TypefaceSpan(family), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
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
