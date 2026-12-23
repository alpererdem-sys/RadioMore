package tr.com.radiomore.app

import android.content.ComponentName
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tr.com.radiomore.app.service.RadioPlaybackService
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : ComponentActivity() {

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    private var isPlaying by mutableStateOf(false)
    private var isBuffering by mutableStateOf(false)
    private var trackTitle by mutableStateOf(RadioPlaybackService.DEFAULT_TITLE)
    private var trackArtist by mutableStateOf(RadioPlaybackService.DEFAULT_ARTIST)
    private var artworkUri by mutableStateOf<Uri?>(null)
    private var playlistName by mutableStateOf("")

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
            isPlaying = playing
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            isBuffering = playbackState == Player.STATE_BUFFERING
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            applyMetadata(mediaMetadata)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color(0xFF090A0D)
            ) {
                RadioMoreScreen(
                    title = trackTitle,
                    artist = trackArtist,
                    artworkUri = artworkUri,
                    playlistName = playlistName,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    onTogglePlayPause = { togglePlayPause() }
                )
            }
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
                    controller.addListener(playerListener)
                    isPlaying = controller.isPlaying
                    isBuffering = controller.playbackState == Player.STATE_BUFFERING
                    applyMetadata(controller.mediaMetadata)
                } catch (_: Exception) {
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

    private fun applyMetadata(meta: MediaMetadata) {
        trackTitle = meta.title?.toString()?.takeIf { it.isNotBlank() }
            ?: RadioPlaybackService.DEFAULT_TITLE
        trackArtist = meta.artist?.toString()?.takeIf { it.isNotBlank() }
            ?: RadioPlaybackService.DEFAULT_ARTIST
        artworkUri = meta.artworkUri
        playlistName = meta.extras?.getString(RadioPlaybackService.EXTRA_PLAYLIST).orEmpty()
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
}

private data class SessionPalette(
    val label: String,
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val accent: Color,
    val accentBright: Color
)

private fun resolveSessionPalette(playlist: String): SessionPalette {
    val lower = playlist.lowercase()
    return when {
        lower.contains("jazz") -> SessionPalette(
            label = playlist.ifBlank { "Jazz Session" },
            backgroundTop = Color(0xFF1F160D),
            backgroundBottom = Color(0xFF090A0D),
            accent = Color(0xFFD49653),
            accentBright = Color(0xFFE7B679)
        )
        lower.contains("blues") -> SessionPalette(
            label = playlist.ifBlank { "Blues Session" },
            backgroundTop = Color(0xFF0D1B2A),
            backgroundBottom = Color(0xFF070B12),
            accent = Color(0xFF4A90E2),
            accentBright = Color(0xFF7BB3F0)
        )
        lower.contains("rock") -> SessionPalette(
            label = playlist.ifBlank { "Rock Session" },
            backgroundTop = Color(0xFF240E12),
            backgroundBottom = Color(0xFF090A0D),
            accent = Color(0xFFD94A4A),
            accentBright = Color(0xFFEF7373)
        )
        lower.contains("nocturnal") || lower.contains("night") -> SessionPalette(
            label = playlist.ifBlank { "Nocturnal Session" },
            backgroundTop = Color(0xFF161026),
            backgroundBottom = Color(0xFF08070E),
            accent = Color(0xFF9B72CF),
            accentBright = Color(0xFFB998E5)
        )
        else -> SessionPalette(
            label = playlist.ifBlank { "Live Stream" },
            backgroundTop = Color(0xFF161310),
            backgroundBottom = Color(0xFF090A0D),
            accent = Color(0xFFD49653),
            accentBright = Color(0xFFE5B073)
        )
    }
}

@Composable
private fun RadioMoreScreen(
    title: String,
    artist: String,
    artworkUri: Uri?,
    playlistName: String,
    isPlaying: Boolean,
    isBuffering: Boolean,
    onTogglePlayPause: () -> Unit
) {
    val targetPalette = resolveSessionPalette(playlistName)
    val bgTop by animateColorAsState(targetPalette.backgroundTop, tween(800), label = "bgTop")
    val bgBottom by animateColorAsState(targetPalette.backgroundBottom, tween(800), label = "bgBottom")
    val accent by animateColorAsState(targetPalette.accent, tween(800), label = "accent")
    val accentBright by animateColorAsState(targetPalette.accentBright, tween(800), label = "accentBright")

    val textPrimary = Color(0xFFF5F2EB)
    val textSecondary = Color(0xFFB4ABA0)

    var artworkBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(artworkUri) {
        artworkBitmap = if (artworkUri == null) {
            null
        } else {
            loadArtworkBitmap(artworkUri.toString())
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "vinylSpin")
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )
    val activeRotation = if (isPlaying) rotationAngle else 0f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "RADIO MORE",
                color = textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.sp
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = targetPalette.label.uppercase(),
                    color = accentBright,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        VinylArtworkDisc(
            artworkBitmap = artworkBitmap,
            accent = accent,
            rotationDegrees = activeRotation
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                color = textPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = artist,
                color = textSecondary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(28.dp))
            Button(
                onClick = onTogglePlayPause,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = Color(0xFF090A0D)
                ),
                modifier = Modifier.size(72.dp)
            ) {
                Text(
                    text = when {
                        isBuffering -> "..."
                        isPlaying -> "II"
                        else -> "▶"
                    },
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = when {
                    isBuffering -> "Bağlanıyor..."
                    isPlaying -> "Canlı Yayın • 320 kbps"
                    else -> "Dinlemek için dokun"
                },
                color = textSecondary.copy(alpha = 0.8f),
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun VinylArtworkDisc(
    artworkBitmap: ImageBitmap?,
    accent: Color,
    rotationDegrees: Float
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(260.dp)
            .rotate(rotationDegrees)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            drawCircle(
                color = Color(0xFF141519),
                radius = radius
            )
            val grooveRadii = listOf(0.92f, 0.84f, 0.76f, 0.68f, 0.60f)
            grooveRadii.forEach { factor ->
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f),
                    radius = radius * factor,
                    style = Stroke(width = 1.5f)
                )
            }
            drawCircle(
                color = accent.copy(alpha = 0.35f),
                radius = radius - 2f,
                style = Stroke(width = 3f)
            )
        }

        if (artworkBitmap != null) {
            Image(
                bitmap = artworkBitmap,
                contentDescription = "Albüm Kapağı",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(168.dp)
                    .clip(CircleShape)
                    .border(2.dp, accent.copy(alpha = 0.7f), CircleShape)
            )
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(110.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.85f))
            ) {
                Text(
                    text = "RM",
                    color = Color(0xFF090A0D),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp
                )
            }
        }

        Canvas(modifier = Modifier.size(22.dp)) {
            drawCircle(
                color = Color(0xFF090A0D),
                radius = size.minDimension / 2f,
                center = Offset(size.width / 2f, size.height / 2f)
            )
        }
    }
}

private suspend fun loadArtworkBitmap(urlString: String): ImageBitmap? = withContext(Dispatchers.IO) {
    var connection: HttpURLConnection? = null
    try {
        connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 5000
        }
        if (connection.responseCode == HttpURLConnection.HTTP_OK) {
            connection.inputStream.use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        } else {
            null
        }
    } catch (_: Exception) {
        null
    } finally {
        connection?.disconnect()
    }
}
