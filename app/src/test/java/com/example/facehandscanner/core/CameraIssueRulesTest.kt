package com.example.facehandscanner.core

import com.example.facehandscanner.core.CameraIssueRules.StateType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraIssueRulesTest {
    private fun next(type: StateType, code: Int?, previous: CameraIssue? = null) = CameraIssueRules.fromState(type, code, previous)

    @Test fun normalOpenAndCloseAreNotIssues() {
        for (type in StateType.values()) if (type != StateType.PENDING_OPEN) assertNull(next(type, null))
    }

    @Test fun anotherAppUsingTheCameraWaitsThenRecovers() {
        val waiting = next(StateType.OPENING, CameraIssueRules.CAMERA_IN_USE)
        assertEquals(CameraIssue.Waiting(CameraIssueRules.IN_USE_TEXT, 2), waiting)
        assertEquals(CameraIssue.Waiting(CameraIssueRules.IN_USE_TEXT, 1), next(StateType.OPENING, CameraIssueRules.MAX_CAMERAS_IN_USE))
        assertEquals(CameraIssue.Recovered, next(StateType.OPEN, null, waiting))
    }

    @Test fun pendingOpenMeansWaiting() {
        assertEquals(CameraIssue.Waiting(CameraIssueRules.IN_USE_TEXT, null), next(StateType.PENDING_OPEN, null))
    }

    @Test fun otherRecoverableErrorReconnects() {
        assertEquals(CameraIssue.Waiting(CameraIssueRules.RECONNECT_TEXT, 3), next(StateType.OPENING, CameraIssueRules.OTHER_RECOVERABLE_ERROR))
    }

    @Test fun everyCriticalCodeFailsWithItsOwnMessage() {
        val codes = listOf(4, 5, 6, 7, 8)
        val texts = codes.map { (next(StateType.CLOSING, it) as CameraIssue.Failed).text }
        assertEquals(codes.size, texts.toSet().size)
        // Critical codes fail even if reported while CameraX is still opening.
        for (code in codes) assertTrue(next(StateType.OPENING, code) is CameraIssue.Failed)
    }

    @Test fun unknownErrorFollowsTheStateType() {
        assertTrue(next(StateType.CLOSED, 99) is CameraIssue.Failed)
        assertTrue(next(StateType.OPENING, 99) is CameraIssue.Waiting)
    }

    @Test fun repeatsAreDroppedAndFailureIsFinal() {
        val waiting = next(StateType.OPENING, 2)
        assertNull(next(StateType.OPENING, 2, waiting))
        val failed = next(StateType.CLOSING, 6, waiting)
        assertTrue(failed is CameraIssue.Failed)
        assertNull(next(StateType.OPEN, null, failed))
        assertNull(next(StateType.OPENING, 2, failed))
    }

    @Test fun openWithoutEarlierWaitingIsNotRecovered() {
        assertNull(next(StateType.OPEN, null, null))
        assertNull(next(StateType.OPEN, null, CameraIssue.Recovered))
    }

    @Test fun openAndCaptureFailuresHaveMessages() {
        assertEquals(CameraIssueRules.NO_CAMERA_TEXT, CameraIssueRules.openFailureText(NoCameraException()))
        assertEquals(CameraIssueRules.OPEN_FAILED_TEXT, CameraIssueRules.openFailureText(IllegalArgumentException()))
        assertEquals(5, (0..4).map(CameraIssueRules::captureText).toSet().size + 1) // 0 and 2 share the generic text
    }
}
