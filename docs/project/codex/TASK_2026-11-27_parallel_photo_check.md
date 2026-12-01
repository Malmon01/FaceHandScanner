# TASK 2026-11-27: run independent face photo-check steps at the same time

Goal: make the face photo check faster without changing any result. Three steps that do not depend on each other now overlap. Every decision, threshold, message and output must stay exactly the same. Claude checks this with a 49-photo replay that must match exactly.

**Hard rules**
- Change only the files listed below.
- Do not change any rule, threshold, message, model option or result value. Only when each step runs may change.
- Every background task must be finished (joined) before any bitmap it reads is recycled, and before the function that owns the pixels returns. This applies on every path, including when an exception or rejection (`FacePhotoRejected`) is thrown early. Never leave a task running on a bitmap that can be recycled.
- An exception from a background task must surface at the join point exactly as it would have if run inline. Unwrap `ExecutionException` to its cause.
- `FacePoseCaptureTrace` is safe to use from several threads (AtomicInteger, ThreadLocal parents, synchronized counters). Keep using `trace` as today.
- Do not run Gradle or adb. Do not read `docs/WORK_LOG.md`.
- Add a short English comment dated `2026-11-27` at each change. Do not reformat other code.

## Pair 1: ML Kit and MediaPipe face at the same time
File: `app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt` (in `verifyAndCommit`), and `FaceMeshShadow.kt`.
- Today the code runs `Tasks.await(checker.process(mlInput))` first, then `FaceMeshShadow.observe(image, faces, trace)`. `observe` uses `mlkitFaces` only to print `mlkitFaces=${mlkitFaces.size}` in its log line.
- Change `FaceMeshShadow.observe(image: Bitmap, mlkitFaces: List<Face>, trace)` to `observe(image: Bitmap, mlkitFaceCount: Int?, trace)`. In the log, print `mlkitFaces=${mlkitFaceCount ?: "parallel"}`. Update every caller: grep for `.observe(`, including test sources under `app/src/test`, `app/src/androidTest` and `app/src/androidTestDebug`. Callers that have the faces list pass `faces.size`.
- In `verifyAndCommit`:
  1. start ML Kit without waiting: `val mlTask = checker.process(mlInput)`;
  2. run the existing `mediapipe_face.shadow` block on the current thread, passing `null` as the count;
  3. then `val faces = trace.timed("mlkit.inference_and_wait") { Tasks.await(mlTask) }`.
- Keep the two `trace.memory` calls (`m1_after_mlkit_accurate`, `m1_after_mediapipe_photo`) and put them after both are done. Keep every later use of `faces` and `mesh` unchanged.
- If ML Kit fails, `Tasks.await` throws as before. If MediaPipe throws, `observe` already catches internally, as before.

## Pair 2: start the hand check as soon as the upright image exists
File: `FaceCaptureProcessor.kt`.
- Add `private val handExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "face-photo-hand").apply { isDaemon = true } }`. Shut it down in `close()`, after the existing closes, wrapped in `runCatching`.
- Right after `val image = checkNotNull(upright)` and the `raw` recycle, and only when `FaceHandGuard.ENABLED`:
  - create the guard on the current thread with `val guard = handGuard(context)`;
  - submit `handExecutor.submit(Callable { guard.scan(image, 0L, captured.receivedAtMs, trace) })` and keep the `Future` in a local `var handScanFuture: Future<FaceHandScan>?`.
- In the existing hand step (inside `FaceHandJpegGate.verifyThenSave(permit, { ... })`), replace the inline `guard.scan(...)` call inside `trace.timed("hand_jpeg.inclusive") { ... }` with waiting on the future. If it threw, rethrow the cause. Keep `onProgress(FacePhotoStage.HAND)` and the `m1_before_hand_landmarker` / `m1_after_hand_landmarker` memory calls where they are.
- In the existing `finally` block of `verifyAndCommit`, before any bitmap is recycled, wait for `handScanFuture` if it is not null. Wrap the wait in `runCatching` and ignore the result.
- `handGuard(context)` must not be called from the background thread.

## Pair 3: start the segmenters while FaceAttribNet runs
File: `app/src/main/java/com/example/facehandscanner/camera/FaceAccessoryClassifier.kt` (in `check(...)`).
- Today `segmentEyes(portrait, "primary_spatial")` runs only after FaceAttribNet, and only when `parseEyes`. Its `portrait` is `FaceCropRules.plan(faceRegion, head, viewport)?.face`, which does not depend on FaceAttribNet.
- Add `private val speculativeExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "face-segment-early").apply { isDaemon = true } }`. Shut it down in `close()` with `runCatching`.
- Before `val faceAttributes = attributes(faceRegion)`, when `eyes != null`:
  - compute the same portrait (`FaceCropRules.plan(faceRegion,head,viewport)?.face`);
  - if it is not null, submit `segmentEyes(portrait, "primary_spatial")` to `speculativeExecutor` and keep the `Future`.
  - Move the local `fun segmentEyes` above this point if needed. Its body must not change.
- After FaceAttribNet, where the code reads `val measured = if(parseEyes) segmentEyes(portrait,"primary_spatial") else null`:
  - when `parseEyes` and the future exists and was built from the same portrait, use the future's result (rethrow the cause on failure);
  - when `parseEyes` but there is no future, call `segmentEyes` inline as today;
  - when not `parseEyes`, `measured` stays null. The early future must still be finished before `check` returns.
- Wrap the main body so that on every exit path (normal, `return`, exception), an unfinished early future is waited for (`runCatching { future.get() }`) before `check` returns. `source` is not read after `check` ends.
- The other `segmentEyes(...)` calls (confirmation or other reasons) stay inline and unchanged.
- The trace counts calls (`trace?.invocation("face_segmenter", reason)` inside `segmentEyes`). A wasted early run on a mask or sunglasses photo will add one call. That is acceptable.

## Done when
- The code compiles. Claude builds it.
- The final message lists each changed file and summarises its change in one line. It also lists every place where a background task is joined.

## Fix 1 (review finding, 2026-11-27)
In `FaceAccessoryClassifier.check(...)`, the `sunglasses_eye_review` path calls `segmentEyes(portrait,"sunglasses_eye_review")` inline while `earlyFuture` may still be running (parseEyes is false for SUNGLASSES, so the future is never joined before this point). Two threads would then use the same segmenter instances at once.
- Right before that inline `segmentEyes(portrait,"sunglasses_eye_review")` call, wait for the early future: `earlyFuture?.let { runCatching { it.get() } }`. Add a dated `2026-11-27` comment.
- Change nothing else. The call itself stays inline and unchanged.
