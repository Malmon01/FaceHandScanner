# TASK 2026-12-23: do not save a palm photo with the lamp behind the hand

User approved 2026-12-23. On 291 archived palms, 4 of 181 saved ones have a lamp behind the hand: dark palm, faint lines, lamp reflections across the palm. `HandBacklightRules` already measures this but only picks the message of a photo that failed for another reason. Now it must also stop a photo that passed. Thresholds (`MIN_CLIPPED_PERCENT` 1.0, `MAX_PALM_MEDIAN` 110) do not change.

Use apply_patch only. Never type or change Thai; anchor patches on ASCII lines. Edit only these files (`app/src/main/java/com/example/facehandscanner/camera/` and its test folder):

1. `HandBacklightRules.kt`: directly before `internal data class PalmBounds`, add
   `/** 2026-12-23: also stops a photo that passed every other check. An unreadable measurement does not block. */`
   `fun rejectsPassed(reading: HandBacklightReading?): Boolean = reading != null && isBacklit(reading)`
2. `HandCameraPreview.kt`, in `onCaptureVerification`: directly before the line `val actualSide = frame.handSides.singleOrNull()` add
   - `val passedBacklight = runCatching { HandBacklightRules.measure(image, frame.handPoints.singleOrNull()) }.getOrNull()`
   - a `Log.i("HandBacklight", ...)` line in the same format as the existing one above it, with `status=${verification.status}`, clipped, palmMedian, region, and `rejected=${HandBacklightRules.rejectsPassed(passedBacklight)}`; when the reading is null log `reading=null`
   - `if (HandBacklightRules.rejectsPassed(passedBacklight)) { finishCapture(<same prefix expression as the existing hint call>); return@captureResult }`
   The message must be the same as the existing hint: to avoid typing Thai, first extract the existing `"...: $it"` string is NOT allowed; instead write `finishCapture("PREFIX_PLACEHOLDER" + HandBacklightRules.HINT)` exactly. Claude replaces the placeholder.
3. `HandBacklightRulesTest.kt`: add one test: `rejectsPassed` is true for `synthetic(100, 10)`, false for `synthetic(100, 0)`, `synthetic(110, 10)` and null.

Do not run Gradle, adb or git. Do not touch docs/.
