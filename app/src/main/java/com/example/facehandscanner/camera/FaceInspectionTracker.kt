package com.example.facehandscanner.camera

import kotlin.math.abs

/** Only geometry/timestamps, never pixels. A slow check cannot borrow a new frame's age. */
internal data class FaceInspectionFrame(
    val at: Long, val width: Int, val height: Int, val trackingId: Int?,
    val centerX: Float, val centerY: Float, val faceWidth: Float, val faceHeight: Float,
    val yaw: Float, val pitch: Float, val roll: Float
)

internal class FaceInspectionTracker {
    companion object {
        // Separate evidence age for slow accessory inference. Fresh pose/light/sharpness
        // still use 800ms. Uninterrupted geometry is required and JPEG is checked again.
        const val MAX_SOURCE_AGE_MS = 5000L
        const val MAX_COMPLETED_AGE_MS = 1500L
    }
    data class Ticket(val id: Long, val generation: Long, val sourceAt: Long)
    private var generation = 0L
    private var nextId = 0L
    private var active: Ticket? = null
    private var anchor: FaceInspectionFrame? = null
    private var latest: FaceInspectionFrame? = null
    private var cached: FaceAccessoryCheck? = null
    private var sourceAt = 0L
    private var completedAt = 0L

    @Synchronized fun reset() {
        generation++; anchor = null; latest = null; cached = null
        // The old worker still owns its ticket until it exits; never create a queue.
    }

    @Synchronized fun observe(frame: FaceInspectionFrame?, now: Long): FaceAccessoryCheck {
        val previous = latest
        if (frame != null && previous != null && frame.at <= previous.at) return current(now)
        if (frame == null || !valid(frame) || !FaceCaptureRules.isFresh(frame.at, now)) {
            reset(); return FaceAccessoryCheck(FaceAccessoryStatus.PENDING)
        }
        val base = anchor
        if (base != null && (previous == null || frame.at - previous.at > FaceCaptureRules.MAX_RESULT_AGE_MS ||
                !sameHead(base, frame))) reset()
        latest = frame
        if (anchor == null) anchor = frame
        return current(now)
    }

    @Synchronized fun reserve(now: Long): Ticket? {
        val frame = latest ?: return null
        if (active != null || !FaceCaptureRules.isFresh(frame.at, now) || current(now).status != FaceAccessoryStatus.PENDING)
            return null
        anchor = frame
        return Ticket(++nextId, generation, frame.at).also { active = it }
    }

    @Synchronized fun complete(ticket: Ticket, result: FaceAccessoryCheck, now: Long): Boolean {
        if (active != ticket) return false
        active = null
        val frame = latest
        if (ticket.generation != generation || frame == null ||
            !FaceCaptureRules.isFresh(frame.at, now) || now < ticket.sourceAt) return false
        sourceAt = ticket.sourceAt; completedAt = now
        cached = if (now - sourceAt <= MAX_SOURCE_AGE_MS) result else FaceAccessoryCheck(FaceAccessoryStatus.SLOW)
        return true
    }

    @Synchronized fun current(now: Long): FaceAccessoryCheck {
        val frame = latest
        if (frame == null || !FaceCaptureRules.isFresh(frame.at, now)) return FaceAccessoryCheck(FaceAccessoryStatus.PENDING)
        val result = cached ?: return FaceAccessoryCheck(FaceAccessoryStatus.PENDING)
        // A slow result is displayed briefly but never authorizes capture.
        if (now < completedAt || now - completedAt > MAX_COMPLETED_AGE_MS ||
            (result.status != FaceAccessoryStatus.SLOW && now - sourceAt > MAX_SOURCE_AGE_MS)) {
            cached = null
            return FaceAccessoryCheck(FaceAccessoryStatus.PENDING)
        }
        return result
    }

    private fun valid(f: FaceInspectionFrame) =
        f.width > 0 && f.height > 0 && f.faceWidth > 0f && f.faceHeight > 0f &&
        listOf(f.centerX, f.centerY, f.faceWidth, f.faceHeight).all { it.isFinite() } &&
        FacePoseRules.assess(f.yaw, f.pitch, f.roll) == FacePoseRules.Status.READY

    private fun sameHead(a: FaceInspectionFrame, b: FaceInspectionFrame) =
        a.width == b.width && a.height == b.height && a.trackingId == b.trackingId &&
        abs(a.centerX - b.centerX) <= 0.035f && abs(a.centerY - b.centerY) <= 0.035f &&
        abs(a.faceWidth - b.faceWidth) <= a.faceWidth * 0.08f &&
        abs(a.faceHeight - b.faceHeight) <= a.faceHeight * 0.08f &&
        abs(a.yaw - b.yaw) <= 5f && abs(a.pitch - b.pitch) <= 5f && abs(a.roll - b.roll) <= 5f
}
