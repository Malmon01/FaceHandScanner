package com.example.facehandscanner.camera

class HandPoseStabilizer {

    private var candidateKey = ""
    private var candidateSince = 0L
    private var consecutiveCount = 0
    private var lastAnalysisStartedAt = 0L

    private val stableDurationMs = 250L
    private val maxResultDelayMs = 800L
    private val maxFrameGapMs = 1000L

    fun update(
        result: HandFrameResult,
        now: Long
    ): HandFrameResult {
        if (result.error || result.handCount == 0) {
            reset()
            return result
        }

        if (result.handCount != 1) {
            reset()
            return uncertain(result)
        }

        val startedAt = result.analysisStartedAtMs
        val delayMs = now - startedAt

        if (
            startedAt <= 0L ||
            delayMs < 0L ||
            delayMs > maxResultDelayMs
        ) {
            reset()
            return uncertain(result)
        }

        if (lastAnalysisStartedAt != 0L) {
            val gapMs = startedAt - lastAnalysisStartedAt

            if (gapMs <= 0L) {
                reset()
                return uncertain(result)
            }

            // เว้นช่วงนาน ให้เริ่มยืนยันใหม่
            if (gapMs > maxFrameGapMs) {
                reset()
            }
        }

        lastAnalysisStartedAt = startedAt

        val side = result.handSides.singleOrNull()
            ?: HandSide.UNKNOWN
        val pose = result.handPoses.singleOrNull()
            ?: HandPose.UNKNOWN
        val facing = result.handFacings.singleOrNull()
            ?: HandFacing.UNKNOWN

        if (
            side == HandSide.UNKNOWN ||
            pose == HandPose.UNKNOWN ||
            facing != HandFacing.PALM
        ) {
            reset()
            return uncertain(result)
        }

        val key = "${side.name}:${pose.name}:${facing.name}"

        if (key != candidateKey) {
            candidateKey = key
            candidateSince = startedAt
            consecutiveCount = 1
            return uncertain(result)
        }

        consecutiveCount = (consecutiveCount + 1).coerceAtMost(2)

        val stable =
            consecutiveCount >= 2 &&
                    startedAt - candidateSince >= stableDurationMs

        return if (stable) result else uncertain(result)
    }

    private fun uncertain(result: HandFrameResult): HandFrameResult {
        return result.copy(
            handPoses = List(result.handCount.coerceAtLeast(0)) {
                HandPose.UNKNOWN
            }
        )
    }

    fun reset() {
        candidateKey = ""
        candidateSince = 0L
        consecutiveCount = 0
        lastAnalysisStartedAt = 0L
    }
}