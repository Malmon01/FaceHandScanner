package com.example.facehandscanner.camera

import androidx.compose.ui.geometry.Rect

/** The accepted model preprocessing envelope; these values are unchanged. */
internal object FaceHeadGeometry {
    const val SIDE = 0.15f
    const val TOP = 0.38f
    const val BOTTOM = 0.06f
}

/** All values are in the SAME clipped PreviewView/overlay coordinate space. */
object FaceGuideGeometry {
    fun calculate(previewWidth: Float, previewHeight: Float): Rect {
        if (!previewWidth.isFinite() || !previewHeight.isFinite() ||
            previewWidth <= 0f || previewHeight <= 0f) return Rect.Zero
        // 2026-11-23 (F1): sized for a comfortable arm's length on the full 3:4 frame. On Tecno a relaxed hold gave a
        // face ~410 px wide on a 720x960 preview; at GUIDE_WIDTH_OF_PREVIEW that is ~0.85 of the oval, mid-range.
        // The oval no longer has to guarantee head room for every accepted size: FacePlacementRules.assess checks the
        // head envelope against the preview directly. The height cap keeps room for the guidance text above it.
        val width = minOf(previewWidth * GUIDE_WIDTH_OF_PREVIEW, previewHeight * GUIDE_HEIGHT_OF_PREVIEW / GUIDE_HEIGHT_PER_WIDTH)
        val height = width * GUIDE_HEIGHT_PER_WIDTH
        val left = (previewWidth - width) / 2f
        val top = (previewHeight - height) / 2f
        return Rect(left, top, left + width, top + height)
    }

    /** Fixed text region immediately above the oval. Its size never depends on text. */
    fun guidanceBounds(previewWidth: Float, previewHeight: Float,
                       requestedHeight: Float, gap: Float, sidePadding: Float): Rect {
        if (!listOf(requestedHeight, gap, sidePadding).all { it.isFinite() } ||
            requestedHeight <= 0f || gap < 0f || sidePadding < 0f) return Rect.Zero
        val guide = calculate(previewWidth, previewHeight)
        if (guide.width <= 0f) return Rect.Zero
        val bottom = (guide.top - gap).coerceAtLeast(0f)
        val height = requestedHeight.coerceAtMost(bottom)
        val left = sidePadding.coerceAtMost(previewWidth * 0.25f)
        return Rect(left, bottom - height, previewWidth - left, bottom)
    }

    // The visible face outline is centered on the same target used by placement rules.
    // It is a guide, not a requirement to match the user's anatomy pixel for pixel.
    fun faceTarget(guide: Rect): Rect {
        val w = guide.width * TARGET_WIDTH_RATIO
        val h = guide.height * TARGET_HEIGHT_RATIO
        return Rect(guide.center.x - w / 2, guide.center.y - h / 2,
            guide.center.x + w / 2, guide.center.y + h / 2)
    }

    /** An approximate anatomical reference, not a pixel-perfect landmark acceptance test. */
    fun eyeBandY(guide: Rect): Float {
        val target = faceTarget(guide)
        return target.top + target.height * 0.40f
    }

    const val CONTINUING_SIZE_SLACK = 0.04f
    const val CONTINUING_CENTER_SLACK = 0.02f
    // Keep the target inside the READY width range (0.75–0.95), since size is checked before centering.
    const val TARGET_WIDTH_RATIO = 0.82f
    const val TARGET_HEIGHT_RATIO = 0.76f
    // 2026-12-15 arm's-length shots often failed sharpness: 0.60–0.70 passed 3/22, versus 31/37 at 0.75–0.90.
    const val MIN_WIDTH_RATIO = 0.75f
    /**
     * 2026-11-23: the user had to stretch the arm fully on Tecno Spark 40 5G: of 471 live preview frames none was
     * "too far", 126 were "too close" (0.86-1.40) and READY sat at 0.81-0.87, right under the old 0.86 limit.
     * Accept up to 0.95 now; a face passes only if the whole head envelope (FaceHeadGeometry) stays on screen
     * ([FacePlacementRules.assess] with preview).
     */
    const val MAX_WIDTH_RATIO = 0.95f
    /** F1 2026-11-23: oval width as a share of the preview width, and the most of the preview height it may take. */
    const val GUIDE_WIDTH_OF_PREVIEW = 0.67f
    // 0.72 keeps the visible target's head envelope (hair 0.38 above) on screen in landscape too (640x480 test);
    // portrait 720x960 is width-limited (482 px) either way.
    const val GUIDE_HEIGHT_OF_PREVIEW = 0.72f
    const val GUIDE_HEIGHT_PER_WIDTH = 1.35f
    // A near-square face box fills ~1/1.35 as much of the guide's height as of its width. A fixed height minimum
    // (0.60, scaled to 0.72 on a 1200 px camera) could only be met once the width already exceeded MAX_WIDTH_RATIO,
    // so the user was told "closer" and "farther" in turn (Redmi 9C live test 2026-11-13). Width decides the size;
    // the height minimum follows it with 15% tolerance for taller boxes and only rejects implausibly flat ones.
    private const val HEIGHT_MIN_TOLERANCE = 0.85f
    fun minWidthRatio() = MIN_WIDTH_RATIO
    fun minHeightRatio() = MIN_WIDTH_RATIO / GUIDE_HEIGHT_PER_WIDTH * HEIGHT_MIN_TOLERANCE
    const val MAX_HEIGHT_RATIO = 0.92f
    const val MAX_HORIZONTAL_OFFSET = 0.08f
    const val MAX_VERTICAL_OFFSET = 0.07f
}
