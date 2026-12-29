package app.scanner.editor.v2

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFeatureSettings
import androidx.compose.ui.unit.sp

/** Type contract (L-CAM-03): Sora bold headings + Manrope body, clean luxurious.
 *  Build-only, no download: host lane bundles the two families (licence-checked)
 *  and provides them via LocalEditorFonts; default falls back to SansSerif so
 *  nothing silently substitutes a different *named* face (#189) — the fallback
 *  is explicit in code and named as a gap in the report until host supplies
 *  Sora/Manrope FontFamily instances. Sizes stay on the token scale (gate 14:
 *  <=5 sizes, 2 families + tabular numerals). */
data class EditorFonts(val heading: FontFamily, val body: FontFamily) {
    companion object {
        val FALLBACK = EditorFonts(FontFamily.SansSerif, FontFamily.SansSerif)
        const val HEADING_NAME = "Sora"
        const val BODY_NAME = "Manrope"
    }
}

val LocalEditorFonts = staticCompositionLocalOf { EditorFonts.FALLBACK }

@Composable fun headingStyle(): TextStyle =
    TextStyle(fontFamily = LocalEditorFonts.current.heading, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold)

@Composable fun titleStyle(): TextStyle =
    TextStyle(fontFamily = LocalEditorFonts.current.heading, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)

@Composable fun bodyStyle(): TextStyle =
    TextStyle(fontFamily = LocalEditorFonts.current.body, fontSize = 15.sp, lineHeight = 21.sp)

@Composable fun labelStyle(): TextStyle =
    TextStyle(fontFamily = LocalEditorFonts.current.body, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium,
        fontFeatureSettings = FontFeatureSettings("tnum"))

@Composable fun captionStyle(): TextStyle =
    TextStyle(fontFamily = LocalEditorFonts.current.body, fontSize = 12.sp, lineHeight = 16.sp,
        fontFeatureSettings = FontFeatureSettings("tnum"))

/** Every count/dimension/percentage uses this: tabular numerals (gate 19),
 *  so digits never jitter or change width as values change. */
@Composable fun numericStyle(): TextStyle =
    TextStyle(fontFamily = LocalEditorFonts.current.body, fontSize = 13.sp, lineHeight = 18.sp,
        fontWeight = FontWeight.Medium, fontFeatureSettings = FontFeatureSettings("tnum"))
