package com.example.facehandscanner.camera

internal enum class FaceFlowStage { ALIGN, FOCUS, HOLD, CAPTURE, VERIFY, SAVE, SAVED, PAUSED }
internal enum class FaceFlowAction { NONE, FOCUS, CAPTURE }
internal data class FaceFlowDecision(val action: FaceFlowAction = FaceFlowAction.NONE, val reason: String)

/** Main-thread state machine, also exercised end-to-end by sequence regression tests.
 * Quality failures revoke permission immediately; they do not invalidate a completed AF.
 * Timestamps/geometry stay in memory only. No images are retained by this controller.
 */
internal class FaceCaptureFlow(requiredHoldMs: Long = FaceAutoCaptureGate.HOLD_DURATION_MS) {
    companion object { const val FOCUS_TIMEOUT_MS = 1500L }
    private val hold = FaceAutoCaptureGate(requiredHoldMs)
    var stage = FaceFlowStage.ALIGN; private set
    var token = 0L; private set
    var reason = "initial"; private set
    val softlyPaused get() = stage == FaceFlowStage.HOLD && reason == "quality_paused"
    val awaitingPostFocusFrame get() = stage == FaceFlowStage.HOLD && reason == "await_post_focus_frame"
    val progress get() = if (prepared || softlyPaused) hold.progress else 0f
    val framePrepared get() = prepared
    val frameEligible get() = eligible
    val holdReason get() = hold.reason
    var focusOutcome = "not_requested"; private set
    val busy get() = stage in listOf(FaceFlowStage.FOCUS, FaceFlowStage.CAPTURE, FaceFlowStage.VERIFY, FaceFlowStage.SAVE)
    private var sessionAt = 0L
    private var lastAt = 0L
    private var focusAfter = 0L
    private var lastFocusAttempt = 0L
    private var focusAnchor: FaceHoldSample? = null
    private var eligible = false
    private var prepared = false

    fun reset(now: Long, paused: Boolean = false) {
        token++; hold.reset(); eligible = false; prepared = false; lastAt = 0L
        sessionAt = now; focusAfter = 0L; lastFocusAttempt = 0L; focusAnchor = null
        stage = if (paused) FaceFlowStage.PAUSED else FaceFlowStage.ALIGN
        reason = if (paused) "paused" else "new_session"
        focusOutcome = "not_requested"
    }

    fun accepts(request: Long) = request == token && stage != FaceFlowStage.PAUSED
    fun isPreFocusFrame(imageAt: Long) = stage == FaceFlowStage.HOLD && imageAt <= focusAfter
    fun isNewFrame(imageAt: Long) = imageAt >= sessionAt && (lastAt == 0L || imageAt > lastAt)
    fun completeFocus(request: Long, now: Long, outcome: String = "completed"): Boolean {
        if (!accepts(request) || stage != FaceFlowStage.FOCUS) return false
        focusOutcome = outcome
        stage = FaceFlowStage.HOLD; focusAfter = now; hold.reset(); eligible = false; prepared = false
        reason = "await_post_focus_frame"
        return true
    }

    fun observe(sample: FaceHoldSample?, positioned: Boolean, sharp: Boolean,
                imageAt: Long, now: Long, canPause: Boolean = false): FaceFlowDecision {
        fun decision(why: String, action: FaceFlowAction = FaceFlowAction.NONE): FaceFlowDecision {
            reason = why; return FaceFlowDecision(action, why)
        }
        if (stage in listOf(FaceFlowStage.PAUSED, FaceFlowStage.CAPTURE, FaceFlowStage.VERIFY, FaceFlowStage.SAVE, FaceFlowStage.SAVED))
            return decision("stage_locked")
        // A duplicate/old delivery must neither advance nor overwrite a newer decision.
        if (!isNewFrame(imageAt)) return decision("old_frame")
        if (!FaceCaptureRules.isFresh(imageAt, now)) {
            eligible = false; prepared = false; hold.reset(); return decision("stale_frame")
        }
        lastAt = imageAt
        val anchor = focusAnchor
        val changedPerson = anchor?.trackingId != null && sample != null && anchor.trackingId != sample.trackingId
        val movedFocus = anchor != null && sample != null && (
            kotlin.math.abs(anchor.centerX-sample.centerX) > 0.08f ||
            kotlin.math.abs(anchor.centerY-sample.centerY) > 0.08f ||
            kotlin.math.abs(anchor.width-sample.width) > anchor.width*0.20f ||
            kotlin.math.abs(anchor.height-sample.height) > anchor.height*0.20f)
        if (changedPerson || movedFocus) {
            token++; stage = FaceFlowStage.ALIGN; focusAnchor = null; hold.reset(); eligible = false
        }
        // Quality alone is not preparation: AF must finish and a newer image must pass.
        prepared = false
        eligible = false
        if (!positioned || sample == null) {
            if (canPause) hold.pause(imageAt, now) else hold.reset()
            return decision(if (changedPerson) "tracking_changed_blocked"
                else if (canPause) "quality_paused" else "quality_blocked")
        }
        // A pre-AF image cannot judge the outcome of the AF that just completed,
        // even when callback delivery was delayed beyond the retry interval.
        if (isPreFocusFrame(imageAt)) { hold.reset(); return decision("pre_focus_frame") }
        if (stage == FaceFlowStage.ALIGN || (stage == FaceFlowStage.HOLD && !sharp && now-lastFocusAttempt >= 2500L)) {
            lastFocusAttempt = now
            focusOutcome = "pending"
            token++; focusAnchor = sample; stage = FaceFlowStage.FOCUS; hold.reset()
            return decision(if (changedPerson) "tracking_changed_focus" else "focus_requested", FaceFlowAction.FOCUS)
        }
        if (stage == FaceFlowStage.FOCUS) return decision("focus_pending")
        if (!sharp) { hold.pause(imageAt, now); return decision("sharpness_blocked") }
        // Message pacing must neither reset measured stillness nor grant a shutter.
        // Every counted sample still needs the unchanged freshness/quality/motion rules.
        prepared = true
        eligible = true
        if (!hold.update(sample, true, imageAt, now)) return decision("accumulating_hold")
        // Heavy accessory/feature checks apply to the captured photo before any save.
        if (!eligible) return decision("permission_revoked")
        token++; stage = FaceFlowStage.CAPTURE
        return decision("shutter_requested", FaceFlowAction.CAPTURE)
    }

    fun expire(now: Long): Boolean {
        if (stage !in listOf(FaceFlowStage.ALIGN, FaceFlowStage.FOCUS, FaceFlowStage.HOLD) ||
            FaceCaptureRules.isFresh(lastAt, now)) return false
        val changed = prepared || eligible || progress > 0f
        eligible = false; prepared = false
        // Withdraw permission and visible progress, not historical comparisons. The next
        // distinct frame still must be fresh, pass all quality gates and satisfy the
        // unchanged 800ms source-gap / motion / tracking rules in FaceAutoCaptureGate.
        // Resetting history here made 300–600ms inference unable to accumulate reliably.
        // AF has its own bounded timeout. Frame expiry cannot cancel/restart that operation.
        reason = "await_fresh_frame"
        return changed
    }

    /** A frame without usable hand evidence (pending, stale, inference error) cannot count
     * toward stillness, so measured hold restarts. Unlike reset(), the AF token and any
     * in-flight analysis survive: a slow hand pass must not discard the next joint result.
     */
    fun revoke(why: String) {
        if (stage !in listOf(FaceFlowStage.ALIGN, FaceFlowStage.FOCUS, FaceFlowStage.HOLD)) return
        eligible = false; prepared = false; hold.reset(); reason = why
    }

    /** Final synchronous check, immediately before CameraX.takePicture().
     * An old callback cannot reset a newer session. A failed current request
     * returns to alignment and invalidates its pending callbacks.
     */
    fun authorizeShutter(request: Long, frame: FaceShutterFrame?, latestSequence: Long?, now: Long): FaceShutterDecision {
        if (!accepts(request) || stage != FaceFlowStage.CAPTURE)
            return FaceShutterDecision(false, "old_request", "รอผลใบหน้าใหม่ กรุณาค้างนิ่ง")
        val decision = FaceShutterRules.assess(frame, latestSequence, now)
        val result = if (!eligible && decision.allowed)
            FaceShutterDecision(false, "permission_revoked", "รอผลใบหน้าใหม่ กรุณาค้างนิ่ง") else decision
        if (!result.allowed) reset(now)
        return result
    }

    fun jpegReceived(request: Long): Boolean {
        if (!accepts(request) || stage != FaceFlowStage.CAPTURE) return false
        stage = FaceFlowStage.VERIFY; reason = "jpeg_received"; return true
    }
    fun saving(request: Long): Boolean {
        if (!accepts(request) || stage != FaceFlowStage.VERIFY) return false
        stage = FaceFlowStage.SAVE; reason = "jpeg_verified"; return true
    }
    fun saved(request: Long): Boolean {
        if (!accepts(request) || stage != FaceFlowStage.SAVE) return false
        stage = FaceFlowStage.SAVED; hold.reset(); reason = "saved"; return true
    }
}
