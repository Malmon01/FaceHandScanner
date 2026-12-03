# TASK 2026-12-03: hand 1-2-3 count, shoot at "2", check while counting (user approved H-A)

Plan: `docs/project/HAND_COUNT_OVERLAP_PLAN_2026-12-02.md`. Same idea as the face round (`docs/project/codex/TASK_2026-12-02_face_count_overlap.md`, already done in `CameraPreview.kt`, use it as the pattern). After focus, the palm is held still for 1 s (not 2 s), the photo is taken at "2", and the camera view stays up with a count while the single photo is checked and saved. The full-screen `HandCaptureProcessing` only appears if the capture is still busy 2 s after the shutter.

**Hard rules**
- Change only: `app/src/main/java/com/example/facehandscanner/camera/HandCaptureMotionGate.kt`, `HandCameraPreview.kt`, `ScanInstructions.kt` (one face line, see 5), and test `app/src/test/java/com/example/facehandscanner/camera/HandCaptureMotionGateTest.kt` (plus any other unit test that breaks only because of the hold time or the changed texts; say which).
- Do NOT change any photo check or rule: `HandCaptureRules`, `HandPalmAngleRules`, `HandFocusPermission`, `HandLivePolicy`, the motion thresholds in the gate (0.06 move, 0.10 span, 1500 ms gap, MIN_SAMPLE_INTERVAL), the pre-shutter tilt check, storage, analyzer, face files.
- Do not run Gradle or adb. Do not read `docs/WORK_LOG.md`. English comments dated 2026-12-03. No reformatting of untouched code.

## 1. Hold time 1 s, test-build override
- `HandCaptureMotionGate`: `HOLD_DURATION_MS = 1000L` (comment `2026-12-03 H-A: shoot at "2" of the 1-2-3 count`). Add a constructor parameter `private val requiredHoldMs: Long = HOLD_DURATION_MS` and use it in `progress` and the return instead of the constant.
- `HandCameraPreview.kt` where `val captureMotion = HandCaptureMotionGate()` is created (inside the DisposableEffect): in DEBUG builds only, read `context.filesDir/hand_hold_ms.txt` with runCatching (same pattern as the face `face_hold_ms.txt` in `CameraPreview.kt`). If it holds an integer in 500..3000 use it and log `Log.i("HandCount","event=hold_override ms=<n>")`. Keep it in a local `val holdMs`. Use `holdMs` everywhere `HandCaptureMotionGate.HOLD_DURATION_MS` is used in this file (HandCaptureHold log, post-focus timeout `holdMs + 5000L`).

## 2. Count text
Add to `HandCameraPreview.kt` (file-private, top level) or a small `internal object HandCountCue` in the same file:
- `fun handCountMessage(step: Int)`: 1 → `"ค้างมือนิ่ง… 1"`, 2 → `"ค้างมือนิ่ง… 2  กำลังถ่าย"`, else → `"ค้างมือนิ่ง… 3  กำลังตรวจภาพ"`.
Replace texts:
- `startVerification`: `"<side>: ค้างนิ่ง 2 วินาทีเพื่อถ่ายภาพ"` → `"<side>: ${handCountMessage(1)}"` (keep the side prefix logic).
- Hold not yet steady: `"ค้างมือนิ่งอีก $remainingSeconds วินาที ระบบจะถ่ายอัตโนมัติ"` → `handCountMessage(1)` (remove the now unused remainingSeconds).
- Steady, before shutter: `"กำลังถ่ายภาพมือ ค้างนิ่ง"` → `handCountMessage(2)`.
- `shoot()`: `"กำลังถ่ายภาพ กรุณาค้างมือนิ่ง"` → `handCountMessage(2)`.
- After the JPEG (`proceed()`), at the `ENCODING` start (~line 758) and in `onStage`: while the processing screen is NOT due, show `handCountMessage(maxOf(countStep, 2))` instead of the current "ถ่ายแล้ว ✓ ลดมือลงได้ …" / "ตรวจภาพผ่านแล้ว กำลังบันทึก…" texts; once it is due, show the current texts unchanged. Use one small helper for this.

## 3. State and overlay
- Next to `captureStage` add remembered state `var countStep by remember { mutableStateOf(0) }` and `var processingScreenDue by remember { mutableStateOf(false) }`.
- The Box: show `HandCaptureProcessing(...)` only when `captureStage` is in the current busy list AND `processingScreenDue`. Otherwise the camera view, `HandGuideOverlay` and the header stay as they are (live analysis is already off via `setLiveAnalysisEnabled(false)`).

## 4. Timers and log (inside the DisposableEffect)
- Locals: `var shutterAtMs = 0L`, `var resultLogged = true`, nullable Runnables `countThree`, `processingDue`. Helper `clearCount()`: remove both from `mainHandler`, null them, `countStep = 0`, `processingScreenDue = false`, `shutterAtMs = 0L`.
- In `shoot()` (at the point the still is started): `shutterAtMs = SystemClock.elapsedRealtime(); resultLogged = false; countStep = 2; processingScreenDue = false`; log `Log.i("HandCount","event=shutter holdMs=$holdMs")`; post `countThree` at +1000 ms (if `isCurrent()` and `captureBusy` and `!processingScreenDue`: `countStep = 3` and show `handCountMessage(3)` with `paced = false`) and `processingDue` at +2000 ms (if `isCurrent()` and `captureBusy`: `processingScreenDue = true`, show the current stage's old text for `captureStage` with `paced = false`, log `Log.i("HandCount","event=processing_screen sinceShutterMs=<ms>")`).
  `isCurrent()` is local to `takeVerifiedPicture`; capture what you need so the Runnables check the same generation (for example compare `focusGeneration` to the value at the shutter).
- `finishCapture(...)`: at its start, if `shutterAtMs > 0 && !resultLogged`, log once `Log.i("HandCount","event=result outcome=<saved|rejected> sinceShutterMs=<now-shutterAtMs> countStep=$countStep processingScreen=$processingScreenDue")` (`saved` when `retryAutomatically == false` and the message is the saved message; otherwise `rejected`), set `resultLogged = true`; then `clearCount()`.
- Also call `clearCount()` on ON_PAUSE, at the other places that reset `captureStage = HandCaptureStage.IDLE` outside `finishCapture` (~lines 535, 692, 854, 1936, 2164), and in `onDispose` before handler callbacks are removed.
- The saved dialog (`savedImage`) and failure dialog (`captureFailureReason`) must not depend on the count state.

## 5. Face instruction text (stale from the face round)
`ScanInstructions.kt` face step `"หลังโฟกัส ค้างนิ่ง 2 วินาที แอปจะถ่ายอัตโนมัติและตรวจภาพจริงก่อนบันทึก"` → `"หลังโฟกัส ค้างนิ่ง 1 วินาที แอปจะถ่ายอัตโนมัติและตรวจภาพจริงก่อนบันทึก"`. Hand steps unchanged.

## 6. Tests
- `HandCaptureMotionGateTest`: keep every test's meaning with 1000 ms. Where a timestamp sequence assumed 2000 ms, adjust it and say so. Add one test: `HandCaptureMotionGate(requiredHoldMs = 2000L)` still needs 2000 ms (passes at 2000, not at 1900) and the default needs 1000 ms.
- `grep` other unit and androidTest files for the old texts and the constant; update only if they assert them.

## Report
List every file changed with a one-line summary, and any test whose timestamps you changed and why.
