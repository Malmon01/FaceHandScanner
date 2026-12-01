package com.example.facehandscanner.camera

/** Only stores timestamps; never retains bitmaps or landmarks. */
internal class HandFocusPermission {
    private var imageAt = 0L
    private var needsHold = false
    private var notBefore = 0L

    fun begin(at: Long) { imageAt = at; needsHold = false; notBefore = 0L }
    fun afterFocus(now: Long) { reset(); notBefore = now }
    fun reset() { imageAt = 0L; needsHold = true }

    /** Returns true once per withdrawal so slow frames can accumulate a NEW hold. */
    fun expire(now: Long): Boolean {
        if (imageAt == 0L || HandLivePolicy.isFresh(imageAt, now)) return false
        reset()
        return true
    }

    fun acceptsImage(at: Long, now: Long): Boolean =
        at >= notBefore && HandLivePolicy.isFresh(at, now)

    fun observe(at: Long, eligible: Boolean, heldStill: Boolean, now: Long) {
        if (!eligible || !acceptsImage(at, now)) { reset(); return }
        if (!needsHold || heldStill) { imageAt = at; needsHold = false }
    }

    /** Acquisition permission, not a quality pass: require a new eligible
     * post-AF image, without the old timed hold. The caller checks raw OPEN,
     * single-hand, palm side and placement before calling this method.
     * The captured image must pass the independent full storage checks.
     */
    fun observePreparedFrame(at: Long, eligible: Boolean, now: Long) {
        if (!eligible || !acceptsImage(at, now)) { reset(); return }
        imageAt = at
        needsHold = false
    }

    fun canCapture(latestAt: Long, now: Long): Boolean =
        !needsHold && imageAt >= notBefore && imageAt == latestAt && HandLivePolicy.isFresh(imageAt, now)
}
