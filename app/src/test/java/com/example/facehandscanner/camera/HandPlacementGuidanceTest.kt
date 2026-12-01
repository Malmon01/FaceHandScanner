package com.example.facehandscanner.camera

import android.graphics.PointF
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.*
import org.junit.Test

class HandPlacementGuidanceTest {
    private val guide = Rect(0f,0f,100f,100f)
    private fun hand(x: Float, y: Float) = listOf(List(21) { PointF().apply { this.x=x; this.y=y } })
    @Test fun mappedScreenDirectionPointsBackTowardCenter() {
        fun hint(x: Float, y: Float) = HandPlacementRules.guidance(HandPlacementStatus.OFF_CENTER,hand(x,y),guide)
        assertTrue(hint(80f,50f).contains("ทางซ้าย"))
        assertTrue(hint(20f,50f).contains("ทางขวา"))
        assertTrue(hint(50f,80f).contains("ขึ้น"))
        assertTrue(hint(50f,20f).contains("ลง"))
    }
    @Test fun doesNotReplaceOtherFailureReasonsOrInventMissingCoordinates() {
        for (status in HandPlacementStatus.values().filter { it != HandPlacementStatus.OFF_CENTER })
            assertEquals(status.message,HandPlacementRules.guidance(status,hand(80f,50f),guide))
        assertEquals(HandPlacementStatus.OFF_CENTER.message,
            HandPlacementRules.guidance(HandPlacementStatus.OFF_CENTER,null,guide))
    }
}
