package com.example.facehandscanner.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Rect
import android.os.SystemClock
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker

/** MediaPipe result for one preview frame. [sourceAtMs] is that camera frame's analysis time. */
internal data class FaceMeshPreviewSnapshot(val sourceAtMs: Long, val faces: Int, val pose: FaceMeshPose?, val failed: Boolean,
    /** Step F3c-1: landmark box of the single face, upright frame pixels (null unless exactly one face). */
    val box: FaceBox? = null,
    /** Step F3c-3: landmark boxes of every face found (up to 2), upright frame pixels. */
    val boxes: List<FaceBox> = emptyList())

/**
 * Preview MediaPipe Face Landmarker (VIDEO mode). History:
 * - F3a (2026-11-23, log only): ran on its own thread beside ML Kit FAST; Tecno 66 ms median, ~8 runs/s, preview smooth.
 * - F3b first try: used the latest result from that thread. Results arrived out of step with ML Kit frames, so some
 *   frames had no pose, the 2 s hold restarted and the user could not capture (build/preview-pose-20261123).
 * - F3b now: [detect] runs synchronously on the analyzer thread for the SAME frame ML Kit judged, so every published
 *   frame carries its own MediaPipe pose. The camera preview itself stays smooth; analysis runs at MediaPipe's pace.
 * Logs (tag FaceMeshShadow): `preview_mesh` per frame in test builds, `preview_mesh_summary` once a second everywhere.
 */
internal class FaceMeshPreviewShadow(private val context: Context) : AutoCloseable {
    private var landmarker: FaceLandmarker? = null
    private var lastTimestampMs = 0L
    private var closed = false
    /** Set when the model cannot load: the preview then keeps using ML Kit's pose. */
    @Volatile var unavailable = false; private set
    private var windowStart = SystemClock.elapsedRealtime()
    private val runMs = mutableListOf<Long>()
    private val convertMs = mutableListOf<Long>()

    private fun load(): FaceLandmarker {
        landmarker?.let { return it }
        val bytes = com.example.facehandscanner.core.ModelAssets.map(context.assets, FaceMeshShadow.ASSET)
        check(com.example.facehandscanner.core.ModelAssets.sha256(bytes) == FaceMeshShadow.SHA256) { "Face landmarker checksum mismatch" }
        val options = FaceLandmarker.FaceLandmarkerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetBuffer(bytes).setDelegate(Delegate.CPU).build())
            .setRunningMode(RunningMode.VIDEO)
            .setNumFaces(2)
            .setOutputFaceBlendshapes(true)
            .setOutputFacialTransformationMatrixes(true)
            .build()
        return synchronized(MediaPipeLifecycle.lock) { FaceLandmarker.createFromOptions(context.applicationContext, options) }
            .also { landmarker = it }
    }

    /**
     * Runs on the analyzer callback thread while [image] is still open; returns this frame's result, or null when the
     * model is unavailable or closed. [mlkit] boxes and angles are only logged for comparison.
     */
    @Synchronized
    fun detect(image: com.example.facehandscanner.core.CameraFrame, rotation: Int, frame: Long, sourceAtMs: Long, mlkit: List<Rect>, mlkitYaw: Float?, mlkitPitch: Float?, mlkitRoll: Float?): FaceMeshPreviewSnapshot? {
        if (closed || unavailable) return null
        val convertStarted = SystemClock.elapsedRealtime()
        var upright: Bitmap? = null
        var snapshot: FaceMeshPreviewSnapshot
        val line = try {
            val raw = image.toBitmap()
            upright = if (rotation == 0) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height,
                Matrix().apply { postRotate(rotation.toFloat()) }, false).also { if (it !== raw) raw.recycle() }
            convertMs += SystemClock.elapsedRealtime() - convertStarted
            val model = try { load() } catch (error: Throwable) { unavailable = true; throw error }
            val started = SystemClock.elapsedRealtime()
            val ts = maxOf(started, lastTimestampMs + 1).also { lastTimestampMs = it }
            val result = model.detectForVideo(BitmapImageBuilder(upright).build(), ts)
            val ms = SystemClock.elapsedRealtime() - started
            runMs += ms
            val w = upright.width; val h = upright.height
            val faces = result.faceLandmarks()
            val pose = if (faces.size == 1) result.facialTransformationMatrixes().orElse(null)?.firstOrNull()?.let(FaceMeshPoseRules::fromMatrix) else null
            val all = faces.map { lm -> FaceBox(lm.minOf { it.x() } * w, lm.minOf { it.y() } * h, lm.maxOf { it.x() } * w, lm.maxOf { it.y() } * h) }
            snapshot = FaceMeshPreviewSnapshot(sourceAtMs, faces.size, pose, failed = false, box = all.singleOrNull(), boxes = all)
            if (com.example.facehandscanner.BuildConfig.DEBUG) {
                val sb = StringBuilder("stage=preview_mesh frame=$frame ms=$ms size=${w}x$h mpFaces=${faces.size} mlkitFaces=${mlkit.size}")
                faces.firstOrNull()?.let { lm ->
                    sb.append(" mpBox=${(lm.minOf { it.x() } * w).toInt()},${(lm.minOf { it.y() } * h).toInt()},${(lm.maxOf { it.x() } * w).toInt()},${(lm.maxOf { it.y() } * h).toInt()}")
                    pose?.let { p -> sb.append(" mpYaw=%.1f mpPitch=%.1f mpRoll=%.1f".format(p.yaw, p.pitch, p.roll)) }
                    result.faceBlendshapes().orElse(null)?.firstOrNull()?.let { bs ->
                        fun s(n: String) = bs.firstOrNull { it.categoryName() == n }?.score()?.let { "%.2f".format(it) }
                        sb.append(" mpBlinkL=${s("eyeBlinkLeft")} mpBlinkR=${s("eyeBlinkRight")}")
                    }
                }
                mlkit.firstOrNull()?.let { sb.append(" mlBox=${it.left},${it.top},${it.right},${it.bottom}") }
                if (mlkitYaw != null) sb.append(" mlYaw=%.1f mlPitch=%.1f mlRoll=%.1f".format(mlkitYaw, mlkitPitch, mlkitRoll))
                sb.toString()
            } else null
        } catch (error: Throwable) {
            snapshot = FaceMeshPreviewSnapshot(sourceAtMs, 0, null, failed = true)
            "stage=preview_mesh frame=$frame error=${error.javaClass.simpleName} unavailable=$unavailable"
        } finally {
            upright?.recycle()
        }
        line?.let { android.util.Log.i("FaceMeshShadow", it) }
        summary()
        return if (unavailable) null else snapshot
    }

    private fun summary() {
        val now = SystemClock.elapsedRealtime()
        if (now - windowStart < 1000L) return
        val span = now - windowStart
        android.util.Log.i("FaceMeshShadow", "stage=preview_mesh_summary spanMs=$span mpRuns=${runMs.size} " +
            "mpPerSec=${"%.1f".format(runMs.size * 1000f / span)} mpMsAvg=${runMs.average().takeIf { !it.isNaN() }?.toInt()} " +
            "mpMsMax=${runMs.maxOrNull()} convertMsAvg=${convertMs.average().takeIf { !it.isNaN() }?.toInt()} convertMsMax=${convertMs.maxOrNull()} sync=true")
        runMs.clear(); convertMs.clear(); windowStart = now
    }

    /** Called on the analyzer callback thread (FaceAnalyzer.releaseResources). */
    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        synchronized(MediaPipeLifecycle.lock) { landmarker?.close() }
        landmarker = null
    }
}

/**
 * 2026-11-23 step F3b: which head pose the preview uses. ML Kit FAST's preview pitch differed from MediaPipe by +6.7 deg
 * (p10-p90 +2.9..+12.6, F3a Tecno log) while the photo check already uses MediaPipe, so the preview now does too.
 * With [FaceMeshPreviewShadow.detect] the snapshot is from the same frame (age 0); the age check stays as a guard.
 */
internal object FacePreviewPoseRules {
    /** A MediaPipe result older than this (vs the ML Kit frame being judged) is not used. */
    const val MAX_AGE_MS = 250L

    /** Returns the evidence to publish and where its pose came from. Null evidence = wait (no shutter, no pose prompt). */
    fun choose(mlkit: FaceFeatureEvidence?, mesh: FaceMeshPreviewSnapshot?, frameAtMs: Long, meshUnavailable: Boolean): Pair<FaceFeatureEvidence?, String> {
        if (mlkit == null) return null to "no_face"
        if (meshUnavailable) return mlkit to "mlkit_fallback_unavailable"
        if (mesh == null) return null to "mediapipe_pending"
        val age = frameAtMs - mesh.sourceAtMs
        if (age > MAX_AGE_MS) return null to "mediapipe_stale"
        if (mesh.failed) return mlkit to "mlkit_fallback_error"
        val p = mesh.pose ?: return null to "mediapipe_faces_${mesh.faces}"
        return mlkit.copy(yaw = p.yaw, pitch = p.pitch, roll = p.roll) to "mediapipe"
    }
}
