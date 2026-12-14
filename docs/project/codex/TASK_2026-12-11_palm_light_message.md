# TASK 2026-12-11: palm photo message — put light first (option A)

**Do not implement until the user approves.** This changes text only. Pass and fail decisions stay the same.

## Why
In the 12-09 log (`build/face-photo-fps-real-20261209/debug_logcat.txt`), a palm held in shadow (back of the hand toward the ceiling light) was rejected as `QUALITY_UNCERTAIN` with 1–2 of 4 clear finger edges. The user was told:

> "วัดขอบนิ้วชัดได้ 1 จาก 4 นิ้ว ต้องได้อย่างน้อย 3 นิ้ว ลองใช้พื้นหลังสีต่างจากมือและค้างนิ่ง"

The message says nothing about light. When the user turned the palm toward the light, with the same background, the photo passed with 4/4.

Auto-exposure brightens a shadowed palm (mean 121–139, while the dark limit is 65), so the app cannot detect the shadow from brightness. That is why this is a message-only change.

## Changes

### 1. `app/src/main/java/com/example/facehandscanner/camera/HandCaptureFailureExplanation.kt` (line 24)
Replace the returned text for the finger-count case with:
```kotlin
if (clear!=null) return prefix + "หันฝ่ามือเข้าหาแสง ให้เห็นขอบนิ้วชัด แล้วค้างนิ่ง (วัดขอบนิ้วชัดได้ $clear จาก 4 นิ้ว ต้องได้อย่างน้อย 3)"
```
The count stays in brackets so that clips and logs still show the measurement.

### 2. `app/src/main/java/com/example/facehandscanner/camera/HandCaptureHelp.kt`
Add a branch directly **after** the `"ปลายนิ้วชี้ขึ้น"` branch, before `"ข้างมือ"`:
```kotlin
reason.contains("เข้าหาแสง") ->
    "หันฝ่ามือเข้าหาไฟหรือหน้าต่าง อย่าให้หลังมือหันเข้าหาแสง ใช้พื้นหลังสีต่างจากมือ เช็ดเลนส์ และค้างนิ่ง"
```
This branch has to come before the tilt branch. The new headline contains "หันฝ่ามือ", which would otherwise match the tilt help text.

Do not change any other branch or any status message.

### 3. Tests
- In `HandCaptureFailureExplanationTest`, add a test: a `QUALITY_UNCERTAIN` verification whose `qualityDetail` contains `นิ้วผ่าน=1`. The result must start with `"ภาพถ่ายจริง: หันฝ่ามือเข้าหาแสง"` and contain `"1 จาก 4 นิ้ว"`. Follow the existing test helpers in that file.
- In a new `HandCaptureHelpLightTest.kt`, check that `HandCaptureHelp.forReason(<the message above>)` returns the new light help, not the tilt help or the finger help.

Touch only these 2 source files and the 2 test files. Do not reformat or re-encode files: keep the BOM and line endings, and do not use \u escapes. Do not edit docs/WORK_LOG.md, do not run gradle, and do not touch git.

## Phone test (after approval)
1. **Before clip** (current Release): palm in shadow → "วัดขอบนิ้วชัดได้ … ลองใช้พื้นหลังสีต่างจากมือ…". Palm toward the light → saved.
2. **After clip** (same scene): palm in shadow → "หันฝ่ามือเข้าหาแสง ให้เห็นขอบนิ้วชัด แล้วค้างนิ่ง (…)", with the new help text. Then follow the message and turn the palm toward the light → saved.
3. Release: the same 2 shots.

## Known limit
The new headline appears whenever fewer than 3 finger edges are clear. That includes causes other than light, such as a background close to skin colour or shake. The help text still lists those fixes. If real use shows the message is often wrong, do option B: measure the background brightness next to the palm and show the light message only when the background is much brighter.

## Rollback
Back up the touched files to `rollback/before-palm-light-message-20261211/`.
