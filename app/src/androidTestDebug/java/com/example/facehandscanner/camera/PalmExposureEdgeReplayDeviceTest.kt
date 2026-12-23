package com.example.facehandscanner.camera

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.test.platform.app.InstrumentationRegistry
import com.example.facehandscanner.core.HandDetectionCore
import org.junit.Test
import java.io.File
import java.util.concurrent.TimeUnit

/** 2026-12-23, measurement only: runs every palm check on the exposure photos, also after an earlier check failed. */
class PalmExposureEdgeReplayDeviceTest {
    @Test fun replayAllChecks() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.startActivitySync(Intent(context, ComponentActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val photos = File(context.cacheDir, "palm_exposure_replay").listFiles().orEmpty().filter { it.extension == "jpg" }.sortedBy { it.name }
        check(photos.isNotEmpty())
        val core = HandDetectionCore(context); val analyzer = HandFrameAnalyzer(context, core, onResult = {})
        DebugEvaluateAll.enabled = true
        try {
            core.worker.submit { check(core.initialize()) }.get(60, TimeUnit.SECONDS)
            for (photo in photos) {
                val decoded = checkNotNull(BitmapFactory.decodeFile(photo.path))
                val image = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, Matrix().apply { postRotate(270f) }, true)
                Log.i("PalmExposureReplay", "event=start photo=${photo.name}")
                val checked = core.worker.submit<HandCaptureVerification> { analyzer.verifyForCapture(image) }.get(60, TimeUnit.SECONDS)
                Log.i("PalmExposureReplay", "event=end photo=${photo.name} status=${checked.status}")
                if (image !== decoded) image.recycle()
                decoded.recycle()
            }
        } finally { DebugEvaluateAll.enabled = false; analyzer.close(); core.close() }
    }
}
