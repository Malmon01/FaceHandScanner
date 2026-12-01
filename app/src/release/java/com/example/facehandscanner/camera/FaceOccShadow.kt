package com.example.facehandscanner.camera

import android.content.Context
import android.graphics.Bitmap
import com.google.mlkit.vision.face.Face

/** Release source-set placeholder; no model, runtime work or measurements. */
internal class FaceOccShadow : AutoCloseable {
    companion object { const val ENABLED=false }
    fun evaluate(context: Context,image: Bitmap,face: Face?,permit: FaceSavePermit,trace: FacePoseCaptureTrace?,captured: FaceCapturedJpeg? = null,
                 glasses: FaceGlassesMask? = null) = FaceOccRules.unavailable("release_disabled")
    override fun close() = Unit
}
