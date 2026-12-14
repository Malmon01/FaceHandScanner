# TASK 2026-12-14: code clean-up from the audit (no behaviour change)

Approved by the user on 2026-12-14 ("เริ่มทำต่อเลย"). Source: [CODE_AUDIT_2026-12-14.md](../CODE_AUDIT_2026-12-14.md). Every item below was checked by Claude with a whole-tree search (main, debug, release, test, androidTest, XML). Nothing outside its own declaration uses it.

**Rule: no change to any decision, message, timing or log line, except item 9.**

## Delete
1. **Whole files** (`app/src/main/java/com/example/facehandscanner/camera/`):
   - `FaceAccessoryWorker.kt`
   - `GuidanceGate.kt`
   - `HandAutoCaptureGate.kt`
2. **`FaceCountRules.kt`:** class `FacePreviewBoxCompare`, with its KDoc line.
3. **`HandFrameAnalyzer.kt`:**
   - `internal object HandScanTiming { ... }`
   - `fun requestCapture()`
   - `internal fun verifySavedImageExperiment(...)`
   - the field `captureRequested`, with its two `captureRequested.set(false)` lines
   - the unused vars `nextSampleAtMs`, `previousSampleAtMs`, `skippedLiveFrames`, `lastSampleLogAtMs`, `lastTimingLogAt`, `lastFacingLogAt`
   - Keep `HandVerificationExperiment` if `verifyInternal` still uses it. Keep `captureBusy`.
4. **`app/src/main/java/storage/HandImageStore.kt`:** `saveVerifiedImage(...)` and `saveVerifiedPair(...)`, with their comment line "Compatibility paths". Remove any private helper that becomes unused only because of this.
5. **`HandCameraPreview.kt`:** `DebugHandSample.imageW` and `imageH`, and the two matching arguments where it is built (`result.imageWidth, result.imageHeight`).
6. **`FaceAnalyzer.kt`:** the parameter `meshFaceBox` and its KDoc line. Fix any caller that passes it by name.
7. **`ui/theme/Color.kt`:** `Purple80`, `PurpleGrey80`, `Pink80`, `Purple40`, `PurpleGrey40`, `Pink40`. Delete the file if nothing is left but the package line and imports.
   **`res/values/colors.xml`:** delete the file (all 7 colours are unused per lint).

## Fix
8. **`HandCameraPreview.kt:208`:** `BoxWithConstraints(` → `Box(`. Only this one call, since lint says its scope is unused. Keep the imports, because other calls in the file still use `BoxWithConstraints`.
9. **`CameraPreview.kt` (face), result log gap.** A shot first logged as `outcome=preview` and then rejected while saving got no reason line.
   - Keep a `var lastResultOutcome: String? = null` next to `resultLogged`, reset wherever `resultLogged` is reset to false.
   - In `logResult`, if `resultLogged` is already true, `outcome == "rejected"` and `lastResultOutcome == "preview"`, log one extra line `Log.i("FaceCount", CaptureResultLog.line("rejected_after_preview", SystemClock.elapsedRealtime()-shutterAtMs, countStep, processingScreenDue, reason))`, set `lastResultOutcome = "rejected_after_preview"`, then return.
   - Otherwise keep the old behaviour, and set `lastResultOutcome = outcome` when it logs.
10. **Always-true checks the compiler reports:**
    - `Camera2FaceCamera.kt` lines 566 and 569: remove only the redundant `ev != null &&` (ev is a non-null Float).
    - `FaceCaptureProcessor.kt:341`: remove only the redundant null check that the compiler marks "Condition is always 'true'" at column 140, so the logged text stays the same.
11. **Deprecated `quadraticBezierTo(` → `quadraticTo(`** (same arguments, same result) in `HandGuideOverlay.kt` (4) and `ScanInstructions.kt` (1).

## Not changed
- Test-only helpers covered by tests: `FaceHairCoverRules`, `FaceLookAtLensGate`, `HandSnapCaptureGate`, `phaseChanged`, `eyeBandY`, `confirmsHeadCover`, `hatLayout`, `CameraIssue.fromState/captureText`, `DeviceTier.faceParserThreads`.
- `FaceSegmentation.BACKGROUND` (documents the label map).
- `FaceHatParsingRules.centroidY`.
- Library versions.

## Checks (Claude)
- Unit tests, release compile, debug and release builds, `lintDebug` with 0 errors.
- Compiler: no new warnings, and the 3 always-true and 5 deprecated warnings are gone.
- Replay of the 301 kept palm stills (`HandStillReplayDeviceTest`) must match `build/mediapipe-16kb-20261214/after.jsonl` exactly.

## Rollback
`rollback/before-cleanup-20261214/` (all touched files). Deleted files are also in git history (commit 2e1a4cc).
