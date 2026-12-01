package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test
import com.google.mediapipe.tasks.components.containers.Landmark
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark

class HandNaturalFingerRulesTest {
    @Test fun fullClassifierConfirmsBorderlineJointButStillRejectsFoldedThumb() {
        val world=MutableList(21){Landmark.create(0f,0f,0f)}
        val image=MutableList(21){NormalizedLandmark.create(.5f,.9f,0f)}
        world[0]=Landmark.create(0f,-.08f,0f)
        world[2]=Landmark.create(-.06f,-.01f,0f)
        world[3]=Landmark.create(-.09f,.01f,0f)
        world[4]=Landmark.create(-.12f,.03f,0f)
        for((finger,base) in listOf(5,9,13,17).withIndex()) {
            val x=-.03f+finger*.02f
            for((joint,y) in listOf(0f,.04f,.07f,.10f).withIndex()) {
                world[base+joint]=Landmark.create(x,y,0f)
                image[base+joint]=NormalizedLandmark.create(.25f+finger*.20f,.60f-joint*.15f,0f)
            }
        }
        val radians=Math.toRadians(41.1)
        for(joint in 2..3) world[5+joint]=Landmark.create(
            (-.03+.03*(joint-1)*kotlin.math.sin(radians)).toFloat(),
            (.04+.03*(joint-1)*kotlin.math.cos(radians)).toFloat(),0f)
        assertEquals(HandPose.OPEN,HandPoseRules.classify(world,imagePoints=image,imageWidth=640,imageHeight=480))
        world[4]=world[2]
        assertEquals(HandPose.UNKNOWN,HandPoseRules.classify(world,imagePoints=image,imageWidth=640,imageHeight=480))
        world[4]=Landmark.create(-.12f,.03f,0f)
        world[6]=Landmark.create(-.03f,.01f,0f)
        for(joint in 2..3) world[5+joint]=Landmark.create(
            (-.03+.01*(joint-1)*kotlin.math.sin(radians)).toFloat(),
            (.01+.01*(joint-1)*kotlin.math.cos(radians)).toFloat(),0f)
        assertEquals("A bent/near-base world finger cannot be rescued by a straight projection",
            HandPose.UNKNOWN,HandPoseRules.classify(world,imagePoints=image,imageWidth=640,imageHeight=480))
    }

    private val pip=listOf(155.55273f,138.9097f,151.51193f,148.54442f)
    private val dip=listOf(152.4172f,174.6961f,175.40138f,162.04018f)
    @Test fun recordedBorderlineJointNeedsIndependentStraightImageEvidence() {
        assertTrue(HandNaturalFingerRules.confirms(pip,dip,listOf(.98,.97,.99,.96)))
        assertFalse(HandNaturalFingerRules.confirms(pip,dip,listOf(.98,.89,.99,.96)))
        assertFalse(HandNaturalFingerRules.confirms(pip,dip,listOf(.98,null,.99,.96)))
    }
    @Test fun bentMultipleBorderlineOrInvalidJointsCannotBeRescued() {
        for(value in listOf(134.99f,110f,Float.NaN,181f))
            assertFalse(HandNaturalFingerRules.confirms(pip.toMutableList().apply {this[1]=value},dip,List(4){.99}))
        assertFalse(HandNaturalFingerRules.confirms(listOf(138f,138f,150f,150f),dip,List(4){.99}))
        assertFalse(HandNaturalFingerRules.confirms(pip,listOf(124.9f,150f,150f,150f),List(4){.99}))
    }
    @Test fun geometryIsInvariantToScaleRotationAndMirror() {
        val points=(0..20).map {FingerImagePoint(it.toDouble(),it.toDouble())}.toMutableList()
        val ratios=HandNaturalFingerRules.extensionRatios(points)
        assertTrue(ratios.all {it!=null && kotlin.math.abs(it-1.0)<.000001})
        assertEquals(ratios,HandNaturalFingerRules.extensionRatios(points.map {FingerImagePoint(-it.y*2,it.x*2)}))
    }
    @Test fun foldedFingerAndDegenerateOrMissingGeometryDoNotLookStraight() {
        val points=MutableList(21){FingerImagePoint(0.0,0.0)}
        points[5]=FingerImagePoint(0.0,0.0);points[6]=FingerImagePoint(0.0,10.0)
        points[7]=FingerImagePoint(1.0,5.0);points[8]=FingerImagePoint(0.0,1.0)
        assertTrue(HandNaturalFingerRules.extensionRatios(points)[0]!!<.9)
        assertNull(HandNaturalFingerRules.extensionRatios(points)[1])
        assertTrue(HandNaturalFingerRules.extensionRatios(emptyList()).all {it==null})
    }
    @Test fun naturalFingerEvidenceNeverOverridesThumbOrSeparation() {
        val natural=HandNaturalFingerRules.confirms(pip,dip,List(4){.99})
        assertTrue(natural)
        assertEquals(HandPose.UNKNOWN,HandPoseRules.decidePose(natural,false,false,listOf(true,true,true)))
        assertEquals(HandPose.UNKNOWN,HandPoseRules.decidePose(natural,false,true,listOf(true,false,true)))
    }
}
