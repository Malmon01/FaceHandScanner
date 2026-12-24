package com.example.facehandscanner.camera

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HandScreenLightTest {
    @Test fun isOnForHandModeAndFrontCamera() {
        assertTrue(HandScreenLight.isOn(handMode = true, isFront = true, offForTest = false))
    }

    @Test fun isOffForFaceMode() {
        assertFalse(HandScreenLight.isOn(handMode = false, isFront = true, offForTest = false))
    }

    @Test fun isOffForBackCamera() {
        assertFalse(HandScreenLight.isOn(handMode = true, isFront = false, offForTest = false))
    }

    @Test fun isOffForTestSwitch() {
        assertFalse(HandScreenLight.isOn(handMode = true, isFront = true, offForTest = true))
    }
}
