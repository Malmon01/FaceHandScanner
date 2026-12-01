package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class FaceHatParsingRulesTest {
    @Test fun confirmedWordingRequiresBothExistingPositiveThresholds() {
        val e=FaceAccessoryEvidence(.65f,0f,0f)
        assertTrue(FaceHatParsingRules.confirmsHeadCover(e,FaceHatParsingRules.assess(counts(hat=2000),100000)))
        assertFalse(FaceHatParsingRules.confirmsHeadCover(e,FaceHatParsingRules.assess(counts(hat=1999),100000)))
        assertFalse(FaceHatParsingRules.confirmsHeadCover(e.copy(hat=.649f),FaceAccessoryStatus.HAT))
        assertFalse(FaceHatParsingRules.confirmsHeadCover(e.copy(hat=Float.NaN),FaceAccessoryStatus.HAT))
        assertFalse(FaceHatParsingRules.confirmsHeadCover(e,FaceAccessoryStatus.UNAVAILABLE))
    }
    private fun counts(hat:Int=0,hair:Int=20000,skin:Int=30000)=IntArray(19).apply {
        this[18]=hat;this[17]=hair;this[1]=skin;this[0]=100000-hat-hair-skin
    }
    @Test fun clearHairAndSkinCanCorroborateNoHatWithoutChangingScalarThresholds() {
        assertEquals(FaceAccessoryStatus.CLEAR,FaceHatParsingRules.assess(counts(),100000))
        assertEquals(FaceAccessoryStatus.CLEAR,FaceHatParsingRules.assess(counts(hat=500),100000))
        assertEquals(.5f,FaceAccessoryRules.CLEAR_MAX,0f)
        assertEquals(.65f,FaceAccessoryRules.PRESENT_MIN,0f)
    }
    @Test fun smallHatAreasAndMissingSkinStayUncertain() {
        for(c in listOf(counts(hat=501),counts(hat=1999),counts(skin=4999)))
            assertEquals(FaceAccessoryStatus.UNCERTAIN,FaceHatParsingRules.assess(c,100000))
        assertEquals(FaceAccessoryStatus.HAT,FaceHatParsingRules.assess(counts(hat=2000),100000))
    }
    @Test fun eyeOnlyParseKeepsSmallHeadCoverRegionsUncertain() {
        for(hat in listOf(0,500))
            assertEquals(FaceAccessoryStatus.CLEAR,FaceHatParsingRules.incidental(counts(hat=hat),100000))
        for(hat in listOf(501,1190,1999))
            assertEquals(FaceAccessoryStatus.UNCERTAIN,FaceHatParsingRules.incidental(counts(hat=hat),100000))
        assertEquals(FaceAccessoryStatus.HAT,FaceHatParsingRules.incidental(counts(hat=2000),100000))
        assertEquals(FaceAccessoryStatus.UNCERTAIN,FaceHatParsingRules.incidental(counts(hat=501,skin=4999),100000))
        assertEquals(FaceAccessoryStatus.UNAVAILABLE,FaceHatParsingRules.incidental(IntArray(18),100000))
        // A hat review still uses the strict assessment unchanged.
        assertEquals(FaceAccessoryStatus.UNCERTAIN,FaceHatParsingRules.assess(counts(hat=501),100000))
    }
    @Test fun glassesMaskUsesTheSameStretchedPortraitGridAsEyeVisibility() {
        val size=FaceHatParsingInput.SIZE
        val labels=ByteArray(size*size).apply { this[100*size+200]=FaceGlassesMask.LABEL.toByte() }
        val mask=FaceGlassesMask(FacePixelRegion(1000,2000,2024,3024),labels) // 2 source px per grid cell
        assertTrue(mask.contains(1000+200*2+1.0,2000+100*2+1.0))
        assertFalse(mask.contains(1000+201*2+1.0,2000+100*2+1.0))
        assertFalse(mask.contains(999.0,2000.0));assertFalse(mask.contains(3025.0,2000.0))
        assertFalse(FaceGlassesMask(FacePixelRegion(0,0,0,10),labels).contains(0.0,0.0))
    }
    @Test fun glassesMarginCoversUnlabelledFrameEdgeButNotTheWholeCheek() {
        val size=FaceHatParsingInput.SIZE
        val labels=ByteArray(size*size).apply { this[100*size+200]=FaceGlassesMask.LABEL.toByte();this[0]=FaceGlassesMask.LABEL.toByte() }
        val mask=FaceGlassesMask(FacePixelRegion(1000,2000,2024,3024),labels)
        val m=FaceGlassesMask.CHEEK_MARGIN
        assertTrue(mask.contains(1000+200*2+1.0,2000+(100+m)*2+1.0,m))
        assertTrue(mask.contains(1000+(200-m)*2+1.0,2000+(100-m)*2+1.0,m))
        assertFalse(mask.contains(1000+200*2+1.0,2000+(100+m+1)*2+1.0,m))
        assertFalse(mask.contains(1000+200*2+1.0,2000+(100+m)*2+1.0)) // exact lookup unchanged
        assertTrue(mask.contains(1000+1.0,2000+1.0,m)) // grid edge clamps, no out-of-range read
        assertFalse(mask.contains(999.0,2000.0,m))
        assertFalse(mask.contains(1000+1.0,2000+1.0,-1))
    }
    @Test fun hatLayoutReportsWhereHatCellsSitAndWhatTheyTouch() {
        val size=20
        val labels=ByteArray(size*size).apply {
            for(x in 0 until size) this[0*size+x]=18          // cap band on row 0
            for(x in 0 until size) this[1*size+x]=17          // hair right below
            this[10*size+5]=18                                // stray cell at the eye line
            this[10*size+6]=1
        }
        val l=checkNotNull(FaceHatParsingRules.hatLayout(labels,size,10.0))
        assertEquals(21,l.pixels)
        assertEquals(0.0,l.top,1e-9); assertEquals(11/20.0,l.bottom,1e-9)
        assertEquals(0.0,l.left,1e-9); assertEquals(1.0,l.right,1e-9)
        assertEquals(20/21.0,l.upperQuarter,1e-9)
        assertEquals(1/21.0,checkNotNull(l.belowEyeLine),1e-9)
        assertEquals(20/21.0,l.hairAdjacent,1e-9)
        assertEquals(1/21.0,l.skinAdjacent,1e-9)
        assertNull(FaceHatParsingRules.hatLayout(ByteArray(size*size),size,10.0))
        assertNull(FaceHatParsingRules.hatLayout(ByteArray(3),size,null))
        assertNull(FaceHatParsingRules.hatLayout(labels,size,null)?.belowEyeLine)
    }
    private fun layout(px:Int,top:Double,below:Double?,hair:Double,skin:Double)=
        FaceHatParsingRules.HatLayout(px,0.0,top,1.0,.4,.1,hair,skin,below,1.0)
    @Test fun backdropAboveTheHeadIsNotAHatButLoggedHeadCoversStay() {
        // Device 19:39:57 (clear glasses, no hat): 6.4% hat cells, the backdrop above the head.
        val glasses=counts(hat=6355,hair=17951,skin=13573)
        val backdrop=layout(16660,0.0,0.0,.0217,0.0)
        assertTrue(FaceHatParsingRules.backdropBand(backdrop))
        assertEquals(FaceAccessoryStatus.HAT,FaceHatParsingRules.incidental(glasses,100000))
        assertEquals(FaceAccessoryStatus.CLEAR,FaceHatParsingRules.incidental(glasses,100000,backdrop))
        assertEquals(6355,glasses[18]) // caller's counts untouched
        // A hat review (scalar head unsure) still uses the strict assessment.
        assertEquals(FaceAccessoryStatus.HAT,FaceHatParsingRules.assess(glasses,100000))
        // Device 17:17-17:27 hoods/towels: skin contact or below the eye line keeps HAT.
        for(cover in listOf(layout(103488,0.0,.52,.018,.0054),layout(63724,0.0,.29,.022,.0051),
                layout(78383,0.0,.44,.023,.0068),layout(29797,0.0,.05,0.0,.036))) {
            assertFalse(FaceHatParsingRules.backdropBand(cover))
            assertEquals(FaceAccessoryStatus.HAT,FaceHatParsingRules.incidental(glasses,100000,cover))
        }
        // Not at the crop top, hair-attached, or eye line unknown: unchanged.
        for(other in listOf(layout(1389,.096,0.0,.17,0.0),layout(16660,0.0,0.0,.05,0.0),layout(16660,0.0,null,.02,0.0),null))
            assertFalse(FaceHatParsingRules.backdropBand(other))
        // Too little facial skin is still uncertain once the backdrop is removed.
        assertEquals(FaceAccessoryStatus.UNCERTAIN,FaceHatParsingRules.incidental(counts(hat=6355,skin=4000),100000,backdrop))
    }
    @Test fun lackOfVisibleHairIsNotAHeadCoverRejection() {
        for(hair in listOf(0,4999,5000)) {
            assertEquals(FaceAccessoryStatus.CLEAR,FaceHatParsingRules.assess(counts(hair=hair),100000))
            assertEquals(FaceAccessoryStatus.HAT,FaceHatParsingRules.assess(counts(hat=2000,hair=hair),100000))
            assertEquals(FaceAccessoryStatus.UNCERTAIN,FaceHatParsingRules.assess(counts(hat=501,hair=hair),100000))
        }
    }
    @Test fun malformedSegmentationCannotClearARejectedHat() {
        for(c in listOf(IntArray(18),counts().apply { this[0]-- },counts().apply { this[0]=-1 }))
            assertEquals(FaceAccessoryStatus.UNAVAILABLE,FaceHatParsingRules.assess(c,100000))
        assertEquals(FaceAccessoryStatus.UNAVAILABLE,FaceHatParsingRules.assess(counts(),0))
        val e=FaceAccessoryEvidence(.99f,.01f,.01f)
        assertEquals(FaceAccessoryStatus.UNAVAILABLE,FaceHatParsingRules.combine(e,FaceAccessoryStatus.UNAVAILABLE))
        assertEquals(FaceAccessoryStatus.UNCERTAIN,FaceHatParsingRules.combine(e,FaceAccessoryStatus.UNCERTAIN))
    }
    @Test fun hairCorroborationCannotBypassMaskSunglassesOrInvalidScores() {
        assertEquals(FaceAccessoryStatus.MASK,FaceHatParsingRules.combine(FaceAccessoryEvidence(.99f,0f,.99f),FaceAccessoryStatus.CLEAR))
        assertEquals(FaceAccessoryStatus.SUNGLASSES,FaceHatParsingRules.combine(FaceAccessoryEvidence(.99f,.99f,0f),FaceAccessoryStatus.CLEAR))
        assertEquals(FaceAccessoryStatus.UNCERTAIN,FaceHatParsingRules.combine(FaceAccessoryEvidence(.99f,.55f,0f),FaceAccessoryStatus.CLEAR))
        assertEquals(FaceAccessoryStatus.UNAVAILABLE,FaceHatParsingRules.combine(FaceAccessoryEvidence(Float.NaN,0f,0f),FaceAccessoryStatus.CLEAR))
        assertEquals(FaceAccessoryStatus.CLEAR,FaceHatParsingRules.combine(FaceAccessoryEvidence(.99f,.01f,.01f),FaceAccessoryStatus.CLEAR))
        assertEquals(FaceAccessoryStatus.HAT,FaceHatParsingRules.combine(FaceAccessoryEvidence(.99f,.01f,.01f),FaceAccessoryStatus.HAT))
    }
    @Test fun parsingInputIsRgbImageNetNormalizedOnce() {
        val image=object:FacePixelSource {
            override val width=2
            override val height=2
            override fun rgb(x:Int,y:Int)=0xFF8040
        }
        val a=FaceHatParsingInput.tensor(image,FacePixelRegion(0,0,2,2))
        assertEquals(3*512*512,a.size)
        assertEquals((1f-.485f)/.229f,a[0],.00001f)
        assertEquals((128f/255-.456f)/.224f,a[512*512],.00001f)
        assertEquals((64f/255-.406f)/.225f,a[2*512*512],.00001f)
    }
    @Test fun initiallyClearHeadsCannotHideSpatialUncertaintyOrFailure() {
        val evidence=FaceAccessoryEvidence(.01f,.01f,.01f)
        assertEquals(FaceAccessoryStatus.CLEAR,FaceAccessoryRules.assess(evidence))
        assertEquals(FaceAccessoryStatus.UNCERTAIN,FaceHatParsingRules.combine(evidence,FaceAccessoryStatus.UNCERTAIN))
        assertEquals(FaceAccessoryStatus.UNAVAILABLE,FaceHatParsingRules.combine(evidence,FaceAccessoryStatus.UNAVAILABLE))
        assertEquals(FaceAccessoryStatus.HAT,FaceHatParsingRules.combine(evidence,FaceAccessoryStatus.HAT))
    }
}
