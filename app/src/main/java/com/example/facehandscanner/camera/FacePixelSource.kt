package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.graphics.Rect
import kotlin.math.floor
import kotlin.math.roundToInt

/** Upright, unmirrored pixels, matching ML Kit bounding-box coordinates. No full-frame copy. */
internal interface FacePixelSource {
    val width: Int
    val height: Int
    fun rgb(x: Int, y: Int): Int
    fun readRgbRow(left: Int, y: Int, count: Int, destination: IntArray) {
        for (x in 0 until count) destination[x] = rgb(left + x, y)
    }
    fun luma(x: Int, y: Int): Float {
        val p = rgb(x, y)
        return 0.299f * ((p ushr 16) and 255) + 0.587f * ((p ushr 8) and 255) + 0.114f * (p and 255)
    }
}

internal class FaceBitmapPixels(private val bitmap: Bitmap) : FacePixelSource {
    override val width get() = bitmap.width
    override val height get() = bitmap.height
    override fun rgb(x: Int, y: Int) = bitmap.getPixel(x, y)
    override fun readRgbRow(left: Int, y: Int, count: Int, destination: IntArray) {
        bitmap.getPixels(destination, 0, count, left, y, count, 1)
    }
}

internal class FaceCameraPixels(private val image: com.example.facehandscanner.core.CameraFrame) : FacePixelSource {
    private val rotation = image.rotationDegrees
    private val planes = image.planes
    private val buffers = planes.map { it.buffer.duplicate() }
    private val starts = buffers.map { it.position() }
    init {
        require(image.format == ImageFormat.YUV_420_888 && planes.size == 3)
        require(rotation in listOf(0, 90, 180, 270))
    }
    override val width = if (rotation == 90 || rotation == 270) image.height else image.width
    override val height = if (rotation == 90 || rotation == 270) image.width else image.height

    private fun raw(x: Int, y: Int): Pair<Int, Int> =
        FacePixelRotation.rawPoint(x, y, image.width, image.height, rotation)
    private fun component(plane: Int, x: Int, y: Int): Int {
        val index = starts[plane].toLong() + y.toLong() * planes[plane].rowStride + x.toLong() * planes[plane].pixelStride
        require(index >= starts[plane] && index < buffers[plane].limit()) { "Invalid camera plane bounds" }
        return buffers[plane].get(index.toInt()).toInt() and 255
    }
    override fun luma(x: Int, y: Int): Float {
        val (rx, ry) = raw(x, y)
        return component(0, rx, ry).toFloat()
    }
    override fun rgb(x: Int, y: Int): Int {
        val (rx, ry) = raw(x, y)
        val yy = (component(0, rx, ry) - 16).coerceAtLeast(0) * 1.164f
        val u = component(1, rx / 2, ry / 2) - 128f
        val v = component(2, rx / 2, ry / 2) - 128f
        val r = (yy + 1.596f * v).roundToInt().coerceIn(0, 255)
        val g = (yy - 0.392f * u - 0.813f * v).roundToInt().coerceIn(0, 255)
        val b = (yy + 2.017f * u).roundToInt().coerceIn(0, 255)
        return (r shl 16) or (g shl 8) or b
    }
}

internal data class FacePixelRegion(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    fun width() = right - left
    fun height() = bottom - top
}

internal object FacePixelRotation {
    fun rawPoint(x: Int, y: Int, rawWidth: Int, rawHeight: Int, rotation: Int): Pair<Int, Int> = when (rotation) {
        0 -> x to y
        90 -> y to rawHeight - 1 - x
        180 -> rawWidth - 1 - x to rawHeight - 1 - y
        270 -> rawWidth - 1 - y to x
        else -> error("Unsupported rotation")
    }
}

internal object FacePixelSampling {
    // Search window only. The accessory classifiers use the detected head inside it.
    fun headCrop(face: FacePixelRegion, width: Int, height: Int): FacePixelRegion? {
        val head = FacePixelRegion(
            floor(face.left - face.width() * FaceHeadGeometry.SIDE).toInt(),
            floor(face.top - face.height() * FaceHeadGeometry.TOP).toInt(),
            kotlin.math.ceil(face.right + face.width() * FaceHeadGeometry.SIDE).toInt(),
            kotlin.math.ceil(face.bottom + face.height() * FaceHeadGeometry.BOTTOM).toInt()
        )
        if (head.left < 0 || head.top < 0 || head.right > width || head.bottom > height ||
            face.width() < 48 || face.height() < 48) return null
        return head
    }

    /** RGB / 255, CHW, bilinear stretch, exactly the models' published preprocessing. */
    fun rgbTensor(source: FacePixelSource, crop: FacePixelRegion, size: Int = 48,
                  targetHeight: Int = size): FloatArray {
        require(crop.left >= 0 && crop.top >= 0 && crop.right <= source.width && crop.bottom <= source.height &&
            crop.width() > 0 && crop.height() > 0 && size > 0 && targetHeight > 0)
        val result = FloatArray(3 * size * targetHeight)
        val leftColumns = IntArray(size)
        val rightColumns = IntArray(size)
        val xWeights = FloatArray(size)
        for (x in 0 until size) {
            val sx = (crop.left + (x + 0.5f) * crop.width() / size - 0.5f)
                .coerceIn(crop.left.toFloat(), (crop.right - 1).toFloat())
            val x0 = floor(sx).toInt()
            leftColumns[x] = x0 - crop.left
            rightColumns[x] = minOf(x0 + 1, crop.right - 1) - crop.left
            xWeights[x] = sx - x0
        }
        // Two source rows suffice for monotonic bilinear sampling. Convert each camera
        // pixel once per row, rather than repeating YUV conversion for four neighbours.
        val rows = arrayOf(IntArray(crop.width()), IntArray(crop.width()))
        val rowY = intArrayOf(-1, -1)
        fun row(at: Int): IntArray {
            val existing = rowY.indexOf(at)
            if (existing >= 0) return rows[existing]
            val slot = if (rowY[0] < rowY[1]) 0 else 1
            source.readRgbRow(crop.left, at, crop.width(), rows[slot])
            rowY[slot] = at
            return rows[slot]
        }
        for (y in 0 until targetHeight) {
            val sy = (crop.top + (y + 0.5f) * crop.height() / targetHeight - 0.5f).coerceIn(crop.top.toFloat(), (crop.bottom - 1).toFloat())
            val y0 = floor(sy).toInt(); val y1 = minOf(y0 + 1, crop.bottom - 1)
            val dy = sy - y0
            val row0 = row(y0); val row1 = row(y1)
            for (x in 0 until size) {
            val x0 = leftColumns[x]; val x1 = rightColumns[x]
            val dx = xWeights[x]
            val p00 = row0[x0]; val p10 = row0[x1]
            val p01 = row1[x0]; val p11 = row1[x1]
            for (c in 0..2) {
                val shift = 16 - c * 8
                fun channel(p: Int) = ((p ushr shift) and 255).toFloat()
                val top = channel(p00) * (1 - dx) + channel(p10) * dx
                val bottom = channel(p01) * (1 - dx) + channel(p11) * dx
                result[c * size * targetHeight + y * size + x] = (top * (1 - dy) + bottom * dy) / 255f
            }
            }
        }
        return result
    }

    /** Area average before shrinking a head to 48px: keeps fine hair/eye texture
     * from aliasing into a hat or dark glasses when a box moves by one pixel.
     * Produces an 8-bit RGB image, then RGB/255 NCHW. Upsizing uses bilinear.
     */
    fun accessoryTensor(source: FacePixelSource, crop: FacePixelRegion, size: Int = 48, targetHeight: Int = size): FloatArray {
        require(size > 0 && targetHeight > 0 && crop.left >= 0 && crop.top >= 0 && crop.right <= source.width &&
            crop.bottom <= source.height && crop.width() > 0 && crop.height() > 0)
        if (crop.width() < size || crop.height() < targetHeight) return rgbTensor(source, crop, size, targetHeight)
        val result = FloatArray(3 * size * targetHeight)
        val scaleX = crop.width().toDouble() / size
        val scaleY = crop.height().toDouble() / targetHeight
        val sums = DoubleArray(3 * size)
        val row = IntArray(crop.width())
        for (y in 0 until targetHeight) {
            sums.fill(0.0)
            val top = crop.top + y * scaleY; val bottom = crop.top + (y + 1) * scaleY
            for (sy in floor(top).toInt() until kotlin.math.ceil(bottom).toInt().coerceAtMost(crop.bottom)) {
                val wy = minOf(bottom, sy + 1.0) - maxOf(top, sy.toDouble())
                source.readRgbRow(crop.left, sy, crop.width(), row)
                for (x in 0 until size) {
                    val left = crop.left + x * scaleX; val right = crop.left + (x + 1) * scaleX
                    for (sx in floor(left).toInt() until kotlin.math.ceil(right).toInt().coerceAtMost(crop.right)) {
                        val weight = wy * (minOf(right, sx + 1.0) - maxOf(left, sx.toDouble()))
                        val p = row[sx - crop.left]
                        for (c in 0..2) sums[c * size + x] += ((p ushr (16 - c * 8)) and 255) * weight
                    }
                }
            }
            for (c in 0..2) for (x in 0 until size)
                result[c * size * targetHeight + y * size + x] =
                    (sums[c * size + x] / (scaleX * scaleY)).roundToInt().coerceIn(0, 255) / 255f
        }
        return result
    }

    fun sharpness(source: FacePixelSource, face: Rect, size: Int = FaceImageQuality.SIZE): Float? {
        if (face.left < 0 || face.top < 0 || face.right > source.width || face.bottom > source.height ||
            face.width() < FaceImageQuality.SIZE || face.height() < FaceImageQuality.SIZE) return null
        val crop = Rect(face.left + face.width() / 10, face.top + face.height() / 10,
            face.right - face.width() / 10, face.bottom - face.height() / 10)
        val n = size
        val luma = FloatArray(n * n)
        for (y in 0 until n) for (x in 0 until n) {
            val sx = (crop.left + (x + 0.5f) * crop.width() / n - 0.5f).coerceIn(crop.left.toFloat(), (crop.right - 1).toFloat())
            val sy = (crop.top + (y + 0.5f) * crop.height() / n - 0.5f).coerceIn(crop.top.toFloat(), (crop.bottom - 1).toFloat())
            val x0 = floor(sx).toInt(); val y0 = floor(sy).toInt()
            val x1 = minOf(x0 + 1, crop.right - 1); val y1 = minOf(y0 + 1, crop.bottom - 1)
            val dx = sx - x0; val dy = sy - y0
            luma[y * n + x] = (source.luma(x0, y0) * (1 - dx) + source.luma(x1, y0) * dx) * (1 - dy) +
                (source.luma(x0, y1) * (1 - dx) + source.luma(x1, y1) * dx) * dy
        }
        return FaceImageQuality.variance(luma, n)
    }
}
