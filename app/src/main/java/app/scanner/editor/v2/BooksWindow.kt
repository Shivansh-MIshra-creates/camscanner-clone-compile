package app.scanner.editor.v2

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*

/** Books: two-page spread capture. Cover-alone pairing, spread label exact,
 *  gutter flatten strength, spread transitions slide by direction. Page
 *  images are host slots; pairing logic is FeatureLogic.spreads. */
@Composable
fun BooksWindow(
    state: EditorUiState, pageCount: Int, onSaveSpread: (gutter: Float, coverAlone: Boolean) -> Unit,
    onAddSpread: () -> Unit, onRetry: () -> Unit,
    spreadContent: @Composable (List<Int>) -> Unit,
) {
    val t = theme()
    var coverAlone by remember { mutableStateOf(true) }
    var gutter by remember { mutableStateOf(0.5f) }
    var spreadIndex by remember { mutableStateOf(0) }
    val spreads = FeatureLogic.spreads(pageCount, coverAlone)
    val index = spreadIndex.coerceIn(0, maxOf(0, spreads.size - 1))
    val reduced = LocalReducedMotion.current
    Column(Modifier.fillMaxSize().background(t.desk)) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(t.gutter)) {
            if (spreads.isNotEmpty()) {
                AnimatedContent(
                    targetState = index,
                    transitionSpec = {
                        val forward = targetState > initialState
                        if (reduced) fadeIn(motionTween(Motion.MICRO_MS, reduced)) togetherWith fadeOut(motionTween(Motion.MICRO_MS, reduced))
                        else (slideInHorizontally(motionTween(Motion.WINDOW_MS, reduced)) { if (forward) it / 3 else -it / 3 } +
                            fadeIn(motionTween(Motion.WINDOW_MS, reduced))) togetherWith
                            (slideOutHorizontally(motionTween(Motion.WINDOW_MS, reduced)) { if (forward) -it / 3 else it / 3 } +
                                fadeOut(motionTween(Motion.MICRO_MS, reduced)))
                    },
                    label = "bookSpread",
                ) { i -> spreadContent(spreads[i]) }
                OverlayLabel(
                    FeatureLogic.spreadLabel(spreads[index], pageCount),
                    Modifier.align(Alignment.BottomStart),
                )
            }
        }
        Panel {
            PanelTitle("Book")
            ToggleRow("Cover on its own page", coverAlone) { coverAlone = it; spreadIndex = 0 }
            ValueSlider("Flatten centre fold", gutter, 0f .. 1f, { v -> "${(v * 100).toInt()}%" }, resetValue = 0.5f) {
                gutter = FeatureLogic.clampRestore(it)
            }
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                ToolButton(PhosphorIcon.ARROW_LEFT, "Previous spread", enabled = index > 0) {
                    if (index > 0) spreadIndex = index - 1
                }
                ToolButton(PhosphorIcon.ARROW_RIGHT, "Next spread", enabled = index < spreads.lastIndex) {
                    if (index < spreads.lastIndex) spreadIndex = index + 1
                }
                ToolButton(PhosphorIcon.PLUS, "Add spread") { onAddSpread() }
                PrimaryButton("Save book", PhosphorIcon.BOOK_OPEN, enabled = pageCount > 0) {
                    onSaveSpread(gutter, coverAlone)
                }
            }
        }
        StatePanel(state, "No book pages yet", "Capture spread", onAddSpread, onRetry)
    }
}
