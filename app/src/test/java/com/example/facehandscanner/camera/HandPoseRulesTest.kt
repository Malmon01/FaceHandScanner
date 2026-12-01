package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

/** Recorded measurements from the supplied 2026-10-22 pair Log; no Android clock/model required. */
class HandPoseRulesTest {
    @Test fun spreadAt184114PassesDespiteTheLegacyIndexMiddleAngle() {
        // Log: legacy=[false,true,true], all fingers STRAIGHT, thumbOpen=true.
        val pairs = HandPoseRules.imageSeparatedPairs(
            listOf(0.360213418652722,0.3107513296347497,0.569987794669187),
            listOf(0.3828819f,0.30181128f,0.7131378f))
        assertEquals(listOf(true,true,true),pairs)
        assertEquals(HandPose.OPEN,HandPoseRules.decidePose(true,false,true,pairs))
    }

    @Test fun closeAt184204FailsItsNarrowPairEvenWithAnOpenThumb() {
        // Measured narrow index/middle gap; open thumb is a guard-isolation counterfactual.
        val pairs = HandPoseRules.imageSeparatedPairs(
            listOf(0.24795782510335615,0.2921998661134537,0.2944778537713162),
            listOf(0.35696477f,0.3024997f,0.4590678f))
        assertEquals(listOf(false,false,false),pairs)
        assertEquals(HandPose.UNKNOWN,HandPoseRules.decidePose(true,false,true,pairs))
    }

    @Test fun missingImageGapAt184221NeverFallsBackToLegacyOpen() {
        // Log: legacy all true and pose=OPEN, but the image pair is missing.
        val pairs = HandPoseRules.imageSeparatedPairs(
            listOf(null,0.4917125336488564,0.7024391258455939),
            listOf(0.9115348f,0.5093555f,0.7484887f))
        assertFalse(pairs[0])
        assertEquals(HandPose.UNKNOWN,HandPoseRules.decidePose(true,false,true,pairs))
    }

    @Test fun foldedThumbAt184217StillRejectsWhenAllImagePairsPass() {
        // Log: thumb angle 105.99185, thumbOpen=false, fingers STRAIGHT.
        val pairs = HandPoseRules.imageSeparatedPairs(
            listOf(0.6287940140648177,0.4391481018986356,0.7205379518652487),
            listOf(0.72273165f,0.4212756f,0.7398935f))
        assertTrue(pairs.all { it })
        assertEquals(HandPose.UNKNOWN,HandPoseRules.decidePose(true,false,false,pairs))
    }

    @Test fun bentOrUncertainFingerCannotBeRescuedBySeparation() {
        // Log 18:42:36: one BENT finger; 18:42:59 also includes UNKNOWN.
        assertEquals(HandPose.UNKNOWN,HandPoseRules.decidePose(false,false,true,listOf(true,true,true)))
    }

    @Test fun closedFistAt184301RemainsClosed() {
        assertEquals(HandPose.CLOSED,HandPoseRules.decidePose(false,true,true,listOf(false,false,false)))
    }

    @Test fun latestClosedPreviewAndActualStillMeasurementsCannotOpen() {
        // Same clip/Log: preview 18:54:00; actual stills 18:54:02 and 18:54:10.
        val samples = listOf(
            listOf(0.2556745420,0.2742228161,0.2799175397) to listOf(0.39492473f,0.29000556f,0.46802616f),
            listOf(0.2817431401,0.2853097723,0.2784759640) to listOf(0.33824238f,0.3443278f,0.4338848f),
            listOf(0.2623546357,0.2771241189,0.2560440583) to listOf(0.32840714f,0.34650013f,0.4187354f))
        for ((image,world) in samples) {
            val pairs = HandPoseRules.imageSeparatedPairs(image,world)
            assertEquals(listOf(false,false,false),pairs)
            assertEquals(HandPose.UNKNOWN,HandPoseRules.decidePose(true,false,true,pairs))
        }
    }

    @Test fun latestSpreadWithNarrowestObservedMiddlePairStillPasses() {
        val pairs = HandPoseRules.imageSeparatedPairs(
            listOf(0.5488999304,0.3289434008,0.5955570913),
            listOf(0.6177799f,0.2762509f,0.68395156f))
        assertEquals(HandPose.OPEN,HandPoseRules.decidePose(true,false,true,pairs))
    }

    @Test fun invalidMissingOrShortInputsCannotOpen() {
        for (image in listOf(emptyList<Double?>(),listOf(null,null,null),listOf(Double.NaN,0.5,0.5))) {
            val pairs=HandPoseRules.imageSeparatedPairs(image,listOf(0.8f,0.8f,0.8f))
            assertEquals(HandPose.UNKNOWN,HandPoseRules.decidePose(true,false,true,pairs))
        }
        assertEquals(HandPose.UNKNOWN,HandPoseRules.decidePose(true,false,true,emptyList()))
        assertEquals(listOf(false,false,false),HandPoseRules.imageSeparatedPairs(listOf(0.5,0.5,0.5),emptyList()))
    }

    @Test fun imageBoundaryIsSeparateFromTheUnchangedWorldGuard() {
        assertEquals(listOf(true,false,false),HandPoseRules.imageSeparatedPairs(
            listOf(0.30,0.2999,0.5),listOf(0.25f,0.8f,0.2499f)))
    }
}
