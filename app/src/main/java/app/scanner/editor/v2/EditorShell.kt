package app.scanner.editor.v2

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip

/** Shell: top bar, one mode at a time, labelled Phosphor tool strip, live theme
 *  switch. Motion: window transitions slide by strip direction + fade (fade
 *  only if reduced motion), tool-strip selection fill/tint crossfades with
 *  press scale, dirty label expands in, theme colours crossfade in EditorTheme. */
enum class EditorWindow(val label: String, val icon: PhosphorIcon) {
    CROP("Crop", PhosphorIcon.CROP), FILTERS("Filters", PhosphorIcon.SLIDERS),
    SIGN("Sign", PhosphorIcon.SIGNATURE), WATERMARK("Watermark", PhosphorIcon.DROP),
    ANNOTATE("Annotate", PhosphorIcon.NOTE_PENCIL), PAGES("Pages", PhosphorIcon.STACK),
}

@Composable
fun EditorShell(
    title: String, dirty: Boolean, window: EditorWindow, themeId: EditorThemeId,
    onWindow: (EditorWindow) -> Unit, onTheme: (EditorThemeId) -> Unit,
    onBack: () -> Unit, onDone: () -> Unit, content: @Composable (EditorWindow) -> Unit,
) {
    EditorTheme(themeId) {
        val t = theme()
        val reduced = LocalReducedMotion.current
        var themes by remember { mutableStateOf(false) }
        Column(Modifier.fillMaxSize().background(t.desk)) {
            Row(
                Modifier.fillMaxWidth().background(t.surface)
                    .padding(horizontal = t.gutter, vertical = t.space2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToolButton(PhosphorIcon.ARROW_LEFT, "Back") { onBack() }
                Column(Modifier.weight(1f)) {
                    Text(title, style = titleStyle(), color = t.ink, maxLines = 1)
                    AnimatedVisibility(
                        visible = dirty,
                        enter = fadeIn(motionTween(Motion.STANDARD_MS)),
                        exit = fadeOut(motionTween(Motion.MICRO_MS)),
                    ) { Text("Unsaved changes", style = captionStyle(), color = t.inkSoft) }
                }
                ToolButton(PhosphorIcon.DROP, themeId.label) { themes = true }
                PrimaryButton("Done", PhosphorIcon.CHECK, onClick = onDone)
            }
            Box(Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = window,
                    transitionSpec = {
                        val forward = targetState.ordinal > initialState.ordinal
                        if (reduced) {
                            fadeIn(motionTween(Motion.MICRO_MS, reduced)) togetherWith
                                fadeOut(motionTween(Motion.MICRO_MS, reduced))
                        } else {
                            (slideInHorizontally(motionTween(Motion.WINDOW_MS, reduced)) {
                                if (forward) it / 3 else -it / 3
                            } + fadeIn(motionTween(Motion.WINDOW_MS, reduced))) togetherWith
                                (slideOutHorizontally(motionTween(Motion.WINDOW_MS, reduced)) {
                                    if (forward) -it / 3 else it / 3
                                } + fadeOut(motionTween(Motion.MICRO_MS, reduced)))
                        }
                    },
                    label = "editorWindow",
                ) { w -> content(w) }
            }
            Row(
                Modifier.fillMaxWidth().background(t.surface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = t.gutter, vertical = t.space2),
                horizontalArrangement = Arrangement.spacedBy(t.space2),
            ) {
                EditorWindow.entries.forEach { w ->
                    ToolButton(w.icon, w.label, selected = w == window) { onWindow(w) }
                }
            }
            if (themes) ThemeSheet(themeId, { themes = false }) { themes = false; onTheme(it) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeSheet(current: EditorThemeId, onDismiss: () -> Unit, onTheme: (EditorThemeId) -> Unit) {
    val t = theme()
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = t.panel,
        shape = RoundedCornerShape(topStart = t.radius, topEnd = t.radius)) {
        SheetEntrance {
            Column(Modifier.padding(t.space4), verticalArrangement = Arrangement.spacedBy(t.space2)) {
                PanelTitle("Theme")
                EditorThemeId.entries.forEach { id ->
                    val tk = tokensFor(id)
                    val source = remember { MutableInteractionSource() }
                    val fill = animatedColor(if (id == current) t.highlightFill else t.panel, "themeRowFill")
                    Row(
                        Modifier.fillMaxWidth().height(t.target).background(fill).pressScale(source)
                            .clickable(interactionSource = source, indication = ripple()) { onTheme(id) }
                            .padding(horizontal = t.space3),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(t.space6).clip(RoundedCornerShape(t.radiusSmall)).background(tk.desk)
                            .border(t.hairlineWidth, tk.accent, RoundedCornerShape(t.radiusSmall)))
                        Spacer(Modifier.width(t.space3))
                        Text(id.label, style = bodyStyle(), color = t.ink)
                        Spacer(Modifier.weight(1f))
                        Box(Modifier.size(t.space6), contentAlignment = Alignment.Center) {
                            if (id == current) CheckmarkDraw(t.accent, "Selected theme", t.space6)
                        }
                    }
                }
            }
        }
    }
}
