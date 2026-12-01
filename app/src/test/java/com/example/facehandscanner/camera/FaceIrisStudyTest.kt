package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class FaceIrisStudyTest {
    private val c = FaceEyePoint(50f, 50f)
    private val contour = (0 until 4).map { val a = it * Math.PI / 2; FaceEyePoint((50 + 10 * cos(a)).toFloat(), (50 + 10 * sin(a)).toFloat()) }

    /** Dark iris (radius 10) on white sclera; [haze] lifts the iris and lowers the sclera like a veiling glare. */
    private fun eye(haze: Int) = { x: Int, y: Int -> if (hypot(x + .5 - 50, y + .5 - 50) <= 10) 40 + haze else 220 - haze / 2 }

    @Test fun clearEyeHasHighContrastAndSharpEdge() {
        val m = checkNotNull(FaceIrisStudy.measure(eye(0), 100, 100, c, contour))
        assertEquals(10f, m.radius, 1e-3f)
        assertEquals(40f, m.irisMean, 1e-3f); assertEquals(220f, m.scleraMean, 1e-3f); assertEquals(180f, m.contrast, 1e-3f)
        assertTrue(m.edge > 100f)
        assertEquals(40, m.irisP10); assertEquals(40, m.irisP90)
    }

    @Test fun hazeLowersContrastAndEdge() {
        val clear = checkNotNull(FaceIrisStudy.measure(eye(0), 100, 100, c, contour))
        val hazy = checkNotNull(FaceIrisStudy.measure(eye(100), 100, 100, c, contour))
        assertTrue(hazy.contrast < clear.contrast - 100); assertTrue(hazy.edge < clear.edge)
    }

    @Test fun tooSmallOrOutsideGivesNull() {
        assertNull(FaceIrisStudy.measure(eye(0), 100, 100, c, contour.map { FaceEyePoint(50.5f, 50f) }))
        assertNull(FaceIrisStudy.measure(eye(0), 100, 100, FaceEyePoint(500f, 500f), contour.map { FaceEyePoint(it.x + 450, it.y + 450) }))
        assertNull(FaceIrisStudy.measure(eye(0), 100, 100, c, emptyList()))
    }
}
