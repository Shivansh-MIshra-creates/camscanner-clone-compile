package app.scanner.editor.v2

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandHorizontally
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex

/** Page strip: real thumbnails (host slot), count tabular, long-press drag
 *  reorder with live swap + placement animation, delete with undo row (no
 *  confirm), actions in sheet. Motion: reorder placement, selection ring,
 *  count crossfade, undo row slide, sheet entrance, press scale. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageStripWindow(
    state: EditorUiState, pages: List<PageRef>, current: Int,
    onSelect: (Int) -> Unit, onAdd: () -> Unit, onRemove: (PageRef) -> Unit,
    onUndoRemove: () -> Unit, onReorder: (List<String>) -> Unit,
    onRotatePage: (PageRef) -> Unit, onRetakePage: (PageRef) -> Unit,
    onDuplicatePage: (PageRef) -> Unit, onRetry: () -> Unit,
    thumbnail: @Composable (PageRef) -> Unit,
) {
    val t = theme()
    var menu by remember { mutableStateOf<PageRef?>(null) }
    var removed by remember { mutableStateOf<PageRef?>(null) }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var collapsingId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var dragOffset by remember { mutableFloatStateOf(0f) }
    // Swap after one thumb + one gap: threshold matches the grid rhythm.
    val swapThresholdPx = with(LocalDensity.current) { (t.pageThumbWidth + t.space3).toPx() }
    Column(
        Modifier.fillMaxWidth().background(t.panel)
            .padding(horizontal = t.gutter, vertical = t.space4),
        verticalArrangement = Arrangement.spacedBy(t.panelGap),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PanelTitle("Pages")
            OdometerNumber(pages.size, if (pages.size == 1) " page" else " pages") { label ->
                Text(label, style = numericStyle(), color = t.inkSoft)
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(t.space3)) {
            itemsIndexed(pages, key = { _, p -> p.id }) { i, p ->
                val source = remember { MutableInteractionSource() }
                val ring = animatedColor(if (i == current) t.accent else t.hairline, "pageRing")
                val numberColor = animatedColor(if (i == current) t.ink else t.inkSoft, "pageNumber")
                val lift = animatedFloat(if (draggingId == p.id) 1.06f else 1f, "pageLift")
                AnimatedVisibility(
                    visible = collapsingId != p.id,
                    enter = expandHorizontally(motionTween(Motion.STANDARD_MS)) +
                        fadeIn(motionTween(Motion.STANDARD_MS)),
                    exit = shrinkHorizontally(motionTween(Motion.STANDARD_MS)) +
                        fadeOut(motionTween(Motion.MICRO_MS)),
                ) {
                Column(
                    Modifier.animateItem(placementSpec = motionTween(Motion.STANDARD_MS))
                        .zIndex(if (draggingId == p.id) 1f else 0f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(t.space2),
                ) {
                    Box(
                        Modifier.size(width = t.pageThumbWidth, height = t.pageThumbHeight)
                            .graphicsLayer {
                                scaleX = lift; scaleY = lift
                                translationX = if (draggingId == p.id) dragOffset else 0f
                            }
                            .clip(RoundedCornerShape(t.radiusSmall)).background(t.page)
                            .border(
                                if (i == current) t.space1 / 2 else t.hairlineWidth,
                                ring, RoundedCornerShape(t.radiusSmall),
                            )
                            .pressScale(source)
                            .clickable(interactionSource = source, indication = ripple()) { onSelect(i) }
                            .pointerInput(p.id, pages) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { draggingId = p.id; dragOffset = 0f },
                                    onDragEnd = { draggingId = null; dragOffset = 0f },
                                    onDragCancel = { draggingId = null; dragOffset = 0f },
                                ) { change, dragAmount ->
                                    change.consume()
                                    dragOffset += dragAmount.x
                                    val index = pages.indexOfFirst { it.id == p.id }
                                    if (index < 0) return@detectDragGesturesAfterLongPress
                                    val ids = pages.map { it.id }.toMutableList()
                                    when {
                                        dragOffset > swapThresholdPx && index < pages.lastIndex -> {
                                            ids[index] = pages[index + 1].id
                                            ids[index + 1] = p.id
                                            dragOffset -= swapThresholdPx
                                            onReorder(ids)
                                        }
                                        dragOffset < -swapThresholdPx && index > 0 -> {
                                            ids[index] = pages[index - 1].id
                                            ids[index - 1] = p.id
                                            dragOffset += swapThresholdPx
                                            onReorder(ids)
                                        }
                                    }
                                }
                            },
                    ) { thumbnail(p) }
                    Text("${i + 1}", style = numericStyle(), color = numberColor)
                    ToolButton(PhosphorIcon.DOTS_THREE, "Page ${i + 1} actions") { menu = p }
                }
                }
            }
            item(key = "add-page") {
                val source = remember { MutableInteractionSource() }
                Column(
                    Modifier.animateItem(placementSpec = motionTween(Motion.STANDARD_MS)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(width = t.pageThumbWidth, height = t.pageThumbHeight)
                            .border(t.hairlineWidth, t.hairline, RoundedCornerShape(t.radiusSmall))
                            .pressScale(source)
                            .clickable(interactionSource = source, indication = ripple()) { onAdd() },
                        contentAlignment = Alignment.Center,
                    ) { Phosphor(PhosphorIcon.PLUS, "Add page", t.inkSoft) }
                    Text("Add page", style = captionStyle(), color = t.inkSoft)
                }
            }
        }
        AnimatedVisibility(
            visible = removed != null,
            enter = expandVertically(motionTween(Motion.STANDARD_MS)) +
                fadeIn(motionTween(Motion.STANDARD_MS)),
            exit = shrinkVertically(motionTween(Motion.STANDARD_MS)) +
                fadeOut(motionTween(Motion.MICRO_MS)),
        ) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(t.radiusSmall)).background(t.surface)
                    .border(t.hairlineWidth, t.hairline, RoundedCornerShape(t.radiusSmall))
                    .padding(horizontal = t.space4, vertical = t.space2),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Page removed", style = bodyStyle(), color = t.ink)
                TextButton(onClick = { removed = null; onUndoRemove() }) {
                    Text("Undo", color = t.accent)
                }
            }
        }
    }
    menu?.let { p ->
        ModalBottomSheet(onDismissRequest = { menu = null }, containerColor = t.panel,
            shape = RoundedCornerShape(topStart = t.radius, topEnd = t.radius)) {
            SheetEntrance {
                Column(Modifier.padding(t.space4), verticalArrangement = Arrangement.spacedBy(t.space2)) {
                    ToolButton(PhosphorIcon.ROTATE_RIGHT, "Rotate page") { menu = null; onRotatePage(p) }
                    ToolButton(PhosphorIcon.CAMERA, "Retake page") { menu = null; onRetakePage(p) }
                    ToolButton(PhosphorIcon.COPY, "Duplicate page") { menu = null; onDuplicatePage(p) }
                    ToolButton(PhosphorIcon.TRASH, "Delete page") {
                        // Delete collapse (scored variant): thumb shrinks
                        // away, siblings slide into the gap, then removal
                        // commits and the undo row expands in.
                        menu = null; collapsingId = p.id
                        scope.launch {
                            delay(Motion.STANDARD_MS.toLong())
                            removed = p; onRemove(p); collapsingId = null
                        }
                    }
                }
            }
        }
    }
    StatePanel(state, "No pages yet", "Add page", onAdd, onRetry)
}
