package com.offtamil3.telegrammediaplayer.telegram

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp

@Composable
fun TelegramLoginDialog(
    state: TelegramAuthUiState,
    onDismiss: () -> Unit,
    onConnect: () -> Unit,
    onPhone: (String) -> Unit,
    onCode: (String) -> Unit,
    onPassword: (String) -> Unit,
    onEmail: (String) -> Unit,
    onEmailCode: (String) -> Unit,
    onRegistration: (String, String) -> Unit
) {
    var phone by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Connect Telegram") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    state.detail ?: when (state.status) {
                        "READY" -> "Your Telegram account is connected."
                        "WAIT_PHONE" -> "Enter your phone number with country code."
                        "WAIT_CODE" -> "Enter the verification code Telegram sent you."
                        "WAIT_PASSWORD" -> "Enter your Telegram two-step verification password."
                        "WAIT_EMAIL" -> "Enter the login email requested by Telegram."
                        "WAIT_EMAIL_CODE" -> "Enter the email verification code."
                        "WAIT_REGISTRATION" -> "Enter your first and last name to finish registration."
                        "WAIT_DEVICE_CONFIRMATION" -> "Approve this login using the Telegram device confirmation flow."
                        "INITIALIZING" -> "Starting the official Telegram client…"
                        "UNAVAILABLE" -> "The TDLib native runtime is not installed."
                        else -> "Start the official Telegram sign-in flow."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                when (state.status) {
                    "WAIT_PHONE" -> OutlinedTextField(
                        value = phone, onValueChange = { phone = it },
                        label = { Text("International phone number") },
                        supportingText = { Text("Include country code, e.g. +91XXXXXXXXXX. Use digits only after the +.") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    "WAIT_CODE" -> OutlinedTextField(
                        value = code, onValueChange = { code = it },
                        label = { Text("Telegram code") }, modifier = Modifier.fillMaxWidth()
                    )
                    "WAIT_PASSWORD" -> OutlinedTextField(
                        value = password, onValueChange = { password = it },
                        label = { Text("Two-step verification password") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    "WAIT_EMAIL" -> OutlinedTextField(
                        value = email, onValueChange = { email = it },
                        label = { Text("Email address") }, modifier = Modifier.fillMaxWidth()
                    )
                    "WAIT_EMAIL_CODE" -> OutlinedTextField(
                        value = code, onValueChange = { code = it },
                        label = { Text("Email code") }, modifier = Modifier.fillMaxWidth()
                    )
                    "WAIT_REGISTRATION" -> {
                        OutlinedTextField(firstName, { firstName = it }, label = { Text("First name") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(lastName, { lastName = it }, label = { Text("Last name (optional)") }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = {
            when (state.status) {
                "NOT_CONNECTED", "CONFIGURATION_REQUIRED", "UNAVAILABLE", "CLOSED" ->
                    Button(onClick = onConnect) { Text("Start connection") }
                "WAIT_PHONE" -> Button(onClick = { onPhone(phone) }, enabled = phone.filter { it.isDigit() }.length in 8..15 && phone.trim().startsWith("+")) { Text("Continue") }
                "WAIT_CODE" -> Button(onClick = { onCode(code) }, enabled = code.isNotBlank()) { Text("Verify code") }
                "WAIT_PASSWORD" -> Button(onClick = { onPassword(password) }, enabled = password.isNotBlank()) { Text("Verify password") }
                "WAIT_EMAIL" -> Button(onClick = { onEmail(email) }, enabled = email.isNotBlank()) { Text("Continue") }
                "WAIT_EMAIL_CODE" -> Button(onClick = { onEmailCode(code) }, enabled = code.isNotBlank()) { Text("Verify email") }
                "WAIT_REGISTRATION" -> Button(onClick = { onRegistration(firstName, lastName) }, enabled = firstName.isNotBlank()) { Text("Finish registration") }
                "READY" -> Button(onClick = onDismiss) { Text("Done") }
                else -> Text("Please wait…")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
