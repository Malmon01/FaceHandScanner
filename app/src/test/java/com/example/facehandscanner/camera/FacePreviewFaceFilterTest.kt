package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Test

/** Real ML Kit FAST preview boxes from Tecno live logs, upright 480x640 frame (build/mediapipe-face-20261122). */
class FacePreviewFaceFilterTest {
    private fun box(l: Int, t: Int, r: Int, b: Int) = FaceBox(l.toFloat(), t.toFloat(), r.toFloat(), b.toFloat())
    private val user = box(135, 233, 341, 438)

    @Test fun wallPictureIsIgnored() {
        // 11-23 07:29:43 sourceFace=[Rect(133, 238 - 326, 431), Rect(398, 39 - 416, 57)]
        assertEquals(listOf(0), FacePreviewFaceFilter.keep(listOf(box(133, 238, 326, 431), box(398, 39, 416, 57)), 480, 640))
    }

    @Test fun boxOutsideTheFrameIsIgnored() {
        // 11-23 07:29:35 sourceFace=[Rect(135, 233 - 341, 438), Rect(1235, -15 - 1254, 3)]
        assertEquals(listOf(0), FacePreviewFaceFilter.keep(listOf(user, box(1235, -15, 1254, 3)), 480, 640))
    }

    @Test fun duplicateBoxOnTheSameFaceIsIgnored() {
        // 11-23 07:30:07 while blinking: sourceFace=[Rect(133, 251 - 438, 556), Rect(140, 326 - 441, 628)]
        assertEquals(listOf(0), FacePreviewFaceFilter.keep(listOf(box(133, 251, 438, 556), box(140, 326, 441, 628)), 480, 640))
    }

    @Test fun realSecondPersonIsStillCounted() {
        assertEquals(listOf(0, 1), FacePreviewFaceFilter.keep(listOf(user, box(360, 60, 460, 170)), 480, 640))
        // Second person small but at least 10% of the short side (48 px): kept.
        assertEquals(listOf(0, 1), FacePreviewFaceFilter.keep(listOf(user, box(400, 40, 450, 95)), 480, 640))
    }

    @Test fun keepsOriginalOrderAndHandlesEmptyOrBadInput() {
        assertEquals(listOf(1), FacePreviewFaceFilter.keep(listOf(box(398, 39, 416, 57), user), 480, 640))
        assertEquals(emptyList<Int>(), FacePreviewFaceFilter.keep(emptyList(), 480, 640))
        assertEquals(emptyList<Int>(), FacePreviewFaceFilter.keep(listOf(box(398, 39, 416, 57)), 480, 640))
        assertEquals(listOf(0, 1), FacePreviewFaceFilter.keep(listOf(user, box(1, 1, 2, 2)), 0, 0))
    }

    @Test fun partlyOutsideFaceAtTheEdgeIsKept() {
        // User moving out of frame: 60% inside is still a face (placement then says "clipped").
        assertEquals(listOf(0), FacePreviewFaceFilter.keep(listOf(box(-80, 200, 120, 400)), 480, 640))
    }
}
