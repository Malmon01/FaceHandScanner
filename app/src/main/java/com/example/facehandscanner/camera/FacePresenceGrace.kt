package com.example.facehandscanner.camera

/** Display/hold-pause grace only. A missing face NEVER becomes eligible for a shutter. */
internal class FacePresenceGrace {
    companion object { const val MAX_GAP_MS = 600L }
    private var seenAt: Long? = null
    fun reset() { seenAt = null }
    fun observe(count: Int?, fresh: Boolean, now: Long): Boolean {
        if (!fresh || count == null || count > 1 || count < 0) { reset(); return false }
        if (count == 1) { seenAt = now; return false }
        val seen = seenAt ?: return false
        return now >= seen && now-seen <= MAX_GAP_MS
    }
}
