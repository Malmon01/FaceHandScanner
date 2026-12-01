# Latest hand-capture evidence (Debug only)

Update 2026-11-03: image collection is now OFF by default. Build Debug with
`-PhandCaptureDiagnostics=true` only for a paired evidence run. Ordinary Debug and
Release builds do not construct the collector; normal decision/timing logs remain.
Existing evidence is retained, and can be stale: check its session/request before use.
Live results and measured PNG overhead are documented in HAND_STABILITY_2026-11-03.md.

Diagnostic comparison never overrides production acceptance. The user-selected trial angle is 17 degrees; one open palm,
side, pose, image quality, four-region search, rotated check and encoded-file checks remain.
No Build, tests, ADB or installation was run by the assistant.

## One capture, one bounded evidence set

On a debuggable build, fixed files are replaced in:
`files/hand_capture_diagnostic/latest/` inside the app's private data directory.
Release does not construct the collector. No Bitmap is retained by the collector.
The pending preview slot is also fixed and replaced; it is not an image history.

* `request.json`: request/session ID, initial preview pairing, actual shutter pairing,
  original decision and final storage outcome (when reached).
* `preview_input.png`, `preview.json`: exact detector pixels used to start AF.
* `shutter_preview_input.png`, `shutter_preview.json`: fresh post-AF sample authorizing shutter.
  A missing pair is reported as missing, never paired with a different sample.
* `latest_original.jpg`: original camera JPEG bytes before decode/rotation (when CameraX returns JPEG).
* `still_original.png`: original upright pixels used for quality/cropping.
* `still_input.png`, `still.json`: resized original-photo detector pixels, raw categories/scores,
  normalized/world landmarks, facing, estimated tilt, decision and quality evidence.
* `encoded_hand_input.png`: exact resized input used for the encoded-hand reference check.
* `encoded_hand.jpg`, `encoded_palm.jpg`, their JSON results: pending JPEG files before
  production validation. Failed production files are still deleted from capture directories;
  these Debug-only copies remain in the single latest diagnostic slot.
* `same_original.json` / `same_encoded_hand.json`: on failure only, observational IMAGE-mode
  comparisons on the SAME source pixels at effective long edges 256 and 960, reusing an
  already-tested reference size and skipping duplicate effective dimensions. Corresponding
  fixed PNG files contain actual model inputs. No alternate result authorizes saving.

## Retrieve once after a failure

Use Android Studio Device Explorer for the connected Debug app:
`/data/data/com.example.facehandscanner/files/hand_capture_diagnostic/`.
Save the whole `latest` folder to the computer BEFORE retrying another capture.
This requires no new app page/button. The folder contains hand images; share only for debugging.

Logcat filter:
`package:com.example.facehandscanner & (tag:HandCaptureDiag | tag:HandImageQuality | tag:HandSavedCheck | tag:HandCapture | tag:HandPalmAngle)`

Diagnostic PNG writing and extra failed-image inference add Debug overhead. Do not use this
run as a speed comparison. Model initialization time remains separate in existing logs.

## How to identify the cause

1. Check request/session/sample IDs and pairing flags before comparing images.
2. Compare shutter preview with original: crop, rotation and app mirror metadata are explicit.
3. Compare native raw tilt/side/facing with same-image size comparisons. IMAGE-vs-VIDEO mode
   remains a separate factor; a size comparison does not isolate running mode.
4. Read `checkStage` and `qualityDetail`. Low edge contrast/insufficient measurements are not
   automatically proof of motion blur. Do not lower thresholds based on the screen recording.
5. If the original passes but storage rejects, inspect encoded-hand/palm results; do not blame
   the live gate. The failure dialog now names original photo vs JPEG and measured angle or
   clear-edge count when available.

Open work: run the user's build/tests, collect one paired failure on Xiaomi, analyze those
pixels and measurements, then correct the identified estimator/preprocessing defect and
compare the same image again. No device success or biometric-match accuracy is claimed yet.

## Files changed in this evidence round

* app/src/main/java/com/example/facehandscanner/core/HandDetectionCore.kt
* app/src/main/java/com/example/facehandscanner/camera/HandCaptureDiagnostics.kt
* app/src/main/java/com/example/facehandscanner/camera/HandFrameAnalyzer.kt
* app/src/main/java/com/example/facehandscanner/camera/HandImageQualityRules.kt
* app/src/main/java/com/example/facehandscanner/camera/HandCaptureFailureExplanation.kt (new)
* app/src/main/java/com/example/facehandscanner/camera/HandSavedImageTester.kt
* app/src/main/java/com/example/facehandscanner/camera/HandCameraPreview.kt
* app/src/main/java/storage/HandImageStore.kt
* app/src/test/java/com/example/facehandscanner/camera/HandCaptureFailureExplanationTest.kt (new, not run)
* HAND_CAPTURE_DIAGNOSTICS.md (new)

Rollback: restore existing files from
`rollback/before-hand-capture-evidence-2026-10-28T15-12-05Z/` and remove the new files
marked `NEW_FILE_REMOVE_TO_ROLL_BACK` in its manifest. Do not restore an older whole project.

## Current policy after user clarification

Strict finger/pose rules are restored. Image separation v3, straight fingers, open thumb,
legacy UNKNOWN/CLOSED rejection, original-image extension check and finger-edge quality
all apply again. No failed pose may authorize AF/shutter or image storage; captured original
and JPEG each pass their own complete rules. Angle stays at the user-selected 17 degrees.
The relaxed palm-only policy/helper/test were removed. The realistic test fixture remains.
The fixed white outer guide, hidden flashing landmarks and latest Debug evidence remain.

This restoration changes HandCaptureRules.kt, HandImageQualityRules.kt, HandFrameAnalyzer.kt,
HandCaptureMotionGate.kt, HandCaptureHelp.kt, HandCameraPreview.kt,
HandCaptureUsabilityTest.kt and this document. Removes HandPalmVisibilityRules.kt and
HandPalmVisibilityRulesTest.kt. No Build/tests/ADB were run.
