# TASK 2026-12-09: cap the face photo exposure near 1/24 s on every phone that offers it (real version of option A)

The user asked for this spec on 2026-12-09. **Do not implement until the user approves it.** It changes Release behaviour.

## Why
`docs/face/FACE_LOW_LIGHT_STUDY_2026-12-09.md`: Tecno front camera, normal ceiling light, white wall.

| Face photo fps range | Saved | Main reject |
|---|---|---|
| default [12,30] | 2/13 | not sharp (1/20 s exposure) |
| [24,24] | **9/13** | not sharp 4 (85–88) |
| [30,30] | 3/16 | too dark 13 (ISO fell to 928) |

A minimum of 24 fps caps the exposure at about 1/24 s. That is the best point measured; a 30 fps minimum is too strict on this phone.

## Rule (pure, unit-tested)
Add to `app/src/main/java/com/example/facehandscanner/core/Camera2Rules.kt`:
```kotlin
/**
 * 2026-12-09 option A (user approved): AE fps range for the face photo. Picks a listed range whose lower bound is
 * 24 or 25 (exposure capped near 1/24 s); the highest upper bound wins, then the lower minimum. Null = keep default.
 */
fun facePhotoFpsRange(available: List<Pair<Int, Int>>): Pair<Int, Int>?
```
Examples:

| Available ranges | Result | Why |
|---|---|---|
| Tecno: (15,15) (15,20) (20,20) (24,24) (12,30) (15,30) (30,30) | **(24,24)** | Only lower bound in 24..25 |
| (24,24) (24,30) (30,30) | (24,30) | Same lower bound, higher upper bound |
| (25,30) (24,30) | (24,30) | Same upper bound, lower minimum |
| (15,30) (30,30) | null | No lower bound in 24..25; 30 is too strict |
| empty list | null | |
| (24,20) | null | Invalid range (lower > upper) |

## Edits in `Camera2FaceCamera.kt` (reuse the test A code path)
In `startPhoto`, when `withAnalysis` (face screen only), the photo range is chosen as follows:
1. **Debug only**, if `files/face_photo_fps.txt` exists:
   - The text `default` means no range. Log `event=off source=debug_file`.
   - Otherwise use the existing `Camera2Rules.photoFpsRange(text, available)`, keeping the existing invalid-value log.
2. **Otherwise**, in any build: `Camera2Rules.facePhotoFpsRange(available)`.

If a range is chosen:
- Apply it exactly as the test code does now: on the preview builder before precapture, on the still request, and restored in `finishPhoto`.
- Add `source=rule|debug_file` to `FacePhotoFps event=applied`.

If no range is chosen by the rule:
- Log `FacePhotoFps: event=default reason=no_24_range` once per camera open, not on every photo.

Log `event=ranges` in **all builds**, once per open, so field logs show what each phone offers.

Do not change the hand screen (`withAnalysis == false` keeps `fixedFps`/`appliedFps` exactly as now), the exposure boost, the timer guards, or any check or threshold.

## Tests: `Camera2RulesTest.kt`
Add every example row from the table above. Keep the existing `photoFpsRange` tests.

## Do not
- Do not touch other files or `docs/WORK_LOG.md`.
- Do not run Gradle or adb.

## Back up first (Claude does this)
Copy `Camera2FaceCamera.kt`, `Camera2Rules.kt` and `Camera2RulesTest.kt` to `rollback/before-face-photo-fps-real-20261209/`.

## Test plan (Claude runs it)
1. All unit tests pass. Debug and Release both build.
2. **Debug, no file, ceiling light, white wall:** 7 shots. Expect `applied range=24,24 source=rule`, exposure about 1/25 s, and a save rate close to the 9/13 from test A.
3. **Front-lit face:** 5 shots. They should save as before.
4. **Palm:** 3 shots. Expect no change; the hand screen still uses [30,30].
5. **Release, white wall:** 3 shots. Expect `applied ... source=rule`. Release logs `FacePhotoFps` lines in this build.
6. **Known limits for the report:**
   - Only the Tecno has been tested.
   - A phone without a 24–25 range keeps today's behaviour.
   - Very dark rooms still fail; capping cannot add light.
