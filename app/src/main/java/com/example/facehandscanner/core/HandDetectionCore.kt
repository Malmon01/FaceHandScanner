package com.example.facehandscanner.core

import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import com.example.facehandscanner.camera.HandCaptureDiagnostics
import com.example.facehandscanner.camera.HandDetector
import com.example.facehandscanner.camera.HandDetectionTiming
import com.example.facehandscanner.camera.HandDiagnosticInput
import com.example.facehandscanner.camera.HandDiagnosticTap
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

internal data class HandVerificationRequest(
    val stage: String,
    val acquire: () -> Bitmap,
    val release: (Bitmap) -> Unit,
    val estimatedBitmapBytes: Long
)

class HandDetectionCore(context: Context) : AutoCloseable {

    private val appContext = context.applicationContext

    // โหมดปกติไม่สร้าง diagnostic และไม่เขียนภาพระหว่างตรวจ
    // เปิด true เฉพาะเมื่อต้องเก็บหลักฐานหาปัญหาใน Debug
    internal val captureDiagnostics: HandCaptureDiagnostics? =
        if (
            ENABLE_CAPTURE_DIAGNOSTICS &&
            (appContext.applicationInfo.flags and
                    ApplicationInfo.FLAG_DEBUGGABLE) != 0
        ) {
            HandCaptureDiagnostics(appContext)
        } else {
            null
        }

    private var captureDiagnosticInput: HandDiagnosticInput? = null

    // 2026-11-27: identify the guide model in TEST BUILDS ONLY memory checkpoints.
    private val guideDetector = HandDetector(
        context = appContext,
        maxHands = 2,
        label = "guide"
    )

    // 2026-11-27: identify the verification model in TEST BUILDS ONLY memory checkpoints.
    private val verificationDetector = HandDetector(
        context = appContext,
        maxHands = 2,
        runningMode = RunningMode.IMAGE,
        label = "verification"
    )

    private val deviceProfile = DeviceProfiles.current(appContext)
    private val parallelVerification = DeviceTierPolicy.parallelHandVerification(deviceProfile.tier)
    private val verificationWork = if (parallelVerification) TwoLaneWork() else null
    private val auxiliaryDetector by lazy {
        // 2026-11-27: label the auxiliary model for TEST BUILDS ONLY memory checkpoints.
        HandDetector(appContext, maxHands = 2, runningMode = RunningMode.IMAGE, label = "auxiliary")
    }
    private var auxiliaryReady: java.util.concurrent.Future<Boolean>? = null

    private val closed = AtomicBoolean(false)

    @Volatile
    private var workerThread: Thread? = null

    val worker: ExecutorService =
        Executors.newSingleThreadExecutor { task ->
            Thread(task, "HandDetectionWorker").also { thread ->
                workerThread = thread
            }
        }

    private var testLongEdge: Int? = null
    private var testTraceId: String? = null
    private var testFullResult: ((HandLandmarkerResult) -> Unit)? = null

    private fun checkWorkerThread() {
        check(Thread.currentThread() === workerThread) {
            "ต้องเรียกตัวตรวจมือผ่าน worker ของ HandDetectionCore"
        }
    }

    internal fun <T> withCaptureDiagnostic(
        input: HandDiagnosticInput?,
        bitmap: Bitmap,
        block: () -> T
    ): T {
        checkWorkerThread()

        val diagnostics = captureDiagnostics ?: return block()
        val previous = captureDiagnosticInput
        captureDiagnosticInput = input

        return try {
            if (input != null) {
                diagnostics.stillOriginal(input, bitmap)
            }
            block()
        } finally {
            captureDiagnosticInput = previous
        }
    }

    fun initialize(): Boolean {
        checkWorkerThread()
        if (closed.get()) return false
        val ready = guideDetector.initialize()
        if (ready) {
            // Never initialize both IMAGE-mode native graphs concurrently.
            if (!verificationDetector.initialize()) return false
            Log.i("HandModelPolicy","${deviceProfile.describe()} parallel=$parallelVerification startup=sequential")
            // Load image-mode models once during hand-camera startup, not after the shutter.
            if (verificationWork != null && auxiliaryReady == null) {
                auxiliaryReady = verificationWork.prepare { auxiliaryDetector.initialize() }
            }
        }
        return ready
    }

    fun detect(
        bitmap: Bitmap,
        diagnosticInput: HandDiagnosticInput? = null,
        transferInputOwnership: Boolean = false,
        timing: ((HandDetectionTiming) -> Unit)? = null
    ): HandLandmarkerResult? {
        checkWorkerThread()
        if (closed.get()) return null

        return guideDetector.detect(
            bitmap = bitmap,
            diagnostic = diagnosticInput?.let {
                captureDiagnostics?.previewTap(it)
            },
            transferInputOwnership = transferInputOwnership,
            timing = timing
        )
    }

    fun prepareVerification(): Boolean {
        checkWorkerThread()
        if (closed.get()) return false
        return verificationDetector.initialize()
    }

    // ขนาดทดลองมีผลเฉพาะ block นี้บน worker
    // null หมายถึงต้นฉบับเฉพาะเมื่ออยู่ในขอบเขตทดลอง
    fun <T> withVerificationTestSize(
        longEdge: Int?,
        traceId: String,
        onFullResult: ((HandLandmarkerResult) -> Unit)? = null,
        block: () -> T
    ): T {
        checkWorkerThread()
        require(longEdge == null || longEdge > 0)

        val previousEdge = testLongEdge
        val previousTrace = testTraceId
        val previousObserver = testFullResult

        testLongEdge = longEdge
        testTraceId = traceId
        testFullResult = onFullResult

        return try {
            block()
        } finally {
            testLongEdge = previousEdge
            testTraceId = previousTrace
            testFullResult = previousObserver
        }
    }

    fun logVerificationStage(
        stage: String,
        startedAtNanos: Long
    ) {
        checkWorkerThread()

        val elapsedMs =
            (SystemClock.elapsedRealtimeNanos() - startedAtNanos) /
                    1_000_000.0

        Log.i(
            "HandVerifyTiming",
            "run=${testTraceId ?: "capture"} " +
                    "stage=$stage elapsedMs=$elapsedMs"
        )
    }

    fun detectForVerification(
        bitmap: Bitmap,
        stage: String = "full",
        diagnosticTap: HandDiagnosticTap? = null
    ): HandLandmarkerResult? {
        checkWorkerThread()
        if (closed.get()) return null

        if (!prepareVerification()) {
            Log.e(
                "HandDetectionCore",
                "เตรียมตัวตรวจยืนยันก่อนบันทึกไม่สำเร็จ"
            )
            return null
        }

        val maxLongEdge = if (testTraceId != null) {
            testLongEdge
        } else {
            CAPTURE_VERIFICATION_MAX_LONG_EDGE
        }

        val result = verificationDetector.detect(
            bitmap = bitmap,
            maxLongEdge = maxLongEdge,
            traceId = testTraceId,
            stage = stage,
            diagnostic = diagnosticTap ?: if (stage == "full") {
                if (testTraceId?.startsWith("jpeg-check-") == true) captureDiagnostics?.encodedInputTap()
                else captureDiagnosticInput?.let { captureDiagnostics?.stillTap(it) }
            } else {
                null
            }
        )
        if (testTraceId != null && stage == "full" && result != null) testFullResult?.invoke(result)
        return result
    }

    /** Same models, input sizes and pass order; only independent crop work overlaps. */
    internal fun detectVerificationBatch(requests: List<HandVerificationRequest>): List<HandLandmarkerResult?> {
        checkWorkerThread()
        check(!closed.get())
        require(requests.map { it.stage }.distinct().size == requests.size)
        check(prepareVerification()) { "เตรียมตัวตรวจยืนยันไม่สำเร็จ" }
        val edge = if (testTraceId != null) testLongEdge else CAPTURE_VERIFICATION_MAX_LONG_EDGE
        val trace = testTraceId
        val pool = verificationWork
        var interrupted = false
        val runtime = Runtime.getRuntime()
        val headroom = runtime.maxMemory() - (runtime.totalMemory() - runtime.freeMemory())
        val imageBudget = requests.map { it.estimatedBitmapBytes }.sortedDescending().take(2).sum()
        val enoughMemory = headroom >= imageBudget + 32L * 1024L * 1024L
        val useParallel = if (pool == null || !enoughMemory) false else {
            if (auxiliaryReady == null) auxiliaryReady = pool.prepare { auxiliaryDetector.initialize() }
            try {
                var ready = false
                while (true) {
                    try { ready = checkNotNull(auxiliaryReady).get(); break }
                    catch (_: InterruptedException) { interrupted = true }
                }
                ready
            } catch (error: java.util.concurrent.ExecutionException) {
                Log.w("HandVerifyTiming", "auxiliary unavailable; using serial checks", error)
                false
            }
        }
        fun run(request: HandVerificationRequest, detector: HandDetector): HandLandmarkerResult? {
            val input = request.acquire()
            return try {
                detector.detect(input, maxLongEdge = edge, traceId = trace, stage = request.stage)
            } finally { request.release(input) }
        }
        val start = SystemClock.elapsedRealtime()
        try {
            return if (useParallel) checkNotNull(pool).map(requests,
                caller = { run(it, verificationDetector) },
                auxiliary = { run(it, auxiliaryDetector) })
            else requests.map { run(it, verificationDetector) }
        } finally {
            if (interrupted) Thread.currentThread().interrupt()
            Log.i("HandVerifyTiming", "batchPasses=${requests.size} lanes=${if (useParallel) 2 else 1} " +
                "elapsedMs=${SystemClock.elapsedRealtime() - start}")
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return

        try {
            worker.execute {
                try {
                    try {
                        guideDetector.close()
                    } finally {
                        try { verificationDetector.close() }
                        finally {
                            verificationWork?.let { pool ->
                                try {
                                    if (auxiliaryReady != null) pool.prepare { auxiliaryDetector.close() }.get()
                                } finally { pool.close() }
                            }
                        }
                    }

                    captureDiagnosticInput = null

                    Log.i(
                        "HandDetectionCore",
                        "ปิดตัวตรวจจัดท่าและตัวตรวจยืนยันแล้ว"
                    )
                } catch (error: Exception) {
                    Log.e(
                        "HandDetectionCore",
                        "ปิดตัวตรวจส่วนกลางไม่สำเร็จ",
                        error
                    )
                }
            }
        } finally {
            worker.shutdown()
        }
    }

    private companion object {
        const val ENABLE_CAPTURE_DIAGNOSTICS = com.example.facehandscanner.BuildConfig.HAND_CAPTURE_DIAGNOSTICS
        const val CAPTURE_VERIFICATION_MAX_LONG_EDGE = 960
    }
}
