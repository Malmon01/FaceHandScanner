# TASK 2026-12-01: raise the captured-face sharpness limit 250 -> 300 (user approved)

Evidence (2026-11-30): the user labelled 29 real selfies on the Tecno. Blurry photos that passed scored 255, 285, 295, 329 and 368. Sharp photos taken by the app scored 354 and above. 300 blocks three of the five blurry passes and keeps every sharp app photo. The data is `build/face-sharpness-set-20261130/labels.csv`.

**Hard rules**
- Change only `app/src/main/java/com/example/facehandscanner/camera/FaceImageQuality.kt` and `app/src/test/java/com/example/facehandscanner/camera/FacePreparationTest.kt`.
- Change exactly one production value: `MIN_PHOTO_LAPLACIAN_VARIANCE = 250f` becomes `300f`. Do not change `MIN_LAPLACIAN_VARIANCE` (live preview) or any other code.
- Extend the KDoc of `MIN_PHOTO_LAPLACIAN_VARIANCE` with one dated line (2026-11-30/12-01): "real blurry selfies 255/285/295 passed at 250; sharp app photos scored >= 354 (build/face-sharpness-set-20261130); 300 approved by the user".
- In `FacePreparationTest`, next to the existing `isSharpPhoto` assertions, add: `assertFalse(FaceImageQuality.isSharpPhoto(295f))`, `assertFalse(FaceImageQuality.isSharpPhoto(299.9f))`, `assertTrue(FaceImageQuality.isSharpPhoto(300f))`, `assertTrue(FaceImageQuality.isSharpPhoto(354f))`. Add a short dated comment. Keep the existing assertions.
- Do not run Gradle or adb. Do not read `docs/WORK_LOG.md`.
