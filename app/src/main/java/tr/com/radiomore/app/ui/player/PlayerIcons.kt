package tr.com.radiomore.app.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Web'deki satır içi SVG'lerin bir parçası. [stroke] null ise dolgu. */
internal class SvgPart(
    val d: String,
    val stroke: Float? = null,
    val round: Boolean = true,
    val alpha: Float = 1f
)

private fun circle(cx: Float, cy: Float, r: Float) =
    "M${cx - r} $cy A$r $r 0 1 1 ${cx + r} $cy A$r $r 0 1 1 ${cx - r} $cy Z"

private fun roundRect(x: Float, y: Float, w: Float, h: Float, r: Float) =
    "M${x + r} $y H${x + w - r} A$r $r 0 0 1 ${x + w} ${y + r} V${y + h - r} A$r $r 0 0 1 ${x + w - r} ${y + h} " +
        "H${x + r} A$r $r 0 0 1 $x ${y + h - r} V${y + r} A$r $r 0 0 1 ${x + r} $y Z"

private const val SPEAKER = "M11 5 L6 9 H2 V15 H6 L11 19 V5 Z"

internal object PlayerIcons {
    val Play = listOf(
        SvgPart("M8 5.14 V18.86 A1 1 0 0 0 9.52 19.71 L20.32 12.85 A1 1 0 0 0 20.32 11.15 L9.52 4.29 A1 1 0 0 0 8 5.14 Z")
    )
    val Pause = listOf(
        SvgPart(roundRect(6.5f, 5f, 4f, 14f, 1f)),
        SvgPart(roundRect(13.5f, 5f, 4f, 14f, 1f))
    )
    val Spinner = listOf(
        SvgPart(circle(12f, 12f, 9f), stroke = 2.5f, alpha = 0.25f),
        SvgPart("M4 12 A8 8 0 0 1 12 4 V1.5 C6.2 1.5 1.5 6.2 1.5 12 H4 Z", alpha = 0.9f)
    )
    val VolumeOn = listOf(
        SvgPart(SPEAKER, stroke = 1.5f),
        SvgPart("M15.54 8.46 A5 5 0 0 1 15.54 15.53", stroke = 1.5f)
    )
    val VolumeOff = listOf(
        SvgPart(SPEAKER, stroke = 1.5f),
        SvgPart("M22 9 L16 15 M16 9 L22 15", stroke = 1.5f)
    )
    val Instagram = listOf(
        SvgPart(roundRect(2.5f, 2.5f, 19f, 19f, 5f), stroke = 1.75f),
        SvgPart(circle(12f, 12f, 4.2f), stroke = 1.75f),
        SvgPart(circle(17.5f, 6.5f, 0.8f))
    )
    val Mail = listOf(
        SvgPart(roundRect(2.5f, 4.5f, 19f, 15f, 2.5f), stroke = 1.75f),
        SvgPart("M3.5 6.5 L12 13 L20.5 6.5", stroke = 1.75f)
    )
    val ArrowUpRight = listOf(
        SvgPart("M2.5 9.5 L9.5 2.5 M9.5 2.5 H4 M9.5 2.5 V8", stroke = 1.2f, round = false)
    )
    val Close = listOf(SvgPart("M3 3 L11 11 M11 3 L3 11", stroke = 1.4f, round = false))
}

@Composable
internal fun SvgIcon(
    parts: List<SvgPart>,
    color: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    viewBox: Float = 24f
) {
    val paths = remember(parts) { parts.map { it to PathParser().parsePathString(it.d).toPath() } }
    Canvas(modifier.size(size)) {
        scale(this.size.width / viewBox, pivot = Offset.Zero) {
            paths.forEach { (part, path) ->
                drawPath(
                    path = path,
                    color = color,
                    alpha = part.alpha,
                    style = part.stroke?.let {
                        Stroke(
                            width = it,
                            cap = StrokeCap.Round,
                            join = if (part.round) StrokeJoin.Round else StrokeJoin.Miter
                        )
                    } ?: Fill
                )
            }
        }
    }
}

internal val IconPlaySize = 20.dp
