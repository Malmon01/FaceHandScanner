# TASK 2026-12-11: device replay, ML Kit face detection on saved hand and palm crops (test only)

The user approved this test on 2026-12-11 ("ทดสอบต่อ"). **Test code only: no app code changes.**

## Goal
Measure whether the ML Kit face detector, which the app already uses, finds faces in the saved palm-screen files. A manual check of all 242 hand crops found 4 clear faces (#224, 232, 235, 236), 9 partial heads, and 229 with no face (`build/face-in-hand-20261211/`).

## New file `app/src/androidTest/java/com/example/facehandscanner/camera/HandFaceInCropReplayDeviceTest.kt`
- **Inputs:** one `@Test fun replayFaceDetectionOnSavedCrops()`. Read only these, and never write or delete them:
  - every `*.jpg` directly in `File(targetContext.filesDir, "hand_captures")`, as kind=`hand`
  - every `*.jpg` in `hand_captures/palms`, as kind=`palm`
- **Two detectors**, each created once and closed in `finally`:
  - `fast`: the same options as `FaceAnalyzer` (PERFORMANCE_MODE_FAST, LANDMARK_MODE_NONE, CLASSIFICATION_MODE_NONE, minFaceSize 0.1).
  - `accurate`: the same options as `FaceCaptureProcessor` (PERFORMANCE_MODE_ACCURATE, LANDMARK_MODE_ALL, CLASSIFICATION_MODE_ALL, minFaceSize 0.1). Do not enable tracking in the test.
- **For each file:**
  1. Decode it with `BitmapFactory.decodeFile`. The saved crops are already upright, so use rotation 0.
  2. Build `InputImage.fromBitmap(bitmap, 0)`.
  3. Run both detectors with `Tasks.await(detector.process(image), 10, TimeUnit.SECONDS)`. The instrumentation thread is not the main thread, so this is allowed.
  4. Recycle the bitmap.
- **Output:** write one CSV row per file to `File(targetContext.cacheDir, "face_in_hand/results.csv")`. Create the directory, and overwrite the file each run.
  ```
  kind,file,width,height,fastCount,fastMaxAreaRatio,fastBoxes,accCount,accMaxAreaRatio,accBoxes,accLeftEyeOpen,accRightEyeOpen,error
  ```
  - `*MaxAreaRatio` = the largest box area / image area, to 4 decimals, or 0.
  - `*Boxes` = `l:t:r:b` per face joined by `;`.
  - Eye-open values come from the largest accurate face, or empty.
  - `error` = the exception class and message if decoding or detection failed. Continue with the next file.
- **Logs:** log `Log.i("FaceInHandReplay", "kind=.. file=.. fast=.. acc=.. ms=..")` per file, and a summary line at the end.
- **Asserts:** only that at least 1 file was read, and that the CSV exists.

## Run (Claude)
1. `:app:assembleDebug :app:assembleDebugAndroidTest`. Install both APKs with `adb install -r`. Do not uninstall, so the app data and saved crops stay.
2. `adb shell am instrument -w -e class com.example.facehandscanner.camera.HandFaceInCropReplayDeviceTest com.example.facehandscanner.test/androidx.test.runner.AndroidJUnitRunner`
3. Pull the CSV with `run-as ... cat cache/face_in_hand/results.csv`.
4. Compare with the manual labels in `build/face-in-hand-20261211/index.txt` (#224, 232, 235, 236 = clear face).

## Done when
- The test compiles, and `:app:testDebugUnitTest` still passes.
- Only the one new androidTest file is touched.
