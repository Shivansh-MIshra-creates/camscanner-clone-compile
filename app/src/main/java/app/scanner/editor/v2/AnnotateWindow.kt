package app.scanner.editor.v2

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.delay

/** Annotate: tool segmented, 48dp swatches ring+check, width segmented,
 *  undo/redo. Motion: segmented selection, swatch ring/scale/check, tool icon
 *  crossfade, undo/redo feedback label, press scale. */
@Composable
fun AnnotateWindow(
    state: EditorUiState, canUndo: Boolean, canRedo: Boolean,
    onUndo: () -> Unit, onRedo: () -> Unit,
    onToolSelection: (AnnotateSelection) -> Unit,
    onAdd: (AnnotateSelection) -> Unit, onRetry: () -> Unit,
    pageContent: @Composable () -> Unit,
) {
    val t = theme()
    var tool by remember { mutableStateOf(0) }
    var colour by remember { mutableStateOf(0) }
    var width by remember { mutableStateOf(1) }
    var feedback by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(feedback) {
        if (feedback != null) { delay(1400); feedback = null }
    }
    val colours = t.annotationColours
    val widthsDp = listOf(3f, 6f, 12f) // Fine / Medium / Bold
    fun selection(toolIdx: Int = tool, colourIdx: Int = colour, widthIdx: Int = width) =
        AnnotateSelection(
            AnnotateTool.entries[toolIdx],
            colours[colourIdx].toArgb().toLong() and 0xFFFFFFFFL,
            widthsDp[widthIdx],
        )
    Column(Modifier.fillMaxSize().background(t.desk)) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(t.gutter)) { pageContent() }
        Panel {
            PanelTitle("Annotate")
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Segmented(listOf("Text", "Brush", "Erase"), tool) { tool = it; onToolSelection(selection(toolIdx = it)) }
                AnimatedVisibility(
                    visible = feedback != null,
                    enter = fadeIn(motionTween(Motion.STANDARD_MS)) +
                        slideInVertically(motionTween(Motion.STANDARD_MS)) { it / 2 },
                    exit = fadeOut(motionTween(Motion.MICRO_MS)),
                ) { Text(feedback ?: "", style = captionStyle(), color = t.inkSoft) }
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(t.space3),
            ) {
                colours.forEachIndexed { i, c ->
                    val source = remember { MutableInteractionSource() }
                    val ring = animatedColor(if (i == colour) t.accent else t.hairline, "swatchRing")
                    val swatchScale = animatedFloat(if (i == colour) 1.08f else 1f, "swatchScale")
                    Box(
                        Modifier.size(t.swatch)
                            .graphicsLayer { scaleX = swatchScale; scaleY = swatchScale }
                            .clip(CircleShape).background(c)
                            .border(
                                if (i == colour) t.space1 / 2 else t.hairlineWidth,
                                ring, CircleShape,
                            )
                            .pressScale(source)
                            .clickable(interactionSource = source, indication = ripple()) { colour = i; onToolSelection(selection(colourIdx = i)) },
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedVisibility(
                            visible = i == colour,
                            enter = fadeIn(motionTween(Motion.MICRO_MS)) +
                                scaleIn(motionTween(Motion.MICRO_MS), initialScale = 0.6f),
                            exit = fadeOut(motionTween(Motion.MICRO_MS)) +
                                scaleOut(motionTween(Motion.MICRO_MS), targetScale = 0.6f),
                        ) { CheckmarkDraw(t.annotationCheckColours[i], "Selected colour", t.space6) }
                    }
                }
            }
            Segmented(listOf("Fine", "Medium", "Bold"), width) { width = it; onToolSelection(selection(widthIdx = it)) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                ToolButton(PhosphorIcon.ARROW_COUNTER, "Undo", enabled = canUndo) { onUndo(); feedback = "Undone" }
                ToolButton(PhosphorIcon.ARROW_CLOCKWISE, "Redo", enabled = canRedo) { onRedo(); feedback = "Redone" }
                ToolButton(
                    when (tool) {
                        0 -> PhosphorIcon.TEXT_T
                        1 -> PhosphorIcon.PAINT_BRUSH
                        else -> PhosphorIcon.ERASER
                    },
                    when (tool) { 0 -> "Add text"; 1 -> "Brush"; else -> "Erase" },
                ) { onAdd(selection()) }
            }
        }
        StatePanel(state, "No annotations yet", "Add text", { onAdd(selection()) }, onRetry)
    }
}
