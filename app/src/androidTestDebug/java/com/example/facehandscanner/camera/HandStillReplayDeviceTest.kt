package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.os.SystemClock
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.example.facehandscanner.core.HandDetectionCore
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.round

class HandStillReplayDeviceTest {
    @Test
    fun replayRejectedAndDebugSavedJpegs() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.uiAutomation.executeShellCommand(
            "am start -W -n ${context.packageName}/androidx.activity.ComponentActivity"
        ).use { descriptor ->
            java.io.FileInputStream(descriptor.fileDescriptor).use { it.readBytes() }
        }

        val inputs = listOf(
            "hand_rejected" to File(context.filesDir, "hand_rejected"),
            "hand_debug_saved" to File(context.filesDir, "hand_debug_saved")
        ).flatMap { (directoryName, directory) ->
            directory.listFiles()
                ?.filter { it.isFile && it.extension.equals("jpg", ignoreCase = true) }
                ?.sortedBy { it.name }
                ?.map { directoryName to it }
                .orEmpty()
        }

        val args = InstrumentationRegistry.getArguments()
        val label = (args.getString("replayLabel") ?: "run")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "run" }
        val outputDirectory = File(context.cacheDir, "hand_still_replay")
        check(outputDirectory.isDirectory || outputDirectory.mkdirs())
        val output = File(outputDirectory, "$label.jsonl")
        val core = HandDetectionCore(context)
        val analyzer = HandFrameAnalyzer(context, core, onResult = {})
        val deadline = SystemClock.elapsedRealtime() + TimeUnit.MINUTES.toMillis(20)
        var processed = 0

        try {
            core.worker.submit { check(core.initialize()) }.get(60, TimeUnit.SECONDS)
            output.bufferedWriter().use { writer ->
                for ((directoryName, file) in inputs) {
                    val startedAt = SystemClock.elapsedRealtime()
                    val rotation = ROTATION_REGEX.find(file.name)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                    val line = try {
                        val remainingMs = deadline - SystemClock.elapsedRealtime()
                        check(remainingMs > 0L) {
                            "Hand still replay exceeded the 20 minute time limit"
                        }
                        core.worker.submit<JSONObject> {
                            val bitmaps = mutableListOf<Bitmap>()
                            try {
                                val decoded = BitmapFactory.decodeFile(file.absolutePath)
                                    ?: throw IllegalArgumentException("BitmapFactory.decodeFile returned null")
                                bitmaps += decoded
                                val rotated = if (rotation == 0) decoded else Bitmap.createBitmap(
                                    decoded,
                                    0,
                                    0,
                                    decoded.width,
                                    decoded.height,
                                    Matrix().apply { postRotate(rotation.toFloat()) },
                                    true
                                ).also { if (it !== decoded) bitmaps += it }
                                val input = if (rotated.config == Bitmap.Config.ARGB_8888) rotated else
                                    checkNotNull(rotated.copy(Bitmap.Config.ARGB_8888, false)) {
                                        "Could not convert replay image to ARGB_8888"
                                    }.also { bitmaps += it }

                                val verification = analyzer.verifyForCapture(input)
                                JSONObject()
                                    .put("file", file.name)
                                    .put("dir", directoryName)
                                    .put("status", verification.status.name)
                                    .put("checkStage", verification.checkStage)
                                    .put("qualityDetail", verification.qualityDetail ?: JSONObject.NULL)
                                    .put("sides", JSONArray(verification.frame.handSides.map { it.name }))
                                    .put("points", pointsJson(verification.frame.handPoints))
                                    .put("ms", SystemClock.elapsedRealtime() - startedAt)
                            } finally {
                                bitmaps.distinct().forEach { if (!it.isRecycled) it.recycle() }
                            }
                        }.get(minOf(60_000L, remainingMs), TimeUnit.MILLISECONDS)
                    } catch (exception: Exception) {
                        val message = "${exception.javaClass.simpleName}: ${exception.message.orEmpty()}"
                        JSONObject()
                            .put("file", file.name)
                            .put("dir", directoryName)
                            .put("status", "EXCEPTION")
                            .put("checkStage", JSONObject.NULL)
                            .put("qualityDetail", JSONObject.NULL)
                            .put("sides", JSONArray())
                            .put("points", JSONArray())
                            .put("ms", SystemClock.elapsedRealtime() - startedAt)
                            .put("error", message)
                    }
                    val jsonLine = line.toString()
                    writer.appendLine(jsonLine)
                    writer.flush()
                    Log.i("HandStillReplay", jsonLine)
                    processed++
                }
            }
        } finally {
            analyzer.close()
            core.close()
            assertTrue("Hand detection worker did not stop", core.worker.awaitTermination(30, TimeUnit.SECONDS))
        }

        assertTrue("Expected at least one archived JPEG", processed > 0)
        assertEquals("Output line count must match the input count", inputs.size, output.readLines().size)
    }

    private fun pointsJson(hands: List<List<android.graphics.PointF>>): JSONArray =
        JSONArray(hands.map { points ->
            JSONArray(points.map { point ->
                JSONArray().put(round(point.x * 10.0) / 10.0).put(round(point.y * 10.0) / 10.0)
            })
        })

    private companion object {
        val ROTATION_REGEX = Regex("_rot(-?\\d+)", RegexOption.IGNORE_CASE)
    }
}
