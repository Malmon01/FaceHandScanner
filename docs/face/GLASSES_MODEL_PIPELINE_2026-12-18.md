# D3 glasses model: training pipeline ready (2026-12-18)

**Status:** the pipeline runs end to end on the PC and the phone. **The model is not good enough to use. Nothing is in the app.**

## What was built (PC only)

- **Tools:** a separate Python environment at `C:\Users\Gaming\.venvs\d3`, CPU only. It has torch 2.16+cpu, onnx 1.23, onnxruntime 1.32, mediapipe 1.4 and scikit-learn.
- **[prepare.py](../../tools/glasses_model/prepare.py)**
  - Reads labelled photos: the 11-24 rule-B manifest and/or a pull of the phone's `files/glasses_labels/`.
  - Finds the eyes with the app's own `face_landmarker.task`. It tries all 4 rotations, so raw camera JPEGs need no rotation rule.
  - Cuts a 64×64 crop per eye, centred a little above the eye so the upper lid is included. The left crop is mirrored.
  - Output: `.npz` + contact sheet.
- **[train.py](../../tools/glasses_model/train.py)**
  - **Teacher** (PC only): DINOv2 ViT-S/14 frozen, plus logistic regression.
  - **Student** (the only candidate for the app): a small CNN on both eye crops, with 72,593 parameters. It trains on the labels plus the teacher's soft scores, with exposure, contrast, shift, blur and eye-swap augmentation.
  - Every score holds out a whole group: a person, or a shooting session while there is only one person.
  - `--export` writes ONNX.
- **Device bench:** `GlassesStudentBenchDeviceTest` (androidTest, measurement only). It loads `files/glasses_student.onnx` pushed by adb, with the same session options as `FaceAccessoryClassifier`.

### Licences
- DINOv2 code and weights: Apache-2.0. Checked in the official repo: the `LICENSE` file is Apache-2.0, and the README says "DINOv2 code and model weights are released under the Apache License 2.0".
  - The non-commercial licences in that README cover only the separate XRay-DINO and Cell-DINO models, which are not used.
  - DINOv2 never ships; it only helps train on the PC.
- The student is trained from scratch on our own photos and has no pretrained weights.
- MobileNet/ImageNet weights were **not** used: their training-data terms for commercial use are unclear.

## Results on what we have (40 photos, 1 person)

The data is the rule-B set: 23 clear and 17 not clear, all the user. The score holds out one shooting session at a time: A = 8, C = 20, D = 12.

| | correct | not-clear caught | clear wrongly rejected |
|---|---|---|---|
| Current app rule (11-24) | 33/40 | — | — |
| Teacher (DINOv2) | 27/40 | 7/17 | 3/23 |
| Student (small CNN) | 29/40 | 9/17 | 3/23 |

**This is expected and is not a verdict on the method.**
- When a session is held out, the model has seen only 20–32 photos of one face, so it cannot learn the faint-reflection cases.
- The faint lid reflections (D15, D17) and the soft eyes (C02, C04, D16, D18) are missed by both, just as by the current rule.
- What this run proves: the crops, training, held-out scoring, ONNX export and phone run all work.

Evidence: `build/glasses-model-20261218/` holds `pairs40_sheet.png` (crops; red = not clear), `result40.json` and `student.onnx`.

## Phone cost of the student (Tecno Spark 40, 3 runs each)

| | Measured | Target |
|---|---|---|
| File size | 287 KB | ≤ 1 MB ✅ |
| Session load | 18–35 ms | — |
| One check (two eyes) | median 2.9–4.3 ms, max 5.8 ms | ≤ 50 ms ✅ |
| Native heap added | 1.6–2.7 MB | ≤ 10 MB ✅ |
| Process PSS added | 10–14 MB | ≤ 10 MB ⚠️ upper bound |

About the PSS figure:
- It was measured in a separate test process, with only the runtime loaded first. It therefore also counts runtime code pages that the app has already paged in for FaceAttribNet.
- The real added cost inside the app has not been measured yet. Measure it before any app change.
- Turning off the memory arena saved about 1 MB of native heap and did not change speed.

The 2 GB-RAM rule (user, 12-18): the student fits easily. Low-end phones were not measured. Expect them to be several times slower than the Tecno, which would still be well under 50 ms; this is unconfirmed.

## What is needed before this can help

1. **Photos from other people.** Aim for 200–300 labelled glasses photos, with both clear and not-clear shots, from as many people and lighting conditions as possible.
2. **A person code in the label mode.** Without it, held-out scoring can only group by session, so near-duplicate shots of the same person inflate the score. This is a small debug-only app change and needs approval.
3. **Pull and run:**
   ```
   adb exec-out run-as com.example.facehandscanner tar -cf - files/glasses_labels > labels.tar
   python tools/glasses_model/prepare.py --task app/src/main/assets/face_accessories/face_landmarker.task --manifest build/ruleb-set-20261124/manifest.txt --labels <unpacked>/files/glasses_labels --skip 20261218_130242_427_rot270 20261218_132216_329_rot270 --out pairs.npz --sheet sheet.png
   python tools/glasses_model/train.py --data pairs.npz --export student.onnx --json result.json
   ```
   Run Python from `C:\Users\Gaming\.venvs\d3\Scripts\python`. The two `--skip` stems are the 12-18 button test shots.
4. **Gate before any app change:** the student must beat the current rule on held-out *people*, without raising wrong rejects of clear photos. Then measure in-app RAM on the Tecno and on a low-end phone.
