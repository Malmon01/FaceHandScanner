package com.example.facehandscanner.camera

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.graphics.ImageFormat
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.util.Rational
import android.view.Surface
import android.view.TextureView
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.facehandscanner.core.Camera2Rules
import com.example.facehandscanner.core.CameraCandidate
import com.example.facehandscanner.core.CameraChoiceRules
import com.example.facehandscanner.BuildConfig
import java.io.File

private const val TAG = "Camera2Test"

/**
 * 2026-11-25 step C5-1 (CameraX -> Camera2, user approved): the Camera2 face camera, moved out of the test screen
 * unchanged so the real face screen can use it (C5-3). Front camera preview (TextureView), analysis frames
 * (ImageReader YUV, latest frame kept, E1), still JPEG with face metering (C3), camera issues with reopen (C4-1),
 * stall watch (C4-2). Log tag stays "Camera2Test" so the existing test scripts keep working.
 */
internal class Camera2FaceCamera(private val context: Context, private val onStatus: (String) -> Unit,
                                    private val onFrame: (com.example.facehandscanner.core.CameraFrame) -> Unit,
                                    private val onIssue: (com.example.facehandscanner.core.CameraIssue) -> Unit = {},
                                    private val onReopen: () -> Unit = {},
                                    private val onFallback: (String) -> Unit = {},
                                    // 2026-11-25 C6 (user approved): the hand screen has no analysis stream (it copies
                                    // the preview) and its own preview size; the face screen keeps the defaults.
                                    private val withAnalysis: Boolean = true,
                                    private val previewMaxLong: Int = 1280) {
    /** C6: AE target fps range for preview and photo (hand FIXED_30 profile); ignored if the camera does not list it. */
    var fixedFps: android.util.Range<Int>? = null
    private var appliedFps: android.util.Range<Int>? = null
    private var originalPreviewFps: android.util.Range<Int>? = null
    private var photoFps: android.util.Range<Int>? = null
    private var availablePhotoFpsRanges: List<Pair<Int, Int>> = emptyList()
    private var facePhotoFpsDefaultLogged = false
    var hasFlash = false; private set
    @Volatile var torchOn = false; private set
    /** C6: true once the current session delivered a preview frame (the hand screen's "ready" signal). */
    @Volatile var streaming = false; private set
    // 2026-11-25 C4-1 (user approved): camera problems give the face screen's own states and texts
    // (Camera2IssueRules); a taken camera is reopened when it is available again, a fatal device error once.
    @Volatile private var lastIssue: com.example.facehandscanner.core.CameraIssue? = null
    private var deviceRetryUsed = false
    private var previewStartedAt = 0L
    private var lastReopenAt = 0L
    private val mainHandler = Handler(android.os.Looper.getMainLooper())
    private var availability: CameraManager.AvailabilityCallback? = null
    // 2026-11-25 C4-2 (user approved, option A): the face screen's stall rule (CameraFrameClock, 3 s / first frame 6 s),
    // checked every 0.5 s on the main thread; not while a photo is taken or checked, or while a camera issue is open.
    // A stall reopens the camera once ("reconnecting"); a second stall before 5 s of good preview stops.
    private val frameClock = com.example.facehandscanner.core.CameraFrameClock()
    @Volatile private var watchActive = false
    @Volatile private var opening = false
    @Volatile private var closeCount = 0   // a close() while opening makes the late onOpened close that camera
    private val stallWatch = object : Runnable {
        override fun run() {
            if (!watchActive) return
            val now = SystemClock.elapsedRealtime()
            if (photoState != PhotoState.IDLE || analysisPaused || lastIssue != null) frameClock.stop()
            else if (!frameClock.watching) frameClock.start(now)
            else if (frameClock.stalled(now)) {
                frameClock.stop()
                val decision = com.example.facehandscanner.core.Camera2IssueRules.stalled(deviceRetryUsed)
                Log.w(TAG, "event=camera_stalled gapLimitMs=${com.example.facehandscanner.core.CameraStallRules.FRAME_GAP_MS} retryUsed=$deviceRetryUsed")
                val h = handler
                if (h == null || !h.post { handleIssue(decision, "stalled") }) handleIssue(decision, "stalled")
                return
            }
            mainHandler.postDelayed(this, 500L)
        }
    }

    /** TEST BUILDS ONLY: acts as if the capture session could not be set up on this phone (C5-4 fallback test). */
    fun debugSimulateSetupFailure() {
        handler?.post { handleIssue(com.example.facehandscanner.core.Camera2IssueRules.configureFailed(), "debug_simulated_setup_failure") }
    }

    /** TEST BUILDS ONLY: the camera stays open but stops sending preview frames, to exercise the stall watch. */
    fun debugStopFrames() {
        handler?.post { runCatching { session?.stopRepeating() }; Log.i(TAG, "event=debug_frames_stopped") }
    }
    // Step C2b-3 (TEST BUILDS ONLY): YUV frames from an ImageReader go to the face screen's own FaceAnalyzer through
    // the CameraFrame layer; the receiver closes every frame.
    private var reader: android.media.ImageReader? = null
    private var analysisRotation = 270
    // C2b-3 fix: the ImageReader is closed only after the analyser has closed every frame it holds, because closing
    // the reader invalidates its Images while ML Kit may still be reading one.
    private val readerLock = Any()
    private var framesOut = 0
    // Readers closed while a frame was still with the analyser; all closed once no frame is out (a quick reopen can
    // leave more than one waiting).
    private val readersToClose = mutableListOf<android.media.ImageReader>()
    // 2026-11-25 E1 (user approved): like CameraX KEEP_ONLY_LATEST, one frame is with the analyser and the newest
    // arrival waits here; when the analyser releases its frame the waiting one goes at once instead of the next
    // camera frame (idle was 26-33 ms against CameraX 1-4 ms, build/analysis-speed-20261124).
    private var inFlight = false
    private var pending: android.media.Image? = null
    private var stopped = false
    // 2026-11-25 C3-1 (user approved): still photo. One JPEG reader per camera open (maxImages 1); everything about a
    // capture runs on the camera handler thread. The JPEG is copied out and its Image closed at once.
    private var jpegReader: android.media.ImageReader? = null
    var stillSize: Pair<Int, Int>? = null; private set
    var photoRotation = 270; private set
    private var hasAutoFocus = false
    private var precaptureAllowed = false
    @Volatile private var analysisPaused = false
    private var previewBuilder: CaptureRequest.Builder? = null
    private var photoCallback: ((ByteArray?, Int, Int, Long, String) -> Unit)? = null
    @Volatile private var photoState = PhotoState.IDLE
    private var photoId = 0L
    private var precaptureTimeout: Runnable? = null
    private var jpegTimeout: Runnable? = null
    private var photoStartedAt = 0L
    private var triggerFrame = Long.MAX_VALUE
    @Volatile private var lastAeState: Int? = null   // C5-2 log only: what did not settle when metering times out
    @Volatile private var lastAfState: Int? = null   // results before the trigger request are stale for metering
    private enum class PhotoState { IDLE, WAIT_PRECAPTURE, WAIT_NON_PRECAPTURE, WAIT_JPEG }
    private val metering = CameraMeteringLog("camera2")   // 2026-11-25 test builds only, log only
    // 2026-11-25 (user approved): meter on the face before the shot, like CameraX's startFocusAndMetering on the face
    // screen (C3-2: without it Camera2 exposed backlit faces ~1 stop brighter and the backlight rule never fired).
    private var maxAeRegions = 0
    private var aeCompStep: Rational? = null
    private var aeCompRange: android.util.Range<Int>? = null
    private var aeCompUnsupportedLogged = false
    private var aeCompSteps = 0
    private var maxAfRegions = 0
    private var cropW = 0
    private var cropH = 0
    private var defaultAeRegions: Array<android.hardware.camera2.params.MeteringRectangle>? = null
    private var defaultAfRegions: Array<android.hardware.camera2.params.MeteringRectangle>? = null
    private var photoRegion: android.hardware.camera2.params.MeteringRectangle? = null
    private var repeating: CameraCaptureSession.CaptureCallback? = null
    // 2026-11-25 C5-3b (user approved): the face screen's focus step, like CameraX startFocusAndMetering at the face
    // centre (AF + AE, auto-cancel after 5 s). Results: "completed" (AF locked in focus), "unconfirmed" (AF locked
    // not in focus, or no AF and exposure settled), "unsupported" (no metering regions / no face), "unavailable".
    private var focusRegion: android.hardware.camera2.params.MeteringRectangle? = null
    private var focusCallback: ((String) -> Unit)? = null
    private var focusTriggerFrame = Long.MAX_VALUE
    private var focusFrames = 0
    private val focusAutoCancel = Runnable { if (photoState == PhotoState.IDLE) clearFocus("auto_cancel") }
    private val manager = context.getSystemService(CameraManager::class.java)
    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var device: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var surface: Surface? = null
    var previewSize: Pair<Int, Int>? = null; private set
    var cameraId: String? = null; private set
    private var frames = 0
    private var windowStart = 0L
    private var openStarted = 0L

    /** C5-2: which side is open (front preview and face boxes are mirrored, back are not). */
    var facingFront = true; private set

    /** Camera of the asked side by the same rule as the CameraX screens (CameraChoiceRules). */
    fun choose(front: Boolean): String? = try {
        val wanted = if (front) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
        val candidates = manager.cameraIdList.mapNotNull { id ->
            val c = manager.getCameraCharacteristics(id)
            if (c.get(CameraCharacteristics.LENS_FACING) != wanted) return@mapNotNull null
            val largest = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                ?.getOutputSizes(ImageFormat.JPEG)?.maxOfOrNull { it.width.toLong() * it.height } ?: 0L
            val logical = Build.VERSION.SDK_INT >= 28 && c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
                ?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_LOGICAL_MULTI_CAMERA) == true
            CameraCandidate(id, largest, logical, Camera2Rules.hardwareRank(c.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)))
        }
        val chosen = CameraChoiceRules.choose(candidates)
        Log.i(TAG, "event=choose front=$front candidates=${CameraChoiceRules.describe(candidates)} chosen=${chosen?.id}")
        chosen?.id
    } catch (error: Exception) {
        Log.w(TAG, "event=choose_failed", error); null
    }

    @SuppressLint("MissingPermission") // the caller checks CAMERA permission first
    fun open(texture: SurfaceTexture, displayRotation: Int, front: Boolean = true, onSize: (Pair<Int, Int>) -> Unit) {
        // 2026-11-25 C5-3a fix: the face screen can ask twice while the first open is still in progress (surface
        // ready + lifecycle replay); a second open evicted the first and analysis never started. Ignore it.
        if (device != null || opening) { Log.i(TAG, "event=open_ignored already=${if (device != null) "open" else "opening"}"); return }
        opening = true
        facePhotoFpsDefaultLogged = false
        val openedAfterClose = closeCount
        val id = choose(front) ?: run { onStatus(if (front) "ไม่พบกล้องหน้า" else "ไม่พบกล้องหลัง"); return }
        facingFront = front
        cameraId = id
        val c = manager.getCameraCharacteristics(id)
        aeCompStep = c.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP)
        aeCompRange = c.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE)
        if ((aeCompStep == null || aeCompRange == null) && !aeCompUnsupportedLogged) {
            Log.i("FaceAeComp", "event=unsupported")
            aeCompUnsupportedLogged = true
        }
        val sizes = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            ?.getOutputSizes(SurfaceTexture::class.java)?.map { it.width to it.height }.orEmpty()
        val size = Camera2Rules.previewSize(sizes, previewMaxLong) ?: run { onStatus("กล้องไม่มีขนาดพรีวิว"); return }
        previewSize = size; onSize(size)
        texture.setDefaultBufferSize(size.first, size.second)
        val yuv = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            ?.getOutputSizes(ImageFormat.YUV_420_888)?.map { it.width to it.height }.orEmpty()
        val analysisSize = if (withAnalysis) Camera2Rules.previewSize(yuv, maxLong = 640) else null
        hasFlash = c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        val cameraFpsRanges = c.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES).orEmpty()
        availablePhotoFpsRanges = cameraFpsRanges.map { it.lower to it.upper }
        if (withAnalysis) {
            Log.i("FacePhotoFps", "event=ranges list=$availablePhotoFpsRanges")
        }
        appliedFps = fixedFps?.takeIf { want -> cameraFpsRanges.contains(want) }
        Log.i(TAG, "event=hand_config withAnalysis=$withAnalysis previewMaxLong=$previewMaxLong hasFlash=$hasFlash fixedFps=$fixedFps applied=$appliedFps")
        analysisRotation = Camera2Rules.analysisRotation(c.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: if (front) 270 else 90, 0, front)
        photoRotation = analysisRotation
        val jpegSizes = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            ?.getOutputSizes(ImageFormat.JPEG)?.map { it.width to it.height }.orEmpty()
        stillSize = Camera2Rules.stillSize(jpegSizes)?.let { chosen ->
            // Never more than 5 MP (hand screen rule, also safe for the face screen on 2 GB phones).
            if (chosen.first.toLong() * chosen.second <= 5_000_000L) chosen
            else jpegSizes.filter { it.first.toLong() * it.second <= 5_000_000L }.maxByOrNull { it.first.toLong() * it.second } ?: chosen
        }
        val afModes = c.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)?.toList().orEmpty()
        hasAutoFocus = afModes.contains(CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
        val level = c.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)
        precaptureAllowed = level != CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY
        maxAeRegions = c.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AE) ?: 0
        maxAfRegions = c.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AF) ?: 0
        c.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)?.let { cropW = it.width(); cropH = it.height() }
        Log.i(TAG, "event=metering_config maxAeRegions=$maxAeRegions maxAfRegions=$maxAfRegions activeArray=${cropW}x$cropH")
        Log.i(TAG, "event=still_config size=${stillSize?.first}x${stillSize?.second} jpegSizes=${jpegSizes.size} afModes=$afModes " +
            "autoFocus=$hasAutoFocus hardwareLevel=$level precapture=$precaptureAllowed rotation=$photoRotation")
        val t = HandlerThread("Camera2Test").also { it.start() }; thread = t
        val h = Handler(t.looper); handler = h
        // 2026-11-25 fix (user approved): close() sets stopped; a reopen on the same screen must clear it, or every new
        // frame is dropped and face analysis never resumes ("oval frozen" after switching camera, pause/resume,
        // camera taken, stall). Present since E1.
        synchronized(readerLock) { stopped = false }
        if (analysisSize != null) reader = android.media.ImageReader.newInstance(analysisSize.first, analysisSize.second,
            ImageFormat.YUV_420_888, 3).also { r -> r.setOnImageAvailableListener({ analyse(it) }, h) }
        stillSize?.let { (w, hh) -> jpegReader = android.media.ImageReader.newInstance(w, hh, ImageFormat.JPEG, 1)
            .also { r -> r.setOnImageAvailableListener({ onJpeg(it) }, h) } }
        Log.i(TAG, "event=analysis_config size=${analysisSize?.first}x${analysisSize?.second} rotation=$analysisRotation")
        openStarted = SystemClock.elapsedRealtime()
        Log.i(TAG, "event=open_start id=$id sensorOrientation=${c.get(CameraCharacteristics.SENSOR_ORIENTATION)} " +
            "displayRotation=$displayRotation preview=${size.first}x${size.second} previewSizes=${sizes.size}")
        watchActive = true; frameClock.stop()
        mainHandler.removeCallbacks(stallWatch); mainHandler.postDelayed(stallWatch, 500L)
        try {
            manager.openCamera(id, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    opening = false
                    if (openedAfterClose != closeCount) { Log.i(TAG, "event=opened_after_close id=$id"); runCatching { camera.close() }; return }
                    device = camera
                    Log.i(TAG, "event=opened id=$id ms=${SystemClock.elapsedRealtime() - openStarted}")
                    startPreview(camera, texture, h)
                }
                override fun onDisconnected(camera: CameraDevice) {
                    opening = false
                    if (device != null && camera !== device) { runCatching { camera.close() }; return }
                    Log.w(TAG, "event=disconnected id=$id"); runCatching { camera.close() }
                    handleIssue(com.example.facehandscanner.core.Camera2IssueRules.disconnected(), "disconnected")
                }
                override fun onError(camera: CameraDevice, error: Int) {
                    opening = false
                    if (device != null && camera !== device) { runCatching { camera.close() }; return }
                    Log.e(TAG, "event=error id=$id code=$error"); runCatching { camera.close() }
                    handleIssue(com.example.facehandscanner.core.Camera2IssueRules.error(error, deviceRetryUsed), "error_$error")
                }
            }, h)
        } catch (error: Exception) {
            Log.e(TAG, "event=open_failed id=$id", error)
            opening = false
            handleIssue(com.example.facehandscanner.core.Camera2IssueRules.openFailed((error as? CameraAccessException)?.reason, deviceRetryUsed),
                "open_failed_${error.javaClass.simpleName}")
        }
    }

    private fun analyse(r: android.media.ImageReader) {
        val image = try { r.acquireLatestImage() } catch (_: Exception) { null } ?: return
        val now = synchronized(readerLock) {
            when {
                stopped || analysisPaused -> { image.close(); false }
                inFlight -> { pending?.close(); pending = image; false }
                else -> { inFlight = true; framesOut++; true }
            }
        }
        if (now) dispatch(image)
    }

    private fun dispatch(image: android.media.Image) {
        val frame = try { com.example.facehandscanner.core.Camera2ImageFrame(image, analysisRotation, ::frameReleased) }
            catch (error: Exception) { runCatching { image.close() }; frameReleased(); Log.w(TAG, "event=analysis_failed", error); return }
        try { onFrame(frame) } catch (error: Exception) { frame.close(); Log.w(TAG, "event=analysis_failed", error) }
    }

    private fun frameReleased() {
        var next: android.media.Image? = null
        val toClose = synchronized(readerLock) {
            framesOut--; inFlight = false
            if (!stopped) pending?.let { next = it; pending = null; inFlight = true; framesOut++ }
            if (framesOut <= 0 && readersToClose.isNotEmpty()) readersToClose.toList().also { readersToClose.clear() } else null
        }
        toClose?.forEach { r -> runCatching { r.close() }; Log.i(TAG, "event=reader_closed_after_frames") }
        next?.let { image ->
            val h = handler
            if (h == null || !h.post { dispatch(image) }) { runCatching { image.close() }; frameReleased() }
        }
    }

    private fun startPreview(camera: CameraDevice, texture: SurfaceTexture, h: Handler) {
        val s = Surface(texture); surface = s
        val callback = object : CameraCaptureSession.StateCallback() {
            override fun onConfigured(configured: CameraCaptureSession) {
                if (device == null) { configured.close(); return }
                session = configured
                try {
                    val builder = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                        addTarget(s)
                        reader?.let { addTarget(it.surface) }
                        // C3-1 fix: only cameras that have autofocus get an AF mode (Tecno's front camera is fixed-focus).
                        if (hasAutoFocus) set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                        set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                        appliedFps?.let { set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, it) }
                        if (torchOn && hasFlash) set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_TORCH)
                    }
                    previewBuilder = builder
                    originalPreviewFps = builder.get(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE)
                    defaultAeRegions = builder.get(CaptureRequest.CONTROL_AE_REGIONS)
                    defaultAfRegions = builder.get(CaptureRequest.CONTROL_AF_REGIONS)
                    val request = builder.build()
                    windowStart = SystemClock.elapsedRealtime(); frames = 0
                    configured.setRepeatingRequest(request, object : CameraCaptureSession.CaptureCallback() {
                        override fun onCaptureCompleted(cs: CameraCaptureSession, r: CaptureRequest, result: TotalCaptureResult) {
                            frames++
                            streaming = true
                            frameClock.onFrame(SystemClock.elapsedRealtime())
                            metering.onResult(r, result)
                            photoProgress(result)
                            focusProgress(result)
                            val now = SystemClock.elapsedRealtime()
                            if (now - windowStart >= 2000) {
                                val fps = frames * 1000f / (now - windowStart)
                                Log.i(TAG, "event=fps value=%.1f".format(fps))
                                // A fatal device error may reopen once; after 5 s of good preview it may again.
                                if (deviceRetryUsed && now - previewStartedAt > 5000) deviceRetryUsed = false
                                onStatus("Camera2 พรีวิว %.0f fps".format(fps))
                                frames = 0; windowStart = now
                            }
                        }
                    }.also { repeating = it }, h)
                    previewStartedAt = SystemClock.elapsedRealtime()
                    if (lastIssue is com.example.facehandscanner.core.CameraIssue.Waiting) {
                        lastIssue = null; Log.i(TAG, "event=camera_issue state=recovered")
                        onIssue(com.example.facehandscanner.core.CameraIssue.Recovered)
                    }
                    Log.i(TAG, "event=preview_started ms=${SystemClock.elapsedRealtime() - openStarted}")
                } catch (error: Exception) {
                    Log.e(TAG, "event=request_failed", error); onStatus("เริ่มพรีวิวไม่สำเร็จ")
                }
            }
            override fun onConfigureFailed(failed: CameraCaptureSession) {
                Log.e(TAG, "event=configure_failed")
                handleIssue(com.example.facehandscanner.core.Camera2IssueRules.configureFailed(), "configure_failed")
            }
        }
        try {
            @Suppress("DEPRECATION") camera.createCaptureSession(listOfNotNull(s, reader?.surface, jpegReader?.surface), callback, h)
        } catch (error: CameraAccessException) {
            Log.e(TAG, "event=session_failed", error)
            handleIssue(com.example.facehandscanner.core.Camera2IssueRules.configureFailed(), "session_failed")
        }
    }

    /**
     * C3-1: takes one JPEG. Analysis pauses (as the face screen does while a photo is checked) until [resumeAnalysis].
     * Like Google's Camera2Basic: AE precapture (not on LEGACY), AF trigger only with autofocus, then a
     * STILL_CAPTURE request. JPEG_ORIENTATION is 0 and the caller rotates, because a camera may either rotate the
     * pixels or only write EXIF. [done] gets (bytes, width, height, timestampNs, reason); bytes are null on failure.
     */
    fun takePhoto(face: FloatArray?, boostEv: Float = 0f, done: (ByteArray?, Int, Int, Long, String) -> Unit) {
        val h = handler
        if (h == null || !h.post { startPhoto(face, boostEv, done) }) done(null, 0, 0, 0L, "camera_closed")
    }

    /** [face] = (centreX, centreY, uprightW, uprightH) of the single face in the analysis image, or null. */
    private fun applyFaceRegion(b: CaptureRequest.Builder, face: FloatArray?) {
        photoRegion = null
        if (face == null && focusRegion != null) {
            // C5-3b: the face screen already metered on the face in its focus step; keep that region for the photo.
            photoRegion = focusRegion
            Log.i(TAG, "event=photo_face_metering applied=true source=focus region=$focusRegion"); return
        }
        if (face == null || face.size < 4 || maxAeRegions <= 0) {
            Log.i(TAG, "event=photo_face_metering applied=false face=${face != null} maxAeRegions=$maxAeRegions"); return
        }
        val box = Camera2Rules.meteringBox(face[0], face[1], face[2].toInt(), face[3].toInt(), analysisRotation, cropW, cropH) ?: return
        val region = android.hardware.camera2.params.MeteringRectangle(box[0], box[1], box[2], box[3],
            android.hardware.camera2.params.MeteringRectangle.METERING_WEIGHT_MAX)
        photoRegion = region
        b.set(CaptureRequest.CONTROL_AE_REGIONS, arrayOf(region))
        if (hasAutoFocus && maxAfRegions > 0) b.set(CaptureRequest.CONTROL_AF_REGIONS, arrayOf(region))
        session?.setRepeatingRequest(b.build(), repeating, handler)
        Log.i(TAG, "event=photo_face_metering applied=true region=$region")
    }

    private fun clearFaceRegion() {
        if (photoRegion == null) return
        photoRegion = null; focusRegion = null
        val b = previewBuilder ?: return
        b.set(CaptureRequest.CONTROL_AE_REGIONS, defaultAeRegions)
        if (hasAutoFocus && maxAfRegions > 0) b.set(CaptureRequest.CONTROL_AF_REGIONS, defaultAfRegions)
        runCatching { session?.setRepeatingRequest(b.build(), repeating, handler) }
    }

    fun resumeAnalysis() { analysisPaused = false }

    /** C6: hand light. [done] gets the state actually applied, on the camera thread. */
    fun setTorch(on: Boolean, done: (Boolean) -> Unit) {
        val h = handler
        if (h == null || !h.post {
                val b = previewBuilder; val cs = session
                if (!hasFlash || b == null || cs == null) { done(false); return@post }
                try {
                    b.set(CaptureRequest.FLASH_MODE, if (on) CaptureRequest.FLASH_MODE_TORCH else CaptureRequest.FLASH_MODE_OFF)
                    cs.setRepeatingRequest(b.build(), repeating, handler)
                    torchOn = on; Log.i(TAG, "event=torch on=$on"); done(on)
                } catch (error: Exception) { Log.w(TAG, "event=torch_failed", error); done(torchOn) }
            }) done(false)
    }

    /** C5-3b: meter (and focus, if the camera has AF) on the face; [done] runs on the camera thread. */
    fun focusAndMeter(face: FloatArray?, done: (String) -> Unit) {
        val h = handler
        if (h == null || !h.post { startFocus(face, done) }) done("unavailable")
    }

    /** C5-3b: like cancelFocusAndMetering: back to whole-frame metering and continuous AF. */
    fun cancelFocus() { handler?.post { clearFocus("cancel") } }

    private fun startFocus(face: FloatArray?, done: (String) -> Unit) {
        val cs = session; val b = previewBuilder
        if (cs == null || b == null || photoState != PhotoState.IDLE) { done("unavailable"); return }
        clearFocus("restart")
        val afRegions = hasAutoFocus && maxAfRegions > 0
        val box = face?.takeIf { it.size >= 4 }?.let { Camera2Rules.meteringBox(it[0], it[1], it[2].toInt(), it[3].toInt(), analysisRotation, cropW, cropH) }
        if (box == null || (maxAeRegions <= 0 && !afRegions)) {
            Log.i(TAG, "event=focus_result outcome=unsupported face=${face != null} maxAeRegions=$maxAeRegions afRegions=$afRegions"); done("unsupported"); return
        }
        val region = android.hardware.camera2.params.MeteringRectangle(box[0], box[1], box[2], box[3],
            android.hardware.camera2.params.MeteringRectangle.METERING_WEIGHT_MAX)
        try {
            focusRegion = region
            if (maxAeRegions > 0) b.set(CaptureRequest.CONTROL_AE_REGIONS, arrayOf(region))
            if (afRegions) b.set(CaptureRequest.CONTROL_AF_REGIONS, arrayOf(region))
            cs.setRepeatingRequest(b.build(), repeating, handler)
            focusCallback = done; focusFrames = 0
            if (hasAutoFocus) {
                focusTriggerFrame = Long.MAX_VALUE
                b.set(CaptureRequest.CONTROL_AF_TRIGGER, CaptureRequest.CONTROL_AF_TRIGGER_START)
                cs.capture(b.build(), object : CameraCaptureSession.CaptureCallback() {
                    override fun onCaptureCompleted(s: CameraCaptureSession, r: CaptureRequest, result: TotalCaptureResult) {
                        focusTriggerFrame = result.frameNumber; focusProgress(result)
                    }
                }, handler)
                b.set(CaptureRequest.CONTROL_AF_TRIGGER, CaptureRequest.CONTROL_AF_TRIGGER_IDLE)
            } else focusTriggerFrame = 0L
            handler?.removeCallbacks(focusAutoCancel); handler?.postDelayed(focusAutoCancel, 5000L)
            Log.i(TAG, "event=focus_start region=$region autoFocus=$hasAutoFocus")
        } catch (error: Exception) {
            Log.w(TAG, "event=focus_failed", error); focusCallback = null; done("unavailable")
        }
    }

    private fun focusProgress(result: TotalCaptureResult) {
        if (focusCallback == null || result.frameNumber < focusTriggerFrame) return
        focusFrames++
        val outcome = if (hasAutoFocus) when (result.get(CaptureResult.CONTROL_AF_STATE)) {
            CaptureResult.CONTROL_AF_STATE_FOCUSED_LOCKED -> "completed"
            CaptureResult.CONTROL_AF_STATE_NOT_FOCUSED_LOCKED -> "unconfirmed"
            else -> null
        } else {
            // No AF (Tecno front): CameraX reports "not successful" once metering is applied; wait for AE to settle.
            val ae = result.get(CaptureResult.CONTROL_AE_STATE)
            if (focusFrames >= 3 && (ae == null || ae == CaptureResult.CONTROL_AE_STATE_CONVERGED ||
                    ae == CaptureResult.CONTROL_AE_STATE_FLASH_REQUIRED || focusFrames > 15)) "unconfirmed" else null
        }
        if (outcome != null) {
            val cb = focusCallback; focusCallback = null
            Log.i(TAG, "event=focus_result outcome=$outcome frames=$focusFrames")
            cb?.invoke(outcome)
        }
    }

    private fun clearFocus(why: String) {
        handler?.removeCallbacks(focusAutoCancel)
        focusCallback = null
        val region = focusRegion ?: return
        focusRegion = null
        if (photoRegion === region) return   // a photo is using it; clearFaceRegion() resets afterwards
        val b = previewBuilder ?: return
        runCatching {
            b.set(CaptureRequest.CONTROL_AE_REGIONS, defaultAeRegions)
            if (hasAutoFocus && maxAfRegions > 0) b.set(CaptureRequest.CONTROL_AF_REGIONS, defaultAfRegions)
            if (hasAutoFocus) {
                b.set(CaptureRequest.CONTROL_AF_TRIGGER, CaptureRequest.CONTROL_AF_TRIGGER_CANCEL)
                session?.capture(b.build(), null, handler)
                b.set(CaptureRequest.CONTROL_AF_TRIGGER, CaptureRequest.CONTROL_AF_TRIGGER_IDLE)
            }
            session?.setRepeatingRequest(b.build(), repeating, handler)
        }
        Log.i(TAG, "event=focus_cleared why=$why")
    }

    private fun startPhoto(face: FloatArray?, boostEv: Float, done: (ByteArray?, Int, Int, Long, String) -> Unit) {
        val cs = session; val b = previewBuilder
        if (cs == null || b == null || jpegReader == null || photoState != PhotoState.IDLE) { done(null, 0, 0, 0L, "not_ready"); return }
        photoId++
        photoCallback = done; analysisPaused = true; photoStartedAt = SystemClock.elapsedRealtime()
        try { applyFaceRegion(b, face) } catch (error: Exception) { Log.w(TAG, "event=photo_face_metering_failed", error) }
        try {
            val debugFile = BuildConfig.DEBUG && withAnalysis && File(context.filesDir, "face_ae_comp_ev.txt").exists()
            val ev = if (!withAnalysis) 0f else if (debugFile) readAeCompEv() ?: 0f else boostEv
            val source = if (debugFile) "debug_file" else "rule"
            val step = aeCompStep
            val range = aeCompRange
            val steps = if (ev != null && step != null && range != null) {
                Camera2Rules.aeCompSteps(ev, step.numerator, step.denominator, range.lower, range.upper)
            } else 0
            if (steps > 0 && ev != null && step != null && range != null) {
                b.set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, steps)
                session?.setRepeatingRequest(b.build(), repeating, handler)
                aeCompSteps = steps
                Log.i("FaceAeComp", "event=applied ev=$ev steps=$steps step=${step.numerator}/${step.denominator} range=${range.lower}..${range.upper} precapture=$precaptureAllowed source=$source")
            } else {
                aeCompSteps = 0
                if (debugFile) Log.i("FaceAeComp", "event=off")
            }
        } catch (error: Exception) {
            runCatching {
                b.set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, 0)
                session?.setRepeatingRequest(b.build(), repeating, handler)
            }
            aeCompSteps = 0
            Log.w("FaceAeComp", "event=failed", error)
        }
        if (withAnalysis) {
            try {
                val file = File(context.filesDir, "face_photo_fps.txt")
                val debugOverride = BuildConfig.DEBUG && file.exists()
                var source = "rule"
                val fps = if (debugOverride) {
                    val text = file.readText().trim()
                    source = "debug_file"
                    if (text.equals("default", ignoreCase = true)) {
                        Log.i("FacePhotoFps", "event=off source=debug_file")
                        null
                    } else {
                        Camera2Rules.photoFpsRange(text, availablePhotoFpsRanges).also { parsed ->
                            if (parsed == null) Log.i("FacePhotoFps", "event=off reason=invalid_or_unlisted value=$text")
                        }
                    }
                } else {
                    Camera2Rules.facePhotoFpsRange(availablePhotoFpsRanges).also { parsed ->
                        if (parsed == null && !facePhotoFpsDefaultLogged) {
                            Log.i("FacePhotoFps", "event=default reason=no_24_range")
                            facePhotoFpsDefaultLogged = true
                        }
                    }
                }
                if (fps != null) {
                    val range = android.util.Range(fps.first, fps.second)
                    b.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, range)
                    cs.setRepeatingRequest(b.build(), repeating, handler)
                    photoFps = range
                    Log.i("FacePhotoFps", "event=applied range=${fps.first},${fps.second} source=$source")
                }
            } catch (error: Exception) {
                Log.w("FacePhotoFps", "event=failed", error)
            }
        }
        if (!precaptureAllowed && !hasAutoFocus) { captureStill(); return }
        try {
            if (precaptureAllowed) b.set(CaptureRequest.CONTROL_AE_PRECAPTURE_TRIGGER, CaptureRequest.CONTROL_AE_PRECAPTURE_TRIGGER_START)
            if (hasAutoFocus) b.set(CaptureRequest.CONTROL_AF_TRIGGER, CaptureRequest.CONTROL_AF_TRIGGER_START)
            triggerFrame = Long.MAX_VALUE
            photoState = PhotoState.WAIT_PRECAPTURE
            cs.capture(b.build(), object : CameraCaptureSession.CaptureCallback() {
                override fun onCaptureCompleted(s: CameraCaptureSession, r: CaptureRequest, result: TotalCaptureResult) {
                    triggerFrame = result.frameNumber; photoProgress(result)
                }
            }, handler)
            Log.i(TAG, "event=photo_precapture_started")
            val id = photoId
            val timeout = Runnable {
                val stateMatches = photoState == PhotoState.WAIT_PRECAPTURE || photoState == PhotoState.WAIT_NON_PRECAPTURE
                if (com.example.facehandscanner.core.Camera2Rules.photoTimerValid(id, photoId, stateMatches)) {
                    Log.w(TAG, "event=photo_precapture_timeout state=$photoState lastAe=$lastAeState lastAf=$lastAfState autoFocus=$hasAutoFocus"); captureStill()
                } else if (stateMatches) {
                    Log.w(TAG, "event=photo_stale_timer kind=precapture timerId=$id photoId=$photoId")
                }
            }
            precaptureTimeout = timeout
            handler?.postDelayed(timeout, 1000)
        } catch (error: Exception) {
            Log.e(TAG, "event=photo_precapture_failed", error); finishPhoto(null, 0, 0, 0L, "precapture_failed")
        } finally {
            b.set(CaptureRequest.CONTROL_AE_PRECAPTURE_TRIGGER, CaptureRequest.CONTROL_AE_PRECAPTURE_TRIGGER_IDLE)
            if (hasAutoFocus) b.set(CaptureRequest.CONTROL_AF_TRIGGER, CaptureRequest.CONTROL_AF_TRIGGER_IDLE)
        }
    }

    private fun readAeCompEv(): Float? {
        if (!BuildConfig.DEBUG || !withAnalysis) return null
        return try {
            File(context.filesDir, "face_ae_comp_ev.txt").readText().trim().toFloat()
                .takeIf { it.isFinite() && it in 0f..2f }
        } catch (_: Exception) { null }
    }

    private fun photoProgress(result: TotalCaptureResult) {
        if (photoState == PhotoState.IDLE || photoState == PhotoState.WAIT_JPEG || result.frameNumber < triggerFrame) return
        val ae = result.get(CaptureResult.CONTROL_AE_STATE)
        val af = result.get(CaptureResult.CONTROL_AF_STATE)
        lastAeState = ae; lastAfState = af
        val afDone = !hasAutoFocus || af == null || af == CaptureResult.CONTROL_AF_STATE_FOCUSED_LOCKED ||
            af == CaptureResult.CONTROL_AF_STATE_NOT_FOCUSED_LOCKED
        when (photoState) {
            PhotoState.WAIT_PRECAPTURE -> {
                val aeStarted = !precaptureAllowed || ae == null || ae == CaptureResult.CONTROL_AE_STATE_PRECAPTURE ||
                    ae == CaptureResult.CONTROL_AE_STATE_FLASH_REQUIRED || ae == CaptureResult.CONTROL_AE_STATE_CONVERGED
                if (aeStarted) photoState = PhotoState.WAIT_NON_PRECAPTURE
            }
            PhotoState.WAIT_NON_PRECAPTURE -> {
                if ((!precaptureAllowed || ae == null || ae != CaptureResult.CONTROL_AE_STATE_PRECAPTURE) && afDone) {
                    Log.i(TAG, "event=photo_metering_done ms=${SystemClock.elapsedRealtime() - photoStartedAt} ae=$ae af=$af")
                    captureStill()
                }
            }
            else -> {}
        }
    }

    private fun captureStill() {
        val cs = session; val cam = device; val jr = jpegReader
        if (cs == null || cam == null || jr == null) { finishPhoto(null, 0, 0, 0L, "closed"); return }
        photoState = PhotoState.WAIT_JPEG
        try {
            val still = cam.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                addTarget(jr.surface)
                set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                if (hasAutoFocus) set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                set(CaptureRequest.JPEG_QUALITY, 95.toByte())
                set(CaptureRequest.JPEG_ORIENTATION, 0)
                appliedFps?.let { set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, it) }
                photoFps?.let { set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, it) }
                if (torchOn && hasFlash) set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_TORCH)
                if (aeCompSteps > 0) set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, aeCompSteps)
                photoRegion?.let { region ->
                    set(CaptureRequest.CONTROL_AE_REGIONS, arrayOf(region))
                    if (hasAutoFocus && maxAfRegions > 0) set(CaptureRequest.CONTROL_AF_REGIONS, arrayOf(region))
                }
            }.build()
            cs.capture(still, object : CameraCaptureSession.CaptureCallback() {
                override fun onCaptureCompleted(s: CameraCaptureSession, r: CaptureRequest, result: TotalCaptureResult) =
                    metering.onResult(r, result)
                override fun onCaptureFailed(s: CameraCaptureSession, r: CaptureRequest, f: android.hardware.camera2.CaptureFailure) {
                    Log.e(TAG, "event=photo_capture_failed reason=${f.reason}"); finishPhoto(null, 0, 0, 0L, "capture_failed")
                }
            }, handler)
            val id = photoId
            val timeout = Runnable {
                val stateMatches = photoState == PhotoState.WAIT_JPEG
                if (com.example.facehandscanner.core.Camera2Rules.photoTimerValid(id, photoId, stateMatches)) {
                    Log.e(TAG, "event=photo_jpeg_timeout"); finishPhoto(null, 0, 0, 0L, "jpeg_timeout")
                } else if (stateMatches) {
                    Log.w(TAG, "event=photo_stale_timer kind=jpeg timerId=$id photoId=$photoId")
                }
            }
            jpegTimeout = timeout
            handler?.postDelayed(timeout, 5000)
        } catch (error: Exception) {
            Log.e(TAG, "event=photo_capture_failed", error); finishPhoto(null, 0, 0, 0L, "capture_failed")
        }
    }

    private fun onJpeg(r: android.media.ImageReader) {
        val image = try { r.acquireNextImage() } catch (_: Exception) { null } ?: return
        try {
            if (photoState != PhotoState.WAIT_JPEG) { Log.w(TAG, "event=photo_unexpected_jpeg"); return }
            val buffer = image.planes[0].buffer.duplicate()
            check(buffer.remaining() in 1..(24 * 1024 * 1024))
            val bytes = ByteArray(buffer.remaining()); buffer.get(bytes)
            val w = image.width; val hh = image.height; val ts = image.timestamp
            Log.i(TAG, "event=photo_jpeg size=${w}x$hh bytes=${bytes.size} ms=${SystemClock.elapsedRealtime() - photoStartedAt}")
            finishPhoto(bytes, w, hh, ts, "ok")
        } catch (error: Exception) {
            Log.e(TAG, "event=photo_read_failed", error); finishPhoto(null, 0, 0, 0L, "read_failed")
        } finally { runCatching { image.close() } }
    }

    private fun finishPhoto(bytes: ByteArray?, w: Int, h: Int, ts: Long, reason: String) {
        val cb = photoCallback ?: return
        // removeCallbacks(null) would also drop other plain messages on this handler, so only remove real timers.
        precaptureTimeout?.let { handler?.removeCallbacks(it) }
        jpegTimeout?.let { handler?.removeCallbacks(it) }
        precaptureTimeout = null; jpegTimeout = null
        photoCallback = null; photoState = PhotoState.IDLE
        if (photoFps != null) {
            runCatching {
                previewBuilder?.let { b ->
                    b.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, appliedFps ?: originalPreviewFps)
                    session?.setRepeatingRequest(b.build(), repeating, handler)
                }
            }
            photoFps = null
            Log.i("FacePhotoFps", "event=cleared")
        }
        if (aeCompSteps > 0) {
            runCatching {
                previewBuilder?.let { b ->
                    b.set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, 0)
                    session?.setRepeatingRequest(b.build(), repeating, handler)
                }
            }
            aeCompSteps = 0
            Log.i("FaceAeComp", "event=cleared")
        }
        clearFaceRegion()
        if (hasAutoFocus) runCatching { previewBuilder?.let { b -> b.set(CaptureRequest.CONTROL_AF_TRIGGER, CaptureRequest.CONTROL_AF_TRIGGER_CANCEL)
            session?.capture(b.build(), null, handler); b.set(CaptureRequest.CONTROL_AF_TRIGGER, CaptureRequest.CONTROL_AF_TRIGGER_IDLE) } }
        if (bytes == null) analysisPaused = false
        cb(bytes, w, h, ts, reason)
    }

    private fun handleIssue(decision: com.example.facehandscanner.core.Camera2IssueRules.Decision, cause: String) {
        val issue = decision.issue
        Log.w(TAG, "event=camera_issue cause=$cause state=${issue.javaClass.simpleName} code=${issue.code} reopen=${decision.reopen} fallback=${decision.fallback}")
        close()
        // C5-4 option B: this phone cannot run our Camera2 setup; the screen moves to CameraX (already closed here).
        if (decision.fallback) { stopWaiting(); onFallback(cause); return }
        lastIssue = issue
        onIssue(issue)
        when (decision.reopen) {
            com.example.facehandscanner.core.Camera2IssueRules.Reopen.NOW -> { deviceRetryUsed = true; requestReopen("device_error") }
            com.example.facehandscanner.core.Camera2IssueRules.Reopen.WHEN_AVAILABLE -> mainHandler.post { waitForCamera() }
            com.example.facehandscanner.core.Camera2IssueRules.Reopen.NO -> {}
        }
    }

    /** Main thread. Reopens when this camera is available again, or when camera access priorities change (API 29+). */
    private fun waitForCamera() {
        if (availability != null) return
        val cb = object : CameraManager.AvailabilityCallback() {
            override fun onCameraAvailable(cameraId: String) {
                if (cameraId == this@Camera2FaceCamera.cameraId) reopenAfterWait("available")
            }
            override fun onCameraAccessPrioritiesChanged() = reopenAfterWait("priorities_changed")
        }
        availability = cb
        try { manager.registerAvailabilityCallback(cb, mainHandler); Log.i(TAG, "event=camera_wait_started") }
        catch (error: Exception) { availability = null; Log.w(TAG, "event=camera_wait_failed", error) }
    }

    private fun reopenAfterWait(why: String) {
        if (lastIssue !is com.example.facehandscanner.core.CameraIssue.Waiting) return
        stopWaiting()
        requestReopen(why)
    }

    fun stopWaiting() {
        availability?.let { runCatching { manager.unregisterAvailabilityCallback(it) } }
        availability = null
    }

    /** At most one reopen per second; the screen decides whether it may open (resumed, surface ready). */
    private fun requestReopen(why: String) {
        val wait = (1000L - (SystemClock.elapsedRealtime() - lastReopenAt)).coerceAtLeast(0L)
        mainHandler.postDelayed({
            lastReopenAt = SystemClock.elapsedRealtime()
            Log.i(TAG, "event=camera_reopen why=$why")
            onReopen()
        }, wait)
    }

    fun close() {
        val started = SystemClock.elapsedRealtime()
        watchActive = false; mainHandler.removeCallbacks(stallWatch); frameClock.stop()
        opening = false; closeCount++; streaming = false; torchOn = false
        focusRegion = null; focusCallback = null; photoRegion = null
        try { session?.close() } catch (_: Exception) {}
        session = null
        try { device?.close() } catch (_: Exception) {}
        val hadDevice = device != null
        device = null
        surface?.release(); surface = null
        reader?.let { r ->
            r.setOnImageAvailableListener(null, null)
            val waiting = synchronized(readerLock) { stopped = true; pending.also { pending = null } }
            runCatching { waiting?.close() }
            val now = synchronized(readerLock) { if (framesOut > 0) { readersToClose += r; false } else true }
            if (now) r.close() else Log.i(TAG, "event=reader_close_deferred framesOut=$framesOut")
        }
        reader = null
        analysisPaused = false
        jpegReader?.let { r -> r.setOnImageAvailableListener(null, null)
            val h = handler
            if (h == null || !h.post { finishPhoto(null, 0, 0, 0L, "closed"); runCatching { r.close() } }) runCatching { r.close() } }
        jpegReader = null
        thread?.quitSafely(); thread = null; handler = null
        if (hadDevice) Log.i(TAG, "event=closed ms=${SystemClock.elapsedRealtime() - started}")
    }
}
