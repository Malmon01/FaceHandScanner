package com.example.facehandscanner.core

import android.graphics.Bitmap
import android.graphics.Rect
import java.nio.ByteBuffer

/**
 * 2026-11-24 step C2b-1 (CameraX -> Camera2, user approved): one preview frame, independent of the camera library.
 * The face analysis path (FaceAnalyzer, FaceLightMeter, FaceCameraPixels, FaceMeshPreviewShadow, FaceHandGuard.live)
 * reads frames only through this, so a Camera2 ImageReader frame can be plugged in later (C2b-3).
 * [width]/[height] are the raw buffer size in sensor orientation; [rotationDegrees] turns it upright.
 */
internal interface CameraFrame {
    val width: Int
    val height: Int
    val format: Int
    val rotationDegrees: Int
    val timestampNs: Long
    val cropRect: Rect
    val planes: List<CameraFramePlane>
    /** For ML Kit's InputImage.fromMediaImage; null when the frame has no backing Image. */
    val mediaImage: android.media.Image?
    /** Full raw frame as ARGB (not rotated). */
    fun toBitmap(): Bitmap
    fun close()
}

internal class CameraFramePlane(val buffer: ByteBuffer, val rowStride: Int, val pixelStride: Int)

/**
 * 2026-11-24 step C2b-3: a Camera2 ImageReader frame (YUV_420_888). [rotationDegrees] is what turns it upright
 * (front camera in portrait: the sensor orientation). There is no CameraX transform: the Camera2 screen maps
 * coordinates itself (Camera2Rules.mapToView).
 */
internal class Camera2ImageFrame(private val image: android.media.Image, override val rotationDegrees: Int,
                                  private val onClosed: () -> Unit = {}) : CameraFrame {
    // 2026-11-24 C2b-3 fix: read the metadata once while the Image is valid. Leaving the screen closed the Image
    // under the analyser and getTimestamp() threw "Image is already closed" (crash, build/camera2-c2b3-20261124).
    override val width = image.width
    override val height = image.height
    override val format = image.format
    override val timestampNs = image.timestamp
    override val cropRect: Rect = Rect(image.cropRect)
    private var closed = false
    override val planes: List<CameraFramePlane> get() = image.planes.map { CameraFramePlane(it.buffer, it.rowStride, it.pixelStride) }
    override val mediaImage get() = image
    override fun toBitmap(): Bitmap {
        val p = planes
        val argb = YuvToArgb.convert(width, height, p[0], p[1], p[2])
        return Bitmap.createBitmap(argb, width, height, Bitmap.Config.ARGB_8888)
    }
    override fun close() {
        synchronized(this) { if (closed) return; closed = true }
        try { image.close() } finally { onClosed() }
    }
}

/**
 * YUV_420_888 to ARGB (BT.601, video range), honouring row and pixel strides. Pure, so it is unit-tested.
 * 2026-11-24 F2 (user approved): rows are copied into arrays once and the colour maths is fixed-point (x1024);
 * the per-pixel ByteBuffer version took 61-70 ms per 640x480 frame on Tecno against 7-14 ms for CameraX's own
 * converter, halving the Camera2 analysis rate (build/analysis-speed-20261124).
 */
internal object YuvToArgb {
    fun convert(width: Int, height: Int, y: CameraFramePlane, u: CameraFramePlane, v: CameraFramePlane): IntArray {
        val out = IntArray(width * height)
        val cw = (width + 1) / 2
        val yLen = (width - 1) * y.pixelStride + 1
        val uLen = (cw - 1) * u.pixelStride + 1
        val vLen = (cw - 1) * v.pixelStride + 1
        val yRow = ByteArray(yLen); val uRow = ByteArray(uLen); val vRow = ByteArray(vLen)
        val yb = y.buffer.duplicate(); val ub = u.buffer.duplicate(); val vb = v.buffer.duplicate()
        val y0 = yb.position(); val u0 = ub.position(); val v0 = vb.position()
        // Chroma for one 2-row band, already turned into the three colour offsets per chroma sample.
        val rV = IntArray(cw); val gUV = IntArray(cw); val bU = IntArray(cw)
        for (row in 0 until height) {
            if (row % 2 == 0) {
                val c = row / 2
                ub.position(u0 + c * u.rowStride); ub.get(uRow, 0, uLen)
                vb.position(v0 + c * v.rowStride); vb.get(vRow, 0, vLen)
                for (i in 0 until cw) {
                    val d = (uRow[i * u.pixelStride].toInt() and 255) - 128
                    val e = (vRow[i * v.pixelStride].toInt() and 255) - 128
                    rV[i] = 1634 * e; gUV[i] = -833 * e - 400 * d; bU[i] = 2066 * d
                }
            }
            yb.position(y0 + row * y.rowStride); yb.get(yRow, 0, yLen)
            val base = row * width
            for (col in 0 until width) {
                val yy = ((yRow[col * y.pixelStride].toInt() and 255) - 16).let { if (it < 0) 0 else it } * 1192
                val i = col shr 1
                var r = (yy + rV[i]) shr 10; var g = (yy + gUV[i]) shr 10; var b = (yy + bU[i]) shr 10
                r = if (r < 0) 0 else if (r > 255) 255 else r
                g = if (g < 0) 0 else if (g > 255) 255 else g
                b = if (b < 0) 0 else if (b > 255) 255 else b
                out[base + col] = -0x1000000 or (r shl 16) or (g shl 8) or b
            }
        }
        return out
    }
}
