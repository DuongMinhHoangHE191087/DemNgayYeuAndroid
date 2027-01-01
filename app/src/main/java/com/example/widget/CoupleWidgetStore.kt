package com.example.widget

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.shared.widget.CoupleWidgetConfig
import com.example.shared.widget.CoupleWidgetConfigJson

data class CoupleWidgetMeta(
    val boyName: String = "",
    val girlName: String = "",
    val startDateText: String = "",
    val nextMilestoneText: String = "",
    /** yyyy-MM-dd của cột mốc, để widget tự đếm lại mỗi ngày. */
    val nextMilestoneDateIso: String = "",
) {
    fun formattedNames(): String {
        val b = boyName.trim()
        val g = girlName.trim()
        return when {
            b.isNotEmpty() && g.isNotEmpty() -> "$b ❤ $g"
            b.isNotEmpty() -> b
            g.isNotEmpty() -> g
            else -> ""
        }
    }
}

/**
 * Persists user-customized [CoupleWidgetConfig] (theme, frame, font, accent, write-in note,
 * quick-action dock) alongside cached couple metadata for zero-latency widget updates.
 */
object CoupleWidgetStore {
    private const val PREFS_NAME = "inlove_widget_studio"
    private const val KEY_CONFIG_JSON = "config_json"
    private const val KEY_BOY_NAME = "boy_name"
    private const val KEY_GIRL_NAME = "girl_name"
    private const val KEY_START_DATE_TEXT = "start_date_text"
    private const val KEY_NEXT_MILESTONE_TEXT = "next_milestone_text"
    private const val KEY_NEXT_MILESTONE_DATE = "next_milestone_date"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadConfig(context: Context): CoupleWidgetConfig {
        val raw = prefs(context).getString(KEY_CONFIG_JSON, "").orEmpty()
        return CoupleWidgetConfigJson.decodeOrDefault(raw)
    }

    fun saveConfig(
        context: Context,
        config: CoupleWidgetConfig,
        refreshWidgets: Boolean = true,
    ): CoupleWidgetConfig {
        val sanitized = config.sanitized()
        prefs(context).edit {
            putString(KEY_CONFIG_JSON, CoupleWidgetConfigJson.encode(sanitized))
        }
        if (refreshWidgets) {
            CoupleWidgetProvider.updateAll(context)
            runCatching { CoupleBoardWidgetProvider.refresh(context) }
        }
        return sanitized
    }

    fun loadMeta(context: Context): CoupleWidgetMeta {
        val p = prefs(context)
        return CoupleWidgetMeta(
            boyName = p.getString(KEY_BOY_NAME, "").orEmpty(),
            girlName = p.getString(KEY_GIRL_NAME, "").orEmpty(),
            startDateText = p.getString(KEY_START_DATE_TEXT, "").orEmpty(),
            nextMilestoneText = p.getString(KEY_NEXT_MILESTONE_TEXT, "").orEmpty(),
            nextMilestoneDateIso = p.getString(KEY_NEXT_MILESTONE_DATE, "").orEmpty(),
        )
    }

    fun updateCoupleMeta(
        context: Context,
        boyName: String,
        girlName: String,
        startDateText: String,
        nextMilestoneText: String,
        refreshWidgets: Boolean = true,
        nextMilestoneDateIso: String? = null, // null = giữ ngày đang lưu
    ) {
        val existing = loadMeta(context)
        val next = CoupleWidgetMeta(
            boyName = boyName.trim(),
            girlName = girlName.trim(),
            startDateText = startDateText.trim(),
            nextMilestoneText = nextMilestoneText.trim(),
            nextMilestoneDateIso = nextMilestoneDateIso ?: existing.nextMilestoneDateIso,
        )
        if (existing == next) return
        prefs(context).edit {
            putString(KEY_BOY_NAME, next.boyName)
            putString(KEY_GIRL_NAME, next.girlName)
            putString(KEY_START_DATE_TEXT, next.startDateText)
            putString(KEY_NEXT_MILESTONE_TEXT, next.nextMilestoneText)
            putString(KEY_NEXT_MILESTONE_DATE, next.nextMilestoneDateIso)
        }
        if (refreshWidgets) {
            CoupleWidgetProvider.updateAll(context)
            runCatching { CoupleBoardWidgetProvider.refresh(context) }
        }
    }

    fun clearAll(context: Context) {
        prefs(context).edit { clear() }
    }
}
