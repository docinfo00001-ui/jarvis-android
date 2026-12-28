package com.asad.jarvis.data.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.util.concurrent.atomic.AtomicBoolean

class SecurityManager(context: Context) {

    private val prefs: SharedPreferences = createEncryptedPrefs(context)
    val emergencyStopActive = AtomicBoolean(false)

    private fun createEncryptedPrefs(context: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "jarvis_secure_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Throwable) {
            context.getSharedPreferences("jarvis_fallback_prefs", Context.MODE_PRIVATE)
        }
    }

    var serviceEnabled: Boolean
        get() = prefs.getBoolean(KEY_SERVICE_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_SERVICE_ENABLED, value).apply()

    var wakeWord: String
        get() = prefs.getString(KEY_WAKE_WORD, "jarvis") ?: "jarvis"
        set(value) = prefs.edit().putString(KEY_WAKE_WORD, value.trim().lowercase()).apply()

    var aiEndpointUrl: String
        get() = prefs.getString(KEY_AI_ENDPOINT, "") ?: ""
        set(value) = prefs.edit().putString(KEY_AI_ENDPOINT, value.trim()).apply()

    var aiModelName: String
        get() = prefs.getString(KEY_AI_MODEL, "llama3") ?: "llama3"
        set(value) = prefs.edit().putString(KEY_AI_MODEL, value.trim()).apply()

    var aiApiKey: String
        get() = prefs.getString(KEY_AI_API_KEY, "") ?: ""
        set(value) = prefs.edit().putString(KEY_AI_API_KEY, value.trim()).apply()

    var voiceOutputEnabled: Boolean
        get() = prefs.getBoolean(KEY_TTS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_TTS_ENABLED, value).apply()

    var lastForegroundApp: String
        get() = prefs.getString(KEY_LAST_APP, "com.asad.jarvis") ?: "com.asad.jarvis"
        set(value) = prefs.edit().putString(KEY_LAST_APP, value).apply()

    fun recordLastCrash(trace: String) {
        prefs.edit()
            .putString(KEY_LAST_CRASH, trace)
            .putLong(KEY_LAST_CRASH_TIME, System.currentTimeMillis())
            .apply()
    }

    fun getLastCrashSummary(): String? = prefs.getString(KEY_LAST_CRASH, null)

    fun clearLastCrash() {
        prefs.edit().remove(KEY_LAST_CRASH).remove(KEY_LAST_CRASH_TIME).apply()
    }

    fun isSensitiveAction(commandLower: String): Boolean {
        val keywords = listOf(
            "send message", "send sms", "send whatsapp", "send email",
            "call ", "phone call", "dial ", "delete ", "remove file",
            "uninstall", "pay ", "payment", "purchase", "transfer money",
            "publish ", "post publicly", "format ", "reset device"
        )
        return keywords.any { commandLower.contains(it) }
    }

    fun triggerEmergencyStop() {
        emergencyStopActive.set(true)
    }

    fun resetEmergencyStop() {
        emergencyStopActive.set(false)
    }

    companion object {
        private const val KEY_SERVICE_ENABLED = "service_enabled"
        private const val KEY_WAKE_WORD = "wake_word"
        private const val KEY_AI_ENDPOINT = "ai_endpoint"
        private const val KEY_AI_MODEL = "ai_model"
        private const val KEY_AI_API_KEY = "ai_api_key"
        private const val KEY_TTS_ENABLED = "tts_enabled"
        private const val KEY_LAST_APP = "last_foreground_app"
        private const val KEY_LAST_CRASH = "last_crash"
        private const val KEY_LAST_CRASH_TIME = "last_crash_time"
    }
}
