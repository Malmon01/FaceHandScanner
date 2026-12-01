# TASK 2026-11-30: palm tilt study log with phone-gravity ground truth (TEST BUILDS ONLY, user approved)

Goal: measure how well palm tilt estimators match the real angle. The user lays a palm flat on a table and tilts the phone above it. Since the palm is horizontal, the real tilt equals the angle between the camera's viewing axis and straight down, which the phone's gravity sensor gives. Log only. Release and debug behaviour must not change.

**Hard rules**
- Change only `HandFrameAnalyzer.kt` and `HandCameraPreview.kt`, and add one new file, `app/src/main/java/com/example/facehandscanner/camera/DebugGravity.kt`.
- Every new line runs only when `com.example.facehandscanner.BuildConfig.DEBUG` is true. Wrap everything new in `runCatching`, so it never throws. Do not change any decision, rule, threshold, message, timing, UI or existing log.
- Do not run Gradle or adb. Do not read `docs/WORK_LOG.md`. Dated English comments (2026-11-30). No reformatting.

## 1. `DebugGravity.kt`
`internal object DebugGravity` with `@Volatile var x = Float.NaN`, `y`, `z`, `@Volatile var atMs = 0L`, and `@Volatile var lensFacing = -1`.
- Add `fun listener(): SensorEventListener`. It stores `values[0..2]` and `SystemClock.elapsedRealtime()`.
- Add `fun trueTiltDegrees(): Float?`. It returns null if any value is NaN, |g| < 1, or the sample is older than 500 ms. Let `g` be the normalized vector.
  - Back camera (`lensFacing == LensFacing.BACK`): `acos(clamp(g.z, -1, 1))` in degrees.
  - Front camera: `acos(clamp(-g.z, -1, 1))`.
  - Otherwise null.
  Android's gravity vector reads +9.8 on z when the phone lies face up, and the back camera then looks straight down, so the back-camera tilt is 0.

## 2. `HandCameraPreview.kt`
When DEBUG, register `DebugGravity.listener()` with `SensorManager` (`TYPE_GRAVITY`, or `TYPE_ACCELEROMETER` if gravity is missing, `SENSOR_DELAY_GAME`) when the hand camera screen starts. Set `DebugGravity.lensFacing = lensFacing` whenever the lens changes. Unregister in `onDispose`. Keep a reference so the same listener is unregistered.

## 3. `HandFrameAnalyzer.kt`
In both places that build `palmTiltDegrees` from `worldLandmarks` (the live preview path in `analyzePreviewSnap`, which uses `inputWidth`/`inputHeight`, and the capture/verify path, which uses `bitmap.width`/`bitmap.height`), add one log line per detected hand when DEBUG:
`Log.i("HandTiltStudy", "mode=<live|verify> hand=<i> trueTilt=<deg|na> gx=.. gy=.. gz=.. current=<deg|na> ratioTilt=<deg|na> imageZTilt=<deg|na> w2=.. l2=.. w3=.. l3=..")`, with 2 decimals and `Locale.US`, where:
- `current` = the existing `HandPalmAngleRules.fromNormalCosine(worldLandmarks … HandFacingRules.measure(...))` value. Compute it the same way, without changing the existing value.
- 2D sizes from image landmarks in pixels (x*width, y*height): `w2 = |p5 - p17|`, `l2 = |p0 - p9|`.
- 3D sizes from world landmarks (x, y, z in meters): `w3 = |W5 - W17|`, `l3 = |W0 - W9|`.
- `ratioTilt`: `r = (w2/l2) / (w3/l3)`, `c = min(r, 1/r)` clamped to (0, 1], `ratioTilt = degrees(acos(c))`; `na` if any size is 0 or not finite.
- `imageZTilt`: `HandPalmPlane.normalZ` over points 0, 5, 9, 13, 17 built from image landmarks as `(x*width, y*height, z*width)`, then `HandPalmAngleRules.fromNormalCosine(...)`.
- `trueTilt` and `gx/gy/gz` come from `DebugGravity` (raw m/s², or `na`).

## Done when
- The code compiles. Claude builds it.
- The final message lists every inserted block and confirms each is DEBUG-only.
