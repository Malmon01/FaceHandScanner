# TASK 2026-12-14: MediaPipe tasks-vision 0.10.21 → 0.10.26.1 (16 KB pages)

Approved by the user on 2026-12-14 ("อนุมัติเปลี่ยน"). Evidence: [CODE_AUDIT_2026-12-14.md](../CODE_AUDIT_2026-12-14.md).

## Step 1 (Codex): replay test, written before the version change
New `app/src/androidTestDebug/java/com/example/facehandscanner/camera/HandStillReplayDeviceTest.kt`:
- **Start:** at test start, bring the app to the foreground so Tecno does not freeze the process:
  `InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("am start -W -n ${context.packageName}/androidx.activity.ComponentActivity").close()`.
  Copy this from `HandFaceInCropReplayDeviceTest`.
- **Input:** every `*.jpg` in `filesDir/hand_rejected` and `filesDir/hand_debug_saved`, sorted by name. Rotation comes from the `_rot<deg>` part of the file name.
- **Pixel path:** the same as `HandFrameAnalyzer.analyzeCapturedJpeg`:
  1. decode;
  2. rotate by the rotation (`Matrix.postRotate`);
  3. ensure ARGB_8888;
  4. call `analyzer.verifyForCapture(input)`.
  Use one `HandDetectionCore` + `HandFrameAnalyzer` on `core.worker`, as in `HandEdgeQualityReplayDeviceTest.fullPipelineOnArchivedOriginal`.
- **Output, one JSON line per file:**
  - `file`, `dir`, `status`, `checkStage`, `qualityDetail`, `sides`
  - `points`: `frame.handPoints`, each point `[x, y]` rounded to 0.1
  - `ms` for the check
  - Written to `cacheDir/hand_still_replay/<label>.jsonl`, where `label` is the instrumentation argument `replayLabel` (default `run`). Also log each line with tag `HandStillReplay`.
- **Cleanup:** recycle bitmaps. An exception on one file is written as `status="EXCEPTION"` with the message, and the run goes on.
- **Assertions:**
  - at least 1 file processed;
  - the number of output lines equals the number of input files.
- **Time limit:** at most 20 minutes in total. Use `Future.get` per file with a 60 s timeout.

## Step 2 (Claude): run the replay on 0.10.21, save the result

## Step 3 (Claude): version change
- In `app/build.gradle.kts`, change `com.google.mediapipe:tasks-vision:0.10.21` to `0.10.26.1`. Nothing else.
- Check every `.so` in the debug and release APKs with `build/16kb-20261214/elfalign.py`.

## Step 4 (Claude): checks
- Unit tests, release compile, debug and release builds.
- Run `HandNativeStartupDeviceTest`.
- Run the replay on 0.10.26.1 and compare with step 2:
  - same status on every file;
  - landmark shift (median and max, in pixels);
  - timing.
- Any status change is reported file by file before going further.

## Rollback
`rollback/before-mediapipe-16kb-20261214/` (build.gradle.kts). Revert the version line.
