# TASK 2026-12-15: The ear is read as a hand. Ignore implausibly small hands (user approved "อนุมัติแก้หู")

## Why
After the face minimum size went to 0.75, 5 of 8 face shots on the Tecno were rejected with "กรุณานำมือออกจากบริเวณใบหน้า", although no hand was in view.
- The MediaPipe hand detector returned a tiny 21-point hand on the right ear.
- Compare the hand box's longer side (px) with the face box width (px):
  - ear: 0.22–0.25
  - real hands near the face (5 logged cases, 11-18 to 11-25): 0.71–1.24
- Evidence: `build/face-min-size-20261215/` (after_logcat.txt, rejected/hand_box.png).

## Change
### 1. `app/src/main/java/com/example/facehandscanner/camera/FaceHandRules.kt`
- Add `const val MIN_HAND_TO_FACE_RATIO = 0.45` with a short comment giving the reason and the numbers above.
- In `assess`, add an optional last parameter `onIgnored: ((String)->Unit)? = null`.
  - Put it after `onNear` and keep `onNear` the trailing lambda that existing callers use. If the order breaks the trailing-lambda call in FaceCaptureProcessor, call with named arguments there.
- Inside the hand loop, before the face-margin check, compute in **pixels**:
  - `handW = (maxX - minX) * scan.width`
  - `handH = (maxY - minY) * scan.height`
  - `faceW = (face.right - face.left) * scan.width`
- If `maxOf(handW, handH) < MIN_HAND_TO_FACE_RATIO * faceW`:
  - call `onIgnored` with `"handIndex=$i handBox=${handW}x${handH}px faceW=${faceW}px ratio=… min=0.45"`
  - `continue`, so this hand is skipped for both the face-margin and guide-oval checks
- When every hand is skipped, the result is CLEAR with the reason `"detected_hands_outside_face_vicinity"`. The existing final return already does this when the hands list is non-empty, so keep it.
- Do not change:
  - the other checks
  - the validation of landmarks (size 21, finite, more than 2 hands → UNAVAILABLE). This runs first, as now.
  - `MARGIN_RATIO`
  - `touchesOval`
  - `live`
  - `FaceHandJpegGate`

### 2. `app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt` (around line 242)
- Pass `onIgnored` so that it logs `trace?.event("hand_jpeg_ignored_small") { "$detail input=${image.width}x${image.height}" }`.
- No other change. `CameraPreview.kt:181` keeps calling `assess(scan, face, guide)` and gets the same filter.

### 3. Tests: `app/src/test/java/com/example/facehandscanner/camera/FaceHandRulesTest.kt`
- The helper `hand(x,y)` currently puts all 21 points on one spot, a zero-size hand that the new rule would ignore.
  - Change it to a realistic-size hand centred on (x, y): spread the 21 points over ±0.06 in x and y, e.g. a 5×5 grid pattern or a simple deterministic layout.
  - Keep every existing test's intent and expected result.
  - If a test needs exact point placement (segment crossing, palm covering, mirror/quarter turn), make sure its hand is still ≥0.45 × face width. Use explicit coordinates where needed.
- Add 2 tests:
  - `earSizedHandOnFaceEdgeIsIgnored`: use the logged ear case.
    - scan 1200×1600
    - face `Box(0.30916666666666665, 0.34, 0.7008333333333333, 0.738125)`
    - guide `Box(0.165, 0.16081249237060546, 0.835, 0.8391874694824218)`
    - the 21 logged points (listed below)
    - Expect CLEAR, `onIgnored` called once, and `onNear` never called.
  - `realHandSizeNearFaceIsStillBlocked`: scale the same 21 points about point 0 so the hand box's long side is 0.75 × face width. Expect NEAR.
- Logged ear landmarks (x,y), index 0..20:
  0.6789182,0.5517008 0.6895878,0.5314092 0.6974016,0.5129146 0.7029533,0.5011241 0.7067516,0.4982960 0.6944226,0.5248258 0.6960745,0.5118789 0.6991221,0.5043580 0.7005692,0.5015827 0.6926199,0.5367482 0.6921297,0.5295811 0.6919846,0.5244741 0.6903296,0.5217640 0.6898471,0.5500961 0.6876437,0.5520717 0.6858132,0.5496581 0.6840864,0.5460477 0.6884660,0.5636509 0.6851238,0.5712717 0.6827670,0.5690708 0.6827887,0.5634107

## Rules
- Keep the file encoding (UTF-8) and line endings.
- Do not run gradle.
- Rollback: `rollback/before-face-ear-hand-20261215/`
