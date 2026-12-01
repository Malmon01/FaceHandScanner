package com.example.facehandscanner.camera

import android.graphics.ImageFormat
import android.graphics.Rect
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// ค่าที่อ่านจาก Y plane ไม่ใช่ความสว่างในหน่วย lux
// ฟิลด์เดิมอยู่ครบ จึงใช้กับ FaceAnalyzer เดิมได้
data class FaceLightMeasurement(
    val meanBrightness: Float,
    val overexposedRatio: Float,
    val darkRatio: Float = 0f,
    val medianBrightness: Float = meanBrightness,
    val backgroundMean: Float? = null,
    /** Percentile/spread values. p10 and p90 decide exposure and haze since 2026-11-19; the rest is logged only. */
    val study: FaceLightStudy? = null
)

/** p10/p90 are used by FaceLightingRules (2026-11-19); std, upper-face and glare values are logged only. Upper = face ellipse rows above centre + 5% of face height (excludes beard/mouth). */
data class FaceLightStudy(val p90: Int, val upperMedian: Int, val upperDarkRatio: Float, val upperCount: Int,
                          val p10: Int = -1, val std: Float = -1f, val backgroundGlareRatio: Float = -1f) {
    override fun toString() = "p10=$p10 p90=$p90 std=$std upperMedian=$upperMedian upperDarkRatio=$upperDarkRatio " +
        "upperCount=$upperCount backgroundGlareRatio=$backgroundGlareRatio"

    internal class Builder {
        private val all = IntArray(256); private val upper = IntArray(256)
        private var count = 0; private var upperCount = 0; private var upperDark = 0
        private var sum = 0.0; private var sumSq = 0.0
        private var background = 0; private var glare = 0
        /** Ring around the face (same ring as backgroundMean); >=250 counts as a light source or clipped glare. */
        fun addBackground(value: Int) { background++; if (value >= 250) glare++ }
        fun add(value: Int, isUpper: Boolean) {
            all[value]++; count++; sum += value; sumSq += value.toDouble() * value
            if (isUpper) { upper[value]++; upperCount++; if (value <= 60) upperDark++ }
        }
        private fun percentile(h: IntArray, n: Int, q: Double): Int {
            if (n == 0) return -1
            val target = kotlin.math.ceil(n * q).toInt().coerceIn(1, n); var c = 0
            for (v in h.indices) { c += h[v]; if (c >= target) return v }
            return 255
        }
        fun build(): FaceLightStudy {
            val mean = if (count == 0) 0.0 else sum / count
            val std = if (count == 0) -1.0 else kotlin.math.sqrt((sumSq / count - mean * mean).coerceAtLeast(0.0))
            return FaceLightStudy(percentile(all, count, .90), percentile(upper, upperCount, .50),
                if (upperCount == 0) 0f else upperDark.toFloat() / upperCount, upperCount,
                percentile(all, count, .10), std.toFloat(), if (background == 0) -1f else glare.toFloat() / background)
        }
    }
}

object FaceLightMeter {
    // Match the limited-range Y conversion already used by FaceCameraPixels.rgb.
    // Thresholds and saved pixels are unchanged; measurements use full-range luma.
    internal fun fullRangeLuma(cameraY: Int): Int =
        ((cameraY - 16).coerceAtLeast(0) * 1.164f).roundToInt().coerceIn(0, 255)

    private const val DARK_PIXEL = 60
    private const val BRIGHT_PIXEL = 245

    internal fun measure(
        imageProxy: com.example.facehandscanner.core.CameraFrame,
        uprightFace: Rect
    ): FaceLightMeasurement? {
        if (imageProxy.format != ImageFormat.YUV_420_888) return null
        val rotation = imageProxy.rotationDegrees
        if (rotation != 0 && rotation != 90 && rotation != 180 && rotation != 270) {
            return null
        }
        val rawWidth = imageProxy.width
        val rawHeight = imageProxy.height
        val rotated = rotation == 90 || rotation == 270
        val width = if (rotated) rawHeight else rawWidth
        val height = if (rotated) rawWidth else rawHeight
        val face = Rect(uprightFace)
        if (!face.intersect(0, 0, width, height)) return null
        if (face.width() < 2 || face.height() < 2) return null

        val plane = imageProxy.planes.firstOrNull() ?: return null
        val buffer = plane.buffer.duplicate()
        val start = buffer.position()
        val limit = buffer.limit()
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride

        // อ่านพิกัดภาพตั้งตรงจาก buffer ดิบ รองรับการหมุนทั้งสี่แบบ
        fun readY(x: Int, y: Int): Int? {
            if (x !in 0 until width || y !in 0 until height) return null
            val rawX: Int
            val rawY: Int
            when (rotation) {
                90 -> { rawX = y; rawY = rawHeight - 1 - x }
                180 -> { rawX = rawWidth - 1 - x; rawY = rawHeight - 1 - y }
                270 -> { rawX = rawWidth - 1 - y; rawY = x }
                else -> { rawX = x; rawY = y }
            }
            if (rawX !in 0 until rawWidth || rawY !in 0 until rawHeight) return null
            val index = start.toLong() + rawY.toLong() * rowStride + rawX.toLong() * pixelStride
            if (index < start || index >= limit) return null
            return fullRangeLuma(buffer.get(index.toInt()).toInt() and 0xFF)
        }

        val cx = face.exactCenterX()
        val cy = face.exactCenterY()
        val rx = face.width() * 0.40f
        val ry = face.height() * 0.40f
        val step = max(1, min(face.width(), face.height()) / 64)
        val histogram = IntArray(256)
        var sum = 0L
        var count = 0
        var darkCount = 0
        var brightCount = 0
        val study = FaceLightStudy.Builder()
        for (y in face.top until face.bottom step step) {
            for (x in face.left until face.right step step) {
                val nx = (x - cx) / rx
                val ny = (y - cy) / ry
                if (nx * nx + ny * ny > 1f) continue
                val value = readY(x, y) ?: continue
                histogram[value]++
                study.add(value, y < cy + face.height() * 0.05f)
                sum += value
                count++
                if (value <= DARK_PIXEL) darkCount++
                if (value >= BRIGHT_PIXEL) brightCount++
            }
        }
        if (count < 16) return null
        val middle = (count + 1) / 2
        var accumulated = 0
        var median = 0
        for (value in histogram.indices) {
            accumulated += histogram[value]
            if (accumulated >= middle) {
                median = value
                break
            }
        }

        // วัดวงรอบใบหน้าแยกต่างหาก ไม่ปนกับค่าใบหน้า
        // วงนี้อาจมีผม/เสื้อ/พื้นหลัง จึงใช้เป็นสัญญาณประกอบเท่านั้น
        val padX = max(1, face.width() / 2)
        val padY = max(1, face.height() / 2)
        val outer = Rect(
            max(0, face.left - padX), max(0, face.top - padY),
            min(width, face.right + padX), min(height, face.bottom + padY)
        )
        val backgroundStep = max(1, max(outer.width(), outer.height()) / 96)
        var backgroundSum = 0L
        var backgroundCount = 0
        for (y in outer.top until outer.bottom step backgroundStep) {
            for (x in outer.left until outer.right step backgroundStep) {
                if (face.contains(x, y)) continue
                val value = readY(x, y) ?: continue
                study.addBackground(value)
                backgroundSum += value
                backgroundCount++
            }
        }
        return FaceLightMeasurement(
            meanBrightness = sum.toFloat() / count,
            overexposedRatio = brightCount.toFloat() / count,
            darkRatio = darkCount.toFloat() / count,
            medianBrightness = median.toFloat(),
            backgroundMean = if (backgroundCount >= 16) {
                backgroundSum.toFloat() / backgroundCount
            } else null,
            study = study.build()
        )
    }
}
