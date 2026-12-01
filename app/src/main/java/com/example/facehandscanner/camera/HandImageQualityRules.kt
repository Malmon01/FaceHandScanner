package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.os.SystemClock
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt

object HandImageQualityRules {

    // เกณฑ์ขอบนิ้วเดิม
    private const val MIN_CLEAR_EDGE_STRENGTH = 12.0
    private const val MAX_CLEAR_EDGE_WIDTH = 4.5
    private const val MIN_UNCLEAR_EDGE_WIDTH = 5.0
    private const val REQUIRED_FINGERS = 3
    // Support samples for smoothing and measuring BOTH sides of an edge near the
    // search boundary. They do not enlarge the candidate/search interval.
    private const val EDGE_SUPPORT_SAMPLES = 4

    // การวัดแสงกลางฝ่ามือ
    private const val PALM_LIGHT_GRID = 32
    private const val DARK_PIXEL_LEVEL = 60
    private const val BRIGHT_PIXEL_LEVEL = 245

    // เกณฑ์ทดลอง ต้องเข้าเงื่อนไขทั้งสองข้อพร้อมกัน
    private const val EXCESSIVE_BRIGHTNESS_MEAN = 230.0
    private const val EXCESSIVE_BRIGHT_PIXEL_RATIO = 0.50

    private data class EdgeReading(
        val name: String,
        val width: Int,
        val strength: Double,
        val recovered: Boolean = false
    )

    private data class DebugLine(
        val number: Int,
        val startX: Float,
        val startY: Float,
        val endX: Float,
        val endY: Float,
        val centerX: Float,
        val centerY: Float,
        var edgeX: Float? = null,
        var edgeY: Float? = null,
        var width: Int? = null,
        var strength: Double? = null,
        var recovered: Boolean = false
    )

    // เรียกบน worker ในขั้นตรวจยืนยันเท่านั้น
    fun assess(
        bitmap: Bitmap,
        frame: HandFrameResult,
        debugDirectory: File? = null,
        onEvidence: ((HandCaptureStatus, String) -> Unit)? = null
    ): HandCaptureStatus = assessInternal(bitmap,frame,debugDirectory,onEvidence,null)

    internal fun assessEncoded(bitmap: Bitmap,detected: HandFrameResult,reference: HandEncodedQualityReference,
                               onEvidence: ((HandCaptureStatus,String)->Unit)?=null): HandCaptureStatus {
        if(!reference.matchesDetected(detected)) {
            val detail="paired_crop_quality_v1: พิกัดหรือข้างมือ JPEG ไม่ตรงกับภาพก่อนครอป"
            Log.i("HandImageQuality",detail)
            runCatching {onEvidence?.invoke(HandCaptureStatus.QUALITY_UNCERTAIN,detail)}
            return HandCaptureStatus.QUALITY_UNCERTAIN
        }
        Log.i("HandSavedQuality","profile=paired_crop_quality_v1 sampleStep=${reference.sampleStep} dimensions=${bitmap.width}x${bitmap.height}")
        return assessInternal(bitmap,reference.frame,null,{status,detail ->
            onEvidence?.invoke(status,"paired_crop_quality_v1 sampleStep=${reference.sampleStep} | $detail")
        },reference.sampleStep)
    }

    private fun assessInternal(
        bitmap: Bitmap,
        frame: HandFrameResult,
        debugDirectory: File?,
        onEvidence: ((HandCaptureStatus, String) -> Unit)?,
        sourceSampleStep: Double?
    ): HandCaptureStatus {
        val lines = mutableListOf<DebugLine>()
        val skipped = mutableListOf<String>()
        val evaluateAll = com.example.facehandscanner.BuildConfig.DEBUG && DebugEvaluateAll.enabled
        var firstFailure: Pair<HandCaptureStatus, String>? = null

        fun finish(
            status: HandCaptureStatus,
            detail: String
        ): HandCaptureStatus {
            Log.i(
                "HandImageQuality",
                "status=${status} | ${detail}"
            )
            // Reporting cannot alter the production quality decision.
            runCatching { onEvidence?.invoke(status, detail) }

            if (
                status == HandCaptureStatus.QUALITY_UNCERTAIN &&
                debugDirectory != null &&
                !bitmap.isRecycled &&
                lines.isNotEmpty()
            ) {
                try {
                    saveDebugImage(
                        bitmap = bitmap,
                        lines = lines,
                        directory = debugDirectory,
                        report = "status=${status}\n${detail}"
                    )
                } catch (error: Exception) {
                    Log.w(
                        "HandImageQuality",
                        "เก็บภาพตรวจสอบไม่สำเร็จ",
                        error
                    )
                }
            }

            return status
        }

        if (
            bitmap.isRecycled ||
            bitmap.width != frame.imageWidth ||
            bitmap.height != frame.imageHeight
        ) {
            return finish(
                HandCaptureStatus.QUALITY_UNCERTAIN,
                "ภาพหรือขนาดภาพไม่พร้อม"
            )
        }

        val points = frame.handPoints.singleOrNull()

        if (
            frame.handCount != 1 ||
            points == null ||
            points.size != 21 ||
            points.any {
                !it.x.isFinite() || !it.y.isFinite()
            }
        ) {
            return finish(
                HandCaptureStatus.QUALITY_UNCERTAIN,
                "ข้อมูลจุดมือไม่ครบ"
            )
        }

        val imageWidth = bitmap.width
        val imageHeight = bitmap.height
        val step = sourceSampleStep ?: (minOf(imageWidth, imageHeight) / 480.0)

        val palmWidth = hypot(
            (points[17].x - points[5].x).toDouble(),
            (points[17].y - points[5].y).toDouble()
        )

        if (
            !palmWidth.isFinite() ||
            step <= 0.0 ||
            palmWidth / step < 48.0
        ) {
            return finish(
                HandCaptureStatus.QUALITY_UNCERTAIN,
                "ฝ่ามือเล็กเกินไปสำหรับวัดคุณภาพ"
            )
        }

        val palmLighting = assessPalmLighting(
            bitmap = bitmap,
            points = points
        )

        // Unknown light cannot authorize storing a palm for downstream analysis.
        if (palmLighting != HandCaptureStatus.PASSED_HAND_CHECKS) {
            val status = palmLighting ?: HandCaptureStatus.PALM_LIGHT_UNKNOWN
            val detail = "วิธี=palm_light_v3 | แสงฝ่ามือไม่ผ่านหรือวัดไม่ได้"
            if (!evaluateAll) return finish(status, detail)
            firstFailure = status to detail
            Log.i("HandImageQuality", "event=evaluate_all_soft_fail stage=light status=$status detail=$detail")
        }

        val palmDetail = PalmDetailQuality.measure(bitmap, points)
        if (palmDetail == null) {
            val status = HandCaptureStatus.QUALITY_UNCERTAIN
            val detail = "วัดรายละเอียดฝ่ามือไม่ได้"
            if (!evaluateAll) return finish(status, detail)
            if (firstFailure == null) firstFailure = status to detail
            Log.i("HandImageQuality", "event=evaluate_all_soft_fail stage=palm_detail status=$status detail=$detail")
        } else if (!PalmDetailQuality.hasEnoughDetail(palmDetail)) {
            val status = HandCaptureStatus.IMAGE_UNCLEAR
            val detail = "รายละเอียดฝ่ามือไม่พอ variance=${palmDetail.laplacianVariance} " +
                "contrast=${palmDetail.contrast} detailContrast=${palmDetail.detailContrast} relativeDetail=${palmDetail.relativeDetail}"
            if (!evaluateAll) return finish(status, detail)
            if (firstFailure == null) firstFailure = status to detail
            Log.i("HandImageQuality", "event=evaluate_all_soft_fail stage=palm_detail status=$status detail=$detail")
        }


        // Lighting and palm detail passed; finger-edge checks remain required.
        val names = listOf("ชี้", "กลาง", "นาง", "ก้อย")
        val pipIndices = listOf(6, 10, 14, 18)

        val radius = (palmWidth / step * 0.22)
            .toInt()
            .coerceIn(8, 48)

        // อ่านเฉพาะพื้นที่ที่แนววัดขอบนิ้วต้องใช้
        var minSampleX = Double.POSITIVE_INFINITY
        var minSampleY = Double.POSITIVE_INFINITY
        var maxSampleX = Double.NEGATIVE_INFINITY
        var maxSampleY = Double.NEGATIVE_INFINITY

        for (pipIndex in pipIndices) {
            val a = points[pipIndex]
            val b = points[pipIndex + 1]

            val dx = (b.x - a.x).toDouble()
            val dy = (b.y - a.y).toDouble()
            val length = hypot(dx, dy)

            if (
                !length.isFinite() ||
                length / step < 3.0
            ) {
                continue
            }

            val alongX = dx / length
            val alongY = dy / length
            val centerX = (a.x.toDouble() + b.x) * 0.5
            val centerY = (a.y.toDouble() + b.y) * 0.5
            val reach = (radius + EDGE_SUPPORT_SAMPLES) * step

            val extentX =
                abs(alongY) * reach +
                        abs(alongX) * 2.0 * step

            val extentY =
                abs(alongX) * reach +
                        abs(alongY) * 2.0 * step

            minSampleX = minOf(
                minSampleX,
                centerX - extentX
            )
            minSampleY = minOf(
                minSampleY,
                centerY - extentY
            )
            maxSampleX = maxOf(
                maxSampleX,
                centerX + extentX
            )
            maxSampleY = maxOf(
                maxSampleY,
                centerY + extentY
            )
        }

        val hasSampleBounds =
            minSampleX.isFinite() &&
                    minSampleY.isFinite() &&
                    maxSampleX.isFinite() &&
                    maxSampleY.isFinite()

        val pixelLeft = if (hasSampleBounds) {
            floor(minSampleX - 1.0)
                .coerceIn(
                    0.0,
                    (imageWidth - 1).toDouble()
                )
                .toInt()
        } else {
            0
        }

        val pixelTop = if (hasSampleBounds) {
            floor(minSampleY - 1.0)
                .coerceIn(
                    0.0,
                    (imageHeight - 1).toDouble()
                )
                .toInt()
        } else {
            0
        }

        val pixelRight = if (hasSampleBounds) {
            (ceil(maxSampleX + 1.0) + 2.0)
                .coerceIn(
                    (pixelLeft + 1).toDouble(),
                    imageWidth.toDouble()
                )
                .toInt()
        } else {
            imageWidth
        }

        val pixelBottom = if (hasSampleBounds) {
            (ceil(maxSampleY + 1.0) + 2.0)
                .coerceIn(
                    (pixelTop + 1).toDouble(),
                    imageHeight.toDouble()
                )
                .toInt()
        } else {
            imageHeight
        }

        val pixelWidth = pixelRight - pixelLeft
        val pixelHeight = pixelBottom - pixelTop
        val pixels = IntArray(pixelWidth * pixelHeight)

        bitmap.getPixels(
            pixels,
            0,
            pixelWidth,
            pixelLeft,
            pixelTop,
            pixelWidth,
            pixelHeight
        )

        Log.i(
            "HandImageQuality",
            "pixelRead=${pixelWidth}x${pixelHeight} " +
                    "source=${imageWidth}x${imageHeight} " +
                    "bytes=${pixels.size.toLong() * 4L}"
        )

        fun grayAt(x: Double, y: Double): Double? {
            if (
                !x.isFinite() ||
                !y.isFinite() ||
                x < 0.0 ||
                y < 0.0 ||
                x >= imageWidth - 1 ||
                y >= imageHeight - 1
            ) {
                return null
            }

            val ix = floor(x).toInt()
            val iy = floor(y).toInt()
            val fx = x - ix
            val fy = y - iy

            fun gray(px: Int, py: Int): Double {
                val color = pixels[
                    (py - pixelTop) * pixelWidth +
                            (px - pixelLeft)
                ]

                return 0.299 * ((color ushr 16) and 255) +
                        0.587 * ((color ushr 8) and 255) +
                        0.114 * (color and 255)
            }

            val upper =
                gray(ix, iy) * (1.0 - fx) +
                        gray(ix + 1, iy) * fx

            val lower =
                gray(ix, iy + 1) * (1.0 - fx) +
                        gray(ix + 1, iy + 1) * fx

            return upper * (1.0 - fy) + lower * fy
        }

        val weights = doubleArrayOf(
            1.0, 4.0, 6.0, 4.0, 1.0
        )

        val readings = mutableListOf<EdgeReading>()

        for ((fingerIndex, pipIndex) in pipIndices.withIndex()) {
            val name = names[fingerIndex]
            val a = points[pipIndex]
            val b = points[pipIndex + 1]

            val dx = (b.x - a.x).toDouble()
            val dy = (b.y - a.y).toDouble()
            val length = hypot(dx, dy)

            if (
                !length.isFinite() ||
                length / step < 3.0
            ) {
                skipped.add(
                    "${name}: ช่วงข้อนิ้วสั้นเกินไป"
                )
                continue
            }

            val alongX = dx / length
            val alongY = dy / length
            val crossX = -alongY
            val crossY = alongX
            val centerX = (a.x.toDouble() + b.x) * 0.5
            val centerY = (a.y.toDouble() + b.y) * 0.5
            val reach = radius * step

            val debugLine = DebugLine(
                number = fingerIndex + 1,
                startX = (centerX - crossX * reach).toFloat(),
                startY = (centerY - crossY * reach).toFloat(),
                endX = (centerX + crossX * reach).toFloat(),
                endY = (centerY + crossY * reach).toFloat(),
                centerX = centerX.toFloat(),
                centerY = centerY.toFloat()
            )

            lines.add(debugLine)

            val profileCenter = radius + EDGE_SUPPORT_SAMPLES
            val profile = DoubleArray(profileCenter * 2 + 1)
            var valid = true

            for (i in profile.indices) {
                val offset = (i - profileCenter) * step
                var sum = 0.0

                for (shift in -2..2) {
                    val value = grayAt(
                        centerX + crossX * offset +
                                alongX * shift * step,
                        centerY + crossY * offset +
                                alongY * shift * step
                    )

                    if (value == null) {
                        valid = false
                        break
                    }

                    sum += value
                }

                if (!valid) break

                profile[i] = sum / 5.0
            }

            if (!valid) {
                skipped.add(
                    "${name}: แนววัดบางส่วนอยู่นอกภาพ"
                )
                continue
            }

            val smooth = DoubleArray(profile.size) { i ->
                var sum = 0.0

                for (offset in -2..2) {
                    val index = (i + offset)
                        .coerceIn(0, profile.lastIndex)

                    sum += profile[index] * weights[offset + 2]
                }

                sum / 16.0
            }

            val gradient = DoubleArray(profile.size)

            for (i in 1 until profile.lastIndex) {
                gradient[i] =
                    abs(smooth[i + 1] - smooth[i - 1]) / 2.0
            }

            val candidates = (EDGE_SUPPORT_SAMPLES + 3 until profile.size - EDGE_SUPPORT_SAMPLES - 3)
                .filter {
                    abs(it - profileCenter) >= 3
                }

            val strongestPeak = candidates.maxByOrNull {
                gradient[it]
            }

            if (strongestPeak == null) {
                skipped.add(
                    "${name}: ไม่มีตำแหน่งขอบให้วัด"
                )
                continue
            }

            val strongestStrength = gradient[strongestPeak]

            if (
                !strongestStrength.isFinite() ||
                strongestStrength < 1.0
            ) {
                skipped.add(
                    "${name}: ขอบจางเกินไป"
                )
                continue
            }

            fun boundsAt(candidate: Int): Pair<Int, Int> {
                val halfPeak = gradient[candidate] * 0.5
                var left = candidate
                var right = candidate

                while (
                    left > 0 &&
                    gradient[left - 1] >= halfPeak
                ) {
                    left--
                }

                while (
                    right < gradient.lastIndex &&
                    gradient[right + 1] >= halfPeak
                ) {
                    right++
                }

                return left to right
            }

            var peak = strongestPeak
            var bounds = boundsAt(peak)
            var recovered = false

            if (
                bounds.first <= 1 ||
                bounds.second >= gradient.lastIndex - 1
            ) {
                val replacement = candidates
                    .filter { candidate ->
                        candidate != strongestPeak &&
                                gradient[candidate].isFinite() &&
                                gradient[candidate] >=
                                maxOf(1.0, strongestStrength * 0.5) &&
                                gradient[candidate] >=
                                gradient[candidate - 1] &&
                                gradient[candidate] >=
                                gradient[candidate + 1]
                    }
                    .sortedByDescending {
                        gradient[it]
                    }
                    .firstOrNull { candidate ->
                        val candidateBounds = boundsAt(candidate)

                        candidateBounds.first > 1 &&
                                candidateBounds.second <
                                gradient.lastIndex - 1
                    }

                if (replacement == null) {
                    skipped.add(
                        "${name}: วัดความกว้างขอบไม่ครบ" +
                                "และไม่มีขอบสำรองที่ใช้ได้"
                    )
                    continue
                }

                peak = replacement
                bounds = boundsAt(peak)
                recovered = true
            }

            val left = bounds.first
            val right = bounds.second
            val strength = gradient[peak]
            val offset = (peak - profileCenter) * step

            debugLine.edgeX =
                (centerX + crossX * offset).toFloat()

            debugLine.edgeY =
                (centerY + crossY * offset).toFloat()

            debugLine.strength = strength

            val edgeWidth = right - left + 1

            debugLine.width = edgeWidth
            debugLine.recovered = recovered

            Log.i(
                "HandImageQuality",
                "ขอบที่เลือก: นิ้ว=${name}, " +
                        "x=${debugLine.edgeX}, " +
                        "y=${debugLine.edgeY}, " +
                        "ห่างแนวกลาง=${peak - profileCenter}, " +
                        "รัศมี=${radius}, supportSamples=$EDGE_SUPPORT_SAMPLES, recovered=${recovered}, " +
                        "originalStrength=${strongestStrength.toFloat()}"
            )

            readings.add(
                EdgeReading(
                    name = name,
                    width = edgeWidth,
                    strength = strength,
                    recovered = recovered
                )
            )
        }

        // ขอบสำรองไม่สามารถเพิ่มคะแนนให้ภาพผ่านได้
        val clearCount = readings.count {
            !it.recovered &&
                    it.width <= MAX_CLEAR_EDGE_WIDTH &&
                    it.strength >= MIN_CLEAR_EDGE_STRENGTH
        }

        val unclearCount = readings.count {
            it.width >= MIN_UNCLEAR_EDGE_WIDTH &&
                    it.strength < MIN_CLEAR_EDGE_STRENGTH
        }

        val measuredDetail = readings.joinToString(" / ") {
            "${it.name}: กว้าง=${it.width}, " +
                    "แรงขอบ=${it.strength.toFloat()}, " +
                    "สำรอง=${it.recovered}"
        }

        val detail =
            "วิธี=edge_support_v2 | นิ้วผ่าน=${clearCount}, " +
                    "นิ้วรายละเอียดต่ำ=${unclearCount} | " +
                    "วัดได้=${readings.size}/4 | " +
                    "${measuredDetail} | ข้าม: " +
                    skipped.joinToString(" / ").ifEmpty {
                        "ไม่มี"
                    }

        val status = when {
            readings.size < REQUIRED_FINGERS ->
                HandCaptureStatus.QUALITY_UNCERTAIN

            clearCount >= REQUIRED_FINGERS ->
                HandCaptureStatus.PASSED_HAND_CHECKS

            unclearCount >= REQUIRED_FINGERS ->
                HandCaptureStatus.IMAGE_UNCLEAR

            else ->
                HandCaptureStatus.QUALITY_UNCERTAIN
        }

        if (evaluateAll && firstFailure != null) {
            Log.i("HandImageQuality", "status=$status | $detail")
            return finish(firstFailure.first, firstFailure.second)
        }
        return finish(status, detail)
    }

    /** Measure original or encoded palm pixels; null means unavailable, never a pass. */
    fun assessPalmLighting(
        bitmap: Bitmap,
        points: List<PointF>
    ): HandCaptureStatus? {
        val startedAt = SystemClock.elapsedRealtimeNanos()

        try {
            if (bitmap.isRecycled || points.size != 21 ||
                points.any { !it.x.isFinite() || !it.y.isFinite() }) return null
            val wrist = points[0]
            val indexBase = points[5]
            val littleBase = points[17]

            val acrossX =
                littleBase.x.toDouble() - indexBase.x.toDouble()

            val acrossY =
                littleBase.y.toDouble() - indexBase.y.toDouble()

            val topX =
                (indexBase.x.toDouble() + littleBase.x.toDouble()) *
                        0.5

            val topY =
                (indexBase.y.toDouble() + littleBase.y.toDouble()) *
                        0.5

            val downX = wrist.x.toDouble() - topX
            val downY = wrist.y.toDouble() - topY

            val palmWidth = hypot(acrossX, acrossY)
            val palmHeight = hypot(downX, downY)

            if (
                !palmWidth.isFinite() ||
                !palmHeight.isFinite() ||
                palmWidth <= 0.0 ||
                palmHeight <= 0.0
            ) {
                Log.i(
                    "PalmLighting",
                    "method=palm_light_v3 available=false " +
                            "reason=invalid_axes decisionApplied=false"
                )
                return null
            }

            val area = abs(
                acrossX * downY - acrossY * downX
            )

            val separation = area / (palmWidth * palmHeight)

            if (!separation.isFinite() || separation < 0.25) {
                Log.i(
                    "PalmLighting",
                    "method=palm_light_v3 available=false " +
                            "reason=degenerate_region decisionApplied=false"
                )
                return null
            }

            val sampleCount = PALM_LIGHT_GRID * PALM_LIGHT_GRID
            val sampleX = IntArray(sampleCount)
            val sampleY = IntArray(sampleCount)

            for (y in 0 until PALM_LIGHT_GRID) {
                val v =
                    0.18 + 0.64 * y / (PALM_LIGHT_GRID - 1)

                val halfWidth = 0.30 * (1.0 - 0.5 * v)

                for (x in 0 until PALM_LIGHT_GRID) {
                    val u = (
                            2.0 * x / (PALM_LIGHT_GRID - 1) - 1.0
                            ) * halfWidth

                    val px = topX + downX * v + acrossX * u
                    val py = topY + downY * v + acrossY * u

                    if (
                        !px.isFinite() ||
                        !py.isFinite() ||
                        px < 0.0 ||
                        py < 0.0 ||
                        px > bitmap.width - 1.0 ||
                        py > bitmap.height - 1.0
                    ) {
                        Log.i(
                            "PalmLighting",
                            "method=palm_light_v3 available=false " +
                                    "reason=region_outside_image " +
                                    "decisionApplied=false"
                        )
                        return null
                    }

                    val position = y * PALM_LIGHT_GRID + x

                    sampleX[position] = px.roundToInt()
                    sampleY[position] = py.roundToInt()
                }
            }

            val histogram = IntArray(256)
            var total = 0L
            var darkCount = 0
            var brightCount = 0

            for (i in 0 until sampleCount) {
                val color = bitmap.getPixel(
                    sampleX[i],
                    sampleY[i]
                )

                val luminance = (
                        0.299 * ((color ushr 16) and 255) +
                                0.587 * ((color ushr 8) and 255) +
                                0.114 * (color and 255)
                        ).roundToInt().coerceIn(0, 255)

                histogram[luminance]++
                total += luminance.toLong()

                if (luminance <= DARK_PIXEL_LEVEL) {
                    darkCount++
                }

                if (luminance >= BRIGHT_PIXEL_LEVEL) {
                    brightCount++
                }
            }

            fun percentile(fraction: Double): Int {
                val target = ceil(sampleCount * fraction)
                    .toInt()
                    .coerceIn(1, sampleCount)

                var accumulated = 0

                for (level in histogram.indices) {
                    accumulated += histogram[level]

                    if (accumulated >= target) {
                        return level
                    }
                }

                return 255
            }

            val mean = total.toDouble() / sampleCount
            val median = percentile(0.50)
            val p10 = percentile(0.10)
            val p90 = percentile(0.90)
            val darkRatio = darkCount.toDouble() / sampleCount
            val brightRatio = brightCount.toDouble() / sampleCount

            val lighting = HandLightingRules.assess(mean, median.toDouble(), darkRatio, brightRatio,
                EXCESSIVE_BRIGHTNESS_MEAN, EXCESSIVE_BRIGHT_PIXEL_RATIO)
            val blocked = lighting != HandCaptureStatus.PASSED_HAND_CHECKS
            val lightingStatus = lighting.name

            val elapsedMs = (
                    SystemClock.elapsedRealtimeNanos() - startedAt
                    ) / 1_000_000.0

            Log.i(
                "PalmLighting",
                "method=palm_light_v3 available=true " +
                        "source=${bitmap.width}x${bitmap.height} " +
                        "samples=${sampleCount} " +
                        "mean=${mean.toFloat()} " +
                        "median=${median} " +
                        "p10=${p10} p90=${p90} " +
                        "darkRatio=${darkRatio.toFloat()} " +
                        "brightRatio=${brightRatio.toFloat()} " +
                        "meanLimit=${EXCESSIVE_BRIGHTNESS_MEAN} " +
                        "brightRatioLimit=${EXCESSIVE_BRIGHT_PIXEL_RATIO} " +
                        "lightingStatus=${lightingStatus} " +
                        "blocked=${blocked} " +
                        "elapsedMs=${elapsedMs.toFloat()} " +
                        "decisionApplied=true"
            )

            return lighting
        } catch (error: Exception) {
            Log.w(
                "PalmLighting",
                "method=palm_light_v3 available=false " +
                        "reason=read_failed decisionApplied=false",
                error
            )

            return null
        }
    }

    private fun saveDebugImage(
        bitmap: Bitmap,
        lines: List<DebugLine>,
        directory: File,
        report: String
    ) {
        check(directory.isDirectory || directory.mkdirs()) {
            "สร้างโฟลเดอร์ภาพตรวจสอบไม่สำเร็จ"
        }

        val annotated = checkNotNull(
            bitmap.copy(Bitmap.Config.ARGB_8888, true)
        ) {
            "สร้างสำเนาภาพตรวจสอบไม่สำเร็จ"
        }

        try {
            val canvas = Canvas(annotated)

            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = maxOf(2f, bitmap.width / 240f)
                textSize = maxOf(16f, bitmap.width / 24f)
            }

            for (line in lines) {
                paint.style = Paint.Style.STROKE
                paint.color = Color.YELLOW

                canvas.drawLine(
                    line.startX,
                    line.startY,
                    line.endX,
                    line.endY,
                    paint
                )

                paint.style = Paint.Style.FILL
                paint.color = Color.CYAN

                canvas.drawCircle(
                    line.centerX,
                    line.centerY,
                    3f,
                    paint
                )

                val width = line.width
                val strength = line.strength

                val clear =
                    !line.recovered &&
                            width != null &&
                            strength != null &&
                            width <= MAX_CLEAR_EDGE_WIDTH &&
                            strength >= MIN_CLEAR_EDGE_STRENGTH

                val color = if (clear) {
                    Color.GREEN
                } else {
                    Color.RED
                }

                val edgeX = line.edgeX
                val edgeY = line.edgeY

                if (edgeX != null && edgeY != null) {
                    paint.color = color
                    paint.style = Paint.Style.STROKE

                    canvas.drawCircle(
                        edgeX,
                        edgeY,
                        6f,
                        paint
                    )
                }

                val label =
                    "${line.number}: w=${width ?: "?"} " +
                            "s=${strength?.toInt() ?: "?"}"

                val labelX = (line.centerX + 8f).coerceIn(
                    0f,
                    maxOf(
                        0f,
                        bitmap.width - paint.measureText(label)
                    )
                )

                val labelY = (line.centerY - 12f).coerceIn(
                    paint.textSize,
                    bitmap.height.toFloat()
                )

                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 4f
                paint.color = Color.BLACK

                canvas.drawText(
                    label,
                    labelX,
                    labelY,
                    paint
                )

                paint.style = Paint.Style.FILL
                paint.color = color

                canvas.drawText(
                    label,
                    labelX,
                    labelY,
                    paint
                )

                paint.strokeWidth =
                    maxOf(2f, bitmap.width / 240f)
            }

            val imageFile = File(
                directory,
                "latest_uncertain.png"
            )

            FileOutputStream(imageFile).use { output ->
                check(
                    annotated.compress(
                        Bitmap.CompressFormat.PNG,
                        100,
                        output
                    )
                ) {
                    "เขียนภาพตรวจสอบไม่สำเร็จ"
                }
            }

            File(
                directory,
                "latest_uncertain.txt"
            ).writeText(report)

            Log.i(
                "HandImageQuality",
                "บันทึกภาพตรวจสอบ: ${imageFile.absolutePath}"
            )
        } finally {
            annotated.recycle()
        }
    }
}
