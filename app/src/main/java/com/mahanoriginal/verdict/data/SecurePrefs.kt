package com.mahanoriginal.verdict.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.mahanoriginal.verdict.domain.AppLanguage
import com.mahanoriginal.verdict.domain.AppSettings
import com.mahanoriginal.verdict.domain.TranscribeEndpointMode
import com.mahanoriginal.verdict.domain.VoiceEnginePreference

class SecurePrefs(context: Context) {

    private val appContext = context.applicationContext

    private val encryptedPrefs: SharedPreferences by lazy { createEncryptedPrefs() }
    private val settingsPrefs: SharedPreferences by lazy {
        appContext.getSharedPreferences(SETTINGS_FILE, Context.MODE_PRIVATE)
    }

    private fun createEncryptedPrefs(): SharedPreferences {
        return try {
            buildEncryptedPrefs()
        } catch (_: Exception) {
            try {
                appContext.deleteSharedPreferences(SECURE_FILE)
                buildEncryptedPrefs()
            } catch (_: Exception) {
                // Keystore genuinely broken: fall back to plain private prefs so the
                // app launches instead of crash-looping. Key stays on-device only.
                appContext.getSharedPreferences(SECURE_FILE + "_fallback", Context.MODE_PRIVATE)
            }
        }
    }

    private fun buildEncryptedPrefs(): SharedPreferences {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            appContext,
            SECURE_FILE,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun saveApiKey(rawKey: String) {
        encryptedPrefs.edit().putString(KEY_API_KEY, rawKey.trim()).apply()
    }

    fun getApiKey(): String? =
        encryptedPrefs.getString(KEY_API_KEY, null)?.trim()?.takeIf { it.isNotEmpty() }

    fun hasApiKey(): Boolean = getApiKey() != null

    fun getMaskedApiKey(): String? {
        val key = getApiKey() ?: return null
        return if (key.length <= 6) "••••••" else "${key.take(4)}••••••••${key.takeLast(4)}"
    }

    fun clearApiKey() {
        encryptedPrefs.edit().remove(KEY_API_KEY).apply()
    }

    fun isOnboardingComplete(): Boolean =
        settingsPrefs.getBoolean(KEY_ONBOARDING_DONE, false) && hasApiKey()

    fun setOnboardingComplete(done: Boolean) {
        settingsPrefs.edit().putBoolean(KEY_ONBOARDING_DONE, done).apply()
    }

    fun loadSettings(): AppSettings {
        val langCode = settingsPrefs.getString(KEY_LANGUAGE, AppLanguage.EN.code)
        val lang = AppLanguage.entries.firstOrNull { it.code == langCode } ?: AppLanguage.EN

        val endpointName = settingsPrefs.getString(
            KEY_TRANSCRIBE_ENDPOINT_MODE,
            TranscribeEndpointMode.INTERACTIONS_FIRST.name
        )
        val endpointMode = TranscribeEndpointMode.entries.firstOrNull { it.name == endpointName }
            ?: TranscribeEndpointMode.INTERACTIONS_FIRST

        val voiceName = settingsPrefs.getString(
            KEY_VOICE_ENGINE,
            VoiceEnginePreference.GEMINI_TRANSCRIBE.name
        )
        val voiceEngine = VoiceEnginePreference.entries.firstOrNull { it.name == voiceName }
            ?: VoiceEnginePreference.GEMINI_TRANSCRIBE

        return AppSettings(
            language = lang,
            structuringModel = settingsPrefs.getString(KEY_STRUCTURING_MODEL, AppSettings.DEFAULT_STRUCTURING_MODEL)
                .orEmpty().ifBlank { AppSettings.DEFAULT_STRUCTURING_MODEL },
            decisionPrimaryModel = settingsPrefs.getString(KEY_DECISION_PRIMARY_MODEL, AppSettings.DEFAULT_DECISION_PRIMARY_MODEL)
                .orEmpty().ifBlank { AppSettings.DEFAULT_DECISION_PRIMARY_MODEL },
            decisionFallbackModel = settingsPrefs.getString(KEY_DECISION_FALLBACK_MODEL, AppSettings.DEFAULT_DECISION_FALLBACK_MODEL)
                .orEmpty().ifBlank { AppSettings.DEFAULT_DECISION_FALLBACK_MODEL },
            transcribeModel = settingsPrefs.getString(KEY_TRANSCRIBE_MODEL, AppSettings.DEFAULT_TRANSCRIBE_MODEL)
                .orEmpty().ifBlank { AppSettings.DEFAULT_TRANSCRIBE_MODEL },
            transcribeEndpointMode = endpointMode,
            voiceEngine = voiceEngine
        )
    }

    fun saveSettings(settings: AppSettings) {
        settingsPrefs.edit()
            .putString(KEY_LANGUAGE, settings.language.code)
            .putString(KEY_STRUCTURING_MODEL, settings.structuringModel.trim().ifBlank { AppSettings.DEFAULT_STRUCTURING_MODEL })
            .putString(KEY_DECISION_PRIMARY_MODEL, settings.decisionPrimaryModel.trim().ifBlank { AppSettings.DEFAULT_DECISION_PRIMARY_MODEL })
            .putString(KEY_DECISION_FALLBACK_MODEL, settings.decisionFallbackModel.trim().ifBlank { AppSettings.DEFAULT_DECISION_FALLBACK_MODEL })
            .putString(KEY_TRANSCRIBE_MODEL, settings.transcribeModel.trim().ifBlank { AppSettings.DEFAULT_TRANSCRIBE_MODEL })
            .putString(KEY_TRANSCRIBE_ENDPOINT_MODE, settings.transcribeEndpointMode.name)
            .putString(KEY_VOICE_ENGINE, settings.voiceEngine.name)
            .apply()
    }

    companion object {
        private const val SECURE_FILE = "verdict_secure_vault"
        private const val SETTINGS_FILE = "verdict_settings"
        private const val KEY_API_KEY = "gemini_api_key"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_LANGUAGE = "ui_language"
        private const val KEY_STRUCTURING_MODEL = "structuring_model"
        private const val KEY_DECISION_PRIMARY_MODEL = "decision_primary_model"
        private const val KEY_DECISION_FALLBACK_MODEL = "decision_fallback_model"
        private const val KEY_TRANSCRIBE_MODEL = "transcribe_model"
        private const val KEY_TRANSCRIBE_ENDPOINT_MODE = "transcribe_endpoint_mode"
        private const val KEY_VOICE_ENGINE = "voice_engine"
    }
}
