package com.example.facehandscanner.camera

/** Preparation state only. No on-face label and no gaze requirement. */
internal object FaceAttentionCue {
    const val INSTRUCTION = "ค้างนิ่ง… 1" // 2026-12-02: same text as the first count step
    const val FOCUS_INSTRUCTION = "กำลังปรับโฟกัส กรุณาค้างนิ่ง"

    fun guidance(flow: FaceCaptureFlow, currentFrameReady: Boolean, correction: FacePlacementHint): FacePlacementHint {
        // A genuine placement/pose/light failure keeps its actionable correction.
        if(correction.reason !in listOf("ready","sharpness","focus_pending","pre_focus_frame")) return correction
        if(flow.stage==FaceFlowStage.FOCUS) return FacePlacementHint("focus_pending",FOCUS_INSTRUCTION)
        if(flow.stage==FaceFlowStage.HOLD && (flow.awaitingPostFocusFrame || flow.reason=="pre_focus_frame"))
            return FacePlacementHint("pre_focus_frame","รอภาพใหม่หลังโฟกัส กรุณาค้างนิ่ง")
        if(correction.reason=="ready" && !currentFrameReady)
            return FacePlacementHint("await_new_analysis","รอผลใบหน้าใหม่ กรุณาค้างนิ่ง")
        if(correction.reason=="ready" && preparing(flow,currentFrameReady))
            return FacePlacementHint("ready",holdMessage(flow.progress))
        return correction
    }

    fun holdMessage(progress: Float): String = "ค้างนิ่ง… 1"

    fun isHoldMessage(text: String)=text==INSTRUCTION || text==holdMessage(.5f)

    fun countMessage(step: Int): String = when (step) {
        1 -> "ค้างนิ่ง… 1"
        2 -> "ค้างนิ่ง… 2  กำลังถ่าย"
        else -> "ค้างนิ่ง… 3  กำลังตรวจภาพ"
    }

    fun phaseChanged(hint: FacePlacementHint, displayed: String) = hint.text!=displayed &&
        hint.reason in listOf("ready","focus_pending","pre_focus_frame","await_new_analysis")

    fun preparing(flow: FaceCaptureFlow, currentFrameReady: Boolean) =
        flow.stage == FaceFlowStage.HOLD &&
            currentFrameReady && flow.framePrepared && flow.frameEligible

}
