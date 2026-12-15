# TASK 2026-12-15: Dark room shows "ย้อนแสง". Use the dark message when the surround is barely brighter (user approved "อนุมัติแก้ห้องมืด")

## Why
In a very dark room (12-09, `build/face-photo-fps-20261209/set_dark_room_logcat.txt`) the preview said BACKLIT ("แสงด้านหลังแรงกว่าใบหน้า"), but the whole room was dark.
- Dark room: face mean 79, background 90 (×1.14), p10 50, p90 116.
- Labelled real backlit cases: Redmi 9C ×1.26 and ×1.35 (the tests in `hazyBacklitFacesAreRejected`), and the white wall on 12-09 ×1.56.

## Change: `app/src/main/java/com/example/facehandscanner/camera/FaceLightingRules.kt`
- Add `const val MIN_BACKLIT_SURROUND_RATIO = 1.2f` with a short comment giving the reason and the numbers above.
- In `assess`, keep the existing BACKLIT condition (`background != null && spread < MIN_SPREAD && background > mean && p90 < MAX_BACKLIT_HIGHLIGHT`). Inside it:
  - return BACKLIT only if `background >= mean * MIN_BACKLIT_SURROUND_RATIO`
  - otherwise return TOO_DARK
- Do not change:
  - any other limit
  - the order of checks
  - the messages

Both statuses block the shot, so only the shown message changes.

## Tests: `app/src/test/java/com/example/facehandscanner/camera/FaceLightingRulesTest.kt`
- `spreadBoundary` uses `bg=101f` with `mean=100f`, which now gives TOO_DARK. Change it to `bg=130f` in both lines so that it still tests the spread boundary (BACKLIT at p90 119, READY at p90 120).
- Add `darkRoomWithSlightlyBrighterSurroundIsTooDarkNotBacklit`:
  - `m(mean=79.3f, median=76f, dark=.21f, bg=90.2f, p10=50, p90=116)` → TOO_DARK
  - a ratio boundary with mean 100, p10 60, p90 120: `bg=119.9f` → TOO_DARK, and `bg=120f` → BACKLIT
- All other existing tests must keep passing unchanged.

## Rules
- Keep UTF-8 and the line endings.
- Do not run gradle.
- Rollback: `rollback/before-face-dark-room-20261215/`
