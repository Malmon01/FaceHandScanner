# TASK 2026-12-01: debug capture recorder, step 1 of the data-first plan (TEST BUILDS ONLY, user approved)

Goal: for every face and hand photo taken with a debug build, keep the camera JPEG (this already happens) plus two sidecar files: every log line our app process wrote between the shutter and the moment the photo is kept, and a small JSON with context. Later analysis then never needs re-shooting. Release must be unchanged.

**Hard rules**
- Change only these files: new `app/src/main/java/com/example/facehandscanner/camera/DebugCaptureRecorder.kt`, plus `FaceDebugRejectedPhotos.kt`, `HandDebugPhotos.kt`, `CameraPreview.kt` and `HandCameraPreview.kt` (all in the same package).
- Every new line runs only when `com.example.facehandscanner.BuildConfig.DEBUG` is true. New code never throws: wrap it in try/catch or `runCatching` and log with `Log.w`.
- Do not change any check, rule, threshold, message, UI, timing or Release behaviour. File writing happens where it already happens (the keep functions, which already run off the main thread or are posted to a worker).
- Do not run Gradle or adb. Do not read `docs/WORK_LOG.md`. English comments dated 2026-12-01. No reformatting.

## 1. `DebugCaptureRecorder.kt`
`internal object DebugCaptureRecorder`:
- `@Volatile var startedWallMs = 0L`, `@Volatile var startedKind = ""`, `@Volatile var startedLens = ""`.
- `fun markStart(kind: String, lens: String)`: return if `!DEBUG`. Store `System.currentTimeMillis()`, kind ("face" or "hand") and lens ("front" or "back"). Log `Log.i("DebugCapture", "event=start kind=$kind lens=$lens")`.
- `fun writeSidecars(context: Context, dir: File, baseName: String, kind: String, lens: String?, rotation: Int, decision: String, message: String?)`: return if `!DEBUG`. It writes:
  1. `<baseName>.log.txt`: the output of `logcat -d -v threadtime --pid=<android.os.Process.myPid()> -T <startSeconds>.<millis>`. Use `startedWallMs - 1000` as start (or 30 s before now if `startedWallMs == 0`). Run it with `ProcessBuilder(...).redirectErrorStream(true)` and read all lines with a 5-second limit: destroy the process if it is still running. Keep at most 20,000 lines.
  2. `<baseName>.json` (use `org.json.JSONObject`), with fields:
     - `schema` = "capture_v1", `kind`, `lens`, `rotation`, `decision` ("saved" or "rejected"), `message`;
     - `startedWallMs`, `keptWallMs`;
     - `device` = `Build.MANUFACTURER + " " + Build.MODEL`, `sdk` = `Build.VERSION.SDK_INT`, `appVersion` = `BuildConfig.VERSION_NAME`, `buildType` = `BuildConfig.BUILD_TYPE`;
     - `gravity` = {x, y, z, ageMs} read from `DebugGravity` (NaN becomes null);
     - `logLines` = the number of lines written.
- `fun prune(dir: File, maxJpgs: Int)`: keep the newest `maxJpgs` `.jpg` files by name, and delete the matching `.txt`, `.log.txt` and `.json` files of the removed ones.

## 2. `FaceDebugRejectedPhotos.kt`
- `MAX_FILES` 30 → 300 (debug only class, already).
- In `keep(...)`, after the existing `.jpg` and `.txt` are written and before pruning, call `DebugCaptureRecorder.writeSidecars(context, dir, "<stamp>_rot<rotation>", "face", DebugCaptureRecorder.startedLens.ifEmpty { null }, rotation, if (dirName == DIR_SAVED) "saved" else "rejected", message)`.
- Replace the existing pruning with `DebugCaptureRecorder.prune(dir, MAX_FILES)` so sidecars are pruned too.

## 3. `HandDebugPhotos.kt`
- `MAX_FILES` 60 → 300.
- In `keep(...)`, after writing the jpg/txt, call `writeSidecars(context, dir, baseName, "hand", lens, rotation, if (dirName == DIR_SAVED) "saved" else "rejected", message)`. Replace pruning with `DebugCaptureRecorder.prune(dir, MAX_FILES)`.

## 4. `CameraPreview.kt` (face screen)
- Where the shutter event fires (`syncUi(); event("shutter"); ...`), when DEBUG, call `DebugCaptureRecorder.markStart("face", if (lensFacing == LensFacing.FRONT) "front" else "back")`.
- Register the gravity sensor for the face screen exactly as `HandCameraPreview.kt` does: look for `debugGravityRegistration` and copy that pattern. Set `DebugGravity.lensFacing`, register in the `DisposableEffect`, and unregister in `onDispose`, DEBUG only.

## 5. `HandCameraPreview.kt`
- At the start of `shoot()` (before `cam2.takePhoto`), when DEBUG, call `DebugCaptureRecorder.markStart("hand", if (lensFacing == LensFacing.FRONT) "front" else "back")`.

## Done when
- The code compiles. Claude builds and tests it.
- The final message lists every changed block and confirms that each is DEBUG-only.

## Fix 1 (review finding, 2026-12-01)
`writeSidecars` runs `logcat` synchronously (up to 5 s) inside `FaceDebugRejectedPhotos.keep` and `HandDebugPhotos.keep`. Those run on the face capture worker (before the result is shown) and on the hand analysis worker, so a debug capture would block the result and the hand analysis. Change it this way:
- In `DebugCaptureRecorder`, add a private single-thread daemon executor (thread name `debug-capture-recorder`).
- Add `fun recordAsync(context: Context, dir: File, baseName: String, kind: String, lens: String?, rotation: Int, decision: String, message: String?, maxJpgs: Int)`. It returns at once if `!DEBUG`. It captures `startedWallMs` now into a local value, then submits one task that calls `writeSidecars(...)` (passing that captured start time; add a `startWallMsOverride: Long` parameter) followed by `prune(dir, maxJpgs)`. Wrap the submit in `runCatching` and `Log.w` on failure.
- In `writeSidecars`, after `process.waitFor(...)`, join the reader for up to 2000 ms. Only use `lines` after the reader thread has finished, or after it was interrupted. Collect the lines into a local list owned by the reader, and hand it over through a thread-safe holder (for example a `java.util.concurrent.atomic.AtomicReference<List<String>>`).
- In both keep functions, replace the direct `writeSidecars(...)` + `prune(...)` calls with one `DebugCaptureRecorder.recordAsync(...)` call (same arguments plus `MAX_FILES`).
Change nothing else.
