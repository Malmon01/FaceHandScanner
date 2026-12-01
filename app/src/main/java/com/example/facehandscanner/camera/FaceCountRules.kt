package com.example.facehandscanner.camera

/** Axis-aligned box in photo pixels. */
internal data class FaceBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top
    val area get() = maxOf(0f, width) * maxOf(0f, height)
    fun contains(x: Float, y: Float) = x in left..right && y in top..bottom
    /** Intersection area / the smaller box's area (1 = one box lies inside the other). */
    fun overlapOfSmaller(o: FaceBox): Float {
        val w = minOf(right, o.right) - maxOf(left, o.left); val h = minOf(bottom, o.bottom) - maxOf(top, o.top)
        val small = minOf(area, o.area)
        return if (w <= 0f || h <= 0f || small <= 0f) 0f else w * h / small
    }
    /** Intersection over union. */
    fun iou(o: FaceBox): Float {
        val w = minOf(right, o.right) - maxOf(left, o.left); val h = minOf(bottom, o.bottom) - maxOf(top, o.top)
        if (w <= 0f || h <= 0f) return 0f
        val inter = w * h; val union = area + o.area - inter
        return if (union <= 0f) 0f else inter / union
    }
    override fun toString() = "%.0f,%.0f,%.0f,%.0f".format(left, top, right, bottom)
}

/**
 * 2026-11-22 step E1: how many people are in the photo, and which ML Kit face (box) to keep using.
 * MediaPipe counts when it ran; ML Kit stays the fallback. On Tecno (80 faces) ML Kit miscounted 4 times
 * (closed eyes -> 2, beard_11092039 -> 3, two covered faces -> 0) while MediaPipe saw the one face each time.
 * Safety: an extra ML Kit face that does not overlap the matched face still counts as a second person, because
 * MediaPipe's short-range detector may miss a small face far behind.
 */
internal object FaceCountRules {
    /** ML Kit box "matches" a MediaPipe face when the MediaPipe box centre is inside it and they mostly overlap. */
    const val MATCH_OVERLAP_MIN = .5f
    /** An extra ML Kit box overlapping the kept face this much is a duplicate of it, not another person. */
    const val DUPLICATE_OVERLAP_MIN = .3f

    enum class Outcome { ONE, NO_FACE, MULTIPLE }
    data class Result(val outcome: Outcome, val mlkitIndex: Int?, val source: String, val reason: String)

    fun select(mlkit0: List<FaceBox>, mediapipe: List<FaceBox>?, frameWidth: Int = 0, frameHeight: Int = 0): Result {
        // 2026-11-23: the same plausibility filter as the preview (F2): tiny boxes (wall pictures, 32x42 px on a
        // 1200 px photo) and boxes mostly off the photo are not a second person. Indices still refer to mlkit0.
        val plausible = if (frameWidth > 0 && frameHeight > 0) {
            val frame = FaceBox(0f, 0f, frameWidth.toFloat(), frameHeight.toFloat())
            val minWidth = FacePreviewFaceFilter.MIN_WIDTH_OF_SHORT_SIDE * minOf(frameWidth, frameHeight)
            mlkit0.indices.filter { i -> val b = mlkit0[i]
                val w = minOf(b.right, frame.right) - maxOf(b.left, frame.left); val h = minOf(b.bottom, frame.bottom) - maxOf(b.top, frame.top)
                val inside = if (w <= 0f || h <= 0f || b.area <= 0f) 0f else w * h / b.area
                inside >= FacePreviewFaceFilter.MIN_INSIDE && b.width >= minWidth }
        } else mlkit0.indices.toList()
        val mlkit = plausible.map { mlkit0[it] }
        val r = selectPlausible(mlkit, mediapipe)
        return r.copy(mlkitIndex = r.mlkitIndex?.let { plausible[it] })
    }

    private fun selectPlausible(mlkit: List<FaceBox>, mediapipe: List<FaceBox>?): Result {
        if (mediapipe == null || mediapipe.isEmpty()) {
            // MediaPipe failed or saw nobody: the earlier ML Kit-only rule.
            val src = if (mediapipe == null) "mlkit_fallback_mediapipe_failed" else "mlkit_fallback_mediapipe_none"
            return when (mlkit.size) {
                1 -> Result(Outcome.ONE, 0, src, "mlkit_one")
                0 -> Result(Outcome.NO_FACE, null, src, "mlkit_none")
                else -> Result(Outcome.MULTIPLE, null, src, "mlkit_multiple")
            }
        }
        if (mediapipe.size >= 2) return Result(Outcome.MULTIPLE, null, "mediapipe", "mediapipe_multiple")
        val mp = mediapipe.single()
        val cx = (mp.left + mp.right) / 2; val cy = (mp.top + mp.bottom) / 2
        val match = mlkit.withIndex()
            .filter { (_, box) -> box.contains(cx, cy) && box.overlapOfSmaller(mp) >= MATCH_OVERLAP_MIN }
            // Best-fitting box: on beard_11092039 a small inner ML Kit box lay fully inside the MediaPipe face
            // (overlap-of-smaller 1.0) while the full-face box had IoU 0.77 vs 0.59, so pick by IoU.
            .maxByOrNull { (_, box) -> box.iou(mp) }
            ?: return Result(Outcome.NO_FACE, null, "mediapipe", "no_mlkit_box_for_mediapipe_face")
        val kept = match.value
        val others = mlkit.withIndex().filter { it.index != match.index && it.value.overlapOfSmaller(kept) < DUPLICATE_OVERLAP_MIN }
        if (others.isNotEmpty()) return Result(Outcome.MULTIPLE, null, "mediapipe", "separate_mlkit_face_${others.first().value}")
        val dup = mlkit.size - 1
        return Result(Outcome.ONE, match.index, "mediapipe", if (dup > 0) "one_with_${dup}_mlkit_duplicates" else "one")
    }
}

/**
 * 2026-11-23 step F2: drops ML Kit FAST preview boxes that are not a second person, before anything counts them.
 * Tecno live logs showed "only one person" prompts from: an 18x18 px face in a picture on the wall, a box entirely
 * outside the 480x640 frame (1235,-15..1254,3), and a second box on the user's own face while blinking.
 * A box is dropped when less than half of it is inside the frame, when it is narrower than [MIN_WIDTH_OF_SHORT_SIDE]
 * of the frame (the detector's own setMinFaceSize(0.1) hint, which ML Kit does not enforce), or when it overlaps the
 * largest kept face by [DUPLICATE_OVERLAP_MIN] or more. A real second face at least that large is still counted.
 */
internal object FacePreviewFaceFilter {
    const val MIN_WIDTH_OF_SHORT_SIDE = .10f
    const val MIN_INSIDE = .5f
    const val DUPLICATE_OVERLAP_MIN = FaceCountRules.DUPLICATE_OVERLAP_MIN

    /** Indices of [boxes] to keep, in their original order. */
    fun keep(boxes: List<FaceBox>, width: Int, height: Int): List<Int> {
        if (width <= 0 || height <= 0) return boxes.indices.toList()
        val frame = FaceBox(0f, 0f, width.toFloat(), height.toFloat())
        val minWidth = MIN_WIDTH_OF_SHORT_SIDE * minOf(width, height)
        val plausible = boxes.indices.filter { i ->
            val b = boxes[i]
            val w = minOf(b.right, frame.right) - maxOf(b.left, frame.left); val h = minOf(b.bottom, frame.bottom) - maxOf(b.top, frame.top)
            val inside = if (w <= 0f || h <= 0f || b.area <= 0f) 0f else w * h / b.area
            b.width.isFinite() && b.height.isFinite() && inside >= MIN_INSIDE && b.width >= minWidth
        }
        val main = plausible.maxByOrNull { boxes[it].area } ?: return emptyList()
        return plausible.filter { it == main || boxes[it].overlapOfSmaller(boxes[main]) < DUPLICATE_OVERLAP_MIN }
    }
}

/**
 * 2026-11-23 step F3c: turns a MediaPipe landmark box into the box each stage's thresholds were tuned on, so the
 * existing rules can keep their values. Edge offsets are medians from Tecno Spark 40 5G logs, as fractions of the
 * MediaPipe box width (left/right) or height (top/bottom); negative = further left/up.
 *  - preview: ML Kit FAST box, 710 preview frames: left -0.241 (p10..p90 -0.291..-0.171), top -0.143 (-0.186..-0.119),
 *    right +0.258 (+0.181..+0.321), bottom +0.067 (+0.040..+0.108). FAST boxes are ~1.5x the face width.
 *  - photo: ML Kit ACCURATE box, 103 photos: left -0.024 (-0.056..+0.005), top -0.110 (-0.160..-0.053),
 *    right +0.032 (-0.006..+0.062), bottom +0.043 (-0.025..+0.110).
 */
internal object FaceBoxMapping {
    fun previewFromMesh(m: FaceBox) = expand(m, -.241f, -.143f, .258f, .067f)
    fun photoFromMesh(m: FaceBox) = expand(m, -.024f, -.110f, .032f, .043f)
    /** 2026-11-23 step G1b: BlazeFace detector box -> ML Kit ACCURATE size. Mean offsets over 40 replay photos
     *  (build/blaze-study-20261123): BlazeFace starts 0.22 of its height lower (no forehead). */
    fun photoFromBlaze(m: FaceBox) = expand(m, .002f, -.220f, -.028f, .018f)
    private fun expand(m: FaceBox, l: Float, t: Float, r: Float, b: Float): FaceBox {
        val w = m.width; val h = m.height
        return FaceBox(m.left + l * w, m.top + t * h, m.right + r * w, m.bottom + b * h)
    }
}

/** Step F3c-1 (log only): placement with the mapped MediaPipe box vs the ML Kit box, summarised every 2 s. */
internal class FacePreviewBoxCompare {
    private var since = 0L
    private val pairs = mutableMapOf<String, Int>()
    private var lastDiff = ""
    fun observe(mlkit: FacePlacementStatus?, mesh: androidx.compose.ui.geometry.Rect?, mlkitFace: androidx.compose.ui.geometry.Rect?,
                guide: androidx.compose.ui.geometry.Rect, continuing: Boolean, preview: androidx.compose.ui.geometry.Rect, now: Long) {
        if (mlkit == null || mesh == null || mlkitFace == null) return
        val alt = FacePlacementRules.assess(listOf(mesh), guide, continuing, preview)
        val key = if (alt == mlkit) "same_$mlkit" else "${mlkit}_vs_$alt"
        pairs[key] = (pairs[key] ?: 0) + 1
        if (alt != mlkit) lastDiff = "mlkitW=%.2f meshW=%.2f mlkit=%s mesh=%s".format(mlkitFace.width / guide.width, mesh.width / guide.width, mlkitFace, mesh)
        if (since == 0L) since = now
        if (now - since >= 2000L) {
            android.util.Log.i("FaceMeshShadow", "stage=preview_box_compare spanMs=${now - since} pairs=$pairs lastDiff=[$lastDiff] decisionUsed=false")
            pairs.clear(); lastDiff = ""; since = now
        }
    }
}

/**
 * 2026-11-23 step F3c-3: MediaPipe has no tracking id, so the preview keeps one itself. The hold logic only needs to
 * know when the person in front of the camera changed: a new id when there is no previous face, the previous one is
 * older than [MAX_GAP_MS], or the boxes overlap less than [MIN_IOU] (ML Kit's tracker played the same role).
 */
internal class FacePreviewTracker {
    companion object { const val MIN_IOU = .3f; const val MAX_GAP_MS = 700L }
    private var nextId = 1
    private var last: FaceBox? = null
    private var lastAt = 0L
    private var id: Int? = null
    /** Returns the id for [box] seen at [atMs]; null when there is no single face. */
    fun update(box: FaceBox?, atMs: Long): Int? {
        if (box == null) return null
        val prev = last
        if (prev == null || id == null || atMs - lastAt > MAX_GAP_MS || prev.iou(box) < MIN_IOU) id = nextId++
        last = box; lastAt = atMs
        return id
    }
}

/** Step F3c-3: preview evidence when MediaPipe found the face (only the head pose is used by the preview). */
internal object FacePreviewEvidence {
    fun fromPose(p: FaceMeshPose) = FaceFeatureEvidence(yaw = p.yaw, pitch = p.pitch, roll = p.roll, eyesAvailable = true,
        noseAvailable = true, mouthAvailable = true, cheeksAvailable = true, leftEyeOpen = null, rightEyeOpen = null)
}
