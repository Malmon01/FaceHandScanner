package com.example.facehandscanner.camera

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facedetector.FaceDetector

/**
 * 2026-11-23 step G1 (TEST BUILDS ONLY, log only): MediaPipe BlazeFace short range, read from inside the
 * face_landmarker.task bundle that is already in the app (face_detector.tflite, Apache 2.0, see
 * FACE_LANDMARKER_NOTICE.md). No new file was downloaded. Gives a detector box like the one FaceAttribNet's
 * upstream crops (a face detector box, not a landmark box) so its scores can be compared with the ML Kit crop.
 */
internal class FaceBlazeShadow(private val context: Context) : AutoCloseable {
    companion object {
        const val ENTRY = "face_detector.tflite"
        /** 2026-11-23 user chose option 1: FaceAttribNet keeps the ML Kit crop until D3 has its own hazy-glasses check
         *  (the mapped BlazeFace crop dropped the sunglasses score on glasses_n4 and photo C, build/blaze-study-20261123).
         *  Off so test builds are not slowed; set true to log the G1/G1b comparison again. */
        const val STUDY_ENABLED = false
        /**
         * One stored (uncompressed) file's bytes out of a .task bundle, or null when it is not there. Read through
         * the zip central directory because face_landmarker.task starts with 2 padding bytes, which
         * ZipInputStream cannot skip (it found nothing on 2026-11-23).
         */
        internal fun entry(bundle: ByteArray, name: String): ByteArray? {
            fun u16(at: Int) = (bundle[at].toInt() and 255) or ((bundle[at + 1].toInt() and 255) shl 8)
            fun u32(at: Int) = u16(at).toLong() or (u16(at + 2).toLong() shl 16)
            var eocd = bundle.size - 22
            while (eocd >= 0 && u32(eocd) != 0x06054b50L) eocd--
            if (eocd < 0) return null
            val count = u16(eocd + 10); val cdSize = u32(eocd + 12); val cdOffset = u32(eocd + 16)
            val shift = eocd - cdSize - cdOffset // bytes in front of the archive (2 for face_landmarker.task)
            var at = (cdOffset + shift).toInt()
            repeat(count) {
                if (at < 0 || at + 46 > bundle.size || u32(at) != 0x02014b50L) return null
                val method = u16(at + 10); val size = u32(at + 20)
                val nameLen = u16(at + 28); val extraLen = u16(at + 30); val commentLen = u16(at + 32)
                val local = (u32(at + 42) + shift).toInt()
                val entryName = String(bundle, at + 46, nameLen, Charsets.UTF_8)
                if (entryName == name) {
                    if (method != 0 || local < 0 || local + 30 > bundle.size || u32(local) != 0x04034b50L) return null
                    val data = local + 30 + u16(local + 26) + u16(local + 28)
                    if (data + size > bundle.size) return null
                    return bundle.copyOfRange(data, (data + size).toInt())
                }
                at += 46 + nameLen + extraLen + commentLen
            }
            return null
        }
    }
    private var detector: FaceDetector? = null
    private var closed = false

    /** The detector model, unmodified, out of the checksum-verified landmarker bundle. */
    internal fun modelBytes(): java.nio.ByteBuffer {
        val bundle = com.example.facehandscanner.core.ModelAssets.map(context.assets, FaceMeshShadow.ASSET)
        check(com.example.facehandscanner.core.ModelAssets.sha256(bundle) == FaceMeshShadow.SHA256) { "Face landmarker checksum mismatch" }
        val bytes = ByteArray(bundle.remaining()).also { bundle.duplicate().get(it) }
        entry(bytes, ENTRY)?.let { model ->
            return java.nio.ByteBuffer.allocateDirect(model.size).order(java.nio.ByteOrder.nativeOrder()).apply { put(model); rewind() }
        }
        error("$ENTRY not found in ${FaceMeshShadow.ASSET}")
    }

    private fun load(): FaceDetector {
        detector?.let { return it }
        check(!closed)
        val options = FaceDetector.FaceDetectorOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetBuffer(modelBytes()).setDelegate(Delegate.CPU).build())
            .setRunningMode(RunningMode.IMAGE)
            .build()
        val created = synchronized(MediaPipeLifecycle.lock) { FaceDetector.createFromOptions(context.applicationContext, options) }
        detector = created
        return created
    }

    /** Detector boxes in photo pixels, or null when BlazeFace failed. */
    @Synchronized
    fun detect(image: Bitmap): List<FaceBox>? = runCatching {
        // Not closed on purpose: MPImage.close() recycles the bitmap, which the photo pipeline still owns.
        load().detect(BitmapImageBuilder(image).build()).detections().map { d ->
            val r = d.boundingBox(); FaceBox(r.left, r.top, r.right, r.bottom)
        }
    }.onFailure { android.util.Log.w("FaceMeshShadow", "event=blaze_unavailable error=${it.javaClass.simpleName}: ${it.message}") }.getOrNull()

    @Synchronized
    override fun close() {
        closed = true
        synchronized(MediaPipeLifecycle.lock) { detector?.close() }
        detector = null
    }
}
