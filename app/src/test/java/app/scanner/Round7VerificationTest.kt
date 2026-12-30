package app.scanner

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import kotlin.math.abs
import kotlin.math.hypot

/** Fix round 7 verification-only: labelled sets + interop, counted. */
class Round7VerificationTest {

    private fun zipEntries(bytes: ByteArray): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { z ->
            var e = z.nextEntry
            while (e != null) { out[e.name] = z.readBytes().toString(Charsets.UTF_8); e = z.nextEntry }
        }
        return out
    }

    @Test fun xlsxGenerateUnzipInspectCellsUnicode() {
        val rows = listOf(
            listOf("Item", "Count", "नाम"),
            listOf("Apples & <pears>", "12", "दिल्ली ₹500"),
            listOf("Quote \"x\"", "3.5", "naïve café"))
        val bytes = Core.xlsxBytes(rows)
        assertEquals('P', bytes[0].toInt().toChar()); assertEquals('K', bytes[1].toInt().toChar())
        val entries = zipEntries(bytes)
        assertTrue(entries.keys.containsAll(listOf(
            "[Content_Types].xml", "_rels/.rels", "xl/workbook.xml",
            "xl/_rels/workbook.xml.rels", "xl/worksheets/sheet1.xml")))
        val sheet = entries["xl/worksheets/sheet1.xml"]!!
        // Cell refs A1..C3, unicode preserved, XML escaped.
        for (ref in listOf("A1", "B1", "C1", "A2", "B2", "C2", "A3", "B3", "C3"))
            assertTrue("cell $ref", sheet.contains("r=\"$ref\""))
        assertTrue(sheet.contains("नाम")); assertTrue(sheet.contains("दिल्ली ₹500"))
        assertTrue(sheet.contains("Apples &amp; &lt;pears&gt;"))
        assertTrue(sheet.contains("Quote &quot;x&quot;"))
        assertTrue(entries["xl/workbook.xml"]!!.contains("name=\"Scan\""))
        // Empty + wide (>26 cols -> AA) edge cases.
        assertTrue(zipEntries(Core.xlsxBytes(emptyList()))["xl/worksheets/sheet1.xml"]!!
            .contains("<sheetData></sheetData>"))
        val wide = zipEntries(Core.xlsxBytes(listOf((1..28).map { "c$it" })))["xl/worksheets/sheet1.xml"]!!
        assertTrue(wide.contains("r=\"AA1\"")); assertTrue(wide.contains("r=\"AB1\""))
    }

    @Test fun pptxGenerateUnzipInspectUnicode() {
        val bytes = Core.pptxBytes("शीर्षक Title", listOf("Line one", "दूसरी पंक्ति ₹"), null)
        assertEquals('P', bytes[0].toInt().toChar())
        val entries = zipEntries(bytes)
        val slide = entries["ppt/slides/slide1.xml"]!!
        assertTrue(slide.contains("शीर्षक Title")); assertTrue(slide.contains("दूसरी पंक्ति ₹"))
        assertTrue(entries.containsKey("ppt/presentation.xml"))
        assertTrue(entries.containsKey("ppt/theme/theme1.xml"))
    }

    @Test fun formulaLabelledSet() {
        val good = mapOf(
            "(2+3)*(4-1)" to 15.0, "1.5+2.25" to 3.75, "1/2+1/4" to 0.75,
            "½+¼" to 0.75, "2^10" to 1024.0, "2^-2" to 0.25, "-3+5" to 2.0,
            "-(3+4)" to -7.0, "sqrt(2^4)" to 4.0, "10%3" to 1.0,
            "1.5e3" to 1500.0, "2E-2" to 0.02, "3*(1/3)" to 1.0,
            "12 + 8 * 3 =" to 36.0, "((1+2))" to 3.0)
        for ((expr, want) in good)
            assertEquals(expr, want, Engines.evalFormula(expr), 1e-9)
        val bad = listOf("", " ", "2+", "(2+3", "2+3)", "2**3", "2/0", "2%0",
            "sqrt(-1)", "sqrt 25", "abc", "2..5", "2 3", "2+*3", "()", "1e", "2=3")
        var rejected = 0
        for (expr in bad) {
            try { Engines.evalFormula(expr); fail("accepted malformed: '$expr'") }
            catch (e: Exception) { rejected++ }
        }
        assertEquals(bad.size, rejected)
        // OCR extraction: parentheses, decimals, fractions.
        assertEquals("(2.5+3)*4", Engines.extractFormula("total (2.5+3)*4 done"))
        assertNotNull(Engines.extractFormula("Formula 12 + 8 * 3"))
        assertNull(Engines.extractFormula("no math here"))
    }

    @Test fun translateHonestWordByWord() {
        val r = Engines.translateEnHi("Hello zxqw world")
        assertEquals(2, r.translated); assertEquals(3, r.total)
        assertTrue(r.text.contains("zxqw")) // unknown kept, not invented
        val none = Engines.translateEnHi("zxqw vbnm")
        assertEquals(0, none.translated); assertEquals(2, none.total)
    }

    // ---- Auto Detect labelled set ----
    private data class Case(val name: String, val w: Int, val h: Int,
        val gray: IntArray, val corners: List<Pair<Float, Float>>?, val maxErr: Float)

    private fun polyCase(name: String, bg: (Int, Int) -> Int, page: Int,
                         pts: List<Pair<Int, Int>>, w: Int = 240, h: Int = 320,
                         maxErr: Float = 0.07f, shadow: Boolean = false,
                         clutter: Boolean = false, lines: Boolean = false): Case {
        val gray = IntArray(w * h) { bg(it % w, it / w) }
        fun inside(x: Int, y: Int, poly: List<Pair<Int, Int>>): Boolean {
            var c = false; var j = poly.size - 1
            for (i in poly.indices) {
                val (xi, yi) = poly[i]; val (xj, yj) = poly[j]
                if ((yi > y) != (yj > y) &&
                    x < (xj - xi).toDouble() * (y - yi) / (yj - yi) + xi) c = !c
                j = i
            }
            return c
        }
        if (shadow) {
            val sh = pts.map { (it.first + 14) to (it.second + 18) }
            for (y in 0 until h) for (x in 0 until w)
                if (inside(x, y, sh)) gray[y * w + x] = 15
        }
        for (y in 0 until h) for (x in 0 until w)
            if (inside(x, y, pts)) gray[y * w + x] = page
        if (lines) for (y in 0 until h step 22) for (x in 0 until w)
            if (inside(x, y, pts)) gray[y * w + x] = 40
        if (clutter) { // small bright objects away from page
            for (y in 8 until 26) for (x in 8 until 30) gray[y * w + x] = 240
            for (y in h - 24 until h - 8) for (x in w - 34 until w - 10) gray[y * w + x] = 235
        }
        val corners = pts.map { (it.first / (w - 1f)) to (it.second / (h - 1f)) }
        return Case(name, w, h, gray, corners, maxErr)
    }

    @Test fun autoDetectLabelledSet() {
        val rect = listOf(50 to 50, 190 to 50, 190 to 270, 50 to 270)
        val skew = listOf(70 to 35, 205 to 70, 175 to 285, 35 to 245)
        val persp = listOf(85 to 30, 160 to 30, 215 to 295, 25 to 295)
        val cases = mutableListOf(
            polyCase("dark-bg", { _, _ -> 30 }, 245, rect),
            polyCase("skewed", { _, _ -> 35 }, 240, skew),
            polyCase("perspective", { _, _ -> 40 }, 242, persp),
            polyCase("shadow", { _, _ -> 70 }, 245, rect, shadow = true),
            polyCase("clutter", { _, _ -> 30 }, 245, rect, clutter = true),
            polyCase("low-contrast", { _, _ -> 120 }, 185, rect, maxErr = 0.09f),
            polyCase("gradient-bg", { x, _ -> 20 + x / 4 }, 245, rect),
            polyCase("text-lines", { _, _ -> 30 }, 245, rect, lines = true),
            polyCase("small-far", { _, _ -> 25 }, 240,
                listOf(85 to 110, 155 to 110, 155 to 210, 85 to 210)),
            polyCase("large-close", { _, _ -> 30 }, 245,
                listOf(15 to 15, 225 to 15, 225 to 305, 15 to 305)),
            polyCase("mid-bg", { _, _ -> 100 }, 250, skew),
            polyCase("shadow-skew", { _, _ -> 80 }, 248, skew, shadow = true),
        )
        // Negatives: no page -> must not hallucinate a confident quad.
        val uniform = Case("uniform-no-page", 240, 320, IntArray(240 * 320) { 90 }, null, 0f)
        val clutterOnly = polyCase("clutter-only", { _, _ -> 30 }, 240,
            listOf(10 to 10, 34 to 10, 34 to 28, 10 to 28))
            .copy(corners = null)
        var success = 0; var falsePos = 0; var worstErr = 0f
        for (c in cases) {
            val q = Engines.detectQuadFromGray(c.w, c.h, c.gray)
            assertNotNull("detect ${c.name}", q)
            var err = 0f
            for (i in 0..3) err = maxOf(err, hypot(
                q!!.pts[i].first - c.corners!![i].first,
                q.pts[i].second - c.corners[i].second))
            worstErr = maxOf(worstErr, err)
            assertTrue("${c.name} corner err $err > ${c.maxErr}", err <= c.maxErr)
            success++
        }
        for (c in listOf(uniform, clutterOnly)) {
            val q = Engines.detectQuadFromGray(c.w, c.h, c.gray)
            if (q != null && q.confidence > 0.6f) falsePos++
        }
        assertEquals(12, success)
        assertEquals("false positives", 0, falsePos)
        assertTrue("worst corner err $worstErr", worstErr <= 0.09f)
        println("AUTODETECT labelled success=$success/${cases.size} FP=$falsePos/2 worstErr=$worstErr")
    }

    @Test fun eraseRectsMultipleRegions() {
        // Multiple regions, varied drag directions, all inside page.
        val rects = listOf(
            Engines.normalizeEraseRect(0.1f, 0.1f, 0.4f, 0.2f),
            Engines.normalizeEraseRect(0.9f, 0.8f, 0.6f, 0.55f, 0.03f),
            Engines.normalizeEraseRect(0.45f, 0.45f, 0.46f, 0.46f),
            Engines.normalizeEraseRect(-1f, -1f, 2f, 2f))
        for (r in rects) {
            assertTrue(r.fx >= 0f && r.fy >= 0f)
            assertTrue(r.fx + r.fw <= 1.001f && r.fy + r.fh <= 1.001f)
            assertTrue(r.fw > 0f && r.fh > 0f)
        }
        assertTrue(abs(rects[0].fw - 0.3f) < 1e-6f)
    }

    @Test fun batchOrderNumericNotLexical() {
        val names = (1..12).map { Engines.batchPageName(it - 1) }.shuffled(java.util.Random(7))
        assertEquals((1..12).map { "page_$it.jpg" },
            names.sortedBy { Engines.batchPageIndex(it) })
    }
}
