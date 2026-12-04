package com.offtamil3.telegrammediaplayer

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.offtamil3.telegrammediaplayer.telegram.CloudChat
import com.offtamil3.telegrammediaplayer.telegram.CloudMedia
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
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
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
    var selectedChatId by remember { mutableStateOf<Long?>(null) }
    var selectedChatTitle by remember { mutableStateOf<String?>(null) }
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var playingMedia by remember { mutableStateOf<CloudMedia?>(null) }
    val vm: TelegramAuthViewModel = viewModel()
    val auth by vm.uiState.collectAsState()
    val chats by vm.chats.collectAsState()
    val media by vm.media.collectAsState()
    val libraryError by vm.libraryError.collectAsState()
    val context = LocalContext.current

    Scaffold(
        topBar = { TopAppBar(title = { Text("Telegram Media Player") }) },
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
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { Text(destinations[selectedTab].label, style = MaterialTheme.typography.headlineMedium) }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (auth.status == "READY") "Telegram connected" else "Telegram account")
                        Text(auth.detail ?: if (auth.status == "READY") "Your account is authorized." else "Connect your Telegram account to browse cloud chats and media.")
                        if (auth.status == "READY") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = vm::loadChats) { Icon(Icons.Default.Refresh, null); Text("Refresh") }
                            }
                        } else {
                            Button(onClick = { showLogin = true }) { Text("Connect Telegram") }
                        }
                    }
                }
            }
            if (libraryError != null) item { Text(libraryError ?: "", color = MaterialTheme.colorScheme.error) }

            when (selectedTab) {
                0 -> {
                    item { Text("Cloud streaming", style = MaterialTheme.typography.titleLarge) }
                    item { Text("Choose a chat, open a video and play it directly from Telegram cloud. Playback uses short temporary byte ranges, not a user-initiated full-file save.") }
                    item { Text("Chats loaded: ${chats.size} • Media loaded: ${media.size}") }
                    item { Text("Open Chats to browse your Telegram conversations.") }
                }
                1 -> {
                    if (selectedFolder == null) {
                        item { Text("Cloud Drive", style = MaterialTheme.typography.titleLarge) }
                        item { Text("Your Telegram chats are organized into separate cloud folders. Files are streamed on demand; opening a folder does not download every media file.") }
                        if (chats.isEmpty()) item {
                            Text(if (auth.status == "READY") "No chats loaded yet. Tap Refresh." else "Connect Telegram first.")
                        }
                        listOf("Channels", "Groups", "Private Chats", "Saved Messages").forEach { folder ->
                            item(key = "folder-$folder") {
                                val count = chats.count { it.folder == folder }
                                Card(Modifier.fillMaxWidth().clickable { selectedFolder = folder }) {
                                    Row(Modifier.padding(18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                        Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Column(Modifier.weight(1f)) {
                                            Text(folder, style = MaterialTheme.typography.titleMedium)
                                            Text("$count chats", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { selectedFolder = null }) {
                                    Icon(Icons.Default.ArrowBack, contentDescription = null)
                                    Text("Folders")
                                }
                                Text(selectedFolder!!, style = MaterialTheme.typography.titleLarge)
                            }
                        }
                        val folderChats = chats.filter { it.folder == selectedFolder }
                        if (folderChats.isEmpty()) item { Text("No chats in this folder yet.") }
                        items(folderChats, key = { it.id }) { chat ->
                            ChatRow(chat) {
                                selectedChatId = chat.id
                                selectedChatTitle = chat.title
                                vm.loadMessages(chat.id)
                                selectedTab = 2
                            }
                        }
                    }
                }
                2 -> {
                    item { Text(selectedChatTitle?.let { "Media • $it" } ?: "Recent cloud media", style = MaterialTheme.typography.titleLarge) }
                    if (selectedChatId == null && chats.isNotEmpty()) {
                        item { Text("Open a chat to load its recent media.") }
                    }
                    if (media.isEmpty()) item { Text("No supported video or document media found in the selected chat yet.") }
                    items(media, key = { "${it.chatId}-${it.messageId}-${it.fileId}" }) { item ->
                        MediaRow(item) {
                            if (item.isVideo && item.size > 0L) playingMedia = item
                        }
                    }
                }
                3 -> {
                    item { Text("Downloads", style = MaterialTheme.typography.titleLarge) }
                    item { Text("Streaming does not save a complete video to Downloads. A separate explicit offline-download feature is not enabled in this build.") }
                }
                4 -> {
                    item { Text("Local Gallery", style = MaterialTheme.typography.titleLarge) }
                    item { Text("Local device gallery integration is a separate feature and is not yet connected.") }
                }
                5 -> {
                    item { Text("Settings", style = MaterialTheme.typography.titleLarge) }
                    item { Text("Connection: ${auth.status}") }
                    item { Text("Streaming mode: temporary range buffering") }
                    item { Text("Account sessions are stored by TDLib in the app's private storage.") }
                    item { Button(onClick = { if (auth.status != "READY") showLogin = true else vm.loadChats() }) { Text(if (auth.status == "READY") "Refresh account data" else "Connect Telegram") } }
                }
            }
        }
    }

    if (showLogin) {
        TelegramLoginDialog(
            state = auth,
            onDismiss = { showLogin = false },
            onConnect = vm::connect,
            onPhone = vm::submitPhone,
            onCode = vm::submitCode,
            onPassword = vm::submitPassword,
            onEmail = vm::submitEmail,
            onEmailCode = vm::submitEmailCode,
            onRegistration = vm::submitRegistration
        )
    }

    playingMedia?.let { selected ->
        val player = remember(selected.fileId) {
            val factory = DefaultMediaSourceFactory(vm.streamingDataSourceFactory(selected))
            ExoPlayer.Builder(context).setMediaSourceFactory(factory).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.parse("tdlib://file/${selected.fileId}")))
                prepare()
                playWhenReady = true
            }
        }
        DisposableEffect(player) { onDispose { player.release() } }
        Dialog(onDismissRequest = { playingMedia = null }) {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(selected.title, style = MaterialTheme.typography.titleMedium)
                    AndroidView(
                        factory = { viewContext -> PlayerView(viewContext).apply { this.player = player } },
                        modifier = Modifier.fillMaxWidth().height(240.dp)
                    )
                    Button(onClick = { player.pause(); playingMedia = null }) { Text("Close player") }
                }
            }
        }
    }
}

@Composable
private fun ChatRow(chat: CloudChat, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(chat.title, style = MaterialTheme.typography.titleMedium)
            if (chat.lastMessage.isNotBlank()) Text(chat.lastMessage, style = MaterialTheme.typography.bodySmall)
            Text("Open chat media", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun MediaRow(item: CloudMedia, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(if (item.isVideo) Icons.Default.Image else Icons.Default.Collections, contentDescription = null)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium)
                Text("${item.kind} • cloud file • online access", style = MaterialTheme.typography.bodySmall)
                Text(if (item.size > 0) "${item.size / (1024 * 1024)} MB" else "Size unknown", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
