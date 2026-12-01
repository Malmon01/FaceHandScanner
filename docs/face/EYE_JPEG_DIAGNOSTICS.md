# One-shot eye/clear-glasses diagnosis

Debug only. This does not change any face/eye/accessory thresholds or accept a rejected photo. Release has a no-op implementation. Original files are backed up under `rollback/before-eye-jpeg-evidence-20261103/`.

The recorder captures **one** exact pre-crop/pre-rotation camera JPEG only when all are true:

- An explicit marker exists at app-private `cache/face_eye_evidence/arm`, created within the last 30 minutes.
- The current capture trace is enabled and the save permit has not been cancelled at entry.
- The final eye merge rejects with `FEATURE_EYES_UNAVAILABLE`, accessories are CLEAR and parser eye visibility is READY. Ordinary closed-eye/UNCLEAR failures do not consume the marker.

The evidence goes to `cache/face_eye_evidence/latest/capture.jpg` and `result.json`, separately from usable `files/face_captures`. No upright PNG or additional bitmap is retained. The pair is bounded to one latest case, JPEG <=24 MiB, and rearming replaces only that pair. A matching SHA256 in the metadata must be verified when exporting. Android may evict the cache; export promptly after the event.

Metadata contains capture ID, raw dimensions, rotation, viewport, timestamps, ML Kit/attribute eye scores, parser result, direct-detail flag, eye points and policy/profile identifiers. Replay must apply the recorded rotation and viewport rather than treating the raw JPEG as already upright. The PNG shown by the preview and compressed video are not substitutes for the original JPEG.

Arm just before the clear-glasses test, using ADB against the intended connected device:

```powershell
adb -s DEVICE_SERIAL shell "run-as com.example.facehandscanner sh -c 'mkdir -p cache/face_eye_evidence && touch cache/face_eye_evidence/arm'"
```

Keep Logcat and screen recording. A recorded case logs `stage=eye_jpeg_evidence status=captured` with the same capture ID as the rejection. Unarmed runs create no evidence folder and do not save rejected photos. Export `capture.jpg` with a binary-safe ADB exec-out stream, then verify `inputSha256` from `result.json`; PowerShell text redirection is not safe for JPEG bytes on all versions.

Next: review both eye regions of the exact rejected JPEG before changing the clear-glasses fallback. Keep open-face, real closed-eye, one-eye-closed, hair/glare and opaque-lens negative checks. No claim that the clear-glasses false rejection is fixed is made by adding this recorder.

Validation on 2026-11-03: 390 JVM tests passed; Debug APK and Release Kotlin compiled. On the connected M2006C3MT, `FaceEyeEvidenceDeviceTest` verified exact JPEG bytes, matching SHA256/capture ID, no unarmed recording, and one-shot behavior in an isolated cache. `FaceJpegRegressionDeviceTest` replayed the existing real closed-eye JPEG twice and rejected both for an eye rule with no usable test captures left behind. AndroidJUnitRunner reported `OK (2 tests)`. This validates recording and regression behavior, not a fix to the clear-glasses decision.
