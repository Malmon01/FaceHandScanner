package com.example.facehandscanner.camera

import android.content.Context
import java.io.File

internal object HandEncodedFailureEvidence {
    fun record(context: Context, jpeg: File, source: HandFrameResult, checked: HandCaptureVerification): Boolean = false
}
