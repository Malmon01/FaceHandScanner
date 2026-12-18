package com.example.facehandscanner.camera

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 2026-11-23, user approved: TEST BUILDS ONLY. Keeps the camera JPEG of a rejected face photo in the app's private
 * storage (files/face_rejected, never shared or uploaded) so a wrong rejection can be checked later, e.g. the
 * "backlit" rejections on Tecno at 10:52. Callers must check BuildConfig.DEBUG. Keeps the newest [MAX_FILES] photos.
 * File name: yyyyMMdd_HHmmss_SSS_rot<degrees>.jpg (raw camera orientation) with a .txt holding the message.
 */
internal object FaceDebugRejectedPhotos {
    const val DIR = "face_rejected"
    /** 2026-11-24 D3-3: raw JPEGs of saved photos (test builds only), same naming and limit. */
    const val DIR_SAVED = "face_debug_saved"
    const val MAX_FILES = 300

    fun isJpeg(bytes: ByteArray) = bytes.size >= 4 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()

    fun keep(context: Context, jpeg: ByteArray, rotation: Int, message: String?, dirName: String = DIR): String? {
        // A JPEG starts with FF D8; anything else (e.g. a wiped buffer) is reported instead of saved.
        if (!isJpeg(jpeg)) {
            android.util.Log.w("FaceCaptureFlow", "event=debug_rejected_photo_skipped reason=not_jpeg size=${jpeg.size}")
            return null
        }
        try {
            val dir = File(context.filesDir, dirName).apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
            File(dir, "${stamp}_rot$rotation.jpg").writeBytes(jpeg)
            File(dir, "${stamp}_rot$rotation.txt").writeText(message ?: "")
            if (com.example.facehandscanner.BuildConfig.DEBUG) {
                DebugCaptureRecorder.recordAsync(context, dir, "${stamp}_rot$rotation", "face", DebugCaptureRecorder.startedLens.ifEmpty { null }, rotation, if (dirName == DIR_SAVED) "saved" else "rejected", message, MAX_FILES)
            }
            android.util.Log.i("FaceCaptureFlow", "event=debug_rejected_photo_kept dir=$dirName file=${stamp}_rot$rotation.jpg")
            return "${stamp}_rot$rotation"
        } catch (error: Exception) {
            android.util.Log.w("FaceCaptureFlow", "Could not keep rejected photo for diagnosis", error)
            return null
        }
    }
}
