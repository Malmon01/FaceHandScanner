package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
import com.example.facehandscanner.camera.FaceOccShadowGeometry.Point
import com.example.facehandscanner.camera.FaceOccShadowGeometry.Alignment

internal class FaceOccCheekGeometryTest {
    private val five=listOf(Point(70.0,70.0),Point(130.0,70.0),Point(100.0,120.0),Point(85.0,150.0),Point(115.0,150.0))
    private fun ellipse(x: Double,y: Double,rx: Double,ry: Double,n: Int)=List(n) {
        val t=it*2*PI/n;Point(x+rx*cos(t),y+ry*sin(t))
    }
    private val outline=FaceOccCheekGeometry.Outline(ellipse(100.0,110.0,65.0,100.0,36),
        listOf(ellipse(70.0,70.0,15.0,6.0,16),ellipse(130.0,70.0,15.0,6.0,16)),
        listOf(Point(91.0,120.0),Point(100.0,125.0),Point(109.0,120.0)),
        listOf(Point(87.0,161.0),Point(100.0,165.0),Point(113.0,161.0)))
    private val a=Alignment(1.0,0.0,0.0)
    private fun windows()=FaceOccCheekGeometry.windows(five,outline,a)
    private fun measured(logits: FloatArray)=FaceOccShadowGeometry.measure(logits,a,windows(),256,256)
    private fun decision(raw: List<FaceOccShadowGeometry.Measurement>)=FaceOccRules.assess(raw.map { FaceOccRules.Region(it.name,it.samples,it.nonvisible) })
    private fun assessed(logits: FloatArray)=decision(FaceOccCheekGeometry.forGate(measured(logits),FaceOccRules.MIN_SAMPLES))

    @Test fun reportedNormalEdgeRegressionsAreLoggedButNoLongerRejectCleanFaces() {
        // Ratio-only reproductions of device clean-face rejections (edge 3–10%, middle/inner 0%).
        for((hidden,expected) in listOf(882 to FaceOccRules.State.OCCLUDED,196 to FaceOccRules.State.UNAVAILABLE)) {
            val raw=measured(FloatArray(65536) { 1f }).map {
                it.copy(samples=10000,nonvisible=if(it.name=="cheek_image_left_patch/edge") hidden else 0)
            }
            assertEquals(FaceOccRules.State.CLEAR,decision(FaceOccCheekGeometry.forGate(raw,64)).state)
            assertEquals(expected,FaceOccCheekGeometry.regionAssessment(raw.single { it.name.endsWith("left_patch/edge") }).state)
            assertEquals(FaceOccRules.State.CLEAR,FaceOccCheekGeometry.regionAssessment(raw.single { it.name.endsWith("left_patch/middle") }).state)
        }
    }
    @Test fun regionalReportingPreservesBoundariesAndMissingData() {
        fun result(n: Int,s: Int=10000)=FaceOccCheekGeometry.regionAssessment(
            FaceOccShadowGeometry.Measurement("cheek_image_left_patch/edge",s,n))
        assertEquals(FaceOccRules.State.CLEAR,result(100).state)
        assertEquals(FaceOccRules.State.UNAVAILABLE,result(101).state)
        assertEquals(FaceOccRules.State.UNAVAILABLE,result(499).state)
        assertEquals(FaceOccRules.State.OCCLUDED,result(500).state)
        assertEquals("invalid_or_insufficient_samples",result(0,0).reason)
        assertEquals("invalid_or_insufficient_samples",result(-1).reason)
    }
    @Test fun coversEdgeMissedByOldEllipseWithoutIncludingExteriorHairEarsOrChin() {
        val w=windows();val edge=w.single { it.name=="cheek_image_left_patch/edge" }
        assertTrue(edge.contains(40.0,120.0))
        val old=FaceOccShadowGeometry.patches(five,listOf(Point(65.0,120.0),Point(135.0,120.0)))
        assertFalse(old.single { it.name=="cheek_image_left_patch" }.contains(40.0,120.0))
        for(p in listOf(Point(30.0,120.0),Point(20.0,110.0),Point(100.0,40.0),Point(100.0,220.0)))
            assertTrue(w.filter { it.name.startsWith("cheek") }.none { it.contains(p.x,p.y) })
    }
    @Test fun normalFullCheekFingerEdgeAndHandUnderChinShareTheSameMaskPath() {
        val normal=FloatArray(65536) { 1f }
        val full=normal.copyOf();val finger=normal.copyOf();val below=normal.copyOf()
        val w=windows()
        for(y in 0..255) for(x in 0..255) {
            if(w.any { it.name.startsWith("cheek_image_left") && it.contains(x.toDouble(),y.toDouble()) }) full[y*256+x]=-1f
            if(x in 38..45 && y in 105..145) finger[y*256+x]=-1f
            if(x in 80..120 && y in 220..245) below[y*256+x]=-1f
        }
        assertEquals(FaceOccRules.State.CLEAR,assessed(normal).state)
        assertEquals(FaceOccRules.State.OCCLUDED,assessed(full).state)
        // Edge-only finger: no longer a FaceOcc rejection; the hand-proximity gate owns it.
        assertEquals(FaceOccRules.State.CLEAR,assessed(finger).state)
        assertEquals(FaceOccRules.State.CLEAR,assessed(below).state)
        val old=FaceOccShadowGeometry.measure(finger,a,FaceOccShadowGeometry.patches(five,listOf(Point(65.0,120.0),Point(135.0,120.0))),256,256)
        assertEquals(0,old.single { it.name=="cheek_image_left_patch" }.nonvisible)
    }
    @Test fun modelCallingFingerFaceStillCannotBeFixedByGeometry() {
        assertEquals(FaceOccRules.State.CLEAR,assessed(FloatArray(65536) { 1f }).state)
    }
    @Test fun usesWorstPartWithoutDilutionOrThresholdChange() {
        val raw=measured(FloatArray(65536) { 1f }).map {
            if(it.name.endsWith("/middle") && it.name.startsWith("cheek_image_left")) it.copy(samples=1000,nonvisible=50)
            else it.copy(samples=1000,nonvisible=0)
        }
        val merged=FaceOccCheekGeometry.forGate(raw,FaceOccRules.MIN_SAMPLES)
        assertEquals(50,merged.single { it.name=="cheek_image_left_patch" }.nonvisible)
        assertEquals(FaceOccRules.State.OCCLUDED,decision(merged).state)
        val incomplete=raw.map { if(it.name.endsWith("/inner")) it.copy(samples=63) else it }
        assertEquals(FaceOccRules.State.UNAVAILABLE,decision(FaceOccCheekGeometry.forGate(incomplete,64)).state)
    }
    @Test fun invalidStripCannotBeHiddenByWorstRatioSelection() {
        val raw=measured(FloatArray(65536) { 1f }).map {
            when(it.name) {
                "cheek_image_left_patch/middle" -> it.copy(samples=65537,nonvisible=0)
                "cheek_image_left_patch/inner" -> it.copy(samples=1000,nonvisible=1)
                else -> it
            }
        }
        assertEquals(FaceOccRules.State.UNAVAILABLE,decision(FaceOccCheekGeometry.forGate(raw,64)).state)
    }
    @Test fun missingMalformedOrMismatchedContourIsNotReplacedByAnEllipse() {
        assertThrows(IllegalArgumentException::class.java) { FaceOccCheekGeometry.windows(five,outline.copy(face=emptyList()),a) }
        assertThrows(IllegalArgumentException::class.java) { FaceOccCheekGeometry.windows(five,outline.copy(eyes=emptyList()),a) }
        assertThrows(IllegalArgumentException::class.java) { FaceOccCheekGeometry.windows(five,outline.copy(face=outline.face.map { Point(it.x+300,it.y) }),a) }
        val raw=measured(FloatArray(65536) { 1f })
        assertEquals(FaceOccRules.State.UNAVAILABLE,decision(FaceOccCheekGeometry.forGate(raw.dropLast(1),64)).state)
    }
    @Test fun transformAndCancellationPreserveReadOnlyMask() {
        val m=FloatArray(65536) { 1f };val copy=m.copyOf()
        val shifted=Alignment(.75,30.0,8.0)
        val w=FaceOccCheekGeometry.windows(five,outline,shifted)
        val r=FaceOccShadowGeometry.measure(m,shifted,w,256,256)
        assertTrue(r.all { it.samples>=64 && it.nonvisible==0 })
        assertTrue(m.contentEquals(copy))
        assertThrows(java.util.concurrent.CancellationException::class.java) {
            FaceOccShadowGeometry.measure(m,shifted,w,256,256) { throw java.util.concurrent.CancellationException() }
        }
    }
}
