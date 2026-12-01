package com.example.facehandscanner.core

/** What the screen should tell the user about the camera itself (2026-11-17). */
sealed class CameraIssue {
    abstract val code: Int?

    /** CameraX is retrying by itself; pause auto capture and say why. */
    data class Waiting(val text: String, override val code: Int?) : CameraIssue()

    /** CameraX will not retry; close the camera and offer retry / switch camera. */
    data class Failed(val text: String, override val code: Int?) : CameraIssue()

    /** The camera streams again after [Waiting]. */
    object Recovered : CameraIssue() { override val code: Int? = null }
}

/** No camera matches the requested facing on this device. */
class NoCameraException : IllegalStateException("ไม่พบกล้องที่เลือก")

/**
 * Maps CameraX camera states and capture errors to user messages. Codes are androidx.camera.core.CameraState
 * and ImageCaptureException numbers, kept as literals so ERROR_CAMERA_REMOVED (8, CameraX 1.6) is covered
 * on 1.5.3 too. Reference: https://developer.android.com/reference/androidx/camera/core/CameraState
 */
object CameraIssueRules {
    enum class StateType { PENDING_OPEN, OPENING, OPEN, CLOSING, CLOSED }

    const val MAX_CAMERAS_IN_USE = 1
    const val CAMERA_IN_USE = 2
    const val OTHER_RECOVERABLE_ERROR = 3
    const val STREAM_CONFIG = 4
    const val CAMERA_DISABLED = 5
    const val CAMERA_FATAL_ERROR = 6
    const val DO_NOT_DISTURB_MODE_ENABLED = 7
    const val CAMERA_REMOVED = 8

    const val IN_USE_TEXT = "กล้องถูกแอปอื่นใช้อยู่ กำลังรอให้กล้องว่าง"
    const val RECONNECT_TEXT = "กล้องขัดข้องชั่วคราว กำลังเชื่อมต่อใหม่"
    const val NO_CAMERA_TEXT = "เครื่องนี้ไม่มีกล้องด้านนี้ กรุณาสลับกล้อง"
    const val OPEN_FAILED_TEXT = "เปิดกล้องไม่สำเร็จ ลองสลับกล้อง หรือรีสตาร์ทเครื่อง"

    private val critical = setOf(STREAM_CONFIG, CAMERA_DISABLED, CAMERA_FATAL_ERROR, DO_NOT_DISTURB_MODE_ENABLED, CAMERA_REMOVED)

    fun stateText(code: Int?): String = when (code) {
        MAX_CAMERAS_IN_USE, CAMERA_IN_USE -> IN_USE_TEXT
        OTHER_RECOVERABLE_ERROR -> RECONNECT_TEXT
        STREAM_CONFIG -> "กล้องไม่รองรับการตั้งค่านี้ ลองสลับกล้อง"
        CAMERA_DISABLED -> "เครื่องนี้ไม่อนุญาตให้ใช้กล้อง ตรวจการตั้งค่าเครื่อง"
        CAMERA_FATAL_ERROR -> "กล้องมีปัญหา ลองสลับกล้อง หรือรีสตาร์ทเครื่อง"
        DO_NOT_DISTURB_MODE_ENABLED -> "ปิดโหมดห้ามรบกวน แล้วลองใหม่"
        CAMERA_REMOVED -> "กล้องถูกถอดออก ลองสลับกล้อง"
        else -> "กล้องหยุดทำงาน ลองสลับกล้อง หรือรีสตาร์ทเครื่อง"
    }

    /**
     * Next issue for a camera state, or null when nothing should change. [previous] is the last issue sent,
     * so repeats are dropped, [CameraIssue.Recovered] follows only a [CameraIssue.Waiting], and a
     * [CameraIssue.Failed] is final. A normal close (no error) is never an issue.
     */
    fun fromState(type: StateType, errorCode: Int?, previous: CameraIssue?): CameraIssue? {
        if (previous is CameraIssue.Failed) return null
        val next: CameraIssue? = when {
            errorCode != null && (errorCode in critical || type == StateType.CLOSING || type == StateType.CLOSED) ->
                CameraIssue.Failed(stateText(errorCode), errorCode)
            errorCode != null -> CameraIssue.Waiting(if (errorCode in setOf(MAX_CAMERAS_IN_USE, CAMERA_IN_USE)) IN_USE_TEXT else RECONNECT_TEXT, errorCode)
            // CameraX parks here when the device is busy and every reopen attempt failed.
            type == StateType.PENDING_OPEN -> CameraIssue.Waiting(IN_USE_TEXT, null)
            type == StateType.OPEN && previous is CameraIssue.Waiting -> CameraIssue.Recovered
            else -> null
        }
        return next.takeIf { it != previous && !(it is CameraIssue.Recovered && previous !is CameraIssue.Waiting) }
    }

    fun openFailureText(error: Throwable): String = if (error is NoCameraException) NO_CAMERA_TEXT else OPEN_FAILED_TEXT

    /** ImageCaptureException.imageCaptureError: 0 unknown, 1 file IO, 2 capture failed, 3 camera closed, 4 invalid camera. */
    fun captureText(imageCaptureError: Int): String = when (imageCaptureError) {
        1 -> "บันทึกภาพไม่สำเร็จ ตรวจพื้นที่ในเครื่องแล้วถ่ายใหม่"
        3 -> "กล้องถูกปิดระหว่างถ่าย กรุณาถ่ายใหม่"
        4 -> "กล้องไม่พร้อม ลองสลับกล้องแล้วถ่ายใหม่"
        else -> "ถ่ายภาพไม่สำเร็จ กรุณาถ่ายใหม่"
    }
}
