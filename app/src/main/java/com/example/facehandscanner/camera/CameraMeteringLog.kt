package com.example.facehandscanner.camera

import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.os.SystemClock
import android.util.Log

/**
 * 2026-11-25 (user approved), TEST BUILDS ONLY, log only: what each screen asks the camera for and what the camera
 * metered, so the CameraX face screen and the Camera2 test screen can be compared under backlight (C3-2 found Camera2
 * exposing the face ~1 stop brighter). Tag CameraMetering.
 * - The first preview request and every still request: every key in the request, vendor keys included (event=request_keys).
 * - Every second, and for every still result: exposure, ISO, frame time, AE state, faces the camera found (event=metering).
 * No decision reads any of this.
 */
internal class CameraMeteringLog(private val source: String) {
    private var lastAt = 0L
    private var previewKeysLogged = false

    fun onResult(request: CaptureRequest, result: TotalCaptureResult) {
        if (!com.example.facehandscanner.BuildConfig.DEBUG) return
        try {
            val still = request.get(CaptureRequest.CONTROL_CAPTURE_INTENT) == CaptureRequest.CONTROL_CAPTURE_INTENT_STILL_CAPTURE
            val now = SystemClock.elapsedRealtime()
            if (still || !previewKeysLogged) {
                previewKeysLogged = previewKeysLogged || !still
                Log.i(TAG, "event=request_keys source=$source kind=${if (still) "still" else "preview"} ${describeRequest(request)}")
            }
            if (!still && now - lastAt < 1000) return
            lastAt = now
            Log.i(TAG, "event=metering source=$source kind=${if (still) "still" else "preview"} ${describeResult(result)}")
        } catch (error: Exception) {
            Log.w(TAG, "event=metering_log_failed source=$source", error)
        }
    }

    companion object {
        const val TAG = "CameraMetering"

        fun describeRequest(request: CaptureRequest): String =
            request.keys.sortedBy { it.name }.joinToString(" ") { key ->
                @Suppress("UNCHECKED_CAST")
                "${key.name}=${format(request.get(key as CaptureRequest.Key<Any>))}"
            }

        fun describeResult(r: CaptureResult): String {
            val exp = r.get(CaptureResult.SENSOR_EXPOSURE_TIME)
            val frame = r.get(CaptureResult.SENSOR_FRAME_DURATION)
            return "exposureUs=${exp?.div(1000)} iso=${r.get(CaptureResult.SENSOR_SENSITIVITY)} frameUs=${frame?.div(1000)} " +
                "aeState=${r.get(CaptureResult.CONTROL_AE_STATE)} aeMode=${r.get(CaptureResult.CONTROL_AE_MODE)} " +
                "aeRegions=${format(r.get(CaptureResult.CONTROL_AE_REGIONS))} fpsRange=${r.get(CaptureResult.CONTROL_AE_TARGET_FPS_RANGE)} " +
                "aeComp=${r.get(CaptureResult.CONTROL_AE_EXPOSURE_COMPENSATION)} sceneMode=${r.get(CaptureResult.CONTROL_SCENE_MODE)} " +
                "faceDetectMode=${r.get(CaptureResult.STATISTICS_FACE_DETECT_MODE)} faces=${r.get(CaptureResult.STATISTICS_FACES)?.size} " +
                "boost=${r.get(CaptureResult.CONTROL_POST_RAW_SENSITIVITY_BOOST)} frame=${r.frameNumber}"
        }

        private fun format(value: Any?): String = when (value) {
            null -> "null"
            is IntArray -> value.contentToString()
            is LongArray -> value.contentToString()
            is FloatArray -> value.contentToString()
            is ByteArray -> value.contentToString()
            is BooleanArray -> value.contentToString()
            is DoubleArray -> value.contentToString()
            is Array<*> -> value.joinToString(",", "[", "]") { format(it) }
            else -> value.toString().replace(' ', '_')
        }
    }
}
