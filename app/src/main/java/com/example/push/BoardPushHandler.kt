package com.example.push

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.board.BoardFetch
import com.example.data.board.BoardWidgetCache
import com.example.data.board.CoupleBoardRepository
import com.example.ui.util.AppLanguage
import com.example.ui.util.LocaleManager

/**
 * Handles a "board" data push: refreshes the widget cache, then (unless silent) shows one notification.
 * Free of Android types so it can be unit-tested; [refreshWidget] and [notify] are injected.
 */
class BoardPushHandler(
    private val repo: CoupleBoardRepository?,
    private val cache: BoardWidgetCache,
    private val refreshWidget: () -> Unit,
    private val notify: (kind: String) -> Unit,
) {
    suspend fun handle(data: Map<String, String>, currentUid: String?) {
        val relId = data["relId"]
        if (data["type"] != "board" || relId.isNullOrBlank() || currentUid == null) return
        val kind = data["kind"] ?: "board"
        val silent = data["silent"] == "1"
        val gen = cache.generation()
        when (val r = repo?.fetch(relId) ?: BoardFetch.Unavailable) {
            is BoardFetch.Found -> {
                val doc = r.doc
                // A missing board has nothing to cache; the notification still tells the user.
                if (doc != null && !cache.writeIfCurrent(gen, relId, currentUid, doc)) return
                refreshWidget()
                if (!silent) notify(kind)
            }
            BoardFetch.Denied -> {
                cache.clear(onlyRelId = relId)
                refreshWidget()
            }
            BoardFetch.Unavailable -> if (!silent) notify(kind)
        }
    }
}

private const val BOARD_CHANNEL_ID = "couple_board"
private const val BOARD_NOTIFICATION_ID = 0xB0A2D

/** Shows the single, replaceable board notification. Skips quietly when notifications are not allowed. */
internal fun showBoardNotification(context: Context, kind: String) {
    val manager = NotificationManagerCompat.from(context)
    if (!manager.areNotificationsEnabled()) return
    if (Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED
    ) {
        return
    }
    val en = LocaleManager.getInitialLanguage(context) == AppLanguage.EN
    val title = if (en) "Couple Board" else "Bảng Đen Đôi"
    manager.createNotificationChannel(
        NotificationChannelCompat.Builder(BOARD_CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
            .setName(title)
            .build(),
    )
    val body = when {
        kind == "reaction" && en -> "Your partner reacted on the board"
        kind == "reaction" -> "Người ấy vừa thả cảm xúc lên bảng đen"
        en -> "Your partner just wrote on the board"
        else -> "Người ấy vừa viết lên bảng đen"
    }
    val open = PendingIntent.getActivity(
        context,
        BOARD_NOTIFICATION_ID,
        Intent(context, MainActivity::class.java).putExtra("target_tab", "board"),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    val notification = NotificationCompat.Builder(context, BOARD_CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_heart)
        .setContentTitle(title)
        .setContentText(body)
        .setContentIntent(open)
        .setAutoCancel(true)
        .setColor(0xFFFF4081.toInt())
        .build()
    manager.notify(BOARD_NOTIFICATION_ID, notification)
}
