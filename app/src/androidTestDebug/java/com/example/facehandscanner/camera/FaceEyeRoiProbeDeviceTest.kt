package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceDetectorOptions
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

/** Diagnostic only: no gate changes and no usable photo commits. Actual source pixels, no upscale. */
class FaceEyeRoiProbeDeviceTest {
    @Test fun compareFullImageAndFaceCrops() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val rows=JSONArray()
        val out=File(instrumentation.targetContext.filesDir,"face_eye_roi_probe").apply { mkdirs() }
        val detector=FaceDetection.getClient(FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL).setMinFaceSize(.1f).build())
        val contours=FaceDetection.getClient(FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL).setMinFaceSize(.1f).build())
        fun score(v: Float?): Any=if(v!=null && v.isFinite()) v else JSONObject.NULL
        try {
            for(name in listOf("clear_glasses_3caef308","normal57","eyes_closed_real")) {
                val bytes=instrumentation.context.assets.open("faceocc_overlay/$name.jpg").use { it.readBytes() }
                val image=checkNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size))
                try {
                    val faces=Tasks.await(detector.process(InputImage.fromBitmap(image,0)),30,TimeUnit.SECONDS)
                    check(faces.size==1)
                    val face=faces.single();val b=face.boundingBox
                    rows.put(JSONObject().put("case",name).put("input","full")
                        .put("left",score(face.leftEyeOpenProbability)).put("right",score(face.rightEyeOpenProbability)))
                    val contourFace=Tasks.await(contours.process(InputImage.fromBitmap(image,0)),30,TimeUnit.SECONDS).singleOrNull()
                    for(type in listOf(FaceContour.LEFT_EYE,FaceContour.RIGHT_EYE)) {
                        val points=contourFace?.getContour(type)?.points ?: emptyList()
                        val row=JSONObject().put("case",name).put("input","contour").put("eye",type)
                            .put("points",JSONArray(points.map { listOf(it.x,it.y) }))
                        if(points.size==16) {
                            val pair=points.flatMap { a -> points.map { b -> a to b } }.maxBy { (a,b) ->
                                (a.x-b.x)*(a.x-b.x)+(a.y-b.y)*(a.y-b.y) }
                            val dx=(pair.second.x-pair.first.x).toDouble();val dy=(pair.second.y-pair.first.y).toDouble()
                            val width=kotlin.math.hypot(dx,dy)
                            val vertical=points.map { (-dy*(it.x-pair.first.x)+dx*(it.y-pair.first.y))/width }
                            row.put("apertureRatio",(vertical.max()-vertical.min())/width)
                        }
                        rows.put(row)
                    }
                    for(padding in listOf(.15,.30)) {
                        val dx=ceil(b.width()*padding).toInt();val dy=ceil(b.height()*padding).toInt()
                        val l=(b.left-dx).coerceAtLeast(0);val t=(b.top-dy).coerceAtLeast(0)
                        val r=(b.right+dx).coerceAtMost(image.width);val bt=(b.bottom+dy).coerceAtMost(image.height)
                        val crop=Bitmap.createBitmap(image,l,t,r-l,bt-t)
                        try {
                            val found=Tasks.await(detector.process(InputImage.fromBitmap(crop,0)),30,TimeUnit.SECONDS)
                            val f=found.singleOrNull()
                            rows.put(JSONObject().put("case",name).put("input","crop").put("padding",padding)
                                .put("region",JSONArray(listOf(l,t,r,bt))).put("faceCount",found.size)
                                .put("left",score(f?.leftEyeOpenProbability)).put("right",score(f?.rightEyeOpenProbability)))
                        } finally { if(crop!==image) crop.recycle() }
                    }
                } finally { image.recycle() }
                File(out,"latest.json").writeText(JSONObject().put("schema",1).put("results",rows).toString(2))
            }
        } finally { detector.close();contours.close() }
    }
}
