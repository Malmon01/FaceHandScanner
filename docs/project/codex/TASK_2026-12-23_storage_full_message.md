# TASK 2026-12-23: say "storage is full" when a photo cannot be saved

User approved 2026-12-23. `app/src/main/java/com/example/facehandscanner/core/StorageFull.kt` already exists: do not edit it.
Never type Thai yourself; use only `StorageFull.MESSAGE` / `StorageFull.HELP`. Keep every existing Thai string, line ending and encoding (UTF-8 without BOM) byte for byte. No acceptance rule may change.

Edit only these files (all under `app/src/main/java/`; camera files in `com/example/facehandscanner/camera/`):

1. `FaceCaptureProcessor.kt`, `saveVerifiedPhoto`: inside the `FaceCaptureFiles.commit` write lambda, right after the PNG has been written for the file, call `StorageFull.failIfSimulated(context.filesDir)`, so the partial staging folder exists when it throws.
2. `storage/HandImageStore.kt` (it is at `app/src/main/java/storage/HandImageStore.kt`), `writeJpeg`: right after `stream.fd.sync()` and its `use` block, before the `renameTo`, call `StorageFull.failIfSimulated(filesDir)`. Keep the app's filesDir in a private val of the class.
3. `CameraPreview.kt`: in the photo worker's failure path, where `failure` is not a `FacePhotoRejected`, work out on the WORKER thread (not in `main.execute`) `val storageFull = failure != null && failure !is FacePhotoRejected && StorageFull.causedBy(failure, context.filesDir.usableSpace)`. In the final `reject(...)`: FacePhotoRejected text unchanged; else `StorageFull.MESSAGE` when `storageFull`; else the existing generic text.
4. `HandCameraPreview.kt`: the same on its writer thread, from `saveError`, excluding `CaptureFileRejectedException` and `CropAreaUnavailableException`. In `finishCapture(...)` keep the two existing branches first, then `StorageFull.MESSAGE` when storageFull, then the existing generic text.
5. `HandCaptureHelp.kt`: FIRST branch of `forReason`: `reason == StorageFull.MESSAGE -> StorageFull.HELP`.

Tests (new file `app/src/test/java/com/example/facehandscanner/core/StorageFullTest.kt`), no Thai:
- null error is false even with 0 bytes free; any error with 0 and with LOW_BYTES-1 free is true; a plain error with LOW_BYTES free is false; ENOSPC in the message, and "No space left" in a nested cause, are true with plenty free;
- `HandCaptureHelp.forReason(StorageFull.MESSAGE)` equals `StorageFull.HELP`.

Do not run Gradle, adb or git. Finish by listing the changed files.

## Part 2 (user approved 2026-12-23): dialog headings

`StorageFull.titleFor(reason, otherwise)` exists. Wrap only the heading argument, keeping the existing Thai literal byte for byte:
- `FaceCaptureFailureDialog.kt` line 17: `Text(StorageFull.titleFor(reason, <existing literal>), ...`
- `HandCaptureFeedback.kt` line 37: the same.
- `StorageFullTest.kt`: one new test: MESSAGE gives TITLE; any other reason gives `otherwise`. No Thai.
