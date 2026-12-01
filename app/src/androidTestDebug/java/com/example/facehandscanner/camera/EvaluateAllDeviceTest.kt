package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.os.Process
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.facehandscanner.core.HandDetectionCore
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.TimeUnit

/** Device evaluation that records every face and hand check for archived photos. Added 2026-12-01. */
@RunWith(AndroidJUnit4::class)
class EvaluateAllDeviceTest {
    @Test fun evaluateAllArchivedPhotos() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        DebugEvaluateAll.enabled = true
        try {
            val faceInputs = listOf("face_rejected", "face_debug_saved", "head_cover_cases").flatMap { folder ->
                File(context.filesDir, folder).listFiles().orEmpty()
                    .filter { it.isFile && if (folder == "head_cover_cases") it.extension.lowercase() in setOf("jpg", "png")
                        else it.extension.equals("jpg", ignoreCase = true) }
                    .sortedBy { it.name }.map { folder to it }
            }
            val faceOutput = File(context.filesDir, "eval_face.jsonl")
            faceOutput.writeText("", Charsets.UTF_8)
            val faceRecords = mutableListOf<JSONObject>()
            FaceCaptureProcessor().use { processor ->
                FaceAccessoryClassifier(parserThreads = com.example.facehandscanner.BuildConfig.FACE_PARSER_THREADS, segmentContext = context) {
                    com.example.facehandscanner.core.ModelAssets.map(context.assets, it)
                }.use { classifier ->
                    processor.prepare()
                    check(classifier.prepare())
                    for ((folder, photo) in faceInputs) {
                        val startedWall = System.currentTimeMillis()
                        val startedElapsed = SystemClock.elapsedRealtime()
                        val record = JSONObject().put("file", photo.name).put("folder", folder)
                            .put("rotation", 0).put("width", 0).put("height", 0)
                            .put("outcome", "error").put("message", "")
                            .put("trace", JSONArray())
                        val traceLines = mutableListOf<String>()
                        var saved: SavedFaceCapture? = null
                        try {
                            val bytes = photo.readBytes()
                            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                            check(bounds.outWidth > 0 && bounds.outHeight > 0) { "invalid JPEG/PNG bounds" }
                            val rotation = if (folder == "head_cover_cases") 0 else
                                Regex("_rot(-?\\d+)", RegexOption.IGNORE_CASE).find(photo.name)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                            val trace = FacePoseCaptureTrace.create(true, faceRecords.size.toLong()) { traceLines += it }
                            var outcome = "saved"
                            var message = ""
                            try {
                                saved = processor.verifyAndCommit(context,
                                    FaceCapturedJpeg(bytes, bounds.outWidth, bounds.outHeight, rotation,
                                        FacePixelRegion(0, 0, bounds.outWidth, bounds.outHeight), receivedAtMs = startedElapsed),
                                    classifier, FaceSavePermit(), trace)
                            } catch (rejected: FacePhotoRejected) {
                                outcome = "rejected"
                                message = rejected.message.orEmpty()
                            }
                            record.put("rotation", rotation).put("width", bounds.outWidth).put("height", bounds.outHeight)
                                .put("outcome", outcome).put("message", message).put("trace", JSONArray(traceLines))
                        } catch (error: Exception) {
                            val errorText = "${error.javaClass.simpleName}: ${error.message}"
                            record.put("outcome", "error").put("message", errorText).put("error", errorText)
                                .put("trace", JSONArray(traceLines))
                        } finally {
                            saved?.delete()
                        }
                        record.put("durationMs", SystemClock.elapsedRealtime() - startedElapsed)
                            .put("log", JSONArray(readLogcat(startedWall)))
                        faceRecords += record
                        faceOutput.appendText(record.toString() + "\n", Charsets.UTF_8)
                    }
                }
            }

            val handInputs = listOf("hand_rejected", "hand_debug_saved").flatMap { folder ->
                File(context.filesDir, folder).listFiles().orEmpty()
                    .filter { it.isFile && it.extension.equals("jpg", ignoreCase = true) }
                    .sortedBy { it.name }.map { folder to it }
            }
            val handOutput = File(context.filesDir, "eval_hand.jsonl")
            handOutput.writeText("", Charsets.UTF_8)
            val handRecords = mutableListOf<JSONObject>()
            val core = HandDetectionCore(context)
            var analyzer: HandFrameAnalyzer? = null
            try {
                core.worker.submit { check(core.initialize()) }.get(60, TimeUnit.SECONDS)
                analyzer = HandFrameAnalyzer(context, core, onResult = {})
                for ((folder, photo) in handInputs) {
                    val startedWall = System.currentTimeMillis()
                    val startedElapsed = SystemClock.elapsedRealtime()
                    val record = JSONObject().put("file", photo.name).put("folder", folder)
                        .put("rotation", 0).put("width", 0).put("height", 0)
                        .put("status", "ERROR").put("checkStage", "error")
                        .put("message", "")
                        .put("qualityDetail", JSONObject.NULL).put("assessStatus", JSONObject.NULL)
                        .put("assessDetail", JSONObject.NULL)
                    var raw: Bitmap? = null
                    var rotated: Bitmap? = null
                    var bitmap: Bitmap? = null
                    try {
                        raw = checkNotNull(BitmapFactory.decodeFile(photo.path)) { "decodeFile returned null" }
                        val rotation = Regex("_rot(-?\\d+)\\.jpg$", RegexOption.IGNORE_CASE)
                            .find(photo.name)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                        val upright = if (rotation == 0) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height,
                            Matrix().apply { postRotate(rotation.toFloat()) }, true).also { rotated = it }
                        bitmap = if (upright.config == Bitmap.Config.ARGB_8888) upright
                            else checkNotNull(upright.copy(Bitmap.Config.ARGB_8888, false)) { "ARGB_8888 conversion failed" }
                        val verification = core.worker.submit(Callable { analyzer!!.verifyForCapture(bitmap!!) })
                            .get(120, TimeUnit.SECONDS)
                        record.put("rotation", rotation).put("width", bitmap.width).put("height", bitmap.height)
                            .put("status", verification.status.name).put("checkStage", verification.checkStage)
                            .put("message", verification.status.message)
                            .put("qualityDetail", verification.qualityDetail ?: JSONObject.NULL)
                        if (verification.frame.handPoints.firstOrNull()?.size == 21) {
                            var qualityDetail: String? = null
                            val qualityStatus = core.worker.submit(Callable {
                                HandImageQualityRules.assess(bitmap!!, verification.frame, debugDirectory = null,
                                    onEvidence = { _, detail -> qualityDetail = detail })
                            }).get(120, TimeUnit.SECONDS)
                            record.put("assessStatus", qualityStatus.name).put("assessDetail", qualityDetail ?: JSONObject.NULL)
                        } else {
                            record.put("assessStatus", JSONObject.NULL).put("assessDetail", JSONObject.NULL)
                        }
                    } catch (error: Exception) {
                        val errorText = "${error.javaClass.simpleName}: ${error.message}"
                        record.put("status", "ERROR").put("message", errorText).put("error", errorText)
                    } finally {
                        listOf(bitmap, rotated, raw).filterNotNull().distinct().forEach { if (!it.isRecycled) it.recycle() }
                    }
                    record.put("durationMs", SystemClock.elapsedRealtime() - startedElapsed)
                        .put("log", JSONArray(readLogcat(startedWall)))
                    handRecords += record
                    handOutput.appendText(record.toString() + "\n", Charsets.UTF_8)
                }
            } finally {
                analyzer?.close()
                core.close()
            }
            assertEquals(faceInputs.size, faceRecords.size)
            assertEquals(handInputs.size, handRecords.size)
        } finally {
            DebugEvaluateAll.enabled = false
        }
    }

    private fun readLogcat(startedWallMs: Long): List<String> {
        return try {
            val seconds = startedWallMs / 1000L
            val millis = (startedWallMs % 1000L).toString().padStart(3, '0')
            val process = ProcessBuilder("logcat", "-d", "-v", "threadtime", "--pid=${Process.myPid()}", "-T", "$seconds.$millis")
                .redirectErrorStream(true).start()
            val lines = mutableListOf<String>()
            val reader = Thread {
                try {
                    process.inputStream.bufferedReader().useLines { seq -> seq.take(20_000).forEach { lines += it } }
                } catch (_: Exception) { }
            }
            reader.start()
            if (!process.waitFor(5, TimeUnit.SECONDS)) process.destroyForcibly()
            reader.join(2_000L)
            if (reader.isAlive) { process.destroyForcibly(); reader.interrupt(); reader.join(2_000L) }
            if (reader.isAlive) emptyList() else lines
        } catch (_: Exception) { emptyList() }
    }
}
