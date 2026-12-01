package com.example.facehandscanner.camera

/**
 * 2026-11-26 (user approved fix 1): live preview only. The live backlight result flickered between BACKLIT and READY
 * for about 2 s on the Release clip (build/clips-20261126), so the message switched with the countdown. After a
 * BACKLIT frame, READY counts as BACKLIT until [HOLD_MS] has passed with no new BACKLIT frame. The photo check is
 * not touched.
 */
internal class FaceLightLatch {
    companion object { const val HOLD_MS = 1500L }
    private var lastBacklitAt = Long.MIN_VALUE

    fun update(raw: FaceLightingStatus, nowMs: Long): FaceLightingStatus {
        if (raw == FaceLightingStatus.BACKLIT) { lastBacklitAt = nowMs; return raw }
        if (raw == FaceLightingStatus.READY && lastBacklitAt != Long.MIN_VALUE && nowMs - lastBacklitAt < HOLD_MS)
            return FaceLightingStatus.BACKLIT
        return raw
    }
    fun reset() { lastBacklitAt = Long.MIN_VALUE }
}
