# TASK 2026-11-30: keep hand camera photos in TEST BUILDS ONLY (user approved)

Goal: collect real hand photos, both rejected and saved, so the user can label them sharp or blurry. A new palm-sharpness check will later be tuned on that data. Today the hand screen keeps no rejected photo. In Release builds nothing may change.

**Hard rules**
- Change only `HandCameraPreview.kt` and add one new file, `HandDebugPhotos.kt`.
- Every new behaviour runs only when `com.example.facehandscanner.BuildConfig.DEBUG` is true. Release: no copy, no file, no extra work.
- Do not change any rule, threshold, message, decision, timing or UI.
- Never throw from the new code. Any failure is logged with `Log.w` and ignored.
- Do not run Gradle or adb. Do not read `docs/WORK_LOG.md`.
- Add a short English comment dated `2026-11-30` at each change. Do not reformat other code.

## 1. New file `app/src/main/java/com/example/facehandscanner/camera/HandDebugPhotos.kt`
Model it on the existing `FaceDebugRejectedPhotos.kt` (read it), with these differences:
- `internal object HandDebugPhotos` with `const val DIR_REJECTED = "hand_rejected"`, `const val DIR_SAVED = "hand_debug_saved"`, `const val MAX_FILES = 60`.
- `fun keep(context: Context, jpeg: ByteArray, rotation: Int, lens: String, message: String?, dirName: String)`:
  - Return at once if `!BuildConfig.DEBUG`.
  - Skip with a `Log.w` if the bytes are not a JPEG (FF D8).
  - File names: `yyyyMMdd_HHmmss_SSS_<lens>_rot<rotation>.jpg`, plus a `.txt` with the same base name holding `message`. `lens` is `front` or `back`.
  - Keep only the newest `MAX_FILES` jpgs per directory, and delete the matching txt.
  - Log `Log.i("HandCapture", "event=debug_hand_photo_kept dir=<dirName> file=<name>")`.
  - Catch every `Exception` and `Log.w`.

## 2. `HandCameraPreview.kt`
- Add a state holder next to the other capture state: `var debugStill: Triple<ByteArray, Int, String>? = null` (jpeg copy, rotation, lens). Declare it where `finishCapture` and the `shoot()` callback can both read and write it. Access it on the main thread only. It is read and written inside `mainExecutor.execute` blocks and in `finishCapture`.
- In `shoot()`, inside the `cam2.takePhoto` callback, after the `!isCurrent()` early return and after `val rotation = cam2.photoRotation`, but **before** `worker.execute { analyzer.analyzeCapturedJpeg(bytes, ...) }`, do this when `BuildConfig.DEBUG`: set `debugStill = Triple(bytes.copyOf(), rotation, if (lensFacing == LensFacing.FRONT) "front" else "back")`. The analyzer wipes `bytes`, so the copy must be taken first.
- Add a private local helper `fun keepDebugStill(dirName: String, message: String)`. It takes `debugStill`, sets it to null, and returns if it was null. Otherwise it writes off the main thread: `runCatching { worker.execute { HandDebugPhotos.keep(context.applicationContext, jpeg, rotation, lens, message, dirName) } }`, and on failure only `Log.w`. After handing over, the copy is no longer referenced here.
- In `finishCapture(...)`, as the first statement, call `if (BuildConfig.DEBUG) keepDebugStill(HandDebugPhotos.DIR_REJECTED, message)`. This keeps every photo that ends without being saved. It does nothing when no still was taken, because `debugStill` is then null.
- In the success branch, where the log "บันทึกภาพคู่สำเร็จ" is written and just **before** its `finishCapture(message = "บันทึกภาพมือและฝ่ามือเรียบร้อยแล้ว", ...)`, call `if (BuildConfig.DEBUG) keepDebugStill(HandDebugPhotos.DIR_SAVED, "saved side=${completedImage.side}")`. The success photo then goes to `hand_debug_saved`, not `hand_rejected`.
- In `onDispose`, set `debugStill = null`.
- If `finishCapture` is declared before the place where `debugStill` and `keepDebugStill` can be declared, move only the new declarations earlier. Do not move existing code.

## Done when
- The code compiles. Claude builds and tests it.
- The final message lists the changed and new files with a one-line summary each. It confirms that each new path is DEBUG-only and lists every call site of `keepDebugStill`.
