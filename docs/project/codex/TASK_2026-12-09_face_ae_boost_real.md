# TASK 2026-12-09: face photo +0.5 EV when the live face is darker than the background (real version of option B)

The user asked for this spec on 2026-12-09. **Do not implement until the user approves it.** It changes Release behaviour.

## Why
The test build (`TASK_2026-12-09_face_ae_comp_test.md`) was run on the Tecno against a white wall. Data is in `build/face-ae-comp-20261209/`.

| Boost | Saved | Main reject |
|---|---|---|
| 0 | 0/5 | BACKLIT on the photo |
| +0.5 EV | 3/7 | "not sharp" |
| +1.0 EV | 1/6 | "not sharp" (too much ISO) |

**Finding:** the live check is READY during the countdown, because the analysis frame has a large spread. The photo then comes out flatter and fails BACKLIT. So the trigger cannot be "live BACKLIT", because then no photo is taken. It must be a live **face darker than the background** reading.

The last live frame before each shutter in the 3 sets (19 shots):
- face mean: 98–116
- background mean: 148–174
- background / face: 1.39–1.65

## Rule (new pure object, unit-tested)
New file: `app/src/main/java/com/example/facehandscanner/camera/FaceExposureBoost.kt`.

```kotlin
/** 2026-12-09 option B (user approved): extra AE compensation for the face photo when the live face is darker than the background. */
internal object FaceExposureBoost {
    const val BOOST_EV = 0.5f
    const val MIN_BACKGROUND_RATIO = 1.35f   // white-wall shots were 1.39–1.65
    const val MAX_FACE_MEAN = 125f           // white-wall shots were 98–116; a face already bright enough gets nothing
    fun boostEv(m: FaceLightMeasurement?): Float
}
```
`boostEv` returns `BOOST_EV` only if all of these hold, otherwise 0f:
- `m != null`
- `meanBrightness` is finite and > 0
- `backgroundMean` is not null and finite
- `meanBrightness <= MAX_FACE_MEAN`
- `backgroundMean / meanBrightness >= MIN_BACKGROUND_RATIO`

This is **not a pass/fail rule**. It never rejects a photo. Every check (light, sharpness at 192, pose and the rest) stays exactly as it is.

## Edits

### 1. `Camera2FaceCamera.kt`
- Change `fun takePhoto(face: FloatArray?, done: ...)` to `fun takePhoto(face: FloatArray?, boostEv: Float = 0f, done: ...)`. Pass it through to `startPhoto`.
- In `startPhoto`, replace the current test-only EV lookup. The EV becomes:
  - **Debug builds**, when `files/face_ae_comp_ev.txt` exists: the file value. Keep the current parsing; invalid means 0. This lets the tester force 0 or another value.
  - **Otherwise:** `boostEv`.
- Apply only when `withAnalysis`, as now. Everything else in the apply, still and clear path stays as built in the test task.
- Add `source=rule|debug_file` to the `FaceAeComp event=applied` log.

### 2. `CameraPreview.kt` (face screen)
- Keep `var lastLiveLighting: FaceLightMeasurement? = null`. Update it next to the existing `lightLatch.update(...)` line (~584) with `result.lighting`, only when the frame has exactly one face. Otherwise set it to null.
- At the Camera2 shutter (`cam.takePhoto(null) { ... }`, ~471):
  - Pass `FaceExposureBoost.boostEv(lastLiveLighting)`.
  - Log `FaceAeComp: event=decide ev=<ev> faceMean=<m> bg=<b> ratio=<r>`.
- No other change.

### 3. Tests: new `app/src/test/java/com/example/facehandscanner/camera/FaceExposureBoostTest.kt`
**Boosts (0.5):**
- mean 102.8 / bg 153.5
- mean 116 / bg 162
- the boundaries: ratio exactly 1.35 with mean 100, and mean exactly 125 with bg 170

**No boost (0):**
- null measurement
- bg null
- mean 0
- NaN in either value
- mean 126 with bg 200
- ratio 1.34
- a bright, evenly lit face: mean 140, bg 120

## Do not
- Do not touch `FaceLightingRules`, `FaceImageQuality`, thresholds, the hand screen, or `docs/WORK_LOG.md`.
- Do not run Gradle or adb.

## Back up first (Claude does this)
Copy `Camera2FaceCamera.kt` and `CameraPreview.kt` to `rollback/before-face-ae-boost-real-20261209/`.

## Test plan (Claude runs it)
1. All unit tests pass. Release and debug both build.
2. **Debug, at the white wall, no debug file:** 7 shots. Expect `decide ev=0.5` and `applied source=rule` on each, and a save rate similar to the +0.5 set (3/7).
3. **Normal front-lit scene** (lamp in front, plain darker background): 5 shots. Expect `decide ev=0` and no change from before. If this scene boosts, the thresholds are too loose. Stop and report.
4. **Release install, white wall:** 3 shots. This confirms the rule runs without the debug file.
5. Known limit, to be stated in the report: in this dim room +0.5 EV still leaves about half the photos too soft. The boost helps, but the real fix is more light on the face.
