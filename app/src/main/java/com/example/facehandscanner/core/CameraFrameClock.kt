package com.example.facehandscanner.core

import java.util.concurrent.atomic.AtomicLong

/**
 * Frozen-preview check (2026-11-18). Frames are counted at the camera (Camera2 capture completed on the
 * preview stream), so slow image analysis on a low-end phone never looks like a frozen camera.
 *
 * Measured on Redmi 9C through CameraCore (build/camera-issues-20261117/frame-gaps-normal.json):
 * front 25 fps, largest gap 263 ms, first frame 2.4 s after bind; back 10 fps, largest gap 163 ms,
 * first frame 1.2 s after bind. The limits below are about 10x and 2.5x those values.
 */
object CameraStallRules {
    const val FRAME_GAP_MS = 3000L
    const val FIRST_FRAME_MS = 6000L
    const val TEXT = "กล้องไม่ส่งภาพ ลองสลับกล้อง หรือรีสตาร์ทเครื่อง"

    /**
     * [startedAtMs]: when the camera was (re)started and frames are expected; 0 when not watching
     * (paused, waiting for another app, taking a photo). [lastFrameAtMs]: last frame, 0 if none since start.
     */
    fun stalled(nowMs: Long, startedAtMs: Long, lastFrameAtMs: Long): Boolean = when {
        startedAtMs <= 0L -> false
        lastFrameAtMs < startedAtMs -> nowMs - startedAtMs > FIRST_FRAME_MS
        else -> nowMs - lastFrameAtMs > FRAME_GAP_MS
    }
}

/** Thread-safe frame clock shared by the camera callback thread and the screen's main-thread watchdog. */
class CameraFrameClock {
    private val lastFrame = AtomicLong(0L)
    @Volatile private var started = 0L

    fun onFrame(nowMs: Long) = lastFrame.set(nowMs)

    /** Start (or restart) expecting frames from [nowMs]. */
    fun start(nowMs: Long) { started = nowMs }

    /** Stop watching (paused, waiting, capturing). */
    fun stop() { started = 0L }

    val watching get() = started > 0L

    fun stalled(nowMs: Long) = CameraStallRules.stalled(nowMs, started, lastFrame.get())
}
