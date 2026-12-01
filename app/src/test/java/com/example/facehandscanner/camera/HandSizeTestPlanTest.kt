package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class HandSizeTestPlanTest {
    @Test fun requestedCandidatesAreKeptForNormalImages() {
        assertEquals(listOf(640,480,320,256,224,192), HandSizeTestPlan.groups(480,640).map { it.first() })
    }
    @Test fun smallImagesAliasOnlyWhenEveryStageHasIdenticalDimensions() {
        assertEquals(listOf(listOf(640,480,320,256,224,192)), HandSizeTestPlan.groups(100,80))
        assertEquals(listOf(640,480,320), HandSizeTestPlan.groups(240,320).first())
    }
    @Test fun landscapeAndPortraitHaveSameAliases() {
        assertEquals(HandSizeTestPlan.groups(960,1280), HandSizeTestPlan.groups(1280,960))
    }
    @Test fun aspectRatioAndNoUpscaleMatchDetector() {
        for (edge in listOf(640,480,320,256,224,192)) {
            val (w,h) = HandSizeTestPlan.dimensions(783,1113,edge)
            assertEquals(edge,h)
            assertTrue(kotlin.math.abs(w-783.0/1113*h) <= .5)
        }
        assertEquals(80 to 100, HandSizeTestPlan.dimensions(80,100,640))
    }
    @Test fun reversedCounterbalancedRoundsKeepAllCandidatesOnce() {
        val edges = listOf<Int?>(640,480,320,256,224,192)
        for (offset in 0..5) {
            val first = HandSizeTestPlan.order(edges,offset,0)
            assertEquals(first.reversed(), HandSizeTestPlan.order(edges,offset,1))
            for (round in 0..2) {
                val ordered = HandSizeTestPlan.order(edges,offset,round)
                assertEquals(edges.size,ordered.size)
                assertEquals(edges.toSet(),ordered.toSet())
            }
        }
    }
}
