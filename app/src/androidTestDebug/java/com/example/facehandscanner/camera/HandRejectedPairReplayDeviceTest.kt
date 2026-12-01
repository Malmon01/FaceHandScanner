package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.PointF
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/** Controlled replay of user-authorized rejected pixels. No model or acceptance override. */
class HandRejectedPairReplayDeviceTest {
    private fun frame(json: JSONObject): HandFrameResult {
        val hands=json.getJSONArray("landmarks")
        return HandFrameResult(handCount=json.getInt("handCount"),imageWidth=json.getInt("width"),imageHeight=json.getInt("height"),
            handPoints=(0 until hands.length()).map {h ->val hand=hands.getJSONArray(h)
                (0 until hand.length()).map {i ->val p=hand.getJSONArray(i);PointF(p.getDouble(0).toFloat(),p.getDouble(1).toFloat())}})
    }
    @Test fun isolateCropJpegAndRedetectedLandmarksOnTheSameCapturedPixels() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val root=File(context.cacheDir,"hand_rejection_evidence")
        val paired=File(root,"case-1793964639788-9ca141ff-2910-4345-83fa-96cb49d4eee5")
        // Diagnostic replay is only meaningful while these consented cache fixtures exist.
        assumeTrue("Rejected-photo fixtures have expired or were evicted",listOf(paired,
            File(root,"case-1793964659518-262a5c0f-8474-4675-8d35-03e79a560523"),
            File(root,"case-1793964709439-cdc9841a-9409-43ea-a2c4-fca059d87c03"))
            .all {File(it,"result.json").isFile && File(it,"original.png").isFile})
        val metadata=JSONObject(File(paired,"result.json").readText())
        assertEquals("encoded_hand",metadata.getString("stage"))
        assertEquals(3L,metadata.getLong("requestId"))
        val files=metadata.getJSONObject("files")
        for(name in listOf("original.png","capture.jpg","palm.jpg")) {
            val sha=MessageDigest.getInstance("SHA-256").digest(File(paired,name).readBytes())
                .joinToString(""){"%02x".format(it.toInt() and 255)}
            assertEquals(files.getJSONObject(name).getString("sha256"),sha)
        }
        val rows=JSONArray()
        val source=frame(metadata.getJSONObject("sourceFrame"))
        val encoded=frame(metadata.getJSONObject("checkedFrame"))
        val original=checkNotNull(BitmapFactory.decodeFile(File(paired,"original.png").path))
        fun measure(name: String,image: Bitmap,points: HandFrameResult): HandCaptureStatus {
            var evidence=""
            val detail=PalmDetailQuality.measure(image,points.handPoints.single())
            val status=HandImageQualityRules.assess(image,points,onEvidence={_,text ->evidence=text})
            rows.put(JSONObject().put("name",name).put("width",image.width).put("height",image.height)
                .put("step",minOf(image.width,image.height)/480.0).put("status",status.name).put("detail",evidence)
                .put("palmVariance",detail?.laplacianVariance).put("palmContrast",detail?.contrast))
            return status
        }
        val output=File(context.cacheDir,"hand_rejection_replay").apply {check(isDirectory||mkdirs())}
        try {
            assertEquals(HandCaptureStatus.PASSED_HAND_CHECKS,measure("original_frozen_landmarks",original,source))
            val bounds=PalmImageCropper.handBounds(source)
            val translated=source.copy(imageWidth=bounds.width(),imageHeight=bounds.height(),
                handPoints=source.handPoints.map {h ->h.map {PointF(it.x-bounds.left,it.y-bounds.top)}})
            val crop=PalmImageCropper.cropHand(original,source)
            try {measure("exact_crop_same_pixels_translated_landmarks",crop,translated)}finally {crop.recycle()}
            val jpeg=checkNotNull(BitmapFactory.decodeFile(File(paired,"capture.jpg").path))
            try {
                assertEquals(bounds.width(),jpeg.width);assertEquals(bounds.height(),jpeg.height)
                measure("jpeg_translated_original_landmarks",jpeg,translated)
                assertEquals(HandCaptureStatus.QUALITY_UNCERTAIN,measure("jpeg_recorded_redetected_landmarks",jpeg,encoded))
                // Same JPEG pixels/landmarks, merely restored to original canvas dimensions.
                val padded=Bitmap.createBitmap(original.width,original.height,Bitmap.Config.ARGB_8888)
                try {
                    Canvas(padded).drawBitmap(jpeg,bounds.left.toFloat(),bounds.top.toFloat(),null)
                    measure("jpeg_original_canvas_translated_original_landmarks",padded,source)
                    val restoredEncoded=encoded.copy(imageWidth=original.width,imageHeight=original.height,
                        handPoints=encoded.handPoints.map {h ->h.map {PointF(it.x+bounds.left,it.y+bounds.top)}})
                    measure("jpeg_original_canvas_recorded_redetected_landmarks",padded,restoredEncoded)
                } finally {padded.recycle()}
            } finally {jpeg.recycle()}
            for(id in listOf("case-1793964659518-262a5c0f-8474-4675-8d35-03e79a560523",
                "case-1793964709439-cdc9841a-9409-43ea-a2c4-fca059d87c03")) {
                val directory=File(root,id);val m=JSONObject(File(directory,"result.json").readText())
                val image=checkNotNull(BitmapFactory.decodeFile(File(directory,"original.png").path))
                try {assertEquals(HandCaptureStatus.valueOf(m.getString("status")),measure(id,image,frame(m.getJSONObject("sourceFrame"))))}
                finally {image.recycle()}
            }
        } finally {
            File(output,"compare.json").writeText(JSONObject().put("case",paired.name).put("rows",rows).toString(2))
            original.recycle()
        }
    }
}
