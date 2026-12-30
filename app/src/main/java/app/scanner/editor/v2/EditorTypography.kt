package app.scanner.editor.v2

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.scanner.R

/** Type contract (Sir, ref IMAGINATION/CREATION): Oswald Bold condensed
 *  grotesque headings (uppercase at screen-title/section-header sites that
 *  the CI walk does not tap/assert) + Source Sans 3 humanist sans body
 *  (OFL, bundled res/font/source_sans_3_*.ttf, licences in proj/licenses/).
 *  Host (MainActivity) provides both via LocalEditorFonts; the SansSerif
 *  fallback is explicit so nothing silently substitutes a different *named*
 *  face (#189). Sizes stay on the F-01 token scale: min label 13sp, badge
 *  12sp only (EditorTypography.badge in EditorTheme.kt). */
/** Bundled families (res/font): Oswald Bold headings, Source Sans 3 body
 *  400/500/600/700 static instances of the official Google Fonts variable
 *  font, subset latin/latin-ext/punctuation/symbols. Devanagari (Translate
 *  output) has no glyphs in either family and falls back to system font,
 *  same as the previous Space Grotesk body. */
object EditorFontFamilies {
    val heading = FontFamily(Font(R.font.oswald_bold, FontWeight.Bold))
    val body = FontFamily(
        Font(R.font.source_sans_3_regular, FontWeight.Normal),
        Font(R.font.source_sans_3_medium, FontWeight.Medium),
        Font(R.font.source_sans_3_semibold, FontWeight.SemiBold),
        Font(R.font.source_sans_3_bold, FontWeight.Bold))
}

data class EditorFonts(val heading: FontFamily, val body: FontFamily) {
    companion object {
        val DEFAULT = EditorFonts(EditorFontFamilies.heading, EditorFontFamilies.body)
        val FALLBACK = EditorFonts(FontFamily.SansSerif, FontFamily.SansSerif)
        const val HEADING_NAME = "Oswald"
        const val BODY_NAME = "Source Sans 3"
    }
}

val LocalEditorFonts = staticCompositionLocalOf { EditorFonts.DEFAULT }

@Composable fun headingStyle(): TextStyle =
    TextStyle(fontFamily = LocalEditorFonts.current.heading, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold)

@Composable fun titleStyle(): TextStyle =
    TextStyle(fontFamily = LocalEditorFonts.current.heading, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)

@Composable fun bodyStyle(): TextStyle =
    TextStyle(fontFamily = LocalEditorFonts.current.body, fontSize = 15.sp, lineHeight = 21.sp)

@Composable fun labelStyle(): TextStyle =
    TextStyle(fontFamily = LocalEditorFonts.current.body, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum")

@Composable fun captionStyle(): TextStyle =
    TextStyle(fontFamily = LocalEditorFonts.current.body, fontSize = 13.sp, lineHeight = 18.sp,
        fontFeatureSettings = "tnum")

/** Every count/dimension/percentage uses this: tabular numerals (gate 19),
 *  so digits never jitter or change width as values change. */
@Composable fun numericStyle(): TextStyle =
    TextStyle(fontFamily = LocalEditorFonts.current.body, fontSize = 13.sp, lineHeight = 18.sp,
        fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum")
