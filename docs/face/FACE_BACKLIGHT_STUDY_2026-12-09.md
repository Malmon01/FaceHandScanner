# Face backlight: research and options (2026-12-09)

## Problem
The current BACKLIT rule (11-23) rejects when the background is brighter than the face mean, the face spread p90−p10 is under 70, and face p90 is under 145. Today it rejected 6 white-wall shots whose faces are clearly visible.

On-phone photos that were rejected as BACKLIT (`build/face-backlit-20261209/`, `light_all.csv`, `sheet.jpg`):

| Scene | Face mean | Background | bg/face | Spread | p90 |
|---|---|---|---|---|---|
| Window behind (11-25/26) | 107–112 | 157–175 | 1.44–1.60 | 39–66 | 127–138 |
| Ceiling tube behind, F9 labelled fail (12-04) | 112–113 | 167–169 | 1.49–1.51 | 42–50 | 132–133 |
| Ceiling light + glasses (12-01) | 111–113 | 158–161 | 1.41–1.43 | 39–40 | 129–132 |
| White wall (12-09, faces visible) | 109–114 | 148–159 | 1.32–1.40 | 47–66 | 130–144 |

The face's own numbers (spread, p90) overlap across all four scenes. Only the background-to-face ratio separates the white wall from the window/F9 sets. On its own that ratio would reject 16 photos that currently pass, so it only works as an extra condition on the existing rule.

## What standards and vendors do (sources checked 12-09)
- **ISO/IEC 29794-5:2025 / OFIQ (BSI reference implementation):** These judge the face's own lighting: illumination uniformity, luminance moments, under/over-exposure and dynamic range. They do not use "background brighter than face". The standard sets **no thresholds**; ISO/IEC AWI 25722 is expected to recommend them. OFIQ's FAQ says the exposure measures will be revised in OFIQ-2, and a 2025 study found luminance mean varies with skin tone.
- **ICAO portrait guidance:** Lighting should be uniform on the face and background, with no shadows. This is meant for studio passport photos and is stricter than a selfie needs.
- **Regula Face SDK:** Checks shadows on the face (recommended 0–0.5) and too dark / too light. Background uniformity is a separate check for document photos.
- **Unico capture guide:** Lists light behind the person as a defect: the front light must be enough to show the face clearly.
- **Sumsub / VIDA / AWS Liveness:** Give general "well-lit, face clearly visible" guidance with real-time feedback. None published a backlight threshold.
- **Camera side:** Android lets the app meter exposure on the face (`CONTROL_AE_REGIONS`; this app already does since 11-25). It also lets the app add exposure compensation (`CONTROL_AE_EXPOSURE_COMPENSATION`, not yet used). CameraX 1.4 adds screen flash (`FLASH_MODE_SCREEN`) for the front camera in low light. Whether it helps against backlight has not been tested.

## Options
- **A. Add a ratio condition to the current rule:** reject BACKLIT only when bg/face ≥ 1.45. On this data, the white wall (≤1.40) and 12-01 (≤1.43) pass, while F9 and 4 of 5 window shots (1.49–1.60) still fail. The margin is thin and comes from one person, one phone and one home.
- **B. Camera fix:** when the face is darker than the background, raise exposure compensation before shooting so the face is brighter. This removes the cause instead of loosening the check. It needs a prototype and live tests, and the background may clip to white.
- **C. Judge the face only (OFIQ-style):** this matches the standards. On our numbers it would also pass the window shots, because their faces are lit about the same as the white-wall faces. That is a policy choice.
