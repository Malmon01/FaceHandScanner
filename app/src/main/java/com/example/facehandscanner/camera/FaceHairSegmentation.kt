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

/**
 * 2026-11-20: MediaPipe Hair Segmenter, used with SelfieMulticlass for the eyelid hair rule, 512x512, Apache License 2.0
 * (Google model card, face_accessories/HAIR_SEGMENTER_NOTICE.md). Classes 0 background, 1 hair.
 * On Tecno Spark 40 5G it drew the fringe down to the eyelid where SelfieMulticlass labelled the lowest
 * part of the fringe as skin (build/eyelid-20261120/hairseg).
 */
internal class FaceHairSegmentation(private val context: Context) : AutoCloseable {
    companion object {
        const val SIZE = 512
        const val ASSET = "face_accessories/hair_segmenter.tflite"
        const val SHA256 = "2628cf3ce5f695f604cbea2841e00befcaa3624bf80caf3664bef2656d59bf84"
        const val HAIR = 1
    }
    private var segmenter: ImageSegmenter? = null
    private var closed = false

    // 2026-11-27: allow photo models to load before the first still capture.
    @Synchronized
    fun prepare(): Boolean = try { load(); true } catch (_: Exception) { false } catch (_: LinkageError) { false }

    private fun load(): ImageSegmenter {
        segmenter?.let { return it }
        check(!closed)
        val bytes = com.example.facehandscanner.core.ModelAssets.map(context.assets, ASSET)
        check(com.example.facehandscanner.core.ModelAssets.sha256(bytes) == SHA256) { "Hair segmenter checksum mismatch" }
        val options = ImageSegmenter.ImageSegmenterOptions.builder()
            // 2026-12-23: a model buffer is kept after close() (+0.75 MB per cycle).
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(ASSET).setDelegate(Delegate.CPU).build())
            .setRunningMode(RunningMode.IMAGE)
            .setOutputCategoryMask(true)
            .setOutputConfidenceMasks(false)
            .build()
        // 2026-11-27 TEST BUILDS ONLY: checkpoint hair segmenter allocation around session creation.
        if (com.example.facehandscanner.BuildConfig.DEBUG) com.example.facehandscanner.core.DebugMemory.log("face_hair_seg_before_load")
        val created = synchronized(MediaPipeLifecycle.lock) { ImageSegmenter.createFromOptions(context.applicationContext, options) }
        // 2026-11-27 TEST BUILDS ONLY: record memory after the cold hair session load.
        if (com.example.facehandscanner.BuildConfig.DEBUG) com.example.facehandscanner.core.DebugMemory.log("face_hair_seg_after_load")
        segmenter = created
        return created
    }

    /** Hair labels (0/1) for [portrait] stretched to SIZE x SIZE, row-major. */
    @Synchronized
    fun labels(source: FacePixelSource, portrait: FacePixelRegion): ByteArray {
        val model = load()
        val rgb = FacePixelSampling.rgbTensor(source, portrait, SIZE)
        val plane = SIZE * SIZE
        val pixels = IntArray(plane) { i ->
            fun c(k: Int) = (rgb[k * plane + i] * 255f).roundToInt().coerceIn(0, 255)
            (0xff shl 24) or (c(0) shl 16) or (c(1) shl 8) or c(2)
        }
        val image = BitmapImageBuilder(Bitmap.createBitmap(pixels, SIZE, SIZE, Bitmap.Config.ARGB_8888)).build()
        try {
            val segmented = model.segment(image)
            // 2026-11-27 TEST BUILDS ONLY: checkpoint memory after hair segmenter inference.
            if (com.example.facehandscanner.BuildConfig.DEBUG) com.example.facehandscanner.core.DebugMemory.log("face_hair_seg_after_run")
            val mask = segmented.categoryMask().orElseThrow { IllegalStateException("No hair mask") }
            try {
                check(mask.width == SIZE && mask.height == SIZE) { "Unexpected hair mask ${mask.width}x${mask.height}" }
                val buffer = ByteBufferExtractor.extract(mask)
                val labels = ByteArray(plane)
                buffer.rewind(); buffer.get(labels)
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

/** Hair fraction in the same upper-eyelid bands as [FaceSegmentMeasureRules.measure], for any square label grid. */
internal object FaceHairLidRules {
    fun lids(labels: ByteArray, size: Int, hairClass: Int, portrait: FacePixelRegion, eyes: FaceEyeRegions): Pair<Double, Double>? {
        if (labels.size != size * size || portrait.width() <= 0 || portrait.height() <= 0) return null
        fun gx(x: Float) = (x - portrait.left).toDouble() / portrait.width() * size
        fun gy(y: Float) = (y - portrait.top).toDouble() / portrait.height() * size
        val yPerX = portrait.width().toDouble() / portrait.height()
        val (pa, pb) = if (eyes.first.x <= eyes.second.x) eyes.first to eyes.second else eyes.second to eyes.first
        val a = gx(pa.x) to gy(pa.y); val b = gx(pb.x) to gy(pb.y)
        val d = kotlin.math.hypot(b.first - a.first, (b.second - a.second) / yPerX)
        if (!d.isFinite() || d < 4) return null
        val v = d * yPerX
        fun frac(cx: Double, cy: Double): Double {
            var n = 0; var hair = 0
            // Only cells that can fall inside the band (1-cell margin); same test as a full scan.
            val x0 = maxOf(0, kotlin.math.floor(cx - .22 * d).toInt() - 1); val x1 = minOf(size - 1, kotlin.math.ceil(cx + .22 * d).toInt() + 1)
            val y0 = maxOf(0, kotlin.math.floor(cy - .20 * v).toInt() - 1); val y1 = minOf(size - 1, kotlin.math.ceil(cy - .03 * v).toInt() + 1)
            for (y in y0..y1) for (x in x0..x1) {
                if (x + .5 in (cx - .22 * d)..(cx + .22 * d) && y + .5 in (cy - .20 * v)..(cy - .03 * v)) {
                    n++; if ((labels[y * size + x].toInt() and 255) == hairClass) hair++
                }
            }
            return if (n == 0) 0.0 else hair.toDouble() / n
        }
        return frac(a.first, a.second) to frac(b.first, b.second)
    }
}
