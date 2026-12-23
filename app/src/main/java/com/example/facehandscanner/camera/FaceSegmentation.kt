package com.example.facehandscanner.camera

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.ByteBufferExtractor
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.imagesegmenter.ImageSegmenter
import kotlin.math.roundToInt

/** MediaPipe graphs (hands, segmenter) share one native runtime; create/close them one at a time. */
internal object MediaPipeLifecycle { val lock = Any() }

/**
 * Commercial-use replacement for the CelebAMask-HQ face parser (2026-11-17).
 * Model: MediaPipe SelfieMulticlass 256x256, Apache License 2.0 (Google model card, see
 * face_accessories/SELFIE_MULTICLASS_NOTICE.md). Classes: 0 background, 1 hair, 2 body skin, 3 face skin,
 * 4 clothes, 5 others/accessories. The portrait is stretched to 256x256 exactly like the old parser input,
 * so grid geometry uses the same portrait width/height ratio.
 */
internal class FaceSegmentation(private val context: Context) : AutoCloseable {
    companion object {
        const val SIZE = 256
        const val ASSET = "face_accessories/selfie_multiclass_256x256.tflite"
        const val SHA256 = "c6748b1253a99067ef71f7e26ca71096cd449baefa8f101900ea23016507e0e0"
        const val BACKGROUND = 0; const val HAIR = 1; const val BODY_SKIN = 2; const val FACE_SKIN = 3
        const val CLOTHES = 4; const val ACCESSORY = 5
    }
    private var segmenter: ImageSegmenter? = null
    private var closed = false

    private fun load(trace: FacePoseCaptureTrace?): ImageSegmenter {
        segmenter?.let { trace?.event("model_cache") { "group=segmenter state=cached loadCalls=0" }; return it }
        trace?.event("model_cache") { "group=segmenter state=cold loadCalls=1" }
        check(!closed)
        val bytes = trace.timed("segment.asset_read") { com.example.facehandscanner.core.ModelAssets.map(context.assets, ASSET) }
        val digest = trace.timed("segment.checksum") { com.example.facehandscanner.core.ModelAssets.sha256(bytes) }
        check(digest == SHA256) { "Segmenter checksum mismatch" }
        val options = ImageSegmenter.ImageSegmenterOptions.builder()
            // 2026-12-23: a model buffer is kept after close() (+15.6 MB per cycle).
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(ASSET).setDelegate(Delegate.CPU).build())
            .setRunningMode(RunningMode.IMAGE)
            .setOutputCategoryMask(true)
            .setOutputConfidenceMasks(false)
            .build()
        // 2026-11-27 TEST BUILDS ONLY: checkpoint SelfieMulticlass allocation around session creation.
        if (com.example.facehandscanner.BuildConfig.DEBUG) com.example.facehandscanner.core.DebugMemory.log("face_selfie_seg_before_load")
        val created = trace.timed("segment.session_create") {
            synchronized(MediaPipeLifecycle.lock) { ImageSegmenter.createFromOptions(context.applicationContext, options) }
        }
        // 2026-11-27 TEST BUILDS ONLY: record memory after the cold session load.
        if (com.example.facehandscanner.BuildConfig.DEBUG) com.example.facehandscanner.core.DebugMemory.log("face_selfie_seg_after_load")
        segmenter = created
        return created
    }

    @Synchronized
    fun prepare(): Boolean = try { load(null); true } catch (_: Exception) { false } catch (_: LinkageError) { false }

    /** Category labels (0..5) for [portrait] stretched to SIZE x SIZE, row-major. */
    @Synchronized
    fun labels(source: FacePixelSource, portrait: FacePixelRegion, trace: FacePoseCaptureTrace? = null): ByteArray {
        val model = trace.timed("segment.prepare") { load(trace) }
        val bitmap = trace.timed("segment.roi_input") {
            val rgb = FacePixelSampling.rgbTensor(source, portrait, SIZE)
            val plane = SIZE * SIZE
            val pixels = IntArray(plane) { i ->
                fun c(k: Int) = (rgb[k * plane + i] * 255f).roundToInt().coerceIn(0, 255)
                (0xff shl 24) or (c(0) shl 16) or (c(1) shl 8) or c(2)
            }
            Bitmap.createBitmap(pixels, SIZE, SIZE, Bitmap.Config.ARGB_8888)
        }
        val image = BitmapImageBuilder(bitmap).build()
        try {
            val result = trace.timed("segment.inference") { model.segment(image) }
            // 2026-11-27 TEST BUILDS ONLY: checkpoint memory after SelfieMulticlass inference.
            if (com.example.facehandscanner.BuildConfig.DEBUG) com.example.facehandscanner.core.DebugMemory.log("face_selfie_seg_after_run")
            val mask = result.categoryMask().orElseThrow { IllegalStateException("No category mask") }
            try {
                check(mask.width == SIZE && mask.height == SIZE) { "Unexpected mask ${mask.width}x${mask.height}" }
                val buffer = ByteBufferExtractor.extract(mask)
                val labels = ByteArray(SIZE * SIZE)
                buffer.rewind(); buffer.get(labels)
                check(labels.all { (it.toInt() and 255) in 0..5 }) { "Unexpected segmenter label" }
                return labels
            } finally { mask.close() }
        } finally { image.close() }
    }

    @Synchronized
    override fun close() {
        closed = true
        release()
    }

    @Synchronized
    fun release() {
        synchronized(MediaPipeLifecycle.lock) { segmenter?.close() }
        segmenter = null
    }
}

/** Fractions of each segmenter class inside the same face boxes the visibility rules use. */
internal data class FaceSegmentMeasure(
    val eyeLeft: DoubleArray, val eyeRight: DoubleArray, val nose: DoubleArray, val mouth: DoubleArray,
    val cheekLeft: DoubleArray, val cheekRight: DoubleArray, val jawLeft: DoubleArray, val jawRight: DoubleArray,
    val whole: DoubleArray,
    /** Band over each upper eyelid, between the eye core and the brow; hair here rejects (LID_HAIR_MIN, 2026-11-20). */
    val lidLeft: DoubleArray? = null, val lidRight: DoubleArray? = null,
    /** Hair fraction in the same lid bands from the MediaPipe Hair Segmenter (null if it was unavailable). */
    val hairModelLidLeft: Double? = null, val hairModelLidRight: Double? = null,
    val outlineUsed: Boolean = false
) {
    fun describe(): String {
        fun f(n: String, a: DoubleArray) = "$n=" + a.joinToString(",") { "%.3f".format(it) }
        return listOf(f("eyeL",eyeLeft), f("eyeR",eyeRight), f("nose",nose), f("mouth",mouth), f("cheekL",cheekLeft),
            f("cheekR",cheekRight), f("jawL",jawLeft), f("jawR",jawRight), f("whole",whole)).joinToString(" ") +
            (if (lidLeft != null && lidRight != null) " " + f("lidL",lidLeft) + " " + f("lidR",lidRight) else "") +
            " hairModelLidL=$hairModelLidLeft hairModelLidR=$hairModelLidRight" +
            " outline=$outlineUsed" +
            " order=bg,hair,bodySkin,faceSkin,clothes,accessory"
    }
}

/**
 * Decisions from [FaceSegmentMeasure] (2026-11-17). Device replay build/model-swap-20261117/replay-shadow.json:
 * visible faces (3 bare, 5 hijab, 1 hood) had face skin 0.85-1.00 in the nose and mouth boxes, cover (hair+clothes+
 * accessory) at most 0.14 on a cheek and 0.18 on the jaw, and no hair in the eye cores. Synthetic patches read
 * mouth face skin 0.13, cheek cover 0.94-1.00 and jaw cover 0.91-0.96. Background is never counted as cover.
 * Hair over an eye keeps the old parser threshold (0.12 of the eye core); no real hair-over-eye photo has been
 * measured with this model yet. Few samples: re-check with live captures.
 */
internal object FaceSegmentRules {
    const val FACE_SKIN_MIN = .50
    const val CHEEK_COVER_MAX = .45
    const val JAW_COVER_MAX = .45
    /**
     * 2026-11-18: cloth/accessory alone on a cheek or jaw box. Every should-pass photo (3 bare, 5 hijab, 1 hood
     * replays; 4 live) read at most 0.18 (hood jaw), all of it cloth; a real cloth over one cheek read 0.50, which
     * passed the combined 0.45 only narrowly. Hair keeps the combined 0.45 so a beard (if labelled hair) is not
     * rejected more easily. build/live-segment-20261118/live-logcat.txt
     */
    const val CLOTH_COVER_MAX = .30
    const val EYE_HAIR_MIN = .12
    /**
     * 2026-11-20 policy: hair may be long but must not lie on the eye, including the upper eyelid. Tecno Spark 40 5G
     * live: fringe on the lid read 0.11-0.29 in the lid band (eye cores <= 0.04); hair up, glasses and 34 replay
     * photos read 0.00. build/eyelid-20261120.
     */
    const val LID_HAIR_MIN = .05
    const val EYE_VISIBLE_MIN = .50
    const val EYE_DETAIL_SKIN_MIN = .80

    fun cover(a: DoubleArray) = a[FaceSegmentation.HAIR] + a[FaceSegmentation.CLOTHES] + a[FaceSegmentation.ACCESSORY]
    fun cloth(a: DoubleArray) = a[FaceSegmentation.CLOTHES] + a[FaceSegmentation.ACCESSORY]
    private fun visible(a: DoubleArray) = a[FaceSegmentation.FACE_SKIN] + a[FaceSegmentation.ACCESSORY]

    fun eyes(m: FaceSegmentMeasure): FaceEyeStatus = when {
        listOf(m.eyeLeft, m.eyeRight).any { it[FaceSegmentation.HAIR] >= EYE_HAIR_MIN } -> FaceEyeStatus.HAIR
        listOfNotNull(m.lidLeft, m.lidRight).any { it[FaceSegmentation.HAIR] >= LID_HAIR_MIN } -> FaceEyeStatus.HAIR
        // 2026-11-20: either model seeing hair on a lid rejects (user decision "ใช้ร่วมกัน").
        listOfNotNull(m.hairModelLidLeft, m.hairModelLidRight).any { it >= LID_HAIR_MIN } -> FaceEyeStatus.HAIR
        listOf(m.eyeLeft, m.eyeRight).any { visible(it) < EYE_VISIBLE_MIN } -> FaceEyeStatus.UNCLEAR
        else -> FaceEyeStatus.READY
    }

    /** Both eye cores show face skin, not hair or cloth; openness still needs the independent eye-open scores. */
    fun eyeAreaClear(m: FaceSegmentMeasure): Boolean = listOf(m.eyeLeft, m.eyeRight).all {
        it[FaceSegmentation.FACE_SKIN] >= EYE_DETAIL_SKIN_MIN && it[FaceSegmentation.HAIR] < EYE_HAIR_MIN
    }

    fun issue(m: FaceSegmentMeasure): FaceHairIssue? = when {
        m.nose[FaceSegmentation.FACE_SKIN] < FACE_SKIN_MIN || m.mouth[FaceSegmentation.FACE_SKIN] < FACE_SKIN_MIN -> FaceHairIssue.LOWER_FACE
        maxOf(cover(m.cheekLeft), cover(m.cheekRight)) > CHEEK_COVER_MAX ||
            maxOf(cover(m.jawLeft), cover(m.jawRight)) > JAW_COVER_MAX ||
            listOf(m.cheekLeft, m.cheekRight, m.jawLeft, m.jawRight).any { cloth(it) > CLOTH_COVER_MAX } -> FaceHairIssue.OUTLINE
        else -> null
    }
}

internal object FaceSegmentMeasureRules {
    /** [first]/[second] are eye centres in upright photo pixels; [eyes] supplies the rotated eye cores.
     * 2026-12-17: cheek/jaw boxes count only cells inside the MediaPipe face oval ([outline]) when available; head-down
     * photos put the outer jaw box on the collar (build/face-pose-dim-ear-20261217). */
    fun measure(labels: ByteArray, portrait: FacePixelRegion, eyes: FaceEyeRegions, outline: List<FaceEyePoint>? = null): FaceSegmentMeasure? {
        val size = FaceSegmentation.SIZE
        if (labels.size != size * size || portrait.width() <= 0 || portrait.height() <= 0) return null
        val outlineValid = outline != null && outline.size >= 8 && outline.all { it.x.isFinite() && it.y.isFinite() }
        fun inOutline(x: Int, y: Int): Boolean {
            if (!outlineValid) return true
            val px = portrait.left + (x + .5) * portrait.width() / size
            val py = portrait.top + (y + .5) * portrait.height() / size
            var inside = false
            var j = outline!!.lastIndex
            for (i in outline.indices) {
                val a = outline[i]; val b = outline[j]
                if ((a.y > py) != (b.y > py) && px < (b.x - a.x) * (py - a.y) / (b.y - a.y) + a.x) inside = !inside
                j = i
            }
            return inside
        }
        fun gx(x: Float) = (x - portrait.left).toDouble() / portrait.width() * size
        fun gy(y: Float) = (y - portrait.top).toDouble() / portrait.height() * size
        val yPerX = portrait.width().toDouble() / portrait.height()
        val (pa, pb) = if (eyes.first.x <= eyes.second.x) eyes.first to eyes.second else eyes.second to eyes.first
        val a = gx(pa.x) to gy(pa.y); val b = gx(pb.x) to gy(pb.y)
        val d = kotlin.math.hypot(b.first - a.first, (b.second - a.second) / yPerX)
        if (!d.isFinite() || d < 4) return null
        val eyeY = (a.second + b.second) / 2; val cx = (a.first + b.first) / 2; val v = d * yPerX
        // 2026-11-20 speed: visit only the grid cells that can satisfy each test (plus a 1-cell margin) and keep the
        // exact same predicate, so every fraction is identical to the old full-grid scan (FaceSegmentMeasureSpeedTest).
        fun hist(xFrom: Int, xTo: Int, yFrom: Int, yTo: Int, accept: (Int, Int) -> Boolean): DoubleArray {
            val counts = IntArray(6); var n = 0
            for (y in maxOf(0, yFrom)..minOf(size - 1, yTo)) for (x in maxOf(0, xFrom)..minOf(size - 1, xTo))
                if (accept(x, y)) { n++; counts[labels[y * size + x].toInt() and 255]++ }
            return DoubleArray(6) { if (n == 0) 0.0 else counts[it].toDouble() / n }
        }
        fun box(x0: Double, x1: Double, y0: Double, y1: Double, clip: Boolean = false): DoubleArray {
            if (!(x0.isFinite() && x1.isFinite() && y0.isFinite() && y1.isFinite())) return DoubleArray(6)
            val accept: (Int, Int) -> Boolean = { x, y -> x + .5 in x0..x1 && y + .5 in y0..y1 }
            val x0i = kotlin.math.floor(x0).toInt() - 1; val x1i = kotlin.math.ceil(x1).toInt() + 1
            val y0i = kotlin.math.floor(y0).toInt() - 1; val y1i = kotlin.math.ceil(y1).toInt() + 1
            val full = hist(x0i, x1i, y0i, y1i, accept)
            if (!clip || !outlineValid) return full
            var total = 0; var kept = 0
            for (y in maxOf(0, y0i)..minOf(size - 1, y1i)) for (x in maxOf(0, x0i)..minOf(size - 1, x1i))
                if (accept(x, y)) { total++; if (inOutline(x, y)) kept++ }
            if (kept < 4 || kept * 4 < total) return full
            return hist(x0i, x1i, y0i, y1i) { x, y -> accept(x, y) && inOutline(x, y) }
        }
        fun core(c: FaceEyePoint): DoubleArray {
            // The core ellipse reaches at most 0.22 x eye distance from its centre in any direction.
            val r = eyes.distance * .22f
            val gx0 = gx(c.x - r); val gx1 = gx(c.x + r); val gy0 = gy(c.y - r); val gy1 = gy(c.y + r)
            return hist(kotlin.math.floor(gx0).toInt() - 1, kotlin.math.ceil(gx1).toInt() + 1,
                kotlin.math.floor(gy0).toInt() - 1, kotlin.math.ceil(gy1).toInt() + 1) { x, y ->
                eyes.contains(c, (portrait.left + (x + .5) * portrait.width() / size).toFloat(),
                    (portrait.top + (y + .5) * portrait.height() / size).toFloat(), true)
            }
        }
        return FaceSegmentMeasure(
            eyeLeft = core(pa), eyeRight = core(pb),
            nose = box(cx - .3 * d, cx + .3 * d, eyeY + .2 * v, eyeY + .9 * v),
            mouth = box(cx - .45 * d, cx + .45 * d, eyeY + .8 * v, eyeY + 1.5 * v),
            cheekLeft = box(a.first - .45 * d, a.first - .05 * d, eyeY + .35 * v, eyeY + 1.0 * v, true),
            cheekRight = box(b.first + .05 * d, b.first + .45 * d, eyeY + .35 * v, eyeY + 1.0 * v, true),
            jawLeft = box(a.first - .3 * d, a.first + .1 * d, eyeY + 1.0 * v, eyeY + 1.35 * v, true),
            jawRight = box(b.first - .1 * d, b.first + .3 * d, eyeY + 1.0 * v, eyeY + 1.35 * v, true),
            whole = hist(0, size - 1, 0, size - 1) { _, _ -> true },
            // Upper eyelid band: each eye's x +/- 0.22 d, from 0.20 d to 0.03 d above the eye centre.
            lidLeft = box(a.first - .22 * d, a.first + .22 * d, a.second - .20 * v, a.second - .03 * v),
            lidRight = box(b.first - .22 * d, b.first + .22 * d, b.second - .20 * v, b.second - .03 * v),
            outlineUsed = outlineValid
        )
    }
}
