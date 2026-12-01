package com.example.facehandscanner.camera

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.facehandscanner.core.HandDetectionCore
import com.example.facehandscanner.storage.SavedHandImage
import com.google.mediapipe.tasks.vision.core.RunningMode
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.MessageDigest

/** Runs offline with no Activity/camera; uses exactly the installed saved-image tester. */
@RunWith(AndroidJUnit4::class)
class HandSizeDeviceTest {
    @Test fun compareInstalledFixtures() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val report = File(context.cacheDir, "hand-size-test-latest.jsonl")
        report.writeText("")
        val fixtures = listOf(
            "left_1036061c-9228-47d1-bd2d-59a14ce32524.jpg",
            "right_001b2aaf-a44b-4bd9-93d2-8ee41026f029.jpg",
            "right_test_twohands_near.jpg", "right_test_twohands_small.jpg",
            "right_test_blur_large.jpg", "right_19a39bbe-d71d-46af-89da-58b99f0d9b0b.jpg"
        )
        for (name in fixtures) {
            val file = File(context.filesDir, "hand_captures/$name")
            assertTrue("Missing existing fixture $name", file.isFile)
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, options)
            val hash = file.inputStream().use { input ->
                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(8192)
                while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
                digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
            }
            report.appendText(JSONObject().put("phase", "fixture").put("file", name)
                .put("sha256", hash).put("width", options.outWidth).put("height", options.outHeight).toString()+"\n")
            val core = HandDetectionCore(context)
            try {
                HandSavedImageTester.test(context,
                    SavedHandImage(file, options.outWidth, options.outHeight,
                        if (name.startsWith("left")) HandSide.LEFT else HandSide.RIGHT),
                    detectionCore = core, repeatCount = 2,
                    onMeasurement = { report.appendText(it.toString()+"\n") })
            } finally {
                core.close()
                assertTrue(core.worker.awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS))
            }
        }
        assertEquals(72, report.readLines().count { JSONObject(it).optString("phase") == "measurement" })
    }

    @Test fun compareGuideInputs() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val report = File(context.cacheDir,"hand-guide-size-latest.jsonl")
        report.writeText("")
        val fixtures = listOf("left_1036061c-9228-47d1-bd2d-59a14ce32524.jpg",
            "right_001b2aaf-a44b-4bd9-93d2-8ee41026f029.jpg", "right_test_twohands_near.jpg",
            "right_test_twohands_small.jpg", "right_test_blur_large.jpg",
            "right_19a39bbe-d71d-46af-89da-58b99f0d9b0b.jpg")
        for ((offset,name) in fixtures.withIndex()) {
            val core = HandDetectionCore(context)
            try {
                core.worker.submit {
                    check(core.initialize())
                    val original = checkNotNull(BitmapFactory.decodeFile(File(context.filesDir,"hand_captures/$name").path))
                    try {
                        val edges = HandSizeTestPlan.groups(original.width,original.height).map { it.first() }
                        for (round in 0..1) for (edge in HandSizeTestPlan.order(edges,offset,round)) {
                            val (w,h) = HandSizeTestPlan.dimensions(original.width,original.height,edge)
                            // Reset VIDEO tracking with a confirmed empty image before acquisition.
                            // Same preparation for every candidate; excluded from measured inference.
                            val empty = android.graphics.Bitmap.createBitmap(w,h,android.graphics.Bitmap.Config.ARGB_8888)
                            val cleared = core.detect(empty,transferInputOwnership=true)
                            check(cleared?.landmarks()?.isEmpty() == true)
                            for (phase in listOf("acquisition","tracked_static")) {
                                val pssBefore = HandTestMemory.pssKb()
                                val memory = HandTestMemory()
                                var timing = HandDetectionTiming(0.0,0.0,false)
                                val start = android.os.SystemClock.elapsedRealtimeNanos()
                                val input = if(w==original.width && h==original.height)
                                    checkNotNull(original.copy(android.graphics.Bitmap.Config.ARGB_8888,false))
                                else android.graphics.Bitmap.createScaledBitmap(original,w,h,true)
                                val resized = android.os.SystemClock.elapsedRealtimeNanos()
                                val result = try {
                                    checkNotNull(core.detect(input,transferInputOwnership=true,timing={timing=it}))
                                } finally {
                                    memory.close()
                                    if(!input.isRecycled) input.recycle()
                                }
                                val elapsed = (android.os.SystemClock.elapsedRealtimeNanos()-start)/1_000_000.0
                                val raw = result.landmarks().indices.map { i ->
                                    val category=result.handedness().getOrNull(i)?.maxByOrNull { it.score() }
                                    val side=HandSideRules.classify(category?.categoryName(),category?.score() ?: Float.NaN)
                                    val pose=result.worldLandmarks().getOrNull(i)?.let { HandPoseRules.classify(it,"HandGuideSizePose",
                                        imagePoints=result.landmarks()[i],imageWidth=w,imageHeight=h) } ?: HandPose.UNKNOWN
                                    val facing=HandFacingRules.measureImage(result.landmarks()[i],w,h)
                                    JSONObject().put("label",category?.categoryName()).put("score",category?.score()?.toDouble())
                                        .put("side",side.name).put("pose",pose.name)
                                        .put("facingScore",facing?.toDouble() ?: JSONObject.NULL)
                                        .put("facing",HandFacingRules.classify(facing,side).name)
                                }
                                val row=JSONObject().put("file",name).put("round",round+1).put("edge",edge)
                                    .put("phase",phase).put("mode","VIDEO").put("hands",raw.size).put("raw",JSONArray(raw))
                                    .put("width",w).put("height",h).put("inputBytes",w.toLong()*h*4)
                                    .put("resizeMs",(resized-start)/1_000_000.0).put("modelMs",timing.modelMs)
                                    .put("totalMs",elapsed).put("pssBeforeKb",pssBefore).put("pssAfterKb",HandTestMemory.pssKb())
                                    .put("javaBeforeBytes",memory.javaBefore).put("javaSampledPeakBytes",memory.javaPeak)
                                    .put("nativeBeforeBytes",memory.nativeBefore).put("nativeSampledPeakBytes",memory.nativePeak)
                                    .put("device","${android.os.Build.MANUFACTURER}/${android.os.Build.MODEL}")
                                report.appendText(row.toString()+"\n")
                                android.util.Log.i("HandGuideSize",row.toString())
                                assertFalse(original.isRecycled)
                            }
                        }
                    } finally { original.recycle() }
                }.get()
            } finally { core.close(); assertTrue(core.worker.awaitTermination(30,java.util.concurrent.TimeUnit.SECONDS)) }
        }
        assertEquals(144,report.readLines().size)
    }

    @Test fun exportLatestGeometryEvidence() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.filesDir, "hand_captures/right_19a39bbe-d71d-46af-89da-58b99f0d9b0b.jpg")
        val bitmap = checkNotNull(BitmapFactory.decodeFile(file.path))
        val detector = HandDetector(context, runningMode = RunningMode.IMAGE)
        try {
            check(detector.initialize())
            val result = checkNotNull(detector.detect(bitmap, maxLongEdge = 960))
            assertEquals(1, result.landmarks().size)
            val points = result.landmarks().single().map { CropPoint(it.x()*bitmap.width.toDouble(), it.y()*bitmap.height.toDouble()) }
            val bounds = HandCropGeometry.palmBounds(points)
            assertTrue(bounds.left <= 34.266272-4.0)
            assertTrue(bounds.top <= 178.988372-4.0)
            assertTrue(bounds.right >= 655.420119+4.0)
            assertTrue(bounds.bottom >= 1005.313954+4.0)
            val frame=HandFrameResult(handCount=1,imageWidth=bitmap.width,imageHeight=bitmap.height,
                handPoints=listOf(points.map { android.graphics.PointF(it.x.toFloat(),it.y.toFloat()) }))
            val crop=PalmImageCropper.crop(bitmap,frame)
            try {
                assertEquals(kotlin.math.ceil(bounds.right).toInt()-kotlin.math.floor(bounds.left).toInt(),crop.width)
                assertEquals(kotlin.math.ceil(bounds.bottom).toInt()-kotlin.math.floor(bounds.top).toInt(),crop.height)
                assertFalse(bitmap.isRecycled)
            } finally { crop.recycle() }
            val shifted=frame.copy(handPoints=listOf(frame.handPoints.single().map { android.graphics.PointF(it.x-40f,it.y) }))
            try { PalmImageCropper.crop(bitmap,shifted).recycle(); fail("Must reject insufficient pixels without clamping") }
            catch (_: CropAreaUnavailableException) { assertFalse(bitmap.isRecycled) }

            File(context.cacheDir, "hand-geometry-latest.json").writeText(JSONObject()
                .put("source", file.name).put("width", bitmap.width).put("height", bitmap.height)
                .put("landmarks", JSONArray(points.map { listOf(it.x,it.y) }))
                .put("palmBounds", JSONArray(listOf(bounds.left,bounds.top,bounds.right,bounds.bottom))).toString())
        } finally { detector.close(); bitmap.recycle() }
    }
}
