# Daily summary 2026-12-11

Ready-to-send version: [DAILY_REPORT_2026-12-11_send.md](DAILY_REPORT_2026-12-11_send.md).

## Done

| Item | Before | After | Evidence |
|---|---|---|---|
| Cupped hand | Message said to rotate the palm edge | "แบมือให้ตรง ไม่งุ้มมือ…"; flat hand 3/3 | `build/palm-cupped-20261210/clip_before.mp4` → `build/palm-cup-message-20261210/clip_after.mp4` |
| Rotated / upside-down hand | 60° passed | Rejected with "หมุนมือให้ปลายนิ้วชี้ขึ้นด้านบน" (45° limit); normal 4/4 | `build/palm-roll-20261211/clip.mp4` → `build/palm-roll-order-20261211/clip_after.mp4` |
| Face in the palm photo | About 1 in 7 front-camera palm files showed the face | Any face → not saved. Replay rejects exactly 4/242. Debug and Release pass; +0.2–0.6 s per shot | `build/face-in-hand-20261211/palms_face.jpg` → `build/palm-face-reject-20261211/clip_after.mp4`, `build/palm-face-reject-release-20261211/clip.mp4` |
| Finger-edge (mild shadow) message | "…ลองใช้พื้นหลังสีต่างจากมือ" | "หันฝ่ามือเข้าหาแสง…" — unit-tested only | 12-09 log |

## Not done
- **Strong shadow:** rejected as `NOT_PALM`, `UNKNOWN_SIDE` or `PALM_TOO_DARK`, with no light hint. C1 step 1 (log) is built but not yet tested on the phone. Evidence: `build/palm-light-message-20261211/clip_after2.mp4`.
- **Face check:** ear, hair or cheek can still pass; one person only.
- **Carried over:** face distance, the dark-room message, glasses glare, yaw/pitch (waiting for P'Off).

## For P'Off
Does the ≥720 px palm crop stay, or should the crop be narrowed to the hand only, so that no part of a face can appear?

