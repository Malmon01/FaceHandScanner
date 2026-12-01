package com.example.facehandscanner.camera

import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PointF
import androidx.test.platform.app.InstrumentationRegistry
import com.example.facehandscanner.core.HandDetectionCore
import com.example.facehandscanner.storage.HandImageStore
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

/** Real captured pixels plus negative controls. Never publishes images in the user's gallery. */
class HandPairedQualityDeviceTest {
    private val target get()=InstrumentationRegistry.getInstrumentation().targetContext
    private val directory get()=File(target.cacheDir,"hand_rejection_evidence/case-1793964639788-9ca141ff-2910-4345-83fa-96cb49d4eee5")
    private fun metadata(): JSONObject {
        assumeTrue("Consented rejected fixture must exist",File(directory,"result.json").isFile)
        return JSONObject(File(directory,"result.json").readText())
    }
    private fun frame(json: JSONObject): HandFrameResult {
        val points=json.getJSONArray("landmarks").getJSONArray(0)
        return HandFrameResult(1,imageWidth=json.getInt("width"),imageHeight=json.getInt("height"),
            handSides=listOf(HandSide.valueOf(json.getJSONArray("side").getString(0))),handPoses=listOf(HandPose.OPEN),
            handFacings=listOf(HandFacing.PALM),palmTiltDegrees=listOf(json.getJSONArray("tilt").getDouble(0).toFloat()),
            handPoints=listOf((0 until 21).map {i ->val p=points.getJSONArray(i);PointF(p.getDouble(0).toFloat(),p.getDouble(1).toFloat())}))
    }
    @Test fun correctedScaleAndGeometryStillRejectBlurAndBadLightingOnActualJpegPixels() {
        val m=metadata();val source=frame(m.getJSONObject("sourceFrame"));val detected=frame(m.getJSONObject("checkedFrame"))
        val jpeg=checkNotNull(BitmapFactory.decodeFile(File(directory,"capture.jpg").path))
        val reference=HandEncodedQualityReference.fromSource(source,jpeg.width,jpeg.height)
        try {
            assertEquals(HandCaptureStatus.QUALITY_UNCERTAIN,HandImageQualityRules.assess(jpeg,detected))
            assertEquals(HandCaptureStatus.PASSED_HAND_CHECKS,HandImageQualityRules.assessEncoded(jpeg,detected,reference))
            val tiny=Bitmap.createScaledBitmap(jpeg,24,30,true)
            val blur=Bitmap.createScaledBitmap(tiny,jpeg.width,jpeg.height,true);tiny.recycle()
            try {
                assertNotEquals(HandCaptureStatus.PASSED_HAND_CHECKS,HandImageQualityRules.assessEncoded(blur,detected,reference))
                // Blur fingers while leaving palm detail/lighting unchanged: edge guard must still reject.
                val fingers=jpeg.copy(Bitmap.Config.ARGB_8888,true)
                try {
                    val cutoff=listOf(5,9,13,17).minOf {reference.frame.handPoints.single()[it].y}-20f
                    Canvas(fingers).apply {save();clipRect(0f,0f,width.toFloat(),cutoff);drawBitmap(blur,0f,0f,null);restore()}
                    val before=checkNotNull(PalmDetailQuality.measure(jpeg,reference.frame.handPoints.single()))
                    val after=checkNotNull(PalmDetailQuality.measure(fingers,reference.frame.handPoints.single()))
                    assertEquals(before.laplacianVariance,after.laplacianVariance,.0001)
                    var detail=""
                    assertNotEquals(HandCaptureStatus.PASSED_HAND_CHECKS,HandImageQualityRules.assessEncoded(fingers,detected,reference){_,s ->detail=s})
                    assertTrue("Must fail at finger edges, not palm: $detail",detail.contains("edge_support_v2"))
                } finally {fingers.recycle()}
            } finally {blur.recycle()}
            for(color in listOf(Color.BLACK,Color.WHITE,Color.rgb(128,128,128))) {
                val flat=Bitmap.createBitmap(jpeg.width,jpeg.height,Bitmap.Config.ARGB_8888).apply {eraseColor(color)}
                try {assertNotEquals(HandCaptureStatus.PASSED_HAND_CHECKS,HandImageQualityRules.assessEncoded(flat,detected,reference))}
                finally {flat.recycle()}
            }
        } finally {jpeg.recycle()}
    }
    @Test fun mismatchedSideDimensionsGeometryAndBoundFileCannotReuseReference() {
        val m=metadata();val source=frame(m.getJSONObject("sourceFrame"));val detected=frame(m.getJSONObject("checkedFrame"))
        val reference=HandEncodedQualityReference.fromSource(source,detected.imageWidth,detected.imageHeight)
        assertTrue(reference.matchesDetected(detected))
        assertFalse(reference.matchesDetected(detected.copy(handSides=listOf(HandSide.LEFT))))
        assertFalse(reference.matchesDetected(detected.copy(imageWidth=detected.imageWidth+1)))
        assertFalse(reference.matchesDetected(detected.copy(handPoints=detected.handPoints.map {h ->h.map {PointF(it.x+200,it.y)}})))
        val folder=File(target.cacheDir,"paired_quality_binding_${UUID.randomUUID()}").apply {check(mkdir())}
        try {
            val file=File(folder,"capture.jpg").apply {File(directory,"capture.jpg").copyTo(this)}
            reference.writeBoundTo(file,HandEncodedQualityReference.fileFor(file))
            assertNotNull(HandEncodedQualityReference.readFor(file))
            file.appendBytes(byteArrayOf(0))
            try {HandEncodedQualityReference.readFor(file);fail("Modified JPEG must invalidate reference")}
            catch(_: IllegalArgumentException) {}
        } finally {folder.walkBottomUp().forEach {it.delete()}}
    }
    @Test fun fullStoreAndSavedImageRecheckUseSameBoundGeometryWithoutBypassingModels() {
        val m=metadata();val source=frame(m.getJSONObject("sourceFrame"))
        val folder=File(target.cacheDir,"paired_quality_store_${UUID.randomUUID()}").apply {check(mkdir())}
        val context=object: ContextWrapper(target) {
            override fun getApplicationContext()=this
            override fun getFilesDir()=File(folder,"files").apply {mkdirs()}
            override fun getCacheDir()=File(folder,"cache").apply {mkdirs()}
        }
        val core=HandDetectionCore(target)
        try {
            core.worker.submit {
                check(core.initialize())
                val original=checkNotNull(BitmapFactory.decodeFile(File(directory,"original.png").path))
                val analyzer=HandFrameAnalyzer(target,core,onResult={})
                try {
                    assertEquals(HandCaptureStatus.PASSED_HAND_CHECKS,HandImageQualityRules.assess(original,source))
                    val saved=HandImageStore(context).saveVerifiedCrops(original,source,HandSide.RIGHT,
                        validateEncodedPair={pending ->HandSavedImageTester.verifyForStorage(context,core,pending,source)})
                    try {
                        val reference=checkNotNull(HandEncodedQualityReference.readFor(saved.file))
                        val jpeg=checkNotNull(BitmapFactory.decodeFile(saved.file.path))
                        try {
                            val checked=core.withVerificationTestSize(640,"paired_saved_recheck") {analyzer.verifyEncodedCapture(jpeg,reference)}
                            assertEquals(HandCaptureStatus.PASSED_HAND_CHECKS,checked.status)
                            assertEquals(HandSide.RIGHT,checked.frame.handSides.single())
                            val white=Bitmap.createBitmap(jpeg.width,jpeg.height,Bitmap.Config.ARGB_8888).apply {eraseColor(Color.WHITE)}
                            try {
                                assertNotEquals(HandCaptureStatus.PASSED_HAND_CHECKS,
                                    core.withVerificationTestSize(640,"paired_no_hand") {analyzer.verifyEncodedCapture(white,reference)}.status)
                            } finally {white.recycle()}
                        } finally {jpeg.recycle()}
                        assertTrue(saved.deleteFiles());assertFalse(HandEncodedQualityReference.fileFor(saved.file).exists())
                    } finally {saved.deleteFiles()}
                } finally {analyzer.close();original.recycle()}
            }.get(90,TimeUnit.SECONDS)
        } finally {core.close();assertTrue(core.worker.awaitTermination(30,TimeUnit.SECONDS));folder.walkBottomUp().forEach {it.delete()}}
    }
}
