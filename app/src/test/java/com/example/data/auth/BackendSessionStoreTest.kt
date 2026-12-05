package com.example.data.auth

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackendSessionStoreTest {

    private var nowMs = 1_000_000L
    private lateinit var store: BackendSessionStore

    @Before
    fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences("backend_session_test", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        store = BackendSessionStore(prefs = prefs, clock = { nowMs })
    }

    @Test
    fun saveAndAutoRefreshBeforeExpiryAndClear() = runBlocking {
        val initial = BackendAuthSession(
            accessToken = "acc_1",
            refreshToken = "ref_1",
            expiresAtMs = nowMs + 300_000L,
            uid = "u_1",
            email = "a@b.com",
            displayName = "Minh",
            emailVerified = true,
        )
        store.save(initial)
        assertEquals("acc_1", store.currentSession()?.accessToken)

        var refreshedCalls = 0
        val valid = store.getValidAccessToken {
            refreshedCalls++
            null
        }
        assertEquals("acc_1", valid)
        assertEquals(0, refreshedCalls)

        // Move within 60s expiry window -> triggers refresh
        nowMs = initial.expiresAtMs - 10_000L
        val rotated = store.getValidAccessToken { rt ->
            refreshedCalls++
            assertEquals("ref_1", rt)
            initial.copy(accessToken = "acc_2", refreshToken = "ref_2", expiresAtMs = nowMs + 600_000L)
        }
        assertEquals(1, refreshedCalls)
        assertEquals("acc_2", rotated)
        assertEquals("acc_2", store.currentSession()?.accessToken)

        store.clear()
        assertNull(store.currentSession())
    }
}
