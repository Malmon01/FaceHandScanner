package com.example.facehandscanner.camera
import android.content.Context
/** Release never records diagnostic camera JPEGs. */
internal object FaceHandCaptureEvidence {
    fun record(context: Context,captured: FaceCapturedJpeg,trace: FacePoseCaptureTrace?)=Unit
}
