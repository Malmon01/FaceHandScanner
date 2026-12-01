package com.example.facehandscanner.camera

import android.content.Context
import android.graphics.Bitmap
import com.example.facehandscanner.storage.SavedHandImage

/** Production builds never retain rejected images. */
internal object HandRejectionEvidence {
    fun maintain(context: Context) {}
    fun recordOriginal(context: Context,original: Bitmap,checked: HandCaptureVerification): Boolean=false
    fun recordEncoded(context: Context,original: Bitmap?,pending: SavedHandImage,source: HandFrameResult,
                      checked: HandCaptureVerification,stage: String): Boolean=false
}
