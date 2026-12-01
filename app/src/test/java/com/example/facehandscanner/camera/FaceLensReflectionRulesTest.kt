package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Values from build/eye-band-20261124/replay.json and labels in build/ruleb-set-20261124/manifest.txt. */
class FaceLensReflectionRulesTest {
    private fun lens(band: Float) = FaceLensReflection(100, 100, 5, 120, 0f, 0f, 0f, 0f, band, 0f)

    @Test fun reflectionOverTheEyeOnGlassesRejects() {
        // D07 (fail, saved before): band 3.31; C09 3.29; C10 2.99. Glasses scores well above 0.65.
        assertTrue(FaceLensReflectionRules.rejects(lens(3.31f), lens(0f), .99f))
        assertTrue(FaceLensReflectionRules.rejects(lens(0f), lens(2.99f), .9f))
    }

    @Test fun reflectionAboveTheEyePasses() {
        // C13 (user: pass, reflection above the eye) 2.81, C14 1.73.
        assertFalse(FaceLensReflectionRules.rejects(lens(2.81f), lens(1.73f), .99f))
    }

    @Test fun withoutConfidentGlassesNeverRejects() {
        // hijab_wm_aswan: band 9.83 but no glasses; low or missing glasses score must not reject.
        assertFalse(FaceLensReflectionRules.rejects(lens(9.83f), lens(0f), .00004f))
        assertFalse(FaceLensReflectionRules.rejects(lens(9.83f), lens(0f), .64f))
        assertFalse(FaceLensReflectionRules.rejects(lens(9.83f), lens(0f), null))
        assertFalse(FaceLensReflectionRules.rejects(null, null, .99f))
        assertNull(FaceLensReflectionRules.bandBlob(null, null))
    }

    @Test fun thresholdsAreInclusive() {
        assertTrue(FaceLensReflectionRules.rejects(lens(2.9f), null, .65f))
        assertEquals(2.9f, FaceLensReflectionRules.bandBlob(lens(1f), lens(2.9f))!!, 1e-6f)
    }

    // 2026-11-25 option A: large glare on the lens that touches the eye band (build/lens-tune-20261125.json).
    private fun lens(band: Float, bright: Float) = FaceLensReflection(100, 100, 5, 120, bright, 0f, 0f, 0f, band, 0f)

    @Test fun largeGlareTouchingTheEyeBandRejects() {
        // D08 band 2.45 bright 7.08 glasses .93; live 13:51:38 band 3.15 bright 10.94 glasses .44;
        // 13:51:49 2.85/6.63/.53; 14:02:11 2.49/9.19/.61; 14:02:22 0.30/4.96/.99; 14:02:31 2.60/11.47/.89.
        assertEquals("bright", FaceLensReflectionRules.reason(lens(2.45f, 7.08f), lens(0f, 1f), .93f))
        assertEquals("bright", FaceLensReflectionRules.reason(lens(3.15f, 10.94f), null, .44f))
        assertEquals("bright", FaceLensReflectionRules.reason(lens(0f, 2f), lens(2.85f, 6.63f), .53f))
        assertEquals("bright", FaceLensReflectionRules.reason(lens(2.49f, 9.19f), null, .61f))
        assertEquals("bright", FaceLensReflectionRules.reason(lens(.30f, 4.96f), null, .99f))
        assertEquals("bright", FaceLensReflectionRules.reason(lens(2.60f, 11.47f), null, .89f))
        assertEquals("band", FaceLensReflectionRules.reason(lens(3.31f, 9.55f), null, .93f))
        // Live CameraX 14:37 shots: glare lowered the glasses score (.37, .16).
        assertEquals("bright", FaceLensReflectionRules.reason(lens(1.68f, 8.18f), null, .37f))
        assertEquals("bright", FaceLensReflectionRules.reason(lens(3.48f, 12.20f), null, .16f))
    }

    @Test fun glareOffTheEyeOrSmallOrWithoutGlassesPasses() {
        // C13 (pass, reflection above the eye) 2.81/4.50; C14 1.73/3.54; glare not touching the band; no glasses.
        assertNull(FaceLensReflectionRules.reason(lens(2.81f, 4.50f), lens(1.73f, 3.54f), .97f))
        assertNull(FaceLensReflectionRules.reason(lens(.19f, 9f), null, .99f))
        assertNull(FaceLensReflectionRules.reason(lens(2f, 9f), null, .09f))
        // No-glasses replay faces with glare and band (beard/cap pexels): glasses .0124 at most.
        assertNull(FaceLensReflectionRules.reason(lens(3.62f, 5.14f), null, .0124f))
        assertNull(FaceLensReflectionRules.reason(lens(4.57f, 5.79f), null, .00147f))
        assertNull(FaceLensReflectionRules.reason(lens(9.83f, 9f), null, .00004f))
    }

    @Test fun brightThresholdsAreInclusive() {
        assertEquals("bright", FaceLensReflectionRules.reason(lens(.2f, 4.7f), null, .10f))
        assertNull(FaceLensReflectionRules.reason(lens(.2f, 4.69f), null, .10f))
        assertNull(FaceLensReflectionRules.reason(lens(.2f, 4.7f), null, .0999f))
        assertEquals(7.08f, FaceLensReflectionRules.bright(lens(0f, 1f), lens(0f, 7.08f))!!, 1e-6f)
    }
}
