package com.example.facehandscanner.camera

import android.content.Context
import android.os.Looper
import android.util.Log
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import android.graphics.Bitmap
import android.os.SystemClock
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult

class HandDetector(
    context: Context,
    private val maxHands: Int = 2,
    private val runningMode: RunningMode = RunningMode.VIDEO,
    private val label: String = "hand"
) : AutoCloseable {
    private companion object {
    }

    private val appContext = context.applicationContext
    private var detector: HandLandmarker? = null
    private var closed = false
    private var lastTimestampMs = -1L

    @Synchronized
    fun initialize(): Boolean {
        check(Looper.myLooper() != Looper.getMainLooper()) {
            "ต้องโหลดโมเดลมือบนเธรดเบื้องหลัง"
        }

        if (closed) return false
        if (detector != null) return true

        for (delegate in listOf(Delegate.CPU)) {
            try {
                val loadStartedAt = SystemClock.elapsedRealtime()

                Log.i("HandStartup", "เริ่มโหลดโมเดล: delegate=$delegate")

                // 2026-11-27: TEST BUILDS ONLY memory checkpoints around hand model loading.
                com.example.facehandscanner.core.DebugMemory.log("hand_detector_${label}_before_load")
                detector = synchronized(MediaPipeLifecycle.lock) { createDetector(delegate) }
                com.example.facehandscanner.core.DebugMemory.log("hand_detector_${label}_after_load")

                Log.i(
                    "HandStartup",
                    "โหลดโมเดลสำเร็จ: delegate=$delegate, " +
                            "ใช้เวลา=${SystemClock.elapsedRealtime() - loadStartedAt} ms"
                )
                Log.i("HandModelLoad",
                    "mode=$runningMode loadMs=${SystemClock.elapsedRealtime() - loadStartedAt} " +
                        "device=${android.os.Build.MANUFACTURER}/${android.os.Build.MODEL}")
                lastTimestampMs = -1L

                Log.i(
                    "HandDetector",
                    "โหลดโมเดลตรวจมือสำเร็จ: delegate=$delegate"
                )
                return true
            } catch (error: RuntimeException) {
                Log.w(
                    "HandDetector",
                    "โหลดโมเดลด้วย $delegate ไม่สำเร็จ",
                    error
                )
            } catch (error: LinkageError) {
                Log.w(
                    "HandDetector",
                    "โหลดไลบรารี native ด้วย $delegate ไม่สำเร็จ",
                    error
                )
            }
        }

        Log.e("HandDetector", "โหลดตัวตรวจมือด้วย CPU ไม่สำเร็จ")
        return false
    }

    private fun createDetector(delegate: Delegate): HandLandmarker {
        val baseOptions = BaseOptions.builder()
            .setModelAssetPath("hand_landmarker.task")
            .setDelegate(delegate)
            .build()

        val options = HandLandmarker.HandLandmarkerOptions.builder()
            .setBaseOptions(baseOptions)
            .setRunningMode(runningMode)
            .setNumHands(maxHands)
            .setMinHandDetectionConfidence(0.5f)
            .setMinHandPresenceConfidence(0.5f)
            .setMinTrackingConfidence(0.5f)
            .build()

        return HandLandmarker.createFromOptions(
            appContext,
            options
        )
    }

    @Synchronized
    fun detect(
        bitmap: Bitmap,
        maxLongEdge: Int? = null,
        traceId: String? = null,
        stage: String = "guide",
        diagnostic: HandDiagnosticTap? = null,
        transferInputOwnership: Boolean = false,
        timing: ((HandDetectionTiming) -> Unit)? = null
    ): HandLandmarkerResult? {
        check(Looper.myLooper() != Looper.getMainLooper()) {
            "ต้องตรวจมือบนเธรดเบื้องหลัง"
        }

        if (closed) return null

        val handDetector = checkNotNull(detector) {
            "ต้องเรียก initialize() ให้สำเร็จก่อนตรวจมือ"
        }

        require(!bitmap.isRecycled) {
            "ภาพถูกคืนหน่วยความจำไปแล้ว"
        }

        require(bitmap.config == Bitmap.Config.ARGB_8888) {
            "ภาพต้องเป็น ARGB_8888"
        }

        // โหมด VIDEO ต้องรับเวลาที่เพิ่มขึ้นทุกภาพ
        val timestampMs = maxOf(
            SystemClock.elapsedRealtime(),
            lastTimestampMs + 1L
        )
        lastTimestampMs = timestampMs

        // ตัวตรวจเป็นเจ้าของสำเนานี้
// ภาพต้นฉบับของ analyzer ต้องยังใช้ต่อได้
        require(maxLongEdge == null || maxLongEdge > 0)
        val copyStartedAt = SystemClock.elapsedRealtimeNanos()
        val scale = maxLongEdge?.let {
            minOf(1.0, it.toDouble() / maxOf(bitmap.width, bitmap.height))
        } ?: 1.0
        val detectWidth = maxOf(1, kotlin.math.round(bitmap.width * scale).toInt())
        val detectHeight = maxOf(1, kotlin.math.round(bitmap.height * scale).toInt())
        require(!transferInputOwnership || maxLongEdge == null) {
            "โอนภาพได้เฉพาะ input สดที่เตรียมขนาดแล้ว"
        }
        val detectorBitmap = checkNotNull(
            if (transferInputOwnership) {
                // MPImage.close() recycles this Bitmap (verified in tasks-core 0.10.21).
                // Only an owning caller that never reads the pixels again may opt in.
                bitmap
            } else if (detectWidth != bitmap.width || detectHeight != bitmap.height) {
                Bitmap.createScaledBitmap(bitmap, detectWidth, detectHeight, true)
            } else {
                // createScaledBitmap can return its input at unchanged dimensions.
                // Always own a separate bitmap before handing it to MPImage.
                bitmap.copy(Bitmap.Config.ARGB_8888, false)
            }
        ) {
            "สร้างสำเนาภาพสำหรับโมเดลไม่สำเร็จ"
        }

        val copyMs = (SystemClock.elapsedRealtimeNanos() - copyStartedAt) / 1_000_000.0

        var image: com.google.mediapipe.framework.image.MPImage? = null

        return try {
            // Debug recorder streams these exact pixels; no diagnostic Bitmap copy.
            diagnostic?.before?.invoke(detectorBitmap)
            val detectorImage = BitmapImageBuilder(detectorBitmap).build()
            image = detectorImage

            val modelStartedAt = SystemClock.elapsedRealtimeNanos()

            val result = when (runningMode) {
                RunningMode.IMAGE ->
                    handDetector.detect(detectorImage)

                RunningMode.VIDEO ->
                    handDetector.detectForVideo(detectorImage, timestampMs)

                else ->
                    error("HandDetector รองรับเฉพาะ IMAGE และ VIDEO")
            }

            val modelMs = (SystemClock.elapsedRealtimeNanos() - modelStartedAt) / 1_000_000.0
            timing?.invoke(HandDetectionTiming(
                inputCopyMs = if (transferInputOwnership) 0.0 else copyMs,
                modelMs = modelMs,
                ownershipTransferred = transferInputOwnership
            ))
            diagnostic?.after?.invoke(detectorBitmap, result)

            if (runningMode == RunningMode.IMAGE && traceId == null) {
                Log.i(
                    "HandDetectorTiming",
                    "stage=$stage ภาพ=${bitmap.width}×${bitmap.height}, " +
                            "สำเนา=$copyMs ms, โมเดล=$modelMs ms, " +
                            "มือ=${result.landmarks().size}"
                )
            }

            if (traceId != null) {
                Log.i("HandSizeDetect",
                    "run=$traceId stage=$stage original=${bitmap.width}x${bitmap.height} " +
                        "detect=${detectorBitmap.width}x${detectorBitmap.height} " +
                        "resizeMs=${if (scale < 1.0) copyMs else 0.0} " +
                        "copyMs=${if (scale == 1.0) copyMs else 0.0} detectMs=$modelMs " +
                        "hands=${result.landmarks().size} " +
                        "device=${android.os.Build.MANUFACTURER}/${android.os.Build.MODEL}")
            }
            // Normalized coordinates still refer to the full source extent:
            // consumers multiply x/y by ORIGINAL width/height, including crops.
            result
        } finally {
            try {
                image?.close()
            } finally {
                if (!detectorBitmap.isRecycled) {
                    detectorBitmap.recycle()
                }
            }
        }
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true

        synchronized(MediaPipeLifecycle.lock) { detector?.close() }
        detector = null
        // 2026-11-27: TEST BUILDS ONLY memory checkpoint after closing this hand model.
        com.example.facehandscanner.core.DebugMemory.log("hand_detector_${label}_after_close")

        Log.i("HandDetector", "ปิดตัวตรวจมือ")
    }
}
