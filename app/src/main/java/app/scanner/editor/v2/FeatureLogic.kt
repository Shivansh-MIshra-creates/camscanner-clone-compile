package app.scanner.editor.v2

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Pure, unit-testable feature logic for all 13 windows (L-CAM-03).
 *  No Compose, no I/O: host lanes render/apply; these functions decide.
 *  Mirrored 1:1 in tests/test_feature_logic.py (run, counted) and in
 *  FeatureLogicTest.kt (JUnit, compile-owed). Geometry is normalized 0..1. */
object FeatureLogic {

    // ---- Capture ----
    enum class CaptureMode { DOCUMENT, ID_CARD, WHITEBOARD, SLIDES, BOOK }
    /** Auto-capture fires only when quad is valid, steady and large enough. */
    fun captureReady(quadArea: Float, steadiness: Float, glare: Float): Boolean =
        quadArea >= 0.35f && steadiness >= 0.8f && glare <= 0.25f
    fun captureHint(quadArea: Float, steadiness: Float, glare: Float): String = when {
        glare > 0.25f -> "Tilt to cut glare"
        quadArea < 0.35f -> "Move closer"
        steadiness < 0.8f -> "Hold steady"
        else -> "Ready"
    }
    fun batchCountLabel(count: Int): String = if (count == 1) "1 page" else "$count pages"

    // ---- Crop / Filters (existing windows, logic pinned) ----
    fun cropValid(quad: CropQuad): Boolean = quad.isValid()
    fun clampAdjustment(v: Float): Float = v.coerceIn(-1f, 1f)
    fun adjustmentLabel(v: Float): String = "${(clampAdjustment(v) * 100).roundToInt()}"

    // ---- Sign / Watermark / Annotate ----
    fun clampPlacement(p: Placement): Placement = p.copy(
        centre = p.centre.clamped(),
        widthFraction = p.widthFraction.coerceIn(0.05f, 1f),
    )
    /** Tile centres for a repeated watermark, row-major, inside the page. */
    fun tileCentres(cols: Int, rows: Int): List<NormalizedPoint> {
        require(cols in 1..6 && rows in 1..8)
        return (0 until rows).flatMap { r ->
            (0 until cols).map { c ->
                NormalizedPoint((c + 0.5f) / cols, (r + 0.5f) / rows)
            }
        }
    }
    /** Coarse bucket for a dragged watermark centre (outer quartiles). */
    fun watermarkPosition(centre: NormalizedPoint): WatermarkPosition = when {
        centre.x < 0.25f && centre.y < 0.25f -> WatermarkPosition.TOP_LEFT
        centre.x > 0.75f && centre.y < 0.25f -> WatermarkPosition.TOP_RIGHT
        centre.x < 0.25f && centre.y > 0.75f -> WatermarkPosition.BOTTOM_LEFT
        centre.x > 0.75f && centre.y > 0.75f -> WatermarkPosition.BOTTOM_RIGHT
        else -> WatermarkPosition.CENTRE
    }
    fun strokeLength(points: List<NormalizedPoint>): Float =
        points.zipWithNext { a, b -> hypot(b.x - a.x, b.y - a.y) }.sum()
    fun strokeKept(points: List<NormalizedPoint>): Boolean = points.size >= 2 && strokeLength(points) > 0.002f

    // ---- Erase (smart erase / masking) ----
    /** Fraction of page covered by erase strokes (width in normalized units). */
    fun eraseCoverage(strokes: List<List<NormalizedPoint>>, width: Float): Float =
        (strokes.sumOf { strokeLength(it).toDouble() } * width).toFloat().coerceIn(0f, 1f)
    fun eraseNeedsConfirm(coverage: Float): Boolean = coverage > 0.4f

    // ---- Restore (photo/document restore) ----
    data class RestorePreset(val label: String, val denoise: Float, val sharpen: Float, val fadeFix: Float)
    val restorePresets = listOf(
        RestorePreset("Gentle", 0.3f, 0.2f, 0.2f),
        RestorePreset("Balanced", 0.55f, 0.45f, 0.5f),
        RestorePreset("Strong", 0.8f, 0.7f, 0.8f),
    )
    fun clampRestore(v: Float): Float = v.coerceIn(0f, 1f)
    fun restoreChanged(p: RestorePreset, denoise: Float, sharpen: Float, fadeFix: Float): Boolean =
        abs(p.denoise - denoise) > 0.001f || abs(p.sharpen - sharpen) > 0.001f || abs(p.fadeFix - fadeFix) > 0.001f

    // ---- ID photo ----
    data class IdSize(val label: String, val widthMm: Float, val heightMm: Float)
    val idSizes = listOf(
        IdSize("Passport", 35f, 45f),
        IdSize("Visa", 51f, 51f),
        IdSize("Stamp", 25f, 35f),
    )
    enum class IdBackground { WHITE, LIGHT_BLUE, KEEP_ORIGINAL }
    fun idPixels(size: IdSize, dpi: Int): Pair<Int, Int> =
        (size.widthMm / 25.4f * dpi).roundToInt() to (size.heightMm / 25.4f * dpi).roundToInt()
    fun idAspect(size: IdSize): Float = size.widthMm / size.heightMm
    /** Head height must sit in the usual 70–80% of frame height band. */
    fun headInBand(headFraction: Float): Boolean = headFraction in 0.70f .. 0.80f

    // ---- Formula ----
    /** Normalize a typed formula: trim, collapse spaces, map multiply/divide signs. */
    fun normalizeFormula(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").replace('×', '*').replace('÷', '/')
    /** Type-matching bracket stack: "(a+b]" is unbalanced, "[x+{y}]" is not. */
    fun formulaBalanced(s: String): Boolean {
        if (s.isBlank()) return false
        val closing = mapOf('(' to ')', '[' to ']', '{' to '}')
        val stack = mutableListOf<Char>()
        for (ch in s) {
            when {
                ch in closing -> stack.add(closing.getValue(ch))
                ch == ')' || ch == ']' || ch == '}' ->
                    if (stack.isEmpty() || stack.removeAt(stack.lastIndex) != ch) return false
            }
        }
        return stack.isEmpty()
    }
    fun formulaReady(raw: String): Boolean = formulaBalanced(normalizeFormula(raw))

    // ---- Whiteboard / Slides ----
    /** Fit content of aspect into a frame, letterboxed, returns scale. */
    fun fitScale(contentW: Float, contentH: Float, frameW: Float, frameH: Float): Float {
        require(contentW > 0 && contentH > 0 && frameW > 0 && frameH > 0)
        return minOf(frameW / contentW, frameH / contentH)
    }
    fun slideAspectLabel(w: Float, h: Float): String = when {
        abs(w / h - 16f / 9f) < 0.05f -> "16:9"
        abs(w / h - 4f / 3f) < 0.05f -> "4:3"
        else -> "Custom"
    }
    fun glareWarning(glare: Float): Boolean = glare > 0.3f

    // ---- Books (two-page spread) ----
    /** Pair pages into spreads; cover alone first when coverAlone. */
    fun spreads(pageCount: Int, coverAlone: Boolean): List<List<Int>> {
        require(pageCount >= 0)
        if (pageCount == 0) return emptyList()
        val pages = (0 until pageCount).toList()
        if (!coverAlone) return pages.chunked(2)
        return listOf(listOf(pages.first())) + pages.drop(1).chunked(2)
    }
    fun spreadLabel(spread: List<Int>, total: Int): String =
        if (spread.size == 1) "Page ${spread[0] + 1} of $total"
        else "Pages ${spread[0] + 1}–${spread[1] + 1} of $total"

    // ---- Page strip (auxiliary) ----
    fun <T> movePage(list: List<T>, from: Int, to: Int): List<T> {
        if (from !in list.indices || to !in list.indices || from == to) return list
        val copy = list.toMutableList(); val item = copy.removeAt(from); copy.add(to, item); return copy
    }
}
