# TASK 2026-11-30: hand screen, run the pre-shutter tilt check in parallel with the still capture (user approved, step 1 of 2)

Goal: today `takeVerifiedPicture()` in `HandCameraPreview.kt` takes a preview snapshot, waits 150–260 ms for the tilt check (`analyzer.verifyForCapture(bitmap = preShot)` on `worker`), and only then calls `shoot()`. Start `shoot()` immediately and run the same check at the same time. The final decision must be exactly the same as today:
- tilt over the limit: no photo is analyzed or saved, `finishCapture(HandCaptureStatus.PALM_TILTED.message, notifyFailure = false)`;
- otherwise the photo continues exactly as today.

**Hard rules**
- Change only `app/src/main/java/com/example/facehandscanner/camera/HandCameraPreview.kt`. Do not touch `Camera2FaceCamera.kt` or any rule, threshold, message or other file.
- Same thresholds (`HandPalmAngleRules.ready`), same messages, same `notifyFailure = false`, same behaviour when the snapshot is null or the check throws. In those cases the tilt counts as unknown (null) and the photo continues, as today.
- All state lives on the main thread. The tilt result and the JPEG both arrive through `mainExecutor`, so they can come in either order. Handle both orders.
- Every new path checks `isCurrent()` like the existing code. A stale result must never act on a newer capture.
- On tilt rejection after the JPEG has arrived, wipe the JPEG bytes (`bytes.fill(0)`) and never pass them to the analyzer. Release `stillCaptureInProgress` the same way the existing failure paths do.
- Keep the existing debug-only blocks (debug still copy, `HandShotMotion` log) where they are. They run when the JPEG arrives, before the tilt decision is applied.
- Keep the `HandPalmAngle event=pre_shutter_check ... ms=...` log. Add ` parallel=true` to it.
- Do not run Gradle or adb. Do not read `docs/WORK_LOG.md`. Dated English comments (2026-11-30). No reformatting.

## Suggested structure (you may adapt it, keeping the rules)
- Per request, local to `takeVerifiedPicture()`: `var tiltDone = false`, `var tiltRejected = false`, `var pendingJpeg: (() -> Unit)? = null`.
- `shoot()` gets the JPEG. After the existing current-ness check, logs and debug blocks, put the remaining existing handling (from `captureObtained = true` through `worker.execute { analyzer.analyzeCapturedJpeg(...) }` and its catch) into a local `fun proceed()`. Then:
  - if `tiltDone && tiltRejected`: wipe the bytes, `stillCaptureInProgress.set(false)`, `finishCapture(PALM_TILTED.message, notifyFailure = false)`;
  - else if `tiltDone`: `proceed()`;
  - else `pendingJpeg = { same two-way decision }`.
- The tilt worker posts to `mainExecutor`. If `!isCurrent()`, return. Otherwise log, set `tiltDone` and `tiltRejected`, and if `pendingJpeg != null`, run it once and clear it. If the JPEG has not arrived yet and the tilt is rejected, do not call `finishCapture` yet: wait for the JPEG, then wipe it and finish. Also handle the case where the camera fails (bytes == null), which today calls `finishCapture("ถ่ายภาพไม่สำเร็จ...")`. That path stays as is; a later tilt result must not act after it (`isCurrent()` covers this because `finishCapture` bumps `focusGeneration`).
- When `preShot == null`: set `tiltDone = true`, `tiltRejected = false`, then `shoot()`.
- Call `shoot()` right after the worker job is submitted. If submitting the worker job throws, treat it as tilt unknown, as today: recycle the snapshot, set `tiltDone = true`, then `shoot()`.

## Done when
- The code compiles. Claude builds and tests it.
- The final message explains both arrival orders and lists every changed block.

## Fix 1 (review finding, 2026-11-30)
In the tilt submit block, `shoot()` is inside the same `try` as `worker.execute { ... }`. If `shoot()` threw, the `catch` would recycle `preShot` while the worker may still read it, and it would call `shoot()` a second time. Restructure it this way:
- the `try` wraps only `worker.execute { ... }`;
- the `catch` recycles `preShot`, logs, and sets `tiltDone = true; tiltRejected = false`; it must not call `shoot()`;
- after the try/catch, call `shoot()` exactly once.
Change nothing else.
