package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.PointF
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import com.example.facehandscanner.core.HandDetectionCore
import com.example.facehandscanner.storage.SavedHandImage
import com.example.facehandscanner.storage.SavedPalmImage

/** Replays quality only, with the exact recorded landmarks. Never saves an accepted hand. */
class HandEdgeQualityReplayDeviceTest {
    @Test fun cropMustNotChangeQualityOfTheSamePixels() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val directory=File(context.filesDir,"hand_capture_diagnostic/latest")
        val metadata=JSONObject(File(directory,"still.json").readText())
        assertEquals("033b3357-45be-479e-a4b2-e059c48a233b",metadata.getString("session"))
        val image=checkNotNull(BitmapFactory.decodeFile(File(directory,"still_original.png").path))
        val landmarks=metadata.getJSONObject("raw").getJSONArray("hands").getJSONObject(0).getJSONArray("landmarks")
        val points=(0 until landmarks.length()).map { i ->
            val p=landmarks.getJSONArray(i)
            PointF(p.getDouble(0).toFloat()*image.width,p.getDouble(1).toFloat()*image.height)
        }
        val frame=HandFrameResult(handCount=1,imageWidth=image.width,imageHeight=image.height,handPoints=listOf(points))
        val bounds=PalmImageCropper.handBounds(frame)
        val crop=PalmImageCropper.cropHand(image,frame)
        val cropFrame=frame.copy(imageWidth=crop.width,imageHeight=crop.height,
            handPoints=listOf(points.map {PointF(it.x-bounds.left,it.y-bounds.top)}))
        val report=JSONObject().put("note","Identical pixels and translated original landmarks; no JPEG or model rerun")
        try {
            val original=HandImageQualityRules.assess(image,frame,onEvidence={_,detail->report.put("originalDetail",detail)})
            val cropped=HandImageQualityRules.assess(crop,cropFrame,onEvidence={_,detail->report.put("cropDetail",detail)})
            report.put("originalStatus",original.name).put("cropStatus",cropped.name)
            assertEquals(HandCaptureStatus.PASSED_HAND_CHECKS,original)
            assertEquals("Cropping alone must not redefine image clarity",original,cropped)
        } finally {
            File(context.cacheDir,"hand_edge_replay").apply {check(isDirectory||mkdirs())}
                .resolve("crop-invariance.json").writeText(report.toString(2))
            crop.recycle();image.recycle()
        }
    }

    @Test fun fullPipelineOnArchivedOriginal() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val directory=File(context.filesDir,"hand_capture_diagnostic/latest")
        assertEquals("033b3357-45be-479e-a4b2-e059c48a233b",
            JSONObject(File(directory,"still.json").readText()).getString("session"))
        val core=HandDetectionCore(context)
        try {
            core.worker.submit {
                check(core.initialize())
                val image=checkNotNull(BitmapFactory.decodeFile(File(directory,"still_original.png").path))
                val analyzer=HandFrameAnalyzer(context,core,onResult={})
                val out=File(context.cacheDir,"hand_edge_replay").apply {check(isDirectory||mkdirs())}
                val report=JSONObject()
                try {
                    val verification=analyzer.verifyForCapture(image)
                    report.put("originalStatus",verification.status.name).put("side",verification.frame.handSides.toString())
                        .put("checkStage",verification.checkStage).put("qualityDetail",verification.qualityDetail)
                    assertEquals(HandCaptureStatus.PASSED_HAND_CHECKS,verification.status)
                    assertEquals(HandSide.RIGHT,verification.frame.handSides.single())
                    fun encode(name: String, bitmap: Bitmap): File {
                        val file=File(out,name)
                        try {file.outputStream().use {assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG,95,it))}}
                        finally {if(bitmap!==image)bitmap.recycle()}
                        return file
                    }
                    val hand=encode("hand.jpg",PalmImageCropper.cropHand(image,verification.frame))
                    val palm=encode("palm.jpg",PalmImageCropper.crop(image,verification.frame))
                    fun dimensions(file: File): Pair<Int,Int> {
                        val options=BitmapFactory.Options().apply {inJustDecodeBounds=true}
                        BitmapFactory.decodeFile(file.path,options)
                        return options.outWidth to options.outHeight
                    }
                    val (hw,hh)=dimensions(hand);val(pw,ph)=dimensions(palm)
                    val pair=SavedHandImage(hand,hw,hh,HandSide.RIGHT,SavedPalmImage(palm,pw,ph))
                    val status=HandSavedImageTester.verifyForStorage(context,core,pair,verification.frame,
                        onFailure={report.put("encodedFailure",it)})
                    report.put("encodedStatus",status.name)
                    assertEquals(HandCaptureStatus.PASSED_HAND_CHECKS,status)
                } finally {
                    File(out,"full-pipeline.json").writeText(report.toString(2))
                    analyzer.close();image.recycle()
                }
            }.get(60,java.util.concurrent.TimeUnit.SECONDS)
        } finally {
            core.close()
            assertTrue(core.worker.awaitTermination(30,java.util.concurrent.TimeUnit.SECONDS))
        }
    }

    @Test fun archivedRightHandAndNegativeControls() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        val directory=File(context.filesDir,"hand_capture_diagnostic/latest")
        val metadata=JSONObject(File(directory,"still.json").readText())
        assertEquals("033b3357-45be-479e-a4b2-e059c48a233b",metadata.getString("session"))
        val jpeg=File(directory,"latest_original.jpg").readBytes()
        val sha=java.security.MessageDigest.getInstance("SHA-256").digest(jpeg)
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        assertEquals("1359860c871d1be4a750e5315fc01f23328a37ac35f610bee97453c49c1e582c",sha)
        val source=File(directory,"still_original.png").readBytes()
        val pixelHash=java.security.MessageDigest.getInstance("SHA-256").digest(source)
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        assertEquals("da07ade2cb07873a7f52971f11b16c0201f0c8a7cb1dc2271725a9c8bf4bd743",pixelHash)
        val original=checkNotNull(BitmapFactory.decodeByteArray(source,0,source.size))
        val result=JSONArray()
        val landmarks=metadata.getJSONObject("raw").getJSONArray("hands").getJSONObject(0).getJSONArray("landmarks")
        val points=(0 until landmarks.length()).map { i ->
            val p=landmarks.getJSONArray(i)
            PointF(p.getDouble(0).toFloat()*original.width,p.getDouble(1).toFloat()*original.height)
        }
        fun checkImage(name: String, bitmap: Bitmap): HandCaptureStatus {
            var detail=""
            val frame=HandFrameResult(handCount=1,imageWidth=bitmap.width,imageHeight=bitmap.height,
                handPoints=listOf(points))
            val status=HandImageQualityRules.assess(bitmap,frame,onEvidence={ _,text -> detail=text })
            result.put(JSONObject().put("case",name).put("status",status.name).put("detail",detail))
            return status
        }
        try {
            val expected=HandCaptureStatus.valueOf(InstrumentationRegistry.getArguments().getString("expectedQuality") ?: "PASSED_HAND_CHECKS")
            val actual=checkImage("original_recorded_pixels",original)
            val small=Bitmap.createScaledBitmap(original,36,48,true)
            val blurred=try { Bitmap.createScaledBitmap(small,original.width,original.height,true) } finally {small.recycle()}
            try {
                assertNotEquals(HandCaptureStatus.PASSED_HAND_CHECKS,checkImage("strong_blur_control",blurred))
                // This fixture's edge samples are above 43% image height; its palm-detail
                // region is below. Preserve the palm so only the finger-edge gate rejects.
                val fingerBlur=checkNotNull(original.copy(Bitmap.Config.ARGB_8888,true))
                try {
                    val band=Rect(0,0,original.width,(original.height*.43).toInt())
                    Canvas(fingerBlur).drawBitmap(blurred,band,band,null)
                    assertNotEquals(HandCaptureStatus.PASSED_HAND_CHECKS,checkImage("finger_only_blur_control",fingerBlur))
                    assertTrue("Control must reach the finger-edge measurement",
                        result.getJSONObject(result.length()-1).getString("detail").contains("วิธี=edge_"))
                } finally {fingerBlur.recycle()}
            }
            finally {blurred.recycle()}
            for((name,color) in listOf("flat_control" to Color.rgb(130,130,130),"dark_control" to Color.BLACK,"bright_control" to Color.WHITE)) {
                val bitmap=Bitmap.createBitmap(original.width,original.height,Bitmap.Config.ARGB_8888)
                try { bitmap.eraseColor(color);assertNotEquals(HandCaptureStatus.PASSED_HAND_CHECKS,checkImage(name,bitmap)) }
                finally { bitmap.recycle() }
            }
            assertEquals(expected,actual)
        } finally {
            original.recycle()
            File(context.filesDir,"hand_edge_replay").apply {check(isDirectory||mkdirs())}
                .resolve("latest.json").writeText(JSONObject().put("jpegSha256",sha).put("pixelPngSha256",pixelHash).put("results",result).toString(2))
        }
    }
}
