package com.offtamil3.telegrammediaplayer.telegram

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.media3.datasource.DataSource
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
        if (status == "READY") loadChats()
    }
    private val repository = TdLibCloudRepository(bridge)
    private val fileCache = TdLibFileCache(bridge)

    private val _chats = MutableStateFlow<List<CloudChat>>(emptyList())
    val chats: StateFlow<List<CloudChat>> = _chats.asStateFlow()
    private val _media = MutableStateFlow<List<CloudMedia>>(emptyList())
    val media: StateFlow<List<CloudMedia>> = _media.asStateFlow()
    private val _libraryError = MutableStateFlow<String?>(null)
    val libraryError: StateFlow<String?> = _libraryError.asStateFlow()

    fun loadChats() {
        repository.loadChats { result ->
            result.onSuccess { _chats.value = it; _libraryError.value = null }
                .onFailure { _libraryError.value = it.message ?: "Unable to load Telegram chats" }
        }
    }

    fun loadMessages(chatId: Long) {
        _media.value = emptyList()
        _libraryError.value = null
        repository.loadMessages(chatId) { result ->
            result.onSuccess { _media.value = it; _libraryError.value = null }
                .onFailure { _libraryError.value = it.message ?: "Unable to load chat media" }
        }
    }

    /** Full download is used only for files explicitly opened in an image/document viewer. */
    fun loadFileForViewer(item: CloudMedia, onResult: (Result<String>) -> Unit) {
        fileCache.downloadForViewer(item.fileId, onResult)
    }

    fun streamingDataSourceFactory(item: CloudMedia): DataSource.Factory =
        TdLibStreamingDataSourceFactory(item.fileId, item.size, TdLibReflectionRangeReader(bridge))

    fun connect() {
        if (!TelegramApiConfig.isConfigured) {
            _uiState.value = TelegramAuthUiState(
                "CONFIGURATION_REQUIRED",
                "Set TELEGRAM_API_ID and TELEGRAM_API_HASH in GitHub Actions secrets."
            )
            return
        }
        bridge.start()
    }

    fun submitPhone(value: String) { if (value.isNotBlank()) bridge.submitPhone(value.trim()) }
    fun submitCode(value: String) { if (value.isNotBlank()) bridge.submitCode(value.trim()) }
    fun submitPassword(value: String) { if (value.isNotBlank()) bridge.submitPassword(value) }
    fun submitEmail(value: String) { if (value.isNotBlank()) bridge.submitEmail(value.trim()) }
    fun submitEmailCode(value: String) { if (value.isNotBlank()) bridge.submitEmailCode(value.trim()) }
    fun submitRegistration(firstName: String, lastName: String) {
        if (firstName.isNotBlank()) bridge.submitRegistration(firstName.trim(), lastName.trim())
    }
    fun logout() = bridge.logout()
}
