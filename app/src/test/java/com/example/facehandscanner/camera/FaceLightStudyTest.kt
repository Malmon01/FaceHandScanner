package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Test

class FaceLightStudyTest {
    @Test fun percentileAndUpperFaceValues() {
        val b = FaceLightStudy.Builder()
        for (v in 1..100) b.add(v, isUpper = v <= 40)
        val s = b.build()
        assertEquals(90, s.p90)
        assertEquals(20, s.upperMedian)
        assertEquals(40, s.upperCount)
        assertEquals(1f, s.upperDarkRatio, 0f)
    }

    @Test fun contrastAndGlare() {
        val b = FaceLightStudy.Builder()
        repeat(50) { b.add(100, false) }; repeat(50) { b.add(140, false) }
        repeat(9) { b.addBackground(120) }; b.addBackground(255)
        val s = b.build()
        assertEquals(100, s.p10)
        assertEquals(140, s.p90)
        assertEquals(20f, s.std, 0.001f)
        assertEquals(0.1f, s.backgroundGlareRatio, 0.0001f)
    }

    @Test fun emptyUpperFaceIsReportedNotGuessed() {
        val b = FaceLightStudy.Builder()
        b.add(200, isUpper = false)
        val s = b.build()
        assertEquals(-1, s.upperMedian)
        assertEquals(0, s.upperCount)
    }
}
