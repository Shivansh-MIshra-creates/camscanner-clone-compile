package app.scanner.editor.v2

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.foundation.shape.RoundedCornerShape

/** Formula: captured formula (host OCR slot) shown above an editable text
 *  form; bracket balance checked live, export blocked while unbalanced.
 *  Copy is plain; no solver claim (excluded feature stays excluded). */
@Composable
fun FormulaWindow(
    state: EditorUiState, initial: String, onExport: (String) -> Unit, onCopy: (String) -> Unit,
    onCaptureFormula: () -> Unit, onRetry: () -> Unit,
    captureContent: @Composable () -> Unit,
) {
    val t = theme()
    var text by remember(initial) { mutableStateOf(initial) }
    val normalized = FeatureLogic.normalizeFormula(text)
    val ready = FeatureLogic.formulaReady(text)
    Column(Modifier.fillMaxSize().background(t.desk)) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(t.gutter)) { captureContent() }
        Panel {
            PanelTitle("Formula")
            OutlinedTextField(
                text, { text = it }, label = { Text("Formula text") }, textStyle = bodyStyle(),
                shape = RoundedCornerShape(t.radiusSmall),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = t.accent, focusedLabelColor = t.accent,
                    focusedTextColor = t.ink, unfocusedTextColor = t.ink,
                ),
            )
            AnimatedVisibility(
                visible = text.isNotBlank() && !ready,
                enter = fadeIn(motionTween(Motion.STANDARD_MS)),
                exit = fadeOut(motionTween(Motion.MICRO_MS)),
            ) { Text("Brackets are not balanced yet.", style = bodyStyle(), color = t.danger) }
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                ToolButton(PhosphorIcon.COPY, "Copy", enabled = ready) { if (ready) onCopy(normalized) }
                PrimaryButton("Export", PhosphorIcon.FUNCTION, enabled = ready) { onExport(normalized) }
            }
        }
        StatePanel(state, "No formula captured", "Capture formula", onCaptureFormula, onRetry)
    }
}
