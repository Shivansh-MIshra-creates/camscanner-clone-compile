package app.scanner.editor.v2

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput

/** Watermark: drag on page, opacity value, tile as switch, plain copy.
 *  Motion: drag lift, opacity alpha follows slider smoothly, text/image
 *  segmented + field expand, toggle labels, press scale. */
@Composable
fun WatermarkWindow(
    state: EditorUiState, spec: WatermarkSpec, onSpec: (WatermarkSpec?) -> Unit,
    onPickImage: () -> Unit, onRetry: () -> Unit,
    pageContent: @Composable () -> Unit,
) {
    val t = theme()
    val currentSpec by rememberUpdatedState(spec)
    var dragging by remember { mutableStateOf(false) }
    val shownOpacity = animatedFloat(spec.opacity, "watermarkOpacity", Motion.STANDARD_MS)
    Column(Modifier.fillMaxSize().background(t.desk)) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(t.gutter)) {
            pageContent()
            Box(
                Modifier.align(BiasAlignment(
                    spec.centre.x.coerceIn(0f, 1f) * 2f - 1f,
                    spec.centre.y.coerceIn(0f, 1f) * 2f - 1f,
                )).dragLift(dragging).clip(RoundedCornerShape(t.radiusSmall))
                    .background(t.highlightFill).border(t.hairlineWidth, t.accent, RoundedCornerShape(t.radiusSmall))
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { dragging = true },
                            onDragEnd = { dragging = false },
                            onDragCancel = { dragging = false },
                        ) { _, d ->
                            val moved = NormalizedPoint(
                                (currentSpec.centre.x + d.x / 600f).coerceIn(0f, 1f),
                                (currentSpec.centre.y + d.y / 800f).coerceIn(0f, 1f),
                            )
                            onSpec(currentSpec.copy(
                                centre = moved,
                                position = FeatureLogic.watermarkPosition(moved),
                            ))
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    spec.text ?: "Watermark", style = headingStyle(),
                    color = t.ink.copy(alpha = shownOpacity),
                    modifier = Modifier.padding(t.space4),
                )
            }
        }
        Panel {
            PanelTitle("Watermark")
            // Image: host picker runs, then host sets spec.imageUri via onSpec
            // (selection follows the spec). Text: clears the image, keeps text.
            Segmented(listOf("Text", "Image"), if (spec.imageUri == null) 0 else 1) {
                if (it == 1) onPickImage() else onSpec(spec.copy(imageUri = null))
            }
            ExpandingSection(visible = spec.imageUri == null) {
                OutlinedTextField(
                    spec.text ?: "", { onSpec(spec.copy(text = it)) },
                    label = { Text("Watermark text") }, textStyle = bodyStyle(),
                    shape = RoundedCornerShape(t.radiusSmall),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = t.accent, focusedLabelColor = t.accent,
                        focusedTextColor = t.ink, unfocusedTextColor = t.ink,
                    ),
                )
            }
            ValueSlider("Opacity", spec.opacity, 0.05f .. 0.9f, { v -> "${(v * 100).toInt()}%" }, resetValue = 0.25f) {
                onSpec(spec.copy(opacity = it))
            }
            ToggleRow("Repeat across page", spec.tiled) { onSpec(spec.copy(tiled = it)) }
            ToggleRow("Dense repeat for shared copies", spec.antiTheft) {
                // Dense = maximum 6x8 grid; off restores the 3x4 repeat grid.
                onSpec(if (it) spec.copy(antiTheft = true, tiled = true, tileCols = 6, tileRows = 8)
                       else spec.copy(antiTheft = false, tileCols = 3, tileRows = 4))
            }
            ToolButton(PhosphorIcon.TRASH, "Remove watermark") { onSpec(null) }
        }
        StatePanel(state, "No watermark set", "Add watermark", { onSpec(spec) }, onRetry)
    }
}
