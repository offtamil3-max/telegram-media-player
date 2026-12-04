package com.offtamil3.telegrammediaplayer.telegram

import com.offtamil3.telegrammediaplayer.BuildConfig

/**
 * Reads Telegram app credentials from generated BuildConfig fields.
 *
 * Values are supplied locally through the ignored root secrets.properties file,
 * or through TELEGRAM_API_ID / TELEGRAM_API_HASH environment variables in CI.
 * Never put user phone numbers, login codes, 2FA passwords, or TDLib database
 * encryption keys in this configuration.
 */
object TelegramApiConfig {
    val apiId: Int
        get() = BuildConfig.TELEGRAM_API_ID

    val apiHash: String
        get() = BuildConfig.TELEGRAM_API_HASH

    val isConfigured: Boolean
        get() = apiId > 0 && apiHash.isNotBlank()
}
