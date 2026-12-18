# D3 glasses: is there an easier way than training a model? (2026-12-18, study only)

**Question (user):** is there something simpler to do inside the app than training our own model?

**Short answer:**
- No cheap pixel signal catches the 7 cases still missed (tested below).
- The easy wins are on the **capture side**: prevent the reflection, or let the person confirm their eyes.
- The simplest complete fix is a **policy** choice: ask glasses wearers to remove them. That choice belongs to P'Off.

## 1. What others do (sources at the end)

| Who | What they do about glasses |
|---|---|
| ICAO portrait guidance (via national guides) | "eyes clearly, no light reflection off the glasses, no tinted lenses". Strict: any reflection on the glasses fails. |
| UK, Netherlands | Tinted or mirrored glasses must come off. The Netherlands also requires "no distortion due to reflection". |
| OFIQ / ISO/IEC 29794-5 | Has an "eyes visible" measure based on occlusion, with no thresholds. A "no reflections on eye-glasses" measure was only shortlisted in 2022; not confirmed in the final OFIQ. |
| Incode selfie SDK | Has a "lenses" state that asks the person to take their glasses off. |
| Unico | Asks for eyes clear with no reflections on the lenses, and says a short instruction screen "drastically reduces retries". |
| JourneyID | Lists glasses glare as a known cause of onboarding failures. |
| Portrait photographers | Glare follows the angle of reflection. Lower the chin slightly, turn so the window is behind or beside you, or tilt the glasses a little. |

Industry pattern: vendors either **prevent** the reflection (instructions, pose) or **remove the glasses**. None documents a detector that tells faint lid reflections from clear lenses.

## 2. Cheap signals tested on the 40 labelled photos

Script: `build/glasses-model-20261218/cheap_signals.py`. Output: `cheap_signals.txt`.

The signals tried:
- MediaPipe blendshapes: eyeBlink, eyeSquint
- iris brightness
- sharpness (Laplacian)
- saturated pixels
- upper-lid brightness
- left/right differences

**Results:**
- On all 7 current misses (D15, D17, C02, C04, D16, D18, A4), every signal falls **inside the range of clear photos**.
- The best overall signal is upper-lid brightness (AUC 0.89). Even so, D15 = 191 and D17 = 195 sit inside the clear range of 149–198.
- Used as a "suggest a retake" gray zone, lid brightness ≥ 180 would catch 15/17 not-clear photos but also flag 4/16 clear ones.
- **Do not ship this.** Lid brightness follows skin tone and room light, and it was measured on one person only. On lighter skin, clear photos would be flagged much more often.

So the 11-20 to 12-15 finding holds: pixel numbers alone cannot separate these cases.

## 3. Options, easiest first

| | Option | Effort | Fixes D15/D17 & soft eyes? | Risk | Who decides |
|---|---|---|---|---|---|
| **A** | **Glasses tip before capture.** When the instructions screen or the first face frame shows glasses, add: "ใส่แว่น: หันหลังให้หน้าต่าง ก้มคางเล็กน้อย" | Small | Reduces how often they happen; does not detect | Very low | Us |
| **B** | **Eye check on the result.** For saved photos where the glasses score is ≥ 0.65, show both eyes enlarged with "เห็นตาชัด ไม่มีแสงทับตา?" and buttons [ใช้ภาพนี้] [ถ่ายใหม่] | Small to medium (crop from the existing landmarks; one more tap for glasses wearers only) | Yes, when the person looks honestly | People may tap through. One extra step. | Us, but tell P'Off |
| **C** | **Ask glasses wearers to remove them.** When the glasses score is ≥ 0.65, reject with "กรุณาถอดแว่นแล้วถ่ายใหม่" (like Incode "lenses") | Smallest: the score already exists | Fully: no glasses, no reflection | Changes the agreed policy that clear glasses pass. People who cannot see without glasses need someone's help. | **P'Off** |
| D | Train our own model (pipeline ready 12-18) | Large; needs 200–300 photos from many people | Maybe, not proven | Data collection | Us |
| E | Accept and report as a limit | None | No | Faint reflections pass | Us + tell P'Off |

**Recommendation:**
- Do **A now**. It is cheap, safe and helps everyone.
- Then **B**. It catches the faint cases with the person's own eyes and needs no data.
- Keep **D** for later, when photos from other people exist.
- Ask P'Off only about **C**, because only he can change the glasses policy.

## Sources

- ICAO wording via national guides: [Slovakia MFA ICAO guidelines](https://mzv.sk/documents/30297/3206646/006%20ICAO%20Guidelines%20for%20Photographs.pdf/d4ec5062-3ce0-4383-8205-a88a48c288d0), [Latvia](https://www.lja.lv/wp-content/uploads/2025/02/Photography-ICAO-ENG_0.pdf), [Netherlands](https://www.government.nl/topics/identification-documents/requirements-for-photos), [UK](https://www.gov.uk/government/publications/photographic-standards/photo-standards-accessible)
- OFIQ / ISO/IEC 29794-5: [OFIQ FAQ (eu-LISA)](https://www.eulisa.europa.eu/sites/default/files/documents/ofiq-faq.pdf), [NIST IFPC 2022 OFIQ status](https://pages.nist.gov/ifpc/2022/presentations/4_2022-11-14_IFPC-OFIQ%20implementation%20status.FINAL.pdf)
- Vendors: [Incode Web SDK selfie](https://developer.incode.com/sdk-reference/web-sdk-2-module-selfie-1/), [Unico capture standard](https://developer.unico.io/developers/sdks-and-tools/capture-standard), [JourneyID common quirks](https://customerportal.journeyid.com/wp-content/themes/journey/assets/documents/Common%20Quirks%20.pdf)
- Glare technique: [DIY Photography](https://www.diyphotography.net/avoid-glare-shooting-portraits-people-wearing-glasses/), [Digital Photography School](https://digital-photography-school.com/how-to-prevent-edit-out-reflections-on-glasses/)
