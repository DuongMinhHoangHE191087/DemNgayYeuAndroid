package com.example.data.ai

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.shared.ai.GeminiModelCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface ByokKeyCipher {
    fun encrypt(plainText: String): String
    fun decrypt(cipherText: String): String?
}

/**
 * Android Keystore AES-256-GCM cipher for protecting user-provided API keys at rest.
 *
 * Invariants:
 * - Uses 256-bit AES in GCM mode with 128-bit authentication tag and random 12-byte IV per encryption.
 * - Hardware-backed keystore when available on device.
 * - Never prints or logs plain text key.
 * - Catches KeyStore / AEAD exceptions gracefully without crashing.
 */
class AndroidKeystoreAesGcmCipher(
    private val keyAlias: String = DEFAULT_KEY_ALIAS,
) : ByokKeyCipher {

    private val secureRandom = SecureRandom()

    override fun encrypt(plainText: String): String {
        val secretKey = getOrCreateSecretKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val iv = ByteArray(GCM_IV_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
        val spec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, spec)

        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val cipherBase64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        return "$ivBase64:$cipherBase64"
    }

    override fun decrypt(cipherText: String): String? {
        val parts = cipherText.split(':')
        if (parts.size != 2) return null

        return runCatching {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val cipherBytes = Base64.decode(parts[1], Base64.NO_WRAP)
            val secretKey = getOrCreateSecretKey()

            val cipher = Cipher.getInstance(TRANSFORMATION)
            val spec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)

            val plainBytes = cipher.doFinal(cipherBytes)
            String(plainBytes, Charsets.UTF_8)
        }.getOrNull()
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val builder = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)

        keyGenerator.init(builder.build())
        return keyGenerator.generateKey()
    }

    companion object {
        const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        const val DEFAULT_KEY_ALIAS = "inlove_byok_gemini_aes256_gcm_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_LENGTH_BYTES = 12
        const val GCM_TAG_LENGTH_BITS = 128
    }
}

/**
 * Local-only secure storage for user BYOK Gemini API key and selected model.
 *
 * Strict Privacy & Security Invariants:
 * - NEVER sent to InLove servers or Cloud Functions.
 * - NEVER stored in Room DB or synchronized to Firestore.
 * - NEVER logged or printed in crash reports.
 * - Stored encrypted with AES-256-GCM in private [SharedPreferences].
 */
class LocalGeminiApiKeyStore(
    private val prefs: SharedPreferences,
    private val cipher: ByokKeyCipher,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {

    constructor(
        context: Context,
        cipher: ByokKeyCipher = createDefaultCipher(),
        clock: () -> Long = { System.currentTimeMillis() },
    ) : this(
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
        cipher = cipher,
        clock = clock,
    )

    private val _hasKeyFlow = MutableStateFlow(hasValidKeyStored())
    val hasKeyFlow: StateFlow<Boolean> = _hasKeyFlow.asStateFlow()

    private val _maskedPreviewFlow = MutableStateFlow(computeMaskedPreview())
    val maskedPreviewFlow: StateFlow<String> = _maskedPreviewFlow.asStateFlow()

    private val _selectedModelFlow = MutableStateFlow(getSelectedModel())
    val selectedModelFlow: StateFlow<String> = _selectedModelFlow.asStateFlow()

    fun getApiKey(): String? {
        val encrypted = prefs.getString(KEY_ENCRYPTED_API_KEY, null)?.takeIf { it.isNotEmpty() }
            ?: return null

        val decrypted = cipher.decrypt(encrypted)?.trim()?.takeIf { it.isNotEmpty() }
        if (decrypted == null) {
            // Corrupt or invalidated Keystore entry: safely self-heal
            clearApiKey()
            return null
        }
        return decrypted
    }

    fun readKey(): String? = getApiKey()

    fun saveApiKey(rawKey: String) {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            clearApiKey()
            return
        }

        val encrypted = cipher.encrypt(trimmed)
        prefs.edit()
            .putString(KEY_ENCRYPTED_API_KEY, encrypted)
            .apply()

        _hasKeyFlow.value = true
        _maskedPreviewFlow.value = GeminiModelCatalog.maskApiKey(trimmed)
    }

    fun saveKey(rawKey: String) = saveApiKey(rawKey)

    fun clearApiKey() {
        prefs.edit()
            .remove(KEY_ENCRYPTED_API_KEY)
            .remove(KEY_LAST_VERIFIED_EPOCH_MS)
            .apply()

        _hasKeyFlow.value = false
        _maskedPreviewFlow.value = ""
    }

    fun clearKey() = clearApiKey()

    fun getSelectedModel(): String {
        val stored = prefs.getString(KEY_SELECTED_MODEL, null)
        return stored?.takeIf { it.isNotBlank() } ?: GeminiModelCatalog.DEFAULT_MODEL_ID
    }

    fun saveSelectedModel(model: String) {
        val sanitized = GeminiModelCatalog.sanitizeModelId(model)
        prefs.edit().putString(KEY_SELECTED_MODEL, sanitized).apply()
        _selectedModelFlow.value = sanitized
    }

    fun saveModelId(modelId: String) = saveSelectedModel(modelId)

    fun markVerified(epochMs: Long = clock()) {
        prefs.edit().putLong(KEY_LAST_VERIFIED_EPOCH_MS, epochMs).apply()
    }

    fun getLastVerifiedEpochMs(): Long =
        prefs.getLong(KEY_LAST_VERIFIED_EPOCH_MS, 0L)

    private fun hasValidKeyStored(): Boolean =
        prefs.getString(KEY_ENCRYPTED_API_KEY, null)?.isNotBlank() == true

    private fun computeMaskedPreview(): String {
        val plain = getApiKey()
        return GeminiModelCatalog.maskApiKey(plain)
    }

    companion object {
        const val PREFS_NAME = "inlove_byok_gemini_secure"
        private const val KEY_ENCRYPTED_API_KEY = "encrypted_gemini_key"
        private const val KEY_SELECTED_MODEL = "selected_gemini_model"
        private const val KEY_LAST_VERIFIED_EPOCH_MS = "last_verified_epoch_ms"

        fun createDefaultCipher(): ByokKeyCipher =
            try {
                AndroidKeystoreAesGcmCipher()
            } catch (_: Throwable) {
                // Fallback for JVM test environments without AndroidKeyStore provider
                FallbackAesGcmCipher()
            }
    }
}

/**
 * Fallback software AES-GCM cipher used when AndroidKeyStore provider is unavailable
 * (e.g., standard JVM unit test environments).
 */
internal class FallbackAesGcmCipher : ByokKeyCipher {
    private val keyBytes = ByteArray(32) { (it * 31 + 17).toByte() }
    private val secureRandom = SecureRandom()

    override fun encrypt(plainText: String): String {
        val secretKey = javax.crypto.spec.SecretKeySpec(keyBytes, "AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val iv = ByteArray(12).also { secureRandom.nextBytes(it) }
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return "${Base64.encodeToString(iv, Base64.NO_WRAP)}:${Base64.encodeToString(encrypted, Base64.NO_WRAP)}"
    }

    override fun decrypt(cipherText: String): String? {
        val parts = cipherText.split(':')
        if (parts.size != 2) return null
        return runCatching {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val encrypted = Base64.decode(parts[1], Base64.NO_WRAP)
            val secretKey = javax.crypto.spec.SecretKeySpec(keyBytes, "AES")
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }.getOrNull()
    }
}
