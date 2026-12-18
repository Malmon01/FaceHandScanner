# TASK 2026-12-18: glasses tip (A) and eye check after a saved photo (B)

The user approved "A และ B". Background: `docs/face/GLASSES_EASIER_OPTIONS_2026-12-18.md`.

**Already written, do not change:** `app/src/main/java/com/example/facehandscanner/camera/FaceGlassesEyeCheck.kt`.
- It holds every Thai text as a constant, plus `wearsGlasses(attribute)` and `stripRegion(first, second, w, h)`.
- **Never type Thai yourself.** Use only these constants. Do not change any other existing Thai string.

These are production changes for **both Debug and Release**. Do not guard them with BuildConfig.DEBUG.

## 1. Instructions screen (A1): `ScanInstructions.kt`
- In the face (not hand) step list, insert `FaceGlassesEyeCheck.INSTRUCTION_STEP` as a new step right after the current step 3 (the light step).
- The face list goes from 5 to 6 steps. The hand list is unchanged.

## 2. Eye strip in the photo check (B): `FaceCaptureProcessor.kt`
- `SavedFaceCapture` gains a last field `val eyeCheck: Bitmap? = null`. Existing constructors keep compiling.
- In `saveVerifiedPhoto()`, after `faceImage` is created and before `FaceCaptureFiles.commit`:
  - If `FaceGlassesEyeCheck.wearsGlasses(accessories.eyeglassesAttribute)` and `eyeFirst` and `eyeSecond` are non-null, compute `FaceGlassesEyeCheck.stripRegion(eyeFirst, eyeSecond, image.width, image.height)`.
    - Those are the same eye points used for `eyes` above. They are in `image` pixel coordinates.
  - If the region is non-null, create the strip with `Bitmap.createBitmap(image, l, t, w, h)`.
    - If its width is above 1024, scale it down to width 1024 with `createScaledBitmap(..., true)` and recycle the unscaled one.
  - Wrap this in `runCatching`. A failure only logs `event=glasses_eye_strip_failed` and leaves the strip null; it never rejects or blocks the save.
  - Pass the strip into the returned `SavedFaceCapture(..., eyeCheck = strip)`.
  - Log one line: `event=glasses_eye_check offered=<true|false> glasses=<score>`.

## 3. Result dialog (B): `SavedFaceCaptureDialog.kt`
- New trailing parameter `onRetakeDelete: () -> Unit = onRetake`. Keep `labelSlot` as the last parameter.
- When `saved?.eyeCheck != null` and the photo is saved (`!saving`), the dialog shows, right after the photo preview:
  - The strip image: `Image(bitmap.asImageBitmap(), FaceGlassesEyeCheck.EYES_IMAGE, Modifier.fillMaxWidth())` with `ContentScale.FillWidth`.
  - `Text(FaceGlassesEyeCheck.TITLE, titleMedium)` and `Text(FaceGlassesEyeCheck.QUESTION, center)`.
  - The main `Button` text becomes `FaceGlassesEyeCheck.ACCEPT`. Its action is the same as "เสร็จสิ้น" (`onClose`).
  - The `TextButton` text becomes `FaceGlassesEyeCheck.RETAKE`. Its action is `onRetakeDelete`.
  - The dialog's dismiss (back key) does nothing in this state, so the person must choose.
- When `eyeCheck` is null, everything is exactly as today.

## 4. Wiring: `CameraPreview.kt`
- `onRetakeDelete` for `SavedFaceCaptureDialog`:
  - Delete the saved files (`savedFace?.delete()`).
  - Log `event=glasses_eye_check result=retake`.
  - Set `glassesTip = true`.
  - Then do exactly what the existing `onRetake` lambda does.
- The accept button (onClose) logs `event=glasses_eye_check result=accept` when `savedFace?.eyeCheck != null`.
- New state `var glassesTip by remember(lensFacing) { mutableStateOf(false) }`. Set it to true when:
  - a saved result arrives whose `eyeCheck != null`, or
  - a rejection's text equals `FaceEyeStatus.GLARE.message` (inside `reject(text)`).
- Camera tip (A2): while the camera guide overlay is shown (the `else if (!memNoOverlay) FaceGuideOverlay(...)` branch) **and** `armed` **and** `glassesTip`, draw `FaceGlassesEyeCheck.CAMERA_TIP` as a `Text`:
  - aligned `BottomCenter` with 24.dp bottom padding
  - white text on `Color.Black.copy(alpha = .6f)` with `RoundedCornerShape(12.dp)`, padding 12×8 dp, `bodyMedium`, centred, `fillMaxWidth(.9f)`
- Don't recycle `eyeCheck` bitmaps in the UI. Clearing `savedFace` releases them.

## 5. Unit tests: new `app/src/test/.../FaceGlassesEyeCheckTest.kt`
- `wearsGlasses`: null, NaN, 0.64 → false; 0.65 and 0.99 → true.
- `stripRegion`, eyes (400,500) and (600,500) on a 1200×1600 image: d=200, left 200, right 800, top 410, bottom 570.
- Clamping near the edge: eyes (50,40) and (250,40) on 300×300 → left 0, right 300, top 0, bottom 110.
- Null for NaN eyes, for eyes 5 px apart, and for a 20×20 image.
- Swapped eye order gives the same region.

## Do not
- change any check, threshold or existing message
- touch hand code, `GlassesLabel*` or debug label behaviour
- run gradle, adb or git
