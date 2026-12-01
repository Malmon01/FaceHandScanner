package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class HandFingerSeparationTest {
    private fun fingers(spacing: Double): List<FingerImagePoint> {
        val points = MutableList(21) { FingerImagePoint(0.0,0.0) }
        points[0] = FingerImagePoint(0.0,0.0)
        listOf(5,9,13,17).forEachIndexed { i, base ->
            val x = (i-1.5)*100.0/3
            points[base] = FingerImagePoint(x,100.0)
            for (joint in 1..3) points[base+joint] = FingerImagePoint((i-1.5)*spacing,100.0+joint*50)
        }
        return points
    }
    @Test fun separatedParallelFingersDoNotRequireDivergingAxes() {
        assertTrue(HandFingerSeparation.gapRatios(fingers(35.0)).all { it != null && it >= .25 })
    }
    @Test fun closeParallelFingersStillFailGapRequirement() {
        assertTrue(HandFingerSeparation.gapRatios(fingers(15.0)).all { it != null && it < .25 })
    }
    @Test fun unequalFingerLengthsCannotCreateTransverseSpace() {
        val points=fingers(15.0).toMutableList()
        for(i in 9..12) points[i]=points[i].copy(y=points[i].y+20)
        assertTrue(HandFingerSeparation.gapRatios(points).all { it != null && it < .25 })
    }
    @Test fun ratiosSurviveMirrorRotationScaleAndTranslation() {
        val points=fingers(35.0)
        val expected=HandFingerSeparation.gapRatios(points)
        val transformed=points.map { FingerImagePoint(-it.y*3+17,it.x*3+29) }
        val mirrored=points.map { FingerImagePoint(-it.x+400,it.y) }
        for(actual in listOf(HandFingerSeparation.gapRatios(transformed),HandFingerSeparation.gapRatios(mirrored))) {
            for(i in 0..2) assertEquals(expected[i]!!,actual[i]!!,.000001)
        }
    }
    @Test fun centreLinesCrossingAtADipCannotPassFromTheirEndpointGaps() {
        val crossing=fingers(35.0).toMutableList().apply { this[7]=this[7].copy(x=15.0) }
        assertNull(HandFingerSeparation.gapRatios(crossing)[0])
    }
    @Test fun missingInvalidOrFoldedPointsNeverSupplyAValidGap() {
        assertTrue(HandFingerSeparation.gapRatios(emptyList()).all { it == null })
        val invalid=fingers(35.0).toMutableList().apply { this[8]=FingerImagePoint(Double.NaN,250.0) }
        assertTrue(HandFingerSeparation.gapRatios(invalid).all { it == null })
        val folded=fingers(35.0).toMutableList().apply { this[8]=this[6].copy(y=140.0) }
        assertNull(HandFingerSeparation.gapRatios(folded)[0])
    }
}
