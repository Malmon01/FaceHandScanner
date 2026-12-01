package com.example.facehandscanner.camera

/** FaceAttribNet: RGB/255, NCHW, aspect-preserving area resize and centered BLACK padding.
 * Normalization is already inside the graph. No second mean/std normalization.
 */
internal object FaceAttributeSampling {
    const val SIZE=128
    fun tensor(source: FacePixelSource, face: FacePixelRegion): FloatArray {
        require(face.width()>0 && face.height()>0)
        val scale=SIZE.toDouble()/maxOf(face.width(),face.height())
        val width=if(face.width()>=face.height()) SIZE else kotlin.math.floor(face.width()*scale).toInt().coerceAtLeast(1)
        val height=if(face.height()>=face.width()) SIZE else kotlin.math.floor(face.height()*scale).toInt().coerceAtLeast(1)
        val resized=FacePixelSampling.accessoryTensor(source,face,width,height)
        // The upstream resize returns uint8 even when enlarging a small face.
        for(i in resized.indices) resized[i]=kotlin.math.round(resized[i]*255f)/255f
        val result=FloatArray(3*SIZE*SIZE)
        val left=(SIZE-width)/2;val top=(SIZE-height)/2
        for(c in 0..2) for(y in 0 until height)
            resized.copyInto(result,c*SIZE*SIZE+(top+y)*SIZE+left,c*width*height+y*width,c*width*height+(y+1)*width)
        return result
    }
}
