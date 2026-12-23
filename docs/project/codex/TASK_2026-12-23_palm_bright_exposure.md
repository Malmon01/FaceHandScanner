# TASK 2026-12-23: front camera, very bright palm: take the photo at EV -1

User approved 2026-12-23. Evidence: WORK_LOG "Very bright palm, exposure test done". Use apply_patch only. Do not run Gradle, adb or git. Do not edit docs/. ASCII only; do not touch lines with Thai text. No acceptance limit changes.

1. New `app/src/main/java/com/example/facehandscanner/camera/HandPhotoExposure.kt`:
```kotlin
package com.example.facehandscanner.camera

/** 2026-12-23 (user approved): the front camera barely lowers exposure for a very bright palm and its lines wash out. */
internal object HandPhotoExposure {
    const val BRIGHT_PALM_EV = -1f

    /** Compensation for the photo from the palm brightness just before it; an unreadable palm changes nothing. */
    fun photoEv(isFront: Boolean, reading: HandBacklightReading?): Float =
        if (isFront && reading != null && reading.region == "landmarks" &&
            reading.palmMedian >= HandCaptureFailureExplanation.BRIGHT_PALM_MEDIAN) BRIGHT_PALM_EV else 0f
}
```
2. `core/Camera2Rules.kt`, `aeCompSteps` (line 27): accept negative EV. Return 0 for `ev == 0f` instead of `ev <= 0f`; at the end return `if (ev > 0f) steps.coerceAtLeast(0) else steps.coerceAtMost(0)`. Nothing else changes.
3. `camera/Camera2FaceCamera.kt`:
   - line 562: `val ev = if (debugFile) readAeCompEv() ?: 0f else boostEv`
   - the three tests `steps > 0` (in `startPhoto`) and `aeCompSteps > 0` (in `captureStill` and `finishPhoto`) become `!= 0`.
4. `camera/HandCameraPreview.kt`:
   - directly before `fun shoot() {` (about line 1568) add `var photoEv = 0f`
   - `cam2.takePhoto(null) { bytes, w, h, ts, reason ->` becomes `cam2.takePhoto(null, photoEv) { bytes, w, h, ts, reason ->`
   - directly after the line `if (preShot == null) { tiltDone = true; tiltRejected = false; shoot(); return }` add:
```kotlin
                // 2026-12-23 (user approved): a very bright palm on the front camera is photographed one stop darker.
                runCatching {
                    val points = latest.handPoints.singleOrNull()?.takeIf {
                        latest.viewSpace && latest.imageWidth == preShot.width && latest.imageHeight == preShot.height
                    }
                    val reading = HandBacklightRules.measure(preShot, points)
                    photoEv = HandPhotoExposure.photoEv(lensFacing == LensFacing.FRONT, reading)
                    Log.i("HandPhotoExposure", "event=decide ev=$photoEv palmMedian=${reading?.palmMedian} region=${reading?.region}")
                }.onFailure { Log.w("HandPhotoExposure", "event=failed", it) }
```
5. `app/src/test/java/com/example/facehandscanner/core/Camera2RulesTest.kt`: in `aeCompensationEvMapsToClampedSteps` replace the `-1f` line with `assertEquals(-6, Camera2Rules.aeCompSteps(-1f, 1, 6, -12, 12))` and add `assertEquals(-10, ...(-1f, 1, 10, -20, 20))`, `assertEquals(-12, ...(-5f, 1, 6, -12, 12))`, `assertEquals(0, ...(-1f, 1, 6, 0, 0))`, `assertEquals(0, ...(0f, 1, 6, -12, 12))`.
6. New `app/src/test/java/com/example/facehandscanner/camera/HandPhotoExposureTest.kt`: front, median 190 -> -1; front 189 -> 0; back 220 -> 0; null -> 0; region "centre" with 220 -> 0.
