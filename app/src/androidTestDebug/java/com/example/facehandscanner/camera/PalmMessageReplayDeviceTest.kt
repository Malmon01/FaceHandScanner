package com.example.facehandscanner.camera

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.activity.ComponentActivity
import androidx.test.platform.app.InstrumentationRegistry
import com.example.facehandscanner.core.HandDetectionCore
import org.json.JSONObject
import org.junit.Test
import java.io.File
import java.util.concurrent.TimeUnit

/** 2026-12-23, measurement only: message of every archived REJECTED palm without and with the palm brightness. */
class PalmMessageReplayDeviceTest {
    @Test fun replayRejectedPalms() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.startActivitySync(Intent(context, ComponentActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val output = File(context.cacheDir, "palm_message_replay.jsonl").apply { writeText("") }
        val core = HandDetectionCore(context); val analyzer = HandFrameAnalyzer(context, core, onResult = {})
        try {
            core.worker.submit { check(core.initialize()) }.get(60, TimeUnit.SECONDS)
            val photos = File(context.filesDir, "hand_rejected").listFiles().orEmpty().filter { it.extension == "jpg" }.sortedBy { it.name }
            check(photos.isNotEmpty())
            for (photo in photos) {
                val decoded = checkNotNull(BitmapFactory.decodeFile(photo.path))
                val rotation = Regex("_rot(-?\\d+)").find(photo.name)?.groupValues?.get(1)?.toFloat() ?: 0f
                val image = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, Matrix().apply { postRotate(rotation) }, true)
                val checked = core.worker.submit<HandCaptureVerification> { analyzer.verifyForCapture(image) }.get(60, TimeUnit.SECONDS)
                val reading = HandBacklightRules.measure(image, checked.frame.handPoints.singleOrNull())
                val after = HandCaptureFailureExplanation.describe(checked, "photo", reading?.palmMedian)
                output.appendText(JSONObject().put("file", photo.name).put("status", checked.status.name).put("palmMedian", reading?.palmMedian ?: -1)
                    .put("backlitHint", HandBacklightRules.hintFor(checked.status, reading) != null)
                    .put("before", HandCaptureFailureExplanation.describe(checked, "photo")).put("after", after)
                    .put("help", HandCaptureHelp.forReason(after)).toString() + "\n")
                if (image !== decoded) image.recycle()
                decoded.recycle()
            }
        } finally { analyzer.close(); core.close() }
    }
}
