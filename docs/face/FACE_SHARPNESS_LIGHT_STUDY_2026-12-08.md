# Face sharpness: light dependence and alternative measures (2026-12-08)

Offline study only. No app code changed.

## Data
- 50 labelled app photos (Tecno, front camera): DATA_FIRST 12-04 (16 sharp, 7 blurry) + face-sharpness set 11-30 (19 sharp, 8 blurry).
- Excluded: "unsure" labels, non-blur rejects, two 11-30 shots with no face box, DF30 (labelled blur+glare, scores 1066 on every measure; glare dominates).
- Face box and rotation from the app's own eval trace / manifest. The page reproduces the app score on all 51 photos (within 1).
- Tool: `build/face-sharpness-light-20261208/measure.html` (browser canvas), results `results.csv`, input `items.json` (`prep.py`).

## Result (35 sharp vs 15 blurry)

| Measure | AUC | Sharp lost if all blur rejected | Blur passing if all sharp kept | Corr. with brightness (sharp only) |
|---|---|---|---|---|
| **Same Laplacian variance, 192×192 sample (lap192)** | **0.996** | **1/35** | 2/15 | 0.36 |
| Current score (96×96) | 0.992 | 2/35 | 3/15 | 0.61 |
| Laplacian variance 384×384 | 0.990 | 4/35 | 2/15 | 0.17 |
| Divided by contrast (std²) | 0.987 | 7/35 | 1/15 | 0.37 |
| Divided by brightness (mean²) | 0.979 | 6/35 | 5/15 | -0.53 |
| Re-blur (Crété-Roffet 2007), 192 | 0.975 | 3/35 | 6/15 | 0.15 |
| Noise-corrected, ÷std² | 0.973 | 12/35 | 2/15 | 0.48 |
| Edge width (Marziliano-style) | 0.92 | 14–24/35 | 3–7/15 | 0.2–0.5 |

- The current score does rise with face brightness (rank corr. 0.61 on sharp photos).
- But the brightness range here is narrow (face mean 106–150). There is no dim-light photo, so "independent of light" cannot be proven with this data.
- Contrast/brightness normalisation did not separate better (matches the 11-30 eye-region study).
- **lap192**: the same formula, sampled at 192×192 instead of 96×96, keeps finer detail.
  - Threshold set on one set and tested on the other: around 105 catches every blurry photo in both sets, including 305/347/329/368 which pass today.
  - It loses DF16, which the user labelled "blurry but still clear".
  - The gap between the highest blurry (101) and the next sharp (111) is only ~10%, from 50 photos.

## Not tested
- Dim light, other phones, other people, back camera.
- Live preview gate (only the captured-photo check was studied).
