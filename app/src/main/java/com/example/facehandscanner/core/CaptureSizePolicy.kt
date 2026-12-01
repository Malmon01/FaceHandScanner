package com.example.facehandscanner.core

/**
 * P'Off 2026-11-12: saved face / hand / palm files must be 720–1920 px (short side at least 720); the camera
 * photo is requested at 1920×1440 at most. Live test 2026-11-13 (Redmi 9C, 1600×1200): even with the face at the
 * guide's maximum, the tight face crop was only ~50% of the photo width (594–622 px), so asking the user to move
 * closer cannot reach 720 on most phones. Saved crops are therefore widened around the subject until each side
 * reaches 720 (more surrounding area, same subject pixels). Never upscale: that adds pixels, not detail.
 */
object CaptureSizePolicy {
    const val MIN_SAVED_SHORT_SIDE = 720
    const val MAX_SAVED_SIDE = 1920
    const val MAX_CAPTURE_SIDE = 1920
    /** 4:3 photo requested in both modes; most phone sensors are 4:3 (Redmi 9C: 4208×3120, 2592×1944). */
    const val CAPTURE_SHORT_SIDE = 1440

    enum class Verdict { OK, MOVE_CLOSER, CAMERA_TOO_SMALL, TOO_LARGE }

    fun check(cropWidth: Int, cropHeight: Int, photoWidth: Int, photoHeight: Int): Verdict = when {
        minOf(photoWidth, photoHeight) < MIN_SAVED_SHORT_SIDE -> Verdict.CAMERA_TOO_SMALL
        minOf(cropWidth, cropHeight) < MIN_SAVED_SHORT_SIDE -> Verdict.MOVE_CLOSER
        maxOf(cropWidth, cropHeight) > MAX_SAVED_SIDE -> Verdict.TOO_LARGE
        else -> Verdict.OK
    }

    /**
     * Widens [start, end) symmetrically to at least [MIN_SAVED_SHORT_SIDE], shifting it to stay inside [0, limit).
     * A span already that long is returned unchanged; a limit below the minimum yields the whole axis.
     */
    fun widenSpan(start: Int, end: Int, limit: Int): Pair<Int, Int> {
        require(limit > 0 && start in 0..end && end <= limit) { "span ($start,$end) outside 0..$limit" }
        val target = minOf(MIN_SAVED_SHORT_SIDE, limit)
        if (end - start >= target) return start to end
        val extra = target - (end - start)
        var newStart = start - extra / 2
        var newEnd = newStart + target
        if (newStart < 0) { newStart = 0; newEnd = target }
        if (newEnd > limit) { newEnd = limit; newStart = limit - target }
        return newStart to newEnd
    }

    /** Returns left, top, right, bottom widened so both sides reach 720 when the photo allows it. */
    fun widenCrop(left: Int, top: Int, right: Int, bottom: Int, photoWidth: Int, photoHeight: Int): IntArray {
        val (l, r) = widenSpan(left, right, photoWidth)
        val (t, b) = widenSpan(top, bottom, photoHeight)
        return intArrayOf(l, t, r, b)
    }
}
