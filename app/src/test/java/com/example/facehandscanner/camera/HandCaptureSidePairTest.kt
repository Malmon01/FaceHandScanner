package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class HandCaptureSidePairTest {
    @Test fun acceptsEachSideOnlyWithItsOwnShutterEvidence() {
        assertTrue(HandSideRules.matchesCapture(HandSide.LEFT,HandSide.LEFT))
        assertTrue(HandSideRules.matchesCapture(HandSide.RIGHT,HandSide.RIGHT))
        assertFalse(HandSideRules.matchesCapture(HandSide.LEFT,HandSide.RIGHT))
        assertFalse(HandSideRules.matchesCapture(HandSide.RIGHT,HandSide.LEFT))
    }
    @Test fun unknownOrMissingSideCannotAuthorizeSaving() {
        for(expected in HandSide.entries) {
            assertFalse(HandSideRules.matchesCapture(expected,HandSide.UNKNOWN))
            assertFalse(HandSideRules.matchesCapture(expected,null))
        }
        assertFalse(HandSideRules.matchesCapture(HandSide.UNKNOWN,HandSide.LEFT))
        assertFalse(HandSideRules.matchesCapture(HandSide.UNKNOWN,HandSide.RIGHT))
    }
}
