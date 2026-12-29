package app.scanner.editor.v2

/** L-CAM-01 shared contracts. Platform-agnostic shapes; Compose UI consumes these.
 *  All geometry is normalized page space (0..1). Editor never mutates source
 *  files; rendering/flattening belongs to the PDF/export lane. */

data class PageRef(val id: String, val imageUri: String, val rotationDeg: Int = 0)

data class NormalizedPoint(val x: Float, val y: Float) {
    fun clamped() = NormalizedPoint(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
}

data class CropQuad(
    val tl: NormalizedPoint, val tr: NormalizedPoint,
    val br: NormalizedPoint, val bl: NormalizedPoint,
    val manual: Boolean = false,
) {
    /** Shoelace area in normalized units; valid crop needs >= 2% of page. */
    fun area(): Float {
        val p = listOf(tl, tr, br, bl)
        var s = 0f
        for (i in p.indices) {
            val a = p[i]; val b = p[(i + 1) % p.size]
            s += a.x * b.y - b.x * a.y
        }
        return kotlin.math.abs(s) / 2f
    }
    /** Valid: every corner inside normalized 0..1 page and area >= 2%.
     *  Out-of-bounds quads are invalid however large their shoelace area. */
    fun isValid(): Boolean =
        listOf(tl, tr, br, bl).all { it.x in 0f .. 1f && it.y in 0f .. 1f } &&
            area() >= 0.02f
    companion object {
        val WHOLE = CropQuad(
            NormalizedPoint(0f, 0f), NormalizedPoint(1f, 0f),
            NormalizedPoint(1f, 1f), NormalizedPoint(0f, 1f),
        )
    }
}

enum class EnhanceMode { ORIGINAL, LIGHTEN, MAGIC_COLOR, BW, GRAYSCALE }

data class Adjustments(
    val brightness: Float = 0f, val contrast: Float = 0f, val detail: Float = 0f,
) // each -1..1

enum class ApplyScope { THIS_PAGE, ALL_PAGES, SELECTED_PAGES }

data class SignatureAsset(val id: String, val imageUri: String, val createdAt: Long)

data class Placement(
    val pageId: String, val centre: NormalizedPoint,
    val widthFraction: Float, val rotationDeg: Float = 0f,
)

enum class WatermarkPosition { CENTRE, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

data class WatermarkSpec(
    val text: String? = null, val imageUri: String? = null,
    val opacity: Float = 0.25f, val tiled: Boolean = false,
    val position: WatermarkPosition = WatermarkPosition.CENTRE,
    val antiTheft: Boolean = false,
    /** Dragged centre in normalized page space; [position] is its coarse
     *  bucket (FeatureLogic.watermarkPosition), kept in sync by the window. */
    val centre: NormalizedPoint = NormalizedPoint(0.5f, 0.5f),
    /** Repeat grid when [tiled]; antiTheft uses the 6x8 maximum. Host
     *  renders FeatureLogic.tileCentres(tileCols, tileRows). */
    val tileCols: Int = 3, val tileRows: Int = 4,
) {
    init {
        require(tileCols in 1..6 && tileRows in 1..8) { "tile grid out of range" }
    }
}

enum class AnnotateTool { TEXT, BRUSH, ERASE }
/** Host-facing annotate selection: every tool/colour/width change and the
 *  Add action carry this, so the host drawing surface needs no window state.
 *  Widths: Fine 3dp, Medium 6dp, Bold 12dp. */
data class AnnotateSelection(
    val tool: AnnotateTool, val colorArgb: Long, val widthDp: Float,
)

sealed interface Annotation {
    val pageId: String
    data class Text(
        override val pageId: String, val at: NormalizedPoint, val text: String,
        val colorArgb: Long, val sizeSp: Float = 16f,
    ) : Annotation
    data class Stroke(
        override val pageId: String, val points: List<NormalizedPoint>,
        val colorArgb: Long, val widthDp: Float = 3f,
    ) : Annotation
}

sealed interface EditorResult {
    data class Applied(
        val pageId: String, val crop: CropQuad?, val mode: EnhanceMode,
        val adjustments: Adjustments, val scope: ApplyScope,
        val placements: List<Placement>, val watermark: WatermarkSpec?,
        val annotations: List<Annotation>,
    ) : EditorResult
    data object Cancelled : EditorResult
}

/** Extension slot so Collage / Smart Erase / Edit Text / Masking lanes register
 *  tools without editor changes (spec section 10). */
data class EditorToolSlot(
    val id: String, val label: String, val enabled: Boolean = true,
    val disabledReason: String? = null,
)

sealed interface EditorUiState {
    data object Loading : EditorUiState
    data object Empty : EditorUiState
    data class Error(val message: String, val retryable: Boolean = true) : EditorUiState
    data object Ready : EditorUiState
}
