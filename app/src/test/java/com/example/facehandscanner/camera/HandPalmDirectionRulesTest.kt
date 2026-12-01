package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class HandPalmDirectionRulesTest {
    private fun points(indexZ: Float, littleZ: Float, mirror: Boolean = false): List<HandPalmDirectionRules.Point> {
        val p = MutableList(21) { HandPalmDirectionRules.Point(0.5f,0.8f,0f) }
        p[5] = HandPalmDirectionRules.Point(if (mirror) 0.7f else 0.3f,0.4f,indexZ)
        p[17] = HandPalmDirectionRules.Point(if (mirror) 0.3f else 0.7f,0.4f,littleZ)
        return p
    }
    @Test fun fingersFartherFromCameraRequireTippingTowardIt() {
        assertEquals(HandPalmCorrection.FINGERS_TOWARD, HandPalmDirectionRules.measure(points(0.2f,0.2f),480,640))
        assertEquals(HandPalmCorrection.FINGERS_AWAY, HandPalmDirectionRules.measure(points(-0.2f,-0.2f),480,640))
    }
    @Test fun anatomicalCorrectionDoesNotReverseWithPreviewMirror() {
        for (mirror in listOf(false,true)) {
            assertEquals(HandPalmCorrection.THUMB_EDGE_TOWARD, HandPalmDirectionRules.measure(points(0.2f,-0.2f,mirror),480,640))
            assertEquals(HandPalmCorrection.LITTLE_EDGE_TOWARD, HandPalmDirectionRules.measure(points(-0.2f,0.2f,mirror),480,640))
        }
    }
    @Test fun missingOrFlatDepthCannotInventADirection() {
        assertNull(HandPalmDirectionRules.measure(emptyList(),480,640))
        assertNull(HandPalmDirectionRules.measure(points(0f,0f),480,640))
        assertNull(HandPalmDirectionRules.measure(points(Float.NaN,0f),480,640))
    }
}
