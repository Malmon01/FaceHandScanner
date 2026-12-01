package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.PointF
import android.os.SystemClock
import android.util.Log
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

internal object PalmDetailQuality {
    private const val SIZE = 96
    // Limits checked against supplied clear captures and the d40c1c0d blurred capture.
    // Offline checks use approximate ROI landmarks; actual device validation is still required.
    private const val MIN_VARIANCE = 2.00
    private const val MIN_RELATIVE_DETAIL = 0.0065
    // Limit temporary pixel storage to 1 MiB, regardless of original photo resolution.
    private const val MAX_TILE_PIXELS = 262144

    data class Measurement(val laplacianVariance: Double, val contrast: Double,val detailContrast: Double=contrast) {
        val relativeDetail: Double
            get() = laplacianVariance / (detailContrast * detailContrast).coerceAtLeast(1.0)
        val rawRelativeDetail: Double
            get() = laplacianVariance / (contrast * contrast).coerceAtLeast(1.0)
    }

    fun hasEnoughDetail(measurement: Measurement): Boolean =
        measurement.laplacianVariance.isFinite() && measurement.contrast.isFinite() && measurement.detailContrast.isFinite() &&
                measurement.laplacianVariance >= MIN_VARIANCE &&
                measurement.relativeDetail >= MIN_RELATIVE_DETAIL

    fun measure(bitmap: Bitmap, points: List<PointF>,onSample: ((DoubleArray)->Unit)?=null): Measurement? {
        if (bitmap.isRecycled || bitmap.width < 2 || bitmap.height < 2 ||
            points.size != 21 || points.any { !it.x.isFinite() || !it.y.isFinite() }
        ) return null
        val startedAt = SystemClock.elapsedRealtimeNanos()
        val wrist = points[0]
        fun toward(point: PointF, fraction: Float) = PointF(
            wrist.x + (point.x - wrist.x) * fraction,
            wrist.y + (point.y - wrist.y) * fraction
        )
        val leftBottom = toward(points[5], 0.35f)
        val rightBottom = toward(points[17], 0.35f)
        val leftTop = toward(points[5], 0.85f)
        val rightTop = toward(points[17], 0.85f)
        val corners = listOf(leftBottom, rightBottom, leftTop, rightTop)
        if (corners.any { !it.x.isFinite() || !it.y.isFinite() ||
                    it.x < 0f || it.y < 0f ||
                    it.x >= bitmap.width - 1f || it.y >= bitmap.height - 1f }) return null
        val ax = rightBottom.x - leftBottom.x
        val ay = rightBottom.y - leftBottom.y
        val bx = leftTop.x - leftBottom.x
        val by = leftTop.y - leftBottom.y
        val area = ax * by - ay * bx
        if (!area.isFinite() || abs(area) < 1f) return null

        val tileLeft = floor(corners.minOf { it.x }.toDouble()).toInt()
        val tileTop = floor(corners.minOf { it.y }.toDouble()).toInt()
        val tileRight = (ceil(corners.maxOf { it.x }.toDouble()).toInt() + 2).coerceAtMost(bitmap.width)
        val tileBottom = (ceil(corners.maxOf { it.y }.toDouble()).toInt() + 2).coerceAtMost(bitmap.height)
        val tileWidth = tileRight - tileLeft
        val tileHeight = tileBottom - tileTop
        if (tileWidth > MAX_TILE_PIXELS) return null
        val cache = PixelRowCache(tileLeft, tileTop, tileWidth, tileHeight, MAX_TILE_PIXELS) { y, rows, data ->
            bitmap.getPixels(data, 0, tileWidth, tileLeft, y, tileWidth, rows)
        }
        fun gray(x: Int, y: Int): Double {
            val pixel = cache.pixel(x, y)
            return 0.299 * ((pixel ushr 16) and 255) +
                    0.587 * ((pixel ushr 8) and 255) + 0.114 * (pixel and 255)
        }
        fun sample(x: Double, y: Double): Double {
            val ix = floor(x).toInt()
            val iy = floor(y).toInt()
            val fx = x - ix
            val fy = y - iy
            val top = gray(ix, iy) * (1.0 - fx) + gray(ix + 1, iy) * fx
            val bottom = gray(ix, iy + 1) * (1.0 - fx) + gray(ix + 1, iy + 1) * fx
            return top * (1.0 - fy) + bottom * fy
        }
        val pixels = DoubleArray(SIZE * SIZE)
        for (y in 0 until SIZE) {
            val v = y.toDouble() / (SIZE - 1)
            val lx = leftBottom.x + (leftTop.x - leftBottom.x) * v
            val ly = leftBottom.y + (leftTop.y - leftBottom.y) * v
            val rx = rightBottom.x + (rightTop.x - rightBottom.x) * v
            val ry = rightBottom.y + (rightTop.y - rightBottom.y) * v
            for (x in 0 until SIZE) {
                val u = 0.15 + 0.70 * x / (SIZE - 1)
                pixels[y * SIZE + x] = sample(lx + (rx - lx) * u, ly + (ry - ly) * u)
            }
        }
        val signal=PalmDetailSignal.analyze(pixels,SIZE) ?: return null
        val measurement=Measurement(signal.laplacianVariance,signal.contrast,signal.detailContrast)
        runCatching {onSample?.invoke(pixels)}
        Log.i("PalmDetail", "method=palm_detail_v4_illumination source=${bitmap.width}x${bitmap.height} " +
                "variance=${measurement.laplacianVariance} contrast=${measurement.contrast} " +
                "detailContrast=${measurement.detailContrast} rawRelativeDetail=${measurement.rawRelativeDetail} " +
                "relativeDetail=${measurement.relativeDetail} minVariance=$MIN_VARIANCE " +
                "minRelativeDetail=$MIN_RELATIVE_DETAIL enoughDetail=${hasEnoughDetail(measurement)} " +
                "elapsedMs=${(SystemClock.elapsedRealtimeNanos() - startedAt) / 1_000_000.0}")
        return measurement
    }
}
