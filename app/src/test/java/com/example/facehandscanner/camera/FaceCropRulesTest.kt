package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class FaceCropRulesTest {
    private val viewport=FacePixelRegion(0,0,900,1600)
    private val head=FacePixelRegion(250,300,650,850)
    private val face=FacePixelRegion(300,400,600,800)
    @Test fun createsOneFaceCropWithPaddingAroundWholeHead() {
        val plan=checkNotNull(FaceCropRules.plan(face,head,viewport))
        assertEquals(FacePixelRegion(210,245,690,916),plan.face)
        assertTrue(plan.face.left<head.left && plan.face.right>head.right)
        assertTrue(plan.face.top<head.top && plan.face.bottom>head.bottom)
    }
    @Test fun usesUnionSoFaceCheeksOutsideDetectedHeadAreStillPreserved() {
        val wider=face.copy(left=240,right=670)
        val plan=checkNotNull(FaceCropRules.plan(wider,head,viewport))
        assertTrue(plan.face.left<wider.left && plan.face.right>wider.right)
    }
    @Test fun paddingIsTrimmedAtTheFrameWhenTheHeadItselfFits() {
        assertEquals(FacePixelRegion(210,0,690,952),checkNotNull(FaceCropRules.plan(face,head.copy(top=0),viewport)).face)
        assertEquals(0,checkNotNull(FaceCropRules.plan(face,head.copy(left=0),viewport)).face.left)
        assertEquals(900,checkNotNull(FaceCropRules.plan(face,head.copy(right=900),viewport)).face.right)
        assertEquals(1600,checkNotNull(FaceCropRules.plan(face,head.copy(bottom=1600),viewport)).face.bottom)
    }
    @Test fun headOutsideTheVisibleFrameIsRejected() {
        assertNull(FaceCropRules.plan(face,head.copy(top=-1),viewport))
        assertNull(FaceCropRules.plan(face,head.copy(right=901),viewport))
    }
    @Test fun invalidAndOffscreenGeometryIsRejected() {
        assertNull(FaceCropRules.plan(face.copy(right=1000),head,viewport))
        assertNull(FaceCropRules.plan(face,head.copy(right=head.left),viewport))
    }
    @Test fun viewportCoordinatesRotateExactlyOnceForAllFourOrientations() {
        val r=FacePixelRegion(100,50,500,350)
        assertEquals(r,FaceCropRules.uprightRegion(r,640,480,0))
        assertEquals(FacePixelRegion(130,100,430,500),FaceCropRules.uprightRegion(r,640,480,90))
        assertEquals(FacePixelRegion(140,130,540,430),FaceCropRules.uprightRegion(r,640,480,180))
        assertEquals(FacePixelRegion(50,140,350,540),FaceCropRules.uprightRegion(r,640,480,270))
        assertThrows(IllegalStateException::class.java){FaceCropRules.uprightRegion(r,640,480,45)}
    }
}
