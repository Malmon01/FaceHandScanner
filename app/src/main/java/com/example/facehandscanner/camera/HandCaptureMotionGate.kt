package com.example.facehandscanner.camera

import kotlin.math.abs
import kotlin.math.hypot

/** Fresh, eligible post-AF observations. No image/Bitmap retained.
 * Movement is measured against the START of the hold so slow drift cannot pass.
 */
internal class HandCaptureMotionGate(private val requiredHoldMs: Long = HOLD_DURATION_MS) {
    companion object { const val HOLD_DURATION_MS = 1000L // 2026-12-03 H-A: shoot at "2" of the 1-2-3 count
    }
    private data class Sample(val side: HandSide, val width: Int, val height: Int,
        val points: List<Pair<Float,Float>>, val span: Float)
    private var anchor: Sample? = null
    private var holdStartedAt=0L
    private var previousAt=0L
    var progress=0f
        private set
    fun reset() { anchor=null; holdStartedAt=0L; previousAt=0L; progress=0f }
    fun update(frame: HandFrameResult, now: Long): Boolean {
        val at=frame.analysisStartedAtMs
        if (frame.error || frame.handCount!=1 || !HandLivePolicy.isFresh(at,now) ||
            frame.imageWidth<=0 || frame.imageHeight<=0 || frame.handPoses.singleOrNull()!=HandPose.OPEN ||
            frame.handFacings.singleOrNull()!=HandFacing.PALM || !HandPalmAngleRules.ready(frame.palmTiltDegrees.singleOrNull())) {
            reset(); return false
        }
        if (at<=previousAt) return false
        val points=frame.handPoints.singleOrNull()
        val side=frame.handSides.singleOrNull()
        if (points==null || points.size!=21 || side==null || side==HandSide.UNKNOWN ||
            points.any { !it.x.isFinite() || !it.y.isFinite() }) { reset(); return false }
        val old=anchor
        val sample=Sample(side, frame.imageWidth, frame.imageHeight,
            listOf(0,5,9,13,17).map { points[it].x/frame.imageWidth to points[it].y/frame.imageHeight },
            maxOf((points.maxOf{it.x}-points.minOf{it.x})/frame.imageWidth,
                (points.maxOf{it.y}-points.minOf{it.y})/frame.imageHeight))
        val stable=old!=null && old.side==side && old.width==frame.imageWidth && old.height==frame.imageHeight &&
            at-previousAt<=1500L &&
            abs(sample.span-old.span)<=0.10f && sample.points.indices.all { i ->
                hypot((sample.points[i].first-old.points[i].first).toDouble(),
                    (sample.points[i].second-old.points[i].second).toDouble())<=0.06
            }
        if (!stable) {
            anchor=sample;holdStartedAt=at;previousAt=at;progress=0f
            return false
        }
        // Burst/duplicate delivery cannot advance a hold. A detected movement above
        // already resets it, even if its observation arrived within this interval.
        if (at-previousAt<HandLivePolicy.MIN_SAMPLE_INTERVAL_MS) return false
        previousAt=at
        // Count image evidence time, not callback waiting/queue time.
        progress=((at-holdStartedAt).toFloat()/requiredHoldMs).coerceIn(0f,1f)
        return at-holdStartedAt>=requiredHoldMs
    }
}
