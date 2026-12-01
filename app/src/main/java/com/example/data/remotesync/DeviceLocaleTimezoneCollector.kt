package com.example.data.remotesync

import android.content.Context
import com.example.BuildConfig
import com.example.shared.sync.DeviceRegistrationPayload
import java.security.MessageDigest
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * Collects device timezone, country code, locale, and a salted local device hash
 * so the Vercel Duolingo reminder cron can schedule daily notifications in local wall-clock time.
 */
object DeviceLocaleTimezoneCollector {
    private const val PREFS = "inlove_device_identity"
    private const val KEY_DEVICE_SEED = "device_seed"
    private const val KEY_REMINDER_HOUR = "preferred_reminder_hour"
    private const val KEY_REMINDERS_ENABLED = "reminders_enabled"

    fun collect(
        context: Context,
        languageCode: String,
        coupleStartDateIso: String? = null,
        fcmToken: String? = null,
    ): DeviceRegistrationPayload {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val seed = prefs.getString(KEY_DEVICE_SEED, null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString(KEY_DEVICE_SEED, it).apply()
        }
        val hash = sha256Hex("android:$seed")
        val tzId = TimeZone.getDefault().id.ifBlank { "UTC" }
        val country = Locale.getDefault().country.uppercase(Locale.ROOT).ifBlank { "GLOBAL" }
        val locale = if (languageCode.equals("vi", ignoreCase = true)) "vi" else "en"
        val hour = prefs.getInt(KEY_REMINDER_HOUR, 20).coerceIn(7, 21)
        val enabled = prefs.getBoolean(KEY_REMINDERS_ENABLED, true)

        return DeviceRegistrationPayload(
            deviceHash = hash,
            platform = "android",
            fcmToken = fcmToken,
            ianaTimezone = tzId,
            countryCode = country,
            locale = locale,
            preferredReminderHour = hour,
            remindersEnabled = enabled,
            coupleStartDate = coupleStartDateIso,
            appVersion = BuildConfig.VERSION_NAME,
        )
    }

    fun updateReminderPreference(context: Context, hour: Int, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_REMINDER_HOUR, hour.coerceIn(7, 21))
            .putBoolean(KEY_REMINDERS_ENABLED, enabled)
            .apply()
    }

    private fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }
}
