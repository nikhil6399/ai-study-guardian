package com.studyguardian.ai.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class PersonalAiKeyState(
    val activeProviderId: String = PROVIDER_GEMINI,
    val hasKey: Boolean = false,
    val maskedKey: String = "",
    val activeModel: String = "",
    val quotaPaused: Boolean = false,
    val setupSkipped: Boolean = false,
    val lastTestedStatus: String? = null
) {
    companion object {
        const val PROVIDER_GEMINI = "gemini"
    }
}

/**
 * Stores each student's personal AI provider API key strictly on-device encrypted with
 * Android Keystore (AES-256-GCM).
 *
 * Isolation & Privacy guarantees:
 * - Never uploaded to Firebase Auth, Cloud Firestore, or any developer server.
 * - Never printed in Logcat, crash reports, or analytics.
 * - Never shared across users/devices.
 */
class SecureAiKeyStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(loadStateSnapshot(PROVIDER_GEMINI))
    val state: StateFlow<PersonalAiKeyState> = _state.asStateFlow()

    fun saveApiKey(providerId: String = PROVIDER_GEMINI, rawKey: String, detectedModel: String? = null) {
        val trimmed = rawKey.trim()
        require(trimmed.isNotBlank()) { "API key cannot be blank." }
        val encrypted = encryptString(trimmed)
        prefs.edit()
            .putString(keyPref(providerId), encrypted)
            .putString(maskedPref(providerId), maskKey(trimmed))
            .putBoolean(quotaPausedPref(providerId), false)
            .putBoolean(KEY_SETUP_SKIPPED, false)
            .apply {
                if (!detectedModel.isNullOrBlank()) {
                    putString(modelPref(providerId), detectedModel)
                }
            }
            .apply()
        refreshState(providerId)
    }

    fun getApiKey(providerId: String = PROVIDER_GEMINI): String? {
        val encoded = prefs.getString(keyPref(providerId), null) ?: return null
        return runCatching { decryptString(encoded) }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    fun hasApiKey(providerId: String = PROVIDER_GEMINI): Boolean =
        !prefs.getString(keyPref(providerId), null).isNullOrBlank()

    fun removeApiKey(providerId: String = PROVIDER_GEMINI) {
        prefs.edit()
            .remove(keyPref(providerId))
            .remove(maskedPref(providerId))
            .remove(modelPref(providerId))
            .remove(quotaPausedPref(providerId))
            .remove(lastStatusPref(providerId))
            .apply()
        refreshState(providerId)
    }

    fun setDetectedModel(providerId: String = PROVIDER_GEMINI, modelName: String) {
        prefs.edit().putString(modelPref(providerId), modelName).apply()
        refreshState(providerId)
    }

    fun getDetectedModel(providerId: String = PROVIDER_GEMINI): String? =
        prefs.getString(modelPref(providerId), null)?.takeIf { it.isNotBlank() }

    fun setQuotaPaused(providerId: String = PROVIDER_GEMINI, paused: Boolean, statusNote: String? = null) {
        prefs.edit()
            .putBoolean(quotaPausedPref(providerId), paused)
            .apply {
                if (statusNote != null) putString(lastStatusPref(providerId), statusNote)
            }
            .apply()
        refreshState(providerId)
    }

    fun isQuotaPaused(providerId: String = PROVIDER_GEMINI): Boolean =
        prefs.getBoolean(quotaPausedPref(providerId), false)

    fun setLastTestStatus(providerId: String = PROVIDER_GEMINI, status: String?) {
        prefs.edit().apply {
            if (status == null) remove(lastStatusPref(providerId))
            else putString(lastStatusPref(providerId), status)
        }.apply()
        refreshState(providerId)
    }

    fun markSetupSkipped(skipped: Boolean = true) {
        prefs.edit().putBoolean(KEY_SETUP_SKIPPED, skipped).apply()
        refreshState(PROVIDER_GEMINI)
    }

    fun isSetupSkipped(): Boolean = prefs.getBoolean(KEY_SETUP_SKIPPED, false)

    fun clearAllOnSignOutOrWipe() {
        prefs.edit().clear().apply()
        refreshState(PROVIDER_GEMINI)
    }

    private fun refreshState(providerId: String) {
        _state.value = loadStateSnapshot(providerId)
    }

    private fun loadStateSnapshot(providerId: String): PersonalAiKeyState {
        val hasKey = hasApiKey(providerId)
        val masked = prefs.getString(maskedPref(providerId), "") ?: ""
        val model = prefs.getString(modelPref(providerId), "") ?: ""
        val paused = prefs.getBoolean(quotaPausedPref(providerId), false)
        val skipped = prefs.getBoolean(KEY_SETUP_SKIPPED, false)
        val lastStatus = prefs.getString(lastStatusPref(providerId), null)
        return PersonalAiKeyState(
            activeProviderId = providerId,
            hasKey = hasKey,
            maskedKey = masked,
            activeModel = model,
            quotaPaused = paused,
            setupSkipped = skipped,
            lastTestedStatus = lastStatus
        )
    }

    private fun encryptString(plainText: String): String {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey())
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val combined = ByteArray(1 + iv.size + cipherBytes.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(cipherBytes, 0, combined, 1 + iv.size, cipherBytes.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decryptString(encoded: String): String {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        val ivLen = combined[0].toInt() and 0xFF
        val iv = combined.copyOfRange(1, 1 + ivLen)
        val cipherBytes = combined.copyOfRange(1 + ivLen, combined.size)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        val spec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateAesKey(), spec)
        val plainBytes = cipher.doFinal(cipherBytes)
        return String(plainBytes, StandardCharsets.UTF_8)
    }

    private fun getOrCreateAesKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        const val PROVIDER_GEMINI = PersonalAiKeyState.PROVIDER_GEMINI
        private const val PREFS_NAME = "guardian_secure_ai_keys"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "study_guardian_byok_aes_key_v1"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val KEY_SETUP_SKIPPED = "byok_setup_skipped"

        private fun keyPref(providerId: String) = "enc_key_$providerId"
        private fun maskedPref(providerId: String) = "masked_key_$providerId"
        private fun modelPref(providerId: String) = "active_model_$providerId"
        private fun quotaPausedPref(providerId: String) = "quota_paused_$providerId"
        private fun lastStatusPref(providerId: String) = "last_status_$providerId"

        fun maskKey(raw: String): String {
            val trimmed = raw.trim()
            return if (trimmed.length <= 8) {
                "••••••••"
            } else {
                "${trimmed.take(4)}••••••••${trimmed.takeLast(4)}"
            }
        }
    }
}
