package com.offtamil3.telegrammediaplayer

import android.net.Uri
import android.os.Bundle
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.offtamil3.telegrammediaplayer.telegram.*
import com.offtamil3.telegrammediaplayer.ui.theme.TelegramMediaPlayerTheme
import java.io.File

private data class Destination(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)
private val destinations = listOf(
    Destination("Home", Icons.Default.Home), Destination("Chats", Icons.Default.Chat),
    Destination("Media", Icons.Default.Image), Destination("Downloads", Icons.Default.CloudDownload),
    Destination("Gallery", Icons.Default.Collections), Destination("Settings", Icons.Default.Settings)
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
    var tab by remember { mutableIntStateOf(0) }
    var showLogin by remember { mutableStateOf(false) }
    var chatId by remember { mutableStateOf<Long?>(null) }
    var chatTitle by remember { mutableStateOf<String?>(null) }
    var folder by remember { mutableStateOf<String?>(null) }
    var playing by remember { mutableStateOf<CloudMedia?>(null) }
    var image by remember { mutableStateOf<CloudMedia?>(null) }
    var imagePath by remember { mutableStateOf<String?>(null) }
    var loadingViewer by remember { mutableStateOf(false) }
    var viewerError by remember { mutableStateOf<String?>(null) }

    val vm: TelegramAuthViewModel = viewModel()
    val auth by vm.uiState.collectAsState()
    val chats by vm.chats.collectAsState()
    val media by vm.media.collectAsState()
    val error by vm.libraryError.collectAsState()
    val context = LocalContext.current

    Scaffold(
        topBar = { TopAppBar(title = { Text("Telegram Media Player") }) },
        bottomBar = {
            NavigationBar {
                destinations.forEachIndexed { index, dest ->
                    NavigationBarItem(tab == index, { tab = index }, icon = { Icon(dest.icon, dest.label) }, label = { Text(dest.label) })
                }
            }
        }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { Text(destinations[tab].label, style = MaterialTheme.typography.headlineMedium) }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (auth.status == "READY") "Telegram connected" else "Telegram account")
                        Text(auth.detail ?: if (auth.status == "READY") "Account authorized." else "Connect Telegram to browse cloud media.")
                        if (auth.status == "READY") Button(onClick = vm::loadChats) { Icon(Icons.Default.Refresh, null); Text("Refresh") }
                        else Button(onClick = { showLogin = true }) { Text("Connect Telegram") }
                    }
                }
            }
            if (error != null) item { Text(error ?: "", color = MaterialTheme.colorScheme.error) }
            when (tab) {
                0 -> {
                    item { Text("Cloud streaming", style = MaterialTheme.typography.titleLarge) }
                    item { Text("Videos use on-demand Telegram byte-range reads. Images and documents are fetched only when opened.") }
                    item { Text("Chats: ${chats.size} • Media: ${media.size}") }
                }
                1 -> {
                    if (folder == null) {
                        item { Text("Cloud Drive", style = MaterialTheme.typography.titleLarge) }
                        listOf("Channels", "Groups", "Private Chats", "Saved Messages").forEach { name ->
                            item(key = "folder-$name") {
                                Card(Modifier.fillMaxWidth().clickable { folder = name }) {
                                    Row(Modifier.padding(18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Icon(Icons.Default.Folder, null)
                                        Column { Text(name, style = MaterialTheme.typography.titleMedium); Text("${chats.count { it.folder == name }} chats") }
                                    }
                                }
                            }
                        }
                    } else {
                        item { Button(onClick = { folder = null }) { Icon(Icons.Default.ArrowBack, null); Text("Folders") }; Text(folder!!) }
                        val folderChats = chats.filter { it.folder == folder }
                        if (folderChats.isEmpty()) item { Text("No chats in this folder.") }
                        items(folderChats, key = { it.id }) { chat ->
                            ChatRow(chat) {
                                chatId = chat.id
                                chatTitle = chat.title
                                vm.loadMessages(chat.id)
                                tab = 2
                            }
                        }
                    }
                }
                2 -> {
                    item { Text(chatTitle?.let { "Media • $it" } ?: "Recent cloud media", style = MaterialTheme.typography.titleLarge) }
                    if (media.isEmpty()) item { Text("No supported media found in this chat yet.") }
                    items(media, key = { "${it.chatId}-${it.messageId}-${it.fileId}" }) { item ->
                        MediaRow(item) {
                            if (item.isVideo) playing = item
                            else {
                                image = item
                                imagePath = null
                                viewerError = null
                                loadingViewer = true
                                vm.loadFileForViewer(item) { result ->
                                    result.onSuccess { imagePath = it; loadingViewer = false }
                                        .onFailure { viewerError = it.message ?: "Unable to open Telegram file"; loadingViewer = false }
                                }
                            }
                        }
                    }
                }
                3 -> { item { Text("Downloads", style = MaterialTheme.typography.titleLarge) }; item { Text("A separate offline download manager is not connected yet.") } }
                4 -> { item { Text("Local Gallery", style = MaterialTheme.typography.titleLarge) }; item { Text("Device gallery integration is not connected yet.") } }
                5 -> {
                    item { Text("Settings", style = MaterialTheme.typography.titleLarge) }
                    item { Text("Connection: ${auth.status}") }
                    item { Button(onClick = { if (auth.status == "READY") vm.loadChats() else showLogin = true }) { Text("Refresh / Connect") } }
                }
            }
        }
    }

    if (showLogin) TelegramLoginDialog(
        state = auth, onDismiss = { showLogin = false }, onConnect = vm::connect,
        onPhone = vm::submitPhone, onCode = vm::submitCode, onPassword = vm::submitPassword,
        onEmail = vm::submitEmail, onEmailCode = vm::submitEmailCode, onRegistration = vm::submitRegistration
    )

    playing?.let { selected ->
        var vlcPath by remember(selected.fileId) { mutableStateOf<String?>(null) }
        var vlcLoading by remember(selected.fileId) { mutableStateOf(false) }
        var vlcError by remember(selected.fileId) { mutableStateOf<String?>(null) }
        val player = remember(selected.fileId) {
            val factory = DefaultMediaSourceFactory(vm.streamingDataSourceFactory(selected))
            ExoPlayer.Builder(context).setMediaSourceFactory(factory).build().apply {
                setMediaItem(MediaItem.Builder().setUri(Uri.parse("tdlib://file/${selected.fileId}")).setMimeType(selected.mimeType).build())
                prepare()
                playWhenReady = true
            }
        }
        DisposableEffect(player) { onDispose { player.release() } }
        Dialog(onDismissRequest = { playing = null }) {
            Surface(shape = MaterialTheme.shapes.large) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(selected.title)
                    if (vlcPath == null) {
                        AndroidView(factory = { PlayerView(it).apply { this.player = player } }, modifier = Modifier.fillMaxWidth().height(260.dp))
                        Button(
                            enabled = !vlcLoading,
                            onClick = {
                                vlcLoading = true
                                vlcError = null
                                vm.loadFileForViewer(selected) { result ->
                                    result.onSuccess { vlcPath = it }
                                        .onFailure { vlcError = it.message ?: "Could not cache video for VLC" }
                                    vlcLoading = false
                                }
                            }
                        ) { Text(if (vlcLoading) "Preparing VLC…" else "Open with VLC (download first)") }
                    } else {
                        LibVlcPlayer(filePath = vlcPath!!)
                        Text("LibVLC compatibility playback • local cached file")
                        Button(onClick = { vlcPath = null }) { Text("Back to cloud streaming") }
                    }
                    if (vlcError != null) Text(vlcError!!, color = MaterialTheme.colorScheme.error)
                    Button(onClick = { player.pause(); playing = null }) { Text("Close player") }
                }
            }
        }
    }

    image?.let { selected ->
        Dialog(onDismissRequest = { image = null; imagePath = null }) {
            Surface(shape = MaterialTheme.shapes.large) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(selected.title, style = MaterialTheme.typography.titleMedium)
                    when {
                        loadingViewer -> { CircularProgressIndicator(); Text("Loading from Telegram…") }
                        viewerError != null -> Text(viewerError ?: "Unable to open", color = MaterialTheme.colorScheme.error)
                        imagePath != null -> AndroidView(
                            factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.FIT_CENTER; adjustViewBounds = true; setImageURI(Uri.fromFile(File(imagePath!!))) } },
                            update = { it.setImageURI(Uri.fromFile(File(imagePath!!))) },
                            modifier = Modifier.fillMaxWidth().height(440.dp)
                        )
                    }
                    Button(onClick = { image = null; imagePath = null }) { Text("Close viewer") }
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
            Text("Open chat media", color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun MediaRow(item: CloudMedia, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(if (item.isVideo) Icons.Default.PlayArrow else Icons.Default.Image, null)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium)
                Text("${item.kind} • Telegram cloud file", style = MaterialTheme.typography.bodySmall)
                Text(if (item.size > 0) "${item.size / (1024 * 1024)} MB" else "Size unknown", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
