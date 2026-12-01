package com.example.facehandscanner.camera

/** A single crop may misclassify hair/shadows. Confirmation never upgrades a rejection to CLEAR. */
internal object FaceAccessoryConfirmation {
    fun needsConfirmation(status: FaceAccessoryStatus) = status in setOf(
        FaceAccessoryStatus.HAT, FaceAccessoryStatus.SUNGLASSES, FaceAccessoryStatus.MASK)

    fun assess(primary: FaceAccessoryEvidence, confirmations: List<FaceAccessoryEvidence>): FaceAccessoryStatus {
        val first = FaceAccessoryRules.assess(primary)
        if (!needsConfirmation(first)) return first
        if (confirmations.size != 2) return FaceAccessoryStatus.UNCERTAIN
        val statuses = confirmations.map(FaceAccessoryRules::assess)
        if (FaceAccessoryStatus.UNAVAILABLE in statuses) return FaceAccessoryStatus.UNAVAILABLE
        return if (statuses.all { it == first }) first else FaceAccessoryStatus.UNCERTAIN
    }

    /** Tiny translations of the SAME full head, never padding, clipping or a different frame. */
    fun regions(head: FacePixelRegion, width: Int, height: Int): List<FacePixelRegion> {
        if (head.width() < 48 || head.height() < 48 || head.left < 0 || head.top < 0 ||
            head.right > width || head.bottom > height) return emptyList()
        val delta = maxOf(1, kotlin.math.round(head.width() * .01).toInt())
        if (head.left < delta || head.right > width - delta) return emptyList()
        return listOf(-delta, delta).map { dx ->
            FacePixelRegion(head.left + dx, head.top, head.right + dx, head.bottom)
        }
    }
}
