package com.example.di

import android.content.Context
import com.example.data.board.BoardFirestoreOps
import com.example.data.board.BoardWidgetCache
import com.example.data.board.CoupleBoardRepository
import com.example.data.board.FirestoreCoupleBoardRepository
import com.example.data.board.PushTokenRegistrar
import com.example.data.cloud.AndroidCloudFunctionsClient
import com.example.widget.CoupleBoardWidgetProvider
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/** Process-wide couple-board singletons. One cache instance so the clear-generation is shared by every writer. */
internal object BoardServiceLocator {
    private var repository: CoupleBoardRepository? = null
    private var cache: BoardWidgetCache? = null
    private var registrar: PushTokenRegistrar? = null

    /** Null when Firebase is not configured (pattern: [RemoteSyncServiceLocator]). */
    @Synchronized
    fun repository(ctx: Context): CoupleBoardRepository? {
        if (FirebaseApp.getApps(ctx).isEmpty()) return null
        val app = ctx.applicationContext
        return repository ?: FirestoreCoupleBoardRepository(
            ops = BoardFirestoreOps.real(FirebaseFirestore.getInstance()),
            functions = AndroidCloudFunctionsClient(),
            cache = widgetCache(ctx),
            onCached = { CoupleBoardWidgetProvider.refresh(app) },
        ).also { repository = it }
    }

    @Synchronized
    fun widgetCache(ctx: Context): BoardWidgetCache {
        val app = ctx.applicationContext
        return cache ?: BoardWidgetCache(
            app.filesDir,
            currentUid = {
                if (FirebaseApp.getApps(app).isEmpty()) null else FirebaseAuth.getInstance().currentUser?.uid
            },
        ).also { cache = it }
    }

    @Synchronized
    fun registrar(ctx: Context): PushTokenRegistrar =
        registrar ?: PushTokenRegistrar(
            // Firestore is only touched when a token is actually written.
            write = { uid, id, data ->
                FirebaseFirestore.getInstance().document("users/$uid/pushTokens/$id").set(data).await()
            },
            serverTimestamp = { FieldValue.serverTimestamp() },
        ).also { registrar = it }
}
