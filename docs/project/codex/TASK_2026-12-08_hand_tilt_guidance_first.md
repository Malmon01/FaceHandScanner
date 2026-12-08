# TASK 2026-12-08: show the tilt message first when the live palm tilt is clearly over the limit (user approved)

Study: `docs/hand/HAND_TILT_GUIDANCE_STUDY_2026-12-08.md`. With the palm tilted ~40°, live tilt read 29–36°, but the screen showed "กางนิ้ว…", "ถอยมือ…", "มือเล็กเกินไป…" because those messages rank above the tilt message. Change ONLY the order of live guidance messages.

**Hard rules**
- Change only `app/src/main/java/com/example/facehandscanner/camera/HandCameraPreview.kt`, add new file `app/src/main/java/com/example/facehandscanner/camera/HandTiltGuidance.kt`, and add test `app/src/test/java/com/example/facehandscanner/camera/HandTiltGuidanceTest.kt`.
- Do NOT change any rule, threshold or decision: `HandCaptureRules`, `HandPalmAngleRules` (30°), `latestEligibleFrame`, focus/hold/shutter logic, pre-shutter tilt check, photo checks, `HandPlacementRules`. Messages' text stays the same (reuse the existing `angleCorrection`).
- Do not run Gradle or adb. Do not read or edit `docs/WORK_LOG.md`. English comments dated 2026-12-08. No reformatting of untouched code.

## 1. `HandTiltGuidance.kt`
```kotlin
/** 2026-12-08: live tilt clearly over the limit for N fresh frames in a row -> tilt message ranks first. Message order only. */
internal class HandTiltGuidance(private val framesRequired: Int = 3) {
    private var count = 0
    var active = false; private set
    fun update(handCount: Int, error: Boolean, tiltDegrees: Float?): Boolean
    fun reset()
}
```
- `update`: if `error || handCount != 1 || tiltDegrees == null || !tiltDegrees.isFinite()` → reset, return false. If `!HandPalmAngleRules.ready(tiltDegrees)` (over the limit; ready() is false above 30°) → `count++` else `count = 0`. `active = count >= framesRequired`; return `active`.
- Negative angles count as not-over (treat `tiltDegrees < 0` like null → reset).

## 2. `HandCameraPreview.kt`
- Create one `val tiltGuidance = HandTiltGuidance()` in the DisposableEffect next to `captureMotion`. Call `tiltGuidance.reset()` wherever `resetHandHold()`-style full resets happen on pause/dispose/finishCapture is NOT required; only reset on ON_PAUSE and in `finishCapture`.
- In the live analyzer callback, right after `angleCorrection` is computed (~line 1160): `val tiltFirst = tiltGuidance.update(result.handCount, result.error, result.palmTiltDegrees.singleOrNull())`. In DEBUG builds log `Log.i("HandTiltGuidance","tilt=<t> tiltFirst=$tiltFirst")` only when `tiltFirst` changes value.
- `needsFingerCorrection` immediate block (~line 1168): when `tiltFirst` is true, show `angleCorrection` (paced = false) instead of `fingerCorrection`; keep the existing `focusPermission.reset()` and `pendingCaptureAfterSnap = false` lines unchanged.
- `focusPending` correction `when` (~line 1195): add `tiltFirst -> angleCorrection` right after the `result.handCount > 1` branch (before `needsFingerCorrection`? No: put it FIRST among the hand-present branches, i.e. after `handCount == 0` and `handCount > 1`, and move `needsFingerCorrection` after it). Order: handCount==0, handCount>1, tiltFirst, needsFingerCorrection, then the rest unchanged.
- Main `message` `when` (~line 1240): order becomes `stableResult.error`, `result.handCount > 1`, `tiltFirst -> angleCorrection`, `needsFingerCorrection -> fingerCorrection`, then the rest unchanged (UNKNOWN_SIDE, facing, placement, size, tilt, ...).
- Nothing else changes. `latestEligibleFrame` and every gate stay exactly as they are.

## 3. Tests `HandTiltGuidanceTest`
- 2 frames over 30° → false; 3rd → true; a frame at 25° → false and restarts the count.
- `handCount = 0`, `handCount = 2`, `error = true`, `null`, `NaN`, negative → false and reset (then needs 3 new frames).
- Exactly 30.0° is not over (ready() passes it) → never activates.
- `framesRequired = 1` activates on the first frame over.

## Report
List every file changed with a one-line summary.
