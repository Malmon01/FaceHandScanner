# TASK 2026-12-10: palm screen, one message for "cupped or tilted" (wording only)

The user asked for this spec on 2026-12-10. **Do not implement until the user approves it.**

## Problem (evidence: `build/palm-cupped-20261210/`: `logcat.txt`, `clip_before.mp4`, `frames/strip.jpg`)

P'Off asked us to test a cupped hand.

- **What the app does now:** it correctly never shoots a cupped hand. But the message tells the user to "หมุนขอบฝ่ามือด้านนิ้วโป้งเข้าหากล้องเล็กน้อย" even though the hand is not tilted.
- **Why the message is wrong:**
  - When the palm is cupped it curves, so the palm-plane tilt (`HandFacingRules.measure`) reads an average of 30–43°. A flat hand reads 12–15°.
  - After 3 frames over 30°, `HandTiltGuidance` sets `tiltFirst`. `HandCameraPreview` then shows `angleCorrection`, the direction message from `HandPalmDirectionRules`.
  - During the cupped test the pose was `UNKNOWN` with `fingersSeparated=false`.

## Rule (message choice only)

When `tiltFirst` is true:

| Live pose | Message |
|---|---|
| `HandPose.OPEN` | Keep today's `angleCorrection`. A truly tilted open hand still gets the direction hint. This keeps the 2026-12-08 fix in 79beca8. |
| anything else (UNKNOWN, CLOSED, null) | `CUP_OR_TILT_MESSAGE` = `"แบมือให้ตรง ไม่งุ้มมือ กางนิ้วทั้งห้า แล้วหันฝ่ามือตรงเข้ากล้อง"` |

Nothing else changes:
- capture gates
- the 30° limit
- `HandTiltGuidance` counting
- `needsFingerCorrection`
- the `PALM_TILTED` branch (only reached when `tiltFirst` is false)
- every other message

## Changes

### 1. `app/src/main/java/com/example/facehandscanner/camera/HandTiltGuidance.kt`

Add a pure helper next to the class:

```kotlin
/** 2026-12-10: a cupped palm reads as tilt. When the pose is not OPEN, one message covers both causes. Message only. */
internal object HandTiltMessage {
    const val CUP_OR_TILT_MESSAGE = "แบมือให้ตรง ไม่งุ้มมือ กางนิ้วทั้งห้า แล้วหันฝ่ามือตรงเข้ากล้อง"
    fun forTiltFirst(pose: HandPose?, angleCorrection: String): String =
        if (pose == HandPose.OPEN) angleCorrection else CUP_OR_TILT_MESSAGE
}
```

### 2. `app/src/main/java/com/example/facehandscanner/camera/HandCameraPreview.kt`

1. Right after `lastTiltFirst = tiltFirst` (about line 1174), add:
   ```kotlin
   val tiltFirstMessage = HandTiltMessage.forTiltFirst(result.handPoses.singleOrNull(), angleCorrection)
   ```
2. Replace `angleCorrection` with `tiltFirstMessage` **only** in the three `tiltFirst` places:
   - line ~1185: `showGuidance(if (tiltFirst) angleCorrection else fingerCorrection, paced = false)`
   - line ~1208: `tiltFirst -> angleCorrection`
   - line ~1255: `tiltFirst -> angleCorrection`
3. Leave the `handQuality == HandCaptureStatus.PALM_TILTED -> angleCorrection` lines unchanged.
4. Debug builds only: extend the existing `HandTiltGuidance` log so it also prints `pose=<pose> cupOrTilt=<true|false>` when `tiltFirst` changes. Add no new release logs.

### 3. Tests: `app/src/test/java/com/example/facehandscanner/camera/HandTiltGuidanceTest.kt`

Add:
- `OPEN` returns the given angleCorrection string unchanged.
- `UNKNOWN`, `CLOSED` and `null` return `CUP_OR_TILT_MESSAGE`.
- The message text equals the exact Thai string above.

## Done when

- `:app:testDebugUnitTest :app:compileReleaseKotlin :app:assembleDebug :app:assembleRelease` all pass.
- The diff touches only the 3 files above.

## Phone test (Claude, Tecno)

1. Cupped hand, same scene as `clip_before.mp4`. Expect the new message in place of "หมุนขอบฝ่ามือ…", and no shot.
2. Flat open hand truly tilted about 40°. Expect the old direction message.
3. Flat open hand. Expect 3/3 shots to pass, with timing unchanged.

Record a screen clip as the "after" clip, in the same scene as the before clip.

## Rollback

Back up to `rollback/before-palm-cup-message-20261210/` before the change.
