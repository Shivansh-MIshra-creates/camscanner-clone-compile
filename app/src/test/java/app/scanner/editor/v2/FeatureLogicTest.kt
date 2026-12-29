package app.scanner.editor.v2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** JUnit mirror of tests/test_feature_logic.py — COMPILE-OWED: no
 *  java/kotlinc/Android SDK in sandbox, so this file has not run (#192).
 *  The Python mirror ran and counted; this runs in CI/device lane. */
class FeatureLogicTest {
    @Test fun capture() {
        assertTrue(FeatureLogic.captureReady(0.5f, 0.9f, 0.1f))
        assertFalse(FeatureLogic.captureReady(0.5f, 0.9f, 0.4f))
        assertEquals("Move closer", FeatureLogic.captureHint(0.2f, 0.9f, 0.1f))
    }
    @Test fun cropAndFilters() {
        assertTrue(FeatureLogic.cropValid(CropQuad.WHOLE))
        assertFalse(FeatureLogic.cropValid(CropQuad(
            NormalizedPoint(-0.5f, -0.5f), NormalizedPoint(1.5f, -0.5f),
            NormalizedPoint(1.5f, 1.5f), NormalizedPoint(-0.5f, 1.5f))))
        assertEquals(1f, FeatureLogic.clampAdjustment(2f))
        assertEquals("50", FeatureLogic.adjustmentLabel(0.5f))
        assertEquals("100", FeatureLogic.adjustmentLabel(0.999f))
    }
    @Test fun signWatermarkAnnotate() {
        assertEquals(12, FeatureLogic.tileCentres(3, 4).size)
        assertEquals(WatermarkPosition.BOTTOM_RIGHT,
            FeatureLogic.watermarkPosition(NormalizedPoint(0.9f, 0.9f)))
        assertFalse(FeatureLogic.strokeKept(listOf(NormalizedPoint(0.5f, 0.5f))))
    }
    @Test fun eraseRestore() {
        assertTrue(FeatureLogic.eraseNeedsConfirm(0.41f))
        assertFalse(FeatureLogic.restoreChanged(FeatureLogic.restorePresets[1], 0.55f, 0.45f, 0.5f))
    }
    @Test fun id() {
        assertEquals(413 to 531, FeatureLogic.idPixels(FeatureLogic.idSizes[0], 300))
        assertTrue(FeatureLogic.headInBand(0.75f))
    }
    @Test fun formula() {
        assertTrue(FeatureLogic.formulaReady("(a+b)^2"))
        assertFalse(FeatureLogic.formulaReady("(a+b"))
        assertFalse(FeatureLogic.formulaReady("(a+b]"))
        assertTrue(FeatureLogic.formulaReady("[x + {y - z}]"))
    }
    @Test fun whiteboardSlides() {
        assertEquals("16:9", FeatureLogic.slideAspectLabel(1920f, 1080f))
        assertTrue(FeatureLogic.glareWarning(0.31f))
    }
    @Test fun books() {
        assertEquals(listOf(listOf(0), listOf(1, 2), listOf(3, 4)), FeatureLogic.spreads(5, true))
        assertEquals("Pages 2–3 of 5", FeatureLogic.spreadLabel(listOf(1, 2), 5))
    }
}
