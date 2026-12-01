package com.example.update

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.shared.update.NOTICE_PERIOD_MS
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdateNoticeViewModelTest {

    private lateinit var store: UpdateNoticeStore
    private var clock = 10 * NOTICE_PERIOD_MS
    private var fetchCount = 0

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("update_notice", Context.MODE_PRIVATE).edit().clear().commit()
        store = UpdateNoticeStore(context)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun vm(
        installed: Int = 1,
        fetch: suspend () -> Int?,
    ) = UpdateNoticeViewModel(store, installed, { fetchCount++; fetch() }, { clock })

    @Test
    fun notDueDoesNotFetch() {
        store.setLastCheckMs(clock - (NOTICE_PERIOD_MS - 1))
        vm { 5 }.onResume()
        assertEquals(0, fetchCount)
    }

    @Test
    fun firstRunFetchesImmediately() {
        vm { 5 }.onResume()
        assertEquals(1, fetchCount)
    }

    @Test
    fun dueFetchesExactlyOnce() {
        store.setLastCheckMs(clock - NOTICE_PERIOD_MS)
        vm { 5 }.onResume()
        assertEquals(1, fetchCount)
    }

    @Test
    fun repeatedResumeWhileRunningFetchesOnce() {
        val gate = CompletableDeferred<Int?>()
        val v = vm { gate.await() }
        v.onResume()
        v.onResume()
        v.onResume()
        assertEquals(1, fetchCount)
        gate.complete(5)
    }

    @Test
    fun successStoresVersionAndShowsCard() {
        val v = vm { 5 }
        v.onResume()
        assertEquals(5, store.storeVersion())
        assertEquals(clock, store.lastCheckMs())
        assertTrue(v.visible.value)
    }

    @Test
    fun nullResultClearsVersionAndWritesLastCheck() {
        store.setStoreVersion(9)
        val v = vm { null }
        v.onResume()
        assertNull(store.storeVersion())
        assertEquals(clock, store.lastCheckMs())
        assertFalse(v.visible.value)
    }

    @Test
    fun closeDuringCheckKeepsCardHiddenAfterResult() {
        val gate = CompletableDeferred<Int?>()
        store.setStoreVersion(5)
        val v = vm { gate.await() }
        assertTrue(v.visible.value)
        v.onResume()
        v.close()
        assertFalse(v.visible.value)
        assertEquals(NOTICE_MIN, store.dismissedFor())
        gate.complete(6)
        assertEquals(6, store.storeVersion())
        assertEquals(clock, store.lastCheckMs())
        assertFalse(v.visible.value)
    }

    @Test
    fun runningFlagReleasedAfterSuccess() = assertRefetchAfter { 5 }

    @Test
    fun runningFlagReleasedAfterError() = assertRefetchAfter { error("boom") }

    @Test
    fun runningFlagReleasedAfterCancel() = assertRefetchAfter { throw CancellationException("c") }

    private fun assertRefetchAfter(fetch: suspend () -> Int?) {
        val v = vm(fetch = fetch)
        v.onResume()
        assertEquals(1, fetchCount)
        clock += NOTICE_PERIOD_MS
        v.onResume()
        assertEquals(2, fetchCount)
    }

    @Test
    fun errorKeepsStoredVersionAndWritesLastCheck() {
        store.setStoreVersion(5)
        val v = vm { error("offline") }
        v.onResume()
        assertEquals(5, store.storeVersion())
        assertEquals(clock, store.lastCheckMs())
        assertTrue(v.visible.value)
    }

    @Test
    fun cancelWritesNothing() {
        store.setStoreVersion(5)
        vm { throw CancellationException("c") }.onResume()
        assertNull(store.lastCheckMs())
        assertEquals(5, store.storeVersion())
    }

    @Test
    fun closeHidesAndPersists() {
        store.setStoreVersion(5)
        val v = vm { 5 }
        assertTrue(v.visible.value)
        v.close()
        assertFalse(v.visible.value)
        assertEquals(NOTICE_MIN, store.dismissedFor())
    }

    @Test
    fun installedAtMinNeverShows() {
        store.setStoreVersion(9)
        assertFalse(vm(installed = NOTICE_MIN) { 9 }.visible.value)
    }

    @Test
    fun storeBelowMinDoesNotShow() {
        store.setStoreVersion(NOTICE_MIN - 1)
        assertFalse(vm { null }.visible.value)
    }
}
