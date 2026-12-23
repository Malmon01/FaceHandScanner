# TASK 2026-12-23: Load the segmenters by asset path; LOW devices release photo models

## Problem (measured on the Tecno, `build/ram-20261223/photo_model_leak3.txt`)

- `ImageSegmenter` built with `setModelAssetBuffer` keeps a copy of the model after `close()`: +15.6 MB per create/close for SelfieMulticlass, +0.75 MB for the hair segmenter. With `setModelAssetPath` nothing is left and a loaded SelfieMulticlass uses about 47 MB less.
- Every device keeps the MediaPipe face, hand and both segmenter models loaded together during a face photo (peak PSS 709 MB). That is too much for a 2 GB phone.

## Change (minimal; no new Thai text; HIGH and MID behave as today except part 1)

### Part 1, all devices: `FaceSegmentation.kt`, `FaceHairSegmentation.kt`
- Keep `ModelAssets.map` and the checksum check exactly as they are.
- Build the options with `BaseOptions.builder().setModelAssetPath(ASSET)` instead of `setModelAssetBuffer(bytes)`.
- Comment, dated 2026-12-23: a model buffer is kept after close() (+15.6 MB per cycle).

### Part 2, LOW devices only
1. `core/DeviceTier.kt`, `DeviceTierPolicy`: `fun releasePhotoModels(tier: DeviceTier) = tier == DeviceTier.LOW` with a one-line KDoc.
2. Add `@Synchronized fun release()` to `FaceSegmentation`, `FaceHairSegmentation` and `FaceMeshShadow`: close the native task inside `synchronized(MediaPipeLifecycle.lock)` and set the field to null, WITHOUT setting `closed`, so the existing lazy load recreates it. `close()` keeps its behaviour (it may call `release()`).
3. `FaceHandGuard`: `fun release() { detector?.close(); detector = null }`, without setting `closed`; `scan()` already loads again when `detector` is null.
4. `FaceAccessoryClassifier`:
   - `fun releaseSegmenters()`, `@Synchronized`: calls `release()` on `segmentation` and `hairStudy`, each inside `runCatching`.
   - Do not call it from inside the classifier.
5. `FaceCaptureProcessor.verifyAndCommit`, around the existing `classifier.check(...)` call:
   - `val releaseModels = DeviceTierPolicy.releasePhotoModels(DeviceProfiles.current(context).tier)`.
   - Immediately before `trace.timed("accessory_check_inclusive")`: if `releaseModels`, call `faceMeshShadow?.release()` and `faceHandGuard?.release()`, each in `runCatching`. At this point `mesh` and the hand scan are already plain values. If `handScanFuture` is non-null, first `runCatching { it.get() }`, so the hand model is never closed while it runs.
   - Wrap the `classifier.check` call in try/finally; in finally, if `releaseModels`, call `classifier.releaseSegmenters()`.
   - `Log.i("FaceCaptureFlow", "event=photo_models_released group=mesh_hand")` and the same with `group=segmenters`.
   - Nothing else in this function changes.
6. `CameraPreview.kt`, the photo model preload (about line 607): on LOW call only `photoProcessor.prepareForFirstPhoto(context)` and skip `accessoryClassifier.prepareSegmenters()`. Otherwise unchanged.
7. `DeviceTierPolicyTest.kt`: one test that only LOW releases photo models.

## Rules
- Edit files now in this turn. Touch only: FaceSegmentation.kt, FaceHairSegmentation.kt, FaceMeshShadow.kt, FaceHandGuard.kt, FaceAccessoryClassifier.kt, FaceCaptureProcessor.kt, CameraPreview.kt, DeviceTier.kt, DeviceTierPolicyTest.kt. No docs, no Gradle files. Do not run Gradle. Do not retype any Thai text.
