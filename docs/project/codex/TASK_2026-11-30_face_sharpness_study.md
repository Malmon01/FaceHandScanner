# TASK 2026-11-30: on-device face sharpness study around the eyes (TEST CODE ONLY, user approved)

Background: the production face sharpness check (`FacePixelSampling.sharpness`, Laplacian variance on a 96x96 face sample, limit 250) let 5 of 8 user-labelled blurry selfies pass. Raising the limit would reject sharp replay photos (one sharp photo scores 274). We want sharpness measured on the eye regions (lashes and lid edges) that does not depend on face size or contrast. Claude compares the CSV with the user's labels. **No production code changes.**

**Hard rules**
- Add exactly one new file: `app/src/androidTestDebug/java/com/example/facehandscanner/camera/FaceSharpnessStudyDeviceTest.kt`. Change no other file.
- Read photos only. Never write, move or delete photos. Write one CSV.
- A bad photo must not fail the test: write a row with the error and continue. The only assertion: the CSV row count equals the photo count.
- Do not run Gradle or adb. Do not read `docs/WORK_LOG.md`. English comments dated 2026-11-30.

## Inputs
1. `filesDir/face_rejected/*.jpg` and `filesDir/face_debug_saved/*.jpg`. The name contains `_rot<deg>`: rotate by that many degrees with `Matrix().postRotate(deg)` and `Bitmap.createBitmap(..., true)` (the same upright image production checks).
2. `filesDir/head_cover_cases/*.jpg|*.png`: rotation 0.
Sort each folder by name. Decode with `BitmapFactory.decodeFile` and ensure `ARGB_8888`.

## Eyes
Create one `FaceMeshShadow(context.applicationContext)` for the whole test. For each photo, call `observe(bitmap, null, null)`. Use `firstEye`, `secondEye` (photo pixels) and `faceBoxes.singleOrNull()`. If either eye is missing, write a row with `status=no_eyes`. Close the shadow at the end. Read `FaceMeshShadow.kt` for the API.

## Metrics (per eye, then aggregated)
`d` = distance between the two eye points. For each eye, take a square ROI centred on the eye point, side `s = 0.6 * d`. Compute luma `0.299R + 0.587G + 0.114B` with bilinear sampling, reading pixels once with `getPixels`.
- **Grid A (scale-normalised):** sample the ROI to a 128x128 grid.
- **Grid B (native):** sample the ROI at 1-pixel spacing, side `round(s)` clamped to 32..512.
On each grid, skipping a 3-cell border, compute:
- `lapVar`: variance of the 4-neighbour Laplacian.
- `lapNorm` = lapVar / max(std², 1), where std is the luma standard deviation.
- `edgeNorm` = 95th percentile of Sobel gradient magnitude (gx and gy with /8 normalisation), divided by max(p95 luma − p5 luma, 1).
- `fineMid` = var(I − box3(I)) / max(var(box3(I) − box7(I)), 1e-6). Use mean filters with clamped edges.
For each metric and grid, report the **mean** and the **min** over the two eyes.

## Output
`filesDir/face_sharpness_study.csv`, UTF-8, header plus one row per photo:
`file,folder,rotation,width,height,status,eyeDist,faceW,` then for grid in (A, B), metric in (lapVar, lapNorm, edgeNorm, fineMid), agg in (mean, min): `<grid>_<metric>_<agg>`, then `error`. Use `Locale.US` with 4 decimals, and "na" when missing.
Also log one `Log.i("FaceSharpnessStudy", "file=... status=... A_edgeNorm_min=...")` line per photo.

## Done when
- The file compiles. Claude builds it and runs it with the app activity in front.
- The final message confirms that only the new file was added.
