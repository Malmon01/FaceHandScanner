package com.example.facehandscanner.camera

import ai.onnxruntime.*
import android.content.Context
import android.graphics.Bitmap
import android.os.Looper
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceLandmark
import java.nio.FloatBuffer
import java.security.MessageDigest

/** Debug-only JPEG assessment. One inference; existing pre-save boundary consumes its result. */
internal class FaceOccShadow : AutoCloseable {
    companion object { const val ENABLED=com.example.facehandscanner.BuildConfig.FACE_OCC_JPEG_ENABLED }
    private var session: OrtSession? = null
    private var contourDetector: com.google.mlkit.vision.face.FaceDetector? = null
    private var closed=false
    private var disabled=false
    private val sha="d5fb2eba1cb2dc08fd5870715d115bff398dbb6fc770bcb4d08e8166616f3593"

    private fun load(context: Context,permit: FaceSavePermit,trace: FacePoseCaptureTrace?,captured: FaceCapturedJpeg? = null): OrtSession {
        session?.let { trace?.event("faceocc_shadow_cache") { "state=cached" };return it }
        permit.requireActive()
        val bytes=context.assets.open("faceocc_shadow/faceocc-original-fp32-opset17.onnx").use { it.readBytes() }
        val digest=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
        check(digest==sha)
        permit.requireActive()
        val created=OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads(4);options.setInterOpNumThreads(1)
            options.setExecutionMode(OrtSession.SessionOptions.ExecutionMode.SEQUENTIAL)
            options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            OrtEnvironment.getEnvironment().createSession(bytes,options)
        }
        try {
            val input=created.inputInfo["rgb_0_1"]?.info as? TensorInfo
            val output=created.outputInfo.values.single().info as? TensorInfo
            check(input?.type==OnnxJavaType.FLOAT && input.shape.contentEquals(longArrayOf(1,3,256,256)))
            check(output?.type==OnnxJavaType.FLOAT && output.shape.contentEquals(longArrayOf(1,1,256,256)))
            permit.requireActive()
            session=created
            trace?.event("faceocc_shadow_model") { "state=cold sha256=$sha ort=${OrtEnvironment.getEnvironment().version} provider=CPU intra=4 inter=1 graph=ALL execution=SEQUENTIAL precision=FP32" }
            return created
        } catch(error: Throwable) { created.close();throw error }
    }

    fun evaluate(context: Context,image: Bitmap,face: Face?,permit: FaceSavePermit,trace: FacePoseCaptureTrace?,captured: FaceCapturedJpeg? = null,
                 glasses: FaceGlassesMask? = null): FaceOccRules.Decision {
        var evidence: FaceOccCaptureEvidence? = null
        var phase="geometry"
        try {
            check(Looper.myLooper()!=Looper.getMainLooper())
            if(closed || disabled || !permit.isActive()) {
                trace?.event("faceocc_shadow_skipped") { "reason=${if(!permit.isActive()) "cancelled" else "unavailable_session"} decisionUsed=true" };return FaceOccRules.unavailable("cancelled_or_unavailable_session")
            }
            if(face==null) { trace?.event("faceocc_shadow_skipped") { "reason=not_one_face decisionUsed=true" };return FaceOccRules.unavailable("not_one_face") }
            fun point(type: Int)=face.getLandmark(type)?.position?.let { p ->
                FaceOccShadowGeometry.Point(p.x.toDouble(),p.y.toDouble()).takeIf {
                    it.x.isFinite() && it.y.isFinite() && it.x>=0 && it.y>=0 && it.x<image.width && it.y<image.height
                }
            }
            val eyes=listOfNotNull(point(FaceLandmark.LEFT_EYE),point(FaceLandmark.RIGHT_EYE)).sortedBy { it.x }
            val mouth=listOfNotNull(point(FaceLandmark.MOUTH_LEFT),point(FaceLandmark.MOUTH_RIGHT)).sortedBy { it.x }
            val nose=point(FaceLandmark.NOSE_BASE)
            if(eyes.size!=2 || mouth.size!=2 || nose==null) {
                trace?.event("faceocc_shadow_skipped") { "reason=missing_five_point_landmarks decisionUsed=true" };return FaceOccRules.unavailable("missing_five_point_landmarks")
            }
            val five=eyes+listOf(nose)+mouth
            phase="contours"
            permit.requireActive()
            // Separate Debug-only contour pass: do NOT alter the original multi-face/quality detector.
            val contourChecker=contourDetector ?: FaceDetection.getClient(FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL).setMinFaceSize(.1f).build())
                .also { contourDetector=it }
            val contourFace=Tasks.await(contourChecker.process(InputImage.fromBitmap(image,0))).singleOrNull()
                ?: return FaceOccRules.unavailable("contour_face_unavailable")
            permit.requireActive()
            fun contour(type: Int)=checkNotNull(contourFace.getContour(type)).points.map { p ->
                FaceOccShadowGeometry.Point(p.x.toDouble(),p.y.toDouble()).also {
                    require(it.x.isFinite() && it.y.isFinite() && it.x>=0 && it.y>=0 && it.x<image.width && it.y<image.height)
                }
            }
            val outline=FaceOccCheekGeometry.Outline(contour(FaceContour.FACE),
                listOf(contour(FaceContour.LEFT_EYE),contour(FaceContour.RIGHT_EYE)),
                contour(FaceContour.NOSE_BOTTOM),contour(FaceContour.LOWER_LIP_BOTTOM))
            val a=FaceOccShadowGeometry.alignment(five,image.height)
            val patches=FaceOccCheekGeometry.windows(five,outline,a)
            trace?.event("faceocc_shadow_regions") { "space=upright_jpeg width=${image.width} height=${image.height} mirror=false scale=${a.scale} dx=${a.dx} dy=${a.dy} patches=${patches.map { it.name }} jaw=NOT_EVALUATED_no_contour cheeks=face_contour_clipped_edge_middle_inner metric=local_nonvisible_not_object_class decisionUsed=true" }
            phase="input"
            val input=trace.timed("faceocc.shadow.input") {
                FaceOccShadowGeometry.tensor(image.width,image.height,a,
                    { y,row -> image.getPixels(row,0,image.width,0,y,image.width,1) },permit::requireActive)
            }
            phase="load"
            val model=trace.timed("faceocc.shadow.load") { load(context,permit,trace) }
            permit.requireActive()
            phase="inference"
            val logits=OnnxTensor.createTensor(OrtEnvironment.getEnvironment(),FloatBuffer.wrap(input),longArrayOf(1,3,256,256)).use { tensor ->
                trace.timed("faceocc.shadow.inference") { model.run(mapOf("rgb_0_1" to tensor)) }.use { result ->
                    // Cancellation during native inference is discarded when it returns; no bitmap/tensor escapes this worker.
                    permit.requireActive()
                    val output=result[0] as OnnxTensor
                    check(output.info.shape.contentEquals(longArrayOf(1,1,256,256)))
                    val buffer=output.floatBuffer;check(buffer.remaining()==65536)
                    FloatArray(65536).also { buffer.get(it) }
                }
            }
            phase="measure"
            val rawMeasured=trace.timed("faceocc.shadow.regions") {
                FaceOccShadowGeometry.measure(logits,a,patches,image.width,image.height,
                    excluded=glasses?.let { g -> { name: String,x: Double,y: Double -> name.startsWith("cheek_") && g.contains(x,y,FaceGlassesMask.CHEEK_MARGIN) } },
                    active=permit::requireActive)
            }
            trace?.event("faceocc_glasses") { "cheekGlassesExcluded=${glasses!=null} marginCells=${FaceGlassesMask.CHEEK_MARGIN} reason=${if(glasses!=null) "eyeglasses_confirmed_and_both_eyes_visible" else "no_confirmed_glasses"}" }
            permit.requireActive()
            val boundaryMeasured=FaceOccBoundaryEvidence.adjust(rawMeasured,logits,a,patches,outline,image.width,image.height,permit::requireActive)
            val measured=FaceOccCheekGeometry.forGate(boundaryMeasured,FaceOccRules.MIN_SAMPLES)
            val decision=FaceOccRules.assess(measured.map { FaceOccRules.Region(it.name,it.samples,it.nonvisible) })
            val triggers=boundaryMeasured.filter {
                val state=FaceOccCheekGeometry.regionAssessment(it).state
                state==decision.state && state!=FaceOccRules.State.CLEAR
            }.map { it.name }
            measured.forEach { m ->
                val regional=FaceOccCheekGeometry.regionAssessment(m)
                val parts=rawMeasured.filter { it.name.startsWith(m.name+"/") }.map {
                    val assessment=FaceOccCheekGeometry.regionAssessment(it)
                    "${it.name}:samples=${it.samples}:nonvisible=${it.nonvisible}:regionAssessment=${assessment.state}:regionReason=${assessment.reason}"
                }
                trace?.event("faceocc_shadow_region") { "region=${m.name} geometry=contour_clipped_cheeks_or_original_core boundaryPolicy=one_pixel_cell_depth_trial parts=$parts samples=${m.samples} nonvisibleSamples=${m.nonvisible} nonvisibleRatio=${m.ratio} logitThreshold=0 decisionUsed=true regionAssessment=${regional.state} regionReason=${regional.reason} overallAssessment=${decision.state} overallReason=${decision.reason} triggerRegions=$triggers profile=${FaceOccRules.PROFILE}" }
            }
            permit.requireActive()
            evidence=FaceOccCaptureEvidence.begin(context,captured,trace?.captureId,sha,decision.state)
            evidence?.record(image,five,outline,a,patches,input,logits,rawMeasured,boundaryMeasured,decision,permit)
            return decision
        } catch(cancelled: java.util.concurrent.CancellationException) {
            evidence?.incomplete("cancelled")
            throw cancelled
        } catch(error: Exception) {
            trace?.event("faceocc_shadow_error") { "phase=$phase type=${error.javaClass.simpleName} cancelled=${!permit.isActive()} decisionUsed=true" }
        } catch(error: LinkageError) {
            disable();trace?.event("faceocc_shadow_error") { "phase=$phase type=${error.javaClass.simpleName} disabled=true decisionUsed=true" }
        } catch(error: OutOfMemoryError) {
            disable();trace?.event("faceocc_shadow_error") { "phase=$phase type=OutOfMemoryError disabled=true decisionUsed=true" }
        }
        evidence?.incomplete("evaluation_error_"+phase)
        return FaceOccRules.unavailable("evaluation_error_"+phase)
    }
    private fun disable() { disabled=true;try { runCatching { contourDetector?.close() } } finally { contourDetector=null;runCatching { session?.close() };session=null } }
    override fun close() { closed=true;disable() } // Called by the existing capture worker after queued requests.
}
