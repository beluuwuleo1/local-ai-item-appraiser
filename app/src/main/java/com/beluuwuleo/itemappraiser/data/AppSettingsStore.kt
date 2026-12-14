package com.beluuwuleo.itemappraiser.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

data class AppSettings(
    val apiKey: String = "",
    val model: String = DEFAULT_MODEL,
) {
    val isConfigured: Boolean
        get() = apiKey.isNotBlank() && model.isNotBlank()

    companion object {
        const val DEFAULT_MODEL = "google/gemini-2.0-flash-exp:free"
    }
}

class AppSettingsStore(context: Context) {
    private val preferences = EncryptedSharedPreferences.create(
        context,
        "private_settings",
        MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    fun read(): AppSettings = AppSettings(
        apiKey = preferences.getString(KEY_API_KEY, "").orEmpty(),
        model = preferences.getString(KEY_MODEL, AppSettings.DEFAULT_MODEL)
            .orEmpty()
            .ifBlank { AppSettings.DEFAULT_MODEL },
    )

    fun write(settings: AppSettings) {
        check(
            preferences.edit()
                .putString(KEY_API_KEY, settings.apiKey.trim())
                .putString(KEY_MODEL, settings.model.trim())
                .commit(),
        ) { "Settings could not be saved to encrypted local storage." }
    }

    private companion object {
        const val KEY_API_KEY = "openrouter_api_key"
        const val KEY_MODEL = "openrouter_model"
    }
}
