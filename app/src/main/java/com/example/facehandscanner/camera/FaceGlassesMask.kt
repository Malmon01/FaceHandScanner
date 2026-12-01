package com.example.facehandscanner.camera

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import java.nio.FloatBuffer

/** Parser pixels labelled eyeglasses (class 6), looked up in upright JPEG coordinates with the
 * same stretched portrait→grid mapping as eye visibility. Used only to discount a glasses frame
 * from the visible-face cheek measurement once glasses and both visible eyes are confirmed.
 * [margin] grid cells around a labelled pixel also count: device runs (16:18-16:20) left 1-3.6%
 * unlabelled frame-edge/shadow pixels on the upper cheek after the exact-label exclusion. */
class FaceGlassesMask internal constructor(private val portrait: FacePixelRegion, private val labels: ByteArray) {
    companion object { const val LABEL = 6; const val CHEEK_MARGIN = 4 }
    fun contains(x: Double, y: Double, margin: Int = 0): Boolean {
        val size=FaceHatParsingInput.SIZE
        if(labels.size!=size*size || portrait.width()<=0 || portrait.height()<=0 || margin<0) return false
        val gx=kotlin.math.floor((x-portrait.left)/portrait.width()*size).toInt()
        val gy=kotlin.math.floor((y-portrait.top)/portrait.height()*size).toInt()
        if(gx !in 0 until size || gy !in 0 until size) return false
        for(cy in maxOf(0,gy-margin)..minOf(size-1,gy+margin))
            for(cx in maxOf(0,gx-margin)..minOf(size-1,gx+margin))
                if((labels[cy*size+cx].toInt() and 255)==LABEL) return true
        return false
    }
}
