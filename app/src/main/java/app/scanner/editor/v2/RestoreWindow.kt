package app.scanner.editor.v2

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*

/** Restore: faded/damaged document or photo. Presets first, fine sliders
 *  second; before/after is a host-rendered slot with crossfade. Original is
 *  never overwritten (host saves a copy) — stated in copy, not a toast. */
@Composable
fun RestoreWindow(
    state: EditorUiState, showAfter: Boolean, onShowAfter: (Boolean) -> Unit,
    onApply: (FeatureLogic.RestorePreset, Float, Float, Float) -> Unit,
    onAddPhoto: () -> Unit, onRetry: () -> Unit,
    beforeContent: @Composable () -> Unit, afterContent: @Composable () -> Unit,
) {
    val t = theme()
    var presetIndex by remember { mutableStateOf(1) }
    val preset = FeatureLogic.restorePresets[presetIndex]
    var denoise by remember(presetIndex) { mutableStateOf(preset.denoise) }
    var sharpen by remember(presetIndex) { mutableStateOf(preset.sharpen) }
    var fadeFix by remember(presetIndex) { mutableStateOf(preset.fadeFix) }
    val changed = FeatureLogic.restoreChanged(preset, denoise, sharpen, fadeFix)
    Column(Modifier.fillMaxSize().background(t.desk)) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(t.gutter)) {
            Crossfade(targetState = showAfter, animationSpec = motionTween(Motion.WINDOW_MS), label = "restoreBeforeAfter") { after ->
                if (after) afterContent() else beforeContent()
            }
        }
        Panel {
            PanelTitle("Restore")
            Segmented(listOf("Before", "After"), if (showAfter) 1 else 0) { onShowAfter(it == 1) }
            Segmented(FeatureLogic.restorePresets.map { it.label }, presetIndex) { presetIndex = it }
            ValueSlider("Clean grain", denoise, 0f .. 1f, { v -> "${(v * 100).toInt()}%" }, resetValue = preset.denoise) {
                denoise = FeatureLogic.clampRestore(it)
            }
            ValueSlider("Sharpen", sharpen, 0f .. 1f, { v -> "${(v * 100).toInt()}%" }, resetValue = preset.sharpen) {
                sharpen = FeatureLogic.clampRestore(it)
            }
            ValueSlider("Fix fading", fadeFix, 0f .. 1f, { v -> "${(v * 100).toInt()}%" }, resetValue = preset.fadeFix) {
                fadeFix = FeatureLogic.clampRestore(it)
            }
            if (changed) Text("Adjusted from ${preset.label}", style = captionStyle(), color = t.inkSoft)
            PrimaryButton(
                "Save restored copy", PhosphorIcon.MAGIC_WAND,
                modifier = Modifier.fillMaxWidth(),
            ) { onApply(preset, denoise, sharpen, fadeFix) }
        }
        StatePanel(state, "Nothing to restore", "Add photo", onAddPhoto, onRetry)
    }
}
