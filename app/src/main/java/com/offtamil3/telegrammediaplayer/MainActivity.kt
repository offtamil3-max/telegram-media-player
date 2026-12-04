package com.offtamil3.telegrammediaplayer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.offtamil3.telegrammediaplayer.telegram.TelegramAuthViewModel
import com.offtamil3.telegrammediaplayer.telegram.TelegramLoginDialog
import com.offtamil3.telegrammediaplayer.ui.theme.TelegramMediaPlayerTheme

private data class Destination(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val destinations = listOf(
    Destination("Home", Icons.Default.Home),
    Destination("Chats", Icons.Default.Chat),
    Destination("Media", Icons.Default.Image),
    Destination("Downloads", Icons.Default.CloudDownload),
    Destination("Gallery", Icons.Default.Collections),
    Destination("Settings", Icons.Default.Settings)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TelegramMediaPlayerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    TelegramMediaPlayerApp()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TelegramMediaPlayerApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showLogin by remember { mutableStateOf(false) }
    val authViewModel: TelegramAuthViewModel = viewModel()
    val authState by authViewModel.uiState.collectAsState()
    val destination = destinations[selectedTab]

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Telegram Media Player") })
        },
        bottomBar = {
            NavigationBar {
                destinations.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label) }
                    )
                }
            }
        }
    ) { padding ->
        HomeContent(
            title = destination.label,
            connected = authState.status == "READY",
            onConnect = { showLogin = true },
            modifier = Modifier.padding(padding)
        )
    }

    if (showLogin) {
        TelegramLoginDialog(
            state = authState,
            onDismiss = { showLogin = false },
            onConnect = authViewModel::connect,
            onPhone = authViewModel::submitPhone,
            onCode = authViewModel::submitCode,
            onPassword = authViewModel::submitPassword,
            onEmail = authViewModel::submitEmail,
            onEmailCode = authViewModel::submitEmailCode,
            onRegistration = authViewModel::submitRegistration
        )
    }
}

@Composable
private fun HomeContent(
    title: String,
    connected: Boolean,
    onConnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(title, style = MaterialTheme.typography.headlineMedium)
        }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        if (connected) "Telegram connected" else "Connect your Telegram account",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        if (connected) "Your Telegram session is authorized on this device."
                        else "Sign in using Telegram's official TDLib client library.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = onConnect) {
                        Text(if (connected) "Account status" else "Connect Telegram")
                    }
                }
            }
        }
        item {
            Text("Your media library", style = MaterialTheme.typography.titleLarge)
            Text(
                "Telegram media browsing and local gallery features will be enabled in the next milestones.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
