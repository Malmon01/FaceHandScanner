package com.example.facehandscanner.camera

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.test.platform.app.InstrumentationRegistry
import com.example.facehandscanner.core.HandDetectionCore
import org.junit.Test
import java.io.File
import java.util.concurrent.TimeUnit

/** 2026-12-23, measurement only: which archived SAVED palms the lamp-behind-the-hand rule would now stop. */
class PalmBacklitReplayDeviceTest {
    @Test fun replaySavedPalms() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.startActivitySync(Intent(context, ComponentActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val output = File(context.cacheDir, "palm_backlit_replay.csv").apply { writeText("file,status,clipped,palmMedian,region,rejected,measureMs\n") }
        val core = HandDetectionCore(context); val analyzer = HandFrameAnalyzer(context, core, onResult = {})
        try {
            core.worker.submit { check(core.initialize()) }.get(60, TimeUnit.SECONDS)
            val photos = File(context.filesDir, "hand_debug_saved").listFiles().orEmpty().filter { it.extension == "jpg" }.sortedBy { it.name }
            check(photos.isNotEmpty())
            for (photo in photos) {
                val decoded = checkNotNull(BitmapFactory.decodeFile(photo.path))
                val rotation = Regex("_rot(-?\\d+)").find(photo.name)?.groupValues?.get(1)?.toFloat() ?: 0f
                val image = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, Matrix().apply { postRotate(rotation) }, true)
                val checked = core.worker.submit<HandCaptureVerification> { analyzer.verifyForCapture(image) }.get(60, TimeUnit.SECONDS)
                val began = SystemClock.elapsedRealtimeNanos()
                val reading = HandBacklightRules.measure(image, checked.frame.handPoints.singleOrNull())
                val ms = (SystemClock.elapsedRealtimeNanos() - began) / 1_000_000.0
                output.appendText("${photo.name},${checked.status},${reading?.clippedPercent},${reading?.palmMedian},${reading?.region}," +
                    "${HandBacklightRules.rejectsPassed(reading)},$ms\n")
                if (image !== decoded) image.recycle()
                decoded.recycle()
            }
        } finally { analyzer.close(); core.close() }
    }
}
