package com.example.facehandscanner.camera

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import android.graphics.Rect
import android.util.Log
import java.nio.FloatBuffer

data class FaceAccessoryCheck(
    val status: FaceAccessoryStatus,
    val evidence: FaceAccessoryEvidence? = null,
    val headBounds: Rect? = null,
    val eyes: FaceEyeStatus? = null,
    val headIssue: FaceHeadIssue? = null,
    val leftEyeOpenAttribute: Float? = null, val rightEyeOpenAttribute: Float? = null,
    val directEyeDetail: Boolean = false,
    /** Debug FaceOcc comparison only; the commercial-use segmenter has no eyeglasses class, so this stays null. */
    val glassesMask: FaceGlassesMask? = null,
    /** Eyeglasses attribute confirmed with both eye areas visible. */
    val glassesConfirmed: Boolean = false,
    /** Head-cover wording flag; no model sets it since HHC was removed (2026-11-18). */
    val headCoverConfirmed: Boolean = false,
    /** Hood or hair over brows / a face edge, from the same parser labels. */
    val hairIssue: FaceHairIssue? = null,
    /** 2026-11-24 D3-5: FaceAttribNet eyeglasses score (0..1), null when the models did not run. */
    val eyeglassesAttribute: Float? = null
)

/** Estimated head box for crop bounds; FaceAttribNet for mask/sunglasses/glasses; MediaPipe segmenter for occlusion. */
internal class FaceAccessoryClassifier(
    private val timingEnabled: Boolean = false,
    parserThreads: Int = com.example.facehandscanner.BuildConfig.FACE_PARSER_THREADS,
    /** Device comparisons only: replaces the bundled checksum for a named model file. */
    checksumOverrides: Map<String,String> = emptyMap(),
    /** Context for the MediaPipe segmenter (Apache 2.0), which replaced the CelebAMask-HQ parser on 2026-11-17. */
    private val segmentContext: android.content.Context,
    private val loadAsset: (String) -> java.nio.ByteBuffer
) : AutoCloseable {
    private data class Model(val asset: String, val sha256: String)
    private val models = listOf(
        // 2026-11-18: HHC (hat) and MWC (mask) removed. Hat never changed a result after 11-13, and MWC read
        // 0.03 on a real cloth mask that FaceAttribNet's mask head read 1.00 (build/live-segment-20261118).
        // 2026-11-18: YOLO head detector removed; the head box is the ML Kit face expanded by FaceHeadGeometry
        // (covered the YOLO head in 11/11 replay photos, build/remove-hhc-mwc-20261118/replay-headbox.json).
        Model("face_attrib_net.onnx", "a45e2a1c8f9a058cc2e15edd1cad54e4f4c3b767e99e13b978ab8c9ecbf2509d")
    ).map { it.copy(sha256=checksumOverrides[it.asset] ?: it.sha256) }
    private val startupTimings = mutableListOf<Triple<String,Long,Long>>()
    private fun <T> loading(trace: FacePoseCaptureTrace?, work: String, action: () -> T): T {
        if (trace != null) return trace.measure(work,action=action)
        if (!timingEnabled) return action()
        val start=System.nanoTime()
        try { return action() } finally {
            try { startupTimings += Triple(work,start,System.nanoTime()) }
            catch (_: Exception) { } catch (_: OutOfMemoryError) { }
        }
    }
    private var sessions: List<OrtSession>? = null
    private var failed = false
    private var closed = false
    private val segmentation=FaceSegmentation(segmentContext)
    // 2026-11-20: hair segmenter lid bands are used together with the SelfieMulticlass lid bands.
    private val hairStudy=FaceHairSegmentation(segmentContext)
    // 2026-11-27 TEST BUILDS ONLY: "seq_segmenters" in files/memtest.txt runs the hair segmenter and SelfieMulticlass
    // one after another instead of in parallel, to measure the memory peak. Release always runs them in parallel.
    private val sequentialSegmenters: Boolean by lazy {
        com.example.facehandscanner.BuildConfig.DEBUG && runCatching {
            java.io.File(segmentContext.filesDir, "memtest.txt").takeIf { it.exists() }?.readText()?.contains("seq_segmenters") == true
        }.getOrDefault(false)
    }
    // 2026-11-20 speed: the hair segmenter runs on its own thread while SelfieMulticlass runs on the caller's.
    private val hairExecutor=java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r,"face-hair-segmenter").apply { isDaemon=true } }
    // 2026-11-27: run the primary eye segmentation alongside FaceAttribNet.
    private val speculativeExecutor=java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r,"face-segment-early").apply { isDaemon=true } }
    private companion object { const val ATTRIBUTES = 0 }

    private fun load(trace: FacePoseCaptureTrace? = null): List<OrtSession> {
        sessions?.let { trace?.event("model_cache") { "group=accessories state=cached loadCalls=0" }; return it }
        trace?.event("model_cache") { "group=accessories state=cold loadCalls=${models.size}" }
        check(!closed && !failed)
        val created = mutableListOf<OrtSession>()
        try {
            val environment = OrtEnvironment.getEnvironment()
            OrtSession.SessionOptions().use { options ->
                options.setIntraOpNumThreads(1)
                options.setInterOpNumThreads(1)
                options.setExecutionMode(OrtSession.SessionOptions.ExecutionMode.SEQUENTIAL)
                for ((index, model) in models.withIndex()) {
                    options.setIntraOpNumThreads(if (Runtime.getRuntime().availableProcessors() >= 4) 2 else 1)
                    val bytes = loading(trace,"${model.asset}.asset_read") { loadAsset("face_accessories/${model.asset}") }
                    val digest = loading(trace,"${model.asset}.checksum") { com.example.facehandscanner.core.ModelAssets.sha256(bytes) }
                    check(digest == model.sha256) { "Accessory model checksum mismatch: ${model.asset}" }
                    val session = loading(trace,"${model.asset}.session_create") { environment.createSession(bytes, options) }
                    created += session
                    check(index == ATTRIBUTES)
                    val input = session.inputInfo["image"]?.info as? TensorInfo
                    check(input != null && input.type == OnnxJavaType.FLOAT && input.shape.size == 4 &&
                        input.shape.drop(1) == listOf(3L,128L,128L) && session.outputInfo.size == 1) {
                        "Unexpected accessory model input/output: ${model.asset}"
                    }
                    val output=session.outputInfo.values.single().info as? TensorInfo
                    check(output?.type==OnnxJavaType.FLOAT && output.shape.size==2 && output.shape[1]==5L) {
                        "Unexpected face attribute output"
                    }
                }
            }
            sessions = created.toList()
            return checkNotNull(sessions)
        } catch (failure: Exception) {
            created.forEach { it.close() }
            throw failure
        } catch (failure: LinkageError) {
            created.forEach { runCatching { it.close() } }
            throw failure
        } catch (failure: OutOfMemoryError) {
            created.forEach { runCatching { it.close() } }
            throw failure
        }
    }

    /** Load and validate model sessions once, outside the camera frame callback. */
    @Synchronized
    fun prepare(): Boolean {
        if (closed || failed) return false
        // 2026-11-24 L1b (user approved): only the FaceAttribNet sessions load at screen open. SelfieMulticlass (+126 MB)
        // is created on the first photo check and then kept (closing and re-creating MediaPipe tasks leaked ~16 MB per
        // photo in L1, build/load-on-demand-20261124). The hair segmenter was already created on first use.
        return try { load(); debugMemoryLog(segmentContext,"m1_screen_after_onnx_sessions"); true }
        catch (failure: Exception) { unavailable(failure); false }
        catch (failure: LinkageError) { unavailable(failure); false }
        catch (failure: OutOfMemoryError) { unavailable(failure); false }
    }

    // 2026-11-27: preload both accessory segmenters after a live face appears.
    fun prepareSegmenters(): Boolean {
        if (closed || failed) return false
        val segmentationReady = segmentation.prepare()
        val hairReady = hairStudy.prepare()
        return segmentationReady && hairReady
    }

    @Synchronized
    fun releaseSegmenters() {
        runCatching { segmentation.release() }
        runCatching { hairStudy.release() }
    }

    @Synchronized
    fun check(source: FacePixelSource, face: Rect,
              viewport: FacePixelRegion = FacePixelRegion(0,0,source.width,source.height),
              eyes: FaceEyeRegions? = null, trace: FacePoseCaptureTrace? = null,
               invokedAtNs: Long? = null,
              /** 2026-12-17: MediaPipe face oval for the cheek/jaw boxes; last so positional callers keep working. */
              faceOutline: List<FaceEyePoint>? = null): FaceAccessoryCheck {
        trace?.waited("accessory_monitor_wait",invokedAtNs)
        if (closed || failed) return FaceAccessoryCheck(FaceAccessoryStatus.UNAVAILABLE)
        val faceRegion = FacePixelRegion(face.left, face.top, face.right, face.bottom)
        // Estimated head (face + FaceHeadGeometry margins); must lie fully inside the photo.
        val head = trace.timed("head.estimate") { FacePixelSampling.headCrop(faceRegion, source.width, source.height) }
            ?: return FaceAccessoryCheck(FaceAccessoryStatus.INCOMPLETE,headIssue=FaceHeadIssue.CROP_MARGIN)
        var earlyPortrait: FacePixelRegion? = null
        var earlyFuture: java.util.concurrent.Future<FaceSegmentMeasure?>? = null
        return try {
            val loaded = trace.timed("accessory_sessions_prepare") { load(trace) }
            if (trace != null) {
                startupTimings.forEach { (work,start,end) -> trace.historical(work,start,end) }
                startupTimings.clear()
            }
            trace?.event("head_estimate") { "face=$faceRegion head=$head photo=${source.width}x${source.height} model=none" }
            fun attributes(region: FacePixelRegion, reason: String = "primary"): FloatArray = scoreAttributes(loaded,source,region,reason,trace)
            fun sunglasses(region: FacePixelRegion, reason: String): Float = attributes(region,reason)[4]
            fun segmentEyes(portrait: FacePixelRegion, reason: String): FaceSegmentMeasure? = eyes?.let { e ->
                trace?.invocation("face_segmenter",reason)
                // 2026-11-27 TEST BUILDS ONLY: run hair first when opted in; preserve the existing parallel path otherwise.
                val hairStarted=android.os.SystemClock.elapsedRealtime()
                val segmented: FaceSegmentMeasure?
                val hairResult: Result<Pair<Pair<Double,Double>?,Long>>
                if (sequentialSegmenters) {
                    hairResult=runCatching {
                        FaceHairLidRules.lids(hairStudy.labels(source,portrait),FaceHairSegmentation.SIZE,FaceHairSegmentation.HAIR,portrait,e) to
                            (android.os.SystemClock.elapsedRealtime()-hairStarted)
                    }
                    segmented=trace.timed("segment.inclusive","reason=$reason") {
                        val labels=segmentation.labels(source,portrait,trace)
                        FaceSegmentMeasureRules.measure(labels,portrait,e,faceOutline)
                    }
                } else {
                    // Both segmenters read the same pixels; the hair one runs in parallel and is always joined before
                    // returning, so [source] is never read after this function ends. Its failure falls back to SelfieMulticlass only.
                    val hairFuture=hairExecutor.submit(java.util.concurrent.Callable {
                        FaceHairLidRules.lids(hairStudy.labels(source,portrait),FaceHairSegmentation.SIZE,FaceHairSegmentation.HAIR,portrait,e) to
                            (android.os.SystemClock.elapsedRealtime()-hairStarted)
                    })
                    segmented=try {
                        trace.timed("segment.inclusive","reason=$reason") {
                            val labels=segmentation.labels(source,portrait,trace)
                            FaceSegmentMeasureRules.measure(labels,portrait,e,faceOutline)
                        }
                    } finally { runCatching { hairFuture.get() } }
                    hairResult=runCatching { hairFuture.get() }.recoverCatching { throw (it as? java.util.concurrent.ExecutionException)?.cause ?: it }
                }
                val hairLids=hairResult.map { it.first }
                trace?.event("hair_lid") {
                    "hairLidL=${hairLids.getOrNull()?.first} hairLidR=${hairLids.getOrNull()?.second} ms=${hairResult.getOrNull()?.second} " +
                        "waitedMs=${android.os.SystemClock.elapsedRealtime()-hairStarted} parallel=${!sequentialSegmenters} " +
                        "error=${hairLids.exceptionOrNull()?.javaClass?.simpleName} reason=$reason decisionUsed=true"
                }
                val measured=segmented?.copy(hairModelLidLeft=hairLids.getOrNull()?.first,hairModelLidRight=hairLids.getOrNull()?.second)
                trace?.event("segment_measure") {
                    (measured?.let { m -> m.describe()+" eyes=${FaceSegmentRules.eyes(m)} eyeAreaClear=${FaceSegmentRules.eyeAreaClear(m)} issue=${FaceSegmentRules.issue(m)}" }
                        ?: "unavailable") + " reason=$reason faceSkinMin=${FaceSegmentRules.FACE_SKIN_MIN} cheekCoverMax=${FaceSegmentRules.CHEEK_COVER_MAX} " +
                        "jawCoverMax=${FaceSegmentRules.JAW_COVER_MAX} clothCoverMax=${FaceSegmentRules.CLOTH_COVER_MAX} eyeHairMin=${FaceSegmentRules.EYE_HAIR_MIN} eyeVisibleMin=${FaceSegmentRules.EYE_VISIBLE_MIN} decisionUsed=true"
                }
                measured
            }
            // 2026-11-27: start eye segmentation while FaceAttribNet evaluates the face.
            if (eyes != null) {
                earlyPortrait = FaceCropRules.plan(faceRegion,head,viewport)?.face
                earlyPortrait?.let { portrait ->
                    earlyFuture = speculativeExecutor.submit(java.util.concurrent.Callable { segmentEyes(portrait,"primary_spatial") })
                }
            }
            trace.memory(segmentContext,"m1_before_faceattrib")
            val faceAttributes=attributes(faceRegion)
            trace.memory(segmentContext,"m1_after_faceattrib")
            val independentEyesOpen=faceAttributes[0]>=.5f && faceAttributes[1]>=.5f
            // Hat is no longer scored (0 = not a reason); mask comes from FaceAttribNet's independent mask head.
            val evidence=FaceAccessoryEvidence(0f,faceAttributes[4],faceAttributes[3])
            val primary=trace.timed("accessory.primary_rules") { FaceAccessoryRules.assess(evidence) }
            val reviewHat=primary==FaceAccessoryStatus.HAT ||
                (primary==FaceAccessoryStatus.UNCERTAIN && evidence.hat>FaceAccessoryRules.CLEAR_MAX)
            var eyeStatus: FaceEyeStatus? = null
            var directEyeDetail=false
            var headIssue: FaceHeadIssue? = null
            var hairIssue: FaceHairIssue? = null
            val parseEyes=eyes!=null && primary !in listOf(FaceAccessoryStatus.MASK,FaceAccessoryStatus.SUNGLASSES,FaceAccessoryStatus.UNAVAILABLE)
            trace?.event("hat_scalar") { "hat=not_scored attribMask=${evidence.mask} sunglasses=${evidence.sunglasses} primary=$primary reviewHat=$reviewHat clearMax=${FaceAccessoryRules.CLEAR_MAX} presentMin=${FaceAccessoryRules.PRESENT_MIN} decisionUsed=false" }
            trace?.event("eye_parser_plan") { "primary=$primary eyeRegionsAvailable=${eyes!=null} parseEyes=$parseEyes reviewHat=$reviewHat independentEyesOpen=$independentEyesOpen" }
            var glassesConfirmed=false
            val status=if(reviewHat || parseEyes) {
                // Same padded portrait that is eligible for the final saved crop.
                val portrait=trace.timed("segment.portrait_plan") { FaceCropRules.plan(faceRegion,head,viewport)?.face }
                if(portrait==null) { headIssue=FaceHeadIssue.CROP_MARGIN; FaceAccessoryStatus.INCOMPLETE }
                else {
                    val started=android.os.SystemClock.elapsedRealtime()
                    // 2026-11-27: reuse the speculative result only for its matching portrait.
                    val measured=if (!parseEyes) null else if (earlyFuture != null && earlyPortrait == portrait) {
                        try { earlyFuture!!.get() }
                        catch (failure: java.util.concurrent.ExecutionException) { throw (failure.cause ?: failure) }
                    } else segmentEyes(portrait,"primary_spatial")
                    trace.memory(segmentContext,"m1_after_segmenters")
                    eyeStatus=measured?.let(FaceSegmentRules::eyes) ?: if(parseEyes) FaceEyeStatus.UNKNOWN else null
                    directEyeDetail=measured?.let(FaceSegmentRules::eyeAreaClear) ?: false
                    hairIssue=when { measured!=null -> FaceSegmentRules.issue(measured)
                        eyes!=null -> FaceHairIssue.UNMEASURED; else -> null }
                    glassesConfirmed=FaceHatParsingRules.glassesConfirmed(faceAttributes[2],false,independentEyesOpen,eyeStatus)
                    trace?.event("glasses_confirm") { "attribute=${faceAttributes[2]} attributeMin=${FaceAccessoryRules.PRESENT_MIN} independentEyesOpen=$independentEyesOpen eyes=$eyeStatus confirmed=$glassesConfirmed" }
                    // 2026-11-13: a head cover is never a reason by itself, so the hat score no longer changes the status.
                    val resolved=FaceHatParsingRules.combine(evidence,FaceAccessoryStatus.CLEAR)
                    Log.i("FaceCaptureFlow","event=face_spatial_complete status=$resolved elapsedMs=${android.os.SystemClock.elapsedRealtime()-started}")
                    resolved
                }
            } else if(FaceAccessoryConfirmation.needsConfirmation(primary)) {
                val heads=trace.timed("confirmation.head_regions") { FaceAccessoryConfirmation.regions(head,source.width,source.height) }
                trace?.event("confirmation_plan") { "reason=$primary plannedPasses=${heads.size} maximumPasses=2" }
                val faces=if(primary==FaceAccessoryStatus.SUNGLASSES || primary==FaceAccessoryStatus.MASK)
                    trace.timed("confirmation.face_regions") { FaceAccessoryConfirmation.regions(faceRegion,source.width,source.height) } else emptyList()
                val confirmations=if(faces.size!=2) emptyList()
                else heads.indices.map { i ->
                    // Confirm only the positive attribute. Other attributes were already
                    // checked on this same captured photo; do not repeat unrelated models.
                    FaceAccessoryEvidence(
                        evidence.hat,
                        if(primary==FaceAccessoryStatus.SUNGLASSES) sunglasses(faces[i],"confirm_${i+1}_$primary") else evidence.sunglasses,
                        if(primary==FaceAccessoryStatus.MASK) attributes(faces[i],"confirm_${i+1}_$primary")[3] else evidence.mask)
                }
                trace.timed("confirmation.merge_rules","actualPasses=${confirmations.size}") { FaceAccessoryConfirmation.assess(evidence,confirmations) }
            } else primary
            // Sunglasses predictions can also be clear lenses with reflections.
            // Obtain spatial eye evidence before the UI chooses a reason.
            if(eyes!=null && eyeStatus==null && status==FaceAccessoryStatus.SUNGLASSES) {
                val portrait=trace.timed("segment.portrait_plan") { FaceCropRules.plan(faceRegion,head,viewport)?.face }
                if(portrait!=null) {
                    // 2026-11-27: Join speculative segmentation before using the shared segmenters inline.
                    earlyFuture?.let { runCatching { it.get() } }
                    val measured=segmentEyes(portrait,"sunglasses_eye_review")
                    eyeStatus=measured?.let(FaceSegmentRules::eyes) ?: FaceEyeStatus.UNKNOWN
                    directEyeDetail=measured?.let(FaceSegmentRules::eyeAreaClear) ?: false
                }
            }
            Log.i("FaceCaptureFlow", "event=accessory_evidence status=$status hat=${evidence.hat} sunglasses=${evidence.sunglasses} mask=${evidence.mask} eye=$eyeStatus headIssue=$headIssue hairIssue=$hairIssue")
            FaceAccessoryCheck(status, evidence, Rect(head.left, head.top, head.right, head.bottom), eyeStatus, headIssue,faceAttributes[0],faceAttributes[1],directEyeDetail,null,glassesConfirmed,false,hairIssue,faceAttributes[2])
        } catch (failure: Exception) {
            trace?.event("eye_models_unavailable") { "failureType=${failure.javaClass.simpleName} scores=unavailable_or_invalid action=existing_model_unavailable_rejection" }
            // Loaded sessions + a per-image failure (guard byte, invalid score, ROI): reject this
            // photo only. Disabling the classifier here blocked every later capture in the session.
            if(sessions!=null && !closed) {
                Log.e("FaceAccessories", "Accessory inference failed for this photo; capture blocked", failure)
                FaceAccessoryCheck(FaceAccessoryStatus.UNAVAILABLE)
            } else unavailable(failure)
        } catch (failure: LinkageError) {
            unavailable(failure)
        } catch (failure: OutOfMemoryError) {
            unavailable(failure)
        } finally {
            // 2026-11-27: join speculative segmentation before check releases its source.
            earlyFuture?.let { runCatching { it.get() } }
            trace?.summary()
        }
    }

    private fun scoreAttributes(loaded: List<OrtSession>, source: FacePixelSource, region: FacePixelRegion, reason: String, trace: FacePoseCaptureTrace?): FloatArray {
        val input=trace.timed("attributes.roi_input","reason=$reason") { FaceAttributeSampling.tensor(source,region) }
        trace?.invocation("face_attributes",reason)
        return trace.timed("attributes.tensor_create","reason=$reason") {
            OnnxTensor.createTensor(OrtEnvironment.getEnvironment(),FloatBuffer.wrap(input),longArrayOf(1,3,128,128))
        }.use { tensor ->
            trace.timed("attributes.inference","reason=$reason") { loaded[ATTRIBUTES].run(mapOf("image" to tensor)) }.use { result ->
                trace.timed("attributes.output","reason=$reason") {
                    val output=result[0] as? OnnxTensor ?: error("Invalid face attribute output")
                    val buffer=output.floatBuffer
                    check(buffer.remaining()==5)
                    val values=FloatArray(5);buffer.get(values)
                    // Five independent heads, NOT a five-way softmax.
                    trace?.event("eye_attributes") {
                        "reason=$reason roi=$region input=1x3x128x128 preprocess=RGB_area_letterbox_black " +
                            "outputOrder=left_eye_open,right_eye_open,eyeglasses,mask,sunglasses " +
                            "left=${values[0]} right=${values[1]} eyeglasses=${values[2]} mask=${values[3]} sunglasses=${values[4]} " +
                            "independentEyesOpen=${values[0]>=.5f && values[1]>=.5f} openMin=0.5 " +
                            "valuesValid=${values.all { it.isFinite() && it in 0f..1f }} independentHeads=true usedFor=parser_glasses_ambiguity_and_optional_debug_joint_eye_detail"
                    }
                    check(values.all { it.isFinite() && it in 0f..1f })
                    values
                }
            }
        }
    }

    /**
     * 2026-11-23 step G1, TEST BUILDS ONLY, log only: FaceAttribNet scores for another face box on the same photo.
     * Never changes a result. Returns null when the models are not loaded or the box is outside the photo.
     */
    @Synchronized
    fun studyAttributes(source: FacePixelSource, face: FacePixelRegion, reason: String, trace: FacePoseCaptureTrace?): FloatArray? {
        val loaded = sessions ?: return null
        if (closed || failed || face.width() <= 0 || face.height() <= 0 || face.left < 0 || face.top < 0 ||
            face.right > source.width || face.bottom > source.height) return null
        return runCatching { scoreAttributes(loaded, source, face, reason, trace) }.getOrNull()
    }

    private fun unavailable(failure: Throwable): FaceAccessoryCheck {
        failed = true
        sessions?.forEach { runCatching { it.close() } }; sessions = null
        runCatching { segmentation.close() }
        runCatching { hairExecutor.shutdown() }
        runCatching { speculativeExecutor.shutdown() }
        runCatching { hairStudy.close() }
        Log.e("FaceAccessories", "Accessory inference unavailable; capture blocked", failure)
        return FaceAccessoryCheck(FaceAccessoryStatus.UNAVAILABLE)
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        sessions?.forEach { runCatching { it.close() } }; sessions = null
        runCatching { segmentation.close() }
        runCatching { hairExecutor.shutdown() }
        runCatching { speculativeExecutor.shutdown() }
        runCatching { hairStudy.close() }
    }
}
