package com.example.facehandscanner.camera

import kotlin.math.roundToInt

internal object FaceHatParsingInput {
    const val SIZE=512
    private val normalizedRgb = run {
        val mean=floatArrayOf(.485f,.456f,.406f)
        val std=floatArrayOf(.229f,.224f,.225f)
        Array(3) { channel ->
            FloatArray(256) { value -> (value / 255f - mean[channel]) / std[channel] }
        }
    }

    fun tensor(source: FacePixelSource, portrait: FacePixelRegion): FloatArray {
        val tensor=FacePixelSampling.rgbTensor(source,portrait,SIZE)
        val plane=SIZE*SIZE
        for(c in 0..2) for(i in 0 until plane) {
            val at=c*plane+i
            val rgb=(tensor[at]*255f).roundToInt().coerceIn(0,255)
            tensor[at]=normalizedRgb[c][rgb]
        }
        return tensor
    }
}
