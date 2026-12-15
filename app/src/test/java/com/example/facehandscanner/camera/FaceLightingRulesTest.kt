package com.example.facehandscanner.camera
import org.junit.Assert.*
import org.junit.Test

/** Values are real JPEG measurements from build/face-light-20261119 (replay2.json, live2-logcat.txt). */
class FaceLightingRulesTest {
    private fun m(mean:Float=120f,median:Float=110f,dark:Float=.1f,bright:Float=0f,bg:Float?=180f,p10:Int=60,p90:Int=180)=
        FaceLightMeasurement(mean,bright,dark,median,bg,FaceLightStudy(p90,median.toInt(),dark,100,p10))
    private fun assess(x: FaceLightMeasurement) = FaceLightingRules.assess(x)

    @Test fun wellLitDarkerSkinPasses() {
        // beard_pexels_33628114 (was TOO_DARK), cap_pexels_31407392 (was TOO_DARK)
        assertEquals(FaceLightingStatus.READY,assess(m(mean=80f,median=66f,dark=.46f,bg=101f,p10=18,p90=161)))
        assertEquals(FaceLightingStatus.READY,assess(m(mean=68f,median=54f,dark=.54f,bg=104f,p10=3,p90=162)))
        // beard_pexels_10019539 and 8265216 (were BACKLIT): bright surround but a face with real contrast
        assertEquals(FaceLightingStatus.READY,assess(m(mean=81f,median=72f,dark=.45f,bg=197f,p10=16,p90=160)))
        assertEquals(FaceLightingStatus.READY,assess(m(mean=75f,median=69f,dark=.39f,bg=148f,p10=33,p90=127)))
    }

    @Test fun hazyBacklitFacesAreRejected() {
        // Live Redmi 9C: lamp behind head, weak backlight (both were saved before)
        assertEquals(FaceLightingStatus.BACKLIT,assess(m(mean=100f,median=96f,dark=.03f,bg=126f,p10=79,p90=124)))
        assertEquals(FaceLightingStatus.BACKLIT,assess(m(mean=97f,median=96f,dark=.01f,bg=131f,p10=75,p90=129)))
    }

    @Test fun underLightIsTooDark() {
        // Live: standing under the ceiling lamp, p90 107 (was saved)
        assertEquals(FaceLightingStatus.TOO_DARK,assess(m(mean=81f,median=78f,dark=.15f,bg=112f,p10=57,p90=107)))
        assertEquals(FaceLightingStatus.TOO_DARK,assess(m(p10=5,p90=109)))
        assertEquals(FaceLightingStatus.READY,assess(m(p10=5,p90=110,bg=null)))
    }

    @Test fun flatFaceOnDarkStudioBackgroundPasses() {
        // hijab_pexels_34870036: spread 59 but background 31 is darker than the face
        assertEquals(FaceLightingStatus.READY,assess(m(mean=98f,median=105f,bg=31f,p10=63,p90=122)))
        assertEquals(FaceLightingStatus.READY,assess(m(mean=98f,bg=null,p10=63,p90=122)))
    }

    @Test fun spreadBoundary() {
        assertEquals(FaceLightingStatus.BACKLIT,assess(m(mean=100f,bg=130f,p10=50,p90=119)))
        assertEquals(FaceLightingStatus.READY,assess(m(mean=100f,bg=130f,p10=50,p90=120)))
    }

    @Test fun darkRoomWithSlightlyBrighterSurroundIsTooDarkNotBacklit() {
        assertEquals(FaceLightingStatus.TOO_DARK,assess(m(mean=79.3f,median=76f,dark=.21f,bg=90.2f,p10=50,p90=116)))
        assertEquals(FaceLightingStatus.TOO_DARK,assess(m(mean=100f,bg=119.9f,p10=60,p90=120)))
        // 100 * 1.2f rounds just above 120 in float, so test a hair above the ratio.
        assertEquals(FaceLightingStatus.BACKLIT,assess(m(mean=100f,bg=120.01f,p10=60,p90=120)))
    }

    @Test fun normalLiveShotsPass() {
        assertEquals(FaceLightingStatus.READY,assess(m(mean=130f,median=133f,bg=142f,p10=69,p90=172)))
        assertEquals(FaceLightingStatus.READY,assess(m(mean=136f,median=140f,bg=164f,p10=73,p90=193)))
    }

    @Test fun overexposureBoundariesRemainStrict() {
        assertEquals(FaceLightingStatus.READY,assess(m(mean=210f,bright=.149f)))
        assertEquals(FaceLightingStatus.TOO_BRIGHT,assess(m(mean=210.01f)))
        assertEquals(FaceLightingStatus.TOO_BRIGHT,assess(m(bright=.15f)))
    }

    @Test fun malformedMeasurementsNeverAuthorizeCapture() {
        for(value in listOf(Float.NaN,Float.POSITIVE_INFINITY,Float.NEGATIVE_INFINITY,-.01f,256f)) {
            assertEquals(FaceLightingStatus.UNKNOWN,assess(m(mean=value)))
            assertEquals(FaceLightingStatus.UNKNOWN,assess(m(median=value)))
            assertEquals(FaceLightingStatus.UNKNOWN,assess(m(bg=value)))
        }
        for(value in listOf(Float.NaN,Float.POSITIVE_INFINITY,-.01f,1.01f)) {
            assertEquals(FaceLightingStatus.UNKNOWN,assess(m(dark=value)))
            assertEquals(FaceLightingStatus.UNKNOWN,assess(m(bright=value)))
        }
        assertEquals(FaceLightingStatus.UNKNOWN,assess(FaceLightMeasurement(120f,0f,.1f,110f,180f)))
        assertEquals(FaceLightingStatus.UNKNOWN,assess(m(p10=-1,p90=180)))
        assertEquals(FaceLightingStatus.UNKNOWN,assess(m(p10=200,p90=180)))
    }

    @Test fun evenlyLitBrightFaceOnLightWallPasses() {
        // Tecno 2026-11-23 15:03:09, eyes-closed shot against a white wall, wrongly BACKLIT before (spread 52).
        assertEquals(FaceLightingStatus.READY,assess(m(mean=145.4f,median=146f,dark=.0f,bg=174.0f,p10=120,p90=172)))
        // Tecno 14:52:48 and 14:50:57 (glasses session): spread 55 and 60, bright faces.
        assertEquals(FaceLightingStatus.READY,assess(m(mean=144.6f,median=145f,dark=.0f,bg=166.5f,p10=116,p90=171)))
        assertEquals(FaceLightingStatus.READY,assess(m(mean=136.2f,median=137f,dark=.0f,bg=152.9f,p10=101,p90=161)))
    }

    @Test fun backlitHighlightBoundary() {
        assertEquals(FaceLightingStatus.BACKLIT,assess(m(mean=120f,bg=150f,p10=80,p90=144)))
        assertEquals(FaceLightingStatus.READY,assess(m(mean=120f,bg=150f,p10=80,p90=145)))
    }
}
