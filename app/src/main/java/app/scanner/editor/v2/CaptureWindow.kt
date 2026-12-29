package app.scanner.editor.v2

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip

/** Capture: live preview is a host slot (camera lane); this window owns mode,
 *  readiness hint, flash/batch controls and the one primary shutter action.
 *  Motion: hint crossfades via AnimatedVisibility, shutter press scale,
 *  mode segmented selection. Logic: FeatureLogic.captureReady/Hint. */
@Composable
fun CaptureWindow(
    state: EditorUiState, mode: FeatureLogic.CaptureMode,
    quadArea: Float, steadiness: Float, glare: Float, batchCount: Int,
    flashOn: Boolean, autoCapture: Boolean,
    onMode: (FeatureLogic.CaptureMode) -> Unit, onFlash: (Boolean) -> Unit,
    onAuto: (Boolean) -> Unit, onShutter: () -> Unit, onImport: () -> Unit,
    previewContent: @Composable () -> Unit,
) {
    val t = theme()
    val ready = FeatureLogic.captureReady(quadArea, steadiness, glare)
    val hint = FeatureLogic.captureHint(quadArea, steadiness, glare)
    Column(Modifier.fillMaxSize().background(t.desk)) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(t.gutter)) {
            previewContent()
            androidx.compose.animation.AnimatedVisibility(
                visible = true, enter = fadeIn(motionTween(Motion.STANDARD_MS)),
                exit = fadeOut(motionTween(Motion.MICRO_MS)),
                modifier = Modifier.align(Alignment.TopStart),
            ) {
                OverlayLabel(hint, Modifier.align(Alignment.TopStart), numeric = false)
            }
            if (batchCount > 0) Box(Modifier.align(Alignment.BottomStart)) {
                OdometerNumber(batchCount, if (batchCount == 1) " page" else " pages") { label ->
                    OverlayLabel(label)
                }
            }
        }
        Panel {
            PanelTitle("Capture")
            Segmented(
                listOf("Document", "ID", "Board", "Slides", "Book"),
                FeatureLogic.CaptureMode.entries.indexOf(mode),
                scrollable = true,
            ) { onMode(FeatureLogic.CaptureMode.entries[it]) }
            Row(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    ToolButton(PhosphorIcon.IMAGE_SQUARE, "Import") { onImport() }
                }
                // One primary action, thumb zone (gate 8): shutter.
                Box(
                    Modifier.size(t.shutter).clip(CircleShape).background(t.accent)
                        .border(t.hairlineWidth, t.hairline, CircleShape)
                        .clickable { onShutter() },
                    contentAlignment = Alignment.Center,
                ) { Phosphor(PhosphorIcon.CAMERA, "Capture page", t.onAccent) }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    ToolButton(PhosphorIcon.LIGHTNING, if (flashOn) "Flash on" else "Flash off", flashOn) {
                        onFlash(!flashOn)
                    }
                }
            }
            ToggleRow("Capture automatically when steady", autoCapture, onAuto)
        }
        StatePanel(state, "No camera preview", "Import instead", onImport) {}
    }
}
