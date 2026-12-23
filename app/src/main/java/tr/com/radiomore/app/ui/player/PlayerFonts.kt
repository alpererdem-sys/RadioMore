@file:OptIn(ExperimentalTextApi::class)

package tr.com.radiomore.app.ui.player

import android.content.Context
import android.graphics.Paint
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.res.ResourcesCompat
import tr.com.radiomore.app.R

// Yazı tipleri github.com/google/fonts deposundan; lisansları assets/licenses içinde (SIL OFL 1.1).

private fun variable(resId: Int, weight: Int) = Font(
    resId, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight))
)

/** Web: 'Cormorant Garamond'. */
internal val SerifEditorial = FontFamily(
    variable(R.font.cormorant_garamond, 400),
    variable(R.font.cormorant_garamond, 500)
)

/** Web: 'Inter'. */
internal val Sans = FontFamily(variable(R.font.inter, 400), variable(R.font.inter, 500))

/** Web: 'JetBrains Mono'. */
internal val MonoTech = FontFamily(variable(R.font.jetbrains_mono, 400), variable(R.font.jetbrains_mono, 500))

/** Plak etiketi gibi doğrudan Canvas'a çizilen yazılar için. */
internal fun serifFace(context: Context, paint: Paint, weight: Int) {
    paint.typeface = ResourcesCompat.getFont(context, R.font.cormorant_garamond)
    paint.fontVariationSettings = "'wght' $weight"
}

internal fun monoFace(context: Context, paint: Paint) {
    paint.typeface = ResourcesCompat.getFont(context, R.font.jetbrains_mono)
    paint.fontVariationSettings = "'wght' 400"
}
