package app.scanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/** Fix round 5 engines: real boundary detection, formula, offline
 *  translate, smart erase inpaint, PDF password lock (PdfBox). */
object Engines {

    // ---------- Document boundary detection (pixels, not fixed inset) ----------
    data class Quad(val pts: List<Pair<Float, Float>>, val confidence: Float)

    /** Pure: gray 0..255 row-major. Otsu threshold -> bright mask ->
     *  largest connected component -> convex hull -> extreme corners. */
    fun detectQuadFromGray(w: Int, h: Int, gray: IntArray): Quad? {
        if (w < 16 || h < 16 || gray.size < w * h) return null
        val hist = IntArray(256)
        for (i in 0 until w * h) hist[gray[i].coerceIn(0, 255)]++
        val total = w * h
        var sum = 0.0; for (i in 0..255) sum += i * hist[i]
        var sumB = 0.0; var wB = 0; var best = -1.0; var thresh = 127
        for (i in 0..255) {
            wB += hist[i]; if (wB == 0) continue
            val wF = total - wB; if (wF == 0) break
            sumB += i * hist[i]
            val mB = sumB / wB; val mF = (sum - sumB) / wF
            val between = wB.toDouble() * wF * (mB - mF) * (mB - mF)
            if (between > best) { best = between; thresh = i }
        }
        // Bright page on darker surround. If bright area is nearly the
        // whole frame the page fills it: corners = frame (honest).
        val mask = BooleanArray(total) { gray[it] > thresh }
        val brightFrac = mask.count { it }.toFloat() / total
        if (brightFrac > 0.97f) return Quad(
            listOf(0.01f to 0.01f, 0.99f to 0.01f, 0.99f to 0.99f, 0.01f to 0.99f), 0.55f)
        if (brightFrac < 0.04f) return null
        // Largest connected component (iterative flood fill)
        val seen = BooleanArray(total)
        var bestComp: IntArray? = null
        val stack = IntArray(total)
        for (start in 0 until total) {
            if (!mask[start] || seen[start]) continue
            var sp = 0; stack[sp++] = start; seen[start] = true
            val comp = ArrayList<Int>()
            while (sp > 0) {
                val cur = stack[--sp]; comp.add(cur)
                val x = cur % w; val y = cur / w
                if (x > 0 && mask[cur - 1] && !seen[cur - 1]) { seen[cur - 1] = true; stack[sp++] = cur - 1 }
                if (x < w - 1 && mask[cur + 1] && !seen[cur + 1]) { seen[cur + 1] = true; stack[sp++] = cur + 1 }
                if (y > 0 && mask[cur - w] && !seen[cur - w]) { seen[cur - w] = true; stack[sp++] = cur - w }
                if (y < h - 1 && mask[cur + w] && !seen[cur + w]) { seen[cur + w] = true; stack[sp++] = cur + w }
            }
            if (bestComp == null || comp.size > bestComp.size)
                bestComp = comp.toIntArray()
        }
        val comp = bestComp ?: return null
        if (comp.size < total * 0.04) return null
        // Boundary points: component pixels with a non-component neighbour,
        // sampled for hull speed.
        val inComp = BooleanArray(total); comp.forEach { inComp[it] = true }
        val pts = ArrayList<Pair<Float, Float>>()
        for (idx in comp) {
            val x = idx % w; val y = idx / w
            if (x == 0 || y == 0 || x == w - 1 || y == h - 1 ||
                !inComp[idx - 1] || !inComp[idx + 1] || !inComp[idx - w] || !inComp[idx + w])
                pts.add(x.toFloat() to y.toFloat())
        }
        if (pts.size < 8) return null
        val hull = convexHull(pts)
        fun extreme(score: (Pair<Float, Float>) -> Float) = hull.maxByOrNull(score)!!
        val tl = extreme { -(it.first + it.second) }
        val tr = extreme { it.first - it.second }
        val br = extreme { it.first + it.second }
        val bl = extreme { it.second - it.first }
        val corners = listOf(tl, tr, br, bl).map {
            (it.first / (w - 1)).coerceIn(0f, 1f) to (it.second / (h - 1)).coerceIn(0f, 1f)
        }
        // Confidence: component fill of quad bbox + area share.
        val xs = corners.map { it.first }; val ys = corners.map { it.second }
        val bboxArea = (xs.max() - xs.min()) * (ys.max() - ys.min())
        val fill = if (bboxArea > 0) (comp.size.toFloat() / total) / bboxArea else 0f
        val conf = (0.35f + 0.65f * fill.coerceIn(0f, 1f)).coerceIn(0f, 0.98f)
        return Quad(corners, conf)
    }

    private fun convexHull(points: List<Pair<Float, Float>>): List<Pair<Float, Float>> {
        val sorted = points.distinct().sortedWith(compareBy({ it.first }, { it.second }))
        if (sorted.size < 3) return sorted
        fun cross(o: Pair<Float, Float>, a: Pair<Float, Float>, b: Pair<Float, Float>) =
            (a.first - o.first) * (b.second - o.second) - (a.second - o.second) * (b.first - o.first)
        val lower = ArrayList<Pair<Float, Float>>()
        for (p in sorted) {
            while (lower.size >= 2 && cross(lower[lower.size - 2], lower.last(), p) <= 0)
                lower.removeAt(lower.lastIndex)
            lower.add(p)
        }
        val upper = ArrayList<Pair<Float, Float>>()
        for (p in sorted.reversed()) {
            while (upper.size >= 2 && cross(upper[upper.size - 2], upper.last(), p) <= 0)
                upper.removeAt(upper.lastIndex)
            upper.add(p)
        }
        return lower.dropLast(1) + upper.dropLast(1)
    }

    fun detectQuad(b: Bitmap): Quad? {
        val small = Core.scaleDown(b, 360)
        val w = small.width; val h = small.height
        val px = IntArray(w * h); small.getPixels(px, 0, w, 0, 0, w, h)
        val gray = IntArray(w * h) {
            val c = px[it]
            (Color.red(c) * 0.299 + Color.green(c) * 0.587 + Color.blue(c) * 0.114).toInt()
        }
        return detectQuadFromGray(w, h, gray)
    }

    // ---------- Formula evaluation ----------
    /** Recursive-descent: + - * / ^ % ( ) sqrt() pi, unary minus. */
    fun evalFormula(exprRaw: String): Double {
        var s = exprRaw.replace("×", "*").replace("÷", "/").replace(",", "")
            .replace("½", "(1/2)").replace("¼", "(1/4)").replace("¾", "(3/4)")
            .replace("⅓", "(1/3)").replace("⅔", "(2/3)").trim()
        if (s.endsWith("=")) s = s.dropLast(1).trim()
        require(s.isNotEmpty() && "=" !in s) { "Empty formula" }
        val tokens = ArrayList<String>()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c.isWhitespace() -> i++
                c.isDigit() || c == '.' -> {
                    var j = i; while (j < s.length && (s[j].isDigit() || s[j] == '.')) j++
                    tokens.add(s.substring(i, j)); i = j
                }
                c.isLetter() -> {
                    var j = i; while (j < s.length && s[j].isLetter()) j++
                    tokens.add(s.substring(i, j).lowercase()); i = j
                }
                c in "+-*/^%()" -> { tokens.add(c.toString()); i++ }
                else -> throw IllegalArgumentException("Bad character: $c")
            }
        }
        // Scientific notation: 1.5e3 / 2E-2 as one number token.
        val merged = ArrayList<String>(); var ti = 0
        while (ti < tokens.size) {
            if (ti + 1 < tokens.size && tokens[ti].toDoubleOrNull() != null &&
                tokens[ti + 1] == "e") {
                var j = ti + 2; var sign = ""
                if (j < tokens.size && (tokens[j] == "-" || tokens[j] == "+")) { sign = tokens[j]; j++ }
                require(j < tokens.size && tokens[j].toDoubleOrNull() != null) { "Bad exponent" }
                merged.add(tokens[ti] + "e" + sign + tokens[j]); ti = j + 1
            } else { merged.add(tokens[ti]); ti++ }
        }
        val parser = FormulaParser(merged)
        val result = parser.parseExpr()
        require(parser.atEnd()) { "Trailing characters" }
        if (result.isNaN() || result.isInfinite()) throw IllegalArgumentException("No result")
        return result
    }

    /** Pull a math expression out of OCR text, if present. */
    fun extractFormula(ocr: String): String? {
        val m = Regex("""\(?[0-9][0-9\s\.\+\-\*/\^%\(\)x×÷½¼¾⅓⅔]{2,}\)?""").findAll(ocr)
            .map { it.value.trim() }
            .firstOrNull { it.any { c -> c in "+-*/^%×÷" } }
        return m?.replace("x", "*")
    }

    fun formatNumber(v: Double): String =
        if (abs(v - v.toLong()) < 1e-9) v.toLong().toString()
        else String.format(java.util.Locale.US, "%.6f", v).trimEnd('0').trimEnd('.')


    private class FormulaParser(private val tokens: List<String>) {
        private var pos = 0
        private fun peek() = tokens.getOrNull(pos)
        private fun next() = tokens.getOrNull(pos++)
        fun atEnd() = pos >= tokens.size
        fun parseExpr(): Double {
            var v = parseTerm()
            while (peek() == "+" || peek() == "-") {
                val op = next(); val r = parseTerm()
                v = if (op == "+") v + r else v - r
            }
            return v
        }
        private fun parseTerm(): Double {
            var v = parseFactor()
            while (peek() == "*" || peek() == "/" || peek() == "%") {
                val op = next(); val r = parseFactor()
                require(op == "*" || r != 0.0) { "Division by zero" }
                v = when (op) { "*" -> v * r; "/" -> v / r; else -> v % r }
            }
            return v
        }
        private fun parseFactor(): Double {
            var v = parseUnary()
            if (peek() == "^") { next(); v = v.pow(parseFactor()) }
            return v
        }
        private fun parseUnary(): Double {
            if (peek() == "-") { next(); return -parseUnary() }
            if (peek() == "+") { next(); return parseUnary() }
            return parseAtom()
        }
        private fun parseAtom(): Double {
            val tk = next() ?: throw IllegalArgumentException("Empty formula")
            return when {
                tk == "(" -> { val v = parseExpr(); require(next() == ")") { "Missing )" }; v }
                tk == "sqrt" -> { require(next() == "(") { "sqrt needs (" }
                    val v = parseExpr(); require(next() == ")") { "Missing )" }
                    require(v >= 0) { "sqrt of negative" }; sqrt(v) }
                tk == "pi" -> Math.PI
                tk.toDoubleOrNull() != null -> tk.toDouble()
                else -> throw IllegalArgumentException("Unknown: $tk")
            }
        }
    }

    // ---------- Offline translate (dictionary, honest scope) ----------
    private val dict = mapOf(
        "hello" to "नमस्ते", "world" to "दुनिया", "document" to "दस्तावेज़",
        "page" to "पृष्ठ", "one" to "एक", "two" to "दो", "three" to "तीन",
        "scan" to "स्कैन", "scanner" to "स्कैनर", "test" to "परीक्षण",
        "item" to "वस्तु", "count" to "गिनती", "apples" to "सेब",
        "name" to "नाम", "date" to "तारीख", "total" to "कुल",
        "price" to "कीमत", "amount" to "राशि", "file" to "फ़ाइल",
        "image" to "छवि", "text" to "पाठ", "book" to "किताब",
        "school" to "स्कूल", "student" to "छात्र", "teacher" to "शिक्षक",
        "home" to "घर", "work" to "काम", "day" to "दिन", "year" to "वर्ष",
        "month" to "महीना", "time" to "समय", "people" to "लोग",
        "good" to "अच्छा", "morning" to "सुबह", "night" to "रात",
        "thank" to "धन्यवाद", "you" to "आप", "please" to "कृपया",
        "yes" to "हाँ", "no" to "नहीं", "new" to "नया", "old" to "पुराना",
        "big" to "बड़ा", "small" to "छोटा", "first" to "पहला",
        "last" to "आख़िरी", "table" to "तालिका", "list" to "सूची",
        "report" to "रिपोर्ट", "letter" to "पत्र", "sign" to "हस्ताक्षर",
        "address" to "पता", "phone" to "फ़ोन", "number" to "संख्या",
        "india" to "भारत", "delhi" to "दिल्ली", "water" to "पानी",
        "food" to "खाना", "money" to "पैसा", "bank" to "बैंक",
        "account" to "खाता", "receipt" to "रसीद", "bill" to "बिल",
        "order" to "आदेश", "product" to "उत्पाद", "quantity" to "मात्रा",
        "rate" to "दर", "tax" to "कर", "discount" to "छूट",
        "the" to "", "is" to "है", "and" to "और", "of" to "का",
        "to" to "को", "in" to "में", "for" to "के लिए", "with" to "के साथ"
    )

    data class Translation(val text: String, val translated: Int, val total: Int)

    fun translateEnHi(input: String): Translation {
        var translated = 0; var total = 0
        val out = input.split(Regex("(?<=\\s)|(?=\\s)")).joinToString("") { token ->
            val word = token.trim().trim('.', ',', ':', ';')
            if (word.isEmpty() || !word.any { it.isLetter() }) token
            else {
                total++
                val hit = dict[word.lowercase()]
                if (hit != null) { translated++; token.replace(word, hit) } else token
            }
        }.replace(Regex(" {2,}"), " ").trim()
        return Translation(out, translated, total)
    }

    // ---------- Pure helpers (fix round 6, unit-tested) ----------
    data class EraseRect(val fx: Float, val fy: Float, val fw: Float, val fh: Float)

    /** Normalise a drag (any corner order, fractions) into an erase rect,
     *  expanded by [pad] on every side and clamped inside the page with a
     *  minimum size so a tap still erases a small patch, never nothing. */
    fun normalizeEraseRect(x0: Float, y0: Float, x1: Float, y1: Float,
                           pad: Float = 0f): EraseRect {
        val p = if (pad.isFinite()) pad.coerceIn(0f, 0.25f) else 0f
        fun c(v: Float) = if (v.isFinite()) v.coerceIn(0f, 1f) else 0f
        var left = min(c(x0), c(x1)) - p; var right = max(c(x0), c(x1)) + p
        var top = min(c(y0), c(y1)) - p; var bottom = max(c(y0), c(y1)) + p
        if (right - left < 0.02f) { val m = (left + right) / 2f; left = m - 0.01f; right = m + 0.01f }
        if (bottom - top < 0.02f) { val m = (top + bottom) / 2f; top = m - 0.01f; bottom = m + 0.01f }
        left = left.coerceIn(0f, 0.98f); top = top.coerceIn(0f, 0.98f)
        right = right.coerceIn(left + 0.02f, 1f); bottom = bottom.coerceIn(top + 0.02f, 1f)
        return EraseRect(left, top, right - left, bottom - top)
    }

    data class ZoomState(val scale: Float, val offsetX: Float, val offsetY: Float)

    /** Pinch-zoom transform: scale clamped 1..5, the point under the focal
     *  (centroid) stays under it, pan added, offset reset at scale 1. */
    fun zoomTransform(scale: Float, zoom: Float, panX: Float, panY: Float,
                      offsetX: Float = 0f, offsetY: Float = 0f,
                      focalX: Float = 0f, focalY: Float = 0f): ZoomState {
        val s0 = if (scale.isFinite() && scale > 0f) scale.coerceIn(1f, 5f) else 1f
        val z = if (zoom.isFinite() && zoom > 0f) zoom else 1f
        val s1 = (s0 * z).coerceIn(1f, 5f)
        if (s1 <= 1f) return ZoomState(1f, 0f, 0f)
        val ratio = s1 / s0
        fun f(v: Float) = if (v.isFinite()) v else 0f
        return ZoomState(s1,
            f(focalX) - (f(focalX) - f(offsetX)) * ratio + f(panX),
            f(focalY) - (f(focalY) - f(offsetY)) * ratio + f(panY))
    }

    /** Proper plural copy (F-04): plural(1, "page") = "1 page",
     *  plural(4, "page") = "4 pages". Irregular plural via [many]. */
    fun plural(count: Int, one: String, many: String = one + "s"): String =
        "$count " + if (count == 1) one else many

    /** Human display title (F-04): extension hidden, machine stamps
     *  prettified. "Slides-20261230-110803.pptx" -> "Slides \u00b7 30 Dec 11:08",
     *  "Scanner_20261230_110803-p1.jpg" / "Scan-20261230-110803-p1.jpg" ->
     *  "Scanner page 1" / "Scan page 1", "seed-01.png" -> "Seed 01",
     *  "My Report.pdf" -> "My Report". Display only; disk names unchanged. */
    fun displayTitle(name: String): String {
        val dot = name.lastIndexOf('.')
        var stem = if (dot > 0) name.substring(0, dot) else name
        val locked = stem.endsWith("-locked", true)
        if (locked) stem = stem.dropLast("-locked".length)
        // Trailing page suffix from PDF-to-image exports: -p1 / _p1.
        var page: String? = null
        Regex("""[-_]p(\d+)$""").find(stem)?.let {
            page = it.groupValues[1]; stem = stem.substring(0, it.range.first)
        }
        // Machine stamp yyyyMMdd[-_]HHmmss -> "30 Dec 11:08".
        var when_: String? = null
        Regex("""[-_](\d{4})(\d{2})(\d{2})[-_](\d{2})(\d{2})\d{2}$""").find(stem)?.let {
            val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun",
                "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
            val mo = it.groupValues[2].toIntOrNull() ?: 0
            if (mo in 1..12) {
                when_ = "${it.groupValues[3].toInt()} ${months[mo - 1]} " +
                    "${it.groupValues[4]}:${it.groupValues[5]}"
                stem = stem.substring(0, it.range.first)
            }
        }
        // "Scanner 30-12-2026 11.08" style editor titles stay readable:
        // separators to spaces, camelCase split, collapse whitespace.
        var base = stem.replace('_', ' ').replace('-', ' ')
            .replace(Regex("(?<=[a-z])(?=[A-Z])"), " ")
            .replace(Regex("\\s+"), " ").trim()
        if (base.isEmpty()) base = "Document"
        base = base.replaceFirstChar { it.uppercase() }
        val titled = if (page != null) "$base page $page" else base
        val dated = if (when_ != null) "$titled \u00b7 $when_" else titled
        return if (locked) "$dated (locked)" else dated
    }

    /** Display-only titles: human title per name; duplicates (same human
     *  title, any extension/case) after the first get " (2)", " (3)"...
     *  File names on disk are never changed. */
    fun displayTitles(names: List<String>): List<String> {
        val seen = HashMap<String, Int>()
        return names.map { name ->
            val title = displayTitle(name)
            val n = (seen[title.lowercase()] ?: 0) + 1
            seen[title.lowercase()] = n
            if (n == 1) title else "$title ($n)"
        }
    }

    /** Batch persistence file name / order key (page_1.jpg, page_2.jpg...). */
    fun batchPageName(index: Int) = "page_${index + 1}.jpg"
    fun batchPageIndex(name: String): Int? =
        Regex("""page_(\d+)\.jpg""").matchEntire(name)
            ?.groupValues?.get(1)?.toIntOrNull()?.minus(1)?.takeIf { it >= 0 }

    // ---------- Smart erase: diffusion inpaint of a region ----------
    /** Erases rect (fractions) by rebuilding paper from all four borders:
     *  median-filtered samples just outside each edge (so nearby text
     *  strokes do not streak in), blended edge-weighted by inverse
     *  distance, with a 2px feather at the rim. Pixels outside the rect
     *  are untouched, so nearby text is preserved. */
    fun smartErase(b: Bitmap, fx: Float, fy: Float, fw: Float, fh: Float): Bitmap {
        val out = b.copy(Bitmap.Config.ARGB_8888, true)
        val x0 = (b.width * fx).toInt().coerceIn(1, b.width - 2)
        val y0 = (b.height * fy).toInt().coerceIn(1, b.height - 2)
        val x1 = (b.width * (fx + fw)).toInt().coerceIn(x0 + 1, b.width - 1)
        val y1 = (b.height * (fy + fh)).toInt().coerceIn(y0 + 1, b.height - 1)
        val w = b.width; val h = b.height
        val px = IntArray(w * h); out.getPixels(px, 0, w, 0, 0, w, h)
        fun medianOf(colors: List<Int>): Int {
            if (colors.isEmpty()) return Color.rgb(255, 255, 255)
            val rs = colors.map { Color.red(it) }.sorted()
            val gs = colors.map { Color.green(it) }.sorted()
            val bs = colors.map { Color.blue(it) }.sorted()
            val m = colors.size / 2
            return Color.rgb(rs[m], gs[m], bs[m])
        }
        // Median over a horizontal window on each of 3 rows outside the
        // edge, then median of those: faint strokes near the edge (the
        // usual residue source) are rejected twice over.
        fun medRow(y: Int, x: Int): Int = medianOf(
            (max(0, x - 30)..min(w - 1, x + 30)).map { px[y * w + it] })
        fun medCol(x: Int, y: Int): Int = medianOf(
            (max(0, y - 30)..min(h - 1, y + 30)).map { px[it * w + x] })
        val top = IntArray(w) { x -> medianOf(listOf(2, 5, 9).map { medRow(max(0, y0 - it), x) }) }
        val bot = IntArray(w) { x -> medianOf(listOf(1, 4, 8).map { medRow(min(h - 1, y1 + it), x) }) }
        val left = IntArray(h) { y -> medianOf(listOf(2, 5, 9).map { medCol(max(0, x0 - it), y) }) }
        val right = IntArray(h) { y -> medianOf(listOf(1, 4, 8).map { medCol(min(w - 1, x1 + it), y) }) }
        for (y in y0 until y1) for (x in x0 until x1) {
            val wT = 1f / (y - y0 + 2f); val wB = 1f / (y1 - 1 - y + 2f)
            val wL = 1f / (x - x0 + 2f); val wR = 1f / (x1 - 1 - x + 2f)
            val sum = wT + wB + wL + wR
            fun ch(get: (Int) -> Int) = ((get(top[x]) * wT + get(bot[x]) * wB +
                get(left[y]) * wL + get(right[y]) * wR) / sum).toInt().coerceIn(0, 255)
            val fill = Color.rgb(ch { Color.red(it) }, ch { Color.green(it) }, ch { Color.blue(it) })
            // 2px rim feather into the original so the patch edge does
            // not cut through a neighbouring stroke with a hard seam.
            val rim = min(min(x - x0, x1 - 1 - x), min(y - y0, y1 - 1 - y))
            px[y * w + x] = if (rim >= 2) fill else {
                val a = (rim + 1) / 3f; val orig = px[y * w + x]
                Color.rgb(
                    (Color.red(orig) + (Color.red(fill) - Color.red(orig)) * a).toInt(),
                    (Color.green(orig) + (Color.green(fill) - Color.green(orig)) * a).toInt(),
                    (Color.blue(orig) + (Color.blue(fill) - Color.blue(orig)) * a).toInt())
            }
        }
        out.setPixels(px, 0, w, 0, 0, w, h)
        return out
    }

    // ---------- PDF password lock / verify (PdfBox Android) ----------
    fun lockPdf(ctx: Context, src: File, password: String): File {
        require(password.length >= 4) { "Password needs 4+ characters" }
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx)
        val doc = com.tom_roush.pdfbox.pdmodel.PDDocument.load(src)
        try {
            val perm = com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission()
            val policy = com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy(
                password, password, perm)
            policy.encryptionKeyLength = 128
            doc.protect(policy)
            val out = Core.safeFile(ctx, src.nameWithoutExtension + "-locked.pdf")
            doc.save(out)
            return out
        } finally { doc.close() }
    }

    /** Returns page count when password opens the PDF, throws otherwise. */
    fun verifyLockedPdf(ctx: Context, file: File, password: String): Int {
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx)
        val doc = com.tom_roush.pdfbox.pdmodel.PDDocument.load(file, password)
        try { return doc.numberOfPages } finally { doc.close() }
    }

    fun pdfIsEncrypted(ctx: Context, file: File): Boolean {
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ctx)
        return try {
            val doc = com.tom_roush.pdfbox.pdmodel.PDDocument.load(file)
            val enc = doc.isEncrypted; doc.close(); enc
        } catch (e: com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException) {
            true
        }
    }

    fun dist(a: Pair<Float, Float>, b: Pair<Float, Float>) =
        hypot(a.first - b.first, a.second - b.second)
    fun quadArea(q: List<Pair<Float, Float>>): Float {
        var s = 0f
        for (i in q.indices) {
            val a = q[i]; val b = q[(i + 1) % q.size]
            s += a.first * b.second - b.first * a.second
        }
        return abs(s) / 2f
    }
    fun clampQuad(q: List<Pair<Float, Float>>) = q.map {
        it.first.coerceIn(0f, 1f) to it.second.coerceIn(0f, 1f)
    }
    @Suppress("unused") private fun unused() = min(1, 2)
}
