package app.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class EnginesTest {
    @Test fun formula() {
        assertEquals(36.0, Engines.evalFormula("12 + 8 * 3"), 1e-9)
        assertEquals(20.0, Engines.evalFormula("(2+3)*4"), 1e-9)
        assertEquals(8.0, Engines.evalFormula("2^3"), 1e-9)
        assertEquals(5.0, Engines.evalFormula("sqrt(25)"), 1e-9)
        assertEquals("12 + 8 * 3", Engines.extractFormula("total 12 + 8 * 3 done"))
    }

    @Test fun translate() {
        val r = Engines.translateEnHi("Hello world document page one")
        assertEquals(5, r.translated); assertEquals(5, r.total)
        assertTrue(r.text.contains("नमस्ते"))
    }

    @Test fun detectSkewedQuad() {
        // Dark surround, bright skewed page quad.
        val w = 200; val h = 260
        val gray = IntArray(w * h) { 30 }
        // quad corners TL(50,30) TR(170,55) BR(150,225) BL(30,200)
        fun inside(x: Int, y: Int): Boolean {
            // barycentric-ish: interpolate left/right edges by y
            if (y < 30 || y > 225) return false
            val t = (y - 30) / 195.0
            val left = 50 + (30 - 50) * t
            val right = 170 + (150 - 170) * t
            return x >= left && x <= right
        }
        for (y in 0 until h) for (x in 0 until w)
            if (inside(x, y)) gray[y * w + x] = 245
        val q = Engines.detectQuadFromGray(w, h, gray)
        assertNotNull(q)
        val pts = q!!.pts
        // TL near (0.25,0.115), BR near (0.75,0.865) within 0.08
        assertTrue("TL ${pts[0]}", abs(pts[0].first - 0.25f) < 0.09f && abs(pts[0].second - 0.115f) < 0.09f)
        assertTrue("BR ${pts[2]}", abs(pts[2].first - 0.75f) < 0.09f && abs(pts[2].second - 0.865f) < 0.09f)
        assertTrue(q.confidence > 0.5f)
        // Not a fixed inset: corners differ from 0.06/0.94 box
        assertTrue(abs(pts[0].first - 0.06f) > 0.05f)
    }

    @Test fun detectSmallPageFar() {
        val w = 200; val h = 260
        val gray = IntArray(w * h) { 25 }
        for (y in 90 until 170) for (x in 60 until 140) gray[y * w + x] = 240
        val q = Engines.detectQuadFromGray(w, h, gray)!!
        assertTrue(abs(q.pts[0].first - 0.30f) < 0.05f)
        assertTrue(abs(q.pts[2].second - 0.65f) < 0.05f)
    }

    // ---- Fix round 6 ----
    @Test fun zoomClampsAndResets() {
        assertEquals(5f, Engines.zoomTransform(4f, 2f, 0f, 0f).scale, 1e-6f)
        assertEquals(5f, Engines.zoomTransform(5f, 3f, 10f, 10f).scale, 1e-6f)
        val reset = Engines.zoomTransform(1.2f, 0.5f, 30f, 40f, 12f, 9f, 100f, 100f)
        assertEquals(1f, reset.scale, 1e-6f)
        assertEquals(0f, reset.offsetX, 1e-6f); assertEquals(0f, reset.offsetY, 1e-6f)
        // Bad inputs never produce NaN / out-of-range scale.
        val bad = Engines.zoomTransform(Float.NaN, 0f, Float.NaN, 0f)
        assertTrue(bad.scale in 1f..5f && bad.offsetX.isFinite() && bad.offsetY.isFinite())
    }

    @Test fun zoomFocalPointStaysAndPanApplies() {
        // Zoom 1 -> 2 about focal (100,50), no pan: offset = focal - focal*2.
        val z = Engines.zoomTransform(1f, 2f, 0f, 0f, 0f, 0f, 100f, 50f)
        assertEquals(2f, z.scale, 1e-6f)
        assertEquals(-100f, z.offsetX, 1e-6f); assertEquals(-50f, z.offsetY, 1e-6f)
        // The focal content point maps back to the focal screen point:
        // content = (focal - offset) / scale is invariant across the zoom.
        val before = (100f - 0f) / 1f; val after = (100f - z.offsetX) / z.scale
        assertEquals(before, after, 1e-6f)
        // Pan shifts the offset by exactly the pan amount.
        val p = Engines.zoomTransform(2f, 1f, 15f, -7f, z.offsetX, z.offsetY, 100f, 50f)
        assertEquals(z.offsetX + 15f, p.offsetX, 1e-6f)
        assertEquals(z.offsetY - 7f, p.offsetY, 1e-6f)
        // Clamped zoom uses the clamped ratio for the focal offset.
        val c = Engines.zoomTransform(4f, 10f, 0f, 0f, 0f, 0f, 80f, 0f)
        assertEquals(5f, c.scale, 1e-6f)
        assertEquals(80f - 80f * 1.25f, c.offsetX, 1e-6f)
    }

    @Test fun eraseRectNormalises() {
        // Dragged bottom-right -> top-left, with padding.
        val r = Engines.normalizeEraseRect(0.8f, 0.6f, 0.2f, 0.3f, 0.05f)
        assertEquals(0.15f, r.fx, 1e-6f); assertEquals(0.25f, r.fy, 1e-6f)
        assertEquals(0.70f, r.fw, 1e-6f); assertEquals(0.40f, r.fh, 1e-6f)
        // Out-of-page drag clamps inside, still positive size.
        val c = Engines.normalizeEraseRect(-0.5f, 0.9f, 1.4f, 1.2f)
        assertTrue(c.fx >= 0f && c.fy >= 0f && c.fx + c.fw <= 1f && c.fy + c.fh <= 1f)
        assertTrue(c.fw > 0f && c.fh > 0f)
        // A tap (zero-size drag) still yields the minimum patch.
        val tap = Engines.normalizeEraseRect(0.5f, 0.5f, 0.5f, 0.5f)
        assertEquals(0.02f, tap.fw, 1e-6f); assertEquals(0.02f, tap.fh, 1e-6f)
    }

    @Test fun duplicateTitlesGetSuffix() {
        assertEquals(
            listOf("Scan.pdf", "Scan (2).jpg", "scan (3).pdf", "Notes.pdf"),
            Engines.displayTitles(listOf("Scan.pdf", "Scan.jpg", "scan.pdf", "Notes.pdf")))
        assertEquals(listOf("a", "a (2)"), Engines.displayTitles(listOf("a", "a")))
        assertEquals(emptyList<String>(), Engines.displayTitles(emptyList()))
    }

    @Test fun batchPageNamesRoundTripAndSort() {
        assertEquals("page_1.jpg", Engines.batchPageName(0))
        assertEquals(0, Engines.batchPageIndex("page_1.jpg"))
        assertEquals(11, Engines.batchPageIndex("page_12.jpg"))
        assertEquals(null, Engines.batchPageIndex("page_0.jpg"))
        assertEquals(null, Engines.batchPageIndex("notes.txt"))
        // Export/recovery order is numeric list order, not string order.
        val names = listOf("page_10.jpg", "page_2.jpg", "page_1.jpg")
        assertEquals(listOf("page_1.jpg", "page_2.jpg", "page_10.jpg"),
            names.sortedBy { Engines.batchPageIndex(it) })
    }
}
