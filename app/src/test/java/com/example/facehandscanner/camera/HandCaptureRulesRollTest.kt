package com.example.facehandscanner.camera

import android.graphics.PointF
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class HandCaptureRulesRollTest {
    private fun frame(
        degrees: Float,
        side: HandSide = HandSide.RIGHT,
        scale: Float = 1f
    ): HandFrameResult {
        val source = PalmCaptureFixture.points()
        val wrist = source[0]
        val sourceRoll = HandRollRules.rollDegrees(source)!!
        val radians = Math.toRadians((degrees - sourceRoll).toDouble())
        val c = cos(radians).toFloat()
        val s = sin(radians).toFloat()
        val points = source.map { point ->
            val x = point.x - wrist.x
            val y = point.y - wrist.y
            PointF().apply {
                this.x = wrist.x + c * x - s * y
                this.y = wrist.y + s * x + c * y
            }
        }.toMutableList()
        val direction = Math.toRadians(degrees.toDouble())
        points[9] = PointF().apply {
            x = wrist.x + 180f * kotlin.math.sin(direction).toFloat()
            y = wrist.y - 180f * kotlin.math.cos(direction).toFloat()
        }
        if (scale != 1f) {
            points.forEach { point ->
                point.x = wrist.x + (point.x - wrist.x) * scale
                point.y = wrist.y + (point.y - wrist.y) * scale
            }
        }
        return HandFrameResult(
            handCount = 1,
            handSides = listOf(side),
            handPoses = listOf(HandPose.OPEN),
            handFacings = listOf(HandFacing.PALM),
            handPoints = listOf(points),
            imageWidth = 640,
            imageHeight = 480,
            palmTiltDegrees = listOf(10f)
        )
    }

    @Test fun rollGateAcceptsUpwardHandsThroughThresholdAndRejectsLargerTurns() {
        for (degrees in listOf(0f, 30f, 45f)) {
            assertEquals(degrees.toString(), HandCaptureStatus.PASSED_HAND_CHECKS,
                HandCaptureRules.assess(frame(degrees)))
        }
        for (degrees in listOf(50f, 90f, 180f)) {
            assertEquals(degrees.toString(), HandCaptureStatus.HAND_ROTATED,
                HandCaptureRules.assess(frame(degrees)))
        }
    }

    @Test fun rollGatePrecedesUnknownSide() {
        assertEquals(HandCaptureStatus.HAND_ROTATED,
            HandCaptureRules.assess(frame(90f, HandSide.UNKNOWN)))
    }

    @Test fun rollGatePrecedesHandSizeForSmallRotatedHands() {
        assertEquals(HandCaptureStatus.HAND_ROTATED,
            HandCaptureRules.assess(frame(90f, scale = 0.5f)))
        assertEquals(HandCaptureStatus.HAND_TOO_SMALL,
            HandCaptureRules.assess(frame(0f, scale = 0.5f)))
    }

    @Test fun undefinedRollCannotAuthorizeCapture() {
        val points = PalmCaptureFixture.points().map { point ->
            PointF().apply { x = point.x; y = point.y }
        }.toMutableList()
        points[9] = PointF().apply { x = points[0].x; y = points[0].y }
        assertEquals(HandCaptureStatus.ERROR,
            HandCaptureRules.assess(frame(0f).copy(handPoints = listOf(points))))
    }
}
