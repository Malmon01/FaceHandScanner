# TASK 2026-12-15: Face minimum size 0.60 → 0.75 (user approved "อนุมัติ A")

## Why
At arm's length the preview says READY, but the photo then fails "ภาพใบหน้ายังไม่ชัด".
- 12-09 data, 1/25 s exposure:

  | widthRatio | Passed sharpness |
  |---|---|
  | 0.60–0.70 | 3/22 |
  | 0.75–0.90 | 31/37 |

- Before clip (12-15): at arm's length 2 of 4 shots were rejected. Closer, 4/4 were saved.
- Evidence: `build/face-distance-20261215/`.

## Change (only these)
File: `app/src/main/java/com/example/facehandscanner/camera/FaceGuideGeometry.kt`
1. `MIN_WIDTH_RATIO = 0.60f` → `0.75f`. Replace the comment above it with a short one that gives the 12-15 reason and the data above.
2. `TARGET_WIDTH_RATIO = 0.72f` → `0.82f`. The target face, used by `faceTarget` and `eyeBandY`, must sit inside the READY range 0.75–0.95. Size is checked before centering, so at 0.72 the target would now read TOO_FAR. Add a short comment saying this.

Do not change anything else:
- `MAX_WIDTH_RATIO`
- `HEIGHT_MIN_TOLERANCE`
- `MAX_HEIGHT_RATIO`
- the slacks
- `FacePlacementRules`
- the messages
- `CaptureSizePolicy`

## Tests
- `app/src/test/java/com/example/facehandscanner/core/CaptureSizePolicyTest.kt` `sizeMinimumsAreComfortableAgain`: expect `0.75f`. Rename the test to `faceMinimumIsLargeEnoughToBeSharp`.
- Add one test to `FacePlacementGuidanceTest.kt` or `CaptureSizePolicyTest.kt`:
  - a centered square face at widthRatio 0.68 (the arm's-length case) → `TOO_FAR`
  - one at 0.80 → `READY`
  - Use the logged guide `Rect(106.2f, 288.7f, 574.8f, 921.3f)` as in `aSquareFaceCanAlwaysReachReady`.
- Fix any other existing test only if it hard-codes 0.60 or a size between 0.60 and 0.75 that is expected to be READY. Keep each test's intent.

## Rules
- Keep the file encoding (UTF-8) and line endings as they are.
- Rollback: `rollback/before-face-min-size-20261215/`
