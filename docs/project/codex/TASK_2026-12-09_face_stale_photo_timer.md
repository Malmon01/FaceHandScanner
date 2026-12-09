# TASK 2026-12-09: fix the stale photo timers in Camera2FaceCamera (face and hand screens)

The user asked for this spec on 2026-12-09. **Do not implement until the user approves it.**

## Bug (evidence: `build/face-ae-boost-20261209/wall_logcat.txt`)
`captureStill()` posts a 5 s JPEG timeout on the camera handler:

```kotlin
handler?.postDelayed({ if (photoState == PhotoState.WAIT_JPEG) { ...; finishPhoto(null, 0, 0, 0L, "jpeg_timeout") } }, 5000)
```

It is never removed when the photo finishes. If the **next** photo is in WAIT_JPEG when the old timer fires, the old timer kills the new photo. The user then sees "ถ่ายภาพไม่สำเร็จ กรุณาถ่ายใหม่" about 0.8 s after the shutter.

On 12-09 this happened twice in 10 white-wall shots. Each time the timeout came exactly 5.0 s after the previous photo's `photo_metering_done`:
- 13:56:41.581 → 13:56:46.583
- 13:56:50.863 → 13:56:55.867

This is a pre-existing bug, and it probably also explains the 10:42:29 capture failure. The 1 s precapture timer in `startPhoto` has the same flaw: a stale timer could call `captureStill()` early for a new photo. The class is shared, so the hand screen is affected too.

A smaller, related flaw: `startFocus` calls `mainHandler.removeCallbacks(focusAutoCancel)`, but the runnable is posted on `handler` (the camera thread). So the remove does nothing.

## Fix: tie every photo timer to its own photo
### 1. `app/src/main/java/com/example/facehandscanner/core/Camera2Rules.kt`
Add a pure function:
```kotlin
/** 2026-12-09: a photo timer may act only for the photo that started it, and only in the state it guards. */
fun photoTimerValid(timerPhotoId: Long, currentPhotoId: Long, stateMatches: Boolean): Boolean =
    timerPhotoId == currentPhotoId && stateMatches
```

### 2. `app/src/main/java/com/example/facehandscanner/camera/Camera2FaceCamera.kt`
- Add `private var photoId = 0L`. In `startPhoto`, increment it right after the not-ready check, before anything else.
- **Precapture timer:** capture `val id = photoId` when posting. Act only if `Camera2Rules.photoTimerValid(id, photoId, photoState == WAIT_PRECAPTURE || photoState == WAIT_NON_PRECAPTURE)`. If it is not valid but the state still matches (an older photo's timer), log `event=photo_stale_timer kind=precapture timerId=<id> photoId=<photoId>` and do nothing.
- **JPEG timer:** handle it the same way, with `kind=jpeg` and state `WAIT_JPEG`.
- Keep both timer Runnables in fields: `precaptureTimeout` and `jpegTimeout`, both nullable. In `finishPhoto`, call `handler?.removeCallbacks(...)` on both and set them to null. The photoId check is the safety net if a remove is missed.
- In `startFocus`, change `mainHandler.removeCallbacks(focusAutoCancel)` to `handler?.removeCallbacks(focusAutoCancel)`.
- Keep the timeouts (1000 ms and 5000 ms), the log texts `photo_precapture_timeout` and `photo_jpeg_timeout`, all states, and the capture logic exactly as they are.

### 3. Tests: `app/src/test/java/com/example/facehandscanner/core/Camera2RulesTest.kt`
Add tests for `photoTimerValid`:
- Same id and state matches → true.
- Older id and state matches → false. This is the 12-09 bug case.
- Same id and state does not match → false.
- Newer id → false.

## Do not
- Do not touch any other file, any thresholds, `docs/WORK_LOG.md`, or the exposure boost code.
- Do not run Gradle or adb.

## Back up first (Claude does this)
Copy `Camera2FaceCamera.kt`, `Camera2Rules.kt` and `Camera2RulesTest.kt` to `rollback/before-face-stale-timer-20261209/`.

## Test plan (Claude runs it)
1. All unit tests pass. Debug and Release both build.
2. **Face, debug, white wall (fast rejects):** take 10 shots in quick succession, each started as soon as the previous one ends. Expected:
   - `photo_jpeg_timeout` count is 0.
   - `photo_stale_timer kind=jpeg` appears at least once, which proves the old timer fired and was ignored.
   - No "ถ่ายภาพไม่สำเร็จ" results.
3. **Face, front-lit:** take 5 normal shots. They should be saved as before.
4. **Palm:** take 3 shots on one hand. They should be saved as before, with no new timeout or stale-timer errors.
