package app.scanner.editor.v2

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*

/** ID photo: size presets with exact mm + pixel output at chosen DPI, head
 *  band guidance, background choice. Face detection/cutout is a host slot;
 *  dimensions are exact and tabular (gate 19), never rounded marketing copy. */
@Composable
fun IdWindow(
    state: EditorUiState, headFraction: Float,
    onExport: (FeatureLogic.IdSize, Int, FeatureLogic.IdBackground) -> Unit,
    onCapturePortrait: () -> Unit, onRetry: () -> Unit,
    photoContent: @Composable () -> Unit,
) {
    val t = theme()
    var sizeIndex by remember { mutableStateOf(0) }
    var dpi by remember { mutableStateOf(300) }
    var background by remember { mutableStateOf(0) }
    val size = FeatureLogic.idSizes[sizeIndex]
    val (pxW, pxH) = FeatureLogic.idPixels(size, dpi)
    val headOk = FeatureLogic.headInBand(headFraction)
    Column(Modifier.fillMaxSize().background(t.desk)) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(t.gutter), contentAlignment = Alignment.Center) {
            photoContent()
        }
        Panel {
            PanelTitle("ID photo")
            Segmented(FeatureLogic.idSizes.map { it.label }, sizeIndex) { sizeIndex = it }
            Segmented(listOf("300 dpi", "600 dpi"), if (dpi == 300) 0 else 1) { dpi = if (it == 0) 300 else 600 }
            Segmented(listOf("White", "Light blue", "Keep original"), background) { background = it }
            Text(
                "${size.widthMm.toInt()} × ${size.heightMm.toInt()} mm, $pxW × $pxH px",
                style = numericStyle(), color = t.ink,
            )
            AnimatedVisibility(
                visible = !headOk,
                enter = fadeIn(motionTween(Motion.STANDARD_MS)),
                exit = fadeOut(motionTween(Motion.MICRO_MS)),
            ) {
                Text(
                    "Head should fill about 70–80% of the height. Move closer or further.",
                    style = bodyStyle(), color = t.danger,
                )
            }
            PrimaryButton(
                "Export ID photo", PhosphorIcon.ID_CARD, enabled = headOk,
                modifier = Modifier.fillMaxWidth(),
            ) { onExport(size, dpi, FeatureLogic.IdBackground.entries[background]) }
        }
        StatePanel(state, "No portrait yet", "Capture portrait", onCapturePortrait, onRetry)
    }
}
