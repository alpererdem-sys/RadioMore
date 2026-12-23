package tr.com.radiomore.app

import android.content.ComponentName
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import tr.com.radiomore.app.service.RadioPlaybackService
import tr.com.radiomore.app.ui.player.PlaybackVisual
import tr.com.radiomore.app.ui.player.PlayerScreen
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    private var playback by mutableStateOf(PlaybackVisual.Ready)
    private var connectionFailed by mutableStateOf(false)
    private var volume by mutableIntStateOf(DEFAULT_VOLUME)
    private var trackTitle by mutableStateOf(RadioPlaybackService.DEFAULT_TITLE)
    private var trackArtist by mutableStateOf(RadioPlaybackService.DEFAULT_ARTIST)
    private var artworkUri by mutableStateOf<Uri?>(null)
    private var playlistName by mutableStateOf("")

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            applyPlayback(player)
        }

        override fun onVolumeChanged(newVolume: Float) {
            volume = (newVolume * 100).roundToInt()
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            applyMetadata(mediaMetadata)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Arayüz her zaman koyu: sistem çubuğu simgeleri açık renk kalmalı.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            PlayerScreen(
                title = trackTitle,
                artist = trackArtist,
                artworkUrl = artworkUri?.toString(),
                playlistName = playlistName,
                playback = playback,
                connectionFailed = connectionFailed,
                volume = volume,
                onTogglePlayPause = { togglePlayPause() },
                onVolumeChange = { changeVolume(it) }
            )
        }
    }

    override fun onStart() {
        super.onStart()
        val sessionToken = SessionToken(
            this,
            ComponentName(this, RadioPlaybackService::class.java)
        )
        controllerFuture = MediaController.Builder(this, sessionToken).buildAsync()
        controllerFuture?.addListener(
            {
                try {
                    val controller = controllerFuture?.get() ?: return@addListener
                    mediaController = controller
                    connectionFailed = false
                    controller.addListener(playerListener)
                    applyPlayback(controller)
                    applyMetadata(controller.mediaMetadata)
                    applyInitialVolume(controller)
                } catch (_: Exception) {
                    // onStop sırasında iptal edilen bağlantı hata sayılmaz.
                    connectionFailed = controllerFuture?.isCancelled == false
                }
            },
            ContextCompat.getMainExecutor(this)
        )
    }

    override fun onStop() {
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
        super.onStop()
    }

    private fun applyPlayback(player: Player) {
        playback = when {
            player.isPlaying -> PlaybackVisual.Playing
            // Servis açılışta çalmadan ön yükleme yapar; bu, web'deki "Connecting" değildir.
            player.playWhenReady && player.playbackState != Player.STATE_READY -> PlaybackVisual.Connecting
            else -> PlaybackVisual.Ready
        }
    }

    private fun applyMetadata(meta: MediaMetadata) {
        trackTitle = meta.title?.toString()?.takeIf { it.isNotBlank() }
            ?: RadioPlaybackService.DEFAULT_TITLE
        trackArtist = meta.artist?.toString()?.takeIf { it.isNotBlank() }
            ?: RadioPlaybackService.DEFAULT_ARTIST
        artworkUri = meta.artworkUri
        playlistName = meta.extras?.getString(RadioPlaybackService.EXTRA_PLAYLIST).orEmpty()
    }

    /** Web player %85 ile başlar; sonraki açılışlarda oynatıcıdaki değer korunur. */
    private fun applyInitialVolume(controller: MediaController) {
        if (initialVolumeApplied) {
            volume = (controller.volume * 100).roundToInt()
        } else {
            initialVolumeApplied = true
            changeVolume(DEFAULT_VOLUME)
        }
    }

    private fun changeVolume(value: Int) {
        volume = value
        mediaController?.volume = value / 100f
    }

    private fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying || controller.playWhenReady) {
            controller.pause()
        } else {
            if (controller.playbackState == Player.STATE_IDLE) {
                controller.prepare()
            }
            controller.play()
        }
    }

    private companion object {
        const val DEFAULT_VOLUME = 85
        var initialVolumeApplied = false
    }
}
