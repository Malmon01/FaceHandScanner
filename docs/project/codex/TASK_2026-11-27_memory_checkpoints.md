# TASK 2026-11-27: memory checkpoints (TEST BUILDS ONLY, log only)

Goal: learn how much memory each model and stage uses on the face and hand screens, so we can choose what to reduce for 2 GB RAM phones.

**Hard rules**
- Change only the files listed below.
- Do not change any behaviour, threshold, message, UI or Release-build behaviour.
- Every new log must run only when `com.example.facehandscanner.BuildConfig.DEBUG` is true.
- Do not run Gradle or adb. Claude builds and tests.
- Kotlin style: match the surrounding code. Add a short English comment with the date `2026-11-27` on each new block.
- Do not reformat or reorder existing code.

## 1. New file `app/src/main/java/com/example/facehandscanner/core/DebugMemory.kt`

```kotlin
package com.example.facehandscanner.core

/** 2026-11-27 TEST BUILDS ONLY: one log line with the app's memory split, for the 2 GB RAM study. */
internal object DebugMemory {
    fun log(point: String) {
        if (!com.example.facehandscanner.BuildConfig.DEBUG) return
        runCatching {
            val info = android.os.Debug.MemoryInfo().also { android.os.Debug.getMemoryInfo(it) }
            fun mb(key: String) = (info.getMemoryStat(key)?.toLongOrNull() ?: -1L) / 1024
            android.util.Log.i("MemCheckpoint", "point=$point totalPssMb=${info.totalPss / 1024} " +
                "nativeMb=${mb("summary.native-heap")} graphicsMb=${mb("summary.graphics")} " +
                "javaMb=${mb("summary.java-heap")} codeMb=${mb("summary.code")} " +
                "nativeAllocMb=${android.os.Debug.getNativeHeapAllocatedSize() / 1_048_576}")
        }
    }
}
```

## 2. `app/src/main/java/com/example/facehandscanner/camera/HandDetector.kt`
- Add a constructor parameter `private val label: String = "hand"`, placed last.
- In `initialize()`, around the existing `createFromOptions` / model load (the code inside the `for (delegate in listOf(Delegate.CPU))` loop that creates the detector):
  - call `com.example.facehandscanner.core.DebugMemory.log("hand_detector_${label}_before_load")` right before the load;
  - call `com.example.facehandscanner.core.DebugMemory.log("hand_detector_${label}_after_load")` right after it succeeds.
- In `close()`, log `hand_detector_${label}_after_close` after the detector is closed.

## 3. `app/src/main/java/com/example/facehandscanner/core/HandDetectionCore.kt`
- Pass labels to the three `HandDetector(...)` constructions: `label = "guide"` for `guideDetector`, `label = "verification"` for `verificationDetector`, and `label = "auxiliary"` for `auxiliaryDetector`. Use named arguments. Do not change any other argument.

## 4. `app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt`
- In `debugMemoryLog(context, point)`, after the existing `Log.i(...)` line, add `com.example.facehandscanner.core.DebugMemory.log("face_$point")`. Keep the existing line.

## 5. `app/src/main/java/com/example/facehandscanner/camera/HandCameraPreview.kt`
Add `com.example.facehandscanner.core.DebugMemory.log(...)` calls at these points. Each is a single line; do not move other code.
- At the very start of the `DisposableEffect(` body, right after `val startupId = startupStartedAt`: `"hand_screen_open"`.
- In `openCamera2`, inside the `readyWatch` block where `logStartup("Camera2 เปิดกล้องแล้ว (ภาพแรก)")` is called: `"hand_camera_first_frame"`.
- A periodic idle log: create a `Runnable` named `memoryWatch` next to the existing `snapPump` declaration. It logs `"hand_idle"` every 5000 ms while `!disposed`, and is posted with `mainHandler.postDelayed(memoryWatch, 5000L)` only when `BuildConfig.DEBUG`. Remove it in `onDispose` with `mainHandler.removeCallbacks(memoryWatch)`.
- In `onDispose`, as the first line: `"hand_screen_dispose_start"`. As the last line, after `analyzer.close()`: `"hand_screen_dispose_end"`.

## 6. `app/src/main/java/com/example/facehandscanner/camera/CameraPreview.kt` (face screen)
- Add the same periodic idle log: a `Runnable` named `memoryWatch` that logs `"face_idle"` every 5000 ms while `!disposed`. Post it only when `BuildConfig.DEBUG`, next to where `stallWatch` was removed or next to `handler.postDelayed(watchdog,1000L)`.
- In `onDispose`: log `"face_screen_dispose_start"` first and `"face_screen_dispose_end"` last.
- `handler.removeCallbacksAndMessages(null)` already clears the runnable; keep it.

## Done when
- The code compiles. Claude runs the build.
- Each new call is guarded by DEBUG, either inside `DebugMemory.log` or at the post site.
- Nothing else is changed. List every file you changed and a one-line summary of each change in your final message.
