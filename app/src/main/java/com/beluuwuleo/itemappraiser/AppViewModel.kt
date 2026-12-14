package com.beluuwuleo.itemappraiser

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.beluuwuleo.itemappraiser.data.AppSettings
import com.beluuwuleo.itemappraiser.data.AppSettingsStore
import com.beluuwuleo.itemappraiser.data.OpenRouterClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppUiState(
    val loading: Boolean = true,
    val settings: AppSettings = AppSettings(),
    val settingsOpen: Boolean = true,
    val savingSettings: Boolean = false,
    val testingConnection: Boolean = false,
    val connectionMessage: String? = null,
    val connectionSucceeded: Boolean = false,
    val appraising: Boolean = false,
    val appraisal: String? = null,
    val error: String? = null,
)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsStore = AppSettingsStore(application)
    private val openRouterClient = OpenRouterClient()
    private val mutableState = MutableStateFlow(AppUiState())
    val state = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { settingsStore.read() } }
                .onSuccess { settings ->
                    mutableState.update {
                        it.copy(
                            loading = false,
                            settings = settings,
                            settingsOpen = !settings.isConfigured,
                        )
                    }
                }
                .onFailure { error ->
                    mutableState.update {
                        it.copy(
                            loading = false,
                            settingsOpen = true,
                            error = "Could not read encrypted settings: ${error.message ?: "unknown error"}",
                        )
                    }
                }
        }
    }

    fun openSettings() {
        mutableState.update { it.copy(settingsOpen = true, connectionMessage = null, error = null) }
    }

    fun closeSettings() {
        mutableState.update { it.copy(settingsOpen = false, connectionMessage = null, error = null) }
    }

    fun saveSettings(apiKey: String, model: String) {
        val settings = validatedSettings(apiKey, model) ?: return
        viewModelScope.launch {
            mutableState.update { it.copy(savingSettings = true, error = null) }
            runCatching { withContext(Dispatchers.IO) { settingsStore.write(settings) } }
                .onSuccess {
                    mutableState.update {
                        it.copy(
                            settings = settings,
                            settingsOpen = false,
                            savingSettings = false,
                            connectionMessage = null,
                        )
                    }
                }
                .onFailure { failure ->
                    mutableState.update {
                        it.copy(
                            savingSettings = false,
                            error = "Could not save settings: ${failure.message ?: "unknown error"}",
                        )
                    }
                }
        }
    }

    fun testConnection(apiKey: String, model: String) {
        val settings = validatedSettings(apiKey, model) ?: return
        viewModelScope.launch {
            mutableState.update {
                it.copy(
                    savingSettings = true,
                    testingConnection = true,
                    connectionMessage = "Saving settings and testing OpenRouter…",
                    connectionSucceeded = false,
                    error = null,
                )
            }
            try {
                withContext(Dispatchers.IO) { settingsStore.write(settings) }
                mutableState.update { it.copy(settings = settings, savingSettings = false) }
                openRouterClient.testConnection(settings.apiKey, settings.model)
                mutableState.update {
                    it.copy(
                        testingConnection = false,
                        connectionSucceeded = true,
                        connectionMessage = "Connection successful. The selected model responded.",
                    )
                }
            } catch (failure: Exception) {
                mutableState.update {
                    it.copy(
                        savingSettings = false,
                        testingConnection = false,
                        connectionSucceeded = false,
                        connectionMessage = failure.message
                            ?: "Could not connect to OpenRouter. Check your connection and settings.",
                    )
                }
            }
        }
    }

    fun appraise(front: Uri, back: Uri, contextNotes: String) {
        val settings = mutableState.value.settings
        if (!settings.isConfigured) {
            mutableState.update { it.copy(error = "Add an OpenRouter API key and model in Settings first.") }
            return
        }
        viewModelScope.launch {
            mutableState.update { it.copy(appraising = true, appraisal = null, error = null) }
            try {
                val result = openRouterClient.appraise(
                    apiKey = settings.apiKey,
                    model = settings.model,
                    resolver = getApplication<Application>().contentResolver,
                    front = front,
                    back = back,
                    contextNotes = contextNotes,
                )
                mutableState.update { it.copy(appraising = false, appraisal = result) }
            } catch (failure: Exception) {
                mutableState.update {
                    it.copy(
                        appraising = false,
                        error = failure.message ?: "The appraisal request failed. Please try again.",
                    )
                }
            }
        }
    }

    fun resetScan() {
        mutableState.update { it.copy(appraisal = null, error = null) }
    }

    fun dismissError() {
        mutableState.update { it.copy(error = null) }
    }

    private fun validatedSettings(apiKey: String, model: String): AppSettings? {
        val cleanKey = apiKey.trim()
        val cleanModel = model.trim()
        if (cleanKey.isBlank() || cleanModel.isBlank()) {
            mutableState.update {
                it.copy(error = "Enter both an OpenRouter API key and a model ID.")
            }
            return null
        }
        return AppSettings(apiKey = cleanKey, model = cleanModel)
    }
}
