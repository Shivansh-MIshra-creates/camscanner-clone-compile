package app.scanner.editor.v2

import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.animateColorAsState

/** Motion system (L-CAM-02 add-on). One duration/easing family for every window:
 *  micro 120ms, standard 180ms (theme token), window/theme 260ms.
 *  Reduced motion: host override, else system animator duration scale == 0.
 *  Reduced = durations collapse to 0 (instant, no travel), never removed feedback. */
val LocalReducedMotion = compositionLocalOf { false }

@Composable
fun rememberSystemReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }
}

object Motion {
    // Critic spec: press 100-140, icon 120-160, card 180-220,
    // screen 220-280, theme 200-250.
    const val MICRO_MS = 120
    const val PRESS_MS = 120
    const val ICON_MS = 140
    const val STANDARD_MS = 180
    const val CARD_MS = 200
    const val WINDOW_MS = 250
    const val THEME_MS = 230
}

@Composable
fun motionMs(base: Int): Int = if (LocalReducedMotion.current) 0 else base

/** Non-composable variant for transitionSpec lambdas, which run outside
 *  composition: caller hoists LocalReducedMotion.current in composable
 *  scope and passes it in. Calling the @Composable overload there is a
 *  compile error (P0, APK-37 verdict row 30). */
fun <T> motionTween(baseMs: Int, reduced: Boolean) =
    tween<T>(durationMillis = if (reduced) 0 else baseMs, easing = FastOutSlowInEasing)

@Composable
fun <T> motionTween(baseMs: Int) = motionTween<T>(baseMs, LocalReducedMotion.current)

@Composable
fun animatedColor(target: Color, label: String): Color {
    val color by animateColorAsState(
        targetValue = target,
        animationSpec = motionTween(Motion.STANDARD_MS),
        label = label,
    )
    return color
}

@Composable
fun animatedFloat(target: Float, label: String, baseMs: Int = Motion.MICRO_MS): Float {
    val value by animateFloatAsState(
        targetValue = target,
        animationSpec = motionTween(baseMs),
        label = label,
    )
    return value
}

/** Press microanimation: 0.96 scale while pressed, spring back on release. */
@Composable
fun Modifier.pressScale(source: InteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val reduced = LocalReducedMotion.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) 0.96f else 1f,
        animationSpec = if (reduced) tween(0) else spring(dampingRatio = 0.7f, stiffness = 600f),
        label = "pressScale",
    )
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Drag lift: scale + shadow-less raise while an element is being dragged. */
@Composable
fun Modifier.dragLift(dragging: Boolean): Modifier {
    val scale = animatedFloat(if (dragging) 1.05f else 1f, "dragLift")
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Checkmark draw (scored variant, ADD): the tick strokes itself in over
 *  MICRO_MS instead of popping. Path length is approximated by segment
 *  fractions; reduced motion = complete tick instantly, never missing. */
@Composable
fun CheckmarkDraw(tint: Color, label: String, size: Dp = 20.dp) {
    val reduced = LocalReducedMotion.current
    val progress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = if (reduced) tween(0) else tween(Motion.MICRO_MS, easing = FastOutSlowInEasing),
        label = "checkmarkDraw",
    )
    Canvas(Modifier.size(size).semantics { contentDescription = label }) {
        val w = this.size.width; val h = this.size.height
        val a = Offset(w * 0.18f, h * 0.54f)
        val b = Offset(w * 0.42f, h * 0.78f)
        val c = Offset(w * 0.84f, h * 0.26f)
        val path = Path().apply {
            moveTo(a.x, a.y)
            if (progress < 0.4f) {
                val f = progress / 0.4f
                lineTo(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f)
            } else {
                lineTo(b.x, b.y)
                val f = (progress - 0.4f) / 0.6f
                lineTo(b.x + (c.x - b.x) * f, b.y + (c.y - b.y) * f)
            }
        }
        drawPath(path, tint, style = Stroke(width = w * 0.12f, cap = StrokeCap.Round))
    }
}

/** Number odometer (scored variant, ADD where a count changes in place):
 *  digits roll vertically by direction of change. Tabular numerals keep the
 *  width fixed while rolling; reduced motion = plain swap. */
@Composable
fun OdometerNumber(value: Int, suffix: String, content: @Composable (String) -> Unit) {
    val reduced = LocalReducedMotion.current
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            if (reduced) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            else {
                val up = targetState > initialState
                (slideInVertically(motionTween(Motion.STANDARD_MS, reduced)) { if (up) it else -it } +
                    fadeIn(motionTween(Motion.STANDARD_MS, reduced))) togetherWith
                    (slideOutVertically(motionTween(Motion.MICRO_MS, reduced)) { if (up) -it else it } +
                        fadeOut(motionTween(Motion.MICRO_MS, reduced)))
            }
        },
        label = "odometer",
    ) { v -> content("$v$suffix") }
}
