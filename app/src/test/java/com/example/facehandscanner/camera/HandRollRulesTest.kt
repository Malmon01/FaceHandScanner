package com.example.facehandscanner.camera

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HandRollRulesTest {
    @Test fun fingersPointingUpHasZeroRoll() {
        assertEquals(0f, HandRollRules.rollDegrees(100f, 200f, 100f, 100f)!!, 0.001f)
    }

    @Test fun fingersPointingRightHasPositiveNinetyDegreeRoll() {
        assertEquals(90f, HandRollRules.rollDegrees(100f, 200f, 200f, 200f)!!, 0.001f)
    }

    @Test fun fingersPointingLeftHasNegativeNinetyDegreeRoll() {
        assertEquals(-90f, HandRollRules.rollDegrees(100f, 200f, 0f, 200f)!!, 0.001f)
    }

    @Test fun fingersPointingDownHasAbsoluteRollOfOneHundredEightyDegrees() {
        assertEquals(180f, abs(HandRollRules.rollDegrees(100f, 100f, 100f, 200f)!!), 0.001f)
    }

    @Test fun diagonalUpAndRightHasFortyFiveDegreeRoll() {
        assertEquals(45f, HandRollRules.rollDegrees(100f, 200f, 150f, 150f)!!, 0.001f)
    }

    @Test fun sameWristAndBasePointHasNoRoll() {
        assertNull(HandRollRules.rollDegrees(100f, 200f, 100f, 200f))
    }
}
