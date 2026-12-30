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
}
