package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.PointF
import kotlin.math.ceil
import kotlin.math.floor

/** 2026-12-11: a light behind the hand leaves the palm in shadow. Photo only. */
internal data class HandBacklightReading(val clippedPercent: Float, val palmMedian: Int, val region: String)

internal object HandBacklightRules {
    const val MIN_CLIPPED_PERCENT = 1.0f
    const val MAX_PALM_MEDIAN = 110
    const val HINT = "หันฝ่ามือเข้าหาแสง ไฟอยู่ด้านหลังมือทำให้ฝ่ามือมืด"
    private val HINT_STATUSES = setOf(
        HandCaptureStatus.NOT_PALM,
        HandCaptureStatus.UNKNOWN_SIDE,
        HandCaptureStatus.PALM_TOO_DARK,
        HandCaptureStatus.QUALITY_UNCERTAIN,
        HandCaptureStatus.IMAGE_UNCLEAR
    )

    fun measure(bitmap: Bitmap, points: List<PointF>?): HandBacklightReading? {
        return try {
            if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) null
            else {
                val bounds = palmBounds(bitmap.width, bitmap.height, points?.takeIf { it.size == 21 }?.let { landmarks ->
                    listOf(0, 5, 9, 13, 17).map { landmarks[it].x to landmarks[it].y }
                })
                measureLuma(
                    luma = { x, y ->
                        val color = bitmap.getPixel(x, y)
                        (0.299 * ((color shr 16) and 0xff) + 0.587 * ((color shr 8) and 0xff) + 0.114 * (color and 0xff)).toInt()
                    },
                    width = bitmap.width,
                    height = bitmap.height,
                    palmLeft = bounds.left,
                    palmTop = bounds.top,
                    palmRight = bounds.right,
                    palmBottom = bounds.bottom,
                    region = bounds.region
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    fun isBacklit(r: HandBacklightReading): Boolean =
        r.clippedPercent >= MIN_CLIPPED_PERCENT && r.palmMedian < MAX_PALM_MEDIAN

    /** 2026-12-23: also stops a photo that passed every other check. An unreadable measurement does not block. */
    fun rejectsPassed(reading: HandBacklightReading?): Boolean = reading != null && isBacklit(reading)

    fun hintFor(status: HandCaptureStatus, reading: HandBacklightReading?): String? =
        if (reading != null && status in HINT_STATUSES && isBacklit(reading)) HINT else null

    internal data class PalmBounds(val left: Int, val top: Int, val right: Int, val bottom: Int, val region: String)

    internal fun palmBounds(width: Int, height: Int, landmarks: List<Pair<Float, Float>>?): PalmBounds {
        if (landmarks?.size == 5) {
            val left = landmarks.minOf { it.first }
            val right = landmarks.maxOf { it.first }
            val top = landmarks.minOf { it.second }
            val bottom = landmarks.maxOf { it.second }
            val insetX = (right - left) * 0.15f
            val insetY = (bottom - top) * 0.15f
            return PalmBounds(
                floor((left + insetX).coerceIn(0f, width.toFloat())).toInt(),
                floor((top + insetY).coerceIn(0f, height.toFloat())).toInt(),
                ceil((right - insetX).coerceIn(0f, width.toFloat())).toInt().coerceAtMost(width - 1),
                ceil((bottom - insetY).coerceIn(0f, height.toFloat())).toInt().coerceAtMost(height - 1),
                "landmarks"
            )
        }
        return PalmBounds(
            (width * 0.30f).toInt(), (height * 0.37f).toInt(),
            (width * 0.70f).toInt().coerceAtMost(width - 1), (height * 0.75f).toInt().coerceAtMost(height - 1),
            "centre"
        )
    }
}

/** Samples 64x64 whole-image points and 16x16 palm points; contains no Android types. */
internal fun measureLuma(
    luma: (x: Int, y: Int) -> Int,
    width: Int,
    height: Int,
    palmLeft: Int,
    palmTop: Int,
    palmRight: Int,
    palmBottom: Int,
    region: String = "centre"
): HandBacklightReading? {
    if (width <= 0 || height <= 0 || palmRight < palmLeft || palmBottom < palmTop) return null
    var clipped = 0
    for (gy in 0 until 64) for (gx in 0 until 64) {
        val x = (((gx + 0.5f) * width) / 64f).toInt().coerceIn(0, width - 1)
        val y = (((gy + 0.5f) * height) / 64f).toInt().coerceIn(0, height - 1)
        if (luma(x, y) >= 250) clipped++
    }
    val palmSamples = IntArray(256)
    var index = 0
    for (gy in 0 until 16) for (gx in 0 until 16) {
        val x = (palmLeft + ((gx + 0.5f) * (palmRight - palmLeft + 1)) / 16f).toInt().coerceIn(0, width - 1)
        val y = (palmTop + ((gy + 0.5f) * (palmBottom - palmTop + 1)) / 16f).toInt().coerceIn(0, height - 1)
        palmSamples[index++] = luma(x, y)
    }
    palmSamples.sort()
    val median = (palmSamples[127] + palmSamples[128]) / 2
    return HandBacklightReading(clipped * 100f / 4096f, median, region)
}
