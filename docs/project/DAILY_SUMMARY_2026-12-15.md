# Daily summary 2026-12-15

Ready-to-send message: [DAILY_REPORT_2026-12-15_send.md](DAILY_REPORT_2026-12-15_send.md). Clips: `build/report-20261215/`.

## Done (before → after)

1. **Face too far.**
   - Before: at arm's length the app shot anyway and 2 of 4 shots were rejected "ไม่ชัด". In the 12-09 photos, faces 0.60–0.70 of the frame width passed 3/22, versus 31/37 at 0.75–0.90.
   - After: minimum face width 0.60 → 0.75 (target 0.72 → 0.82). At arm's length the screen says "ขยับเข้าใกล้"; no "ไม่ชัด" rejects in the after clips.
2. **Ear read as a hand.**
   - Before (found in the after clip of item 1): 5 of 8 shots rejected "นำมือออก". The right ear was detected as a hand 0.22–0.25× the face width.
   - After: hands smaller than 0.45× face width are ignored. Real hands near the face were 0.71–1.24×, so they are still rejected. Combined clip: 0 ear false rejects.
3. **Dark room said "ย้อนแสง".**
   - Before: a dark room with a slightly brighter wall showed the backlight message.
   - After: backlight needs the surround ≥1.2× the face brightness; otherwise "แสงน้อย หรือมีสิ่งปิดหน้า". Lights off: correct message. Real backlight (ratio 1.59–1.85): still "ย้อนแสง", 2/2 rejected.
4. **12-11 palm crop question decided** (not sent to P'Off): keep ≥720 px and reshoot when a face is detected.
5. **16 KB check:** release APK passes `zipalign -c -P 16` (arm64).
6. **D3 glasses glare re-study** (no code change): 33/40 correct on the labelled set; see Not done.

Tests: 643/643 unit tests, lint 0 errors, release compiles, debug on Tecno.

## Not done

- **D3:** 7/40 still wrong. Faint window reflection on the upper eyelid (D15, D17) passes; soft eyes behind the lens (C02, C04, D16, D18) pass; coated lens (A4) rejected. Pixel measures overlap completely. Waiting for the user to choose: A collect 200–300 labelled glasses photos and train our own model, B a targeted rule, C hold and report as a limit.
- Not yet seen on the phone: dim (not pitch-dark) room for the 1.2 ratio; a real ear-as-hand detection hitting the filter (`hand_jpeg_ignored_small` never fired in the combined clip).
- 16 KB: not run on a real 16 KB phone (Pixel 8+).
- One person, one phone only.
- Angle limits: decided 12-16, keep ±25° (head-down test on 12-17).

## Problems hit and fixes

| Problem | Fix |
|---|---|
| Moving the face minimum up made the ear show up as a hand in shots | Added the hand-to-face size filter |
| Codex missed one boundary test (60/59.9) | Claude changed it to 75/74.9 |
| Codex's new test hand broke 3 tests | Claude rewrote the test hand to run outward from the guide centre |
| Float boundary: 100 × 1.2 is just above 120 | Test uses 120.01 |
| Phone showed `unauthorized` during the before clip | Allowed again on the phone; later clips have logs |

## Clips

Folder: `build/report-20261215/`. Status bar cropped; each clip is labelled.

| File | Shows |
|---|---|
| `A1_ก่อนแก้_หน้าไกลแล้วไม่ชัด.mp4` | Before: arm's length, shots rejected "ไม่ชัด" |
| `A2_หลังแก้ระยะ_เจอหูเป็นมือ.mp4` | After the distance fix: "ขยับเข้าใกล้", but ear rejected as a hand |
| `B_หลังแก้ครบ_ระยะ_หู_ห้องมืด_ย้อนแสง.mp4` | After all three fixes: distance, no ear rejects, lights off, real backlight |
