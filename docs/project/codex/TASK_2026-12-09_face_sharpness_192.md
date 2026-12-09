# TASK 2026-12-09: captured-photo face sharpness at 192×192, minimum 90

Approved by the user on 2026-12-09. Evidence: `docs/face/FACE_SHARPNESS_LIGHT_STUDY_2026-12-08.md` and `docs/face/FACE_SHARPNESS_LIGHT_STUDY_2026-12-09_addendum.md`. On 66 labelled photos the current rule makes 10 errors; the new one makes 3.

Change only the **captured-photo** sharpness check. Leave the live preview gate exactly as it is (96×96, `MIN_LAPLACIAN_VARIANCE = 35f`, used by `FaceAnalyzer` / `CameraPreview`).

## Edits

### 1. `app/src/main/java/com/example/facehandscanner/camera/FaceImageQuality.kt`
- Keep `SIZE = 96` and `MIN_LAPLACIAN_VARIANCE = 35f`, both unchanged.
- Add `const val PHOTO_SIZE = 192`.
- Change `MIN_PHOTO_LAPLACIAN_VARIANCE` from `300f` to `90f`. Its KDoc should say:
  - This is the same Laplacian variance, but on a 192×192 sample of the face crop.
  - 2026-12-09: on 66 labelled Tecno photos (49 sharp, 17 blurry), the old 96×96 ≥ 300 rule rejected 6 sharp photos taken with a darker face in front of a bright wall, and passed 4 blurry ones. 192×192 ≥ 90 rejected 0 sharp and passed 3 mildly blurry ones (`docs/face/FACE_SHARPNESS_LIGHT_STUDY_2026-12-09_addendum.md`).
- Generalise `variance(luma: FloatArray)` to `variance(luma: FloatArray, size: Int = SIZE)`:
  - Return null unless `size >= 3` and `luma.size == size * size`.
  - Keep the same finite and range check.
  - Use `size` everywhere `SIZE` is used inside the loop.
  - Existing callers that pass no size must behave exactly as before.
- `isSharp` stays unchanged. `isSharpPhoto` keeps its body and uses the new constant.

### 2. `app/src/main/java/com/example/facehandscanner/camera/FacePixelSource.kt`
- Change `FacePixelSampling.sharpness(source, face)` to `sharpness(source: FacePixelSource, face: Rect, size: Int = FaceImageQuality.SIZE): Float?`.
- Keep the bounds check and the **minimum face size check against `FaceImageQuality.SIZE` (96)**, so the null result does not change. Do not change it to `size`.
- Keep the same 10% inset crop.
- Sample `n = size`. The bilinear code is the same, with `n` replaced.
- Return `FaceImageQuality.variance(luma, n)`.

### 3. `app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt` (around line 287)
- Measure with `FacePixelSampling.sharpness(pixels, b, FaceImageQuality.PHOTO_SIZE)`, keeping the existing `trace.timed("face.sharpness_measure")`.
- Change the `jpeg_sharpness` trace event to:
  `"score=$sharpness min=${FaceImageQuality.MIN_PHOTO_LAPLACIAN_VARIANCE} sampleSize=${FaceImageQuality.PHOTO_SIZE} score96=${FacePixelSampling.sharpness(pixels,b)} face=$b"`
  - The `score96` value is computed inside the lambda, so it costs nothing when tracing is off. It is for comparison only and must never affect the decision.
- `requireQuality(FaceImageQuality.isSharpPhoto(sharpness), ...)` and its message stay unchanged.

### 4. `app/src/test/java/com/example/facehandscanner/camera/FacePreparationTest.kt`
- Keep `flatAndInvalidImagesFailSharpness` and add:
  - `variance` of a flat 192×192 array with size 192 is ≤ the preview min (not sharp).
  - `variance(FloatArray(96*96){120f}, 192)` is null (size mismatch).
  - `variance(FloatArray(4), 2)` is null.
- Replace the body of `capturedPhotoNeedsMoreDetailThanThePreviewGate` with the 192-scale evidence:
  - `isSharpPhoto(94f)`, `isSharpPhoto(97f)` and `isSharpPhoto(108f)` are true (sharp photos of 12-09 that were falsely rejected).
  - `isSharpPhoto(90f)` is true and `isSharpPhoto(89.9f)` is false.
  - `isSharpPhoto(46f)` and `isSharpPhoto(70f)` are false (clearly blurry).
  - `isSharp(56f)` stays true (the preview gate is unchanged).
  - Assert `FaceImageQuality.PHOTO_SIZE == 192` and `FaceImageQuality.SIZE == 96`.
- Keep `blurReducesDetailOnFixedSizeImage` as is, and add the same check at `PHOTO_SIZE` using `variance(x, FaceImageQuality.PHOTO_SIZE)`: blurred < sharp / 10.

## Do not
- Do not touch any other file, threshold, message, gate, `docs/WORK_LOG.md`, or the live preview path.
- Do not run Gradle or adb. Claude builds and tests.
