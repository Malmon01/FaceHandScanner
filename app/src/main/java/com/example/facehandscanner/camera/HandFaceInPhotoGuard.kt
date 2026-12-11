package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.io.File
import java.util.concurrent.TimeUnit

/** 2026-12-11: the saved palm file must not show a face (PDPA: collect only what is needed). Photo only, never live. */
internal class HandFaceInPhotoGuard : AutoCloseable {
    private var detector: FaceDetector? = null
    private var closed = false

    @Synchronized
    fun prepare() {
        // The hand screen closes the guard whenever its camera effect is disposed (lens or settings change)
        // and prepares it again when the effect restarts, so prepare must be able to reopen it.
        closed = false
        if (detector != null) return
        detector = FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                .setMinFaceSize(0.1f)
                .build()
        )
    }

    /** Returns the number of faces, or throws on error or time-out. Worker thread only. */
    @Synchronized
    fun countFaces(jpeg: File): Int {
        check(!closed) { "HandFaceInPhotoGuard is closed" }
        val started = SystemClock.elapsedRealtime()
        var bitmap: Bitmap? = null
        try {
            val faceDetector = detector ?: error("HandFaceInPhotoGuard was not prepared")
            bitmap = BitmapFactory.decodeFile(jpeg.absolutePath)
                ?: throw IllegalArgumentException("Could not decode palm JPEG")
            val faces = Tasks.await(faceDetector.process(InputImage.fromBitmap(bitmap, 0)), 5, TimeUnit.SECONDS)
            val elapsed = SystemClock.elapsedRealtime() - started
            Log.i("HandFaceGuard", "faces=${faces.size} ms=$elapsed file=${jpeg.name}")
            return faces.size
        } catch (error: Exception) {
            Log.w("HandFaceGuard", "error=${error.javaClass.simpleName}")
            throw error
        } finally {
            bitmap?.recycle()
        }
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        detector?.close()
        detector = null
    }
}

internal object HandFaceInPhotoRules {
    fun rejects(faceCount: Int): Boolean = faceCount > 0
}
