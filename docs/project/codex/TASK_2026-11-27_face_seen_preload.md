# TASK 2026-11-27: preload the photo-check models when a face first appears (option B, user approved)

Goal: the first photo after opening the face screen is ~2.5 s slower than the next ones. MediaPipe face (FaceMeshShadow), SelfieMulticlass, the hair segmenter and the photo hand detector are created inside the first photo check. Create them in the background as soon as the live preview first sees a face. Results must not change. Only *when* the models are created changes.

**Hard rules**
- Change only the 5 files listed below.
- Do not change any rule, threshold, message, model option or result value.
- All preload work runs on the existing `captureWorker` in `CameraPreview.kt`. That is the same single thread that runs `verifyAndCommit`. A photo taken during the preload simply waits in the queue. Do not add any new thread or executor.
- A preload failure must never block capture or show a message. Catch everything (`Throwable` except rethrowing nothing), log with `Log.w("FaceCaptureFlow", ...)`, and continue. The photo check then loads the model itself as today.
- Do not run Gradle or adb. Do not read `docs/WORK_LOG.md`.
- Add a short English comment dated `2026-11-27` at each change. Do not reformat other code.

## 1. `FaceMeshShadow.kt`
- Add `@Synchronized fun prepare(): Boolean` that calls the existing private `load()` and returns true. On any `Exception` or `LinkageError`, it returns false (no rethrow). It does nothing if `closed`, and returns false in that case.

## 2. `FaceHairSegmentation.kt`
- Add `@Synchronized fun prepare(): Boolean = try { load(); true } catch (_: Exception) { false } catch (_: LinkageError) { false }`. This matches `FaceSegmentation.prepare()`.

## 3. `FaceAccessoryClassifier.kt`
- Add `fun prepareSegmenters(): Boolean`. It returns false at once if `closed || failed`. Otherwise it calls `segmentation.prepare()` and then `hairStudy.prepare()`, and returns true only if both return true. Do not change `prepare()`.

## 4. `FaceCaptureProcessor.kt`
- Add `fun prepareForFirstPhoto(context: Context)`:
  - It must run off the main thread (same `check(Looper.myLooper() != Looper.getMainLooper())` as `prepare`) and return at once if `closed`.
  - Create the mesh shadow the same way `verifyAndCommit` does, `faceMeshShadow ?: FaceMeshShadow(context.applicationContext).also { faceMeshShadow = it }`, then call its `prepare()`.
  - Then call the existing `prepareHandCheck(context)` inside `runCatching` and log a failure with `Log.w`.
- Do not change `verifyAndCommit`.

## 5. `CameraPreview.kt`
- Next to `val photoProcessor = FaceCaptureProcessor()`, add `val photoModelsPreloadRequested = java.util.concurrent.atomic.AtomicBoolean(false)`.
- In the live analysis code, right after `val transientMissing = presenceGrace.observe(faces?.size, fresh, now)`, add the following. When `faces?.isNotEmpty() == true && !disposed && photoModelsPreloadRequested.compareAndSet(false, true)`, call `runCatching { captureWorker.execute { ... } }`. The block does this:
  - `if (disposed) return@execute`;
  - `com.example.facehandscanner.core.DebugMemory.log("face_preload_start")`;
  - log `Log.i("FaceCaptureFlow", "event=photo_models_preload stage=start")`, and note the start time;
  - `try { photoProcessor.prepareForFirstPhoto(context); accessoryClassifier.prepareSegmenters() } catch (t: Throwable) { Log.w("FaceCaptureFlow", "Photo model preload failed", t) }`;
  - log `Log.i("FaceCaptureFlow", "event=photo_models_preload stage=end ms=<elapsed>")` and `DebugMemory.log("face_preload_end")`.
- Keep the existing startup `captureWorker.execute { ... prepare ... }` block unchanged. The preload runs after it because the worker is single-threaded.
- If `disposed` is not visible at that point, use the existing equivalent flag that the surrounding code uses. Do not add new lifecycle logic.

## Done when
- The code compiles. Claude builds and tests it.
- The final message lists each changed file with a one-line summary, and confirms that no new thread was added.
