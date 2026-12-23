package com.example.facehandscanner.camera

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker

/**
 * 2026-11-20, ML Kit -> MediaPipe Face. Step A logged both; step B uses the MediaPipe head pose for the photo
 * pose check (ML Kit pose is the fallback when MediaPipe fails): runs MediaPipe Face Landmarker
 * (face_accessories/face_landmarker.task, Apache 2.0, see FACE_LANDMARKER_NOTICE.md) on the same upright photo as
 * ML Kit and logs both side by side, so later steps can be calibrated from real numbers. Any failure is logged and
 * swallowed.
 */
/** Head angles in ML Kit's convention (degrees): yaw Y, pitch X (positive = looking up), roll Z. */
internal data class FaceMeshPose(val yaw: Float, val pitch: Float, val roll: Float)

/**
 * MediaPipe's facial transformation matrix (column-major 4x4) to ML Kit-style Euler angles.
 * 2026-11-20 Tecno live poses (straight, up, turn L/R, tilt L/R): yaw/pitch/roll within 2.5 deg of ML Kit except one
 * roll (8.7 vs 1.0); MediaPipe's raw pitch has the opposite sign, so it is negated here. build/mediapipe-face-20261120.
 */
/** What the photo pipeline uses from MediaPipe; null fields fall back to ML Kit. Set only when MediaPipe saw exactly one face. */
internal data class FaceMeshObservation(val pose: FaceMeshPose?, val firstEye: FaceEyePoint?, val secondEye: FaceEyePoint?,
    val blinkLeft: Float? = null, val blinkRight: Float? = null,
    /** Step E1: one landmark bounding box per MediaPipe face (up to 2), photo pixels. Empty = MediaPipe saw no face. */
    val faceBoxes: List<FaceBox> = emptyList(),
    /** 2026-11-24 D3-5: lens reflection per eye (image-left, image-right) when MediaPipe saw one face with iris points. */
    val lensLeft: FaceLensReflection? = null, val lensRight: FaceLensReflection? = null,
    /** 2026-12-17: MediaPipe FACE_OVAL ring in photo pixels, only when MediaPipe saw exactly one face. */
    val faceOutline: List<FaceEyePoint>? = null)

/**
 * 2026-11-20 step D2: eyes open enough from MediaPipe eyeBlink blendshapes (0 open .. 1 closed).
 * Tecno, 72 faces (replay + every live shot today): open eyes mean <= 0.304 (max eye 0.385, looking down slightly);
 * user-labelled fails: smile-squint 0.38 / 0.48, half-open 0.38 (one eye 0.51), closed 0.64 / 0.76.
 * NOT_OPEN when the two-eye mean >= 0.34 or either eye >= 0.55 (one eye closed). Margin ~0.04 each side: tune with data.
 */
internal object FaceMeshEyeOpenRules {
    const val MEAN_MAX = .34f
    const val SINGLE_MAX = .55f
    enum class Status { OPEN, NOT_OPEN, UNKNOWN }
    fun assess(blinkLeft: Float?, blinkRight: Float?): Status {
        if (blinkLeft == null || blinkRight == null || !blinkLeft.isFinite() || !blinkRight.isFinite() ||
            blinkLeft !in 0f..1f || blinkRight !in 0f..1f) return Status.UNKNOWN
        return if ((blinkLeft + blinkRight) / 2 >= MEAN_MAX || maxOf(blinkLeft, blinkRight) >= SINGLE_MAX) Status.NOT_OPEN else Status.OPEN
    }
}

/**
 * 2026-11-20 step C: eye centre = FaceMesh iris centre (468 image-left, 473 image-right), in photo pixels.
 * Image-left first, the same order as ML Kit LEFT_EYE/RIGHT_EYE on these upright photos.
 * The eyelid-hair band (0.03-0.20 eye distances above the centre) was tuned on ML Kit eye points. Vertical offset
 * from ML Kit over 37 Tecno faces: iris median ~0 (-0.05..+0.04, aswan -0.10); eye-corner midpoint +0.025 lower
 * (up to +0.07, more when looking up), which moved the band off a fringe on the lid (live 18:06, saved3.png). So iris.
 */
internal object FaceMeshEyeRules {
    const val IRIS_IMG_LEFT = 468; const val IRIS_IMG_RIGHT = 473
    fun centres(count: Int, x: (Int) -> Float, y: (Int) -> Float, width: Int, height: Int): Pair<FaceEyePoint, FaceEyePoint>? {
        if (count <= maxOf(IRIS_IMG_LEFT, IRIS_IMG_RIGHT) || width <= 0 || height <= 0) return null
        fun pt(i: Int): FaceEyePoint? {
            val px = x(i) * width; val py = y(i) * height
            return if (px.isFinite() && py.isFinite()) FaceEyePoint(px, py) else null
        }
        val first = pt(IRIS_IMG_LEFT) ?: return null
        val second = pt(IRIS_IMG_RIGHT) ?: return null
        return first to second
    }
}

internal object FaceMeshPoseRules {
    fun fromMatrix(m: FloatArray): FaceMeshPose? {
        if (m.size < 16 || m.any { !it.isFinite() }) return null
        fun r(row: Int, col: Int) = m[col * 4 + row].toDouble()
        val pitch = -Math.toDegrees(kotlin.math.atan2(r(2, 1), r(2, 2)))
        val yaw = Math.toDegrees(kotlin.math.asin((-r(2, 0)).coerceIn(-1.0, 1.0)))
        val roll = Math.toDegrees(kotlin.math.atan2(r(1, 0), r(0, 0)))
        return FaceMeshPose(yaw.toFloat(), pitch.toFloat(), roll.toFloat())
    }
}

internal class FaceMeshShadow(private val context: Context) : AutoCloseable {
    companion object {
        const val ASSET = "face_accessories/face_landmarker.task"
        const val SHA256 = "64184e229b263107bc2b804c6625db1341ff2bb731874b0bcc2fe6544e0bc9ff"
        // FaceMesh indices. "Image-left eye" = subject's right eye on an unmirrored photo.
        private const val IMG_LEFT_OUTER = 33; private const val IMG_LEFT_INNER = 133
        private const val IMG_RIGHT_INNER = 362; private const val IMG_RIGHT_OUTER = 263
        private const val IRIS_IMG_LEFT = FaceMeshEyeRules.IRIS_IMG_LEFT; private const val IRIS_IMG_RIGHT = FaceMeshEyeRules.IRIS_IMG_RIGHT
        private val FACE_OVAL = intArrayOf(10,338,297,332,284,251,389,356,454,323,361,288,397,365,379,378,400,377,152,148,176,149,150,136,172,58,132,93,234,127,162,21,54,103,67,109)
    }
    private var landmarker: FaceLandmarker? = null
    private var closed = false

    // 2026-11-27: allow photo models to load before the first still capture.
    @Synchronized
    fun prepare(): Boolean {
        if (closed) return false
        return try { load(); true }
        catch (_: Exception) { false }
        catch (_: LinkageError) { false }
    }

    private fun load(): FaceLandmarker {
        landmarker?.let { return it }
        check(!closed)
        val bytes = com.example.facehandscanner.core.ModelAssets.map(context.assets, ASSET)
        check(com.example.facehandscanner.core.ModelAssets.sha256(bytes) == SHA256) { "Face landmarker checksum mismatch" }
        val options = FaceLandmarker.FaceLandmarkerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetBuffer(bytes).setDelegate(Delegate.CPU).build())
            .setRunningMode(RunningMode.IMAGE)
            .setNumFaces(2)
            .setOutputFaceBlendshapes(true)
            .setOutputFacialTransformationMatrixes(true)
            .build()
        val created = synchronized(MediaPipeLifecycle.lock) { FaceLandmarker.createFromOptions(context.applicationContext, options) }
        landmarker = created
        return created
    }

    @Synchronized
    /** The single MediaPipe face's pose and eye centres, or null when MediaPipe failed or did not see exactly one face. */
    // 2026-11-27: accept the ML Kit count so MediaPipe can run before ML Kit completes.
    fun observe(image: Bitmap, mlkitFaceCount: Int?, trace: FacePoseCaptureTrace?): FaceMeshObservation? {
        val started = android.os.SystemClock.elapsedRealtime()
        var pose: FaceMeshPose? = null
        var eyes: Pair<FaceEyePoint, FaceEyePoint>? = null
        var blinks: Pair<Float?, Float?>? = null
        var boxes: List<FaceBox>? = null
        var lens: Pair<FaceLensReflection?, FaceLensReflection?>? = null
        var faceOutline: List<FaceEyePoint>? = null
        val line = runCatching {
            // Not closed on purpose: MPImage.close() recycles the bitmap, which the photo pipeline still owns.
            val result = load().detect(BitmapImageBuilder(image).build())
            val w = image.width; val h = image.height
            val faces = result.faceLandmarks()
            boxes = faces.map { lm -> FaceBox(lm.minOf { it.x() } * w, lm.minOf { it.y() } * h, lm.maxOf { it.x() } * w, lm.maxOf { it.y() } * h) }
            val sb = StringBuilder("mpFaces=${faces.size} mlkitFaces=${mlkitFaceCount ?: "parallel"} ms=${android.os.SystemClock.elapsedRealtime() - started} photo=${w}x$h")
            faces.firstOrNull()?.let { lm ->
                val xs = lm.map { it.x() * w }; val ys = lm.map { it.y() * h }
                val box = "${xs.min().toInt()},${ys.min().toInt()},${xs.max().toInt()},${ys.max().toInt()}"
                fun pt(i: Int) = "%.1f,%.1f".format(lm[i].x() * w, lm[i].y() * h)
                fun mid(a: Int, b: Int) = "%.1f,%.1f".format((lm[a].x() + lm[b].x()) / 2 * w, (lm[a].y() + lm[b].y()) / 2 * h)
                sb.append(" mpBox=$box mpEyeImgL=${mid(IMG_LEFT_OUTER, IMG_LEFT_INNER)} mpEyeImgR=${mid(IMG_RIGHT_INNER, IMG_RIGHT_OUTER)}")
                if (faces.size == 1) {
                    eyes = FaceMeshEyeRules.centres(lm.size, { lm[it].x() }, { lm[it].y() }, w, h)
                    if (lm.size >= 468) faceOutline = FACE_OVAL.map { FaceEyePoint(lm[it].x() * w, lm[it].y() * h) }
                }
                if (lm.size > IRIS_IMG_RIGHT) sb.append(" mpIrisImgL=${pt(IRIS_IMG_LEFT)} mpIrisImgR=${pt(IRIS_IMG_RIGHT)}")
                sb.append(" mpNoseTip=${pt(1)} mpMouthL=${pt(61)} mpMouthR=${pt(291)} mpChin=${pt(152)}")
                result.facialTransformationMatrixes().orElse(null)?.firstOrNull()?.let { m ->
                    sb.append(" mpMatrix=" + m.joinToString(",") { "%.4f".format(it) })
                    val p = FaceMeshPoseRules.fromMatrix(m)
                    if (faces.size == 1) pose = p
                    sb.append(" mpYaw=${p?.yaw} mpPitch=${p?.pitch} mpRoll=${p?.roll}")
                }
                result.faceBlendshapes().orElse(null)?.firstOrNull()?.let { bs ->
                    fun score(name: String) = bs.firstOrNull { it.categoryName() == name }?.score()
                    sb.append(" mpBlinkL=${score("eyeBlinkLeft")} mpBlinkR=${score("eyeBlinkRight")}")
                    if (faces.size == 1) blinks = score("eyeBlinkLeft") to score("eyeBlinkRight")
                    // Step D1 (log only): more eye blendshapes for the eye-open calibration.
                    sb.append(" mpSquintL=${score("eyeSquintLeft")} mpSquintR=${score("eyeSquintRight")} mpWideL=${score("eyeWideLeft")} mpWideR=${score("eyeWideRight")}")
                }
                fun p(i: Int) = FaceEyePoint(lm[i].x() * w, lm[i].y() * h)
                val luma = { x: Int, y: Int -> val c = image.getPixel(x, y)
                    ((299 * ((c shr 16) and 255) + 587 * ((c shr 8) and 255) + 114 * (c and 255)) / 1000) }
                // 2026-11-24 D3-5 (user approved): the lens measure now feeds a decision, so it runs in every build.
                val lensMs = android.os.SystemClock.elapsedRealtime()
                if (faces.size == 1 && lm.size > 477) lens = runCatching {
                    FaceLensReflectionStudy.measure(luma, w, h, p(FaceEyeClarityStudy.LEFT_CORNERS.first), p(FaceEyeClarityStudy.LEFT_CORNERS.second),
                        FaceLensReflectionStudy.LEFT_BROW.map(::p), p(468)) to
                    FaceLensReflectionStudy.measure(luma, w, h, p(FaceEyeClarityStudy.RIGHT_CORNERS.first), p(FaceEyeClarityStudy.RIGHT_CORNERS.second),
                        FaceLensReflectionStudy.RIGHT_BROW.map(::p), p(473))
                }.getOrNull()
                val lensTook = android.os.SystemClock.elapsedRealtime() - lensMs
                // Step D1 (log only): iris measurements for the hazy-glasses study. Image-left eye = iris 468 + contour 469-472.
                if (faces.size == 1 && lm.size > 477) trace?.event("mediapipe_eye_study") {
                    val left = FaceIrisStudy.measure(luma, w, h, p(468), (469..472).map(::p))
                    val right = FaceIrisStudy.measure(luma, w, h, p(473), (474..477).map(::p))
                    // Step D3-2 (log only): lid sharpness and catchlight per eye.
                    val clearL = FaceEyeClarityStudy.measure(luma, w, h, p(FaceEyeClarityStudy.LEFT_CORNERS.first), p(FaceEyeClarityStudy.LEFT_CORNERS.second),
                        FaceEyeClarityStudy.LEFT_LID.map(::p), p(468), (469..472).map(::p))
                    val clearR = FaceEyeClarityStudy.measure(luma, w, h, p(FaceEyeClarityStudy.RIGHT_CORNERS.first), p(FaceEyeClarityStudy.RIGHT_CORNERS.second),
                        FaceEyeClarityStudy.RIGHT_LID.map(::p), p(473), (474..477).map(::p))
                    "lensL=[${lens?.first}] lensR=[${lens?.second}] lensMs=$lensTook " +
                    "clarityL=[$clearL] clarityR=[$clearR] " +
                    "imgL=[$left] imgR=[$right] glareL=${FaceIrisGlareRules.glare(left)} glareR=${FaceIrisGlareRules.glare(right)} " +
                        "glareWouldReject=${FaceIrisGlareRules.wouldReject(left, right)} glareHighMin=${FaceIrisGlareRules.HIGH_MIN} glareGapMin=${FaceIrisGlareRules.GAP_MIN} decisionUsed=false"
                }
            }
            sb.append(" poseUsed=${pose != null} eyesUsed=${eyes != null}").toString()
        }.getOrElse { "error=${it.javaClass.simpleName} ms=${android.os.SystemClock.elapsedRealtime() - started} decisionUsed=false" }
        trace?.event("mediapipe_face_shadow") { line }
        android.util.Log.i("FaceMeshShadow", line)
        // null only when MediaPipe failed; a run that saw no face returns empty boxes.
        val seen = boxes ?: return null
        return FaceMeshObservation(pose, eyes?.first, eyes?.second, blinks?.first, blinks?.second, seen, lens?.first, lens?.second, faceOutline)
    }

    @Synchronized
    override fun close() {
        closed = true
        release()
    }

    @Synchronized
    fun release() {
        synchronized(MediaPipeLifecycle.lock) { landmarker?.close() }
        landmarker = null
    }
}
