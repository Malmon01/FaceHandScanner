# TASK 2026-12-14: log the reject reason in Release builds (face and palm)

Approved by the user on 2026-12-14 ("เริ่มศึกษาแล้วทำ").

## Why
- Release keeps no rejected photo and no sidecar (debug only, by design for privacy).
- Release already logs `FaceCount event=result outcome=...` and `HandCount event=result outcome=...`, but not **why** a shot was rejected. On 2026-12-09 five Release face rejects could not be explained (WORK_LOG).
- The on-screen message is the reason the user saw. It holds no personal data (no image, coordinates, scores or names), so it can go to logcat.

## Change
1. New file `app/src/main/java/com/example/facehandscanner/camera/CaptureResultLog.kt`, pure Kotlin, no Android types:
```kotlin
/** 2026-12-14: one result line per shot, in all builds. The reason is the on-screen message only. */
internal object CaptureResultLog {
    fun line(outcome: String, sinceShutterMs: Long, countStep: Int, processingScreen: Boolean, reason: String?): String {
        val base = "event=result outcome=$outcome sinceShutterMs=$sinceShutterMs countStep=$countStep processingScreen=$processingScreen"
        val clean = reason?.replace(Regex("\\s+"), " ")?.trim()?.replace("\"", "'")?.take(300)
        return if (clean.isNullOrEmpty()) base else "$base reason=\"$clean\""
    }
}
```
2. `CameraPreview.kt` (face):
   - `fun logResult(outcome: String)` becomes `fun logResult(outcome: String, reason: String? = null)` and logs `Log.i("FaceCount", CaptureResultLog.line(outcome, SystemClock.elapsedRealtime()-shutterAtMs, countStep, processingScreenDue, reason))`.
   - In `fun reject(text: String)`, call `logResult("rejected", text)`.
   - No other call changes.
3. `HandCameraPreview.kt` (palm), in `finishCapture`: the existing `Log.i("HandCount", ...)` uses `CaptureResultLog.line(outcome, SystemClock.elapsedRealtime() - shutterAtMs, countStep, processingScreenDue, if (outcome == "rejected") message else null)`.
4. The existing text before `reason=` must stay exactly the same, so old log readers still work.

## Tests: `app/src/test/java/com/example/facehandscanner/camera/CaptureResultLogTest.kt`
- no reason: equals the old line exactly (`event=result outcome=saved sinceShutterMs=1530 countStep=2 processingScreen=false`).
- Thai reason: ends with `reason="ภาพถ่ายจริง: หันฝ่ามือเข้าหาแสง ไฟอยู่ด้านหลังมือทำให้ฝ่ามือมืด"`.
- a newline and double spaces become one space; a `"` becomes `'`.
- a blank reason gives the line without `reason=`.
- a 400-character reason is cut to 300.

## Not changed
Pass/fail decisions, messages, timing, debug-only photo keeping. No photo or file is written in Release.

## Rollback
`rollback/before-release-reason-log-20261214/` (CameraPreview.kt, HandCameraPreview.kt); delete `CaptureResultLog.kt` and its test.
