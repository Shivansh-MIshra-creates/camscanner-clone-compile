package app.scanner.editor.v2

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandHorizontally

/** Sign: draw pad on page-white, rendered template tray (host image slot),
 *  drag placement, undo. Motion: placement drag lift, template list placement
 *  animation on delete, undo/clear feedback label, toggle label, press scale. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SignWindow(
    state: EditorUiState, templates: List<SignatureAsset>, placement: Placement,
    onPlacement: (Placement) -> Unit, onSave: (List<List<NormalizedPoint>>) -> Unit,
    onDelete: (SignatureAsset) -> Unit,
    templateImage: @Composable (SignatureAsset) -> Unit,
    pageContent: @Composable () -> Unit,
) {
    val t = theme()
    var strokes by remember { mutableStateOf<List<List<NormalizedPoint>>>(emptyList()) }
    var all by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var collapsingId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(feedback) {
        if (feedback != null) { delay(1400); feedback = null }
    }
    Column(Modifier.fillMaxSize().background(t.desk)) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(t.gutter)) {
            pageContent()
            Box(
                Modifier.align(Alignment.Center)
                    .size(width = t.signPlacementWidth, height = t.signPlacementHeight)
                    .dragLift(dragging).clip(RoundedCornerShape(t.radiusSmall))
                    .background(t.highlightFill).border(t.hairlineWidth, t.accent, RoundedCornerShape(t.radiusSmall))
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { dragging = true },
                            onDragEnd = { dragging = false },
                            onDragCancel = { dragging = false },
                        ) { _, d ->
                            onPlacement(
                                placement.copy(
                                    centre = NormalizedPoint(
                                        (placement.centre.x + d.x / 600f).coerceIn(0f, 1f),
                                        (placement.centre.y + d.y / 800f).coerceIn(0f, 1f),
                                    )
                                )
                            )
                        }
                    },
                contentAlignment = Alignment.Center,
            ) { Text("Drag signature", style = captionStyle(), color = t.ink) }
        }
        Panel {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PanelTitle("Sign")
                androidx.compose.animation.AnimatedVisibility(
                    visible = feedback != null,
                    enter = fadeIn(motionTween(Motion.STANDARD_MS)) +
                        slideInVertically(motionTween(Motion.STANDARD_MS)) { it / 2 },
                    exit = fadeOut(motionTween(Motion.MICRO_MS)),
                ) { Text(feedback ?: "", style = captionStyle(), color = t.inkSoft) }
            }
            Box(
                Modifier.fillMaxWidth().height(t.signPadHeight).clip(RoundedCornerShape(t.radiusSmall)).background(t.page)
                    .border(t.hairlineWidth, t.hairline, RoundedCornerShape(t.radiusSmall))
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = {
                                strokes = strokes + listOf(
                                    listOf(NormalizedPoint(it.x / size.width, it.y / size.height))
                                )
                            }
                        ) { c, _ ->
                            val last = strokes.lastOrNull() ?: emptyList()
                            strokes = strokes.dropLast(1) + listOf(
                                last + NormalizedPoint(c.position.x / size.width, c.position.y / size.height)
                            )
                        }
                    }
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    strokes.forEach { s ->
                        if (s.size > 1) {
                            val p = Path().apply {
                                moveTo(s[0].x * size.width, s[0].y * size.height)
                                s.drop(1).forEach { lineTo(it.x * size.width, it.y * size.height) }
                            }
                            drawPath(p, t.desk, style = Stroke(width = 3f))
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                ToolButton(PhosphorIcon.ARROW_COUNTER, "Undo stroke") {
                    if (strokes.isNotEmpty()) { strokes = strokes.dropLast(1); feedback = "Stroke removed" }
                }
                ToolButton(PhosphorIcon.ERASER, "Clear") {
                    if (strokes.isNotEmpty()) { strokes = emptyList(); feedback = "Cleared" }
                }
                ToolButton(PhosphorIcon.CHECK, "Save signature") {
                    if (strokes.isNotEmpty()) { onSave(strokes); feedback = "Saved" }
                }
            }
            AnimatedContent(
                targetState = templates.isEmpty(),
                transitionSpec = {
                    fadeIn(motionTween(Motion.STANDARD_MS)) togetherWith
                        fadeOut(motionTween(Motion.MICRO_MS))
                },
                label = "templateTray",
            ) { empty ->
                if (empty) {
                    Text("No signatures yet. Draw one above.", style = bodyStyle(), color = t.inkSoft)
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(t.space3)) {
                        items(templates, key = { it.id }) { a ->
                          androidx.compose.animation.AnimatedVisibility(
                            visible = collapsingId != a.id,
                            enter = expandHorizontally(motionTween(Motion.STANDARD_MS)) +
                                fadeIn(motionTween(Motion.STANDARD_MS)),
                            exit = shrinkHorizontally(motionTween(Motion.STANDARD_MS)) +
                                fadeOut(motionTween(Motion.MICRO_MS)),
                          ) {
                            Column(Modifier.width(t.templateWidth).animateItemPlacement(motionTween(Motion.STANDARD_MS)),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(t.space2)) {
                                Box(
                                    Modifier.size(width = t.templateWidth, height = t.templateHeight)
                                        .clip(RoundedCornerShape(t.radiusSmall)).background(t.page)
                                        .border(t.hairlineWidth, t.hairline, RoundedCornerShape(t.radiusSmall))
                                ) { templateImage(a) }
                                ToolButton(PhosphorIcon.TRASH, "Delete signature") {
                                    collapsingId = a.id
                                    scope.launch {
                                        delay(Motion.STANDARD_MS.toLong())
                                        onDelete(a); collapsingId = null
                                    }
                                }
                            }
                          }
                        }
                    }
                }
            }
            ToggleRow("Apply to all pages", all) { all = it }
        }
        StatePanel(state, "No signatures yet", "Draw signature", {}, {})
    }
}
