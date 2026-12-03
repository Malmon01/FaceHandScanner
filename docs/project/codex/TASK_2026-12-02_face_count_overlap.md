# TASK 2026-12-02: face 1-2-3 count, shoot at "2", check while counting (user approved option A)

Plan: `docs/project/FACE_COUNT_OVERLAP_PLAN_2026-12-02.md`. Goal: the face is held still for 1 s (not 2 s), the photo is taken, and the camera screen stays up with a count while the single photo is checked. The result appears as soon as the check ends. The full-screen "ถ่ายภาพแล้ว ขยับตัวได้" processing screen only appears if the check is still running 2 s after the shutter (slow phones).

**Hard rules**
- Change only: `FaceCaptureRules.kt`, `FaceAttentionCue.kt`, `FaceGuideOverlay.kt`, `FaceGuideState.kt`, `CameraPreview.kt` (face screen, `app/src/main/java/com/example/facehandscanner/camera/`), and tests `app/src/test/.../camera/FaceCurrentRequirementsTest.kt`, `app/src/androidTest/.../camera/FaceUsabilityLayoutTest.kt`.
- Do NOT change any photo check: `FaceCaptureProcessor`, accessory/occlusion/lighting/sharpness rules, `FaceShutterRules`, `FaceCaptureFlow` logic, hold stillness thresholds (0.035 / 0.08 / 800 ms / 3 samples). Hand files are out of scope.
- Do not run Gradle or adb. Do not read `docs/WORK_LOG.md`. English comments dated 2026-12-02. No reformatting of untouched code.

## 1. Hold time 1 s, test-build override
- `FaceCaptureRules.kt`: `FaceAutoCaptureGate.HOLD_DURATION_MS = 1000L` (was 2000L), comment `2026-12-02 option A: shoot at "2" of the 1-2-3 count`.
- `CameraPreview.kt` line ~145 `val flow = FaceCaptureFlow()`: in DEBUG builds only, read `filesDir/face_hold_ms.txt` (same pattern as `memtest.txt`, runCatching). If it holds an integer in 500..3000, use it: `FaceCaptureFlow(requiredHoldMs = it)`, and log `Log.i("FaceCount","event=hold_override ms=<n>")`. Otherwise default. Release never reads the file. Keep the value in a local `val holdMs` (used below and in the existing `limits:` log line instead of the constant).

## 2. Count text
`FaceAttentionCue.kt`:
- `INSTRUCTION = "ค้างนิ่ง นับ 1 แล้วระบบจะถ่ายอัตโนมัติ"`.
- `holdMessage(progress)` returns `"ค้างนิ่ง… 1"` for any progress (including NaN). Keep the signature. `isHoldMessage(text)` stays `text == INSTRUCTION || text == holdMessage(.5f)`.
- New `fun countMessage(step: Int): String` = 1 → `"ค้างนิ่ง… 1"`, 2 → `"ค้างนิ่ง… 2  กำลังถ่าย"`, else → `"ค้างนิ่ง… 3  กำลังตรวจภาพ"`.

## 3. Overlay during shutter and check
- `FaceGuideOverlay.kt` `FaceGuideFeedback`: add `val countStep: Int = 0`. Default message for `CAPTURE` → `FaceAttentionCue.countMessage(2)`, for `VERIFY` → `FaceAttentionCue.countMessage(3)`. `greenFrame` default also true for `VERIFY`.
- `visibleGuidance`: for `CAPTURE` and `VERIFY` phases show `if (feedback.countStep in 1..3) FaceAttentionCue.countMessage(feedback.countStep) else feedback.message`. HOLD unchanged (`holdMessage`).
- `FaceGuideState.from(flow, currentFrameReady, countStep: Int = 0)`: pass `countStep` into the feedback; `green` also true when stage is VERIFY or SAVE.

## 4. `CameraPreview.kt` flow
New remembered state next to `photoProcessing`: `var countStep by remember(lensFacing) { mutableStateOf(0) }` and `var processingScreenDue by remember(lensFacing) { mutableStateOf(false) }`.
- Box (line ~75): show `FacePhotoProcessing` only when `(photoProcessing && processingScreenDue) || showSaved || rejectedPhoto != null`; otherwise show `FaceGuideOverlay` as today (the live preview keeps running; analysis is already paused by `setLiveEnabled(false)`). The `!armed && ...` retake-button condition is unchanged.
- Inside the effect add `var shutterAtMs = 0L` and two nullable Runnables `countThree`, `processingDue`. Helper `clearCount()` removes both from `handler`, sets them null, `countStep = 0`, `processingScreenDue = false`. Call `clearCount()` from `reset(...)` and in `onDispose` (before `handler.removeCallbacksAndMessages`).
- `syncUi()`: pass `countStep` to `FaceGuideState.from`.
- `startStillCapture`, at the existing point where the shutter is accepted (where `setLiveEnabled?.invoke(false)` is called): `shutterAtMs = SystemClock.elapsedRealtime(); countStep = 2; processingScreenDue = false`; post `countThree` at +1000 ms (sets `countStep = 3`, `syncUi()`, `message(countMessage(3), true)` only if `flow.accepts(token)` and stage is CAPTURE/VERIFY/SAVE) and `processingDue` at +2000 ms (same guard; sets `processingScreenDue = true`, logs `Log.i("FaceCount","event=processing_screen sinceShutterMs=<ms>")`). Replace the existing message `"กำลังถ่ายใบหน้า กรุณาค้างนิ่ง"` with `FaceAttentionCue.countMessage(2)`. Log `Log.i("FaceCount","event=shutter holdMs=$holdMs")`.
- `handleShot`: replace `message("ถ่ายภาพแล้ว ขยับตัวและลดโทรศัพท์ลงได้ กำลังตรวจภาพ", true)` with `message(FaceAttentionCue.countMessage(maxOf(countStep, 2)), true)`.
- When a result is shown (each of: `result_shown_before_save` in `onVerifiedPreview`, the final `saved` branch, and `reject(...)`): log `Log.i("FaceCount","event=result outcome=<preview|saved|rejected> sinceShutterMs=<now-shutterAtMs> countStep=$countStep processingScreen=$processingScreenDue")` once per shutter (guard with a boolean reset on shutter), then `clearCount()`. `reject()` already calls `reset(paused=true)`, which clears; log before that. Make sure `clearCount()` does not hide a result dialog: dialogs depend on `showSaved`/`rejectedPhoto`, not on the count state.
- No other behaviour change: same token checks, same `flow` stages, same worker code.

## 5. Tests
- `FaceCurrentRequirementsTest.countdownNamesActualTwoSecondPolicy` → rename `countdownShootsAtOneSecond`: assert `1000L == HOLD_DURATION_MS`, `holdMessage(0f)`, `holdMessage(.5f)`, `holdMessage(NaN)` all contain `"1"`, `isHoldMessage(holdMessage(.5f))`, `countMessage(2)` contains `"2"` and `countMessage(3)` contains `"3"`.
- Check every other unit test that uses the default `FaceCaptureFlow()` (for example `staleFramesCannotAuthorizeDefaultFlow`) still holds its meaning with 1000 ms; if a timestamp sequence now reaches the shutter where the test expects none, adjust the timestamps so the test still checks the same thing, and say so in your report.
- `FaceUsabilityLayoutTest`: after the CAPTURE assertion, also set `FaceGuideFeedback(FaceGuidePhase.VERIFY, countStep = 3)` and assert `countMessage(3)` is displayed and the border is still green.

## Report
List every file changed with a one-line summary, and any test whose timestamps you changed and why.
