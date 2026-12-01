# TASK 2026-11-27: segmenter memory checkpoints + one-at-a-time test mode (TEST BUILDS ONLY)

Goal: measure how much memory each face segmenter uses, and whether running them one after another (instead of in parallel) lowers the peak. In Release builds, nothing may change.

**Hard rules**
- Change only the 3 files listed below.
- Release behaviour must be identical. Every new behaviour runs only when `com.example.facehandscanner.BuildConfig.DEBUG` is true.
- Do not change any threshold, result, message or decision. In one-at-a-time mode the outputs (labels, lids, measure) must be the same values. Only the order and timing change.
- Do not run Gradle or adb. Do not read `docs/WORK_LOG.md`.
- Add a short English comment with the date `2026-11-27` on each new block. Do not reformat existing code.
- Use the existing helper `com.example.facehandscanner.core.DebugMemory.log(point)`. It is already DEBUG-guarded.

## 1. `app/src/main/java/com/example/facehandscanner/camera/FaceSegmentation.kt` (Selfie Multiclass, 256x256)
- In `load(trace)`, only on the cold path (after the cache check returns early for a cached segmenter):
  - log `"face_selfie_seg_before_load"` before `ImageSegmenter.createFromOptions`;
  - log `"face_selfie_seg_after_load"` after it.
- In `labels(...)`, right after `model.segment(image)` returns (the `segment.inference` timed block), log `"face_selfie_seg_after_run"`.

## 2. `app/src/main/java/com/example/facehandscanner/camera/FaceHairSegmentation.kt` (hair, 512x512)
- In `load()`, on the cold path only:
  - log `"face_hair_seg_before_load"` before `ImageSegmenter.createFromOptions`;
  - log `"face_hair_seg_after_load"` after it.
- In `labels(...)`, right after `model.segment(image)` returns, log `"face_hair_seg_after_run"`.

## 3. `app/src/main/java/com/example/facehandscanner/camera/FaceAccessoryClassifier.kt`
- Add a private property, computed once:
  ```kotlin
  // 2026-11-27 TEST BUILDS ONLY: "seq_segmenters" in files/memtest.txt runs the hair segmenter and SelfieMulticlass
  // one after another instead of in parallel, to measure the memory peak. Release always runs them in parallel.
  private val sequentialSegmenters: Boolean by lazy {
      com.example.facehandscanner.BuildConfig.DEBUG && runCatching {
          java.io.File(segmentContext.filesDir, "memtest.txt").takeIf { it.exists() }?.readText()?.contains("seq_segmenters") == true
      }.getOrDefault(false)
  }
  ```
- In the local function `segmentEyes(portrait, reason)`:
  - Keep the current parallel code path exactly as it is when `sequentialSegmenters` is false.
  - When it is true:
    1. Run the hair work on the current thread first: `FaceHairLidRules.lids(hairStudy.labels(source,portrait),FaceHairSegmentation.SIZE,FaceHairSegmentation.HAIR,portrait,e)`. Time it like the parallel path does, and wrap it in `runCatching`. This gives the same `Result<Pair<Pair<Double,Double>?,Long>>` shape as `hairResult`.
    2. Then run the existing `segmented` block (SelfieMulticlass) unchanged.
    3. Use that result as `hairResult` and do not submit to `hairExecutor`.
  - Everything after `hairResult` (`hairLids`, trace events, `measured`) must be unchanged and use the same variables.
  - In the existing `trace?.event("hair_lid")` text, replace the literal `parallel=true` with `parallel=${!sequentialSegmenters}`.

## Done when
- The code compiles. Claude builds and tests.
- Release path: `sequentialSegmenters` is false, and the code path is identical to before.
- Your final message lists each changed file with a one-line summary.
