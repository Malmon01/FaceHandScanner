# TASK 2026-11-30: log hand motion just before each hand photo (TEST BUILDS ONLY, user approved)

Goal: learn whether hand movement in the last live frames before the shutter predicts a blurry palm photo, and how long after the last checked frame the photo is really exposed. Log only. Nothing may change in Release, and no behaviour may change in debug.

**Hard rules**
- Change only `app/src/main/java/com/example/facehandscanner/camera/HandCameraPreview.kt`.
- Every new line runs only when `com.example.facehandscanner.BuildConfig.DEBUG` is true. No rule, threshold, timing, message or UI change.
- New code must never throw. Wrap it in `runCatching`. Main-thread state only.
- Do not run Gradle or adb. Do not read `docs/WORK_LOG.md`. Dated English comments (2026-11-30). No reformatting.

## 1. Sensor time of each live frame
- Add `var debugLastSnapSensorNs = 0L` near the other live snapshot state.
- Find where the preview bitmap for live analysis is taken from the TextureView (the place that sets `requestedAt` before `analyzer.analyzePreviewSnap(...)`). There, on the main thread when DEBUG, set `debugLastSnapSensorNs = textureView.surfaceTexture?.timestamp ?: 0L`. This is the camera-clock time of the frame shown. If the snapshot is taken off the main thread, read the timestamp at the point where the snapshot is requested on the main thread.

## 2. Ring buffer of recent live hand frames
- Add a private data class (local or file-level, debug use only): `DebugHandSample(val analysisAtMs: Long, val sensorNs: Long, val points: List<Pair<Float,Float>>, val palmWidthPx: Float, val imageW: Int, val imageH: Int)`.
- Add `val debugHandSamples = ArrayDeque<DebugHandSample>()`, keeping at most 6 entries.
- Right before the existing line `val steady = captureMotion.update(result, receivedAt)`, when DEBUG and `result.handCount == 1` and its single point list has 21 points, append a sample:
  - `analysisAtMs = result.analysisStartedAtMs`;
  - `sensorNs = debugLastSnapSensorNs`;
  - `points` = landmarks 0, 5, 9, 13, 17 as pixel `(x, y)`;
  - `palmWidthPx = |p5 - p17|`;
  - image width and height from `result`.
- Clear the buffer in `finishCapture` (first lines, DEBUG only) and in `onDispose`.

## 3. One log line per photo
In `shoot()`, inside the `cam2.takePhoto` callback, right after the existing log `"กล้องส่งภาพแล้ว request=..."` (bytes != null and current), when DEBUG, log exactly one line with tag `HandShotMotion`:
`event=shot_motion request=<generation> stillSensorNs=<ts> lens=<front|back> samples=<k>` followed by, for each of the last up to 3 samples (oldest first), these fields:
- `f<i>AgeMs` = (ts - sample.sensorNs) / 1e6, or `na` if sensorNs == 0. This is how long before the still exposure the frame was shown.
- for i >= 1, compared with the previous sample:
  - `f<i>DtMs` = analysisAtMs difference;
  - `f<i>MaxMovePalm` = max over the 5 points of the pixel distance moved, divided by the average palmWidthPx of the two samples;
  - `f<i>SpeedPalmPer100ms` = f<i>MaxMovePalm / max(f<i>DtMs, 1) * 100;
  - `f<i>WidthChange` = |palmWidth difference| / average palmWidth.
Use `Locale.US`, 4 decimals. Then clear the buffer.

## Done when
- The code compiles. Claude builds it.
- The final message lists every inserted block, with its location, and confirms each is DEBUG-only.
