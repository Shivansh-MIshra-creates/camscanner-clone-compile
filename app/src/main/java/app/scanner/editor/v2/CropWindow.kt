package app.scanner.editor.v2
import androidx.compose.ui.unit.dp

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/** Crop: document hero on desk, 48dp handles, invalid blocked. Motion: quad
 *  settle (spring to target on release / Auto / Whole / Reset, snap while
 *  dragging), handle drag lift, stroke colour valid/invalid crossfade, error
 *  expands in, segmented + press microanimations. Page image = host slot. */

@Composable
private fun animatedPoint(point: NormalizedPoint, dragging: Boolean, label: String): NormalizedPoint {
    val reduced = LocalReducedMotion.current
    val spec = if (dragging || reduced) tween<Float>(0)
    else spring(dampingRatio = 0.8f, stiffness = 380f)
    val x by animateFloatAsState(point.x, spec, label = label + "X")
    val y by animateFloatAsState(point.y, spec, label = label + "Y")
    return NormalizedPoint(x, y)
}

@Composable
fun CropWindow(
    state: EditorUiState, quad: CropQuad, onQuad: (CropQuad) -> Unit,
    onRotate: (Int) -> Unit, pageContent: @Composable () -> Unit,
) {
    val t = theme()
    var manual by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(-1) }
    val shown = CropQuad(
        animatedPoint(quad.tl, dragging == 0, "quadTl"),
        animatedPoint(quad.tr, dragging == 1, "quadTr"),
        animatedPoint(quad.br, dragging == 2, "quadBr"),
        animatedPoint(quad.bl, dragging == 3, "quadBl"),
        quad.manual,
    )
    val stroke = animatedColor(if (quad.isValid()) t.accent else t.danger, "cropStroke")
    Column(Modifier.fillMaxSize().background(t.desk)) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(t.gutter)) {
            pageContent()
            Canvas(Modifier.fillMaxSize()) {
                val p = listOf(shown.tl, shown.tr, shown.br, shown.bl)
                    .map { Offset(it.x * size.width, it.y * size.height) }
                val path = Path().apply {
                    moveTo(p[0].x, p[0].y); p.drop(1).forEach { lineTo(it.x, it.y) }; close()
                }
                // Desk halo under accent: quad stays visible on white page and
                // dark desk alike (accent alone fails contrast on page).
                drawPath(path, t.desk, style = Stroke(width = 7f))
                drawPath(path, stroke, style = Stroke(width = 3f))
            }
            listOf(quad.tl, quad.tr, quad.br, quad.bl).forEachIndexed { i, pt ->
                val shownPt = listOf(shown.tl, shown.tr, shown.br, shown.bl)[i]
                Box(Modifier.fillMaxSize()) {
                    Box(
                        Modifier.offset(x = (shownPt.x * 300).dp, y = (shownPt.y * 400).dp)
                            .size(t.handleHit).dragLift(dragging == i)
                            .semantics {
                                contentDescription =
                                    "Crop corner ${i + 1}, ${(pt.x * 100).toInt()} percent across"
                            }
                            .pointerInput(i, quad) {
                                detectDragGestures(
                                    onDragStart = { dragging = i },
                                    onDragEnd = { dragging = -1 },
                                    onDragCancel = { dragging = -1 },
                                ) { _, d ->
                                    manual = true
                                    val n = NormalizedPoint(
                                        (pt.x + d.x / 600f).coerceIn(0f, 1f),
                                        (pt.y + d.y / 800f).coerceIn(0f, 1f),
                                    )
                                    onQuad(
                                        when (i) {
                                            0 -> quad.copy(tl = n, manual = true)
                                            1 -> quad.copy(tr = n, manual = true)
                                            2 -> quad.copy(br = n, manual = true)
                                            else -> quad.copy(bl = n, manual = true)
                                        }
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.size(t.space4).clip(RoundedCornerShape(t.radiusSmall)).background(stroke)
                                .border(t.hairlineWidth, t.desk)
                        )
                    }
                }
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = !quad.isValid(),
            enter = expandVertically(motionTween(Motion.STANDARD_MS)) + fadeIn(motionTween(Motion.STANDARD_MS)),
            exit = shrinkVertically(motionTween(Motion.STANDARD_MS)) + fadeOut(motionTween(Motion.MICRO_MS)),
        ) {
            Text(
                "Crop area is too small. Drag a corner outward.",
                style = bodyStyle(), color = t.danger,
                modifier = Modifier.padding(horizontal = t.gutter, vertical = t.space2),
            )
        }
        Panel {
            PanelTitle("Crop")
            Segmented(listOf("Auto border", "Whole image", "Manual"), if (manual) 2 else 0) {
                manual = it == 2
                if (it == 1) onQuad(CropQuad.WHOLE)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                ToolButton(PhosphorIcon.ROTATE_LEFT, "Rotate left") { onRotate(-90) }
                ToolButton(PhosphorIcon.ROTATE_RIGHT, "Rotate right") { onRotate(90) }
                ToolButton(PhosphorIcon.ARROW_COUNTER, "Reset crop") {
                    manual = false; onQuad(CropQuad.WHOLE)
                }
            }
        }
        StatePanel(state, "No page yet", "Add page", {}, {})
    }
}

/** Tool button: press scale, selection fill/tint/label crossfade, icon crossfade. */
@Composable
fun ToolButton(icon: PhosphorIcon, label: String, selected: Boolean = false, onClick: () -> Unit) {
    val t = theme()
    val source = remember { MutableInteractionSource() }
    val fill = animatedColor(if (selected) t.highlightFill else t.panel, "toolFill")
    val tint = animatedColor(if (selected) t.accent else t.ink, "toolTint")
    val labelColor = animatedColor(if (selected) t.ink else t.inkSoft, "toolLabel")
    Column(
        Modifier.height(t.target + t.space2).widthIn(min = t.target + t.space4)
            .clip(RoundedCornerShape(t.radiusSmall)).background(fill).pressScale(source)
            .clickable(interactionSource = source, indication = ripple()) { onClick() }
            .padding(horizontal = t.space2, vertical = t.space1),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(t.space1, Alignment.CenterVertically),
    ) {
        ModeIcon(icon, label, tint)
        Text(label, style = captionStyle(), color = labelColor, maxLines = 1)
    }
}
