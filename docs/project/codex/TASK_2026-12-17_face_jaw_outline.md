# TASK 2026-12-17: Count cheek and jaw boxes only inside the MediaPipe face outline

## Problem

On the Tecno, 5 of 5 head-down photos (pitch −17 to −21°) were rejected with FACE_OUTLINE_COVERED ("กรุณาปรับผ้าคลุม หมวก หรือผม ให้เห็นแก้มและกรามทั้งสองข้าง").
- Nothing covered the face.
- The cheek and jaw boxes in `FaceSegmentMeasureRules.measure` (`FaceSegmentation.kt`) are placed at fixed offsets from the eye centres.
- With the head down, the face is narrower at mouth level, so the outer part of each jaw box lies on the neck and shirt collar.
- There, the segmenter reads clothes 0.49–0.58, which is above `CLOTH_COVER_MAX` 0.30.

Evidence: `build/face-pose-dim-ear-20261217/jawboxes.png`.

## Change (minimal, keep everything else identical)

### 1. `FaceMeshShadow.kt`
- Add `val faceOutline: List<FaceEyePoint>? = null` as the last field of `FaceMeshObservation`. Document it as: "2026-12-17: MediaPipe FACE_OVAL ring in photo pixels, only when MediaPipe saw exactly one face."
- In `observe`, fill it only when `faces.size == 1` and the landmark list has at least 468 points.
- Use these indices, in this order, as a constant `FACE_OVAL`:
  `10,338,297,332,284,251,389,356,454,323,361,288,397,365,379,378,400,377,152,148,176,149,150,136,172,58,132,93,234,127,162,21,54,103,67,109`
- Points are `FaceEyePoint(lm[i].x() * w, lm[i].y() * h)`, the same space as the eye centres.
- Pass it into the returned `FaceMeshObservation`.
- No other behaviour or log change.

### 2. `FaceCaptureProcessor.kt`
- Pass `faceOutline = if (meshEyes != null) mesh?.faceOutline else null` into `classifier.check(...)` (around line 318).
- Only pass it when the eyes came from MediaPipe, so both come from the same face.

### 3. `FaceAccessoryClassifier.kt`
- Add the parameter `faceOutline: List<FaceEyePoint>? = null` to `check(...)`, after `eyes`.
- Pass it to both `FaceSegmentMeasureRules.measure(labels, portrait, e, faceOutline)` calls (sequential and parallel paths).
- Nothing else changes.

### 4. `FaceSegmentation.kt`

**`FaceSegmentMeasureRules.measure(labels, portrait, eyes, outline: List<FaceEyePoint>? = null)`**
- The outline is valid when it is non-null, has at least 8 points, and all coordinates are finite. Otherwise behave exactly as today.
- Add a private point-in-polygon test (even-odd ray casting) in photo pixels.
  - For grid cell (x, y), the photo point is `portrait.left + (x + .5) * portrait.width() / size` and `portrait.top + (y + .5) * portrait.height() / size`. This is the same mapping `core()` already uses.

**Boxes**
- Only `cheekLeft`, `cheekRight`, `jawLeft` and `jawRight` change, and only when the outline is valid.
- They count only the cells that are inside the box (same predicate as today) and also inside the outline.
- Fallback: if the clipped box has fewer than 25% of the cells of the same unclipped box, or fewer than 4 cells, use the unclipped histogram for that box.
- `eyeLeft/Right`, `nose`, `mouth`, `lidLeft/Right` and `whole` are unchanged.

**Logging**
- Add `val outlineUsed: Boolean = false` to `FaceSegmentMeasure`. It is true when a valid outline was applied.
- Append ` outline=$outlineUsed` to `describe()` before the `order=` part.
- Add a KDoc line on the rule:
  "2026-12-17: cheek/jaw boxes count only cells inside the MediaPipe face oval when available; head-down photos put the outer jaw box on the collar (build/face-pose-dim-ear-20261217)."

**Do not change:**
- the thresholds
- `FaceSegmentRules`
- `FaceVisibilityRules`
- `FaceHairCoverRules`
- the speed-optimised `hist` scan (keep the bounding loop; add the polygon test inside the accept lambda)

## Tests (`app/src/test/.../FaceSegmentRulesTest.kt` or a new `FaceSegmentOutlineTest.kt`)

Build a 256×256 label grid and a portrait region, for example `FacePixelRegion(0,0,256,256)`, so grid equals pixels.
- Build `FaceEyeRegions` with `FaceEyeRegions.create`.
- Give it a face-skin oval, with clothes (label 4) filling the area just outside the oval beside the lower face, where the jaw boxes reach.
- Use the oval as the outline.

Required tests:
1. No outline: the jaw box reads clothes above 0.30, and `FaceSegmentRules.issue` returns OUTLINE. This is today's behaviour.
2. Same labels with the outline: the jaw clothes fraction is ≤ 0.30, `issue` returns null, and `outlineUsed` is true.
3. Clothes painted inside the outline over one jaw box: `issue` returns OUTLINE with the outline. This proves a real cover is still caught.
4. Outline with fewer than 8 points, or a NaN point: the result equals the no-outline result, and `outlineUsed` is false.
5. Fallback: an outline that excludes almost all of a jaw box gives that box's unclipped histogram.

All existing tests must pass unchanged, including `FaceSegmentMeasureSpeedTest`.

## Out of scope

Do not touch:
- the hand code
- the thresholds
- the messages
- any other file

Do not build, install or commit; Claude does that.
