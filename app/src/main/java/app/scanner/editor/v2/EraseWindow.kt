package app.scanner.editor.v2

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput

/** Erase (smart erase / masking): brush over what should disappear; host lane
 *  inpaints. Coverage guard warns before wiping most of a page. Undo motion
 *  via feedback label; brush width slider shows value. */
@Composable
fun EraseWindow(
    state: EditorUiState, strokes: List<List<NormalizedPoint>>,
    onStrokes: (List<List<NormalizedPoint>>) -> Unit, onApply: (brushWidth: Float) -> Unit,
    onAddPage: () -> Unit, onRetry: () -> Unit,
    pageContent: @Composable () -> Unit,
) {
    val t = theme()
    var width by remember { mutableStateOf(0.04f) }
    var current by remember { mutableStateOf<List<NormalizedPoint>>(emptyList()) }
    var feedback by remember { mutableStateOf("") }
    // pointerInput(Unit) below never re-keys, so it must read strokes via
    // updated state; capturing the parameter froze the first (empty) list
    // and every new stroke overwrote all previous ones (P0 verdict row 16).
    val latestStrokes by rememberUpdatedState(strokes)
    val coverage = FeatureLogic.eraseCoverage(strokes, width)
    Column(Modifier.fillMaxSize().background(t.desk)) {
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(t.gutter)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { current = listOf(NormalizedPoint(it.x / size.width, it.y / size.height).clamped()) },
                        onDragEnd = {
                            if (FeatureLogic.strokeKept(current)) onStrokes(latestStrokes + listOf(current))
                            current = emptyList()
                        },
                        onDragCancel = { current = emptyList() },
                    ) { change, _ ->
                        current = current + NormalizedPoint(
                            change.position.x / size.width, change.position.y / size.height,
                        ).clamped()
                    }
                },
        ) {
            pageContent()
            // In-progress brush stroke: visible while dragging, not only
            // after the host receives it on release.
            Canvas(Modifier.fillMaxSize()) {
                // Committed strokes stay visible (multi-stroke accumulate),
                // in-progress stroke drawn stronger on top.
                (strokes + listOf(current)).forEachIndexed { idx, stroke ->
                    if (stroke.size > 1) {
                        val p = Path().apply {
                            moveTo(stroke[0].x * size.width, stroke[0].y * size.height)
                            stroke.drop(1).forEach { lineTo(it.x * size.width, it.y * size.height) }
                        }
                        val alpha = if (idx == strokes.size) 0.5f else 0.35f
                        drawPath(p, t.accent.copy(alpha = alpha), style = Stroke(width = width * size.minDimension))
                    }
                }
            }
        }
        Panel {
            PanelTitle("Erase")
            Text(
                "Brush over marks, stamps or handwriting to remove them.",
                style = bodyStyle(), color = t.inkSoft,
            )
            ValueSlider("Brush width", width, 0.01f .. 0.12f, { v -> "${(v * 100).toInt()}%" }, resetValue = 0.04f) { width = it }
            AnimatedVisibility(
                visible = FeatureLogic.eraseNeedsConfirm(coverage),
                enter = expandVertically(motionTween(Motion.STANDARD_MS)) + fadeIn(motionTween(Motion.STANDARD_MS)),
                exit = shrinkVertically(motionTween(Motion.MICRO_MS)) + fadeOut(motionTween(Motion.MICRO_MS)),
            ) {
                Text(
                    "That covers most of the page. Check before applying.",
                    style = bodyStyle(), color = t.danger,
                )
            }
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                ToolButton(PhosphorIcon.ARROW_COUNTER, "Undo", enabled = strokes.isNotEmpty()) {
                    if (strokes.isNotEmpty()) { onStrokes(strokes.dropLast(1)); feedback = "Undone" }
                }
                ToolButton(PhosphorIcon.TRASH, "Clear", enabled = strokes.isNotEmpty()) { onStrokes(emptyList()); feedback = "Cleared" }
                PrimaryButton("Apply", PhosphorIcon.ERASER, enabled = strokes.isNotEmpty()) { onApply(width) }
            }
            if (feedback.isNotEmpty()) Text(feedback, style = captionStyle(), color = t.inkSoft)
        }
        StatePanel(state, "No page to erase on", "Add page", onAddPage, onRetry)
    }
}
