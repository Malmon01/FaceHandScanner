package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.PointF
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.util.Rational
import android.util.Size
import android.view.Surface
import com.example.facehandscanner.core.LensFacing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.example.facehandscanner.storage.HandStorageStage
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.doOnLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.facehandscanner.core.CameraIssue
import com.example.facehandscanner.core.CameraIssueRules
import com.example.facehandscanner.core.CaptureSizePolicy
import com.example.facehandscanner.core.HandDetectionCore
import com.example.facehandscanner.storage.CaptureFileRejectedException
import com.example.facehandscanner.storage.HandImageStore
import com.example.facehandscanner.storage.SavedHandImage
import java.util.concurrent.TimeUnit
import java.util.ArrayDeque
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.hypot
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.util.Range
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult

private enum class HandCaptureStage(val label: String) {
    IDLE("ถ่ายภาพมือ"),
    PREPARING("กำลังเตรียมถ่าย"),
    CAPTURING("กำลังถ่ายภาพ"),
    VERIFYING("ถ่ายแล้ว กำลังตรวจภาพ"),
    ENCODING("กำลังเตรียมไฟล์ภาพ"),
    CHECKING_FILES("กำลังตรวจไฟล์ภาพ"),
    SAVING("กำลังบันทึกภาพ")
}

private fun handCountMessage(step: Int): String = when (step) {
    1 -> "ค้างมือนิ่ง… 1"
    2 -> "ค้างมือนิ่ง… 2  กำลังถ่าย"
    else -> "ค้างมือนิ่ง… 3  กำลังตรวจภาพ"
}

private fun handCaptureStageMessage(stage: HandCaptureStage): String = when (stage) {
    HandCaptureStage.CAPTURING -> "กำลังถ่ายภาพ กรุณาค้างมือนิ่ง"
    HandCaptureStage.VERIFYING -> "ถ่ายแล้ว ✓ ลดมือลงได้ กำลังตรวจภาพ"
    HandCaptureStage.ENCODING -> "ถ่ายแล้ว ✓ ลดมือลงได้ กำลังเตรียมไฟล์ภาพ"
    HandCaptureStage.CHECKING_FILES -> "ถ่ายแล้ว ✓ ลดมือลงได้ กำลังตรวจไฟล์ภาพ"
    HandCaptureStage.SAVING -> "ตรวจภาพผ่านแล้ว กำลังบันทึกภาพมือและฝ่ามือ"
    else -> stage.label
}

// 2026-11-30: TEST BUILDS ONLY retain recent live hand geometry for shutter diagnostics.
private data class DebugHandSample(
    val analysisAtMs: Long,
    val sensorNs: Long,
    val points: List<Pair<Float, Float>>,
    val palmWidthPx: Float,
)

@Composable
fun HandCameraPreview(
    core: HandDetectionCore,
    modifier: Modifier = Modifier,
    lensFacing: Int = LensFacing.FRONT,
    settings: CameraSettings = CameraSettings(),
    onCameraInfo: (String) -> Unit = {},
    onGuidance: (String) -> Unit = {},
    onCaptureBusy: (Boolean) -> Unit = {},
    onImageSaved: ((SavedHandImage) -> Unit)? = null,
    guidance: String = "",
    screenLight: Boolean = false
) {
    val context = LocalContext.current
    val showPalmAngle = remember(context) {
        (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
    }
    var palmAngleText by remember(lensFacing, settings) { mutableStateOf("") }
    val lifecycleOwner = LocalLifecycleOwner.current

    val latestOnGuidance = rememberUpdatedState(onGuidance)
    val latestBusy = rememberUpdatedState(onCaptureBusy)
    val latestOnCameraInfo = rememberUpdatedState(onCameraInfo)
    val latestOnImageSaved = rememberUpdatedState(onImageSaved)

    val imageStore = remember(context.applicationContext) {
        HandImageStore(context.applicationContext)
    }
    val faceInPhotoGuard = remember { HandFaceInPhotoGuard() }

    var savedImage by remember {
        mutableStateOf<SavedHandImage?>(null)
    }

    savedImage?.let { image ->
        SavedHandImageDialog(
            savedImage = image,
            onDismiss = { savedImage = null }
        )
    }

    // 2026-11-26 C10-2 (user approved, option A): the hand screen is Camera2 only (CameraX branch, fallback and the test
    // switch removed). Camera2FaceCamera without an analysis stream, TextureView, preview snapshots in view pixels.
    val textureView = remember(context) { android.view.TextureView(context) }
    val surfaceView: android.view.View = textureView

    var debugHands by remember(lensFacing, lifecycleOwner) {
        mutableStateOf<List<List<PointF>>>(emptyList())
    }

    var guideThumbOnLeft by remember(
        lensFacing,
        settings,
        lifecycleOwner
    ) {
        mutableStateOf(true)
    }

    var holdProgress by remember(lensFacing, settings, lifecycleOwner) { mutableStateOf(0f) }
    var holdActive by remember(lensFacing, settings, lifecycleOwner) { mutableStateOf(false) }
    var captureObtained by remember(lensFacing, settings, lifecycleOwner) { mutableStateOf(false) }
    var captureStage by remember { mutableStateOf(HandCaptureStage.IDLE) }
    var countStep by remember { mutableStateOf(0) }
    var processingScreenDue by remember { mutableStateOf(false) }

    var captureBusy by remember {
        mutableStateOf(false)
    }
    var captureFailureReason by remember(lensFacing, settings, lifecycleOwner) { mutableStateOf<String?>(null) }
    var retryHandCapture by remember { mutableStateOf<(() -> Unit)?>(null) }

    androidx.compose.runtime.LaunchedEffect(captureBusy, captureFailureReason) {
        latestBusy.value(captureBusy || captureFailureReason != null)
    }

    var captureAction by remember {
        mutableStateOf<(() -> Unit)?>(null)
    }

    var torchCamera2 by remember { mutableStateOf<Camera2FaceCamera?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var torchPending by remember { mutableStateOf(false) }
    var torchRequestId by remember { mutableStateOf(0L) }

    Column(modifier = modifier) {
        // Fixed text space above the camera, independent of each result/message length.
        // PreviewView and every geometry mapper share the remaining measured viewport.
        HandGuidanceOverlay(guidance, Modifier.fillMaxWidth(),
            if (showPalmAngle && (!captureBusy || captureStage == HandCaptureStage.PREPARING) && captureFailureReason == null) {
                if (palmAngleText.isNotEmpty()) palmAngleText
                else "ค่ามุมประมาณ: รอวัด • เกณฑ์ทดลอง ${HandPalmAngleRules.MAX_TILT_DEGREES.toInt()}°"
            } else "", reserveAngleSpace = showPalmAngle, screenLight = screenLight)
        Box(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            AndroidView(
                factory = { surfaceView },
                modifier = Modifier.matchParentSize()
            )

            // Keep landmarks for geometry/AF, not as flashing points over the user's hand.
            HandGuideOverlay(
                modifier = Modifier.matchParentSize(),
                thumbOnLeft = guideThumbOnLeft,
                captureProgress = holdProgress,
                captureObtained = captureObtained,
                screenLight = screenLight
            )
            if (captureStage in listOf(HandCaptureStage.CAPTURING, HandCaptureStage.VERIFYING,
                    HandCaptureStage.ENCODING, HandCaptureStage.CHECKING_FILES, HandCaptureStage.SAVING) &&
                processingScreenDue) {
                HandCaptureProcessing(captureStage.label, captureObtained, Modifier.matchParentSize())
            }


            // 2026-11-26 (user approved, option A): the torch button sits in the top-right corner of the camera view instead
            // of a header row above it. The header made the back-camera view 720x624 (front 720x736), so its hand guide
            // was 346x449 instead of 408x530 and a hand big enough for the photo (360 px) barely fitted
            // (build/preshutter-20261126). Small, above the guide's top edge, so it does not cover the hand.
            if (lensFacing == LensFacing.BACK) {
                Button(
                    enabled = torchCamera2?.hasFlash == true && !captureBusy && !torchPending,
                    onClick = {
                        val camera2 = torchCamera2
                        if (camera2 != null) {
                            val requested = !torchOn
                            val requestId = ++torchRequestId
                            torchPending = true
                            camera2.setTorch(requested) { applied ->
                                ContextCompat.getMainExecutor(context).execute {
                                    if (torchCamera2 === camera2 && torchRequestId == requestId) { torchOn = applied; torchPending = false }
                                }
                            }
                        }
                    },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 8.dp).then(Modifier.heightIn(min = 32.dp))
                ) {
                    Text(if (torchOn) "ปิดไฟส่องมือ" else "เปิดไฟส่องมือ", style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
                }
            }

            if (!captureBusy) {
                Button(
                    enabled = captureAction != null,
                    onClick = { captureAction?.invoke() },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
                ) { Text("ถ่ายภาพมือ") }
            }
            // Primary guidance is in the fixed header above this camera viewport.

        }
    }

    captureFailureReason?.let { reason ->
        HandCaptureFailureDialog(reason) { retryHandCapture?.invoke() }
    }

    DisposableEffect(
        surfaceView,
        lifecycleOwner,
        lensFacing,
        settings,
        core
    ) {
        val startupStartedAt = SystemClock.elapsedRealtime()
        val startupId = startupStartedAt
        // 2026-11-30: TEST BUILDS ONLY collect gravity ground truth for the palm tilt study.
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
        }.getOrNull() else null
        // 2026-11-27: TEST BUILDS ONLY checkpoint when the hand screen opens.
        com.example.facehandscanner.core.DebugMemory.log("hand_screen_open")

        val cameraName =
            if (lensFacing == LensFacing.FRONT) {
                "หน้า"
            } else {
                "หลัง"
            }

        fun logStartup(event: String) {
            val elapsed =
                SystemClock.elapsedRealtime() - startupStartedAt

            Log.i(
                "HandStartup",
                "รอบ=$startupId กล้อง=$cameraName +${elapsed}ms | $event"
            )
        }

        var firstFrameLogged = false
        var firstResultLogged = false
        var firstAcceptedResultLogged = false

        logStartup("เริ่มเตรียมกล้อง")

        val mainExecutor = ContextCompat.getMainExecutor(context)
        val mainHandler = Handler(Looper.getMainLooper())
        val worker = core.worker
        worker.execute { faceInPhotoGuard.prepare() }
        HandFaceGuardWarmup.start()
        val poseStabilizer = HandPoseStabilizer()
        val holdOverrideMs = if (com.example.facehandscanner.BuildConfig.DEBUG) {
            runCatching { java.io.File(context.filesDir, "hand_hold_ms.txt").takeIf { it.exists() }?.readText()?.trim()?.toIntOrNull() }
                .getOrNull()?.takeIf { it in 500..3000 }?.toLong()
        } else null
        holdOverrideMs?.let { Log.i("HandCount", "event=hold_override ms=$it") }
        val holdMs = holdOverrideMs ?: HandCaptureMotionGate.HOLD_DURATION_MS
        val captureMotion = HandCaptureMotionGate(requiredHoldMs = holdMs)
        val tiltGuidance = HandTiltGuidance()
        var lastTiltFirst = false
        var shutterAtMs = 0L
        var resultLogged = true
        var countThree: Runnable? = null
        var processingDue: Runnable? = null
        fun clearCount() {
            countThree?.let(mainHandler::removeCallbacks); countThree = null
            processingDue?.let(mainHandler::removeCallbacks); processingDue = null
            countStep = 0
            processingScreenDue = false
            shutterAtMs = 0L
        }
        // 2026-11-30: TEST BUILDS ONLY track the most recent preview frame sensor timestamp.
        var debugLastSnapSensorNs = 0L
        // 2026-11-30: TEST BUILDS ONLY keep a short main-thread ring buffer of live hand frames.
        val debugHandSamples = ArrayDeque<DebugHandSample>()
        // 2026-11-30: TEST BUILDS ONLY retained still; main-thread access only.
        var debugStill: Triple<ByteArray, Int, String>? = null
        // 2026-11-30: Transfer a retained still to the worker and release the local reference.
        fun keepDebugStill(dirName: String, message: String) {
            val still = debugStill
            debugStill = null
            if (still == null) return
            val (jpeg, rotation, lens) = still
            runCatching {
                worker.execute {
                    HandDebugPhotos.keep(context.applicationContext, jpeg, rotation, lens, message, dirName)
                }
            }.onFailure { error ->
                Log.w("HandCapture", "Could not schedule hand photo diagnosis", error)
            }
        }
        fun resetHandHold() {
            captureMotion.reset()
            holdProgress = 0f
            holdActive = false
        }

        // Expiry removes current UI permission, not comparisons between valid samples.
        // Only a NEW fresh, eligible result may advance the unchanged stability gate.
        // Bad/stale results, movement, AF completion and lifecycle still reset it.
        fun hideExpiredHandHold() {
            holdProgress = 0f
            holdActive = false
        }

        var pendingThumbOnLeft: Boolean? = null
        var directionVotes = 0
        var captureThumbOnLeft = guideThumbOnLeft
        var captureExpectedSide = HandSide.UNKNOWN

        var autoCaptureArmed = true
        var disposed = false
        var cameraFailed = false
        var captureCancelled = false

        var camera2: Camera2FaceCamera? = null
        var camera2Observer: LifecycleEventObserver? = null
        var camera2DebugReceiver: android.content.BroadcastReceiver? = null
        var cameraWaiting = false

        fun setRearTorchAutomatically(enabled: Boolean) {
            // 2026-11-26 (user decided): the torch no longer turns on by itself on the back camera (CameraX and
            // Camera2). Only turning it off still happens here (pause, lens switch); the torch button turns it on.
            if (enabled) { Log.i("HandTorch", "automatic=on_skipped manual_only=true"); return }
            camera2?.let { c2 ->
                val requestId = ++torchRequestId
                if (lensFacing != LensFacing.BACK || !c2.hasFlash) { torchOn = false; torchPending = false; return }
                torchPending = true
                if (!enabled) torchOn = false
                c2.setTorch(enabled) { applied -> mainExecutor.execute {
                    if (!disposed && torchCamera2 === c2 && torchRequestId == requestId) {
                        torchOn = applied; torchPending = false; Log.i("HandTorch", "automatic=$enabled camera2=true applied=$applied")
                    }
                } }
            }
        }

        val stillCaptureInProgress = AtomicBoolean(false)

        val focusPermission = HandFocusPermission()
        var focusedCaptureAction: (() -> Unit)? = null
        var cancelFocusedCapture: (() -> Unit)? = null
        var focusReady = false
        var focusPending = false
        var focusGeneration = 0L
        var focusTimeout: Runnable? = null
        var setLiveAnalysisEnabled: ((Boolean) -> Unit)? = null
        var latestEligibleFrame: HandFrameResult? = null

        var startedAt = SystemClock.elapsedRealtime()
        val maxResultDelayMs = HandLivePolicy.MAX_IMAGE_AGE_MS
        val maxDisplaySilenceMs = HandLivePolicy.MAX_IMAGE_AGE_MS

        var lastResultAt = 0L
        var newestResultImageAt = 0L
        var displayedResultImageAt = 0L
        var captureMessageUntil = 0L

        var snapInFlight = false
        var pendingCaptureAfterSnap = false
        var nextSnapAtMs = 0L
        val snapGeneration = AtomicLong(0L)
        var snapNumber = 0L

        // Presentation only: never used for eligibility, freshness or shutter permission.
        val guidancePresenter = HandGuidancePresenter()
        var lastPalmAngleDisplayAt = 0L

        fun clearPendingGuidance() {
            guidancePresenter.cancelPending()
            palmAngleText = ""
            lastPalmAngleDisplayAt = 0L
        }

        fun showGuidance(message: String, paced: Boolean = true) {
            if (disposed) return
            // In-flight preview/queued text cannot overwrite an actual photo stage.
            if (paced && (captureFailureReason != null || (captureBusy && !focusPending))) return
            guidancePresenter.update(message, SystemClock.elapsedRealtime(), immediate = !paced)
                ?.let { latestOnGuidance.value(it) }
        }

        fun showCountOrStage(stage: HandCaptureStage) {
            showGuidance(if (processingScreenDue) handCaptureStageMessage(stage)
                else handCountMessage(maxOf(countStep, 2)), paced = false)
        }

        fun resetDirectionVotes() {
            pendingThumbOnLeft = null
            directionVotes = 0
        }

        val resultWatchdog = object : Runnable {
            override fun run() {
                if (disposed || cameraFailed) return
                if (captureFailureReason != null) {
                    mainHandler.postDelayed(this, 100L)
                    return
                }
                val imageClockNow = SystemClock.elapsedRealtime()
                if (!captureBusy || focusPending) {
                    guidancePresenter.poll(imageClockNow)?.let { latestOnGuidance.value(it) }
                }
                if (focusPending && focusPermission.expire(imageClockNow)) {
                    hideExpiredHandHold()
                    pendingCaptureAfterSnap = false
                    Log.i("HandFocus", "ถอนสิทธิ์ถ่าย: ภาพหมดอายุ รอผลใหม่ที่สดและผ่านความนิ่ง")
                }
                val expiredImage = displayedResultImageAt != 0L &&
                        !HandLivePolicy.isFresh(displayedResultImageAt, imageClockNow)
                val expiredCandidate = latestEligibleFrame?.let {
                    !HandLivePolicy.isFresh(it.analysisStartedAtMs, imageClockNow)
                } == true
                if (expiredImage || expiredCandidate) {
                    Log.i("HandDisplayExpiry", "imageAtMs=$displayedResultImageAt ageMs=${imageClockNow - displayedResultImageAt}")
                    debugHands = emptyList()
                    displayedResultImageAt = 0L
                    latestEligibleFrame = null
                    if (pendingCaptureAfterSnap) autoCaptureArmed = true
                    pendingCaptureAfterSnap = false
                    hideExpiredHandHold()
                    // Ordinary frame expiry is not a new instruction: keep the
                    // readable guidance while withdrawing landmarks/permission.
                    // The existing no-result watchdog reports prolonged waiting.
                    // Withdraw display/capture permission, not comparison history.
                    // The next result must be fresh and pass the existing gap/movement rules.
                }

                if (focusPending && lastResultAt != 0L && imageClockNow - lastResultAt > 3000L) {
                    cancelFocusedCapture?.invoke()
                }
                if (
                    captureBusy ||
                    SystemClock.elapsedRealtime() < captureMessageUntil
                ) {
                    mainHandler.postDelayed(this, 100L)
                    return
                }

                if (
                    lifecycleOwner.lifecycle.currentState
                        .isAtLeast(Lifecycle.State.RESUMED)
                ) {
                    val now = SystemClock.elapsedRealtime()

                    val waitingForFirstResult =
                        lastResultAt == 0L &&
                                now - startedAt >= 6000L

                    val resultStopped =
                        lastResultAt != 0L &&
                                now - lastResultAt >= 3000L

                    val displayedResultExpired =
                        displayedResultImageAt != 0L &&
                                now - displayedResultImageAt >
                                maxDisplaySilenceMs

                    if (waitingForFirstResult || resultStopped) {
                        resetDirectionVotes()
                        resetHandHold()
                        latestEligibleFrame = null
                        displayedResultImageAt = 0L
                        poseStabilizer.reset()
                        debugHands = emptyList()

                        showGuidance(
                            "กำลังรอผลตรวจภาพใหม่"
                        )
                    } else if (displayedResultExpired) {
                        resetDirectionVotes()
                        hideExpiredHandHold()
                        latestEligibleFrame = null

                        Log.i(
                            "HandDisplayExpiry",
                            "ถอนผลบนจอ: อายุ=" +
                                    "${now - displayedResultImageAt} ms"
                        )

                        displayedResultImageAt = 0L
                        debugHands = emptyList()

                        showGuidance(
                            "กำลังรอผลตรวจภาพใหม่"
                        )
                    }
                }

                mainHandler.postDelayed(this, 100L)
            }
        }

        mainHandler.postDelayed(resultWatchdog, 250L)

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (!disposed) {
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> {
                        tiltGuidance.reset()
                        lastTiltFirst = false
                        clearCount()
                        setRearTorchAutomatically(false)
                        clearPendingGuidance()
                        resetDirectionVotes()
                        snapGeneration.incrementAndGet()
                        pendingCaptureAfterSnap = false
                        setLiveAnalysisEnabled?.invoke(false)
                        latestEligibleFrame = null
                        captureBusy = false
                        captureObtained = false
                        holdProgress = 0f
                        holdActive = false
                        captureStage = HandCaptureStage.IDLE
                        stillCaptureInProgress.set(false)
                        resetHandHold()
                        focusGeneration++
                        focusReady = false
                        focusPermission.reset()
                        focusedCaptureAction = null

                        focusTimeout?.let {
                            mainHandler.removeCallbacks(it)
                        }
                        focusTimeout = null

                        if (focusPending) {
                            focusPending = false

                            camera2?.cancelFocus()
                        }

                        autoCaptureArmed = false
                        captureCancelled = true
                        captureMessageUntil = 0L
                        poseStabilizer.reset()
                        debugHands = emptyList()
                    }

                    Lifecycle.Event.ON_RESUME -> {
                        setRearTorchAutomatically(true)
                        resetDirectionVotes()
                        nextSnapAtMs = 0L
                        setLiveAnalysisEnabled?.invoke(!captureBusy && captureFailureReason == null)
                        latestEligibleFrame = null
                        resetHandHold()
                        autoCaptureArmed = captureFailureReason == null

                        if (!cameraFailed) {
                            startedAt = SystemClock.elapsedRealtime()
                            lastResultAt = 0L
                            poseStabilizer.reset()
                            debugHands = emptyList()

                            showGuidance(
                                "กำลังเตรียมตรวจมือ"
                            )
                        }
                    }

                    else -> Unit
                }
            }
        }

        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        showGuidance("กำลังเตรียมตรวจมือ")
        latestOnCameraInfo.value("กำลังอ่านความละเอียดจริง")

        fun finishCapture(
            message: String,
            retryAutomatically: Boolean = true,
            notifyFailure: Boolean = retryAutomatically && captureBusy
        ) {
            if (shutterAtMs > 0L && !resultLogged) {
                val outcome = if (!retryAutomatically && message == "บันทึกภาพมือและฝ่ามือเรียบร้อยแล้ว") "saved" else "rejected"
                Log.i("HandCount", CaptureResultLog.line(outcome, SystemClock.elapsedRealtime() - shutterAtMs, countStep, processingScreenDue, if (outcome == "rejected") message else null))
                resultLogged = true
            }
            clearCount()
            tiltGuidance.reset()
            lastTiltFirst = false
            // 2026-11-30: TEST BUILDS ONLY discard live motion samples at capture reset.
            if (com.example.facehandscanner.BuildConfig.DEBUG) runCatching { debugHandSamples.clear() }
            // 2026-11-30: TEST BUILDS ONLY preserve every captured still that did not save.
            if (com.example.facehandscanner.BuildConfig.DEBUG) keepDebugStill(HandDebugPhotos.DIR_REJECTED, message)
            captureExpectedSide = HandSide.UNKNOWN
            resetDirectionVotes()
            resetHandHold()
            stillCaptureInProgress.set(false)
            focusGeneration++
            camera2?.cancelFocus()
            focusPending = false
            focusReady = false
            focusPermission.reset()
            focusedCaptureAction = null
            pendingCaptureAfterSnap = false
            focusTimeout?.let { mainHandler.removeCallbacks(it) }
            focusTimeout = null
            latestEligibleFrame = null
            displayedResultImageAt = 0L
            debugHands = emptyList()
            poseStabilizer.reset()

            if (!disposed) {
                setLiveAnalysisEnabled?.invoke(
                    !notifyFailure && lifecycleOwner.lifecycle.currentState
                        .isAtLeast(Lifecycle.State.RESUMED)
                )

                captureBusy = false
                captureObtained = false
                holdProgress = 0f
                holdActive = false
                captureStage = HandCaptureStage.IDLE
                autoCaptureArmed = retryAutomatically && !notifyFailure
                if (notifyFailure) captureFailureReason = message
                lastResultAt = SystemClock.elapsedRealtime()
                captureMessageUntil = lastResultAt + 3000L

                showGuidance(message, paced = !notifyFailure)
                Log.i("HandCapture", message)
            }
        }

        retryHandCapture = {
            if (!disposed && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                captureFailureReason = null
                palmAngleText = ""; lastPalmAngleDisplayAt = 0L
                startedAt = SystemClock.elapsedRealtime()
                newestResultImageAt = 0L
                finishCapture("วางฝ่ามือให้ตรง เหยียดและกางนิ้วทั้งห้า", notifyFailure = false)
                showGuidance("ยกฝ่ามือเข้ากรอบ กางนิ้วทั้งห้า", paced = false)
                captureMessageUntil = 0L
            }
        }

        cancelFocusedCapture = {
            // Invalidate the generation before cancel can complete its future/listener.
            finishCapture("ท่าล่าสุดไม่ผ่าน กรุณาจัดมือและค้างนิ่งใหม่", notifyFailure = false)
            camera2?.cancelFocus()
            captureMessageUntil = 0L
        }

        val analyzer = HandFrameAnalyzer(
            context = context,
            core = core,
            onCaptureVerification = captureResult@{ verification, bitmap ->
                var handedToWriter = false

                try {
                    if (disposed) return@captureResult

                    if (verification.requestId != focusGeneration) {
                        Log.i(
                            "HandScanSession",
                            "ทิ้งผลภาพรอบเก่า: " +
                                    "request=${verification.requestId}, " +
                                    "current=$focusGeneration"
                        )
                        return@captureResult
                    }

                    stillCaptureInProgress.set(false)
                    debugHands = emptyList()
                    displayedResultImageAt = 0L
                    poseStabilizer.reset()

                    if (
                        captureCancelled ||
                        !lifecycleOwner.lifecycle.currentState
                            .isAtLeast(Lifecycle.State.RESUMED)
                    ) {
                        captureBusy = false
                        captureObtained = false
                        holdProgress = 0f
                        holdActive = false
                        captureStage = HandCaptureStage.IDLE
                        clearCount()
                        return@captureResult
                    }

                    if (
                        verification.status !=
                        HandCaptureStatus.PASSED_HAND_CHECKS
                    ) {
                        val backlight = if (bitmap != null && !bitmap.isRecycled) {
                            runCatching { HandBacklightRules.measure(bitmap, verification.frame.handPoints.singleOrNull()) }.getOrNull()
                        } else null
                        backlight?.let {
                            Log.i("HandBacklight", "status=${verification.status} clipped=%.1f palmMedian=${it.palmMedian} region=${it.region} backlit=${HandBacklightRules.isBacklit(it)}".format(java.util.Locale.US, it.clippedPercent))
                        }
                        finishCapture(HandBacklightRules.hintFor(verification.status, backlight)?.let { "ภาพถ่ายจริง: $it" } ?: HandCaptureFailureExplanation.describe(verification,"ภาพถ่ายจริง",backlight?.palmMedian))
                        return@captureResult
                    }

                    val image = checkNotNull(bitmap) {
                        "ไม่มีภาพสำหรับบันทึก"
                    }

                    val frame = verification.frame

                    val passedBacklight = runCatching { HandBacklightRules.measure(image, frame.handPoints.singleOrNull()) }.getOrNull()
                    Log.i("HandBacklight", if (passedBacklight == null) "status=${verification.status} reading=null rejected=${HandBacklightRules.rejectsPassed(passedBacklight)}" else "status=${verification.status} clipped=%.1f palmMedian=${passedBacklight.palmMedian} region=${passedBacklight.region} rejected=${HandBacklightRules.rejectsPassed(passedBacklight)}".format(java.util.Locale.US, passedBacklight.clippedPercent))
                    if (HandBacklightRules.rejectsPassed(passedBacklight)) {
                        finishCapture("ภาพถ่ายจริง: " + HandBacklightRules.HINT)
                        return@captureResult
                    }
                    val actualSide = frame.handSides.singleOrNull()
                    Log.i("HandCapturePair", "request=${verification.requestId} expectedSide=$captureExpectedSide " +
                        "actualSide=$actualSide matches=${HandSideRules.matchesCapture(captureExpectedSide,actualSide)}")
                    if (!HandSideRules.matchesCapture(captureExpectedSide,actualSide)) {
                        finishCapture("ข้างมือในภาพถ่ายไม่ตรงกับก่อนถ่าย กรุณาค้างมือข้างเดิมแล้วลองใหม่")
                        return@captureResult
                    }

                    val mapped = HandCoordinateMapper.map(
                        frame,
                        surfaceView.width.toFloat(), surfaceView.height.toFloat()
                    )

                    val guide = HandGuideGeometry.calculate(
                        surfaceView.width.toFloat(),
                        surfaceView.height.toFloat()
                    )

                    val cornerRadius = minOf(
                        24f * surfaceView.resources.displayMetrics.density,
                        guide.width * 0.10f
                    )

                    val placement = HandPlacementRules.assess(
                        handCount = frame.handCount,
                        mappedHands = mapped,
                        guide = guide,
                        captureArea = androidx.compose.ui.geometry.Rect(
                            0f, 0f, surfaceView.width.toFloat(), surfaceView.height.toFloat()
                        ),
                        cornerRadius = cornerRadius,
                        thumbOnLeft = captureThumbOnLeft
                    )

                    if (placement != HandPlacementStatus.INSIDE) {
                        finishCapture(HandPlacementRules.guidance(placement, mapped, guide))
                        return@captureResult
                    }

                    val side = frame.handSides.single()
                    val sourceWidth = image.width
                    val sourceHeight = image.height

                    captureBusy = true
                    captureStage = HandCaptureStage.ENCODING
                    showCountOrStage(captureStage)

                    worker.execute {
                        var saved: SavedHandImage? = null
                        var saveError: Exception? = null

                        try {
                            Log.i(
                                "HandCapture",
                                "เริ่มบันทึกภาพคู่แบบทีละภาพ: " +
                                        "source=${sourceWidth}x$sourceHeight"
                            )

                            // Store ตัดและคืนภาพมือก่อน
                            // จากนั้นจึงตัดและคืนภาพฝ่ามือ
                            saved = imageStore.saveVerifiedCrops(
                                original = image,
                                frame = frame,
                                side = side,
                                validateEncodedPair = { pending ->
                                    var rejection: String? = null
                                    val status = HandSavedImageTester.verifyForStorage(
                                        context = context,
                                        core = core,
                                        pendingImage = pending,
                                        sourceFrame = frame,
                                        diagnosticRequestId = verification.requestId,
                                        onFailure = { rejection = it },
                                        sourceBitmap = image
                                    )
                                    if (status != HandCaptureStatus.PASSED_HAND_CHECKS && rejection != null)
                                        throw CaptureFileRejectedException(status,checkNotNull(rejection))
                                    if (status == HandCaptureStatus.PASSED_HAND_CHECKS) {
                                        val palmFile = pending.palmImage?.file
                                            ?: throw CaptureFileRejectedException(HandCaptureStatus.ERROR, "ตรวจภาพไม่สำเร็จ กรุณาถ่ายใหม่")
                                        val faces = try {
                                            faceInPhotoGuard.countFaces(palmFile)
                                        } catch (error: Exception) {
                                            Log.w("HandFaceGuard", "error=${error.javaClass.simpleName}")
                                            throw CaptureFileRejectedException(HandCaptureStatus.ERROR, "ตรวจภาพไม่สำเร็จ กรุณาถ่ายใหม่")
                                        }
                                        if (HandFaceInPhotoRules.rejects(faces))
                                            throw CaptureFileRejectedException(HandCaptureStatus.FACE_IN_PHOTO)
                                    }
                                    status
                                },
                                onStage = { stage ->
                                    mainExecutor.execute {
                                        if (!disposed && verification.requestId == focusGeneration &&
                                            !captureCancelled && lifecycleOwner.lifecycle.currentState
                                                .isAtLeast(Lifecycle.State.RESUMED)) {
                                            captureStage = when (stage) {
                                                HandStorageStage.ENCODING -> HandCaptureStage.ENCODING
                                                HandStorageStage.CHECKING_FILES -> HandCaptureStage.CHECKING_FILES
                                                HandStorageStage.COMMITTING -> HandCaptureStage.SAVING
                                            }
                                            showCountOrStage(captureStage)
                                        }
                                    }
                                }
                            )
                        } catch (error: Exception) {
                            saveError = error

                            Log.e(
                                "HandCapture",
                                "ตัดหรือบันทึกภาพมือคู่ฝ่ามือไม่สำเร็จ",
                                error
                            )
                        } finally {
                            // Store ไม่คืนต้นฉบับ
                            // คืนที่นี่หลังใช้งานทั้งสองภาพครบแล้ว
                            if (!image.isRecycled) {
                                image.recycle()
                            }
                        }

                        core.captureDiagnostics?.storageOutcome(verification.requestId,saved != null,saveError?.message)
                        val storageFull = saveError != null && saveError !is CaptureFileRejectedException && saveError !is CropAreaUnavailableException && com.example.facehandscanner.core.StorageFull.causedBy(saveError, context.filesDir.usableSpace)
                        val completedImage = saved
                        val completedError = saveError

                        mainExecutor.execute {
                            if (
                                disposed ||
                                verification.requestId != focusGeneration ||
                                captureCancelled ||
                                !lifecycleOwner.lifecycle.currentState
                                    .isAtLeast(Lifecycle.State.RESUMED)
                            ) {
                                val deleted =
                                    completedImage?.deleteFiles()

                                if (deleted == false) {
                                    Log.w(
                                        "HandCapture",
                                        "ลบภาพคู่หลังยกเลิกได้ไม่ครบ"
                                    )
                                }

                                if (
                                    !disposed &&
                                    verification.requestId == focusGeneration
                                ) {
                                    captureBusy = false
                                    captureObtained = false
                                    holdProgress = 0f
                                    holdActive = false
                                    captureStage = HandCaptureStage.IDLE
                                    clearCount()
                                }
                            } else if (completedImage != null) {
                                val palm = completedImage.palmImage

                                Log.i(
                                    "HandCapture",
                                    "บันทึกภาพคู่สำเร็จ: " +
                                            "sourceSize=${sourceWidth}x$sourceHeight, " +
                                            "hand=${completedImage.file.name}, " +
                                            "handSize=${completedImage.width}x" +
                                            "${completedImage.height}, " +
                                            "palm=${palm?.file?.name}, " +
                                            "palmSize=${palm?.width}x${palm?.height}, " +
                                            "side=${completedImage.side}"
                                )

                                // 2026-11-30: TEST BUILDS ONLY route saved captures to their own folder.
                                if (com.example.facehandscanner.BuildConfig.DEBUG) keepDebugStill(
                                    HandDebugPhotos.DIR_SAVED,
                                    "saved side=${completedImage.side}"
                                )

                                finishCapture(
                                    message =
                                        "บันทึกภาพมือและฝ่ามือเรียบร้อยแล้ว",
                                    retryAutomatically = false
                                )

                                val receiver =
                                    latestOnImageSaved.value

                                if (receiver == null) {
                                    savedImage = completedImage
                                } else {
                                    receiver(completedImage)
                                }
                            } else {
                                finishCapture(
                                    if (completedError is CaptureFileRejectedException) {
                                        completedError.message ?: completedError.status.message
                                    } else if (completedError is CropAreaUnavailableException) {
                                        completedError.message ?: "พื้นที่ภาพไม่พอ กรุณาจัดมือใหม่"
                                    } else if (storageFull) {
                                        com.example.facehandscanner.core.StorageFull.MESSAGE
                                    } else {
                                        "เก็บภาพมือและฝ่ามือไม่สำเร็จ กรุณาจัดมือเข้ากลางแล้วลองใหม่"
                                    }
                                )

                                Log.e(
                                    "HandCapture",
                                    "ไม่ได้รับไฟล์ภาพคู่ที่บันทึก",
                                    completedError
                                )
                            }
                        }
                    }

                    handedToWriter = true
                } catch (error: Exception) {
                    Log.e(
                        "HandCapture",
                        "เตรียมบันทึกภาพไม่สำเร็จ",
                        error
                    )

                    finishCapture(
                        "บันทึกภาพไม่สำเร็จ กรุณาลองใหม่"
                    )
                } finally {
                    if (!handedToWriter) {
                        bitmap?.let {
                            if (!it.isRecycled) it.recycle()
                        }
                    }
                }
            }
        ) { result ->
            if (!disposed) {
                if (captureFailureReason != null || (captureBusy && !focusPending)) {
                    return@HandFrameAnalyzer
                }

                if (
                    !lifecycleOwner.lifecycle.currentState
                        .isAtLeast(Lifecycle.State.RESUMED)
                ) {
                    return@HandFrameAnalyzer
                }

                val receivedAt = SystemClock.elapsedRealtime()
                // A duplicate/out-of-order callback must not redraw old landmarks
                // or renew the arrival watchdog while newer image evidence exists.
                if(result.analysisStartedAtMs>0L && result.analysisStartedAtMs<=newestResultImageAt) return@HandFrameAnalyzer
                lastResultAt = receivedAt

                if (!firstResultLogged) {
                    firstResultLogged = true

                    logStartup(
                        "ได้รับผลแรก: error=${result.error}, " +
                                "มือ=${result.handCount}, " +
                                "อายุผล=" +
                                "${receivedAt - result.analysisStartedAtMs}ms"
                    )
                }

                val resultDelayMs =
                    receivedAt - result.analysisStartedAtMs

                val resultTooOld = (
                        result.analysisStartedAtMs <= 0L ||
                                result.analysisStartedAtMs < startedAt ||
                                resultDelayMs < 0L ||
                                resultDelayMs > maxResultDelayMs
                        )

                if (resultTooOld) {
                    if (focusPending) focusPermission.reset()
                    resetDirectionVotes()
                    latestEligibleFrame = null
                    resetHandHold()

                    Log.w(
                        "HandResultDelay",
                        "ข้ามผล: delay=$resultDelayMs ms, " +
                                "เริ่ม=${result.analysisStartedAtMs}, " +
                                "รับ=$receivedAt"
                    )

                    debugHands = emptyList()
                    displayedResultImageAt = 0L
                    if (pendingCaptureAfterSnap) autoCaptureArmed = true
                    pendingCaptureAfterSnap = false

                    poseStabilizer.update(
                        HandFrameResult(handCount = 0),
                        receivedAt
                    )

                    showGuidance(
                        "กำลังตรวจมือ ค้างมือในกรอบ"
                    )

                    return@HandFrameAnalyzer
                }

                newestResultImageAt=result.analysisStartedAtMs
                if (!result.error && !firstAcceptedResultLogged) {
                    firstAcceptedResultLogged = true

                    logStartup(
                        "ผลแรกผ่านการตรวจอายุผล: " +
                                "มือ=${result.handCount}"
                    )
                }

                val stableResult = poseStabilizer.update(
                    result,
                    receivedAt
                )

                Log.i(
                    "HandGate",
                    "count=${result.handCount}, " +
                            "error=${result.error}, " +
                            "side=${result.handSides}, " +
                            "facing=${result.handFacings}, " +
                            "rawPose=${result.handPoses}, " +
                            "stablePose=${stableResult.handPoses}, " +
                            "ageMs=$resultDelayMs"
                )

                val mappedHands = HandCoordinateMapper.map(
                    result,
                    surfaceView.width.toFloat(), surfaceView.height.toFloat()
                )

                debugHands = mappedHands ?: emptyList()
                if (showPalmAngle) {
                    val tilt = result.palmTiltDegrees.singleOrNull()
                    if (!result.error && result.handCount == 1 && tilt != null &&
                        tilt.isFinite() && tilt in 0f..90f &&
                        (palmAngleText.isEmpty() || receivedAt - lastPalmAngleDisplayAt >= 1000L)) {
                        // Historical display only: never used by eligibility or shutter checks.
                        // Do not flash between a value and "waiting" on each 800-ms expiry.
                        palmAngleText = java.lang.String.format(java.util.Locale.US,
                            "มุมที่วัดล่าสุด %.0f° • เกณฑ์ทดลอง ≤%.0f°\nสิทธิ์ถ่ายตรวจจากภาพสดเท่านั้น",
                            tilt, HandPalmAngleRules.MAX_TILT_DEGREES)
                        lastPalmAngleDisplayAt = receivedAt
                    }
                }

                displayedResultImageAt =
                    if (!result.error && debugHands.isNotEmpty()) {
                        result.analysisStartedAtMs
                    } else {
                        0L
                    }

                // ใช้ตำแหน่งบนพรีวิว ซึ่งรวม mirror แล้ว
// เปลี่ยนเฉพาะรูปแนะนำ ไม่เปลี่ยนข้างมือหรือเงื่อนไขถ่าย
                val detectedDirection = if (
                    !result.error &&
                    result.handCount == 1
                ) {
                    detectThumbOnLeft(mappedHands)
                } else {
                    null
                }


                if (detectedDirection == null) {
                    resetDirectionVotes()
                } else if (detectedDirection == guideThumbOnLeft) {
                    resetDirectionVotes()
                } else {
                    if (pendingThumbOnLeft == detectedDirection) {
                        directionVotes++
                    } else {
                        pendingThumbOnLeft = detectedDirection
                        directionVotes = 1
                    }

                    if (directionVotes >= 2) {
                        guideThumbOnLeft = detectedDirection
                        resetDirectionVotes()

                        Log.i(
                            "HandGuideDirection",
                            "เปลี่ยนทิศกรอบ " +
                                    "thumbOnLeft=$guideThumbOnLeft"
                        )
                    }
                }

                val guide = HandGuideGeometry.calculate(
                    surfaceView.width.toFloat(),
                    surfaceView.height.toFloat()
                )

                val cornerRadius = minOf(
                    24f * surfaceView.resources.displayMetrics.density,
                    guide.width * 0.10f
                )

                val placement = HandPlacementRules.assess(
                    handCount = result.handCount,
                    mappedHands = mappedHands,
                    guide = guide,
                    captureArea = androidx.compose.ui.geometry.Rect(
                        0f, 0f, surfaceView.width.toFloat(), surfaceView.height.toFloat()
                    ),
                    cornerRadius = cornerRadius,
                    thumbOnLeft = guideThumbOnLeft
                )

                val handQuality = HandCaptureRules.assessForCaptureStart(result)
                val angleCorrection = result.palmCorrections.singleOrNull()?.message
                    ?: "หันผิวฝ่ามือเข้ากล้อง แล้วค้างนิ่งเพื่อวัดมุม"


                val tiltDegrees = result.palmTiltDegrees.singleOrNull()
                val tiltFirst = tiltGuidance.update(result.handCount, result.error, tiltDegrees)
                if (com.example.facehandscanner.BuildConfig.DEBUG && tiltFirst != lastTiltFirst) {
                    val pose = result.handPoses.singleOrNull()
                    val cupOrTilt = pose != HandPose.OPEN
                    Log.i("HandTiltGuidance", "tilt=$tiltDegrees tiltFirst=$tiltFirst pose=$pose cupOrTilt=$cupOrTilt")
                }
                lastTiltFirst = tiltFirst
                val tiltFirstMessage = HandTiltMessage.forTiltFirst(result.handPoses.singleOrNull(), angleCorrection)
                val fingerCorrection = "กางนิ้วทั้งห้าตามธรรมชาติ รวมถึงนิ้วโป้ง ให้เห็นฝ่ามือชัด"
                val needsFingerCorrection = !result.error && result.handCount == 1 &&
                    (result.handPoses.singleOrNull() == HandPose.CLOSED ||
                        (result.handFacings.singleOrNull() == HandFacing.PALM &&
                            result.handPoses.singleOrNull() != HandPose.OPEN))
                if (needsFingerCorrection) {
                    // This result already passed freshness/sequence checks. Safety feedback
                    // must preempt reading-time pacing, including while awaiting post-AF input.
                    focusPermission.reset()
                    pendingCaptureAfterSnap = false
                    showGuidance(if (handQuality == HandCaptureStatus.HAND_ROTATED) handQuality.message
                        else if (tiltFirst) tiltFirstMessage else fingerCorrection, paced = false)
                }

                latestEligibleFrame = if (
                    !result.error &&
                    placement == HandPlacementStatus.INSIDE &&
                    handQuality ==
                    HandCaptureStatus.PASSED_HAND_CHECKS &&
                    result.handPoses.singleOrNull() == HandPose.OPEN
                ) {
                    result
                } else {
                    null
                }

                if (focusPending) {
                    if (latestEligibleFrame == null) {
                        // Withdraw permission immediately, without restarting AF on every
                        // transient pose/angle failure. The existing request timeout remains.
                        focusPermission.reset()
                        pendingCaptureAfterSnap = false
                        resetHandHold()
                        val correction = when {
                            handQuality == HandCaptureStatus.HAND_ROTATED -> HandCaptureStatus.HAND_ROTATED.message
                            tiltFirst -> tiltFirstMessage
                            needsFingerCorrection -> fingerCorrection
                            result.handCount == 0 -> "ยกฝ่ามือเข้ากรอบ"
                            result.handCount > 1 -> "ใช้มือเพียงข้างเดียว"
                            handQuality == HandCaptureStatus.PALM_TILTED -> angleCorrection
                            handQuality == HandCaptureStatus.PALM_ANGLE_UNKNOWN -> "กำลังวัดมุม ค้างฝ่ามือในกรอบ"
                            handQuality != HandCaptureStatus.PASSED_HAND_CHECKS -> handQuality.message
                            else -> HandPlacementRules.guidance(placement, mappedHands, guide)
                        }
                        showGuidance(correction)
                        return@HandFrameAnalyzer
                    }
                    if (!focusReady || !focusPermission.acceptsImage(result.analysisStartedAtMs, receivedAt)) {
                        resetHandHold()
                        return@HandFrameAnalyzer
                    }
                    // A pose pass alone cannot show the hand stopped moving.
                    // 2026-11-30: TEST BUILDS ONLY sample source-image palm points immediately before motion update.
                    if (com.example.facehandscanner.BuildConfig.DEBUG && result.handCount == 1 && result.handPoints.singleOrNull()?.size == 21) runCatching {
                        val hand = result.handPoints.single()
                        val points = listOf(0, 5, 9, 13, 17).map { pointIndex -> hand[pointIndex].let { it.x to it.y } }
                        val palmWidth = hypot((points[1].first - points[4].first).toDouble(),
                            (points[1].second - points[4].second).toDouble()).toFloat()
                        debugHandSamples.addLast(DebugHandSample(result.analysisStartedAtMs, debugLastSnapSensorNs,
                            points, palmWidth))
                        while (debugHandSamples.size > 6) debugHandSamples.removeFirst()
                    }
                    val steady = captureMotion.update(result, receivedAt)
                    focusPermission.observePreparedFrame(result.analysisStartedAtMs, steady, receivedAt)
                    holdActive = true
                    holdProgress = captureMotion.progress
                    Log.i("HandCaptureHold", "imageAtMs=${result.analysisStartedAtMs} requiredMs=$holdMs " +
                        "progress=$holdProgress ready=$steady side=${result.handSides.singleOrNull()}")
                    if (!steady) {
                        showGuidance(handCountMessage(1), paced = false)
                        return@HandFrameAnalyzer
                    }
                    showGuidance(handCountMessage(2), paced = false)
                    if (focusReady && focusPermission.canCapture(result.analysisStartedAtMs, receivedAt)) {
                        if (snapInFlight) pendingCaptureAfterSnap = true
                        else focusedCaptureAction?.invoke()
                    }
                    return@HandFrameAnalyzer
                }

                val message = when {
                    handQuality == HandCaptureStatus.HAND_ROTATED -> HandCaptureStatus.HAND_ROTATED.message
                    // 2026-12-08: tiltFirst needs one valid hand, so it only moves above the finger message.
                    tiltFirst -> tiltFirstMessage
                    needsFingerCorrection -> fingerCorrection
                    stableResult.error ->
                        "ตรวจมือไม่สำเร็จ กรุณาจัดมือใหม่"

                    result.handCount > 1 ->
                        "พบมากกว่าหนึ่งมือ กรุณายกมือเพียงข้างเดียว"

                    result.handCount == 1 && handQuality == HandCaptureStatus.UNKNOWN_SIDE ->
                        handQuality.message

                    result.handCount == 1 &&
                            result.handFacings.singleOrNull() !=
                            HandFacing.PALM ->
                        "กรุณาหันฝ่ามือให้ตรงกับกล้อง"

                    placement != HandPlacementStatus.INSIDE ->
                        HandPlacementRules.guidance(placement, mappedHands, guide)

                    handQuality == HandCaptureStatus.HAND_TOO_SMALL ->
                        handQuality.message

                    handQuality == HandCaptureStatus.UNKNOWN_SIDE ->
                        handQuality.message

                    handQuality == HandCaptureStatus.PALM_TILTED -> angleCorrection
                    handQuality == HandCaptureStatus.PALM_ANGLE_UNKNOWN -> "ค้างฝ่ามือเพื่อวัดมุมใหม่"

                    result.handPoses.singleOrNull() == HandPose.UNKNOWN ->
                        "กรุณาเหยียดและกางนิ้วทั้งห้า"

                    result.handPoses.singleOrNull() != HandPose.OPEN ->
                        "กรุณาแบมือและกางนิ้วทั้งห้า"

                    stableResult.handPoses.singleOrNull() !=
                            HandPose.OPEN ->
                        "ตรวจพบการแบมือแล้ว " +
                                "กรุณาค้างนิ่งสักครู่"

                    else ->
                        "พบมือ ${stableResult.handCount} ข้าง: " +
                                (0 until stableResult.handCount)
                                    .joinToString(" / ") { index ->
                                        val side = stableResult.handSides
                                            .getOrNull(index)
                                            ?.message ?: "ยังแยกข้างไม่ได้"

                                        val pose = stableResult.handPoses
                                            .getOrNull(index)
                                            ?.message ?: "ยังไม่แน่ใจ"

                                        "$side — $pose"
                                    }
                }

                // 2026-11-26 TEST BUILDS ONLY (user approved, diagnosis): what the live hand screen decided, once per
                // second or on change, to compare Camera2 with CameraX ("hand too small" not shown on Camera2).
                if (com.example.facehandscanner.BuildConfig.DEBUG) {
                    val box = mappedHands?.singleOrNull()?.takeIf { it.isNotEmpty() }?.let { pts ->
                        val w = pts.maxOf { it.x } - pts.minOf { it.x }; val h = pts.maxOf { it.y } - pts.minOf { it.y }
                        "boxInGuide=${"%.2f".format(w / guide.width)}x${"%.2f".format(h / guide.height)}"
                    } ?: "boxInGuide=none"
                    HandGuideDiag.log(receivedAt, "stack=camera2 hands=${result.handCount} " +
                        "placement=$placement quality=$handQuality $box view=${surfaceView.width}x${surfaceView.height} " +
                        "image=${result.imageWidth}x${result.imageHeight} message=$message")
                }

                val retryMessageVisible =
                    receivedAt < captureMessageUntil

                val latestFrameRejected =
                    result.error ||
                            result.handCount != 1 ||
                            placement != HandPlacementStatus.INSIDE ||
                            handQuality != HandCaptureStatus.PASSED_HAND_CHECKS ||
                            result.handPoses.singleOrNull() != HandPose.OPEN

// ผลล่าสุดที่ไม่ผ่านต้องแสดงทันที ไม่รอข้อความก่อนหน้าหมดเวลา
                if (!captureBusy || focusPending) {
                    val readableMessage =
                        if (latestFrameRejected) message
                        else "${result.handSides.singleOrNull()?.message ?: "ฝ่ามือ"}: กางนิ้วทั้งห้าและค้างนิ่ง"

                    val obsoleteMissing = result.handCount == 1 && guidancePresenter.currentText?.let {
                        it.contains("ไม่พบมือ") || it.contains("ยก") || it.contains("รอผลตรวจ")
                    } == true
                    showGuidance(readableMessage, paced = !obsoleteMissing)
                }

                Log.i(
                    "HandGuideTiming",
                    "ageMs=$resultDelayMs " +
                            "count=${result.handCount} " +
                            "placement=$placement " +
                            "handStatus=$handQuality " +
                            "thumbOnLeft=$guideThumbOnLeft " +
                            "retryMessageVisible=$retryMessageVisible"
                )

                if (!result.error && result.handCount == 0) {
                    autoCaptureArmed = true
                }

                val readyToStart =
                    autoCaptureArmed &&
                            !retryMessageVisible &&
                            !cameraFailed &&
                            placement == HandPlacementStatus.INSIDE &&
                            result.handPoses.singleOrNull() == HandPose.OPEN &&
                            handQuality ==
                            HandCaptureStatus.PASSED_HAND_CHECKS

                // Start AF from the current fresh OPEN hand instead of waiting
                // through the same hold twice. Post-AF fresh-frame stability is
                // still mandatory, and the actual photo passes all checks itself.
                val action = captureAction
                if (readyToStart && action != null) {
                    autoCaptureArmed = false
                    resetHandHold()

                    Log.i(
                        "HandAutoCapture",
                        "มือกางผ่านเงื่อนไข เริ่มโฟกัสและรอเฟรมใหม่ก่อนรับภาพ"
                    )

                    action.invoke()
                }
            }
        }

        setLiveAnalysisEnabled = { enabled ->
            analyzer.setLiveAnalysisEnabled(enabled)
        }

        analyzer.setLiveAnalysisEnabled(
            lifecycleOwner.lifecycle.currentState
                .isAtLeast(Lifecycle.State.RESUMED)
        )

        captureAction = capture@{
            if (snapInFlight) {
                pendingCaptureAfterSnap = true
                return@capture
            }

            if (
                disposed ||
                cameraFailed ||
                captureBusy || captureFailureReason != null ||
                !lifecycleOwner.lifecycle.currentState
                    .isAtLeast(Lifecycle.State.RESUMED)
            ) {
                return@capture
            }

            val cam2 = camera2 ?: return@capture
            val candidate = latestEligibleFrame

            val candidateAge = candidate?.let {
                SystemClock.elapsedRealtime() -
                        it.analysisStartedAtMs
            }

            if (
                candidate == null ||
                candidateAge == null ||
                candidateAge !in 0L..maxResultDelayMs
            ) {
                resetHandHold()
                autoCaptureArmed = true
                pendingCaptureAfterSnap = false
                latestEligibleFrame = null

                Log.i(
                    "HandAutoCapture",
                    "ผลเริ่มถ่ายหมดอายุ " +
                            "รอผลใหม่และเปิดนับค้างอีกครั้ง"
                )

                showGuidance(
                    "กรุณาจัดมือให้พร้อม แล้วรอผลตรวจใหม่"
                )

                return@capture
            }

            if (HandCaptureRules.assessForCaptureStart(candidate) != HandCaptureStatus.PASSED_HAND_CHECKS) {
                latestEligibleFrame = null
                resetHandHold()
                return@capture
            }
            captureThumbOnLeft = guideThumbOnLeft

            Log.i(
                "HandGuideDirection",
                "ล็อกทิศกรอบ request=${focusGeneration + 1L} " +
                        "thumbOnLeft=$captureThumbOnLeft"
            )

            captureCancelled = false
            captureBusy = true
            captureStage = HandCaptureStage.PREPARING
            captureObtained = false
            holdActive = true
            holdProgress = 0f
            captureMessageUntil = 0L
            // Keep the serial live worker running throughout AF; disable only at the shutter.
            focusPermission.begin(candidate.analysisStartedAtMs)
            focusReady = false

            val generation = ++focusGeneration
            // Queued on the same worker, before the still callback can submit verification.
            // Match the exact candidate sample; never substitute a newer preview.
            core.captureDiagnostics?.let { diagnostic ->
                worker.execute { diagnostic.beginRequest(generation, candidate.analysisStartedAtMs, lensFacing) }
            }

            Log.i(
                "HandScanSession",
                "เริ่มคำขอ=$generation, " +
                        "อายุผลที่ใช้เริ่ม=$candidateAge ms"
            )

            focusPending = true

            fun isCurrent(): Boolean {
                return !disposed &&
                        !cameraFailed &&
                        !captureCancelled &&
                        generation == focusGeneration &&
                        lifecycleOwner.lifecycle.currentState
                            .isAtLeast(Lifecycle.State.RESUMED)
            }

            fun clearFocusTimeout() {
                focusTimeout?.let {
                    mainHandler.removeCallbacks(it)
                }
                focusTimeout = null
            }

            fun takeVerifiedPicture() {
                if (!isCurrent() || !focusPending || !focusReady) return
                val now = SystemClock.elapsedRealtime()
                if (focusPermission.expire(now)) {
                    hideExpiredHandHold()
                    pendingCaptureAfterSnap = false
                }
                val latest = latestEligibleFrame
                val latestAt = latest?.analysisStartedAtMs ?: 0L
                if (!focusPermission.canCapture(latestAt, now)) return
                // Recheck the fresh post-focus frame at the shutter, including manual capture.
                if (latest == null || HandCaptureRules.assessForCaptureStart(latest) !=
                    HandCaptureStatus.PASSED_HAND_CHECKS) {
                    focusPermission.reset()
                    latestEligibleFrame = null
                    cancelFocusedCapture?.invoke()
                    return
                }
                if (snapInFlight) { pendingCaptureAfterSnap = true; return }
                // Bind to the exact fresh observation authorizing THIS shutter, not the
                // initial AF candidate or a later preview result.
                captureExpectedSide = latest.handSides.single()
                Log.i("HandCapturePair", "request=$generation stage=shutter expectedSide=$captureExpectedSide imageAtMs=$latestAt")
                core.captureDiagnostics?.let { diagnostics ->
                    worker.execute { diagnostics.pairShutterPreview(generation,latestAt) }
                }

                focusPending = false
                focusReady = false
                focusedCaptureAction = null
                latestEligibleFrame = null
                setLiveAnalysisEnabled?.invoke(false)
                clearFocusTimeout()

                // 2026-11-30: Keep both asynchronous results and their handoff on the main thread.
                var tiltDone = false
                var tiltRejected = false
                var pendingJpeg: (() -> Unit)? = null

                var photoEv = 0f
                fun shoot() {
                    shutterAtMs = SystemClock.elapsedRealtime()
                    resultLogged = false
                    countStep = 2
                    processingScreenDue = false
                    Log.i("HandCount", "event=shutter holdMs=$holdMs")
                    countThree = Runnable {
                        if (isCurrent() && captureBusy && !processingScreenDue) {
                            countStep = 3
                            showGuidance(handCountMessage(3), paced = false)
                        }
                    }.also { mainHandler.postDelayed(it, 1000L) }
                    processingDue = Runnable {
                        if (isCurrent() && captureBusy) {
                            processingScreenDue = true
                            showGuidance(handCaptureStageMessage(captureStage), paced = false)
                            Log.i("HandCount", "event=processing_screen sinceShutterMs=${SystemClock.elapsedRealtime() - shutterAtMs}")
                        }
                    }.also { mainHandler.postDelayed(it, 2500L) } // 2026-12-03: 2.5 s; Tecno hand checks end at 1.8-2.1 s
                    // 2026-12-01: TEST BUILDS ONLY mark the hand shutter time for capture sidecars.
                    if (com.example.facehandscanner.BuildConfig.DEBUG) DebugCaptureRecorder.markStart("hand", if (lensFacing == LensFacing.FRONT) "front" else "back")
                    // C7: Camera2 still (metered on the palm in the focus step), checked by the same analyzer.
                    stillCaptureInProgress.set(true)
                    debugHands = emptyList()
                    captureStage = HandCaptureStage.CAPTURING
                    holdProgress = 1f
                    showGuidance(handCountMessage(2), paced = false)
                    val captureStartedAt = SystemClock.elapsedRealtime()
                    Log.i("HandStillCapture", "เริ่มถ่ายภาพจริง (Camera2)")
                    cam2.takePhoto(null, photoEv) { bytes, w, h, ts, reason ->
                        mainExecutor.execute {
                            if (bytes == null) {
                                stillCaptureInProgress.set(false)
                                if (isCurrent()) {
                                    Log.e("HandStillCapture", "ถ่ายภาพไม่สำเร็จ (Camera2) request=$generation reason=$reason")
                                    finishCapture("ถ่ายภาพไม่สำเร็จ กรุณาถ่ายใหม่")
                                }
                                return@execute
                            }
                            if (!isCurrent()) { bytes.fill(0); Log.i("HandScanSession", "ทิ้งภาพถ่ายรอบเก่า: request=$generation"); return@execute }
                            // 2026-11-30: Capture the rotation once for both the copy and analyzer.
                            val rotation = cam2.photoRotation
                            // 2026-11-30: Copy before the analyzer wipes the camera JPEG buffer.
                            if (com.example.facehandscanner.BuildConfig.DEBUG) {
                                debugStill = Triple(
                                    bytes.copyOf(),
                                    rotation,
                                    if (lensFacing == LensFacing.FRONT) "front" else "back"
                                )
                            }
                            Log.i("HandStillCapture", "กล้องส่งภาพแล้ว request=$generation size=${w}x$h, ใช้เวลา=${SystemClock.elapsedRealtime() - captureStartedAt} ms")
                            // 2026-11-30: TEST BUILDS ONLY correlate recent live motion with the still exposure.
                            if (com.example.facehandscanner.BuildConfig.DEBUG) runCatching {
                                val samples = debugHandSamples.toList().takeLast(3)
                                val fields = StringBuilder("event=shot_motion request=$generation stillSensorNs=$ts lens=${if (lensFacing == LensFacing.FRONT) "front" else "back"} samples=${samples.size}")
                                samples.forEachIndexed { i, sample ->
                                    val age = if (sample.sensorNs == 0L) "na" else String.format(Locale.US, "%.4f", (ts - sample.sensorNs) / 1_000_000.0)
                                    fields.append(" f${i}AgeMs=$age")
                                    if (i >= 1) {
                                        val previous = samples[i - 1]
                                        val dt = sample.analysisAtMs - previous.analysisAtMs
                                        val averageWidth = (sample.palmWidthPx + previous.palmWidthPx) / 2f
                                        val maxMovePalm = sample.points.indices.maxOf { pointIndex ->
                                            hypot((sample.points[pointIndex].first - previous.points[pointIndex].first).toDouble(),
                                                (sample.points[pointIndex].second - previous.points[pointIndex].second).toDouble()).toFloat()
                                        } / averageWidth
                                        val speed = maxMovePalm / dt.coerceAtLeast(1L) * 100.0
                                        val widthChange = abs(sample.palmWidthPx - previous.palmWidthPx) / averageWidth
                                        fields.append(" f${i}DtMs=$dt")
                                        fields.append(" f${i}MaxMovePalm=${String.format(Locale.US, "%.4f", maxMovePalm)}")
                                        fields.append(" f${i}SpeedPalmPer100ms=${String.format(Locale.US, "%.4f", speed)}")
                                        fields.append(" f${i}WidthChange=${String.format(Locale.US, "%.4f", widthChange)}")
                                    }
                                }
                                Log.i("HandShotMotion", fields.toString())
                                debugHandSamples.clear()
                            }
                            fun proceed() {
                                if (!isCurrent()) { bytes.fill(0); return }
                                captureObtained = true
                                captureStage = HandCaptureStage.VERIFYING
                                showCountOrStage(captureStage)
                                try {
                                    worker.execute {
                                        analyzer.analyzeCapturedJpeg(bytes, rotation, ts, generation, lensFacing,
                                            mirrorPreview = lensFacing == LensFacing.FRONT)
                                    }
                                } catch (error: Exception) {
                                    bytes.fill(0)
                                    Log.e("HandStillCapture", "ส่งภาพให้ตัวตรวจไม่สำเร็จ (Camera2)", error)
                                    if (isCurrent()) finishCapture("เริ่มตรวจภาพไม่สำเร็จ กรุณาลองใหม่")
                                }
                            }
                            if (tiltDone && tiltRejected) {
                                bytes.fill(0)
                                stillCaptureInProgress.set(false)
                                finishCapture(HandCaptureStatus.PALM_TILTED.message, notifyFailure = false)
                            } else if (tiltDone) {
                                proceed()
                            } else {
                                pendingJpeg = {
                                    if (!isCurrent()) { bytes.fill(0) }
                                    else if (tiltRejected) {
                                        bytes.fill(0)
                                        stillCaptureInProgress.set(false)
                                        finishCapture(HandCaptureStatus.PALM_TILTED.message, notifyFailure = false)
                                    } else proceed()
                                }
                            }
                        }
                    }
                }

                // 2026-11-26 (user approved): the live angle comes from the VIDEO-mode guide detector on a small image and
                // read 2-9 degrees lower than the photo check (IMAGE mode, 960 px) on the SAME preview image
                // (build/angle-study2-20261126). Right before the shutter, the latest preview is measured by the photo
                // check itself; over the limit -> no photo, ask to turn the palm. No angle found -> shoot, the photo
                // check decides as before. The 30 degree limit is unchanged.
                val preShot = runCatching { camera2ViewSnapshot(textureView) }.getOrNull()
                if (preShot == null) { tiltDone = true; tiltRejected = false; shoot(); return }
                // 2026-12-23 (user approved): a very bright palm on the front camera is photographed one stop darker.
                runCatching {
                    val points = latest.handPoints.singleOrNull()?.takeIf {
                        latest.viewSpace && latest.imageWidth == preShot.width && latest.imageHeight == preShot.height
                    }
                    val reading = HandBacklightRules.measure(preShot, points)
                    photoEv = HandPhotoExposure.photoEv(lensFacing == LensFacing.FRONT, reading)
                    Log.i("HandPhotoExposure", "event=decide ev=$photoEv palmMedian=${reading?.palmMedian} region=${reading?.region}")
                }.onFailure { Log.w("HandPhotoExposure", "event=failed", it) }
                val preCheckStartedAt = SystemClock.elapsedRealtime()
                try {
                    worker.execute {
                        val tilt = try {
                            runCatching { analyzer.verifyForCapture(bitmap = preShot).frame.palmTiltDegrees.singleOrNull() }.getOrNull()
                        } finally {
                            if (!preShot.isRecycled) preShot.recycle()
                        }
                        mainExecutor.execute {
                            if (!isCurrent()) return@execute
                            Log.i("HandPalmAngle", "event=pre_shutter_check request=$generation tilt=$tilt " +
                                "max=${HandPalmAngleRules.MAX_TILT_DEGREES} ms=${SystemClock.elapsedRealtime() - preCheckStartedAt} parallel=true")
                            tiltDone = true
                            tiltRejected = tilt != null && !HandPalmAngleRules.ready(tilt)
                            pendingJpeg?.let { applyPending ->
                                pendingJpeg = null
                                applyPending()
                            }
                        }
                    }
                } catch (error: Exception) {
                    if (!preShot.isRecycled) preShot.recycle()
                    Log.w("HandPalmAngle", "event=pre_shutter_check_failed", error)
                    tiltDone = true
                    tiltRejected = false
                }
                // 2026-11-30: Start the still while the submitted tilt check runs.
                shoot()
            }

            focusedCaptureAction = { takeVerifiedPicture() }

            fun startVerification() {
                if (!isCurrent() || !focusPending) return
                focusReady = true
                // A new post-AF frame must independently confirm the capture pose.
                focusPermission.afterFocus(SystemClock.elapsedRealtime())
                resetHandHold()
                latestEligibleFrame = null
                holdActive = true
                holdProgress = 0f
                showGuidance("${candidate.handSides.singleOrNull()?.message ?: "ฝ่ามือ"}: ${handCountMessage(1)}")
                // AF completion previously removed its timeout and left this state
                // waiting indefinitely when fresh frames kept failing angle/pose.
                clearFocusTimeout()
                val postFocusTimeout = Runnable {
                    if (isCurrent() && focusPending) {
                        finishCapture("ปรับท่ามือตามคำแนะนำ แล้วค้างนิ่ง", notifyFailure = false)
                    }
                }
                focusTimeout = postFocusTimeout
                mainHandler.postDelayed(postFocusTimeout, holdMs + 5000L)

            }

            try {
                val hand = debugHands.singleOrNull()

                val palmPoints = hand
                    ?.takeIf { it.size == 21 }
                    ?.let { points ->
                        listOf(
                            points[0],
                            points[5],
                            points[9],
                            points[13],
                            points[17]
                        )
                    }

                val guide = HandGuideGeometry.calculate(
                    surfaceView.width.toFloat(),
                    surfaceView.height.toFloat()
                )

                val targetX = (
                        palmPoints?.map { it.x }
                            ?.average()?.toFloat()
                            ?: ((guide.left + guide.right) * 0.5f)
                        ).coerceIn(
                        0f,
                        maxOf(0f, surfaceView.width - 1f)
                    )

                val targetY = (
                        palmPoints?.map { it.y }
                            ?.average()?.toFloat()
                            ?: ((guide.top + guide.bottom) * 0.5f)
                        ).coerceIn(
                        0f,
                        maxOf(0f, surfaceView.height - 1f)
                    )

                run {
                    // C7: Camera2 focus/metering on the palm centre (view -> upright preview image).
                    val ps = cam2.previewSize
                    val upW = ps?.let { minOf(it.first, it.second) } ?: 0
                    val upH = ps?.let { maxOf(it.first, it.second) } ?: 0
                    val src = com.example.facehandscanner.core.Camera2Rules.mapFromView(targetX, targetY, targetX, targetY,
                        upW, upH, surfaceView.width.toFloat(), surfaceView.height.toFloat(), lensFacing == LensFacing.FRONT)
                    val face = src?.let { floatArrayOf(it[0], it[1], upW.toFloat(), upH.toFloat()) }
                    showGuidance("กำลังเตรียมถ่าย กรุณากางนิ้วและค้างนิ่ง")
                    val focusStartedAt = SystemClock.elapsedRealtime()
                    Log.i("HandFocus", "เริ่มโฟกัสฝ่ามือ (Camera2) x=$targetX, y=$targetY")
                    val timeout = Runnable {
                        if (isCurrent() && focusPending) {
                            focusGeneration++
                            focusPending = false
                            focusTimeout = null
                            cam2.cancelFocus()
                            finishCapture("โฟกัสใช้เวลานาน กรุณาจัดมือแล้วค้างนิ่งอีกครั้ง")
                        }
                    }
                    focusTimeout = timeout
                    mainHandler.postDelayed(timeout, 7000L)
                    cam2.focusAndMeter(face) { outcome ->
                        mainExecutor.execute {
                            if (!isCurrent()) return@execute
                            clearFocusTimeout()
                            Log.i("HandFocus", "จบโฟกัส (Camera2): outcome=$outcome, เวลา=${SystemClock.elapsedRealtime() - focusStartedAt} ms")
                            if (outcome != "completed") Log.w("HandFocus", "ยังยืนยันโฟกัสไม่ได้ จะตรวจคุณภาพจากภาพถ่ายจริง")
                            if (isCurrent()) startVerification()
                        }
                    }
                }
            } catch (error: Exception) {
                focusGeneration++
                focusPending = false
                clearFocusTimeout()

                Log.w(
                    "HandFocus",
                    "เตรียมโฟกัสฝ่ามือไม่สำเร็จ",
                    error
                )

                finishCapture(
                    "เตรียมโฟกัสไม่สำเร็จ กรุณาลองใหม่"
                )
            }
        }

        worker.execute {
            HandRejectionEvidence.maintain(context)
            analyzer.prepare()
        }

        // 2026-11-27: TEST BUILDS ONLY periodic idle memory checkpoint.
        val memoryWatch = object : Runnable {
            override fun run() {
                if (disposed) return
                com.example.facehandscanner.core.DebugMemory.log("hand_idle")
                if (!disposed) mainHandler.postDelayed(this, 5000L)
            }
        }

        val snapPump = object : Runnable {
            override fun run() {
                val pump = this
                if (disposed || cameraFailed) return

                val now = SystemClock.elapsedRealtime()

                val resumed = lifecycleOwner.lifecycle.currentState
                    .isAtLeast(Lifecycle.State.RESUMED)

                val streaming = camera2?.streaming == true

                if (
                    camera2 != null &&
                    resumed &&
                    streaming &&
                    !snapInFlight && captureFailureReason == null &&
                    (!captureBusy || focusPending) &&
                    !stillCaptureInProgress.get() &&
                    now >= nextSnapAtMs
                ) {
                    run {
                        val requestedAt =
                            SystemClock.elapsedRealtime()
                        // 2026-11-30: TEST BUILDS ONLY read the camera-clock time for this TextureView snapshot.
                        if (com.example.facehandscanner.BuildConfig.DEBUG) runCatching {
                            debugLastSnapSensorNs = textureView.surfaceTexture?.timestamp ?: 0L
                        }

                        var pendingBitmap: Bitmap? = null
                        val copyStartedAt = SystemClock.elapsedRealtimeNanos()

                        try {
                            val bitmap = camera2ViewSnapshot(textureView)
                            val snapshotCopyMs = (SystemClock.elapsedRealtimeNanos() - copyStartedAt) / 1_000_000.0
                            pendingBitmap = bitmap

                            if (
                                bitmap != null &&
                                bitmap.width > 1 &&
                                bitmap.height > 1
                            ) {
                                snapInFlight = true
                                val generation = snapGeneration.get()
                                val number = ++snapNumber

                                Log.i(
                                    "HandSnap",
                                    "เก็บภาพพรีวิว รอบ=$number, " +
                                            "ขนาด=${bitmap.width}×${bitmap.height}, " +
                                            "คัดลอก=" +
                                            "${SystemClock.elapsedRealtime() - requestedAt} ms"
                                )

                                fun releaseSnap() {
                                    snapInFlight = false
                                    val finishedAt = SystemClock.elapsedRealtime()
                                    val delay = HandLivePolicy.nextDelayMs(requestedAt, finishedAt)
                                    nextSnapAtMs = finishedAt + delay

                                    if (
                                        !disposed &&
                                        !cameraFailed &&
                                        generation == snapGeneration.get() &&
                                        pendingCaptureAfterSnap &&
                                        lifecycleOwner.lifecycle.currentState
                                            .isAtLeast(
                                                Lifecycle.State.RESUMED
                                            )
                                    ) {
                                        pendingCaptureAfterSnap = false
                                        if (focusPending) focusedCaptureAction?.invoke()
                                        else captureAction?.invoke()
                                    } else {
                                        pendingCaptureAfterSnap = false
                                    }
                                    if (!disposed && !cameraFailed) {
                                        mainHandler.removeCallbacks(pump)
                                        mainHandler.postDelayed(pump, delay)
                                    }
                                }

                                try {
                                    val submittedAt =
                                        SystemClock.elapsedRealtime()

                                    val submittedAtNanos = SystemClock.elapsedRealtimeNanos()
                                    worker.execute {
                                        val workerStartedAtNanos = SystemClock.elapsedRealtimeNanos()
                                        val workerStartedAt =
                                            SystemClock.elapsedRealtime()

                                        try {
                                            if (
                                                generation !=
                                                snapGeneration.get()
                                            ) {
                                                if (!bitmap.isRecycled) {
                                                    bitmap.recycle()
                                                }
                                            } else {
                                                if (!firstFrameLogged) {
                                                    firstFrameLogged = true

                                                    logStartup(
                                                        "เก็บภาพพรีวิวใบแรก " +
                                                                "เริ่มส่งให้ตัวตรวจ"
                                                    )
                                                }

                                                analyzer.analyzePreviewSnap(
                                                    bitmap = bitmap,
                                                    mirrored =
                                                        lensFacing ==
                                                                LensFacing.FRONT,
                                                    requestedAtMs = requestedAt,
                                                    lensFacing = lensFacing,
                                                    snapshotCopyMs = snapshotCopyMs,
                                                    queueMs = (workerStartedAtNanos - submittedAtNanos) / 1_000_000.0,
                                                    sample = number
                                                )
                                            }
                                        } finally {
                                            val workerFinishedAt =
                                                SystemClock.elapsedRealtime()

                                            mainHandler.post {
                                                Log.i(
                                                    "HandGuideTiming",
                                                    "snap=$number " +
                                                            "queueMs=" +
                                                            "${workerStartedAt - submittedAt} " +
                                                            "workerMs=" +
                                                            "${workerFinishedAt - workerStartedAt} " +
                                                            "mainWaitMs=" +
                                                            "${SystemClock.elapsedRealtime() - workerFinishedAt} " +
                                                            "totalMs=" +
                                                            "${SystemClock.elapsedRealtime() - requestedAt} " +
                                                            "stale=" +
                                                            "${generation != snapGeneration.get()}"
                                                )

                                                releaseSnap()
                                            }
                                        }
                                    }

                                    pendingBitmap = null
                                } catch (error: Exception) {
                                    Log.e(
                                        "HandSnap",
                                        "ส่งภาพพรีวิวไปตรวจไม่สำเร็จ",
                                        error
                                    )

                                    releaseSnap()
                                }
                            } else {
                                nextSnapAtMs = now + 500L
                            }
                        } catch (error: Exception) {
                            Log.w(
                                "HandSnap",
                                "เก็บภาพพรีวิวไม่สำเร็จ",
                                error
                            )

                            nextSnapAtMs =
                                SystemClock.elapsedRealtime() + 500L
                        } finally {
                            pendingBitmap?.let {
                                if (!it.isRecycled) it.recycle()
                            }
                        }
                    }
                }

                if (!snapInFlight) {
                    mainHandler.removeCallbacks(this)
                    mainHandler.postDelayed(this, maxOf(100L, nextSnapAtMs - SystemClock.elapsedRealtime()))
                }
            }
        }

        mainHandler.post(snapPump)
        if (com.example.facehandscanner.BuildConfig.DEBUG) mainHandler.postDelayed(memoryWatch, 5000L)

        fun reportCameraError(error: Exception, text: String = CameraIssueRules.OPEN_FAILED_TEXT) {
            if (!disposed && !cameraFailed) {
                cameraFailed = true
                mainHandler.removeCallbacks(resultWatchdog)
                mainHandler.removeCallbacks(snapPump)
                snapGeneration.incrementAndGet()
                pendingCaptureAfterSnap = false
                resetDirectionVotes()

                analyzer.stop()

                latestBusy.value(false)
            captureAction = null
                captureBusy = false
                captureObtained = false
                holdProgress = 0f
                holdActive = false
                captureStage = HandCaptureStage.IDLE
                clearCount()

                Log.e(
                    "HandCameraPreview",
                    "เปิดกล้องตรวจมือไม่สำเร็จ",
                    error
                )

                showGuidance(text, paced = false)

                latestOnCameraInfo.value(
                    "อ่านความละเอียดไม่ได้"
                )
            }
        }

        fun describeSize(size: Size?): String {
            if (size == null) return "ยังอ่านค่าไม่ได้"

            val ratio = Rational(size.width, size.height)

            return "${size.width} × ${size.height} " +
                    "(${ratio.numerator}:${ratio.denominator})"
        }

        val isFront = lensFacing == LensFacing.FRONT
        val fixedFps = Range(30, 30)
        val supportsFixed30 = isFront && runCatching {
            val manager = checkNotNull(context.getSystemService(CameraManager::class.java))
            val frontCameras = manager.cameraIdList.map(manager::getCameraCharacteristics)
                .filter { it.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT }
            frontCameras.isNotEmpty() && frontCameras.all {
                it.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)?.contains(fixedFps) == true
            }
        }.getOrDefault(false)
        val openAttempt = HandCameraOpenAttempt(HandExposurePolicy.select(
            isFront, supportsFixed30,
            com.example.facehandscanner.BuildConfig.DEBUG && settings.forceNormalHandExposure
        ))
        var detachOpenObservers: (() -> Unit)? = null

        // C6: Camera2 path. Same open attempt rules (FIXED_30 then NORMAL), ready on the first preview frame.
        fun openCamera2(generation: Int, onOpenFailure: (Exception) -> Unit) {
            val old = camera2
            if (old != null) { old.stopWaiting(); old.close() }
            lateinit var openDevice: () -> Unit
            val cam = Camera2FaceCamera(context.applicationContext,
                { text -> Log.i("HandCameraPreview", "event=camera2_status text=$text") },
                { frame -> frame.close() },
                onIssue = { issue -> mainExecutor.execute {
                    if (disposed || !openAttempt.isCurrent(generation)) return@execute
                    if (openAttempt.isOpening) {
                        if (issue is CameraIssue.Failed) onOpenFailure(HandCameraStateError(issue.code ?: -1, null))
                        else if (issue is CameraIssue.Waiting) showGuidance(issue.text, paced = false)
                        return@execute
                    }
                    cameraWaiting = issue is CameraIssue.Waiting
                    when (issue) {
                        is CameraIssue.Failed -> { openAttempt.cancel(); reportCameraError(HandCameraStateError(issue.code ?: -1, null), issue.text) }
                        is CameraIssue.Waiting -> if (!captureBusy) showGuidance(issue.text, paced = false)
                        CameraIssue.Recovered -> { Log.i("HandCameraPreview", "camera recovered camera2=true"); setRearTorchAutomatically(true) }
                    }
                } },
                onReopen = { mainExecutor.execute { openDevice() } },
                onFallback = { reason -> mainExecutor.execute {
                    if (disposed || !openAttempt.isCurrent(generation)) return@execute
                    if (openAttempt.isOpening) {
                        // First retry without the fixed 30 fps profile; after that the open has failed.
                        onOpenFailure(IllegalStateException("Camera2 setup failed: $reason"))
                    } else {
                        // C10-2: no CameraX to fall back to; show the camera error.
                        Log.w("HandCameraPreview", "event=camera2_setup_failed reason=$reason")
                        openAttempt.cancel()
                        reportCameraError(IllegalStateException("Camera2 setup failed: $reason"))
                    }
                } },
                withAnalysis = false,
                previewMaxLong = settings.resolution.widthPixels)
            if (openAttempt.profile == HandExposureProfile.FIXED_30) cam.fixedFps = fixedFps
            camera2 = cam
            torchCamera2 = cam
            torchOn = false; torchPending = false
            val readyWatch = object : Runnable {
                override fun run() {
                    if (disposed || camera2 !== cam || !openAttempt.isCurrent(generation)) return
                    if (cam.streaming) {
                        if (openAttempt.isOpening) {
                            openAttempt.markReady(hasCurrentFrame = true, streaming = true)
                            logStartup("Camera2 เปิดกล้องแล้ว (ภาพแรก)")
                            // 2026-11-27: TEST BUILDS ONLY checkpoint at the first hand camera frame.
                            com.example.facehandscanner.core.DebugMemory.log("hand_camera_first_frame")
                            val info = "ภาพสดจริง: " + describeSize(cam.previewSize?.let { Size(it.first, it.second) }) +
                                "\nตัวถ่ายจริง: " + describeSize(cam.stillSize?.let { Size(it.first, it.second) })
                            latestOnCameraInfo.value(info)
                            Log.i("CameraResolution", "$info savedMin=${CaptureSizePolicy.MIN_SAVED_SHORT_SIDE} camera2=true")
                        }
                        setRearTorchAutomatically(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
                    } else mainHandler.postDelayed(this, 100L)
                }
            }
            openDevice = {
                val texture = textureView.surfaceTexture
                if (!disposed && !cameraFailed && camera2 === cam && texture != null &&
                    lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    val rotation = camera2DisplayRotation(context)
                    cam.open(texture, rotation, lensFacing == LensFacing.FRONT) { size ->
                        textureView.post { camera2ApplyTransform(textureView, size, rotation) } }
                    mainHandler.removeCallbacks(readyWatch); mainHandler.postDelayed(readyWatch, 100L)
                }
            }
            textureView.surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(st: android.graphics.SurfaceTexture, w: Int, h: Int) = openDevice()
                override fun onSurfaceTextureSizeChanged(st: android.graphics.SurfaceTexture, w: Int, h: Int) =
                    camera2ApplyTransform(textureView, cam.previewSize, camera2DisplayRotation(context))
                override fun onSurfaceTextureDestroyed(st: android.graphics.SurfaceTexture): Boolean { cam.close(); return true }
                override fun onSurfaceTextureUpdated(st: android.graphics.SurfaceTexture) {}
            }
            camera2Observer?.let { lifecycleOwner.lifecycle.removeObserver(it) }
            val obs = LifecycleEventObserver { _, e ->
                if (e == Lifecycle.Event.ON_PAUSE) cam.close() else if (e == Lifecycle.Event.ON_RESUME) openDevice()
            }
            camera2Observer = obs; lifecycleOwner.lifecycle.addObserver(obs)
            // C8, TEST BUILDS ONLY: the same adb triggers as the face screen, to exercise camera problems here.
            if (com.example.facehandscanner.BuildConfig.DEBUG && camera2DebugReceiver == null) {
                val receiver = object : android.content.BroadcastReceiver() {
                    override fun onReceive(c: android.content.Context?, intent: android.content.Intent?) {
                        val current = camera2 ?: return
                        when (intent?.action) {
                            "com.example.facehandscanner.DEBUG_CAMERA2_GRAB" -> grabCameraForTest(context.applicationContext, current.cameraId)
                            "com.example.facehandscanner.DEBUG_CAMERA2_STOP_FRAMES" -> current.debugStopFrames()
                            "com.example.facehandscanner.DEBUG_CAMERA2_SETUP_FAIL" -> current.debugSimulateSetupFailure()
                        }
                        Log.i("HandCameraPreview", "event=camera2_debug_trigger action=${intent?.action}")
                    }
                }
                val filter = android.content.IntentFilter().apply {
                    addAction("com.example.facehandscanner.DEBUG_CAMERA2_GRAB"); addAction("com.example.facehandscanner.DEBUG_CAMERA2_STOP_FRAMES")
                    addAction("com.example.facehandscanner.DEBUG_CAMERA2_SETUP_FAIL")
                }
                ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
                camera2DebugReceiver = receiver
            }
            logStartup("ส่งคำขอเปิดกล้องผ่าน Camera2 profile=${openAttempt.profile}")
            if (textureView.isAvailable) openDevice()
        }

        fun openCamera() {
            val generation = openAttempt.generation
            if (!disposed && openAttempt.isCurrent(generation)) {
                fun onOpenFailure(error: Exception) {
                    if (disposed || !openAttempt.isCurrent(generation)) return
                    detachOpenObservers?.invoke()
                    detachOpenObservers = null
                    if (openAttempt.onOpenFailure()) {
                        camera2?.let { it.stopWaiting(); it.close() }; camera2 = null
                        Log.w("HandExposure", "fallback=FIXED_30_to_NORMAL", error)
                        val retryGeneration = openAttempt.generation
                        mainHandler.post {
                            if (!disposed && openAttempt.isCurrent(retryGeneration)) openCamera()
                        }
                    } else {
                        openAttempt.cancel()
                        reportCameraError(error,
                            (error as? HandCameraStateError)?.let { CameraIssueRules.stateText(it.code) }
                                ?: CameraIssueRules.openFailureText(error))
                    }
                }
                openCamera2(generation, ::onOpenFailure)
            }
        }

        openCamera()

        // 2026-11-18 stall watch: Camera2FaceCamera watches its own frames (C8); the CameraX one was removed at C10-2.

        onDispose {
            // 2026-11-30: TEST BUILDS ONLY unregister the same gravity listener at screen teardown.
            if (com.example.facehandscanner.BuildConfig.DEBUG) runCatching {
                debugGravityRegistration?.let { (manager, listener) -> manager.unregisterListener(listener) }
            }
            // 2026-11-30: TEST BUILDS ONLY discard live motion samples when the preview is disposed.
            if (com.example.facehandscanner.BuildConfig.DEBUG) runCatching { debugHandSamples.clear() }
            // 2026-11-30: TEST BUILDS ONLY discard any still left at teardown.
            debugStill = null
            // 2026-11-27: TEST BUILDS ONLY checkpoint at hand screen teardown boundaries.
            com.example.facehandscanner.core.DebugMemory.log("hand_screen_dispose_start")
            torchRequestId++
            clearPendingGuidance()
            clearCount()
            disposed = true
            openAttempt.cancel()
            detachOpenObservers?.invoke()
            detachOpenObservers = null
            retryHandCapture = null
            snapGeneration.incrementAndGet()
            pendingCaptureAfterSnap = false
            mainHandler.removeCallbacks(snapPump)
            mainHandler.removeCallbacks(memoryWatch)
            resetDirectionVotes()

            setLiveAnalysisEnabled?.invoke(false)
            setLiveAnalysisEnabled = null
            latestEligibleFrame = null
            stillCaptureInProgress.set(true)
            focusGeneration++
            focusPending = false
            focusReady = false
            focusPermission.reset()
            focusedCaptureAction = null

            focusTimeout?.let {
                mainHandler.removeCallbacks(it)
            }
            focusTimeout = null

            torchCamera2 = null
            torchOn = false
            torchPending = false
            camera2Observer?.let { lifecycleOwner.lifecycle.removeObserver(it) }
            camera2DebugReceiver?.let { runCatching { context.unregisterReceiver(it) } }
            textureView.surfaceTextureListener = null
            camera2?.let { it.stopWaiting(); it.close() }
            camera2 = null

            captureAction = null
            captureBusy = false
            captureObtained = false
            holdProgress = 0f
            holdActive = false
            captureStage = HandCaptureStage.IDLE
            clearCount()

            lifecycleOwner.lifecycle.removeObserver(
                lifecycleObserver
            )

            mainHandler.removeCallbacks(resultWatchdog)

            analyzer.stop()
            analyzer.close()
            faceInPhotoGuard.close()

            Log.i(
                "HandCameraPreview",
                "หยุดกล้องตรวจมือ"
            )
            com.example.facehandscanner.core.DebugMemory.log("hand_screen_dispose_end")
        }
    }
}

private fun detectThumbOnLeft(
    mappedHands: List<List<PointF>>?
): Boolean? {
    val points =
        mappedHands?.singleOrNull() ?: return null

    if (
        points.size != 21 ||
        points.any {
            !it.x.isFinite() || !it.y.isFinite()
        }
    ) {
        return null
    }

    val palmWidth = hypot(
        points[17].x.toDouble() - points[5].x.toDouble(),
        points[17].y.toDouble() - points[5].y.toDouble()
    )

    if (!palmWidth.isFinite() || palmWidth <= 0.0) {
        return null
    }

    val horizontalDifference =
        points[2].x.toDouble() - points[17].x.toDouble()

    if (abs(horizontalDifference) < palmWidth * 0.25) {
        return null
    }

    return horizontalDifference < 0.0
}

/** CameraState error seen while the hand camera opens; keeps the code for the user message. */
private class HandCameraStateError(val code: Int, cause: Throwable?) :
    IllegalStateException("CameraX opening error $code", cause)

/**
 * 2026-11-26 (user approved): TextureView.getBitmap() reads the camera buffer stretched to the view and leaves out the
 * setTransform() centre crop that the screen shows (AOSP Readback draws the layer without its transform). On the
 * Tecno the hand then looked ~0.77x shorter than on CameraX (live median 0.52 vs 0.64, build/hand-live-c9prep-20261126),
 * so "hand too small" and "move back" kept switching. Drawing the copy with the view's own transform gives the image
 * the user sees, the same as PreviewView.getBitmap() on CameraX.
 */
internal fun camera2ViewSnapshot(view: android.view.TextureView): Bitmap? {
    val raw = view.bitmap ?: return null
    val transform = view.getTransform(null)
    if (transform.isIdentity) return raw
    return try {
        val shown = Bitmap.createBitmap(raw.width, raw.height, Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(shown).drawBitmap(raw, transform, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
        shown
    } finally {
        raw.recycle()
    }
}

/** TEST BUILDS ONLY: throttled log of the live hand decision (2026-11-26 diagnosis). */
private object HandGuideDiag {
    private var lastAt = 0L
    private var last = ""
    fun log(now: Long, line: String) {
        if (line == last && now - lastAt < 1000L) return
        last = line; lastAt = now
        Log.i("HandGuideDiag", line)
    }
}
