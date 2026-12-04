package com.offtamil3.telegrammediaplayer.telegram

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class TelegramAuthUiState(
    val status: String = "NOT_CONNECTED",
    val detail: String? = null
)

class TelegramAuthViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(TelegramAuthUiState())
    val uiState: StateFlow<TelegramAuthUiState> = _uiState.asStateFlow()

    private val bridge = TdLibReflectionClient(application.applicationContext) { status, detail ->
        _uiState.value = TelegramAuthUiState(status, detail)
    }

    fun connect() {
        if (!TelegramApiConfig.isConfigured) {
            _uiState.value = TelegramAuthUiState(
                "CONFIGURATION_REQUIRED",
                "Set TELEGRAM_API_ID and TELEGRAM_API_HASH in the ignored secrets.properties file."
            )
            return
        }
        bridge.start()
    }

    fun submitPhone(value: String) {
        if (value.isNotBlank()) bridge.submitPhone(value.trim())
    }

    fun submitCode(value: String) {
        if (value.isNotBlank()) bridge.submitCode(value.trim())
    }

    fun submitPassword(value: String) {
        if (value.isNotBlank()) bridge.submitPassword(value)
    }

    fun submitEmail(value: String) {
        if (value.isNotBlank()) bridge.submitEmail(value.trim())
    }

    fun submitEmailCode(value: String) {
        if (value.isNotBlank()) bridge.submitEmailCode(value.trim())
    }

    fun submitRegistration(firstName: String, lastName: String) {
        if (firstName.isNotBlank()) bridge.submitRegistration(firstName.trim(), lastName.trim())
    }

    fun logout() = bridge.logout()
}
