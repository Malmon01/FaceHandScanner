package com.example.facehandscanner.camera

import com.example.facehandscanner.core.CaptureSizePolicy
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Rect
import android.os.Looper
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceLandmark
import java.io.File
import kotlin.math.max
import kotlin.math.min

internal data class FaceCapturedJpeg(val bytes: ByteArray, val width: Int, val height: Int,
    val rotation: Int, val viewport: FacePixelRegion,
    val cameraTimestampNs: Long = 0L, val receivedAtMs: Long = 0L)
internal data class SavedFaceCapture(val files: FaceStoredFiles, val width: Int, val height: Int, val eyeCheck: Bitmap? = null) {
    val file get() = files.face
    fun delete() = files.delete()
}
internal class FacePhotoRejected(message: String) : Exception(message)

/** Debug-only memory diagnostics for sizing the 2 GB RAM floor; never affects a decision.
 * vmHwm is the process-lifetime peak resident size, not per capture. */
/** 2026-11-24 M1 (user approved), TEST BUILDS ONLY: the same memory line outside a capture trace (screen open). */
internal fun debugMemoryLog(context: Context, point: String) {
    if (!com.example.facehandscanner.BuildConfig.DEBUG) return
    runCatching {
        val rss=File("/proc/self/status").readLines().firstOrNull { it.startsWith("VmRSS:") }?.split(Regex("\\s+"))?.getOrNull(1)?.toLongOrNull()
        android.util.Log.i("FaceCaptureFlow","event=memory point=$point vmRssMb=${rss?.div(1024)} nativeAllocMb=${android.os.Debug.getNativeHeapAllocatedSize()/1_048_576}")
        // 2026-11-27: add the PSS split checkpoint in TEST BUILDS ONLY.
        com.example.facehandscanner.core.DebugMemory.log("face_$point")
    }
}
internal fun FacePoseCaptureTrace?.memory(context: Context, point: String) {
    this?.event("memory") {
        fun kb(key: String)=File("/proc/self/status").readLines().firstOrNull { it.startsWith("$key:") }
            ?.split(Regex("\\s+"))?.getOrNull(1)?.toLongOrNull()
        val am=context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val info=android.app.ActivityManager.MemoryInfo().also(am::getMemoryInfo)
        val rt=Runtime.getRuntime()
        fun mb(bytes: Long)=bytes/1_048_576
        "point=$point vmRssMb=${kb("VmRSS")?.div(1024)} vmHwmMb=${kb("VmHWM")?.div(1024)} " +
            "javaUsedMb=${mb(rt.totalMemory()-rt.freeMemory())} javaMaxMb=${mb(rt.maxMemory())} " +
            "nativeAllocMb=${mb(android.os.Debug.getNativeHeapAllocatedSize())} " +
            "deviceAvailMb=${mb(info.availMem)} deviceTotalMb=${mb(info.totalMem)} lowMemory=${info.lowMemory} " +
            "thresholdMb=${mb(info.threshold)} memoryClassMb=${am.memoryClass} lowRamDevice=${am.isLowRamDevice} " +
            "deviceTier=${com.example.facehandscanner.core.DeviceProfiles.current(context).tier}"
    }
}

/** Owns the captured JPEG bytes. Usable photo files are written only after all checks; Debug may export an explicitly armed evidence request. */
internal class FaceCaptureProcessor : AutoCloseable {
    private var detector: com.google.mlkit.vision.face.FaceDetector? = null
    private var closed = false
    private var faceOccShadow: FaceOccShadow? = null
    private var faceHandGuard: FaceHandGuard? = null
    private var eyeContourTrial: FaceEyeContourTrial? = null
    // 2026-11-20 ML Kit -> MediaPipe step A: log-only comparison, never decides.
    private var faceMeshShadow: FaceMeshShadow? = null
    private var blazeShadow: FaceBlazeShadow? = null
    // 2026-11-27: start the JPEG hand scan as soon as its upright bitmap is ready.
    private val handExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "face-photo-hand").apply { isDaemon = true } }
    private fun handGuard(context: Context) =
        faceHandGuard ?: FaceHandGuard(context, photo = true).also { faceHandGuard = it }

    fun prepareHandCheck(context: Context) {
        check(!closed)
        if (FaceHandGuard.ENABLED) handGuard(context).prepare()
    }

    /** One accurate detector per capture worker, reused across retakes. */
    fun prepare(trace: FacePoseCaptureTrace? = null) {
        check(Looper.myLooper() != Looper.getMainLooper())
        check(!closed)
        trace?.event("model_cache") { "group=mlkit_photo state=${if(detector==null) "cold" else "cached"}" }
        if(detector==null) detector=trace.timed("mlkit.client_create") { SharedFaceDetectors.photo }
    }
    // 2026-11-27: preload photo-only face and hand models after live face detection.
    fun prepareForFirstPhoto(context: Context) {
        check(Looper.myLooper() != Looper.getMainLooper())
        if (closed) return
        val shadow = faceMeshShadow ?: FaceMeshShadow(context.applicationContext).also { faceMeshShadow = it }
        shadow.prepare()
        runCatching { prepareHandCheck(context) }
            .onFailure { Log.w("FaceCaptureFlow", "Photo hand model preload failed", it) }
    }
    override fun close() { closed=true;detector=null;try { faceOccShadow?.close() } finally { try { faceHandGuard?.close() } finally { try { eyeContourTrial?.close() } finally { try { faceMeshShadow?.close() } finally { try { blazeShadow?.close() } finally { runCatching { handExecutor.shutdown() } } } } } } }
    fun verifyAndCommit(context: Context, captured: FaceCapturedJpeg,
        classifier: FaceAccessoryClassifier, permit: FaceSavePermit,
        trace: FacePoseCaptureTrace? = null,
        onProgress: (FacePhotoStage) -> Unit = {},
        // 2026-11-25 (user approved, option 1): a small copy of the crop that passed every check, so the result can be
        // shown while the lossless file is still being written. Same pixels as the saved file, scaled to <= 1024.
        onVerifiedPreview: (Bitmap, Int, Int) -> Unit = { _, _, _ -> },
        onVerified: () -> Unit = {}): SavedFaceCapture {
        check(Looper.myLooper() != Looper.getMainLooper())
        var raw: Bitmap? = null
        var upright: Bitmap? = null
        var faceImage: Bitmap? = null
        var stored: FaceStoredFiles? = null
        var completed = false
        // 2026-11-27: retain the hand scan until its result is consumed or the bitmap is released.
        var handScanFuture: java.util.concurrent.Future<FaceHandScan>? = null
        val startedAt=android.os.SystemClock.elapsedRealtime()
        var previousCheckAt=startedAt
        val softFailures = mutableListOf<Pair<String, String>>()
        val evaluateAll = com.example.facehandscanner.BuildConfig.DEBUG && DebugEvaluateAll.enabled
        fun requireQuality(pass: Boolean, rule: String, message: String) {
            val at=android.os.SystemClock.elapsedRealtime()
            Log.i("FaceCaptureFlow", "event=photo_check rule=$rule pass=$pass stageMs=${at-previousCheckAt} totalMs=${at-startedAt}")
            previousCheckAt=at
            trace?.event("jpeg_check") { "rule=$rule pass=$pass verifyElapsedMs=${at-startedAt}" }
            if (!pass) {
                if (!evaluateAll) throw FacePhotoRejected(message)
                if (rule == "decode_bounds" || rule == "one_face" || rule == "eye_geometry") {
                    throw FacePhotoRejected(softFailures.firstOrNull()?.second ?: message)
                }
                softFailures += rule to message
                Log.i("FaceCaptureFlow", "event=evaluate_all_soft_fail rule=$rule")
            }
        }
        try {
          try {
            permit.requireActive()
            onProgress(FacePhotoStage.READ)
            trace.memory(context,"verify_start")
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            trace.timed("jpeg.decode_bounds") { BitmapFactory.decodeByteArray(captured.bytes,0,captured.bytes.size,bounds) }
            requireQuality(bounds.outWidth==captured.width && bounds.outHeight==captured.height &&
                bounds.outWidth>0 && bounds.outHeight>0 && bounds.outWidth.toLong()*bounds.outHeight<=4_000_000L,
                "decode_bounds", "อ่านขนาดภาพไม่สำเร็จ กรุณาถ่ายใหม่")
            raw = trace.timed("jpeg.decode_pixels") { checkNotNull(BitmapFactory.decodeByteArray(captured.bytes,0,captured.bytes.size,
                BitmapFactory.Options().apply { inPreferredConfig=Bitmap.Config.ARGB_8888; inScaled=false })) }
            val matrix = Matrix().apply { setRotate(captured.rotation.toFloat()) }
            val decoded=checkNotNull(raw)
            upright = trace.timed("jpeg.rotate") { if (captured.rotation==0) decoded else Bitmap.createBitmap(decoded,0,0,decoded.width,decoded.height,matrix,true) }
            val image = checkNotNull(upright)
            // Rotation owns a new bitmap; release the decoded original before running models.
            // With rotation=0 both references alias, so the input must remain alive.
            if(raw !== image) { raw?.recycle();raw=null }
            // 2026-11-27: prepare the guard here, then scan while the face checks run.
            if (FaceHandGuard.ENABLED) {
                val guard = handGuard(context)
                handScanFuture = handExecutor.submit(java.util.concurrent.Callable {
                    guard.scan(image, 0L, captured.receivedAtMs, trace)
                })
            }
            val viewport = FaceCropRules.uprightRegion(captured.viewport,captured.width,captured.height,captured.rotation)
            trace?.event("jpeg_input") {
                "cameraTimestampNs=${captured.cameraTimestampNs} receivedAtMs=${captured.receivedAtMs} verifyAtMs=$startedAt " +
                    "raw=${captured.width}x${captured.height} rotationApplied=${captured.rotation} " +
                    "upright=${image.width}x${image.height} viewport=$viewport pixelCropApplied=false mirrorApplied=false " +
                    "mlkitInputRotation=0 detector=ACCURATE landmark=ALL classification=ALL minFaceSize=0.1"
            }
            permit.requireActive()
            FaceHandCaptureEvidence.record(context,captured,trace)
            trace.timed("mlkit.prepare") { prepare(trace) }
            onProgress(FacePhotoStage.FACE)
            val checker=checkNotNull(detector)
            val mlInput=trace.timed("mlkit.input") { InputImage.fromBitmap(image,0) }
            // 2026-11-27: overlap ML Kit with the independent MediaPipe face check.
            val mlTask = checker.process(mlInput)
            val mesh = trace.timed("mediapipe_face.shadow") { (faceMeshShadow ?: FaceMeshShadow(context.applicationContext).also { faceMeshShadow = it }).observe(image,null,trace) }
            val faces = trace.timed("mlkit.inference_and_wait") { Tasks.await(mlTask) }
            trace.memory(context,"m1_after_mlkit_accurate")
            trace.memory(context,"m1_after_mediapipe_photo")
            permit.requireActive()
            // 2026-11-22 step E1: MediaPipe counts the faces; the matching ML Kit face is kept for the box-based checks.
            val mlkitBoxes = faces.map { FaceBox(it.boundingBox.left.toFloat(),it.boundingBox.top.toFloat(),it.boundingBox.right.toFloat(),it.boundingBox.bottom.toFloat()) }
            val count = FaceCountRules.select(mlkitBoxes, mesh?.faceBoxes, image.width, image.height)
            trace?.event("face_count") {
                "outcome=${count.outcome} source=${count.source} reason=${count.reason} mlkitIndex=${count.mlkitIndex} " +
                    "mlkit=${mlkitBoxes.joinToString(";")} mediapipe=${mesh?.faceBoxes?.joinToString(";")} " +
                    "matchOverlapMin=${FaceCountRules.MATCH_OVERLAP_MIN} duplicateOverlapMin=${FaceCountRules.DUPLICATE_OVERLAP_MIN}"
            }
            requireQuality(count.outcome==FaceCountRules.Outcome.ONE,"one_face",
                if (count.outcome==FaceCountRules.Outcome.NO_FACE) "ไม่พบใบหน้า กรุณาจัดหน้าแล้วถ่ายใหม่" else "กรุณาถ่ายทีละคนแล้วถ่ายใหม่")
            val face = faces[checkNotNull(count.mlkitIndex)]
            // 2026-11-23 step F3c-2: the face box comes from MediaPipe (mapped to ML Kit ACCURATE size, FaceBoxMapping)
            // when MediaPipe counted exactly one face; otherwise ML Kit's box as before.
            val meshBox = if (count.source == "mediapipe") mesh?.faceBoxes?.singleOrNull()?.let(FaceBoxMapping::photoFromMesh) else null
            val b = meshBox?.let { android.graphics.Rect(kotlin.math.floor(it.left).toInt(), kotlin.math.floor(it.top).toInt(),
                kotlin.math.ceil(it.right).toInt(), kotlin.math.ceil(it.bottom).toInt()) } ?: face.boundingBox
            // Models that look at a crop around the face (FaceAttribNet mask/sunglasses, the parser/head box, the hand
            // zone) keep ML Kit's box for now: on beard_8265216 the mapped MediaPipe box cut the beard and the mask
            // score rose 0.02 -> 0.76 (build/photo-box-20261123). 2026-11-23 option 1: stays ML Kit until D3 has its own
            // hazy-glasses check; a BlazeFace crop dropped the sunglasses score on hazy glasses (build/blaze-study-20261123).
            val modelBox = face.boundingBox
            trace?.event("box_source") { "source=${if (meshBox != null) "mediapipe_mapped" else "mlkit_fallback"} box=$b modelBox=$modelBox" }
            // Step F3c-1 (log only): the same geometric checks with the MediaPipe box mapped to ML Kit ACCURATE size.
            mesh?.faceBoxes?.singleOrNull()?.let { mp ->
                val m = FaceBoxMapping.photoFromMesh(mp)
                fun checks(l: Float, t: Float, r: Float, bt: Float): String {
                    val w = r - l; val h = bt - t
                    val unclipped = l >= viewport.left && t >= viewport.top && r <= viewport.right && bt <= viewport.bottom
                    val resolution = w >= 160 && h >= 160 && w / viewport.width() >= .15f && h / viewport.height() >= .15f
                    val center = kotlin.math.abs(((l + r) / 2 - viewport.left) / viewport.width() - .5f) <= .25f &&
                        kotlin.math.abs(((t + bt) / 2 - viewport.top) / viewport.height() - .5f) <= .25f
                    return "unclipped=$unclipped resolution=$resolution center=$center"
                }
                trace?.event("photo_box_compare") {
                    "mlkit=${face.boundingBox.let { "${it.left},${it.top},${it.right},${it.bottom}" }} [${face.boundingBox.let { checks(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat()) }}] " +
                        "meshMapped=$m [${checks(m.left, m.top, m.right, m.bottom)}] meshRaw=$mp viewport=$viewport decisionUsed=false"
                }
            }
            requireQuality(b.left>=viewport.left && b.top>=viewport.top && b.right<=viewport.right && b.bottom<=viewport.bottom,
                "unclipped","กรุณาจัดใบหน้าให้เห็นครบในกรอบแล้วถ่ายใหม่")
            requireQuality(b.width()>=160 && b.height()>=160 && b.width().toFloat()/viewport.width()>=.15f &&
                b.height().toFloat()/viewport.height()>=.15f,"resolution","รายละเอียดใบหน้าไม่พอ กรุณาขยับเข้าใกล้แล้วถ่ายใหม่")
            requireQuality(kotlin.math.abs((b.exactCenterX()-viewport.left)/viewport.width()-.5f)<=.25f &&
                kotlin.math.abs((b.exactCenterY()-viewport.top)/viewport.height()-.5f)<=.25f,
                "center","กรุณาจัดใบหน้าให้อยู่กลางกรอบแล้วถ่ายใหม่")
            if(FaceHandGuard.ENABLED) try { FaceHandJpegGate.verifyThenSave(permit, {
                onProgress(FacePhotoStage.HAND)
                trace.memory(context,"m1_before_hand_landmarker")
                val scan=trace.timed("hand_jpeg.inclusive") {
                    try { checkNotNull(handScanFuture).get() }
                    catch (failure: java.util.concurrent.ExecutionException) { throw (failure.cause ?: failure) }
                }
                trace.memory(context,"m1_after_hand_landmarker")
                fun box(l: Double,t: Double,r: Double,bt: Double)=
                    FaceHandRules.Box(l/image.width,t/image.height,r/image.width,bt/image.height)
                val guide=FaceGuideGeometry.calculate(viewport.width().toFloat(),viewport.height().toFloat())
                val faceZone=box(modelBox.left.toDouble(),modelBox.top.toDouble(),modelBox.right.toDouble(),modelBox.bottom.toDouble())
                val guideZone=box(viewport.left+guide.left.toDouble(),viewport.top+guide.top.toDouble(),
                    viewport.left+guide.right.toDouble(),viewport.top+guide.bottom.toDouble())
                trace?.event("hand_jpeg_geometry") {
                    "space=upright_full_image_normalized input=${image.width}x${image.height} viewport=$viewport face=$faceZone expandedFace=${faceZone.expanded()} guide=$guideZone hands=${scan.hands.size} " +
                        "landmarks=${scan.hands.mapIndexed { index,points -> "$index:"+points.mapIndexed { i,p -> "$i:${p.x},${p.y}" } }} mirrorApplied=false decisionUsed=false"
                }
                val decision=FaceHandRules.assess(scan,faceZone,guideZone,onNear = { detail ->
                    trace?.event("hand_jpeg_near_geometry") { "$detail space=upright_full_image_normalized input=${image.width}x${image.height} viewport=$viewport mirrorApplied=false decisionUsed=false" }
                },onIgnored = { detail ->
                    trace?.event("hand_jpeg_ignored_small") { "$detail input=${image.width}x${image.height}" }
                })
                trace?.event("hand_jpeg_decision") { "result=${decision.state} reason=${decision.reason} space=upright_full_image_normalized marginRatio=${FaceHandRules.MARGIN_RATIO}" }
                decision
            }, { Unit }) } catch (rejected: FacePhotoRejected) {
                if (!evaluateAll) throw rejected
                softFailures += "hand_jpeg" to (rejected.message ?: "")
                Log.i("FaceCaptureFlow", "event=evaluate_all_soft_fail rule=hand_jpeg")
            } // Must pass before other JPEG gates, crop or any file creation.
            trace.memory(context,"after_hand_jpeg")
            onProgress(FacePhotoStage.DETAILS)
            // 2026-11-20 step B: head pose from MediaPipe Face when it saw exactly one face; ML Kit pose otherwise.
            val meshPose = mesh?.pose
            // 2026-11-20 step D2: eyes open from MediaPipe blink scores when available; ML Kit probabilities otherwise.
            val meshEyeOpen = FaceMeshEyeOpenRules.assess(mesh?.blinkLeft, mesh?.blinkRight)
            val evidence = FaceFeatureEvidenceMapper.from(face).let { e ->
                meshPose?.let { p -> e.copy(yaw = p.yaw, pitch = p.pitch, roll = p.roll) } ?: e }.let { e ->
                when (meshEyeOpen) {
                    FaceMeshEyeOpenRules.Status.OPEN -> e.copy(leftEyeOpen = 1f, rightEyeOpen = 1f)
                    FaceMeshEyeOpenRules.Status.NOT_OPEN -> e.copy(leftEyeOpen = 0f, rightEyeOpen = 0f)
                    FaceMeshEyeOpenRules.Status.UNKNOWN -> e
                } }
            trace?.event("eye_open_source") {
                "source=${if (meshEyeOpen == FaceMeshEyeOpenRules.Status.UNKNOWN) "mlkit_fallback" else "mediapipe"} status=$meshEyeOpen " +
                    "blinkL=${mesh?.blinkLeft} blinkR=${mesh?.blinkRight} meanMax=${FaceMeshEyeOpenRules.MEAN_MAX} singleMax=${FaceMeshEyeOpenRules.SINGLE_MAX} " +
                    "mlkitOpenL=${face.leftEyeOpenProbability} mlkitOpenR=${face.rightEyeOpenProbability}"
            }
            trace?.event("pose_source") { "source=${if (meshPose != null) "mediapipe" else "mlkit_fallback"} yaw=${evidence.yaw} pitch=${evidence.pitch} roll=${evidence.roll}" }
            FaceEyeDiagnostics.mlkit(trace,evidence)
            val pose = FacePoseRules.assess(evidence.yaw,evidence.pitch,evidence.roll)
            trace?.event("jpeg_pose") {
                "yaw=${evidence.yaw} pitch=${evidence.pitch} roll=${evidence.roll} result=$pose " +
                    "nowMs=${android.os.SystemClock.elapsedRealtime()} profile=${FacePoseRules.PROFILE}"
            }
            requireQuality(pose==FacePoseRules.Status.READY,"pose",
                if(pose==FacePoseRules.Status.UNKNOWN) "ยังประเมินองศาไม่ได้ กรุณาตั้งหน้าตรงแล้วถ่ายใหม่"
                else FacePoseRules.guidance(evidence.yaw,evidence.pitch,evidence.roll)+" แล้วถ่ายใหม่")
            val lightMeasurement = trace.timed("face.light_measure") { measureLight(image,b) }
            val light = lightMeasurement?.let(FaceLightingRules::assess) ?: FaceLightingStatus.UNKNOWN
            trace?.event("jpeg_light") {
                "result=$light mean=${lightMeasurement?.meanBrightness} median=${lightMeasurement?.medianBrightness} darkRatio=${lightMeasurement?.darkRatio} brightRatio=${lightMeasurement?.overexposedRatio} backgroundMean=${lightMeasurement?.backgroundMean} ${lightMeasurement?.study} face=$b source=JPEG_full_range_luma notLux=true"
            }
            requireQuality(light==FaceLightingStatus.READY,"light",light.message+" แล้วถ่ายใหม่")
            val pixels = FaceBitmapPixels(image)
            val sharpness=trace.timed("face.sharpness_measure") { FacePixelSampling.sharpness(pixels,b,FaceImageQuality.PHOTO_SIZE) }
            trace?.event("jpeg_sharpness") { "score=$sharpness min=${FaceImageQuality.MIN_PHOTO_LAPLACIAN_VARIANCE} sampleSize=${FaceImageQuality.PHOTO_SIZE} score96=${FacePixelSampling.sharpness(pixels,b)} face=$b" }
            requireQuality(FaceImageQuality.isSharpPhoto(sharpness),"sharpness",
                "ภาพใบหน้ายังไม่ชัด กรุณาค้างนิ่งขณะถ่ายแล้วถ่ายใหม่")
            permit.requireActive()
            val features = FaceCaptureRules.featureStatus(evidence)
            // Eye-open failure alone cannot identify hair, glare or closed eyes.
            // Defer that rejection until spatial/exposure evidence is available.
            if(features!=FaceFeatureStatus.EYES_UNAVAILABLE)
                requireQuality(features==FaceFeatureStatus.READY,"features",features.message+" แล้วถ่ายใหม่")
            fun eyePoint(type: Int) = face.getLandmark(type)?.position?.let { FaceEyePoint(it.x,it.y) }
            // 2026-11-20 step C: eye centres from MediaPipe (iris centres) when it saw one face; ML Kit otherwise.
            val meshEyes = if (mesh?.firstEye != null && mesh.secondEye != null) mesh.firstEye to mesh.secondEye else null
            val eyeFirst = meshEyes?.first ?: eyePoint(FaceLandmark.LEFT_EYE)
            val eyeSecond = meshEyes?.second ?: eyePoint(FaceLandmark.RIGHT_EYE)
            val eyes=FaceEyeRegions.create(eyeFirst,eyeSecond,
                FacePixelRegion(b.left,b.top,b.right,b.bottom),viewport)
            trace?.event("eye_geometry") {
                "source=${if (meshEyes != null) "mediapipe" else "mlkit_fallback"} left=$eyeFirst right=$eyeSecond " +
                    "mlkitLeft=${eyePoint(FaceLandmark.LEFT_EYE)} mlkitRight=${eyePoint(FaceLandmark.RIGHT_EYE)} " +
                    "face=$b viewport=$viewport valid=${eyes!=null} distance=${eyes?.distance} " +
                    "distanceMinPx=20 distanceMaxFaceWidthRatio=0.85 required=both_finite_inside_face_and_ellipses_inside_viewport"
            }
            requireQuality(eyes!=null,"eye_geometry",FaceEyeStatus.UNKNOWN.message)
            val eyeLight=trace.timed("face.eye_exposure") { FaceEyeQuality.exposure(pixels,checkNotNull(eyes),checkNotNull(lightMeasurement).meanBrightness,trace) }
            requireQuality(eyeLight==FaceEyeStatus.READY,"eye_exposure_"+eyeLight,eyeLight.message)
            permit.requireActive()
            // One spatial inference for both hat corroboration and eye-region hair visibility.
            val releaseModels = com.example.facehandscanner.core.DeviceTierPolicy.releasePhotoModels(
                com.example.facehandscanner.core.DeviceProfiles.current(context).tier)
            if (releaseModels) {
                handScanFuture?.let { runCatching { it.get() } }
                runCatching { faceMeshShadow?.release() }
                runCatching { faceHandGuard?.release() }
                android.util.Log.i("FaceCaptureFlow", "event=photo_models_released group=mesh_hand")
            }
            val accessories = try {
                trace.timed("accessory_check_inclusive") {
                    classifier.check(pixels,modelBox,viewport=viewport,eyes=eyes,faceOutline=if (meshEyes != null) mesh?.faceOutline else null,trace=trace,invokedAtNs=trace?.nowNanos())
                }
            } finally {
                if (releaseModels) {
                    classifier.releaseSegmenters()
                    android.util.Log.i("FaceCaptureFlow", "event=photo_models_released group=segmenters")
                }
            }
            trace.memory(context,"after_accessories_and_parser")
            // 2026-11-23 step G1, TEST BUILDS ONLY, log only: FaceAttribNet on a BlazeFace detector box and on the raw
            // MediaPipe landmark box, next to the ML Kit box it uses today. Never changes the result.
            if (FaceBlazeShadow.STUDY_ENABLED && com.example.facehandscanner.BuildConfig.DEBUG) runCatching {
                val started = android.os.SystemClock.elapsedRealtime()
                val blaze = (blazeShadow ?: FaceBlazeShadow(context.applicationContext).also { blazeShadow = it }).detect(image)
                val blazeMs = android.os.SystemClock.elapsedRealtime() - started
                val ml = FaceBox(modelBox.left.toFloat(), modelBox.top.toFloat(), modelBox.right.toFloat(), modelBox.bottom.toFloat())
                val blazeBox = blaze?.maxByOrNull { it.iou(ml) }?.takeIf { it.iou(ml) > 0f }
                fun region(f: FaceBox) = FacePixelRegion(kotlin.math.floor(f.left).toInt(), kotlin.math.floor(f.top).toInt(),
                    kotlin.math.ceil(f.right).toInt(), kotlin.math.ceil(f.bottom).toInt())
                fun scores(v: FloatArray?) = v?.let { "eyeL=${it[0]} eyeR=${it[1]} glasses=${it[2]} mask=${it[3]} sunglasses=${it[4]}" } ?: "unavailable"
                val blazeScores = blazeBox?.let { classifier.studyAttributes(pixels, region(it), "g1_blaze", trace) }
                // G1b: the BlazeFace box mapped to ML Kit size, clamped to the photo for the study.
                val mapped = blazeBox?.let(FaceBoxMapping::photoFromBlaze)
                val mappedRegion = mapped?.let { m -> region(m).let { r -> FacePixelRegion(r.left.coerceAtLeast(0), r.top.coerceAtLeast(0),
                    r.right.coerceAtMost(image.width), r.bottom.coerceAtMost(image.height)) } }
                val mappedScores = mappedRegion?.let { classifier.studyAttributes(pixels, it, "g1b_blaze_mapped", trace) }
                val meshRaw = mesh?.faceBoxes?.singleOrNull()
                val meshScores = meshRaw?.let { classifier.studyAttributes(pixels, region(it), "g1_mesh_raw", trace) }
                val line = "blazeFaces=${blaze?.size} blazeMs=$blazeMs mlkitBox=$ml blazeBox=$blazeBox blazeIou=${blazeBox?.iou(ml)} " +
                    "blazeHeadCropFits=${blazeBox?.let { FacePixelSampling.headCrop(region(it), image.width, image.height) != null }} " +
                    "mlkit=[mask=${accessories.evidence?.mask} sunglasses=${accessories.evidence?.sunglasses} eyeL=${accessories.leftEyeOpenAttribute} eyeR=${accessories.rightEyeOpenAttribute}] " +
                    "blaze=[${scores(blazeScores)}] mappedBox=$mapped mappedIou=${mapped?.iou(ml)} mappedClamped=${mappedRegion != null && region(mapped) != mappedRegion} " +
                    "mappedHeadCropFits=${mappedRegion?.let { FacePixelSampling.headCrop(it, image.width, image.height) != null }} mapped=[${scores(mappedScores)}] meshRaw=[${scores(meshScores)}] meshBox=$meshRaw status=${accessories.status} decisionUsed=false"
                trace?.event("attrib_box_compare") { line }
                android.util.Log.i("FaceMeshShadow", "event=attrib_box_compare $line")
            }.onFailure { android.util.Log.w("FaceMeshShadow", "event=attrib_box_compare error=${it.javaClass.simpleName}") }
            // Joint JPEG eye evidence is shared across builds and independent of FaceOcc.
            // MediaPipe "not open" is final: FaceAttribNet confirmed smiling, nearly-closed eyes as open (0.99) on 11-20.
            val corroborationAllowed=meshEyeOpen!=FaceMeshEyeOpenRules.Status.NOT_OPEN
            val parserCorroborated=corroborationAllowed && features==FaceFeatureStatus.EYES_UNAVAILABLE && FaceEyeReadinessRules.confirms(
                true,
                evidence.leftEyeOpen,evidence.rightEyeOpen,evidence.eyesAvailable,eyes!=null,eyeLight,
                accessories.status,accessories.eyes,accessories.directEyeDetail,
                accessories.leftEyeOpenAttribute,accessories.rightEyeOpenAttribute) { reason ->
                    trace?.event("eye_corroboration") {
                        "reason=$reason directEyeDetail=${accessories.directEyeDetail} parserVisibility=${accessories.eyes} attributeLeft=${accessories.leftEyeOpenAttribute} attributeRight=${accessories.rightEyeOpenAttribute} profile=${FaceEyeReadinessRules.PROFILE} thresholdsChanged=false"
                    }
                }
            val contourCorroborated=corroborationAllowed && features==FaceFeatureStatus.EYES_UNAVAILABLE && !parserCorroborated &&
                FaceEyeContourRules.candidate(FaceEyeContourTrial.ENABLED,accessories.status,accessories.eyes,
                    accessories.glassesConfirmed,eyeLight,evidence.leftEyeOpen,evidence.rightEyeOpen,
                    accessories.leftEyeOpenAttribute,accessories.rightEyeOpenAttribute) &&
                (eyeContourTrial ?: FaceEyeContourTrial().also { eyeContourTrial=it }).evaluate(image,face,checkNotNull(eyes),permit,trace)
            val eyeCorroborated=parserCorroborated || contourCorroborated
            val resolvedFeatures=FaceCaptureRules.featureStatus(evidence,eyeCorroborated)
            val rejection=trace.timed("photo.merge_rejection_rules") { FaceRejectionReasons.select(accessories.status,accessories.eyes,resolvedFeatures,accessories.headIssue,accessories.evidence,eyeLight,accessories.headCoverConfirmed,accessories.hairIssue) }
            FaceEyeDiagnostics.decision(trace,resolvedFeatures,accessories.eyes,rejection,eyeCorroborated,features,contourCorroborated)
            permit.requireActive()
            FaceEyeCaptureEvidence.record(context,captured,trace,accessories,rejection,
                evidence.leftEyeOpen,evidence.rightEyeOpen,eyes)
            requireQuality(rejection==null,rejection?.code ?: "PHOTO_READY",rejection?.message ?: "")
            // 2026-11-24 D3-5 (user approved, rule B): a reflection patch over the eye or eyelid on glasses.
            val lensReason = FaceLensReflectionRules.reason(mesh?.lensLeft, mesh?.lensRight, accessories.eyeglassesAttribute)
            val lensReject = lensReason != null
            trace?.event("lens_reflection_decision") {
                "reject=$lensReject path=$lensReason bandBlob=${FaceLensReflectionRules.bandBlob(mesh?.lensLeft, mesh?.lensRight)} " +
                    "bright=${FaceLensReflectionRules.bright(mesh?.lensLeft, mesh?.lensRight)} " +
                    "glasses=${accessories.eyeglassesAttribute} bandBlobMin=${FaceLensReflectionRules.BAND_BLOB_MIN} glassesMin=${FaceLensReflectionRules.GLASSES_MIN} " +
                    "brightMin=${FaceLensReflectionRules.BRIGHT_MIN} brightGlassesMin=${FaceLensReflectionRules.BRIGHT_GLASSES_MIN} brightBandMin=${FaceLensReflectionRules.BRIGHT_BAND_MIN}"
            }
            requireQuality(!lensReject,"lens_reflection",FaceEyeStatus.GLARE.message)
            fun saveVerifiedPhoto(): SavedFaceCapture {
                trace.memory(context,"before_save")
                onProgress(FacePhotoStage.CROP)
                val h = accessories.headBounds ?: throw FacePhotoRejected("ตรวจขอบเขตศีรษะไม่สำเร็จ กรุณาถ่ายใหม่")
                val crops = trace.timed("photo.crop_plan") { FaceCropRules.plan(FacePixelRegion(b.left,b.top,b.right,b.bottom),
                    FacePixelRegion(h.left,h.top,h.right,h.bottom),viewport) }
                    ?: throw FacePhotoRejected("กรุณาขยับออกเล็กน้อย ให้มีขอบรอบศีรษะและคาง แล้วถ่ายใหม่")
                // Widen the saved crop around the face until both sides reach 720 (P'Off 2026-11-12); no upscaling.
                val w = CaptureSizePolicy.widenCrop(crops.face.left,crops.face.top,crops.face.right,crops.face.bottom,image.width,image.height)
                val faceCrop = FacePixelRegion(w[0],w[1],w[2],w[3])
                val size = CaptureSizePolicy.check(faceCrop.width(),faceCrop.height(),image.width,image.height)
                trace?.event("crop_size") { "tight=${crops.face.width()}x${crops.face.height()} crop=${faceCrop.width()}x${faceCrop.height()} photo=${image.width}x${image.height} min=${CaptureSizePolicy.MIN_SAVED_SHORT_SIDE} max=${CaptureSizePolicy.MAX_SAVED_SIDE} verdict=$size" }
                when (size) {
                    CaptureSizePolicy.Verdict.OK -> Unit
                    CaptureSizePolicy.Verdict.CAMERA_TOO_SMALL, CaptureSizePolicy.Verdict.MOVE_CLOSER ->
                        throw FacePhotoRejected("กล้องของเครื่องนี้ถ่ายได้ความละเอียดไม่ถึงเกณฑ์ขั้นต่ำ 720 พิกเซล")
                    CaptureSizePolicy.Verdict.TOO_LARGE ->
                        throw FacePhotoRejected("ภาพใบหน้าใหญ่เกิน 1920 พิกเซล กรุณาขยับออกจากกล้องเล็กน้อยแล้วถ่ายใหม่")
                }
                permit.requireActive()
                faceImage = trace.timed("photo.crop_pixels") { Bitmap.createBitmap(image,faceCrop.left,faceCrop.top,faceCrop.width(),faceCrop.height()) }
                onVerified()
                val eyeCheck = runCatching {
                    if (FaceGlassesEyeCheck.wearsGlasses(accessories.eyeglassesAttribute) && eyeFirst != null && eyeSecond != null) {
                        FaceGlassesEyeCheck.stripRegion(eyeFirst, eyeSecond, image.width, image.height)?.let { region ->
                            val strip = Bitmap.createBitmap(image, region.left, region.top, region.width(), region.height())
                            if (strip.width > 1024) {
                                val scaled = Bitmap.createScaledBitmap(strip, 1024, maxOf(1, (strip.height * 1024f / strip.width).toInt()), true)
                                strip.recycle()
                                scaled
                            } else strip
                        }
                    } else null
                }.onFailure { Log.w("FaceCaptureFlow", "event=glasses_eye_strip_failed", it) }.getOrNull()
                Log.i("FaceCaptureFlow", "event=glasses_eye_check offered=${eyeCheck != null} glasses=${accessories.eyeglassesAttribute}")
                runCatching {
                    val crop = checkNotNull(faceImage)
                    val scale = minOf(1f, 1024f / maxOf(crop.width, crop.height))
                    val preview = if (scale < 1f) Bitmap.createScaledBitmap(crop, maxOf(1, (crop.width * scale).toInt()), maxOf(1, (crop.height * scale).toInt()), true)
                        else crop.copy(Bitmap.Config.ARGB_8888, false)
                    onVerifiedPreview(preview, crop.width, crop.height)
                }.onFailure { Log.w("FaceCaptureFlow", "event=verified_preview_failed type=${it.javaClass.simpleName}") }
                stored = FaceCaptureFiles.commit(File(context.applicationContext.filesDir,"face_captures"),permit,trace) { _,file ->
                    permit.requireActive()
                    val crop = checkNotNull(faceImage)
                    trace.timed("file.png_encode_and_write","combined=encoding_and_stream_io") { file.outputStream().use { check(crop.compress(Bitmap.CompressFormat.PNG,100,it)) } }
                    com.example.facehandscanner.core.StorageFull.failIfSimulated(context.filesDir)
                    val encoded = BitmapFactory.Options().apply { inJustDecodeBounds=true }
                    trace.timed("file.encoded_bounds_check") { BitmapFactory.decodeFile(file.absolutePath,encoded) }
                    check(encoded.outWidth==crop.width && encoded.outHeight==crop.height)
                }
                permit.requireActive()
                val saved = SavedFaceCapture(checkNotNull(stored),checkNotNull(faceImage).width,checkNotNull(faceImage).height,eyeCheck)
                completed = true
                Log.i("FaceCaptureFlow","event=photo_set_saved quality=passed crops=1 lossless=true totalMs=${android.os.SystemClock.elapsedRealtime()-startedAt}")
                return saved
            }
            trace?.event("faceocc_jpeg_policy") { "enabled=${FaceOccShadow.ENABLED} modelLoaded=${faceOccShadow!=null}" }
            if (evaluateAll && softFailures.isNotEmpty()) {
                Log.i("FaceCaptureFlow", "event=evaluate_all failures=${softFailures.joinToString("|") { it.first }}")
                throw FacePhotoRejected(softFailures.first().second)
            }
            return if (FaceOccShadow.ENABLED) FaceOccJpegGate.verifyThenSave(permit, {
                val evaluator=faceOccShadow ?: FaceOccShadow().also { faceOccShadow=it }
                evaluator.evaluate(context,image,face,permit,trace,captured,accessories.glassesMask)
            }, ::saveVerifiedPhoto) else saveVerifiedPhoto()
          } catch (rejected: FacePhotoRejected) {
            if (evaluateAll && softFailures.isNotEmpty()) throw FacePhotoRejected(softFailures.first().second)
            throw rejected
          } catch (error: Exception) {
            if (evaluateAll && softFailures.isNotEmpty()) {
                Log.w("FaceCaptureFlow", "event=evaluate_all_error type=${error.javaClass.simpleName}", error)
                throw FacePhotoRejected(softFailures.first().second)
            }
            throw error
          }
        } finally {
            // 2026-11-27: join the scan before recycling any bitmap on every exit path.
            handScanFuture?.let { runCatching { it.get() } }
            trace.memory(context,"verify_end")
            captured.bytes.fill(0)
            if (!completed) stored?.delete()
            listOfNotNull(faceImage,upright,raw).distinct().forEach { bitmap ->
                runCatching { if(!bitmap.isRecycled) bitmap.recycle() }
            }
            trace.memory(context,"after_bitmap_cleanup")
        }
    }

    // JPEG uses full-range RGB luma; preview uses camera Y. Both are evaluated on their own input.
    internal fun measureLight(bitmap: Bitmap, face: Rect): FaceLightMeasurement? {
        val step = max(1, min(face.width(), face.height()) / 64)
        val histogram = IntArray(256)
        var sum = 0L; var count = 0; var dark = 0; var bright = 0
        val study = FaceLightStudy.Builder()
        val cx = face.exactCenterX(); val cy = face.exactCenterY()
        val rx = face.width() * 0.4f; val ry = face.height() * 0.4f
        fun gray(x: Int, y: Int): Int {
            val p = bitmap.getPixel(x, y)
            return (0.299 * ((p ushr 16) and 255) + 0.587 * ((p ushr 8) and 255) +
                0.114 * (p and 255)).toInt().coerceIn(0, 255)
        }
        for (y in face.top until face.bottom step step) for (x in face.left until face.right step step) {
            val nx = (x - cx) / rx; val ny = (y - cy) / ry
            if (nx * nx + ny * ny > 1f) continue
            val value = gray(x, y)
            histogram[value]++; sum += value; count++
            study.add(value, y < cy + face.height() * 0.05f)
            if (value <= 60) dark++
            if (value >= 245) bright++
        }
        if (count < 16) return null
        var cumulative = 0
        val median = histogram.indices.first { cumulative += histogram[it]; cumulative >= (count + 1) / 2 }
        val outer = Rect(max(0, face.left - face.width() / 2), max(0, face.top - face.height() / 2),
            min(bitmap.width, face.right + face.width() / 2), min(bitmap.height, face.bottom + face.height() / 2))
        var bgSum = 0L; var bgCount = 0
        val bgStep = max(1, max(outer.width(), outer.height()) / 96)
        for (y in outer.top until outer.bottom step bgStep) for (x in outer.left until outer.right step bgStep) {
            if (!face.contains(x, y)) { val v = gray(x, y); bgSum += v; bgCount++; study.addBackground(v) }
        }
        return FaceLightMeasurement(sum.toFloat() / count, bright.toFloat() / count,
            dark.toFloat() / count, median.toFloat(), if (bgCount >= 16) bgSum.toFloat() / bgCount else null, study.build())
    }
}
