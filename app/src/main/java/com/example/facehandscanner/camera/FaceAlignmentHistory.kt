package com.example.facehandscanner.camera

/** Geometry hysteresis must not disappear just because lighting/pose is temporarily blocked. */
internal class FaceAlignmentHistory {
    private var placedAt: Long? = null
    private var qualifiedAt: Long? = null
    private var identity: Int? = null

    fun reset() { placedAt = null; qualifiedAt = null; identity = null }
    fun track(id: Int?) {
        if (identity != null && identity != id) reset()
        identity = id
    }
    fun continuingPlacement(now: Long) = recent(placedAt,now)
    fun recentlyQualified(now: Long) = recent(qualifiedAt,now)
    fun record(geometryReady: Boolean, qualified: Boolean, fresh: Boolean, now: Long) {
        if (!fresh) { reset(); return }
        placedAt = if (geometryReady) now else null
        if (qualified) qualifiedAt = now
    }
    private fun recent(at: Long?, now: Long) = at != null && now >= at &&
        now-at <= FaceCaptureRules.MAX_RESULT_AGE_MS
}
