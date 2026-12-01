package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Test

class FaceBoxMappingTest {
    @Test fun previewMappingMatchesMedianMlkitFastBox() {
        // 100x100 MediaPipe box -> ML Kit FAST-sized box (~1.5x wider).
        val m = FaceBoxMapping.previewFromMesh(FaceBox(100f, 200f, 200f, 300f))
        assertEquals(75.9f, m.left, 1e-3f); assertEquals(185.7f, m.top, 1e-3f)
        assertEquals(225.8f, m.right, 1e-3f); assertEquals(306.7f, m.bottom, 1e-3f)
    }

    @Test fun photoMappingMatchesMedianMlkitAccurateBox() {
        // Live Tecno 2026-11-20 17:53:41: mpBox=424,630,790,1067 mlBox=418,582,803,1096.
        val m = FaceBoxMapping.photoFromMesh(FaceBox(424f, 630f, 790f, 1067f))
        assertEquals(418f, m.left, 6f); assertEquals(582f, m.top, 10f)
        assertEquals(803f, m.right, 6f); assertEquals(1096f, m.bottom, 15f)
    }

    @Test fun blazeMappingRaisesTopToMlkitSize() {
        // BlazeFace starts below the forehead; the mapping moves the top up by 0.22 of its height.
        val m = FaceBoxMapping.photoFromBlaze(FaceBox(100f, 200f, 200f, 300f))
        assertEquals(100.2f, m.left, 1e-3f); assertEquals(178f, m.top, 1e-3f)
        assertEquals(197.2f, m.right, 1e-3f); assertEquals(301.8f, m.bottom, 1e-3f)
    }
}
