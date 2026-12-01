package com.example.update

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.testing.FakeAppUpdateManager
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdateNoticeCheckerTest {

    private lateinit var fake: FakeAppUpdateManager

    @Before
    fun setUp() {
        fake = FakeAppUpdateManager(ApplicationProvider.getApplicationContext())
    }

    // Task listeners fire on the main looper, so idle it while fetch() is suspended.
    private suspend fun fetchWith(manager: FakeAppUpdateManager): Int? = coroutineScope {
        val result = async(start = CoroutineStart.UNDISPATCHED) { UpdateNoticeChecker(manager).fetch() }
        shadowOf(Looper.getMainLooper()).idle()
        result.await()
    }

    @Test
    fun availableUpdateReturnsVersionCode() = runTest {
        fake.setUpdateAvailable(5)
        assertEquals(5, fetchWith(fake))
    }

    @Test
    fun noUpdateReturnsNull() = runTest {
        fake.setUpdateNotAvailable()
        assertNull(fetchWith(fake))
    }

    @Test
    fun failedTaskThrows() = runTest {
        val failing = object : FakeAppUpdateManager(ApplicationProvider.getApplicationContext()) {
            override fun getAppUpdateInfo(): Task<AppUpdateInfo> =
                Tasks.forException(IllegalStateException("boom"))
        }
        try {
            fetchWith(failing)
            fail("expected IllegalStateException")
        } catch (e: IllegalStateException) {
            assertEquals("boom", e.message)
        }
    }

    @Test
    fun fetchNeverStartsUpdateFlow() = runTest {
        fake.setUpdateAvailable(5)
        fetchWith(fake)
        assertFalse(fake.isImmediateFlowVisible)
        assertFalse(fake.isConfirmationDialogVisible)
    }
}
