package com.example.facehandscanner.camera

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.params.MeteringRectangle
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Range
import android.view.Gravity
import android.view.Surface
import android.view.TextureView
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.test.platform.app.InstrumentationRegistry
import com.example.facehandscanner.core.HandDetectionCore
import org.junit.Test
import java.io.File
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/** 2026-12-23, measurement only: the same palm photographed at EV 0, -0.5 and -1.0 with the front camera. */
class PalmExposureCompareDeviceTest {
    private class Shot(val round: Int, val ev: Double, val steps: Int, val jpeg: ByteArray, val exposureUs: Long?, val iso: Int?)

    private fun centreMean(instrumentation: android.app.Instrumentation, texture: TextureView): Int {
        var mean = 0
        instrumentation.runOnMainSync {
            val b = texture.getBitmap(90, 120) ?: return@runOnMainSync
            var sum = 0.0
            for (y in 52 until 68) for (x in 38 until 52) b.getPixel(x, y).let { sum += 0.299 * Color.red(it) + 0.587 * Color.green(it) + 0.114 * Color.blue(it) }
            mean = (sum / (16 * 14)).toInt(); b.recycle()
        }
        return mean
    }

    @Test fun comparePalmExposure() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        check(context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) { "grant CAMERA first" }
        val activity = instrumentation.startActivitySync(Intent(context, ComponentActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as ComponentActivity
        lateinit var texture: TextureView
        lateinit var status: TextView
        instrumentation.runOnMainSync {
            texture = TextureView(activity)
            status = TextView(activity).apply { setTextColor(Color.WHITE); setBackgroundColor(Color.BLACK); textSize = 24f; gravity = Gravity.CENTER }
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val width = activity.resources.displayMetrics.widthPixels
            activity.setContentView(FrameLayout(activity).apply {
                setBackgroundColor(Color.BLACK)
                addView(texture, FrameLayout.LayoutParams(width, width * 4 / 3, Gravity.CENTER))
                addView(status, FrameLayout.LayoutParams(-1, 260, Gravity.BOTTOM))
            })
        }
        fun show(text: String) = instrumentation.runOnMainSync { status.text = text }
        val out = File(context.cacheDir, "palm_exposure").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val shots = mutableListOf<Shot>()
        var rotation = 270
        val thread = HandlerThread("PalmExposure").apply { start() }
        val handler = Handler(thread.looper)
        var device: CameraDevice? = null
        var reader: ImageReader? = null
        try {
            val limit = SystemClock.elapsedRealtime() + 10_000
            while (!texture.isAvailable) { check(SystemClock.elapsedRealtime() < limit) { "no preview surface" }; Thread.sleep(50) }
            val manager = context.getSystemService(CameraManager::class.java)
            val id = manager.cameraIdList.first { manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT }
            val chars = manager.getCameraCharacteristics(id)
            rotation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 270
            val sizes = checkNotNull(chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)).getOutputSizes(SurfaceTexture::class.java)
            val size = sizes.filter { it.width <= 1280 && it.width * 3 == it.height * 4 }.maxBy { it.width }
            val surfaceTexture = checkNotNull(texture.surfaceTexture).apply { setDefaultBufferSize(size.width, size.height) }
            val previewSurface = Surface(surfaceTexture)
            val jpegReader = ImageReader.newInstance(1600, 1200, ImageFormat.JPEG, 2).also { reader = it }
            val jpegs = ArrayBlockingQueue<ByteArray>(2)
            jpegReader.setOnImageAvailableListener({ r ->
                r.acquireNextImage()?.use { image -> val b = image.planes[0].buffer; jpegs.offer(ByteArray(b.remaining()).also(b::get)) }
            }, handler)
            val opened = ArrayBlockingQueue<Any>(1)
            manager.openCamera(id, object : CameraDevice.StateCallback() {
                override fun onOpened(c: CameraDevice) { opened.offer(c) }
                override fun onDisconnected(c: CameraDevice) { c.close(); opened.offer("disconnected") }
                override fun onError(c: CameraDevice, error: Int) { c.close(); opened.offer("error $error") }
            }, handler)
            val camera = opened.poll(10, TimeUnit.SECONDS).let { it as? CameraDevice ?: error("camera not opened: $it") }.also { device = it }
            val configured = ArrayBlockingQueue<Any>(1)
            @Suppress("DEPRECATION")
            camera.createCaptureSession(listOf(previewSurface, jpegReader.surface), object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(s: CameraCaptureSession) { configured.offer(s) }
                override fun onConfigureFailed(s: CameraCaptureSession) { configured.offer("failed") }
            }, handler)
            val session = configured.poll(10, TimeUnit.SECONDS).let { it as? CameraCaptureSession ?: error("session: $it") }
            val step = checkNotNull(chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP)).toDouble()
            val range = checkNotNull(chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE))
            val array = checkNotNull(chars.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE))
            val region = if ((chars.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AE) ?: 0) > 0) MeteringRectangle(
                (array.width() * 0.425).toInt(), (array.height() * 0.425).toInt(), (array.width() * 0.15).toInt(), (array.height() * 0.15).toInt(), 1000) else null
            val fps = Range(30, 30).takeIf { chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)?.contains(it) == true }
            fun CaptureRequest.Builder.common(steps: Int) {
                set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, steps)
                fps?.let { set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, it) }
                region?.let { set(CaptureRequest.CONTROL_AE_REGIONS, arrayOf(it)) }
            }
            val latest = java.util.concurrent.atomic.AtomicReference<TotalCaptureResult?>()
            fun preview(steps: Int) {
                val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply { addTarget(previewSurface); common(steps) }.build()
                session.setRepeatingRequest(request, object : CameraCaptureSession.CaptureCallback() {
                    override fun onCaptureCompleted(s: CameraCaptureSession, r: CaptureRequest, result: TotalCaptureResult) { latest.set(result) }
                }, handler)
            }
            preview(0)
            // Only a very bright palm answers the question, so wait for one instead of wasting the user's time.
            val needed = InstrumentationRegistry.getArguments().getString("minMean")?.toInt() ?: 190
            val waitUntil = SystemClock.elapsedRealtime() + 90_000
            var brightSince = 0L
            while (true) {
                val now = SystemClock.elapsedRealtime()
                val mean = centreMean(instrumentation, texture)
                if (mean < needed) brightSince = 0L else if (brightSince == 0L) brightSince = now
                if (brightSince != 0L && now - brightSince >= 1500) break
                show(if (brightSince != 0L) "สว่างพอแล้ว ค้างไว้" else "ความสว่าง $mean ต้องถึง $needed\nวางฝ่ามือกลางจอ หันเข้าหาไฟ")
                check(now < waitUntil) { "palm never reached $needed, last $mean" }
                Thread.sleep(150)
            }
            val levels = listOf(0.0, -0.5, -1.0)
            for (round in 1..6) {
                show("กำลังถ่าย รอบ $round/6")
                for (index in levels.indices) {
                    val ev = levels[(index + round - 1) % levels.size]
                    val steps = (ev / step).roundToInt().coerceIn(range.lower, range.upper)
                    preview(steps)
                    val began = SystemClock.elapsedRealtime()
                    while (SystemClock.elapsedRealtime() - began < 2500) {
                        Thread.sleep(50)
                        val r = latest.get() ?: continue
                        val state = r.get(CaptureResult.CONTROL_AE_STATE)
                        if (SystemClock.elapsedRealtime() - began >= 700 && r.get(CaptureResult.CONTROL_AE_EXPOSURE_COMPENSATION) == steps &&
                            (state == null || state == CaptureResult.CONTROL_AE_STATE_CONVERGED || state == CaptureResult.CONTROL_AE_STATE_LOCKED)) break
                    }
                    jpegs.clear()
                    val still = ArrayBlockingQueue<TotalCaptureResult>(1)
                    session.capture(camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                        addTarget(jpegReader.surface); common(steps)
                        set(CaptureRequest.JPEG_QUALITY, 95.toByte()); set(CaptureRequest.JPEG_ORIENTATION, 0)
                    }.build(), object : CameraCaptureSession.CaptureCallback() {
                        override fun onCaptureCompleted(s: CameraCaptureSession, r: CaptureRequest, result: TotalCaptureResult) { still.offer(result) }
                    }, handler)
                    val jpeg = checkNotNull(jpegs.poll(5, TimeUnit.SECONDS)) { "no JPEG in round $round ev $ev" }
                    val result = still.poll(2, TimeUnit.SECONDS)
                    shots += Shot(round, ev, steps, jpeg, result?.get(CaptureResult.SENSOR_EXPOSURE_TIME)?.div(1000), result?.get(CaptureResult.SENSOR_SENSITIVITY))
                }
            }
        } finally {
            device?.close(); reader?.close(); thread.quitSafely()
        }
        show("เสร็จแล้ว เอามือลงได้")
        val csv = File(out, "result.csv").apply { writeText("round,ev,steps,exposureUs,iso,status,palmMean,variance,relativeDetail,enoughDetail\n") }
        val core = HandDetectionCore(context)
        val analyzer = HandFrameAnalyzer(context, core, onResult = {})
        try {
            core.worker.submit { check(core.initialize()) }.get(60, TimeUnit.SECONDS)
            for (shot in shots) {
                File(out, "r${shot.round}_ev${shot.ev}.jpg").writeBytes(shot.jpeg)
                val decoded = checkNotNull(BitmapFactory.decodeByteArray(shot.jpeg, 0, shot.jpeg.size))
                val image = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, Matrix().apply { postRotate(rotation.toFloat()) }, true)
                val checked = core.worker.submit<HandCaptureVerification> { analyzer.verifyForCapture(image) }.get(60, TimeUnit.SECONDS)
                var mean: Double? = null
                val detail = checked.frame.handPoints.singleOrNull()?.let { points -> PalmDetailQuality.measure(image, points) { mean = it.average() } }
                csv.appendText("${shot.round},${shot.ev},${shot.steps},${shot.exposureUs ?: ""},${shot.iso ?: ""},${checked.status},${mean ?: ""}," +
                    "${detail?.laplacianVariance ?: ""},${detail?.relativeDetail ?: ""},${detail?.let(PalmDetailQuality::hasEnoughDetail) ?: ""}\n")
                if (image !== decoded) image.recycle()
                decoded.recycle()
            }
        } finally { analyzer.close(); core.close() }
    }
}
