package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build

enum class PinWidgetResult {
    REQUESTED,
    UNSUPPORTED_LAUNCHER,
}

/**
 * Helper launching the Android system "Add Home-Screen Widget" sheet (API 26+)
 * for both the Love Counter widget and the Couple Board widget.
 */
object WidgetPinHelper {
    fun requestPinCoupleWidget(context: Context): PinWidgetResult =
        requestPin(context, CoupleWidgetProvider::class.java)

    fun requestPinBoardWidget(context: Context): PinWidgetResult =
        requestPin(context, CoupleBoardWidgetProvider::class.java)

    private fun requestPin(context: Context, providerClass: Class<*>): PinWidgetResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return PinWidgetResult.UNSUPPORTED_LAUNCHER
        }
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) {
            return PinWidgetResult.UNSUPPORTED_LAUNCHER
        }
        val provider = ComponentName(context, providerClass)
        val ok = runCatching { manager.requestPinAppWidget(provider, null, null) }.getOrDefault(false)
        return if (ok) PinWidgetResult.REQUESTED else PinWidgetResult.UNSUPPORTED_LAUNCHER
    }
}
