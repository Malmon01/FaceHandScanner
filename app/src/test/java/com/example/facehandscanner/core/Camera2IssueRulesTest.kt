package com.example.facehandscanner.core

import com.example.facehandscanner.core.Camera2IssueRules.Reopen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// 2026-11-25 C4-1: Camera2 problems give the same states and texts as the CameraX face screen.
class Camera2IssueRulesTest {
    @Test fun takenCameraWaitsAndReopensWhenAvailable() {
        for (d in listOf(Camera2IssueRules.disconnected(), Camera2IssueRules.error(1, false), Camera2IssueRules.error(2, true))) {
            assertTrue(d.issue is CameraIssue.Waiting)
            assertEquals(CameraIssueRules.IN_USE_TEXT, (d.issue as CameraIssue.Waiting).text)
            assertEquals(Reopen.WHEN_AVAILABLE, d.reopen)
        }
    }

    @Test fun deviceErrorReopensOnceThenFails() {
        val first = Camera2IssueRules.error(Camera2IssueRules.ERROR_CAMERA_DEVICE, deviceRetryUsed = false)
        assertEquals(CameraIssue.Waiting(CameraIssueRules.RECONNECT_TEXT, CameraIssueRules.OTHER_RECOVERABLE_ERROR), first.issue)
        assertEquals(Reopen.NOW, first.reopen)
        val second = Camera2IssueRules.error(Camera2IssueRules.ERROR_CAMERA_DEVICE, deviceRetryUsed = true)
        assertEquals(CameraIssue.Failed(CameraIssueRules.stateText(CameraIssueRules.CAMERA_FATAL_ERROR), CameraIssueRules.CAMERA_FATAL_ERROR), second.issue)
        assertEquals(Reopen.NO, second.reopen)
    }

    @Test fun disabledServiceAndUnknownFailWithTheScreenTexts() {
        assertEquals(CameraIssueRules.stateText(CameraIssueRules.CAMERA_DISABLED),
            (Camera2IssueRules.error(Camera2IssueRules.ERROR_CAMERA_DISABLED, false).issue as CameraIssue.Failed).text)
        assertEquals(CameraIssueRules.stateText(CameraIssueRules.CAMERA_FATAL_ERROR),
            (Camera2IssueRules.error(Camera2IssueRules.ERROR_CAMERA_SERVICE, false).issue as CameraIssue.Failed).text)
        assertEquals(CameraIssueRules.stateText(null), (Camera2IssueRules.error(99, false).issue as CameraIssue.Failed).text)
        for (code in listOf(3, 5, 99)) assertEquals(Reopen.NO, Camera2IssueRules.error(code, false).reopen)
    }

    @Test fun openFailuresMapByAccessReason() {
        assertEquals(Reopen.WHEN_AVAILABLE, Camera2IssueRules.openFailed(4, false).reopen)   // CAMERA_IN_USE
        assertEquals(Reopen.WHEN_AVAILABLE, Camera2IssueRules.openFailed(5, false).reopen)   // MAX_CAMERAS_IN_USE
        assertEquals(Reopen.WHEN_AVAILABLE, Camera2IssueRules.openFailed(2, false).reopen)   // CAMERA_DISCONNECTED
        assertEquals(Reopen.NOW, Camera2IssueRules.openFailed(3, false).reopen)              // CAMERA_ERROR, first time
        assertTrue(Camera2IssueRules.openFailed(1, false).issue is CameraIssue.Failed)        // CAMERA_DISABLED
        assertEquals(CameraIssue.Failed(CameraIssueRules.OPEN_FAILED_TEXT, null), Camera2IssueRules.openFailed(null, false).issue)
    }

    @Test fun configureFailureUsesStreamConfigText() {
        val d = Camera2IssueRules.configureFailed()
        assertEquals(CameraIssueRules.stateText(CameraIssueRules.STREAM_CONFIG), (d.issue as CameraIssue.Failed).text)
        assertEquals(Reopen.NO, d.reopen)
    }

    // C4-2 option A: a stall reopens once, a second stall stops with the CameraX screen's stall text.
    @Test fun stallReopensOnceThenStops() {
        val first = Camera2IssueRules.stalled(retryUsed = false)
        assertEquals(CameraIssue.Waiting(CameraIssueRules.RECONNECT_TEXT, CameraIssueRules.OTHER_RECOVERABLE_ERROR), first.issue)
        assertEquals(Reopen.NOW, first.reopen)
        val second = Camera2IssueRules.stalled(retryUsed = true)
        assertEquals(CameraIssue.Failed(CameraStallRules.TEXT, null), second.issue)
        assertEquals(Reopen.NO, second.reopen)
    }

    // 2026-11-25 C5-4 option B: only "this phone cannot run our Camera2 setup" moves the face screen to CameraX.
    @Test fun fallbackOnlyForSetupFailures() {
        assertTrue(Camera2IssueRules.configureFailed().fallback)
        assertTrue(Camera2IssueRules.openFailed(null, false).fallback)
        assertTrue(Camera2IssueRules.error(Camera2IssueRules.ERROR_CAMERA_DEVICE, deviceRetryUsed = true).fallback)
        assertEquals(false, Camera2IssueRules.error(Camera2IssueRules.ERROR_CAMERA_DEVICE, deviceRetryUsed = false).fallback)
        for (d in listOf(Camera2IssueRules.disconnected(), Camera2IssueRules.error(1, false), Camera2IssueRules.error(2, false),
                Camera2IssueRules.error(3, false), Camera2IssueRules.error(5, false), Camera2IssueRules.openFailed(1, false),
                Camera2IssueRules.openFailed(4, false), Camera2IssueRules.stalled(true), Camera2IssueRules.stalled(false)))
            assertEquals(false, d.fallback)
    }
}
