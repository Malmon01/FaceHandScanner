package com.example.facehandscanner.camera

import kotlin.math.abs
import kotlin.math.hypot

// ความนิ่งที่ประเมินจาก snap หลายใบ ไม่ใช่การรับรองว่ามือนิ่งระหว่างภาพ
// ผลนี้อนุญาตให้เริ่มตรวจยืนยันเท่านั้น ไม่ใช่ผลอนุมัติให้บันทึก
class HandSnapCaptureGate {

    private data class Sample(
        val side: HandSide,
        val centerX: Float,
        val centerY: Float,
        val span: Float
    )

    private var previous: Sample? = null
    private var previousAt = 0L
    private var stableSince = 0L
    private var count = 0
    private var lastImageAt = 0L
    var progress: Float = 0f
        private set
    val isHolding: Boolean get() = count > 0

    fun reset() {
        previous = null
        previousAt = 0L
        stableSince = 0L
        count = 0
        lastImageAt = 0L
        progress = 0f
    }

    fun update(frame: HandFrameResult, eligible: Boolean, now: Long): Boolean {
        if (!HandLivePolicy.isFresh(frame.analysisStartedAtMs, now) ||
            !eligible || frame.error || frame.handCount != 1 ||
            frame.imageWidth <= 0 || frame.imageHeight <= 0
        ) {
            reset()
            return false
        }
        val side = frame.handSides.singleOrNull()
        val points = frame.handPoints.singleOrNull()
        if (side == null || side == HandSide.UNKNOWN || points == null ||
            points.size != 21 || points.any { !it.x.isFinite() || !it.y.isFinite() }
        ) {
            reset()
            return false
        }

        // An unchanged/out-of-order frame cannot advance the visible hold or authorize a shutter.
        if (frame.analysisStartedAtMs <= lastImageAt) return false
        lastImageAt = frame.analysisStartedAtMs

        val left = points.minOf { it.x } / frame.imageWidth
        val right = points.maxOf { it.x } / frame.imageWidth
        val top = points.minOf { it.y } / frame.imageHeight
        val bottom = points.maxOf { it.y } / frame.imageHeight
        val sample = Sample(
            side, (left + right) * 0.5f, (top + bottom) * 0.5f,
            maxOf(right - left, bottom - top)
        )
        val old = previous
        val gap = now - previousAt
        val moved = old == null || old.side != sample.side ||
                hypot(
                    (sample.centerX - old.centerX).toDouble(),
                    (sample.centerY - old.centerY).toDouble()
                ) > 0.06 || abs(sample.span - old.span) > 0.10f

        if (moved || gap !in 0L..5000L) {
            stableSince = now
            count = 1
        } else {
            count++
        }
        previous = sample
        previousAt = now
        progress = ((now - stableSince) / 800f).coerceIn(0f, 1f)
        return count >= 2 && now - stableSince >= 800L
    }
}
