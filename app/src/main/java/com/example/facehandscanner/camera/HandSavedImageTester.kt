package com.example.facehandscanner.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.Log
import org.json.JSONObject
import org.json.JSONArray
import com.example.facehandscanner.core.HandDetectionCore
import com.example.facehandscanner.storage.SavedHandImage
import java.util.concurrent.ExecutionException
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

object HandSavedImageTester {
    private val nextOrder = java.util.concurrent.atomic.AtomicInteger(0)

    private data class Measurement(
        val edge: Int,
        val raw: JSONArray,
        val memory: JSONObject,
        val run: String,
        val verification: HandCaptureVerification,
        val verifyMs: Double,
        val detectCalls: Int
    )

    private data class TestOutput(
        val message: String,
        val debugImages: Pair<Bitmap, Bitmap>?
    )

    // Shared by the manual saved-image test and automatic JPEG acceptance.
    // verifyForCapture runs the full production checks and also works in Release.
    private fun verifyFullChecks(
        analyzer: HandFrameAnalyzer,
        bitmap: Bitmap,
        qualityReference: HandEncodedQualityReference? = null
    ): HandCaptureVerification = if(qualityReference!=null) analyzer.verifyEncodedCapture(bitmap,qualityReference)
    else analyzer.verifyForCapture(
        bitmap = bitmap
    )

    /** Synchronous: call directly on core.worker, never submit/get from that same worker. */
    internal fun verifyForStorage(
        context: Context,
        core: HandDetectionCore,
        pendingImage: SavedHandImage,
        sourceFrame: HandFrameResult,
        diagnosticRequestId: Long = 0L,
        onFailure: ((String) -> Unit)? = null,
        sourceBitmap: Bitmap? = null
    ): HandCaptureStatus {
        check(android.os.Looper.myLooper() != android.os.Looper.getMainLooper())
        check(core.prepareVerification()) { "เตรียมตรวจ JPEG ไม่สำเร็จ" }
        core.captureDiagnostics?.encodedFiles(diagnosticRequestId, pendingImage)
        fun reject(status: HandCaptureStatus, explanation: String): HandCaptureStatus {
            onFailure?.invoke("JPEG: $explanation")
            return status
        }
        val analyzer = HandFrameAnalyzer(
            context = context.applicationContext,
            core = core,
            onResult = {}
        )
        try {
            // Match the manual tester reference: long edge <= 640, full checks once.
            val options = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inScaled = false
            }
            val hand = checkNotNull(BitmapFactory.decodeFile(pendingImage.file.absolutePath, options)) {
                "เปิด JPEG ภาพมือเพื่อตรวจซ้ำไม่สำเร็จ"
            }
            val verification = try {
                check(hand.width == pendingImage.width && hand.height == pendingImage.height)
                val reference=try {HandEncodedQualityReference.fromSource(sourceFrame,hand.width,hand.height)}
                catch(_: IllegalArgumentException) {return reject(HandCaptureStatus.QUALITY_UNCERTAIN,"ขนาดหรือพิกัดไม่ตรงกับภาพก่อนครอป")}
                val checked = core.withVerificationTestSize(640, "jpeg-check-${pendingImage.file.name}") {
                    verifyFullChecks(analyzer, hand,reference)
                }
                core.captureDiagnostics?.encodedResult(diagnosticRequestId,"encoded_hand",checked)
                if (checked.status != HandCaptureStatus.PASSED_HAND_CHECKS) {
                    HandEncodedFailureEvidence.record(context,pendingImage.file,sourceFrame,checked)
                    HandRejectionEvidence.recordEncoded(context,sourceBitmap,pendingImage,sourceFrame,
                        checked.copy(requestId=diagnosticRequestId),"encoded_hand")
                    onFailure?.invoke(HandCaptureFailureExplanation.describe(checked,"JPEG ภาพมือ"))
                    core.captureDiagnostics?.compareSamePhoto(core,hand,diagnosticRequestId,"encoded_hand",640)
                }
                checked
            } finally {
                if (!hand.isRecycled) hand.recycle()
            }
            Log.i("HandSavedCheck", "stage=hand referenceEdge=640 " +
                    "status=${verification.status} side=${verification.frame.handSides}")
            if (verification.status != HandCaptureStatus.PASSED_HAND_CHECKS) {
                return verification.status
            }
            if (verification.frame.handCount != 1 ||
                verification.frame.handSides.singleOrNull() != pendingImage.side
            ) return reject(HandCaptureStatus.UNKNOWN_SIDE,"ข้างมือที่ตรวจจากไฟล์ไม่ตรงกับภาพต้นฉบับ")

            // A palm crop intentionally omits fingertips: do not require a full-hand pose on it.
            // Map the original verified landmarks into the exact saved palm JPEG coordinates.
            val savedPalm = pendingImage.palmImage ?: return reject(HandCaptureStatus.QUALITY_UNCERTAIN,"ไม่มีไฟล์ฝ่ามือสำหรับตรวจ")
            val palmRect = PalmImageCropper.palmBounds(sourceFrame)
            val sourcePoints = sourceFrame.handPoints.singleOrNull()
                ?: return reject(HandCaptureStatus.QUALITY_UNCERTAIN,"ไม่มีพิกัดต้นฉบับสำหรับตรวจฝ่ามือ")
            if (sourcePoints.size != 21) return reject(HandCaptureStatus.QUALITY_UNCERTAIN,"พิกัดต้นฉบับไม่ครบสำหรับตรวจฝ่ามือ")
            val palmPoints = sourcePoints.map {
                android.graphics.PointF(it.x - palmRect.left, it.y - palmRect.top)
            }
            val palm = checkNotNull(BitmapFactory.decodeFile(savedPalm.file.absolutePath, options)) {
                "เปิด JPEG ภาพฝ่ามือเพื่อตรวจซ้ำไม่สำเร็จ"
            }
            var palmDetail: String? = null
            val palmStatus = try {
                check(palm.width == savedPalm.width && palm.height == savedPalm.height)
                check(palm.width == palmRect.width() && palm.height == palmRect.height())
                val lighting = HandImageQualityRules.assessPalmLighting(palm, palmPoints)
                val detail = PalmDetailQuality.measure(palm, palmPoints)
                palmDetail="lighting=$lighting laplacianVariance=${detail?.laplacianVariance} " +
                    "contrast=${detail?.contrast} relativeDetail=${detail?.relativeDetail}"
                when {
                    lighting == null -> HandCaptureStatus.PALM_LIGHT_UNKNOWN
                    lighting != HandCaptureStatus.PASSED_HAND_CHECKS -> lighting
                    detail == null -> HandCaptureStatus.QUALITY_UNCERTAIN
                    !PalmDetailQuality.hasEnoughDetail(detail) -> HandCaptureStatus.IMAGE_UNCLEAR
                    else -> HandCaptureStatus.PASSED_HAND_CHECKS
                }
            } finally {
                if (!palm.isRecycled) palm.recycle()
            }
            Log.i("HandSavedCheck", "stage=palm status=$palmStatus file=${savedPalm.file.name}")
            core.captureDiagnostics?.encodedResult(diagnosticRequestId,"encoded_palm",
                HandCaptureVerification(sourceFrame,palmStatus,diagnosticRequestId,"palm_lighting_detail"))
            if (palmStatus != HandCaptureStatus.PASSED_HAND_CHECKS) {
                HandRejectionEvidence.recordEncoded(context,sourceBitmap,pendingImage,sourceFrame,
                    HandCaptureVerification(sourceFrame.copy(imageWidth=savedPalm.width,imageHeight=savedPalm.height,
                        handPoints=listOf(palmPoints)),palmStatus,diagnosticRequestId,"palm_lighting_detail",palmDetail),"encoded_palm")
                onFailure?.invoke("JPEG ฝ่ามือ: ${palmStatus.message}")
            }
            return palmStatus
        } finally {
            // Closing this analyzer does not close the shared core/models.
            analyzer.close()
        }
    }

    // detectionCore เป็นของหน้าที่เรียก และต้องปิดเมื่อหน้านั้นเลิกใช้งาน
    // ถ้าไม่ส่งมา ฟังก์ชันนี้จะสร้างและปิด Core ของตัวเอง
    suspend fun test(
        context: Context,
        savedImage: SavedHandImage,
        onDebugReady: ((Bitmap, Bitmap) -> Unit)? = null,
        detectionCore: HandDetectionCore? = null,
        repeatCount: Int = 1,
        onMeasurement: ((JSONObject) -> Unit)? = null
    ): String {
        require(repeatCount in 1..3) { "จำนวนรอบต้องอยู่ระหว่าง 1 ถึง 3" }

        val appContext = context.applicationContext
        val ownsCore = detectionCore == null
        val core = detectionCore ?: HandDetectionCore(appContext)
        val testJob: Job? = currentCoroutineContext()[Job]
        val pendingDebugImages = AtomicReference<Pair<Bitmap, Bitmap>?>(null)

        try {
            val output = withContext(Dispatchers.IO) {
                testJob?.ensureActive()

                val future = core.worker.submit<TestOutput> {
                    testJob?.ensureActive()
                    val prepareStartedAt = SystemClock.elapsedRealtime()
                    check(core.prepareVerification()) {
                        "เตรียมตัวตรวจยืนยันไม่สำเร็จ"
                    }
                    val prepareMs = SystemClock.elapsedRealtime() - prepareStartedAt
                    testJob?.ensureActive()

                    val decodeStartedAt = SystemClock.elapsedRealtime()
                    val options = BitmapFactory.Options().apply {
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    val bitmap = checkNotNull(
                        BitmapFactory.decodeFile(savedImage.file.absolutePath, options)
                    ) { "อ่านไฟล์ภาพไม่สำเร็จ" }
                    val decodeMs = SystemClock.elapsedRealtime() - decodeStartedAt

                    try {
                        val qualityReference=HandEncodedQualityReference.readFor(savedImage.file)
                        val analyzer = HandFrameAnalyzer(
                            context = appContext,
                            core = core,
                            onResult = {}
                        )

                        try {
                            val rounds = mutableListOf<String>()
                            var latestVerification: HandCaptureVerification? = null
                            val groups = HandSizeTestPlan.groups(bitmap.width, bitmap.height)
                            val edges = groups.map { checkNotNull(it.first()) }
                            val offset = nextOrder.getAndIncrement()
                            val warmupStartedAt = SystemClock.elapsedRealtimeNanos()
                            for (edge in HandSizeTestPlan.order(edges, offset, 0)) {
                                testJob?.ensureActive()
                                core.withVerificationTestSize(edge, "warmup-${savedImage.file.name}-$edge") {
                                    checkNotNull(core.detectForVerification(bitmap, "warmup_full"))
                                }
                            }
                            val warmupMs = (SystemClock.elapsedRealtimeNanos() - warmupStartedAt) / 1_000_000.0
                            val plan = JSONObject().put("phase", "plan").put("file", savedImage.file.name)
                                .put("groups", JSONArray(groups)).put("prepareMs", prepareMs).put("decodeMs", decodeMs)
                                .put("warmupMs", warmupMs).put("warmupExcluded", true)
                                .put("originalBytes", bitmap.allocationByteCount)
                                .put("device", "${android.os.Build.MANUFACTURER}/${android.os.Build.MODEL}")
                                .put("sdk", android.os.Build.VERSION.SDK_INT)
                            Log.i("HandSizeTest", plan.toString()); onMeasurement?.invoke(plan)
                            repeat(repeatCount) { index ->
                                testJob?.ensureActive()
                                val order = HandSizeTestPlan.order(edges, offset, index)
                                Log.i("HandSizeTest", "phase=order file=${savedImage.file.name} round=${index+1} order=$order")
                                val measurements = order.map { candidate ->
                                    val edge = checkNotNull(candidate)
                                    testJob?.ensureActive()
                                    val run = "${savedImage.file.name}-${SystemClock.elapsedRealtimeNanos()}-$edge"
                                    var raw = JSONArray()
                                    val pssBefore = HandTestMemory.pssKb()
                                    val memory = HandTestMemory()
                                    Log.i("HandSizeTest", "phase=begin run=$run edge=$edge")
                                    val startedAt = SystemClock.elapsedRealtimeNanos()
                                    val verification: HandCaptureVerification
                                    val elapsed: Double
                                    try {
                                        verification = core.withVerificationTestSize(edge, run, onFullResult = { result ->
                                            raw = JSONArray(result.landmarks().indices.map { hand ->
                                                val category = result.handedness().getOrNull(hand)?.maxByOrNull { it.score() }
                                                val side = HandSideRules.classify(category?.categoryName(), category?.score() ?: Float.NaN)
                                                val pose = result.worldLandmarks().getOrNull(hand)?.let {
                                                    HandPoseRules.classify(it, diagnosticTag = "HandSizePose",
                                                        imagePoints = result.landmarks()[hand],
                                                        imageWidth = bitmap.width, imageHeight = bitmap.height)
                                                } ?: HandPose.UNKNOWN
                                                val facing = HandFacingRules.measureImage(result.landmarks()[hand], bitmap.width, bitmap.height)
                                                JSONObject().put("label", category?.categoryName()).put("score", category?.score()?.toDouble())
                                                    .put("side", side.name).put("poseActive", pose.name)
                                                    .put("facingScore", facing?.takeIf { it.isFinite() }?.toDouble() ?: JSONObject.NULL)
                                                    .put("facing", HandFacingRules.classify(facing, side).name)
                                            })
                                        }) {
                                            verifyFullChecks(analyzer, bitmap,qualityReference)
                                        }
                                        elapsed = (SystemClock.elapsedRealtimeNanos() - startedAt) / 1_000_000.0
                                    } finally { memory.close() }
                                    val allocations = JSONObject().put("pssBeforeKb", pssBefore).put("pssAfterKb", HandTestMemory.pssKb())
                                        .put("javaBeforeBytes", memory.javaBefore).put("javaSampledPeakBytes", memory.javaPeak)
                                        .put("nativeBeforeBytes", memory.nativeBefore).put("nativeSampledPeakBytes", memory.nativePeak)
                                        .put("allocationSamplePeriodMs", 20).put("peakPssMeasured", false)
                                    testJob?.ensureActive()
                                    Measurement(edge, raw, allocations, run, verification, elapsed, analyzer.lastVerificationDetectCalls)
                                }
                                val reference = measurements.single { it.edge == edges.first() }.verification
                                latestVerification = reference
                                for ((position, m) in measurements.withIndex()) {
                                    val v = m.verification
                                    val f = v.frame
                                    val referenceRaw = measurements.single { it.edge == edges.first() }.raw
                                    val same = !f.error && !reference.frame.error && v.status == reference.status &&
                                            f.handCount == reference.frame.handCount && f.handSides == reference.frame.handSides &&
                                            f.handPoses == reference.frame.handPoses && f.handFacings == reference.frame.handFacings
                                    val classification = { array: JSONArray -> (0 until array.length()).map { j ->
                                        val item = array.getJSONObject(j)
                                        "${item.getString("side")}:${item.getString("poseActive")}:${item.getString("facing")}"
                                    }.sorted() }
                                    val sameRaw = classification(m.raw) == classification(referenceRaw)
                                    val dangerous = v.status == HandCaptureStatus.PASSED_HAND_CHECKS && reference.status != v.status
                                    val (dw, dh) = HandSizeTestPlan.dimensions(bitmap.width, bitmap.height, m.edge)
                                    val row = JSONObject().put("phase", "measurement").put("run", m.run)
                                        .put("file", savedImage.file.name).put("round", index+1).put("position", position)
                                        .put("edge", m.edge).put("aliases", JSONArray(groups.single { it.first() == m.edge }))
                                        .put("originalWidth", bitmap.width).put("originalHeight", bitmap.height)
                                        .put("detectWidth", dw).put("detectHeight", dh).put("detectBitmapBytes", dw.toLong()*dh*4)
                                        .put("verifyMs", m.verifyMs).put("detectCalls", m.detectCalls)
                                        .put("status", v.status.name).put("hands", f.handCount).put("rawFull", m.raw)
                                        .put("sides", JSONArray(f.handSides.map { it.name })).put("poses", JSONArray(f.handPoses.map { it.name }))
                                        .put("facings", JSONArray(f.handFacings.map { it.name }))
                                        .put("sameDecisionAs640", same).put("sameRawAs640", sameRaw).put("dangerousPass", dangerous)
                                        .put("memory", m.memory).put("fullChecks", true).put("mode", "IMAGE")
                                        .put("device", "${android.os.Build.MANUFACTURER}/${android.os.Build.MODEL}")
                                    Log.i("HandSizeTest", row.toString()); onMeasurement?.invoke(row)
                                    rounds.add("รอบ ${index+1} • ${m.edge} ($dw×$dh): ${v.status} — ${m.verifyMs.toLong()} ms; " +
                                            "Detect=${m.detectCalls}; ตรง640=$same; ข้าง/ท่า/กางนิ้วตรง640=$sameRaw; ผ่านเพิ่ม=$dangerous")
                                }
                            }

                            val verification = checkNotNull(latestVerification)
                            val frame = verification.frame
                            // คะแนนนี้เป็นข้อมูลวิเคราะห์ ไม่ใช้เปลี่ยนผลอนุมัติ
                            val sharpness = HandSharpnessMeter.measure(bitmap, frame)

                            val debugImages = if (onDebugReady != null && sharpness != null) {
                                testJob?.ensureActive()
                                HandSharpnessMeter.logFingerEdges(bitmap, frame)
                                HandSharpnessMeter.createDebugImages(bitmap, frame)
                                    ?.also { pendingDebugImages.set(it) }
                            } else {
                                null
                            }

                            val message = buildList {
                                add("ไฟล์: ${savedImage.file.name}")
                                add("ขนาดภาพ: ${bitmap.width} × ${bitmap.height}")
                                add("เตรียมโมเดล: $prepareMs ms")
                                add("อ่านไฟล์: $decodeMs ms")
                                add("อุ่นโมเดล: $warmupMs ms (ไม่รวมในเวลาตรวจ)")
                                add("เทียบด้านยาว 640 / 480 / 320 / 256 / 224 / 192 โดยไม่ขยายภาพเล็ก")
                                add("ตรวจครบขั้นทุกขนาด ภาพคุณภาพใช้ต้นฉบับ ลำดับขนาดสลับแต่ละรอบ")
                                addAll(rounds)
                                add("ผลตรงวิธีเดิมไม่ใช่คำยืนยันความถูกต้องทุกภาพ")
                                add("ผ่านเพิ่มจาก 640 ต้องตรวจภาพจริงประกอบ ห้ามถือว่าถูกต้องจากความตรงกันเพียงอย่างเดียว")
                                add("ไม่มีการบันทึกซ้ำหรือเปลี่ยนวิธีถ่ายจริง วิธีถ่ายจริงยังตรวจครบขั้น")
                                add("รุ่นเครื่อง: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
                                add("ผลกฎมือวิธีเดิม: ${verification.status.message}")
                                add("จำนวนมือที่ตรวจพบ: ${frame.handCount}")
                                add("ข้างมือ: ${frame.handSides}")
                                add("ท่ามือ: ${frame.handPoses}")
                                add("ด้านมือ: ${frame.handFacings}")
                                add("วิธีวัดข้อมูลเพิ่มเติม: palm_v3")
                                add("คะแนนรายละเอียด: ${sharpness ?: "วัดไม่ได้"}")
                            }.joinToString("\n")

                            TestOutput(message, debugImages)
                        } finally {
                            analyzer.close()
                        }
                    } finally {
                        if (!bitmap.isRecycled) bitmap.recycle()
                    }
                }

                try {
                    future.get()
                } catch (error: ExecutionException) {
                    // ส่งข้อผิดพลาดจริงกลับให้หน้าจอ รวมถึงการยกเลิก coroutine
                    throw (error.cause ?: error)
                }
            }

            val debugImages = output.debugImages
            if (debugImages != null && onDebugReady != null) {
                withContext(Dispatchers.Main) {
                    onDebugReady(debugImages.first, debugImages.second)
                    // callback รับเป็นเจ้าของภาพหลังทำงานสำเร็จ
                    pendingDebugImages.set(null)
                }
            }
            return output.message
        } finally {
            // รวมกรณีออกจากหน้าจอระหว่างรอส่งภาพวิเคราะห์
            pendingDebugImages.getAndSet(null)?.let { images ->
                if (!images.first.isRecycled) images.first.recycle()
                if (!images.second.isRecycled) images.second.recycle()
            }
            if (ownsCore) core.close()
        }
    }
}
