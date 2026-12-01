package com.example.facehandscanner.camera

import android.graphics.Bitmap
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions

internal class FaceEyeContourTrial : AutoCloseable {
    companion object { const val ENABLED=true }
    private var detector: com.google.mlkit.vision.face.FaceDetector?=null
    fun evaluate(image: Bitmap,face: Face,eyes: FaceEyeRegions,permit: FaceSavePermit,trace: FacePoseCaptureTrace?): Boolean {
        try {
            permit.requireActive()
            val checker=detector ?: FaceDetection.getClient(FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL).setMinFaceSize(.1f).build()).also { detector=it }
            val found=trace.timed("eye_contours.inference") {
                // Keep bitmap ownership until inference completes, as with the primary JPEG pass.
                Tasks.await(checker.process(InputImage.fromBitmap(image,0)))
            }.singleOrNull() ?: return false
            permit.requireActive()
            val a=face.boundingBox;val b=found.boundingBox
            val iw=(minOf(a.right,b.right)-maxOf(a.left,b.left)).coerceAtLeast(0)
            val ih=(minOf(a.bottom,b.bottom)-maxOf(a.top,b.top)).coerceAtLeast(0)
            val intersection=iw.toDouble()*ih
            val union=a.width().toDouble()*a.height()+b.width().toDouble()*b.height()-intersection
            val iou=if(union>0) intersection/union else 0.0
            if(iou<.60) { trace?.event("eye_contour_trial") { "confirmed=false reason=face_mismatch iou=$iou" };return false }
            fun measure(type: Int,center: FaceEyePoint): Double? {
                val points=found.getContour(type)?.points ?: return null
                if(points.any { !it.x.isFinite() || !it.y.isFinite() || it.x<0 || it.y<0 || it.x>=image.width || it.y>=image.height }) return null
                return FaceEyeContourRules.aperture(points.map { FaceEyeContourRules.Point(it.x.toDouble(),it.y.toDouble()) },
                    FaceEyeContourRules.Point(center.x.toDouble(),center.y.toDouble()),eyes.distance.toDouble())
            }
            val left=measure(FaceContour.LEFT_EYE,eyes.first);val right=measure(FaceContour.RIGHT_EYE,eyes.second)
            val confirmed=FaceEyeContourRules.confirms(left,right)
            trace?.event("eye_contour_trial") { "profile=${FaceEyeContourRules.PROFILE} confirmed=$confirmed leftAperture=$left rightAperture=$right min=${FaceEyeContourRules.MIN_APERTURE} max=${FaceEyeContourRules.MAX_APERTURE} iou=$iou source=same_upright_JPEG attributeMin=${FaceEyeContourRules.ATTRIBUTE_MIN}" }
            return confirmed
        } catch(cancelled: java.util.concurrent.CancellationException) { throw cancelled }
        catch(_: Exception) { trace?.event("eye_contour_trial") { "confirmed=false reason=unavailable" };return false }
        catch(_: OutOfMemoryError) { trace?.event("eye_contour_trial") { "confirmed=false reason=memory" };return false }
    }
    override fun close() { detector?.close();detector=null }
}
