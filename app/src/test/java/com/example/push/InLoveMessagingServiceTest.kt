package com.example.push

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InLoveMessagingServiceTest {

    @Test
    fun tokenRegisteredWhileSameAccountSignedIn() = runTest {
        var registered = 0
        registerTokenIfSignedIn("u1", { "u1" }) { registered++ }
        assertEquals(1, registered)
    }

    @Test
    fun tokenSkippedWhenAccountChangedOrSignedOut() = runTest {
        var registered = 0
        registerTokenIfSignedIn("u1", { "u2" }) { registered++ }
        registerTokenIfSignedIn("u1", { null }) { registered++ }
        assertEquals(0, registered)
    }

    @Test
    fun failingRegistrationIsSwallowed() = runTest {
        registerTokenIfSignedIn("u1", { "u1" }) { error("offline") }
    }

    @Test
    fun registrationScopeOutlivesAnyService() {
        // F15: the scope is process-owned, so a service's onDestroy cannot cancel a pending registration.
        assertTrue(InLoveMessagingService.registrationScope.coroutineContext[kotlinx.coroutines.Job]!!.isActive)
    }
}
