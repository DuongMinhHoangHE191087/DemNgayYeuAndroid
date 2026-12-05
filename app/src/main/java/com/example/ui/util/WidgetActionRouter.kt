package com.example.ui.util

import android.content.Intent
import com.example.shared.widget.WidgetQuickActionId
import com.example.ui.viewmodel.InLoveViewModel

/**
 * Maps home-screen widget quick-action clicks (`EXTRA_WIDGET_ACTION`) into
 * concrete [InLoveViewModel] tabs, dialogs, or screens.
 */
object WidgetActionRouter {
    const val EXTRA_WIDGET_ACTION = "com.example.inlove.EXTRA_WIDGET_ACTION"

    fun parseAction(intent: Intent?): WidgetQuickActionId? {
        val raw = intent?.getStringExtra(EXTRA_WIDGET_ACTION)?.trim()?.takeIf { it.isNotEmpty() }
            ?: return null
        return WidgetQuickActionId.entries.firstOrNull {
            it.actionKey.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true)
        }
    }

    fun handleIntent(
        intent: Intent?,
        viewModel: InLoveViewModel,
        onOpenBoard: () -> Unit,
    ) {
        val targetTab = intent?.getStringExtra("target_tab")
        when (targetTab) {
            "calendar" -> viewModel.setTab(2)
            "home" -> viewModel.setTab(0)
            "board" -> onOpenBoard()
            "gifts" -> viewModel.setTab(3)
        }

        val quickAction = parseAction(intent) ?: return
        when (quickAction) {
            WidgetQuickActionId.HOME -> viewModel.setTab(0)
            WidgetQuickActionId.ADD_MEMORY -> {
                viewModel.setTab(0)
                viewModel.openMemoryDialog()
            }
            WidgetQuickActionId.GIFTS -> viewModel.setTab(3)
            WidgetQuickActionId.BOARD -> onOpenBoard()
            WidgetQuickActionId.CALENDAR -> viewModel.setTab(2)
        }
        intent?.removeExtra(EXTRA_WIDGET_ACTION)
    }
}
