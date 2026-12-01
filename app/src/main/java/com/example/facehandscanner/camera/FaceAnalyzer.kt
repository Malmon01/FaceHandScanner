package com.example.facehandscanner.camera

import android.graphics.Rect
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions


// ผลตรวจในพิกัดภาพที่หมุนให้ตั้งตรงแล้ว
data class FaceDetectionResult(
    val faceBounds: List<Rect>,
    val imageWidth: Int,
    val imageHeight: Int,
    val error: Boolean = false,
    val lighting: FaceLightMeasurement? = null,
    internal val features: FaceFeatureEvidence? = null,
    internal val sharpness: Float? = null,
    val imageAtMs: Long = 0L,
    val analysisSequence: Long = 0L,
    val trackingId: Int? = null,
    val cameraTimestampNs: Long = 0L,
    val rotationDegrees: Int = 0,
    val bufferWidth: Int = 0,
    val bufferHeight: Int = 0,
    val bufferCrop: Rect? = null,
    internal val handScan: FaceHandScan? = null,
    /** Step F3c-1 (log only): MediaPipe face box mapped to ML Kit FAST size, upright frame pixels. */
    internal val meshFaceBox: Rect? = null
) {
    val faceCount: Int
        get() = faceBounds.size
}

class FaceAnalyzer internal constructor(
    private val handGuard: FaceHandGuard? = null,
    /** Step F3a: debug-only MediaPipe measurement beside ML Kit; never used for decisions. */
    private val meshPreview: FaceMeshPreviewShadow? = null,
    /** 2026-11-24 memory study, TEST BUILDS ONLY: skip ML Kit (no face is ever found). */
    private val memTestSkipMlkit: Boolean = false,
    private val onResult: (FaceDetectionResult) -> Unit
) : AutoCloseable {

    private val detector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(
                FaceDetectorOptions.PERFORMANCE_MODE_FAST
            )
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
            .enableTracking()
            .setMinFaceSize(0.1f)
            .build()
    )


    private val callbackExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()
    /** Step F3c-3: replaces ML Kit's trackingId when MediaPipe supplies the boxes (callback thread only). */
    private val tracker = FacePreviewTracker()
    private val lock = Any()
    private var closed = false
    private var epoch = 0L
    private var resourcesReleased = false
    private var processing = false
    private var lastLightingLogAt = 0L
    private val sequence = java.util.concurrent.atomic.AtomicLong()
    private val latest = java.util.concurrent.atomic.AtomicReference<FaceDetectionResult?>(null)
    internal fun latestResult(): FaceDetectionResult? = latest.get()
    internal fun invalidate() = synchronized(lock) { epoch++; latest.set(null) }
    // 2026-11-24 (user approved), TEST BUILDS ONLY: frames in / dropped while busy / results out, every 2 s, so the
    // CameraX and Camera2 screens can be compared on the same counter (tag FaceAnalysisTiming, event=analyzer_rate).
    private val rateLock = Any()
    private var rateIn = 0; private var rateDropped = 0; private var rateOut = 0
    // Per-stage sums over the 2 s window (ms): ML Kit incl. its queue, MediaPipe preview (convert + run), hand,
    // light, sharpness, whole frame (entry -> frame closed) and idle (previous frame closed -> next entry).
    private val stageSum = LongArray(7); private var stageFrames = 0
    @Volatile private var frameEnteredAt = 0L
    @Volatile private var lastFinishedAt = 0L
    private fun addStages(ml: Long, mesh: Long, hand: Long, light: Long, sharp: Long) {
        if (!com.example.facehandscanner.BuildConfig.DEBUG) return
        synchronized(rateLock) { stageSum[0] += ml; stageSum[1] += mesh; stageSum[2] += hand; stageSum[3] += light; stageSum[4] += sharp }
    }
    private var rateStart = android.os.SystemClock.elapsedRealtime()
    private fun countRate(input: Int = 0, dropped: Int = 0, out: Int = 0) {
        if (!com.example.facehandscanner.BuildConfig.DEBUG) return
        synchronized(rateLock) {
            rateIn += input; rateDropped += dropped; rateOut += out
            val now = android.os.SystemClock.elapsedRealtime(); val span = now - rateStart
            if (span >= 2000) {
                val n = stageFrames.coerceAtLeast(1)
                Log.i("FaceAnalysisTiming", ("event=analyzer_rate framesInPerSec=%.1f droppedBusyPerSec=%.1f resultsPerSec=%.1f spanMs=%d " +
                    "frames=%d avgMs ml=%d mesh=%d hand=%d light=%d sharp=%d frame=%d idle=%d").format(
                    rateIn * 1000f / span, rateDropped * 1000f / span, rateOut * 1000f / span, span, stageFrames,
                    stageSum[0] / n, stageSum[1] / n, stageSum[2] / n, stageSum[3] / n, stageSum[4] / n, stageSum[5] / n, stageSum[6] / n))
                rateIn = 0; rateDropped = 0; rateOut = 0; rateStart = now; stageSum.fill(0); stageFrames = 0
            }
        }
    }

    // 2026-11-25 E3 (user approved), TEST BUILDS ONLY: log once per analyser what ML Kit is handed (size, crop,
    // rotation, plane strides, whether U/V are interleaved like NV21) and the calling thread, so the CameraX and
    // Camera2 screens can be compared (tag FaceAnalysisTiming, event=frame_layout). Reads a few bytes; no decisions.
    @Volatile private var layoutLogged = false
    private fun logFrameLayout(frame: com.example.facehandscanner.core.CameraFrame, image: android.media.Image) {
        if (!com.example.facehandscanner.BuildConfig.DEBUG || layoutLogged) return
        layoutLogged = true
        try {
            val p = image.planes
            val planes = p.mapIndexed { i, pl -> "p$i(row=${pl.rowStride} px=${pl.pixelStride} cap=${pl.buffer.capacity()} rem=${pl.buffer.remaining()})" }
            // NV21-like when V and U are one interleaved buffer: V[i+1] == U[i] over the first bytes.
            val interleaved = if (p.size == 3 && p[1].pixelStride == 2 && p[2].pixelStride == 2) {
                val u = p[1].buffer.duplicate(); val v = p[2].buffer.duplicate()
                val n = minOf(64, u.remaining(), v.remaining() - 1)
                n > 0 && (0 until n).all { v.get(v.position() + it + 1) == u.get(u.position() + it) }
            } else false
            Log.i("FaceAnalysisTiming", "event=frame_layout source=camera2 " +
                "size=${image.width}x${image.height} format=${image.format} rotation=${frame.rotationDegrees} crop=${image.cropRect.toShortString()} " +
                "${planes.joinToString(" ")} nv21Interleaved=$interleaved thread=${Thread.currentThread().name} " +
                "priority=${android.os.Process.getThreadPriority(android.os.Process.myTid())}")
        } catch (error: Exception) { Log.w("FaceAnalysisTiming", "event=frame_layout_failed", error) }
    }

    private fun publish(result: FaceDetectionResult, frameEpoch: Long) {
        // Publish atomically before queuing main-thread delivery. A newer queued
        // analysis must revoke an older frame's shutter permission immediately.
        synchronized(lock) {
            if(closed || frameEpoch!=epoch) return
            latest.set(result)
        }
        countRate(out = 1)
        onResult(result)
    }

    internal fun isLatest(resultSequence: Long) = latest.get()?.analysisSequence == resultSequence

    // 2026-11-26 C10-3: Camera2 frames only (the CameraX ImageAnalysis entry was removed).
    internal fun analyzeFrame(imageProxy: com.example.facehandscanner.core.CameraFrame) {
        val frameEpoch = synchronized(lock) {
            if (closed || processing) {
                imageProxy.close()
                countRate(input = 1, dropped = 1)
                return
            }
            countRate(input = 1)
            if (com.example.facehandscanner.BuildConfig.DEBUG) {
                val t = android.os.SystemClock.elapsedRealtime(); frameEnteredAt = t
                if (lastFinishedAt > 0) synchronized(rateLock) { stageSum[6] += t - lastFinishedAt }
            }
            processing = true
            epoch
        }
        val frameSequence = sequence.incrementAndGet()

        val imageAtMs = android.os.SystemClock.elapsedRealtime()
        val modelStarted = android.os.SystemClock.elapsedRealtime()
        val rotation = imageProxy.rotationDegrees
        val swapsDimensions = rotation == 90 || rotation == 270

        val width = if (swapsDimensions) {
            imageProxy.height
        } else {
            imageProxy.width
        }

        val height = if (swapsDimensions) {
            imageProxy.width
        } else {
            imageProxy.height
        }

        try {
            val mediaImage = imageProxy.mediaImage

            if (mediaImage == null) {
                reportError(IllegalStateException("Camera image unavailable"),width,height,frameSequence,imageAtMs,frameEpoch)
                finishFrame(imageProxy)
                return
            }


            if (memTestSkipMlkit) { finishFrame(imageProxy); return }
            logFrameLayout(imageProxy, mediaImage)

            val inputImage = InputImage.fromMediaImage(
                mediaImage,
                rotation
            )

            detector.process(inputImage)
                .addOnSuccessListener(callbackExecutor) { detected ->
                    val mlFinished = android.os.SystemClock.elapsedRealtime()
                    // Step F2: ignore boxes that cannot be a second person (wall pictures, off-frame, duplicates).
                    val kept = FacePreviewFaceFilter.keep(detected.map { f -> f.boundingBox.let {
                        FaceBox(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat()) } }, width, height)
                    val faces = kept.map { detected[it] }
                    if (faces.size != detected.size && com.example.facehandscanner.BuildConfig.DEBUG)
                        Log.i("FacePoseCapture", "stage=preview_face_filter frame=$frameSequence detected=${detected.size} kept=${faces.size} " +
                            "dropped=${detected.indices.filter { it !in kept }.map { detected[it].boundingBox }} frame=${width}x$height " +
                            "minWidthOfShortSide=${FacePreviewFaceFilter.MIN_WIDTH_OF_SHORT_SIDE} minInside=${FacePreviewFaceFilter.MIN_INSIDE}")
                    val canDeliver = synchronized(lock) { !closed && epoch==frameEpoch }

                    if (canDeliver) {
                        // 2026-11-23 step F3c-3: MediaPipe runs on every frame and decides how many faces there are and
                        // where (boxes mapped to ML Kit FAST size so the placement thresholds keep their values). ML Kit's
                        // filtered faces remain the fallback when MediaPipe is unavailable or fails on this frame.
                        val mlkitEvidence0 = faces.singleOrNull()?.let(FaceFeatureEvidenceMapper::from)
                        val meshStarted = android.os.SystemClock.elapsedRealtime()
                        val mesh = if (meshPreview != null) try {
                            meshPreview.detect(imageProxy, rotation, frameSequence, imageAtMs, faces.map { it.boundingBox },
                                mlkitEvidence0?.yaw, mlkitEvidence0?.pitch, mlkitEvidence0?.roll)
                        } catch (error: Exception) { Log.w("FaceAnalyzer", "Mesh preview failed", error); null } else null
                        val meshFinished = android.os.SystemClock.elapsedRealtime()
                        val meshUsable = mesh != null && !mesh.failed
                        val boxes: List<Rect> = if (meshUsable) {
                            val mapped = checkNotNull(mesh).boxes.map(FaceBoxMapping::previewFromMesh)
                            FacePreviewFaceFilter.keep(mapped, width, height).map { mapped[it] }.map {
                                Rect(it.left.toInt(), it.top.toInt(), kotlin.math.ceil(it.right).toInt(), kotlin.math.ceil(it.bottom).toInt()) }
                        } else faces.map { Rect(it.boundingBox) }
                        val boxSource = if (meshUsable) "mediapipe" else "mlkit_fallback"
                        // One hand pass on the SAME ImageProxy, before publishing a joint result.
                        // CameraX KEEP_ONLY_LATEST retains at most its pending latest image.
                        val handStarted=android.os.SystemClock.elapsedRealtime()
                        val handScan = if(boxes.size==1) handGuard?.live(imageProxy,frameSequence,imageAtMs) else null
                        val handFinished=android.os.SystemClock.elapsedRealtime()
                        val lighting = if (boxes.size == 1) {
                            try {
                                FaceLightMeter.measure(
                                    imageProxy,
                                    boxes.first()
                                )
                            } catch (error: Exception) {
                                Log.e(
                                    "FaceLightMeter",
                                    "อ่านแสงบริเวณใบหน้าไม่สำเร็จ",
                                    error
                                )
                                null
                            }
                        } else {
                            null
                        }

                        // Head pose: MediaPipe on this same frame (F3b); ML Kit only when MediaPipe cannot run.
                        val (evidence, poseSource) = when {
                            meshUsable && boxes.size == 1 -> checkNotNull(mesh).pose?.let { FacePreviewEvidence.fromPose(it) to "mediapipe" }
                                ?: (null to "mediapipe_no_pose")
                            meshUsable -> null to "mediapipe_faces_${boxes.size}"
                            meshPreview == null -> mlkitEvidence0 to "mlkit_no_mediapipe"
                            else -> FacePreviewPoseRules.choose(mlkitEvidence0, mesh, imageAtMs, meshPreview.unavailable)
                        }
                        val trackingId = if (meshUsable) tracker.update(boxes.singleOrNull()?.let {
                            FaceBox(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat()) }, imageAtMs)
                            else faces.singleOrNull()?.trackingId
                        val lightFinished = android.os.SystemClock.elapsedRealtime()
                        var sharpness: Float? = null
                        boxes.singleOrNull()?.let { box ->
                            try { sharpness = FacePixelSampling.sharpness(FaceCameraPixels(imageProxy), box) }
                            catch (error: Exception) { Log.w("FaceAnalyzer", "Cannot measure current sharpness", error) }
                        }
                        val now = android.os.SystemClock.elapsedRealtime()
                        addStages(mlFinished - modelStarted, meshFinished - meshStarted, handFinished - handStarted,
                            lightFinished - handFinished, now - lightFinished)

                        if (now - lastLightingLogAt >= 1000L) {
                            lastLightingLogAt = now
                            if(com.example.facehandscanner.BuildConfig.DEBUG) {
                                Log.i("FacePoseCapture","stage=preview_light frame=$frameSequence imageAtMs=$imageAtMs faceCount=${boxes.size} boxSource=$boxSource mlkitFaces=${faces.size} " +
                                    "result=${lighting?.let(FaceLightingRules::assess) ?: FaceLightingStatus.UNKNOWN} " +
                                    "mean=${lighting?.meanBrightness} median=${lighting?.medianBrightness} darkRatio=${lighting?.darkRatio} brightRatio=${lighting?.overexposedRatio} backgroundMean=${lighting?.backgroundMean} ${lighting?.study} source=camera_Y_converted_full_range notLux=true")
                            }
                            Log.i("FaceAnalysisTiming", "timestampSource=analysis_entry mlAndQueueMs=${mlFinished-modelStarted} " +
                                "handGuardMs=${handFinished-handStarted} qualityMs=${now-handFinished} totalMs=${now-imageAtMs} " +
                                "feature=${FaceCaptureRules.previewStatus(evidence)} poseSource=$poseSource boxSource=$boxSource faces=${boxes.size} mlkitFaces=${faces.size} accessoryModels=post_capture_only handPreview=${handGuard!=null} " +
                                "sharpPass=${FaceImageQuality.isSharp(sharpness)}")

                        }

                        publish(
                            FaceDetectionResult(
                                faceBounds = boxes,
                                imageWidth = width,
                                imageHeight = height,
                                lighting = lighting,
                                features = evidence,
                                sharpness = sharpness,
                                imageAtMs = imageAtMs,
                                analysisSequence = frameSequence,
                                trackingId = trackingId,
                                cameraTimestampNs = imageProxy.timestampNs,
                                rotationDegrees = rotation,
                                bufferWidth = imageProxy.width,
                                bufferHeight = imageProxy.height,
                                bufferCrop = Rect(imageProxy.cropRect),
                                handScan = handScan
                            ),frameEpoch
                        )
                    }
                }
                .addOnFailureListener(callbackExecutor) { error ->
                    reportError(error, width, height,frameSequence,imageAtMs,frameEpoch)
                }
                .addOnCompleteListener(callbackExecutor) {
                    // ต้องรอ ML Kit อ่านภาพเสร็จก่อนคืนเฟรม
                    finishFrame(imageProxy)
                }
        } catch (error: Exception) {
            try {
                reportError(error, width, height,frameSequence,imageAtMs,frameEpoch)
            } finally {
                finishFrame(imageProxy)
            }
        }
    }

    private fun reportError(
        error: Exception,
        width: Int,
        height: Int, frameSequence: Long, imageAtMs: Long, frameEpoch: Long
    ) {
        Log.e("FaceAnalyzer", "ประมวลผลใบหน้าไม่สำเร็จ", error)

        val canDeliver = synchronized(lock) { !closed && epoch==frameEpoch }
        if (canDeliver) {
            publish(
                FaceDetectionResult(
                    faceBounds = emptyList(),
                    imageWidth = width,
                    imageHeight = height,
                    analysisSequence = frameSequence,
                    imageAtMs = imageAtMs,
                    error = true
                ),frameEpoch
            )
        }
    }

    private fun finishFrame(imageProxy: com.example.facehandscanner.core.CameraFrame) {
        // 2026-11-25 E1: mark the analyser free BEFORE closing the frame. Closing it is what lets the camera hand over
        // the next frame (Camera2 waiting frame, CameraX latest frame); closing first let that frame arrive while
        // processing was still true and be dropped as busy.
        synchronized(lock) {
            processing = false
            if (closed) {
                releaseResources()
            }
        }
        if (com.example.facehandscanner.BuildConfig.DEBUG) {
            val t = android.os.SystemClock.elapsedRealtime(); lastFinishedAt = t
            if (frameEnteredAt > 0) synchronized(rateLock) { stageSum[5] += t - frameEnteredAt; stageFrames++ }
        }
        imageProxy.close()
    }

    private fun releaseResources() {
        if(resourcesReleased) return
        resourcesReleased=true
        // Even idle/native disposal runs on the owner worker, not the UI thread.
        callbackExecutor.execute { try { detector.close() } finally { try { handGuard?.close() } finally { meshPreview?.close() } } }
        callbackExecutor.shutdown()
    }

    override fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            epoch++;latest.set(null)

            // หากยังอ่านภาพอยู่ ให้ปิดโมเดลเมื่อเฟรมนั้นเสร็จ
            if (!processing) {
                releaseResources()
            }
        }
    }
}
