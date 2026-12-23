package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class HandCaptureFailureExplanationTest {
    @Test fun angleFailureNamesRejectedImageAndOwnMeasuredValue() {
        val v=HandCaptureVerification(HandFrameResult(1,palmTiltDegrees=listOf(31.5f)),HandCaptureStatus.PALM_TILTED)
        val text=HandCaptureFailureExplanation.describe(v,"JPEG ภาพมือ")
        assertTrue(text.startsWith("JPEG ภาพมือ:")); assertTrue(text.contains("31.5")); assertTrue(text.contains("30"))
    }
    @Test fun rotatedHandExplanationIncludesMeasuredRollAndHelpIsSpecific() {
        val points = PalmCaptureFixture.points().map { point ->
            android.graphics.PointF().apply { x = point.x; y = point.y }
        }
        val wrist = points[0]
        val sourceRoll = HandRollRules.rollDegrees(points)!!
        val radians = Math.toRadians(60.0 - sourceRoll)
        val rotated = points.map { point ->
            val x = point.x - wrist.x
            val y = point.y - wrist.y
            android.graphics.PointF().apply {
                this.x = wrist.x + (kotlin.math.cos(radians) * x - kotlin.math.sin(radians) * y).toFloat()
                this.y = wrist.y + (kotlin.math.sin(radians) * x + kotlin.math.cos(radians) * y).toFloat()
            }
        }
        val verification = HandCaptureVerification(
            HandFrameResult(1, handPoints = listOf(rotated)), HandCaptureStatus.HAND_ROTATED
        )
        val text = HandCaptureFailureExplanation.describe(verification, "JPEG ภาพมือ")
        assertTrue(text.startsWith("JPEG ภาพมือ:"))
        assertTrue(text.contains("60°"))
        assertTrue(HandCaptureHelp.forReason(text).contains("ข้อมืออยู่ด้านล่าง"))
    }
    @Test fun uncertainEdgesAreExplainedAsMeasurementsNotConfirmedBlur() {
        val v=HandCaptureVerification(HandFrameResult(1),HandCaptureStatus.QUALITY_UNCERTAIN,
            qualityDetail="วิธี=edge_recovery_v1 | นิ้วผ่าน=2, นิ้วรายละเอียดต่ำ=0 | วัดได้=4/4")
        val text=HandCaptureFailureExplanation.describe(v,"ภาพถ่ายจริง")
        assertTrue(text.contains("2 จาก 4")); assertFalse(text.contains("ภาพเบลอ"))
        val help = HandCaptureHelp.forReason(text)
        assertTrue(help.contains("พื้นหลัง"))
        assertTrue(help.contains("ค้างนิ่ง"))
    }
    @Test fun uncertainSingleClearFingerSuggestsTurningPalmTowardLight() {
        val v=HandCaptureVerification(HandFrameResult(1),HandCaptureStatus.QUALITY_UNCERTAIN,
            qualityDetail="วิธี=edge_recovery_v1 | นิ้วผ่าน=1, นิ้วรายละเอียดต่ำ=0 | วัดได้=4/4")
        val text=HandCaptureFailureExplanation.describe(v,"ภาพถ่ายจริง")
        assertTrue(text.startsWith("ภาพถ่ายจริง: หันฝ่ามือเข้าหาแสง"))
        assertTrue(text.contains("1 จาก 4 นิ้ว"))
    }
    @Test fun palmDetailFailureIsNotConfusedWithAngleFailure() {
        val v=HandCaptureVerification(HandFrameResult(1),HandCaptureStatus.IMAGE_UNCLEAR,
            qualityDetail="รายละเอียดฝ่ามือไม่พอ variance=1.0")
        assertTrue(HandCaptureFailureExplanation.describe(v,"ภาพถ่ายจริง").contains("รายละเอียดลายฝ่ามือ"))
    }
    @Test fun brightPalmWithoutDetailIsNotToldToAddLight() {
        val v=HandCaptureVerification(HandFrameResult(1),HandCaptureStatus.IMAGE_UNCLEAR,
            qualityDetail="รายละเอียดฝ่ามือไม่พอ variance=1.0")
        val limit=HandCaptureFailureExplanation.BRIGHT_PALM_MEDIAN
        val bright=HandCaptureFailureExplanation.describe(v,"ภาพถ่ายจริง",limit)
        assertEquals("ภาพถ่ายจริง: " + HandCaptureStatus.PALM_TOO_BRIGHT.message,bright)
        assertTrue(HandCaptureHelp.forReason(bright).startsWith("เลี่ยงแสง"))
        assertTrue(HandCaptureFailureExplanation.describe(v,"ภาพถ่ายจริง",limit-1).contains("เพิ่มแสง"))
        val notOpen=HandCaptureVerification(HandFrameResult(1),HandCaptureStatus.NOT_OPEN)
        assertEquals(HandCaptureFailureExplanation.describe(notOpen,"ภาพถ่ายจริง"),HandCaptureFailureExplanation.describe(notOpen,"ภาพถ่ายจริง",limit))
    }
    @Test fun addingEvidenceDoesNotModifyDecisionAndCopyKeepsEvidence() {
        val v=HandCaptureVerification(HandFrameResult(1),HandCaptureStatus.QUALITY_UNCERTAIN,
            checkStage="image_quality",qualityDetail="evidence")
        val request=v.copy(requestId=42)
        assertEquals(v.status,request.status); assertEquals("image_quality",request.checkStage)
        assertEquals("evidence",request.qualityDetail)
    }
}
