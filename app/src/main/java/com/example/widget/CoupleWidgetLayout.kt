package com.example.widget

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Toán thuần của widget đếm ngày: hàng nào còn chỗ, cỡ bitmap nền và chữ đếm ngược theo ngày hiện tại. */
internal object CoupleWidgetLayout {
    /** Trần cũ 840x480; RemoteViews từ chối bitmap quá lớn trên màn hình nhỏ. */
    const val MAX_BITMAP_PIXELS = 403_200L

    /** [daysSp] là cỡ số ngày; lề trên/dưới tính bằng dp. */
    data class Fit(
        val label: Boolean,
        val names: Boolean,
        val note: Boolean,
        val meta: Boolean,
        val actions: Boolean,
        val daysSp: Float,
        val padTopDp: Int,
        val padBottomDp: Int,
    )

    // Chiều cao thật của từng hàng trong widget_couple.xml (đã gồm khoảng cách trên), có CoupleWidgetUpgradeTest đo lại.
    private const val DAYS_LINE = 1.4f
    private const val TOP_GAP_DP = 2f
    private const val LABEL_DP = 18f
    private const val NAMES_DP = 16.5f
    private const val NOTE_DP = 20f
    private const val META_DP = 16.5f
    private const val ACTIONS_TEXT_DP = 14.5f
    private const val ACTIONS_PAD_DP = 14f
    private const val MIN_ACTIONS_WIDTH_DP = 200
    private const val COMPACT_HEIGHT_DP = 90
    private const val DIGIT_EM = 0.62f

    /** Hàng không vừa thì bỏ hẳn thay vì cắt ngang chữ; ưu tiên: nhãn, tên, lời nhắn, cột mốc, phím tắt. Chỗ thừa dành cho số ngày. */
    fun fit(
        widthDp: Int,
        heightDp: Int,
        fontScale: Float,
        names: Boolean,
        note: Boolean,
        meta: Boolean,
        actions: Boolean,
        digits: Int = 3,
        bottomStrip: Boolean = false,
    ): Fit {
        val compact = heightDp < COMPACT_HEIGHT_DP
        val padTop = if (compact) 4 else 12
        val padBottom = if (bottomStrip) padTop + 10 else padTop
        val widthCapSp = (widthDp - 24) / (digits * DIGIT_EM * fontScale)
        val room = heightDp - padTop - padBottom - TOP_GAP_DP
        val daysSp = minOf(if (compact) 22f else 30f, widthCapSp, room / (DAYS_LINE * fontScale))
        var left = room - daysSp * DAYS_LINE * fontScale
        fun take(wanted: Boolean, dp: Float): Boolean = (wanted && left >= dp).also { if (it) left -= dp }
        val fitLabel = take(true, LABEL_DP * fontScale)
        val fitNames = take(names && fitLabel, NAMES_DP * fontScale)
        val fitNote = take(note && fitLabel, NOTE_DP * fontScale)
        val fitMeta = take(meta && fitLabel, META_DP * fontScale)
        val fitActions = take(actions && fitLabel && widthDp >= MIN_ACTIONS_WIDTH_DP, ACTIONS_TEXT_DP * fontScale + ACTIONS_PAD_DP)
        val grown = daysSp + left.coerceAtLeast(0f) / (DAYS_LINE * fontScale)
        return Fit(fitLabel, fitNames, fitNote, fitMeta, fitActions, minOf(grown, 56f, widthCapSp), padTop, padBottom)
    }

    /** Bitmap cùng tỉ lệ với widget để khung viền không bị kéo méo. */
    fun bitmapSize(widthDp: Int, heightDp: Int): Pair<Int, Int> {
        val scale = minOf(2f, sqrt(MAX_BITMAP_PIXELS.toFloat() / (widthDp.toFloat() * heightDp)))
        return (widthDp * scale).toInt().coerceAtLeast(1) to (heightDp * scale).toInt().coerceAtLeast(1)
    }

    private val FIRST_NUMBER = Regex("\\d+")

    /**
     * [text] được app ghi lúc mở ("Còn 12 ngày · 400 ngày"); số đầu tiên được tính lại từ [dateIso] để widget không đứng yên
     * khi nhiều ngày không mở app. Đã qua ngày thì trả rỗng. Không có ngày hợp lệ thì giữ nguyên [text].
     */
    fun liveCountdown(text: String, dateIso: String, nowMs: Long): String {
        val target = runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { isLenient = false }.parse(dateIso)
        }.getOrNull() ?: return text
        val today = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val days = ((target.time - today) / 86_400_000.0).roundToInt() // làm tròn để ngày 23/25 giờ vẫn đúng
        return when {
            days < 0 -> ""
            days == 0 -> (if (text.startsWith("In ")) "Today" else "Hôm nay") + " · " + text.substringAfter(" · ")
            else -> FIRST_NUMBER.replaceFirst(text, days.toString())
        }
    }
}
