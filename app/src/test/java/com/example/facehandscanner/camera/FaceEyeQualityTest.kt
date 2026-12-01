package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class FaceEyeQualityTest {
    private val frame=FacePixelRegion(0,0,512,512)
    private val face=FacePixelRegion(70,100,440,470)
    private fun eyes(angle: Double=0.0): FaceEyeRegions {
        val a=Math.toRadians(angle)
        return checkNotNull(FaceEyeRegions.create(FaceEyePoint(256f-(80*cos(a)).toFloat(),250f-(80*sin(a)).toFloat()),
            FaceEyePoint(256f+(80*cos(a)).toFloat(),250f+(80*sin(a)).toFloat()),face,frame))
    }
    private fun mask(e: FaceEyeRegions, first: Int=4, second: Int=5)=ByteArray(512*512) { i ->
        val x=i%512+.5f;val y=i/512+.5f
        when {
            e.contains(e.first,x,y,true)->first.toByte()
            e.contains(e.second,x,y,true)->second.toByte()
            y<210->17
            else->1
        }
    }
    private fun source(e: FaceEyeRegions, value: Int, firstOnly: Boolean=false)=object: FacePixelSource {
        override val width=512;override val height=512
        override fun rgb(x: Int,y: Int): Int {
            val eye=e.contains(e.first,x+.5f,y+.5f,false) ||
                (!firstOnly && e.contains(e.second,x+.5f,y+.5f,false))
            val v=if(eye) value else 140
            return (v shl 16) or (v shl 8) or v
        }
    }
    @Test fun foreheadHairIsAllowed() { val e=eyes();assertEquals(FaceEyeStatus.READY,FaceEyeQuality.visibility(mask(e),frame,e)) }
    @Test fun hairOnEitherEyeIsRejected() { val e=eyes()
        assertEquals(FaceEyeStatus.HAIR,FaceEyeQuality.visibility(mask(e,17,5),frame,e))
        assertEquals(FaceEyeStatus.HAIR,FaceEyeQuality.visibility(mask(e,4,17),frame,e)) }
    @Test fun clearLensesNeedIndependentOpenEyeEvidence() { val e=eyes(); val m=mask(e,6,6)
        assertEquals(FaceEyeStatus.UNCLEAR,FaceEyeQuality.visibility(m,frame,e))
        assertEquals(FaceEyeStatus.READY,FaceEyeQuality.visibility(m,frame,e,true)) }
    @Test fun independentOpenEyesCannotOverrideHair() { val e=eyes()
        assertEquals(FaceEyeStatus.HAIR,FaceEyeQuality.visibility(mask(e,17,6),frame,e,true)) }
    @Test fun independentOpenEyesCannotOverrideMissingEvidence() { val e=eyes()
        assertEquals(FaceEyeStatus.UNCLEAR,FaceEyeQuality.visibility(mask(e,1,1),frame,e,true)) }
    @Test fun missingEyeLabelsAreNotProofOfVisibility() { val e=eyes();assertEquals(FaceEyeStatus.UNCLEAR,FaceEyeQuality.visibility(mask(e,1,5),frame,e)) }
    @Test fun eyebrowLabelsAreNotCalledHair() { val e=eyes();assertEquals(FaceEyeStatus.UNCLEAR,FaceEyeQuality.visibility(mask(e,2,5),frame,e)) }
    @Test fun unknownMaskCannotPass() { val e=eyes();assertEquals(FaceEyeStatus.UNKNOWN,FaceEyeQuality.visibility(ByteArray(1),frame,e))
        val m=mask(e);m[0]=127;assertEquals(FaceEyeStatus.UNKNOWN,FaceEyeQuality.visibility(m,frame,e)) }
    @Test fun geometryFollowsRollInBothDirections() { for(a in listOf(-25.0,25.0)) { val e=eyes(a)
        assertEquals(FaceEyeStatus.READY,FaceEyeQuality.visibility(mask(e),frame,e))
        assertEquals(FaceEyeStatus.HAIR,FaceEyeQuality.visibility(mask(e,17,5),frame,e)) } }
    @Test fun invalidLandmarksFail() {
        assertNull(FaceEyeRegions.create(null,FaceEyePoint(200f,200f),face,frame))
        assertNull(FaceEyeRegions.create(FaceEyePoint(Float.NaN,200f),FaceEyePoint(300f,200f),face,frame))
        assertNull(FaceEyeRegions.create(FaceEyePoint(200f,200f),FaceEyePoint(200f,200f),face,frame))
        assertNull(FaceEyeRegions.create(FaceEyePoint(80f,110f),FaceEyePoint(400f,110f),face,FacePixelRegion(70,100,440,470))) }
    @Test fun oneEyeShadowBlocksEvenWithBrightFace() { val e=eyes();assertEquals(FaceEyeStatus.DARK,FaceEyeQuality.exposure(source(e,20,true),e,140f)) }
    @Test fun broadBrightGlareBlocks() { val e=eyes();assertEquals(FaceEyeStatus.GLARE,FaceEyeQuality.exposure(source(e,255,true),e,140f)) }
    @Test fun normalEyeExposurePasses() { val e=eyes();assertEquals(FaceEyeStatus.READY,FaceEyeQuality.exposure(source(e,90),e,140f)) }
    @Test fun darkPixelAloneIsNotHairClassification() { val e=eyes();assertEquals(FaceEyeStatus.READY,FaceEyeQuality.exposure(source(e,35),e,70f)) }
    @Test fun visibleEyesOnDarkerSkinPass() {
        // 2026-11-19 replay4: eye 28 / face 80 (beard 33628114) and eye 28 / face 68 (cap 31407392), eyes clearly visible.
        val e=eyes()
        assertEquals(FaceEyeStatus.READY,FaceEyeQuality.exposure(source(e,28,true),e,80f))
        assertEquals(FaceEyeStatus.READY,FaceEyeQuality.exposure(source(e,28,true),e,68f))
    }
    @Test fun eyeInDeepShadowRelativeToOwnFaceBlocks() {
        val e=eyes()
        assertEquals(FaceEyeStatus.DARK,FaceEyeQuality.exposure(source(e,20,true),e,80f))
        assertEquals(FaceEyeStatus.DARK,FaceEyeQuality.exposure(source(e,40,true),e,140f))
    }
    @Test fun badReferenceBrightnessBlocks() { val e=eyes();assertEquals(FaceEyeStatus.UNKNOWN,FaceEyeQuality.exposure(source(e,90),e,Float.NaN)) }
    @Test fun localizedReflectionCannotBeDilutedBySurroundingSkin() {
        val e=eyes()
        for(color in listOf(0xffffff,0xff80ff)) {
            val pixels=object: FacePixelSource {
                override val width=512; override val height=512
                override fun rgb(x:Int,y:Int):Int = if(hypot(x-e.first.x,y-e.first.y)<10f) color else 0x808080
            }
            assertEquals(FaceEyeStatus.GLARE,FaceEyeQuality.exposure(pixels,e,128f))
        }
    }
    @Test fun tinyCatchlightDoesNotRejectNormalEye() {
        val e=eyes()
        val pixels=object: FacePixelSource {
            override val width=512; override val height=512
            override fun rgb(x:Int,y:Int):Int = if(hypot(x-e.first.x,y-e.first.y)<2f) 0xffffff else 0x808080
        }
        assertEquals(FaceEyeStatus.READY,FaceEyeQuality.exposure(pixels,e,128f))
    }
    @Test fun offCenterCoatingReflectionBlocks() {
        val e=eyes()
        val pixels=object:FacePixelSource {
            override val width=512;override val height=512
            override fun rgb(x:Int,y:Int):Int = if(x in 190..208 && y in 240..260) 0xb48ac0 else 0x808080
        }
        assertEquals(FaceEyeStatus.GLARE,FaceEyeQuality.exposure(pixels,e,128f))
    }
    @Test fun softLocalShadowDoesNotClaimDarknessOrHair() {
        val e=eyes()
        assertEquals(FaceEyeStatus.READY,FaceEyeQuality.exposure(source(e,60,true),e,140f))
        assertEquals(FaceEyeStatus.READY,FaceEyeQuality.visibility(mask(e),frame,e))
    }
    @Test fun directDetailSignalExcludesGlassesFallbackAndHair() {
        val e=eyes();var direct=false
        assertEquals(FaceEyeStatus.READY,FaceEyeQuality.visibility(mask(e),frame,e,false,null) { direct=it });assertTrue(direct)
        direct=false
        assertEquals(FaceEyeStatus.READY,FaceEyeQuality.visibility(mask(e,6,6),frame,e,true,null) { direct=it });assertFalse(direct)
        direct=false
        assertEquals(FaceEyeStatus.HAIR,FaceEyeQuality.visibility(mask(e,17,5),frame,e,true,null) { direct=it });assertFalse(direct)
    }
    @Test fun glassesAtBothEyesNeedsParserGlassesOverEachEyeCore() {
        val e=eyes()
        fun both(m: ByteArray, open: Boolean=true): Boolean? { var r: Boolean?=null
            FaceEyeQuality.visibility(m,frame,e,open,null,onGlassesAtBothEyes={ r=it }); return r }
        assertEquals(true,both(mask(e,6,6)))
        assertEquals(false,both(mask(e,6,5)))
        assertEquals(false,both(mask(e)))
        assertNull(both(mask(e,17,6))) // early hair rejection never reports glasses
    }
    @Test fun glassesConfirmedByEitherSourceOnlyWithVisibleEyes() {
        val ready=FaceEyeStatus.READY
        assertTrue(FaceHatParsingRules.glassesConfirmed(.97f,false,false,ready))
        assertTrue(FaceHatParsingRules.glassesConfirmed(.29f,true,true,ready))   // device 406dc168
        assertFalse(FaceHatParsingRules.glassesConfirmed(.29f,true,false,ready))
        assertFalse(FaceHatParsingRules.glassesConfirmed(.29f,false,true,ready))
        assertFalse(FaceHatParsingRules.glassesConfirmed(.97f,true,true,FaceEyeStatus.UNCLEAR))
        assertFalse(FaceHatParsingRules.glassesConfirmed(Float.NaN,false,true,ready))
        assertFalse(FaceHatParsingRules.glassesConfirmed(.97f,true,true,null))
    }

    // 2026-11-24 D3-6 (log only): smooth bluish coating vs. a striped reflection of the same colour.
    @Test fun coatingTextureIsLoggedAndDoesNotChangeTheResult() {
        val e=eyes()
        fun coated(striped: Boolean)=object: FacePixelSource {
            override val width=512;override val height=512
            override fun rgb(x: Int,y: Int): Int {
                if(!e.contains(e.first,x+.5f,y+.5f,false)) return (140 shl 16) or (140 shl 8) or 140
                // Both shades count as coating (blue>=150, blue-green>=12, luma>=110); the stripes alternate per pixel.
                val lift=if(striped && x%2==0) 50 else 0
                return ((120+lift) shl 16) or ((130+lift) shl 8) or (170+lift)
            }
        }
        fun grad(striped: Boolean): Pair<FaceEyeStatus, Double> {
            val lines=mutableListOf<String>()
            val status=FaceEyeQuality.exposure(coated(striped),e,140f,checkNotNull(FacePoseCaptureTrace.create(true,1) { lines+=it }))
            val g=Regex("coatingGrad=([0-9.]+)").find(lines.first { it.contains("stage=eye_exposure") })!!.groupValues[1].toDouble()
            return status to g
        }
        val smooth=grad(false); val striped=grad(true)
        assertEquals(smooth.first,striped.first)
        assertTrue("smooth ${smooth.second} striped ${striped.second}", striped.second>smooth.second+5)
    }
}
