package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class FaceHandLightingProbeDeviceTest {
    /** Explicit replay of the one-shot camera evidence; never reads accepted gallery images. */
    @Test fun replayCapturedFingerTouchingCheek() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val source=File(context.cacheDir,"face_hand_evidence/latest")
        val metadata=JSONObject(File(source,"result.json").readText())
        val bytes=File(source,"capture.jpg").readBytes()
        val hash=java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        assertEquals("5d55cc499c39ee69eb35ee5d4fe8486dc8f397591f47f84caf3303b35b103f02",hash)
        val image=checkNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size))
        val detector=FaceDetection.getClient(FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE).setMinFaceSize(.1f).build())
        try {
            val face=Tasks.await(detector.process(InputImage.fromBitmap(image,0))).single().boundingBox
            FaceHandGuard(context,photo=true).use { guard ->
                val lines=mutableListOf<String>()
                val trace=FacePoseCaptureTrace.create(true,0) { lines+=it }
                val scan=guard.scan(image,0,0,trace)
                fun box(l:Float,t:Float,r:Float,b:Float)=FaceHandRules.Box(
                    (l/image.width).toDouble(),(t/image.height).toDouble(),(r/image.width).toDouble(),(b/image.height).toDouble())
                val guide=FaceGuideGeometry.calculate(image.width.toFloat(),image.height.toFloat())
                val decision=FaceHandRules.assess(scan,box(face.left.toFloat(),face.top.toFloat(),face.right.toFloat(),face.bottom.toFloat()),
                    box(guide.left,guide.top,guide.right,guide.bottom))
                File(context.filesDir,"face_hand_light_probe").apply { mkdirs() }
                    .resolve("live-replay.json").writeText(JSONObject().put("sha256",hash).put("source",metadata)
                        .put("hands",scan.hands.size).put("status",scan.status.name)
                        .put("decision",decision.state.name).put("reason",decision.reason)
                        .put("trace",JSONArray(lines)).toString(2))
                assertEquals(FaceHandScanStatus.AVAILABLE,scan.status)
                assertEquals(FaceHandRules.State.NEAR,decision.state)
            }
        } finally { detector.close();image.recycle() }
    }

    /** Photometry calibration of the production sampler, not real-world camera validation. */
    @Test fun jpegSamplerFeedsExpectedLightDecisions() {
        val face=Rect(40,50,120,150)
        FaceCaptureProcessor().use { processor ->
            for((fg,bg,expected) in listOf(
                Triple(120,120,FaceLightingStatus.READY),Triple(40,40,FaceLightingStatus.TOO_DARK),
                Triple(250,250,FaceLightingStatus.TOO_BRIGHT),Triple(40,250,FaceLightingStatus.BACKLIT),
                Triple(120,250,FaceLightingStatus.READY))) {
                val image=Bitmap.createBitmap(160,200,Bitmap.Config.ARGB_8888)
                try {
                    image.eraseColor(Color.rgb(bg,bg,bg))
                    Canvas(image).drawRect(face,Paint().apply { color=Color.rgb(fg,fg,fg) })
                    val measured=checkNotNull(processor.measureLight(image,face))
                    assertEquals(fg.toFloat(),measured.meanBrightness,.01f)
                    assertEquals(bg.toFloat(),checkNotNull(measured.backgroundMean),.01f)
                    assertEquals(expected,FaceLightingRules.assess(measured))
                } finally { image.recycle() }
            }
        }
    }

    /** Probe only. A missed partial finger must be reported, not hidden by asserting CLEAR is correct. */
    @Test fun inspectRealFingerReference() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        val results=JSONArray()
        val out=File(context.filesDir,"face_hand_light_probe").apply { check(isDirectory || mkdirs()) }
        val detector=FaceDetection.getClient(FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE).setMinFaceSize(.1f).build())
        try {
            FaceHandGuard(context,photo=true).use { guard ->
                for(name in listOf("normal57.jpg","finger_edge.png")) {
                    val bytes=instrumentation.context.assets.open("faceocc_overlay/$name").use { it.readBytes() }
                    val image=checkNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size))
                    try {
                        val face=Tasks.await(detector.process(InputImage.fromBitmap(image,0))).single()
                        val b=face.boundingBox
                        val lines=mutableListOf<String>()
                        val trace=FacePoseCaptureTrace.create(true,results.length().toLong()) { lines+=it }
                        val scan=guard.scan(image,0,0,trace)
                        assertEquals(FaceHandScanStatus.AVAILABLE,scan.status)
                        fun box(l:Double,t:Double,r:Double,bt:Double)=FaceHandRules.Box(l/image.width,t/image.height,r/image.width,bt/image.height)
                        val guide=FaceGuideGeometry.calculate(image.width.toFloat(),image.height.toFloat())
                        val decision=FaceHandRules.assess(scan,box(b.left.toDouble(),b.top.toDouble(),b.right.toDouble(),b.bottom.toDouble()),
                            box(guide.left.toDouble(),guide.top.toDouble(),guide.right.toDouble(),guide.bottom.toDouble()))
                        results.put(JSONObject().put("fixture",name).put("hands",scan.hands.size)
                            .put("status",scan.status.name).put("decision",decision.state.name).put("reason",decision.reason)
                            .put("desiredState",if(name=="finger_edge.png") "NEAR" else "CLEAR")
                            .put("matchesDesired",if(name=="finger_edge.png") decision.state==FaceHandRules.State.NEAR else decision.allowed)
                            .put("limitations",if(name=="finger_edge.png") "Low-resolution cropped screenshot; partial finger, not original camera JPEG. Requires live-camera follow-up." else "Existing JPEG control, not a new camera capture.")
                            .put("trace",JSONArray(lines)))
                        File(out,"latest.json").writeText(JSONObject().put("schema",1).put("results",results).toString(2))
                    } finally { image.recycle() }
                }
            }
        } finally { detector.close() }
    }
}
