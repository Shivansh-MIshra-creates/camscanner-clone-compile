package app.scanner.editor.v2

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer

/** Filters: preview thumbnails on real page (host slot per mode), sliders with
 *  values, scope sheet. Motion: main preview crossfades between modes, thumb
 *  selection ring/scale/check, slider drag feedback, sheet entrance. */
@Composable
fun FiltersWindow(
    state: EditorUiState, mode: EnhanceMode, adj: Adjustments,
    onMode: (EnhanceMode) -> Unit, onAdj: (Adjustments) -> Unit,
    onScope: (ApplyScope) -> Unit, onAddPage: () -> Unit, onRetry: () -> Unit, preview: @Composable (EnhanceMode) -> Unit,
) {
    val t = theme()
    var scope by remember { mutableStateOf(false) }
    val modes = listOf(
        EnhanceMode.ORIGINAL to "Original", EnhanceMode.LIGHTEN to "Lighten",
        EnhanceMode.MAGIC_COLOR to "Colour", EnhanceMode.BW to "Black and white",
        EnhanceMode.GRAYSCALE to "Greyscale",
    )
    Column(Modifier.fillMaxSize().background(t.desk)) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(t.gutter)) {
            Crossfade(
                targetState = mode,
                animationSpec = motionTween(Motion.STANDARD_MS),
                label = "filterPreview",
            ) { m -> preview(m) }
        }
        Panel {
            PanelTitle("Filters")
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(t.space3),
            ) {
                modes.forEach { (m, l) ->
                    val source = remember { MutableInteractionSource() }
                    val ring = animatedColor(if (m == mode) t.accent else t.hairline, "filterRing")
                    val labelColor = animatedColor(if (m == mode) t.ink else t.inkSoft, "filterLabel")
                    val thumbScale = animatedFloat(if (m == mode) 1.04f else 1f, "filterThumbScale")
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(width = t.filterThumbWidth, height = t.filterThumbHeight)
                                .graphicsLayer { scaleX = thumbScale; scaleY = thumbScale }
                                .clip(RoundedCornerShape(t.radiusSmall)).background(t.page)
                                .border(
                                    if (m == mode) t.space1 / 2 else t.hairlineWidth,
                                    ring, RoundedCornerShape(t.radiusSmall),
                                )
                                .pressScale(source)
                                .clickable(interactionSource = source, indication = ripple()) { onMode(m) },
                        ) { preview(m) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(t.space4), contentAlignment = Alignment.Center) {
                                if (m == mode) CheckmarkDraw(t.accent, l, t.space4)
                            }
                            Text(l, style = captionStyle(), color = labelColor, maxLines = 1)
                        }
                    }
                }
            }
            ValueSlider("Brightness", adj.brightness, -1f .. 1f, { v -> FeatureLogic.adjustmentLabel(v) }) {
                onAdj(adj.copy(brightness = it))
            }
            ValueSlider("Contrast", adj.contrast, -1f .. 1f, { v -> FeatureLogic.adjustmentLabel(v) }) {
                onAdj(adj.copy(contrast = it))
            }
            ValueSlider("Detail", adj.detail, -1f .. 1f, { v -> FeatureLogic.adjustmentLabel(v) }) {
                onAdj(adj.copy(detail = it))
            }
            ToolButton(PhosphorIcon.STACK, "Apply to pages") { scope = true }
        }
        ScopeSheet(scope, { scope = false }) { scope = false; onScope(it) }
        StatePanel(state, "No page yet", "Add page", onAddPage, onRetry)
    }
}
