package app.scanner.editor.v2

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*

/** Whiteboard: perspective-corrected board (host slot), glare warning,
 *  enhance strength, board count. One primary save action. */
@Composable
fun WhiteboardWindow(
    state: EditorUiState, glare: Float, boardCount: Int,
    onSave: (enhance: Float, cleanBackground: Boolean) -> Unit, onAddBoard: () -> Unit, onRetry: () -> Unit,
    boardContent: @Composable () -> Unit,
) {
    val t = theme()
    var enhance by remember { mutableStateOf(0.5f) }
    var cleanBackground by remember { mutableStateOf(true) }
    Column(Modifier.fillMaxSize().background(t.desk)) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(t.gutter)) {
            boardContent()
            Box(Modifier.align(Alignment.BottomStart)) {
                OdometerNumber(boardCount, if (boardCount == 1) " board" else " boards") { label ->
                    OverlayLabel(label)
                }
            }
        }
        Panel {
            PanelTitle("Whiteboard")
            AnimatedVisibility(
                visible = FeatureLogic.glareWarning(glare),
                enter = fadeIn(motionTween(Motion.STANDARD_MS)),
                exit = fadeOut(motionTween(Motion.MICRO_MS)),
            ) {
                Text(
                    "Glare is washing out part of the board. Shift angle and recapture if text is lost.",
                    style = bodyStyle(), color = t.danger,
                )
            }
            ValueSlider("Enhance writing", enhance, 0f .. 1f, { v -> "${(v * 100).toInt()}%" }, resetValue = 0.5f) {
                enhance = FeatureLogic.clampRestore(it)
            }
            ToggleRow("Clean board background", cleanBackground) { cleanBackground = it }
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                ToolButton(PhosphorIcon.PLUS, "Add board") { onAddBoard() }
                PrimaryButton("Save board", PhosphorIcon.CHALKBOARD) { onSave(enhance, cleanBackground) }
            }
        }
        StatePanel(state, "No board captured", "Capture board", onAddBoard, onRetry)
    }
}
