# Face photos in a dim room: study (2026-12-09)

> **Correction (user, 12-09 evening):** the afternoon shots were **not** taken in a dim room. The room's normal ceiling light was on. So this blur happens in **ordinary indoor light**, which makes the problem more important than this report first said. "Dim room" below means that ordinary ceiling light.

## Question
On 12-09, in a dim room, almost every face photo failed with "ภาพใบหน้ายังไม่ชัด" (192-sample sharpness below 90). Are these photos really soft, or is the threshold too strict? What should the app do about it?

## Data (tested)
38 face photos from today's 3 white-wall sessions on the Tecno Spark 40 front camera. All of them reached the sharpness check.
- Table: `build/face-dim-20261209/dim_all.csv`
- Script: `build/face-dim-20261209/collect.py`
- Source sets: `build/face-ae-comp-20261209/`, `build/face-ae-boost-20261209/`, `build/face-stale-timer-20261209/`

| Photo exposure time | Photos | Sharp ≥ 90 | Score range (median) | ISO |
|---|---|---|---|---|
| 1/25 s (40 ms) | 6 | **6** | 90–120 (113) | 862–1504 |
| 1/20 s (50 ms) | 32 | **2** | 63–93 (81) | 1470–2500 |

**Exposure time separates the photos better than ISO.** The ISO ranges overlap around 1470–1504, yet the 1/25 s photos pass and the 1/20 s photos fail.

Eye crops, 1/25 s against 1/20 s: `build/face-dim-20261209/eyes_exposure.jpg`. At 1/25 s, the lashes and hair strands are crisp. At 1/20 s, the same detail is smeared. The low score matches what the eye sees, so this is real blur from hand and head movement during a longer exposure. The threshold is not the problem.

## Why the face photo reaches 1/20 s
- **Face screen:** the AE target fps range is the camera default, [12, 30] in the logs. The camera may then lengthen exposure up to about 1/12 s, and in this room it stopped at 1/20 s.
- **Hand screen:** it already uses the fixed [30, 30] profile ("FIXED_30", C6), which caps exposure at 1/30 s. Palms in the same room saved 3/3 today.
- **Exposure boost:** the +0.5 EV boost added today is partly achieved by the longer exposure. Before the boost the photos were at 1/25 s. All 17 dim-room photos were at 1/20 s with the boost.
- **Android behaviour:** in Android's Camera2 API, `CONTROL_AE_TARGET_FPS_RANGE` bounds the frame duration, so the lower fps bound also limits the longest exposure AE can use. Source: Android `CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE` and `SENSOR_FRAME_DURATION` docs. I did not re-fetch these docs today.

## Options
| # | Option | Effect | Likely to help | Risks |
|---|---|---|---|---|
| **A** | Cap the face photo exposure the same way as the hand, by using fps [30, 30] or [25, 30] when the camera lists it. Test first with a debug-only switch. | Exposure stays at 1/30–1/25 s, and the camera raises ISO instead. | **High** for blur. 6/6 photos at 1/25 s passed today. | More noise. The face may be darker, so TOO_DARK could replace "not sharp" in very dim rooms. Some phones may not list the range; the app then keeps the default, as the hand screen does. |
| B | Screen flash: the screen turns white at full brightness during the shot, like front-camera selfie "screen flash" on many phones. | Adds real light to the face. | Medium to high, but only at close range. | Bigger UI change. Glare on glasses (D3). The user sees a flash. More work and more testing. |
| C | Guidance only: when the live exposure is long, show "move to a brighter place". | Users fix the cause. | Depends on the user. | Adds no light. Could be combined with A or B. |
| D | Lower the sharpness threshold in dim light. | More photos pass. | — | **Not recommended.** The eye crops show these photos are really soft, and the 12-09 labels set 90 as the line. |

## Recommendation
1. **Do A first, as a test build.** Add a debug file to choose the fps range for the face photo. Shoot the same dim room with [12, 30] (current), [25, 30] and [30, 30], 7 shots each. Compare save rate, score, exposure, ISO and face brightness. Change the real version only if [25, 30] or [30, 30] clearly saves more without TOO_DARK rejects.
2. If A is not enough in very dim rooms, study B next.
3. C can come later as a message improvement.

## Not tested
- The fps ranges listed by other phones.
- Whether more ISO noise in A lowers the score on low-end phones.
- Rooms dimmer than today's.
- Screen flash.

## Result of test A (12-09 evening, same ceiling light, white wall)
Debug build ([TASK](../project/codex/TASK_2026-12-09_face_photo_fps_test.md)). Logs are in `build/face-photo-fps-20261209/`.

The Tecno front camera lists these ranges: (15,15) (15,20) (20,20) (24,24) (12,30) (15,30) (30,30). (25,30) is not listed, so `24,24` was used in its place.

| Set | Photo exposure / ISO | Saved | Main reject | Sharp 192 | Face mean |
|---|---|---|---|---|---|
| default [12,30] | 1/20 s (10), 1/25 s (3) / ~1500–1670 | **2/13** | not sharp | mostly 82–89 | ~100–108 (live) |
| **[24,24]** | 1/25 s (13/13) / ~1700 | **9/13** | not sharp ×4 (85–88) | 86–106 | 124–133 |
| [30,30] | 1/33 s (16/16) / **928** | 3/16 | **TOO_DARK ×13** (face 69–78) | 103–121 when reached | 69–119 |

**Reading**
- [24,24] gives the best result: the save rate went from 2/13 to 9/13, with no new light rejects.
- [30,30] made photos very sharp, but the Tecno did **not** raise ISO to compensate. ISO went *down*, to 928, and most faces came out too dark.
- So capping harder is not better on this phone. The safe point is near 1/24–1/25 s.

An earlier set, with the ceiling light off (1/12.5 s, ISO 4800, 0/10 saved), is kept as `set_dark_room_logcat.txt`. In that set, 7/10 photos got the BACKLIT message although the face and background were equally dark (ratio 0.96–1.28). That message is misleading in a dark room. To be looked at later.
