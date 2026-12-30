package app.scanner.editor.v2
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
/** One token system (#103). Four Sir-picked themes, same highlight system:
 *  highlight = accent at 14% fill + 1dp accent hairline. Hairlines over shadows:
 *  no shadow/elevation token exists; separation is tonal step + hairline (gate 6).
 *  Switching theme crossfades every token colour live (260ms, instant if reduced
 *  motion) via CompositionLocal, restyling every window. */
enum class EditorThemeId(val label:String){ CARBON_LIME("Aubergine + Marigold"), CHARCOAL_AMBER("Mocha + Champagne"), CABERNET("Charcoal + Crimson"), CREAM_AMBER("Cream Amber") }
data class EditorTokens(val id:EditorThemeId,val desk:Color,val surface:Color,val panel:Color,val ink:Color,val inkSoft:Color,val hairline:Color,val accent:Color,val onAccent:Color,val danger:Color,val page:Color,
 val accentFillO:Color?=null,val onAccentFillO:Color?=null,val palAO:Color?=null,val palCO:Color?=null,val baseTopO:Color?=null,val baseBottomO:Color?=null){
 val highlightFill get()=accent.copy(alpha=0.14f)
 // F-02 uniform icon chip: ONE chip token everywhere (home/tools/
 // onboarding/settings). Accent fill only for selected/primary.
 val surfaceRaised get()=panel; val line get()=hairline
 val chipFill get()=surfaceRaised; val chipLine get()=line
 // F-03 accent lock: tool/home/onboarding icons are accent on chipFill,
 // never per-tool red/gray families. ink/inkSoft = secondary text and
 // unselected nav only. danger = destructive CONFIRM or selection bar
 // only, never a resting row action (Files row Delete is inkSoft).
 // Exact Sir palette accent for fills (crimson A31C1B etc.); accent above
 // is the readable text/icon tint derived from it. White on crimson 7.67:1.
 val accentFill get()=accentFillO?:when(id){EditorThemeId.CARBON_LIME->Color(0xFFEAAA00);EditorThemeId.CHARCOAL_AMBER->Color(0xFFC8792C);EditorThemeId.CABERNET->Color(0xFFA31C1B);EditorThemeId.CREAM_AMBER->Color(0xFFF0A040)}
 val onAccentFill get()=onAccentFillO?:when(id){EditorThemeId.CARBON_LIME->Color(0xFF2A0A26);EditorThemeId.CHARCOAL_AMBER->Color(0xFF3E2E20);EditorThemeId.CABERNET->Color(0xFFFFFFFF);EditorThemeId.CREAM_AMBER->Color(0xFF301030)}
 val palA get()=palAO?:when(id){EditorThemeId.CARBON_LIME->Color(0xFF3A0F34);EditorThemeId.CHARCOAL_AMBER->Color(0xFF5B4632);EditorThemeId.CABERNET->Color(0xFF171717);EditorThemeId.CREAM_AMBER->Color(0xFFF0C070)}
 val palB get()=accentFill
 val palC get()=palCO?:when(id){EditorThemeId.CARBON_LIME->Color(0xFFDDE3E8);EditorThemeId.CHARCOAL_AMBER->Color(0xFFF4D9A0);EditorThemeId.CABERNET->Color(0xFF06110C);EditorThemeId.CREAM_AMBER->Color(0xFFD0C0E0)}
 val baseTop get()=baseTopO?:when(id){EditorThemeId.CARBON_LIME->Color(0xFF220A20);EditorThemeId.CHARCOAL_AMBER->Color(0xFFFFFFFF);EditorThemeId.CABERNET->Color(0xFF101211);EditorThemeId.CREAM_AMBER->Color(0xFFFBFAF5)}
 val baseBottom get()=baseBottomO?:when(id){EditorThemeId.CARBON_LIME->Color(0xFF150714);EditorThemeId.CHARCOAL_AMBER->Color(0xFFFFF8EC);EditorThemeId.CABERNET->Color(0xFF0A0C0B);EditorThemeId.CREAM_AMBER->Color(0xFFFBF3E6)}
 // Camera/crop/editor stage is black in CamScanner 1:1, all themes.
 val stage get()=Color(0xFF000000); val stageBar get()=Color(0xFF1A1A1A); val onStage get()=Color(0xFFFFFFFF)
 // Onboarding illustration card: artwork is cream in every theme, so the
 // card stays cream on dark bases too (same value, never theme-lerped away).
 val creamCard get()=Color(0xFFFBF3E4)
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
// Sir (30 Dec): Cream Amber = onboarding artwork palette, DEFAULT on fresh
// install. 60 cream base (#FBF3E6/#FBFAF5) / 30 white panel + lavender
// hairline/glow / 10 amber fill + aubergine ink. Contrast: ink/cream 15.34,
// inkSoft #6B5570/cream 6.04, accent text #8A5A12/cream 5.37 AA, white on
// accent 5.91, ink on amber fill #F0A040 7.89 AAA (onAccentFill is ink,
// never white: white/amber is 2.14). Glow: palB amber pool, amber+lavender
// peach-tan pool, palC lavender #D0C0E0 pool; palA peach #F0C070 token
// (light-theme alphas/grain in MainActivity isLight branch).
val CreamAmber=EditorTokens(EditorThemeId.CREAM_AMBER,Color(0xFFFBF3E6),Color(0xFFFBFAF5),Color(0xFFFFFFFF),Color(0xFF301030),Color(0xFF6B5570),Color(0xFFD0C0E0),Color(0xFF8A5A12),Color(0xFFFFFFFF),Color(0xFFB3261E),Color(0xFFFBFAF5))
fun tokensFor(id:EditorThemeId)=when(id){EditorThemeId.CARBON_LIME->CarbonLime;EditorThemeId.CHARCOAL_AMBER->CharcoalAmber;EditorThemeId.CABERNET->Cabernet;EditorThemeId.CREAM_AMBER->CreamAmber}
val LocalEditorTokens=staticCompositionLocalOf<EditorTokens>{CreamAmber}
/** Lerp EVERY token (base + derived fills/palette/background) with one
 *  shared fraction: a theme switch can never show a mixed frame (pale new
 *  background with old dark cards) because all colours move together. */
fun lerpTokens(a:EditorTokens,b:EditorTokens,f:Float):EditorTokens{
 if(f<=0f) return a; if(f>=1f) return b
 return b.copy(desk=lerp(a.desk,b.desk,f),surface=lerp(a.surface,b.surface,f),
  panel=lerp(a.panel,b.panel,f),ink=lerp(a.ink,b.ink,f),inkSoft=lerp(a.inkSoft,b.inkSoft,f),
  hairline=lerp(a.hairline,b.hairline,f),accent=lerp(a.accent,b.accent,f),
  onAccent=lerp(a.onAccent,b.onAccent,f),danger=lerp(a.danger,b.danger,f),page=lerp(a.page,b.page,f),
  accentFillO=lerp(a.accentFill,b.accentFill,f),onAccentFillO=lerp(a.onAccentFill,b.onAccentFill,f),
  palAO=lerp(a.palA,b.palA,f),palCO=lerp(a.palC,b.palC,f),
  baseTopO=lerp(a.baseTop,b.baseTop,f),baseBottomO=lerp(a.baseBottom,b.baseBottom,f))
}
@Composable fun EditorTheme(id:EditorThemeId,reducedMotion:Boolean?=null,content:@Composable ()->Unit){
 val systemReduced=rememberSystemReducedMotion()
 val reduced=reducedMotion?:systemReduced
 var from by remember{mutableStateOf(tokensFor(id))}
 var toId by remember{mutableStateOf(id)}
 val progress=remember{Animatable(1f)}
 LaunchedEffect(id){
  if(id!=toId){
   from=lerpTokens(from,tokensFor(toId),progress.value); toId=id
   if(reduced) progress.snapTo(1f) else {
    progress.snapTo(0f)
    progress.animateTo(1f,tween(Motion.THEME_MS,easing=FastOutSlowInEasing))
   }
  }
 }
 val animated=lerpTokens(from,tokensFor(toId),progress.value)
 CompositionLocalProvider(LocalEditorTokens provides animated,LocalReducedMotion provides reduced,LocalEditorFonts provides EditorFonts.DEFAULT){content()}
}
@Composable fun theme():EditorTokens=LocalEditorTokens.current

/** F-01 type tokens: ALL text routes through these sizes. Min label
 *  13sp; badge (page-number pill only) 12sp. No hardcoded fontSize
 *  literals outside this object. */
object EditorTypography{
 val display=42.sp; val headline=26.sp; val title=20.sp; val subtitle=18.sp
 val bodyLarge=17.sp; val body=16.sp; val bodySmall=15.sp
 val labelLarge=14.sp; val label=13.sp; val caption=13.sp; val badge=12.sp
}
