package com.example.facehandscanner.camera

import android.util.Size

enum class CameraRatio(
    val label: String,
    val widthPart: Int,
    val heightPart: Int
) {
    FOUR_THREE("4:3", 4, 3),
    SIXTEEN_NINE("16:9", 16, 9)
}

enum class CameraResolution(
    val widthPixels: Int
) {
    STANDARD(640),
    HIGH(1280),
    FULL_HD(1920)
}

data class CameraSettings(
    val ratio: CameraRatio = CameraRatio.FOUR_THREE,
    val resolution: CameraResolution = CameraResolution.STANDARD,
    val forceNormalHandExposure: Boolean = false
) {
    // ขนาดที่ขอจากกล้อง ขนาดจริงขึ้นอยู่กับอุปกรณ์และ use case ที่ใช้ร่วมกัน
    val preferredSize: Size
        get() {
            val width = resolution.widthPixels
            val height = width * ratio.heightPart / ratio.widthPart

            return Size(width, height)
        }

    val resolutionLabel: String
        get() {
            val size = preferredSize
            return "${size.width} × ${size.height}"
        }
}
