package com.example.facehandscanner.camera

import android.graphics.PointF

class HandAutoCaptureGate {

    // ค่าเริ่มต้นสำหรับทดสอบบนโทรศัพท์
    private val holdDurationMs = 800L
    private val maxFrameGapMs = 1000L
    private val movementRatio = 0.04f

    private var anchorPoints: List<PointF> = emptyList()
    private var candidateSide = HandSide.UNKNOWN
    private var candidateWidth = 0
    private var candidateHeight = 0
    private var candidateSince = 0L
    private var lastReceivedAt = 0L
    private var frameCount = 0

    fun update(
        frame: HandFrameResult,
        eligible: Boolean,
        now: Long
    ): Boolean {
        val points = frame.handPoints.singleOrNull()
        val side = frame.handSides.singleOrNull()

        if (
            !eligible ||
            frame.error ||
            frame.handCount != 1 ||
            points == null ||
            points.size != 21 ||
            side == null ||
            side == HandSide.UNKNOWN ||
            frame.imageWidth <= 0 ||
            frame.imageHeight <= 0 ||
            points.any { !it.x.isFinite() || !it.y.isFinite() }
        ) {

            android.util.Log.i(
                "HandAutoCapture",
                "ยังไม่เริ่มนับค้าง: eligible=$eligible, " +
                        "side=${frame.handSides}, pose=${frame.handPoses}, " +
                        "facing=${frame.handFacings}"
            )

            reset()
            return false
        }

        val allowedMovement =
            minOf(frame.imageWidth, frame.imageHeight) * movementRatio

        // ใช้ข้อมือและโคนนิ้วตรวจการเคลื่อนของมือ
        val moved = anchorPoints.size != 21 ||
                listOf(0, 5, 9, 13, 17).any { index ->
                    val anchor = anchorPoints.getOrNull(index)
                        ?: return@any true

                    val dx = points[index].x - anchor.x
                    val dy = points[index].y - anchor.y

                    dx * dx + dy * dy >
                            allowedMovement * allowedMovement
                }

        val restart =
            frameCount == 0 ||
                    side != candidateSide ||
                    frame.imageWidth != candidateWidth ||
                    frame.imageHeight != candidateHeight ||
                    now < lastReceivedAt ||
                    now - lastReceivedAt > maxFrameGapMs ||
                    moved

        if (restart) {
            android.util.Log.i(
                "HandAutoCapture",
                "เริ่มนับค้างใหม่: " +
                        "ขยับเกินเกณฑ์=$moved, " +
                        "ข้างเดิม=$candidateSide, ข้างใหม่=$side, " +
                        "ช่วงห่างผล=${now - lastReceivedAt} ms, " +
                        "จำนวนผลก่อนเริ่มใหม่=$frameCount"
            )

            anchorPoints = points.map { PointF(it.x, it.y) }
            candidateSide = side
            candidateWidth = frame.imageWidth
            candidateHeight = frame.imageHeight
            candidateSince = now
            frameCount = 1
        } else {
            frameCount++
        }

        lastReceivedAt = now

        return frameCount >= 3 &&
                now - candidateSince >= holdDurationMs
    }

    fun reset() {
        anchorPoints = emptyList()
        candidateSide = HandSide.UNKNOWN
        candidateWidth = 0
        candidateHeight = 0
        candidateSince = 0L
        lastReceivedAt = 0L
        frameCount = 0
    }
}