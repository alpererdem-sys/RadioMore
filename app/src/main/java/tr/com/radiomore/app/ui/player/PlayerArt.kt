package tr.com.radiomore.app.ui.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

internal val BgBase = Color(0xFF090A0D)

// ---------------------------------------------------------------- CSS yardımcıları

/** CSS linear-gradient(<deg>, ...) karşılığı. */
internal fun cssLinearGradient(size: Size, degrees: Float, vararg stops: Pair<Float, Color>): Brush {
    val a = degrees * PI.toFloat() / 180f
    val half = (abs(size.width * sin(a)) + abs(size.height * cos(a))) / 2f
    val d = Offset(sin(a) * half, -cos(a) * half)
    val c = Offset(size.width / 2f, size.height / 2f)
    return Brush.linearGradient(*stops, start = c - d, end = c + d)
}

internal class CssShadow(val dx: Float, val dy: Float, val blur: Float, val spread: Float, val color: Color)

/** Düşük çözünürlüklü gölge resmi. Ölçüler dp; resim her yandan [margin] kadar taşar. */
internal fun renderShadow(
    width: Float,
    height: Float,
    radius: Float,
    margin: Float,
    shadows: List<CssShadow>,
    scale: Float = 0.5f
): ImageBitmap {
    val bitmap = Bitmap.createBitmap(
        ceil((width + 2 * margin) * scale).toInt().coerceAtLeast(1),
        ceil((height + 2 * margin) * scale).toInt().coerceAtLeast(1),
        Bitmap.Config.ARGB_8888
    )
    val canvas = Canvas(bitmap)
    canvas.scale(bitmap.width / (width + 2 * margin), bitmap.height / (height + 2 * margin))
    canvas.translate(margin, margin)
    shadows.asReversed().forEach { canvas.drawCssShadow(it, 0f, 0f, width, height, radius, scale) }
    return bitmap.asImageBitmap()
}

/** [pixelScale]: tuvalin birim başına piksel sayısı (maske bulanıklığı tuval ölçeğiyle büyür). */
private fun Canvas.drawCssShadow(
    s: CssShadow, l: Float, t: Float, w: Float, h: Float, radius: Float, pixelScale: Float
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = s.color.toArgb()
        // CSS: sigma = blur / 2. Android: sigma = 0.57735 * yarıçap + 0.5 (piksel)
        val r = (s.blur / 2f * pixelScale - 0.5f) / 0.57735f / pixelScale
        if (r > 0f) maskFilter = BlurMaskFilter(r, BlurMaskFilter.Blur.NORMAL)
    }
    val rr = radius + s.spread
    drawRoundRect(
        l + s.dx - s.spread, t + s.dy - s.spread,
        l + w + s.dx + s.spread, t + h + s.dy + s.spread, rr, rr, paint
    )
}

// ---------------------------------------------------------------- Kart çevresindeki ışık (.player-card::before)

internal const val HALO_INSET = 14f
internal const val HALO_MARGIN = HALO_INSET + 84f
private const val HALO_DP_PER_PX = 6f

/** Dört kenardan yayılan, 28px bulanık ışık. Ölçüler dp; resim karttan [HALO_MARGIN] kadar taşar. */
internal fun renderHalo(cardWidth: Float, cardHeight: Float, theme: SessionTheme): ImageBitmap {
    val w = ceil((cardWidth + 2 * HALO_MARGIN) / HALO_DP_PER_PX).toInt()
    val h = ceil((cardHeight + 2 * HALO_MARGIN) / HALO_DP_PER_PX).toInt()
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.scale(w / (cardWidth + 2 * HALO_MARGIN), h / (cardHeight + 2 * HALO_MARGIN))
    canvas.translate(HALO_MARGIN - HALO_INSET, HALO_MARGIN - HALO_INSET)
    val bw = cardWidth + 2 * HALO_INSET
    val bh = cardHeight + 2 * HALO_INSET
    val root2 = sqrt(2f)

    fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float, stop: Float, color: Color) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = RadialGradient(
            0f, 0f, 1f,
            intArrayOf(color.toArgb(), color.copy(alpha = 0f).toArgb()),
            floatArrayOf(0f, stop), Shader.TileMode.CLAMP
        ).apply {
            setLocalMatrix(Matrix().apply { setScale(rx * root2, ry * root2); postTranslate(cx, cy) })
        }
        canvas.drawRoundRect(0f, 0f, bw, bh, 36f, 36f, paint)
    }
    // CSS'te ilk katman en üsttedir, bu yüzden sondan başa çizilir.
    ellipse(bw / 2, bh, bw / 2, bh, 0.68f, theme.accentGlow)
    ellipse(bw, bh / 2, bw, bh / 2, 0.58f, theme.accentSoft)
    ellipse(0f, bh / 2, bw, bh / 2, 0.58f, theme.accentSoft)
    ellipse(bw / 2, 0f, bw / 2, bh, 0.62f, theme.accentGlow)
    return gaussianBlur(bitmap, 28f / HALO_DP_PER_PX).asImageBitmap()
}

private fun gaussianBlur(src: Bitmap, sigma: Float): Bitmap {
    val w = src.width
    val h = src.height
    val px = IntArray(w * h)
    src.getPixels(px, 0, w, 0, 0, w, h)
    val radius = ceil(sigma * 3).toInt()
    val kernel = FloatArray(radius * 2 + 1) { exp(-((it - radius) * (it - radius)) / (2 * sigma * sigma)) }
    val sum = kernel.sum()
    for (i in kernel.indices) kernel[i] /= sum

    // Ön çarpımlı kanallar: a, r, g, b
    var a = Array(4) { FloatArray(w * h) }
    for (i in px.indices) {
        val p = px[i]
        val alpha = (p ushr 24) / 255f
        a[0][i] = alpha
        a[1][i] = (p shr 16 and 255) * alpha
        a[2][i] = (p shr 8 and 255) * alpha
        a[3][i] = (p and 255) * alpha
    }
    fun pass(input: Array<FloatArray>, horizontal: Boolean) = Array(4) { c ->
        val out = FloatArray(w * h)
        val inp = input[c]
        for (y in 0 until h) for (x in 0 until w) {
            var v = 0f
            for (k in -radius..radius) {
                val xx = if (horizontal) x + k else x
                val yy = if (horizontal) y else y + k
                if (xx in 0 until w && yy in 0 until h) v += inp[yy * w + xx] * kernel[k + radius]
            }
            out[y * w + x] = v
        }
        out
    }
    a = pass(pass(a, true), false)
    for (i in px.indices) {
        val alpha = a[0][i]
        px[i] = if (alpha <= 0.0005f) 0 else {
            fun ch(c: Int) = (a[c][i] / alpha).roundToInt().coerceIn(0, 255)
            ((alpha * 255).roundToInt().coerceIn(0, 255) shl 24) or (ch(1) shl 16) or (ch(2) shl 8) or ch(3)
        }
    }
    return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
}

// ---------------------------------------------------------------- Sayfa arka planı

/** .ambient-layer zemini. */
internal fun DrawScope.drawAmbientBase() {
    drawRect(BgBase)
    val center = Offset(size.width * 0.5f, size.height * 0.48f)
    drawRect(
        Brush.radialGradient(
            0f to rgba(28, 30, 38, 0.62f).compositeOverBase(),
            0.74f to BgBase,
            center = center,
            radius = hypot(size.width / 2f, size.height * 0.52f)
        )
    )
}

private fun Color.compositeOverBase() = Color(
    red * alpha + BgBase.red * (1 - alpha),
    green * alpha + BgBase.green * (1 - alpha),
    blue * alpha + BgBase.blue * (1 - alpha)
)

/** .bg-vinyl-grooves; ayrı (offscreen) katmanda çizilmelidir. */
internal fun DrawScope.drawGrooves() {
    val dp = density
    val box = max(size.width, size.height) * 1.55f
    val white = Color.White.copy(alpha = 0.022f)
    val clear = Color.White.copy(alpha = 0f)
    val period = 5.5f
    drawRect(
        Brush.radialGradient(
            0f to white, 1f / period to white, 2f / period to clear, 1f to clear,
            center = center, radius = period * dp, tileMode = TileMode.Repeated
        )
    )
    drawRect(
        Brush.radialGradient(
            0.12f to Color.Black.copy(alpha = 0.72f * 0.76f),
            0.44f to Color.Black.copy(alpha = 0.36f * 0.76f),
            0.70f to Color.Transparent,
            center = center, radius = box / sqrt(2f)
        ),
        blendMode = BlendMode.DstIn
    )
}

/** Üç .ambient-orb ve film greni. blur(120px) sonucu, eşdeğer Gauss dağılımıyla çizilir. */
internal fun DrawScope.drawOrbsAndGrain(theme: SessionTheme, grain: Brush) {
    val dp = density
    val w = size.width
    val h = size.height
    val s1 = min(0.62f * w, 860 * dp)
    val s2 = min(0.48f * w, 680 * dp)
    val s3 = min(0.44f * w, 620 * dp)
    drawOrb(Offset(w * 0.5f, h * 0.5f - s1 * 0.04f), s1, 0.70f, theme.glow1)
    drawOrb(Offset(w * 1.08f - s2 / 2, h * 1.20f - s2 / 2), s2, 0.72f, theme.glow2)
    drawOrb(Offset(-w * 0.10f + s3 / 2, -h * 0.16f + s3 / 2), s3, 0.72f, theme.glow3)
    drawRect(grain, alpha = 0.045f, blendMode = BlendMode.Screen)
}

private fun DrawScope.drawOrb(center: Offset, diameter: Float, stop: Float, color: Color) {
    val r = diameter / sqrt(2f) * stop
    val blur = 120f * density
    val variance = blur * blur + 0.15f * r * r
    val peak = color.alpha * r * r / (6f * variance)
    val sigma = sqrt(variance)
    val stops = Array(17) { i ->
        val t = i / 16f
        t to color.copy(alpha = if (i == 16) 0f else peak * exp(-(3f * t) * (3f * t) / 2f))
    }
    drawRect(Brush.radialGradient(*stops, center = center, radius = 3f * sigma))
}

/** .grain-overlay: 220px'lik, döşenen gürültü karosu. */
internal fun createGrainBrush(density: Float): Brush {
    val n = 220
    val random = java.util.Random(0)
    fun noise() = (0.5 + random.nextGaussian() * 0.13).coerceIn(0.0, 1.0)
    fun srgb(v: Double) = ((1.055 * v.pow(1 / 2.4) - 0.055) * 255).roundToInt().coerceIn(0, 255)
    val px = IntArray(n * n) {
        ((noise() * 255).roundToInt() shl 24) or (srgb(noise()) shl 16) or (srgb(noise()) shl 8) or srgb(noise())
    }
    val shader = BitmapShader(
        Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT
    ).apply { setLocalMatrix(Matrix().apply { setScale(density, density) }) }
    return ShaderBrush(shader)
}

// ---------------------------------------------------------------- Plak

/** Plak resminin her yandaki gölge payı (dp). */
internal const val DISC_MARGIN = 104f

/** .vinyl-disc: gölge, doku, parlama ve orta etiket tek resimde. Web'deki gibi hepsi birlikte döner. */
internal fun renderDisc(context: Context, discDp: Float, density: Float): ImageBitmap {
    val full = discDp + 2 * DISC_MARGIN
    val px = (full * density).roundToInt()
    val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val scale = px / full
    canvas.scale(scale, scale)

    val shadow = renderShadow(
        discDp, discDp, discDp / 2, DISC_MARGIN,
        listOf(
            CssShadow(0f, 24f, 52f, 0f, rgba(0, 0, 0, 0.80f)),
            CssShadow(0f, 4f, 14f, 0f, rgba(0, 0, 0, 0.58f))
        )
    )
    val smooth = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawBitmap(shadow.asAndroidBitmap(), null, RectF(0f, 0f, full, full), smooth)

    canvas.translate(DISC_MARGIN, DISC_MARGIN)
    val c = discDp / 2
    val texture = renderVinylTexture()
    canvas.drawCircle(c, c, c, Paint(smooth).apply {
        shader = BitmapShader(texture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply { setScale(discDp / texture.width, discDp / texture.height) })
        }
    })
    canvas.drawCircle(c, c, c, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = sheenShader(c) })

    // .vinyl-center-label (%48)
    val label = discDp * 0.48f
    val inset = (discDp - label) / 2
    canvas.drawCssShadow(
        CssShadow(0f, 0f, 18f, 0f, rgba(0, 0, 0, 0.85f)), inset, inset, label, label, label / 2, scale
    )
    canvas.drawCircle(c, c, label / 2 + 1f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = rgba(212, 150, 83, 0.34f).toArgb()
    })
    canvas.translate(inset, inset)
    canvas.scale(label / 200f, label / 200f)
    drawLabel(canvas, context, scale * label / 200f)
    return bitmap.asImageBitmap()
}

/** .vinyl-sheen: conic-gradient(from 118deg, ...). */
private fun sheenShader(c: Float): Shader {
    val stops = listOf(
        0f to 0f, 24f to 0.10f, 48f to 0.03f, 80f to 0f, 196f to 0f,
        226f to 0.08f, 250f to 0.025f, 282f to 0f, 360f to 0f
    )
    return SweepGradient(
        c, c,
        IntArray(stops.size) { rgba(220, 232, 236, stops[it].second).toArgb() },
        FloatArray(stops.size) { stops[it].first / 360f }
    ).apply { setLocalMatrix(Matrix().apply { setRotate(118f - 90f, c, c) }) }
}

/** renderRealisticVinylTexture() ile aynı tohum ve aynı adımlar. */
private fun renderVinylTexture(): Bitmap {
    val size = 512
    val c = size / 2f
    val maxR = size / 2f
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    var seed = 4219L
    fun rand(): Float {
        seed = seed * 16807 % 2147483647
        return ((seed - 1) / 2147483646.0).toFloat()
    }

    fun radial(from: Float, vararg stops: Pair<Float, Int>) = Paint().apply {
        shader = RadialGradient(
            c, c, maxR,
            IntArray(stops.size) { stops[it].second },
            FloatArray(stops.size) { from + stops[it].first * (1 - from) },
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawPaint(
        radial(
            0.42f, 0f to 0xFF121618.toInt(), 0.55f to 0xFF1E2426.toInt(),
            0.85f to 0xFF181C1E.toInt(), 1f to 0xFF0E1112.toInt()
        )
    )

    val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    fun circle(radius: Float, width: Float, color: Color) {
        ring.strokeWidth = width
        ring.color = color.toArgb()
        canvas.drawCircle(c, c, radius, ring)
    }

    var r = maxR * 0.48f
    while (r < maxR - 2) {
        val bandWidth = 4 + rand() * 14
        val bandTone = 22 + rand() * 24
        val bandEnd = min(r + bandWidth, maxR - 2)
        while (r < bandEnd) {
            val jitter = (rand() - 0.5f) * 14
            val lum = (bandTone + jitter).roundToInt().coerceIn(12, 72)
            val lineW = 0.55f + rand() * 0.9f
            val alpha = 0.35f + rand() * 0.55f
            circle(r, lineW, rgba(lum, lum + 4, lum + 6, alpha))
            if (rand() > 0.87f) circle(r + 0.6f, 0.5f, rgba(195, 208, 212, 0.08f + rand() * 0.14f))
            if (rand() > 0.42f) circle(r + lineW * 0.85f, 0.6f, rgba(6, 8, 9, 0.45f + rand() * 0.4f))
            r += 1.05f + rand() * 1.45f
        }
    }
    circle(maxR * 0.49f, 6f, rgba(10, 12, 13, 0.88f))

    val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    repeat(6500) {
        val angle = rand() * 2 * PI.toFloat()
        val dist = maxR * 0.48f + rand() * (maxR * 0.51f)
        val x = c + cos(angle) * dist
        val y = c + sin(angle) * dist
        dot.color = if (rand() > 0.5f) {
            rgba(210, 222, 226, rand() * 0.065f).toArgb()
        } else {
            rgba(5, 7, 8, rand() * 0.12f).toArgb()
        }
        canvas.drawRect(x, y, x + 1, y + 1, dot)
    }
    canvas.drawPaint(radial(0.94f, 0f to 0, 1f to rgba(4, 5, 6, 0.72f).toArgb()))
    return bitmap
}

/** Orta etiketin 200x200'lük SVG'si. */
private fun drawLabel(canvas: Canvas, context: Context, pixelScale: Float) {
    val aa = Paint.ANTI_ALIAS_FLAG
    canvas.drawCircle(100f, 100f, 100f, Paint(aa).apply {
        shader = RadialGradient(
            100f, 96f, 108f,
            intArrayOf(0xFF192124.toInt(), 0xFF0D1214.toInt(), 0xFF070A0B.toInt()),
            floatArrayOf(0f, 0.68f, 1f), Shader.TileMode.CLAMP
        )
    })
    fun ring(r: Float, w: Float, color: Color) = canvas.drawCircle(100f, 100f, r, Paint(aa).apply {
        style = Paint.Style.STROKE
        strokeWidth = w
        this.color = color.toArgb()
    })
    ring(95f, 0.9f, rgba(212, 150, 83, 0.22f))
    ring(89f, 0.7f, rgba(210, 224, 228, 0.045f))
    ring(80f, 0.6f, rgba(210, 224, 228, 0.032f))
    ring(71f, 0.6f, rgba(210, 224, 228, 0.025f))
    ring(62f, 0.6f, rgba(210, 224, 228, 0.02f))

    fun bronze(l: Float, t: Float, r: Float, b: Float) = LinearGradient(
        l, t, r, b,
        intArrayOf(0xFFE8B87D.toInt(), 0xFFC98A4B.toInt(), 0xFF8E5A2B.toInt(), 0xFFD49653.toInt()),
        floatArrayOf(0f, 0.45f, 0.85f, 1f), Shader.TileMode.CLAMP
    )

    fun text(value: String, x: Float, y: Float, sizePx: Float, weight: Int, spacing: Float = 0f) {
        val paint = Paint(aa or Paint.SUBPIXEL_TEXT_FLAG).apply {
            serifFace(context, this, weight)
            textSize = sizePx
            letterSpacing = spacing / sizePx
        }
        val w = paint.measureText(value)
        val fm = paint.fontMetrics
        paint.shader = bronze(x - w / 2, y + fm.ascent, x + w / 2, y + fm.descent)
        canvas.drawText(value, x - w / 2, y, paint)
    }

    canvas.save()
    canvas.translate(0f, 6f)
    text("Radio", 100f, 73f, 23f, 500, 1.4f)
    text("M", 54f, 116f, 42f, 600)
    text("R", 121.5f, 116f, 42f, 600)
    text("E", 148.5f, 116f, 42f, 600)

    canvas.translate(88.5f, 102.5f)
    canvas.drawCircle(0f, 0f, 22f, Paint(aa).apply {
        shader = RadialGradient(
            0f, 0f, 22f,
            intArrayOf(rgba(255, 184, 92, 0.72f).toArgb(), rgba(212, 134, 54, 0.22f).toArgb(), rgba(212, 134, 54, 0f).toArgb()),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
    })
    canvas.drawCircle(0f, 0f, 14.2f, Paint(aa).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        shader = bronze(-14.2f, -14.2f, 14.2f, 14.2f)
    })
    val glowRadius = (2.1f * pixelScale - 0.5f) / 0.57735f / pixelScale
    fun glowing(d: String, width: Float) {
        val path = PathParser().parsePathString(d).toPath().asAndroidPath()
        val paint = Paint(aa).apply {
            style = Paint.Style.STROKE
            strokeWidth = width
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = 0xFFFFCF82.toInt()
        }
        if (glowRadius > 0f) {
            canvas.drawPath(path, Paint(paint).apply { maskFilter = BlurMaskFilter(glowRadius, BlurMaskFilter.Blur.NORMAL) })
        }
        canvas.drawPath(path, paint)
    }
    glowing("M-13.8 0 L-9.5 0 L-7.5 -4 L-5.5 4 L-3.5 0 L3.5 0 L5.5 -4.5 L7.5 4.5 L9.5 0 L13.8 0", 1.2f)
    glowing("M-3.8 -5.5 C-3.8 -9.4 3.8 -9.4 3.8 -5.5 L3.8 5.4 C3.8 7.1 -3.8 7.1 -3.8 5.4 Z", 1.1f)
    glowing("M-1.8 3.4 L-1.8 -2.5 C-1.8 -4.2 1.8 -4.2 1.8 -2.5 L1.8 3.4", 1.0f)
    glowing("M-1.8 7 L-1.8 9.5 M0 7.2 L0 9.9 M1.8 7 L1.8 9.5", 0.95f)
    canvas.restore()

    val caption = Paint(aa or Paint.SUBPIXEL_TEXT_FLAG).apply {
        monoFace(context, this)
        textSize = 6.2f
        letterSpacing = 2.2f / 6.2f
        color = rgba(212, 150, 83, 0.48f).toArgb()
    }
    val line = "33⅓ RPM · HI-FI"
    canvas.drawText(line, 100f - caption.measureText(line) / 2, 156f, caption)
}
