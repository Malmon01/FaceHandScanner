package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class FaceEyeClarityStudyTest {
    // Eye 200 px wide: corners (100,100)-(300,100), lid line at y = 80, iris radius 20 at (200,100).
    private val a = FaceEyePoint(100f, 100f); private val b = FaceEyePoint(300f, 100f)
    private val lid = (0 until 7).map { FaceEyePoint(130f + 23f * it, 80f) }
    private val c = FaceEyePoint(200f, 100f)
    private val contour = (0 until 4).map { val t = it * Math.PI / 2; FaceEyePoint((200 + 20 * cos(t)).toFloat(), (100 + 20 * sin(t)).toFloat()) }

    /** Skin 200 above the lid, 60 below; [blur] px linear ramp; optional bright catchlight dot in the iris. */
    private fun eye(blur: Int, catch: Boolean) = { x: Int, y: Int ->
        if (catch && hypot(x + .5 - 195, y + .5 - 95) <= 3) 250
        else if (blur == 0) (if (y < 80) 200 else 60)
        else (200 - 140 * ((y - 80 + blur / 2).coerceIn(0, blur)) / blur)
    }

    @Test fun crispLidScoresNearOne() {
        val m = checkNotNull(FaceEyeClarityStudy.measure(eye(0, true), 400, 200, a, b, lid, c, contour))
        assertEquals(200f, m.eyeWidth, 1e-3f); assertEquals(7, m.points)
        assertEquals(140f, m.lidEdge, 1e-3f); assertEquals(1f, m.lidSharp, 1e-3f)
        assertTrue(m.catchlight > 100)
    }

    @Test fun hazyLidScoresLowerAndLosesCatchlight() {
        val crisp = checkNotNull(FaceEyeClarityStudy.measure(eye(0, true), 400, 200, a, b, lid, c, contour))
        val hazy = checkNotNull(FaceEyeClarityStudy.measure(eye(30, false), 400, 200, a, b, lid, c, contour))
        assertTrue("lidSharp ${hazy.lidSharp}", hazy.lidSharp < crisp.lidSharp - .3f)
        assertTrue(hazy.catchlight < crisp.catchlight)
    }

    @Test fun tinyOrEmptyEyeIsNoMeasure() {
        assertNull(FaceEyeClarityStudy.measure(eye(0, true), 400, 200, a, FaceEyePoint(104f, 100f), lid, c, contour))
        assertNull(FaceEyeClarityStudy.measure(eye(0, true), 400, 200, a, b, emptyList(), c, contour))
    }
}
