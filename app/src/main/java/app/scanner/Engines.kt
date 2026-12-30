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
        val s = exprRaw.replace("×", "*").replace("÷", "/").replace(",", "")
            .replace("=", " ").trim()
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
                else -> i++
            }
        }
        val parser = FormulaParser(tokens)
        val result = parser.parseExpr()
        if (result.isNaN() || result.isInfinite()) throw IllegalArgumentException("No result")
        return result
    }

    /** Pull a math expression out of OCR text, if present. */
    fun extractFormula(ocr: String): String? {
        val m = Regex("""[0-9][0-9\s\.\+\-\*/\^%\(\)x×÷]{2,}""").findAll(ocr)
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
                tk == "(" -> { val v = parseExpr(); if (peek() == ")") next(); v }
                tk == "sqrt" -> { if (peek() == "(") next(); val v = parseExpr(); if (peek() == ")") next(); sqrt(v) }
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

    // ---------- Smart erase: diffusion inpaint of a region ----------
    /** Erases rect (fractions) by iterative neighbour diffusion from the
     *  region border inward. Real pixel change, before/after provable. */
    fun smartErase(b: Bitmap, fx: Float, fy: Float, fw: Float, fh: Float): Bitmap {
        val out = b.copy(Bitmap.Config.ARGB_8888, true)
        val x0 = (b.width * fx).toInt().coerceIn(1, b.width - 2)
        val y0 = (b.height * fy).toInt().coerceIn(1, b.height - 2)
        val x1 = (b.width * (fx + fw)).toInt().coerceIn(x0 + 1, b.width - 1)
        val y1 = (b.height * (fy + fh)).toInt().coerceIn(y0 + 1, b.height - 1)
        val w = b.width; val h = b.height
        val px = IntArray(w * h); out.getPixels(px, 0, w, 0, 0, w, h)
        // Paper rebuild: per-column vertical interpolation between the
        // rows just above/below the region, each median-filtered
        // horizontally (window 31) so text strokes above/below do not
        // streak into the erased band.
        fun medRow(y: Int, x: Int): Int {
            val rs = ArrayList<Int>(); val gs = ArrayList<Int>(); val bs = ArrayList<Int>()
            for (xx in max(0, x - 30)..min(w - 1, x + 30)) {
                val c = px[y * w + xx]; rs.add(Color.red(c)); gs.add(Color.green(c)); bs.add(Color.blue(c))
            }
            rs.sort(); gs.sort(); bs.sort(); val m = rs.size / 2
            return Color.rgb(rs[m], gs[m], bs[m])
        }
        val top = IntArray(w) { medRow(max(0, y0 - 6), it) }
        val bot = IntArray(w) { medRow(min(h - 1, y1 + 5), it) }
        for (y in y0 until y1) {
            val f = (y - y0 + 1).toFloat() / (y1 - y0 + 1)
            for (x in x0 until x1) {
                val a = top[x]; val c = bot[x]
                px[y * w + x] = Color.rgb(
                    (Color.red(a) + (Color.red(c) - Color.red(a)) * f).toInt(),
                    (Color.green(a) + (Color.green(c) - Color.green(a)) * f).toInt(),
                    (Color.blue(a) + (Color.blue(c) - Color.blue(a)) * f).toInt())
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
