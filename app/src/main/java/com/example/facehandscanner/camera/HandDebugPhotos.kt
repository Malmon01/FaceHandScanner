package com.example.facehandscanner.camera

import android.content.Context
import android.util.Log
import com.example.facehandscanner.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 2026-11-30: TEST BUILDS ONLY hand photo evidence for capture review. */
internal object HandDebugPhotos {
    const val DIR_REJECTED = "hand_rejected"
    const val DIR_SAVED = "hand_debug_saved"
    const val MAX_FILES = 300

    fun keep(context: Context, jpeg: ByteArray, rotation: Int, lens: String, message: String?, dirName: String) {
        if (!BuildConfig.DEBUG) return
        try {
            if (jpeg.size < 2 || jpeg[0] != 0xFF.toByte() || jpeg[1] != 0xD8.toByte()) {
                Log.w("HandCapture", "event=debug_hand_photo_skipped reason=not_jpeg size=${jpeg.size}")
                return
            }
            val dir = File(context.filesDir, dirName).apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
            val baseName = "${stamp}_${lens}_rot$rotation"
            File(dir, "$baseName.jpg").writeBytes(jpeg)
            File(dir, "$baseName.txt").writeText(message ?: "")
            if (BuildConfig.DEBUG) {
                DebugCaptureRecorder.recordAsync(context, dir, baseName, "hand", lens, rotation, if (dirName == DIR_SAVED) "saved" else "rejected", message, MAX_FILES)
            }
            Log.i("HandCapture", "event=debug_hand_photo_kept dir=$dirName file=$baseName.jpg")
        } catch (error: Exception) {
            Log.w("HandCapture", "Could not keep hand photo for diagnosis", error)
        }
    }
}
