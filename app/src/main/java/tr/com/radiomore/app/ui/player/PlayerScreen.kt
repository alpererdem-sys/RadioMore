package tr.com.radiomore.app.ui.player

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import tr.com.radiomore.app.R
import tr.com.radiomore.app.service.RadioPlaybackService
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.roundToInt

/** Web player ile aynı üç görsel durum. */
enum class PlaybackVisual { Ready, Connecting, Playing }

private const val ALBUM_ATTEMPTS = 6
private const val ALBUM_RETRY_MS = 3_000L
private const val INSTAGRAM_URL = "https://www.instagram.com/radiomore.com.tr/"
private const val MAIL_URL = "mailto:info@radiomore.com.tr"
private const val PRIVACY_URL = "https://radiomore.com.tr/gizlilik.html"
private const val CONNECT_HINT_DELAY_MS = 25_000L
private const val CONNECT_HINT =
    "Bağlantı kuruluyor, biraz daha bekleyebilir veya durdurup tekrar Play’e basabilirsiniz."

private val CssOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val CssEase = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
private val CssEaseInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

private val TextPrimary = Color(0xFFF5F2EB)
private val TextSecondary = Color(0xFFB4ABA0)
private val TextMuted = Color(0xFF787166)
private val TextCaption = Color(0xFF8A8276)
private val TextFooter = Color(0xFFB8AFA2)
private val Hairline = Color.White.copy(alpha = 0.08f)

@Composable
fun PlayerScreen(
    title: String,
    artist: String,
    artworkUrl: String?,
    playlistName: String,
    playback: PlaybackVisual,
    connectionFailed: Boolean,
    volume: Int,
    onTogglePlayPause: () -> Unit,
    onVolumeChange: (Int) -> Unit
) {
    val now by produceState(istanbulNow()) {
        while (true) {
            delay(60_000)
            value = istanbulNow()
        }
    }
    var theme by rememberSaveable { mutableStateOf(SessionTheme.General) }
    val schedule = rememberSchedule()
    val nocturnalNow = schedule.isNocturnalAt(now.time)
    LaunchedEffect(playlistName, nocturnalNow) { theme = detectTheme(playlistName, theme, nocturnalNow) }

    val album = rememberAlbum(title, artist)
    val artwork = rememberArtwork(artworkUrl)
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    val drawer by animateFloatAsState(if (drawerOpen) 1f else 0f, tween(460, easing = CssOut), label = "drawer")
    val backdrop by animateFloatAsState(if (drawerOpen) 1f else 0f, tween(350, easing = CssEase), label = "backdrop")
    BackHandler(enabled = drawerOpen) { drawerOpen = false }

    Box(Modifier.fillMaxSize().background(BgBase)) {
        Box(Modifier.fillMaxSize().then(if (backdrop > 0f) Modifier.blur((8 * backdrop).dp) else Modifier)) {
            AmbientBackground(theme)
            PlayerPage(
                title = title,
                artist = artist,
                album = album,
                artwork = artwork,
                theme = theme,
                playback = playback,
                connectionFailed = connectionFailed,
                volume = volume,
                today = schedule.days[now.dayIndex],
                onTogglePlayPause = onTogglePlayPause,
                onVolumeChange = onVolumeChange,
                onOpenSchedule = { drawerOpen = true }
            )
        }
        if (backdrop > 0f || drawer > 0f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .alpha(backdrop)
                    .background(rgba(4, 4, 6, 0.68f))
                    .clickable(remember { MutableInteractionSource() }, indication = null) { drawerOpen = false }
            )
            ScheduleDrawer(
                theme = theme,
                schedule = schedule,
                todayIndex = now.dayIndex,
                onClose = { drawerOpen = false },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .graphicsLayer { translationX = size.width * (1f - drawer) }
            )
        }
    }
}

// ---------------------------------------------------------------- Sayfa

@Composable
private fun AmbientBackground(theme: SessionTheme) {
    val density = LocalDensity.current.density
    val grain = remember(density) { createGrainBrush(density) }
    Canvas(Modifier.fillMaxSize()) { drawAmbientBase() }
    Canvas(
        Modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    ) { drawGrooves() }
    Canvas(Modifier.fillMaxSize()) { drawOrbsAndGrain(theme, grain) }
}

@Composable
private fun PlayerPage(
    title: String,
    artist: String,
    album: String,
    artwork: ImageBitmap?,
    theme: SessionTheme,
    playback: PlaybackVisual,
    connectionFailed: Boolean,
    volume: Int,
    today: ScheduleDay,
    onTogglePlayPause: () -> Unit,
    onVolumeChange: (Int) -> Unit,
    onOpenSchedule: () -> Unit
) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val direction = LocalLayoutDirection.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 640.dp
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(
                    start = insets.calculateStartPadding(direction),
                    end = insets.calculateEndPadding(direction)
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // SpaceBetween + eşit üst boşluk, web'deki flex-1 içinde ortalanmış kartı verir.
            Spacer(Modifier.height(insets.calculateTopPadding()))
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (wide) 24.dp else 16.dp, vertical = if (wide) 16.dp else 8.dp),
                contentAlignment = Alignment.Center
            ) {
                PlayerCard(
                    title, artist, album, artwork, theme, playback, connectionFailed, volume, wide,
                    onTogglePlayPause, onVolumeChange
                )
            }
            Footer(theme, today, wide, insets.calculateBottomPadding(), onOpenSchedule)
        }
    }
}

@Composable
private fun PlayerCard(
    title: String,
    artist: String,
    album: String,
    artwork: ImageBitmap?,
    theme: SessionTheme,
    playback: PlaybackVisual,
    connectionFailed: Boolean,
    volume: Int,
    wide: Boolean,
    onTogglePlayPause: () -> Unit,
    onVolumeChange: (Int) -> Unit
) {
    val playing = playback == PlaybackVisual.Playing
    val haloAlpha by animateFloatAsState(if (playing) 0.58f else 0.42f, tween(900, easing = CssEase), label = "halo")
    val edgeAlpha by animateFloatAsState(if (playing) 0.78f else 0.55f, tween(900, easing = CssEase), label = "edge")
    val gap = if (wide) 20.dp else 10.dp

    Column(
        Modifier
            .widthIn(max = 540.dp)
            .fillMaxWidth()
            .playerCard(theme, { haloAlpha }, { edgeAlpha })
            .padding(1.dp)
            .padding(horizontal = if (wide) 32.dp else 16.dp, vertical = if (wide) 24.dp else 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 28.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OnAirPill(theme)
            SessionPill(theme)
            if (wide) {
                Spacer(Modifier.weight(1f))
                MonoText("320 kbps · Hi-Fi", 9.5f, TextCaption, 0.18f)
            }
        }
        Spacer(Modifier.height(gap))
        VinylStage(artwork, playing, wide)
        Spacer(Modifier.height(gap))

        Row(
            Modifier.height(if (wide) 20.dp else 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EqualizerBars(theme.accentBright, playing)
            MonoText(
                when (playback) {
                    PlaybackVisual.Ready -> "Ready to Listen"
                    PlaybackVisual.Connecting -> "Connecting..."
                    PlaybackVisual.Playing -> "Listening · 320 kbps"
                },
                10f, theme.accentBright, 0.22f
            )
        }
        Spacer(Modifier.height(if (wide) 8.dp else 6.dp))

        CssText(
            title, if (wide) 36f else 28f, TextPrimary, SerifEditorial,
            modifier = Modifier.semantics { heading() },
            weight = FontWeight.Medium, tracking = -0.01f, lineHeight = 1.08f,
            maxLines = 2, align = TextAlign.Center
        )
        CssText(
            artist, 13.5f, TextSecondary, Sans,
            modifier = Modifier.padding(top = 4.dp),
            tracking = 0.04f, maxLines = 1, align = TextAlign.Center
        )
        MonoText(
            album, 9.5f, TextMuted, 0.14f,
            Modifier.padding(top = 4.dp).heightIn(min = 14.dp), align = TextAlign.Center
        )

        Box(
            Modifier
                .padding(vertical = if (wide) 20.dp else 12.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(Hairline)
        )

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f, fill = false)) {
                CssText("Radio More", 12.5f, TextPrimary, Sans, weight = FontWeight.Medium, tracking = 0.01f, maxLines = 1)
                CssText("The sound of deeper cuts", 10.5f, TextCaption, Sans, maxLines = 1)
            }
            Spacer(Modifier.width(16.dp))
            PlayButton(theme, playback, if (wide) 56.dp else 48.dp, onTogglePlayPause)
            Spacer(Modifier.width(16.dp))
            VolumeControl(theme, volume, if (wide) 120.dp else 96.dp, onVolumeChange)
        }

        StatusToast(playback, connectionFailed)
    }
}

/** .player-card: gölgeler, cam zemin, ::before ışığı, kenarlık ve ::after alt ışığı. */
@Composable
private fun Modifier.playerCard(
    theme: SessionTheme,
    haloAlpha: () -> Float,
    edgeAlpha: () -> Float
): Modifier = drawWithCache {
    val dp = density
    val w = size.width / dp
    val h = size.height / dp
    val radius = CornerRadius(24 * dp)
    val outer = Path().apply { addRoundRect(RoundRect(size.toRect(), radius)) }
    val inner = Path().apply {
        addRoundRect(RoundRect(dp, dp, size.width - dp, size.height - dp, CornerRadius(23 * dp)))
    }
    val innerBelow = Path().apply { addPath(inner, Offset(0f, dp)) }
    val shadowMargin = 200f
    val shadow = renderShadow(
        w, h, 24f, shadowMargin,
        listOf(
            CssShadow(0f, 40f, 100f, 0f, Color.Black.copy(alpha = 0.84f)),
            CssShadow(0f, 16f, 38f, 0f, Color.Black.copy(alpha = 0.60f))
        ),
        scale = 0.25f
    )
    val glass = cssLinearGradient(size, 165f, 0f to rgba(26, 28, 35, 0.90f), 1f to rgba(19, 21, 27, 0.88f))
    val halo = renderHalo(w - 2, h - 2, theme)

    val edgeW = (w - 2) * 0.8f
    val edgeMargin = 60f
    val edgeShadow = renderShadow(
        edgeW, 1.5f, 0.75f, edgeMargin,
        listOf(
            CssShadow(0f, 4f, 18f, 2f, theme.accentGlow),
            CssShadow(0f, 12f, 34f, 4f, theme.accentSoft)
        )
    )
    val edgeLeft = (1 + (w - 2) * 0.1f) * dp
    val edgeTop = (h - 1.5f) * dp
    val edgeBrush = Brush.horizontalGradient(
        0f to theme.accent.copy(alpha = 0f),
        0.3f to theme.accent,
        0.5f to theme.accentBright,
        0.7f to theme.accent,
        1f to theme.accent.copy(alpha = 0f),
        startX = edgeLeft, endX = edgeLeft + edgeW * dp
    )

    onDrawWithContent {
        clipPath(outer, ClipOp.Difference) { drawOverflowing(shadow, w, h, shadowMargin) }
        drawPath(outer, glass)
        clipPath(inner) {
            clipPath(innerBelow, ClipOp.Difference) { drawPath(inner, Color.White.copy(alpha = 0.10f)) }
        }
        drawPath(
            Path().apply { op(outer, inner, androidx.compose.ui.graphics.PathOperation.Difference) },
            Color.White.copy(alpha = 0.07f)
        )
        drawOverflowing(halo, w, h, HALO_MARGIN - 1f, haloAlpha())
        drawContent()
        drawOverflowing(edgeShadow, edgeW, 1.5f, edgeMargin, edgeAlpha(), Offset(edgeLeft, edgeTop))
        drawRoundRect(
            edgeBrush, Offset(edgeLeft, edgeTop), Size(edgeW * dp, 1.5f * dp), CornerRadius(0.75f * dp),
            alpha = edgeAlpha()
        )
    }
}

/** Kenarlardan [margin] dp taşan, düşük çözünürlüklü bir resmi yerine çizer. */
private fun DrawScope.drawOverflowing(
    image: ImageBitmap, w: Float, h: Float, margin: Float, alpha: Float = 1f, origin: Offset = Offset.Zero
) {
    drawImage(
        image,
        dstOffset = IntOffset(
            (origin.x - margin * density).roundToInt(), (origin.y - margin * density).roundToInt()
        ),
        dstSize = IntSize(((w + 2 * margin) * density).roundToInt(), ((h + 2 * margin) * density).roundToInt()),
        alpha = alpha
    )
}

// ---------------------------------------------------------------- Üst rozetler

@Composable
private fun OnAirPill(theme: SessionTheme) {
    val pulse = rememberInfiniteTransition(label = "onAir").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1000, easing = CssEaseInOut), RepeatMode.Reverse), label = "onAirPulse"
    )
    val glow = remember {
        renderShadow(89f, 27f, 13.5f, 30f, listOf(CssShadow(0f, 0f, 18f, 0f, rgba(212, 150, 83, 0.08f))))
    }
    Row(
        Modifier
            .drawBehind { drawOverflowing(glow, size.width / density, size.height / density, 30f) }
            .background(rgba(212, 150, 83, 0.07f), CircleShape)
            .border(1.dp, rgba(218, 165, 100, 0.24f), CircleShape)
            .padding(horizontal = 13.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(Modifier.size(6.5.dp)) {
            val p = pulse.value
            val opacity = 1f - 0.55f * p
            val r = size.minDimension / 2 * (1f - 0.16f * p)
            fun glowRing(blur: Float, color: Color) {
                val outer = r + blur.dp.toPx()
                drawCircle(
                    Brush.radialGradient(
                        0f to color, r / outer * 0.6f to color.copy(alpha = color.alpha * 0.6f),
                        (r / outer + 1f) / 2f to color.copy(alpha = color.alpha * 0.12f), 1f to color.copy(alpha = 0f),
                        center = center, radius = outer
                    ),
                    outer, alpha = opacity
                )
            }
            glowRing(20f - 12f * p, theme.accentGlow.copy(alpha = theme.accentGlow.alpha * (1 - p) * 0.4f))
            glowRing(10f - 6f * p, theme.accentBright.copy(alpha = 0.6f))
            drawCircle(theme.accentBright, r, alpha = opacity)
        }
        MonoText("On Air", 10f, TextPrimary, 0.22f, weight = FontWeight.Medium)
    }
}

@Composable
private fun SessionPill(theme: SessionTheme) {
    // Kapanırken son etiket görünür kalsın.
    var lastTheme by remember { mutableStateOf(theme) }
    if (theme.sessionLabel != null) lastTheme = theme
    AnimatedVisibility(
        visible = theme.sessionLabel != null,
        enter = fadeIn(tween(450, easing = CssOut)) + scaleIn(tween(450, easing = CssOut), 0.95f) +
            expandHorizontally(tween(450, easing = CssOut), clip = false),
        exit = fadeOut(tween(450, easing = CssOut)) + scaleOut(tween(450, easing = CssOut), 0.95f) +
            shrinkHorizontally(tween(450, easing = CssOut), clip = false)
    ) {
        val shown = lastTheme
        val glow = remember(shown) {
            renderShadow(120f, 27f, 13.5f, 36f, listOf(CssShadow(0f, 0f, 22f, 0f, shown.accentSoft)))
        }
        Row(
            Modifier
                .padding(start = 8.dp)
                .drawWithCache {
                    val pill = Path().apply { addRoundRect(RoundRect(size.toRect(), CornerRadius(size.height / 2))) }
                    onDrawBehind {
                        clipPath(pill, ClipOp.Difference) {
                            drawOverflowing(glow, size.width / density, size.height / density, 36f)
                        }
                    }
                }
                .background(shown.accentSoft, CircleShape)
                .border(1.dp, shown.cardBorder, CircleShape)
                .padding(horizontal = 13.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CssText("◈", 9f, shown.accentBright, Sans, lineHeight = 1f, modifier = Modifier.clearAndSetSemantics { })
            MonoText(shown.sessionLabel.orEmpty(), 10f, shown.accentBright, 0.16f, weight = FontWeight.Medium)
        }
    }
}

// ---------------------------------------------------------------- Kapak ve plak

@Composable
private fun VinylStage(artwork: ImageBitmap?, playing: Boolean, wide: Boolean) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val discSize = if (wide) 196f else 150f
    val sleeveSize = if (wide) 158f else 122f
    val inset = if (wide) 16.dp else 12.dp

    val disc by produceState<ImageBitmap?>(null, discSize, density) {
        value = withContext(Dispatchers.Default) { renderDisc(context, discSize, density) }
    }
    var angle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            withFrameNanos { t ->
                angle = (angle + (t - last) / 14_000_000_000f * 360f) % 360f
                last = t
            }
        }
    }
    val sleeveShadow = remember(sleeveSize) {
        renderShadow(
            sleeveSize, sleeveSize, 12f, DISC_MARGIN,
            listOf(
                CssShadow(0f, 24f, 52f, 0f, Color.Black.copy(alpha = 0.82f)),
                CssShadow(0f, 8f, 20f, 0f, Color.Black.copy(alpha = 0.5f))
            )
        )
    }

    Box(
        Modifier
            .widthIn(max = if (wide) 336.dp else 288.dp)
            .fillMaxWidth()
            .height(if (wide) 204.dp else 156.dp)
    ) {
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = inset)
                .size(discSize.dp),
            contentAlignment = Alignment.Center
        ) {
            disc?.let {
                Image(
                    it, null,
                    Modifier
                        .requiredSize((discSize + 2 * DISC_MARGIN).dp)
                        .graphicsLayer { rotationZ = angle }
                )
            }
        }
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .padding(start = inset)
                .size(sleeveSize.dp)
                .drawBehind { drawOverflowing(sleeveShadow, sleeveSize, sleeveSize, DISC_MARGIN) }
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF12151B))
        ) {
            Image(
                painterResource(R.drawable.radiomore_logo), "Radio More",
                Modifier.fillMaxSize(), contentScale = ContentScale.Crop
            )
            var shown by remember { mutableStateOf(artwork) }
            if (artwork != null) shown = artwork
            val coverAlpha by animateFloatAsState(if (artwork != null) 1f else 0f, tween(700, easing = CssEase), label = "cover")
            shown?.let {
                Image(it, "Album Artwork", Modifier.fillMaxSize().alpha(coverAlpha), contentScale = ContentScale.Crop)
            }
        }
    }
}

@Composable
private fun EqualizerBars(color: Color, playing: Boolean) {
    val durations = remember { intArrayOf(1050, 900, 1250, 950, 1120) }
    val delays = remember { intArrayOf(0, 220, 100, 340, 180) }
    var elapsed by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing) {
        elapsed = 0f
        if (!playing) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) withFrameNanos { elapsed = (it - start) / 1_000_000f }
    }
    val opacity by animateFloatAsState(if (playing) 0.95f else 0.45f, tween(400, easing = CssEase), label = "eq")
    Canvas(Modifier.size(width = 18.5.dp, height = 11.dp)) {
        repeat(5) { i ->
            val t = elapsed - delays[i]
            val scale = if (!playing || t < 0) 0.22f else {
                val p = (t % durations[i]) / durations[i]
                val half = if (p < 0.5f) p * 2 else (1 - p) * 2
                // CSS her yarıda ease-in-out uygular; eğri simetriktir.
                0.24f + 0.76f * CssEaseInOut.transform(half)
            }
            val h = size.height * scale
            val w = 1.7.dp.toPx()
            drawRoundRect(
                color, Offset(i * 4.2.dp.toPx(), (size.height - h) / 2), Size(w, h),
                CornerRadius(w / 2, minOf(w / 2, h / 2)), alpha = opacity
            )
        }
    }
}

// ---------------------------------------------------------------- Kontroller

@Composable
private fun PlayButton(theme: SessionTheme, playback: PlaybackVisual, size: Dp, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, tween(220, easing = CssOut), label = "press")
    val shadow = remember(theme, size) {
        renderShadow(
            size.value, size.value, size.value / 2, 60f,
            listOf(
                CssShadow(0f, 10f, 28f, 0f, Color.Black.copy(alpha = 0.55f)),
                CssShadow(0f, 0f, 24f, -4f, theme.accentGlow)
            )
        )
    }
    Box(
        Modifier
            .size(size)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .drawWithCache {
                val fill = cssLinearGradient(
                    this.size, 145f, 0f to theme.accentBright, 0.55f to theme.accent, 1f to theme.accentDeep
                )
                val circle = Path().apply { addOval(this@drawWithCache.size.toRect()) }
                val below = Path().apply { addPath(circle, Offset(0f, density)) }
                onDrawBehind {
                    drawOverflowing(shadow, size.value, size.value, 60f)
                    drawPath(circle, fill)
                    clipPath(circle) {
                        clipPath(below, ClipOp.Difference) { drawPath(circle, rgba(255, 240, 215, 0.35f)) }
                    }
                }
            }
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Play or pause stream" },
        contentAlignment = Alignment.Center
    ) {
        val ink = Color(0xFF14100B)
        when (playback) {
            PlaybackVisual.Ready -> SvgIcon(PlayerIcons.Play, ink, IconPlaySize, Modifier.padding(start = 2.dp))
            PlaybackVisual.Playing -> SvgIcon(PlayerIcons.Pause, ink, IconPlaySize)
            PlaybackVisual.Connecting -> {
                val spin by rememberInfiniteTransition(label = "spinner").animateFloat(
                    0f, 360f, infiniteRepeatable(tween(1000, easing = LinearEasing)), label = "spin"
                )
                SvgIcon(PlayerIcons.Spinner, ink, IconPlaySize, Modifier.graphicsLayer { rotationZ = spin })
            }
        }
    }
}

@Composable
private fun VolumeControl(theme: SessionTheme, volume: Int, width: Dp, onVolumeChange: (Int) -> Unit) {
    var lastVolume by rememberSaveable { mutableIntStateOf(85) }
    if (volume > 0) lastVolume = volume
    Row(Modifier.width(width).height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .height(48.dp)
                .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button) {
                    onVolumeChange(if (volume > 0) 0 else lastVolume)
                }
                .semantics { contentDescription = "Toggle mute" }
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            SvgIcon(
                if (volume > 0) PlayerIcons.VolumeOn else PlayerIcons.VolumeOff, Color(0xFF9A9285), 14.dp
            )
        }
        Spacer(Modifier.width(8.dp))
        VolumeSlider(theme, volume, onVolumeChange, Modifier.weight(1f))
    }
}

@Composable
private fun VolumeSlider(theme: SessionTheme, volume: Int, onVolumeChange: (Int) -> Unit, modifier: Modifier) {
    val onChange by rememberUpdatedState(onVolumeChange)
    Canvas(
        modifier
            .height(48.dp)
            .semantics {
                contentDescription = "Volume"
                progressBarRangeInfo = ProgressBarRangeInfo(volume.toFloat(), 0f..100f)
                setProgress { onChange(it.roundToInt().coerceIn(0, 100)); true }
            }
            .pointerInput(Unit) {
                val thumb = 11.dp.toPx()
                fun report(x: Float) {
                    val v = (x - thumb / 2) / (size.width - thumb) * 100
                    onChange(v.roundToInt().coerceIn(0, 100))
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    report(down.position.x)
                    horizontalDrag(down.id) { change ->
                        change.consume()
                        report(change.position.x)
                    }
                }
            }
    ) {
        val track = 2.dp.toPx()
        drawRoundRect(
            rgba(244, 239, 230, 0.2f), Offset(0f, center.y - track / 2), Size(size.width, track), CornerRadius(track)
        )
        val r = 5.5.dp.toPx()
        val c = Offset(r + (size.width - 2 * r) * volume / 100f, center.y)
        val glow = r + 9.dp.toPx()
        drawCircle(
            Brush.radialGradient(
                0f to theme.accentGlow, r / glow to theme.accentGlow.copy(alpha = theme.accentGlow.alpha * 0.45f),
                0.7f to theme.accentGlow.copy(alpha = theme.accentGlow.alpha * 0.1f),
                1f to theme.accentGlow.copy(alpha = 0f), center = c, radius = glow
            ),
            glow, c
        )
        drawCircle(theme.accentBright, r, c)
    }
}

/** #status-toast. Yalnızca web'deki metinler; çalma başlayınca kapanır. */
@Composable
private fun ColumnScope.StatusToast(playback: PlaybackVisual, connectionFailed: Boolean) {
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(playback, connectionFailed) {
        when {
            playback == PlaybackVisual.Playing -> message = null
            connectionFailed -> message = "Ses başlatılamadı, tekrar deneyin."
            playback == PlaybackVisual.Connecting -> {
                delay(CONNECT_HINT_DELAY_MS)
                message = CONNECT_HINT
            }
        }
    }
    message?.let {
        CssText(
            it, 10f, Color(0xFFE5B073), MonoTech,
            Modifier
                .padding(top = 12.dp)
                .fillMaxWidth()
                .background(rgba(212, 150, 83, 0.10f), RoundedCornerShape(8.dp))
                .border(1.dp, rgba(212, 150, 83, 0.25f), RoundedCornerShape(8.dp))
                .padding(horizontal = 13.dp, vertical = 7.dp),
            tracking = 0.08f, align = TextAlign.Center
        )
    }
}

// ---------------------------------------------------------------- Alt bilgi

@Composable
private fun Footer(
    theme: SessionTheme,
    today: ScheduleDay,
    wide: Boolean,
    bottomInset: Dp,
    onOpenSchedule: () -> Unit
) {
    val padding = PaddingValues(
        start = if (wide) 36.dp else 16.dp,
        end = if (wide) 36.dp else 16.dp,
        top = 4.dp,
        bottom = maxOf(if (wide) 12.dp else 10.4.dp, bottomInset)
    )
    val ticker: @Composable (Modifier) -> Unit = { modifier ->
        Row(modifier, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            MonoText("Today · ${today.key}", 9.5f, theme.accentBright, 0.2f)
            Box(Modifier.size(1.dp, 12.dp).background(Color.White.copy(alpha = 0.12f)))
            Ticker(today, theme.accent, Modifier.weight(1f, fill = !wide))
        }
    }
    val links: @Composable () -> Unit = {
        val uri = LocalUriHandler.current
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundLink(PlayerIcons.Instagram, "Radio More on Instagram") { runCatching { uri.openUri(INSTAGRAM_URL) } }
            RoundLink(PlayerIcons.Mail, "Email Radio More") { runCatching { uri.openUri(MAIL_URL) } }
            ScheduleButton(onOpenSchedule)
        }
    }
    if (wide) {
        Row(
            Modifier.widthIn(max = 1440.dp).fillMaxWidth().padding(padding),
            Arrangement.SpaceBetween, Alignment.CenterVertically
        ) {
            ticker(Modifier.weight(1f, fill = false).widthIn(max = 460.dp))
            links()
        }
    } else {
        Column(
            Modifier.fillMaxWidth().padding(padding),
            Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally
        ) {
            ticker(Modifier.widthIn(max = 460.dp).fillMaxWidth())
            links()
        }
    }
}

@Composable
private fun Ticker(day: ScheduleDay, accent: Color, modifier: Modifier) {
    val line = day.shows.joinToString(" · ") { "${it.start} — ${it.title}" }
    if (day.shows.size <= 1) {
        MonoText(line, 10f, TextFooter, 0.12f, modifier)
        return
    }
    val progress = rememberInfiniteTransition(label = "ticker").animateFloat(
        0f, 1f, infiniteRepeatable(tween(18_000, easing = LinearEasing)), label = "tickerScroll"
    )
    Box(
        modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen; clip = true }
            .drawWithContent {
                drawContent()
                drawRect(
                    Brush.horizontalGradient(
                        0f to Color.Transparent, 0.08f to Color.Black, 0.92f to Color.Black, 1f to Color.Transparent
                    ),
                    blendMode = BlendMode.DstIn
                )
            }
            .semantics(mergeDescendants = true) { contentDescription = line }
    ) {
        Row(
            Modifier
                .wrapContentWidth(Alignment.Start, unbounded = true)
                .graphicsLayer { translationX = -size.width / 2f * progress.value }
                .clearAndSetSemantics { }
                .padding(start = 4.dp),
            Arrangement.spacedBy(36.dp), Alignment.CenterVertically
        ) {
            repeat(2) {
                MonoText(line, 10f, TextFooter, 0.12f)
                MonoText("•", 10f, accent, 0.12f)
            }
        }
    }
}

@Composable
private fun RoundLink(icon: List<SvgPart>, label: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        Modifier
            .size(32.dp)
            .background(rgba(212, 150, 83, if (pressed) 0.18f else 0.09f), CircleShape)
            .border(1.dp, if (pressed) rgba(229, 176, 115, 0.55f) else rgba(212, 150, 83, 0.28f), CircleShape)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        SvgIcon(icon, if (pressed) Color(0xFFF5D5A6) else Color(0xFFDFC096), 14.dp)
    }
}

@Composable
private fun ScheduleButton(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val color = if (pressed) Color(0xFFF4EFE6) else TextFooter
    Row(
        Modifier
            .background(Color.White.copy(alpha = if (pressed) 0.06f else 0.025f), CircleShape)
            .border(1.dp, if (pressed) rgba(218, 165, 100, 0.3f) else Color.White.copy(alpha = 0.1f), CircleShape)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 7.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically
    ) {
        MonoText("Weekly Schedule", 10f, color, 0.18f)
        SvgIcon(PlayerIcons.ArrowUpRight, color, 10.dp, viewBox = 12f)
    }
}

// ---------------------------------------------------------------- Haftalık yayın akışı

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleDrawer(
    theme: SessionTheme,
    schedule: Schedule,
    todayIndex: Int,
    onClose: () -> Unit,
    modifier: Modifier
) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val uri = LocalUriHandler.current
    val divider = Color.White.copy(alpha = 0.06f)
    Column(
        modifier
            .fillMaxHeight()
            .widthIn(max = 440.dp)
            .fillMaxWidth()
            .background(rgba(14, 15, 20, 0.95f))
            .drawBehind { drawRect(Color.White.copy(alpha = 0.10f), size = Size(density, size.height)) }
            // Dokunuşlar arkadaki karartmaya geçip paneli kapatmasın.
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }
            .padding(start = 1.dp, top = insets.calculateTopPadding())
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 24.dp),
            Arrangement.SpaceBetween, Alignment.CenterVertically
        ) {
            Column {
                Box(Modifier.height(24.dp).padding(top = 3.dp), contentAlignment = Alignment.CenterStart) {
                    MonoText("Broadcast Guide", 9.5f, theme.accentBright, 0.22f)
                }
                CssText(
                    "Weekly Schedule", 32f, Color(0xFFF4EFE6), SerifEditorial,
                    Modifier.padding(top = 2.dp).semantics { heading() }, lineHeight = 1.25f, maxLines = 1
                )
            }
            Box(
                Modifier
                    .size(36.dp)
                    .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                    .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClose)
                    .semantics { contentDescription = "Close weekly schedule" },
                contentAlignment = Alignment.Center
            ) { SvgIcon(PlayerIcons.Close, Color(0xFFA89F91), 14.dp, viewBox = 14f) }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 20.dp)
        ) {
            if (schedule.nocturnal.isNotEmpty()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.025f), RoundedCornerShape(12.dp))
                        .border(1.dp, Hairline, RoundedCornerShape(12.dp))
                        .padding(17.dp)
                ) {
                    MonoText("Daily", 9.5f, Color(0xFF8E8679), 0.2f)
                    Spacer(Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        schedule.nocturnal.forEach {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                CssText(it.label, 13f, TextPrimary, Sans, Modifier.weight(1f).padding(end = 12.dp))
                                CssText(it.time, 11f, Color(0xFF8E8679), MonoTech)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            schedule.days.forEachIndexed { index, day ->
                val today = index == todayIndex
                if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(divider))
                Column(Modifier.padding(vertical = 12.dp)) {
                    MonoText(
                        day.name + if (today) " · Today" else "", 10f,
                        if (today) theme.accentBright else Color(0xFF9E9689), 0.2f
                    )
                    Spacer(Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        day.shows.forEach { ScheduleRow(it, today, theme) }
                    }
                }
            }
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .padding(top = 16.dp, bottom = maxOf(16.dp, insets.calculateBottomPadding())),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DrawerLink("Instagram · @radiomore.com.tr") { runCatching { uri.openUri(INSTAGRAM_URL) } }
                DrawerLink("info@radiomore.com.tr") { runCatching { uri.openUri(MAIL_URL) } }
            }
            DrawerLink("Privacy Policy") { runCatching { uri.openUri(PRIVACY_URL) } }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                MonoText("Istanbul · TRT (UTC+3)", 9f, Color(0xFF6A6359), 0.18f)
                MonoText("320 kbps · Hi-Fi", 9f, Color(0xFF6A6359), 0.18f)
            }
        }
    }
}

@Composable
private fun ScheduleRow(show: Show, today: Boolean, theme: SessionTheme) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        Modifier
            .offset(x = (-10).dp)
            .fillMaxWidth()
            .then(if (today) Modifier.background(theme.accentSoft, shape).border(1.dp, theme.cardBorder, shape) else Modifier)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        Arrangement.SpaceBetween, Alignment.CenterVertically
    ) {
        CssText(show.title, 13f, TextPrimary, Sans, Modifier.weight(1f).padding(end = 12.dp))
        CssText(show.time, 11f, Color(0xFF7F776B), MonoTech)
    }
}

@Composable
private fun DrawerLink(text: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    CssText(
        text, 11f, if (pressed) Color(0xFFE5B073) else TextFooter, MonoTech,
        Modifier.clickable(interaction, indication = null, role = Role.Button, onClick = onClick), tracking = 0.06f
    )
}

// ---------------------------------------------------------------- Yazı

/** .font-mono-tech + uppercase. Locale.ROOT: Türkçe cihazda "i" harfi "İ" olmasın. */
@Composable
private fun MonoText(
    text: String,
    size: Float,
    color: Color,
    tracking: Float,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Normal,
    align: TextAlign = TextAlign.Start
) = CssText(
    text.uppercase(Locale.ROOT), size, color, MonoTech, modifier,
    weight = weight, tracking = tracking, maxLines = 1, align = align
)

@Composable
private fun CssText(
    text: String,
    size: Float,
    color: Color,
    family: FontFamily,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Normal,
    tracking: Float = 0f,
    lineHeight: Float = 1.5f,
    maxLines: Int = Int.MAX_VALUE,
    align: TextAlign = TextAlign.Start
) = BasicText(
    text = text,
    modifier = modifier,
    style = TextStyle(
        color = color,
        fontSize = size.sp,
        fontFamily = family,
        fontWeight = weight,
        letterSpacing = tracking.em,
        lineHeight = lineHeight.em,
        textAlign = align,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
    ),
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis
)

// ---------------------------------------------------------------- Veri

/**
 * Oynatma servisi albüm adını taşımadığı için web player'ın kullandığı adresten,
 * yalnızca parça değiştiğinde okunur.
 */
@Composable
private fun rememberAlbum(title: String, artist: String): String {
    var album by remember { mutableStateOf("") }
    LaunchedEffect(title, artist) {
        album = ""
        if (title == RadioPlaybackService.DEFAULT_TITLE) return@LaunchedEffect
        // Parça adı yayının içinden geldiği için sunucu bilgisi birkaç saniye geç yetişebilir.
        repeat(ALBUM_ATTEMPTS) {
            val found = withContext(Dispatchers.IO) {
                httpGet(RadioPlaybackService.NOW_PLAYING_URL) { stream ->
                    val json = JSONObject(stream.bufferedReader().readText())
                    val history = json.optJSONArray("song_history")
                    val entries = listOf(json.optJSONObject("now_playing")) +
                        (0 until (history?.length() ?: 0)).map { history?.optJSONObject(it) }
                    entries.firstNotNullOfOrNull { entry ->
                        entry?.optJSONObject("song")
                            ?.takeIf { it.optString("title").trim().equals(title, ignoreCase = true) }
                    }?.optString("album")?.trim()
                }
            }
            if (found != null) {
                album = found
                return@LaunchedEffect
            }
            delay(ALBUM_RETRY_MS)
        }
    }
    return album
}

@Composable
private fun rememberArtwork(url: String?): ImageBitmap? {
    var artwork by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        artwork = if (url.isNullOrBlank() || "generic_song" in url) null else withContext(Dispatchers.IO) {
            httpGet(url) { BitmapFactory.decodeStream(it)?.asImageBitmap() }
        }
    }
    return artwork
}

internal fun <T> httpGet(url: String, read: (java.io.InputStream) -> T?): T? {
    var connection: HttpURLConnection? = null
    return try {
        connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 5000
        }
        if (connection.responseCode == HttpURLConnection.HTTP_OK) connection.inputStream.use(read) else null
    } catch (_: Exception) {
        null
    } finally {
        connection?.disconnect()
    }
}
