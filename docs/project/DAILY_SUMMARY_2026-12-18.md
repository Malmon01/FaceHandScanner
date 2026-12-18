# Daily summary 2026-12-16 to 12-18

Message to send: [DAILY_REPORT_2026-12-18_send.md](DAILY_REPORT_2026-12-18_send.md). Clips: `build/report-20261218/`.

## Done (before → after)

| # | Item | Before | After | Evidence |
|---|---|---|---|---|
| 1 | Face pose limit | open question | keep ±25° (user, 12-16) | WORK_LOG 12-16 |
| 2 | Head-down false "cheek/jaw covered" | 5/5 rejected at pitch −17 to −21° | jaw boxes clipped to the MediaPipe face oval. After clip: 4/4 saved. Replay of 435 photos: only those 5 changed; real covers still rejected | `build/face-jaw-outline-20261217/` |
| 3 | Faint glasses reflection (A+B) | passed silently | glasses step on the instructions; eye check after a saved glasses photo, where retake deletes the photo; camera tip after a glasses shot. 5/5 with glasses offered, 0/3 without | `build/glasses-tip-20261218/` |
| 4 | D3 data and model prep | — | debug labelling mode, PC training pipeline, 287 KB student at 3–4 ms on Tecno (not in the app) | `docs/face/GLASSES_MODEL_PIPELINE_2026-12-18.md` |

Also tested 12-17:
- The dim room shows "แสงน้อย…", which is correct.
- The ear filter was not exercised: no hand was detected.

## Not done → plan

1. No automatic faint-reflection detection. Collect 200–300 labelled glasses photos from many people, then train.
2. Only one person and one phone so far. Recruit 3–5 people and find a 2 GB RAM phone.
3. 16 KB page device not tested on real hardware. Borrow one.

## Problems and fixes during the days

- The first replay froze for an hour because Tecno Hiber froze the app in the background. Fixed: `run_eval.sh` wakes the screen and keeps the app in front.
- Codex misread Thai in task files and wrote Hindi button text. Fixed: Claude writes all Thai text as constants, and Codex uses only those constants.
- `org.json` is a stub in JVM tests. Fixed: the label JSON is written by hand with escaping.

## Clips (`build/report-20261218/`)

| File | Shows |
|---|---|
| `A1_ก่อนแก้_ก้มหน้าโดนว่าแก้มกรามถูกบัง.mp4` | 12-17 13:24–13:25, head-down rejects |
| `A2_หลังแก้_ก้มหน้าบันทึกได้.mp4` | 12-17 15:55, head-down saved |
| `B_ใส่แว่น_ตรวจตาหลังถ่าย_และคำแนะนำ.mp4` | 12-18 16:42–16:44, eye check, retake, camera tip |
