package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Debug
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 2026-12-18 readiness study, measurement only. The release face screen grows the native heap by ~11 MB each time
 * it opens and closes, and only when the live ML Kit detector runs. This separates two causes:
 * "fresh" = a new client per round, then close() (what the face screen does);
 * "reused" = one client for all rounds. Same options as FaceAnalyzer.
 */
@RunWith(AndroidJUnit4::class)
class MlkitFaceLeakDeviceTest {
    private fun options() = FaceDetectorOptions.Builder()
        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
        .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
        .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
        .enableTracking().setMinFaceSize(0.1f).build()

    private fun nativeMb(): Double { System.gc(); Thread.sleep(300); return Debug.getNativeHeapAllocatedSize() / 1048576.0 }

    @Test fun freshVersusReused() {
        val mode = InstrumentationRegistry.getArguments().getString("mode") ?: "fresh"
        val bitmap = Bitmap.createBitmap(480, 640, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GRAY) }
        val image = InputImage.fromBitmap(bitmap, 270)
        val start = nativeMb()
        val shared = if (mode == "reused") FaceDetection.getClient(options()) else null
        repeat(8) { round ->
            val client = shared ?: FaceDetection.getClient(options())
            repeat(20) { Tasks.await(client.process(image)) }
            if (shared == null) client.close()
            Log.i("MlkitLeak", "mode=$mode round=${round + 1} nativeMb=${"%.1f".format(nativeMb())} start=${"%.1f".format(start)}")
        }
        shared?.close()
        Log.i("MlkitLeak", "mode=$mode end nativeMb=${"%.1f".format(nativeMb())} start=${"%.1f".format(start)}")
    }
}
