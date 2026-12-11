# Daily summary 2026-12-09 (Tecno Spark 40)

## Finished
| # | What | Before | After |
|---|---|---|---|
| 1 | Face sharpness check | Sharp faces against a bright wall were rejected as "ภาพใบหน้ายังไม่ชัด" (6 photos that the user labelled sharp). | No sharp photo rejected in the 66 labelled photos. |
| 2 | Brighter face when the background is brighter | White wall behind: 5/5 rejected as "แสงด้านหลังแรงกว่าใบหน้า". | 0 BACKLIT rejects. Front-lit: unchanged, all saved. |
| 3 | "ถ่ายภาพไม่สำเร็จ" when retaking quickly | 2 of 10 quick shots failed. | 0 of 17. |
| 4 | Face photo exposure capped near 1/24 s | Sharpness 60–68 at arm's length (1/20 s). | 75–82 at the same distance. |

## Not finished / problems
| Problem | Effect | How to fix (plan) |
|---|---|---|
| Face too far from the camera under a normal ceiling light | At arm's length (face ~30% of the photo width) almost every photo fails "ไม่ชัด". At ~37% or more, most pass. | Study the oval and minimum face size. Then ask the user to move closer ("ขยับเข้ามาใกล้อีกนิด") when the face is small. Spec first, then approval. |
| Palm in shadow (light behind the back of the hand) | Rejected with "วัดขอบนิ้วชัดได้ 1 จาก 4 นิ้ว". The decision is right, but the message does not say what to do. | Change the message to "หันฝ่ามือเข้าหาแสง". |
| Very dark room | The message says "ย้อนแสง" although the whole room is dark. | Show "ใบหน้ามืดเกินไป" in that case. |
| Release does not record why a photo failed | Hard to check results on Release. | Add a short reason to the Release log. |
| Older open items | Yaw/pitch limits (P'Off to choose), glasses glare, palm blur, other phones. | Continue in order after the items above. |

## Clips to record (tomorrow, before → after)
The "before" clips use the app from before today's changes (installed from the saved older version). The "after" clips use today's app. Same room light (ceiling light on), same spot.

| Clip | Before | After | What to see |
|---|---|---|---|
| A. White wall behind | 3 shots | 3 shots | Before: "แสงด้านหลังแรงกว่าใบหน้า". After: no backlit message. |
| B. Quick retakes | 5 quick shots | 5 quick shots | Before: sometimes "ถ่ายภาพไม่สำเร็จ". After: never. |
| C. Face sharpness at a normal distance | 3 shots | 3 shots | After: more photos saved. |
| D. Distance (after only) | — | 3 at arm's length + 3 closer | Arm's length fails "ไม่ชัด"; closer passes. This shows the open problem. |
| E. Palm in shadow (after only) | — | 2 with the back of the hand to the light, 2 with the palm to the light | Shadow fails; lit palm passes. This shows the message problem. |

## Data
- Face width vs sharpness: `build/face-distance-20261209/width_score.csv`
- Test logs: `build/face-*-20261209/`
- Details: `docs/WORK_LOG.md` (2026-12-09)
