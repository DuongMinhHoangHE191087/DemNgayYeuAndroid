package com.example.data.ai

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.example.shared.ai.GeminiModelCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalGeminiApiKeyStoreTest {

    private lateinit var prefs: SharedPreferences
    private lateinit var store: LocalGeminiApiKeyStore
    private val cipher = FallbackAesGcmCipher()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        prefs = context.getSharedPreferences("test_byok_gemini_secure", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        store = LocalGeminiApiKeyStore(
            prefs = prefs,
            cipher = cipher,
            clock = { 1_700_000_000_000L },
        )
    }

    @Test
    fun initialEmptyState() {
        assertNull(store.getApiKey())
        assertNull(store.readKey())
        assertFalse(store.hasKeyFlow.value)
        assertEquals("", store.maskedPreviewFlow.value)
        assertEquals(GeminiModelCatalog.DEFAULT_MODEL_ID, store.getSelectedModel())
        assertEquals(GeminiModelCatalog.DEFAULT_MODEL_ID, store.selectedModelFlow.value)
    }

    @Test
    fun saveApiKeyEncryptsAndUpdatesState() {
        val rawKey = "AIzaSyD-1234567890abcdefghijklmnopqrstuv"
        store.saveApiKey(rawKey)

        assertTrue(store.hasKeyFlow.value)
        assertEquals(rawKey, store.getApiKey())
        assertEquals(rawKey, store.readKey())

        // Masked preview should hide the middle characters
        val masked = store.maskedPreviewFlow.value
        assertTrue(masked.startsWith("AIza"))
        assertTrue(masked.contains("••••"))
        assertTrue(masked.endsWith("stuv"))
        assertFalse(masked.contains("1234567890"))

        // Security invariant: plain text key is NEVER stored raw in SharedPreferences
        val rawStoredPref = prefs.getString("encrypted_gemini_key", null)
        assertNotNull(rawStoredPref)
        assertNotEquals(rawKey, rawStoredPref)
        assertTrue(rawStoredPref!!.contains(":"))
    }

    @Test
    fun clearApiKeyRemovesStoredKeyAndResetsFlows() {
        val rawKey = "AIzaSyD-testKey123456789"
        store.saveApiKey(rawKey)
        assertTrue(store.hasKeyFlow.value)

        store.clearApiKey()

        assertNull(store.getApiKey())
        assertFalse(store.hasKeyFlow.value)
        assertEquals("", store.maskedPreviewFlow.value)
        assertNull(prefs.getString("encrypted_gemini_key", null))
    }

    @Test
    fun saveBlankKeyClearsStoredKey() {
        store.saveApiKey("AIzaSyD-existing")
        assertTrue(store.hasKeyFlow.value)

        store.saveApiKey("   ")
        assertNull(store.getApiKey())
        assertFalse(store.hasKeyFlow.value)
    }

    @Test
    fun modelSelectionAndSanitization() {
        assertEquals("gemini-2.5-flash", store.getSelectedModel())

        store.saveSelectedModel("gemini-2.5-pro")
        assertEquals("gemini-2.5-pro", store.getSelectedModel())
        assertEquals("gemini-2.5-pro", store.selectedModelFlow.value)

        // Invalid model string falls back to default
        store.saveSelectedModel("invalid/injection\nmodel")
        assertEquals("gemini-2.5-flash", store.getSelectedModel())
    }

    @Test
    fun markVerifiedRoundtrip() {
        assertEquals(0L, store.getLastVerifiedEpochMs())
        store.markVerified(1_700_500_000_000L)
        assertEquals(1_700_500_000_000L, store.getLastVerifiedEpochMs())
    }

    @Test
    fun corruptCiphertextSelfHealsGracefully() {
        prefs.edit().putString("encrypted_gemini_key", "invalid_base64:corrupt_data").commit()

        val retrieved = store.getApiKey()
        assertNull(retrieved)
        assertFalse(store.hasKeyFlow.value)
        assertNull(prefs.getString("encrypted_gemini_key", null))
    }
}
