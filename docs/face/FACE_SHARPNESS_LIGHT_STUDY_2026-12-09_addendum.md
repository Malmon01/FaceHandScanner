# Face sharpness study, addendum: bright room with a white wall behind (2026-12-09)

New set: 18 photos with a score, labelled by the user (14 sharp, 2 blurry, 2 unsure). Labels are in `build/face-sharpness-light-20261208/bright/labels.json`.

- **6 sharp photos were rejected as "not sharp"** (scores 261–294). The face was darker (mean 100–118) because a bright white wall behind made the camera expose for the wall.
- Combined with the 12-08 data: 49 sharp and 17 blurry photos, excluding "unsure" and DF30.

| Rule | Sharp rejected | Blurry passed | Total errors |
|---|---|---|---|
| Current: 96×96 score ≥ 300 | 6/49 (all from today) | 4/17 (305, 329, 347, 368) | 10 |
| lap192 ≥ 105 (suggested 12-08) | 9/49 | 0/17 | 9 |
| lap192 ≥ 100 | 4/49 | 1/17 | 5 |
| **lap192 ≥ 94** | 1/49 | 2/17 | **3** |
| **lap192 ≥ 90** | **0/49** | 3/17 (lap192 90, 94, 101) | 3 |

- The 12-08 suggestion of about 105 would have rejected 9 sharp photos. The margin warning was right, so do not use 105.
- lap192 at 90–94 is better than the current rule on both sides. But blurry (90–101) and sharp (94–108) photos still overlap, and mild blur cannot be fully separated by any measure tried.
- Not tested: a truly dim room, other people, other phones, the back camera.
