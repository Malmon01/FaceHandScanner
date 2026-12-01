# TASK 2026-11-30: on-device palm sharpness study (TEST CODE ONLY, user approved)

Goal: measure several palm sharpness values on the hand photos kept by the debug build, using the app's own hand landmarks, and write them to a CSV. Claude compares the CSV with the user's sharp/blurry labels. **No production code changes.**

**Hard rules**
- Add exactly one new file: `app/src/androidTestDebug/java/com/example/facehandscanner/camera/PalmSharpnessStudyDeviceTest.kt`. Change no other file.
- The test never saves, moves or deletes any photo. It only reads photos and writes one CSV file.
- It must not fail because of a single bad photo. Write a row with the error and continue. The only assertion: the CSV exists and has one row per photo.
- Do not run Gradle or adb. Do not read `docs/WORK_LOG.md`.
- English comments, dated `2026-11-30`.

## Inputs
- All `*.jpg` in `context.filesDir/hand_rejected` and `context.filesDir/hand_debug_saved`, sorted by file name.
- The file name looks like `yyyyMMdd_HHmmss_SSS_<front|back>_rot<deg>.jpg`. Parse `lens` and `rotation` from it.

## Per photo: same preparation as production
Production is `HandFrameAnalyzer.analyzeCapturedJpeg`; read it.
1. Decode with `BitmapFactory.decodeFile`.
2. If rotation != 0, rotate with `Matrix().postRotate(rotation)` and `Bitmap.createBitmap(..., true)`. Do not mirror.
3. Ensure `ARGB_8888`.
4. Run landmarks exactly like `HandEdgeQualityReplayDeviceTest.fullPipelineOnArchivedOriginal`:
   - create one `HandDetectionCore(context)` for the whole test, and `core.worker.submit { check(core.initialize()); ... }.get()`;
   - create one `HandFrameAnalyzer(context, core, onResult = {})`;
   - call `analyzer.verifyForCapture(input)` per photo on `core.worker`;
   - use `verification.frame.handPoints.singleOrNull()` (21 points, pixel coordinates of `input`) and `verification.status`.
5. Recycle every bitmap. Close the analyzer and core at the end, like the existing test does.

## Palm area
Use the same quad as `PalmDetailQuality.measure`. Read it. With wrist = p0:
- leftBottom = toward(p5, 0.35); rightBottom = toward(p17, 0.35); leftTop = toward(p5, 0.85); rightTop = toward(p17, 0.85);
- horizontal sample position u = 0.15 + 0.70 * x / (N-1), vertical v = y / (N-1);
- bilinear luma sampling (0.299 R + 0.587 G + 0.114 B) from `input.getPixels` (read the bounding tile once).
- Also record `palmWidthPx = |p5 - p17|` and `quadHeightPx = |leftTop - leftBottom|`.

## Metrics
Sample the quad into an N x N grid for N in {96, 192, 384}, and once at "native" size, where N = clamp(round(max(quad width, quad height) in pixels), 96, 768). For each grid, compute these over the interior (skip a 3-pixel border):
- `lapVar`: variance of the 4-neighbour Laplacian.
- `tenengrad`: mean of (Sobel gx² + gy²).
- `meanAbsGrad`: mean of |gx| + |gy|, where gx and gy are simple forward differences.
- `std`: standard deviation of luma.
- `lapVarNorm` = lapVar / max(std², 1); `tenNorm` = tenengrad / max(std², 1).
- `fineMid`: var(I - box3(I)) / max(var(box3(I) - box7(I)), 1e-6). box3 and box7 are mean filters with clamped edges.
Also compute the current production values with `PalmDetailQuality.measure(input, points)`: laplacianVariance, contrast, detailContrast, relativeDetail, and `PalmDetailQuality.hasEnoughDetail`.

## Output
`context.filesDir/palm_sharpness_study.csv`, UTF-8, one header row and then one row per photo. Columns:
`file,folder,lens,rotation,width,height,status,points,palmWidthPx,quadHeightPx,prodVar,prodContrast,prodDetailContrast,prodRelative,prodEnough,` followed, for each of the 4 grids `n96,n192,n384,native`, by `<g>_N,<g>_lapVar,<g>_tenengrad,<g>_meanAbsGrad,<g>_std,<g>_lapVarNorm,<g>_tenNorm,<g>_fineMid`. The last column is `error`. Empty cells are allowed when there are no landmarks. Use `Locale.US` number formatting.
Also log one `Log.i("PalmSharpnessStudy", ...)` line per photo with file, status and native lapVar.

## Done when
- The file compiles. Claude builds it and runs it with `am instrument -e class com.example.facehandscanner.camera.PalmSharpnessStudyDeviceTest`.
- The final message lists the new file and confirms that no other file changed.

## Fix 1 (compile error, 2026-11-30)
`PalmSharpnessStudyDeviceTest.kt:89`: `core.worker.submit { analyzer!!.verifyForCapture(input!!) }` resolves to a `Future<*>`, so `verification` is `Any` (errors at lines 103–104). Wrap the lambda in `java.util.concurrent.Callable<HandCaptureVerification> { ... }` so the result is typed. Change nothing else.

## Step 2 (2026-11-30, user approved): direction-aware and tile metrics
Results so far: no global metric separates blurry from sharp. Most blurry photos are motion blur, which is directional, and palm lines exist only in parts of the palm. Add these metrics to `PalmSharpnessStudyDeviceTest.kt`. Keep every existing column and value unchanged. Insert the new columns just before the final `error` column.

For each of the two grids `n192` and `native` (same sampled grid as now), add:
- `<g>_dirE0, <g>_dirE45, <g>_dirE90, <g>_dirE135`: mean squared difference between each pixel and its neighbour in that direction: (x+1,y), (x+1,y+1), (x,y+1), (x-1,y+1). Use the same interior as the other metrics.
- `<g>_dirMinMax` = min(dirE*) / max(max(dirE*), 1e-9). Motion blur lowers one direction.
- `<g>_dirMinNorm` = min(dirE*) / max(std², 1).
- Tile statistics: split the interior into a 6 x 6 grid of equal tiles. For each tile, compute the Laplacian variance `tLap` and the luma std `tStd`. `tLapNorm` = tLap / max(tStd², 1). Also compute the min over the 4 directions of the tile's directional energy, divided by max(tStd², 1), as `tDirMinNorm`. Report:
  `<g>_tileLapP50, <g>_tileLapP75, <g>_tileLapP90, <g>_tileLapNormP75, <g>_tileLapNormP90, <g>_tileDirMinNormP75, <g>_tileDirMinNormP90`. Percentiles use nearest rank on the 36 tile values.
Rules: test code only; no other file changes; dated English comments; do not run Gradle or adb.

## Step 3 (2026-11-30, user approved): contrast-normalised finger-edge sharpness
Problem: the production finger-edge check (`HandImageQualityRules`, method `edge_support_v2`) rejects sharp photos when the background is close to skin colour (low edge strength). Lowering the strength limit lets blurry photos through. We want an edge sharpness that does not depend on contrast. Add these measurements to `PalmSharpnessStudyDeviceTest.kt`. Test code only. Keep every existing column and value. Insert the new columns just before the final `error` column. Do not change any other file.

For each finger in order index, middle, ring, little, use the same geometry as production (read `HandImageQualityRules.kt` around the `pipIndices` loop):
- `a = points[pip]`, `b = points[pip+1]` with pip in (6, 10, 14, 18); centre = midpoint of a and b; `along` = unit(b - a); `cross = (-along.y, along.x)`.
- `step = min(imageW, imageH) / 480.0` (the production default); `palmWidth = |p5 - p17|` in pixels; `radius = (palmWidth / step * 0.22).toInt().coerceIn(8, 48)`; half-span in pixels `H = (radius + 4) * step`.
- Fine profile at 1-pixel resolution: for offset `o` from `-H` to `+H` in 1-pixel steps, value = mean of bilinear luma (0.299R + 0.587G + 0.114B) at `centre + cross*o + along*s` for `s` in -5..5 (pixels). If any sample is outside the image, the finger is "na".
- Smooth with [1, 2, 1]/4. Gradient `g[i] = |p[i+1] - p[i-1]| / 2`.
- Peak: the index with max `g`, excluding |offset| < 3*step (the centre region, like production).
- Plateaus: `inner` = median of the raw profile over offsets 6..14 px from the peak towards the centre; `outer` = median over 6..14 px away from the centre. Clamp to the profile range. `stepHeight = |inner - outer|`.
- `rise` (pixels): between the peak's sides, the distance between where the smoothed profile crosses 10% and 90% of the way from `outer` to `inner`. Search outward from the peak on each side, with linear interpolation. "na" if not found.
- `norm = g[peak] / max(stepHeight, 1)`.
Columns: for f in (idx, mid, ring, lit): `edge_<f>_step, edge_<f>_rise, edge_<f>_norm, edge_<f>_grad`. 2 decimals, `Locale.US`, "na" when missing.
Rules: test code only; dated English comments; do not run Gradle or adb.

## Step 3 Fix 1 (review finding, 2026-11-30)
In `measureFingerEdges`, the `rise` loop looks for both the 10% and the 90% crossing in the same direction from the peak. On a monotonic edge they lie on opposite sides of the peak, so `rise` is almost always missing. Replace it with this logic:
- from the peak, walk toward the `outer` side (direction = `-towardSign` in offset terms, i.e. away from the centre) and find the first crossing of the 10% level (`low`);
- from the peak, walk toward the `inner` side (toward the centre) and find the first crossing of the 90% level (`high`);
- `rise = |highAt - lowAt|` with linear interpolation; "na" if either crossing is missing.
Map index direction to offset direction correctly: offsets increase with index. Change nothing else.

## Step 3 Fix 2 (compile error, 2026-11-30)
`PalmSharpnessStudyDeviceTest.kt` lines 250–255: inside the local `fun crossing`, `peak` is still `Int?`, because the smart cast does not reach the local function. Right after the existing `if (peak == null) { ...; continue }`, add `val peakIndex: Int = peak` and use `peakIndex` inside `crossing`. Change nothing else.
