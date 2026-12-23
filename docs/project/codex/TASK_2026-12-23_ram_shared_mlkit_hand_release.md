# TASK 2026-12-23: Stop the ML Kit memory growth and release hand models outside hand mode

## Problem (measured on the Tecno, 2026-12-18)

- A new ML Kit face client per screen followed by `close()` keeps about 9 MB of native memory each time (8 rounds: 8 -> 81 MB). One reused client stays flat at 17 MB. ML Kit does not free its model on `close()`.
- `CameraScreen` owns `HandDetectionCore` for its whole life, so the hand models (about 200 MB) stay loaded in face mode.

## Change (minimal, keep everything else identical, no new strings, no log changes)

### 1. New file `camera/SharedFaceDetectors.kt`
`internal object SharedFaceDetectors` with three `val`s, each `by lazy { FaceDetection.getClient(...) }`:
- `live`: exactly the options now in `FaceAnalyzer.kt` (FAST, LANDMARK_MODE_NONE, CLASSIFICATION_MODE_NONE, enableTracking, minFaceSize 0.1f).
- `photo`: exactly the options now in `FaceCaptureProcessor.prepare` (ACCURATE, LANDMARK_MODE_ALL, CLASSIFICATION_MODE_ALL, minFaceSize 0.1f). `HandFaceInPhotoGuard` uses the same options.
- `eyeContours`: exactly the options now in `FaceEyeContourTrial` (ACCURATE, CONTOUR_MODE_ALL, minFaceSize 0.1f).
KDoc, dated 2026-12-23: ML Kit keeps about 9 MB of native memory per client even after close(), so there is one client per option set for the life of the process, and callers must never close them.

### 2. `FaceAnalyzer.kt`
- `private val detector = SharedFaceDetectors.live`.
- `releaseResources()`: remove only `detector.close()`; still close `handGuard`, then `meshPreview` in a finally, on `callbackExecutor`.
- Remove unused imports.

### 3. `FaceCaptureProcessor.kt`
- `prepare()`: use `SharedFaceDetectors.photo` inside the same `trace.timed("mlkit.client_create")`; keep the `detector` field and the null check.
- `close()`: do not close the detector, only set it to null; keep the closing order and the finally nesting of everything else.
- Remove imports only if unused.

### 4. `FaceEyeContourTrial.kt`
- Use `SharedFaceDetectors.eyeContours`; `close()` only sets the field to null.

### 5. `HandFaceInPhotoGuard.kt`
- `prepare()`: `detector = SharedFaceDetectors.photo`; `close()` keeps its flags and sets the field to null without closing the client.

### 6. `CameraScreen.kt`
- Remove the screen-level `handCore` and its `DisposableEffect`.
- In the same place put: when `scanMode == ScanMode.HAND`, `remember(appContext) { HandDetectionCore(appContext) }` with a `DisposableEffect(core) { onDispose { core.close() } }`; otherwise null. `scanMode` must therefore be declared above it.
- It must stay OUTSIDE `key(scanMode, lensFacing, cameraSettings)`, so switching lens, changing settings, or going back to the instructions in hand mode keeps the loaded models. Only leaving hand mode or the screen closes them.
- The hand branch passes the non-null core to `HandCameraPreview` (`checkNotNull(handCore)`).
- Comment, dated 2026-12-23: hand models are only kept in hand mode (about 200 MB).

## Rules
- Edit files now in this turn. Touch only the six files above. Do not edit docs, tests or Gradle files. Do not run Gradle. Do not touch or retype any Thai text.
