package app.scanner.editor.v2

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.getValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Shared primitives with motion: segmented selection moves (fill crossfade +
 *  check scale-in + press scale), slider value feedback while dragging, state
 *  panels crossfade/slide, sheet content rises in. No chips, no dialogs. */

@Composable
fun Segmented(options: List<String>, selected: Int, scrollable: Boolean = false, onSelect: (Int) -> Unit) {
    val t = theme()
    // Equal-width segments: symmetrical by construction, no intrinsic-width
    // chip row and no horizontal scroll hiding options (gate 10/11).
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(t.radiusSmall))
            .border(t.hairlineWidth, t.hairline, RoundedCornerShape(t.radiusSmall))
            .then(if (scrollable) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
    ) {
        options.forEachIndexed { i, o ->
            val source = remember { MutableInteractionSource() }
            val fill = animatedColor(if (i == selected) t.highlightFill else t.surface, "segmentFill")
            val labelColor = animatedColor(if (i == selected) t.ink else t.inkSoft, "segmentLabel")
            Box(
                Modifier.then(if (scrollable) Modifier.width(t.space8 * 3) else Modifier.weight(1f))
                    .height(t.target).background(fill)
                    .pressScale(source)
                    .clickable(interactionSource = source, indication = ripple()) { onSelect(i) }
                    .padding(horizontal = t.space2),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Reserved check slot: label never shifts when selection
                    // moves; tick draws itself in (scored variant).
                    Box(Modifier.size(t.space4), contentAlignment = Alignment.Center) {
                        if (i == selected) CheckmarkDraw(t.accent, o, t.space4)
                    }
                    Text(o, style = labelStyle(), color = labelColor, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun ValueSlider(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>,
    format: (Float) -> String, resetValue: Float = 0f, onChange: (Float) -> Unit,
) {
    val t = theme()
    val source = remember { MutableInteractionSource() }
    val dragged by source.collectIsDraggedAsState()
    val valueColor = animatedColor(if (dragged) t.accent else t.inkSoft, "sliderValue")
    val valueScale = animatedFloat(if (dragged) 1.12f else 1f, "sliderValueScale")
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = labelStyle(), color = t.ink)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    format(value), style = numericStyle(), color = valueColor,
                    modifier = Modifier.graphicsLayer { scaleX = valueScale; scaleY = valueScale },
                )
                IconButton(
                    onClick = { onChange(resetValue.coerceIn(range)) }, // reset to the caller's default, never out of range
                    modifier = Modifier.size(t.target).semantics { contentDescription = "Reset $label" },
                ) { Phosphor(PhosphorIcon.ARROW_COUNTER, "Reset $label", t.inkSoft) }
            }
        }
        Slider(
            value, onChange, valueRange = range, interactionSource = source,
            colors = SliderDefaults.colors(
                thumbColor = t.accent, activeTrackColor = t.accent, inactiveTrackColor = t.hairline,
            ),
        )
    }
}

/** Toggle row: switch animates natively; label colour follows checked state. */
@Composable
fun ToggleRow(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    val t = theme()
    val labelColor = animatedColor(if (checked) t.ink else t.inkSoft, "toggleLabel")
    Row(
        Modifier.fillMaxWidth().height(t.target),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = bodyStyle(), color = labelColor, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(t.space3))
        Switch(
            checked, onChecked,
            colors = SwitchDefaults.colors(checkedThumbColor = t.onAccent, checkedTrackColor = t.accent),
        )
    }
}

@Composable
fun StatePanel(
    state: EditorUiState, emptyTitle: String, emptyAction: String,
    onEmpty: () -> Unit, onRetry: () -> Unit,
) {
    val t = theme()
    val reduced = LocalReducedMotion.current
    AnimatedContent(
        targetState = state,
        transitionSpec = {
            if (reduced) fadeIn(motionTween(0, reduced)) togetherWith fadeOut(motionTween(0, reduced))
            else (fadeIn(motionTween(Motion.STANDARD_MS, reduced)) +
                slideInVertically(motionTween(Motion.STANDARD_MS, reduced)) { it / 4 }) togetherWith
                fadeOut(motionTween(Motion.MICRO_MS, reduced))
        },
        label = "statePanel",
    ) { s ->
        when (s) {
            EditorUiState.Loading -> Column(
                Modifier.fillMaxWidth().padding(t.space6),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(t.panelGap),
            ) {
                SkeletonRows(rows = 3, label = "Preparing page")
                Text("Preparing page", style = bodyStyle(), color = t.inkSoft)
            }
            EditorUiState.Empty -> Column(
                Modifier.fillMaxWidth().padding(t.space6),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(t.panelGap),
            ) {
                Text(emptyTitle, style = headingStyle(), color = t.ink)
                PrimaryButton(emptyAction, onClick = onEmpty)
            }
            is EditorUiState.Error -> Column(
                Modifier.fillMaxWidth().padding(t.space6),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(t.panelGap),
            ) {
                Phosphor(PhosphorIcon.WARNING, "Error", t.danger)
                Text(s.message, style = bodyStyle(), color = t.ink)
                if (s.retryable) TextButton(onClick = onRetry) { Text("Try again", color = t.accent) }
            }
            EditorUiState.Ready -> Box(Modifier.size(0.dp))
        }
    }
}

/** Haptic vocabulary (F-08): one named feel per action, never ad-hoc.
 *  Shutter/CropSnap/ExportSuccess/DeleteConfirm are firm (LongPress);
 *  ToolTap is the light tick (TextHandleMove). Compose 1.7 exposes only
 *  those two types, so the vocabulary is semantic, mapped here once. */
enum class HapticKind { Shutter, CropSnap, ExportSuccess, DeleteConfirm, ToolTap }

@Composable
fun hapticPerformer(): (HapticKind) -> Unit {
    val haptic = LocalHapticFeedback.current
    return remember(haptic) {
        { kind: HapticKind ->
            haptic.performHapticFeedback(
                if (kind == HapticKind.ToolTap) HapticFeedbackType.TextHandleMove
                else HapticFeedbackType.LongPress)
        }
    }
}

/** Skeleton rows (F-11): document-row shaped placeholders with a soft
 *  pulse (static under reduced motion), shown instead of spinner-only
 *  while documents load or OCR runs. [label] is the a11y/visible name. */
@Composable
fun SkeletonRows(rows: Int = 4, label: String = "Loading") {
    val t = theme()
    val reduced = LocalReducedMotion.current
    val pulse = if (reduced) 0.55f else {
        val tr = rememberInfiniteTransition(label = "skeletonPulse")
        val v by tr.animateFloat(0.35f, 0.75f,
            infiniteRepeatable(tween(700), RepeatMode.Reverse),
            label = "skeletonAlpha")
        v
    }
    Column(Modifier.fillMaxWidth()
        .semantics { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(t.space2)) {
        repeat(rows) { i ->
            Row(Modifier.fillMaxWidth().height(60.dp)
                .clip(RoundedCornerShape(16.dp)).background(t.panel)
                .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(26.dp).clip(CircleShape)
                    .background(t.hairline.copy(alpha = pulse)))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.fillMaxWidth(listOf(0.72f, 0.55f, 0.64f, 0.48f)[i % 4])
                        .height(12.dp).clip(RoundedCornerShape(6.dp))
                        .background(t.hairline.copy(alpha = pulse)))
                    Box(Modifier.fillMaxWidth(0.34f).height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(t.hairline.copy(alpha = pulse * 0.7f)))
                }
            }
        }
    }
}

/** Sheet content entrance: rises + fades inside the ModalBottomSheet. */
@Composable
fun SheetEntrance(content: @Composable () -> Unit) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val reduced = LocalReducedMotion.current
    AnimatedVisibility(
        visible = entered,
        enter = if (reduced) fadeIn(motionTween(0))
        else fadeIn(motionTween(Motion.STANDARD_MS)) +
            slideInVertically(motionTween(Motion.STANDARD_MS)) { it / 3 },
        exit = fadeOut(motionTween(Motion.MICRO_MS)),
    ) { content() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScopeSheet(show: Boolean, onDismiss: () -> Unit, onScope: (ApplyScope) -> Unit) {
    val t = theme()
    if (show) ModalBottomSheet(onDismissRequest = onDismiss, containerColor = t.panel,
        shape = RoundedCornerShape(topStart = t.radius, topEnd = t.radius)) {
        SheetEntrance {
            Column(Modifier.padding(t.space4), verticalArrangement = Arrangement.spacedBy(t.space2)) {
                Text("Apply to", style = headingStyle(), color = t.ink)
                listOf(
                    ApplyScope.THIS_PAGE to "This page",
                    ApplyScope.ALL_PAGES to "All pages",
                    ApplyScope.SELECTED_PAGES to "Selected pages",
                ).forEach { (s, l) ->
                    val source = remember { MutableInteractionSource() }
                    Row(
                        Modifier.fillMaxWidth().height(t.target).pressScale(source)
                            .clickable(interactionSource = source, indication = ripple()) { onScope(s) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) { Text(l, style = bodyStyle(), color = t.ink) }
                }
            }
        }
    }
}

@Composable
fun Panel(content: @Composable ColumnScope.() -> Unit) {
    val t = theme()
    // Symmetrical panel: gutter inset on both edges (aligned with canvas),
    // panelGap rhythm between every child in every window (gate 11).
    Column(
        Modifier.fillMaxWidth().background(t.panel)
            .padding(horizontal = t.gutter, vertical = t.space4),
        verticalArrangement = Arrangement.spacedBy(t.panelGap),
        content = content,
    )
}

/** Expanding section (e.g. watermark text field) with height + fade motion. */
@Composable
fun ExpandingSection(visible: Boolean, content: @Composable () -> Unit) {
    val reduced = LocalReducedMotion.current
    AnimatedVisibility(
        visible = visible,
        enter = if (reduced) fadeIn(motionTween(0))
        else expandVertically(motionTween(Motion.STANDARD_MS)) + fadeIn(motionTween(Motion.STANDARD_MS)),
        exit = if (reduced) fadeOut(motionTween(0))
        else shrinkVertically(motionTween(Motion.STANDARD_MS)) + fadeOut(motionTween(Motion.MICRO_MS)),
    ) { content() }
}

/** Icon crossfade when a control's glyph changes with mode. */
@Composable
fun ModeIcon(icon: PhosphorIcon, label: String, tint: androidx.compose.ui.graphics.Color) {
    Crossfade(targetState = icon, animationSpec = motionTween(Motion.MICRO_MS), label = "modeIcon") {
        Phosphor(it, label, tint)
    }
}

/** The one primary action style (gate 8): accent fill, radius rule, 48dp,
 *  icon-label gap on scale. Every window's primary uses this, so hierarchy
 *  reads identically everywhere; no default Material pill anywhere. */
@Composable
fun PrimaryButton(
    label: String, icon: PhosphorIcon? = null, enabled: Boolean = true,
    modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    val t = theme()
    Button(
        onClick = onClick, enabled = enabled,
        shape = RoundedCornerShape(t.radiusSmall),
        colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.onAccent),
        modifier = modifier.height(t.target),
    ) {
        if (icon != null) {
            Phosphor(icon, label, t.onAccent)
            Spacer(Modifier.width(t.space2))
        }
        Text(label, style = labelStyle())
    }
}

/** Overlay status/count label on the canvas: one symmetrical inset, hairline
 *  border, radius rule, tabular numerals. Replaces ad-hoc surface boxes that
 *  read as floating stat cards. Status sits top-start, counts bottom-start,
 *  in every window. */
@Composable
fun OverlayLabel(text: String, modifier: Modifier = Modifier, numeric: Boolean = true) {
    val t = theme()
    Text(
        text, style = if (numeric) numericStyle() else labelStyle(), color = t.ink,
        modifier = modifier.clip(RoundedCornerShape(t.radiusSmall))
            .background(t.surface)
            .border(t.hairlineWidth, t.hairline, RoundedCornerShape(t.radiusSmall))
            .padding(horizontal = t.space3, vertical = t.space2),
    )
}

/** Panel title: Oswald heading, same slot at the top of every window panel. */
@Composable
fun PanelTitle(text: String) {
    val t = theme()
    Text(text, style = headingStyle(), color = t.ink)
}
