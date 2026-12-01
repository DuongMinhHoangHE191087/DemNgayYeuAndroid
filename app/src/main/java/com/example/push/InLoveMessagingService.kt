package com.example.push

import com.example.di.BoardServiceLocator
import com.example.widget.CoupleBoardWidgetProvider
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/** Receives FCM board pushes and token refreshes. The manifest declares it not exported. */
class InLoveMessagingService : FirebaseMessagingService() {
    private fun uid(): String? = currentUid(applicationContext)

    override fun onNewToken(token: String) {
        val uid = uid() ?: return
        val app = applicationContext
        registrationScope.launch {
            registerTokenIfSignedIn(uid, { currentUid(app) }) {
                BoardServiceLocator.registrar(app).register(uid, token)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val ctx = applicationContext
        val handler = BoardPushHandler(
            repo = BoardServiceLocator.repository(ctx),
            cache = BoardServiceLocator.widgetCache(ctx),
            refreshWidget = { CoupleBoardWidgetProvider.refresh(ctx) },
            notify = { kind -> showBoardNotification(ctx, kind) },
        )
        // FCM gives this worker thread about 20 s; stop well before that.
        runBlocking { withTimeoutOrNull(8000) { handler.handle(message.data, uid()) } }
    }

    internal companion object {
        // Process-owned: a service can be destroyed right after onNewToken, which must not drop the registration.
        val registrationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private fun currentUid(ctx: android.content.Context): String? =
            if (FirebaseApp.getApps(ctx).isEmpty()) null else FirebaseAuth.getInstance().currentUser?.uid
    }
}

/** Registers only if [expectedUid] is still the signed-in account when the work starts. Best effort. */
internal suspend fun registerTokenIfSignedIn(expectedUid: String, currentUid: () -> String?, register: suspend () -> Unit) {
    if (currentUid() != expectedUid) return
    try {
        register()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // The token is registered again on the next sign-in or token change.
    }
}
