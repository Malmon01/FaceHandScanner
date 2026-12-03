package com.example.facehandscanner.camera

/** Maps controller state to drawing only. Nothing here changes capture permission or time. */
internal object FaceGuideState {
    fun from(flow: FaceCaptureFlow, currentFrameReady: Boolean, countStep: Int = 0): FaceGuideFeedback {
        val capturing = flow.stage == FaceFlowStage.CAPTURE
        val holding = FaceAttentionCue.preparing(flow, currentFrameReady)
        // The existing controller preserves measured hold only for this bounded pause.
        // A real quality failure, expired frame, tracking reset or long pause clears it.
        val briefPause = flow.softlyPaused && flow.holdReason == "paused_invalid_interval_not_counted"
        val green = capturing || flow.stage in listOf(FaceFlowStage.VERIFY, FaceFlowStage.SAVE) || holding || briefPause
        val phase = when (flow.stage) {
            FaceFlowStage.ALIGN, FaceFlowStage.PAUSED -> FaceGuidePhase.ALIGN
            FaceFlowStage.FOCUS -> FaceGuidePhase.FOCUS
            FaceFlowStage.HOLD -> if (holding || briefPause) FaceGuidePhase.HOLD else FaceGuidePhase.ALIGN
            FaceFlowStage.CAPTURE -> FaceGuidePhase.CAPTURE
            FaceFlowStage.VERIFY, FaceFlowStage.SAVE -> FaceGuidePhase.VERIFY
            FaceFlowStage.SAVED -> FaceGuidePhase.SAVED
        }
        return FaceGuideFeedback(phase, if (green) flow.progress else 0f,
            countStep = countStep,
            preparationActive = holding || briefPause,
            frameEligible = currentFrameReady && flow.frameEligible,
            greenFrame = green)
    }
}
