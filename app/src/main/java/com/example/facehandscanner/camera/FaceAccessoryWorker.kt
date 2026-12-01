package com.example.facehandscanner.camera

import android.content.Context
import android.graphics.Rect
import android.os.SystemClock
import android.util.Log
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

/** Single in-flight check, no camera ImageProxy crosses the worker boundary. */
internal class FaceAccessoryWorker(context: Context) : AutoCloseable {
    private val applicationContext = context.applicationContext
    val classifier = FaceAccessoryClassifier(segmentContext=applicationContext) { path -> com.example.facehandscanner.core.ModelAssets.map(applicationContext.assets,path) }
    private val executor = Executors.newSingleThreadExecutor()
    private val tracker = FaceInspectionTracker()
    @Volatile private var prepared = false
    @Volatile private var failed = false
    @Volatile private var closed = false
    @Volatile private var enabled = true
    @Volatile private var latestFastReady = false

    init {
        executor.execute {
            val start = SystemClock.elapsedRealtime()
            if (!closed) {
                prepared = classifier.prepare()
                failed = !prepared
                Log.i("FaceAnalysisTiming", "event=accessory_prepare durationMs=${SystemClock.elapsedRealtime()-start} ready=$prepared")
            }
        }
    }

    fun setEnabled(value: Boolean) { enabled = value; latestFastReady = false; tracker.reset() }

    fun canCapture(): Boolean = !closed && enabled && !failed && latestFastReady &&
        tracker.current(SystemClock.elapsedRealtime()).status == FaceAccessoryStatus.CLEAR

    /** Called while the source camera frame is still open, on the ML callback executor. */
    fun observe(source: FacePixelSource?, face: Rect?, frame: FaceInspectionFrame?, mayInspect: Boolean): FaceAccessoryCheck {
        if (closed || !enabled) return FaceAccessoryCheck(FaceAccessoryStatus.PENDING)
        latestFastReady = mayInspect
        val now = SystemClock.elapsedRealtime()
        val result = tracker.observe(frame, now)
        if (failed) return FaceAccessoryCheck(FaceAccessoryStatus.UNAVAILABLE)
        if (!prepared || !mayInspect || source == null || face == null) return result
        val ticket = tracker.reserve(now) ?: return result
        try {
            val region = FacePixelSampling.headCrop(FacePixelRegion(face.left, face.top, face.right, face.bottom), source.width, source.height)
            if (region == null) {
                tracker.complete(ticket, FaceAccessoryCheck(FaceAccessoryStatus.INCOMPLETE), SystemClock.elapsedRealtime())
                return tracker.current(SystemClock.elapsedRealtime())
            }
            // Copy only the head search ROI. No full-frame bitmap or borrowed plane buffer.
            val snapshot = FaceRegionPixels.copy(source, region)
            val rectangle = Rect(face)
            executor.execute {
                try {
                    if (!closed && enabled) {
                        val start = SystemClock.elapsedRealtime()
                        val check = classifier.check(snapshot, rectangle)
                        if (check.status == FaceAccessoryStatus.UNAVAILABLE) failed = true
                        val accepted = tracker.complete(ticket, check, SystemClock.elapsedRealtime())
                        Log.i("FaceAnalysisTiming", "event=accessory_check durationMs=${SystemClock.elapsedRealtime()-start} accepted=$accepted status=${check.status}")
                    } else tracker.complete(ticket, FaceAccessoryCheck(FaceAccessoryStatus.PENDING), SystemClock.elapsedRealtime())
                } catch (error: Exception) {
                    tracker.complete(ticket, FaceAccessoryCheck(FaceAccessoryStatus.UNAVAILABLE), SystemClock.elapsedRealtime())
                    Log.w("FaceAccessories", "Background inspection failed", error)
                }
            }
        } catch (error: Exception) {
            tracker.complete(ticket, FaceAccessoryCheck(FaceAccessoryStatus.UNAVAILABLE), SystemClock.elapsedRealtime())
            if (error !is RejectedExecutionException) Log.w("FaceAccessories", "Cannot prepare inspection snapshot", error)
        }
        return tracker.current(SystemClock.elapsedRealtime())
    }

    @Synchronized override fun close() {
        if (closed) return
        closed = true; enabled = false; tracker.reset()
        // Closing ORT can wait for an in-flight JPEG call; never do that on the UI thread.
        executor.execute { classifier.close() }
        executor.shutdown()
    }
}
