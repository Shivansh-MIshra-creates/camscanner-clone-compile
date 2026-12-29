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
enum class EditorThemeId(val label:String){ CARBON_LIME("Carbon + Lime"), CHARCOAL_AMBER("Charcoal + Amber"), CABERNET("Cabernet") }
data class EditorTokens(val id:EditorThemeId,val desk:Color,val surface:Color,val panel:Color,val ink:Color,val inkSoft:Color,val hairline:Color,val accent:Color,val onAccent:Color,val danger:Color,val page:Color){
 val highlightFill get()=accent.copy(alpha=0.14f)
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
val CarbonLime=EditorTokens(EditorThemeId.CARBON_LIME,Color(0xFF101312),Color(0xFF171B19),Color(0xFF1E2421),Color(0xFFF2F4EF),Color(0xFFB9C2B8),Color(0xFF2E3631),Color(0xFFB7E332),Color(0xFF162006),Color(0xFFFF7A6B),Color(0xFFFAFAF5))
val CharcoalAmber=EditorTokens(EditorThemeId.CHARCOAL_AMBER,Color(0xFF141210),Color(0xFF1C1916),Color(0xFF26211C),Color(0xFFF5EFE6),Color(0xFFC4B8A6),Color(0xFF3A332B),Color(0xFFF2A93B),Color(0xFF241503),Color(0xFFFF7A6B),Color(0xFFFBF8F1))
val Cabernet=EditorTokens(EditorThemeId.CABERNET,Color(0xFF170F12),Color(0xFF21161B),Color(0xFF2B1D24),Color(0xFFF6EEF1),Color(0xFFC9B4BC),Color(0xFF43303A),Color(0xFFD65A78),Color(0xFF2A0A12),Color(0xFFFF8A75),Color(0xFFFBF7F4))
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
