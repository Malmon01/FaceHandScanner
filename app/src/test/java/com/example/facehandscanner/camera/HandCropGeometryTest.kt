package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class HandCropGeometryTest {
    private fun hand(): List<CropPoint> = List(21) { i ->
        when (i) {
            0 -> CropPoint(200.0, 400.0)
            4 -> CropPoint(50.0, 250.0)
            5 -> CropPoint(140.0, 250.0)
            8 -> CropPoint(140.0, 90.0)
            9 -> CropPoint(180.0, 240.0)
            12 -> CropPoint(180.0, 60.0)
            13 -> CropPoint(220.0, 250.0)
            16 -> CropPoint(220.0, 100.0)
            17 -> CropPoint(260.0, 260.0)
            20 -> CropPoint(270.0, 150.0)
            else -> CropPoint(190.0, 280.0)
        }
    }

    @Test fun thumbAndAllTipsHaveBackgroundAndWristExtendsBeyondLandmark() {
        val points = hand()
        val b = HandCropGeometry.bounds(points)
        for (point in points) {
            assertTrue(point.x > b.left && point.x < b.right)
            assertTrue(point.y > b.top && point.y < b.bottom)
        }
        assertTrue(b.left < 30.0)
        assertTrue(b.top < 40.0)
        assertTrue(b.bottom > 450.0)
    }

    @Test fun previewScaleAndTranslationUseTheSameCropGeometry() {
        val b = HandCropGeometry.bounds(hand())
        val mapped = HandCropGeometry.bounds(hand().map { CropPoint(it.x * 2 + 13, it.y * 2 + 29) })
        assertEquals(b.left * 2 + 13, mapped.left, 0.000001)
        assertEquals(b.top * 2 + 29, mapped.top, 0.000001)
        assertEquals(b.right * 2 + 13, mapped.right, 0.000001)
        assertEquals(b.bottom * 2 + 29, mapped.bottom, 0.000001)
    }

    @Test fun frontCameraMirrorPreservesMargins() {
        val b = HandCropGeometry.bounds(hand())
        val mirrored = HandCropGeometry.bounds(hand().map { CropPoint(500 - it.x, it.y) })
        assertEquals(500 - b.right, mirrored.left, 0.000001)
        assertEquals(500 - b.left, mirrored.right, 0.000001)
        assertEquals(b.bottom, mirrored.bottom, 0.000001)
    }

    @Test fun nearEdgeBoundsAreNotSilentlyClamped() {
        val b = HandCropGeometry.bounds(hand().map { CropPoint(it.x - 50, it.y) })
        assertTrue(b.left < 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun incompleteLandmarksAreRejected() { HandCropGeometry.bounds(hand().drop(1)) }

    @Test(expected = IllegalArgumentException::class)
    fun invalidLandmarkIsRejected() {
        HandCropGeometry.bounds(hand().toMutableList().apply { this[4] = CropPoint(Double.NaN, 250.0) })
    }

    @Test fun palmRetainsRequiredLowerFingerAndThumbBoundaries() {
        val points = previousReferenceHand()
        val palm = HandCropGeometry.palmBounds(points)
        // Reference includes proximal fingers and thumb side, not every DIP/thumb tip.
        val required = listOf(0,1,2,3,5,6,9,10,13,14,17,18).map { points[it] } +
            listOf(6 to 7,10 to 11,14 to 15,18 to 19).map { (a,b) ->
                CropPoint(points[a].x+(points[b].x-points[a].x)*0.50,
                    points[a].y+(points[b].y-points[a].y)*0.50)
            } + listOf(CropPoint(points[3].x+(points[4].x-points[3].x)*0.15,
                points[3].y+(points[4].y-points[3].y)*0.15))
        for (point in required) {
            assertTrue(point.x > palm.left && point.x < palm.right)
            assertTrue(point.y > palm.top && point.y < palm.bottom)
        }
        assertTrue(palm.bottom > points[0].y)
    }

    @Test fun trimmedEdgeRemovesUpperFingerExcessAndPreservesLowerDetails() {
        // Exported landmarks from the previous original JPEG, not invented landmarks
        // registered to the latest screenshot. This checks extent only; the latest
        // red outline still needs comparison against a saved full-resolution crop.
        val points = previousReferenceHand()
        val crop = HandCropGeometry.palmBounds(points)
        // Previous upper edge was about 159px; desired lower-finger edge is around 190px
        // on this fixture. Thumb/side/wrist regressions are checked independently below.
        assertTrue(crop.top > 180.0 && crop.top < 210.0)
        for (i in listOf(0,1,2,3,5,6,9,10,13,14,17,18)) {
            assertTrue(points[i].x > crop.left && points[i].x < crop.right)
            assertTrue(points[i].y > crop.top && points[i].y < crop.bottom)
        }
        assertFalse(crop.fitsWithin(crop.copy(bottom=points[0].y)))
    }

    @Test fun placementReservesBothCropRectangles() {
        val points = hand()
        val capture = HandCropGeometry.captureBounds(points)
        for (crop in listOf(HandCropGeometry.bounds(points), HandCropGeometry.palmBounds(points))) {
            assertTrue(capture.left <= crop.left && capture.top <= crop.top)
            assertTrue(capture.right >= crop.right && capture.bottom >= crop.bottom)
        }
    }

    @Test fun quarterTurnKeepsTheSamePalmEnvelopeAndTrimmedFingerEdge() {
        val points = previousReferenceHand()
        val original = HandCropGeometry.palmBounds(points)
        val rotated = HandCropGeometry.palmBounds(points.map { CropPoint(1200.0-it.y,it.x) })
        // Existing padding is image-axis based: 0.16 horizontally, 0.08 vertically.
        // Account for that difference; check the trimmed edge follows the fingers.
        val width = kotlin.math.hypot(points[17].x-points[5].x,points[17].y-points[5].y)
        val delta = width * (HandCropGeometry.PALM_SIDE_PADDING_RATIO-HandCropGeometry.PALM_PADDING_RATIO)
        assertEquals(1200.0-original.bottom-delta,rotated.left,0.000001)
        assertEquals(original.left+delta,rotated.top,0.000001)
        assertEquals(1200.0-original.top+delta,rotated.right,0.000001)
        assertEquals(original.right-delta,rotated.bottom,0.000001)
    }

    @Test fun palmReferenceMarginSurvivesMirrorAndScale() {
        val points = hand()
        val b = HandCropGeometry.palmBounds(points)
        val mirrored = HandCropGeometry.palmBounds(points.map { CropPoint(500 - it.x, it.y) })
        assertEquals(500 - b.right, mirrored.left, 0.000001)
        assertEquals(500 - b.left, mirrored.right, 0.000001)
        val scaled = HandCropGeometry.palmBounds(points.map { CropPoint(it.x * 2, it.y * 2) })
        assertEquals(b.top * 2, scaled.top, 0.000001)
        assertEquals(b.bottom * 2, scaled.bottom, 0.000001)
    }

    private fun previousReferenceHand(): List<CropPoint> = listOf(
        // Actual IMAGE-mode landmarks exported on Xiaomi from right_19a39bbe...jpg (714x1085).
        // ที่ถูก.jpg SHA256 5059076f...; palm JPEG registers at source offset (40,91).
        // Visible image fits screen rect (192,608,338,516); red pixels map to
        // source bounds (34.2663,178.9884)-(655.4201,1005.3140), independently of this formula.
        CropPoint(278.845286071, 906.511164308),
        CropPoint(433.819742203, 824.821746647),
        CropPoint(545.940641999, 686.368617415),
        CropPoint(610.408645391, 562.489947677),
        CropPoint(659.610855460, 476.180398613),
        CropPoint(428.602761984, 481.620914489),
        CropPoint(473.413271070, 312.554390579),
        CropPoint(490.219015360, 211.898444444),
        CropPoint(496.758817077, 124.284448177),
        CropPoint(336.183701634, 460.089597255),
        CropPoint(337.935249567, 273.126365542),
        CropPoint(335.306289196, 150.627032071),
        CropPoint(323.304545045, 49.893577695),
        CropPoint(247.362683415, 480.165686756),
        CropPoint(233.291357517, 297.478989214),
        CropPoint(234.020200968, 183.554033190),
        CropPoint(231.846374094, 83.897060603),
        CropPoint(156.615737021, 532.621175349),
        CropPoint(95.882449865, 402.308060527),
        CropPoint(64.891878247, 312.264599651),
        CropPoint(44.732117772, 228.632463962)
    )

    private val previousRedOutline = CropBounds(34.266272,178.988372,655.420119,1005.313954)

    @Test fun previousSideAndWristOutlineStillFitsWithMargin() {
        val b = HandCropGeometry.palmBounds(previousReferenceHand())
        val red = previousRedOutline
        assertTrue("left side clips previous side/wrist outline", b.left <= red.left-4.0)
        // Previous outline upper fingers are superseded by เอาในวงแดง.jpg.
        assertTrue("thumb side clips previous side/wrist outline", b.right >= red.right+4.0)
        assertTrue("wrist clips previous side/wrist outline", b.bottom >= red.bottom+4.0)
        assertTrue(b.fitsWithin(CropBounds(0.0,0.0,714.0,1085.0)))
        // Current full-hand geometry already includes an extra 0.12 palm-width at the
        // thumb. Preserve that accepted clearance; do not revert production to the old pin.
        val full = HandCropGeometry.bounds(hand())
        assertEquals(13.875216263623113, full.left, 0.000001)
        assertTrue(full.left < 28.325129758173873)
    }

    @Test fun previousSideAndWristOutlineSurvivesMirrorScaleAndTranslation() {
        val points = previousReferenceHand()
        for (scale in listOf(0.5,1.0,4.0)) for (mirror in listOf(false,true)) {
            val transform = { x: Double -> (if (mirror) 714.0-x else x)*scale+13.0 }
            val transformed = points.map { CropPoint(transform(it.x),it.y*scale+29.0) }
            val crop = HandCropGeometry.palmBounds(transformed)
            val left = minOf(transform(previousRedOutline.left),transform(previousRedOutline.right))
            val right = maxOf(transform(previousRedOutline.left),transform(previousRedOutline.right))
            assertTrue(crop.left <= left-4.0*scale)
            assertTrue(crop.right >= right+4.0*scale)
            // Previous upper boundary intentionally trimmed; sides/wrist remain protected.
            assertTrue(crop.bottom >= previousRedOutline.bottom*scale+29.0+4.0*scale)
        }
    }

    @Test fun scaledOriginalKeepsEveryRedOutlinePixelWithoutDownscalingCrop() {
        val b = HandCropGeometry.palmBounds(previousReferenceHand())
        val high = HandCropGeometry.palmBounds(previousReferenceHand().map { CropPoint(it.x * 4, it.y * 4) })
        assertEquals(b.left * 4, high.left, 0.000001)
        assertEquals(b.top * 4, high.top, 0.000001)
        assertEquals(b.right * 4, high.right, 0.000001)
        assertEquals(b.bottom * 4, high.bottom, 0.000001)
        assertTrue((high.right - high.left) > (b.right - b.left) * 3.99)
    }

    @Test fun insufficientSourceRejectsWithoutShrinkingRequestedPalm() {
        val points = previousReferenceHand()
        val before = HandCropGeometry.palmBounds(points)
        val sufficient = CropBounds(0.0,0.0,714.0,1085.0)
        assertTrue(before.fitsWithin(sufficient))
        listOf(sufficient.copy(left=before.left+0.01),sufficient.copy(top=before.top+0.01),
            sufficient.copy(right=before.right-0.01),sufficient.copy(bottom=before.bottom-0.01))
            .forEach { assertFalse(before.fitsWithin(it)) }
        assertEquals(before, HandCropGeometry.palmBounds(points))
    }

    @Test fun loggedRejectedMarginsFitTheAvailablePreview() {
        // Guide 456.36926 x 593.28 at 72% of a portrait 3:4 preview -> 618 x 824.
        val source = CropBounds(0.0, 0.0, 618.0, 824.0)
        val rejected = listOf(
            CropBounds(181.760399, 233.681328, 515.007148, 756.627073),
            CropBounds(145.075907, 210.607966, 479.842718, 711.555058),
            CropBounds(105.440083, 194.658177, 468.803767, 707.585252),
            CropBounds(105.258064, 194.432350, 468.186913, 709.152539),
            CropBounds(111.840692, 197.079798, 474.342337, 709.268109),
            CropBounds(125.769468, 197.855497, 475.523852, 713.904277)
        )
        rejected.forEach { assertTrue(it.fitsWithin(source)) }
        // These are margins, not landmark coordinates; hand-in-guide checks remain separate.
    }

    @Test fun marginMayCrossGuideButMustNotCrossOriginalVisiblePixels() {
        val guide = CropBounds(80.0, 115.0, 538.0, 709.0)
        val visible = CropBounds(0.0, 0.0, 618.0, 824.0)
        val wristEnvelope = CropBounds(145.0, 210.0, 480.0, 756.0)
        assertFalse(wristEnvelope.fitsWithin(guide))
        assertTrue(wristEnvelope.fitsWithin(visible))
        assertFalse(wristEnvelope.copy(bottom = 825.0).fitsWithin(visible))
        assertFalse(wristEnvelope.copy(left = -1.0).fitsWithin(visible))
        assertFalse(wristEnvelope.copy(right = 619.0).fitsWithin(visible))
        assertFalse(wristEnvelope.copy(top = -1.0).fitsWithin(visible))
    }

    @Test fun marginCheckRejectsInvalidOrUnavailableAreas() {
        val b = CropBounds(10.0, 10.0, 20.0, 20.0)
        assertFalse(b.fitsWithin(CropBounds(0.0, 0.0, 0.0, 0.0)))
        assertFalse(b.copy(left = Double.NaN).fitsWithin(CropBounds(0.0, 0.0, 100.0, 100.0)))
    }
}
