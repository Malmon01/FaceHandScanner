# TASK 2026-12-09: debug-only fps range for the face photo (test build for option A)

The user asked for this spec on 2026-12-09. **Do not implement until the user approves it.**

## Purpose
See `docs/face/FACE_LOW_LIGHT_STUDY_2026-12-09.md`. In a dim room the face photo is exposed at 1/20 s and comes out blurred: 2/32 sharp, against 6/6 at 1/25 s. The face screen uses the camera's default fps range [12, 30]. The hand screen uses [30, 30], which caps exposure at 1/30 s.

This test lets the tester choose the AE target fps range **for the face photo only**, so the current setting, [25, 30] and [30, 30] can be compared in the same room. It must be off by default and impossible to enable in Release.

## Switch
- Debug builds only (`BuildConfig.DEBUG`), and only on the face screen (`withAnalysis == true`).
- The file is `files/face_photo_fps.txt`. It holds `min,max`, for example `25,30` or `30,30`.
- Read the file **for every photo** in `startPhoto`.
- The range is used only if both numbers parse, `1 <= min <= max`, and the camera lists that exact range in `CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES`. Otherwise it is off.
- When the file is missing, nothing changes and nothing is logged.

## Edits

### 1. `app/src/main/java/com/example/facehandscanner/core/Camera2Rules.kt`
Add a pure function:
```kotlin
/** 2026-12-09 test A: parse "min,max" fps; null unless valid and listed by the camera. */
fun photoFpsRange(text: String?, available: List<Pair<Int, Int>>): Pair<Int, Int>?
```
- Trim the text and split it on a comma.
- There must be exactly 2 integers, and `1 <= min <= max`.
- The pair must be contained in `available`.
- Return null in every other case: null text, blank text, letters, a single number, reversed values, or a range that is not listed.

### 2. `app/src/main/java/com/example/facehandscanner/camera/Camera2FaceCamera.kt`
When the camera opens, store `CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES` as a `List<Pair<Int, Int>>`.
- In debug builds with `withAnalysis`, log the list once under tag `FacePhotoFps` as `event=ranges list=[...]`.

Add `private var photoFps: android.util.Range<Int>? = null`.

In `startPhoto`, right after the exposure-boost block and before the precapture trigger:
- Debug and `withAnalysis` only: read the file and call `Camera2Rules.photoFpsRange`.
- **If a range is valid:**
  - Set `CONTROL_AE_TARGET_FPS_RANGE` on the preview builder `b` and re-issue the repeating request, so precapture converges under it.
  - Store it in `photoFps`.
  - Log `FacePhotoFps: event=applied range=<min>,<max>`.
- **If the file exists but the value is not valid:** log `event=off reason=invalid_or_unlisted value=<text>`.
- Wrap the whole block in try/catch. On failure, log `event=failed` and continue the photo.

In `captureStill`:
- When `photoFps != null`, set `CONTROL_AE_TARGET_FPS_RANGE` to it on the still request, after the existing `appliedFps` line, so it wins.

In `finishPhoto`:
- When `photoFps != null`, restore the preview builder's fps range to `appliedFps`. If `appliedFps` is null, restore the builder's original default value: read `CONTROL_AE_TARGET_FPS_RANGE` from the builder once, when the preview starts, and keep it.
- Re-issue the repeating request inside `runCatching`.
- Set `photoFps = null` and log `event=cleared`.

Do not change the exposure boost, the stale-timer guards, the regions, precapture or AF, any check, or the hand screen.

### 3. Tests: `app/src/test/java/com/example/facehandscanner/core/Camera2RulesTest.kt`
Use `available = [(12,30), (15,30), (25,30), (30,30)]`.

Valid:
- `"25,30"` returns (25,30).
- `" 30,30 \n"` returns (30,30).

Each of these returns null:
- `"24,30"` (not listed)
- `"30,25"`
- `"0,30"`
- `"abc"`
- `"30"`
- `""`
- `null`
- `"25,30,1"`

## Do not
- Do not touch other files, `docs/WORK_LOG.md`, or Release behaviour.
- Do not run Gradle or adb.

## Back up first (Claude does this)
Copy `Camera2FaceCamera.kt`, `Camera2Rules.kt` and `Camera2RulesTest.kt` to `rollback/before-face-photo-fps-20261209/`.

## Test plan (Claude runs it)
1. All unit tests pass. Debug and Release build.
2. Read the `event=ranges` log to see which ranges the Tecno front camera offers. If neither [25, 30] nor [30, 30] is listed, stop and report.
3. Same dim room, white wall behind (the exposure boost will apply). Take 3 sets of 7 shots:
   - no file (current)
   - `25,30`
   - `30,30`
4. Compare per set:
   - save rate
   - sharpness score at 192
   - exposure time and ISO (`CameraMetering`)
   - face mean and the light result
5. **Success:** a capped set saves clearly more photos than the current one, with exposure at 1/30–1/25 s and no new TOO_DARK rejects.
6. Then propose a real version: the face photo uses the capped range when listed, and otherwise the default, as the hand screen does. It needs separate approval.
