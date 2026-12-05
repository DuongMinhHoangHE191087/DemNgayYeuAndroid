package com.example.data.auth

import android.content.SharedPreferences
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class BackendAuthSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMs: Long,
    val uid: String,
    val email: String,
    val displayName: String,
    val emailVerified: Boolean,
)

/**
 * Thread-safe local persistence for app-backend Supabase SSO tokens.
 * Automatically refreshes the access token when within 60s of expiry.
 */
class BackendSessionStore(
    private val prefs: SharedPreferences,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private val refreshMutex = Mutex()

    fun currentSession(): BackendAuthSession? {
        val access = prefs.getString(KEY_ACCESS, null)?.takeIf { it.isNotBlank() } ?: return null
        val refresh = prefs.getString(KEY_REFRESH, null)?.takeIf { it.isNotBlank() } ?: return null
        val uid = prefs.getString(KEY_UID, null)?.takeIf { it.isNotBlank() } ?: return null
        return BackendAuthSession(
            accessToken = access,
            refreshToken = refresh,
            expiresAtMs = prefs.getLong(KEY_EXPIRES_AT, 0L),
            uid = uid,
            email = prefs.getString(KEY_EMAIL, "").orEmpty(),
            displayName = prefs.getString(KEY_NAME, "").orEmpty(),
            emailVerified = prefs.getBoolean(KEY_VERIFIED, false),
        )
    }

    fun save(session: BackendAuthSession) {
        prefs.edit()
            .putString(KEY_ACCESS, session.accessToken)
            .putString(KEY_REFRESH, session.refreshToken)
            .putLong(KEY_EXPIRES_AT, session.expiresAtMs)
            .putString(KEY_UID, session.uid)
            .putString(KEY_EMAIL, session.email.trim().lowercase())
            .putString(KEY_NAME, session.displayName.trim())
            .putBoolean(KEY_VERIFIED, session.emailVerified)
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    suspend fun getValidAccessToken(
        refresher: suspend (String) -> BackendAuthSession?,
    ): String? {
        val current = currentSession() ?: return null
        val now = clock()
        if (current.expiresAtMs > now + REFRESH_LEEWAY_MS) {
            return current.accessToken
        }
        return refreshMutex.withLock {
            val latest = currentSession() ?: return@withLock null
            if (latest.expiresAtMs > clock() + REFRESH_LEEWAY_MS) {
                return@withLock latest.accessToken
            }
            val refreshed = runCatching { refresher(latest.refreshToken) }.getOrNull()
            if (refreshed != null) {
                save(refreshed)
                refreshed.accessToken
            } else {
                // Keep cached session if expiry hasn't strictly passed; clear if already expired
                if (latest.expiresAtMs > clock()) latest.accessToken else {
                    clear()
                    null
                }
            }
        }
    }

    companion object {
        const val PREFS_NAME = "inlove_backend_session"
        private const val KEY_ACCESS = "access_token"
        private const val KEY_REFRESH = "refresh_token"
        private const val KEY_EXPIRES_AT = "expires_at_ms"
        private const val KEY_UID = "uid"
        private const val KEY_EMAIL = "email"
        private const val KEY_NAME = "display_name"
        private const val KEY_VERIFIED = "email_verified"
        private const val REFRESH_LEEWAY_MS = 60_000L
    }
}
