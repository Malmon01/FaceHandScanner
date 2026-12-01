package com.example.facehandscanner.camera

import android.content.Context

/** Release cannot retain rejected JPEG evidence, even if a Debug arm marker remains. */
internal object FaceEyeCaptureEvidence {
    fun record(context: Context,captured: FaceCapturedJpeg,trace: FacePoseCaptureTrace?,
               accessories: FaceAccessoryCheck,rejection: FaceRejectionReason?,
               leftOpen: Float?,rightOpen: Float?,eyes: FaceEyeRegions?) = Unit
}
