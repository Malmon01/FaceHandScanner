# TASK 2026-12-11: palm photo, backlight hint (option C1)

Built in 2 steps, like the roll rule. **Do not implement either step until the user approves that step.**

## Evidence
- `build/palm-shadow-study-20261211/shadow_metrics.csv`
- the WORK_LOG entry of 2026-12-11, "Palm shadow: study of the messages for a strong shadow"

Of 168 debug stills, the 4 strong-shadow rejects (`NOT_PALM` 1, `UNKNOWN_SIDE` 2, `PALM_TOO_DARK` 1) all had a light in the frame, with 3.6–5.6% of pixels at 250 or above. They also had a dark palm centre (median 75–84). None of the other 50 rejects had a light in the frame.

Only 4 positive cases, so step 1 logs the measurement first and changes nothing the user sees.

## Measurement: new `app/src/main/java/com/example/facehandscanner/camera/HandBacklightRules.kt`
```kotlin
/** 2026-12-11: a light behind the hand leaves the palm in shadow. Photo only. */
internal data class HandBacklightReading(val clippedPercent: Float, val palmMedian: Int, val region: String) // region = "landmarks" | "centre"
internal object HandBacklightRules {
    const val MIN_CLIPPED_PERCENT = 1.0f   // a light source in the frame
    const val MAX_PALM_MEDIAN = 90         // palm in shadow
    /** Samples a 64×64 grid over the whole bitmap for clipping (luma ≥ 250), and a grid inside the palm region for the median. */
    fun measure(bitmap: Bitmap, points: List<PointF>?): HandBacklightReading?
    fun isBacklit(r: HandBacklightReading): Boolean = r.clippedPercent >= MIN_CLIPPED_PERCENT && r.palmMedian < MAX_PALM_MEDIAN
}
```
- **Luma:** `0.299R + 0.587G + 0.114B`, read with `bitmap.getPixel` on the grid only, at most about 4,100 reads. No copy, no allocation of a full-size buffer.
- **Palm region:**
  - With 21 points: the bounding box of points 0, 5, 9, 13, 17, shrunk by 15% on each side and clamped to the image. `region="landmarks"`.
  - Otherwise: the image centre, x 30–70% and y 37–75%. `region="centre"`.
  - Sample a 16×16 grid inside the region.
- **Errors:** return `null` if the bitmap is recycled or empty, or on any exception.

## Step 1: log only
In `app/src/main/java/com/example/facehandscanner/camera/HandCameraPreview.kt`, in the `captureResult` callback (around line 753), when `verification.status != PASSED_HAND_CHECKS` and `bitmap` is not null and not recycled, add **before** `finishCapture(...)`:
```kotlin
runCatching { HandBacklightRules.measure(bitmap, verification.frame.handPoints.singleOrNull()) }.getOrNull()?.let {
    Log.i("HandBacklight", "status=${verification.status} clipped=%.1f palmMedian=${it.palmMedian} region=${it.region} backlit=${HandBacklightRules.isBacklit(it)}".format(java.util.Locale.US, it.clippedPercent))
}
```
- Log in all builds, one line per rejected photo.
- Do not change any message or decision.

### Tests (JVM; the project has no Robolectric, so put the maths in a pure `measureLuma(luma: (x: Int, y: Int) -> Int, width: Int, height: Int, palmLeft: Int, palmTop: Int, palmRight: Int, palmBottom: Int)` helper with no Android types that `measure` calls, and test that helper)
- **Synthetic image A** (bright frame with 5% white pixels, dark palm box with luma 70): `isBacklit` is true.
- **B** (no white pixels): false.
- **C** (5% white, palm at 110): false.
- **Region:** with landmarks the region is `"landmarks"`; without, it is `"centre"`.

### Phone test for step 1
- 5 shots with a strong shadow (light behind the hand).
- 5 shots rejected for other reasons: a fist, two hands, a blur.
- 3 lit shots that save.
- Expect `backlit=true` only for the shadow shots. Decide the thresholds from this log before step 2.

## Step 2: show the hint (after step 1 data confirms the thresholds)
- If `isBacklit` and the status is one of `NOT_PALM`, `UNKNOWN_SIDE`, `PALM_TOO_DARK`, `QUALITY_UNCERTAIN` or `IMAGE_UNCLEAR`:
  - Pass `"ภาพถ่ายจริง: หันฝ่ามือเข้าหาแสง ไฟอยู่ด้านหลังมือทำให้ฝ่ามือมืด"` to `finishCapture`.
  - The help text comes from the existing `"เข้าหาแสง"` branch added by spec A.
- All other statuses (tilt, roll, size, placement, face) keep their own message, because they are about the pose, not the light.
- **Tests:** the rule table above. A pose status stays unchanged even when backlit.

### Step 2 as approved on 2026-12-14 (phone data: `build/palm-backlight-log-20261214/`)
- Phone result: 4 shadow rejects backlit (clipped 4.3–5.4%, palm median 57–88); 5 other rejects not backlit (clipped 0.0%, median 130–193).
- In `HandBacklightRules.kt`:
  - Change `MAX_PALM_MEDIAN` from 90 to 110. Reason: 88 was too close to 90; 110 is still below the lowest other reject (130).
  - Add `const val HINT = "หันฝ่ามือเข้าหาแสง ไฟอยู่ด้านหลังมือทำให้ฝ่ามือมืด"`.
  - Add `private val HINT_STATUSES = setOf(NOT_PALM, UNKNOWN_SIDE, PALM_TOO_DARK, QUALITY_UNCERTAIN, IMAGE_UNCLEAR)` (from `HandCaptureStatus`).
  - Add `fun hintFor(status: HandCaptureStatus, reading: HandBacklightReading?): String? = if (reading != null && status in HINT_STATUSES && isBacklit(reading)) HINT else null`.
- In `HandCameraPreview.kt`, in the existing block: keep the `HandBacklight` log line and store the reading in a local `val backlight`. Then change the `finishCapture` call to
  `finishCapture(HandBacklightRules.hintFor(verification.status, backlight)?.let { "ภาพถ่ายจริง: $it" } ?: HandCaptureFailureExplanation.describe(verification,"ภาพถ่ายจริง"))`.
  `backlight` is null when the bitmap is null or recycled.
- Tests in `HandBacklightRulesTest.kt`:
  - each of the 5 statuses with a backlit reading returns `HINT`;
  - a backlit reading with a pose status (for example `PALM_TILTED` or any other status not in the set) returns null;
  - not backlit returns null; a null reading returns null;
  - palm median 100 with 5% clipped is backlit (new threshold); 110 is not.

## Not changed
Pass and fail decisions, live preview messages, timing.

## Rollback
- Step 1: `rollback/before-palm-backlight-log-20261211/`
- Step 2: `rollback/before-palm-backlight-hint-20261211/`
