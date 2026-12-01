package com.example.facehandscanner.core

/**
 * 2026-11-25 step C4-1 (CameraX -> Camera2, user approved): Camera2 camera problems mapped to the face screen's own
 * [CameraIssue] states and Thai texts, so the Camera2 screen says exactly what the CameraX screen says.
 * Camera2 does not retry by itself (CameraX does), so each decision also says when to open the camera again.
 * Per the Android reference (CameraDevice.StateCallback, read 2026-11-25): after onDisconnected/onError the app
 * closes the camera; a camera that was taken is usable again "when the camera again becomes onCameraAvailable";
 * ERROR_CAMERA_DEVICE "needs to be re-opened"; ERROR_CAMERA_SERVICE may need a restart.
 */
object Camera2IssueRules {
    // CameraDevice.StateCallback error codes.
    const val ERROR_CAMERA_IN_USE = 1
    const val ERROR_MAX_CAMERAS_IN_USE = 2
    const val ERROR_CAMERA_DISABLED = 3
    const val ERROR_CAMERA_DEVICE = 4
    const val ERROR_CAMERA_SERVICE = 5

    enum class Reopen { NO, WHEN_AVAILABLE, NOW }

    /**
     * [fallback]: 2026-11-25 C5-4 (user approved, option B) — this phone cannot run our Camera2 setup (open or session
     * setup failed for a reason other than another app, a policy or the camera service), so the face screen moves to
     * CameraX until the app is updated. Removed with CameraX at C10.
     */
    data class Decision(val issue: CameraIssue, val reopen: Reopen, val fallback: Boolean = false)

    /** Another app (or the system) took the camera. */
    fun disconnected(): Decision =
        Decision(CameraIssue.Waiting(CameraIssueRules.IN_USE_TEXT, CameraIssueRules.CAMERA_IN_USE), Reopen.WHEN_AVAILABLE)

    /** [deviceRetryUsed]: a fatal device error already caused one reopen that did not last. */
    fun error(code: Int, deviceRetryUsed: Boolean): Decision = when (code) {
        ERROR_CAMERA_IN_USE -> Decision(CameraIssue.Waiting(CameraIssueRules.IN_USE_TEXT, CameraIssueRules.CAMERA_IN_USE), Reopen.WHEN_AVAILABLE)
        ERROR_MAX_CAMERAS_IN_USE -> Decision(CameraIssue.Waiting(CameraIssueRules.IN_USE_TEXT, CameraIssueRules.MAX_CAMERAS_IN_USE), Reopen.WHEN_AVAILABLE)
        ERROR_CAMERA_DISABLED -> failed(CameraIssueRules.CAMERA_DISABLED)
        ERROR_CAMERA_DEVICE -> if (deviceRetryUsed) failed(CameraIssueRules.CAMERA_FATAL_ERROR).copy(fallback = true)
            else Decision(CameraIssue.Waiting(CameraIssueRules.RECONNECT_TEXT, CameraIssueRules.OTHER_RECOVERABLE_ERROR), Reopen.NOW)
        ERROR_CAMERA_SERVICE -> failed(CameraIssueRules.CAMERA_FATAL_ERROR)
        else -> Decision(CameraIssue.Failed(CameraIssueRules.stateText(null), null), Reopen.NO)
    }

    /**
     * openCamera threw. [accessReason] is CameraAccessException.reason (1 disabled, 2 disconnected, 3 error,
     * 4 in use, 5 max cameras in use), or null for any other exception.
     */
    fun openFailed(accessReason: Int?, deviceRetryUsed: Boolean): Decision = when (accessReason) {
        1 -> error(ERROR_CAMERA_DISABLED, deviceRetryUsed)
        2 -> disconnected()
        3 -> error(ERROR_CAMERA_DEVICE, deviceRetryUsed)
        4 -> error(ERROR_CAMERA_IN_USE, deviceRetryUsed)
        5 -> error(ERROR_MAX_CAMERAS_IN_USE, deviceRetryUsed)
        else -> Decision(CameraIssue.Failed(CameraIssueRules.OPEN_FAILED_TEXT, null), Reopen.NO, fallback = true)
    }

    /**
     * 2026-11-25 C4-2 (user approved, option A): no frames for [CameraStallRules] time. Reopen once with the
     * "reconnecting" text; a second stall before the camera ran well again stops with the stall text.
     */
    fun stalled(retryUsed: Boolean): Decision =
        if (retryUsed) Decision(CameraIssue.Failed(CameraStallRules.TEXT, null), Reopen.NO)
        else Decision(CameraIssue.Waiting(CameraIssueRules.RECONNECT_TEXT, CameraIssueRules.OTHER_RECOVERABLE_ERROR), Reopen.NOW)

    /** The capture session could not be configured with our outputs. */
    fun configureFailed(): Decision = failed(CameraIssueRules.STREAM_CONFIG).copy(fallback = true)

    private fun failed(code: Int) = Decision(CameraIssue.Failed(CameraIssueRules.stateText(code), code), Reopen.NO)
}
