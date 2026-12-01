package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.Log
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot

object HandSharpnessMeter {

    private const val GRID_SIZE = 64

    private data class PalmSample(
        val gray: FloatArray,
        val sampleX: FloatArray,
        val sampleY: FloatArray,
        val palmWidth: Double,
        val palmHeight: Double
    )

    // คำนวณคะแนนรายละเอียดกลางฝ่ามือด้วยวิธี palm_v3
    fun measure(
        bitmap: Bitmap,
        frame: HandFrameResult
    ): Float? {
        val sample = readPalmSample(bitmap, frame) ?: return null
        val filtered = smoothForMeasurement(sample.gray)

        var totalEnergy = 0.0
        var count = 0

        for (y in 4 until GRID_SIZE - 4) {
            for (x in 4 until GRID_SIZE - 4) {
                val i = y * GRID_SIZE + x

                val gx = (
                        -filtered[i - GRID_SIZE - 1] +
                                filtered[i - GRID_SIZE + 1] -
                                2f * filtered[i - 1] +
                                2f * filtered[i + 1] -
                                filtered[i + GRID_SIZE - 1] +
                                filtered[i + GRID_SIZE + 1]
                        ) / 8f

                val gy = (
                        -filtered[i - GRID_SIZE - 1] -
                                2f * filtered[i - GRID_SIZE] -
                                filtered[i - GRID_SIZE + 1] +
                                filtered[i + GRID_SIZE - 1] +
                                2f * filtered[i + GRID_SIZE] +
                                filtered[i + GRID_SIZE + 1]
                        ) / 8f

                totalEnergy +=
                    gx.toDouble() * gx + gy.toDouble() * gy
                count++
            }
        }

        if (count == 0) return null

        val score = (totalEnergy / count).toFloat()
        if (!score.isFinite()) return null

        Log.i(
            "HandSharpness",
            "วิธี=palm_v3, grid=$GRID_SIZE, " +
                    "ขนาดฝ่ามือ=${sample.palmWidth.toInt()}×" +
                    "${sample.palmHeight.toInt()}, คะแนน=$score"
        )

        return score
    }

    // ตรวจขอบนิ้วเพื่อเก็บข้อมูลเท่านั้น
    // ยังไม่ใช้อนุญาตหรือปฏิเสธการบันทึกภาพ
    fun logFingerEdges(
        bitmap: Bitmap,
        frame: HandFrameResult
    ) {
        if (
            bitmap.isRecycled ||
            bitmap.width != frame.imageWidth ||
            bitmap.height != frame.imageHeight
        ) return

        val points = frame.handPoints.singleOrNull() ?: return

        if (
            points.size != 21 ||
            points.any { !it.x.isFinite() || !it.y.isFinite() }
        ) return

        val palmWidth = hypot(
            (points[17].x - points[5].x).toDouble(),
            (points[17].y - points[5].y).toDouble()
        )

        if (!palmWidth.isFinite() || palmWidth < 48.0) return

        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)

        bitmap.getPixels(
            pixels, 0, width,
            0, 0, width, height
        )

        fun grayAt(x: Double, y: Double): Double? {
            if (
                !x.isFinite() || !y.isFinite() ||
                x < 0 || y < 0 ||
                x >= width - 1 || y >= height - 1
            ) return null

            val ix = floor(x).toInt()
            val iy = floor(y).toInt()
            val fx = x - ix
            val fy = y - iy

            fun gray(px: Int, py: Int): Double {
                val color = pixels[py * width + px]
                return 0.299 * ((color ushr 16) and 255) +
                        0.587 * ((color ushr 8) and 255) +
                        0.114 * (color and 255)
            }

            val upper = gray(ix, iy) * (1 - fx) +
                    gray(ix + 1, iy) * fx

            val lower = gray(ix, iy + 1) * (1 - fx) +
                    gray(ix + 1, iy + 1) * fx

            return upper * (1 - fy) + lower * fy
        }

        val names = listOf("ชี้", "กลาง", "นาง", "ก้อย")
        val pipIndices = listOf(6, 10, 14, 18)
        val radius = (palmWidth * 0.22).toInt().coerceIn(8, 48)
        val results = mutableListOf<String>()

        for ((fingerIndex, pipIndex) in pipIndices.withIndex()) {
            val a = points[pipIndex]
            val b = points[pipIndex + 1]
            val dx = (b.x - a.x).toDouble()
            val dy = (b.y - a.y).toDouble()
            val length = hypot(dx, dy)

            if (!length.isFinite() || length < 3.0) {
                results.add("${names[fingerIndex]}=แนวนิ้ววัดไม่ได้")
                continue
            }

            val alongX = dx / length
            val alongY = dy / length
            val crossX = -alongY
            val crossY = alongX
            val centerX = (a.x + b.x) * 0.5
            val centerY = (a.y + b.y) * 0.5

            val profile = DoubleArray(radius * 2 + 1)
            var valid = true

            for (i in profile.indices) {
                val offset = i - radius
                var sum = 0.0

                for (shift in -2..2) {
                    val value = grayAt(
                        centerX + crossX * offset + alongX * shift,
                        centerY + crossY * offset + alongY * shift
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
                results.add("${names[fingerIndex]}=พื้นที่วัดพ้นภาพ")
                continue
            }

            val weights = doubleArrayOf(1.0, 4.0, 6.0, 4.0, 1.0)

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

            val peak = (3 until profile.size - 3)
                .filter { abs(it - radius) >= 3 }
                .maxByOrNull { gradient[it] }
                ?: continue

            val strength = gradient[peak]

            if (strength < 1.0) {
                results.add("${names[fingerIndex]}=ขอบไม่ชัดพอจะวัด")
                continue
            }

            val halfPeak = strength * 0.5
            var left = peak
            var right = peak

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

            val edgeWidth = right - left + 1

            results.add(
                "${names[fingerIndex]}: กว้าง=${edgeWidth}px, " +
                        "แรงขอบ=${strength.toFloat()}"
            )
        }

        Log.i(
            "HandFingerEdges",
            "palmWidth=${palmWidth.toInt()}px | " +
                    results.joinToString(" / ")
        )
    }

    private fun smoothForMeasurement(
        source: FloatArray
    ): FloatArray {
        val weights = floatArrayOf(1f, 4f, 6f, 4f, 1f)
        val horizontal = FloatArray(source.size)
        val output = FloatArray(source.size)

        for (y in 0 until GRID_SIZE) {
            for (x in 0 until GRID_SIZE) {
                var sum = 0f

                for (offset in -2..2) {
                    val sx = (x + offset)
                        .coerceIn(0, GRID_SIZE - 1)

                    sum += source[y * GRID_SIZE + sx] *
                            weights[offset + 2]
                }

                horizontal[y * GRID_SIZE + x] = sum / 16f
            }
        }

        for (y in 0 until GRID_SIZE) {
            for (x in 0 until GRID_SIZE) {
                var sum = 0f

                for (offset in -2..2) {
                    val sy = (y + offset)
                        .coerceIn(0, GRID_SIZE - 1)

                    sum += horizontal[sy * GRID_SIZE + x] *
                            weights[offset + 2]
                }

                output[y * GRID_SIZE + x] = sum / 16f
            }
        }

        return output
    }

    // สร้างภาพต้นฉบับพร้อมกรอบ และภาพเทาพื้นที่วัด
    fun createDebugImages(
        bitmap: Bitmap,
        frame: HandFrameResult
    ): Pair<Bitmap, Bitmap>? {
        val sample = readPalmSample(bitmap, frame) ?: return null

        val patchPixels = IntArray(sample.gray.size) { index ->
            val value = sample.gray[index].toInt().coerceIn(0, 255)
            Color.rgb(value, value, value)
        }

        val annotated = checkNotNull(
            bitmap.copy(Bitmap.Config.ARGB_8888, true)
        ) {
            "สร้างภาพแสดงพื้นที่วัดไม่สำเร็จ"
        }

        val patch = Bitmap.createBitmap(
            patchPixels,
            GRID_SIZE,
            GRID_SIZE,
            Bitmap.Config.ARGB_8888
        )

        val cornerIndices = listOf(
            0,
            GRID_SIZE - 1,
            GRID_SIZE * GRID_SIZE - 1,
            (GRID_SIZE - 1) * GRID_SIZE
        )

        val path = Path().apply {
            val first = cornerIndices.first()
            moveTo(sample.sampleX[first], sample.sampleY[first])

            for (index in cornerIndices.drop(1)) {
                lineTo(sample.sampleX[index], sample.sampleY[index])
            }

            close()
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.GREEN
            style = Paint.Style.STROKE
            strokeWidth = maxOf(2f, bitmap.width / 160f)
        }

        Canvas(annotated).drawPath(path, paint)

        return annotated to patch
    }

    private fun readPalmSample(
        bitmap: Bitmap,
        frame: HandFrameResult
    ): PalmSample? {
        if (
            bitmap.isRecycled ||
            bitmap.width != frame.imageWidth ||
            bitmap.height != frame.imageHeight
        ) return null

        val points = frame.handPoints.singleOrNull() ?: return null

        if (
            points.size != 21 ||
            points.any { !it.x.isFinite() || !it.y.isFinite() }
        ) return null

        val wrist = points[0]
        val indexBase = points[5]
        val littleBase = points[17]

        val acrossX = littleBase.x - indexBase.x
        val acrossY = littleBase.y - indexBase.y

        val topX = (indexBase.x + littleBase.x) * 0.5f
        val topY = (indexBase.y + littleBase.y) * 0.5f

        val downX = wrist.x - topX
        val downY = wrist.y - topY

        val palmWidth = hypot(acrossX.toDouble(), acrossY.toDouble())
        val palmHeight = hypot(downX.toDouble(), downY.toDouble())

        if (palmWidth < 48.0 || palmHeight < 48.0) return null

        val area = abs(
            acrossX.toDouble() * downY -
                    acrossY.toDouble() * downX
        )

        val axisSeparation = area / (palmWidth * palmHeight)

        if (!axisSeparation.isFinite() || axisSeparation < 0.25) {
            return null
        }

        val sampleX = FloatArray(GRID_SIZE * GRID_SIZE)
        val sampleY = FloatArray(sampleX.size)

        for (y in 0 until GRID_SIZE) {
            val v = 0.15f + 0.60f * y / (GRID_SIZE - 1)
            val halfWidth = 0.30f * (1f - 0.5f * v)

            for (x in 0 until GRID_SIZE) {
                val u = (
                        2f * x / (GRID_SIZE - 1) - 1f
                        ) * halfWidth

                val position = y * GRID_SIZE + x
                val sx = topX + downX * v + acrossX * u
                val sy = topY + downY * v + acrossY * u

                if (
                    !sx.isFinite() || !sy.isFinite() ||
                    sx < 0f || sy < 0f ||
                    sx >= bitmap.width - 1f ||
                    sy >= bitmap.height - 1f
                ) return null

                sampleX[position] = sx
                sampleY[position] = sy
            }
        }

        val left = floor(sampleX.minOrNull()!!.toDouble()).toInt()
        val top = floor(sampleY.minOrNull()!!.toDouble()).toInt()
        val right = floor(sampleX.maxOrNull()!!.toDouble()).toInt() + 2
        val bottom = floor(sampleY.maxOrNull()!!.toDouble()).toInt() + 2

        val width = right - left
        val height = bottom - top
        val pixels = IntArray(width * height)

        bitmap.getPixels(
            pixels, 0, width,
            left, top, width, height
        )

        fun luminance(x: Int, y: Int): Float {
            val color = pixels[y * width + x]
            val red = (color ushr 16) and 255
            val green = (color ushr 8) and 255
            val blue = color and 255

            return 0.299f * red + 0.587f * green + 0.114f * blue
        }

        val gray = FloatArray(sampleX.size)

        for (position in gray.indices) {
            val sx = sampleX[position] - left
            val sy = sampleY[position] - top
            val x = floor(sx.toDouble()).toInt()
            val y = floor(sy.toDouble()).toInt()
            val fx = sx - x
            val fy = sy - y

            val upper =
                luminance(x, y) * (1f - fx) +
                        luminance(x + 1, y) * fx

            val lower =
                luminance(x, y + 1) * (1f - fx) +
                        luminance(x + 1, y + 1) * fx

            gray[position] = upper * (1f - fy) + lower * fy
        }

        return PalmSample(
            gray = gray,
            sampleX = sampleX,
            sampleY = sampleY,
            palmWidth = palmWidth,
            palmHeight = palmHeight
        )
    }
}