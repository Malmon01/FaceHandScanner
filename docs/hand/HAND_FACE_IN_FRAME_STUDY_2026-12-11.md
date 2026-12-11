# Study: should the face be in frame when capturing the palm? (2026-12-11, no code changed)

The user asked whether a face may appear while the palm is captured, or whether it should be removed.

## What the app does today (code + Tecno clips)
- **Face detection:** the palm screen does not detect faces at all.
  - `FaceHandGuard` runs the other way round: it checks for hands in face photos.
- **Saved files:** two files are saved (`app/src/main/java/storage/HandImageStore.kt`, `saveVerifiedCrops`):
  - the hand crop (`PalmImageCropper.cropHand`)
  - the palm crop (`PalmImageCropper.crop`)
  - Both are widened to a short side of at least 720 px (`CaptureSizePolicy.widenCrop`).
  - The full photo is not kept in Release.
- **Where a face can come from:** with the front camera, users hold the hand in front of their face.
  - The live preview often shows the face around the hand. See the end of `build/release-check-20261211/clip.mp4` (2:35) and `build/palm-roll-gate-20261211/strip.jpg` (0:30, 0:59).
  - The hand crop can include part of the face when the hand is small and the crop is widened to 720 px.
  - Not measured: how often a saved hand crop actually contains a face. Release files cannot be pulled with `run-as`.
- **Palm crop:** this is the region the matcher uses. It is the palm area only, so a face is unlikely there.

## What the sources say
- **Thai PDPA:** biometric data is sensitive personal data (Section 26). Processing it needs explicit consent or another listed basis. [pdpathailand.com §26](https://pdpathailand.com/pdpa/content_eng/article26_eng.php), [Chambers 2026](https://chambers.com/practice-guides/guides/data-protection-privacy-2026/thailand/law-and-practice)
- **Collect only what is needed:** collection must be limited to the extent necessary for the lawful purpose (Section 22). Over-collection can be fined up to THB 3 million (Section 83). [DataGuidance](https://www.dataguidance.com/opinion/thailand-pdpa-key-principles-part-one), [LawPlus](https://www.lawplusltd.com/wp-content/uploads/kalins-pdf/singles/personal-data-protection-law-of-thailand-limitations-to-collection-use-and-disclosure.pdf)
  - Unconfirmed: the exact official wording of Section 22 was not read.
- **GDPR, by analogy:** the UK ICO asks controllers to show that biometric use is targeted and proportionate. [ICO biometric guidance](https://ico.org.uk/media/for-organisations/uk-gdpr-guidance-and-resources/lawful-basis/biometric-data-guidance-biometric-recognition-1-0.pdf)
  - The EDPB (law-enforcement guidelines, not GDPR) says footage that is not relevant should be removed or anonymised, for example by blurring. [EDPB 05/2022](https://www.edpb.europa.eu/system/files/2022-05/edpb-guidelines_202205_frtlawenforcement_en_1.pdf)
  - No source was found that addresses a face captured only as background in a palm app.
- **Palm recognition practice:** smartphone palmprint systems extract a palm ROI from landmarks or finger valleys and discard the rest. Background clutter is treated as noise to remove. [Mobile contactless palmprint (arXiv 2401.08111)](https://arxiv.org/pdf/2401.08111), [Contactless palmprint survey](https://www.researchgate.net/publication/362270359_Contactless_Palmprint_Recognition_System_A_Survey)
  - One thesis keeps palm images only in memory and discards them right after ROI extraction. [Lund thesis](https://lup.lub.lu.se/student-papers/record/9005550/file/9005553.pdf)
  - Amazon One's phone enrolment photographs only the palm and does not use raw images to identify people. [Amazon One FAQ](https://aws.amazon.com/one/faqs)

## Conclusion
- **Face on screen during capture:** acceptable. It is a live preview only and is not saved.
  - Telling users to keep the face out of the camera would block many normal front-camera shots and add friction, for no matching benefit.
- **Face in a saved file:** it should not be there. The palm file is the purpose, and a face is extra sensitive data (Section 22 minimisation, and Section 26 if it is ever processed for identification).
- **Not legal advice:** the product owner and legal should confirm.

## Options
| Option | What | Effect on users | Risk |
|---|---|---|---|
| **A. Mask the face in saved crops** (recommended) | After the photo passes, run the face detector already in the app on the hand crop. If a face box is found, fill it (solid or blur) before saving. The palm crop stays as is. | None | A missed detection leaves a face. A box that overlaps the hand could cover fingers, so mask only outside the hand landmarks. |
| B. Reject the shot when a face is inside the hand crop | Message: "ยกมือออกห่างจากใบหน้า" | Frequent with the front camera | Friction, and slower capture |
| C. Save the palm crop only, drop the hand crop | Smallest data | None | Conflicts with the P'Off rule to save hand and palm files (11-12). Needs P'Off. |
| D. Leave as is | — | None | A face can be saved in the hand file |

## Before any fix
1. Measure how often it happens. In a debug build, run the face detector on each saved hand crop and log `faceInHandCrop=true/false` over about 20 normal shots.
2. Record a "before" clip: hold the hand in front of the face, take a shot, and open the "ภาพมือ" tab.

## Measurement (2026-12-11 afternoon): all 242 saved hand crops on the Tecno
Evidence: `build/face-in-hand-20261211/` (`sheet_0..4.jpg` numbered, `index.txt`, `uncertain.jpg`, `palms_face.jpg`). Checked by eye.

| What is in the hand crop | All 242 (11-20 → 12-11) | 12-11 front-camera shots only (26) |
|---|---|---|
| Clear face: eyes, nose or mouth (#224, 232, 235, 236) | 4 (1.7%) | 4 (15%) |
| Part of the head only: ear, hair or cheek (#3, 49, 79, 166, 168, 223, 237, 239, 240) | 9 (3.7%) | 4 (15%) |
| No face | 229 | 18 |

**New finding:** in all 4 clear cases the **palm crop also shows the face**, with eyes and nose visible between and behind the fingers. The palm crop is widened to 720×720 and the face sits right behind the hand. So "the palm file has no face" was wrong.

**What this changes:**
- **Option A (mask):** harder than planned. The face is between the fingers, so masking needs a precise hand outline. A rough landmark outline could leave an eye visible or cover finger edges.
- **Option B (reject on the photo and guide):** simpler. Message: "เลื่อนมือออกจากหน้าเล็กน้อย ให้ด้านหลังมือเป็นพื้นหลังว่าง". Cost: about 1 in 7 front-camera shots retaken, by today's rate.
- **Either option depends on detecting a face that is partly covered.** Next step: replay the ML Kit face detector that the app already uses on these 242 crops on the phone (no app change). This shows whether it finds the 4 clear faces and how often it fires on the 229 clean ones.

## ML Kit replay on the device (2026-12-11, test only)
- **Setup:** `HandFaceInCropReplayDeviceTest` (spec [TASK_2026-12-11_face_in_hand_replay.md](../project/codex/TASK_2026-12-11_face_in_hand_replay.md)) ran on the Tecno over 242 hand crops and 242 palm crops.
  - Claude added an `am start` of the empty test activity so Tecno Hiber does not freeze the run. The first run froze after 10 files.
- **Result:** `build/face-in-hand-20261211/mlkit_results.csv`. All 484 files were read without error, at about 0.3 s per file for both detectors together.

| Manual label | ACCURATE, hand crop | ACCURATE, palm crop | FAST, hand crop | FAST, palm crop |
|---|---|---|---|---|
| Clear face (4) | **4/4** (face box area 22–33% of the image) | **4/4** (22–30%) | 3/4 | 2/4 |
| Ear or hair only (9) | 0/9 | 0/9 | 0/9 | 0/9 |
| No face (229) | 1/229 (#149, box 6% of the image) | **0/229** | 2/229 (boxes about 2%) | 1/229 |

- **Takeaway:** the ACCURATE detector (the app's photo-check settings), with "face box ≥ 10% of the crop", catches all 4 real faces with no false alarm in either file type. FAST, the live setting, misses some, so the check belongs on the photo, not the live preview.
- **Partial heads** (ear or hair) are not detected. They are not identifiable on their own, so this is acceptable.
- **Recommended rule (option B):** after the photo passes the hand checks, run ACCURATE on the palm crop. If a face box is ≥ 10% of the crop, reject the photo with "เลื่อนมือออกจากหน้าเล็กน้อย ให้ด้านหลังมือเป็นพื้นหลังว่าง".
  - Expected cost: about 1 in 7 front-camera shots retaken (today's rate), plus about 0.15 s of check time.
  - Not verified: the time cost in the real capture path, and other people's faces and skin tones (only one person was tested).
