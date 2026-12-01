# Face capture update — 2026-11-02

- Debug now skips the optional post-capture FaceOcc gate by default. The model and diagnostic tools remain available. Enable it in comparison builds with `./gradlew.bat -PfaceOccJpegEnabled=true :app:assembleDebug`. Release keeps FaceOcc disabled regardless of this property.
- The existing Debug joint eye-detail check stays enabled independently of FaceOcc. Other face, exposure, sharpness, accessory and JPEG hand checks retain their thresholds and rejection behavior.
- Only joint positive evidence (valid HHC hat score >= 0.65 and raw parser hat area >= 2%) enables the confirmed hat/head-cover rejection wording. Uncertain evidence keeps the existing wording. Eye and model failure priority remains unchanged.
- Debug capture traces include `hand_jpeg_near_geometry` for a rejected hand: face-margin versus guide-oval zone, hand index, normalized bounds, viewport and input dimensions. Geometry decisions are unchanged. `faceocc_jpeg_policy` records the active FaceOcc policy on photos reaching that stage.
- RAM session-unloading policy remains pending; no 2 GB support or device speed improvement has been measured by this change.

Original files: `rollback/before-faceocc-switch-head-message-25691102-202218/`.

Local validation: `:app:testDebugUnitTest` passed 383 tests across 59 suites (0 failures/errors/skips); `:app:assembleDebug` and `:app:compileReleaseKotlin` succeeded offline. Generated Debug and Release BuildConfig both have `FACE_OCC_JPEG_ENABLED=false` with the default settings. APK: `app/build/outputs/apk/debug/app-debug.apk`.

Device checks still needed: clear and moderately tinted glasses with visible eyes, opaque lenses, bare face, hat/head covering, and a hand in the dark area near the chin. Compare warm capture time and resident memory on the same device; the earlier 4.5-second FaceOcc estimate is historical, not a new measurement.
