package com.offtamil3.telegrammediaplayer

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout
import java.io.File

/**
 * LibVLC playback surface for a completed local Telegram cache file.
 * TDLib byte-range cloud streaming remains on Media3; LibVLC is used after
 * the user explicitly requests the compatibility playback path.
 */
@Composable
fun LibVlcPlayer(filePath: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val libVlc = androidx.compose.runtime.remember {
        LibVLC(context, arrayListOf("--audio-time-stretch"))
    }
    val mediaPlayer = androidx.compose.runtime.remember(libVlc) { MediaPlayer(libVlc) }
    val videoLayout = androidx.compose.runtime.remember(context) { VLCVideoLayout(context) }

    DisposableEffect(mediaPlayer, libVlc, videoLayout) {
        mediaPlayer.attachViews(videoLayout, null, false, false)
        val media = Media(libVlc, Uri.fromFile(File(filePath)))
        mediaPlayer.media = media
        media.release()
        mediaPlayer.play()
        onDispose {
            mediaPlayer.stop()
            mediaPlayer.detachViews()
            mediaPlayer.release()
            libVlc.release()
        }
    }

    AndroidView(
        factory = { videoLayout },
        modifier = modifier.fillMaxWidth().height(260.dp)
    )
}
