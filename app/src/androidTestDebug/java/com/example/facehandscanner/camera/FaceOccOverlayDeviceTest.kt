package com.example.facehandscanner.camera

import ai.onnxruntime.*
import android.graphics.*
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.*
import org.junit.Test
import org.json.JSONObject
import org.json.JSONArray
import java.io.File
import java.nio.FloatBuffer
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** Offline Debug instrumentation only. No camera, production save, or manual contours. */
class FaceOccOverlayDeviceTest {
    private fun hash(bytes: ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it.toInt() and 255) }
    private fun points(p: List<FaceOccShadowGeometry.Point>)=JSONArray(p.map { listOf(it.x,it.y) })
    private fun png(file: File,bitmap: Bitmap) { file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) } }

    private fun assetFor(caseName: String)=when(caseName) {
        "normal" -> "faceocc_overlay/face.png"
        "normal57" -> "faceocc_overlay/normal57.jpg"
        "fringe_original" -> "faceocc_overlay/fringe_original.jpg"
        "eyes_closed_real" -> "faceocc_overlay/eyes_closed_real.jpg"
        "finger_edge" -> "faceocc_overlay/finger_edge.png"
        else -> error("Unknown real reference case: $caseName")
    }
    @Test fun inspectSavedNormalFace() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val requested=InstrumentationRegistry.getArguments().getString("faceOccCase") ?: "normal"
        val cases=if(requested=="minimum_comparison")
            listOf("fringe_original","eyes_closed_real","normal57","normal","finger_edge") else listOf(requested)
        // Preflight the WHOLE real-image set before inference. Never silently omit a negative
        // or manufacture/replace a missing closed-eye image with synthetic pixels.
        val missing=cases.filter { name ->
            try { instrumentation.context.assets.open(assetFor(name)).use { it.read()<0 } }
            catch(_: java.io.IOException) { true }
        }
        check(missing.isEmpty()) { "Missing real reference images (no inference run): "+missing.joinToString { assetFor(it) } }
        val groupId=java.util.UUID.randomUUID().toString()
        val failures=mutableListOf<String>()
        for(name in cases) {
            try { inspectCase(name,groupId) }
            catch(e: Exception) { failures+=name+":"+e.javaClass.simpleName }
        }
        check(failures.isEmpty()) { "Reference execution failed; inspect per-case result.json: "+failures.joinToString() }
    }
    private fun inspectCase(caseName: String,comparisonRunId: String) {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val target=instrumentation.targetContext
        // AGP/UTP pulls this runner-configured directory to the host before APK cleanup.
        // Fail explicitly when run without export configuration; never hide output in filesDir.
        val exportPath=checkNotNull(InstrumentationRegistry.getArguments()
            .getString("additionalTestOutputDir")) { "Run with additionalTestOutputDir configured for AGP export" }
        require(exportPath.isNotBlank())
        assetFor(caseName) // Reject unsupported or synthetic cases before writing output.
        val out=File(exportPath,caseName).apply { check(isDirectory || mkdirs()) { "Cannot create test export directory" } }
        check(out.canWrite()) { "Test export directory is not writable" }
        // Only this test's fixed artifacts; remove stale success output before attempting a new run.
        for(name in listOf("input.png","contours.png","mask.png","overlay.png","logits.f32","result.json")) File(out,name).delete()
        val report=JSONObject().put("case",caseName).put("testSchemaVersion",4).put("testRevision","schema4_eye_joint_faceocc_logits_v1").put("comparisonRunId",comparisonRunId)
            .put("source",when(caseName) {
                "normal" -> "saved cropped PNG; NOT original capture JPEG replay"
                "normal57" -> "actual pre-crop camera JPEG from capture 57cf9693-c455-416b-88be-99fe3d2780ae"
                "fringe_original" -> "original user JPEG; no red annotation; new reference test, not a historical capture replay"
                "eyes_closed_real" -> "user-supplied real closed-eye JPEG; requires source image review before use"
                else -> "photo rectangle cropped from user screenshot; NOT original JPEG; NO manual contour"
            })
            .put("referenceExpectation",when(caseName) {
                "eyes_closed_real" -> "closed eyes: eye readiness must reject; not an exposure/darkness label"
                "finger_edge" -> "real finger covering cheek edge: occlusion must reject; screenshot limitation"
                else -> "visible open eyes and no face occlusion; other quality gates remain independent"
            })
            .put("referenceLimitations","small retrospective set, same person; not independent model validation; no synthetic cases")
            .put("contourSource","ML Kit Android, same decoded bitmap, rotation=0, mirror=false")
        var bitmap: Bitmap?=null
        val photo=FaceDetection.getClient(FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL).setMinFaceSize(.1f).build())
        val contours=FaceDetection.getClient(FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL).setMinFaceSize(.1f).build())
        try {
            val bytes=instrumentation.context.assets.open(assetFor(caseName)).use { it.readBytes() }
            val inputSha=hash(bytes)
            report.put("inputSha256",inputSha)
            if(caseName=="fringe_original") check(inputSha=="fe83b5890c4abc2888889d8b6daf840bb66cb23860d129cccefe348893251b7d") { "Unexpected original JPEG fixture" }
            if(caseName=="normal57") check(inputSha=="4e802ae6a771474fc7bce0751796b8c87d47c3cd050d2c20a23b39504d4866d0") { "Unexpected normal57 JPEG" }
            if(caseName=="eyes_closed_real") check(bytes.size>=2 && bytes[0].toInt() and 255==255 && bytes[1].toInt() and 255==216) { "Use the real original JPEG, not an annotated substitute" }
            val image=checkNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size));bitmap=image
            report.put("width",image.width).put("height",image.height)
            png(File(out,"input.png"),image)
            val inputImage=InputImage.fromBitmap(image,0)
            val face=Tasks.await(photo.process(inputImage),60,TimeUnit.SECONDS).single()
            // Use production JPEG photometry, parser preprocessing, heads and rejection mapping.
            // Record these independently of FaceOcc: this test must expose every blocking stage.
            val viewport=FacePixelRegion(0,0,image.width,image.height)
            fun eyePoint(type:Int)=face.getLandmark(type)?.position?.let { FaceEyePoint(it.x,it.y) }
            val eyes=FaceEyeRegions.create(eyePoint(FaceLandmark.LEFT_EYE),eyePoint(FaceLandmark.RIGHT_EYE),
                FacePixelRegion(face.boundingBox.left,face.boundingBox.top,face.boundingBox.right,face.boundingBox.bottom),viewport)
            val stageEvidence=JSONArray()
            report.put("qualityStageEvidence",stageEvidence)
            val referenceTrace=FacePoseCaptureTrace.create(true,0L) { line ->
                if(listOf("stage=eye_","stage=spatial_","stage=parser_runtime","stage=model_counts").any { line.contains(it) }) stageEvidence.put(line)
            }
            report.put("referenceRunId",referenceTrace?.captureId ?: JSONObject.NULL)
            val referencePixels=FaceBitmapPixels(image)
            val light=FaceCaptureProcessor().use { it.measureLight(image,face.boundingBox) }
            val exposure=if(eyes!=null && light!=null) FaceEyeQuality.exposure(referencePixels,eyes,light.meanBrightness,referenceTrace) else FaceEyeStatus.UNKNOWN
            val featureEvidence=FaceFeatureEvidenceMapper.from(face)
            FaceEyeDiagnostics.mlkit(referenceTrace,featureEvidence)
            val features=FaceCaptureRules.featureStatus(featureEvidence)
            val accessory=FaceAccessoryClassifier(segmentContext=target) { com.example.facehandscanner.core.ModelAssets.map(target.assets,it) }.use {
                it.check(referencePixels,face.boundingBox,viewport,eyes,referenceTrace)
            }
            val sharpnessPass=FaceImageQuality.isSharp(FacePixelSampling.sharpness(referencePixels,face.boundingBox))
            val eyeCorroborated=features==FaceFeatureStatus.EYES_UNAVAILABLE && FaceEyeReadinessRules.confirms(
                (target.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)!=0,
                featureEvidence.leftEyeOpen,featureEvidence.rightEyeOpen,featureEvidence.eyesAvailable,eyes!=null,exposure,
                accessory.status,accessory.eyes,accessory.directEyeDetail,accessory.leftEyeOpenAttribute,accessory.rightEyeOpenAttribute)
            val resolvedFeatures=FaceCaptureRules.featureStatus(featureEvidence,eyeCorroborated)
            val rejection=FaceRejectionReasons.select(accessory.status,accessory.eyes,resolvedFeatures,accessory.headIssue,accessory.evidence,exposure,accessory.headCoverConfirmed)
            FaceEyeDiagnostics.decision(referenceTrace,resolvedFeatures,accessory.eyes,rejection,eyeCorroborated,features)
            report.put("preFaceOcc",JSONObject().put("eyeExposure",exposure.name).put("featureStatus",features.name)
                .put("resolvedFeatureStatus",resolvedFeatures.name).put("eyeCorroborationUsed",eyeCorroborated)
                .put("eyeReadinessProfile",FaceEyeReadinessRules.PROFILE).put("directEyeDetail",accessory.directEyeDetail)
                .put("attributeLeftEyeOpen",accessory.leftEyeOpenAttribute ?: JSONObject.NULL)
                .put("attributeRightEyeOpen",accessory.rightEyeOpenAttribute ?: JSONObject.NULL)
                .put("featureEvidence",JSONObject().put("yaw",featureEvidence.yaw).put("pitch",featureEvidence.pitch).put("roll",featureEvidence.roll)
                    .put("noseAvailable",featureEvidence.noseAvailable).put("mouthAvailable",featureEvidence.mouthAvailable).put("cheeksAvailable",featureEvidence.cheeksAvailable))
                .put("mlkitLeftEyeOpen",face.leftEyeOpenProbability?.takeIf { it.isFinite() } ?: JSONObject.NULL)
                .put("mlkitLeftEyeState",FaceEyeDiagnostics.state(face.leftEyeOpenProbability))
                .put("mlkitLeftEyeMissing",face.leftEyeOpenProbability==null)
                .put("mlkitRightEyeOpen",face.rightEyeOpenProbability?.takeIf { it.isFinite() } ?: JSONObject.NULL)
                .put("mlkitRightEyeState",FaceEyeDiagnostics.state(face.rightEyeOpenProbability))
                .put("mlkitRightEyeMissing",face.rightEyeOpenProbability==null)
                .put("eyeLandmarksAvailable",featureEvidence.eyesAvailable)
                .put("eyeGeometryValid",eyes!=null)
                .put("primaryAccessoryStatus",accessory.evidence?.let { FaceAccessoryRules.assess(it).name } ?: JSONObject.NULL)
                .put("parserEyes",accessory.eyes?.name ?: JSONObject.NULL).put("accessoryStatus",accessory.status.name)
                .put("headIssue",accessory.headIssue?.name ?: JSONObject.NULL)
                .put("hatScore",accessory.evidence?.hat ?: JSONObject.NULL)
                .put("sunglassesScore",accessory.evidence?.sunglasses ?: JSONObject.NULL)
                .put("maskScore",accessory.evidence?.mask ?: JSONObject.NULL)
                .put("rejection",rejection?.code ?: JSONObject.NULL)
                .put("globalLight",light?.let { FaceLightingRules.assess(it).name } ?: "UNKNOWN")
                .put("sharpnessPass",sharpnessPass)
                .put("note","No production commit; independent stage evidence; all production gates remain required"))
            val contourFace=Tasks.await(contours.process(inputImage),60,TimeUnit.SECONDS).single()
            fun point(type: Int)=checkNotNull(face.getLandmark(type)).position.let {
                FaceOccShadowGeometry.Point(it.x.toDouble(),it.y.toDouble()) }
            val five=listOf(point(FaceLandmark.LEFT_EYE),point(FaceLandmark.RIGHT_EYE)).sortedBy { it.x }+
                listOf(point(FaceLandmark.NOSE_BASE))+
                listOf(point(FaceLandmark.MOUTH_LEFT),point(FaceLandmark.MOUTH_RIGHT)).sortedBy { it.x }
            fun contour(type: Int)=checkNotNull(contourFace.getContour(type)).points.map {
                require(it.x.isFinite() && it.y.isFinite() && it.x>=0 && it.y>=0 && it.x<image.width && it.y<image.height)
                FaceOccShadowGeometry.Point(it.x.toDouble(),it.y.toDouble()) }
            val outline=FaceOccCheekGeometry.Outline(contour(FaceContour.FACE),
                listOf(contour(FaceContour.LEFT_EYE),contour(FaceContour.RIGHT_EYE)),
                contour(FaceContour.NOSE_BOTTOM),contour(FaceContour.LOWER_LIP_BOTTOM))
            report.put("five",points(five)).put("faceContour",points(outline.face))
                .put("eyeContours",JSONArray(outline.eyes.map { points(it) }))
                .put("noseContour",points(outline.noseBottom)).put("lipContour",points(outline.lowerLip))
            val marked=image.copy(Bitmap.Config.ARGB_8888,true)
            try {
                val canvas=Canvas(marked);val paint=Paint().apply { color=Color.CYAN;strokeWidth=2f;style=Paint.Style.STROKE }
                for(poly in listOf(outline.face)+outline.eyes+listOf(outline.noseBottom,outline.lowerLip)) {
                    val path=Path();poly.forEachIndexed { i,p -> if(i==0) path.moveTo(p.x.toFloat(),p.y.toFloat()) else path.lineTo(p.x.toFloat(),p.y.toFloat()) }
                    canvas.drawPath(path,paint)
                }
                png(File(out,"contours.png"),marked)
            } finally { marked.recycle() }
            val a=FaceOccShadowGeometry.alignment(five,image.height)
            val windows=FaceOccCheekGeometry.windows(five,outline,a)
            report.put("alignment",JSONObject().put("scale",a.scale).put("dx",a.dx).put("dy",a.dy))
            val input=FaceOccShadowGeometry.tensor(image.width,image.height,a,
                { y,row -> image.getPixels(row,0,image.width,0,y,image.width,1) })
            val model=target.assets.open("faceocc_shadow/faceocc-original-fp32-opset17.onnx").use { it.readBytes() }
            val sha=hash(model);report.put("modelSha256",sha)
            check(sha=="d5fb2eba1cb2dc08fd5870715d115bff398dbb6fc770bcb4d08e8166616f3593")
            val env=OrtEnvironment.getEnvironment()
            val logits=OrtSession.SessionOptions().use { options ->
                options.setIntraOpNumThreads(4);options.setInterOpNumThreads(1)
                options.setExecutionMode(OrtSession.SessionOptions.ExecutionMode.SEQUENTIAL)
                options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                env.createSession(model,options).use { session ->
                    OnnxTensor.createTensor(env,FloatBuffer.wrap(input),longArrayOf(1,3,256,256)).use { tensor ->
                        session.run(mapOf("rgb_0_1" to tensor)).use { result ->
                            val output=result[0] as OnnxTensor
                            check(output.info.shape.contentEquals(longArrayOf(1,1,256,256)))
                            FloatArray(65536).also { output.floatBuffer.get(it) }
                        }
                    }
                }
            }
            // Same inference output, exported by the existing AGP additional-output directory.
            // Floating point values cannot be recovered from the old thresholded mask PNG.
            check(logits.size==65536 && logits.all(Float::isFinite))
            val logitBytes=java.nio.ByteBuffer.allocate(logits.size*4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            logitBytes.asFloatBuffer().put(logits)
            val logitFile=File(out,"logits.f32");logitFile.writeBytes(logitBytes.array())
            check(logitFile.length()==262144L && hash(logitFile.readBytes())==hash(logitBytes.array()))
            report.put("faceOccOutput",JSONObject().put("file","logits.f32").put("dtype","float32")
                .put("byteOrder","little_endian").put("shape",JSONArray(listOf(1,1,256,256)))
                .put("sha256",hash(logitBytes.array())).put("allFinite",true)
                .put("meaning","raw logits; positive=visible, <=0=nonvisible; sigmoid scores are NOT calibrated probabilities")
                .put("inferenceReused",true))
            fun nonvisibleScore(logit:Float):Double {
                val z=logit.toDouble()
                return if(z>=0) { val e=kotlin.math.exp(-z);e/(1+e) } else 1/(1+kotlin.math.exp(z))
            }
            val raw=FaceOccShadowGeometry.measure(logits,a,windows,image.width,image.height)
            val boundaryMeasured=FaceOccBoundaryEvidence.adjust(raw,logits,a,windows,outline,image.width,image.height)
            val merged=FaceOccCheekGeometry.forGate(boundaryMeasured,FaceOccRules.MIN_SAMPLES)
            val decision=FaceOccRules.assess(merged.map { FaceOccRules.Region(it.name,it.samples,it.nonvisible) })
            val beforeDecision=FaceOccRules.assess(FaceOccCheekGeometry.forGate(raw,FaceOccRules.MIN_SAMPLES)
                .map { FaceOccRules.Region(it.name,it.samples,it.nonvisible) })
            report.put("beforeCorrection",JSONObject().put("assessment",beforeDecision.state.name).put("reason",beforeDecision.reason)
                .put("firstTriggerRegion",beforeDecision.region ?: JSONObject.NULL))
                .put("afterCorrection",JSONObject().put("assessment",decision.state.name).put("reason",decision.reason)
                    .put("firstTriggerRegion",decision.region ?: JSONObject.NULL))
            val mask=Bitmap.createBitmap(IntArray(65536) { if(logits[it]<=0f) Color.WHITE else Color.BLACK },256,256,Bitmap.Config.ARGB_8888)
            try { png(File(out,"mask.png"),mask) } finally { mask.recycle() }
            report.put("maskMeaning","white=nonvisible logit<=0; black=visible; same aligned grid as overlay")
            report.put("overallAssessment",decision.state.name).put("overallReason",decision.reason)
                .put("firstTriggerRegion",decision.region ?: JSONObject.NULL)
                .put("regions",JSONArray(raw.map { m ->
                    val assessed=FaceOccCheekGeometry.regionAssessment(m)
                    JSONObject().put("region",m.name).put("samples",m.samples).put("nonvisible",m.nonvisible)
                        .put("ratio",m.ratio ?: JSONObject.NULL).put("regionAssessment",assessed.state.name).put("regionReason",assessed.reason)
                }))
            // Test artifact only, not an acceptance tolerance: retain each excluded pixel's
            // signed location and Euclidean distance to ACTUAL ML Kit contour in model pixels.
            // A shallow depth alone does not prove that the pixel is harmless boundary error.
            val contourModel=outline.face.map { p -> FaceOccShadowGeometry.Point(p.x*a.scale+a.dx,p.y*a.scale+a.dy) }
            fun depth(x: Double,y: Double): Double = contourModel.indices.minOf { i ->
                val p=contourModel[i];val q=contourModel[(i+1)%contourModel.size]
                val dx=q.x-p.x;val dy=q.y-p.y;val length2=dx*dx+dy*dy
                val u=if(length2==0.0) 0.0 else (((x-p.x)*dx+(y-p.y)*dy)/length2).coerceIn(0.0,1.0)
                kotlin.math.hypot(x-p.x-u*dx,y-p.y-u*dy)
            }
            val excluded=JSONArray()
            for(y in 0..255) for(x in 0..255) {
                if(logits[y*256+x]>0f) continue
                val px=(x-a.dx)/a.scale;val py=(y-a.dy)/a.scale
                if(px<0 || py<0 || px>=image.width || py>=image.height) continue
                val part=windows.firstOrNull { it.name.startsWith("cheek") && it.contains(px,py) } ?: continue
                excluded.put(JSONObject().put("region",part.name).put("modelX",x).put("modelY",y)
                    .put("sourceX",px).put("sourceY",py).put("logit",logits[y*256+x])
                    .put("nonvisibleScore",nonvisibleScore(logits[y*256+x]))
                    .put("contourDepthModelPixels",depth(x.toDouble(),y.toDouble()))
                    .put("pixelCellDepthModelPixels",FaceOccBoundaryEvidence.depthToPixelCell(contourModel,x.toDouble(),y.toDouble())))
            }
            check(excluded.length()==raw.filter { it.name.startsWith("cheek") }.sumOf { it.nonvisible })
            report.put("nonvisibleCheekPixels",excluded).put("depthUsedForDecision",true).put("decisionDepthMetric","pixelCellDepthModelPixels")
                .put("boundaryPolicy","one_pixel_cell_depth_trial")
                .put("effectiveRegions",JSONArray(boundaryMeasured.map { JSONObject().put("region",it.name).put("samples",it.samples).put("nonvisible",it.nonvisible) }))
            // Three panels on the EXACT model grid: input / cheek bands / mask over same bands.
            val pixels=IntArray(768*256)
            fun blend(c: Int,t: Int)=Color.rgb((Color.red(c)+Color.red(t))/2,(Color.green(c)+Color.green(t))/2,(Color.blue(c)+Color.blue(t))/2)
            for(y in 0..255) for(x in 0..255) {
                val i=y*256+x
                val c=Color.rgb((input[i]*255).toInt(),(input[65536+i]*255).toInt(),(input[131072+i]*255).toInt())
                val px=(x-a.dx)/a.scale;val py=(y-a.dy)/a.scale
                val w=if(px>=0 && py>=0 && px<image.width && py<image.height)
                    windows.firstOrNull { it.name.startsWith("cheek") && it.contains(px,py) } else null
                val tint=when(w?.name?.substringAfter('/')) { "edge" -> Color.YELLOW;"middle" -> Color.CYAN;"inner" -> Color.GREEN;else -> c }
                pixels[y*768+x]=c
                pixels[y*768+256+x]=if(w==null)c else blend(c,tint)
                pixels[y*768+512+x]=if(w!=null && logits[i]<=0) Color.RED else if(logits[i]<=0) blend(c,Color.BLUE) else if(w!=null)blend(c,tint) else c
            }
            val overlay=Bitmap.createBitmap(pixels,768,256,Bitmap.Config.ARGB_8888)
            try { png(File(out,"overlay.png"),overlay) } finally { overlay.recycle() }
            report.put("legend","left=input; center=edge yellow/middle cyan/inner green; right=nonvisible inside cheek RED, outside cheek blue; same model grid")
            // Independent model diagnostics above do NOT mean the image is ready to save.
            // Match the JPEG gate order, with production helpers for quality, reasons,
            // crop plan and FaceOcc rejection. The continuation below writes no usable photo.
            val blockers=JSONArray()
            fun block(ok:Boolean,code:String) { if(!ok) blockers.put(code) }
            val b=face.boundingBox
            block(image.width.toLong()*image.height<=4_000_000L,"decode_bounds")
            block(b.left>=0 && b.top>=0 && b.right<=image.width && b.bottom<=image.height,"unclipped")
            block(b.width()>=160 && b.height()>=160 && b.width().toFloat()/image.width>=.15f && b.height().toFloat()/image.height>=.15f,"resolution")
            block(kotlin.math.abs(b.exactCenterX()/image.width-.5f)<=.25f && kotlin.math.abs(b.exactCenterY()/image.height-.5f)<=.25f,"center")
            block(FacePoseRules.assess(featureEvidence.yaw,featureEvidence.pitch,featureEvidence.roll)==FacePoseRules.Status.READY,"pose")
            block(light!=null && FaceLightingRules.assess(light)==FaceLightingStatus.READY,"light")
            block(sharpnessPass,"sharpness")
            if(resolvedFeatures!=FaceFeatureStatus.EYES_UNAVAILABLE) block(resolvedFeatures==FaceFeatureStatus.READY,"FEATURE_"+resolvedFeatures.name)
            block(eyes!=null,"eye_geometry")
            block(exposure==FaceEyeStatus.READY,"EYE_"+exposure.name)
            if(rejection!=null && exposure==FaceEyeStatus.READY) blockers.put(rejection.code)
            var faceOccClearContinuation=false
            try { FaceOccJpegGate.verifyThenSave(FaceSavePermit(), { decision }, { faceOccClearContinuation=true }) }
            catch(rejected: FacePhotoRejected) { report.put("faceOccGateRejectionMessage",rejected.message) }
            if(!faceOccClearContinuation) blockers.put("FACEOCC_"+decision.state.name)
            val h=accessory.headBounds
            val cropPlan=h?.let { FaceCropRules.plan(FacePixelRegion(b.left,b.top,b.right,b.bottom),FacePixelRegion(it.left,it.top,it.right,it.bottom),viewport) }
            block(cropPlan!=null,"crop_plan")
            val reachedReadyContinuation=blockers.length()==0 && faceOccClearContinuation
            report.put("referenceDecision",JSONObject().put("firstBlocker",if(blockers.length()>0) blockers.getString(0) else JSONObject.NULL)
                .put("allBlockers",blockers).put("assessmentReady",reachedReadyContinuation).put("usablePhotoWritten",false)
                .put("scope","offline reference: production stage rules and FaceOcc gate; excludes camera lifecycle and file commit"))
            report.put("testStatus","completed; gate outcome is evidence, not an assertion that normal must pass")
        } catch(e: Throwable) {
            report.put("testStatus","failed").put("error",e.javaClass.simpleName).put("message",e.message)
            throw e
        } finally {
            try { photo.close() } finally { try { contours.close() } finally { bitmap?.recycle() } }
            File(out,"result.json").writeText(report.toString(2))
        }
    }
}
