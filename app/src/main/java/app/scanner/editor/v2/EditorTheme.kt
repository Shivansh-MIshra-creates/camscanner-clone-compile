package app.scanner.editor.v2
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
/** One token system (#103). Three Sir-picked themes, same highlight system:
 *  highlight = accent at 14% fill + 1dp accent hairline. Hairlines over shadows:
 *  no shadow/elevation token exists; separation is tonal step + hairline (gate 6).
 *  Switching theme crossfades every token colour live (260ms, instant if reduced
 *  motion) via CompositionLocal, restyling every window. */
enum class EditorThemeId(val label:String){ CARBON_LIME("Aubergine + Marigold"), CHARCOAL_AMBER("Mocha + Champagne"), CABERNET("Charcoal + Crimson") }
data class EditorTokens(val id:EditorThemeId,val desk:Color,val surface:Color,val panel:Color,val ink:Color,val inkSoft:Color,val hairline:Color,val accent:Color,val onAccent:Color,val danger:Color,val page:Color){
 val highlightFill get()=accent.copy(alpha=0.14f)
 // Exact Sir palette accent for fills (crimson A31C1B etc.); accent above
 // is the readable text/icon tint derived from it. White on crimson 7.67:1.
 val accentFill get()=when(id){EditorThemeId.CARBON_LIME->Color(0xFFEAAA00);EditorThemeId.CHARCOAL_AMBER->Color(0xFFC8792C);EditorThemeId.CABERNET->Color(0xFFA31C1B)}
 val onAccentFill get()=when(id){EditorThemeId.CARBON_LIME->Color(0xFF2A0A26);EditorThemeId.CHARCOAL_AMBER->Color(0xFF3E2E20);EditorThemeId.CABERNET->Color(0xFFFFFFFF)}
 val palA get()=when(id){EditorThemeId.CARBON_LIME->Color(0xFF3A0F34);EditorThemeId.CHARCOAL_AMBER->Color(0xFF5B4632);EditorThemeId.CABERNET->Color(0xFF171717)}
 val palB get()=accentFill
 val palC get()=when(id){EditorThemeId.CARBON_LIME->Color(0xFFDDE3E8);EditorThemeId.CHARCOAL_AMBER->Color(0xFFF4D9A0);EditorThemeId.CABERNET->Color(0xFF06110C)}
 val baseTop get()=when(id){EditorThemeId.CARBON_LIME->Color(0xFF220A20);EditorThemeId.CHARCOAL_AMBER->Color(0xFFFFFFFF);EditorThemeId.CABERNET->Color(0xFF101211)}
 val baseBottom get()=when(id){EditorThemeId.CARBON_LIME->Color(0xFF150714);EditorThemeId.CHARCOAL_AMBER->Color(0xFFFFF8EC);EditorThemeId.CABERNET->Color(0xFF0A0C0B)}
 // Camera/crop/editor stage is black in CamScanner 1:1, all themes.
 val stage get()=Color(0xFF000000); val stageBar get()=Color(0xFF1A1A1A); val onStage get()=Color(0xFFFFFFFF)
 // Symmetrical 4dp spacing scale, complete 1..8; every inset/gap in every
 // window is one of these (gate 11). gutter = canvas/panel edge, aligned.
 val space1=4.dp;val space2=8.dp;val space3=12.dp;val space4=16.dp;val space5=20.dp;val space6=24.dp;val space8=32.dp
 val gutter=space4; val panelGap=space3
 // One radius rule: 12 outer / 6 inner (concentric, gate 6); circles only
 // for shutter + colour swatches, which are round by function.
 val radius=12.dp;val radiusSmall=6.dp;val hairlineWidth=1.dp;val target=48.dp;val handleHit=48.dp;val swatch=48.dp
 val shutter=72.dp;val filterThumbWidth=48.dp;val filterThumbHeight=64.dp
 val signPlacementWidth=120.dp;val signPlacementHeight=48.dp;val signPadHeight=96.dp
 val templateWidth=72.dp;val templateHeight=48.dp;val pageThumbWidth=64.dp;val pageThumbHeight=72.dp
 val motionMs=180
 // Functional ink colours, not UI accents: the one-accent rule (gate 5)
 // governs chrome; ink the user lays on the page is content. Check tint is
 // paired per swatch so the selected check stays visible on light ink.
 val annotationColours get()=listOf(ink,accent,danger,Color(0xFF2F6FED),Color(0xFF1E9E6A),Color(0xFFF2A93B),Color(0xFF8A5CF6),page)
 val annotationCheckColours get()=listOf(desk,onAccent,desk,page,desk,desk,page,desk)
}
val CarbonLime=EditorTokens(EditorThemeId.CARBON_LIME,Color(0xFF150714),Color(0xFF24101F),Color(0xFF2E1730),Color(0xFFF2F4F7),Color(0xFFC9B8C6),Color(0xFF4A2A44),Color(0xFFEAAA00),Color(0xFF2A0A26),Color(0xFFFF7A6B),Color(0xFFFAFAF5))
// Sir (30 Dec): Mocha = white instead of black. White desk/surface/panel,
// mocha-brown ink (8.87:1 on white), soft ink 6.13:1, deep burnt-amber accent
// (derived from palette #C8792C, darkened for text) 5.45:1 both ways with white.
val CharcoalAmber=EditorTokens(EditorThemeId.CHARCOAL_AMBER,Color(0xFFFFF8EC),Color(0xFFFFFFFF),Color(0xFFFFF3DF),Color(0xFF3E2E20),Color(0xFF7A5C3E),Color(0xFFE8D5B5),Color(0xFF9A5A1E),Color(0xFFFFFFFF),Color(0xFFB3261E),Color(0xFFFFFFFF))
val Cabernet=EditorTokens(EditorThemeId.CABERNET,Color(0xFF0A0C0B),Color(0xFF161817),Color(0xFF1F2221),Color(0xFFF2F4F3),Color(0xFFA9B3BA),Color(0xFF2E3331),Color(0xFFE5484D),Color(0xFF200607),Color(0xFFFF8A75),Color(0xFFFBF7F4))
fun tokensFor(id:EditorThemeId)=when(id){EditorThemeId.CARBON_LIME->CarbonLime;EditorThemeId.CHARCOAL_AMBER->CharcoalAmber;EditorThemeId.CABERNET->Cabernet}
val LocalEditorTokens=staticCompositionLocalOf<EditorTokens>{CarbonLime}
@Composable fun EditorTheme(id:EditorThemeId,reducedMotion:Boolean?=null,content:@Composable ()->Unit){
 val systemReduced=rememberSystemReducedMotion()
 val reduced=reducedMotion?:systemReduced
 val target=tokensFor(id)
 val spec=tween<Color>(durationMillis=if(reduced)0 else Motion.THEME_MS,easing=FastOutSlowInEasing)
 val desk by animateColorAsState(target.desk,spec,label="themeDesk")
 val surface by animateColorAsState(target.surface,spec,label="themeSurface")
 val panel by animateColorAsState(target.panel,spec,label="themePanel")
 val ink by animateColorAsState(target.ink,spec,label="themeInk")
 val inkSoft by animateColorAsState(target.inkSoft,spec,label="themeInkSoft")
 val hairline by animateColorAsState(target.hairline,spec,label="themeHairline")
 val accent by animateColorAsState(target.accent,spec,label="themeAccent")
 val onAccent by animateColorAsState(target.onAccent,spec,label="themeOnAccent")
 val danger by animateColorAsState(target.danger,spec,label="themeDanger")
 val page by animateColorAsState(target.page,spec,label="themePage")
 val animated=target.copy(desk=desk,surface=surface,panel=panel,ink=ink,inkSoft=inkSoft,hairline=hairline,accent=accent,onAccent=onAccent,danger=danger,page=page)
 CompositionLocalProvider(LocalEditorTokens provides animated,LocalReducedMotion provides reduced){content()}
}
@Composable fun theme():EditorTokens=LocalEditorTokens.current
