package com.example.facehandscanner.camera

import android.content.Context
import com.example.facehandscanner.core.HandVerificationRequest
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.PointF
import android.graphics.RectF
import android.os.Debug
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.facehandscanner.core.HandDetectionCore
import com.google.mediapipe.tasks.components.containers.Landmark
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.min

// 2026-11-30: TEST BUILDS ONLY palm tilt study measurements.
private fun logHandTiltStudy(
    mode: String,
    index: Int,
    image: List<NormalizedLandmark>,
    world: List<Landmark>?,
    width: Int,
    height: Int
) {
    val current = HandPalmAngleRules.fromNormalCosine(world?.let { HandFacingRules.measure(it) })
    val gravityTilt = DebugGravity.trueTiltDegrees()
    val gx = DebugGravity.x
    val gy = DebugGravity.y
    val gz = DebugGravity.z

    fun imagePoint(pointIndex: Int) = image.getOrNull(pointIndex)?.let { point ->
        doubleArrayOf(point.x().toDouble() * width, point.y().toDouble() * height, point.z().toDouble() * width)
    }
    fun worldPoint(pointIndex: Int) = world?.getOrNull(pointIndex)?.let { point ->
        doubleArrayOf(point.x().toDouble(), point.y().toDouble(), point.z().toDouble())
    }
    fun distance(a: DoubleArray?, b: DoubleArray?, includeZ: Boolean): Double? {
        if (a == null || b == null) return null
        val dx = a[0] - b[0]
        val dy = a[1] - b[1]
        val dz = if (includeZ) a[2] - b[2] else 0.0
        return hypot(hypot(dx, dy), dz).takeIf { it.isFinite() }
    }
    fun number(value: Double?): String = value?.takeIf { it.isFinite() }?.let { String.format(Locale.US, "%.2f", it) } ?: "na"
    fun degrees(value: Float?): String = value?.takeIf { it.isFinite() }?.let { String.format(Locale.US, "%.2f", it) } ?: "na"

    val imagePalmWidth = distance(imagePoint(5), imagePoint(17), false)
    val imagePalmLength = distance(imagePoint(0), imagePoint(9), false)
    val worldPalmWidth = distance(worldPoint(5), worldPoint(17), true)
    val worldPalmLength = distance(worldPoint(0), worldPoint(9), true)
    val ratioTilt = runCatching {
        val w2 = imagePalmWidth ?: return@runCatching null
        val l2 = imagePalmLength ?: return@runCatching null
        val w3 = worldPalmWidth ?: return@runCatching null
        val l3 = worldPalmLength ?: return@runCatching null
        if (w2 == 0.0 || l2 == 0.0 || w3 == 0.0 || l3 == 0.0) return@runCatching null
        val ratio = (w2 / l2) / (w3 / l3)
        if (!ratio.isFinite() || ratio <= 0.0) return@runCatching null
        val cosine = min(ratio, 1.0 / ratio).coerceIn(Double.MIN_VALUE, 1.0)
        Math.toDegrees(acos(cosine)).toFloat()
    }.getOrNull()
    val imagePalm = listOf(0, 5, 9, 13, 17).mapNotNull { pointIndex -> imagePoint(pointIndex)?.let { p ->
        HandPalmPlane.Point(p[0], p[1], p[2])
    } }.takeIf { it.size == 5 }
    val imageZTilt = HandPalmAngleRules.fromNormalCosine(imagePalm?.let { HandPalmPlane.normalZ(it) })

    Log.i(
        "HandTiltStudy",
        "mode=$mode hand=$index trueTilt=${degrees(gravityTilt)} gx=${number(gx.toDouble())} gy=${number(gy.toDouble())} gz=${number(gz.toDouble())} " +
            "current=${degrees(current)} ratioTilt=${degrees(ratioTilt)} imageZTilt=${degrees(imageZTilt)} " +
            "w2=${number(imagePalmWidth)} l2=${number(imagePalmLength)} w3=${number(worldPalmWidth)} l3=${number(worldPalmLength)}"
    )
}

private fun logHandRoll(mode: String, frame: HandFrameResult) {
    if (com.example.facehandscanner.BuildConfig.DEBUG) runCatching {
        frame.handPoints.forEachIndexed { index, points ->
            val roll = HandRollRules.rollDegrees(points)
            val rollText = roll?.takeIf { it.isFinite() }?.let { String.format(Locale.US, "%.1f", it) } ?: "na"
            val pose = frame.handPoses.getOrNull(index) ?: HandPose.UNKNOWN
            Log.i("HandRoll", "mode=$mode hand=$index roll=$rollText pose=$pose")
        }
    }
}

data class HandFrameResult(
    val handCount: Int,
    val error: Boolean = false,
    val analysisStartedAtMs: Long = 0L,
    val handSides: List<HandSide> = emptyList(),
    val handPoses: List<HandPose> = emptyList(),
    val handFacings: List<HandFacing> = emptyList(),
    val handPoints: List<List<PointF>> = emptyList(),
    val imageWidth: Int = 0,
    val imageHeight: Int = 0,
    val sensorToImageTransform: Matrix? = null,
    val liveTiming: HandLiveTiming? = null,
    val palmTiltDegrees: List<Float?> = emptyList(),
    val palmCorrections: List<HandPalmCorrection?> = emptyList(),
    /** 2026-11-25 C6: points are already in preview-view pixels (preview snapshot), whatever the camera stack. */
    val viewSpace: Boolean = false,
    /** 2026-11-25 C7: a Camera2 photo, points in the upright photo; shown in a centre-cropped preview, mirrored if [camera2Mirror]. */
    val camera2Upright: Boolean = false,
    val camera2Mirror: Boolean = false
)

internal object HandScanTiming {
    const val SAMPLE_INTERVAL_MS = 500L
    const val MIN_IDLE_MS = 100L
    const val MAX_RESULT_AGE_MS = 800L
    const val DISPLAY_SILENCE_MS = 1200L
}

enum class HandAdditionalSearchMode(val label: String) {
    FOUR_REGIONS("เดิม 4 พื้นที่"),
    TWO_BANDS("ทดลอง 2 แถบ")
}

// ใช้เปรียบเทียบภาพที่บันทึกไว้เท่านั้น
internal enum class HandVerificationExperiment(
    val label: String,
    val searchAdditionalHands: Boolean,
    val checkRotation: Boolean
) {
    FULL_CHECKS(
        "เดิม: ภาพเต็ม + 4 พื้นที่ + หมุน",
        true,
        true
    ),
    FOUR_REGIONS_NO_ROTATION(
        "ทดลอง: ภาพเต็ม + 4 พื้นที่",
        true,
        false
    ),
    FULL_FRAME_ONLY(
        "ทดลองต้นทุน: ภาพเต็มเท่านั้น",
        false,
        false
    )
}

data class HandCaptureVerification(
    val frame: HandFrameResult,
    val status: HandCaptureStatus,
    val requestId: Long = 0L,
    val checkStage: String = "unknown",
    val qualityDetail: String? = null
)

class HandFrameAnalyzer(
    context: Context,
    private val core: HandDetectionCore,
    private val onCaptureVerification:
        (HandCaptureVerification, Bitmap?) -> Unit = { _, bitmap ->
        bitmap?.let {
            if (!it.isRecycled) it.recycle()
        }
    },
    private val onResult: (HandFrameResult) -> Unit
) : AutoCloseable {

    private val mainExecutor =
        ContextCompat.getMainExecutor(context)
    private val diagnosticContext = context.applicationContext

    private val stopped = AtomicBoolean(false)
    private val captureRequested = AtomicBoolean(false)
    private val captureBusy = AtomicBoolean(false)
    private val liveEpoch = AtomicLong(0L)

    @Volatile
    private var liveAnalysisEnabled = true

    private val isDebugBuild =
        (
                context.applicationInfo.flags and
                        android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE
                ) != 0


    private var initialized = false
    private var initializationFailed = false
    private var nextSampleAtMs = 0L
    private var previousSampleAtMs = 0L
    private var skippedLiveFrames = 0
    private var lastSampleLogAtMs = 0L
    private var lastTimingLogAt = 0L
    private var lastFacingLogAt = 0L

    internal var lastVerificationDetectCalls: Int = 0
        private set

    private var verificationDetectCalls = 0

    fun setLiveAnalysisEnabled(enabled: Boolean) {
        liveAnalysisEnabled = enabled
        liveEpoch.incrementAndGet()
    }

    fun requestCapture(): Boolean {
        if (stopped.get()) return false
        if (!captureBusy.compareAndSet(false, true)) return false

        captureRequested.set(true)
        return true
    }

    // ผู้เรียกเป็นเจ้าของ bitmap และเก็บไว้จนตรวจ/บันทึกเสร็จ
    fun verifyForCapture(
        bitmap: Bitmap,
        additionalSearchMode: HandAdditionalSearchMode =
            HandAdditionalSearchMode.FOUR_REGIONS
    ): HandCaptureVerification {
        return verifyInternal(
            bitmap = bitmap,
            additionalSearchMode = additionalSearchMode,
            experiment = HandVerificationExperiment.FULL_CHECKS
        )
    }

    internal fun verifySavedImageExperiment(
        bitmap: Bitmap,
        experiment: HandVerificationExperiment
    ): HandCaptureVerification {
        check(isDebugBuild) {
            "ทดลองลดขั้นตรวจได้เฉพาะ Debug build"
        }

        return verifyInternal(
            bitmap = bitmap,
            additionalSearchMode =
                HandAdditionalSearchMode.FOUR_REGIONS,
            experiment = experiment
        )
    }

    internal fun verifyEncodedCapture(bitmap: Bitmap,reference: HandEncodedQualityReference): HandCaptureVerification =
        verifyInternal(bitmap,HandAdditionalSearchMode.FOUR_REGIONS,HandVerificationExperiment.FULL_CHECKS,reference)

    private fun detectVerification(
        bitmap: Bitmap,
        stage: String
    ): HandLandmarkerResult? {
        check(!stopped.get()) {
            "ยกเลิกการตรวจแล้ว"
        }

        verificationDetectCalls++
        return core.detectForVerification(bitmap, stage)
    }

    private fun verifyInternal(
        bitmap: Bitmap,
        additionalSearchMode: HandAdditionalSearchMode,
        experiment: HandVerificationExperiment,
        qualityReference: HandEncodedQualityReference? = null
    ): HandCaptureVerification {
        check(Looper.myLooper() != Looper.getMainLooper()) {
            "ต้องตรวจยืนยันภาพบนเธรดเบื้องหลัง"
        }

        require(
            additionalSearchMode ==
                    HandAdditionalSearchMode.FOUR_REGIONS
        ) {
            "การตรวจยืนยันรองรับเฉพาะการค้นหา 4 พื้นที่"
        }

        verificationDetectCalls = 0
        lastVerificationDetectCalls = 0

        val startedAt = SystemClock.elapsedRealtime()
        var checkStage = "full_detect"
        var qualityDetail: String? = null

        fun finish(
            frame: HandFrameResult,
            status: HandCaptureStatus
        ): HandCaptureVerification {
            lastVerificationDetectCalls =
                verificationDetectCalls

            Log.i(
                "HandVerifyTiming",
                "จบตรวจ: status=$status, รวม=" +
                        "${SystemClock.elapsedRealtime() - startedAt} ms"
            )

            Log.i(
                "HandVerifyTiming",
                "experiment=${experiment.name} " +
                        "detectCalls=$verificationDetectCalls"
            )

            Log.i(
                "HandCapture",
                "B2: ตรวจเงื่อนไขเสร็จ status=$status"
            )

            logMemory("verify_finished", bitmap)

            return HandCaptureVerification(
                frame = frame,
                status = status,
                checkStage = if (status == HandCaptureStatus.PASSED_HAND_CHECKS) "passed" else checkStage,
                qualityDetail = qualityDetail
            )
        }

        fun failure(): HandCaptureVerification {
            return finish(
                frame = HandFrameResult(
                    handCount = 0,
                    error = true,
                    analysisStartedAtMs = startedAt
                ),
                status = HandCaptureStatus.ERROR
            )
        }

        if (stopped.get()) return failure()

        return try {
            require(!bitmap.isRecycled) {
                "ภาพสำหรับตรวจยืนยันถูกคืนหน่วยความจำแล้ว"
            }

            require(bitmap.config == Bitmap.Config.ARGB_8888) {
                "ภาพสำหรับตรวจยืนยันต้องเป็น ARGB_8888"
            }

            val verifyStartedAt =
                SystemClock.elapsedRealtime()

            Log.i(
                "HandCapture",
                "A: เริ่มเรียกตัวตรวจยืนยัน"
            )

            val nativeResult =
                detectVerification(bitmap, "full")

            Log.i(
                "HandVerifyTiming",
                "ภาพเต็ม=" +
                        "${SystemClock.elapsedRealtime() - verifyStartedAt} ms"
            )

            Log.i(
                "HandCapture",
                "B: ตัวตรวจคืนผลแล้ว " +
                        "ใช้เวลา=" +
                        "${SystemClock.elapsedRealtime() - verifyStartedAt} ms, " +
                        "มือ=${nativeResult?.landmarks()?.size}"
            )

            val result = nativeResult ?: return failure()

            if (stopped.get()) return failure()

            val handCount = result.landmarks().size

            if (handCount != 1) {
                return finish(
                    frame = HandFrameResult(
                        handCount = handCount,
                        analysisStartedAtMs = startedAt,
                        imageWidth = bitmap.width,
                        imageHeight = bitmap.height
                    ),
                    status = if (handCount == 0) {
                        HandCaptureStatus.NO_HAND
                    } else {
                        HandCaptureStatus.MULTIPLE_HANDS
                    }
                )
            }

            val rulesStartedAt =
                SystemClock.elapsedRealtime()

            val landmarks = result.landmarks()
            val handedness = result.handedness()
            val worldPoints = result.worldLandmarks()

            val sides = landmarks.indices.map { index ->
                val category = handedness
                    .getOrNull(index)
                    ?.maxByOrNull { it.score() }

                HandSideRules.classify(
                    modelLabel = category?.categoryName(),
                    score = category?.score() ?: Float.NaN
                )
            }

            val poses = landmarks.indices.map { index ->
                val points = worldPoints.getOrNull(index)

                if (points == null) {
                    HandPose.UNKNOWN
                } else {
                    HandPoseRules.classify(
                        points,
                        diagnosticTag = "HandCapture",
                        imagePoints = landmarks[index],
                        imageWidth = bitmap.width, imageHeight = bitmap.height
                    )
                }
            }

            val facings = landmarks.mapIndexed { index, points ->
                val score = HandFacingRules.measureImage(
                    points = points,
                    imageWidth = bitmap.width,
                    imageHeight = bitmap.height
                )

                HandFacingRules.classify(
                    imageScore = score,
                    handSide = sides[index]
                )
            }

            if (com.example.facehandscanner.BuildConfig.DEBUG) runCatching {
                landmarks.indices.forEach { index ->
                    runCatching { logHandTiltStudy("verify", index, landmarks[index], worldPoints.getOrNull(index), bitmap.width, bitmap.height) }
                }
            }

            val frame = HandFrameResult(
                handCount = landmarks.size,
                analysisStartedAtMs = startedAt,
                handSides = sides,
                handPoses = poses,
                handFacings = facings,
                    palmCorrections = landmarks.map { points ->
                        HandPalmDirectionRules.measure(points.map { HandPalmDirectionRules.Point(it.x(),it.y(),it.z()) }, bitmap.width, bitmap.height)
                    },
                    palmTiltDegrees = facings.indices.map { index ->
                        HandPalmAngleRules.fromNormalCosine(worldPoints.getOrNull(index)?.let { HandFacingRules.measure(it) })
                    },
                handPoints = landmarks.map { points ->
                    points.map { point ->
                        PointF(
                            point.x() * bitmap.width,
                            point.y() * bitmap.height
                        )
                    }
                },
                imageWidth = bitmap.width,
                imageHeight = bitmap.height
            )

            logHandRoll("verify", frame)

            Log.i(
                "HandCapture",
                "B1: แปลผลข้อต่อและพิกัดเสร็จแล้ว"
            )

            Log.i(
                "HandCapture",
                "B-detail: side=${frame.handSides}, " +
                        "pose=${frame.handPoses}, " +
                        "facing=${frame.handFacings}"
            )

            checkStage = "angle_pose_side"
            // Saved-file recheck (qualityReference set) allows the small re-estimate drift; see HandPalmAngleRules.
            val baseStatus = HandCaptureRules.assess(frame,
                if (qualityReference != null) HandPalmAngleRules.FILE_RECHECK_TOLERANCE_DEGREES else 0f)

            val status = when {
                baseStatus !=
                        HandCaptureStatus.PASSED_HAND_CHECKS -> {
                    baseStatus
                }

                !HandImagePoseRules.isExtended(frame) -> {
                    checkStage = "finger_extension"
                    HandCaptureStatus.POSE_UNCERTAIN
                }

                else -> {
                    checkStage = "image_quality"
                    val qualityStartedAt =
                        SystemClock.elapsedRealtimeNanos()

                    try {
                        if(qualityReference!=null) HandImageQualityRules.assessEncoded(bitmap,frame,qualityReference,
                            onEvidence={_,detail ->qualityDetail=detail})
                        else HandImageQualityRules.assess(
                            bitmap = bitmap,
                            frame = frame,
                            debugDirectory = null,
                            onEvidence = { _, detail -> qualityDetail = detail }
                        )
                    } finally {
                        core.logVerificationStage(
                            "quality",
                            qualityStartedAt
                        )
                    }
                }
            }

            Log.i(
                "HandVerifyTiming",
                "ท่าและคุณภาพ=" +
                        "${SystemClock.elapsedRealtime() - rulesStartedAt} ms"
            )

            if (stopped.get()) return failure()

            if (status != HandCaptureStatus.PASSED_HAND_CHECKS) {
                Log.i(
                    "HandVerifyTiming",
                    "คืนผลก่อนตรวจซ้ำ: status=$status"
                )
                return finish(frame, status)
            }

            checkStage = "four_regions"
            val requests = mutableListOf<HandVerificationRequest>()
            fun releaseDerived(image: Bitmap) {
                if (image !== bitmap && !image.isRecycled) image.recycle()
            }
            if (experiment.searchAdditionalHands) {
                verificationRegions(bitmap.width, bitmap.height, additionalSearchMode).forEach { (name, region) ->
                    requests += HandVerificationRequest("crop_$name", acquire = {
                        check(!stopped.get()) { "ยกเลิกการตรวจแล้ว" }
                        Bitmap.createBitmap(bitmap, region.left, region.top, region.width(), region.height())
                    }, release = ::releaseDerived,
                        estimatedBitmapBytes = region.width().toLong() * region.height() * 4L)
                }
            }
            verificationDetectCalls += requests.size
            val results = if (requests.isEmpty()) emptyList() else core.detectVerificationBatch(requests)
            val batch = requests.indices.associate { requests[it].stage to results[it] }
            if (stopped.get()) return failure()

            if (experiment.searchAdditionalHands) {
                val additionalStartedAt =
                    SystemClock.elapsedRealtime()

                val foundAdditionalHand = hasAdditionalHand(
                    bitmap = bitmap,
                    mainPoints = result.landmarks().single(),
                    mode = additionalSearchMode,
                    precomputed = batch
                )

                Log.i(
                    "HandVerifyTiming",
                    "ค้นหามือเพิ่ม=" +
                            "${SystemClock.elapsedRealtime() - additionalStartedAt} ms"
                )

                if (stopped.get()) return failure()

                if (foundAdditionalHand) {
                    return finish(
                        frame = HandFrameResult(
                            handCount = 2,
                            analysisStartedAtMs = startedAt
                        ),
                        status = HandCaptureStatus.MULTIPLE_HANDS
                    )
                }
            }

            if (experiment.checkRotation) {
                checkStage = "rotated"
                val rotationStartedAt =
                    SystemClock.elapsedRealtime()

                val matrix = Matrix().apply {
                    postRotate(90f)
                }

                val rotateBitmapStartedAt =
                    SystemClock.elapsedRealtimeNanos()

                val rotated = Bitmap.createBitmap(
                    bitmap,
                    0,
                    0,
                    bitmap.width,
                    bitmap.height,
                    matrix,
                    true
                )

                val secondResult = try {
                    core.logVerificationStage(
                        "rotated_bitmap",
                        rotateBitmapStartedAt
                    )
                    detectVerification(rotated, "rotated")
                } finally {
                    if (
                        rotated !== bitmap &&
                        !rotated.isRecycled
                    ) {
                        rotated.recycle()
                    }
                }

                if (stopped.get()) return failure()
                if (secondResult == null) return failure()

                Log.i(
                    "HandVerifyTiming",
                    "ภาพหมุน=" +
                            "${SystemClock.elapsedRealtime() - rotationStartedAt} ms"
                )

                val secondCount =
                    secondResult.landmarks().size

                Log.i(
                    "HandCapture",
                    "B-check: ตรวจภาพหมุน 90 องศา " +
                            "พบมือ=$secondCount"
                )

                if (secondCount > 1) {
                    return finish(
                        frame = HandFrameResult(
                            handCount = secondCount,
                            analysisStartedAtMs = startedAt
                        ),
                        status = HandCaptureStatus.MULTIPLE_HANDS
                    )
                }

                if (secondCount != 1) {
                    Log.w(
                        "HandCapture",
                        "ผลสองแนวไม่สอดคล้อง: ตรวจซ้ำไม่พบมือ"
                    )
                    return failure()
                }

                val originalPoints =
                    result.landmarks().single()

                val rotatedPoints =
                    secondResult.landmarks().single()

                if (
                    originalPoints.size != 21 ||
                    rotatedPoints.size != 21
                ) {
                    return failure()
                }

                val originalBounds = RectF(
                    originalPoints.minOf { it.x() },
                    originalPoints.minOf { it.y() },
                    originalPoints.maxOf { it.x() },
                    originalPoints.maxOf { it.y() }
                )

                // คืนพิกัดจากภาพหมุน 90 องศา
                val restoredBounds = RectF(
                    rotatedPoints.minOf { it.y() },
                    rotatedPoints.minOf { 1f - it.x() },
                    rotatedPoints.maxOf { it.y() },
                    rotatedPoints.maxOf { 1f - it.x() }
                )

                val intersection = RectF(originalBounds)

                val intersectionArea =
                    if (intersection.intersect(restoredBounds)) {
                        intersection.width() *
                                intersection.height()
                    } else {
                        0f
                    }

                val originalArea =
                    originalBounds.width() *
                            originalBounds.height()

                val restoredArea =
                    restoredBounds.width() *
                            restoredBounds.height()

                val unionArea =
                    originalArea + restoredArea -
                            intersectionArea

                val overlap = if (unionArea > 0f) {
                    intersectionArea / unionArea
                } else {
                    0f
                }

                Log.i(
                    "HandCapture",
                    "B-match: กรอบเดิม=$originalBounds, " +
                            "กรอบตรวจซ้ำ=$restoredBounds, " +
                            "ซ้อนทับ=$overlap"
                )

                if (!overlap.isFinite() || overlap < 0.5f) {
                    Log.w(
                        "HandCapture",
                        "ไม่อนุญาตบันทึก: " +
                                "ผลสองแนวระบุตำแหน่งมือไม่ตรงกัน"
                    )
                    return failure()
                }
            }

            finish(
                frame,
                HandCaptureStatus.PASSED_HAND_CHECKS
            )
        } catch (error: Exception) {
            Log.e(
                "HandCapture",
                "ตรวจยืนยันภาพก่อนบันทึกไม่สำเร็จ",
                error
            )
            failure()
        }
    }

    private fun verificationRegions(
        width: Int, height: Int, mode: HandAdditionalSearchMode
    ): List<Pair<String, android.graphics.Rect>> {
        val cropWidth =
            (width * 0.65f).toInt().coerceIn(1, width)

        val cropHeight =
            (height * 0.65f).toInt().coerceIn(1, height)

        val regions =
            if (mode == HandAdditionalSearchMode.TWO_BANDS) {
                if (height >= width) {
                    listOf(
                        "แถบบน" to android.graphics.Rect(
                            0, 0, width, cropHeight
                        ),
                        "แถบล่าง" to android.graphics.Rect(
                            0,
                            height - cropHeight,
                            width,
                            height
                        )
                    )
                } else {
                    listOf(
                        "แถบซ้าย" to android.graphics.Rect(
                            0, 0, cropWidth, height
                        ),
                        "แถบขวา" to android.graphics.Rect(
                            width - cropWidth,
                            0,
                            width,
                            height
                        )
                    )
                }
            } else {
                listOf(
                    "บนซ้าย" to android.graphics.Rect(
                        0, 0, cropWidth, cropHeight
                    ),
                    "บนขวา" to android.graphics.Rect(
                        width - cropWidth,
                        0,
                        width,
                        cropHeight
                    ),
                    "ล่างซ้าย" to android.graphics.Rect(
                        0,
                        height - cropHeight,
                        cropWidth,
                        height
                    ),
                    "ล่างขวา" to android.graphics.Rect(
                        width - cropWidth,
                        height - cropHeight,
                        width,
                        height
                    )
                )
            }

        return regions
    }

    private fun hasAdditionalHand(
        bitmap: Bitmap,
        mainPoints: List<NormalizedLandmark>,
        mode: HandAdditionalSearchMode,
        precomputed: Map<String, HandLandmarkerResult?>
    ): Boolean {
        require(mainPoints.size == 21)
        require(
            mainPoints.all {
                it.x().isFinite() && it.y().isFinite()
            }
        )

        val startedAt = SystemClock.elapsedRealtime()
        val width = bitmap.width
        val height = bitmap.height

        val mainBounds = RectF(
            mainPoints.minOf { it.x() } * width,
            mainPoints.minOf { it.y() } * height,
            mainPoints.maxOf { it.x() } * width,
            mainPoints.maxOf { it.y() } * height
        )

        require(
            mainBounds.width() > 0f &&
                    mainBounds.height() > 0f
        )

        val regions = verificationRegions(width, height, mode)

        Log.i(
            "HandCapture",
            "B-search: วิธี=${mode.label}, " +
                    "พื้นที่=${regions.size}"
        )

        for ((name, region) in regions) {
            check(!stopped.get()) {
                "ยกเลิกการตรวจแล้ว"
            }

            val cropResult = checkNotNull(precomputed["crop_$name"]) {
                "ตรวจพื้นที่ย่อยไม่สำเร็จ"
            }

            Log.i(
                "HandCapture",
                "B-extra: พื้นที่=$name, " +
                        "พบมือ=${cropResult.landmarks().size}"
            )

            if (cropResult.landmarks().size > 1) {
                return true
            }

            for (points in cropResult.landmarks()) {
                require(points.size == 21)
                require(
                    points.all {
                        it.x().isFinite() && it.y().isFinite()
                    }
                )

                val candidate = RectF(
                    region.left +
                            points.minOf { it.x() } * region.width(),
                    region.top +
                            points.minOf { it.y() } * region.height(),
                    region.left +
                            points.maxOf { it.x() } * region.width(),
                    region.top +
                            points.maxOf { it.y() } * region.height()
                )

                require(
                    candidate.width() > 0f &&
                            candidate.height() > 0f
                )

                val candidateArea =
                    candidate.width() * candidate.height()

                val mainArea =
                    mainBounds.width() * mainBounds.height()

                val intersection = RectF(candidate)

                val intersectionArea =
                    if (intersection.intersect(mainBounds)) {
                        intersection.width() *
                                intersection.height()
                    } else {
                        0f
                    }

                val overlap =
                    intersectionArea /
                            minOf(candidateArea, mainArea)

                Log.i(
                    "HandCapture",
                    "B-extra: พื้นที่=$name, " +
                            "กรอบ=$candidate, " +
                            "ซ้อนมือหลัก=$overlap"
                )

                if (overlap < 0.5f) {
                    Log.i(
                        "HandCapture",
                        "B-extra: พบมือเพิ่ม ใช้เวลา=" +
                                "${SystemClock.elapsedRealtime() - startedAt} ms"
                    )
                    return true
                }
            }
        }

        Log.i(
            "HandCapture",
            "B-extra: ไม่พบมือเพิ่มในพื้นที่ที่ตรวจ " +
                    "ใช้เวลา=" +
                    "${SystemClock.elapsedRealtime() - startedAt} ms"
        )

        return false
    }

    fun prepare(): Boolean {
        check(Looper.myLooper() != Looper.getMainLooper()) {
            "ต้องเตรียมตัวตรวจมือบนเธรดเบื้องหลัง"
        }

        if (stopped.get() || initializationFailed) return false
        if (initialized) return true

        try {
            initialized = core.initialize()
        } catch (error: Exception) {
            Log.e(
                "HandFrameAnalyzer",
                "เตรียมตัวตรวจมือไม่สำเร็จ",
                error
            )
        }

        if (!initialized) {
            initializationFailed = true
            deliver(
                HandFrameResult(
                    handCount = 0,
                    error = true
                )
            )
        }

        return initialized && !stopped.get()
    }

    /**
     * 2026-11-25 C7 (user approved): a Camera2 JPEG (sensor-oriented, JPEG_ORIENTATION 0) through the same checks as
     * [analyzeCapturedImage]. The pixel steps match it (decode, rotate upright, ARGB_8888, verifyForCapture); the photo
     * keeps the full 4:3 field of view of the preview, so screen mapping uses the centre-crop rule (Camera2Rules).
     * [bytes] are wiped when decoded. Debug JPEG keeping (captureDiagnostics) is not wired for Camera2 yet.
     */
    fun analyzeCapturedJpeg(bytes: ByteArray, rotation: Int, timestampNs: Long, requestId: Long, lensFacing: Int, mirrorPreview: Boolean) {
        var rawBitmap: Bitmap? = null
        var uprightBitmap: Bitmap? = null
        var inputBitmap: Bitmap? = null
        var handedToMain = false
        try {
            if (stopped.get()) return
            captureBusy.set(true)
            val raw = checkNotNull(android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)) { "อ่าน JPEG จาก Camera2 ไม่สำเร็จ" }
            bytes.fill(0)
            rawBitmap = raw
            val upright = if (rotation == 0) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height,
                Matrix().apply { postRotate(rotation.toFloat()) }, true)
            uprightBitmap = upright
            val input = if (upright.config == Bitmap.Config.ARGB_8888) upright
                else checkNotNull(upright.copy(Bitmap.Config.ARGB_8888, false)) { "แปลงภาพถ่ายเป็น ARGB_8888 ไม่สำเร็จ" }
            inputBitmap = input
            Log.i("HandStillCapture", "ได้รับภาพถ่ายจริง (Camera2): ${input.width}×${input.height}, หมุน=$rotation, raw=${raw.width}x${raw.height}")
            val diagnosticInput = if (core.captureDiagnostics != null) HandDiagnosticInput(
                sampleId = timestampNs, sourceWidth = raw.width, sourceHeight = raw.height, lensFacing = lensFacing,
                rotationApplied = rotation, mirrorApplied = false, crop = "camera2 full frame; pixelCropApplied=false",
                transform = "camera2 jpegOrientation=0 rotation=$rotation", requestId = requestId,
                sourceTimestampNs = timestampNs, analysisWidth = input.width, analysisHeight = input.height
            ) else null
            recycleExcept(input, rawBitmap, uprightBitmap)
            rawBitmap = null; uprightBitmap = null
            logMemory("capture_ready", input)
            if (stopped.get()) return
            val checked = core.withCaptureDiagnostic(diagnosticInput, input) {
                verifyForCapture(bitmap = input)
            }
            core.captureDiagnostics?.complete(requestId, checked)
            if (checked.status != HandCaptureStatus.PASSED_HAND_CHECKS) {
                core.captureDiagnostics?.compareSamePhoto(core, input, requestId, "original", 960)
            }
            val verification = checked.copy(
                frame = checked.frame.copy(camera2Upright = true, camera2Mirror = mirrorPreview),
                requestId = requestId
            )
            HandRejectionEvidence.recordOriginal(diagnosticContext, input, verification)
            mainExecutor.execute {
                try {
                    if (stopped.get()) { if (!input.isRecycled) input.recycle() }
                    else {
                        Log.i("HandCapture", "C: ส่งผลภาพถ่ายจริงเข้าหน้าจอ (Camera2) status=${verification.status}")
                        onCaptureVerification(verification, input)
                    }
                } finally { captureBusy.set(false) }
            }
            handedToMain = true
        } catch (error: Exception) {
            failCapture(error = error, requestId = requestId)
        } finally {
            bytes.fill(0)
            recycleExcept(if (handedToMain) inputBitmap else null, inputBitmap, uprightBitmap, rawBitmap)
        }
    }

    fun analyzePreviewSnap(
        bitmap: Bitmap,
        mirrored: Boolean,
        requestedAtMs: Long,
        lensFacing: Int = -1,
        snapshotCopyMs: Double = 0.0,
        queueMs: Double = 0.0,
        sample: Long = 0L
    ) {
        val epoch = liveEpoch.get()
        var scaled: Bitmap? = null
        var detectorInput: Bitmap? = null
        var resizeMs = 0.0
        var mirrorMs = 0.0
        var detection = HandDetectionTiming(0.0, 0.0, false)
        var rulesStartedAt = 0L

        fun publish(frame: HandFrameResult) {
            val ready = SystemClock.elapsedRealtimeNanos()
            val measured = HandLiveTiming(sample, snapshotCopyMs, queueMs, resizeMs, mirrorMs,
                detection.inputCopyMs, detection.modelMs,
                if (rulesStartedAt == 0L) 0.0 else (ready - rulesStartedAt) / 1_000_000.0, ready)
            deliverLive(frame.copy(liveTiming = measured), epoch)
        }

        try {
            if (stopped.get() || !liveAnalysisEnabled) return
            if (epoch != liveEpoch.get()) return
            if (!prepare()) return

            if (
                stopped.get() ||
                !liveAnalysisEnabled ||
                epoch != liveEpoch.get()
            ) {
                return
            }

            require(!bitmap.isRecycled)

            val viewWidth = bitmap.width
            val viewHeight = bitmap.height

            val scale = minOf(
                1f,
                256f / maxOf(viewWidth, viewHeight)
            )

            val targetWidth =
                maxOf(1, (viewWidth * scale).toInt())

            val targetHeight =
                maxOf(1, (viewHeight * scale).toInt())

            val resizeStartedAt = SystemClock.elapsedRealtimeNanos()
            val small =
                if (
                    targetWidth == viewWidth &&
                    targetHeight == viewHeight
                ) {
                    bitmap
                } else {
                    Bitmap.createScaledBitmap(
                        bitmap,
                        targetWidth,
                        targetHeight,
                        true
                    )
                }

            resizeMs = (SystemClock.elapsedRealtimeNanos() - resizeStartedAt) / 1_000_000.0
            scaled = small

            // ต้นทางพรีวิวไม่ต้องถือไว้เมื่อได้ภาพย่อแล้ว
            if (small !== bitmap && !bitmap.isRecycled) {
                bitmap.recycle()
            }

            // คืนภาพจาก mirror ก่อนให้โมเดลแยกข้างมือ
            val mirrorStartedAt = SystemClock.elapsedRealtimeNanos()
            val input = if (mirrored) {
                val matrix = Matrix().apply {
                    setScale(-1f, 1f)
                }

                Bitmap.createBitmap(
                    small,
                    0,
                    0,
                    small.width,
                    small.height,
                    matrix,
                    false
                )
            } else {
                small
            }

            mirrorMs = (SystemClock.elapsedRealtimeNanos() - mirrorStartedAt) / 1_000_000.0
            detectorInput = input
            // Dimensions remain available after the owned bitmap is recycled by MPImage.
            val inputWidth = input.width
            val inputHeight = input.height

            if (input !== small && !small.isRecycled) {
                small.recycle()
            }

            if (
                stopped.get() ||
                !liveAnalysisEnabled ||
                epoch != liveEpoch.get()
            ) {
                return
            }

            val modelStartedAt =
                SystemClock.elapsedRealtime()

            val diagnosticInput = if (core.captureDiagnostics != null) HandDiagnosticInput(
                sampleId = requestedAtMs,
                sourceWidth = viewWidth,
                sourceHeight = viewHeight,
                lensFacing = lensFacing,
                rotationApplied = 0,
                mirrorApplied = mirrored,
                analysisWidth = input.width,
                analysisHeight = input.height,
                crop = "PreviewView visible bitmap=(0,0)-($viewWidth,$viewHeight); viewport baked into snapshot",
                transform = "Camera2 TextureView snapshot (view pixels); upright provided by the preview view"
            ) else null
            val result = core.detect(input, diagnosticInput,
                transferInputOwnership = true, timing = { detection = it })
            rulesStartedAt = SystemClock.elapsedRealtimeNanos()

            Log.i(
                "HandSnap",
                "ตรวจภาพพรีวิว=" +
                        "${SystemClock.elapsedRealtime() - modelStartedAt} ms, " +
                        "ภาพเข้าโมเดล=${inputWidth}×${inputHeight}, " +
                        "มือ=${result?.landmarks()?.size ?: -1}"
            )

            if (result == null) {
                publish(
                    HandFrameResult(
                        handCount = 0,
                        error = true,
                        analysisStartedAtMs = requestedAtMs
                )
            )
                return
            }

            val landmarks = result.landmarks()

            val sides = landmarks.indices.map { index ->
                val category = result.handedness()
                    .getOrNull(index)
                    ?.maxByOrNull { it.score() }

                HandSideRules.classify(
                    category?.categoryName(),
                    category?.score() ?: Float.NaN
                )
            }

            val poses = landmarks.indices.map { index ->
                result.worldLandmarks()
                    .getOrNull(index)
                    ?.let {
                        HandPoseRules.classify(it, imagePoints = landmarks[index],
                            imageWidth = inputWidth, imageHeight = inputHeight)
                    } ?: HandPose.UNKNOWN
            }

            val facings = landmarks.mapIndexed { index, points ->
                HandFacingRules.classify(
                    imageScore = HandFacingRules.measureImage(
                        points,
                        inputWidth,
                        inputHeight
                    ),
                    handSide = sides[index]
                )
            }

            if (com.example.facehandscanner.BuildConfig.DEBUG) runCatching {
                landmarks.indices.forEach { index ->
                    runCatching { logHandTiltStudy("live", index, landmarks[index], result.worldLandmarks().getOrNull(index), inputWidth, inputHeight) }
                }
            }

            core.captureDiagnostics?.previewDecision(requestedAtMs, sides, poses, facings)
            val frame = HandFrameResult(
                    handCount = landmarks.size,
                    analysisStartedAtMs = requestedAtMs,
                    handSides = sides,
                    handPoses = poses,
                    handFacings = facings,
                    palmCorrections = landmarks.map { points ->
                        HandPalmDirectionRules.measure(points.map { HandPalmDirectionRules.Point(it.x(),it.y(),it.z()) }, inputWidth, inputHeight)
                    },
                    palmTiltDegrees = facings.indices.map { index ->
                        HandPalmAngleRules.fromNormalCosine(result.worldLandmarks().getOrNull(index)?.let { HandFacingRules.measure(it) })
                    },
                    handPoints = landmarks.map { points ->
                        points.map { point ->
                            val x = if (mirrored) {
                                1f - point.x()
                            } else {
                                point.x()
                            }

                            PointF(
                                x * viewWidth,
                                point.y() * viewHeight
                            )
                        }
                    },
                    imageWidth = viewWidth,
                    imageHeight = viewHeight,
                    viewSpace = true
                )
            logHandRoll("live", frame)
            publish(frame)
        } catch (error: Exception) {
            Log.e(
                "HandSnap",
                "ตรวจภาพพรีวิวไม่สำเร็จ",
                error
            )

            publish(
                HandFrameResult(
                    handCount = 0,
                    error = true,
                    analysisStartedAtMs = requestedAtMs
                )
            )
        } finally {
            recycleExcept(
                null,
                detectorInput,
                scaled,
                bitmap
            )
        }
    }

    private fun failCapture(
        error: Exception,
        requestId: Long = 0L
    ) {
        captureRequested.set(false)

        Log.e(
            "HandCapture",
            "ตรวจยืนยันล้มเหลว ส่งสถานะผิดพลาดกลับหน้าจอ",
            error
        )

        val failure = HandCaptureVerification(
            frame = HandFrameResult(
                handCount = 0,
                error = true
            ),
            status = HandCaptureStatus.ERROR,
            requestId = requestId
        )

        mainExecutor.execute {
            try {
                if (!stopped.get()) {
                    onCaptureVerification(failure, null)
                }
            } finally {
                captureBusy.set(false)
            }
        }
    }

    private fun deliverLive(
        result: HandFrameResult,
        epoch: Long
    ) {
        mainExecutor.execute {
            val callbackStarted = SystemClock.elapsedRealtimeNanos()
            val now = SystemClock.elapsedRealtime()
            val deliver = !stopped.get() && liveAnalysisEnabled && epoch == liveEpoch.get()
            try {
                if (deliver) onResult(result)
            } finally {
                result.liveTiming?.let { t ->
                    Log.i("HandLiveTiming", "sample=${t.sample} imageAtMs=${result.analysisStartedAtMs} " +
                        "copyMs=${t.previewCopyMs} resizeMs=${t.resizeMs} mirrorMs=${t.mirrorMs} " +
                        "queueMs=${t.queueMs} detectorCopyMs=${t.detectorCopyMs} modelMs=${t.modelMs} " +
                        "rulesMs=${t.rulesMs} deliveryMs=${(callbackStarted - t.readyAtNanos) / 1_000_000.0} " +
                        "callbackMs=${(SystemClock.elapsedRealtimeNanos() - callbackStarted) / 1_000_000.0} " +
                        "ageMs=${now - result.analysisStartedAtMs} hands=${result.handCount} error=${result.error} " +
                        "fresh=${HandLivePolicy.isFresh(result.analysisStartedAtMs, now)} delivered=$deliver")
                }
            }
        }
    }

    private fun deliver(result: HandFrameResult) {
        mainExecutor.execute {
            if (!stopped.get()) {
                onResult(result)
            }
        }
    }

    private fun recycleExcept(
        retained: Bitmap?,
        vararg candidates: Bitmap?
    ) {
        candidates
            .filterNotNull()
            .distinct()
            .forEach { bitmap ->
                if (
                    bitmap !== retained &&
                    !bitmap.isRecycled
                ) {
                    bitmap.recycle()
                }
            }
    }

    // เป็นค่าที่อ่าน ณ จุดนี้ ไม่ใช่ peak ของ process ทั้งรอบ
    // Java heap และ native allocator ต้องไม่บวกแทน RAM รวม
    private fun logMemory(
        stage: String,
        bitmap: Bitmap?
    ) {
        val runtime = Runtime.getRuntime()

        val bitmapBytes =
            if (bitmap != null && !bitmap.isRecycled) {
                bitmap.allocationByteCount.toLong()
            } else {
                0L
            }

        Log.i(
            "HandPipelineMemory",
            "stage=$stage " +
                    "javaUsedBytes=" +
                    "${runtime.totalMemory() - runtime.freeMemory()} " +
                    "nativeAllocatedBytes=" +
                    "${Debug.getNativeHeapAllocatedSize()} " +
                    "bitmapBytes=$bitmapBytes"
        )
    }

    fun stop() {
        stopped.set(true)
        captureRequested.set(false)
    }

    override fun close() {
        stop()
    }
}
