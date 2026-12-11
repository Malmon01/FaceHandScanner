# TASK 2026-12-11: reject a palm photo that shows a face (option B)

The user asked for this spec on 2026-12-11, with 2 changes from the first proposal:
1. The message must state the outcome ("hand beside the face"), not "move a little".
2. Reject on **any** detected face, with no 10% size threshold.

**Do not implement until the user approves it.**

## Evidence
- `docs/hand/HAND_FACE_IN_FRAME_STUDY_2026-12-11.md`
- `build/face-in-hand-20261211/mlkit_results.csv`

Over 242 saved palm crops, ML Kit with the app's photo-check settings (ACCURATE, LANDMARK_MODE_ALL, CLASSIFICATION_MODE_ALL, minFaceSize 0.1) found a face in all 4 crops that clearly show one. It found 0 of 229 in crops without a face, and 0 of 9 in crops showing only an ear or hair.

## Rule
After the saved JPEGs pass the existing checks, run the face detector on the **encoded palm JPEG** (the file that will be stored):
- If it detects **one or more faces**, reject the shot. The pending files are deleted by the existing rollback, and the user sees the message.
- **If the detector fails** (error or time-out after 5 s), reject with "ตรวจภาพไม่สำเร็จ กรุณาถ่ายใหม่". This fails closed for privacy. Log the error.

Message (new status): `FACE_IN_PHOTO("ยกมือไปไว้ข้างใบหน้า อย่าให้เห็นหน้าด้านหลังมือ")`

Help text in the failure card: `"ถือโทรศัพท์ให้มือไม่บังหน้า ให้ด้านหลังมือเป็นผนังหรือพื้นหลังว่าง แล้วถ่ายใหม่"`

## Changes

### 1. `app/src/main/java/com/example/facehandscanner/camera/HandCaptureRules.kt`
Add `FACE_IN_PHOTO("ยกมือไปไว้ข้างใบหน้า อย่าให้เห็นหน้าด้านหลังมือ")` to `HandCaptureStatus`. Do not change `assessInternal`, because the face check is not a landmark rule.

### 2. New `app/src/main/java/com/example/facehandscanner/camera/HandFaceInPhotoGuard.kt`
```kotlin
/** 2026-12-11: the saved palm file must not show a face (PDPA: collect only what is needed). Photo only, never live. */
internal class HandFaceInPhotoGuard : AutoCloseable {
    // Same options that found 4/4 faces and 0/229 false alarms in build/face-in-hand-20261211.
    private var detector: FaceDetector? = null
    private var closed = false
    @Synchronized fun prepare()          // creates the client if not closed; worker thread only
    /** Returns the number of faces, or throws on error or time-out. Worker thread only. */
    @Synchronized fun countFaces(jpeg: File): Int  // decode (inSampleSize 1), InputImage.fromBitmap(bmp, 0), Tasks.await(.., 5, SECONDS), recycle
    @Synchronized override fun close()
}
internal object HandFaceInPhotoRules {
    fun rejects(faceCount: Int): Boolean = faceCount > 0
}
```
- **Log:** in every build, log `Log.i("HandFaceGuard", "faces=<n> ms=<t> file=<name>")`. On error, log `Log.w("HandFaceGuard", "error=<class>")`. No other data.

### 3. `app/src/main/java/com/example/facehandscanner/camera/HandCameraPreview.kt`
- Create one `HandFaceInPhotoGuard` per hand screen, next to the other remembered helpers.
  - Call `prepare()` once on `worker` when the screen starts, so the first shot does not pay the start-up cost.
  - Call `close()` in the same dispose block that releases the other resources.
- In `validateEncodedPair` (about line 831), **after** `HandSavedImageTester.verifyForStorage` returns `PASSED_HAND_CHECKS`:
  ```kotlin
  val palmFile = pending.palmImage?.file ?: throw CaptureFileRejectedException(HandCaptureStatus.ERROR, "ตรวจภาพไม่สำเร็จ กรุณาถ่ายใหม่")
  val faces = try { faceGuard.countFaces(palmFile) } catch (e: Exception) {
      Log.w("HandFaceGuard", "error=${e.javaClass.simpleName}")
      throw CaptureFileRejectedException(HandCaptureStatus.ERROR, "ตรวจภาพไม่สำเร็จ กรุณาถ่ายใหม่")
  }
  if (HandFaceInPhotoRules.rejects(faces)) throw CaptureFileRejectedException(HandCaptureStatus.FACE_IN_PHOTO)
  ```
  The existing `catch` and `CaptureFileRejectedException` path already shows `message` and deletes the pending files.
- Change nothing else: live checks, timing, crop, sizes.

### 4. `app/src/main/java/com/example/facehandscanner/camera/HandCaptureHelp.kt`
Add as the **first** branch:
```kotlin
reason.contains("ข้างใบหน้า") -> "ถือโทรศัพท์ให้มือไม่บังหน้า ให้ด้านหลังมือเป็นผนังหรือพื้นหลังว่าง แล้วถ่ายใหม่"
```

### 5. Tests
- **JVM** (`HandFaceInPhotoRulesTest.kt`, new):
  - `rejects(0) == false`, `rejects(1) == true`, `rejects(3) == true`.
  - The help text for `FACE_IN_PHOTO.message` is the new branch.
- **Device** (`app/src/androidTest/.../HandFaceInPhotoGuardDeviceTest.kt`, new, read-only, using the `am start` foreground trick from `HandFaceInCropReplayDeviceTest`):
  - Run `HandFaceInPhotoGuard.countFaces` on every `files/hand_captures/palms/*.jpg`.
  - Collect the names with `rejects == true`.
  - Assert that the set equals exactly:
    `right_8f9ed0ce-c3a8-4ed3-ad18-39c5ed490224.jpg`, `right_81ccc4ca-57d4-47f4-a942-c1e08fd3ef1f.jpg`, `right_c9635a79-7aae-49c1-bda6-585b51177c4a.jpg`, `right_b39356f6-fc5a-418c-b3a6-76082f505cb1.jpg`
  - Assume only these files from before this run. Ignore files modified after 2026-12-11 15:00, so new shots do not break the test.
  - Log each time and the total.

## Known limits (state them in reports)
- **Detector-based, not a 100% guarantee.** Ear, hair or cheek only (0/9 detected) can still be saved. These are not identifiable alone.
- **Tested on one person and one phone.** Other faces and skin tones are not tested.
- **Size rule:** removing faces completely would mean not widening the crop past the hand. That conflicts with P'Off's ≥720 px rule (11-12), so P'Off must decide.
- **Extra time per shot:** expected about 0.15 s on the Tecno. Measure it.

## Phone test (after approval)
1. **Before clip** (current app): hold the hand in front of the face, shoot. Expect the shot to save with the face in "ภาพฝ่ามือ".
2. **After clip:** the same scene. Expect "ยกมือไปไว้ข้างใบหน้า อย่าให้เห็นหน้าด้านหลังมือ" with the help text, and nothing saved.
3. Hand beside the face and in front of a wall, 3 shots. Expect 3/3 to pass, with the `HandFaceGuard ms=` value noted.
4. Release: 2 shots.

## Rollback
Back up the touched files to `rollback/before-palm-face-reject-20261211/`.
