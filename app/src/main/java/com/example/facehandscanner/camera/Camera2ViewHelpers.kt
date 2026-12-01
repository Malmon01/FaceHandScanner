package com.example.facehandscanner.camera

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Matrix
import android.graphics.RectF
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import android.view.TextureView
import android.view.WindowManager
import com.example.facehandscanner.core.Camera2Rules

// 2026-11-26 C10-3: moved from the removed Camera2 test screen (Camera2PreviewTest.kt); used by the face and hand screens.
private const val TAG = "Camera2Test"

/**
 * 2026-11-25 C4-1 test (user approved), TEST BUILDS ONLY: opens the same camera from a second client for [holdMs]
 * and releases it, to see the screen's "camera taken" handling on a phone without split screen (Tecno). Whether
 * Android lets this second client take the camera from the first in the same app is what the test shows; every
 * callback is logged (tag Camera2Test, event=grab_*).
 */
@SuppressLint("MissingPermission")
internal fun grabCameraForTest(context: Context, cameraId: String?, holdMs: Long = 5000L) {
    if (cameraId == null) { Log.w(TAG, "event=grab_skipped reason=no_camera_id"); return }
    val t = HandlerThread("Camera2Grab").also { it.start() }
    val h = Handler(t.looper)
    val manager = context.getSystemService(CameraManager::class.java)
    val started = SystemClock.elapsedRealtime()
    fun finish(camera: CameraDevice?, why: String) {
        runCatching { camera?.close() }
        Log.i(TAG, "event=grab_released why=$why heldMs=${SystemClock.elapsedRealtime() - started}")
        t.quitSafely()
    }
    try {
        Log.i(TAG, "event=grab_start id=$cameraId holdMs=$holdMs")
        manager.openCamera(cameraId, object : CameraDevice.StateCallback() {
            override fun onOpened(camera: CameraDevice) {
                Log.i(TAG, "event=grab_opened ms=${SystemClock.elapsedRealtime() - started}")
                h.postDelayed({ finish(camera, "hold_done") }, holdMs)
            }
            override fun onDisconnected(camera: CameraDevice) = finish(camera, "disconnected")
            override fun onError(camera: CameraDevice, error: Int) = finish(camera, "error_$error")
        }, h)
    } catch (error: Exception) {
        Log.w(TAG, "event=grab_failed", error); finish(null, "open_threw_${error.javaClass.simpleName}")
    }
}

internal fun camera2DisplayRotation(context: Context): Int {
    @Suppress("DEPRECATION")
    val rotation = if (Build.VERSION.SDK_INT >= 30) context.display?.rotation
        else context.getSystemService(WindowManager::class.java)?.defaultDisplay?.rotation
    return rotation ?: Surface.ROTATION_0
}

/** Centre-crop for the TextureView: aspect fix in portrait, rotate for landscape (Camera2Basic sample approach). */
internal fun camera2ApplyTransform(view: TextureView, size: Pair<Int, Int>?, rotation: Int) {
    val s = size ?: return
    val w = view.width.toFloat(); val h = view.height.toFloat()
    if (w <= 0f || h <= 0f) return
    val m = Matrix(); val cx = w / 2; val cy = h / 2
    if (rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270) {
        val viewRect = RectF(0f, 0f, w, h)
        val bufferRect = RectF(0f, 0f, s.second.toFloat(), s.first.toFloat())
        bufferRect.offset(cx - bufferRect.centerX(), cy - bufferRect.centerY())
        m.setRectToRect(viewRect, bufferRect, Matrix.ScaleToFit.FILL)
        val scale = maxOf(h / s.second, w / s.first)
        m.postScale(scale, scale, cx, cy)
        m.postRotate(90f * (rotation - 2), cx, cy)
    } else {
        val (sx, sy) = Camera2Rules.portraitCropScale(w, h, s.first, s.second)
        m.setScale(sx, sy, cx, cy)
        if (rotation == Surface.ROTATION_180) m.postRotate(180f, cx, cy)
    }
    view.setTransform(m)
}
