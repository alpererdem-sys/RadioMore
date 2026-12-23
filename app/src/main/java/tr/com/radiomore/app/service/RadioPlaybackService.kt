package tr.com.radiomore.app.service

import android.app.PendingIntent
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import org.json.JSONObject
import tr.com.radiomore.app.MainActivity
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import kotlin.math.min

class RadioPlaybackService : MediaLibraryService() {
    private var player: ExoPlayer? = null
    private var sessionPlayer: Player? = null
    private var mediaLibrarySession: MediaLibrarySession? = null
    private val sessionListeners = CopyOnWriteArraySet<Player.Listener>()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var pollingExecutor: ScheduledExecutorService? = null
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private var reconnectAttempt = 0
    private var isReconnecting = false
    private var shouldResumeOnReconnect = false
    private var isNetworkAvailable = true

    private var currentTitle: String = DEFAULT_TITLE
    private var currentArtist: String = DEFAULT_ARTIST
    private var currentArtworkUri: Uri? = null
    private var currentPlaylist: String = ""

    companion object {
        const val STREAM_MP3_URL = "https://radio.radiomore.com.tr/listen/radio_more/radio.mp3"
        const val NOW_PLAYING_URL = "https://radio.radiomore.com.tr/api/nowplaying/radio_more"
        const val DEFAULT_TITLE = "The sound of deeper cuts"
        const val DEFAULT_ARTIST = "Radio More"
        const val EXTRA_PLAYLIST = "tr.com.radiomore.app.EXTRA_PLAYLIST"

        private const val ROOT_ID = "radiomore_root"
        private const val LIVE_MEDIA_ID = "radiomore_live_stream"
        private const val POLLING_INTERVAL_SECONDS = 12L
        private const val MAX_RECONNECT_DELAY_MS = 30_000L

        private val MASKED_KEYWORDS = listOf(
            "intro",
            "outro",
            "teaser",
            "jingle",
            "bumper",
            "sweeper",
            "station id",
            "id_",
            "promo"
        )
    }

    private val reconnectRunnable = Runnable {
        val exoPlayer = player ?: run {
            isReconnecting = false
            return@Runnable
        }
        if (!isNetworkAvailable) {
            isReconnecting = false
            return@Runnable
        }
        if (exoPlayer.playbackState == Player.STATE_READY && exoPlayer.playerError == null) {
            isReconnecting = false
            return@Runnable
        }
        try {
            val resume = shouldResumeOnReconnect || exoPlayer.playWhenReady
            exoPlayer.stop()
            exoPlayer.setMediaItem(buildLiveMediaItem())
            exoPlayer.prepare()
            exoPlayer.playWhenReady = resume
        } catch (_: Exception) {
            isReconnecting = false
            scheduleReconnect(immediate = false)
        }
    }

    private val libraryCallback = object : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val rootItem = MediaItem.Builder()
                .setMediaId(ROOT_ID)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(DEFAULT_ARTIST)
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS)
                        .build()
                )
                .build()
            return Futures.immediateFuture(LibraryResult.ofItem(rootItem, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            return Futures.immediateFuture(
                LibraryResult.ofItemList(ImmutableList.of(buildLiveMediaItem()), params)
            )
        }

        // Android Auto listeden seçim ve sesli komutta yalnızca kimlik veya arama metni gönderir;
        // her istek canlı yayına çevrilir.
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>
        ): ListenableFuture<List<MediaItem>> =
            Futures.immediateFuture(listOf(buildLiveMediaItem()))
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                30_000, // minBufferMs
                90_000, // maxBufferMs
                5_000,  // bufferForPlaybackMs
                10_000  // bufferForPlaybackAfterRebufferMs
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val exoPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setLoadControl(loadControl)
            .build().apply {
                setMediaItem(buildLiveMediaItem())
                prepare()
                playWhenReady = false
                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY) {
                            reconnectAttempt = 0
                            isReconnecting = false
                            shouldResumeOnReconnect = false
                            mainHandler.removeCallbacks(reconnectRunnable)
                        }
                    }

                    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                        if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) {
                            shouldResumeOnReconnect = false
                            isReconnecting = false
                            mainHandler.removeCallbacks(reconnectRunnable)
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        shouldResumeOnReconnect = playWhenReady || shouldResumeOnReconnect
                        isReconnecting = false
                        scheduleReconnect(immediate = false)
                    }
                })
            }
        player = exoPlayer

        val forwardingPlayer = object : ForwardingPlayer(exoPlayer) {
            override fun getMediaMetadata(): MediaMetadata = buildMediaMetadata()

            override fun addListener(listener: Player.Listener) {
                sessionListeners.add(listener)
                super.addListener(listener)
            }

            override fun removeListener(listener: Player.Listener) {
                sessionListeners.remove(listener)
                super.removeListener(listener)
            }
        }
        sessionPlayer = forwardingPlayer

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        mediaLibrarySession = MediaLibrarySession.Builder(this, forwardingPlayer, libraryCallback)
            .setSessionActivity(pi)
            .build()

        registerNetworkCallback()
        startNowPlayingPolling()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = mediaLibrarySession

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        unregisterNetworkCallback()
        pollingExecutor?.shutdownNow()
        pollingExecutor = null
        mediaLibrarySession?.release()
        mediaLibrarySession = null
        sessionPlayer = null
        player?.release()
        player = null
        super.onDestroy()
    }

    private fun registerNetworkCallback() {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        connectivityManager = cm
        val activeNetwork = cm.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        isNetworkAvailable = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val wasOffline = !isNetworkAvailable
                isNetworkAvailable = true
                if (wasOffline) {
                    mainHandler.post {
                        val exoPlayer = player ?: return@post
                        val needsReconnect = shouldResumeOnReconnect ||
                            exoPlayer.playerError != null ||
                            (exoPlayer.playWhenReady && exoPlayer.playbackState == Player.STATE_IDLE)
                        if (needsReconnect && !isReconnecting) {
                            reconnectAttempt = 0
                            scheduleReconnect(immediate = true)
                        }
                        pollingExecutor?.execute { fetchNowPlaying() }
                    }
                }
            }

            override fun onLost(network: Network) {
                val active = cm.activeNetwork
                val activeCaps = active?.let { cm.getNetworkCapabilities(it) }
                isNetworkAvailable =
                    activeCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
                if (!isNetworkAvailable) {
                    mainHandler.post {
                        if (player?.playWhenReady == true) {
                            shouldResumeOnReconnect = true
                        }
                    }
                }
            }
        }
        networkCallback = callback
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        try {
            cm.registerNetworkCallback(request, callback)
        } catch (_: Exception) {
        }
    }

    private fun unregisterNetworkCallback() {
        val cm = connectivityManager ?: return
        val callback = networkCallback ?: return
        try {
            cm.unregisterNetworkCallback(callback)
        } catch (_: Exception) {
        }
        networkCallback = null
        connectivityManager = null
    }

    private fun scheduleReconnect(immediate: Boolean) {
        if (!isNetworkAvailable) return
        if (isReconnecting && !immediate) return
        mainHandler.removeCallbacks(reconnectRunnable)
        isReconnecting = true
        val delayMs = if (immediate) {
            0L
        } else {
            min(1000L * (1 shl min(reconnectAttempt, 5)), MAX_RECONNECT_DELAY_MS).also {
                reconnectAttempt++
            }
        }
        mainHandler.postDelayed(reconnectRunnable, delayMs)
    }

    private fun startNowPlayingPolling() {
        pollingExecutor?.shutdownNow()
        val executor = Executors.newSingleThreadScheduledExecutor()
        pollingExecutor = executor
        executor.scheduleWithFixedDelay(
            { fetchNowPlaying() },
            0L,
            POLLING_INTERVAL_SECONDS,
            TimeUnit.SECONDS
        )
    }

    private fun fetchNowPlaying() {
        if (!isNetworkAvailable) return
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(NOW_PLAYING_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("Accept", "application/json")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val nowPlaying = json.optJSONObject("now_playing") ?: return
            val song = nowPlaying.optJSONObject("song") ?: return

            val rawTitle = song.optString("title", "").trim()
            val rawArtist = song.optString("artist", "").trim()
            val rawText = song.optString("text", "").trim()
            val rawArt = song.optString("art", "").trim()
            val rawPlaylist = nowPlaying.optString("playlist", "").trim()

            val isMasked = isMaskedTrack(rawTitle, rawArtist, rawText, rawPlaylist)

            val nextTitle = if (isMasked || rawTitle.isBlank()) DEFAULT_TITLE else rawTitle
            val nextArtist = if (isMasked || rawArtist.isBlank()) DEFAULT_ARTIST else rawArtist
            val nextArtUri = if (isMasked || rawArt.isBlank()) null else Uri.parse(rawArt)

            mainHandler.post {
                updateMetadataIfChanged(
                    title = nextTitle,
                    artist = nextArtist,
                    artworkUri = nextArtUri,
                    playlist = rawPlaylist
                )
            }
        } catch (_: Exception) {
        } finally {
            connection?.disconnect()
        }
    }

    private fun isMaskedTrack(
        title: String,
        artist: String,
        text: String,
        playlist: String
    ): Boolean {
        val combined = "$title $artist $text $playlist".lowercase()
        return MASKED_KEYWORDS.any { keyword -> combined.contains(keyword) }
    }

    private fun updateMetadataIfChanged(
        title: String,
        artist: String,
        artworkUri: Uri?,
        playlist: String
    ) {
        if (title == currentTitle &&
            artist == currentArtist &&
            artworkUri == currentArtworkUri &&
            playlist == currentPlaylist
        ) {
            return
        }
        currentTitle = title
        currentArtist = artist
        currentArtworkUri = artworkUri
        currentPlaylist = playlist

        val meta = buildMediaMetadata()
        sessionListeners.forEach { it.onMediaMetadataChanged(meta) }
    }

    private fun buildMediaMetadata(): MediaMetadata {
        val extras = Bundle().apply {
            putString(EXTRA_PLAYLIST, currentPlaylist)
        }
        val builder = MediaMetadata.Builder()
            .setTitle(currentTitle)
            .setArtist(currentArtist)
            .setAlbumTitle("320 kbps • Hi-Fi")
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
            .setExtras(extras)
        currentArtworkUri?.let { builder.setArtworkUri(it) }
        return builder.build()
    }

    private fun buildLiveMediaItem() = MediaItem.Builder()
        .setMediaId(LIVE_MEDIA_ID)
        .setUri(STREAM_MP3_URL)
        .setMediaMetadata(buildMediaMetadata())
        .build()
}
