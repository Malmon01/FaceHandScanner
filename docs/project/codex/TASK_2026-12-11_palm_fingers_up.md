# TASK 2026-12-11: palm must point fingers up (spec A, two steps)

The user approved option A on 2026-12-11 and asked for this spec. **Do not implement a step until the user approves that step.**

## Problem
On 12-11 at 10:13:01 a palm with the fingers pointing down-left passed every check and was saved upside-down. Evidence: `build/palm-cup-message-20261210/frames/tilt_pair.jpg`.

No rule looks at hand direction:
- `HandCropGeometry` is written to work under any rotation.
- Placement, pose and tilt ignore rotation.

## Measure: roll angle
- **Points:** `handPoints` (pixels, y grows downward) from the upright analysis or photo image. Use wrist = point 0 and middle-finger base = point 9.
- **Vector:** `v = p9 - p0`.
- **Roll:** the signed angle of `v` from screen-up `(0, -1)`, in degrees, in (-180, 180]. 0 means the fingers point straight up.
  - Mirroring flips only the sign, so every rule uses `abs(roll)`.
  - Return `null` if there are not 21 points, any value is not finite, or `|v| < 1 px`.

## Step 1: measure only (debug log, no behaviour change)

### 1a. New file `app/src/main/java/com/example/facehandscanner/camera/HandRollRules.kt`
```kotlin
/** 2026-12-11: in-plane hand direction. 0° = fingers up, ±180° = fingers down. Mirroring flips only the sign. */
internal object HandRollRules {
    const val MAX_ROLL_DEGREES = 45f   // used only in step 2
    fun rollDegrees(points: List<android.graphics.PointF>): Float? { /* as defined above */ }
    fun rollDegrees(wristX: Float, wristY: Float, baseX: Float, baseY: Float): Float? // pure core, used by tests
}
```
`rollDegrees(points)` calls the pure core with `points[0]` and `points[9]`. The tests use the pure core, so JVM tests do not need `PointF` values.

### 1b. Log (debug builds only)
In `HandFrameAnalyzer.kt`, in both places that build `HandFrameResult` with `handPoints`, after building it and only when `BuildConfig.DEBUG`:
- live: `Log.i("HandRoll", "mode=live hand=<i> roll=<%.1f|na> pose=<pose>")`
- verify: the same with `mode=verify`

Put the log in `runCatching` like `logHandTiltStudy`. Add no release logs.

### 1c. Tests: new `app/src/test/java/com/example/facehandscanner/camera/HandRollRulesTest.kt`
| Wrist → base | Expected roll |
|---|---|
| (100,200) → (100,100), up | 0 |
| (100,200) → (200,200), right | 90 |
| (100,200) → (0,200), left | -90 |
| (100,100) → (100,200), down | 180 (or -180, so assert `abs` = 180) |
| (100,200) → (150,150) | 45 |

Also test that wrist and base at the same point give `null`.

### Step 1 phone test (Claude, Tecno, front camera, user holding the phone)
1. Normal straight palm, 5 shots, held the way a normal user would. Record the roll range.
2. Hand turned about 30° left and right. Expect `|roll|` ≈ 30.
3. Fingers sideways (about 90°), then fingers down. Expect `|roll|` ≈ 90, then ≈ 180.

**Done when:** we know the roll range of normal straight shots.
- If normal shots stay within ±25°, step 2 keeps 45°.
- If not, raise the limit in step 2 to `max(normal) + 15°` and report it.

## Step 2: block and guide (separate approval after step 1 data)

### 2a. `HandCaptureRules.kt`
- Add the status `HAND_ROTATED("หมุนมือให้ปลายนิ้วชี้ขึ้นด้านบน")`.
- In `assessInternal`, right after the `UNKNOWN_SIDE` check and before the pose and tilt checks:
  ```kotlin
  val roll = HandRollRules.rollDegrees(points)
  if (roll == null) return HandCaptureStatus.ERROR
  if (abs(roll) > HandRollRules.MAX_ROLL_DEGREES) return HandCaptureStatus.HAND_ROTATED
  ```
  This applies to the live start check, the pre-shutter check and the photo check, because all of them use `assessInternal`.

### 2b. `HandCameraPreview.kt`
- Live guidance comes from the existing `handQuality != PASSED_HAND_CHECKS -> handQuality.message` branch. Check that `HAND_ROTATED` reaches it.
- Put `HAND_ROTATED` above `needsFingerCorrection` and `tiltFirst` in all three message `when` blocks. An upside-down hand should be told to turn first, because pose and tilt read badly when the hand is rotated.

### 2c. `HandCaptureFailureExplanation.kt` and `HandCaptureHelp.kt`
If they map statuses to text, add `HAND_ROTATED` with the same message.

### 2d. Tests
- `HandCaptureRules` gives `HAND_ROTATED` at 50°, 90° and 180°, and PASSED at 0°, 30° and 45° (with an otherwise valid frame).
- `ERROR` when the roll is null.
- The existing tests must still pass.

### Step 2 phone test
- Normal straight palm: 3/3 shots pass with timing unchanged.
- Hand turned about 60°, sideways, and fingers down: no shot, and the message "หมุนมือให้ปลายนิ้วชี้ขึ้นด้านบน" shows.
- Record before and after clips in the same scene.

## Not changed
- The tilt limit of 30°
- The size, light and sharpness rules
- Crop geometry
- The face screen

## Rollback
Back up the touched files to `rollback/before-palm-roll-log-20261211/` (step 1) and `rollback/before-palm-roll-gate-20261211/` (step 2).

## Step 2 amendments (2026-12-11, after the step 1 data in `build/palm-roll-20261211/`)
These override 2a and 2c above.

- **Keep `MAX_ROLL_DEGREES = 45f`.** Normal shots read |roll| 2–15°.
- **Gate position:** put the roll check right **after the `HAND_TOO_SMALL` size check and before the `UNKNOWN_SIDE` check**. In step 1, sideways and upside-down hands were rejected as `UNKNOWN_SIDE` ("ยังแยกข้างมือไม่ได้"), which is the wrong reason.
- **`HandCaptureFailureExplanation.describe`:** when `v.status == HAND_ROTATED` and `HandRollRules.rollDegrees(v.frame.handPoints.singleOrNull() ?: emptyList())` is not null, return:
  ```
  prefix + String.format(Locale.US, "ระบบวัดมือหมุนได้ %.0f° เกินเกณฑ์ %.0f° กรุณาหมุนมือให้ปลายนิ้วชี้ขึ้นด้านบน", abs(roll), HandRollRules.MAX_ROLL_DEGREES)
  ```
  Otherwise fall through to `v.status.message`.
- **`HandCaptureHelp.forReason`:** add a branch **first** in the `when`:
  - condition: `reason.contains("ปลายนิ้วชี้ขึ้น")`
  - text: `"หมุนมือให้ปลายนิ้วชี้ขึ้นด้านบน ข้อมืออยู่ด้านล่างของกรอบ ไม่ตะแคงหรือกลับหัวมือ"`

  Without it, the generic finger branch catches the word "นิ้ว".
- **Live message priority in `HandCameraPreview.kt`:** in all three message `when` blocks (`needsFingerCorrection` showGuidance, the focusPending `correction` block, and the main `message` block), show `HandCaptureStatus.HAND_ROTATED.message` **before** `tiltFirst` and `needsFingerCorrection` when `handQuality == HandCaptureStatus.HAND_ROTATED`.
  - For the `needsFingerCorrection` showGuidance call, use `handQuality == HAND_ROTATED` → the rotated message; otherwise keep the existing choice.
  - Because `handQuality` is computed before these blocks, no new detection is needed.
- **Tests (new `app/src/test/java/com/example/facehandscanner/camera/HandCaptureRulesRollTest.kt`, plus additions to the existing explanation and help tests where they exist):**
  - Build a valid one-hand OPEN PALM frame with 21 points, rotated about the wrist by 0, 30, 45, 50, 90 and 180°. Expect PASSED for 0/30/45 and HAND_ROTATED for 50/90/180. If a valid frame cannot pass the other checks in a JVM test, assert only that the status is not HAND_ROTATED for 0/30/45.
  - A 90° rotated hand with side UNKNOWN gives HAND_ROTATED, not UNKNOWN_SIDE.
  - The explanation text for HAND_ROTATED includes the measured degrees.
  - The help text for the rotated message is the new branch.
- **Files touched in step 2:** `HandCaptureRules.kt`, `HandCameraPreview.kt`, `HandCaptureFailureExplanation.kt`, `HandCaptureHelp.kt`, the new test file, and `HandCaptureFailureExplanationTest.kt`.

## Step 2b: check roll before size (approved 2026-12-11 after the phone test)
Evidence: `build/palm-roll-gate-20261211/after_logcat.txt`. A turned hand measured a span of 0.43 (minimum 0.50), so `HAND_TOO_SMALL` hid `HAND_ROTATED` (55/55 frames at ~60°).

- **`HandCaptureRules.assessInternal`:** move the roll block (`val roll = HandRollRules.rollDegrees(points) ?: return ERROR` and the `HAND_ROTATED` check) to just **before** the hand-size block. That is after the `handWidth <= 0f || handHeight <= 0f` ERROR check and before `imageShortSide`. Change nothing else.
- **Test (in `HandCaptureRulesRollTest.kt`):** a frame turned 90° whose points are scaled about the wrist so that the span ratio is below 0.50 returns `HAND_ROTATED`, not `HAND_TOO_SMALL`. An upright (0°) frame scaled the same way still returns `HAND_TOO_SMALL`.
