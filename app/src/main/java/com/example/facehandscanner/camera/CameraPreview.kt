package com.example.facehandscanner.camera

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.example.facehandscanner.core.LensFacing
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.facehandscanner.core.CameraIssue
import com.example.facehandscanner.core.CameraIssueRules
import java.io.File
import java.util.concurrent.Executors

@Composable
fun CameraPreview(
    modifier: Modifier = Modifier,
    lensFacing: Int = LensFacing.FRONT,
    onGuidance: (String) -> Unit = {},
    onCaptureBusy: (Boolean) -> Unit = {},
    guidance: String = FacePlacementGuidance.WAITING
) {
    val context = LocalContext.current
    val showPoseNumbers = remember(context) {
        (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestGuidance = rememberUpdatedState(onGuidance)
    val latestBusy = rememberUpdatedState(onCaptureBusy)
    var previewSize by remember { mutableStateOf(IntSize.Zero) }
    var savedFace by remember(lensFacing) { mutableStateOf<SavedFaceCapture?>(null) }
    var showSaved by remember(lensFacing) { mutableStateOf(false) }
    // 2026-11-25 (user approved, option 1): the passed photo is shown before its file is written.
    var verifiedPreview by remember(lensFacing) { mutableStateOf<Triple<android.graphics.Bitmap, Int, Int>?>(null) }
    var rejectedPhoto by remember(lensFacing) { mutableStateOf<String?>(null) }
    var lastKept by remember(lensFacing) { mutableStateOf<Pair<String, String>?>(null) }
    var armed by remember(lensFacing) { mutableStateOf(true) }
    var glassesTip by remember(lensFacing) { mutableStateOf(false) }
    var restartCapture by remember { mutableStateOf<(() -> Unit)?>(null) }
    var guideFeedback by remember(lensFacing) { mutableStateOf(FaceGuideFeedback()) }
    var photoProcessing by remember(lensFacing) { mutableStateOf(false) }
    var countStep by remember(lensFacing) { mutableStateOf(0) }
    var processingScreenDue by remember(lensFacing) { mutableStateOf(false) }
    var photoSaving by remember(lensFacing) { mutableStateOf(false) }
    var photoStage by remember(lensFacing) { mutableStateOf(FacePhotoStage.READ) }
    var cameraFailed by remember(lensFacing) { mutableStateOf(false) }
    var cameraGeneration by remember(lensFacing) { mutableStateOf(0) }
    // 2026-11-24 memory study, TEST BUILDS ONLY: "no_overlay" in files/memtest.txt hides the oval guide overlay.
    val memNoOverlay = remember(context) { com.example.facehandscanner.BuildConfig.DEBUG &&
        runCatching { java.io.File(context.filesDir, "memtest.txt").takeIf { it.exists() }?.readText()?.contains("no_overlay") == true }.getOrDefault(false) }
    // 2026-11-26 C10-1 (user approved, option A): the face screen is Camera2 only (CameraX branch, fallback and the
    // test switch removed). A phone whose Camera2 setup fails shows the camera error; "take again" rebuilds it.
    val textureView = remember(context) { android.view.TextureView(context) }
    val surfaceView: android.view.View = textureView
    Box(modifier.clipToBounds()) {
        AndroidView(factory = { surfaceView }, modifier = Modifier.fillMaxSize().onSizeChanged { previewSize = it })
        if ((photoProcessing && processingScreenDue) || showSaved || rejectedPhoto != null) {
            // Hide the moving camera, without taking or retaining another image.
            FacePhotoProcessing(saving = photoSaving, stage = photoStage)
        } else if (!memNoOverlay) {
            FaceGuideOverlay(Modifier.fillMaxSize(), guideFeedback, guidance) // pose is still gated, just not shown
            if (armed && glassesTip) Text(FaceGlassesEyeCheck.CAMERA_TIP,
                Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp).fillMaxWidth(.9f)
                    .background(Color.Black.copy(alpha = .6f), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
                color = Color.White, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        if (!armed && !photoProcessing && !showSaved && rejectedPhoto == null) {
            Button(onClick = {
                rejectedPhoto = null; lastKept = null; armed = true; savedFace = null; verifiedPreview = null; guideFeedback = FaceGuideFeedback()
                // A failed camera open closed its analyzer: rebuild the whole camera effect.
                if (cameraFailed) { cameraFailed = false; cameraGeneration++ } else restartCapture?.invoke()
            },
                modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp)) {
                Text("ถ่ายใบหน้าอีกครั้ง")
            }
        }
    }
    if (showSaved && (savedFace != null || verifiedPreview != null)) {
        SavedFaceCaptureDialog(savedFace, verifiedPreview,
            onClose = { if (savedFace?.eyeCheck != null) Log.i("FaceCaptureFlow", "event=glasses_eye_check result=accept"); showSaved = false },
            onRetake = { showSaved = false; rejectedPhoto = null; lastKept = null; savedFace = null; verifiedPreview = null; armed = true; guideFeedback = FaceGuideFeedback(); restartCapture?.invoke() },
            onRetakeDelete = { savedFace?.delete(); Log.i("FaceCaptureFlow", "event=glasses_eye_check result=retake"); glassesTip = true; showSaved = false; rejectedPhoto = null; lastKept = null; savedFace = null; verifiedPreview = null; armed = true; guideFeedback = FaceGuideFeedback(); restartCapture?.invoke() },
            labelSlot = if (com.example.facehandscanner.BuildConfig.DEBUG && GlassesLabelStore.isOn(context.filesDir)) {
                { GlassesLabelButtons(lastKept, "saved", null) }
            } else null)
    }
    if (rejectedPhoto != null) {
        FaceCaptureFailureDialog(checkNotNull(rejectedPhoto),
            onClose = { rejectedPhoto = null },
            onRetake = {
                rejectedPhoto = null; lastKept = null; showSaved = false; savedFace = null; verifiedPreview = null; armed = true
                guideFeedback = FaceGuideFeedback(); restartCapture?.invoke()
            },
            labelSlot = if (com.example.facehandscanner.BuildConfig.DEBUG && GlassesLabelStore.isOn(context.filesDir)) {
                { GlassesLabelButtons(lastKept, "rejected", rejectedPhoto) }
            } else null)
    }
    val latestArmed = rememberUpdatedState(armed)
    DisposableEffect(surfaceView, lifecycleOwner, lensFacing, previewSize, cameraGeneration) {
        if (previewSize.width <= 0 || previewSize.height <= 0) return@DisposableEffect onDispose {}
        val main = ContextCompat.getMainExecutor(context)
        val handler = Handler(Looper.getMainLooper())
        // 2026-12-01: TEST BUILDS ONLY collect gravity context for face captures.
        val debugGravityRegistration = if (com.example.facehandscanner.BuildConfig.DEBUG) runCatching {
            DebugGravity.lensFacing = lensFacing
            val manager = context.getSystemService(android.hardware.SensorManager::class.java)
            val sensor = manager?.getDefaultSensor(android.hardware.Sensor.TYPE_GRAVITY)
                ?: manager?.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER)
            val listener = DebugGravity.listener()
            if (manager != null && sensor != null) {
                manager.registerListener(listener, sensor, android.hardware.SensorManager.SENSOR_DELAY_GAME)
                manager to listener
            } else null
        }.onFailure { Log.w("DebugCapture", "Could not register face gravity sensor", it) }.getOrNull() else null
        val analysisWorker = Executors.newSingleThreadExecutor()
        val lightLatch = FaceLightLatch()
        var lastLiveLighting: FaceLightMeasurement? = null
        val captureWorker = Executors.newSingleThreadExecutor()
        val accessoryClassifier = FaceAccessoryClassifier(timingEnabled=showPoseNumbers,segmentContext=context.applicationContext) { path -> com.example.facehandscanner.core.ModelAssets.map(context.applicationContext.assets,path) }
        val photoProcessor = FaceCaptureProcessor()
        // 2026-11-27: request the photo-model preload only once per camera effect.
        val photoModelsPreloadRequested = java.util.concurrent.atomic.AtomicBoolean(false)
        var photoStartupTiming: Pair<Long,Long>? = null
        // Load sessions only; no live photo is sent through the heavy models.
        captureWorker.execute {
            // Remove legacy temporary/debug photos. Accepted capture sets remain untouched.
            val legacyEvidenceRemoved = FaceLegacyEvidenceCleanup.remove(context.filesDir,context.noBackupFilesDir)
            if (showPoseNumbers) Log.i("FacePoseCapture","stage=legacy_cleanup complete=$legacyEvidenceRemoved")
            listOf("face_captures/.pending", "face_captures/.staging").forEach {
                runCatching { File(context.filesDir,it).deleteRecursively() }
            }
            val photoPrepareAtNs=if(showPoseNumbers) System.nanoTime() else 0L
            debugMemoryLog(context,"m1_screen_before_prepare")
            runCatching { photoProcessor.prepare() }.onFailure { Log.w("FaceCaptureFlow","Photo detector preparation failed",it) }
            if(showPoseNumbers) photoStartupTiming=photoPrepareAtNs to System.nanoTime()
            debugMemoryLog(context,"m1_screen_after_mlkit_client")
            accessoryClassifier.prepare()
            debugMemoryLog(context,"m1_screen_after_onnx_and_segmenter")
        }
        var captureActive: FaceSavePermit? = null
        val holdOverrideMs = if (com.example.facehandscanner.BuildConfig.DEBUG) {
            runCatching { java.io.File(context.filesDir, "face_hold_ms.txt").takeIf { it.exists() }?.readText()?.trim()?.toIntOrNull() }
                .getOrNull()?.takeIf { it in 500..3000 }?.toLong()
        } else null
        holdOverrideMs?.let { Log.i("FaceCount", "event=hold_override ms=$it") }
        val holdMs = holdOverrideMs ?: FaceAutoCaptureGate.HOLD_DURATION_MS
        val flow = FaceCaptureFlow(requiredHoldMs = holdMs)
        var shutterAtMs = 0L
        var resultLogged = false
        var lastResultOutcome: String? = null
        var countThree: Runnable? = null
        var processingDue: Runnable? = null
        lateinit var analyzer: FaceAnalyzer
        var shutterFrame: FaceShutterFrame? = null
        var frameCorrection = "รอผลใบหน้าใหม่ กรุณาค้างนิ่ง"
        var invalidateAnalysis: (() -> Unit)? = null
        val mirrorPreview = lensFacing == LensFacing.FRONT
        // C5-3a: face boxes in the view and the guide in the source image, from our own mapping (C10-1: Camera2 only).
        fun mapFaces(result: FaceDetectionResult) =
            FaceCoordinateMapper.ownMapToPreview(result, surfaceView.width.toFloat(), surfaceView.height.toFloat(), mirrorPreview)
        fun guideInSource(result: FaceDetectionResult) = FaceGuideGeometry.calculate(surfaceView.width.toFloat(), surfaceView.height.toFloat()).let { g ->
            FaceCoordinateMapper.ownGuideToSource(result, surfaceView.width.toFloat(), surfaceView.height.toFloat(), mirrorPreview, g) }
        fun handAssessment(result: FaceDetectionResult?, now: Long): FaceHandRules.Decision {
            if(!FaceHandGuard.LIVE_ENABLED) return FaceHandRules.Decision(FaceHandRules.State.CLEAR,"disabled")
            if(result==null || !FaceCaptureRules.isFresh(result.imageAtMs,now))
                return FaceHandRules.Decision(FaceHandRules.State.UNAVAILABLE,"hand_stale_or_pending")
            val scan=result.handScan
            if(scan==null || scan.sequence!=result.analysisSequence || scan.imageAtMs!=result.imageAtMs ||
                scan.width!=result.imageWidth || scan.height!=result.imageHeight)
                return FaceHandRules.Decision(FaceHandRules.State.UNAVAILABLE,"hand_frame_mismatch")
            val face=result.faceBounds.singleOrNull()?.let { FaceHandRules.Box(it.left.toDouble()/result.imageWidth,
                it.top.toDouble()/result.imageHeight,it.right.toDouble()/result.imageWidth,it.bottom.toDouble()/result.imageHeight) }
            val guide=guideInSource(result)
            return FaceHandRules.assess(scan,face,guide)
        }
        fun currentFrameReady(now: Long) = FaceShutterRules.assess(
            shutterFrame, if (shutterFrame != null) analyzer.latestResult()?.analysisSequence else null, now).allowed
        fun currentCorrection(now: Long): String {
            val result = if (shutterFrame != null) analyzer.latestResult() else null
            if(FaceHandGuard.LIVE_ENABLED) {
                val hand=handAssessment(result,now)
                if(!hand.allowed) return hand.message
            }
            val pose = result?.features
            if (result != null && FaceCaptureRules.isFresh(result.imageAtMs,now) && pose != null &&
                FacePoseRules.assess(pose.yaw,pose.pitch,pose.roll) != FacePoseRules.Status.READY)
                return FacePoseRules.guidance(pose.yaw,pose.pitch,pose.roll)
            val decision = FaceShutterRules.assess(shutterFrame,result?.analysisSequence,now)
            return when (decision.reason) {
                "quality_blocked" -> frameCorrection
                "pose_unknown" -> "กำลังตรวจข้อมูลใบหน้า กรุณาค้างนิ่ง"
                else -> decision.message
            }
        }
        fun poseDecision(event: String, reason: String) {
            if (showPoseNumbers) {
                val frame = analyzer.latestResult()
                val pose = frame?.features
                val now = SystemClock.elapsedRealtime()
                Log.i("FaceShutterGate", "event=$event token=${flow.token} frame=${frame?.analysisSequence} " +
                    "imageAt=${frame?.imageAtMs} now=$now yaw=${pose?.yaw} pitch=${pose?.pitch} roll=${pose?.roll} reason=$reason")
            }
        }
        var disposed = false
        var cameraWaiting = false
        var cooldownUntil = 0L
        val alignmentHistory = FaceAlignmentHistory()
        val presenceGrace = FacePresenceGrace()
        var lastLogAt = 0L
        var lastReason = ""
        var focusTimeout: Runnable? = null
        var setLiveEnabled: ((Boolean) -> Unit)? = null
        val camera2Live = java.util.concurrent.atomic.AtomicBoolean(false)
        var camera2: Camera2FaceCamera? = null
        var camera2Observer: LifecycleEventObserver? = null
        var camera2DebugReceiver: android.content.BroadcastReceiver? = null
        val uiGate = FaceGuidancePresenter()
        val posePrompt = FacePosePrompt()
        val placementTrace = FacePlacementTrace(showPoseNumbers) { Log.i("FacePoseCapture",it) }
        fun reportPlacement(reason: String, result: FaceDetectionResult? = null,
                            now: Long = SystemClock.elapsedRealtime(), continuing: Boolean = false) {
            placementTrace.changed("$reason|${flow.stage}|${flow.reason}|${flow.holdReason}|${flow.focusOutcome}|${flow.token}") {
                val mapped=result?.let(::mapFaces)
                val guide=FaceGuideGeometry.calculate(surfaceView.width.toFloat(),surfaceView.height.toFloat())
                "reason=$reason flow=${flow.stage} flowReason=${flow.reason} token=${flow.token} holdReason=${flow.holdReason} focusOutcome=${flow.focusOutcome} progress=${flow.progress} " +
                    "frame=${result?.analysisSequence} ageMs=${result?.let { now-it.imageAtMs }} ageMaxMs=${FaceCaptureRules.MAX_RESULT_AGE_MS} fresh=${result?.let { FaceCaptureRules.isFresh(it.imageAtMs,now) }} " +
                    "evaluatedFrame=${shutterFrame?.sequence} evaluatedAgeMs=${shutterFrame?.let { now-it.imageAt }} " +
                    "faceCount=${result?.faceCount} sourceFace=${result?.faceBounds} sourceSpace=upright_full_image_px " +
                    "rotation=${result?.rotationDegrees} buffer=${result?.bufferWidth}x${result?.bufferHeight} crop=${result?.bufferCrop} " +
                    "upright=${result?.imageWidth}x${result?.imageHeight} analysisUsesCrop=false " +
                    "faceBounds=$mapped guideBounds=$guide space=PreviewView_local_px preview=${surfaceView.width}x${surfaceView.height} " +
                    "scale=FILL_CENTER lens=$lensFacing previewMirrored=${lensFacing==LensFacing.FRONT} extraMirror=false " +
                                        "eligible=${flow.frameEligible} frameQualityReady=${currentFrameReady(now)} shutterAllowed=${flow.stage==FaceFlowStage.CAPTURE && flow.frameEligible && currentFrameReady(now)} requestedMessage=$frameCorrection displayedMessage=${uiGate.current} " +
                    FacePlacementTrace.metrics(mapped?.singleOrNull(),guide,continuing)
            }
        }

        fun resumed() = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        fun message(text: String, immediate: Boolean = false) {
            if (disposed) return
            val now = SystemClock.elapsedRealtime()
            val blockedReadyText = FaceAttentionCue.isHoldMessage(text) && !currentFrameReady(now)
            val compact = FaceGuidancePresenter.compact(if (blockedReadyText) currentCorrection(now) else text)
            val next = if (blockedReadyText) uiGate.updateFrame(compact, now, eligible = false)
                else uiGate.update(compact, now, force = immediate)
            if (next != null) latestGuidance.value(next)
        }
        fun frameMessage(text: String, now: Long, eligible: Boolean) {
            uiGate.updateFrame(FaceGuidancePresenter.compact(text), now, eligible)?.let { latestGuidance.value(it) }
        }
        fun syncUi() {
            latestBusy.value(flow.busy)
            photoProcessing = flow.stage in listOf(FaceFlowStage.VERIFY, FaceFlowStage.SAVE)
            photoSaving = flow.stage == FaceFlowStage.SAVE
            guideFeedback = FaceGuideState.from(flow, currentFrameReady(SystemClock.elapsedRealtime()), countStep)
        }
        fun clearCount() {
            countThree?.let(handler::removeCallbacks); countThree = null
            processingDue?.let(handler::removeCallbacks); processingDue = null
            countStep = 0
            processingScreenDue = false
        }
        fun logResult(outcome: String, reason: String? = null) {
            if (resultLogged) {
                if (outcome == "rejected" && lastResultOutcome == "preview") {
                    Log.i("FaceCount", CaptureResultLog.line("rejected_after_preview", SystemClock.elapsedRealtime()-shutterAtMs, countStep, processingScreenDue, reason))
                    lastResultOutcome = "rejected_after_preview"
                }
                return
            }
            resultLogged = true
            lastResultOutcome = outcome
            Log.i("FaceCount", CaptureResultLog.line(outcome, SystemClock.elapsedRealtime()-shutterAtMs, countStep, processingScreenDue, reason))
            clearCount()
        }
        fun event(name: String) {
            // Never log images, coordinates, tracking IDs, facial measurements or model scores.
            Log.i("FaceCaptureFlow", "event=$name stage=${flow.stage} token=${flow.token} reason=${flow.reason} hold=${flow.progress} holdReason=${flow.holdReason} focusOutcome=${flow.focusOutcome}")
        }
        fun clearFocusTimeout() {
            focusTimeout?.let(handler::removeCallbacks); focusTimeout = null
        }
        fun cancelFocus() {
            clearFocusTimeout()
            camera2?.cancelFocus()
        }
        fun reset(paused: Boolean = false, rearm: Boolean = false, keepAnalysis: Boolean = false) {
            clearCount()
            if(FaceHandGuard.LIVE_ENABLED && !keepAnalysis) invalidateAnalysis?.invoke()
            placementTrace.reset()
            shutterFrame = null; frameCorrection = "รอผลใบหน้าใหม่ กรุณาค้างนิ่ง"
            captureActive?.cancel(); captureActive = null
            flow.reset(SystemClock.elapsedRealtime(), paused) // invalidate before cancellation callbacks
            // Retake runs in the same click that sets armed=true. rememberUpdatedState
            // still contains the previous composition's false until recomposition.
            // Explicit rearm must restart the analyzer now, without waiting for composition.
            setLiveEnabled?.invoke(!paused && (rearm || latestArmed.value))
            cancelFocus(); alignmentHistory.reset(); presenceGrace.reset(); posePrompt.reset(); syncUi()
        }
        fun fail(text: String) {
            reset(); cooldownUntil = SystemClock.elapsedRealtime() + 2500L
            event("rejected"); message(text, immediate = true)
        }
        restartCapture = { reset(rearm = true); cooldownUntil = 0L; message(FacePlacementGuidance.WAITING, true); reportPlacement("initial_wait") }
        reset()
        Log.i("FaceCaptureFlow", "limits: ageMs=${FaceCaptureRules.MAX_RESULT_AGE_MS} focusTimeoutMs=${FaceCaptureFlow.FOCUS_TIMEOUT_MS} " +
            "holdMs=$holdMs minFrames=3 holdCenterDelta=0.035 holdSizeDelta=0.08 sharpMin=${FaceImageQuality.MIN_LAPLACIAN_VARIANCE} " +
            "poseProfile=${FacePoseRules.PROFILE} yawMax=${FacePoseRules.MAX_YAW} pitchMax=${FacePoseRules.MAX_PITCH} rollMax=${FacePoseRules.MAX_ROLL} eyeOpenMin=0.5 widthRatio=0.60..0.86 heightRatio=0.56..0.92 " +
            "centerMax=0.08,0.07 lightMean=65..210 lightMedianMin=60 darkRatioMax=0.45 brightRatioMax=0.15 " +
            "accessoryClearMax=${FaceAccessoryRules.CLEAR_MAX} accessoryPresentMin=${FaceAccessoryRules.PRESENT_MIN}")

        fun startStillCapture(token: Long) {
            if (camera2 == null) { fail("กล้องยังไม่พร้อม กรุณาลองใหม่"); return }
            if (disposed || !resumed() || !flow.accepts(token) || flow.stage != FaceFlowStage.CAPTURE || !latestArmed.value) return
            val now = SystemClock.elapsedRealtime()
            val allowed = flow.authorizeShutter(token, shutterFrame, analyzer.latestResult()?.analysisSequence, now)
            poseDecision("shutter", allowed.reason)
            if (!allowed.allowed) {
                val correction = currentCorrection(now)
                // A newer joint result is already published; keep it rather than discarding it.
                reset(keepAnalysis = allowed.reason == "newer_analysis_pending"); message(correction, true)
                return
            }
            val trace = FacePoseCaptureTrace.create(showPoseNumbers,token) { Log.i("FacePoseCapture",it) }
            fun traceOutcome(outcome: String, text: String = "") {
                trace?.event("final") { "outcome=$outcome message=$text nowMs=${SystemClock.elapsedRealtime()}" }
            }
            val permit = FaceSavePermit()
            captureActive = permit
            shutterAtMs = SystemClock.elapsedRealtime()
            resultLogged = false
            lastResultOutcome = null
            countStep = 2
            processingScreenDue = false
            setLiveEnabled?.invoke(false)
            countThree = Runnable {
                if (flow.accepts(token) && flow.stage in listOf(FaceFlowStage.CAPTURE, FaceFlowStage.VERIFY, FaceFlowStage.SAVE)) {
                    countStep = 3
                    syncUi()
                    message(FaceAttentionCue.countMessage(3), true)
                }
            }.also { handler.postDelayed(it, 1000L) }
            processingDue = Runnable {
                if (flow.accepts(token) && flow.stage in listOf(FaceFlowStage.CAPTURE, FaceFlowStage.VERIFY, FaceFlowStage.SAVE)) {
                    processingScreenDue = true
                    Log.i("FaceCount", "event=processing_screen sinceShutterMs=${SystemClock.elapsedRealtime()-shutterAtMs}")
                }
            }.also { handler.postDelayed(it, 2000L) }
            syncUi(); event("shutter"); Log.i("FaceCount", "event=shutter holdMs=$holdMs"); if (com.example.facehandscanner.BuildConfig.DEBUG) DebugCaptureRecorder.markStart("face", if (lensFacing == LensFacing.FRONT) "front" else "back"); message(FaceAttentionCue.countMessage(2), true)
            fun reject(text: String) {
                if (text == FaceEyeStatus.GLARE.message) glassesTip = true
                logResult("rejected", text)
                traceOutcome("rejected", text)
                reset(paused = true)
                armed = false; showSaved = false; savedFace = null; verifiedPreview = null; rejectedPhoto = text; lastKept = null
                event("photo_rejected"); message(text, true)
            }
            try {
                // Recheck after setup too: an analyzer result may arrive on its
                // worker while the main thread prepares this request.
                val finalFrame = shutterFrame
                val latestAnalysis = analyzer.latestResult()
                val shutterAtMs = SystemClock.elapsedRealtime()
                val finalGate = flow.authorizeShutter(token,finalFrame,latestAnalysis?.analysisSequence,shutterAtMs)
                trace?.markShutter()
                trace?.event("shutter") {
                    val pose = finalFrame?.pose
                    "frame=${finalFrame?.sequence} latestFrame=${latestAnalysis?.analysisSequence} imageAtMs=${finalFrame?.imageAt} " +
                        "shutterAtMs=$shutterAtMs frameAgeMs=${finalFrame?.let { shutterAtMs-it.imageAt }} " +
                        "yaw=${pose?.yaw} pitch=${pose?.pitch} roll=${pose?.roll} allowed=${finalGate.allowed} reason=${finalGate.reason} " +
                        "lens=$lensFacing previewMirrored=${lensFacing==LensFacing.FRONT} detectorMirrorApplied=false " +
                        "analysisCameraTimestampNs=${latestAnalysis?.cameraTimestampNs} rotation=${latestAnalysis?.rotationDegrees} " +
                        "buffer=${latestAnalysis?.bufferWidth}x${latestAnalysis?.bufferHeight} crop=${latestAnalysis?.bufferCrop} " +
                        "upright=${latestAnalysis?.imageWidth}x${latestAnalysis?.imageHeight} analysisPixelCropApplied=false " +
                        "camera2=true detector=FAST landmark=NONE classification=NONE minFaceSize=0.1 " +
                        "profile=${FacePoseRules.PROFILE} clock=imageAtMs_is_analysis_entry_cameraTimestampNs_is_raw"
                }
                poseDecision("take_picture",finalGate.reason)
                if (!finalGate.allowed) {
                    val correction=currentCorrection(SystemClock.elapsedRealtime())
                    traceOutcome("cancelled",correction)
                    reset();message(correction,true)
                    return
                }
                // 2026-11-25 C5-3b: the JPEG handling below (C10-1: Camera2 only);
                // [closeSource] releases the camera buffer, [read] builds the FaceCapturedJpeg.
                fun handleShot(receivedAtMs: Long, sourceRotation: Int, closeSource: () -> Unit, read: () -> FaceCapturedJpeg) {
                        if (disposed || !resumed() || !flow.jpegReceived(token)) { closeSource(); traceOutcome("cancelled", "stale photo callback"); return }
                        photoStage = FacePhotoStage.READ
                        syncUi(); event("photo_received")
                        message(FaceAttentionCue.countMessage(maxOf(countStep, 2)), true)
                        try {
                            val submittedAtNs=trace?.nowNanos()
                            captureWorker.execute {
                                trace?.waited("capture_worker_queue",submittedAtNs,"includes_any_preload_ahead_of_request=true")
                                if(trace!=null) {
                                    photoStartupTiming?.let { (start,end) -> trace.historical("mlkit.client_startup",start,end) }
                                    photoStartupTiming=null
                                }
                                var saved: SavedFaceCapture? = null
                                var failure: Exception? = null
                                var keptPhoto: Pair<String, String>? = null
                                var ownedBytes: ByteArray? = null
                                // TEST BUILDS ONLY: a copy for FaceDebugRejectedPhotos. The processor wipes the original
                                // (captured.bytes.fill(0)) when its check ends, which left the kept files all zeros (2026-11-23).
                                var debugCopy: ByteArray? = null
                                var ownedRotation = 0
                                try {
                                    val photo = trace.timed("jpeg.buffer_read_and_close") { try {
                                        ownedRotation = sourceRotation
                                        permit.requireActive()
                                        val shot = read(); ownedBytes = shot.bytes
                                        if (com.example.facehandscanner.BuildConfig.DEBUG) debugCopy = shot.bytes.copyOf()
                                        shot
                                    } finally { closeSource() } }
                                    saved = trace.timed("verify_and_commit_inclusive") { photoProcessor.verifyAndCommit(context,photo,accessoryClassifier,permit, trace,
                                        onProgress = { stage -> main.execute {
                                            if (!disposed && resumed() && flow.accepts(token) && flow.stage == FaceFlowStage.VERIFY)
                                                photoStage = stage
                                        } }, onVerifiedPreview = { preview, w, h -> main.execute {
                                            if (!disposed && resumed() && flow.accepts(token) && flow.stage == FaceFlowStage.SAVE) {
                                                verifiedPreview = Triple(preview, w, h); lastKept = null; showSaved = true; event("result_shown_before_save"); logResult("preview")
                                            }
                                        } }) {
                                        val uiSubmittedAtNs=trace?.nowNanos()
                                        main.execute {
                                            trace?.waited("verified_ui_queue",uiSubmittedAtNs,"may_overlap_worker_encode_and_save=true")
                                            if (!disposed && resumed() && flow.saving(token)) {
                                                syncUi(); event("photo_verified"); message("ภาพผ่านคุณภาพ กำลังบันทึก", true)
                                            }
                                        }
                                    } }
                                } catch (error: Exception) { failure = error }
                                catch (_: OutOfMemoryError) { failure = FacePhotoRejected("หน่วยความจำไม่พอ กรุณาเปิดหน้าสแกนใหม่") }
                                finally {
                                    if (failure != null) trace?.event("worker_failure") { "type=${failure?.javaClass?.simpleName} nowMs=${SystemClock.elapsedRealtime()}" }
                                    // 2026-11-23 (user approved): TEST BUILDS ONLY keep rejected photos in the app's private
                                    // storage for diagnosis. Release builds never keep a photo that did not pass.
                                    if (com.example.facehandscanner.BuildConfig.DEBUG && failure is FacePhotoRejected)
                                        debugCopy?.let { bytes -> FaceDebugRejectedPhotos.keep(context.applicationContext, bytes, ownedRotation, failure?.message)
                                            ?.let { stem -> keptPhoto = FaceDebugRejectedPhotos.DIR to stem } }
                                    // 2026-11-24 D3-3 (user approved): TEST BUILDS ONLY also keep the raw JPEG of saved photos, so labelled
                                    // live shots can join the device replay set.
                                    if (com.example.facehandscanner.BuildConfig.DEBUG && failure == null && saved != null)
                                        debugCopy?.let { bytes -> FaceDebugRejectedPhotos.keep(context.applicationContext, bytes, ownedRotation, "saved", FaceDebugRejectedPhotos.DIR_SAVED)
                                            ?.let { stem -> keptPhoto = FaceDebugRejectedPhotos.DIR_SAVED to stem } }
                                    debugCopy?.fill(0)
                                    ownedBytes?.fill(0)
                                }
                                val storageFull = failure != null && failure !is FacePhotoRejected && com.example.facehandscanner.core.StorageFull.causedBy(failure, context.filesDir.usableSpace)
                                val completed = saved; val error = failure
                                val kept = keptPhoto
                                val finalUiSubmittedAtNs=trace?.nowNanos()
                                main.execute {
                                    trace?.waited("final_ui_queue",finalUiSubmittedAtNs)
                                    if (disposed || !resumed() || !flow.accepts(token)) {
                                        completed?.delete(); traceOutcome("cancelled", "result discarded; files removed")
                                        if (!disposed && savedFace == null && verifiedPreview != null) { verifiedPreview = null; showSaved = false }
                                    }
                                    else if (completed != null && flow.saved(token)) {
                                        logResult("saved")
                                        traceOutcome("saved", "บันทึกภาพแล้ว พร้อมส่งวิเคราะห์ต่อ")
                                        armed = false; rejectedPhoto = null; savedFace = completed; showSaved = true
                                        if (completed.eyeCheck != null) glassesTip = true
                                        if (com.example.facehandscanner.BuildConfig.DEBUG) lastKept = kept
                                        syncUi(); event("saved"); message("บันทึกภาพแล้ว พร้อมส่งวิเคราะห์ต่อ", true)
                                    } else {
                                        completed?.delete()
                                        if (error != null && error !is FacePhotoRejected)
                                            Log.w("FaceCaptureFlow","Captured photo could not be verified/saved",error)
                                        reject(if (error is FacePhotoRejected) error.message ?: "ภาพไม่ผ่าน กรุณาถ่ายใหม่"
                                            else if (storageFull) com.example.facehandscanner.core.StorageFull.MESSAGE
                                            else "ตรวจหรือบันทึกภาพไม่สำเร็จ กรุณาถ่ายใหม่")
                                        // reject() clears lastKept; the photo kept for this shot is set after it.
                                        if (com.example.facehandscanner.BuildConfig.DEBUG) lastKept = kept
                                    }
                                }
                            }
                        } catch (error: Exception) { closeSource(); reject("เริ่มตรวจภาพไม่สำเร็จ กรุณาถ่ายใหม่") }
                }
                run {
                    // C5-3b: Camera2 JPEG (rotation applied by the processor; crop = what the full-screen preview shows).
                    val cam = checkNotNull(camera2)
                    val viewW = surfaceView.width.toFloat(); val viewH = surfaceView.height.toFloat()
                    val lighting = lastLiveLighting
                    val boostEv = FaceExposureBoost.boostEv(lighting)
                    val faceMean = lighting?.meanBrightness
                    val backgroundMean = lighting?.backgroundMean
                    val ratio = if (faceMean != null && faceMean > 0f && backgroundMean != null) backgroundMean / faceMean else null
                    Log.i("FaceAeComp", "event=decide ev=$boostEv faceMean=$faceMean bg=$backgroundMean ratio=$ratio")
                    cam.takePhoto(null, boostEv) { bytes, w, h, ts, reason ->
                        val receivedAtMs = SystemClock.elapsedRealtime()
                        main.execute {
                            if (bytes == null) {
                                if (!disposed && flow.accepts(token)) reject("ถ่ายภาพไม่สำเร็จ กรุณาถ่ายใหม่") else traceOutcome("cancelled", "stale camera2 error $reason")
                                return@execute
                            }
                            val rotation = cam.photoRotation
                            handleShot(receivedAtMs, rotation, closeSource = {}) {
                                val vp = com.example.facehandscanner.core.Camera2Rules.viewportInRaw(viewW, viewH, w, h, rotation)
                                FaceCapturedJpeg(bytes, w, h, rotation, FacePixelRegion(vp[0], vp[1], vp[2], vp[3]), ts, receivedAtMs)
                            }
                        }
                    }
                }
            } catch (error: Exception) { reject("ถ่ายใบหน้าไม่สำเร็จ กรุณาถ่ายใหม่") }
        }

        fun startFocus(x: Float, y: Float) {
            if (camera2 == null) { fail("กล้องยังไม่พร้อม กรุณาลองใหม่"); return }
            val token = flow.token
            cancelFocus(); message(FaceAttentionCue.FOCUS_INSTRUCTION,true); syncUi(); event("focus_start")
            fun complete(source: String) {
                if (disposed || !resumed() || !flow.completeFocus(token, SystemClock.elapsedRealtime(),source)) return
                clearFocusTimeout(); syncUi(); event("focus_$source")
                val now = SystemClock.elapsedRealtime()
                val lastCheck = FaceShutterRules.assess(shutterFrame,analyzer.latestResult()?.analysisSequence,now)
                // The old image cannot tell whether the completed AF improved sharpness.
                message(if (lastCheck.allowed || lastCheck.reason=="sharpness_blocked")
                    "รอภาพใหม่หลังโฟกัส กรุณาค้างนิ่ง" else currentCorrection(now), true)
                reportPlacement("await_post_focus_frame",analyzer.latestResult())
            }
            run {
                // C5-3b: Camera2 meters (and focuses, with AF) on the face centre of the latest analysis frame.
                val cam = checkNotNull(camera2)
                val timeout = Runnable {
                    complete("timeout")
                    if (flow.accepts(token) && flow.stage == FaceFlowStage.HOLD) cam.cancelFocus()
                }
                focusTimeout = timeout; handler.postDelayed(timeout, FaceCaptureFlow.FOCUS_TIMEOUT_MS)
                val face = analyzer.latestResult()?.takeIf { !it.error && it.faceBounds.size == 1 }?.let { r ->
                    val b = r.faceBounds[0]; floatArrayOf(b.exactCenterX(), b.exactCenterY(), r.imageWidth.toFloat(), r.imageHeight.toFloat()) }
                cam.focusAndMeter(face) { outcome -> main.execute {
                    if (!disposed && flow.accepts(token) && flow.stage == FaceFlowStage.FOCUS) complete(outcome)
                } }
            }
        }

        // 2026-11-24 memory study (user approved), TEST BUILDS ONLY: files/memtest.txt may hold "no_mesh_preview" and/or
        // "no_hand_guard" to leave that preview model out, to find what holds ~368 MB of GL memory on the face screen.
        val memTest = if (com.example.facehandscanner.BuildConfig.DEBUG)
            runCatching { java.io.File(context.filesDir, "memtest.txt").takeIf { it.exists() }?.readText() }.getOrNull().orEmpty() else ""
        val memNoMesh = memTest.contains("no_mesh_preview"); val memNoHand = memTest.contains("no_hand_guard")
        val memNoMlkit = memTest.contains("no_mlkit")
        val memNoCapture = memTest.contains("no_capture"); val memNoAnalysis = memTest.contains("no_analysis")
        if (memTest.isNotBlank()) android.util.Log.i("FaceCaptureFlow", "event=memtest noMeshPreview=$memNoMesh noHandGuard=$memNoHand noMlkit=$memNoMlkit noCapture=$memNoCapture noAnalysis=$memNoAnalysis")
        analyzer = FaceAnalyzer(if(FaceHandGuard.LIVE_ENABLED && !memNoHand) FaceHandGuard(context) else null,
            if (memNoMesh) null else FaceMeshPreviewShadow(context.applicationContext), memNoMlkit) { result ->
            main.execute {
                if (disposed || !resumed() || !latestArmed.value) return@execute
                if (!analyzer.isLatest(result.analysisSequence)) return@execute
                // The JPEG is authoritative once the shutter has been requested.
                if (flow.stage in listOf(FaceFlowStage.CAPTURE, FaceFlowStage.VERIFY, FaceFlowStage.SAVE, FaceFlowStage.SAVED)) return@execute
                try {
                    val now = SystemClock.elapsedRealtime()
                    if (now < cooldownUntil) return@execute
                    if (result.error) { reportPlacement("analysis_error",result,now); fail("ตรวจใบหน้าไม่สำเร็จ กรุณาลองใหม่"); return@execute }
                    if (!flow.isNewFrame(result.imageAtMs)) { event("discard_old_frame"); return@execute }
                    val faces = if (!result.error) mapFaces(result) else null
                    val guide = FaceGuideGeometry.calculate(surfaceView.width.toFloat(), surfaceView.height.toFloat())
                    val fresh = FaceCaptureRules.isFresh(result.imageAtMs, now)
                    val hand=handAssessment(result,now)
                    if(FaceHandGuard.LIVE_ENABLED && result.faceCount==1 && !hand.allowed) {
                        if(hand.state==FaceHandRules.State.NEAR) {
                            reset() // invalidates AF token, in-flight epoch and ALL accumulated stillness.
                            frameCorrection=hand.message
                        } else {
                            // Unknown is not a detected hand: withdraw green/shutter and stillness only.
                            // reset() here would invalidate the frame already in flight, so a slow hand
                            // pass expired every result and looped (hand_expired / hand_stale).
                            shutterFrame=null;flow.revoke("hand_"+hand.reason)
                            frameCorrection=if(result.handScan?.status==FaceHandScanStatus.UNAVAILABLE) FaceHandRules.ERROR else hand.message
                            syncUi()
                        }
                        message(frameCorrection,true);reportPlacement("hand_"+hand.reason,result,now)
                        return@execute
                    }
                    val transientMissing = presenceGrace.observe(faces?.size, fresh, now)
                    // 2026-11-27: queue photo-only model creation when the preview first sees a face.
                    if (faces?.isNotEmpty() == true && !disposed && photoModelsPreloadRequested.compareAndSet(false, true)) {
                        runCatching {
                            captureWorker.execute {
                                if (disposed) return@execute
                                com.example.facehandscanner.core.DebugMemory.log("face_preload_start")
                                Log.i("FaceCaptureFlow", "event=photo_models_preload stage=start")
                                val startedAt = SystemClock.elapsedRealtime()
                                try {
                                    photoProcessor.prepareForFirstPhoto(context)
                                    if (!com.example.facehandscanner.core.DeviceTierPolicy.releasePhotoModels(
                                            com.example.facehandscanner.core.DeviceProfiles.current(context).tier)) {
                                        accessoryClassifier.prepareSegmenters()
                                    }
                                } catch (t: Throwable) {
                                    Log.w("FaceCaptureFlow", "Photo model preload failed", t)
                                }
                                Log.i("FaceCaptureFlow", "event=photo_models_preload stage=end ms=${SystemClock.elapsedRealtime() - startedAt}")
                                com.example.facehandscanner.core.DebugMemory.log("face_preload_end")
                            }
                        }
                    }
                    if (!transientMissing) alignmentHistory.track(result.trackingId)
                    val continuingPlacement = alignmentHistory.continuingPlacement(now)
                    val placement = faces?.let { FacePlacementRules.assess(it, guide, continuingPlacement,
                        androidx.compose.ui.geometry.Rect(0f, 0f, surfaceView.width.toFloat(), surfaceView.height.toFloat())) }
                    val feature = FaceCaptureRules.previewStatus(result.features)
                    val poseText = posePrompt.update(result.features,now)
                    val light = lightLatch.update(result.lighting?.let(FaceLightingRules::assess) ?: FaceLightingStatus.UNKNOWN, now)
                    lastLiveLighting = if (result.faceCount == 1) result.lighting else null
                    val sharp = FaceImageQuality.isSharp(result.sharpness)
                    val inSource = result.faceBounds.singleOrNull()?.let {
                        it.left >= 0 && it.top >= 0 && it.right <= result.imageWidth && it.bottom <= result.imageHeight
                    } == true
                    val inPreview = faces?.singleOrNull()?.let {
                        it.left >= 0 && it.top >= 0 && it.right <= surfaceView.width && it.bottom <= surfaceView.height
                    } == true
                    val positioned = !result.error && inSource && inPreview && placement == FacePlacementStatus.READY &&
                        feature == FaceFeatureStatus.READY && light == FaceLightingStatus.READY
                    val face = faces?.singleOrNull()
                    val sample = face?.let { FaceHoldSample(it.center.x / surfaceView.width,
                        it.center.y / surfaceView.height, it.width / surfaceView.width, it.height / surfaceView.height, result.trackingId) }
                    val poseBorderline = result.features?.let {
                        FacePoseRules.isBorderline(it.yaw,it.pitch,it.roll)
                    } == true
                    val canPause = (transientMissing && alignmentHistory.recentlyQualified(now)) ||
                        (fresh && !result.error && faces?.size == 1 && inSource && inPreview &&
                            placement == FacePlacementStatus.READY && poseBorderline &&
                            light == FaceLightingStatus.READY && alignmentHistory.recentlyQualified(now))
                    val correction = FacePlacementGuidance.select(fresh,placement,inSource,inPreview,light,feature,
                        poseText,sharp,flow.stage==FaceFlowStage.FOCUS,transientMissing,flow.isPreFocusFrame(result.imageAtMs))
                    shutterFrame = FaceShutterFrame(result.analysisSequence,result.imageAtMs,result.features,positioned,sharp,
                        if(FaceHandGuard.LIVE_ENABLED) FaceHandRules.Permit(result.analysisSequence,result.imageAtMs,hand) else null,
                        FaceHandGuard.LIVE_ENABLED)
                    val decision = flow.observe(sample, positioned, sharp, result.imageAtMs, now, canPause)
                    if (decision.reason == "old_frame") { event("discard_old_frame"); return@execute }
                    val hint = FaceAttentionCue.guidance(flow,currentFrameReady(now),correction)
                    frameCorrection = hint.text
                    // Current checks still gate capture immediately; corrective text is paced separately.
                    frameMessage(hint.text, now, currentFrameReady(now) && flow.frameEligible)
                    if (!transientMissing) alignmentHistory.record(placement == FacePlacementStatus.READY,positioned,fresh,now)
                    syncUi()
                    reportPlacement(hint.reason,result,now,continuingPlacement)
                    poseDecision("frame", if (currentFrameReady(now)) decision.reason else FaceShutterRules.assess(shutterFrame,result.analysisSequence,now).reason)
                    val blocked = when {
                        result.error -> "analysis_error"
                        !fresh -> "stale_frame"
                        placement == null -> "unmapped"
                        placement != FacePlacementStatus.READY -> "placement_$placement"
                        !inSource || !inPreview -> "clipped"
                        feature != FaceFeatureStatus.READY -> "feature_$feature"
                        light != FaceLightingStatus.READY -> "light_$light"
                        !sharp -> "sharpness"
                        else -> decision.reason
                    }
                    if (blocked != lastReason || now-lastLogAt >= 1000L) {
                        lastReason = blocked; lastLogAt = now
                        Log.i("FaceCaptureFlow", "event=frame stage=${flow.stage} token=${flow.token} block=$blocked " +
                            "ageMs=${now-result.imageAtMs} fresh=$fresh placement=$placement feature=$feature light=$light " +
                            "heavyModels=post_capture_only sharpPass=$sharp hold=${flow.progress} holdReason=${flow.holdReason} focusOutcome=${flow.focusOutcome}")
                    }
                    when (decision.action) {
                        FaceFlowAction.FOCUS -> if (face != null) startFocus(face.center.x,face.center.y)
                        FaceFlowAction.CAPTURE -> startStillCapture(flow.token)
                        FaceFlowAction.NONE -> Unit
                    }
                } catch (error: Exception) { event("decision_error"); fail("ตรวจตำแหน่งไม่สำเร็จ กรุณาลองใหม่") }
            }
        }
        invalidateAnalysis = { analyzer.invalidate() }
        setLiveEnabled = { enabled ->
            camera2Live.set(enabled); if (enabled) camera2?.resumeAnalysis()
            event(if (enabled) "analysis_enabled" else "analysis_paused")
        }
        val watchdog = object : Runnable {
            override fun run() {
                if (disposed) return
                val now = SystemClock.elapsedRealtime()
                // A hand permit shares its frame's imageAt, so it expires exactly with the frame:
                // flow.expire withdraws permission and FaceShutterRules rejects it. No reset here,
                // which would discard the in-flight analysis and loop on slow hand inference.
                if (resumed() && flow.expire(now)) {
                    syncUi(); event("frame_expired")
                    if (latestArmed.value) frameMessage("กำลังรอภาพใบหน้าใหม่ กรุณาค้างนิ่ง",now,false)
                    reportPlacement("stale_permission",analyzer.latestResult(),now)
                }
                if (!disposed) uiGate.tick(now)?.let { latestGuidance.value(it) }
                handler.postDelayed(this,250L)
            }
        }
        handler.postDelayed(watchdog,1000L)
        // 2026-11-27: TEST BUILDS ONLY periodic face screen idle memory checkpoint.
        val memoryWatch = object : Runnable {
            override fun run() {
                if (disposed) return
                com.example.facehandscanner.core.DebugMemory.log("face_idle")
                if (!disposed) handler.postDelayed(this,5000L)
            }
        }
        if (com.example.facehandscanner.BuildConfig.DEBUG) handler.postDelayed(memoryWatch,5000L)
        val observer = LifecycleEventObserver { _, lifecycleEvent ->
            if (!disposed && lifecycleEvent == Lifecycle.Event.ON_PAUSE) {
                reset(paused = true); event("pause"); message("พักการตรวจใบหน้า",true)
            } else if (!disposed && lifecycleEvent == Lifecycle.Event.ON_RESUME) {
                reset(); event("resume")
                message(when {
                    latestArmed.value -> FacePlacementGuidance.WAITING
                    savedFace != null -> "บันทึกภาพแล้ว พร้อมส่งวิเคราะห์ต่อ"
                    else -> "กดถ่ายใบหน้าอีกครั้งเพื่อเริ่มใหม่"
                },true)
                if(latestArmed.value) reportPlacement("initial_wait")
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        // fail() would re-attach the closed analyzer and leave the screen armed but dead.
        fun cameraOpenFailed(text: String = CameraIssueRules.OPEN_FAILED_TEXT) {
            if (disposed || cameraFailed) return
            analyzer.close()
            reset(paused = true); armed = false; cameraFailed = true
            event("camera_open_failed"); message(text, true)
        }
        // 2026-11-17: camera problems after the camera opened used to leave a frozen preview with no message.
        fun cameraIssue(issue: CameraIssue) {
            if (disposed) return
            cameraWaiting = issue is CameraIssue.Waiting
            when (issue) {
                is CameraIssue.Failed -> cameraOpenFailed(issue.text)
                is CameraIssue.Waiting -> if (!photoProcessing && latestArmed.value) {
                    reset(paused = true); event("camera_waiting"); message(issue.text, true)
                }
                CameraIssue.Recovered -> if (!photoProcessing && latestArmed.value && !cameraFailed) {
                    reset(); event("camera_recovered"); message(FacePlacementGuidance.WAITING, true); reportPlacement("initial_wait")
                }
            }
        }
        // 2026-11-18 stall watch: Camera2FaceCamera watches its own frames (C4-2); the CameraX one was removed at C10-1.
        message(FacePlacementGuidance.WAITING,true); reportPlacement("initial_wait")
        run {
            lateinit var openCamera2: () -> Unit
            val cam = Camera2FaceCamera(context.applicationContext,
                { text -> Log.i("FaceCaptureFlow", "event=camera2_status text=$text") },
                { frame -> if (!disposed && camera2Live.get()) analyzer.analyzeFrame(frame) else frame.close() },
                onIssue = { issue -> main.execute { cameraIssue(issue) } },
                onReopen = { main.execute { openCamera2() } },
                // C10-1: no CameraX to fall back to; a phone that cannot set up Camera2 shows the camera error.
                onFallback = { reason -> main.execute {
                    if (!disposed) { Log.w("FaceCaptureFlow", "event=camera2_setup_failed reason=$reason"); cameraOpenFailed() }
                } })
            camera2 = cam
            openCamera2 = {
                val texture = textureView.surfaceTexture
                if (!disposed && !cameraFailed && texture != null && resumed()) {
                    val rotation = camera2DisplayRotation(context)
                    cam.open(texture, rotation, mirrorPreview) { size -> textureView.post { camera2ApplyTransform(textureView, size, rotation) } }
                    camera2Live.set(latestArmed.value && flow.stage != FaceFlowStage.VERIFY && flow.stage != FaceFlowStage.SAVE)
                    event("camera_opened")
                }
            }
            textureView.surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(st: android.graphics.SurfaceTexture, w: Int, h: Int) = openCamera2()
                override fun onSurfaceTextureSizeChanged(st: android.graphics.SurfaceTexture, w: Int, h: Int) =
                    camera2ApplyTransform(textureView, cam.previewSize, camera2DisplayRotation(context))
                override fun onSurfaceTextureDestroyed(st: android.graphics.SurfaceTexture): Boolean { cam.close(); return true }
                override fun onSurfaceTextureUpdated(st: android.graphics.SurfaceTexture) {}
            }
            val obs = LifecycleEventObserver { _, e ->
                if (e == Lifecycle.Event.ON_PAUSE) cam.close() else if (e == Lifecycle.Event.ON_RESUME) openCamera2()
            }
            camera2Observer = obs; lifecycleOwner.lifecycle.addObserver(obs)
            // 2026-11-25 C5-3c (user approved), TEST BUILDS ONLY: adb triggers to exercise camera problems on this
            // screen (it has no test buttons): "...DEBUG_CAMERA2_GRAB" takes the camera for 5 s from a second client,
            // "...DEBUG_CAMERA2_STOP_FRAMES" stops preview frames (stall watch). Release builds never register it.
            if (com.example.facehandscanner.BuildConfig.DEBUG) {
                val receiver = object : android.content.BroadcastReceiver() {
                    override fun onReceive(c: android.content.Context?, intent: android.content.Intent?) {
                        when (intent?.action) {
                            "com.example.facehandscanner.DEBUG_CAMERA2_GRAB" -> grabCameraForTest(context.applicationContext, cam.cameraId)
                            "com.example.facehandscanner.DEBUG_CAMERA2_STOP_FRAMES" -> cam.debugStopFrames()
                            "com.example.facehandscanner.DEBUG_CAMERA2_SETUP_FAIL" -> cam.debugSimulateSetupFailure()
                        }
                        Log.i("FaceCaptureFlow", "event=camera2_debug_trigger action=${intent?.action}")
                    }
                }
                val filter = android.content.IntentFilter().apply {
                    addAction("com.example.facehandscanner.DEBUG_CAMERA2_GRAB"); addAction("com.example.facehandscanner.DEBUG_CAMERA2_STOP_FRAMES")
                    addAction("com.example.facehandscanner.DEBUG_CAMERA2_SETUP_FAIL")
                }
                androidx.core.content.ContextCompat.registerReceiver(context, receiver, filter, androidx.core.content.ContextCompat.RECEIVER_EXPORTED)
                camera2DebugReceiver = receiver
            }
            if (textureView.isAvailable) openCamera2()
        }
        onDispose {
            // 2026-12-01: TEST BUILDS ONLY unregister the face gravity listener.
            if (com.example.facehandscanner.BuildConfig.DEBUG) runCatching {
                debugGravityRegistration?.let { (manager, listener) -> manager.unregisterListener(listener) }
            }.onFailure { Log.w("DebugCapture", "Could not unregister face gravity sensor", it) }
            // 2026-11-27: TEST BUILDS ONLY checkpoint at face screen teardown boundaries.
            com.example.facehandscanner.core.DebugMemory.log("face_screen_dispose_start")
            photoProcessing = false
            disposed = true; captureActive?.cancel(); captureActive = null; flow.reset(SystemClock.elapsedRealtime(),true); restartCapture = null
            clearCount()
            handler.removeCallbacksAndMessages(null); lifecycleOwner.lifecycle.removeObserver(observer)
            setLiveEnabled = null
            camera2Observer?.let { lifecycleOwner.lifecycle.removeObserver(it) }
            camera2DebugReceiver?.let { runCatching { context.unregisterReceiver(it) } }
            textureView.surfaceTextureListener = null
            camera2?.let { it.stopWaiting(); it.close() }; camera2Live.set(false)
            cancelFocus(); analyzer.close()
            captureWorker.execute {
                runCatching { photoProcessor.close() }
                runCatching { accessoryClassifier.close() }
            }
            analysisWorker.shutdown(); captureWorker.shutdown(); latestBusy.value(false)
            com.example.facehandscanner.core.DebugMemory.log("face_screen_dispose_end")
        }

    }
}
