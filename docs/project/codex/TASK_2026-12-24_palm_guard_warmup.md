# TASK 2026-12-24: warm up the palm photo face check when the hand screen opens

User approved. Do both items. Do not build. Edit ONLY the two files named here. The work log entry AGENTS.md asks for is written by Claude at the end of this same round, so that rule is met without you editing docs. Do not change or retype any Thai text. No check, limit or rejection may change.
Folder: `app/src/main/java/com/example/facehandscanner/camera/`

1. `HandFaceInPhotoGuard.kt`: add at file level `internal object HandFaceGuardWarmup` with `fun start()`:
   - Runs at most once per process (`AtomicBoolean.compareAndSet`); later calls return at once.
   - Starts one daemon thread named `HandFaceGuardWarmup` with `android.os.Process.setThreadPriority(THREAD_PRIORITY_BACKGROUND)` as its first statement.
   - On it: create a 320x320 ARGB_8888 bitmap filled with `Color.GRAY`, run `Tasks.await(SharedFaceDetectors.photo.process(InputImage.fromBitmap(bitmap, 0)), 5, TimeUnit.SECONDS)`, log `Log.i("HandFaceGuard", "event=warmup ms=<elapsed>")`. Recycle the bitmap in `finally` only when the task has finished (a timed-out task may still read it).
   - Any Exception: only `Log.w("HandFaceGuard", "event=warmup_failed error=<simpleName>")` and set the flag back to false so the next opening tries again. It must never crash the app or affect a capture.
   - It must NOT use the `HandFaceInPhotoGuard` instance or its lock: `close()` runs on the main thread and must not wait for the warm-up.
   - KDoc, one or two lines: 2026-12-24, user approved; the first palm photo paid about 0.35 s for loading this model.
2. `HandCameraPreview.kt`: directly after `worker.execute { faceInPhotoGuard.prepare() }` add `HandFaceGuardWarmup.start()`.
