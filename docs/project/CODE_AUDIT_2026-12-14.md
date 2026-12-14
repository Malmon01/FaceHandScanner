# Code audit, 2026-12-14 (no code changed)

Requested by the user: find code that is unused, does not work, or errors. Evidence: `build/audit-20261214/` (lint.txt, lint-results-debug.html, unused2.txt, unused2.py) and `build/audit-20261214.txt` (compiler output).

## How it was checked
- Full recompile of main debug, main release and unit tests with `--rerun` to collect every Kotlin warning.
- Android lint on debug (main, unit tests, instrumented tests).
- Script `unused2.py`: every `fun/class/object/val/var` in `app/src/main` whose name appears in no other source or XML file.
- Every `!!` in main code read by hand (10 sites, all guarded just before).
- Each asset file checked against the code.
- Unit tests 639/639 earlier today.

## Results

### A. Real risk (should fix)
1. **MediaPipe native library is not 16 KB aligned** (lint `Aligned16KB`, `com.google.mediapipe:tasks-vision:0.10.21`, `libmediapipe_tasks_vision_jni.so` arm64-v8a).
   - On a phone with 16 KB memory pages (some newer Android 15+ devices), the hand detector library may fail to load. Google Play also asks apps targeting Android 15+ to support 16 KB pages.
   - The Tecno uses 4 KB pages, so it does not show the problem.
   - Not yet tested: a 16 KB emulator run, and whether a newer MediaPipe release is aligned and keeps the same results.

### B. Lint error that blocks `lintDebug` (no runtime effect)
2. `HandCameraPreview.kt:208` `BoxWithConstraints` whose scope is never used. It could be a plain `Box`. The app works; only the lint task fails.

### C. Code nobody calls (dead code, no runtime effect)
- Whole classes or objects:
  - `FaceAccessoryWorker` (FaceAccessoryWorker.kt)
  - `GuidanceGate`
  - `HandAutoCaptureGate`
  - `FacePreviewBoxCompare` (FaceCountRules.kt:135)
  - `HandScanTiming` (HandFrameAnalyzer.kt:116)
- Functions:
  - `HandFrameAnalyzer.requestCapture()` and `verifySavedImageExperiment()`
  - `HandImageStore.saveVerifiedImage()` and `saveVerifiedPair()` (old save paths; the app uses `saveVerifiedCrops`)
- Unused fields:
  - `HandFrameAnalyzer` `nextSampleAtMs`, `previousSampleAtMs`, `skippedLiveFrames`, `lastSampleLogAtMs`, `lastTimingLogAt`, `lastFacingLogAt`
  - `DebugHandSample.imageW/imageH`
  - `FaceAnalyzer.meshFaceBox`
  - `FaceSegmentation.BACKGROUND`
  - `FaceHatParsingRules.centroidY`
- Kept on purpose but now only used by tests:
  - `FaceHairCoverRules` (the comment says "diagnostics only", but nothing calls it any more)
  - `FaceLookAtLensGate`, `HandSnapCaptureGate`
  - `FaceAttentionCue.phaseChanged`, `FaceGuideGeometry.eyeBandY`
  - `FaceHatParsingRules.confirmsHeadCover/hatLayout`
  - `CameraIssue.fromState/captureText`, `DeviceTier.faceParserThreads`
- Template leftovers: `ui/theme/Color.kt` Purple/Pink colours; `res/values/colors.xml` purple/teal/black/white (lint `UnusedResources`).

### D. Warnings with no effect on results
- `Condition is always 'true'` (3): `Camera2FaceCamera.kt:566,569` (`ev != null`), `FaceCaptureProcessor.kt:341` (debug log text). Redundant checks only.
- Deprecated `quadraticBezierTo` (5, overlay drawing). Still works; the new name is `quadraticTo`.
- Style hints: `UseKtx` (10), `AutoboxingStateCreation` (6), `UseTomlInstead` (3), redundant manifest label.
- Library update notices (MediaPipe, ONNX Runtime, Compose BOM, AGP). Not to be updated blindly: each model library change needs the replay tests again.
- Fixed portrait orientation: lint notes Android 16 may ignore it on large screens (tablets, foldables). Phones are not affected.

### Not found
- No compile errors, no failing unit tests, no TODO/FIXME left in main code.
- No unguarded `!!`.
- Every model asset is used. The licence and notice files are kept for the licences.

## Follow-up: 16 KB check (same day)
- Script `build/16kb-20261214/elfalign.py` reads the ELF LOAD alignment of every `.so` in the Release APK.
  - 4 of 5 libraries are 16 KB aligned: androidx graphics, ML Kit face, and the 2 ONNX Runtime libraries.
  - **Only `libmediapipe_tasks_vision_jni.so` has 4 KB alignment.**
  - In the 0.10.21 AAR this holds for every ABI it ships: arm64-v8a, armeabi-v7a and x86. It has no x86_64.
  - Zip offsets are fine (stored, 16 KB aligned).
- What this means, from Android's docs ([page sizes](https://developer.android.com/guide/practices/page-sizes), [Android 16 behaviour changes](https://developer.android.com/about/versions/16/behavior-changes-all)):
  - **Android 16+ on a 16 KB device:** runs the app in compatibility mode and shows the user a warning dialog.
  - **Android 15 on a 16 KB device:** has no such mode, so the library is expected to fail to load (not tested here).
  - **Android 17:** the docs say backcompat can be forced off, and then such a library aborts.
  - **Google Play:** app updates that are not 16 KB compatible cannot be released from 1 Feb 2027.
- **Fix direction:** MediaPipe v0.10.26 release notes say its Android packages on Google Maven support 16 KB pages ([release](https://newreleases.io/project/github/google-ai-edge/mediapipe/release/v0.10.26)). They do not name tasks-vision specifically, so the AAR must be checked after download.
- **No emulator test:** there is no system image or AVD on this PC, and MediaPipe 0.10.21 ships no x86_64 library, so an x86_64 emulator could not run the hand detector natively anyway. The ELF check is the direct evidence.
- **AAR check (downloaded to `build/16kb-20261214/aar/`):**

  | tasks-vision | 16 KB aligned | ABIs |
  |---|---|---|
  | 0.10.21 (current) | no (4 KB) | arm64-v8a, armeabi-v7a, x86 |
  | 0.10.26 | yes | arm64-v8a only (would drop 32-bit phones) |
  | **0.10.26.1** | **yes** | **arm64-v8a, armeabi-v7a** |
  | 0.10.35 | no native library in the AAR | — |

  - 0.10.35 needs a separate check of where its native code now lives.
  - 1.3.0 also pulls in `litertlm-android`, a bigger change.
  - `tasks-core` 0.10.26.1 has no native library.
  - Moving to 0.10.26.1 drops only x86, which is used by emulators, not phones.
- **Proposed next step:**
  - Change `tasks-vision` from 0.10.21 to 0.10.26.1.
  - Rerun the ELF check on the APK, all unit tests and the hand device replay tests (`HandPosePairDeviceTest`, `HandSizeDeviceTest`, `HandEdgeQualityReplayDeviceTest`, `HandRejectedPairReplayDeviceTest`).
  - Compare the results before and after, then shoot on the Tecno.

## Clean-up done (same day)

Items B, C (truly dead code) and D (always-true checks, deprecated calls) are fixed. See the WORK_LOG entry "Code clean-up from the audit". Lint now reports 0 errors.

Still open:
- the test-only helpers (kept on purpose);
- library update notices;
- fixed portrait orientation;
- style hints (`UseKtx`, `AutoboxingStateCreation`).
