package com.example.data.board

import java.security.MessageDigest

/** Stores an FCM token under users/{uid}/pushTokens/{docId}; the writer is injected so no Firebase is needed here. */
class PushTokenRegistrar(
    private val write: suspend (uid: String, docId: String, data: Map<String, Any>) -> Unit,
    private val serverTimestamp: () -> Any,
) {
    suspend fun register(uid: String, token: String) {
        if (uid.isBlank() || token.isBlank()) return
        write(
            uid,
            docId(token),
            mapOf("token" to token, "platform" to "android", "updatedAt" to serverTimestamp()),
        )
    }

    companion object {
        fun docId(token: String): String =
            MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
                .take(32)
    }
}
