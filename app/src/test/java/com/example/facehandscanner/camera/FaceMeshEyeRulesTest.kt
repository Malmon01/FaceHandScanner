package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FaceMeshEyeRulesTest {
    private fun points(n: Int, set: Map<Int, Pair<Float, Float>>) = Array(n) { set[it] ?: (.5f to .5f) }

    @Test fun eyeCentreIsIrisCentreInPixels() {
        // Corners are set too, to prove they are not used.
        val p = points(478, mapOf(33 to (.40f to .55f), 133 to (.46f to .55f), 468 to (.43f to .50f),
            362 to (.54f to .55f), 263 to (.60f to .55f), 473 to (.57f to .49f)))
        val (a, b) = checkNotNull(FaceMeshEyeRules.centres(p.size, { p[it].first }, { p[it].second }, 1200, 1600))
        assertEquals(516f, a.x, 1e-2f); assertEquals(800f, a.y, 1e-2f)
        assertEquals(684f, b.x, 1e-2f); assertEquals(784f, b.y, 1e-2f)
    }

    @Test fun realTecnoPhotoMatchesLoggedIris() {
        // bare_clear_glasses replay: logged mpIrisImgL=520.1,771.2 mpIrisImgR=679.1,762.3 on 1200x1600 (ML Kit 520.2,770.3 / 675.4,760.0).
        val p = points(478, mapOf(468 to (520.1f / 1200 to 771.2f / 1600), 473 to (679.1f / 1200 to 762.3f / 1600)))
        val (a, b) = checkNotNull(FaceMeshEyeRules.centres(p.size, { p[it].first }, { p[it].second }, 1200, 1600))
        assertEquals(520.1f, a.x, .1f); assertEquals(771.2f, a.y, .1f)
        assertEquals(679.1f, b.x, .1f); assertEquals(762.3f, b.y, .1f)
    }

    @Test fun missingOrBadPointsGiveNull() {
        assertNull(FaceMeshEyeRules.centres(468, { .5f }, { .5f }, 1200, 1600)) // 468 points = no iris
        assertNull(FaceMeshEyeRules.centres(478, { .5f }, { .5f }, 0, 1600))
        assertNull(FaceMeshEyeRules.centres(478, { if (it == 473) Float.NaN else .5f }, { .5f }, 1200, 1600))
    }
}
