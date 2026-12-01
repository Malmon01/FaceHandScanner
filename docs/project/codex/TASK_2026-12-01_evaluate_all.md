# TASK 2026-12-01: "evaluate all" checker, step 2 of the data-first plan (user approved)

Goal: for every stored photo, measure **every** face/hand check, not just the first failing one, so all criteria can be analysed from one dataset. The final decision (outcome and message) must stay exactly the same as today. The new mode runs only in debug builds and only when a flag is set, and only the new test sets that flag.

**Hard rules**
- Change only: new `app/src/main/java/com/example/facehandscanner/camera/DebugEvaluateAll.kt`, `FaceCaptureProcessor.kt`, `HandImageQualityRules.kt`, and new test `app/src/androidTestDebug/java/com/example/facehandscanner/camera/EvaluateAllDeviceTest.kt`.
- When the flag is off (always in the app, always in Release), behaviour is byte-for-byte the same code path as today. Guard every new branch with `com.example.facehandscanner.BuildConfig.DEBUG && DebugEvaluateAll.enabled`.
- With the flag on, the thrown rejection or returned status must equal what the flag-off run produces: the first failing rule in today's order, with the same message or status and detail.
- Do not run Gradle or adb. Do not read `docs/WORK_LOG.md`. English comments dated 2026-12-01. No reformatting.

## 1. `DebugEvaluateAll.kt`
`internal object DebugEvaluateAll { @Volatile var enabled = false }` with a KDoc: test builds only, set only by `EvaluateAllDeviceTest`.

## 2. `FaceCaptureProcessor.verifyAndCommit`
- Add a local `val softFailures = mutableListOf<Pair<String, String>>()` (rule, message) and `val evaluateAll = BuildConfig.DEBUG && DebugEvaluateAll.enabled`.
- In `requireQuality(pass, rule, message)`: keep the existing log and trace lines. If `!pass`:
  - flag off: throw as today;
  - flag on and rule is a **hard-stop** rule (`decode_bounds`, `one_face`, `eye_geometry`, since later code cannot run without them): throw `FacePhotoRejected(firstSoft?.second ?: message)`, so the first failure in order wins;
  - flag on otherwise: append (rule, message), log `Log.i("FaceCaptureFlow", "event=evaluate_all_soft_fail rule=$rule")`, and return (continue).
- Wrap the `FaceHandJpegGate.verifyThenSave(permit, {...}, { Unit })` call: with the flag on, catch `FacePhotoRejected` from it, record ("hand_jpeg", message) as a soft failure, and continue. Flag off: unchanged.
- Right before the final `return if (FaceOccShadow.ENABLED) ... else saveVerifiedPhoto()`: with the flag on and `softFailures` not empty, log `event=evaluate_all failures=<rules joined by |>` and throw `FacePhotoRejected(softFailures.first().second)`.
- With the flag on, if any exception other than `FacePhotoRejected` happens after at least one soft failure was recorded, log it with `Log.w` and throw `FacePhotoRejected(softFailures.first().second)` instead. Implement this with a try/catch around the body inside the existing try, active only with the flag on. Keep the existing `finally` untouched.

## 3. `HandImageQualityRules.assessInternal`
There are two early returns: palm lighting (`palm_light_v3`) and palm detail (`รายละเอียดฝ่ามือไม่พอ ...`, and "วัดรายละเอียดฝ่ามือไม่ได้").
- With the flag on, do not return at those points. Remember the first (status, detail), log `Log.i("HandImageQuality", "event=evaluate_all_soft_fail stage=<light|palm_detail> status=<status> detail=<detail>")`, and continue to the finger-edge stage. If a later step cannot run (for example, palm detail measurement returned null), it is fine to continue anyway, because the edge stage does not depend on it.
- At the end of the edge stage, with the flag on and a remembered (status, detail): log the edge result line as today, then `return finish(firstStatus, firstDetail)` so the returned status and the `onEvidence` detail equal the flag-off result. Flag off: unchanged.

## 4. `EvaluateAllDeviceTest.kt` (androidTestDebug)
One test that sets `DebugEvaluateAll.enabled = true` in a try/finally, and resets it to false at the end.
- **Face:** inputs `filesDir/face_rejected/*.jpg`, `filesDir/face_debug_saved/*.jpg` (rotation from `_rot<deg>` in the name) and `filesDir/head_cover_cases/*.jpg|*.png` (rotation 0).
  - Build `FaceCapturedJpeg` like `FaceHeadCoverReplayDeviceTest` does (read it), passing the parsed rotation, and the full image as the region. For rotated photos, use the upright size for the region: width and height swap for 90/270.
  - Check the `FaceCapturedJpeg` constructor and `verifyAndCommit` to get the width, height and region semantics right.
  - Use one `FaceCaptureProcessor` and one `FaceAccessoryClassifier` like that test. Collect ALL trace lines (`FacePoseCaptureTrace.create(true, id) { lines += it }`, no filter), delete any saved capture, and record outcome and message.
- **Hand:** inputs `filesDir/hand_rejected/*.jpg` and `filesDir/hand_debug_saved/*.jpg`. Decode, rotate and run `verifyForCapture` exactly like `PalmSharpnessStudyDeviceTest` (read it; reuse its approach with `HandDetectionCore` and `core.worker`). Then, if the frame has 21 points, also call `HandImageQualityRules.assess(bitmap, frame, debugDirectory = null, onEvidence = { s, d -> ... })` on `core.worker`, so quality is evaluated even when an earlier hand check failed. Record status, checkStage, qualityDetail and the extra assess status/detail.
- **For every photo (face and hand):** note the wall time before processing. Afterwards, read this process's logcat since that time (`logcat -d -v threadtime --pid=<pid> -T <sec>.<ms>`, bounded and with a timeout like `DebugCaptureRecorder.writeSidecars`; you may call a shared helper). Store the lines in the record.
- Output JSON Lines files: `filesDir/eval_face.jsonl` and `filesDir/eval_hand.jsonl`, one JSON object per photo with: file, folder, rotation, width, height, outcome or status fields above, message, durationMs, `trace` (face only), `log` (array of logcat lines), and `error` if any. A failing photo writes an error record and the test continues. Assert only that the record counts equal the input counts.
- The app activity must be in front while the test runs. Claude starts it, so no code is needed for that.

## Done when
- Everything compiles. Claude runs the unit tests, the Release compile, the 49-photo replay (it must match today exactly with the flag off) and this new test.
- The final message lists all changes and explains why flag-off behaviour is identical.

## Fix 1 (device run finding, 2026-12-01)
54 rotated face photos failed with `IllegalArgumentException: Failed requirement`. Production builds the viewport with `Camera2Rules.viewportInRaw(...)`, so the `FaceCapturedJpeg.viewport` region is in **raw (unrotated) JPEG coordinates**. The test swapped width and height for 90/270 rotations.
- In `EvaluateAllDeviceTest`, always pass `FacePixelRegion(0, 0, bounds.outWidth, bounds.outHeight)` (raw size), whatever the rotation.
- Also put the collected `trace` lines in the record when an error occurs (today error records have an empty trace).
Change nothing else.
