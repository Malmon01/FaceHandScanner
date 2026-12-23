package com.example.facehandscanner.core

import kotlin.math.roundToInt

/**
 * 2026-11-24 step C1 (CameraX -> Camera2, user approved): pure rules for the Camera2 preview, kept out of the
 * Android classes so they can be unit-tested.
 */
internal object Camera2Rules {
    /** 2026-12-09 test A: parse "min,max" fps; null unless valid and listed by the camera. */
    fun photoFpsRange(text: String?, available: List<Pair<Int, Int>>): Pair<Int, Int>? {
        val parts = text?.trim()?.split(',') ?: return null
        if (parts.size != 2) return null
        val min = parts[0].trim().toIntOrNull() ?: return null
        val max = parts[1].trim().toIntOrNull() ?: return null
        if (min < 1 || min > max) return null
        return (min to max).takeIf { it in available }
    }

    /** 2026-12-09 option A (user approved): choose a listed range with a 24 or 25 fps lower bound. */
    fun facePhotoFpsRange(available: List<Pair<Int, Int>>): Pair<Int, Int>? = available
        .filter { (min, max) -> min in 24..25 && min <= max }
        .sortedWith(compareByDescending<Pair<Int, Int>> { it.second }.thenBy { it.first })
        .firstOrNull()

    /** 2026-12-09 test B: EV -> AE compensation steps, clamped to the camera range. Negative EV darkens (2026-12-23, bright palm). 0 for invalid input. */
    fun aeCompSteps(ev: Float, stepNumerator: Int, stepDenominator: Int, min: Int, max: Int): Int {
        if (!ev.isFinite() || ev == 0f || stepNumerator <= 0 || stepDenominator <= 0 || min > max) return 0
        val steps = (ev / (stepNumerator.toFloat() / stepDenominator)).roundToInt().coerceIn(min, max)
        return if (ev > 0f) steps.coerceAtLeast(0) else steps.coerceAtMost(0)
    }

    /**
     * Preview size: 4:3 like the face screen, long side at most [maxLong] to keep memory low on 2 GB phones.
     * Largest 4:3 size within the limit; otherwise the smallest size within the limit; otherwise the smallest size.
     * Sizes are (width, height) in sensor orientation (landscape on phones).
     */
    fun previewSize(sizes: List<Pair<Int, Int>>, maxLong: Int = 1280): Pair<Int, Int>? {
        val valid = sizes.filter { it.first > 0 && it.second > 0 }
        if (valid.isEmpty()) return null
        fun long(s: Pair<Int, Int>) = maxOf(s.first, s.second)
        fun area(s: Pair<Int, Int>) = s.first.toLong() * s.second
        val within = valid.filter { long(it) <= maxLong }
        return within.filter { maxOf(it.first, it.second) * 3 == minOf(it.first, it.second) * 4 }.maxByOrNull(::area)
            ?: within.minByOrNull(::area)
            ?: valid.minByOrNull(::area)
    }

    /** Hardware level rank used by [CameraChoiceRules]: LIMITED 0 < LEGACY 1 < FULL 2 < LEVEL_3 3, else -1. */
    fun hardwareRank(level: Int?): Int = when (level) {
        0 -> 0   // INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED
        2 -> 1   // INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY
        1 -> 2   // INFO_SUPPORTED_HARDWARE_LEVEL_FULL
        3 -> 3   // INFO_SUPPORTED_HARDWARE_LEVEL_3
        else -> -1
    }

    /**
     * Centre-crop scale for a TextureView in natural (portrait) orientation. The camera already turns the buffer
     * upright for the natural orientation, so the content is previewH x previewW (portrait); TextureView stretches it
     * to the view, and this undoes the stretch while still covering the view. Returns (scaleX, scaleY).
     */
    fun portraitCropScale(viewW: Float, viewH: Float, previewW: Int, previewH: Int): Pair<Float, Float> {
        if (viewW <= 0f || viewH <= 0f || previewW <= 0 || previewH <= 0) return 1f to 1f
        val content = minOf(previewW, previewH).toFloat() / maxOf(previewW, previewH)   // portrait width / height
        val view = viewW / viewH
        return if (view > content) 1f to view / content else content / view to 1f
    }

    /**
     * 2026-11-24 step C2a: maps a box from the upright analysis image (imgW x imgH, portrait) to the TextureView in
     * portrait, with the same centre-crop as [portraitCropScale]. Front camera previews are mirrored, so x is flipped
     * when [mirror]. Assumes preview and analysis streams share the 4:3 field of view. Returns (left, top, right, bottom).
     */
    fun mapToView(left: Float, top: Float, right: Float, bottom: Float, imgW: Int, imgH: Int,
                  viewW: Float, viewH: Float, mirror: Boolean): FloatArray? {
        if (imgW <= 0 || imgH <= 0 || viewW <= 0f || viewH <= 0f) return null
        val (sx, sy) = portraitCropScale(viewW, viewH, maxOf(imgW, imgH), minOf(imgW, imgH))
        fun x(u: Float): Float { val n = (if (mirror) imgW - u else u) / imgW; return viewW / 2 + (n - .5f) * viewW * sx }
        fun y(v: Float): Float = viewH / 2 + (v / imgH - .5f) * viewH * sy
        val a = x(left); val b = x(right)
        return floatArrayOf(minOf(a, b), y(top), maxOf(a, b), y(bottom))
    }

    /**
     * 2026-11-24 step C2b-2: inverse of [mapToView], from a view rect back to the upright source image.
     * Returns (left, top, right, bottom) in source pixels.
     */
    fun mapFromView(left: Float, top: Float, right: Float, bottom: Float, imgW: Int, imgH: Int,
                    viewW: Float, viewH: Float, mirror: Boolean): FloatArray? {
        if (imgW <= 0 || imgH <= 0 || viewW <= 0f || viewH <= 0f) return null
        val (sx, sy) = portraitCropScale(viewW, viewH, maxOf(imgW, imgH), minOf(imgW, imgH))
        fun u(x: Float): Float { val n = .5f + (x - viewW / 2) / (viewW * sx); val p = n * imgW; return if (mirror) imgW - p else p }
        fun v(y: Float): Float = (.5f + (y - viewH / 2) / (viewH * sy)) * imgH
        val a = u(left); val b = u(right)
        return floatArrayOf(minOf(a, b), v(top), maxOf(a, b), v(bottom))
    }

    /**
     * 2026-11-25 step C3-1: photo size like the CameraX face screen (4:3, closest to [maxLong] x [maxShort] from below,
     * else the smallest above), never with a short side under [minShort] when a size that big exists.
     * Sizes are (width, height) in sensor orientation.
     */
    fun stillSize(sizes: List<Pair<Int, Int>>, maxLong: Int = CaptureSizePolicy.MAX_CAPTURE_SIDE,
                  maxShort: Int = CaptureSizePolicy.CAPTURE_SHORT_SIDE,
                  minShort: Int = CaptureSizePolicy.MIN_SAVED_SHORT_SIDE): Pair<Int, Int>? {
        val valid = sizes.filter { it.first > 0 && it.second > 0 }
        if (valid.isEmpty()) return null
        fun long(s: Pair<Int, Int>) = maxOf(s.first, s.second)
        fun short(s: Pair<Int, Int>) = minOf(s.first, s.second)
        fun area(s: Pair<Int, Int>) = s.first.toLong() * s.second
        val pool = valid.filter { long(it) * 3 == short(it) * 4 }.ifEmpty { valid }
        return pool.filter { long(it) <= maxLong && short(it) <= maxShort && short(it) >= minShort }.maxByOrNull(::area)
            ?: pool.filter { short(it) >= minShort }.minByOrNull(::area)
            ?: pool.maxByOrNull(::area)
    }

    /**
     * 2026-11-25 step C3-1: the part of a raw photo (rawW x rawH, sensor orientation) that a centre-cropped preview of
     * viewW x viewH shows, like CameraX's ViewPort crop. [rotation] turns the raw photo upright. Centre crops are
     * symmetric, so mirroring does not change it. Returns (left, top, right, bottom) in raw pixels.
     */
    fun viewportInRaw(viewW: Float, viewH: Float, rawW: Int, rawH: Int, rotation: Int): IntArray {
        if (viewW <= 0f || viewH <= 0f || rawW <= 0 || rawH <= 0) return intArrayOf(0, 0, rawW.coerceAtLeast(0), rawH.coerceAtLeast(0))
        val swap = ((rotation % 180) + 180) % 180 != 0
        val upW = if (swap) rawH else rawW; val upH = if (swap) rawW else rawH
        val view = viewW / viewH; val img = upW.toFloat() / upH
        val fxUp = if (view < img) view / img else 1f
        val fyUp = if (view > img) img / view else 1f
        val fx = if (swap) fyUp else fxUp; val fy = if (swap) fxUp else fyUp
        val w = Math.round(rawW * fx).coerceIn(1, rawW); val h = Math.round(rawH * fy).coerceIn(1, rawH)
        val left = (rawW - w) / 2; val top = (rawH - h) / 2
        return intArrayOf(left, top, left + w, top + h)
    }

    /**
     * 2026-11-25 (user approved): the metering box CameraX's face screen uses before its shutter
     * (startFocusAndMetering at the face centre, default point size 0.15 of the crop region, weight 1000), for Camera2.
     * ([centerX], [centerY]) is the face centre in the upright analysis image (uprightW x uprightH); [rotation] is what
     * turned the raw sensor-oriented image upright (clockwise). The analysis stream and [cropW] x [cropH] share the
     * field of view. Returns (left, top, width, height) in crop-region (active array) pixels, clamped inside it.
     */
    fun meteringBox(centerX: Float, centerY: Float, uprightW: Int, uprightH: Int, rotation: Int,
                    cropW: Int, cropH: Int, size: Float = 0.15f): IntArray? {
        if (uprightW <= 0 || uprightH <= 0 || cropW <= 0 || cropH <= 0) return null
        val r = ((rotation % 360) + 360) % 360
        val rawW = if (r == 90 || r == 270) uprightH else uprightW
        val rawH = if (r == 90 || r == 270) uprightW else uprightH
        // Undo the clockwise rotation: upright -> raw.
        val (rx, ry) = when (r) {
            90 -> centerY to (rawH - centerX)
            180 -> (rawW - centerX) to (rawH - centerY)
            270 -> (rawW - centerY) to centerX
            else -> centerX to centerY
        }
        val w = Math.round(cropW * size).coerceIn(1, cropW); val h = Math.round(cropH * size).coerceIn(1, cropH)
        val cx = rx / rawW * cropW; val cy = ry / rawH * cropH
        val left = Math.round(cx - w / 2f).coerceIn(0, cropW - w); val top = Math.round(cy - h / 2f).coerceIn(0, cropH - h)
        return intArrayOf(left, top, w, h)
    }

    /**
     * 2026-11-25 C5-2 (user approved): rotation that turns a sensor image upright, by camera side, as in Google's
     * ML Kit / Camera2 guide: front (sensor + display) % 360, back (sensor - display + 360) % 360.
     */
    fun analysisRotation(sensorOrientation: Int, displayDegrees: Int, front: Boolean): Int =
        if (front) frontAnalysisRotation(sensorOrientation, displayDegrees)
        else ((sensorOrientation - displayDegrees) % 360 + 360) % 360

    /** ML Kit rotation for the front camera in portrait (display rotation 0): sensor orientation, as Google's guide does. */
    fun frontAnalysisRotation(sensorOrientation: Int, displayDegrees: Int): Int = ((sensorOrientation + displayDegrees) % 360 + 360) % 360

    /** 2026-12-09: a photo timer may act only for the photo that started it, and only in the state it guards. */
    fun photoTimerValid(timerPhotoId: Long, currentPhotoId: Long, stateMatches: Boolean): Boolean =
        timerPhotoId == currentPhotoId && stateMatches
}
