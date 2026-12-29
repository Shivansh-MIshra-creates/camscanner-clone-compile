package app.scanner.editor.v2

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*

/** Slides: presentation capture, aspect named exactly (16:9 / 4:3 / Custom),
 *  keystone strength, slide count, export as deck (host lane builds file). */
@Composable
fun SlidesWindow(
    state: EditorUiState, slideWidth: Float, slideHeight: Float, slideCount: Int,
    onExportDeck: (Float) -> Unit, onAddSlide: () -> Unit,
    slideContent: @Composable () -> Unit,
) {
    val t = theme()
    var keystone by remember { mutableStateOf(0.5f) }
    var cropToSlide by remember { mutableStateOf(true) }
    val aspect = FeatureLogic.slideAspectLabel(slideWidth, slideHeight)
    Column(Modifier.fillMaxSize().background(t.desk)) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(t.gutter)) {
            slideContent()
            Crossfade(targetState = aspect, animationSpec = motionTween(Motion.STANDARD_MS), label = "slideAspect") { a ->
                OverlayLabel(a, Modifier.align(Alignment.TopStart))
            }
            Box(Modifier.align(Alignment.BottomStart)) {
                OdometerNumber(slideCount, if (slideCount == 1) " slide" else " slides") { label ->
                    OverlayLabel(label)
                }
            }
        }
        Panel {
            PanelTitle("Slides")
            ValueSlider("Straighten edges", keystone, 0f..1f, { v -> "${(v * 100).toInt()}%" }) {
                keystone = FeatureLogic.clampRestore(it)
            }
            ToggleRow("Crop to slide edge", cropToSlide) { cropToSlide = it }
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                ToolButton(PhosphorIcon.PLUS, "Add slide") { onAddSlide() }
                PrimaryButton("Export deck", PhosphorIcon.PRESENTATION_CHART, enabled = slideCount > 0) {
                    onExportDeck(keystone)
                }
            }
        }
        StatePanel(state, "No slides captured", "Capture slide", {}, {})
    }
}
