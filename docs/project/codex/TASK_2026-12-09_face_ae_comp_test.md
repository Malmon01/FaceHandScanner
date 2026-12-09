# TASK 2026-12-09: debug-only exposure boost for the face photo (test build for option B)

The user asked for this spec on 2026-12-09. **Do not implement until the user approves it.**

## Purpose
Against a bright white wall the face comes out darker (mean around 110), and the BACKLIT rule rejects it. Option B tries raising auto-exposure compensation for the face photo, so the face comes out brighter and passes the existing rules.

This is a **test**. It measures whether a brighter face stays sharp: a longer exposure or higher ISO can blur or add noise, as happened in C3-2 on 2026-11-25. It must be off by default and **impossible to enable in Release**.

Evidence: `docs/face/FACE_BACKLIGHT_STUDY_2026-12-09.md`.

## Switch
- Debug builds only (`BuildConfig.DEBUG`). The switch is the file `files/face_ae_comp_ev.txt`, holding one number in EV, for example `0.5` or `1.0`.
- Read the file **for every photo** in `startPhoto`, so the tester can change it with adb between sets without restarting.
- A missing, unreadable, non-finite or out-of-range value (outside 0.0..2.0) means off (0 steps).
- In Release the file is never read.
- Applies only on the face screen (`withAnalysis == true`), never on the hand screen.

## Edits

### 1. `app/src/main/java/com/example/facehandscanner/core/Camera2Rules.kt`
Add a pure function:
```kotlin
/** 2026-12-09 test B: EV -> AE compensation steps, clamped to the camera range. 0 for invalid input or ev <= 0. */
fun aeCompSteps(ev: Float, stepNumerator: Int, stepDenominator: Int, min: Int, max: Int): Int
```
- Return 0 if `ev` is not finite, `ev <= 0`, the step is ≤ 0 or invalid, or `min > max`.
- Otherwise use `round(ev / (num/den))`, clamped to `min..max` and to ≥ 0.
- Examples:
  - 0.5 EV with step 1/6 gives 3.
  - 1.0 EV with step 1/3 gives 3.
  - 2.0 EV with step 1/6 and range −12..12 gives 12.
  - 5 EV with step 1/6 and max 12 gives 12.
  - NaN gives 0, and −1 gives 0.

### 2. `app/src/main/java/com/example/facehandscanner/camera/Camera2FaceCamera.kt`
When the camera opens, read `CONTROL_AE_COMPENSATION_STEP` (Rational) and `CONTROL_AE_COMPENSATION_RANGE` from the characteristics into private fields.
- If either is missing, the boost is unsupported. Log it once, under tag `FaceAeComp`, as `event=unsupported`.

Add `private var aeCompSteps = 0` and a private `readAeCompEv(): Float?`:
- It returns null unless `BuildConfig.DEBUG && withAnalysis`.
- It reads `File(context.filesDir, "face_ae_comp_ev.txt")`.
- It never throws.

In `startPhoto`, right after `applyFaceRegion(...)` and before the precapture trigger:
- Compute the steps. If they are > 0:
  - Set `CONTROL_AE_EXPOSURE_COMPENSATION` on the preview builder `b` and call `session?.setRepeatingRequest(b.build(), repeating, handler)`, so the precapture sequence converges with it.
  - Store the value in `aeCompSteps`.
  - Log `FaceAeComp: event=applied ev=<ev> steps=<n> step=<num>/<den> range=<min>..<max> precapture=<precaptureAllowed>`.
- If 0, log `event=off` only when the file exists. Otherwise log nothing.
- Wrap all of this in try/catch, so a failure only logs `event=failed` and the photo continues.

In `captureStill`, when `aeCompSteps > 0`, also set `CONTROL_AE_EXPOSURE_COMPENSATION` on the still request.

In `finishPhoto`, before `clearFaceRegion()`, when `aeCompSteps > 0`:
- Set the preview builder back to 0, re-issue the repeating request inside `runCatching`, set `aeCompSteps = 0`, and log `event=cleared`.

Do not change anything else: AE mode, fps range, regions, precapture or AF logic, timeouts, the JPEG path, or any face checks. The existing `CameraMetering` still-result log already records exposure time, ISO and aeComp, so keep it.

### 3. Tests: `app/src/test/java/com/example/facehandscanner/core/Camera2RulesTest.kt`
Create the file if it does not exist, or add to it. Cover every example in edit 1, plus:
- `min > max` gives 0.
- A step of 0/1 gives 0.
- A denominator of 0 gives 0.

## Do not
- Do not touch any other file, `docs/WORK_LOG.md`, thresholds, or the Release behaviour.
- Do not run Gradle or adb.

## Test plan (Claude runs it after the build)
1. Install the debug build. The user stands with the same white wall behind as on 12-09.
2. **Set 0 (off):** remove the file, then take 5 shots.
3. **Set +0.5 EV:** `echo 0.5 > files/face_ae_comp_ev.txt`, then take 5 shots.
4. **Set +1.0 EV:** take 5 shots.
5. For each shot, compare:
   - the light result and face mean/p90/spread (`jpeg_light`)
   - sharpness at 192 (`jpeg_sharpness`)
   - exposure time and ISO (`CameraMetering`)
   - the final outcome
6. Optional: a window-backlit scene, to see whether real backlight also becomes acceptable.
7. Success means the boosted sets save more photos with sharpness ≥ 90, without new TOO_BRIGHT rejects and without exposure times much longer than in set 0.
8. Only then propose a real version. That version would apply the boost only when the live frame shows the face darker than the background, and would need separate approval.
