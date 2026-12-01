package com.example.update

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdateNoticeStoreTest {

    private lateinit var context: Context
    private lateinit var raw: SharedPreferences
    private lateinit var store: UpdateNoticeStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        raw = context.getSharedPreferences("update_notice", Context.MODE_PRIVATE)
        raw.edit().clear().apply()
        store = UpdateNoticeStore(context)
    }

    @Test
    fun freshStoreReturnsNullForAll() {
        assertNull(store.lastCheckMs())
        assertNull(store.storeVersion())
        assertNull(store.dismissedFor())
    }

    @Test
    fun setThenReadEachValue() {
        store.setLastCheckMs(1_700_000_000_000L)
        store.setStoreVersion(42)
        store.setDismissedFor(41)
        assertEquals(1_700_000_000_000L, store.lastCheckMs())
        assertEquals(42, store.storeVersion())
        assertEquals(41, store.dismissedFor())
    }

    @Test
    fun zeroValuesAreNotTreatedAsAbsent() {
        store.setLastCheckMs(0L)
        store.setStoreVersion(0)
        store.setDismissedFor(0)
        assertEquals(0L, store.lastCheckMs())
        assertEquals(0, store.storeVersion())
        assertEquals(0, store.dismissedFor())
    }

    @Test
    fun clearStoreVersionReturnsNull() {
        store.setStoreVersion(7)
        store.clearStoreVersion()
        assertNull(store.storeVersion())
    }

    @Test
    fun secondInstanceSeesValuesOfFirst() {
        store.setLastCheckMs(5L)
        store.setStoreVersion(6)
        store.setDismissedFor(7)
        val other = UpdateNoticeStore(context)
        assertEquals(5L, other.lastCheckMs())
        assertEquals(6, other.storeVersion())
        assertEquals(7, other.dismissedFor())
    }

    @Test
    fun valuesLiveUnderExactPrefsKeys() {
        store.setLastCheckMs(11L)
        store.setStoreVersion(12)
        store.setDismissedFor(13)
        assertEquals(11L, raw.getLong("notice_last_check_ms", -1L))
        assertEquals(12, raw.getInt("notice_store_version", -1))
        assertEquals(13, raw.getInt("notice_dismissed_for", -1))
    }
}
