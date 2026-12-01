package com.example.update

import android.content.Context
import androidx.core.content.edit

class UpdateNoticeStore(context: Context) {

    private val prefs =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun lastCheckMs(): Long? =
        if (prefs.contains(KEY_LAST_CHECK_MS)) prefs.getLong(KEY_LAST_CHECK_MS, 0L) else null

    fun setLastCheckMs(ms: Long) {
        prefs.edit { putLong(KEY_LAST_CHECK_MS, ms) }
    }

    fun storeVersion(): Int? =
        if (prefs.contains(KEY_STORE_VERSION)) prefs.getInt(KEY_STORE_VERSION, 0) else null

    fun setStoreVersion(version: Int) {
        prefs.edit { putInt(KEY_STORE_VERSION, version) }
    }

    fun clearStoreVersion() {
        prefs.edit { remove(KEY_STORE_VERSION) }
    }

    fun dismissedFor(): Int? =
        if (prefs.contains(KEY_DISMISSED_FOR)) prefs.getInt(KEY_DISMISSED_FOR, 0) else null

    fun setDismissedFor(version: Int) {
        prefs.edit { putInt(KEY_DISMISSED_FOR, version) }
    }

    private companion object {
        const val PREFS_NAME = "update_notice"
        const val KEY_LAST_CHECK_MS = "notice_last_check_ms"
        const val KEY_STORE_VERSION = "notice_store_version"
        const val KEY_DISMISSED_FOR = "notice_dismissed_for"
    }
}
