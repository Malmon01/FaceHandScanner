## 2026-12-24 · Saved photo list: separate face and hand tabs

- **Change (user approved, small edit by Claude):** `SavedPhotosScreen.kt` shows "ใบหน้า" and "มือ" tabs, each with its own scroll position, using the scanner's `ScanModeButton` (now internal). It opens on faces, or on hands when there are no faces. "ลบรูปทั้งหมด" still covers both and names both counts.
- **Verified:** 683 unit tests pass (no new one for the tabs), lint 0 errors / 32 warnings, debug and Release builds.
- **Tecno, debug, made-up photos (`build/photo-tabs-20261224/run.py`):** 9 of 9 checks pass: both tabs, scroll position kept, delete and view stay on the hand tab, empty tab text, delete all. The 1,327 real files were restored identical.
- **Tecno, Release, real photos, nothing deleted:** the hand tab opens with one tap instead of scrolling past 442 faces; no crash.
- **Not tested:** large text and dark mode with the tabs, a real delete on Release, other phones.
- Rollback: `rollback/before-photo-tabs-20261224/`. Before/after picture: `build/report-20261224/G_*.png`.

## 2026-12-24 · Consent before scanning and in-app privacy policy (test builds only)

- **Change (user approved):** `ConsentStore.kt`, `PrivacyScreens.kt`, `PrivacyText.kt`, `ScannerModal.kt`, `MainActivity.kt`. "เปิดสแกน" asks for consent before anything of the camera or models starts. The policy opens from the consent screen and the home screen, where consent can be withdrawn; that also deletes all saved photos. Only the time and policy version are stored.
- **Off in Release** (`ConsentGate.ENABLED`) until owner, purpose, retention, minors and date are filled in.
- **Who wrote it:** Codex wrote only `ConsentStore.kt` and stopped; Claude fixed that file and wrote the rest from `docs/project/codex/TASK_2026-12-24_consent.md`.
- **Verified:** 683 unit tests pass (6 new), lint 0 errors / 32 warnings.
- **Tecno, debug, made-up photos:** consent shown with the camera off; back and "ไม่ยินยอม" are not consent; agreeing is remembered after a restart; cancel keeps everything; withdrawing deletes all 12 test files and scanning asks again; a photo that cannot be deleted is reported. Dark mode with 1.3x text fits. The first run had no test photos on the phone, so its delete results were discarded and repeated. All 1,327 real files restored identical.
- **Tecno, Release:** no consent screen or policy link, scanning opens as before, no crash.
- **Not tested:** the "withdraw failed" and "consent could not be saved" messages on a phone; other phones; legal review. Test builds also keep rejected photos and label data in other folders, which withdrawing does not delete.
- Rollback: `rollback/before-consent-20261224/`. Evidence: `build/consent-20261224/`, `build/report-20261224/F_*.png`.

## 2026-12-24 · Design: consent before scanning and in-app privacy policy (awaiting approval, no code change)

- **Flow:** "เปิดสแกน" → consent (only when there is no valid consent) → instructions → camera permission → camera. No consent: back to the home screen, camera never opened. Back or tapping outside is not consent; both buttons look the same.
- **Policy page:** full text inside the app (no internet needed), linked from the consent screen and the home screen. Shows when consent was given, with a withdraw button that also deletes all saved photos (PDPA sections 19 and 37 (3)).
- **Record:** policy version and time only, on the phone. A new policy version asks again.
- **Blank until answered:** owner and contact, purpose, retention, minors, date. Proposed: build it for test builds only until these are filled, so Release never shows an incomplete policy.
- **Open decision:** once per phone fits an owner scanning themselves. If staff scan many people on one phone, consent must be asked for each person.

## 2026-12-24 · Home screen: selected photo details only in test builds

- **Change (user approved, small edit by Claude):** the file name, pixel size and "ดูภาพที่เลือก" in `MainActivity.kt` now show only in test builds, together with the test tools. On Release the home screen keeps its hint text; photos are opened from the saved photo list.
- **Verified:** 677 unit tests pass, lint 0 errors / 32 warnings, debug and Release builds.
- **Tecno, Release (checked 15:11, after commit `e53fec6`):** after choosing a hand photo and closing the list, the home screen shows only the two buttons, the hint and the licence link; no crash. `build/hide-photo-info-20261224/cmp.png`. The debug build with this change was not opened on the phone.
- Rollback: `rollback/before-hide-photo-info-20261224/`.

## 2026-12-24 · Home screen: photo test tools only in test builds

- **Change (user approved, small edit by Claude):** the two checkboxes and "ทดสอบภาพที่เลือก" in `MainActivity.kt` now show only when `BuildConfig.DEBUG` is true.
- **Verified:** 677 unit tests pass, lint 0 errors / 32 warnings. On the Tecno with a hand photo selected, Release no longer shows them and debug still does; no crash. No photo deleted. `build/hide-test-tools-20261224/cmp.png`.
- **Still shown on Release:** the long file name and pixel size of the selected photo, and "ดูภาพที่เลือก", which the saved photo list now also covers.
- Rollback: `rollback/before-hide-test-tools-20261224/`. Before/after picture: `build/report-20261224/E_*.png`.

## 2026-12-24 · Saved photo list with delete (Tecno tests pass)

- **Change (user approved the design):** the home button "รูปที่บันทึกไว้" opens a list of face and hand photos with preview and date. Delete one, a hand set, or all; every delete asks first. New `SavedPhotoStore.kt`, `SavedPhotosScreen.kt`, `SavedPhotosText.kt`; `MainActivity.kt` and `SavedHandImageDialog.kt` changed. No capture, check or limit changed. Spec: `docs/project/codex/TASK_2026-12-24_saved_photos_delete.md`. Codex stopped without writing any code, so Claude wrote it.
- **Verified:** 677 unit tests pass (8 new), lint 0 errors / 32 warnings, debug and Release build.
- **Tecno, debug, made-up photos (`build/saved-photos-delete-20261224/run.py`):** cancel keeps the files; one face; one hand set (hand, palm and quality file); delete all including unreadable and pending files; a forced failure shows the error message; light and dark mode readable. The 1,327 real files were moved aside and restored identical (md5).
- **Tecno, Release, 442 real faces and 295 hand sets, nothing deleted:** scrolling 1 of 475 frames slow; memory 61 MB on the home screen, 106 MB open, 144 MB at the end of the list; no crash. Reading the hand list took about 0.2 s (debug).
- **Known limits:** in a forced failure that blocks removing the folder itself, the photo is already gone although the message says the delete failed. Hands are listed below all faces, so a long list needs scrolling.
- **Not tested:** a real delete on Release, LOW-memory devices, other phones.
- Rollback: `rollback/before-saved-photos-delete-20261224/`. Before/after picture: `build/report-20261224/D_*.png`.

## 2026-12-24 · Design: delete saved photos in the app (awaiting approval, no code change)

- **Now:** the home screen lists hand photos only, by file name, with no delete. Face photos cannot be opened again after the result dialog closes.
- **Proposed:** a "รูปที่บันทึกไว้" list with face and hand photos (small preview, date), delete per item from the list or the viewer, and "ลบรูปทั้งหมด". Every delete asks first. A hand set removes the hand photo, palm photo and quality file together (`SavedHandImage.deleteFiles`); a face removes its folder. Delete all also clears files the list cannot read.
- **Also seen:** the test tools (two checkboxes and "ทดสอบภาพที่เลือก") have no debug-only condition, so Release users see them after choosing a photo. Not part of this design.

## 2026-12-24 · Privacy policy draft (no app code change)

- **Draft:** `docs/project/PRIVACY_POLICY_DRAFT_2026-12-24.md`: user-facing policy, consent text, open questions for P'Off, and a check of each claim against the code. Owner, contact, purpose, retention and use by minors are left blank.
- **Found:** the app has no consent screen, no policy link, no general delete button, no way to view old face photos and no automatic removal.
- **Sources:** the PDPC unofficial English translation of the PDPA, Google Play User Data and Data safety pages, ML Kit and MediaPipe terms.
- **Not verified:** the Thai Gazette text, a legal review, and the files kept by the Release build on the phone (checked in code only).

## 2026-12-24 · Study: is the first face photo after opening the app slow too? (no app code change)

- **Answer: not on Release; no fix proposed.** The face photo models are already loaded when a live face is first seen (since 11-27).
- **Saved Tecno logs, 11-30 to 12-23, saved photos only, shutter to result shown (`build/face-first-shot-20261224/stats.py`, `stats.txt`):**
  - Release: first photo median 2.21 s, worst 2.65 s, 0 of 7 over 3 s. Later photos median 1.59 s, worst 2.47 s, 0 of 19 over 3 s.
  - Debug: first photo median 3.46 s, worst 4.46 s, 5 of 7 over 3 s. Later photos median 2.49 s, 12 of 61 over 3 s.
  - Release or debug was decided by whether the debug-only `FacePoseCapture` lines are in the log.
- The first Release photo is still about 0.6 s slower than later ones. It is within the target, so nothing is changed.
- **About the palm change made earlier today:** its 3.23 s and the 2.05-2.41 s after the change were both measured on debug. On Release there is one earlier first palm shot, 12-14 15:42:32: 3.05 s with a 472 ms face check, then 2.59 s with 234 ms. So the delay was also seen on Release; the time after the change is not yet measured on Release.
- **Not tested:** phones slower than the Tecno on Release, and a face photo taken before loading finishes on Release.

## 2026-12-24 · Palm: load the face-check model when the hand screen opens (live shots pass)

- **Change (user approved, code by Codex, reviewed by Claude):** `HandFaceGuardWarmup` in `HandFaceInPhotoGuard.kt` runs one blank 320 px image through the shared detector on a background thread, once per process, started from `HandCameraPreview.kt`. It does not use the guard's lock. A failure is only logged and is retried at the next opening. No check or limit changed. Spec: `docs/project/codex/TASK_2026-12-24_palm_guard_warmup.md`.
- **Verified:** 669 unit tests pass, lint 0 errors / 32 warnings (one more `UseKtx` style hint, from the new bitmap). Tecno, 3 fresh starts: warm-up finished 544-816 ms after it started, ran once per process and not again on reopening, no crash.
- **Live, Tecno, normal room light, 5 fresh starts (`build/palm-first-shot-20261224/live.txt`):** the first saved palm took 2.18, 2.39, 2.37, 2.41 and 2.05 s. In the fifth start the first shot was rejected in 1.23 s for framing and the second was saved, so 4 of the 5 are true first shots. Face check 171-198 ms (690 ms in the slow shot this morning). Warm-up took 690-925 ms and finished 3.1 s or more before the first shutter of each start. No crash.
- The best comparison is the face check time. Total time also depends on light metering and the hand checks: earlier first shots were already 2.05-3.23 s.
- **Release:** built and installed on the Tecno, palm screen opens, no crash.
- **Not verified:** a shot taken before the warm-up finishes, LOW-memory and other devices, a timed shot on the Release build.
- Rollback: `rollback/before-palm-guard-warmup-20261224/`.

## 2026-12-24 · Study: why the first palm photo after opening the app is slow (no app code change)

- **Saved logs, 29 saved palms since 12-14 on the Tecno (`build/palm-first-shot-20261224/stats.py`):** first shot of a process or log: 2 of 6 over 3 s, median 2.49 s, worst 3.23 s. Later shots: 1 of 23 over 3 s (3.25 s, 12-14), median 2.29 s.
- **Main cause:** the check for a face in the palm photo (`HandFaceInPhotoGuard`) loads its ML Kit model on first use. Opening the hand screen only creates the client (about 60 ms). In the 3.23 s shot this check took 690 ms, against 200 ms on the next one. The hand checks were also about 400 ms slower on that shot.
- **Measured, 5 fresh processes each way (`PalmFaceGuardWarmupDeviceTest`, measurement only, `warm.txt`):** first palm check 511-577 ms without a warm-up, 162-187 ms after one blank 320 px image, which itself takes 341-349 ms. Final memory is the same (about 219 MB); about 18 MB of it is used earlier.
- **Proposed, awaiting approval:** run that blank check once in the background when the hand screen opens, off the main thread and outside the guard's lock. Expected: about 0.35 s off the first shot (3.2 to about 2.9 s). No check or limit changes.
- **Not tested:** the effect inside the real capture flow, LOW-memory devices. The test ran without the camera, and was written by Claude, not Codex.
- Release reinstalled on the Tecno, test APK removed.

## 2026-12-24 · Face instructions: head covers are allowed when the face is visible

- **Change (user approved, Thai text by Claude):** step 1 in `ScanInstructions.kt` said to remove hats and head covers. It now says a head cover or hat may stay on if the eyes, nose, mouth, cheeks and jaw are visible. This matches P'Off's 11-12 policy and the checks since 11-13. No check was changed.
- "กรุณาถอดหมวกก่อนถ่าย" is still in `FaceAccessoryRules.kt`, but the hat score is fixed at 0 and a hat alone never rejects, so users do not see it.
- **Verified:** 669 unit tests pass, lint 0 errors / 31 warnings, Release build installed on the Tecno, new text read on screen. `build/head-cover-text-20261224/cmp.png`.
- **Not done:** no new live shot with a hijab or hat; the "มีสิ่งปิดบัง" example picture still shows a hat with dark glasses and a mask.
- Rollback: `rollback/before-head-cover-text-20261224/`.

## 2026-12-24 · Palm screen light: normal light unchanged, a dark room is still too dark

- **Tested:** 6 front camera shots by the user, Tecno debug build, light on. `build/palm-screen-light-20261224/sheet2.png`, `clip2.mp4`.
- **Normal room light:** 3 of 3 saved, 4 of 4 fingers clear, palm median 162-166, palm detail 2.07-2.47 (limit 2.00). Not washed out.
- **Lamp off:** 0 of 3 saved, palm median 61-70 with ISO at its 928 maximum. The hand is found and its lines are visible, but finger edges fail (0 of 4) or the pose is not confirmed. There is no same-spot pair without the light.
- **Time:** 3.23 s for the first shot after opening the app, then 2.30 and 2.57 s. The first shot is over the 3 s target; its face check took 690 ms, against 200 ms on the second shot. That code was not changed.
- **Release:** installed on the Tecno; backlight goes to full on the palm screen and back when it is closed, no crash.
- **Not tested:** a very bright palm with the light on, other phones and people, eye comfort, battery use.
- **Decision (user, 12-24):** keep the white screen and full brightness.

## 2026-12-24 · Palm screen light, same-spot test: helps, but not enough with a lamp in the photo

- **Tested:** 8 front camera shots by the user, Tecno, lamp behind the hand, 4 with the light on, then 4 with it off. `build/palm-screen-light-20261224/sheet.png`, clip `clip.mp4`; labelled clips in `build/report-20261224/`.
- **Palm median (0-255):** lamp behind the fingers: on 80, 104; off 84, 89. Lamp above the hand but still in the photo: on 95, 98; off 70, 73. Averages 94 on, 79 off.
- **Light reaching the palm (estimate: median linearised as sRGB, divided by ISO, 30 ms in all shots):** about 1.6 times more with the lamp behind the fingers, 2 times more with it above. The photo gains less because auto exposure lowers the ISO (546-906 on, 928 off).
- **Result:** 0 of 8 saved, all with the lamp-behind-hand message (limit: median 110). The highest was 104.
- **Not tested:** normal light, a dim room, a very bright palm, and a lamp completely outside the photo, all with the light on. Needed before Release and commit.
- Release APK with the change builds. The debug build stays on the Tecno, with the light on.

## 2026-12-24 · Palm screen lights the hand: white surround and full brightness (live check pending)

- **Change (user approved, P'Off's suggestion):** hand mode with the front camera only. New `HandScreenLight.kt` sets the window to full brightness while the scan screen is open and puts the old value back. Header and the area around the guide are white, text and border dark; the light theme is used there even in dark mode. Geometry, limits, face mode and the rear camera are unchanged. Written by Codex, every line reviewed by Claude.
- **Verified:** 669 unit tests pass (4 new), lint 0 errors / 31 warnings, debug build. On the Tecno: brightness 0.16 to 1.0 (backlight 662 to 4095 of 4095) on the palm screen; back to 0.16 on the rear camera, on closing the scan and on the home screen. Dark mode readable. `build/palm-screen-light-20261224/states.png`.
- **Not verified yet:** whether it helps against a lamp behind the hand. Next: 4 shots with it on and 4 with it off (`no_screen_light` in `files/memtest.txt`, debug only) at the same spot.
- Spec: [TASK_2026-12-24_palm_screen_light.md](project/codex/TASK_2026-12-24_palm_screen_light.md). Rollback: `rollback/before-palm-screen-light-20261224/`.

## 2026-12-24 · Study: use the screen as a light for the palm (P'Off's suggestion, no code change)

- **P'Off (12-23 19:52):** on the palm capture screen, raise the brightness and use a white background, to reduce the backlight problem.
- **Today's app:** no code sets the screen brightness. The palm screen has a dark header (`HandGuidanceOverlay.kt`, 0xFF202124) and an 85% black mask around the guide (`HandGuideOverlay.kt`), so the area nearest the guide gives almost no light. No earlier test of this was found in the log.
- **Reference:** Google's [screen flash guide](https://developer.android.com/media/camera/camera2/screen-flash-implementation-guidelines) recommends the same two changes (white overlay, maximum brightness) for the front camera in low light.
- **Rough estimate, not measured:** a fully white 6.67-inch screen at 450 nits gives about 50 lux at 30 cm. That may help a shaded palm but not beat a lamp in the frame. Must be measured.
- **Proposed, awaiting approval:** front camera palm screen only: white header and surround, dark text, maximum brightness while the screen is open, restored on leaving. Debug on/off switch for same-spot pairs. No limit changes.

## 2026-12-23 · Report clips redone as before/after pairs

- User feedback: clips must be labelled before/after, without the status bar or sound. Redone in `build/report-20261223/`; list and gaps in [DAILY_SUMMARY_2026-12-23.md](project/DAILY_SUMMARY_2026-12-23.md). Checked: no audio stream, and sampled frames show no face.

## 2026-12-23 · Bright palm exposure from 170: live check passed

- **Tested:** 8 front camera shots by the user, Tecno debug build, fingers mostly in front of dark wood. `build/palm-bright-detail-20261223/live2_sheet.png`.
- **Rule fired on 4 shots (median 174, 178, 186, 192):** all 4 saved, 4 of 4 fingers measured clear, palm detail 2.07–3.37 (limit 2.00; two are close to it at 2.07 and 2.10). Photo median 161–164, so the photos did not become too dark.
- **Not fired on 4 shots (median 153–166):** 3 saved; one rejected on palm detail (1.89), and the photo looks slightly blurred by movement.
- **Time:** shutter to saved 2.32–2.69 s with the rule, 2.18–2.27 s without; under the 3 s target. No crash.
- **Limits of this check:** one person, one phone, 4 shots with the rule. A moving hand with the rule on was seen once, in the earlier round (rejected). The background was darker than in the earlier round, which helps the finger-edge check.
- Release build with this change reinstalled on the Tecno. Daily report updated.

## 2026-12-23 · Daily summary

- [DAILY_REPORT_2026-12-23_send.md](project/DAILY_REPORT_2026-12-23_send.md); attachments in `build/report-20261223/`. The bright-palm exposure change is listed as in progress until the live check.

## 2026-12-23 · Bright palm exposure now starts at a palm median of 170 (live check pending)

- **Change (user approved, edited by Claude):** `HandPhotoExposure.MIN_PALM_MEDIAN = 170` (was 190). The bright-palm message keeps 190; no acceptance limit changed. Rollback: `rollback/before-palm-exposure-170-20261223/`.
- **Verified:** 665 unit tests, 0 failures; lint 0 errors / 31 warnings; debug and Release build.
- **Not verified yet:** live shots at a median of 170–189. The debug build is on the Tecno now.

## 2026-12-23 · Bright palm exposure, live check: works when it fires, but 190 is too high a trigger (no code change)

- **Tested:** 18 front camera shots by the user, Tecno debug build, palm facing the room light. `build/palm-bright-detail-20261223/live_sheet.png`.
- **Rule fired on 3 shots (median 190, 194, 195):** ISO 584–702 instead of 928. Two passed palm detail (2.77, 2.77): one saved, one stopped by finger edges on a pale wall (2 of 4 fingers). The third shows visible motion blur and was correctly rejected (1.92).
- **Just below the trigger, median 172–189, normal exposure:** 6 of 11 rejected on palm detail (variance 1.24–1.75), and 3 of the 5 saved were borderline (2.01–2.03). Below 170: 1 of 4 rejected.
- **Time:** metering 418–559 ms with the rule, 250–286 ms without, so about +0.15 to 0.3 s. Shutter to saved 2.29 s with the rule, 1.93–2.45 s without; under the 3 s target.
- **Proposed, awaiting approval:** lower the trigger for the exposure change from 190 to 170. The bright-palm message keeps 190. EV -1.0 took medians of 190 down to about 159, so 170 should stay above the lamp-behind-hand limit of 110; this range has not been tested directly.
- No screen recording from this round was found on the phone.

## 2026-12-23 · Front camera takes a very bright palm one stop darker (live check pending)

- **Change (user approved):** `HandPhotoExposure` (new). Just before the shutter the palm median is read from the snapshot already taken for the tilt check. Front camera and median >=190: the photo is taken at EV -1.0, then the preview returns to normal. `Camera2Rules.aeCompSteps` now accepts negative EV; the face boost is unchanged. No acceptance limit changed; rear camera and normal light unchanged.
- Codex made only the `aeCompSteps` edit and stopped; Claude applied the rest from the spec.
- **Verified:** 665 unit tests pass (2 new), lint 0 errors / 31 warnings, debug and Release build.
- **Not verified yet:** live shots (bright palm on a dark background, normal light) and the extra time before the photo.
- Spec: [TASK_2026-12-23_palm_bright_exposure.md](project/codex/TASK_2026-12-23_palm_bright_exposure.md). Rollback: `rollback/before-palm-bright-exposure-20261223/`. The debug build is on the Tecno now.

## 2026-12-23 · Very bright palm, exposure test done: lower exposure fixes palm detail, not finger edges on a pale wall (no app code changed)

- **Test:** Tecno front camera, the user's palm facing a lamp in front of a pale wall, EV 0 / -0.5 / -1.0 in turn, 18 photos held still and 18 moving.
- **Palm detail passed, held still:** EV 0 1/6 (palm mean 201–212), EV -0.5 4/6 (173–179), EV -1.0 6/6 (142–155). **Moving: 0/18 at every EV**, so blurred photos were not let through here.
- **Finger edges (limit 12.0), all checks run on the same photos:** weak at every EV on the pale wall; median edge 9.1–12.2, 10.1–13.9, 9.3–11.0. So at EV -1.0 all 6 still photos then stop at QUALITY_UNCERTAIN. Photos passing every check: 1/6, 1/6, 0/6. This is the known gap H8, not caused by exposure.
- **Archive check:** of the 6 sharp bright palms rejected on 11-30, the finger-edge check passes for 2 (dark background) and fails for 4 (pale wall). Lower exposure alone could therefore rescue about 2 of 6.
- **Proposed, awaiting approval:** front camera only, when the palm mean before the shot is >=190, take the photo at EV -1.0; no limit changes. The extra time before the shot is not measured. Verify with live shots on a darker background and with normal light unchanged.
- **Limits:** one person, one phone, one lamp. Tests: `PalmExposureCompareDeviceTest`, `PalmExposureEdgeReplayDeviceTest`. Evidence: `build/palm-bright-detail-20261223/` (`edges.py`, `bright_test.png`). Release reinstalled.

## 2026-12-23 · Very bright palms fail on palm detail: study, exposure test ready (no app code changed)

- **Data:** 294 archived and live palm photos with brightness and detail values, 134 with a user label (one person, one phone).
- **Front camera, by palm mean:** detail failures 4/77 at 120–150, 9/51 at 150–170, 7/12 at 170–190, 11/13 at >=190; median variance 3.72, 2.79, 1.86, 1.75 (limit 2.00). At >=190, 6 of 8 photos the user called sharp are rejected. The relative-detail limit never fires.
- **Exposure:** the 15 front photos with a mean >=170 and an exposure log were all taken at 30 ms and ISO 906–928, so the camera hardly lowers exposure for a bright palm. The rear camera does lower ISO.
- **Option 1, lower exposure for bright palms:** not proven yet. Dry run without a hand: EV -1.0 lowers ISO from 928 to 521–584; EV -0.5 lowers it only part of the time.
- **Option 2, lower the variance limit for bright palms:** 1.6 at mean >=190 would pass all 6 sharp ones and still stop the 1 blurry one, but one blurry example is not enough evidence.
- **Next:** `PalmExposureCompareDeviceTest` (new, measurement only) photographs one palm at EV 0, -0.5 and -1.0 in turn, 18 photos. Needs the user's palm near a lamp, held still and then moving slightly.
- **First try with the user's palm (2 x 18 photos): not usable for this question.** It was room daylight, palm mean 64–151, never near 190. At a mean of about 150 (rounds 5–6, held still) EV -1.0 raised the variance from 2.27–2.63 to 3.40–4.26, but that is only 2 pairs. Some visibly blurred moving photos passed the detail limit (known gap H7). The test now shows the live brightness and starts only at >=190.
- Codex wrote only the camera setup; Claude wrote the rest of the test. The debug build is on the Tecno now. Evidence: `build/palm-bright-detail-20261223/`.

## 2026-12-23 · Release: code shrinking on, x86 APKs dropped, Android backup off

- **Change (user approved):** R8 code and resource shrinking for Release ([proguard-rules.pro](../app/proguard-rules.pro)); APKs only for arm64-v8a and armeabi-v7a; `allowBackup="false"`, and the backup rules also exclude all app files. New `-PshrinkDebug=true` builds a debug variant shrunk with the Release rules so the replay tests can check them (off by default). Rollback: `rollback/before-release-shrink-20261223/`.
- **Size (arm64 Release):** 112.8 to 103.6 MB; compressed dex 10.9 to 2.2 MB.
- **Found by testing:** the first shrunk build compiled but **could not load the face or the hand detector**. R8 had removed the constructors of the ML Kit registrars and rewritten the flogger class that MediaPipe looks up on the stack. Two keep rules fix it. Any later library update needs the replay again.
- **Verified on the Tecno, unshrunk vs shrunk, same photos:** 49 face cases (same outcome, message and model scores), 185 saved palms and 133 rejected palms: 0 differences. The real Release APK opens, shows licences and saved photos, and runs both the hand and face cameras without load errors.
- **Live check (user, 16:36, shrunk Release on the Tecno):** 1 face and 2 palm pairs (right, left) saved; shutter to result 2.1–2.3 s; no crash in the log.
- **Not checked:** the 32-bit APK on a phone; a 2 GB RAM phone.
- Phase 1 report for P'Off: [PHASE1_REPORT_2026-12-23_send.md](project/PHASE1_REPORT_2026-12-23_send.md).
- Evidence: `build/release-shrink-20261223/` (`replay.sh`, `compare.py`, results, logs). 663 unit tests pass, lint 0 errors / 31 warnings, debug and both Release APKs build (armeabi-v7a 86.9 MB).

## 2026-12-23 · Release checklist (no app code changed)

- Report: [RELEASE_CHECKLIST_2026-12-23.md](project/RELEASE_CHECKLIST_2026-12-23.md), checked on the arm64 Release APK of `924ca50`.
- **Must fix before release:** signed with the debug key; package name is `com.example.facehandscanner`; saved photos are never removed automatically (~1 MB per face + one hand); no privacy policy (needed for Google Play).
- **Should fix:** x86/x86_64 APKs have no MediaPipe library, so the hand scan cannot work there; code shrinking is off; `allowBackup` is on (photo folders are excluded).
- **OK:** camera is the only runtime permission and there is no internet permission; test features are guarded by `BuildConfig.DEBUG` (read in code); licences; targetSdk 36; all 5 native libraries are 16 KB aligned.
- **Size trial in a throwaway copy:** code shrinking takes arm64 from 112.8 to 103.6 MB (estimated download 78 to 69 MB). The shrunk app was **not** run.
- **Waiting:** the user's approval for the "should fix" items; P'Off's decisions on release channel, package name and key, and photo retention.

## 2026-12-23 · Palm: a very bright palm is told to avoid direct light, not to add light

- **Change (user approved):** when a palm photo fails on palm detail and the palm median is >=190, the message is now the existing "ฝ่ามือสว่างเกินไป กรุณาหลีกเลี่ยงแสงส่องตรงฝ่ามือ" with matching help. Pass/fail rules unchanged. Edited by Claude because every touched line contains Thai.
- **Verified:** 663 unit tests pass (1 new), lint 0 errors / 31 warnings, debug and Release build. Replay of all 133 archived rejected palms on the Tecno (`PalmMessageReplayDeviceTest`): 13 messages change (10 front, 3 back, median 190–206), including the 3 from today; the other 120 stay the same.
- **Limits:** the photo is still rejected, sharp or not. Palms at 180–189 keep the "add light" text. The re-check of the encoded JPEG keeps the old text. Not checked in a live shot.
- Rollback: `rollback/before-palm-bright-message-20261223/`. Evidence: `build/palm-light-limits-20261223/message_replay.jsonl`. Release reinstalled.

## 2026-12-23 · Palm light live shots: lamp behind the hand 4/4 stopped; bright palms get the wrong advice (no code change)

- **Tested:** Tecno, debug build with the lamp-behind-hand rule, 11 user shots (`build/palm-light-limits-20261223/live/`, `live_sheet.png`).
- **Lamp behind the hand, front camera:** 4/4 not saved, all with the right message. All 4 had also failed another check, so the new "stop a passed photo" branch did **not** run live; it is proven only by the replay (4 of 182) and unit tests.
- **Palm facing the lamp, front camera:** 0/3 saved, palm mean 199–207, all "palm detail not enough, add light in front".
- **Rear light on:** 3/4 saved, mean 174–194; the other was a framing reject.
- **Finding 1:** the "too bright" limit (mean >=230) still never fires. The brightest palm of 302 readings has a mean of 211: auto exposure keeps it below. Direct sun is untested.
- **Finding 2:** on the front camera with a palm mean >=190, 11 of 13 photos failed on palm detail (archive 8/10, today 3/3). Of the 7 archived fails the user labelled, 6 were sharp. Strong front light flattens the palm lines, and the message then asks for **more** light.
- **Proposed, awaiting approval:** for this case only (palm detail fails and palm mean >=190), show the existing "palm too bright, avoid direct light" text and matching help. No limit changes. Fixing the false rejects themselves would need an exposure test.
- Release (with the lamp-behind-hand rule) reinstalled.

## 2026-12-23 · Palm: a photo with the lamp behind the hand is no longer saved

- **Change (user approved):** `HandBacklightRules` already picked the message for failed photos; it now also stops a photo that passed every other check (>=1% of the frame clipped and palm median <110; limits unchanged). Message: the existing "หันฝ่ามือเข้าหาแสง ไฟอยู่ด้านหลังมือทำให้ฝ่ามือมืด". No new model.
- **Verified:** 662 unit tests pass (1 new), lint 0 errors / 31 warnings, debug and Release build. Replay of all 182 archived saved palms on the Tecno (`PalmBacklitReplayDeviceTest`): exactly the 4 lamp-behind-hand photos are stopped, the other 178 are not; the check takes 6 ms median, 23 ms at most.
- **Not verified:** live shots with this build, other people, phones and lamps. Test build is on the phone; Release goes back after the user's shots.
- Spec: [TASK_2026-12-23_palm_backlit_reject.md](project/codex/TASK_2026-12-23_palm_backlit_reject.md). Rollback: `rollback/before-palm-backlit-reject-20261223/`. Evidence: `build/palm-light-limits-20261223/replay.csv`.

## 2026-12-23 · Palm light limits measured on 291 archived palms (no app code changed)

- **Correction:** the phase 1 list said face sharpness was never measured on real blur. That was out of date: it was measured and changed on 12-09 (49/49 sharp pass, 14/18 blurry rejected on labelled photos). Only palm light (H6 in the criteria audit) was still unmeasured.
- **Data:** 302 palm stills from the 12-18 backup, 291 with a light reading (181 saved, 110 rejected). One person, one phone.
- **Too dark (mean <65, median <60 or dark share >=45%):** fired 6 times (mean 52–62). 5 have a lamp behind the hand, with noisy, faint lines. 1 (`20261210_113513`) is a plain dark photo whose main lines still show. Every saved palm has a mean of 79 or more; only one photo, a rejected one, lies between 65 and 79.
- **Too bright (mean >=230 and >=50% of pixels >=245):** never fired. The brightest palm has a mean of 211 and no photo has a single sampled palm pixel >=245, so this limit has no evidence at all.
- **Lamp behind the hand (existing `HandBacklightRules`, message only):** true for 10 rejected and 4 saved palms. No other saved palm (177) matches it.
- **Still to do:** very bright palms (rear light close up, direct lamp or sun). Data and scripts: `build/palm-light-limits-20261223/`.

## 2026-12-23 · Failed save on a full phone now says "storage is full" (face and palm)

- **Change (user approved):** `core/StorageFull.kt` (new). When a save fails with "no space left", or fails with under 20 MB free, face and palm show "พื้นที่ในเครื่องเต็ม กรุณาลบไฟล์ที่ไม่ใช้ แล้วถ่ายใหม่"; palm help text matches. Other failure texts and all photo acceptance rules unchanged.
- **Test switch (debug builds only):** `files/simulate_storage_full.txt` makes the photo write fail like a full phone, so the phone never has to be filled again.
- **Verified:** 660 unit tests pass (3 new), lint 0 errors / 31 warnings (2 new: `UsableSpace` advice; the real free space at the moment of failure is what is wanted here), debug and Release build. Tecno, simulated failure on stored photos: face and palm both fail as storage-full, no partial file, app file list identical before and after, saving works again afterwards.
- **Live check (user clip, 13:11, Tecno debug build, simulated failure):** face 1 shot and palm 4 shots all showed the storage-full text; palm also showed the matching help. No crash, no new file in `face_captures` or `hand_captures`. Switch removed and Release reinstalled afterwards.
- **Headings (user approved after the clip):** when storage is full both dialogs are now headed "บันทึกภาพไม่สำเร็จ", because the photo itself passed; every other failure keeps its heading. 661 unit tests pass, lint 0 errors / 31 warnings, builds pass. Checked on Tecno screenshots from `StorageFullDialogDeviceTest` (new; needs no camera): `build/low-storage-20261223/dialogs.png`. Release reinstalled.
- **Not verified:** a real "no space" write error.
- Spec: [TASK_2026-12-23_storage_full_message.md](project/codex/TASK_2026-12-23_storage_full_message.md). Rollback: `rollback/before-storage-full-message-20261223/`. Evidence: `build/low-storage-20261223/`.

## 2026-12-23 · Low storage: saves survive a full phone on the Tecno, but the failure text is misleading (no app code changed)

- **Test:** `LowStorageDeviceTest` (new, androidTestDebug) runs the real face and palm save code on stored photos while a temporary file fills `/data`. Debug build, Tecno.
- **Result:** with 36 KB free and with 0 bytes free at the start, face and palm were saved every time; no crash, no leftover file, saved photo list unchanged.
- **Why it still saved:** Android's `installd` freed space by itself while the photo was being checked (0 → 1.0 GB). So a write that really fails with "no space" was **not** exercised.
- **Side effect:** Android deleted about 1 GB of other apps' caches on the user's phone. This was not announced beforehand. The full run must not be repeated on this phone without asking.
- **Found by reading the code:** when a write does fail, partial files are removed, but the text is wrong: face "ตรวจหรือบันทึกภาพไม่สำเร็จ กรุณาถ่ายใหม่" and palm "…กรุณาจัดมือเข้ากลางแล้วลองใหม่". Neither says the storage is full, so the user would retake forever.
- **Proposed, awaiting approval:** when a save fails and free space is low, say that the storage is full and what to do; test with a simulated write failure, not a full phone.
- Release build reinstalled. Evidence: `build/low-storage-20261223/`.

## 2026-12-23 · Face photo RAM: segmenters load by path; LOW devices release photo models

- **Change (user approved the revised plan, code by Codex, reviewed line by line):**
  - All devices: `FaceSegmentation` and `FaceHairSegmentation` use `setModelAssetPath`; the checksum check is kept.
  - LOW devices only (`DeviceTierPolicy.releasePhotoModels`): the MediaPipe face and hand models are released before the segmenters run, the segmenters right after the check, and the segmenters are not preloaded.
- **Spec:** [TASK_2026-12-23](project/codex/TASK_2026-12-23_photo_model_release.md). Rollback: `rollback/before-photo-model-release-20261223/`.
- **Verified:** 657 unit tests pass, lint 0 errors, Release builds.
- **Replay of 49 photos on the Tecno** (debug builds, same day, no camera running): outcome, message and segmentation/attribute scores are identical on all 49 for both new builds.

| Build | Peak PSS | Native heap at check start, 2nd → last photo | Median check time |
|---|---|---|---|
| before | 661 MB | 411 → 413 MB | 1,199 ms |
| after, normal | 593 MB | 365 → 365 MB | 1,210 ms |
| after, `-PdeviceTier=low` | 470 MB | 123 → 125 MB | 2,042 ms |

- **Live scan in the LOW rehearsal (debug build, Tecno, 12:22), 2 faces and 1 palm, all saved first try, no crash:**
  - face peak 519 MB (photo 1) and 539 MB (photo 2); 403–425 MB after photo 1, 405 MB after photo 2. This morning's normal Release build peaked at 709 MB.
  - palm peak 446 MB; start screen afterwards 236–246 MB
  - shutter → result: **4.08 s and 3.20 s, over the 3 s target.** Debug builds are slower than Release, and Release cannot be forced to LOW, so the Release time is not known.
- **Phone state:** the new Release build is installed and opens face and hand; `memtest.txt` restored and the recorder removed (this first failed unnoticed and was done later the same day, after the low-storage test).
- **Remaining:** RAM and time on a real 2 GB phone; live RAM of the new Release build on a normal device (only the replay was measured).
- Evidence: `build/ram-20261223/` (`replay_*.json`, `replay_pss_*.txt`, `compare_replay.py`, `scan3_mem.txt`, `scan3_logcat.txt`).

## 2026-12-23 · Which photo model leaks when closed (measurement only, no app code changed)

- **Why:** the user approved "LOW devices: run photo models one by one, release after each photo". The log already had results against it: L1 (11-24) leaked ~16 MB per photo when releasing, and running the segmenters one by one (11-27) did not lower the peak. So the cause was measured first.
- **Test:** `PhotoModelReleaseLeakDeviceTest` (new, androidTest), Tecno, 10 rounds of create, run, close per model. Native heap after close, round 1 → round 10:
  - SelfieMulticlass, loaded as now (`setModelAssetBuffer`): 43.3 → 183.8 MB, **+15.6 MB per round** (the model file is 15.6 MB)
  - SelfieMulticlass with `setModelAssetPath` or a file descriptor: 27.7 → 27.7 MB, **no leak**; while loaded 114 MB instead of 161 MB in round 1
  - hair segmenter, loaded as now: 28.4 → 35.2 MB, +0.75 MB per round (file 0.75 MB)
  - hand and MediaPipe face: flat
- **Reading:** the ImageSegmenter keeps its copy of the model buffer after `close()`. The current app should therefore also lose ~16 MB each time the face screen is opened and sees a face; not measured in the app itself.
- **Test pitfall:** without a visible screen the Tecno power manager (`Hiber`) freezes the process after ~5 s, which looked like a hang. The test now opens `MainActivity` first.
- **Revised proposal, awaiting approval:** (1) all devices: load both segmenters by asset path; (2) LOW devices: release the MediaPipe face and hand models before the segmenters, and the segmenters after each photo. Release build reinstalled on the Tecno.
- Evidence: `build/ram-20261223/photo_model_leak3.txt`, `photo_model_leak.txt` (MediaPipe face).

## 2026-12-23 · RAM fixes: shared ML Kit clients, hand models only in hand mode

- **Change (user approved, code by Codex, reviewed line by line):**
  - New `SharedFaceDetectors.kt`: one ML Kit client per option set for the whole process, never closed. Used by the live face screen, the face photo check, the eye-contour check and the palm face-in-photo check. Options unchanged.
  - `CameraScreen.kt`: `HandDetectionCore` exists only in hand mode. Lens switch, settings and the hand instructions keep it; leaving hand mode closes it.
- **Spec:** [TASK_2026-12-23](project/codex/TASK_2026-12-23_ram_shared_mlkit_hand_release.md). Rollback: `rollback/before-ram-shared-mlkit-20261223/`.
- **Verified:** 656 unit tests pass, lint 0 errors, debug, androidTest and Release build.
- **Tecno, Release, no face or hand in view (PSS), 12 clean face↔hand cycles:**
  - face after hand: 312–331 MB, no upward trend (12-18: 520–540 MB)
  - hand: 456–493 MB, no upward trend
  - native heap in face mode: 116 MB in cycle 1, 110 MB in cycle 12 (before: about +11 MB per face open and close)
  - hand models reload on each entry; first hand result 404–449 ms after the camera starts opening
  - no crash, ANR or rejected task in the log
- **Cycle 13 read 606 MB and cycle 14 was not measured:** a face came into view at 11:09:55, which starts the designed photo-model preload; USB was unplugged at 11:10:00 and the app was swiped away at 11:10:01 (`remove task`). Not a crash.
- **Open:** about 600 MB with a face in view is one reading taken around the preload, not a controlled measurement. It matters for 2 GB phones. Measured below.
- **Real scan with the new build (11:25):** face photo saved (check 1831 ms) and palm crops written, no crash. RAM was not captured, because USB dropped at 11:24:32, before the scan. Idle on the start screen afterwards: 219 MB, against 88 MB on a fresh start.
- RAM recorder now runs on the phone (`ramrec.sh`), so a USB drop no longer stops it.
- **RAM during a second real scan (11:30, Release, one session, PSS sampled on the phone about every 0.4 s):**
  - face in view, photo models loaded: 578 MB
  - face photo check and save: peak 709 MB (native 442 MB), then 699 MB for about 5 s until the face screen closed
  - hand capture: peak 508 MB
  - start screen 20 s after the palm was saved: 225 MB
  - face saved on the first shot; first palm shot rejected as QUALITY_UNCERTAIN (finger edges), second saved; no crash
- **Cause of the peak:** the photo models load when a face appears and stay loaded until the face screen closes; Release runs both segmenters in parallel on every device. `DeviceTier.LOW` only disables the third hand model, so a 2 GB phone runs the same face load. Not tested on a 2 GB phone.
- **Proposed, awaiting approval:** on LOW devices only, run the photo models one after another and release them after each photo.
- Evidence: `build/ram-20261223/` (`cycles.txt`, `cycles_logcat.txt`, `pilot.txt`, `scan2_mem.txt`, `scan2_logcat.txt`).

## 2026-12-18 · Readiness phase 1: Release RAM and robustness on Tecno (no app code changed)

- **Setup:** app files backed up first (`build/readiness-20261218/app_files_backup.tar`, 845 MB). The Release arm64 APK is 113 MB, installed over debug with data kept.
- **RAM in Release, no face in view (PSS):**
  - start screen: 84 MB
  - face camera: ~300 MB
  - hand camera: ~450 MB
  - face camera after visiting hand: 520–540 MB, because the hand models stay loaded for the whole scanner screen
- **Leak found:** each face-camera open and close leaves about 11 MB of native heap behind. After 14 face↔hand switches the peak went from 543 to 672 MB. Hand open and close does not leak.
  - Isolated with the debug `memtest.txt` switches: it is gone only with `no_mlkit`.
  - `MlkitFaceLeakDeviceTest` (new, measurement only), with 8 rounds of ML Kit face-detection 16.1.7:
    - a new client per round, then `close()`: +9.1 MB per round (8.1 → 81.2 MB)
    - one reused client: flat at 17.3 MB
  - Cause: ML Kit does not free its model on `close()`. Our close path does run.
  - Logs: `isolate.txt`, `isolate_face.txt`, `mlkit_leak.txt`.
- **Robustness, Release:**
  - 4000-event monkey (seed 1218): no crash or ANR
  - 15× Home→return with the camera open: camera recovers, PSS stable at ~298 MB
  - opening the system camera and returning: recovers
  - rotation: stays portrait
  - camera permission revoked: clear message with grant and settings buttons; permission restored afterwards
- **Not done yet:**
  - RAM during a real capture with a face (needs the user)
  - low-storage test
  - fix proposal awaiting approval: shared ML Kit clients; release hand models when leaving hand mode

## 2026-12-18 · Daily summary for 12-16 to 12-18

- Written: [DAILY_SUMMARY_2026-12-18.md](project/DAILY_SUMMARY_2026-12-18.md) and [DAILY_REPORT_2026-12-18_send.md](project/DAILY_REPORT_2026-12-18_send.md).
- Clips in `build/report-20261218/`, with the status bar cropped.

## 2026-12-18 · Face: glasses tip (A) and eye check after a saved glasses photo (B)

- **Changed (user approved "A และ B"; Codex per [TASK](project/codex/TASK_2026-12-18_glasses_tip_and_eye_check.md); Claude wrote `FaceGlassesEyeCheck.kt` with every Thai text and the rules, then reviewed):**
  - **A1:** the face instructions have a new step 4: "ถ้าใส่แว่น: หันหลังให้หน้าต่างหรือดวงไฟ และก้มคางเล็กน้อย…"
  - **A2:** once a shot in this session shows glasses (saved with the eye check, or rejected for glare), the camera screen shows "ใส่แว่น: หันหลังให้หน้าต่าง ก้มคางเล็กน้อย" at the bottom while it waits for the next shot.
    - The preview has no glasses detector. Adding one would cost CPU and RAM on low-end phones, so the first sign of glasses comes from the photo check.
  - **B:** when FaceAttribNet's glasses score is ≥ 0.65 on a saved photo, the result shows an enlarged strip of both eyes and asks the person to choose.
    - "ตาชัด ใช้ภาพนี้" keeps the photo.
    - "มีแสงทับตา ถ่ายใหม่" deletes the saved photo and retakes.
    - Back does nothing until they choose.
    - Logs: `glasses_eye_check offered=… / result=accept|retake`.
  - No check, threshold or existing message changed. This applies to Release too.
  - Backup: `rollback/before-glasses-tip-eye-check-20261218/`.
- **Verification:**
  - 656/656 unit tests pass, including 5 new in `FaceGlassesEyeCheckTest`. Lint has 0 errors, and Release compiles.
  - On the Tecno, the new instruction step shows.
- **Phone clip without glasses (16:36–16:37, `build/glasses-tip-20261218/clip.mp4`, `logcat.txt`):**
  - 3 saved shots, glasses score 2e-6 to 2e-5, `offered=false`.
  - Correct: no eye check and no camera tip without glasses. The normal "เสร็จสิ้น / ถ่ายใหม่" buttons were unchanged.
- **Phone clip with glasses (16:42–16:44, `build/glasses-tip-20261218/clip2.mp4`, `logcat2.txt`, `sheet2.png`):**
  - 5 saved shots, glasses score 0.84–0.99, `offered=true` on all 5. The eye strip showed both eyes enlarged.
  - 3 retakes: their photo folders were deleted. Only the 2 accepted photos (16:43:14, 16:44:02) remain in `files/face_captures`.
  - After the first retake, the camera tip "ใส่แว่น: หันหลังให้หน้าต่าง…" showed at the bottom while waiting. It is hidden when the camera is not armed.
  - Note: with the debug label buttons also on, the accept button sits below the fold and needs a scroll. Release has no label buttons.
- **Remaining:** nothing is committed.

## 2026-12-18 · D3 glasses: easier options than training (study; no code change)

- **Asked by the user:** is there something simpler in the app?
- **Research:** ICAO, UK and Netherlands guidance; OFIQ / ISO/IEC 29794-5; Incode, Unico and JourneyID; portrait-glare technique. Vendors prevent reflections or ask people to remove glasses. None documents a faint-reflection detector.
- **Tested** 12 cheap signals on the 40 labelled photos (`build/glasses-model-20261218/cheap_signals.txt`): blendshapes, iris brightness, sharpness, saturation, lid brightness, and left/right differences.
  - All 7 current misses fall inside the clear-photo range.
  - Lid brightness would track skin tone, so it was rejected.
- **Options and recommendation:** [GLASSES_EASIER_OPTIONS_2026-12-18.md](face/GLASSES_EASIER_OPTIONS_2026-12-18.md)
  - A: glasses tip before capture
  - B: eye check on the result for glasses wearers
  - C: ask glasses wearers to remove them; P'Off decides
- **Remaining:** the user's choice. No code was changed.

## 2026-12-18 · D3 glasses model: training pipeline ready (PC; no app change)

- **Built (user approved the plan, with the 2 GB-RAM limit):**
  - A CPU-only Python environment outside the repo.
  - `tools/glasses_model/prepare.py` builds eye-pair crops with the app's face landmarker.
  - `tools/glasses_model/train.py` trains a DINOv2-S teacher on the PC only and a small CNN student, scored by held-out group, with ONNX export.
  - Measurement-only `GlassesStudentBenchDeviceTest`.
  - Report: [GLASSES_MODEL_PIPELINE_2026-12-18.md](face/GLASSES_MODEL_PIPELINE_2026-12-18.md).
- **Licence:** DINOv2 is Apache-2.0, checked in the official repo's LICENSE and README. It stays on the PC. The student has no pretrained weights. ImageNet-trained weights were not used.
- **Result on the 40-photo, one-person set, holding out one session at a time:**
  - teacher 27/40, student 29/40, current rule 33/40
  - Both still miss the faint lid reflections and the soft eyes. This is expected with 20–32 training photos of one face.
- **Phone (Tecno), student 287 KB:**
  - one check takes 2.9–4.3 ms
  - native heap adds 1.6–2.7 MB
  - test-process PSS adds 10–14 MB; this is an upper bound that includes runtime pages the app already loads, and in-app RAM is not measured
- **Remaining:**
  - photos of other people wearing glasses
  - a person code in the label mode (needs approval)
  - nothing in the app; nothing committed

## 2026-12-18 · Face: glasses label buttons checked on a rejected shot (no code change)

- **Tested (Tecno, 13:22):** a hand on the cheek gave "กรุณานำมือออกจากบริเวณใบหน้า". The label buttons were tapped 8 times about 0.25 s apart.
- **Result:**
  - `files/glasses_labels/` holds the jpg, `.txt`, `.log.txt` and `.label.json`, with `sourceDir=face_rejected`, `appOutcome=rejected` and the reject message (Thai, intact).
  - The final label `eyes_unclear` matches the last tap.
  - Both result paths (saved and rejected) now work on the phone.
- **Remaining:** collect labelled photos of people wearing glasses.

## 2026-12-17 · Face: glasses labelling mode for the D3 dataset (test builds only)

- **Changed (user approved; Codex per [TASK](project/codex/TASK_2026-12-17_glasses_label_mode.md), Claude reviewed and fixed):**
  - New "โหมดเก็บรูปแว่น" checkbox on the face instructions screen, shown in debug builds only.
  - When the mode is on, the face result dialog (pass or reject) shows two buttons: "ตาชัด ควรผ่าน" and "ตาไม่ชัด/แสงทับตา ควรไม่ผ่าน".
  - Tapping one copies the raw JPEG plus its `.txt` and `.log.txt` into `files/glasses_labels/`, which is never pruned, and writes `<stem>.label.json` with the label, the app's outcome and its message. Tapping again changes the label.
  - New files: `GlassesLabelStore.kt`, `GlassesLabelButtons.kt`, `GlassesLabelStoreTest.kt` (3 tests). `FaceDebugRejectedPhotos.keep` now returns the stem.
  - Release builds are unchanged: everything is behind `BuildConfig.DEBUG`.
  - Backup: `rollback/before-glasses-label-20261217/`.
- **Review fixes over Codex:**
  - Codex misread the Thai in the task file and wrote Hindi button text. All Thai is now in constants.
  - `org.json` is a stub in JVM tests, so the JSON is written by hand with escaping.
  - Writes go through one thread, so relabels land in tap order.
  - The label target is cleared on every reject and new result, so a button never labels the previous photo.
- **Verification:**
  - 651/651 unit tests pass, lint has 0 errors, and Release compiles.
  - On the Tecno, the checkbox shows and turns on, and it creates `files/glasses_label_mode.txt` (`build/glasses-label-20261217/s1_toggle_on.png`).
- **Phone check (2026-12-18 13:02, Tecno):**
  - One saved shot, labelled 4 times in a row: unclear, clear, unclear, clear, with the last two taps 0.5 s apart.
  - `files/glasses_labels/` holds the jpg (same size as the source), `.txt`, `.log.txt` and `.label.json`. The final label is `eyes_clear`, matching the last tap, so writes land in tap order.
- **Remaining:**
  - The buttons on a rejected shot have not been tried on the phone.
  - Nothing is committed.

## 2026-12-17 · Face: cheek/jaw boxes count only inside the MediaPipe face outline (head-down false reject)

- **Changed (user approved A; Codex per [TASK](project/codex/TASK_2026-12-17_face_jaw_outline.md), Claude reviewed):**
  - `FaceMeshShadow` passes the MediaPipe FACE_OVAL ring (36 points) when it sees one face.
  - `FaceSegmentMeasureRules.measure` counts the cheek and jaw boxes only inside that ring. If clipping leaves fewer than 25% of the cells, or fewer than 4 cells, the full box is used.
  - Thresholds, messages and the other boxes are unchanged. The log gains `outline=true/false`.
  - New `FaceSegmentOutlineTest` (5 tests). The new `faceOutline` parameter is last in `FaceAccessoryClassifier.check`, so positional device-test callers still compile.
  - Backup: `rollback/before-face-jaw-outline-20261217/`.
- **Root cause, refined from the plan:** the jaw boxes were not too low. They reached past the narrower lower face onto the collar beside the chin (`build/face-pose-dim-ear-20261217/jawboxes.png`). Eye-to-mouth ratio barely changes with pitch (558 past captures: 1.10 frontal vs 1.11 head-down), so rescaling by the mouth would not have helped.
- **Verification:**
  - 648/648 unit tests pass, lint has 0 errors, and Release compiles.
  - `EvaluateAllDeviceTest` re-checked 435 archived face photos on the Tecno, before vs after (`build/face-jaw-outline-20261217/before|after/eval_face.jsonl`): exactly 5 changed. These are the 5 head-down photos from today, which go from rejected to saved. Nothing else changed.
  - The outline was used on 426/435 photos. The 3 photos still rejected by the outline rule are real covers: `hijab_wm_aswan`, `synthetic_bare_cheek_covered` and `synthetic_hijab_cheek_covered`.
- **Run note:** the first evaluation run froze for an hour because Tecno Hiber froze the app in the background. `run_eval.sh` now wakes the screen and brings the app to the front every 20 s.
- **After clip (Tecno, 15:55–15:56, `build/face-jaw-outline-20261217/clip_after.mp4`, `after_logcat.txt`):**
  - 4 of 4 shots saved: photo pitch −9.5 to −14.8°, `outline=true`, jaw clothes ≤ 0.003. No outline rejects.
  - Deeper tilts (preview pitch −20 to −25°) got "ขยับใบหน้าขึ้นอีกเล็กน้อย", because the face drops low in the oval; the user corrected before the shot. Past −28° the pose check blocked.
  - The 17–21° photo range is covered by the replay of this morning's 5 photos, not by this clip.
- **Remaining:** nothing is committed.

## 2026-12-17 · Face: head-down, dim-room and ear check on the Tecno (no code change)

- **Clip and logs:** `build/face-pose-dim-ear-20261217/` (`clip.mp4`, `logcat_dump.txt`, `rejected/`, `rejected_sheet.png`). Debug build, front camera, 13:24–13:26.
- **Head down, pitch −17 to −21°: 5 of 5 rejected "ปรับผ้าคลุม หมวก หรือผม ให้เห็นแก้มและกรามทั้งสองข้าง" (FACE_OUTLINE_COVERED). This is a false reject:** no cover, and the whole face shows (`rejected_sheet.png`).
  - Cause: `FaceSegmentation.kt` places the jaw boxes at `eyeY + 1.0–1.35 × v`, with `v = eye distance × yPerX`. Looking down shortens the face vertically, so the boxes land on the neck and collar. jawR clothes 0.49–0.58 > `CLOTH_COVER_MAX` 0.30.
  - The pose check itself passed (READY). Pitch −14° saved (jawR clothes 0.004). So in practice, head-down past about 15° cannot be saved, even though the limit is 25°.
- **Pitch −22.4°: rejected "ปัดผมที่บังตาออก".** Correct: fringe tips lie on the upper eyelid (`hair_132500.png`).
- **Dim room:** the preview showed "แสงน้อย หรือมีสิ่งปิดหน้า" (TOO_DARK, mean 37–55, p90 62–87), never "ย้อนแสง". Correct.
- **Ear:** at yaw 14° the photo saved, and the hand detector found no hands. So no false reject, but the ear filter was again not exercised.
- **Next:** proposal to place the jaw and cheek boxes from measured landmarks; waiting for the user's approval.

## 2026-12-16 · Face pose limit decided: keep 25°

- **Decision (user):** keep the current ±25° yaw/pitch/roll limit ([FacePoseRules.kt](../app/src/main/java/com/example/facehandscanner/camera/FacePoseRules.kt)). No longer waiting for P'Off. 25° matches the LUNA ID default and sits between ISO relaxed (15°) and AWS (45°) (`docs/face/FACE_POSE_LIMITS_RESEARCH_2026-12-08.md`). If the receiving service needs stricter, change to 15°.
- **Still to check (12-17 morning, user shoots):** head tilted down close to 25° with no hair on the eyes should save; past 25° should say to face the camera. Not yet tested on the phone.
- Clips for the 12-14–15 report: A1/A2 in `build/report-20261214/` cut and masked so no face or head shows; originals in `build/report-20261214-orig/`.

## 2026-12-15 · Daily summary

- [DAILY_SUMMARY_2026-12-15.md](project/DAILY_SUMMARY_2026-12-15.md) and [DAILY_REPORT_2026-12-15_send.md](project/DAILY_REPORT_2026-12-15_send.md) (ready to send to P'Off). Clips: `build/report-20261215/` (A1 before, A2 after the distance fix, B after all three fixes), status bar cropped and labelled.

## 2026-12-15 · D3 glasses glare: re-study (no code change)

- **State:** the lens rule has two paths, "band" and "bright" (11-25). The rule-B labelled set is 33/40 correct, and live strong reflections over the eye are rejected (Release clip 11-26 B1).
- **The 7 still wrong:**
  - D15 and D17: a faint window reflection reaching the upper eyelid. bandBlob 0, bright 1.7–2.0.
  - C02, C04, D16, D18: eyes soft behind the lens.
  - A4: a coated lens, wrongly rejected.
  - Eye crops: `build/d3-restudy-20261215/missed_eyes_sheet.png`.
- **Re-checked the logged clarity values** (`build/ruleb-set-20261124/replay.json`):
  - lidSharp: blur 0.28–0.44, glasses PASS 0.35–0.64
  - lidEdge: blur 24–33, glasses PASS 26–39
  - catch: blur 65–100, glasses PASS 63–98

  All three overlap completely. This confirms the 11-20 to 11-24 finding: no single pixel value separates them. The visible difference is where a faint reflection lies (on the eyelid or above it).
- **Options were drafted for the user. No code was changed.**

## 2026-12-15 · Face: combined phone test of distance, ear and dark-room fixes

- **Clip:** user, Tecno debug, 16:36–16:40. Files: `build/face-min-size-20261215/clip_combined.mp4`, `sheet_combined.png`, `ear_logcat.txt`.
- **Normal light, ear visible:** 14 shots.
  - 10 saved (748×1105 to 801×1206).
  - 1 "จัดใบหน้าให้เห็นครบ" (first shot).
  - 1 "ปัดผมที่บังตา" (fringe, correct per policy).
  - 0 false "นำมือออก". There were no `hand_jpeg_ignored_small` events: the ear was never detected as a hand this time, so the ear filter ran on the phone only through its unit tests.
- **Hand on the cheek:** rejected "กรุณานำมือออกจากบริเวณใบหน้า" (16:39:22, real hand). With the hand held in front of the face, the preview did not shoot (placement messages) and it shot after the hand moved away. The live preview hand check is off by design (`handPreview=false`).
- **Arm's length:** "ขยับเข้าใกล้กล้องอีกเล็กน้อย" (02:46).
- **Lights off:** "แสงน้อย หรือมีสิ่งปิดหน้า" (TOO_DARK, p90 27–54), never "ย้อนแสง". The room was pitch dark, so the old p90 rule caught it before the new 1.2 ratio. The new branch was not exercised on the phone.
- **Real backlight (bright light behind):** preview BACKLIT, ratio 1.59–1.85. Photos 2/2 rejected "แสงด้านหลังแรงกว่าใบหน้า". This is correct and unchanged.
- **Still to check:** a dim, not pitch-dark room (like 12-09: ratio 1.14, p90 116) for the new ratio branch, and a case where the ear is detected as a hand.

## 2026-12-15 · Face: dark room says "ใบหน้ามืดเกินไป" instead of "ย้อนแสง" (approved "อนุมัติแก้ห้องมืด")

- **Spec:** [TASK_2026-12-15_face_dark_room.md](project/codex/TASK_2026-12-15_face_dark_room.md). Codex edited; Claude reviewed every line.
- **Change:** `FaceLightingRules.MIN_BACKLIT_SURROUND_RATIO = 1.2`. When the backlit condition holds but the surround is less than 1.2 × the face mean, the result is TOO_DARK instead of BACKLIT. Both block the shot; only the message changes.
  - Dark room on 12-09: ×1.14.
  - Labelled backlit: ×1.26, ×1.35 and ×1.56.
- **Tests:**
  - `spreadBoundary` now uses bg 130.
  - New `darkRoomWithSlightlyBrighterSurroundIsTooDarkNotBacklit`. The BACKLIT side of the boundary is 120.01, because 100 × 1.2f is just above 120 in float.
- **Checks:** unit tests 643/643, Release compiles, lint 0 errors. Debug installed on Tecno together with the ear and distance fixes. Logcat continues in `build/face-min-size-20261215/ear_logcat.txt`.
- **Backup:** `rollback/before-face-dark-room-20261215/`.
- **Still to check:** one combined phone clip covering the ear, a hand near the face, arm's length, a dark room and a real backlight. The 1.2 limit is close to the 1.26 backlit case.

## 2026-12-15 · Face: ignore ear-sized "hands" (approved "อนุมัติแก้หู")

- **Spec:** [TASK_2026-12-15_face_ear_hand.md](project/codex/TASK_2026-12-15_face_ear_hand.md). Codex edited; Claude reviewed every line.
- **Change:**
  - `FaceHandRules.MIN_HAND_TO_FACE_RATIO = 0.45`. `assess` now skips a detected hand whose box long side (px) is below 0.45 × face width (px), for both the face-margin and oval checks, and reports it through the new `onIgnored`.
  - `FaceCaptureProcessor` logs `hand_jpeg_ignored_small`.
  - The live preview (`CameraPreview.kt:181`) uses the same rule.
- **Tests:**
  - New `earSizedHandOnFaceEdgeIsIgnored`: the logged ear gives CLEAR.
  - New `realHandSizeNearFaceIsStillBlocked`: the same points scaled to 0.75 × face give NEAR.
  - Codex's spread-out test hand broke 3 geometry tests. Claude rewrote the helper as a 0.2-long hand that runs outward from the guide centre. All existing intents are kept.
- **Checks:** unit tests 642/642, Release compiles, lint 0 errors. Debug installed on Tecno 14:45. Logcat: `build/face-min-size-20261215/ear_logcat.txt`.
- **Backup:** `rollback/before-face-ear-hand-20261215/`.
- **Still to check:**
  - phone clip: ear no longer rejects, and a hand on the cheek or near the face is still rejected
  - only 5 real-hand cases support the 0.45 limit

## 2026-12-15 · Face: minimum face size 0.60 → 0.75 (approved "อนุมัติ A")

- **Spec:** [TASK_2026-12-15_face_min_size.md](project/codex/TASK_2026-12-15_face_min_size.md). Codex edited; Claude reviewed every line.
- **Change:** `FaceGuideGeometry.MIN_WIDTH_RATIO` 0.60 → 0.75. `TARGET_WIDTH_RATIO` 0.72 → 0.82, so the target face stays inside the READY range; it is used only by `faceTarget`/`eyeBandY` and tests. The oval, the messages and the other limits are unchanged. A face below 0.75 now gets the existing "ขยับเข้าใกล้กล้องอีกเล็กน้อย".
- **Tests:**
  - New `armLengthSquareFaceIsTooFarButComfortableDistanceIsReady` (0.68 gives TOO_FAR, 0.80 gives READY).
  - `CaptureSizePolicyTest` now expects 0.75.
  - Claude moved the 60/59.9 boundary in `FacePlacementGuidanceTest` to 75/74.9 (Codex missed it).
- **Checks:** unit tests 640/640, Release Kotlin compiles, lint 0 errors. Debug installed on Tecno 13:49. Logcat: `build/face-min-size-20261215/after_logcat.txt`.
- **Backup:** `rollback/before-face-min-size-20261215/`.
- **After clip** (user, 14:26–14:28; `build/face-min-size-20261215/clip_after.mp4`, `sheet_after.png`, `after_logcat.txt`):
  - **Distance works.** At arm's length the app showed "ขยับเข้าใกล้กล้องอีกเล็กน้อย" and did not shoot (00:09, 00:25, 00:43). There were no "ไม่ชัด" rejects.
  - 8 shots: 2 saved (850×1276, 747×1122), 1 "ปัดผมที่บังตา" (fringe), and **5 "กรุณานำมือออกจากบริเวณใบหน้า" with no hand in view**.
- **New problem found: the ear is read as a hand.**
  - In all 5 rejects the hand detector returned a tiny box (33–48 × 104–117 px) on the right ear (`rejected/hand_box.png`).
  - Hand box max side ÷ face width: ear 0.22–0.25. Real hands in earlier logs: 0.71–1.24 (5 cases from 11-18 to 11-25).
  - Probably more frequent now that the face is bigger. Not proven: no ear-as-hand case was found in earlier logs.
- **Not committed.** Proposed fix: in `FaceHandRules.assess`, ignore a detected hand whose box is smaller than 0.45 × face width, and log it. This waits for approval.


## 2026-12-15 · Face too far: study (no code change)

- **Data:** 135 face photos from 12-09. For each photo, the preview `widthRatio` logged last before it (face box width ÷ oval width) was matched to it. Script: `build/face-distance-20261215/ratio_vs_width.py`. Output: `ratio_width.csv`.
- **Result at 1/25 s (sharpness pass = score ≥90):**

  | widthRatio | Pass |
  |---|---|
  | 0.60–0.70 | 3/22 |
  | 0.70–0.75 | 3/10 |
  | 0.75–0.90 | 31/37 |

  The ratio tracks the face width in the photo closely (0.60 ≈ 350 px, 0.80 ≈ 460 px).
- **Cause:** `FaceGuideGeometry.MIN_WIDTH_RATIO = 0.60` lets the preview say READY at arm's length, so the shot then fails "ไม่ชัด".
- **Proposed:** raise the minimum to 0.75. The existing "ขยับเข้าใกล้กล้องอีกเล็กน้อย" message would then show. This waits for the before clip and for approval.
- **Before clip** (user, Tecno, current app; `build/face-distance-20261215/clip_before.mp4`, `sheet_before.png`, `sheet_far.png`):
  - Arm's length, 4 shots: 2 passed (720×837 and 720×829, crop widened around a small face) and 2 were rejected "ภาพใบหน้ายังไม่ชัด" (00:19, 00:25).
  - Closer, 4 shots: 4/4 saved (790×1169, 747×1137, 720×1073, 779×1172).
  - No logcat: adb showed `unauthorized`.
- **Still to check:** one person, one phone and a ceiling light only.

## 2026-12-15 · Palm crop question decided (no code change)

- The 12-11 question "≥720 px crop or hand-only crop" was decided without P'Off: keep the current ≥720 px crop and reshoot when a face is detected. P'Off's confirmed rule (11-12) says saved files must be ≥720 px, and a hand-only crop would fall below that. The line was removed from the backlog in [DAILY_SUMMARY_2026-12-14.md](project/DAILY_SUMMARY_2026-12-14.md). The memory "decide before asking P'Off" gained this case.

## 2026-12-14 · Daily summary for 12-14 written

- [DAILY_SUMMARY_2026-12-14.md](project/DAILY_SUMMARY_2026-12-14.md) and [DAILY_REPORT_2026-12-14_send.md](project/DAILY_REPORT_2026-12-14_send.md) (ready to send to P'Off). Clips: `build/report-20261214/` (A1/A2 labelled before/after, B Release).

## 2026-12-14 — Code clean-up from the audit (no behaviour change)

- Approved ("เริ่มทำต่อเลย"). Spec: [TASK_2026-12-14_cleanup.md](project/codex/TASK_2026-12-14_cleanup.md). Codex edited and Claude reviewed every line. Claude also removed `HandFrameAnalyzer.isDebugBuild`, which became unused.
- **Removed:**
  - `FaceAccessoryWorker.kt`, `GuidanceGate.kt`, `HandAutoCaptureGate.kt`
  - `FacePreviewBoxCompare`
  - `HandScanTiming`, `requestCapture`, `verifySavedImageExperiment`, `captureRequested` and 6 unused vars in `HandFrameAnalyzer`
  - `HandImageStore.saveVerifiedImage/saveVerifiedPair`
  - `DebugHandSample.imageW/H`, `FaceDetectionResult.meshFaceBox`
  - template colours (`Color.kt`, `colors.xml`)
- **Fixed:**
  - the lint error (`BoxWithConstraints` → `Box` at HandCameraPreview:206)
  - 3 always-true checks
  - 5 deprecated `quadraticBezierTo` → `quadraticTo`
  - Face log gap: a shot shown as passed and then rejected while saving now logs `outcome=rejected_after_preview reason="..."`.
- **Checks:**
  - unit tests 639/639; release compile and all APKs build
  - `lintDebug` 0 errors (was 1), 27 warnings (was 37)
  - Main-code compiler warnings: 0. The one left is in the debug source set: `versionCode` in `FaceOccCaptureEvidence`.
  - Encoding and line endings unchanged.
- **Replay of 301 palm stills vs this morning's 0.10.26.1 run:** 0 status changes, 0.00 px landmark shift. The check-time median was 637 → 707 ms, though nothing on the check path changed; most likely the phone was warmer this run, and not re-measured.
- Debug installed on the Tecno. Rollback: `rollback/before-cleanup-20261214/`. Evidence: `build/cleanup-20261214/`.
- Remaining: a quick look at the palm screen (`Box` change) and 1 face + 1 palm shot. Not committed.

## 2026-12-14 — Release check: MediaPipe 0.10.26.1 and the reject-reason log

- Tecno, Release arm64 (not debuggable). Evidence: `build/release-reason-log-20261214/` (clip_release.mp4 2:06, release_logcat.txt, sheet.jpg).
- **Palm:** 3/3 saved (face guard 0 faces). 1 backlit reject logged `reason="ภาพถ่ายจริง: หันฝ่ามือเข้าหาแสง ไฟอยู่ด้านหลังมือทำให้ฝ่ามือมืด"`, the same as on screen.
- **Face:** 4/4 saved. 1 tilted-head reject logged `reason="ตั้งศีรษะตรง ไม่เอียงซ้ายหรือขวา แล้วถ่ายใหม่"`.
- No crash and no FATAL in the log.
- **Known gap:** a face shot logged as `outcome=preview` and then rejected while saving would not get a reason line, because only the first result line is logged. It did not happen here, and the save error is still logged by `FaceCaptureFlow`.
- Remaining: commit (not yet).

## 2026-12-14 — MediaPipe tasks-vision 0.10.21 → 0.10.26.1 (16 KB pages)

- Approved by the user ("อนุมัติเปลี่ยน"). Spec: [TASK_2026-12-14_mediapipe_16kb.md](project/codex/TASK_2026-12-14_mediapipe_16kb.md).
  - Codex wrote the new device test `HandStillReplayDeviceTest` (androidTestDebug); Claude reviewed it.
  - Claude changed one line in `app/build.gradle.kts`.
- **16 KB:** every `.so` in the arm64-v8a and x86_64 release APKs is now 16 KB aligned, MediaPipe included. The armeabi-v7a APK still has MediaPipe. The x86 APK has no MediaPipe library; before, it was x86_64 that had none.
- **Replay on the Tecno** (301 kept stills: 121 rejected + 180 saved, the same photo-check path as the app). Evidence: `build/mediapipe-16kb-20261214/` (before.jsonl, after.jsonl, compare.txt).
  - **Status changed: 0 of 301.**
  - Landmark shift: median 0.00 px, max 0.14 px (rounding).
  - Hand counts unchanged, no exceptions.
  - Check time median 647 → 637 ms.
- **Other checks:**
  - Unit tests 639/639; full-ABI release build OK.
  - `HandNativeStartupDeviceTest` 2/2 pass. The first run failed once because Tecno Hiber froze the process mid-test; the rerun kept the app in the foreground.
- Release arm64 (0.10.26.1 + reason log) installed on the Tecno; logcat cleared.
- Rollback: `rollback/before-mediapipe-16kb-20261214/`.
- **Remaining:**
  - User shoots on Release.
  - Not tested on a real 16 KB device.
  - Not committed.

## 2026-12-14 — MediaPipe AARs checked for 16 KB

- Downloaded tasks-vision 0.10.26, 0.10.26.1 and 0.10.35, plus tasks-core 0.10.26.1, from Google Maven (`build/16kb-20261214/aar/`).
- 0.10.26.1 is 16 KB aligned and keeps arm64-v8a and armeabi-v7a. 0.10.26 has arm64 only. 0.10.35 ships no `.so` in the AAR.
- Proposed: switch to 0.10.26.1, then compare the hand replay tests before and after. Needs approval. Table in [CODE_AUDIT_2026-12-14.md](project/CODE_AUDIT_2026-12-14.md).

## 2026-12-14 — 16 KB check: only MediaPipe is 4 KB aligned

- ELF check of the Release APK (`build/16kb-20261214/elfalign.py`): 4/5 native libraries are 16 KB aligned. `libmediapipe_tasks_vision_jni.so` (tasks-vision 0.10.21) is 4 KB aligned in every ABI.
- Expected effect, per Android docs:
  - Android 16+ on a 16 KB device: compatibility mode and a warning dialog.
  - Android 15 on a 16 KB device: the library is likely to fail to load.
  - Play blocks such updates from 2027-02-01.
- No emulator test: no system image on this PC, and there is no x86_64 MediaPipe library. Details in [CODE_AUDIT_2026-12-14.md](project/CODE_AUDIT_2026-12-14.md).
- Proposed: move tasks-vision to 0.10.26 or later (its notes claim 16 KB support), check the AAR, then rerun the hand replay tests. Not done; needs the user's OK (downloads the library).

## 2026-12-14 — Whole-code audit (no code changed)

- Report: [CODE_AUDIT_2026-12-14.md](project/CODE_AUDIT_2026-12-14.md). Evidence: `build/audit-20261214/`.
- Ran a full recompile with warnings, Android lint (`lintDebug` fails on 1 lint error) and a dead-code scan.
- Real risk: the MediaPipe 0.10.21 native library is not 16 KB aligned, so it may not load on 16 KB-page phones. Not yet tested on a 16 KB emulator.
- No runtime effect:
  - 1 lint error (unused `BoxWithConstraints` scope);
  - about 5 dead classes, 4 dead functions and ~12 dead fields;
  - 3 always-true conditions, 5 deprecated calls, template colours.
- No compile errors and no unguarded `!!`. Unit tests 639/639.
- The Release reason-log change of today is still not phone-tested and not committed.
- Remaining: user to choose which fixes to make.

## 2026-12-14 — Release builds now log why a shot was rejected (face and palm)

- Approved by the user ("เริ่มศึกษาแล้วทำ"). Spec: [TASK_2026-12-14_release_reason_log.md](project/codex/TASK_2026-12-14_release_reason_log.md). Codex edited; Claude reviewed every line.
- Study: Release keeps no rejected photo (by design). It logged `FaceCount`/`HandCount event=result outcome=rejected` but not the reason, so the five Release face rejects of 12-09 could not be explained.
- Change: new pure `CaptureResultLog.line(...)`. On rejects, the `FaceCount` and `HandCount` result lines end with `reason="<on-screen message>"`. The text before it is unchanged. No image, coordinate or score is logged, and no file is written.
- Checks: unit tests 639/639 (+5), release compile, debug and release builds OK. Release installed on the Tecno over debug (same debug signing key; app data kept, not debuggable). Logcat cleared.
- Rollback: `rollback/before-release-reason-log-20261214/`. Codex log: `build/release-reason-log-20261214/`.
- Remaining: phone check on Release (`adb logcat -d -s FaceCount HandCount`).

## 2026-12-14 — C1 step 2 phone test: backlight hint shows on every strong-shadow reject

- Tecno, debug, front lens. Evidence: `build/palm-backlight-hint-20261214/` (clip_after.mp4, sheet.jpg, logcat.txt, stills/).
- Strong shadow, light behind the hand: 5/5 rejected with "ภาพถ่ายจริง: หันฝ่ามือเข้าหาแสง ไฟอยู่ด้านหลังมือทำให้ฝ่ามือมืด"; the help screen shows the spec A light advice. Clipped 3.6–6.4%, palm median 51–94. Statuses: PALM_TOO_DARK 2, IMAGE_UNCLEAR 3.
- One shadow shot had median 94, so the old limit of 90 would have missed it; 110 caught it.
- Other rejects keep their own message: POSE_UNCERTAIN 1, IMAGE_UNCLEAR 2, all `backlit=false` (clipped 0.0%). Lit shots: 2/2 saved (face guard 0 faces).
- Note: the POSE_UNCERTAIN shot had median 104 with no light in the frame; only the clipped check kept it out. One phone, one person so far.

## 2026-12-14 — C1 step 2: backlight hint shown on the palm photo

- Approved by the user. Spec: [TASK_2026-12-11_palm_backlight_hint.md](project/codex/TASK_2026-12-11_palm_backlight_hint.md), section "Step 2 as approved on 2026-12-14". Codex edited; Claude reviewed every line.
- `HandBacklightRules`: `MAX_PALM_MEDIAN` 90 → 110, `HINT`, `hintFor(status, reading)`. Only NOT_PALM, UNKNOWN_SIDE, PALM_TOO_DARK, QUALITY_UNCERTAIN and IMAGE_UNCLEAR get the hint. `HandCameraPreview` shows "ภาพถ่ายจริง: หันฝ่ามือเข้าหาแสง ไฟอยู่ด้านหลังมือทำให้ฝ่ามือมืด" when backlit; the log line is kept.
- Checks: unit tests 634/634, release compile, debug and release builds OK. Debug installed on the Tecno; logcat buffer set to 16 MB.
- Rollback: `rollback/before-palm-backlight-hint-20261214/`. Codex log: `build/palm-backlight-hint-20261214/`.
- Remaining: phone test (shadow shots show the hint; other rejects keep their messages; lit shots save).

## 2026-12-14 — C1 step 1 phone test: backlight log separates shadow shots

- Tecno, debug build with the `HandBacklight` log; user shot 13 palm photos (front lens). Evidence: `build/palm-backlight-log-20261214/` (clip.mp4, stills/, backlight_lines.txt, sheet.jpg).
- Strong shadow, light behind the hand: 4 rejected (PALM_TOO_DARK 2, QUALITY_UNCERTAIN 1, IMAGE_UNCLEAR 1), all `backlit=true` with clipped 4.3–5.4% and palm median 57–88. 1 more shadow shot was saved, so it has no log line and shows no message.
- Other rejects (1 blur/POSE_UNCERTAIN, 4 IMAGE_UNCLEAR with movement): all `backlit=false`, clipped 0.0%, palm median 130–193. Lit shots: 3 saved.
- 0 false hints, 0 missed shadow rejects. Palm median 88 is close to the 90 limit; step 2 proposes raising it to 110 (still below the lowest other reject at 130).
- Logcat ring buffer had already dropped these lines; they were read from each still's .log.txt instead.
- Remaining: step 2 (show the message) needs approval.

## 2026-12-12 · Daily summary for 12-11 written

- [DAILY_SUMMARY_2026-12-11.md](project/DAILY_SUMMARY_2026-12-11.md) (with clip paths) and [DAILY_REPORT_2026-12-11_send.md](project/DAILY_REPORT_2026-12-11_send.md) (ready to send to P'Off). The report includes one decision for P'Off: keep the ≥720 px palm crop, or narrow it to the hand.

## 2026-12-11 · Palm backlight C1 step 1 built (log only)

- **Change:** [TASK_2026-12-11_palm_backlight_hint.md](project/codex/TASK_2026-12-11_palm_backlight_hint.md) step 1.
  - New `HandBacklightRules`: clipped % on a 64×64 grid, and the palm median on a 16×16 grid inside the landmark palm box or the image centre.
  - On every rejected photo, log `HandBacklight status= clipped= palmMedian= region= backlit=` (all builds).
  - No message or decision changed. Written by Codex, reviewed by Claude.
  - Backup: `rollback/before-palm-backlight-log-20261211/`.
- **Verified:** unit tests 630/630 pass; release compile, debug and release builds OK. The phone was disconnected, so the debug build is not installed yet.
- **Still to check:** the phone run — 5 strong-shadow, 5 other rejections, 3 lit shots. Then set the thresholds for step 2.

## 2026-12-11 · Palm shadow: spec C1 written (backlight hint, 2 steps)

- **Spec:** [TASK_2026-12-11_palm_backlight_hint.md](project/codex/TASK_2026-12-11_palm_backlight_hint.md).
- **Step 1:** log only. On every rejected photo, log `HandBacklight`: the % of clipped pixels, the palm median (landmark palm box, or the image centre) and `backlit`.
- **Step 2:** only after step 1 data. If backlit and the status is `NOT_PALM`, `UNKNOWN_SIDE`, `PALM_TOO_DARK`, `QUALITY_UNCERTAIN` or `IMAGE_UNCLEAR`, show "หันฝ่ามือเข้าหาแสง ไฟอยู่ด้านหลังมือทำให้ฝ่ามือมืด". Pose statuses keep their own message.
- **Still to do:** user approval of step 1.

## 2026-12-11 · Palm shadow: study of the messages for a strong shadow (no code change)

- **Data:** 168 hand stills that the debug app kept (114 saved, 54 rejected; 11-30 to 12-11), pulled to `build/palm-shadow-study-20261211/stills/`. Metrics: `shadow_metrics.csv`, script `shadow.py`.
  - Per still: median brightness of the palm area in the guide centre, and the % of pixels ≥ 250 (a light source in the frame).
- **Result:**
  - The 4 strong-shadow rejects today (`NOT_PALM` 1, `UNKNOWN_SIDE` 2, `PALM_TOO_DARK` 1) all have a light in the frame (3.6–5.6%) **and** a dark centre (75–84).
  - None of the other 50 rejections has a light in the frame (0%). So a "light in frame + dark centre" hint would have changed only those 4 messages.
  - The 2 mild-shadow shots that saved (16:27) also have a light in the frame (4.4–4.7%), but a brighter centre (101–109).
  - The 12-09 shadow shots (finger-edge rejects) have **no** clipped light (0%), so this sign does not cover every shadow case. Spec A still covers those.
- **Limits:** only 4 positive cases, from one person, one room and one phone.
- **Options:**
  - **C1:** on a rejected photo, if ≥ 1% of pixels are ≥ 250 and the palm-centre median is < 90 → show "หันฝ่ามือเข้าหาแสง…" instead of the status text. Needs a small measurement on the photo, plus a log first.
  - **C2:** text only. Add "และหันเข้าหาแสง" to the `NOT_PALM` and `UNKNOWN_SIDE` messages, always.

## 2026-12-11 · Palm light message: second "after" clip — a strong shadow trips other rules first

- **Clip and log:** `build/palm-light-message-20261211/` (clip_after2.mp4, after2_logcat.txt, frames2/). Debug build, front camera, ceiling light directly behind the hand.
- **Photo results in shadow (5 shots):**

| Status | Count | Shown | Light mentioned? |
|---|---|---|---|
| `NOT_PALM` | 1 | "กรุณาหันฝ่ามือเข้าหากล้อง" (the palm *was* facing the camera) | No |
| `PALM_TOO_DARK` | 1 | Palm mean 59; the message itself is correct | Yes |
| `UNKNOWN_SIDE` | 2 | "ยังแยกข้างมือไม่ได้ กรุณาหันฝ่ามือให้ชัดเจน" | No |
| `IMAGE_UNCLEAR` | 1 | — | — |

  After that, the palm was turned to the light and the shot saved (4/4 fingers).
- **Takeaway:** the finger-edge message (spec A) covers only mild shadow: 1–2 of 4 fingers on 12-09, and 3 of 4 (pass) on the first clip today. A stronger shadow is rejected earlier, by the side and back-of-hand checks. Their messages do not mention light, and `NOT_PALM` is misleading here.
  - Spec A is verified by unit tests only; it has not yet appeared on the phone.
- **Still to do:** decide whether to extend the light hint to `NOT_PALM` / `UNKNOWN_SIDE` (a new study is needed: those paths do not measure palm light today).

## 2026-12-11 · Palm light message: first "after" clip did not trigger the message

- **Clip and log:** `build/palm-light-message-20261211/` (clip_after.mp4, after_logcat.txt, frames/grid.jpg). Debug build, front camera, back of the hand toward the ceiling light.
- **Result:** both shadowed shots **passed** with 3 of 4 clear fingers (the minimum is 3). Palm mean 97–101. So the rejection, and with it the new message, did not occur.
  - On 12-09 the same setup gave 1–2 of 4. Today's shadow was weaker.
- **The message itself is unit-tested only so far** (626/626).
- **Still to check:** a stronger shadow (hand closer under the light, with the light directly behind the hand) to show the message on the phone, then Release.

## 2026-12-11 · Palm shadow message: spec A built (text only)

- **Change:** [TASK_2026-12-11_palm_light_message.md](project/codex/TASK_2026-12-11_palm_light_message.md).
  - The finger-edge rejection now reads "หันฝ่ามือเข้าหาแสง ให้เห็นขอบนิ้วชัด แล้วค้างนิ่ง (วัดขอบนิ้วชัดได้ X จาก 4 นิ้ว ต้องได้อย่างน้อย 3)".
  - New help branch "เข้าหาแสง", placed before the tilt branch.
  - Codex wrote it as minimal edits (no re-encoding this time); Claude reviewed every line.
  - Backup: `rollback/before-palm-light-message-20261211/`.
- **Verified:** unit tests 626/626 pass; release compile, debug and release builds OK. The debug build is installed on the Tecno.
- **Still to check:** the "after" clip (palm in shadow, then toward the light), then Release. No "before" clip was recorded; the 12-09 log stands in as the "before" evidence.

## 2026-12-11 · Palm shadow message: spec A written (text only)

- **Spec:** [TASK_2026-12-11_palm_light_message.md](project/codex/TASK_2026-12-11_palm_light_message.md).
  - The finger-edge rejection now reads "หันฝ่ามือเข้าหาแสง ให้เห็นขอบนิ้วชัด แล้วค้างนิ่ง (วัดขอบนิ้วชัดได้ X จาก 4 นิ้ว…)".
  - A new help branch is placed before the tilt branch.
  - Pass and fail decisions are unchanged.
- **Still to do:** user approval, then a "before" clip (palm in shadow / toward the light).

## 2026-12-11 · Palm shadow message: study (no code change)

- **Data:** 12-09 log (`build/face-photo-fps-real-20261209/debug_logcat.txt`), 19 palm photos.
- **Finding 1:** a shadowed palm is not dark in the photo. Auto-exposure brightens it: palm mean 121–139 when rejected, against the dark limit of 65. So `PALM_TOO_DARK` cannot catch it, and palm brightness alone cannot tell shadow from another cause (shots at a mean of about 100 both passed and failed).
- **Finding 2:** the rejection is `QUALITY_UNCERTAIN` (1–2 of 4 fingers with clear edges). The headline says "ลองใช้พื้นหลังสีต่างจากมือและค้างนิ่ง", which does not mention light. The help text does say "เพิ่มแสงด้านหน้า", but last.
- **Options:**
  - **A:** reorder the headline and help text so light comes first. Always shown, no detection.
  - **B:** measure the background brightness next to the palm and show "หันฝ่ามือเข้าหาแสง" only when the background is much brighter. Log first, then gate.
- **Still to do:** the user picks an option, then a "before" clip.

## 2026-12-11 · Palm face reject (spec B): Release check passes

- **Clip and log:** `build/palm-face-reject-release-20261211/` (clip.mp4, logcat.txt, frames/grid.jpg). Release APK installed 15:21, not debuggable, Tecno front camera.
- **Hand in front of the face:** the first try was rejected by the existing tilt rule (hand not upright). The next try was rejected by the face check (`faces=1`, 353 ms) with "ยกมือไปไว้ข้างใบหน้า…", the help text and nothing saved.
- **Hand beside the face:** saved (`faces=0`, 169 ms). The saved file is right_4a6115ea…, 720×822.
- **Still to do:** commit (with OK); another person.

## 2026-12-11 · Palm face reject (spec B): phone test passes

- **Clip and log:** `build/palm-face-reject-20261211/` (clip_after.mp4, after_logcat.txt, frames/grid.jpg). Debug build, Tecno, front camera.
- **Hand in front of the face:** 2/2 rejected (`faces=1`). The card shows "ยกมือไปไว้ข้างใบหน้า อย่าให้เห็นหน้าด้านหลังมือ" with the help text and "ไม่ได้บันทึก…".
- **Hand beside the face:** 3/3 saved (`faces=0`).
- **After switching lenses (back→front, twice):** 2/2 saved (15:11:52, 15:12:05). The guard reopens as intended, so the review fix works.
- **Check time in the real path:** 562 ms on the first shot after opening the screen, then 224–397 ms (spec estimate ~150 ms; the real path is slower).
- **Not checked yet:** Release build; another person; the 3 s total budget with this extra 0.2–0.6 s.

## 2026-12-11 · Palm: spec B built — reject the shot when the saved palm file shows a face (approved)

- **Change:** [TASK_2026-12-11_palm_face_reject.md](project/codex/TASK_2026-12-11_palm_face_reject.md).
  - New `HandFaceInPhotoGuard` (ML Kit ACCURATE) runs on the encoded palm JPEG inside `validateEncodedPair`.
  - Any face → `FACE_IN_PHOTO` "ยกมือไปไว้ข้างใบหน้า อย่าให้เห็นหน้าด้านหลังมือ", with help text. A detector error or time-out → "ตรวจภาพไม่สำเร็จ กรุณาถ่ายใหม่".
  - Written by Codex. Claude fixed 2 things in review:
    - (1) `close()` blocked a later `prepare()`, so after a lens or settings change every shot would fail. `prepare()` now reopens the guard.
    - (2) Codex had rewritten the whole of `HandCaptureHelp.kt` (BOM, line endings, \u escapes). Restored from backup with only the 2-line branch added.
  - Backup: `rollback/before-palm-face-reject-20261211/`.
- **Verified:**
  - Unit tests 624/624 pass; release compile, debug, release and androidTest builds OK.
  - Device test `HandFaceInPhotoGuardDeviceTest` on the Tecno: of 242 saved palm files, it rejected **exactly the 4 known face files**. Average 160 ms per file (first call 1.6 s, including model warm-up). Log: `build/palm-face-reject-20261211/device_test_log.txt`.
  - The debug build is installed.
- **Still to check:** a live shot with a face behind the hand, then 3 shots with the hand beside the face (time in the real path), then Release. No "before" clip was recorded; the saved files in `build/face-in-hand-20261211/palms_face.jpg` stand in as the "before" evidence.

## 2026-12-11 · Face in palm photos: spec B written (reject on any face, outcome message)

- **Spec:** [TASK_2026-12-11_palm_face_reject.md](project/codex/TASK_2026-12-11_palm_face_reject.md).
  - After the saved JPEGs pass, run ML Kit ACCURATE on the encoded palm file. Any face (no size threshold) → `FACE_IN_PHOTO` "ยกมือไปไว้ข้างใบหน้า อย่าให้เห็นหน้าด้านหลังมือ".
  - A detector error or time-out rejects the shot (fail closed).
  - A device test asserts that exactly the 4 known face files are rejected.
  - Stated limits: not a 100% guarantee (ear or hair can pass), one person only, and the ≥720 crop rule belongs to P'Off.
- **Still to do:** user approval, then a "before" clip.

## 2026-12-11 · Face in palm photos: ML Kit replay — the photo-check detector finds all 4 real faces, 0 false alarms on palm crops

- **Test:** new androidTest `HandFaceInCropReplayDeviceTest` (Codex wrote it; Claude added the foreground `am start` for Hiber). Run on the Tecno over 242 hand and 242 palm crops. Output: `build/face-in-hand-20261211/mlkit_results.csv`.
- **ACCURATE:** clear faces 4/4 in both hand and palm crops. False alarms: 1/229 hand crops (box 6%), 0/229 palm crops. Ear or hair only: 0/9.
- **FAST:** clear faces 3/4 (hand) and 2/4 (palm), so it is not suitable.
- **Proposed rule:** ACCURATE on the palm crop, with a face box ≥ 10% of the crop → reject and guide. Details in [HAND_FACE_IN_FRAME_STUDY_2026-12-11.md](hand/HAND_FACE_IN_FRAME_STUDY_2026-12-11.md).
- **No app code changed.** Only the test file was added.

## 2026-12-11 · Face in palm photos: measured on 242 saved hand crops

- **Data:** `build/face-in-hand-20261211/`, all saved crops pulled from the debug build and checked by eye.
  - Clear face: 4/242. All 4 are front-camera shots from 12-11, which is 4/26 of today's shots.
  - Part of the head (ear, hair, cheek): 9/242.
  - **The 4 clear cases also show the face in the 720×720 palm crop**, between the fingers.
- **Effect:** masking is harder than planned. Rejecting the photo with a guide message is simpler.
- **Next:** replay the in-app ML Kit face detector on the 242 crops to measure hits and misses. Doc updated: [HAND_FACE_IN_FRAME_STUDY_2026-12-11.md](hand/HAND_FACE_IN_FRAME_STUDY_2026-12-11.md).
- **No code changed.**

## 2026-12-11 · Release check of 9ad5026, and the face-in-palm-photo study

- **Release check (Tecno, `build/release-check-20261211/`: `clip.mp4` 2:36, `logcat.txt`, `grid.jpg`):**
  - Face: 1 shot passed ("บันทึกภาพใบหน้าแล้ว"). The user shot 1, not 3.
  - Palm: 4/4 passed (13:40:22, :33, :44, 13:41:13).
  - The turned hand showed "หมุนมือให้ปลายนิ้วชี้ขึ้นด้านบน" and was not shot.
  - The cupped hand showed "แบมือให้ตรง ไม่งุ้มมือ…" and was not shot.
- **Study:** [HAND_FACE_IN_FRAME_STUDY_2026-12-11.md](hand/HAND_FACE_IN_FRAME_STUDY_2026-12-11.md).
  - A face in the live view is fine.
  - The face should not be in the saved files (PDPA §22 minimisation, §26 biometric).
  - Recommended: mask the face in the saved hand crop. First measure how often it happens.
- **No code changed.**

## 2026-12-11 · Palm: retest after moving the roll check — turned hands now get the turn message

- **Evidence:** `build/palm-roll-order-20261211/` (`clip_after.mp4` 1:26, `logcat.txt`).
- **Normal palm:** 4/4 shots passed. Live |roll| was 1–15°.
- **~60° turn:** 13:04:21–13:04:39, |roll| 45–67°. The status was `HAND_ROTATED` in every frame except one size frame at entry. The message stayed "หมุนมือให้ปลายนิ้วชี้ขึ้นด้านบน" (one brief finger-message flicker at 13:04:21). No photo was taken. On the first gate build, this window was `HAND_TOO_SMALL` 55/55.
- **Fingers down:** 13:04:41–13:04:50, |roll| 134–171°. `HAND_ROTATED` throughout, same message, no photo.
- **Still to do:** commit the fps cap, the cup message and the roll gate (needs OK). Release check not run.

## 2026-12-11 · Palm: roll check moved before the size check (approved)

- **Change:** spec step 2b. In `HandCaptureRules.assessInternal` the roll block now runs before the size block, so a turned hand that also looks small gets "หมุนมือให้ปลายนิ้วชี้ขึ้นด้านบน" first. Gates and limits are unchanged. Added a new test: a small 90° hand gives HAND_ROTATED, and a small upright hand gives HAND_TOO_SMALL. Written by Codex, reviewed by Claude. Backup: `rollback/before-palm-roll-order-20261211/`.
- **Verified:** unit tests 622/622 pass; release compile, debug and release builds OK. Installed on the Tecno.
- **Still to check:** phone retest — a ~60° turned hand shows the turn message, and normal shots still pass 3/3.

## 2026-12-11 · Palm: roll gate phone test — blocks turned hands, but "too small" often hides the turn message

- **Evidence:** `build/palm-roll-gate-20261211/` (`clip_after.mp4` 2:40, `after_logcat.txt`, `strip.jpg`). Before clip: `build/palm-roll-20261211/clip.mp4`.
- **Normal palm:** 4/4 shots passed. Photo |roll| was 4–14°.
- **Turned hands:** no photo was taken in any turned window (12:37:35–54 at 70–166°, 12:38:35–50 at ~60–65°, 12:39:00–06 at ~160°). Before the fix, a ~65° hand passed.
- **Problem:** the live message often showed something other than "หมุนมือให้ปลายนิ้วชี้ขึ้นด้านบน".
  - The size check runs before the roll check. A turned hand measured a span of 0.43 (normal 0.61, minimum 0.50), so the status was `HAND_TOO_SMALL` (71/102 frames in the first window and 55/55 in the 60° window).
  - The screen then showed "มือเล็กเกินไป…", the tilt or cup message, or the finger message.
  - The rotated message showed only when the hand was big enough (44 frames).
- **Proposed fix (needs approval):** move the roll check above the size check in `HandCaptureRules.assessInternal`, so a turned hand always gets the turn message first. Fixing the turn also restores the span.
- **No code changed after the test.**

## 2026-12-11 · Palm: roll step 2 built — block and guide when fingers point >45° from up (approved)

- **Change:** [TASK_2026-12-11_palm_fingers_up.md](project/codex/TASK_2026-12-11_palm_fingers_up.md) step 2 plus amendments, written by Codex and reviewed line by line by Claude.
  - New status `HAND_ROTATED` "หมุนมือให้ปลายนิ้วชี้ขึ้นด้านบน", checked after the size check and before the side check. It applies to the live, pre-shutter and photo checks.
  - The live message ranks it first.
  - The photo failure text shows the measured roll, with specific help text.
  - Claude removed one invalid unused import (`org.junit.AssertNotEquals`) from Codex's test.
  - Backup: `rollback/before-palm-roll-gate-20261211/`.
- **Verified:** unit tests 621/621 pass, including the new `HandCaptureRulesRollTest` (0/30/45 pass, 50/90/180 rotated, rotated ranks above unknown side). Release compile, debug and release builds OK. The debug build is installed on the Tecno.
- **Still to check:** phone test — normal 3/3, ~60°, sideways and fingers down all blocked with the new message — plus the "after" clip.

## 2026-12-11 · Palm: roll step 1 data — normal hands stay within ±15°, so keep the 45° limit

- **Evidence:** `build/palm-roll-20261211/` (`logcat.txt`, `clip.mp4` 3:36).
- **Normal straight palm:** 6 shots, all passed. Live |roll| was 2–15° (one 28° frame while the hand entered). The photo check read 5–13°.
  - The photo roll has the opposite sign to live because live is mirrored, but |roll| agrees within about 3°. The rule uses abs, so this is safe.
- **Turned hands:**
  - ±30°: passed (photo 27–31°).
  - About 65°: **passed** (11:36:54, photo 64–67°).
  - Sideways (98°) and about 130–150°: photo rejected as `UNKNOWN_SIDE` ("ยังแยกข้างมือไม่ได้"), which is the wrong reason.
  - Fingers down (about 150°): rejected as `POSE_UNCERTAIN`.
  - 12-11 10:13 down-left: passed.
- **Decision per spec:** normal max is 15° (≤25°), so step 2 keeps `MAX_ROLL_DEGREES = 45`.
- **Still to do:** step 2 approval. This clip serves as the "before" clip.

## 2026-12-11 · Palm: roll step 1 built — debug `HandRoll` log (approved)

- **Change:** new `HandRollRules.kt` (wrist→middle-base angle from screen-up). `HandFrameAnalyzer.kt` logs `HandRoll mode=live|verify roll= pose=` in debug builds only. New `HandRollRulesTest`. Written by Codex and reviewed by Claude. No behaviour change. Backup: `rollback/before-palm-roll-log-20261211/`.
- **Verified:** unit tests 617/617 pass; release compile, debug and release builds OK. Installed on the Tecno.
- **Still to check:** phone data — 5 normal shots, ±30°, sideways, fingers down — to set the step 2 limit.

## 2026-12-11 · Palm: spec A written — fingers must point up (2 steps)

- **Spec:** [TASK_2026-12-11_palm_fingers_up.md](project/codex/TASK_2026-12-11_palm_fingers_up.md).
  - **Step 1:** add `HandRollRules` (wrist→middle-base angle from screen-up) with a debug-only `HandRoll` log, then measure normal shots.
  - **Step 2:** add the `HAND_ROTATED` gate at |roll| > 45° (or the measured normal max + 15°) with the message "หมุนมือให้ปลายนิ้วชี้ขึ้นด้านบน".
- **Still to do:** approval of step 1. Record the "before" clip of a fingers-down hand passing.

## 2026-12-11 · Palm: upside-down hand study — no direction rule exists (study only)

- **Code:** nothing checks which way the fingers point.
  - `HandCropGeometry` is written to work under any rotation ("works for either hand, mirror and rotation").
  - Placement uses landmarks only, and pose and tilt do not depend on rotation.
  - The saved palm crop is not turned upright, so the 12-11 10:13:01 photo was saved with the fingers pointing down.
- **Docs:** no requirement on hand direction was found (grep in `docs/`).
- **Data gap:** landmarks are not logged, so the normal roll range of straight shots is unknown.
- **Options:**
  - (A) Block and guide when the fingers point more than ±45° away from up (wrist→middle-base vector vs screen up). Message: "หมุนมือให้ปลายนิ้วชี้ขึ้นด้านบน". Log the roll on debug builds first to confirm normal hands sit well inside.
  - (B) Accept any direction and rotate the saved palm upright.
  - (C) Leave as is.
- **No code changed.**

## 2026-12-11 · Palm: tilt study for the "tilted hand passed" shot — it was in-plane rotation, not palm tilt

- **Evidence:** `build/palm-cup-message-20261210/frames/tilt_pair.jpg` (clip 0:44 live, 0:53 saved palm) and `after_logcat.txt`.
- **What happened:** the palm still faced the camera, with the fingers pointing down-left (in-plane turn). The live tilt read 7–12° at the shutter (10:12:58–59) and 11–29° before it. The saved palm photo is upside-down but sharp, so the tilt gate did what it is meant to do.
- **Known limit (unchanged):** this study does not show any new under-reading. From the 11-30 gravity rig (`build/tilt-study-20261130`), real 30–35° is caught about half the time, 35–40° about 3/4, and 40–50° about 90%. 12-08 also saw ~40° read as 29–36°. A better estimator still needs 3–5 people's data (decision 11-30).
- **New question:** a palm with the fingers pointing down passes. No rule covers hand direction yet.
- **No code changed.**

## 2026-12-11 · Palm: phone test of the "cupped or tilted" message — works for a cupped hand

- **Evidence:** `build/palm-cup-message-20261210/` (`clip_after.mp4`, `after_logcat.txt`, `frames/strip.jpg`). Before clip: `build/palm-cupped-20261210/clip_before.mp4`.
- **Cupped hand:** about 10:12:20–10:12:35, clip about 0:24. The new message "แบมือให้ตรง ไม่งุ้มมือ…" shows every time tilt-first fires (pose UNKNOWN, tilt 32–37°). No shot was taken. Before the fix the app showed "หมุนขอบฝ่ามือ…".
- **Open hand tilted:** clip about 0:32–0:48. Live tilt measured 11–29°, under 30°, so no direction message appeared. The tilted hand was then shot and passed at 10:13:01. The "open + tilted" branch was not exercised. The gate did not change, so this is not a regression of this change, but the tilt reading may be lower than the real angle. Not verified: the true angle was not measured.
- **Flat hand:** 3/3 more shots passed (10:13:23, :33, :43).
- **Still to check:** whether ~40° real tilt can pass (needs a measured angle). Commit is waiting for OK.

## 2026-12-10 · Palm: spec A built — "cupped or tilted" message (approved)

- **Change:** [TASK_2026-12-10_palm_cup_message.md](project/codex/TASK_2026-12-10_palm_cup_message.md), written by Codex and reviewed line by line by Claude.
  - New `HandTiltMessage` in `HandTiltGuidance.kt`.
  - 3 `tiltFirst` spots in `HandCameraPreview.kt` changed.
  - Debug log now prints `pose=` and `cupOrTilt=`.
  - Gates are unchanged.
  - Backup: `rollback/before-palm-cup-message-20261210/`.
- **Verified:** unit tests 611/611 pass; compileRelease, assembleDebug and assembleRelease OK. The debug build is installed on the Tecno.
- **Still to check:** phone test — cupped hand, open hand tilted ~40°, and flat hand 3/3 — plus the "after" clip.

## 2026-12-10 · Palm: spec A written — one "cupped or tilted" message

- **Spec:** [TASK_2026-12-10_palm_cup_message.md](project/codex/TASK_2026-12-10_palm_cup_message.md).
  - When tilt-first fires and the pose is not OPEN, show "แบมือให้ตรง ไม่งุ้มมือ กางนิ้วทั้งห้า แล้วหันฝ่ามือตรงเข้ากล้อง".
  - An open hand keeps the direction hint.
  - Message only; the gates do not change.
- **Still to do:** user approval, then Codex, review, build, and the phone test with an "after" clip.

## 2026-12-10 · Palm: why a cupped hand gets "หมุนขอบฝ่ามือ" — study only

- **Cause (from `build/palm-cupped-20261210/logcat.txt` plus code):**
  - When the hand is cupped, the palm tilt (`HandFacingRules.measure`, a plane through the wrist and 4 finger bases in MediaPipe world points) averages 30–43°. With a flat hand it averages 12–15°. The image-only measures stay low: `ratioTilt` 12–25°, `imageZTilt` 6–14°.
  - The curved palm bends the plane, so the gate reads it as tilt.
  - After 3 frames over 30°, `HandTiltGuidance` makes `HandCameraPreview.kt:1170–1184` show the direction message from `HandPalmDirectionRules` (mostly THUMB_EDGE_TOWARD) in place of the finger message.
  - The pose was `UNKNOWN`, `fingersSeparated=false` (fingers held together). The joint angles (PIP/DIP min 140–150) do not separate cupped from flat.
- **Options:**
  - (A) Wording only: when tilt-first fires but the pose is not OPEN, show one message that covers both causes.
  - (B) Add a cup measure (how far the palm middle sits behind the index/little bases). This needs a debug log and test shots first, since landmarks are not logged now.
- **No code changed.**

## 2026-12-10 · Palm: cupped-hand test (P'Off asked) — cupped hand never shoots

- **Test (Tecno, current app, 84 s screen clip `build/palm-cupped-20261210/clip_before.mp4`, `logcat.txt`, frames in `frames/strip.jpg`):**
  - Flat open hand: 2/2 shot and passed (11:41:39, 11:41:50).
  - Cupped hand, about 11:41:57–11:42:51: 0 shots. Live pose stayed `UNKNOWN`. Estimated tilt read 31–47° (cupping looks like tilt). There was a brief "ตรวจพบการแบมือแล้ว" message at 11:42:06, but no shutter followed.
- **Problem found:** The app blocks a cupped hand correctly, but the message does not say "don't cup". It alternates between "กางนิ้วทั้งห้า…" and "หมุนขอบฝ่ามือด้านนิ้วโป้งเข้าหากล้อง…". That second message is misleading.
- **Still to check:** Mild vs strong cupping is not separated in the log. No code was changed.

## 2026-12-09 · Face: distance study started, plus the daily summary

- **Data:** 135 face photos from today with face width, sharpness and exposure (`build/face-distance-20261209/width_score.csv`, `collect.py`). At 1/25 s:
  - face 330–380 px (~30% of the photo width): 1/15 pass, median 78
  - 380–420 px: 4/16 pass
  - 420–470 px: 21/27 pass, median 97
  - In this light, distance decides the result.
- **Summary and next-day plan:** [DAILY_SUMMARY_2026-12-09.md](project/DAILY_SUMMARY_2026-12-09.md).
- **Still to check:** The oval and placement size rules (not read yet). The fps cap is not committed yet.

## 2026-12-09 · Face: fixed-distance A/B for the fps cap — cap raises sharpness ~+14, but at arm's length nothing reaches 90

- **Tested** (Tecno debug, ceiling light, white wall, arm's length; face width 349–373 px in every shot; `build/face-photo-fps-real-20261209/cmp_off_logcat.txt`, `cmp_on_logcat.txt`, `shots.py`):

  | Set | Exposure | Sharp 192 | Saved |
  |---|---|---|---|
  | Lock off (default) | 1/20 s ×13 | **60–68** | 0 of 13 |
  | Lock off (default) | 1/25 s ×4 | 74–90 | 1 of 4 |
  | **Lock on [24,24]** | 1/25 s ×11, ISO 1714 | **75–82** | 0/11 |

  - Total saves: 1/17 with the lock off, 0/11 with it on.
  - No light rejects in either set; face mean 123–138.
- **Reading:** At the same distance, the cap clearly raises the score: 1/20 s scored 60–68, 1/25 s scored 75–82. So it is a real gain, and it is kept. But at arm's length no photo reaches 90. Earlier sets with a bigger face in the frame (433–467 px) scored 86–106. In this light, face size in the photo now decides pass or fail.
- **Still to check:**
  - Study how face size and distance affect the score, and the oval/placement guidance.
  - Commit the cap.
  - The debug switch file is removed.

## 2026-12-09 · Face: real fps cap [24,24] built — applies correctly, but the save gain from test A did not repeat

- **Changed** (user approved; [TASK](project/codex/TASK_2026-12-09_face_photo_fps_real.md); backup `rollback/before-face-photo-fps-real-20261209/`): `Camera2Rules.facePhotoFpsRange` picks a listed range with a 24–25 lower bound, and the face photo uses it in all builds. Codex's first run left the camera wiring unfinished; a second run finished it, and I reviewed every line. 609/609 unit tests pass; debug and Release build.
- **Tested** (Tecno debug, ceiling light; `build/face-photo-fps-real-20261209/debug_logcat.txt`):
  - **White wall:** `applied range=24,24 source=rule` on 14/14, all at 1/25 s, ISO 1418–1714. **Saved only 2/14**; 12 were "not sharp" (82–89). Test A gave 9/13 with the same exposure.
  - The face was smaller this time (width 386–429 px vs 433–467 px), so the user was farther away. The scores sit close to the 90 line, so distance and steadiness swing the result. The cap by itself is not a proven gain.
  - **Front-lit:** 7/8 saved.
  - **Palm** (hand screen, unchanged by this change): with the light behind the back of the hand, the shadowed palm was rejected at count 2: "วัดขอบนิ้วชัดได้ 1 จาก 4 นิ้ว". With light on the palm it saved. Overall 7 saved, 15 rejected.
- **Still to check:** The Release check was not run. Decide whether to keep the cap or test more at a fixed distance. A clearer palm message when the light is behind the hand is a candidate.

## 2026-12-09 · Face: spec for the real fps cap on the face photo (waiting for approval)

- **Spec:** [TASK_2026-12-09_face_photo_fps_real.md](project/codex/TASK_2026-12-09_face_photo_fps_real.md). The face photo uses a listed AE fps range whose lower bound is 24–25 (Tecno: [24,24]); otherwise the default. A debug file can still override it (`default` = off). The available ranges are logged in all builds. The hand screen is unchanged.
- **Still to check:** The user approves. Then test on the white wall, front-lit, palm, and Release.

## 2026-12-09 · Face: test A results — fps [24,24] for the photo: 9/13 saved vs 2/13 (normal ceiling light)

- **Changed** (user approved; [TASK](project/codex/TASK_2026-12-09_face_photo_fps_test.md); backup `rollback/before-face-photo-fps-20261209/`; Codex wrote it and I reviewed every line): `Camera2Rules.photoFpsRange` plus a debug-only `files/face_photo_fps.txt` switch for the face photo's AE fps range. 608/608 unit tests pass; debug and Release build.
- **Correction:** The user says the afternoon "dim room" shots were taken under the normal ceiling light. The blur happens in ordinary indoor light. I corrected the study.
- **Tested** (Tecno, same ceiling light, white wall; `build/face-photo-fps-20261209/`; details in [the study](face/FACE_LOW_LIGHT_STUDY_2026-12-09.md)):
  - Default: 2/13 saved, mostly 1/20 s.
  - **[24,24]: 9/13 saved.** 1/25 s, ISO ~1700, sharp 86–106, no light rejects.
  - [30,30]: 3/16 saved. ISO fell to 928, so 13 were TOO_DARK.
  - (25,30) is not offered by this camera. The switch file is removed.
- **Still to check:** The user approves a real version that picks a range around 24–25 fps when the camera lists one, otherwise the default. Other phones are not yet tested. The misleading BACKLIT message in a very dark room is noted.

## 2026-12-09 · Face: spec for test build A (debug fps range for the face photo)

- **Spec:** [TASK_2026-12-09_face_photo_fps_test.md](project/codex/TASK_2026-12-09_face_photo_fps_test.md). Debug only: `files/face_photo_fps.txt` (`min,max`) sets the AE target fps range for the face photo, but only if the camera lists that range. It logs the camera's available ranges. The test plan compares the current setting, `25,30` and `30,30` in the same dim room, 7 shots each.
- **Still to check:** The user approves.

## 2026-12-09 · Face: dim-room study — photo blur comes from 1/20 s exposure, not the threshold

- **Study:** [FACE_LOW_LIGHT_STUDY_2026-12-09.md](face/FACE_LOW_LIGHT_STUDY_2026-12-09.md). Data: `build/face-dim-20261209/`. Across 38 of today's face photos, those taken at 1/25 s passed 6/6 (score 90–120). Those taken at 1/20 s passed 2/32 (score 63–93), and the ISO ranges overlap. Eye crops confirm the 1/20 s photos are really soft. The face screen uses the default fps range [12, 30]; the hand screen uses a fixed [30, 30] and saved 3/3 in the same room.
- **Recommendation:** Option A, a test build that caps the face photo exposure with fps [25, 30] or [30, 30], compared against the current setting in the same room.
- **Still to check:** The user chooses an option. No code changed.

## 2026-12-09 · Camera2: stale photo timers fixed — tested on Tecno

- **Changed** (user approved; [TASK](project/codex/TASK_2026-12-09_face_stale_photo_timer.md); backup `rollback/before-face-stale-timer-20261209/`; Codex wrote it and I reviewed every line):
  - Each photo gets an id, and the 1 s precapture and 5 s JPEG timers act only for their own photo.
  - Both timers are removed in `finishPhoto`. I added the null guard so `removeCallbacks(null)` cannot clear other handler messages.
  - `focusAutoCancel` is now removed on the right handler.
- **Verified:**
  - 607/607 unit tests pass (+4). Debug and Release build.
  - **Tecno debug, quick white-wall shots:** 17 shots, 15 of them started inside the old 5 s window. 0 `photo_jpeg_timeout`, 0 "ถ่ายภาพไม่สำเร็จ"; before the fix it was 2/10. All 17 were rejected as "not sharp" (score 71–87, ISO ~1550; the room was dimmer).
  - **Front-lit faces:** 7/7 saved, no boost.
  - **Palm:** 3/3 saved (1.97–2.12 s).
  - Logs: `build/face-stale-timer-20261209/`.
- **Limit:** The gaps between shots were 3.6–4.2 s. The original failures happened at about 4.8 s, so the exact collision moment was not reproduced. The unit tests cover that logic.
- **Still to check:** Commit (192 sharpness + exposure boost + this fix).

## 2026-12-09 · Camera2: spec to fix the stale photo timers (waiting for approval)

- **Spec:** [TASK_2026-12-09_face_stale_photo_timer.md](project/codex/TASK_2026-12-09_face_stale_photo_timer.md). Each photo gets an id. The 1 s precapture timer and the 5 s JPEG timer act only for the photo that started them, and both are removed in `finishPhoto`. Also fixes the `focusAutoCancel` removal, which used the wrong handler. The timeouts, log texts and capture logic stay the same.
- **Still to check:** The user approves. Then Codex, review, build, and phone tests: 10 quick white-wall shots, 5 front-lit shots and 3 palm shots.

## 2026-12-09 · Face: found why some shots fail at count "2" (stale 5 s JPEG timer) — not fixed yet

- **Found** (from `build/face-ae-boost-20261209/wall_logcat.txt`): 2 of the 10 white-wall shots ended with `photo_jpeg_timeout` only about 0.8 s after the shutter. Each timeout fired exactly 5.0 s after the **previous** photo's `photo_metering_done` (41.581→46.583, 50.863→55.867). In `Camera2FaceCamera.captureStill`, the 5 s `postDelayed` timeout is never cancelled when a photo finishes. When the next photo is in WAIT_JPEG at that moment, the old timer kills it ("ถ่ายภาพไม่สำเร็จ"). This bug was there before; the 1 s precapture timer has the same pattern. It probably explains the open 10:42:29 capture-failed event too.
- **Still to check:** The user approves a fix. Then the fix, plus quick repeated shots on the phone.

## 2026-12-09 · Face: real +0.5 EV boost when the live face is darker than the background — built and tested on Tecno

- **Changed** (user approved; [TASK](project/codex/TASK_2026-12-09_face_ae_boost_real.md); backup `rollback/before-face-ae-boost-real-20261209/`; Codex wrote it and I reviewed every line):
  - New `FaceExposureBoost`: +0.5 EV when the live bg/face ratio is ≥ 1.35 and the face mean is ≤ 125.
  - `CameraPreview` passes the boost to `Camera2FaceCamera.takePhoto`.
  - The debug file still overrides the value.
  - No pass/fail rule changed.
- **Verified:**
  - 603/603 unit tests pass (+3). Debug and Release both build.
  - **Debug, white wall** (`build/face-ae-boost-20261209/`): boosted 10/10 (ratio 1.48–1.59). 4 saved, 4 "not sharp" (73–90), and 2 more rejected at count 2. There were no BACKLIT rejects; before the change all 5/5 were BACKLIT. The saved photos scored 90.3–113 on sharpness, mostly just over the line.
  - **Debug, front-lit:** no boost 6/6 (ratio 0.81–1.10). All 6 saved.
  - **Release, white wall:** boosted 6/6 by the rule, with no file. 1 saved, 5 rejected. Release does not log the reason, so it is unknown; most likely sharpness, as in the debug set.
- **Still to check:**
  - Reasons for the Release rejects (repeat in debug if needed).
  - A brighter room.
  - Other phones.
  - The 2 rejects at count 2.
  - Debug is reinstalled on the Tecno.

## 2026-12-09 · Face: spec for the real +0.5 EV boost (waiting for approval)

- **Spec:** [TASK_2026-12-09_face_ae_boost_real.md](project/codex/TASK_2026-12-09_face_ae_boost_real.md). The face photo gets +0.5 EV when the last live frame shows the face darker than the background (bg/face ≥ 1.35 and face mean ≤ 125). It never rejects a photo, and all checks stay the same. The debug file can still override the value.
- **Why this trigger:** Across all 19 test shots, the live check was READY at the shutter (face 98–116, background 148–174, ratio 1.39–1.65). Only the photo failed BACKLIT, so "live BACKLIT" cannot be the trigger.
- **Still to check:** The user approves. Codex writes it. Then test at the white wall, in a front-lit scene (must not boost) and on Release.

## 2026-12-09 · Face: test B results at the white wall — +0.5 EV helps partly, +1.0 EV makes photos soft

- **Tested:** Tecno debug build, front camera, same white wall, 3 sets. Data: `build/face-ae-comp-20261209/` (logs, `pull/`, `analyze.py`, `eyes_compare.jpg`). The room is fairly dim: the base exposure was 1/25 s at ISO 1418–1592.

  | Set | Photos | Saved | Main reject | Face mean / p90 | Sharp 192 | Exposure / ISO |
  |---|---|---|---|---|---|---|
  | 0 EV | 5 (+2 with no JPEG) | 0 | 5 BACKLIT | 104–111 / 127–134 | (not reached) | 1/25 s, 1418–1592 |
  | +0.5 EV | 7 | **3** | 4 "not sharp" (79–86) | 122–137 / 152–177 | 79–119 | 1/20–1/25 s, 1470–1768 |
  | +1.0 EV | 6 | 1 | 5 "not sharp" (63–73) | 144–158 / 172–175 | 63–91 | 1/20 s, 1984–2500 |

- **Reading:** The boost does make the face pass the light check every time. But the camera is already at its 1/20 s limit, so the extra light comes from ISO, and the photos get softer (`eyes_compare.jpg`). This is the risk recorded in C3-2. +0.5 EV improved saves from 0/5 to 3/7; +1.0 EV is too much in this light. The switch file is removed, so the boost is off.
- **Still to check:** The user decides the next step. A real version would apply +0.5 EV only when the live frame is backlit. No Release behaviour changed.

## 2026-12-09 · Face: test build B (debug-only exposure boost) built and installed — waiting for shots

- **Changed** ([TASK](project/codex/TASK_2026-12-09_face_ae_comp_test.md); backup `rollback/before-face-ae-comp-20261209/`, user approved; Codex wrote it and I reviewed every line): `Camera2Rules.aeCompSteps` plus a debug-only path in `Camera2FaceCamera`. If `files/face_ae_comp_ev.txt` holds 0–2 EV, the face photo uses that AE compensation for precapture and the still, and it resets after the photo. Logs use tag `FaceAeComp`. Release builds and the hand screen never read the file.
- **Verified:** 600/600 unit tests pass (+1). Release and debug build. Debug is installed on the Tecno with the file removed (set 0).
- **Still to check:** 3 sets of 5 at the white wall (0 / +0.5 / +1.0 EV), compared on light, sharpness, exposure and ISO.

## 2026-12-09 · Face: option A dropped, spec written for test build B (exposure boost)

- **Option A checked against old evidence:** Requiring bg/face ≥ 1.45 would let 2 Redmi 9C backlit shots pass again (bg/face 1.26 and 1.35), and those were deliberately made to fail on 11-19. A mixed rule (ratio or p90 < 130) separates the data by only 1 unit, so it is not used.
- **Spec:** [TASK_2026-12-09_face_ae_comp_test.md](project/codex/TASK_2026-12-09_face_ae_comp_test.md). This is debug only and off by default. `files/face_ae_comp_ev.txt` sets the AE compensation for the face photo, and it only applies on the face screen. The test plan compares 0 / +0.5 / +1.0 EV on face brightness, sharpness at 192, exposure time and ISO. Known risk: on 11-25 (C3-2), a brighter face in backlight came out blurry.
- **Still to check:** The user must approve the spec before Codex writes the code.

## 2026-12-09 · Face: backlight research and options (no code changed)

- **Done:** Researched how standards and vendors handle backlit selfies, and compared their approaches with the 18 BACKLIT rejects on the phone. Report: [FACE_BACKLIGHT_STUDY_2026-12-09.md](face/FACE_BACKLIGHT_STUDY_2026-12-09.md). Data: `build/face-backlit-20261209/`.
- **Finding:** ISO 29794-5 / OFIQ judge only the face's own exposure, not "background brighter", and set no thresholds. The face numbers overlap between the window, F9 and white-wall scenes. Only the background-to-face ratio separates them: wall 1.32–1.40 vs window/F9 1.49–1.60.
- **Still to check:** The user must choose A (add bg/face ≥ 1.45), B (exposure compensation) or C (face-only). The label sheet was only partly done.

## 2026-12-09 · Face: live shots at the white wall after the 192 change — blocked by the backlight check

- **Tested:** Debug build, 5 shots facing the same white wall at 12:14–12:15. Four were rejected as BACKLIT. The light check runs before sharpness, so sharpness was never reached. Their face mean was 109–114 against a wall of 152–159, with spread p90−p10 of 47–59 (<70) and p90 130–137 (<145). One shot passed the light check (spread 73) and was rejected for sharpness at 76.9 (score96 215, so the old rule also rejected it). Its eye crop looks soft. Data: `build/face-sharpness-192-20261209/live/`.
- **Reading:** The face in these shots is evenly lit and clearly visible (`live_sample.jpg`), only a little darker than the wall, so the BACKLIT rejects look false. This is the 11-23 backlight rule, not the sharpness change. The sharpness change is still verified by the on-device replay (the 6 sharp photos from this morning now pass).
- **Still to check:** The backlight rule (MIN_SPREAD 70 / MAX_BACKLIT_HIGHLIGHT 145) needs its own study and approval.

## 2026-12-09 · Face: photo sharpness measured at 192×192, minimum 90 (user approved; Codex wrote it)

- **Changed** ([TASK](project/codex/TASK_2026-12-09_face_sharpness_192.md); backup `rollback/before-face-sharpness-192-20261209/`): The captured-photo check uses the same Laplacian variance on a 192×192 sample, with a minimum of 90 instead of 96×96 ≥ 300. The live preview gate is unchanged. The debug trace logs `score96` for comparison. Codex's test called `variance(96×96 array, 192)`; I fixed it to build 192×192 arrays.
- **Verified:** 599/599 unit tests pass; Release and debug build. `EvaluateAllDeviceTest` re-checked 230 face photos on the Tecno. The first run hung because Tecno "Hiber" froze the app in the background; bringing the app to the front fixed it. Results: `build/face-sharpness-192-20261209/eval_face.jsonl`.
  - Labelled photos: 49/49 sharp pass (6 more than before). Blurry: 14/18 rejected. The passes are the 3 known mild ones (90.6, 94.4, 100.5) and DF30 (blur plus glare, rejected for glare in the app). This matches the offline study.
  - Rule decision changed on 14 of 225 photos. 12 now pass: 7 labelled sharp, 3 unlabelled from 12-03 (2 s set), 1 backlit, and `bare_fringe`. 2 now fail, both labelled blurry.
  - Measurement time is 67 ms median (165 ms max), up from about 17 ms.
- **Still to check:** A live shot at the white wall (should now save), the 3 unlabelled 12-03 photos, a dim room, and other people and phones.

## 2026-12-09 · Face: labels for the bright-room set, combined with 12-08 (66 photos)

- **Result:** The user labelled 18 photos. The 6 rejected as "not sharp" (261–294) were all **sharp**, so these were false rejects from a darker face against a bright wall. Across all 66 labelled photos, the current ≥300 rule makes 10 errors: 6 sharp rejected and 4 blurry passed. The same formula at 192×192 with a cut at 90–94 makes 3 errors (0–1 sharp rejected, 2–3 mild blur passed). The 105 cut suggested on 12-08 would have rejected 9 sharp, so it is dropped. Report: [addendum](face/FACE_SHARPNESS_LIGHT_STUDY_2026-12-09_addendum.md).
- **Still to check:** There is no dim-room set yet. No code changed; a change waits for the user's approval.

## 2026-12-09 · Face: bright-room set — darker face against a bright wall fails the sharpness check

- **Tested:** Debug build on the Tecno, front camera, room lights on, with a user clip. 9 saved and 12 rejected: 9 "not sharp", 2 backlit, and 1 "capture failed" at 0.4 s with no photo. Data: `build/face-sharpness-light-20261208/bright/`.
- **Finding:** The first 5 "not sharp" rejects (10:41–10:42) scored 261–291. Their face brightness was 100–107 against a background of 141–144, because a white wall was behind the user. Saved shots had faces at 111–134. On the clip, the wall behind is bright at the angles that would not shoot. The 2 backlit rejects show the same scene. The camera exposes for the bright wall, the face gets darker, and the score drops just under 300. lap192 also ranges 94–108 for these, overlapping the saved shots (97–150).
- **Still to check:** The user should label the 18 photos at `label_bright.html` (port 8766) to confirm whether the rejected ones were really sharp.

## 2026-12-08 · Palm: dim-light shots, 4 slightly-shaken blurry palms were saved

- **Tested:** Debug build (same code as 79beca8) on the Tecno, back camera, dim room. The face set was planned, but the user shot palms: 12 saved, 6 rejected (5 "edge clear 1/4 fingers", 1 side unclear). Data: `build/face-sharpness-light-20261208/dim/`.
- **Finding:** The user marked 4 saved shots as shaken and blurry: 18:51:11, 18:51:50, 18:53:08 and 18:53:44. All 4 passed with exactly 3 of 4 clear fingers (the minimum is 3) and edge widths of 4–5. The 8 other saved shots had 4/4. Requiring 4/4 is not a fix: in DATA_FIRST 8 of 28 good palms passed with 3/4.
- **Still to check:** Light-independent palm and face blur needs a measure that does not depend on edge counts. The dim face set has not been shot yet.

## 2026-12-08 · Face: offline study of light-independent sharpness

- **Done:** Measured 13 sharpness variants on 50 labelled app photos (35 sharp, 15 blurry; DATA_FIRST 12-04 + 11-30 set) in the browser. This was offline only; no app code changed. The page reproduces the app score exactly. Report: [FACE_SHARPNESS_LIGHT_STUDY_2026-12-08.md](face/FACE_SHARPNESS_LIGHT_STUDY_2026-12-08.md). Data: `build/face-sharpness-light-20261208/`.
- **Result:** The current score rises with face brightness (corr. 0.61). Normalising by contrast or brightness did not help. The same formula sampled at 192×192 separated best: at about 105 it caught all 15 blurry, including 305/347, and lost 1 sharp (DF16, "blurry but still clear"). The margin is about 10%.
- **Still to check:** There are no dim-light photos, so light independence is not proven. Before any change, it needs a new validation shoot (dim and normal light, sharp and mildly blurred).

## 2026-12-08 · Face: research on max head yaw/pitch used by standards and vendors

- **Done:** Desk research only; no code changed. The app currently allows 25° on each axis. Passport/ICAO photos use ±5°/±5°/±8°. The draft relaxed ISO profile allows up to 15°/15°/20°. VisionLabs LUNA ID defaults to 25° and recommends 15°. AWS allows up to 45°. Report: `docs/face/FACE_POSE_LIMITS_RESEARCH_2026-12-08.md`.
- **Still to check:** P'Off needs to choose a level, which depends on what the receiving service uses. If he picks 15°, test how often normal users fail on the Tecno before changing it.

## 2026-12-08 · Hand: Release flat-palm check after the tilt-message fix

- **Tested:** Release build on the Tecno with the back camera. 3 of 3 flat palms were saved. Tilt read 15–22° and size 0.55–0.92 against a 0.50 minimum. Logs: `build/hand-tilt-guidance-20261208/release_flat_logcat.txt`.
- **Timing:** Shutter to result took 2.27, 2.94 and 2.36 s. Earlier back-camera runs took 1.89–2.09 s. On the 2.94 s shot the processing screen showed at 2.5 s. The tilt change does not touch the photo check, so this is likely run-to-run variation, but it is not proven.
- **Still to check:** Watch the timing over more shots. If results keep running past 2.5 s, revisit the 2.5 s delay.

## 2026-12-08 · Hand: tilt message first when live tilt is clearly over 30°

- **Changed:** The user approved. If the live palm tilt is above 30° for 3 frames in a row, live guidance shows the existing tilt correction before the finger, frame and size messages. Only the message order changed: no thresholds, gates or photo checks were touched.
  - New `HandTiltGuidance.kt`, wired in `HandCameraPreview.kt`.
  - Spec: [TASK_2026-12-08_hand_tilt_guidance_first.md](project/codex/TASK_2026-12-08_hand_tilt_guidance_first.md). Backup: `rollback/before-hand-tilt-guidance-20261208/`.
  - Review fixes: kept the finger message's original rank relative to the other messages, and fixed a Codex unit test that did not reset between cases.
- **Verification:**
  - 599 unit tests pass, including 4 new ones. Release compiles and builds.
  - Device retry (Tecno back camera, test build, [log](../build/hand-tilt-guidance-20261208/after_logcat.txt), [timeline](../build/hand-tilt-guidance-20261208/after_timeline.txt)): at about 40° the live tilt read 31–38°. The screen now shows the tilt correction ("กระดกปลายนิ้วออกจากกล้องเล็กน้อย") from 18:12:51 to 18:13:03; before the change, the same pose showed "กางนิ้ว…".
  - After each timeout reset, the old finger message can show for about 0.3 s (3 frames) before the tilt message returns.
  - Tilts that read 27–33° and swing around 30° still get the finger message.
  - The flat-hand part did not save a photo this time. The hand was at the size limit (0.46–0.52 vs 0.50), so the hold kept timing out, and the one shot was rejected as "side unclear". The tilt rule was not active then, so this is unrelated to the change.
- **Remaining check:** The Release APK is installed. The user should shoot 2–3 flat palms on Release to confirm normal capture. Nothing is committed.

## 2026-12-08 · Study: why a tilted palm never gets tilt guidance

- **Changed:** No code changes. The user tried a flat palm, then about 40°, then about 20°, on the Tecno back camera with the test build ([logcat](../build/hand-tilt-guidance-20261208/logcat.txt), [timeline](../build/hand-tilt-guidance-20261208/timeline.txt)). Report: [HAND_TILT_GUIDANCE_STUDY_2026-12-08.md](hand/HAND_TILT_GUIDANCE_STUDY_2026-12-08.md).
- **Result:**
  - At about 40°, the live tilt read 29–36°.
  - The screen showed "กางนิ้วทั้งห้า…", "ถอยมือ…" and "มือเล็กเกินไป…", and never a tilt message.
  - Live guidance ranks the finger, frame and size messages above the tilt message. A tilted palm looks short, so those checks fail first.
  - The one shot taken at a tilt (live 26°, photo 32.2°) was rejected with the right tilt message, but only after the shutter.
- **Proposal (awaiting approval):** show the tilt message first when the live tilt is above 30° for 3 frames in a row. Only the message order changes; no thresholds change.
- **Remaining check:** user approval.

## 2026-12-04 · DATA_FIRST steps 4–5: labels vs app, findings

- **Changed:** No app code changes. The user labeled all 77 photos ([labels.csv](../build/data-first-20261204/labels.csv)). Labels were joined with the live decision, evaluate-all and the scores ([analysis.csv](../build/data-first-20261204/analysis.csv)). Report: [DATA_FIRST_RESULTS_2026-12-04.md](project/DATA_FIRST_RESULTS_2026-12-04.md).
- **Result:** The app matches the labels on 59/65 photos (12 were marked unsure). Errors:
  - 2 face blur passes (score 305 and 347).
  - 1 glare false reject (bandBlob 3.52).
  - 2 back-camera palm-detail false rejects (variance 1.69 and 1.74, while the blurred ones scored 1.57 and 1.97).
  - 1 framing reject.
- **Threshold check:** None of these can be fixed by moving a threshold. The clear and blurred values overlap, and 11-24 labels had true glare at 2.95–3.31.
- **Other findings:** Tilting the palm about 40° never reaches the tilt check, so the user never sees tilt guidance. Face yaw of 23–24° and pitch of 18° pass, and the user is unsure whether such photos are usable; that is a policy question for P'Off.
- **Remaining check:** The user chooses the next step. Options are a tilt-guidance study, an offline study of light-independent face sharpness, and asking P'Off about the angle limits.

## 2026-12-04 · DATA_FIRST step 3: full shot set taken, labeling sheet ready

- **Changed:** No app code changes. Wrote the shot list [DATA_FIRST_SHOT_LIST_2026-12-04.md](project/DATA_FIRST_SHOT_LIST_2026-12-04.md) (63 planned, including glasses glare for D3). The user shot 77 photos on the Tecno test build (12:19–12:40; retakes included): 38 face, 20 hand front, 19 hand back. Pulled to `build/data-first-20261204/pull/`.
- **Live results:**
  - Face: 4 glare rejects (D3 glare is now caught on these shots), 5 hair over eye, 3 backlit, 5 sharpness, 1 no face.
  - Hand front: 19/20 saved.
  - Hand back: 12/19 saved, with 4 palm detail, 2 finger pose/side, 1 out of frame.
- **User report:** HB4 (about 20° tilt) was hard to shoot, and HB5 (about 40°) could not be shot at all. The hand looked too small when held far away, and went out of the frame when brought closer. The app never got to the tilt check, so its guidance did not mention the tilt.
- **Verification:** Evaluate-all ran on the device over all archived photos (face 210, hand 188 records) → `build/data-first-20261204/eval_*.jsonl`.
- **Remaining check:** The user labels the photos in `build/data-first-20261204/label.html` (served by `.claude/launch.json` "label-sheet"). The sheet saves to browser storage, and I read the labels back from the page. Then step 5 analysis.

## 2026-12-03 · Hand: processing screen after 2.5 s instead of 2 s

- **Changed:** The hand `processingDue` delay went from 2000 to 2500 ms (`HandCameraPreview.kt:1538`), as the user decided. On the Tecno, hand checks end at 1.8–2.1 s, so the "ลดมือลงได้" screen flashed for less than 0.1 s in 2 of 24 shots. Slow phones still get the screen. Face is unchanged (it finishes in about 1.5 s). This was a one-number edit made directly, not through Codex.
- **Verification:** 595 unit tests pass, Release builds and is installed on the Tecno.
- **Remaining check:** not re-shot on the phone. Nothing is committed.

## 2026-12-03 · Hand: 1-2-3 count, shoot at "2", check while counting (H-A)

- **Changed:**
  - The user approved H-A. After focus the palm holds still 1 s (`HandCaptureMotionGate.HOLD_DURATION_MS` 2000 → 1000), and the photo is taken at "ค้างมือนิ่ง… 2".
  - The camera view stays up with "3 กำลังตรวจภาพ" while the single photo is checked and saved.
  - `HandCaptureProcessing` appears only if the capture is still busy 2 s after the shutter.
  - Photo checks and motion thresholds are unchanged.
  - Test builds can set the hold time with `files/hand_hold_ms.txt` (500–3000).
  - New log tag `HandCount`.
  - The face instruction text now says 1 s instead of 2 s; it was left over from the face round.
  - Spec: [TASK_2026-12-03_hand_count_overlap.md](project/codex/TASK_2026-12-03_hand_count_overlap.md). Backup: `rollback/before-hand-count-overlap-20261203/`.
- **Verification:**
  - 595 unit tests pass. 5 gate tests were moved to 1 s timings with the same meaning: 3 by Codex, plus 2 more (the progress value, and the drift test now drifts 25 px per 500 ms so it still crosses the 6% limit within one hold).
  - A new test covers the 2 s override.
  - Release compiles and builds.
  - On the device, `ScanViewportLayoutTest` and `FaceUsabilityLayoutTest` pass (7/7).
  - `HandPosePairDeviceTest` cannot run because its fixture frames are not on the phone. This is not a code failure.
- **Hand blur A/B (user, Tecno front camera, test build, same light, 16:48–16:53):**
  - 1 s: 10/10 saved, 0 still unclear, finger-edge width median 3.25 px, edge strength median 21.0 (min 19.3).
  - 2 s: 9/9 saved, 0 still unclear, width median 3.00 px, strength median 22.2 (min 21.3).
  - 2 s looks slightly sharper (strength about 5% higher), but every photo passed in both sets.
  - The 1 s hold is kept.
  - Shutter → result was 1.76–2.01 s (test build). The processing screen appeared 1/19 times (2,008 ms).
  - Data: [hand_blur_ab.csv](../build/hand-count-overlap-20261203/tecno/pull/files/hand_blur_ab.csv), script [hand_blur_ab.py](../build/hand-count-overlap-20261203/hand_blur_ab.py).
- **Note:** with a 1 s hold, a slow drift below 6% of the image per second can now pass the stillness check. This round's photos showed no blur from it.
- **Release, back camera (user, 5 shots, 16:59–17:00):**
  - 5/5 saved.
  - Shutter → result 1.89–2.09 s, median 1.94 s.
  - The processing screen appeared 1/5 times (at 2,014 ms; result at 2,092 ms).
  - Release is about as fast as the test build here, because saving the pair takes most of the time ([logcat](../build/hand-count-overlap-20261203/tecno/release_back_logcat.txt)).
  - The results sit right at the 2 s processing-screen mark, so the screen flashes up briefly in about 1 of 12 shots overall.
- **Remaining check:**
  - Only one person was tested.
  - No back-camera blur A/B was run.
  - Nothing is committed.

## 2026-12-03 · Face blur A/B, same light: 1 s hold kept

- **Changed:** No code changes. The user shot 12 more photos at a 1 s hold, right after the 2 s set, in the same place and light (12-03 11:59–12:00). Photos: `build/face-count-overlap-20261202/tecno/blur_ab2/`. CSVs: [1 s](../build/face-count-overlap-20261202/tecno/blur_ab2/blur_ab_A2_1s.csv), [2 s](../build/face-count-overlap-20261202/tecno/blur_ab2/blur_ab_B_2s.csv).
- **Result, same light:**
  - 1 s: 1/12 failed sharpness, median score 349 (256–389).
  - 2 s: 5/13 failed sharpness, median score 323 (245–398).
  - Exposure was 30–40 ms in both sets.
  - The 1 s hold does not make photos blurrier, so it stays, as approved. No 1.5 s fallback is needed.
  - This is one person on one phone in one room, so it is not a general claim.
- **Verification:** Reinstalled the Release arm64 APK (12-02 build, not debuggable), so the phone no longer runs the test build.
- **Remaining check:** send the P'Off message (plan step 4). Then the hand plan can be approved. Nothing is committed.

## 2026-12-03 · Face blur A/B: 1 s vs 2 s hold (plan step 3)

- **Changed:** No code changes. The user shot set A (1 s hold, 12-02 16:37, 11 photos) and set B (2 s hold, 12-03 11:55, 14 photos) on the Tecno test build. The switch point is in [switch_ms.txt](../build/face-count-overlap-20261202/switch_ms.txt). Photos are in `build/face-count-overlap-20261202/tecno/blur_ab/` ([blur_ab.csv](../build/face-count-overlap-20261202/tecno/blur_ab/blur_ab.csv)).
- **Result:**
  - 1 s: 1/11 failed sharpness, median score 412 (273–482).
  - 2 s: 5/13 failed sharpness, median score 323 (245–398), plus 1 backlight reject.
  - The 1 s set was not blurrier. Exposure was 30–40 ms in both sets, so motion during exposure should be similar.
  - The 2 s set's lower scores most likely come from different light. It was shot at noon on a different day and got 1 backlight reject. This is not proven.
- **Remaining check:** this run cannot say whether 2 s is sharper than 1 s in the same light. It only shows that 1 s did not make photos blurrier. Optional: reshoot 10 photos at 1 s now, in the same light as set B. After that, reinstall Release and send the P'Off message.

## 2026-12-02 · While the user rested: blur script, hand plan, clean-clone build

- **Blur A/B script:** [blur_ab.py](../build/face-count-overlap-20261202/blur_ab.py) reads the test-build sidecars and splits photos into 1 s / 2 s sets by phone time. It reports sharpness score, sharpness failures and other failed rules. A dry run on the 12-01 pilot photos works. The test build is installed with `face_hold_ms.txt` = 1000; set A starts at phone time 1796194660154.
- **Hand plan (draft, no code):** [HAND_COUNT_OVERLAP_PLAN_2026-12-02.md](project/HAND_COUNT_OVERLAP_PLAN_2026-12-02.md). Recommended: the same count with a test switch, decided by a hand blur A/B after the face result.
- **Clean clone of GitHub `main` (63b0a70):** with only `ANDROID_HOME` set (no local.properties), unit tests, Release compile and debug APKs pass. The clone was deleted afterwards. This closes the 12-01 open check.
- **Remaining check:** the user shoots 10 face photos at 1 s, then 10 at 2 s.

## 2026-12-02 · Face: 1-2-3 count, shoot at "2", check while counting (option A, code step 1)

- **Changed:** The user approved option A. The face now holds still 1 s (`HOLD_DURATION_MS` 2000 → 1000), then shoots at "2". The camera screen stays up with "ค้างนิ่ง… 2 / 3" while the single photo is checked. The result shows as soon as the check ends. The full-screen "ขยับตัวได้" screen appears only if the check is still running 2 s after the shutter. Photo checks are unchanged. Test builds can set the hold time with `files/face_hold_ms.txt` (500–3000). New log tag `FaceCount` (shutter, processing_screen, result sinceShutterMs). Spec: [TASK_2026-12-02_face_count_overlap.md](project/codex/TASK_2026-12-02_face_count_overlap.md). Backup: `rollback/before-face-count-overlap-20261202/`.
- **Verification:** 594 unit tests pass, Release compiles, debug and androidTest APKs build. Four tests that hard-coded 2 s timings or the old text were updated to keep the same meaning (`FaceCurrentRequirementsTest`, `FaceGreenHoldTest`, `FaceGuidancePresenterTest`).
- **Device (Tecno):** Replay of 49 photos: 48 the same, 1 changed: `bare_fringe` now fails sharpness (274 < 300). This comes from the 12-01 limit change (250 → 300), not this round. Median 1,452 ms ([replay.json](../build/face-count-overlap-20261202/tecno/replay.json)). `FaceUsabilityLayoutTest` 4/4 pass, including the green frame with "ค้างนิ่ง… 3". The Release arm64 APK is installed and logcat cleared for the timed shots.
- **Release timing (user, Tecno, 20 shots):** shutter → result median 1.53 s (0.93–1.80 s). The "ขยับตัวได้" screen appeared 0/20 times, since every check ended before the 2 s mark. Hold start → result is about 2.5 s typical (log estimate 2.0–3.6 s; the longer ones include a hold restart). Before this round it was about 3.6–3.85 s. Outcomes: 10 passed, 10 rejected (EYE_HAIR 5, light 3, sharpness 1 of 16 that reached it, pose 1) ([logcat](../build/face-count-overlap-20261202/tecno/release_shots_logcat.txt)).
- **Remaining check:** the 1 s vs 2 s blur comparison (plan step 3), which needs the test build with `face_hold_ms.txt`.

## 2026-12-02 · Plan: take the face photo during the countdown, check while counting

- **Changed:** Wrote a plan only, no code changes, following P'Off's 12-02 message. See [FACE_COUNT_OVERLAP_PLAN_2026-12-02.md](project/FACE_COUNT_OVERLAP_PLAN_2026-12-02.md).
- **Verification:** Read the code (`FaceCaptureFlow`, `FaceAttentionCue`, `CameraPreview.startStillCapture`, `FaceCaptureUi`). From the 5 pilot shots, shutter → JPEG took 0.65–0.68 s.
- **Remaining check:** The user still needs to approve the plan and choose A (shoot at 1 s) or B (shoot at 2 s).

## 2026-12-01 · Project pushed to GitHub (public) for P'Off

- **Changed:** Created `https://github.com/Malmon01/FaceHandScanner` (public), first commit `63b0a70`, 412 files. `.gitignore` excludes `/rollback`, `/.idea`, `/.kotlin` and the debug-only faceocc model (trained on non-commercial data; off by default, `FACE_OCC_JPEG_ENABLED=false`). It includes the 6 test face photos, as the user decided.
- **Verification:** `gh repo view` shows PUBLIC, branch main. No build, local.properties or faceocc files were pushed.
- **Remaining check:** a clean clone and build has not been run.

## 2026-12-01 · Pilot shots: capture sidecars and the evaluate-all checker work

- **Changed:** No code changes. The user shot 5 faces and 6 back-camera hands on the Tecno (debug build). Pulled to `build/data-first-20261201/pilot/`.
- **Verification:**
  - All 11 shots have 4 files each: `.jpg`, `.txt`, `.json` (capture_v1) and `.log.txt` (138–248 lines).
  - The logs include camera metering (exposure/ISO), timing, HandShotMotion, HandTiltStudy and FaceShutterGate.
  - Evaluate-all was re-run on all photos: face 114 and hand 116 records, 0 errors.
  - On all 11 pilot shots the evaluate-all decision matches the live decision:
    - face: 2 saved, 3 rejected for `sharpness`;
    - hand: 1 passed, 4 rejected on finger edges (finger counts 2/0/0/1 match), 1 rejected on palm detail.
  - The face shots were in dim light (exposure 40 ms, ISO 896).
- **Remaining check:** Step 3, the full shot set from the user.

## 2026-12-01 · Evaluate-all checker: fixed rotated face input, full run passes

- **Changed:** Fixed test-only code in `EvaluateAllDeviceTest`. The face viewport now uses raw JPEG coordinates, as in production, and the trace is kept when a record errors. Production code is unchanged.
- **Verification:** On the Tecno, the run finished OK in 339 s.
  - Face: 109 records, 0 errors (previously 54). Results agree with the earlier live decisions except 3 photos from the face-sharpness set, saved before and now rejected by `sharpness`, as expected from the 300 limit. 18 photos fail more than one rule.
  - Hand: 110 records, 0 errors.
  - Output is in `build/data-first-20261201/`.
- **Remaining check:** 2 face and 2 hand pilot shots, to check the sidecars (`.json` and `.log.txt`) against the live decisions.

## 2026-12-01 · Fix 1: asynchronous debug capture sidecars

- **Changed:** Queued sidecar collection and pruning on a single daemon executor; captured the start timestamp per task and made log reader handoff thread-safe.
- **Verification:** Source diff and call-site inspection only; Gradle and adb were not run as instructed.
- **Remaining check:** Claude to build and test.

## 2026-11-30 · Palm sharpness study compile fix

- Added a non-null peakIndex after the null guard and used it in the local crossing function. Reviewed the edited source lines; Gradle and adb were not run. Remaining check: compile the instrumented test when permitted.

# 2026-11-30 · Fix finger-edge rise crossing directions

- **Change** Updated `measureFingerEdges` so the 10% crossing is searched away from the palm center and the 90% crossing toward the center, with offset direction mapped to increasing profile indices.
- **Verification** Inspected the focused source diff. Gradle and adb were not run as requested.
- **Remaining check** Compile and device behavior remain for the authorized verification round.

## 2026-11-30 · Separate tilt submission from shutter call

- **Change** Moved shoot() after the tilt worker submission try/catch so it runs exactly once; submission failure now marks tilt unknown without invoking the shutter from the catch.
- **Verification** Inspected the focused source diff and confirmed one shoot() follows the try/catch. Gradle and adb were not run as requested.
- **Remaining check** Compile and device behavior remain for the authorized verification round.

# บันทึกงานแต่ละรอบ

เพิ่มรอบล่าสุดไว้ด้านบน ระบุวันที่ หัวข้อ สิ่งที่แก้ ผลทดสอบจริง และสิ่งที่ยังต้องยืนยัน ใส่ลิงก์ไปที่หลักฐานถ้ามี

## 2026-12-01 · แผนเก็บข้อมูลครบก่อน: ขั้น 1–2 เขียนเสร็จ (ผู้ใช้อนุมัติทั้งชุด, Codex เขียน) — รอทดสอบบนเครื่อง

- **แผน:** [DATA_FIRST_PLAN_2026-12-01.md](project/DATA_FIRST_PLAN_2026-12-01.md); เกณฑ์ความคมใบหน้า 250 → 300 ([TASK](project/codex/TASK_2026-12-01_face_sharpness_300.md), สำรอง `rollback/before-face-sharpness-300-20261201/`) ผ่าน unit test แล้ว จะตรวจรวมในขั้น 5–6
- **ขั้น 1 ตัวบันทึกตอนถ่าย** ([TASK](project/codex/TASK_2026-12-01_capture_recorder.md), สำรอง `rollback/before-capture-recorder-20261201/`): ไฟล์ใหม่ `DebugCaptureRecorder.kt`; ทุกรูปหน้า/มือที่เก็บในรุ่นทดสอบมี `.log.txt` (log ทั้งหมดของแอปตั้งแต่ชัตเตอร์) + `.json` (เครื่อง, กล้อง, การหมุน, ผล, แรงโน้มถ่วง); เก็บได้ 300 รูปต่อโฟลเดอร์; ตรวจโค้ดพบการอ่าน logcat บล็อก thread ตรวจภาพ → Fix 1 ย้ายไป thread แยก
- **ขั้น 2 ตัวตรวจครบทุกเกณฑ์** ([TASK](project/codex/TASK_2026-12-01_evaluate_all.md), สำรอง `rollback/before-evaluate-all-20261201/`): `DebugEvaluateAll` (เปิดได้เฉพาะในเทส); `FaceCaptureProcessor` / `HandImageQualityRules` เมื่อเปิด จะบันทึกเกณฑ์ที่ตกแล้วตรวจต่อ จบด้วยผลเดียวกับเดิม (เกณฑ์แรกที่ตก); เมื่อปิด (แอปจริงทุกกรณี) เส้นทางเดิมทุกอย่าง; เทสใหม่ `EvaluateAllDeviceTest` → `eval_face.jsonl` / `eval_hand.jsonl`
- **ทดสอบแล้ว:** unit test + compile Release + build debug + build test APK ผ่าน; **ยังไม่ได้:** replay 49 (ต้องตรงเดิม ยกเว้นผลของเกณฑ์ 300), รันเทสใหม่, ถ่ายนำร่อง — Tecno ไม่ได้เสียบ

## 2026-11-30 · ศึกษาตัววัดความคมบริเวณตา (ผู้ใช้อนุมัติ, โค้ดทดสอบ, ไม่แตะ production)

- **สิ่งที่เพิ่ม** ([TASK](project/codex/TASK_2026-11-30_face_sharpness_study.md)): [FaceSharpnessStudyDeviceTest.kt](../app/src/androidTestDebug/java/com/example/facehandscanner/camera/FaceSharpnessStudyDeviceTest.kt) หาตาด้วย `FaceMeshShadow` แล้ววัดความคมรอบตา (ด้าน 0.6 × ระยะตา) แบบย่อเป็น 128×128 และแบบความละเอียดจริง: lapVar, lapVar/std², ขอบ p95/ช่วงสี, fineMid; รันกับรูปหน้าวันนี้ + replay 49 รูป ผ่าน 109 แถว (หาตาไม่เจอ 2) ([face_sharpness_study.csv](../build/face-sharpness-study-20261130/face_sharpness_study.csv))
- **ผล: ไม่ดีกว่าคะแนนเดิม** — รวมรูปชัดวันนี้ 19 + replay ที่บันทึกผ่าน 26 (หลายคน): ถ้าตั้งให้รูปเบลอ 10 รูปตกครบ ตัววัดตาที่ดีสุดตกรูปชัด 7/45 (คะแนนเดิม 5/45); เฉพาะรูปวันนี้ ตัวที่ดีสุดซ้อนรูปชัด 1/19 เท่ากับคะแนนเดิม
- **ข้อสังเกตสำหรับคะแนนเดิม:** รูปชัดที่คะแนนต่ำสุดใน replay (`bare_fringe` 274) เป็นไฟล์ที่ถูกบีบอัดซ้ำ (122 KB) ไม่ใช่ภาพจากกล้องแอป; รูปที่แอปถ่ายเองและชัด (วันนี้ + replay ชุด liveD1/glasses) ต่ำสุด 354–359
- **ทางเลือก:** ขยับเกณฑ์ 250 → 300 (กันรูปเบลอได้ 3 จาก 5 ที่หลุด; รูปชัดที่แอปถ่ายเองไม่ตก; replay `bare_fringe` จะเปลี่ยนเป็นตก) หรือ → 340 (กันได้ 4/5 แต่ห่างรูปชัดต่ำสุดแค่ ~4%) — รอผู้ใช้เลือก

## 2026-11-30 · ทดสอบความคมใบหน้ากับภาพเบลอจริง (รุ่นทดสอบ, ไม่แก้โค้ด)

- **ทำ:** ลงรุ่นทดสอบ ผู้ใช้ถ่ายหน้า 29 รูป (#113–#141, ถือนิ่ง/ขยับเบาๆ, ห้องปกติ/หันหาไฟ) ([manifest.csv](../build/face-sharpness-set-20261130/manifest.csv)); แผ่นติดป้ายมีภาพขยายบริเวณตา; ผู้ใช้ติดป้ายครบ: เบลอ #122–125, 127, 128, 135, 137–139 ที่เหลือชัด ([labels.csv](../build/face-sharpness-set-20261130/labels.csv)); ไม่มี crash
- **ผล (ยืนยันจุดเสี่ยงจากการตรวจเกณฑ์):** รูปเบลอที่มีคะแนน 8 รูป **แอปบันทึกผ่าน 5 รูป** (#123 = 255, #139 = 285, #127 = 295, #137 = 329, #135 = 368); รูปชัด 19 รูป คะแนน 359–569 ผ่านทั้งหมด
- **ปรับเกณฑ์ตัวเลขเดียวไม่ปลอดภัย:** ในชุดนี้เกณฑ์ 350 กันได้ 4/5 โดยไม่ตกรูปชัด แต่ (1) #135 (368) ยังผ่าน และรูปชัด #119 = 359 ห่างแค่ 2.5%; (2) **replay 49 รูป มีรูปชัดที่บันทึกผ่านคะแนน 274 (`bare_fringe`), 354, 356, 368** → เกณฑ์ 300 ขึ้นไปจะตก `bare_fringe` ซึ่งดูแล้วชัด (ผมคม แต่ไฟล์บีบอัดมาก ผิวเรียบ) → คะแนนขึ้นกับผิว/การบีบอัด/แสง ไม่ใช่ความคมอย่างเดียว
- **เสนอ:** ศึกษาตัววัดใหม่ที่ดูบริเวณตาความละเอียดเต็ม (ขนตา/ขอบเปลือกตามีในทุกหน้า) ด้วยโค้ดทดสอบ กับรูปชุดนี้ + replay — รออนุมัติ; Tecno ยังเป็นรุ่นทดสอบ

## 2026-11-30 · ตรวจเกณฑ์ทั้งหมดอีกรอบ (ข้อ 5, อ่านโค้ด + หลักฐาน, ไม่แก้โค้ด)

- **รายงาน:** [CRITERIA_AUDIT_2026-11-30.md](project/CRITERIA_AUDIT_2026-11-30.md) — ใบหน้า 12 เกณฑ์, ฝ่ามือ 10 เกณฑ์ พร้อมค่า หลักฐาน และสถานะ
- **พบใหม่ (สำคัญ):** ความคมใบหน้า (`FaceImageQuality`, `MIN_PHOTO_LAPLACIAN_VARIANCE = 250` บนภาพย่อ 96×96) ตั้งจากภาพเบลอสังเคราะห์เท่านั้น ไม่เคยทดสอบกับภาพเบลอจากการขยับจริง และออกแบบแบบเดียวกับตัวตรวจลายฝ่ามือที่วันนี้พิสูจน์ว่าแยกเบลอจริงไม่ได้
- **รู้แล้วว่าผิด:** F12 แสงสะท้อนบนแว่น (D3), H7 ลายฝ่ามือ, H8 ขอบนิ้ว; **ยังไม่เคยวัด:** มุมหน้า 25°, ท่ามือ, ข้างมือ, แสงฝ่ามือ, มือบังหน้า
- **ลำดับที่เสนอ:** (1) ทดสอบความคมใบหน้ากับภาพเบลอจริง (ไม่ต้องแก้โค้ด รุ่นทดสอบเก็บรูปหน้าอยู่แล้ว); (2) D3; (3) มุมหน้าเทียบมุมจริง; (4) งานมือที่รอข้อมูลหลายคน

## 2026-11-30 · ลง Release บน Tecno

- **ทำ:** unit test ผ่าน; `assembleRelease` (โค้ดปัจจุบัน: รวมการเช็กมุมพร้อมกับถ่ายของขั้น 1; ส่วนเก็บรูป/log ศึกษาทำงานเฉพาะ DEBUG) → ติดตั้ง `app-arm64-v8a-release.apk` (15:45) บน Tecno สำเร็จ; flags ไม่มี DEBUGGABLE; เปิดแอปได้ ไม่มี crash ใน log
- **ถ่ายจริงบน Release** ([log.txt](../build/release-check-20261130/log.txt)): ใบหน้า กดถ่าย→ขึ้นผล 1.85 วิ ผ่าน; ฝ่ามือกล้องหน้า ครั้งแรกตก "ลายฝ่ามือไม่พอ" ครั้งที่ 2 ผ่านและบันทึก (เช็กมุมพร้อมถ่าย 168–217 ms `parallel=true`); ฝ่ามือกล้องหลัง ผ่านครั้งแรก; ไม่มี crash/ANR

## 2026-11-30 · ทดลองวัดความคมขอบนิ้วเทียบความต่างสี (ผู้ใช้อนุมัติ, โค้ดทดสอบ, ไม่แตะ production)

- **สิ่งที่เพิ่ม** (Step 3 + Fix 1–2 ใน [TASK](project/codex/TASK_2026-11-30_palm_sharpness_study.md)): `PalmSharpnessStudyDeviceTest` วัดโปรไฟล์ขวางนิ้วละเอียด 1 px ตำแหน่งเดียวกับ production → ความต่างสีผิว-พื้นหลัง (`step`), ระยะขึ้น 10–90% (`rise`), ความชันหารความต่างสี (`norm`); ตรวจโค้ดพบ `rise` หาจุดตัดสองระดับทิศเดียวกัน (Fix 1) และ compile error ชนิด `Int?` (Fix 2); พบสาเหตุเชิงโครงสร้าง: production สุ่มโปรไฟล์ทุก 2.5 px แล้วกรองซ้ำ ความกว้างขอบจึงออก 3–4 เกือบทุกรูป
- **ผล** (109 รูปที่ติดป้าย, ชัด 83 / เบลอ 24, [palm_sharpness_study.csv](../build/finger-edge-study-20261130/palm_sharpness_study.csv)): กล้องหน้า `norm` นิ้วที่ 3 รูปชัด 0.15–2.83 (ส่วนใหญ่ 0.2–0.35) vs เบลอ 0.07–0.31; `rise` รูปชัดที่ตกผิด (#99, 101–104) 4.7–6.4 px vs เบลอ #4/#17/#71/#80 3.1–4.7 px → **ซ้อนกัน แยกไม่ได้**; รูปเบลอบางรูป (#17, #71) ขอบนิ้วคมเท่ารูปชัด (ป้ายตัดสินจากลายฝ่ามือ)
- **ข้อสรุป:** ความคมขอบนิ้ว (ทั้งแบบเดิมและแบบเทียบความต่างสี) ไม่ใช่ตัวแทนที่ดีของความชัดลายฝ่ามือ → **ไม่แก้ production**; รูปชัดบนผนังสีอ่อนยังตกได้ (แอปแนะนำให้เปลี่ยนพื้นหลังอยู่แล้ว); ทางที่เหลือคือตัวจำแนกเบลอที่ฝึกเองจากรูปติดป้ายจำนวนมาก (ต้องมีรูปมากกว่านี้)

## 2026-11-30 · ศึกษาขอบนิ้วตกผิด (วิเคราะห์ log + ป้าย, ไม่แก้โค้ด)

- **รูปชัดที่ตก** (#99, 101–104, [live_log.txt](../build/parallel-tilt-20261130/live_log.txt)): ขอบนิ้วแคบ 3–4 px (คม) แต่แรงขอบนาง/ก้อย 6.0–9.8 < เกณฑ์ 12 (`HandImageQualityRules` `MIN_CLEAR_EDGE_STRENGTH`) → ตกเพราะ**ผิวกับผนังสีอ่อนต่างกันน้อย** ไม่ใช่เพราะเบลอ
- **ลดเกณฑ์แรงขอบไม่ได้** (80 รูปที่ติดป้ายและมีข้อมูลขอบนิ้ว): เกณฑ์ 12 → รูปชัดผ่าน 57/68, รูปเบลอผ่านกฎขอบ 3/11; เกณฑ์ 8 → ชัดผ่าน 66/68 แต่**เบลอผ่าน 7/11**; รูปเบลอกล้องหลัง #83 #86 #90 #91 มีขอบแคบ 3–4 px แรงขอบ 8–12 และถูกกันไว้ด้วยกฎขอบนิ้วอย่างเดียว → ความกว้างขอบแยกเบลอไม่ได้ทุกกรณี
- **สรุป:** แรงขอบปนกันระหว่าง "พื้นหลังสีใกล้ผิว" กับ "เบลอ"; ทางที่น่าลอง: วัดความคมขอบเทียบกับความต่างของสีผิว-พื้นหลัง (แรงขอบ ÷ ขนาดขั้นสี) ด้วยโค้ดทดสอบบนรูปที่เก็บไว้ก่อน — รออนุมัติ

## 2026-11-30 · ตัดสินใจเรื่องมุมฝ่ามือ: คงเกณฑ์ 30° ไว้ก่อน

- **ผู้ใช้:** ยังหามือคนอื่นมาเก็บข้อมูลไม่ได้ → คงเกณฑ์ 30° และตัววัดเดิม ไม่ใส่กฎเสริม; ไม่มีการแก้โค้ด
- **ข้อจำกัดที่ต้องระบุในรายงาน:** มือเอียงจริง 30–35° ผ่านได้ราวครึ่งหนึ่ง, 35–40° ~1 ใน 4, 40–50° ~1 ใน 10, ≥50° จับได้ทุกครั้ง (จากข้อมูลมุมจริง กล้องหลัง มือคนเดียว); มือพลิกแบบ #112 ยังผ่านได้
- **กลับมาทำเมื่อ:** หามือได้ 3–5 คน → เก็บข้อมูลมุมจริง + จุดบนมือ แล้วศึกษาตัววัดใหม่สำหรับเกณฑ์ ~20°

## 2026-11-30 · ศึกษากฎเสริมจากสัดส่วนฝ่ามือ 2D (ผู้ใช้เลือก, วิเคราะห์ข้อมูลเดิม, ไม่แก้โค้ด)

- **รูปมือตรงของผู้ใช้** (108 รูปที่ติดป้าย, [verify_rerun.txt](../build/tilt-wrist-20261130/verify_rerun.txt)): สัดส่วนกว้าง/ยาว กล้องหน้า 0.606–0.698, กล้องหลัง 0.597–0.686; รูปเอียง #111 = 0.602, #112 = 0.591 → **ซ้อนกับรูปตรง** (`133945` ตรงแต่ได้ 0.597) → กฎนี้จับ #112 ไม่ได้โดยไม่ตกรูปตรง
- **จำลองบนข้อมูลมุมจริง** ("ตัววัดเดิม > 30° หรือ สัดส่วน < ต่ำ หรือ > สูง"): ต่ำ 0.57/สูง 0.74 → จับ 40–50° ได้ 68/68 (เดิม 61/68), มือ 0–25° ตกผิด 10/296 (เดิม 4/296); ช่วง 30–40° แทบไม่ดีขึ้น; เกณฑ์แคบกว่านี้ (0.58/0.72) ตกผิด 26/296
- **ความเสี่ยง:** ค่าเกณฑ์มาจากมือคนเดียว คนที่ฝ่ามือแคบหรือกว้างกว่าปกติอาจถูกตีตกทุกครั้ง — ทดสอบไม่ได้ถ้าไม่มีมือคนอื่น
- **ข้อเสนอ:** ยังไม่ใส่กฎเสริม (ได้น้อย: 40–50° จาก 90% → 100% แต่เสี่ยงบล็อกคนมือรูปทรงต่าง); ทุกทางที่เข้มกว่า 30° ต้องมีข้อมูลมือหลายคน

## 2026-11-30 · ศึกษาตัววัดมุมแบบเข้มขึ้น (ผู้ใช้: "ต้องเข้มกว่านี้", วิเคราะห์ข้อมูลเดิม, ไม่แก้โค้ด)

- **แก้ข้อสรุปรอบก่อน:** ที่ประมาณว่า #112 พลิก "~25°" ใช้สูตร cos ตรงๆ ซึ่งผิด — จากข้อมูลมุมจริง (เอียงด้านข้าง) ฝ่ามือในภาพแคบลง**น้อยกว่าสูตรมาก**: สัดส่วนกว้าง/ยาว ค่ากลาง มุมจริง 0–15° = 0.667, 25–35° = 0.650, 35–45° = 0.616, 45–70° = 0.533 (สูตร cos ทำนาย 30° = 0.578) → ค่า 0.591 ของ #112 ตรงกับราว **35–45°** ถ้าใช้ค่าตรงของมือบนโต๊ะ → **มุมจริงของ #112 ยังไม่แน่ชัด (ระหว่าง ~25–45°)**; สาเหตุน่าจะเพราะฝ่ามือไม่แบน (โคนนิ้วเรียงเป็นโค้ง) จุดบนมือเป็นจุดข้อต่อไม่ใช่ผิว
- **สัดส่วน 2D ใช้แยกทิศได้:** เอียงด้านข้าง → ค่าลด, เอนหน้า/หลัง → ค่าเพิ่ม (35–45° ค่ากลาง 0.862) แต่ค่าตรงของแต่ละคนต่างกัน ±0.03 ≈ ±15° → แม่นไม่พอสำหรับเกณฑ์ ~20°
- **ข้อสรุป:** ทั้งตัววัดเดิมและเรขาคณิตง่ายๆ แม่นไม่พอสำหรับเกณฑ์ต่ำกว่า 30°; ทางที่น่าจะได้ผล: (1) โมเดลเล็กที่ฝึกเองจากจุดบนมือทั้ง 21 จุด โดยใช้มุมจริงจากเซนเซอร์ เก็บข้อมูลจากหลายคน (วัน ไม่ใช่ชั่วโมง); (2) ระหว่างนี้เพิ่มกฎเสริมจากสัดส่วน 2D เพื่อจับมือที่เอียงมากที่ตัววัดเดิมพลาด (ไม่ทำให้เกณฑ์เข้มถึง 20°) — รอผู้ใช้เลือก

## 2026-11-30 · ศึกษามือเอียงผ่านผิด #112 (รันตรวจซ้ำบนเครื่อง + จำลอง, ไม่แก้โค้ด)

- **รันตรวจรูปที่เก็บซ้ำ** (โค้ดทดสอบเดิม + log `HandTiltStudy mode=verify`, [verify_rerun.txt](../build/tilt-wrist-20261130/verify_rerun.txt)): #112 (`134358`) ตัววัดเดิม 7.7°; สัดส่วนกว้าง/ยาวฝ่ามือในภาพ 2D = 0.591 เทียบรูปตรงของมือเดียวกัน 0.61–0.70 (กล้องหลัง 0.597–0.669) → ฝ่ามือในภาพแคบลงแค่ ~10% ≈ **พลิกจริงราว 25°** (ประมาณจากสัดส่วนรูปตรง ~0.66, ไม่ได้วัดตรง) — ต่ำกว่าเกณฑ์ 30° อยู่แล้ว; #111 (`134340`) 0.602 ≈ 24°
- **ที่ผมกะด้วยตา 40–50° ก่อนหน้านี้สูงเกินจริง** (แก้ข้อสรุปเดิม); ตัววัดอ่านต่ำ (~8° vs ~25°) แต่การตัดสินที่เกณฑ์ 30° ออกมาเหมือนกัน
- **ลดเกณฑ์ไม่ได้ด้วยตัววัดเดิม** (จำลองจาก 651 เฟรมที่มีมุมจริง, [live_log.txt](../build/tilt-study-20261130/live_log.txt)): เกณฑ์ 25° → มือตรง (<20°) ตกผิด 22%, เอียง ≥30° ผ่านผิด 15%; เกณฑ์ 20° → ตกผิด 62%; ค่ากลางของ 3–5 เฟรมไม่ช่วย (ความคลาดเป็นแบบตามท่า ไม่ใช่สั่นแบบสุ่ม); log `w3`/`l3` ปัดเป็น 2 ตำแหน่งจึงใช้ดูสัดส่วน 3D ไม่ได้ (`ratioTilt` คำนวณจากค่าเต็ม)
- **ต้องตัดสินใจ:** มุมที่ยอมรับได้ (มือ #112 ราว 25° ควรผ่านหรือไม่) — ถ้าต้องเข้มกว่า 30° ต้องศึกษาตัววัดใหม่ทั้งชุด

## 2026-11-30 · วัดผลขั้น 1 ด้วยป้ายของผู้ใช้ (14 รูป, ไม่แก้โค้ด)

- **ข้อมูล:** รูปรอบทดสอบขั้น 1 (13:34–13:44) #99–#112 ([manifest.csv](../build/parallel-tilt-20261130/manifest.csv), [labels.csv](../build/parallel-tilt-20261130/labels.csv)); ผู้ใช้ติดป้าย: เบลอ #108; "ชัดแต่เอียง" #111, #112; ที่เหลือชัด
- **เบลอ:** กล้องหน้า 0/9, กล้องหลัง 1/5 (#108, แอปตกถูก) — รอบนี้ถือนิ่งตามปกติ เทียบตรงกับรอบก่อนที่ตั้งใจขยับไม่ได้ → สัญญาณดี แต่ยังไม่ใช่ข้อสรุป; **ยังไม่ทำขั้น 2**
- **ตกผิดเพราะขอบนิ้ว:** รูปชัดกล้องหน้า 5/9 (#99, 101, 102, 103, 104) ตก "วัดขอบนิ้วชัดได้ 2 จาก 4 นิ้ว" — ทุกรูปพื้นหลังเป็นผนังสีอ่อนตรงมุมห้อง
- **มือเอียงผ่านผิด (ยืนยันด้วยป้าย):** #112 (`134358`, แอปวัดได้ 6.6°) ผู้ใช้ว่า "ชัดแต่เอียง" แต่แอปบันทึก; #111 ตกด้วยเหตุผลความชัด ไม่ใช่มุม
- **ทดสอบพลิกข้อมือด้วยของหนุน:** พักไว้ (ผู้ใช้ไม่มีหนังสือหนุน)

## 2026-11-30 · log มุมจริงจากเซ็นเซอร์ + ทดสอบเอียงโทรศัพท์เหนือมือราบ (ผู้ใช้อนุมัติ, Codex เขียน, รุ่นทดสอบเท่านั้น)

- **สิ่งที่แก้** ([TASK](project/codex/TASK_2026-11-30_tilt_study_log.md), สำรอง `rollback/before-tilt-study-log-20261130/`): ไฟล์ใหม่ [DebugGravity.kt](../app/src/main/java/com/example/facehandscanner/camera/DebugGravity.kt) (มุมแกนกล้องกับแนวดิ่งจากเซนเซอร์แรงโน้มถ่วง); `HandCameraPreview.kt` ลงทะเบียน/ยกเลิกเซนเซอร์ใน `DisposableEffect`; `HandFrameAnalyzer.kt` log `HandTiltStudy` ต่อมือ (live/verify): มุมจริง, ตัววัดเดิม, `ratioTilt` (สัดส่วนกว้าง/ยาว 2D เทียบ 3D), `imageZTilt`; ทั้งหมด DEBUG + `runCatching`; unit test + compile Release + build ผ่าน
- **ทดสอบ** ([live_log.txt](../build/tilt-study-20261130/live_log.txt)): ผู้ใช้วางมือหงายราบบนโต๊ะ เอียงโทรศัพท์ (กล้องหลัง) หลายทิศ → 651 เฟรมมีมุมจริง; ไม่มี crash
- **ตัววัดเดิมเทียบมุมจริง (กรณีเอียงทั้งมือแบบแข็ง):** ผิดเฉลี่ย 8°; จริง 0–30° อ่านเกิน 30 แค่ 12/400 เฟรม (3%); จริง 30–35° อ่านเกิน 30 = 53%; 35–40° = 76%; 40–50° = 90%; ≥50° = 100% → **ใช้ได้พอประมาณ แต่สั่น ±10° ต่อเฟรม และอ่านต่ำช่วง 30–45°**
- **ตัววัดทางเลือกแย่กว่า:** `ratioTilt` จริง 40–50 ได้ค่ากลาง 19.1, `imageZTilt` 26.1 → ตัดทิ้ง
- **ยังไม่ตรงกับกรณีพลิกข้อมือจริง** (รูป `134358` วัดได้ 6.6° แต่ดูด้วยตาเหมือน 40–50°): อาจเพราะการพลิกข้อมือเปลี่ยนรูปทรงมือ หรือที่กะด้วยตาเกินจริง — ยังไม่ทราบ; เสนอทดสอบพลิกข้อมือด้วยมุมจริง (หนุนสันมือด้วยหนังสือรู้ความสูง ถือโทรศัพท์ขนานโต๊ะ)

## 2026-11-30 · ศึกษาตัววัดมุมฝ่ามือ (อ่านโค้ด + เอกสาร, ยังไม่แก้)

- **วิธีปัจจุบัน** ([HandPalmAngleRules.kt](../app/src/main/java/com/example/facehandscanner/camera/HandPalmAngleRules.kt), `HandFacingRules.measure`, `HandPalmPlane.normalZ`): หาระนาบฝ่ามือจาก world landmarks จุด 0/5/9/13/17 แล้วใช้มุมระหว่างแนวตั้งฉากฝ่ามือกับแกนกล้อง (เกณฑ์ 30°, โปรไฟล์ `estimated_total_tilt_30_trial_v2` — ระบุในโค้ดเองว่า "ไม่ใช่มุมที่สอบเทียบแล้ว")
- **ทำไมอาจอ่านต่ำ:** ความลึก (z) ของ world landmarks เป็นค่าที่โมเดลเดาจากภาพ 2 มิติภาพเดียว เอกสารบอกแค่หน่วยเมตรและจุดกำเนิดที่กลางมือ ไม่ได้บอกความแม่น ([Hand Landmarker](https://developers.google.com/edge/mediapipe/solutions/vision/hand_landmarker), [Android guide](https://ai.google.dev/edge/mediapipe/solutions/vision/hand_landmarker/android)) — ถ้าโมเดล "แบน" ความลึก มุมจะออกมาต่ำ (สมมติฐาน ยังไม่พิสูจน์)
- **ยังไม่มีมุมจริงให้เทียบ** — รูปที่มีบอกได้แค่ด้วยตา
- **เสนอ:** สร้างมุมจริงจากเซนเซอร์แรงโน้มถ่วงของโทรศัพท์ (วางฝ่ามือราบบนโต๊ะ เอียงโทรศัพท์หลายมุม → มุมกล้องกับแนวดิ่ง = มุมเอียงจริง) แล้ว log คู่กับตัววัดเดิมและตัววัดทางเลือก (สัดส่วนกว้าง/ยาวของฝ่ามือในภาพ 2 มิติเทียบกับสัดส่วน 3 มิติ, ระนาบจาก z ของ image landmarks) เฉพาะรุ่นทดสอบ — รออนุมัติ

## 2026-11-30 · ย่นช่วงว่างขั้น 1: เช็กมุมพร้อมกับถ่าย (ผู้ใช้อนุมัติ, Codex เขียน)

- **สิ่งที่แก้** ([TASK](project/codex/TASK_2026-11-30_parallel_tilt_check.md), สำรอง `rollback/before-parallel-tilt-check-20261130/`): [HandCameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/HandCameraPreview.kt) `takeVerifiedPicture()` สั่งถ่ายทันทีและเช็กมุมจากภาพพรีวิวพร้อมกัน; รอทั้งสองผลบน main thread (มาก่อนหลังได้ทั้งสองแบบ); มุมเกิน → ลบ JPEG ไม่ส่งตรวจ `finishCapture(PALM_TILTED, notifyFailure=false)` เหมือนเดิม; ไม่แตะ `Camera2FaceCamera.kt`/หน้าใบหน้า; ตรวจโค้ดพบ `shoot()` อยู่ใน try เดียวกับการส่งงาน (อาจถ่ายซ้ำ/คืนภาพที่ยังใช้) → Fix 1 ย้ายออกนอก try
- **ทดสอบ:** unit test + compile Release + build ผ่าน; Tecno ([live_log.txt](../build/parallel-tilt-20261130/live_log.txt)) 16 ครั้ง ไม่มี crash; เช็กมุม 149–262 ms `parallel=true`; **ช่วงว่าง (เฟรมสุดท้าย→รับแสง) กล้องหน้า 634–701 ms** (เดิมส่วนใหญ่ 800–900, สูงสุด 1,235); กล้องหลัง 635–902 ms
- **พบปัญหาใหม่ (สำคัญ): ตัววัดมุมอ่านการพลิกข้อมือได้ต่ำมาก** — ผู้ใช้ตั้งใจเอียงมือ กล้องหลัง ภาพตอนเล็ง 423 เฟรมเกิน 30° แค่ 3 เฟรม (สูงสุด 37°); รูปที่บันทึกผ่าน `134358` (วัดได้ 6.6°) และ `134340` (7.8°, ตกเพราะไม่ชัด) ดูด้วยตาเป็นมือพลิกข้างชัดเจน (ประมาณ 40–50°, ไม่ได้วัด) ([tilt_sheet.jpg](../build/parallel-tilt-20261130/kept/tilt_sheet.jpg)) → มือเอียงถูกบันทึกได้
- **ยังไม่ได้ทำ:** ขั้น 2 (วัดแสงล่วงหน้า); ศึกษาตัววัดมุม; Tecno ยังเป็นรุ่นทดสอบ

## 2026-11-30 · ศึกษาช่วงว่างก่อนถ่ายมือ ~0.9 วิ (อ่าน log + โค้ด + เอกสาร, ยังไม่แก้)

- **ช่วงว่างแยกเป็นขั้น** ([live_log.txt](../build/hand-shot-motion-20261130/live_log.txt), 31 รูป): เฟรมแสดง→ผลตรวจเฟรม ~0.13 วิ; เช็กมุมก่อนถ่าย 0.15–0.26 วิ; **AE precapture** (`photo_metering_done`) 247–302 ms (1 ครั้ง 498); สั่งถ่าย→กล้องรับแสงจริง ~0.2 วิ (ประมาณจาก `f2AgeMs`, ยังไม่วัดตรง); รับแสง→JPEG มาถึง ~0.07 วิ
- **โค้ด** ([Camera2FaceCamera.kt](../app/src/main/java/com/example/facehandscanner/camera/Camera2FaceCamera.kt) `startPhoto`): ทุกการถ่ายยิง `CONTROL_AE_PRECAPTURE_TRIGGER_START` แล้วรอ AE เสร็จก่อน `captureStill`; ไฟล์นี้ใช้ทั้งหน้าใบหน้าและหน้ามือ
- **เอกสาร:** อุปกรณ์ระดับ LIMITED ขึ้นไปควรใช้ precapture เพื่อล็อกค่าแสงก่อนถ่ายภาพนิ่ง และควรรอให้ AE อยู่ในสถานะ CONVERGED/LOCKED ก่อนส่งคำขอถ่าย ([CaptureRequest](https://developer.android.com/reference/android/hardware/camera2/CaptureRequest), [NDK Camera](https://developer.android.com/ndk/reference/group/camera)) → ไม่ควรตัด precapture ทิ้ง; Android มีแนวทาง "ใช้จอเป็นไฟ" สำหรับกล้องหน้า ([Screen flash](https://developer.android.com/media/camera/camera2/screen-flash-implementation-guidelines))
- **ทางเลือกที่เสนอ (เฉพาะหน้ามือ):** (1) เช็กมุมพร้อมกับ precapture (−0.15–0.26 วิ); (2) เริ่ม precapture ล่วงหน้าช่วงท้ายของการค้างนิ่ง 2 วิ แล้วส่งคำขอถ่ายทันทีที่ค้างครบ (−0.25–0.3 วิ); คาดช่วงว่าง ~0.9 → ~0.35–0.45 วิ (ประมาณ, ยังไม่วัด); วัดผลด้วย log `HandShotMotion` + ชุดรูปติดป้าย; ถ้ายังเบลอ ค่อยเพิ่มการเทียบภาพพรีวิวก่อน/หลังถ่าย — รออนุมัติ

## 2026-11-30 · log ความเร็วมือก่อนชัตเตอร์ + ชุดที่ 3 (30 รูป) (ผู้ใช้อนุมัติ, Codex เขียน, รุ่นทดสอบเท่านั้น)

- **สิ่งที่แก้** ([TASK](project/codex/TASK_2026-11-30_hand_shot_motion_log.md), สำรอง `rollback/before-hand-shot-motion-log-20261130/`): [HandCameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/HandCameraPreview.kt) เก็บ 6 เฟรมสดล่าสุด (จุด 0/5/9/13/17, ความกว้างฝ่ามือ, เวลาเฟรมจาก `SurfaceTexture.timestamp`) แล้ว log `HandShotMotion` 1 บรรทัดต่อรูป (อายุเฟรมเทียบเวลารับแสงจริง `image.timestamp`, ความเร็วต่อ 100 ms); ทุกบรรทัดเฉพาะ DEBUG + `runCatching`; unit test + compile Release + build ผ่าน
- **ชุดที่ 3** ([live_log.txt](../build/hand-shot-motion-20261130/live_log.txt), [labels.csv](../build/hand-shot-motion-20261130/labels.csv)): 30 รูป (#69–#98), ผู้ใช้ติดป้ายเบลอ #71, 73, 80, 81, 82, 83, 86, 89, 90, 91; ไม่มี crash
- **ผล 1 — ช่องว่างจริง:** เฟรมสดสุดท้ายที่แอปเช็กมือ อยู่ก่อนกล้องรับแสงจริง **0.77–1.24 วิ** (ส่วนใหญ่ ~0.8) ไม่ใช่ 0.3–0.5 ตามที่ประมาณ
- **ผล 2 — ความเร็วก่อนชัตเตอร์แยกเบลอไม่ได้:** เบลอ 0.012–0.114 vs ชัด 0.005–0.062 (ฝ่ามือ/100 ms); รูปเบลอ #82 #83 #86 มือแทบไม่ขยับในเฟรมสุดท้าย → ขยับในช่วงว่าง 0.8 วิหลังเช็ก
- **ผล 3 — ผ่านผิดเพิ่ม 2:** #71, #73 (กล้องหน้า) เบลอแต่แอปบันทึก; ชัดแต่ตก 3 (#88, #95, #98 กล้องหลัง)
- **ข้อสรุป:** ต้องวัดการขยับ "ตรงช่วงรับแสง" หรือย่นช่วงว่าง ไม่ใช่วัดก่อนหน้า — เสนอ: เทียบภาพพรีวิวก่อน/หลังเวลารับแสง (ไม่ใช้โมเดล) และย่นขั้นตอนก่อนถ่าย — ยังไม่ได้ศึกษา

## 2026-11-30 · ศึกษากันเบลอตอนถ่าย (อ่าน log + ข้อมูลกล้อง + เอกสาร, ยังไม่แก้)

- **ช่องว่างระหว่าง "มือนิ่ง" กับ "ถ่ายจริง"** ([live_log.txt](../build/palm-sharpness-set2-20261130/live_log.txt)): ตัวเช็กนิ่งผ่าน → เช็กมุมก่อนถ่าย 147–258 ms → สั่งถ่าย → JPEG มาถึง 549–578 ms; ไม่มีเวลาเปิดรับแสงจริงใน log (ประมาณ 0.3–0.5 วิหลังเฟรมที่เช็กนิ่ง, ยังไม่ยืนยัน)
- **ถ้าถ่ายหลายภาพแล้วเลือก:** ทดสอบจากรูปคนละช็อตที่ห่างกัน ≤90 วิ กล้องเดียวกัน 85 คู่ (ชัด vs เบลอ) ตัววัดที่ดีสุด (`prodVar`) เรียงชัด > เบลอถูก 77.6% → หลักฐานยังอ่อน (ยังไม่ใช่ภาพต่อเนื่องจริง 33 ms)
- **ความสามารถกล้อง Tecno** ([media_camera.txt](../build/hand-right-blur-20261130/media_camera.txt)): ทั้งสองกล้องมี `BURST_CAPTURE` และรองรับคีย์ `CONTROL_ENABLE_ZSL` (ตามเอกสาร [CameraMetadata](https://developer.android.com/reference/android/hardware/camera2/CameraMetadata), [CaptureRequest](https://developer.android.com/reference/android/hardware/camera2/CaptureRequest)) — แต่ไม่ใช่ทุกเครื่องมี จึงใช้เป็นตัวเสริมได้เท่านั้น
- **ทางเลือกที่เสนอ:** (A) เช็กความเร็วมือจาก 2–3 เฟรมสุดท้ายก่อนถ่าย; (B) ลดช่องว่างโดยเช็กมุมพร้อมกับสั่งถ่าย (+ ZSL ถ้าเครื่องรองรับ); (C) ถ่ายหลายภาพแล้วเลือก; (D) เพิ่มแสง (จอเป็นไฟ/ไฟฉาย) — แนะนำ A+B โดยเริ่มจากเก็บ log ความเร็วมือ (เฉพาะรุ่นทดสอบ) รออนุมัติ

## 2026-11-30 · ตัววัดแบบดูทิศ/แบ่งช่อง + รูปชุดสอง 26 รูป (โค้ดทดสอบ, Tecno, ไม่แตะ production)

- **สิ่งที่เพิ่ม** (Step 2 ใน [TASK](project/codex/TASK_2026-11-30_palm_sharpness_study.md)): ความต่าง 4 ทิศ, อัตราทิศต่ำสุด/สูงสุด, ทิศต่ำสุดหาร std², ค่า percentile ของช่อง 6x6 (Laplacian, Laplacian/std², ทิศต่ำสุด/std²) ที่ grid 192 และขนาดจริง; รันบนเครื่องโดยเปิดหน้าแอปค้าง ผ่าน 68/68 ([palm_sharpness_study.csv](../build/palm-sharpness-set2-20261130/palm_sharpness_study.csv))
- **ชุดสอง:** 26 รูป (หน้า 11, หลัง 15) ([manifest.csv](../build/palm-sharpness-set2-20261130/manifest.csv)); ผู้ใช้ติดป้ายเบลอ #46, 49, 50, 51, 52, 67 ([labels.csv](../build/palm-sharpness-set2-20261130/labels.csv)) — #67 เป็นรูปเบลอกล้องหลังรูปแรก
- **รวม 68 รูป (เบลอ 13, ชัด 55) เทียบแอปปัจจุบัน:** เบลอตก 12 ผ่าน 1 (#16); ชัดผ่าน 36, ชัดตกเพราะความชัด 17 (ลายฝ่ามือ 14, ขอบนิ้ว 3), ตกเหตุอื่น 2
- **ตัววัดใหม่ไม่ช่วย:** กล้องหน้า (เบลอ 12) ถ้าตั้งให้เบลอตกหมด ตัวที่ดีที่สุด (`native_dirMinNorm`) ตกรูปชัด 12/26; รวมทุกกล้อง ตัวที่ดีที่สุดตกรูปชัด 28/55 → ไม่มีตัวไหนดีกว่าตัวตรวจปัจจุบัน; กล้องหลังมีรูปเบลอแค่ 1 สรุปไม่ได้
- **สรุป:** ค่าความคมต่างกันมากระหว่างแสง/มือ/กล้อง จนเกณฑ์เดียวแยกไม่ได้; เสนอเปลี่ยนแนวทางเป็น "กันไม่ให้ถ่ายตอนมือขยับ" + "ถ่ายหลายภาพแล้วเลือกภาพคมสุดจากภาพชุดเดียวกัน" (เทียบในฉากเดียวกันตัดผลของแสง/มือออก) — ยังไม่ได้ศึกษา

## 2026-11-30 · โค้ดทดสอบวัดความคมฝ่ามือบนเครื่อง (ผู้ใช้อนุมัติ, Codex เขียน, ไม่แตะ production)

- **สิ่งที่เพิ่ม** ([TASK](project/codex/TASK_2026-11-30_palm_sharpness_study.md)): [PalmSharpnessStudyDeviceTest.kt](../app/src/androidTestDebug/java/com/example/facehandscanner/camera/PalmSharpnessStudyDeviceTest.kt) อ่านรูปใน `hand_rejected`/`hand_debug_saved` เตรียมภาพแบบเดียวกับ production หาจุดมือด้วย `verifyForCapture` วัดความคมในพื้นที่ฝ่ามือเดียวกับ `PalmDetailQuality` ที่ 96/192/384/ขนาดจริง (lapVar, tenengrad, ความต่างเฉลี่ย, std, ค่าหารด้วย std², fineMid) + ค่า production → CSV; Fix 1: แก้ชนิดผลของ `submit` (Codex)
- **ปัญหาระหว่างรัน:** รอบแรกค้างที่รูป 8 เพราะระบบแช่แข็งโปรเซส (`do_freezer_trap` ทุกเธรด) เมื่อไม่มีหน้าจอแอปเปิด → รันใหม่โดยเปิดหน้าแอปหลังเริ่ม 6 วิ (แบบเดียวกับสคริปต์ replay) ผ่าน 42/42 ([palm_sharpness_study.csv](../build/palm-sharpness-set-20261130/palm_sharpness_study.csv))
- **ผล (กล้องหน้า 27 รูป เบลอ 7):** ไม่มีตัววัดไหนแยกได้ — ตัวที่ดีสุด (`prodRelative`) ถ้าตั้งให้รูปเบลอตกครบ 7 จะตีตกรูปชัด 4/20 และไม่มีระยะห่าง (รูปชัดถัดไปสูงกว่าแค่ 2%); ค่าไม่หาร std (lapVar, tenengrad) แย่กว่า (ตกผิด 16/20); #16 ซ้อนกับรูปชัด #14 #15 #18 ทุกตัววัด
- **ข้อสังเกต:** ฝ่ามือกว้างแค่ ~210–255 px ในภาพ 1200x1600 (กล้องหน้า) ลายเส้นจึงกว้างไม่กี่พิกเซล; รูปเบลอส่วนใหญ่เป็นเบลอจากการขยับ (มีทิศทาง) แต่ตัววัดทั้งหมดไม่ดูทิศ; กล้องหลังยังไม่มีรูปเบลอเลย
- **ยังไม่ได้แก้ production**; เสนอขั้นต่อไป: เพิ่มตัววัดแบบดูทิศ + ดูเฉพาะส่วนที่คมที่สุดของฝ่ามือ และเก็บรูปเบลอเพิ่ม

## 2026-11-30 · ชุดรูปฝ่ามือ 42 รูป + ผู้ใช้ติดป้ายชัด/เบลอ (รุ่นทดสอบ, Tecno, ไม่แก้โค้ด)

- **ทำ:** ผู้ใช้ถ่าย 34 รูป (กล้องหน้า 20, หลัง 14) + 8 รูปจากรอบก่อน = 42 ([manifest.csv](../build/palm-sharpness-set-20261130/manifest.csv), [live_log.txt](../build/palm-sharpness-set-20261130/live_log.txt)); แผ่นติดป้ายไม่บอกผลแอป `label_sheet_1..7.jpg`; ผู้ใช้ติดป้ายเบลอ #3, 4, 7, 11, 16, 17, 27 ที่เหลือชัด ([labels.csv](../build/palm-sharpness-set-20261130/labels.csv))
- **แสง:** หลอดไฟอยู่เหนือศีรษะ; กล้องหน้า 30 ms ISO 786–928 ทุกรูป, กล้องหลัง 20 ms ISO 1,300–1,900 → ชุด "ใกล้แสง" แทบไม่ต่างจาก "ในห้อง"
- **เทียบกับผลแอป:** ถูก 27 (ชัดผ่าน 21, เบลอตก 6); **ผ่านผิด 1** (#16 มือซ้ายกล้องหน้า — แบบเดียวกับ `left_0e65a64f`); **ตกผิด 12** (ผู้ใช้ว่าชัดแต่แอปตกเพราะลายฝ่ามือ 10: #5, 6, 19, 20, 21, 22, 24, 26, 38, 40 และขอบนิ้ว 2: #33, 34); #1, #30 ตกด้วยเหตุผลอื่น (ตำแหน่ง/ท่า)
- **ค่า variance ของตัววัดเดิม (96x96) ซ้อนกันทั้งหมด:** เบลอ 0.90–2.62 (#16 = 2.62) vs ชัด 1.34–11.7 (8 รูปชัดต่ำกว่าเกณฑ์ 2.00) → ตัววัดเดิมผิดทั้งสองทาง
- **ขั้นต่อไป (รออนุมัติ):** โค้ดทดสอบบนเครื่อง (ไม่แตะ production) ใช้จุดมือของแอปเองหาฝ่ามือในรูปที่เก็บ แล้ววัดความคมหลายวิธีที่ความละเอียดสูง ส่งออก CSV ให้เทียบกับป้าย

## 2026-11-30 · รุ่นทดสอบเก็บรูปมือที่ถ่าย (ผู้ใช้อนุมัติขั้นแรก, Codex เขียน)

- **สิ่งที่แก้** ([TASK](project/codex/TASK_2026-11-30_hand_debug_photos.md), สำรอง `rollback/before-hand-debug-photos-20261130/`): ไฟล์ใหม่ [HandDebugPhotos.kt](../app/src/main/java/com/example/facehandscanner/camera/HandDebugPhotos.kt); [HandCameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/HandCameraPreview.kt) คัดลอก JPEG จากกล้องก่อนส่งตัวตรวจ (ตัวตรวจลบภาพ) → ไม่ผ่านเก็บ `files/hand_rejected`, ผ่านเก็บ `files/hand_debug_saved` พร้อม .txt เหตุผล, ชื่อไฟล์มีกล้องหน้า/หลัง, โฟลเดอร์ละไม่เกิน 60 รูป; ทุกทางเฉพาะ `BuildConfig.DEBUG` และไม่ throw
- **หมายเหตุ:** Codex ย้ายที่ติดตั้ง → ใช้ `OpenAI.Codex_26.1120.6357.0_x64__2p2nqsd0c76g0` (codex-cli 0.171.0-alpha.13.2)
- **ทดสอบ:** unit test + compile Release + build debug ผ่าน; Tecno ([live_log.txt](../build/hand-debug-photos-20261130/live_log.txt)): เก็บรูปไม่ผ่าน 12 ไฟล์ (6 คู่ jpg+txt) เปิดได้จริง เหตุผลถูก ([ตัวอย่าง](../build/hand-debug-photos-20261130/kept/20261130_103208_430_front_rot270.jpg)); รูปผ่าน 10:34:24 เก็บใน `hand_debug_saved` ("saved side=RIGHT"); ไม่มี crash
- **ยังไม่ได้ทำ:** เก็บรูปชุดใหญ่ + ผู้ใช้ติดป้าย; Tecno ยังเป็นรุ่นทดสอบ

## 2026-11-30 · ศึกษากันรูปฝ่ามือเบลอผ่านผิด (อ่านโค้ด + log, ยังไม่แก้)

- **มีตัวตรวจลายฝ่ามืออยู่แล้ว** ([PalmDetailQuality.kt](../app/src/main/java/com/example/facehandscanner/camera/PalmDetailQuality.kt), เรียกจาก `HandImageQualityRules.assessInternal` ก่อนตรวจขอบนิ้ว): ย่อพื้นที่ฝ่ามือเหลือ **96x96** แล้ววัด variance ≥ 2.00 และ relativeDetail ≥ 0.0065
- **ทำไมรูปเบลอผ่าน** ([live_log2.txt](../build/hand-right-blur-20261130/live_log2.txt) บรรทัด `PalmDetail`): รูปเบลอ `left_0e65a64f` variance 2.74 relativeDetail 0.030 — สูงกว่ารูปชัดมือขวาหลายรูป (variance 2.13 / 2.47 / 2.57); มือซ้ายรูปชัด 3.39 / 0.030 → ที่ 96x96 ลายเส้นละเอียดหายไปแล้ว ค่าจึงแยกเบลอกับชัดไม่ได้; **ปรับเกณฑ์เดิมไม่ได้** (ถ้าตั้งให้รูปเบลอตก รูปชัดก็ตกด้วย)
- **แนวทางที่เสนอ:** วัดความชัดที่ความละเอียดสูงกว่า (เช่น ฝ่ามือ 384 px) ด้วยตัววัดโฟกัสมาตรฐาน (เทียบตัววัดหลายแบบ: [Pertuz et al. 2013](https://portal.mardi4nfdi.de/wiki/Publication:1951256)) ตั้งเกณฑ์จากรูปที่ผู้ใช้ติดป้าย; ต้องเก็บรูปที่ไม่ผ่านในรุ่นทดสอบก่อน (หน้ามือไม่เก็บรูปตั้งแต่ C10)
- **รอผู้ใช้อนุมัติ** ขั้นแรก: ให้รุ่นทดสอบเก็บรูปมือที่ไม่ผ่าน (Codex เขียน, Release ไม่เปลี่ยน)

## 2026-11-30 · ทดสอบแยกสาเหตุมือขวาเบลอ รอบ 2 (รุ่นทดสอบ, Tecno, ไม่แก้โค้ด)

- **ทำ:** ผู้ใช้ถ่ายกล้องหน้า 3 ชุด เปิดหน้าถ่ายใหม่ทุกรูป ([live_log2.txt](../build/hand-right-blur-20261130/live_log2.txt)); ดึงรูปที่บันทึก 10 รูปมาดู ([palms_sheet.jpg](../build/hand-right-blur-20261130/photos2/palms_sheet.jpg), [crop_5_6_2.jpg](../build/hand-right-blur-20261130/photos2/crop_5_6_2.jpg))
- **อัตราผ่าน (จำนวนกดถ่าย):** ขวาถือ 4/7; ซ้ายถือ 2/7; ขวาวางนิ่ง 4/5–4/7 (2 ครั้งแรกตอน 10:01:13–22 ไม่แน่ชัดว่าเป็นชุดซ้ายหรือชุดวางนิ่ง — ISO เปลี่ยนเป็น 769/825 ตอนจัดวางโทรศัพท์) → **วางโทรศัพท์นิ่งแล้วยังไม่ผ่านอยู่** การสั่นของโทรศัพท์จึงไม่ใช่สาเหตุเดียว
- **ค่าแสงทุกรูป:** 30 ms ISO 928 (เต็มเพดานของ 30 fps) → มือที่ยกลอยไว้ขยับนิดเดียวก็เบลอ และ ISO สูงทำให้ระบบลดสัญญาณรบกวนลบลายเส้นจาง
- **พบผ่านผิด (สำคัญ):** รูปมือซ้ายรูปแรก (09:59:51, `left_0e65a64f`) ผู้ใช้บอกว่าไม่ชัด — ดูรูปแล้วลายฝ่ามือนุ่มทั้งฝ่ามือจริง แต่ผ่าน เพราะตรวจความชัดจากขอบนิ้วกับพื้นหลัง (แรงขอบ 24/12.5/17/17 ≥ เกณฑ์ 12, `HandImageQuality` `MIN_CLEAR_EDGE_STRENGTH`) ไม่ได้ตรวจลายเส้นบนฝ่ามือในภาพที่บันทึก
- **ยังไม่ได้ทำ:** Tecno ยังเป็นรุ่นทดสอบ; ยังไม่ได้แก้

## 2026-11-30 · ทดสอบแยกสาเหตุมือขวาเบลอ รอบ 1 (รุ่นทดสอบ, Tecno, ไม่แก้โค้ด)

- **ทำ:** ลงรุ่นทดสอบ (`app-debug.apk` arm64, โค้ดเดียวกับ Release วันนี้); ผู้ใช้ถ่ายกล้องหน้า 3 ชุด ([live_log.txt](../build/hand-right-blur-20261130/live_log.txt))
- **ได้ข้อมูลน้อยกว่าที่วางแผน:** log มีแค่ 3 รูป (ชุดละ 1 รูป: ขวาถือ 09:49:11, ซ้ายถือ 09:49:37, ขวาวางนิ่ง 09:50:14) ผ่านทั้ง 3 รูป แรงขอบนิ้ว 15–32 กว้าง 3 px
- **ค่าแสงทั้ง 3 รูป:** เปิดรับแสง 30.0 ms ISO 928 (ช่วง 30–30 fps) → แสงในห้องน้อย กล้องเปิดรับแสงนานสุดที่ทำได้แล้ว และ ISO สูง → ช่วง 30 ms ที่มือหรือโทรศัพท์ขยับนิดเดียวก็เบลอได้ (สนับสนุนสมมติฐานสั่น แต่ยังไม่พิสูจน์)
- **ยังไม่ได้ทดสอบ:** ชุดละ 5 รูปตามแผน; Tecno ยังเป็นรุ่นทดสอบ

## 2026-11-30 · ศึกษามือขวากล้องหน้าเบลอ (อ่าน log + โค้ด + ค่ากล้อง, ยังไม่แก้)

- **กล้องหน้า Tecno เป็นเลนส์โฟกัสคงที่** ([media_camera.txt](../build/hand-right-blur-20261130/media_camera.txt)): `afAvailableModes=[OFF]`, `minimumFocusDistance=0` (ตามเอกสาร 0 = fixed focus, [CameraCharacteristics](https://developer.android.com/reference/kotlin/android/hardware/camera2/CameraCharacteristics)); ไม่มีกันสั่น (OIS=0); หน้ามือใช้ช่วง 30–30 fps → เปิดรับแสงได้ไม่เกิน ~33 ms
- **ตัวเช็กมือนิ่ง** ([HandCaptureMotionGate.kt](../app/src/main/java/com/example/facehandscanner/camera/HandCaptureMotionGate.kt)): ดูแค่ว่าจุดมือไม่เลื่อนเกิน 6% ของภาพจากจุดเริ่มใน 2 วิ (ตรวจทุก ~130 ms) ไม่ได้ดูความเร็วตอนกดถ่าย → มือสั่นเร็ว ๆ แล้วกลับที่เดิมยังผ่านได้
- **ข้อมูลที่ขาด:** ค่าเวลาเปิดรับแสง/ISO และรูปที่ไม่ผ่าน มีแค่ในรุ่นทดสอบ (`CameraMeteringLog` เปิดเฉพาะ DEBUG) — log Release วันนี้ไม่มี
- **สมมติฐาน (ยังไม่ยืนยัน):** (1) เบลอจากการสั่น — ถ่ายมือขวาต้องถือโทรศัพท์มือซ้าย, ไม่ผ่านแบบสลับกับผ่าน (ถ้าเป็นโฟกัสน่าจะไม่ผ่านต่อเนื่อง) → น่าจะเป็นมากกว่า; (2) มืออยู่ใกล้เกินระยะชัดของเลนส์โฟกัสคงที่
- **เสนอทดสอบแยกสาเหตุ:** รุ่นทดสอบ (เก็บรูป + ค่าแสง) กล้องหน้า มือขวาถือปกติ 5, มือซ้าย 5, มือขวาวางโทรศัพท์พิงนิ่ง 5 — รอผู้ใช้อนุมัติ

## 2026-11-30 · ทดสอบมือเอียงเกิน 30° + มือขวากล้องหน้า (Release, Tecno, ไม่แก้โค้ด)

- **ทำ:** ผู้ใช้ถ่ายบน Tecno รุ่น Release ([live_log.txt](../build/hand-tilt-right-20261130/live_log.txt)) 2 ชุด: กล้องหลังเอียงฝ่ามือระหว่างนับถอยหลัง 3 ครั้ง และกล้องหน้ามือขวาถ่ายปกติ 6 ครั้ง
- **มือเอียง ทดสอบไม่ถึงกรณีที่ต้องการ:** มุมตอนเช็กก่อนกดถ่ายวัดได้ 22.5 / 25.6 / 17.2° (ไม่เกิน 30) จึงถ่ายทั้ง 3 ครั้ง
  - ภาพถ่ายไม่ผ่านทั้ง 3 รูป แต่ไม่ใช่เพราะมุม: แยกข้างมือไม่ได้ (`UNKNOWN_SIDE`) 2 รูป, คุณภาพไม่แน่ใจ (`QUALITY_UNCERTAIN`) 1 รูป
  - ตอนเล็ง มุมเกิน 30° แค่ 2 จาก 254 เฟรม (สูงสุด 35°)
  - **ข้อสงสัย (ยังไม่ยืนยัน):** แยกข้างมือไม่ได้ แปลว่ามือน่าจะเอียงมากจริง แต่ตัวประมาณมุมอ่านได้แค่ 17–26° → อาจอ่านมุมต่ำกว่าจริง หรือผู้ใช้เอียงไม่ถึง 30°; Release ไม่เก็บรูปจึงตรวจไม่ได้
- **มือขวากล้องหน้า ผ่าน 2/6:** ภาพไม่ชัด (`IMAGE_UNCLEAR`) 3, คุณภาพไม่แน่ใจ 1
  - ภาพที่ไม่ผ่าน: แรงขอบนิ้ว 4–7 กว้าง 11–13 px; ภาพที่ผ่าน: แรงขอบ 26–31 กว้าง 3–4 px → ขอบนิ้วเบลอ (ขยับหรือโฟกัส ยังไม่รู้)
  - อาการเดียวกับ Release 11-26 (ไม่ผ่าน 7/7) → **ปัญหายังอยู่** (ที่ debug ผ่าน 3/3 น่าจะเป็นเพราะสภาพตอนถ่าย)
- **ทำงานถูก:** เช็กก่อนกดถ่ายทำงานทุกครั้ง 124–208 ms; ไม่มี crash

## 2026-11-30 · วัดเวลารูปแรกบน Release (Tecno, ไม่แก้โค้ด)

- **ทำ:** สร้าง Release (`assembleRelease`, โค้ดเดียวกับแบบ B) ลง Tecno ด้วย `app-arm64-v8a-release.apk`; ไม่มี flag DEBUGGABLE; สถานะคอมไพล์ `verify` (ติดตั้งใหม่ ไม่มี AOT ตรงกับผู้ใช้ที่เพิ่งติดตั้ง) ([dexopt_status.txt](../build/release-first-shot-20261130/tecno/dexopt_status.txt)); ปิดแอปแล้วเปิดใหม่ ผู้ใช้ถ่ายหน้าตรง 4 รูป ([live_log.txt](../build/release-first-shot-20261130/tecno/live_log.txt))
- **ผล กดถ่าย→ขึ้นผล:** รูปแรก **1.85 วิ** (debug 3.3); รูปถัดไป **1.59 / 1.74 / 1.61 วิ** (debug 2.3–2.4); ผ่านทั้ง 4 รูป ไม่มี crash
  - ช่วงตรวจ 0.82–1.13 วิ (debug 1.7–2.7); ได้ภาพจากกล้อง 0.61–0.90 วิ (ตอนนี้เป็นส่วนที่ใหญ่สุด); โหลดล่วงหน้า 0.91 วิ (debug 1.8–2.0)
- **สรุป:** รุ่น debug ช้ากว่าจริงมาก ตัวเลขเวลาทั้งหมดก่อนหน้านี้ (รวม Redmi 4.5 วิ) วัดจาก debug → **ไม่ต้องอุ่นโมเดลบน Tecno**; เวลาของ Redmi ต้องวัดใหม่บน Release
- **ยังไม่ได้ทดสอบ:** Release บน Redmi; ตอนนี้ Tecno ลง Release แล้ว

## 2026-11-27 · ศึกษาอุ่นโมเดล (อ่าน log + โค้ด + เอกสาร, ยังไม่แก้)

- **รูปแรกหลังเปิดแอปใหม่ เทียบรูปที่ 3** ([live_log.txt](../build/face-seen-preload-20261127/tecno/live_log.txt)), รวมช้ากว่า ~0.8 วิ: โค้ด Kotlin เตรียมภาพรันครั้งแรก (FaceAttribNet ROI +0.39, ตัวแยกส่วน ROI +0.13, ความคม +0.03) ~0.55 วิ; การรันโมเดลครั้งแรก (MediaPipe ใบหน้า +0.45, FaceAttribNet +0.11, ตัวแยกส่วน +0.05)
- **เปิดหน้าสแกนรอบสอง (ในแอปที่เปิดค้าง)** ถึงสร้างโมเดลใหม่ ภาพแรกของ MediaPipe ใบหน้าก็ใช้แค่ 0.38 วิ → ความช้าเป็นของ "ครั้งแรกในแอป" ไม่ใช่ของโมเดลแต่ละตัว
- **เอกสาร:** รุ่น debug บังคับให้ระบบตีความโค้ดทั้งหมด ประสิทธิภาพจึงไม่ตรงกับที่ผู้ใช้จริงเห็น ([Macrobenchmark codelab](https://developer.android.com/codelabs/android-macrobenchmark-inspect)); Baseline Profile เร่งโค้ดได้ราว 30% ตั้งแต่เปิดครั้งแรก ([Baseline Profiles](https://developer.android.com/develop/ui/compose/performance/baseline-profiles)); Release ของเรา `isDebuggable=false` และยังไม่มี Baseline Profile; log `FaceCaptureFlow` ยังมีใน Release จึงวัดได้โดยไม่แก้โค้ด
- **ทางเลือกที่เสนอ:** (1) วัดบน Release ก่อน; (2) รันโมเดลกับภาพเปล่าระหว่างโหลดล่วงหน้า; (3) Baseline Profile — รอผู้ใช้เลือก

## 2026-11-27 · แบบ B: โหลดโมเดลตรวจภาพเมื่อเห็นใบหน้าครั้งแรก (ผู้ใช้อนุมัติ, Codex เขียน)

- **สิ่งที่แก้** ([TASK](project/codex/TASK_2026-11-27_face_seen_preload.md), สำรอง `rollback/before-face-seen-preload-20261127/`): เมื่อภาพสดเห็นหน้าครั้งแรก ส่งงานโหลด MediaPipe ใบหน้า + ตัวตรวจมือ (ภาพนิ่ง) + SelfieMulticlass + ตัวแยกผม เข้า `captureWorker` (thread เดียวกับการตรวจภาพ ไม่มี thread ใหม่); ถ้าโหลดพลาดจะ log แล้วโหลดตอนตรวจตามเดิม
- **ทดสอบ:** unit test + compile Release ผ่าน; replay 49 ภาพ Tecno ผลเหมือนเดิม 0 เปลี่ยน (median 1,392 → 1,651 ms แต่ replay ไม่ผ่านโค้ดนี้ — น่าจะเป็นความร้อน/ความต่างรอบ) ([replay.json](../build/face-seen-preload-20261127/tecno/replay.json))
- **ถ่ายจริง Tecno** ([live_log.txt](../build/face-seen-preload-20261127/tecno/live_log.txt)): โหลดล่วงหน้าใช้ 1.8–2.0 วิ เสร็จก่อนกดถ่ายทั้ง 2 รอบ; รูปแรกหลังเปิดแอปใหม่ 4.9 → **3.3 วิ**; รูปแรกเมื่อเปิดหน้าสแกนรอบสอง **2.56 วิ**; รูปถัดไป 2.32–2.44 วิ; 1 รูปถูกปฏิเสธเพราะภาพเบลอ (ผู้ถ่ายขยับ); ไม่มี crash หรือ preload failed
- **หน่วยความจำ:** ก่อนโหลด PSS 321 MB → หลังโหลด 630 MB (ระดับเดียวกับหลังถ่ายรูปแรกเดิม)
- **ที่เหลือในรูปแรกหลังเปิดแอป (~0.9 วิ):** การรันครั้งแรกของโมเดลช้ากว่า (MediaPipe ใบหน้า 0.80 เทียบ 0.38, FaceAttribNet ROI 0.44 เทียบ 0.06, ตัวแยกส่วน 1.0 เทียบ 0.7)
- **ผู้ใช้ยืนยัน:** ภาพสดไม่กระตุกระหว่างโหลดล่วงหน้าบน Tecno
- **ยังไม่ได้ทดสอบ:** กดถ่ายก่อนโหลดเสร็จ, Redmi

## 2026-11-27 · ศึกษารูปแรกช้า (อ่าน log + โค้ด, ยังไม่แก้)

- **สาเหตุ** (Tecno 15:27, [live_log.txt](../build/parallel-photo-check-20261127/tecno/live_log.txt)) รูปแรก 4.97 วิ เทียบกับรูปที่ 2 ที่ 2.29 วิ: MediaPipe ใบหน้า 1.42 เทียบ 0.39 (โหลดโมเดลตอนรูปแรก); ตัวแยกส่วน 1.75 เทียบ 0.66 (สร้าง session 0.53 + เตรียม 0.73); FaceAttribNet ROI 0.32 เทียบ 0.06; ตัวตรวจมือก็โหลดตอนรูปแรก (`prepareHandCheck` ไม่มีที่เรียกใช้) แต่รันคู่ขนานจึงไม่เห็นเวลา
- **ที่มา:** L1b (11-24, ผู้ใช้อนุมัติ) เลื่อนการโหลด SelfieMulticlass ไปตอนรูปแรกเพื่อลดหน่วยความจำตอนเปิดหน้าสแกน
- **หน่วยความจำ:** ก่อนรูปแรก PSS ~330 MB; หลังรูปแรก ~700–760 MB และค้างอยู่ระดับนั้น → L1b ประหยัดได้แค่ช่วงก่อนกดถ่ายรูปแรก
- **ทางเลือกที่เสนอ:** (A) โหลดล่วงหน้าตอนเปิดหน้าสแกน; (B) โหลดเมื่อเริ่มเห็นใบหน้าในกรอบ; (C) คงเดิม — รอผู้ใช้เลือก

## 2026-11-27 · ทดสอบรันพร้อมกันบน Tecno (replay + ถ่ายจริง)

- **Replay 49 ภาพ (64 บิต):** ผล 49/49 เหมือนเดิม 0 เปลี่ยน; median 1,731 → **1,392 ms** ([replay.json](../build/parallel-photo-check-20261127/tecno/replay.json))
- **ถ่ายจริง กดถ่าย→ขึ้นผล** ([live_log.txt](../build/parallel-photo-check-20261127/tecno/live_log.txt)), เทียบ log 12:54/13:03 วันเดียวกัน: รูปแรก (โหลดโมเดล) 5.4–6.4 → **4.9 วิ**; รูปถัดไป 2.87–2.89 → **2.36–2.37 วิ** (ช่วงตรวจ 2.2–2.3 → 1.7 วิ; ได้ภาพจากกล้อง ~0.6 วิ เท่าเดิม)
- **แว่นดำ 3 รูป:** ปฏิเสธทุกรูปด้วยกฎ `eye_exposure_DARK` ใน 1.2–1.3 วิ; ไม่มี crash/ANR ใน log
- **ข้อควรระวัง:** log ที่ใช้เทียบอาจสร้างด้วยระดับเครื่องต่างกัน (`-PdeviceTier`) ยังไม่ยืนยัน; รูปแรกยังเกิน 3 วิ

## 2026-11-27 · รันขั้นตรวจภาพใบหน้าพร้อมกัน 3 คู่ (Codex เขียน, Claude ตรวจ)

- **สิ่งที่แก้** ([TASK](project/codex/TASK_2026-11-27_parallel_photo_check.md), สำรอง `rollback/before-parallel-photo-check-20261127/`): ML Kit คู่ MediaPipe ใบหน้า; ตัวตรวจมือเริ่มทันทีที่ได้ภาพตั้งตรง (รอจบก่อนคืนหน่วยความจำภาพทุกทาง); ตัวแยกส่วนรันล่วงหน้าคู่ FaceAttribNet. ไม่เปลี่ยนเกณฑ์/ข้อความ
- **ตรวจโค้ดเจอ 1 จุด แก้แล้ว (Fix 1):** ทางแว่นดำเรียกตัวแยกส่วนซ้ำขณะตัวล่วงหน้ายังรัน → สองเธรดใช้ตัวแยกส่วนเดียวกัน; เพิ่มรอให้จบก่อน. นอกสเปก: Codex ลบ log รายละเอียด ML Kit ใน `FaceMeshShadow` (log อย่างเดียว ไม่กระทบผล)
- **ทดสอบ:** unit test + compile Release ผ่าน; replay 49 ภาพบน Redmi 9C (32 บิต) **ผล 49/49 เหมือนเดิม 0 เปลี่ยน**; เวลา median 6,514 → **4,533 ms** (ภาพที่ผ่าน 7,362 → 5,265; สูงสุด 11,892 → 6,419) ([replay.json](../build/parallel-photo-check-20261127/redmi/replay.json))
- **หน่วยความจำ:** RAM ว่างของเครื่องต่ำสุด 908 → **602 MB** (ลดลง ~300 MB เพราะโมเดลรันพร้อมกัน); ไม่ถูกปิดแอป. ตัววัด PSS ของแอปไม่ได้ค่าทั้งสองรอบ (สคริปต์ parse พลาด)
- **ยังไม่ได้ทดสอบ:** Tecno (ไม่ได้เสียบ), ถ่ายจริงบนกล้อง, เครื่อง RAM 2 GB; ยังไม่ถึง 3 วิบน Redmi

## 2026-11-27 · ศึกษารันขั้นตรวจภาพพร้อมกัน (อ่านโค้ด, ยังไม่แก้)

- **ลำดับและสิ่งที่แต่ละขั้นต้องใช้** ([FaceCaptureProcessor.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt)): ML Kit ใช้ภาพอย่างเดียว; MediaPipe ใบหน้า `FaceMeshShadow.observe(image, mlkitFaces)` ใช้ `mlkitFaces` แค่พิมพ์ log → **รันคู่กับ ML Kit ได้**; ตัวตรวจมือ `FaceHandGuard.scan(image)` ใช้ภาพอย่างเดียว → **เริ่มได้ตั้งแต่ได้ภาพ**; ตัวแยกส่วนรันเมื่อ FaceAttribNet ไม่พบหน้ากาก/แว่นดำ (`parseEyes`) → **รันล่วงหน้าคู่กับ FaceAttribNet ได้ แล้วทิ้งผลถ้าไม่ใช้**
- **ประมาณการ (ยังไม่วัด)** Redmi 6.4 → ~5.0–5.3 วิ; Tecno 2.3 → ~1.8 วิ; เครื่องคอร์น้อยอาจได้น้อยกว่านี้เพราะแย่ง CPU; ภาพแรกโมเดลจะโหลดพร้อมกัน จุดสูงสุดหน่วยความจำอาจเพิ่มเล็กน้อย

## 2026-11-27 · แยกเวลาตรวจภาพใบหน้า Redmi 9C vs Tecno (จาก log, ยังไม่แก้โค้ด)

- **Redmi 9C ภาพที่ 3 (โมเดลโหลดแล้ว)** กดถ่าย→ขึ้นผล ~6.4 วิ: ได้ภาพจากกล้อง 0.73; ถอดรหัส+หมุนภาพ 0.35; **ML Kit แม่น 1.33**; MediaPipe ใบหน้า 0.32; ตัวตรวจมือ 0.27; **FaceAttribNet 0.83**; **ตัวแยกส่วน 2.29** (Selfie รอ 2.08 ขณะตัวแยกผมรันคู่); ตรวจอื่น ~0.1; (บันทึกไฟล์ 0.79 หลังขึ้นผลแล้ว ไม่นับ)
- **Tecno (โหลดแล้ว)** ML Kit 0.39; MediaPipe 0.23; มือ 0.09; FaceAttribNet 0.22; ตัวแยกส่วน 0.69; หมุนภาพ 0.04; บันทึก 0.47
- **ภาพแรกของหน้า** บวกเวลาโหลดโมเดล: Redmi MediaPipe +0.5, ตัวตรวจมือ +0.6, Selfie +0.65 วิ
- ที่มา: [Redmi log](../build/redmi9c-memory-20261127/live_dump.txt), [Tecno log](../build/segmenter-memory-20261127/sequential_log.txt)

## 2026-11-27 · ถ่ายจริงบน Redmi 9C (3 GB, 32-bit, เวอร์ชันทดสอบ)

- **ผล** [live_dump.txt](../build/redmi9c-memory-20261127/live_dump.txt): ใบหน้าบันทึกได้ 2/2 (ตรวจ+บันทึก 6.5–7.6 วิ), มือบันทึกได้ 2/2 (ได้ภาพ 0.5 วิ, ตรวจ ~4.1 วิ, บันทึก ~3 วิ); **ไม่ถูกระบบปิด**; หน่วยความจำสูงสุด VmHWM **629 MB** (PSS สูงสุด 535 ตอนโหลด Selfie Multiclass); หน้ามือเปิด PSS ~420 MB; หน่วยความจำว่างของเครื่องต่ำสุด ~983 MB
- **หมายเหตุ** ตัวเก็บ log สดหลุดเพราะสายหลุด ใช้ log ที่ค้างในเครื่อง (บัฟเฟอร์ 8 MB) แทน
- **ประเมิน (ไม่ได้วัด)** เครื่อง 2 GB มี RAM น้อยกว่านี้ 1 GB หน่วยความจำว่างระหว่างใช้แอปอาจเหลือไม่ถึงที่ต้องการ → ยังควรลดจุดสูงสุด; ความเร็วบนเครื่องระดับนี้ (ใบหน้า ~7 วิ/ภาพ) เป็นปัญหาที่ต้องดูคู่กัน

## 2026-11-27 · ทดสอบหน่วยความจำบนเครื่องเก่า Redmi 9C (ผู้ใช้เสียบเครื่อง)

- **เครื่อง** Xiaomi Redmi 9C M2006C3MT, Android 10 (SDK 29), **RAM 3 GB** (MemTotal 2.7 GB, swap 1.5 GB), **32-bit เท่านั้น** (armeabi-v7a), heap 256m/512m; แอปจัดเป็น LOW เอง
- **ทำ** build เวอร์ชันทดสอบ `-PfaceTestAbi=armeabi-v7a`; replay 49 รูป (รูปจากคอม `build/redmi9c-memory-20261127/cases/`)
- **ผล** [replay.json](../build/redmi9c-memory-20261127/replay.json): ผล/ข้อความ**ตรงกับ Tecno ทั้ง 49 รูป**, ไม่ถูกระบบปิด, เวลาต่อรูป median **6.5 วิ** (Tecno ~1.5–1.7 วิ); หน่วยความจำสูงสุด (VmHWM) **627 MB** (Tecno 771 MB); MemAvailable ของเครื่องต่ำสุดระหว่างรัน 886 MB ([samples.txt](../build/redmi9c-memory-20261127/samples.txt); ตัวเก็บ PSS ในสคริปต์อ่านค่าไม่ได้ ใช้ค่าจาก trace แทน)
- **ข้อจำกัด** replay ไม่มีกล้องและตัวตรวจตอนเล็ง (ของจริงจะสูงกว่า); เป็นเครื่อง 3 GB ไม่ใช่ 2 GB; ยังไม่ได้ถ่ายจริงบนเครื่องนี้

## 2026-11-27 · หาข้อมูล: เครื่อง 2 GB เหลือหน่วยความจำให้แอปเท่าไร

- **ผล** ไม่มีแหล่งทางการระบุตัวเลขเพดานของแอปที่อยู่หน้าจอบนเครื่อง 2 GB: [lmkd (AOSP)](https://source.android.com/docs/core/perf/lmkd) บอกแค่ว่าแอปหน้าจอถูกปิดเป็นลำดับท้าย ๆ และค่าเกณฑ์ตั้งต่างกันตามเครื่อง (`ro.config.low_ram` ฯลฯ); [Optimize app memory (Go)](https://developer.android.com/guide/topics/androidgo/optimize-memory) แนะนำแนวทาง (onTrimMemory, ลดบิตแมป) ไม่มีตัวเลข; Android Go ขั้นต่ำ RAM 2 GB ตั้งแต่ Android 13
- **สรุป** เป้าต้องได้จากการวัดจริง ไม่ใช่ตัวเลขในเอกสาร; เครื่องนี้มี Android Emulator แต่ยังไม่มี system image/AVD

## 2026-11-27 · ศึกษาการคืนโมเดลระหว่างตรวจภาพ (ยังไม่แก้โค้ด)

- **ลำดับโมเดลในการตรวจภาพใบหน้า** ([FaceCaptureProcessor.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt), [FaceAccessoryClassifier.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceAccessoryClassifier.kt)): ML Kit แม่น (โหลดตอนเปิดหน้า) → MediaPipe ใบหน้า (`faceMeshShadow`, โหลดตอนตรวจครั้งแรก, ~50 MB) → ตัวตรวจมือ (`faceHandGuard`, ~64 MB) → FaceAttribNet ONNX (โหลดตอนเปิดหน้า) → ตัวแยกผม (~41 MB) + Selfie Multiclass (~135 MB); ทุกตัวค้างจนออกจากหน้า (`close()` ตั้ง `closed=true` โหลดใหม่ไม่ได้ ต้องเพิ่มเมธอดคืนแบบโหลดใหม่ได้)
- **เวลาโหลด (ภาพแรก vs ภาพถัดไป, ms)** [logs](../build/segmenter-memory-20261127/): MediaPipe ใบหน้า 796–991 vs 227–242; ตัวตรวจมือ 493–582 vs 88–116; Selfie session 486–961 (ภาพถัดไป 0); รวมทั้งการตรวจ **5428–6405 vs 2692–2942 ms** — ถ้าคืนทุกตัวหลังใช้ ทุกภาพจะช้าเท่าภาพแรก (+2.5–3.5 วิ บน Tecno; เครื่องสเปกต่ำช้ากว่านี้)
- **ประมาณการ (ยังไม่วัด)** คืนทุกตัวทีละขั้น: จุดสูงสุด ~800 → ~510–560 MB; คืนเฉพาะ MediaPipe ใบหน้า + ตัวตรวจมือก่อนตัวแยกส่วน: ~800 → ~690 MB (+~1 วิ/ภาพ); ฐานตอนเริ่มตรวจ ~370 MB (รวม ONNX + ตัวตรวจตอนเล็ง + กล้อง)
- **ยังไม่รู้** เครื่อง 2 GB จริงเหลือให้แอปเท่าไร (ต้องหาแหล่งข้อมูลยืนยัน) — กำหนดเป้าไม่ได้จนกว่าจะรู้

## 2026-11-27 · ตัวแยกส่วน: วัดแยกรายโมเดล + ลองรันทีละตัว (Codex เขียน, เวอร์ชันทดสอบ, จำลองเครื่องสเปกต่ำ)

- **สิ่งที่แก้ (Codex ตาม [TASK](project/codex/TASK_2026-11-27_segmenter_memory.md), Claude ตรวจ)** จุดวัดก่อน/หลังโหลดและหลังรันใน `FaceSegmentation`, `FaceHairSegmentation`; โหมด `seq_segmenters` ใน files/memtest.txt (เวอร์ชันทดสอบเท่านั้น) ใน `FaceAccessoryClassifier`; rollback `rollback/before-segmenter-memory-20261127`; unit test 594 ผ่าน, Release คอมไพล์ผ่าน, replay 49 รูปเท่าเดิม (median 1527 → 1731 ms ในเวอร์ชันทดสอบ เพราะจุดวัด)
- **ผล** [parallel_log](../build/segmenter-memory-20261127/parallel_log.txt), [sequential_log](../build/segmenter-memory-20261127/sequential_log.txt): รันทีละตัว **จุดสูงสุดไม่ลด** (VmHWM 797–809 vs พร้อมกัน 771–798 MB) → การรันพร้อมกันไม่ใช่สาเหตุ; แยกรายโมเดล (native, รันทีละตัว): ตัวแยกผม โหลด +28 รัน +13 = ~41 MB; **Selfie Multiclass โหลด +110 (alloc +132) รัน +25** — ก้อนใหญ่จริงคือการโหลด Selfie Multiclass (ไฟล์ 16 MB) ครั้งแรกตอนตรวจภาพแรก
- **สรุป** จุดสูงสุดตอนตรวจ = ผลรวมของทุกโมเดลที่โหลดค้าง (ML Kit แม่น, MediaPipe ใบหน้า, ตัวตรวจมือ, FaceAttribNet, ตัวแยกผม, Selfie Multiclass) ไม่ใช่ตัวใดตัวเดียว

## 2026-11-27 · ศึกษาตัวแยกส่วน +166 MB (อ่านโค้ด, ยังไม่แก้)

- **โค้ด** [FaceAccessoryClassifier.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceAccessoryClassifier.kt) `segmentEyes`: Selfie Multiclass ([FaceSegmentation.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceSegmentation.kt), อินพุต 256x256) และตัวแยกผม ([FaceHairSegmentation.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceHairSegmentation.kt), อินพุต 512x512) **รันพร้อมกันคนละเธรด**; ทั้งคู่ CPU, ออกเฉพาะ category mask แล้ว (ไม่มี confidence mask); บัฟเฟอร์ในโค้ดเรารวม < 10 MB
- **สมมติฐาน (ยังไม่ยืนยัน)** 166 MB ส่วนใหญ่น่าจะเป็นหน่วยความจำทำงานภายในของ TFLite/MediaPipe ของสองโมเดลที่ถูกจองพร้อมกัน โดยเฉพาะตัวแยกผมที่ 512x512 (ภาพใหญ่กว่า 4 เท่า) และไม่ถูกคืนเพราะโมเดลเปิดค้าง
- **ต้องวัดแยก** ก่อน/หลังโหลดและรันแต่ละตัว และลองรันทีละตัว (เวอร์ชันทดสอบ)

## 2026-11-27 · ศึกษาหน่วยความจำ ขั้น 4: ช่วงตรวจภาพใบหน้า (จำลองเครื่องสเปกต่ำ, ถ่ายหน้าจริง 3 ภาพ)

- **ผล** [face_check_log.txt](../build/memory-study-low-20261127/face_check_log.txt): ภาพแรก RSS 410 → **798–810 MB** (สูงสุด VmHWM **830 MB**); ทีละขั้น (native MB): ML Kit แบบแม่น +34, MediaPipe ใบหน้าจากภาพถ่าย +50, ตัวตรวจมือ (กันมือบังหน้า) +64, FaceAttribNet +33, **ตัวแยกส่วน (Selfie Multiclass + hair segmenter) +166** — ก้อนเดียวใหญ่สุด แม้ไฟล์โมเดลรวมแค่ ~17 MB
- **หลังตรวจเสร็จไม่คืน** โมเดลที่โหลดตอนตรวจภาพแรกค้างอยู่: หน้าใบหน้าว่าง ๆ จาก ~330 เป็น **720–780 MB PSS** (native ~445–490); ภาพที่ 2–3 ไม่เพิ่ม (โหลดแล้ว)
- **ยังไม่รู้** ทำไมตัวแยกส่วนกิน 166 MB (สงสัยบัฟเฟอร์ผลลัพธ์/หน้ากากต่อคลาสขนาดใหญ่ หรือขนาดภาพที่ส่งเข้า) ต้องศึกษาต่อ

## 2026-11-27 · ศึกษาหน่วยความจำ ขั้น 3: จำลองเครื่องสเปกต่ำ (`-PdeviceTier=low`, เวอร์ชันทดสอบ)

- **ยืนยันโหมด** log `HandModelPolicy: tier=LOW measured=HIGH ... parallel=false startup=sequential` (ไม่โหลดตัวตรวจมือตัวที่สาม)
- **ผล (TOTAL PSS MB, เวอร์ชันทดสอบ)** [meminfo_raw.txt](../build/memory-study-low-20261127/meminfo_raw.txt): หน้าแรก 122; หน้าใบหน้า 337–338; หน้ามือกล้องหน้า 432–446 (Native 185–198, กราฟิก 115); หน้ามือกล้องหลัง 485 (Native 220, กราฟิก 133); กลับหน้าแรก 221 — เทียบ Release ปกติ (HIGH): หน้ามือหน้า 479–503, หลัง 463
- **ข้อจำกัด** RAM จริงของ Tecno ยังเต็ม 7.6 GB ระบบไม่บีบแอปเหมือนเครื่อง 2 GB; เวอร์ชันทดสอบมีโค้ดมากกว่า Release (Code ~79 vs 68); ยังไม่ได้วัดช่วงตรวจภาพใบหน้า (ต้องถ่ายหน้าจริง); ยังไม่ได้ยืนยันว่าเครื่อง 2 GB เหลือหน่วยความจำให้แอปเท่าไร

## 2026-11-27 · ศึกษาหน่วยความจำ ขั้น 2: จุดวัดรายโมเดล (Codex เขียน, เวอร์ชันทดสอบ)

- **สิ่งที่แก้ (Codex ตามสเปก [TASK](project/codex/TASK_2026-11-27_memory_checkpoints.md), Claude ตรวจทุกบรรทัด)** `core/DebugMemory.kt` ใหม่ (log `MemCheckpoint` เฉพาะเวอร์ชันทดสอบ); จุดวัดก่อน/หลังโหลดตัวตรวจมือแต่ละตัว ปิดตัวตรวจ เปิด/ปิดหน้าจอ และทุก 5 วิ ใน `HandDetector`, `HandDetectionCore`, `HandCameraPreview`, `CameraPreview`, `FaceCaptureProcessor`; ไม่เปลี่ยนการทำงาน; rollback `rollback/before-memory-checkpoints-20261127`; unit test 594 ผ่าน, Release คอมไพล์ผ่าน
- **ผล (PSS / native MB)** [checkpoints.txt](../build/memory-study-20261127/checkpoints.txt): ตัวตรวจมือ MediaPipe **ตัวละ ~60–65 MB native** (guide +60, verification +61, auxiliary +63) รวม ~185 MB; ปิดครบแล้ว native กลับ ~61; หน้าใบหน้า ONNX (FaceAttribNet + segmenter) +106 PSS (+45 native, +18 กราฟิก), ML Kit +7
- **หมายเหตุ** ตัวที่สาม (auxiliary) โหลดเฉพาะเครื่องระดับ HIGH (`DeviceTier`: 64-bit, RAM ≥4 GB, heap ≥256 MB, 4+ คอร์) — เครื่อง 2 GB เป็น LOW จึงไม่โหลด; Tecno เป็น HIGH

## 2026-11-27 · ศึกษาหน่วยความจำ ขั้น 1: วัดแยกตามหน้าจอ (Release, Tecno, ยังไม่แก้โค้ด)

- **ผล (TOTAL PSS / Native / Graphics / Code / Java, MB)** [meminfo_raw.txt](../build/memory-study-20261127/meminfo_raw.txt): หน้าแรก 94 / 12 / 33 / 34 / 5; หน้าใบหน้าเปิดค้าง 307–323 / 109–118 / 86 / 68 / 24–31; **หน้ามือกล้องหน้า 479–503 / 249–277 / 123–128 / 68 / 7**; หน้ามือกล้องหลัง 463 / 252 / 109 / 68 / 7; กลับหน้าแรกหลังสแกน 193 / 59 / 39 / 68 / 8 (ไม่คืนกลับไป 94)
- **ข้อสังเกต** ก้อนใหญ่สุดคือ Native ของหน้ามือ (~250–280 MB) และ Graphics (~110–130 MB); หน้ามือมีตัวตรวจมือ MediaPipe หลายตัว (`HandDetectionCore`: guide VIDEO, verification IMAGE, auxiliary แบบ lazy); ยังไม่ได้วัดช่วงตรวจภาพใบหน้า (ต้องถ่ายหน้าจริง, เดิม 760–920 MB)
- **ยังไม่รู้** แต่ละโมเดลกินเท่าไร — ต้องวัดแบบปิดทีละส่วน (เวอร์ชันทดสอบ)

## 2026-11-26 · ย้ายปุ่มไฟส่องมือเข้าไปในจอกล้อง (ผู้ใช้อนุมัติแบบ A)

- **สิ่งที่แก้** [HandCameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/HandCameraPreview.kt): ลบแถบปุ่มไฟด้านบนของกล้องหลัง ปุ่ม "เปิด/ปิดไฟส่องมือ" เล็กอยู่มุมขวาบนของจอกล้อง เหนือขอบบนกรอบมือ; rollback `rollback/before-torch-button-move-20261126`
- **ทดสอบ** unit test 594 ผ่าน, Release build ผ่าน ลงเครื่องแล้ว; สคริปต์บน Tecno: ภาพตรวจมือกล้องหลังและหน้าเป็น 720x820 เท่ากัน (กล้องหลังเดิม 720x624; Release ไม่มีแถวค่ามุมของเวอร์ชันทดสอบจึงสูงกว่า 736) → กรอบมือ ~454x590, มือขั้นต่ำ 360 px = 0.61 ของความสูงกรอบ (เดิมกล้องหลัง 0.80); ภาพหน้าจอ [screen_now.png](../build/torch-move-20261126/screen_now.png) ปุ่มไม่ทับกรอบ
- **ถ่ายมือจริง (Release)** [log](../build/torch-move-live-20261126/log.txt): **กล้องหลัง บันทึกได้ 4/5** (อีก 1 ท่านิ้วไม่แน่ชัด), ขนาดมือตอนเล็ง median 0.62 ต่ำกว่า 0.50 = 0% (ก่อนย้ายปุ่ม 65%), ไฟกดเปิด/ปิดได้; กล้องหน้า บันทึกได้ 4/7 (ไม่ผ่าน: ท่านิ้วไม่แน่ชัด, ลายฝ่ามือไม่พอ, ขอบนิ้ว 1/4); เช็กมุมก่อนกดถ่ายทำงานทุกครั้ง 150–280 ms (ครั้งเดียว 711 ms) มุม 4–28° ไม่มีครั้งไหนเกิน 30° และไม่มีภาพถ่ายตกเพราะมุม; ไม่มี FATAL
- **ยังไม่ได้ทดสอบ** กรณีมุมเกิน 30° ตอนเช็กก่อนกดถ่าย (ไม่เกิดในรอบนี้)

## 2026-11-26 · เช็กมุมก่อนกดถ่าย (ผู้ใช้อนุมัติ) + กล้องหลังติด "มือเล็ก/ถอยมือ"

- **สิ่งที่แก้** [HandCameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/HandCameraPreview.kt): ก่อนกดถ่าย วัดมุมภาพสดล่าสุดด้วยตัวตรวจภาพถ่าย (IMAGE) เกิน 30° → ไม่ถ่าย ขึ้น "มุมฝ่ามือที่วัดเกินเกณฑ์…"; วัดไม่ได้ → ถ่ายตามเดิม; ลบตัววัดศึกษามุม; rollback `rollback/before-preshutter-angle-20261126`; unit test 594 ผ่าน, Release build ผ่าน ลงเครื่องแล้ว
- **ผลถ่ายจริง (Release)** [log](../build/preshutter-20261126/log.txt): กล้องหลังถ่ายไม่ได้เลย ขนาดมือตอนเล็ง median 0.49 ต่ำกว่า 0.50 อยู่ 65% — ผู้ใช้: เข้าใกล้บอกถอย ถอยบอกมือเล็ก; เช็กมุมก่อนกดถ่ายยังไม่ได้ทำงานจริง (ไม่มีการถ่าย)
- **สาเหตุ (คำนวณจาก HandGuideGeometry)** กรอบมือกล้องหลัง 346x449 (จอ 720x624 เพราะแถบปุ่มไฟด้านบน) vs กล้องหน้า 408x530; ขั้นต่ำมือ 360 px (0.5 x 720) = 0.80 ของความสูงกรอบกล้องหลัง (หน้า 0.68) แต่ล้นกรอบที่ ~0.86–0.92 → ช่องถ่ายได้แคบมาก; ก่อนแก้ขนาดมือ ตอนเล็งผ่านง่ายแต่ภาพถ่ายตก — การแก้เมื่อกี้ทำให้ตอนเล็งตรงกับภาพถ่าย จึงเห็นปัญหากรอบชัดขึ้น

## 2026-11-26 · กล้องหลัง: ขนาดมือตอนเล็งใช้ความกว้างจอ + ศึกษามุมรอบสอง (ผู้ใช้อนุมัติ)

- **สิ่งที่แก้** [HandCaptureRules.kt](../app/src/main/java/com/example/facehandscanner/camera/HandCaptureRules.kt): ผลจากภาพสด (viewSpace) วัดขนาดมือเทียบความกว้างจอ (= ด้านสั้นของภาพถ่าย) แทนด้านสั้นของจอ; ภาพถ่าย/ไฟล์เหมือนเดิม; ตัววัดมุมภาพสดก่อนกด/หลังได้ภาพ (เฉพาะเวอร์ชันทดสอบ) ใน [HandCameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/HandCameraPreview.kt); rollback `rollback/before-hand-size-width-20261126`; unit test 594 ผ่าน, Release คอมไพล์ผ่าน
- **ผลขนาดมือ** [log](../build/angle-study2-20261126/log.txt) กล้องหลัง 6 ภาพ: ตอนเล็ง 0.50–0.55 vs ภาพถ่าย 0.50–0.54 (ก่อนแก้ต่าง 13–15%); "มือเล็กเกินไป" ขึ้นตอนเล็ง 24 ครั้ง ไม่มีภาพถ่ายไม่ผ่านเพราะมือเล็ก
- **ผลมุม** ภาพสดภาพเดียวกันวัดด้วยวิธีตรวจภาพถ่าย (preShot) สูงกว่าค่าตอนเล็งที่แอปใช้ +1.9 ถึง +8.8° (5/6 ภาพ) และใกล้ภาพถ่าย ±2° (5/6) — **สาเหตุคือวิธีวัดต่างกัน** ไม่ใช่มือขยับหรือภาพถ่าย: ตัวตรวจตอนเล็งใช้ MediaPipe โหมด VIDEO (ติดตามต่อเนื่อง) บนภาพย่อ ส่วนตรวจภาพถ่ายใช้โหมด IMAGE ด้านยาว 960 (`HandDetector` ค่าเริ่มต้น VIDEO; `HandDetectionCore.verificationDetector` IMAGE)

## 2026-11-26 · ศึกษามุมฝ่ามือกล้องหลัง: ตอนเล็ง vs ภาพถ่าย (เวอร์ชันทดสอบ)

- **สิ่งที่แก้ (เฉพาะเวอร์ชันทดสอบ, log อย่างเดียว)** [HandFrameAnalyzer.kt](../app/src/main/java/com/example/facehandscanner/camera/HandFrameAnalyzer.kt) `HandAngleStudy`: วัดมุมภาพถ่ายเดียวกันซ้ำ (ก) ครอปเท่าที่เห็นบนจอแล้วย่อเท่าจอ (ข) ย่ออย่างเดียว; rollback `rollback/before-angle-study-20261126`
- **ผล 4 ภาพ** [log](../build/angle-study-20261126/log.txt): มุมตอนเล็ง (ณ จังหวะกดถ่าย) 16.9–21.1° → ภาพถ่าย 21.3–28.7° (+1.6 ถึง +6.6°); ย่ออย่างเดียว = ภาพถ่ายทุกภาพ (ความละเอียดไม่ใช่สาเหตุ); ครอปเท่าจอ ต่างจากภาพถ่าย −2.8 ถึง +3.5° และยังสูงกว่าตอนเล็ง (การครอปไม่ใช่สาเหตุ) — เหลือ: มือขยับในช่วง 0.7–1.1 วิ ก่อนได้ภาพ หรือภาพนิ่งกับภาพพรีวิวต่างกัน (ทั้งสองใช้ MediaPipe แบบ IMAGE เหมือนกัน) ยังแยกไม่ได้
- **พบเพิ่ม (ยืนยันด้วยตัวเลข)** กล้องหลังขนาดมือตอนเล็งสูงกว่าภาพถ่าย 13–15% ทุกภาพ (0.51–0.62 → 0.45–0.54) เพราะพื้นที่ภาพกล้องหลัง 720x624 กว้างกว่าสูง: ตอนเล็งหารด้วยด้านสูง 624 แต่ภาพถ่ายหารด้วยด้านกว้าง 1200 (= 720 บนจอ) อัตรา 624/720 = 0.867 ตรงกับที่วัด → ภาพถ่าย "มือเล็กเกินไป" 2/4 ทั้งที่ตอนเล็งผ่าน; เกิดกับ CameraX ด้วย (12:39 กล้องหลัง CameraX "มือเล็กเกินไป" 2/2) เป็นเกณฑ์เดิม ไม่ใช่ Camera2

## 2026-11-26 · ถ่ายจริงหลัง C10 + ตรวจไฟล์ซ้ำยอมมุมคลาด 3° (ผู้ใช้อนุมัติข้อ 1)

- **ถ่ายจริงบน Release (C10)** [log](../build/c10-live-20261126/log.txt): ไม่มีปิดตัว; ใบหน้าผ่าน 2, แว่นสะท้อนไม่ผ่าน 2 (ถูก); มือบันทึกได้ 3 (หน้า ขวา/ซ้าย, หลัง ขวา); ไม่ผ่าน 4: ขอบนิ้วชัด 0/4 (กล้องหน้า), ฝ่ามือเอียง 32.8° / 30.9° (กล้องหลัง), ภาพถ่ายผ่าน 28.8° แต่ไฟล์ตรวจซ้ำได้ 31.3° ไม่ผ่าน; ปิดจอ/เปิด กล้องกลับมา
- **มุมตอนเล็ง vs ภาพถ่าย** [angle_log](../build/c10-live-20261126/angle_log.txt): กล้องหน้า ภาพถ่ายต่ำกว่าตอนเล็ง 0–5°; **กล้องหลัง ภาพถ่ายสูงกว่าตอนเล็ง 6–9°** (เล็ง 21.7–27.8° → ภาพ 28.8–32.8°) — แผนข้อ 2 (เล็ง ≤27°) จึงกันไม่ได้ ยังไม่ทำ
- **สิ่งที่แก้ (ข้อ 1)** [HandPalmAngleRules.kt](../app/src/main/java/com/example/facehandscanner/camera/HandPalmAngleRules.kt) `FILE_RECHECK_TOLERANCE_DEGREES = 3`: ตรวจไฟล์ที่บันทึกซ้ำยอมมุมเกิน 30° ได้ถึง 33° (ภาพถ่ายต้องผ่าน 30° ก่อนแล้ว) ตอนเล็งและภาพถ่ายไม่เปลี่ยน; [HandCaptureRules.kt](../app/src/main/java/com/example/facehandscanner/camera/HandCaptureRules.kt), [HandFrameAnalyzer.kt](../app/src/main/java/com/example/facehandscanner/camera/HandFrameAnalyzer.kt); rollback `rollback/before-file-tilt-tolerance-20261126`
- **ทดสอบ** unit test 594 ผ่าน (+1), Release build ผ่าน ลงเครื่องแล้ว; ยังไม่ได้ถ่ายซ้ำกรณีมุมก้ำกึ่ง

## 2026-11-26 · C10-3 ถอด CameraX ออกทั้งแอป

- **สิ่งที่แก้** ลบ `CameraCore.kt`, `core/CameraFrameTap.kt`, หน้าทดสอบ `Camera2PreviewTest.kt` (ย้ายฟังก์ชันที่หน้าจริงใช้ไป [Camera2ViewHelpers.kt](../app/src/main/java/com/example/facehandscanner/camera/Camera2ViewHelpers.kt)), เทสต์บนเครื่องของ CameraX 2 ไฟล์; ลบทาง ImageProxy/OutputTransform ใน `FaceAnalyzer`, `HandFrameAnalyzer`, `FaceCoordinateMapper`, `HandCoordinateMapper`, `core/CameraFrame.kt`; ค่าคงที่เลนส์ใหม่ [LensFacing.kt](../app/src/main/java/com/example/facehandscanner/core/LensFacing.kt) (ค่าเดิม 0/1); ลบ `androidx.camera:*:1.5.3` 4 ตัวจาก [build.gradle.kts](../app/build.gradle.kts); rollback `rollback/before-c10-3-cleanup-20261126`
- **ทดสอบ** unit test 593 ผ่าน, Release build ผ่าน; Release ไม่มี `androidx.camera` ใน dependency (0) และหน้าสัญญาอนุญาต (aboutlibraries.json 0); APK 107.6 → 106.8 MB; Release บน Tecno (สคริปต์): หน้ามือเปิดด้วย Camera2 กล้องหน้า FIXED_30 / หลัง NORMAL ไม่มี FATAL; หน่วยความจำหน้ามือ (TOTAL PSS) หน้า 462–530 MB, หลัง 435–469 MB (C9: 497–541 / 488–496; CameraX เดิม 456–473 / 452–476)
- **ยังไม่ได้ทดสอบ** ถ่ายหน้าและมือจริงบน Release หลังถอด CameraX

## 2026-11-26 · C10-2 หน้ามือใช้ Camera2 อย่างเดียว

- **สิ่งที่แก้** [HandCameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/HandCameraPreview.kt) ลบทาง CameraX (PreviewView, ImageCapture, โฟกัส/ไฟ CameraX, stall watch CameraX, ทางสำรอง) 2,767 → 2,073 บรรทัด; Camera2 ตั้งค่าไม่ได้ตอนเปิด → ลองโปรไฟล์ NORMAL ก่อน แล้วขึ้นข้อความกล้องผิดพลาด; ลบ `FaceCameraDebugSwitch.kt` และปุ่ม "หน้ามือใช้ CameraX"/"สำรองไป CameraX — ล้าง" ใน [MainActivity.kt](../app/src/main/java/com/example/facehandscanner/MainActivity.kt); rollback `rollback/before-c10-2-hand-20261126`
- **ทดสอบ** unit test 593 ผ่าน, Release คอมไพล์ผ่าน; Tecno สคริปต์ [log](../build/c10-hand-20261126/log.txt): เปิดหน้ามือ, Home/กลับ, แย่งกล้อง (กลับใน 5 วิ), หยุดเฟรม (เปิดใหม่ทันที), กล้องหลัง ไฟไม่ติดเอง กดเปิด/ปิดได้, กลับกล้องหน้า, ตั้งค่าพัง → "เปิดกล้องไม่สำเร็จ ลองสลับกล้อง หรือรีสตาร์ทเครื่อง"; ตรวจมือ (HandSnap 96–222/ช่วง) กลับมาทุกครั้ง ไม่มี FATAL
- **ยังไม่ได้ทดสอบ** ถ่ายมือจริง (รวมรอบเดียวหลัง C10-3)

## 2026-11-26 · C10-1 หน้าใบหน้าใช้ Camera2 อย่างเดียว (ผู้ใช้อนุมัติ C10 แบบ A)

- **สิ่งที่แก้** [CameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/CameraPreview.kt) ลบทาง CameraX (PreviewView, ImageCapture/ImageAnalysis, โฟกัส CameraX, stall watch ของ CameraX, log เทียบพิกัด) 856 → 703 บรรทัด; Camera2 ตั้งค่าไม่ได้ → ขึ้นข้อความกล้องผิดพลาด (ไม่มีทางสำรองแล้ว); [FaceCameraDebugSwitch.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCameraDebugSwitch.kt) / [MainActivity.kt](../app/src/main/java/com/example/facehandscanner/MainActivity.kt) ลบปุ่ม "หน้าสแกนใช้ CameraX"; ทางสำรองยังอยู่ให้หน้ามือจนถึง C10-2; rollback `rollback/before-c10-1-face-20261126`
- **ทดสอบ** unit test 593 ผ่าน, Release คอมไพล์ผ่าน; replay 49 รูปเท่าเดิมทุกรูป [replay.json](../build/c10-face-20261126/replay.json); Tecno สคริปต์ [log](../build/c10-face-20261126/log.txt): เปิดหน้าใบหน้า, Home/กลับ, แย่งกล้อง (กลับมาใน 5 วิ), หยุดเฟรม (เปิดใหม่ทันที), สลับกล้องหลัง/หน้า, ตั้งค่าพัง → "เปิดกล้องไม่สำเร็จ ลองสลับกล้อง หรือรีสตาร์ทเครื่อง" + ปุ่ม "ถ่ายใบหน้าอีกครั้ง" กดแล้วเปิดใหม่ได้; ตรวจหน้ากลับมาทำงานทุกช่วง ไม่มี FATAL
- **ยังไม่ได้ทดสอบ** ถ่ายหน้าจริง (รวมกับรอบทดสอบมือจริงของ C10-2)

## 2026-11-26 · log ข้อความหน้ามือ (เวอร์ชันทดสอบ) + ถอยมือ Camera2 เทียบ CameraX

- **สิ่งที่แก้** [HandCameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/HandCameraPreview.kt) `HandGuideDiag` (เฉพาะเวอร์ชันทดสอบ): บันทึกข้อความที่ขึ้นจริง ตำแหน่ง ขนาดมือเทียบกรอบ ทุก 1 วิ/เมื่อเปลี่ยน ไม่เปลี่ยนการทำงาน; rollback `rollback/before-hand-guide-diag-20261126`; unit test 593 ผ่าน, Release คอมไพล์ผ่าน
- **ผล** [log](../build/hand-guide-diag-20261126/log.txt) ถอยมือทีละนิด กล้องหน้ามือขวา: **Camera2 ขึ้น "มือเล็กเกินไป" 24 ครั้ง, CameraX 18 ครั้ง** — ทำงานเหมือนกัน; ภาพตรวจ 720x736 เท่ากัน; ขอบเขต (ด้านยาวมือ/กรอบ): มือเล็กเกินไป < ~0.77, ผ่าน 0.76–0.90, ล้นกรอบ ("ถอยมือ") > ~0.86–0.92 ทั้งสองกล้อง — ช่องที่ถ่ายได้แคบ เป็นเรื่องเกณฑ์/กรอบเดิม ไม่ใช่ Camera2; Camera2 "ไม่พบมือ" 8 vs 2 (ตอนมือไกลมาก)
- **สรุป** ความต่างข้อ 2 ไม่มีจริง (log เดิมไม่ได้เก็บข้อความ); Camera2 หน้ามือพร้อมเท่า CameraX

## 2026-11-26 · มือขวากล้องหน้า: Camera2 เทียบ CameraX (เวอร์ชันทดสอบ, จุดเดียวกัน)

- **ที่มา** Release: กล้องหน้ามือขวาไม่ผ่านความชัด 7/7 (detailContrast 4.7–9.6, ขอบนิ้วผ่าน 0) ขณะมือซ้าย/กล้องหลังผ่าน [log](../build/release-hand-c9-20261126/live_log.txt)
- **ผลเทียบ** [log](../build/hand-right-front-20261126/log.txt): Camera2 ผ่าน 3/3, CameraX ผ่าน 3/3; ภาพฝ่ามือที่บันทึก [palms_compare.jpg](../build/hand-right-front-20261126/palms_compare.jpg): ค่าความคม (Laplacian variance กลางฝ่ามือ 360x360) Camera2 55–67 / CameraX 50–56 — ไม่ได้ต่ำกว่า; Camera2 ภาพ 2 เบลอจากการขยับ; สี Camera2 เทากว่า CameraX อุ่นกว่า; ตั้งค่า JPEG 95 / TEMPLATE_STILL เท่ากัน
- **ต่างที่พบ** (1) ภาพถ่ายจริง CameraX ถูกครอปให้ตรงจอ (crop Rect(0,187-1200,1413)) แต่ Camera2 ใช้ภาพเต็ม 1200x1600 ไม่ครอป; (2) ขนาดมือตอนเล็ง Camera2 ต่ำกว่า 0.50 แค่ 1/80 ครั้ง vs CameraX 23/94 (ผู้ใช้: ถอยมือแล้ว Camera2 ไม่ขึ้น "มือเล็กเกินไป") ยังไม่รู้สาเหตุ
- **ศึกษาต่อ** (1) เรื่องครอปภาพถ่าย: **ไม่ใช่ความต่าง** — CameraX ก็ตรวจและบันทึกจากภาพเต็ม (`pixelCropApplied=false`, cropRect เป็นแค่ข้อมูลใน log) ผมสรุปผิดก่อนหน้า; (2) "มือเล็กเกินไป": ข้อความตอนเล็งเรียงลำดับ ตำแหน่งในกรอบ (`HandPlacementRules`) มาก่อนขนาดมือ ทั้งสองกล้อง แต่ log ไม่ได้บันทึกข้อความที่ขึ้นจริง จึงยังบอกไม่ได้ว่า Camera2 ขึ้นอะไรแทน — ต้องเพิ่ม log (เวอร์ชันทดสอบ) แล้วถ่ายซ้ำ
- **ยังไม่ได้แก้**

## 2026-11-26 · C9 Release หน้ามือใช้ Camera2 + ทางสำรอง (ผู้ใช้อนุมัติแบบ A)

- **สิ่งที่แก้** [FaceCameraDebugSwitch.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCameraDebugSwitch.kt) `handUseCamera2 = !handForcedCameraX && !fallbackActive` (ทุก build); [MainActivity.kt](../app/src/main/java/com/example/facehandscanner/MainActivity.kt) ปุ่มทดสอบกลับด้าน → "หน้ามือใช้ CameraX (ทดสอบ)"; rollback `rollback/before-release-hand-camera2-C9-20261126`
- **ทดสอบ** unit test 593 ผ่าน, Release build ผ่าน; Release บน Tecno (สคริปต์ ไม่ใช้มือจริง): หน้ามือเปิดผ่าน Camera2 กล้องหน้า FIXED_30 / หลัง NORMAL ไม่มี FATAL
- **หน่วยความจำ (TOTAL PSS, Release, หน้ามือเปิดค้าง)** CameraX ก่อนเปลี่ยน: หน้า 456–473 MB, หลัง 452–476 MB; Camera2 หลังเปลี่ยน: หน้า 497–541 MB (+40–70), หลัง 488–496 MB (+20–35) — **Camera2 ใช้มากกว่า ~10%** ยังไม่รู้สาเหตุ (สงสัยภาพครอปใหม่ทุกรอบตรวจ 2 MB และบัฟเฟอร์ภาพถ่าย); [ไฟล์](../build/release-hand-c9-20261126/)
- **ยังไม่ได้ทดสอบ** ถ่ายมือจริงบน Release

## 2026-11-26 · หน้ามือ Camera2: ครอปภาพตรวจให้ตรงกับจอ (ผู้ใช้อนุมัติ)

- **สิ่งที่แก้** [HandCameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/HandCameraPreview.kt) `camera2ViewSnapshot`: วาด `textureView.bitmap` ด้วย `getTransform()` ของ view (getBitmap ไม่ใส่ transform ครอปให้); rollback `rollback/before-hand-snapshot-crop-20261126`
- **ทดสอบ** unit test 593 ผ่าน, Release คอมไพล์ผ่าน; Tecno [log](../build/hand-snapshot-crop-20261126/log.txt): **กล้องหน้า** ขนาดมือ median 0.59 (ก่อนแก้ 0.52; CameraX 0.64), ต่ำกว่าเกณฑ์ 2% (ก่อนแก้ 28%), ถ่ายผ่านและบันทึก; **กล้องหลัง** ขนาดมือ 0.59 ต่ำกว่าเกณฑ์ 0% แต่ภาพถ่าย 2/2 ไม่ผ่านความชัด (ขอบนิ้วชัด 2/4, ลายฝ่ามือไม่พอ) ไฟส่องมือปิดอยู่ (เพิ่งเปลี่ยนเป็นกดเอง)
- **กรอบกล้องหลังเล็กกว่า** พื้นที่ภาพ 720x624 vs หน้า 720x736 เพราะแถบปุ่มไฟส่องมือด้านบน (ออกแบบเดิม มีทั้ง CameraX และ Camera2) ไม่ใช่ผลจาก Camera2
- **ถ่ายเทียบกล้องหลัง** [log](../build/hand-snapshot-crop-20261126/log_back.txt): Camera2 + กดเปิดไฟเอง → ผ่าน 2/3 (อีก 1 มือเล็กเกินไป) บันทึกได้; CameraX ไม่เปิดไฟ → 2/2 ไม่ผ่าน "มือเล็กเกินไป" ที่ภาพถ่าย (ตอนเล็งผ่าน; ครอปภาพถ่าย Rect(0,280-1200,1320)) — ไม่ได้ถึงขั้นวัดความชัด จึงเทียบความชัดไม่ได้ตรง ๆ แต่ Camera2 มีไฟผ่าน แปลว่าที่ไม่ผ่านก่อนหน้าน่าจะเพราะแสงไม่พอ (ไม่มีไฟ) มากกว่า Camera2

## 2026-11-26 · หน้ามือ: ไฟส่องมือกดเองเท่านั้น + ทดสอบมือจริง Camera2 เทียบ CameraX

- **สิ่งที่แก้ (ผู้ใช้ตัดสินใจ)** [HandCameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/HandCameraPreview.kt) `setRearTorchAutomatically(true)` ไม่เปิดไฟแล้ว (ทั้ง CameraX/Camera2) ปิดไฟยังทำงาน; ข้อความแนะนำ → "กล้องหลังมีปุ่มไฟส่องมือ กดเปิดได้เมื่อฝ่ามือมืด"; rollback `rollback/before-torch-manual-20261126`
- **ทดสอบ** unit test 593 ผ่าน, Release คอมไพล์ผ่าน; Tecno [log](../build/hand-live-c9prep-20261126/log.txt): ไฟไม่ติดเอง กดเปิด/ปิดได้ (ผู้ใช้ยืนยัน), ปิดจอแล้วภาพสดกลับมา (ผู้ใช้ยืนยัน), Camera2 ถ่ายผ่านและบันทึก (มือ 743x952, ฝ่ามือ 720x720 จากภาพ 1200x1600)
- **พบปัญหา (ต่างจาก CameraX)** ขนาดมือเทียบภาพตอนเล็ง: CameraX กล้องหน้า median 0.64 (ต่ำกว่า 0.50 = 0%) vs Camera2 กล้องหน้า 0.52 (28% ต่ำกว่าเกณฑ์), กล้องหลัง 0.57 — ผู้ใช้: Camera2 ข้อความสลับ "มือเล็กเกินไป"/"ถอยมือ" ถ่ายยาก, CameraX วางมือในกรอบก็ถ่ายได้; สมมติฐาน: `textureView.bitmap` ไม่รวม transform ที่ครอปภาพ ภาพตรวจจึงเป็นเฟรม 4:3 เต็มที่ถูกบีบแนวตั้ง (~0.77 เท่า ตรงกับ 0.64→0.52) — ข้อสรุป C6 ว่าภาพตรวจ "เหมือน CameraX" จึงไม่ถูกต้องเรื่องนี้ รอผู้ใช้อนุมัติแก้

## 2026-11-26 · ตรวจคลิป Release รอบสอง (build 10:24, ผู้ใช้ถ่าย 10:41 และ 11:09)

- **ตรงตามคาด** A1 หน้าปกติ ผ่าน 3 ครั้ง, A2 แว่นใส ผ่าน 3 ครั้ง, B1 แว่นสะท้อนทับตา, B2 ผมบังตา, B4 มือบังหน้า, B5 หลับตา/หลับตาข้างเดียว ไม่ผ่านถูกต้อง; **B7 แว่นดำ** (น้ำเงิน, น้ำตาล) ไม่ผ่านทุกครั้งด้วย "กรุณาถอดแว่นเลนส์ทึบ…" (ข้อ 3 แก้ได้); **B8 เอียงมาก** ตอนเล็งขึ้น "ตั้งศีรษะตรง ไม่เอียง" ไม่ถ่าย, เอียงน้อย (< 25°) ผ่านตามเกณฑ์
- **ยังไม่ตรง** B3 แสงย้อน: ข้อความยังสลับกับนับถอยหลัง แต่ช้าลง (ราวทุก 2–4 วิ แทนเกือบทุกเฟรม) แล้วถ่ายและไม่ผ่านแสงย้อน — ตัวกันกระพริบ 1.5 วิ สั้นกว่าช่วงที่ภาพสดหลุดจากแสงย้อน
- **ยังไม่ได้ถ่าย** A3 แสงสะท้อนขอบเลนส์, B6 หมวก; เฟรมที่ `build/clips-20261126/round2/`

## 2026-11-26 · แสงย้อนไม่กระพริบ + ข้อความตามืดบอกแว่นดำ (ผู้ใช้อนุมัติข้อ 1 และ 3)

- **ศึกษา** log Camera2 25 พ.ย. 25 ภาพ: ค่าแสงภาพสดกับภาพถ่ายต่างกันมาก (แสงย้อน 3 ภาพ: สด p90 180–199 spread 102–149 / ภาพถ่าย p90 126–138 spread 60–66; ปกติ: สด 169–190 / 80–134, ภาพถ่าย 160–181 / 53–71) — ค่าภาพสดของแสงย้อนกับปกติปนกัน จึง**ไม่ทำ**ส่วน "เกณฑ์ตอนเล็งเข้มขึ้น" (จะกันภาพปกติด้วย)
- **สิ่งที่แก้** [FaceLightLatch.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceLightLatch.kt) (ตอนเล็งเท่านั้น): เห็นแสงย้อนแล้วค้างไว้จนดีต่อเนื่อง 1.5 วิ; [FaceEyeQuality.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceEyeQuality.kt) ข้อความตามืด → "ดวงตามืดเกินไป หากใส่แว่นดำหรือแว่นเลนส์สี กรุณาถอดออก…" ผลผ่าน/ไม่ผ่านไม่เปลี่ยน; rollback `rollback/before-light-latch-dark-msg-20261126`
- **ทดสอบ** unit test 593 ผ่าน (+4), Release คอมไพล์ผ่าน, replay 49 รูปเท่าเดิม [replay.json](../build/light-latch-20261126/replay.json); Tecno (debug) [log](../build/light-latch-20261126/live_log.txt): แว่นดำ 4 ภาพไม่ผ่านทั้งหมด ข้อความพูดถึงแว่นดำทุกภาพ (แว่นเลนส์ทึบ 3, ข้อความตามืดใหม่ 1); แสงย้อน 2 ภาพไม่ผ่านตามเดิม แต่รอบนี้ตอนเล็ง**ไม่เคยขึ้นแสงย้อนเลย** ตัวกันกระพริบจึงยังไม่ได้ถูกใช้จริง
- **ทดสอบรอบสอง (แสงย้อน)** [log](../build/light-latch-20261126/live_log2.txt): ถือมือถือห่าง → ตอนเล็งขึ้นแสงย้อนค้างนิ่ง ไม่นับถอยหลัง (ตัวกันกระพริบทำงาน); หน้าใกล้ → ภาพสด READY (p90 146–175, spread 67–111) แต่ภาพถ่าย BACKLIT (p90 127–129, spread 39–41) 2/2 — ภาพถ่ายมืดกว่าภาพสดชัดเจน แม้คำขอถ่ายใส่จุดวัดแสงที่หน้าแล้ว ยังไม่รู้สาเหตุ
- **Release** build 10:24 ลง Tecno แล้ว (107.6 MB, ไม่ใช่ debuggable, หน้าแรกไม่มีปุ่มทดสอบ) มีตัวกันกระพริบ + ข้อความตามืดใหม่ — ผู้ใช้ตกลงไม่ศึกษาเรื่องภาพถ่ายมืดกว่าภาพสดตอนนี้ (ผลยังปฏิเสธถูก); ผู้ใช้ตัดคลิปหน้ากากและฮิญาบออก

## 2026-11-26 · ตรวจคลิป Release ชุด A/B (ผู้ใช้ถ่าย 09:25–09:28)

- **ตรงตามคาด** A1 ผ่าน (ขึ้น "ภาพผ่านแล้ว กำลังบันทึก…" ก่อน "บันทึกภาพใบหน้าแล้ว"), B1 แว่นสะท้อนทับตา ไม่ผ่าน, B2 ผมถึงเปลือกตาบน ไม่ผ่าน, B3 แสงย้อน ไม่ผ่าน, B4 มือบังหน้า ไม่ผ่าน ("กรุณานำมือออกจากบริเวณใบหน้า"), B5 หลับตา ไม่ผ่าน (ข้อความกว้าง "ยังยืนยันการเปิดตา…")
- **ไม่ตรง** (1) B3 ข้อความสดสลับ "แสงย้อน หรือมีสิ่งปิดหน้า" ↔ "ค้างนิ่งอีก 2 วินาที" ~2 วิ แล้วนับถอยหลังถ่าย แต่ภาพถ่ายไม่ผ่านแสงย้อน — ตรวจสดกับตรวจภาพถ่ายตัดสินไม่ตรงกัน; (2) B9 เอียงศีรษะ **ผ่าน** — เอียงราว 15–20° (ประมาณจากคลิป) ต่ำกว่าเกณฑ์ `MAX_ROLL = 25°` จึงผ่านตามเกณฑ์ปัจจุบัน; (3) B8 แว่นดำ ไม่ผ่านทุกครั้ง แต่ 2/3 ครั้งขึ้น "กรุณาเปิดหน้าให้แสงส่องถึงดวงตา" แทนข้อความแว่นดำ
- **ยังไม่ได้ถ่าย** A2, A3, A5, B6, B7; ยังไม่มี log (Release) — เฟรมจากคลิปที่ `build/clips-20261126/`

## 2026-11-26 · หน้าใบหน้า: ขึ้นผลก่อนบันทึกเสร็จ (ผู้ใช้อนุมัติข้อ 1 จากการวัดเวลาถ่าย)

- **ที่มา** วัดจาก log Release 25 พ.ย.: หลังค้างนิ่ง 2 วิ → วัดแสง+ถ่าย ~0.55 วิ → ตรวจ ~1.4–2 วิ (หาใบหน้า ~0.42, สิ่งปิดบัง ~0.8) → บันทึก PNG ~0.6 วิ; เท่ากับสมัย CameraX (24 พ.ย.) ไม่ใช่ผลจาก Camera2
- **สิ่งที่แก้** [FaceCaptureProcessor.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt) `onVerifiedPreview` ส่งสำเนาย่อ (≤1024) ของภาพที่ผ่านทุกข้อแล้ว; [CameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/CameraPreview.kt) เปิดหน้าต่างผลทันที; [SavedFaceCaptureDialog.kt](../app/src/main/java/com/example/facehandscanner/camera/SavedFaceCaptureDialog.kt) "ภาพผ่านแล้ว กำลังบันทึก…" ปุ่มกดไม่ได้จนไฟล์มีจริง แล้วเปลี่ยนเป็น "บันทึกภาพใบหน้าแล้ว"; บันทึกพัง/ออกจากแอป → ปิดหน้าต่างและแจ้งถ่ายใหม่ เกณฑ์ตรวจไม่เปลี่ยน; rollback `rollback/before-early-result-20261125`
- **ทดสอบ** unit test 589 ผ่าน, Release คอมไพล์ผ่าน; replay 49 รูปผลและข้อความเท่าเดิมทุกรูป (median 1582 ms, รอบก่อน ๆ 1518–1558) [replay.json](../build/early-result-20261125/replay.json); Tecno หน้าจริง 5 ภาพ (กลางคืน): ผ่าน 3 ขึ้นผลก่อนบันทึกเสร็จ **0.56–0.68 วิ** (กดถ่าย→เห็นผล 2.4–3.1 วิ), ไม่ชัด 2 (ปฏิเสธปกติ) ไม่ปิดตัว [log](../build/early-result-20261125/live_log2.txt)
- **Release** ลงบน Tecno แล้ว 26 พ.ย. 08:37 (107.6 MB, ไม่ใช่ debuggable): หน้าแรกเปิดได้ ไม่มีปุ่ม "(ทดสอบ)" — ผู้ใช้จะถ่ายคลิปชุด A/B ส่งพี่ออฟด้วยตัวนี้
- **ยังไม่ได้ทดสอบ** ออกจากแอประหว่าง "กำลังบันทึก…", ถ่ายหน้าจริงบน Release

## 2026-11-25 · C7–C8 หน้ามือ: โฟกัส/ถ่าย และปัญหากล้องบน Camera2 (ผู้ใช้อนุมัติ C6–C8) — ทดสอบยังไม่ครบ

- **สิ่งที่แก้** C7 [HandCameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/HandCameraPreview.kt): โฟกัส/วัดแสงที่มือผ่าน `focusAndMeter` แล้วถ่ายด้วย `takePhoto` → [HandFrameAnalyzer.kt](../app/src/main/java/com/example/facehandscanner/camera/HandFrameAnalyzer.kt) `analyzeCapturedJpeg` ตรวจภาพถ่ายด้วยเกณฑ์เดิม; C8: ปุ่มทดสอบ adb (แย่งกล้อง/หยุดเฟรม/ตั้งค่าพัง) บนหน้ามือ (เฉพาะรุ่นทดสอบ) และสำรองไป CameraX เมื่อ Camera2 ใช้ไม่ได้ (ลอง NORMAL ก่อนตามลำดับเดิม) ใช้ธงเดียวกับหน้าใบหน้า
- **ทดสอบแล้ว** unit test 589 ผ่าน, Release คอมไพล์ผ่าน; บน Tecno: หน้าใบหน้าปกติ (Camera2), หน้ามือ Camera2 เปิดได้, กดถ่ายโดยไม่มีมือไม่ค้าง/ไม่ปิดแอป, แย่งกล้อง → รอแล้วกลับมาใน 5 วินาที, หยุดเฟรม → เปิดใหม่ทันที, Home → กลับมาเปิดใหม่ ทุกครั้งตรวจมือกลับมาทำงาน (HandSnap 108–219 ต่อช่วง) ไม่มี FATAL ([log](../build/hand-camera2-c8-20261125/log.txt))
- **ทดสอบรอบสอง (หลังผู้ใช้ปลดล็อก)** ตั้งค่ากล้องพัง → หน้ามือสลับไป CameraX ทันทีในหน้าเดิม ตรวจมือต่อได้ (HandSnap 218), หน้าแรกขึ้นปุ่ม "เครื่องนี้สำรองไป CameraX (hand:…) — ล้าง", ล้างแล้วหน้าใบหน้ากลับเป็น Camera2 ปกติ, หน้ามือ CameraX เดิมเปิดได้ + Home กลับมาได้ ไม่มี FATAL ([log](../build/hand-camera2-c8b-20261125/log.txt))
- **ยังไม่ได้ทดสอบ** ปิดจอ/เปิดจอ (เครื่องล็อกด้วย PIN ต้องให้ผู้ใช้ทำ) และถ่ายมือจริง Camera2 เทียบ CameraX — รวมไว้รอบเดียว (ฉาก 38–43 ใน VIDEO_SHOTLIST); rollback ที่ `rollback/before-hand-capture-C7-20261125` และ `rollback/before-hand-issues-C8-20261125`

## 2026-11-25 · C6 หน้ามือแสดงพรีวิว/ตรวจมือสดด้วย Camera2 ผ่านสวิตช์ทดสอบ (ผู้ใช้อนุมัติ C6–C8)

- **สิ่งที่แก้** [Camera2FaceCamera.kt](../app/src/main/java/com/example/facehandscanner/camera/Camera2FaceCamera.kt): ตัวเลือก `withAnalysis=false` (ไม่มีสตรีม YUV), `previewMaxLong`, `fixedFps` (ใส่ในคำขอพรีวิว+ถ่ายถ้ากล้องรองรับ), `setTorch`/`hasFlash`, สัญญาณ `streaming` เฟรมแรก, ภาพถ่ายไม่เกิน 5MP (หน้าใบหน้า Tecno ยัง 1600x1200); [HandCameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/HandCameraPreview.kt): สวิตช์ทดสอบ → TextureView + `openCamera2` (กติกาเปิดเดิม FIXED_30 → NORMAL, พร้อมเมื่อเฟรมแรก, เปิด/ปิดตาม lifecycle, ไฟส่องอัตโนมัติ/ปุ่ม, ปัญหากล้องผ่านทางเดิม), ภาพสำเนาพรีวิวจาก `textureView.bitmap`; [HandFrameAnalyzer.kt](../app/src/main/java/com/example/facehandscanner/camera/HandFrameAnalyzer.kt) `analyzePreviewSnap` รับ transform เป็น null ได้ + ผลมี `viewSpace`; [HandCoordinateMapper.kt](../app/src/main/java/com/example/facehandscanner/camera/HandCoordinateMapper.kt) แปลงผลภาพสำเนาโดยไม่ใช้ CameraX; [FaceCameraDebugSwitch.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCameraDebugSwitch.kt) + [MainActivity.kt](../app/src/main/java/com/example/facehandscanner/MainActivity.kt) ปุ่ม "หน้ามือใช้ Camera2 (ทดสอบ)" (ค่าเริ่มต้นปิด); rollback [before-hand-camera2-C6-20261125](../rollback/before-hand-camera2-C6-20261125)
- **ทดสอบ** unit test 589 ผ่าน, Release ผ่าน; Tecno [log.txt](../build/hand-camera2-c6-20261125/log.txt): หน้าใบหน้ายังเปิด Camera2 ปกติ; หน้ามือ Camera2 กล้องหน้า: ไม่มีสตรีมวิเคราะห์, พรีวิว 640x480 และภาพถ่าย 1600x1200 เท่า CameraX, FIXED_30 ใช้ได้, ภาพสำเนา 720x736 เท่า CameraX ~10/วิ คัดลอก 5 ms (CameraX 27) ตรวจ 68–78 ms (CameraX 118–213), โฮม/กลับ เปิดใหม่ได้; กล้องหลัง: มีแฟลช ไฟเปิดเอง และปุ่มปิดไฟใช้ได้; ปิดสวิตช์ → หน้ามือ CameraX ปกติ; ไม่เด้ง
- **ยังไม่ได้ทำ** โฟกัส/ถ่ายมือบน Camera2 (C7) — ตอนนี้กดถ่ายบน Camera2 ยังไม่ทำงาน; ตรวจมือจริงยังไม่ได้ทดสอบ (ไม่มีมือในภาพ)

## 2026-11-25 · C5-4 เวอร์ชันจริงให้หน้าใบหน้าใช้ Camera2 พร้อมทางสำรอง CameraX (แบบ B ผู้ใช้อนุมัติ)

- **สิ่งที่แก้** [FaceCameraDebugSwitch.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCameraDebugSwitch.kt): ทุกเวอร์ชันใช้ Camera2 ยกเว้น (เวอร์ชันทดสอบ) บังคับ CameraX หรือเครื่องนี้สำรองไป CameraX แล้ว (จำไว้จนแอปอัปเดต ผูกกับ `lastUpdateTime`); [Camera2IssueRules.kt](../app/src/main/java/com/example/facehandscanner/core/Camera2IssueRules.kt) `Decision.fallback` เฉพาะ ตั้งค่าเซสชันไม่สำเร็จ / เปิดไม่สำเร็จแบบไม่รู้สาเหตุ / กล้องผิดพลาดร้ายแรงซ้ำ (ไม่ใช่ถูกแย่ง ห้ามใช้ บริการกล้อง ภาพค้าง); [Camera2FaceCamera.kt](../app/src/main/java/com/example/facehandscanner/camera/Camera2FaceCamera.kt) ปิดตัวเองก่อนแล้ว `onFallback`, `debugSimulateSetupFailure`; [CameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/CameraPreview.kt) สร้างหน้าใหม่บน CameraX ทันที (`key(useCamera2)` ให้สลับตัวแสดงพรีวิว), คำสั่ง adb `DEBUG_CAMERA2_SETUP_FAIL`; [MainActivity.kt](../app/src/main/java/com/example/facehandscanner/MainActivity.kt) ปุ่ม "หน้าสแกนใช้ CameraX (ทดสอบ)" + "ล้าง" การสำรอง; rollback [before-release-camera2-C5-4-20261125](../rollback/before-release-camera2-C5-4-20261125)
- **บั๊กระหว่างทำ (แก้แล้ว)** หลังสำรอง หน้าไม่สลับตัวแสดงพรีวิว (AndroidView สร้างครั้งเดียว) จนกว่าจะเข้าใหม่; ปุ่มล้างบนหน้าแรกไม่ขึ้น (อ่านค่าครั้งเดียว)
- **ทดสอบ** unit test 589 ผ่าน (+1), Release build ผ่าน; เวอร์ชันทดสอบ [fallback_log.txt](../build/release-camera2-c54-20261125/fallback_log.txt): Camera2 ค่าเริ่มต้น → จำลองตั้งค่าไม่สำเร็จ → ปิด Camera2 → CameraX เปิดใน 0.19 วิ ตรวจหน้าต่อ 9–15/วิ → เข้าใหม่ยัง CameraX → ปุ่มล้างขึ้น → ล้างแล้ว Camera2 กลับมา; **เวอร์ชันจริงบน Tecno** (ไม่ debuggable) [release_log.txt](../build/release-camera2-c54-20261125/release_log.txt): ไม่มีปุ่มทดสอบ, หน้าใบหน้าเปิด Camera2 (ไม่เปิด CameraX), กล้องหน้า/หลัง/โฮม ไม่เด้ง, PSS 283–291 MB; ผู้ใช้ถ่ายจริงบนเวอร์ชันจริง [live/log.txt](../build/release-camera2-c54-20261125/live/log.txt): กล้องหน้า บันทึก 3 ไม่ผ่าน 6, กล้องหลัง โฟกัสล็อกทุกครั้ง บันทึก 1 ไม่ผ่าน 1 (ใช้เวลาจัดท่า ~1.5 นาที), ไม่สำรอง ไม่เด้ง, PSS สูงสุด 758 MB; ข้อความไม่ผ่านแต่ละภาพไม่มีใน log เวอร์ชันจริง — **ผู้ใช้ยืนยันว่าขึ้นตรงตามที่ควรทุกข้อ** (ปกติ, แว่นสะท้อน, ผมทับตา, ย้อนแสง, มือใกล้หน้า, กล้องหลัง); ไม่ได้รัน replay (ไม่แตะทางถ่าย/ตรวจภาพ); ติดตั้งเวอร์ชันทดสอบกลับแล้ว
- **ยังไม่ได้ทดสอบ** ทางสำรองบนเครื่องที่ Camera2 พังจริง (ไม่มีเครื่อง), เครื่องอื่นนอกจาก Tecno

## 2026-11-25 · แว่นสะท้อนจาง: ลดประตูคะแนนแว่นของทางที่ 2 จาก 0.40 เป็น 0.10 (ผู้ใช้อนุมัติ)

- **สิ่งที่แก้** [FaceLensReflectionStudy.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceLensReflectionStudy.kt) `BRIGHT_GLASSES_MIN = .10f` (แสงจ้าทำให้คะแนนแว่นต่ำ: ภาพสด CameraX 0.37/0.16); unit test เพิ่มค่าจริงสองภาพนี้ + ภาพไม่ใส่แว่นหน้ามัน (0.0124/0.0015 ต้องผ่าน) + ขอบ 0.0999; rollback [before-lens-gate-010-20261125](../rollback/before-lens-gate-010-20261125)
- **ทดสอบ** unit test 588 ผ่าน, Release ผ่าน; replay 96 รูป [replay.json](../build/lens-gate-010-20261125/replay.json): 94 รูปที่เคยรันผลเท่ารอบ 0.40 ทุกรูป (ชุดเดิม 49 เท่าเดิม, ภาพไม่ใส่แว่นผ่านทั้งหมด, ชุดติดป้าย 33/40); ภาพสดแว่นสะท้อน **7/7 ไม่ผ่าน** (ใหม่ 2 ภาพ CameraX ด้วยทาง "bright" คะแนนแว่น 0.37, 0.16)
- **ถ่ายจริง CameraX (ผู้ใช้)** [live/log.txt](../build/lens-gate-010-20261125/live/log.txt): แว่นสะท้อนทับตา 2/2 ไม่ผ่าน ✅ (1 ภาพ "ยังเห็นดวงตาผ่านเลนส์ไม่ชัด…" ก่อนถึงกฎเลนส์, 1 ภาพ "มีแสงสะท้อนบังบริเวณตา…" ทาง bright); แว่นไม่สะท้อนทับตา 2/2 บันทึก ✅ (bright 1.13/1.04); ไม่ใส่แว่น บันทึก ✅
- **สรุป** แว่นสะท้อนทับตาไม่ผ่านทั้ง Camera2 และ CameraX; ชุดติดป้าย 33/40; **ยังต้องตรวจ** ภาพจากคนอื่น/แว่นแบบอื่น (ผู้ใช้กำลังหา), ภาพไม่ใส่แว่นหน้ามันที่คะแนนแว่น 0.1–0.4, D15/D17 สะท้อนจางมาก

## 2026-11-25 · แว่นสะท้อนจาง: เพิ่มทางที่ 2 ของกฎเลนส์ (แบบ A ผู้ใช้อนุมัติ)

- **สิ่งที่แก้** [FaceLensReflectionStudy.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceLensReflectionStudy.kt) `FaceLensReflectionRules.reason`: เดิม (แว่น ≥ 0.65 และ bandBlob ≥ 2.9 = "band") **หรือ** ใหม่ (แว่น ≥ 0.40 และ bright ≥ 4.7 % และ bandBlob ≥ 0.2 = "bright"); [FaceCaptureProcessor.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt) log `path` + `bright`; ข้อความเดิม "มีแสงสะท้อนบังบริเวณตา…"; ศึกษา [GLASSES_FAINT_REFLECTION_BRIEF_2026-11-25.md](face/GLASSES_FAINT_REFLECTION_BRIEF_2026-11-25.md); rollback [before-lens-bright-path-20261125](../rollback/before-lens-bright-path-20261125)
- **ทดสอบ** unit test 588 ผ่าน (+3), Release ผ่าน; replay 94 รูปรอบเดียว [replay.json](../build/lens-bright-20261125/replay.json): ชุดเดิม 49 รูปเท่าเดิม; ชุดติดป้าย 40 รูปถูก **33/40** (เดิม 32) เปลี่ยนรูปเดียวคือ D08 → ไม่ผ่านด้วยทาง "bright" ตามคาด ไม่มีภาพ PASS เปลี่ยน; ภาพสด 5 ภาพ (Camera2 2 ภาพหมุนตั้งตรงแบบในแอป, CameraX 3) ไม่ผ่านทั้ง 5 ด้วยทาง "bright" (bright 4.96–11.47)
- **ยังผิด** D15, D17 (สะท้อนจางมาก), 4 ภาพเบลอ, A4 (เลนส์เคลือบ); **ยังต้องตรวจ** ถ่ายจริงแว่นสะท้อน/ไม่สะท้อน, รูปจากคนอื่น (ผู้ใช้กำลังหา)
- **ถ่ายจริงหลังแก้ (ผู้ใช้)** [live/log.txt](../build/lens-bright-20261125/live/log.txt): Camera2 แว่นสะท้อนทับตา 2/2 ไม่ผ่าน ✅ (ทาง band, bright); แว่นไม่สะท้อนทับตา 2/2 ผ่าน ✅; ไม่ใส่แว่นผ่าน ✅; **CameraX แว่นสะท้อนทับตา 2/2 ผ่าน ❌** — bandBlob 1.68/3.48, bright 8.18/12.20 สูงพอ แต่ **คะแนนแว่น 0.37/0.16** ต่ำกว่าประตู 0.40 (แสงสะท้อนจ้าทำให้ตัวจำแนกแว่นมองไม่เห็นแว่น); ไม่ใช่ความต่างของกล้อง (รอบ C5-3d Camera2 ได้คะแนน 0.44/0.53, CameraX 0.61–0.99)
- **ตรวจภาพไม่ใส่แว่นใน replay** ที่ bright ≥ 4.7 และ band ≥ 0.2: 4 รูป (beard/cap) คะแนนแว่น 0.00004–0.0124 → ต้องมีประตูคะแนนแว่น แต่ 0.10 ยังแยกได้ทุกรูปที่มี; ข้อเสนอ: ลดประตูทางที่ 2 จาก 0.40 เป็น 0.10 (รออนุมัติ)

## 2026-11-25 · C5-3d ถ่ายจริงเทียบ Camera2 กับ CameraX บนหน้าสแกนจริง (ผู้ใช้ถ่าย) — ผลตรงกันทุกกรณี; พบแว่นสะท้อนผ่านทั้งสองแบบ

- **ผล** [face-screen-live-c53d-20261125](../build/face-screen-live-c53d-20261125) (รอบ A Camera2 13:46–13:53, รอบ B CameraX 14:00–14:04; ข้อความจาก JPEG debug):

  | กรณี | Camera2 | CameraX |
  |---|---|---|
  | หน้าปกติ | บันทึก 3/3 | บันทึก 5/5 |
  | แว่นมีแสงสะท้อน | 1 ไม่ผ่าน ("ถอดแว่นเลนส์ทึบ…") **2 ผ่าน** | **3 ผ่าน** |
  | ผมทับตา | ไม่ผ่าน "ปัดผมที่บังตาออก" | ไม่ผ่าน 2/2 เหมือนกัน |
  | ย้อนแสง | ไม่ผ่าน "แสงด้านหลังแรงกว่าใบหน้า" | ไม่ผ่าน 2/2 เหมือนกัน |
  | มือใกล้หน้า | ถ่ายแล้วไม่ผ่าน "นำมือออก…" | ถ่ายแล้วไม่ผ่าน 2/2 เหมือนกัน |
  | กล้องหลัง | AF ล็อก 0.2 วิ บันทึก 2/2 | AF ล็อก บันทึก 2/3 (1 "นำมือออก") |

  ขั้นโฟกัสกล้องหน้า (ไม่มี AF) เสร็จ 0.05–0.15 วิ ทั้งคู่ "unconfirmed" เหมือน CameraX; กดชัตเตอร์ถึงตรวจเสร็จ 1.4–5.9 วิ (ภาพแรกโหลดโมเดล); ไม่เด้ง; หน่วยความจำ PSS รอบ A สูงสุด 809 MB, รอบ B 921 MB (รอบ B เริ่มที่ 818 MB เพราะโมเดลจากรอบ A ยังค้าง โปรเซสเดียวกัน — เทียบกันตรง ๆ ไม่ได้)
- **แว่นสะท้อนผ่าน** (ผู้ใช้แจ้ง): ทั้ง Camera2 และ CameraX — **ไม่ใช่ผลจาก Camera2**; ค่ากฎเลนส์ (`lens_reflection_decision`): Camera2 bandBlob 3.15 แต่คะแนนแว่น 0.44 (< 0.65) และ 2.85 (< 2.9); CameraX 2.49 / 0.30 / 2.60 (< 2.9) → ตกเกณฑ์ D3-5 (`BAND_BLOB_MIN 2.9`, `GLASSES_MIN 0.65`) แบบเดียวกับกลุ่ม "แสงสะท้อนจาง" ที่ค้างอยู่ — ภาพคู่ [glasses_candidates.jpg](../build/face-screen-live-c53d-20261125/glasses_candidates.jpg) (135139, 135151, 140213, 140224, 140233)
- **สรุป C5-3** Camera2 บนหน้าสแกนจริงทำงานตรงกับ CameraX ทุกกรณีที่ทดสอบ (ทดสอบเฉพาะ Tecno, ผู้ทดสอบ 1–2 คน); ทาง CameraX ที่ถูกจัดโค้ดใหม่ใน C5-3b ถ่ายจริงได้ปกติ
- **ค้าง** กฎแว่นสะท้อนจาง (ข้อ 3) — ภาพ 5 รูปนี้ใช้เป็นชุดปรับเกณฑ์ได้; C5-4 รออนุมัติแยก

## 2026-11-25 · C5-3c หน้าสแกนจริง (Camera2): ปัญหากล้อง/ภาพค้าง/ถ่ายใหม่ (ผู้ใช้อนุมัติ C5-3b–d)

- **สิ่งที่แก้** [CameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/CameraPreview.kt): ตัวรับคำสั่ง adb เฉพาะเวอร์ชันทดสอบ `DEBUG_CAMERA2_GRAB` (แย่งกล้อง 5 วิ) / `DEBUG_CAMERA2_STOP_FRAMES` (หยุดส่งภาพ) เพราะหน้าจริงไม่มีปุ่มทดสอบ; `grabCameraForTest` เป็น internal; ปัญหากล้องผ่าน `cameraIssue()` เดิม (ต่อไว้ตั้งแต่ C5-3a); rollback [before-face-screen-issues-C5-3c-20261125](../rollback/before-face-screen-issues-C5-3c-20261125)
- **ทดสอบ** unit test 585, Release ผ่าน; Tecno [log.txt](../build/face-screen-issues-c53c-20261125/log.txt): แย่งกล้อง → "กล้องถูกแอปอื่นใช้อยู่ กำลังรอให้กล้องว่าง" → กลับมาเอง ตรวจหน้า 11–12/วิ; หยุดส่งภาพ → จับได้ 3.4 วิ เปิดใหม่เอง ตรวจหน้ากลับมา; หยุดซ้ำทันที → "กล้องไม่ส่งภาพ ลองสลับกล้อง หรือรีสตาร์ทเครื่อง" + ปุ่ม "ถ่ายใบหน้าอีกครั้ง" → กดแล้วกล้องและตรวจหน้ากลับมา; โฮม/กลับ ตรวจหน้ากลับมา; ไม่เด้ง (ไม่รัน replay: ไม่แตะทางถ่าย/ตรวจภาพ)

## 2026-11-25 · C5-3b หน้าสแกนจริง (Camera2): โฟกัส/วัดแสงที่หน้า + ถ่ายอัตโนมัติ (ผู้ใช้อนุมัติ C5-3b–d)

- **สิ่งที่แก้** [Camera2FaceCamera.kt](../app/src/main/java/com/example/facehandscanner/camera/Camera2FaceCamera.kt): `focusAndMeter` (กรอบ AE/AF ที่กลางหน้า, AF trigger ถ้ามี AF, ผล completed/unconfirmed/unsupported/unavailable แบบ CameraX, ยกเลิกเองหลัง 5 วิ), `cancelFocus`, `takePhoto` ใช้กรอบจากขั้นโฟกัส; [CameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/CameraPreview.kt): ขั้น FOCUS/CAPTURE เดิมเรียก Camera2 เมื่อเปิดสวิตช์ (เอา "ยังไม่ถ่ายภาพ" ออก); ส่วนจัดการ JPEG หลังถ่าย (ตรวจ/บันทึก/ทิ้งผลตอนพัก/เก็บภาพ debug) แยกเป็น `handleShot` ใช้ร่วม CameraX/Camera2 — **ทาง CameraX ถูกจัดโค้ดใหม่ (ลำดับเดิม)**; viewport ภาพ Camera2 จากขนาดจอเต็ม; rollback [before-face-screen-capture-C5-3b-20261125](../rollback/before-face-screen-capture-C5-3b-20261125)
- **ทดสอบ** unit test 585, Release ผ่าน, replay 49 รูปเท่าเดิม (median 1518 ms; ไฟล์ทดสอบชุดที่สองติดตั้งค้าง ใช้ตัวเดิมที่ไม่เปลี่ยน); Tecno [log.txt](../build/face-screen-capture-c53b-20261125/log.txt): หน้าจริงทั้ง Camera2/CameraX เปิด/ตรวจหน้า/โฮม/สลับกล้อง ไม่เด้ง
- **ยังไม่ได้ทดสอบ** การถ่ายอัตโนมัติจริงทั้งสองแบบ (ต้องมีหน้าคน) — รวมไว้ในรอบถ่ายจริง C5-3d; ทาง CameraX ต้องถ่ายจริงด้วยเพราะถูกจัดโค้ดใหม่

## 2026-11-25 · C5-3a หน้าสแกนจริงแสดงพรีวิว/ตรวจหน้าด้วย Camera2 ผ่านสวิตช์เวอร์ชันทดสอบ (แบบ B ผู้ใช้อนุมัติ)

- **สิ่งที่แก้** [FaceCameraDebugSwitch.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCameraDebugSwitch.kt) ใหม่ (DEBUG เท่านั้น จำค่าใน prefs); [MainActivity.kt](../app/src/main/java/com/example/facehandscanner/MainActivity.kt) ปุ่ม "หน้าสแกนใช้ Camera2 (ทดสอบ): เปิด/ปิด"; [CameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/CameraPreview.kt): เมื่อเปิดสวิตช์ ใช้ TextureView + `Camera2FaceCamera` + `ownMapToPreview`/`ownGuideToSource`, เปิด/ปิดตาม lifecycle, `setLiveEnabled` → เปิด/ปิดส่งภาพไปตรวจ, ปัญหากล้อง → `cameraIssue()` เดิม, กล้องหน้า/หลัง; ขั้นโฟกัส/ถ่ายยังไม่ทำ (ขึ้น "ทดสอบ Camera2: ขั้นนี้ยังไม่ถ่ายภาพ"); ทาง CameraX ไม่เปลี่ยน ยกเว้นการแปลงพิกัดย้ายเข้าฟังก์ชันกลาง `mapFaces`/`guideInSource`; `camera2ApplyTransform`/`camera2DisplayRotation` ใช้ร่วมกับหน้าทดสอบ; rollback [before-face-screen-camera2-C5-3a-20261125](../rollback/before-face-screen-camera2-C5-3a-20261125)
- **บั๊กที่เจอระหว่างทดสอบและแก้แล้ว** หน้าจริงสั่งเปิดกล้องซ้ำสองครั้ง (พรีวิวพร้อม + lifecycle ส่งสถานะซ้ำตอนลงทะเบียน) → ครั้งที่สองตัดครั้งแรก การตรวจหน้าไม่เริ่ม; แก้ใน `Camera2FaceCamera.open`: ข้ามถ้ากำลังเปิด/เปิดแล้ว, กล้องที่เปิดเสร็จหลังถูกสั่งปิดจะถูกปิดทันที; rollback [before-double-open-fix-20261125](../rollback/before-double-open-fix-20261125)
- **ทดสอบ** unit test 585 ผ่าน, Release ผ่าน, replay 49 รูปเท่าเดิม (median 1558 ms); Tecno [log.txt](../build/face-screen-camera2-c53a-20261125/log.txt): เปิดสวิตช์ → หน้าจริงเปิด Camera2 ครั้งเดียวทุกครั้ง (เปิด 5 ปิด 4 + ออกจากหน้า), ตรวจหน้า 10–13 ครั้ง/วิ ทันทีหลังเปิดทุกครั้ง (เข้าใหม่, โฮม/กลับ, สลับกล้องหลัง, กลับกล้องหน้า); ปิดสวิตช์ → CameraX ปกติ 11.5–11.9 ครั้ง/วิ; ไม่เด้ง
- **ผู้ใช้เทียบคนจริง กล้องหลัง สลับต่อกันที่เดิม** [side_by_side.txt](../build/face-screen-camera2-c53a-20261125/side_by_side.txt) (`stage=preview_light` เฉพาะเห็นหน้า 1 คน):

  | | Camera2 (22 ค่า) | CameraX (20 ค่า) |
  |---|---|---|
  | ผลแสง | READY 21, แสงแรงเกินไป 1 | READY 20 |
  | ความสว่างหน้าเฉลี่ย (median) | 151 | 147 |
  | สัดส่วนจุดสว่างจ้า (median / สูงสุด) | 0.115 / 0.252 | 0.107 / 0.124 |
  | ความสว่างฉากหลัง | 111 | 109 |

  เกณฑ์แสงแรงเกินไป: เฉลี่ย > 210 หรือจุดสว่างจ้า ≥ 0.15 — สองแบบใกล้กันมาก Camera2 สว่างกว่า ~3% ครั้งเดียวที่เกินมาจากค่าพุ่งชั่วขณะ (0.252); สรุป: **Camera2 ไม่ได้ทำให้หน้าสว่างกว่าอย่างมีนัย** ที่ C5-2 เห็น 6/24 น่าจะเพราะฉาก/ท่าต่างกัน (ถ่ายห่าง 10 นาที); ถ่ายรอบเดียว ไม่ได้ทำรอบที่สอง
- **ยังเหลือ** log "camera_opened" ของหน้าจริงพิมพ์ซ้ำตอนคำสั่งเปิดถูกข้าม (แค่ log); โฟกัส/ถ่ายภาพคือ C5-3b

## 2026-11-25 · แก้บั๊ก "วงรีค้าง": เปิดกล้องใหม่แล้วการตรวจหน้ากลับมา (ผู้ใช้อนุมัติ)

- **สิ่งที่แก้** [Camera2FaceCamera.kt](../app/src/main/java/com/example/facehandscanner/camera/Camera2FaceCamera.kt): `open()` คืนค่า `stopped = false`; ตัวรับภาพเก่าที่รอปิดเก็บเป็นรายการ (เดิมเก็บได้ตัวเดียว เปิด-ปิดเร็วอาจทิ้งตัวเก่าไม่ปิด); rollback [before-reopen-analysis-fix-20261125](../rollback/before-reopen-analysis-fix-20261125)
- **ทดสอบ** unit test 585 ผ่าน, Release ผ่าน, replay 49 รูปเท่าเดิม (median 1524 ms); Tecno ทดสอบซ้ำทั้งหมด (สลับกล้อง 12, กล้องหลังถ่าย 3, แย่งกล้อง, หยุดส่งภาพ, โฮม, สลับแอป, โฮม/กลับเร็ว 5, ออกระหว่างตรวจ, ปิดจอ) ไม่เด้ง [reopen-fix-20261125](../build/reopen-fix-20261125); **ตรวจใหม่: ทุกครั้งที่เปิดกล้องใหม่และเปิดค้าง ≥3 วิ มีผลวิเคราะห์ใหม่** 7/7 และ 6/6 (เปิด <3 วิ ตรวจไม่ได้เพราะ log ทุก 2 วิ)
- **ข้อควรรู้** กล้องหลังตอนเครื่องคว่ำ (มืด) วัดแสงไม่เสร็จใน 1 วิ: `lastAe=5` (ยังวัดแสงอยู่) `lastAf=1` (ยังหาโฟกัส) → ถ่ายเมื่อหมดเวลา 1.5 วิ; ตอนผู้ใช้ถ่ายคนจริงไม่หมดเวลา
- **ผู้ใช้ถ่ายคนจริงด้วยกล้องหลังซ้ำ** [manual_back.txt](../build/reopen-fix-20261125/manual_back.txt): วงรี/คำแนะนำขยับตามหน้า ✅; วัดแสงที่หน้าทำงาน 5/5 (`applied=true`) ✅; ผ่าน 4/5 (1 ภาพ "ยังยืนยันการเปิดตา…"); กดถึงได้ภาพ 0.89–1.33 วิ ไม่หมดเวลา
- **ข้อสังเกตใหม่** พรีวิวกล้องหลังขึ้น "แสงแรงเกินไป" 6 จาก 24 ช่วงที่เห็นหน้า ทั้งที่ผู้ใช้เห็นหน้าปกติ (ภาพถ่ายผ่าน) — พรีวิววัดแสงทั้งฉาก ไม่ได้วัดที่หน้า (หน้าจริงก็เป็นแบบนี้ก่อนขั้นโฟกัส); ยังไม่รู้ว่าหน้าจริง CameraX กล้องหลังในฉากเดียวกันขึ้นแบบเดียวกันไหม — ต้องเทียบ
- **เทียบหน้าจริง CameraX กล้องหลัง (ผู้ใช้ถ่าย ~10 นาทีหลัง)** [camerax_back.txt](../build/reopen-fix-20261125/camerax_back.txt): แสงแรงเกินไป 0 จาก 60 ช่วงที่เห็นหน้า (READY 59, TOO_DARK 1); ถ่ายได้ 2 + ไม่ผ่าน 1; ค่าที่กล้องตั้งตอนพรีวิวใกล้กัน (1/50 วิ ISO 1100–1700, ไม่มีกรอบวัดแสง, fps 14–30 ทั้งคู่) — **ยังสรุปไม่ได้** ว่า Camera2 ต่างจริงหรือฉาก/ท่าต่างกัน เพราะถ่ายห่างกัน 10 นาทีและไม่ได้บันทึกค่าความสว่างหน้า (`stage=preview_light`) ทั้งสองรอบ; จะเทียบแบบสลับทันทีพร้อมค่าความสว่างตอน C5-3 (หน้าจริงสลับ CameraX/Camera2 ได้ในที่เดียว)

## 2026-11-25 · C5-2 กล้องหลังใน Camera2 (ผู้ใช้อนุมัติ) — กล้องหลังใช้ได้ แต่พบบั๊ก: เปิดกล้องใหม่แล้วการตรวจหน้าไม่กลับมา ⚠️

- **สิ่งที่แก้** [Camera2Rules.kt](../app/src/main/java/com/example/facehandscanner/core/Camera2Rules.kt) `analysisRotation(sensor, display, front)` (หน้า 270 / หลัง 90) + unit test; [Camera2FaceCamera.kt](../app/src/main/java/com/example/facehandscanner/camera/Camera2FaceCamera.kt) `choose(front)`, `facingFront`, log สถานะ AE/AF ตอนวัดแสงหมดเวลา; หน้าทดสอบ: ปุ่ม "สลับกล้อง (ทดสอบ)" (ปิดก่อนเปิด), กรอบหน้าสะท้อนเฉพาะกล้องหน้า; rollback [before-back-camera-C5-2-20261125](../rollback/before-back-camera-C5-2-20261125)
- **ทดสอบ** unit test 585 ผ่าน, Release ผ่าน, replay 49 รูปเท่าเดิม (median 1383 ms); สลับ 12 รอบ เปิด 16 ปิด 16 ไม่เด้ง [back-camera-c52-20261125](../build/back-camera-c52-20261125); ผู้ใช้ถ่ายคนจริงด้วยกล้องหลัง 3 ภาพ [manual.txt](../build/back-camera-c52-20261125/manual.txt): ภาพตั้งตรง ไม่กลับซ้ายขวา 1600x1200, AF ล็อก (af=4) วัดแสง 0.48–0.76 วิ กดถึงได้ภาพ 0.8–1.1 วิ, ผ่าน 2 ไม่ผ่าน 1 ("ยังยืนยันการเปิดตา…"); กล้องหน้าหลังสลับกลับ ผ่าน 2/2
- **บั๊กที่พบ (ผู้ใช้เห็น "วงรีค้าง")** หลังกล้องถูกปิดแล้วเปิดใหม่ในหน้าเดิม (สลับกล้อง, พัก/กลับมา, แย่งกล้อง, ภาพค้าง) **ภาพไม่ถูกส่งไปตรวจหน้าอีกเลย**: `close()` ตั้ง `stopped = true` แต่ `open()` ไม่คืนค่า → ภาพใหม่ถูกทิ้งทั้งหมด พรีวิวยังเดิน แต่วงรี/คำแนะนำค้างที่ค่าสุดท้าย และวัดแสงที่หน้าไม่ทำงาน (`face=false`); มีมาตั้งแต่ E1 (25 พ.ย. เช้า) ยืนยันจาก log: ไม่มี `event=analysis` หลังเปิดใหม่ทุกครั้งใน [grab.txt](../build/camera2-issues-c41-20261125/grab.txt), [stall log](../build/camera2-stall-c42-20261125/log.txt), [lifecycle log](../build/camera2-lifecycle-c43-20261125/log.txt)
- **แก้ข้อสรุปเดิม** C4-1, C4-2, C4-3, C5-1 ที่บันทึกว่า "กลับมาเอง/คำแนะนำกลับมา" ถูกเฉพาะ**กล้องและพรีวิว**; การตรวจหน้าหลังเปิดใหม่ไม่ได้กลับมา (ข้อความบนจอเป็นค่าค้าง) — ผมตรวจแค่ข้อความบนจอซึ่งบังเอิญเหมือนเดิม ไม่ได้ตรวจว่ามีผลวิเคราะห์ใหม่
- **ยังไม่ได้แก้** รออนุมัติ: คืนค่า `stopped = false` ตอนเปิดกล้อง + ทดสอบซ้ำทุกกรณีโดยตรวจว่ามี `event=analysis` ใหม่หลังเปิดใหม่ทุกครั้ง

## 2026-11-25 · C5-1 แยกตัวกล้อง Camera2 เป็นคลาส `Camera2FaceCamera` (ย้ายอย่างเดียว ไม่เปลี่ยนการทำงาน ผู้ใช้อนุมัติ)

- **สิ่งที่แก้** ย้ายคลาสควบคุมกล้องทั้งก้อนจาก [Camera2PreviewTest.kt](../app/src/main/java/com/example/facehandscanner/camera/Camera2PreviewTest.kt) ไป [Camera2FaceCamera.kt](../app/src/main/java/com/example/facehandscanner/camera/Camera2FaceCamera.kt) (`internal`, เปลี่ยนแค่ชื่อ; log tag ยัง "Camera2Test"); หน้าทดสอบเหลือส่วนหน้าจอ; rollback [before-camera2-class-C5-1-20261125](../rollback/before-camera2-class-C5-1-20261125)
- **ทดสอบ** unit test 584 ผ่าน, Release ผ่าน, replay 49 รูปผลเท่าเดิม (median 1521 ms) [replay.json](../build/camera2-class-c51-20261125/replay.json); Tecno (ตรวจหน้าสุดก่อนกดทุกครั้ง) [log.txt](../build/camera2-class-c51-20261125/log.txt): ถ่าย 2 ภาพ, แย่งกล้อง ("กล้องถูกแอปอื่นใช้อยู่…" แล้วกลับมาเอง), หยุดส่งภาพ (จับได้ กลับมาเอง), โฮมแล้วกลับ, ออกระหว่างตรวจภาพแล้วเข้าใหม่ — เปิด 5 ปิด 5 ครบคู่, กลับมา 2/2, ไม่เด้ง ไม่มี "already closed"

## 2026-11-25 · C4-3 ทดสอบพัก/กลับมาในหน้า Camera2 (ทดสอบอย่างเดียว ไม่แก้โค้ด ผู้ใช้อนุมัติ)

- **วิธี** สคริปต์ adb บน Tecno (ตรวจว่าแอปเราอยู่หน้าสุดก่อนกดในแอปทุกครั้ง) [log.txt](../build/camera2-lifecycle-c43-20261125/log.txt)
- **ผล** ไม่เด้ง ไม่มี "already closed" ไม่มีเตือนภาพค้างหรือปัญหากล้องผิด; พัก 9 ครั้ง ปิดกล้อง 10 เปิดใหม่ 10 ครบคู่; ปิดกล้อง 54–91 ms; เปิดจนพรีวิวขึ้น 64–99 ms

  | กรณี | ผล |
  |---|---|
  | กดโฮมแล้วกลับ | พรีวิว+คำแนะนำกลับมา ✅ |
  | ปุ่มแอปล่าสุดแล้วกลับ | ✅ |
  | โฮม/กลับเร็ว ๆ 5 รอบ (0.4–0.7 วิ) | ✅ |
  | กดโฮมระหว่างตรวจภาพ แล้วกลับ | ตรวจเสร็จ ขึ้นผล "ไม่พบใบหน้า…" (ไม่มีหน้า) พรีวิวกลับมา ✅ |
  | ออกจากหน้าระหว่างตรวจภาพ แล้วเข้าใหม่ | ไม่เด้ง หน้าใหม่ทำงานปกติ ✅ |
  | ปิดจอ | ปิดกล้องเรียบร้อย ✅; ผู้ใช้ปลดล็อกแล้วพรีวิวกลับมาปกติ ✅ |

- **ข้อควรรู้** หน้าทดสอบเก็บผลตรวจที่เสร็จระหว่างพักไว้แสดงตอนกลับ ส่วนหน้าจริงทิ้งผลเมื่อพัก (`resumed()` เป็นเท็จ) — ตอน C5 ใช้กติกาของหน้าจริง
- **สรุป C4** ครบ 3 ขั้น: ข้อความปัญหากล้อง + เปิดใหม่เอง, ตรวจภาพค้าง, พัก/กลับมา 6 กรณี — ทดสอบเฉพาะ Tecno

## 2026-11-25 · C4-2 ตรวจภาพค้างใน Camera2 แบบ A: ค้างครั้งแรกเปิดใหม่เอง ค้างซ้ำหยุด (เวอร์ชันทดสอบ ผู้ใช้อนุมัติ)

- **สิ่งที่แก้** [Camera2IssueRules.kt](../app/src/main/java/com/example/facehandscanner/core/Camera2IssueRules.kt) `stalled(retryUsed)`: ครั้งแรก "กล้องขัดข้องชั่วคราว กำลังเชื่อมต่อใหม่" + เปิดใหม่ทันที; ซ้ำก่อนพรีวิวดีครบ 5 วิ → "กล้องไม่ส่งภาพ ลองสลับกล้อง หรือรีสตาร์ทเครื่อง" หยุด. [Camera2PreviewTest.kt](../app/src/main/java/com/example/facehandscanner/camera/Camera2PreviewTest.kt): `CameraFrameClock` ตัวเดิม (3 วิ / ภาพแรก 6 วิ) นับจาก `onCaptureCompleted` ตรวจทุก 0.5 วิ ไม่ตรวจตอนถ่าย/ตรวจภาพ/มีปัญหากล้อง; ปุ่ม "หยุดส่งภาพ (ทดสอบ)" (`stopRepeating`); rollback [before-camera2-stall-C4-2-20261125](../rollback/before-camera2-stall-C4-2-20261125)
- **ทดสอบ** unit test 584 ผ่าน (+1), Release ผ่าน, replay 49 รูปผลเท่าเดิม (median 1583 ms) [replay.json](../build/camera2-stall-c42-20261125/replay.json); Tecno (สคริปต์ตรวจว่าแอปเราอยู่หน้าสุดก่อนกดทุกครั้ง) [log.txt](../build/camera2-stall-c42-20261125/log.txt), [log_double.txt](../build/camera2-stall-c42-20261125/log_double.txt):
  - หยุดส่งภาพ 3 ครั้งห่างกัน: จับได้ 3.2–3.6 วิ เปิดใหม่ ~0.1 วิ กลับมาปกติทุกครั้ง
  - หยุดซ้ำ 0.5 วิหลังกลับมา: ครั้งที่สอง `retryUsed=true` → "กล้องไม่ส่งภาพ ลองสลับกล้อง หรือรีสตาร์ทเครื่อง" ค้างไว้ ไม่เปิดใหม่; ออกแล้วเข้าหน้าใหม่ กล้องกลับมาปกติ
  - เปิดทิ้ง 5 นาที + ถ่าย 3 ภาพ: ไม่มี `camera_stalled` เลย ไม่เด้ง
- **ข้อควรรู้** ข้อความ "กำลังเชื่อมต่อใหม่" ขึ้นแค่ ~0.15 วิ เพราะเปิดใหม่เร็ว ผู้ใช้อาจไม่ทันเห็น; ภาพค้างจริงจากกล้อง (ไม่ใช่สั่งหยุด) ยังไม่เคยเกิดบน Tecno

## 2026-11-25 · C4-1 ปัญหากล้องใน Camera2 ใช้ข้อความและสถานะเดียวกับหน้าจริง + เปิดใหม่เอง (เวอร์ชันทดสอบ ผู้ใช้อนุมัติ)

- **สิ่งที่แก้** [Camera2IssueRules.kt](../app/src/main/java/com/example/facehandscanner/core/Camera2IssueRules.kt) ใหม่: กล้องหลุด/รหัส 1, 2 → "กล้องถูกแอปอื่นใช้อยู่ กำลังรอให้กล้องว่าง" แล้วเปิดใหม่เมื่อกล้องว่าง; รหัส 4 → "กล้องขัดข้องชั่วคราว…" เปิดใหม่ทันที 1 ครั้ง ซ้ำ → ล้มเหลว; 3, 5, เปิดไม่สำเร็จ, ตั้งค่าไม่สำเร็จ → ล้มเหลวด้วยข้อความเดิมของ `CameraIssueRules`. [Camera2PreviewTest.kt](../app/src/main/java/com/example/facehandscanner/camera/Camera2PreviewTest.kt): `handleIssue`, `AvailabilityCallback` (`onCameraAvailable` + `onCameraAccessPrioritiesChanged`), เปิดใหม่ไม่เกิน 1 ครั้ง/วิ, ข้อความแทนคำนำทาง ปุ่มถ่ายปิดระหว่างมีปัญหา; ปุ่มทดสอบ "แย่งกล้อง 5 วินาที (ทดสอบ)" เปิดกล้องตัวเดียวกันซ้อนอีก client; rollback [before-camera2-issues-C4-1-20261125](../rollback/before-camera2-issues-C4-1-20261125), [before-grab-button-20261125](../rollback/before-grab-button-20261125)
- **ทดสอบ** unit test 583 ผ่าน (+5 `Camera2IssueRulesTest`), Release ผ่าน; replay 49 รูปผลเท่าเดิม (median 1510 ms, ก่อนเพิ่มปุ่มทดสอบ — ปุ่มไม่แตะทางถ่ายภาพ ไม่ได้รัน replay ซ้ำหลังเพิ่มปุ่ม) [replay.json](../build/camera2-issues-c41-20261125/replay.json); Tecno: สลับไปแอปกล้องแล้วกลับ 2 รอบ ปิด/เปิดกล้องใหม่ ~0.3 วิ ไม่มีข้อความผิด; Tecno แบ่งจอไม่ได้ (เมนูการ์ดมีแค่ ล็อก/ข้อมูลแอป/การจัดการการล็อก); ปุ่มแย่งกล้อง [grab.txt](../build/camera2-issues-c41-20261125/grab.txt): client ที่สองได้กล้อง → หน้าจอได้ `onDisconnected` → ขึ้น "กล้องถูกแอปอื่นใช้อยู่ กำลังรอให้กล้องว่าง" → ปล่อยกล้อง 5.17 วิ → `onCameraAvailable` → เปิดใหม่ 20 ms → กลับเป็นข้อความนำทาง ไม่เด้ง
- **ข้อควรรู้** ระหว่างทดสอบรอบที่ 2 มีหน้าต่างขอสิทธิ์ของ LINE ขึ้นทับ (ผู้ใช้ใช้ LINE อยู่) การกดอัตโนมัติรอบ 2 และปุ่มย้อนกลับไปโดนหน้าจอที่ไม่ใช่แอปเรา ตรวจไม่ได้ว่าโดนปุ่มขอสิทธิ์ไหม — แจ้งผู้ใช้ตรวจสิทธิ์ "อุปกรณ์ที่อยู่ใกล้เคียง" ของ LINE; สคริปต์ต่อไปต้องตรวจว่าแอปเราอยู่หน้าสุดก่อนกดทุกครั้ง
- **ยังไม่ได้ทดสอบ** แอปกล้องอื่นแย่งจริง (ต้องใช้เครื่องที่แบ่งจอได้), รหัส 3/4/5 บนเครื่องจริง (สร้างไม่ได้ ครอบด้วย unit test)

## 2026-11-25 · Camera2 วัดแสงที่หน้า: ถ่ายแสงปกติซ้ำ (ผู้ใช้ถ่าย) — ยังผ่าน ปิด C3

- **ผล** [normal-light/log.txt](../build/face-metering-20261125/normal-light/log.txt): 3/3 "บันทึกภาพแล้ว พร้อมส่งวิเคราะห์ต่อ"; 1/33 วิ ISO 702 (CameraX แสงปกติรอบก่อน ISO 685–786); กดถึงได้ JPEG 834 / 553 / 584 ms — ภาพแรกช้ากว่าเพราะ AE ปรับตามกรอบหน้าใหม่ (วัดแสง 553 ms, ภาพถัดไป 276–304 ms) ไม่ได้ช้าทุกภาพ; ตรวจภาพ 3.8 / 2.3 / 2.3 วิ
- **สรุป C3** ถ่าย JPEG ด้วย Camera2 ได้ผลตรงกับ CameraX ทุกกรณีที่ทดสอบ (ปกติ, แว่นสะท้อน, ผมทับตา, ย้อนแสง) เวลาและหน่วยความจำใกล้เคียง; ยังทดสอบเฉพาะ Tecno และผู้ทดสอบคนเดียว

## 2026-11-25 · Camera2 วัดแสงที่กลางหน้าก่อนถ่าย (เวอร์ชันทดสอบ ผู้ใช้อนุมัติ) — ย้อนแสงได้ผลตรงกับ CameraX แล้ว

- **สิ่งที่แก้** [Camera2PreviewTest.kt](../app/src/main/java/com/example/facehandscanner/camera/Camera2PreviewTest.kt): กด "ถ่ายทดสอบ" แล้วใช้กรอบหน้าล่าสุด ตั้ง `CONTROL_AE_REGIONS` (และ AF ถ้ากล้องมี AF) กรอบ 15% ของเซนเซอร์ น้ำหนัก 1000 ที่กลางหน้า เหมือน `startFocusAndMetering` ของหน้าจริง ทั้งในพรีวิวและคำขอภาพนิ่ง แล้วคืนค่าเดิมหลังถ่าย; ไม่มีหน้า = ไม่ตั้ง. [Camera2Rules.kt](../app/src/main/java/com/example/facehandscanner/core/Camera2Rules.kt) `meteringBox` (กลางหน้าในภาพตั้ง → พิกัดเซนเซอร์ ย้อนการหมุน); unit test 578 ผ่าน (+3), Release ผ่าน, replay 49 รูปผลเท่าเดิม (รอบแรกหมดเวลาที่ 35 รูป รันใหม่ครบ median 1404 ms) [replay.json](../build/face-metering-20261125/replay.json); rollback [before-face-metering-20261125](../rollback/before-face-metering-20261125)
- **ผล ย้อนแสง (ผู้ใช้ถ่าย)** [face-metering-20261125](../build/face-metering-20261125): Camera2 2/2 และ CameraX 2/2 "แสงด้านหลังแรงกว่าใบหน้า…" ตรงกันทุกภาพ; Camera2 ISO 835 (เดิม 1076–1753), CameraX 817–948; กรอบวัดแสง Camera2 (1079–1122, 838) ใกล้ของ CameraX (1012–1037, 806–940)
- **ยังต้องตรวจ** ภาพแสงปกติหลังเพิ่มการวัดแสงที่หน้า (ควรยังผ่าน); ภาพแรกกดถึงได้ JPEG 1.08 วิ (เดิม ~0.63) ภาพที่สองปกติ ต้องดูว่าช้าเป็นประจำไหม

## 2026-11-25 · บันทึกค่าวัดแสง Camera2 เทียบ CameraX (log อย่างเดียว เวอร์ชันทดสอบ ผู้ใช้อนุมัติ) — พบค่าที่ต่าง: พื้นที่วัดแสง

- **สิ่งที่แก้** [CameraMeteringLog.kt](../app/src/main/java/com/example/facehandscanner/camera/CameraMeteringLog.kt) ใหม่: บันทึกทุกค่าในคำขอถ่ายภาพ (รวมค่าเฉพาะผู้ผลิต) ของพรีวิวแรกและทุกภาพนิ่ง + ค่ารับแสงทุก 1 วิ; ต่อเข้าหน้า Camera2 และหน้าสแกนจริง (ผ่าน `tapFrames`/`tapResults` ใน [CameraFrameTap.kt](../app/src/main/java/com/example/facehandscanner/core/CameraFrameTap.kt)) เฉพาะ DEBUG; unit test 575 ผ่าน, Release ผ่าน, replay 49 รูปผลเท่าเดิม; rollback [before-metering-log-20261125](../rollback/before-metering-log-20261125)
- **ผล** [metering-20261125](../build/metering-20261125)
  - พรีวิว: 52 ค่าเท่ากันหมด ยกเว้น afMode (กล้องหน้าไม่มี AF ไม่มีผล); ฉากเดียวกัน 1/25 วิ ISO 780 vs 817
  - ภาพนิ่งย้อนแสง (ผู้ใช้ถ่าย): ต่างกัน 3 ค่า — **`aeRegions`** Camera2 = ไม่กำหนด, CameraX = กรอบ 388x290 ที่กลางหน้า น้ำหนัก 1000 (มาจาก `startFocusAndMetering` ของหน้าจริงที่สั่ง AF+AE ที่จุดกลางหน้าก่อนชัตเตอร์), `jpeg.orientation` 0 vs 270 (ตั้งใจ), afMode (ไม่มีผล)
  - Camera2 4 ภาพ ISO 1076–1753 ทั้งหมด "ภาพใบหน้ายังไม่ชัด"; CameraX 2 ภาพ ISO 799–1004 ทั้งสอง "แสงด้านหลังแรงกว่าใบหน้า" (ทำซ้ำผลเดิมได้)
- **สรุป (ยังไม่ยืนยันว่าเป็นสาเหตุ)** ค่าเดียวที่มีผลต่อการวัดแสงและต่างกันคือพื้นที่วัดแสงที่หน้า; หน้าทดสอบ Camera2 กดถ่ายเลยไม่มีขั้นวัดแสงที่หน้า ข้อเสนอ: ให้ Camera2 ตั้งพื้นที่วัดแสง (และโฟกัสถ้ามี AF) ที่กลางหน้าแบบเดียวกับ CameraX ก่อนถ่าย แล้วถ่ายย้อนแสงซ้ำ — ต้องทำอยู่แล้วตอนย้ายหน้าจริง (C5)

## 2026-11-25 · C3-2 ถ่ายย้อนแสงและผมทับตา Camera2 เทียบ CameraX (ผู้ใช้ถ่าย) — ผมทับตาตรงกัน ย้อนแสงไม่ตรง

- **ผล** JPEG ดิบ + ข้อความ [camera2-still-c32-20261125](../build/camera2-still-c32-20261125), ค่ารับแสงจาก EXIF:

  | กรณี | Camera2 | CameraX |
  |---|---|---|
  | ผมทับตา | "กรุณาปัดผมที่บังตาออก…" | ข้อความเดียวกัน |
  | ย้อนแสง | 4/4 "ภาพใบหน้ายังไม่ชัด…" (ไม่มีข้อความย้อนแสง ทั้งตอนพรีวิวและหลังถ่าย) | 2 ภาพ "แสงด้านหลังแรงกว่าใบหน้า…", 1 ภาพ "ยังไม่ชัด" |
  | รับแสงตอนย้อนแสง | 1/25 วิ ISO 1153–1387 | 1/33 วิ ISO 735–769 |
  | รับแสงตอนแสงปกติ (รอบก่อน) | 1/33 วิ ISO 825–928 | 1/33 วิ ISO 685–786 |

  ภาพคู่ [backlit_compare.jpg](../build/camera2-still-c32-20261125/backlit_compare.jpg): Camera2 เปิดรับแสงให้หน้าสว่าง (ฉากหลังขาวจ้า) หน้าจึงไม่มืดพอให้กฎย้อนแสงทำงาน แต่ใช้เวลารับแสงนานขึ้นและ ISO สูงขึ้น ~1 stop → ภาพนุ่ม/มีสัญญาณรบกวน ถูกตัดด้วยกฎความคมแทน
- **สาเหตุ (ยังไม่ยืนยัน)** การวัดแสงของ Camera2 ต่างจาก CameraX ในสภาพย้อนแสง — อาจเป็นค่าที่ CameraX ตั้งแต่เราไม่ได้ตั้ง (พื้นที่วัดแสง, โหมดตรวจหน้าของกล้อง, ช่วง fps) ยังไม่ได้เทียบค่าในคำขอถ่ายภาพของทั้งสองแบบ; ไม่ได้แก้โค้ด
- **ยังต้องทำ** บันทึกค่าการวัดแสงของทั้งสองหน้า (log อย่างเดียว) เพื่อหาค่าที่ต่าง แล้วค่อยเสนอแก้

## 2026-11-25 · C3-1 วัดเวลาและหน่วยความจำตอนถ่ายหน้าจริง Camera2 เทียบ CameraX — ใกล้เคียงกัน

- **วิธี** เปิดบันทึก log + `dumpsys meminfo` ทุก ~0.8 วิ ระหว่างผู้ใช้ถ่าย (โปรเซสเดียวกัน) [live2](../build/camera2-still-c31-20261125/live2); บันทึกหมดเวลา 15 นาทีที่ 10:12:09 จึงได้ CameraX 2 ภาพ (ภาพที่ 3 ไม่ได้บันทึก)
- **ผล** ผ่านทุกภาพ

  | | Camera2 (3 ภาพ) | CameraX (2 ภาพ) |
  |---|---|---|
  | กดชัตเตอร์ → ได้ JPEG | 0.61–0.66 วิ | 0.61 วิ |
  | ตรวจภาพ (ภาพแรก / ภาพถัดไป) | 3.2 / 2.1–2.4 วิ | 3.9 / 2.4 วิ |
  | หน่วยความจำ PSS ก่อนถ่าย | ~480 MB | ~520 MB |
  | หน่วยความจำ PSS สูงสุดตอนตรวจ | ~852 MB | ~911 MB |

- **ข้อควรรู้** ภาพแรกช้ากว่าเพราะโหลดโมเดลหนักครั้งแรก (ทั้งสองแบบ); หลังตรวจเสร็จหน่วยความจำค้างที่ ~830–890 MB จนกว่าจะออกจากหน้า (โมเดลยังโหลดอยู่ — เป็นพฤติกรรมเดิมของหน้าจริง); ค่าสูงสุดรอบนี้ (852–911 MB PSS) สูงกว่าตัวเลข "~730 MB" ที่เคยรายงาน ซึ่งวัดคนละวิธี/คนละสภาพ — ต้องใช้วิธีเดียวกันก่อนเทียบกับตัวเลขเก่า; Camera2 ไม่ได้ใช้หน่วยความจำมากกว่า CameraX

## 2026-11-25 · C3-1 ถ่ายหน้าจริงเทียบ Camera2 กับ CameraX (ผู้ใช้ถ่ายเอง) — ผลตรงกัน

- **ผล** จาก JPEG ดิบในโฟลเดอร์ debug [live](../build/camera2-still-c31-20261125/live):

  | | Camera2 (หน้าทดสอบ กดถ่าย) | CameraX (หน้าสแกนจริง ถ่ายอัตโนมัติ) |
  |---|---|---|
  | หน้าปกติ | ผ่าน 8/8 | ผ่าน 6/7 (1 ภาพ "กรุณานำมือออกจากบริเวณใบหน้า" — มือเข้าใกล้หน้า ไม่เกี่ยวกับกล้อง) |
  | แว่นมีแสงสะท้อน | ไม่ผ่าน "ยังเห็นดวงตาผ่านเลนส์ไม่ชัด…" | ไม่ผ่าน ข้อความเดียวกัน |
  | ขนาดไฟล์ | 1600x1200 แนวนอน หมุน 270 ในแอป, 528–563 KB | 1200x1600 กล้องหมุนพิกเซลให้แล้ว, 524–570 KB |

  ภาพแว่นวางคู่กัน [glasses_compare.jpg](../build/camera2-still-c31-20261125/live/glasses_compare.jpg): ตั้งตรงทั้งคู่ มุมภาพเท่ากัน Camera2 สีอุ่น/สว่างกว่าเล็กน้อย
- **ข้อควรรู้** CameraX บน Tecno ให้กล้องหมุนพิกเซล ส่วน Camera2 ให้แอปหมุนเอง (ตั้งใจ) ผลตรวจเท่ากัน; ข้อความแว่นรอบนี้เป็น "เห็นดวงตาไม่ชัด" ไม่ใช่ "แสงสะท้อนบังบริเวณตา" ทั้งสองหน้า
- **ยังไม่ได้วัด** เวลาและหน่วยความจำตอนมีหน้า (log ถูกเขียนทับ ไม่ได้เปิดบันทึกระหว่างถ่าย); ย้อนแสง/ผมทับตา ยังไม่ได้ถ่าย (C3-2)

## 2026-11-25 · C3-1 ถ่ายภาพด้วย Camera2 ในหน้าทดสอบ (เวอร์ชันทดสอบ ผู้ใช้อนุมัติ) — ถ่ายได้ ตรวจด้วยตัวตรวจเดิม ยังไม่ได้ถ่ายกับหน้าจริง

- **สิ่งที่แก้** [Camera2PreviewTest.kt](../app/src/main/java/com/example/facehandscanner/camera/Camera2PreviewTest.kt): ปุ่ม "ถ่ายทดสอบ"; ImageReader JPEG 1 ภาพต่อการเปิดกล้อง; AE precapture (ไม่ใช่ LEGACY) → AF trigger เฉพาะกล้องที่มี AF → `TEMPLATE_STILL_CAPTURE` คุณภาพ 95 `JPEG_ORIENTATION=0` (ตัวตรวจหมุนเอง); หยุดวิเคราะห์พรีวิวระหว่างตรวจภาพเหมือนหน้าจริง; ส่ง `FaceCapturedJpeg` เข้า `FaceCaptureProcessor.verifyAndCommit` ตัวเดิม (โหลดโมเดลแบบเดียวกับหน้าจริง) แสดงข้อความผลเดิม; ชุดที่บันทึกถูกลบทันที (หน้าทดสอบ) เก็บ JPEG ดิบไว้ในโฟลเดอร์ debug; แก้ AF: ตั้งเฉพาะกล้องที่มี AF (กล้องหน้า Tecno โฟกัสคงที่). [Camera2Rules.kt](../app/src/main/java/com/example/facehandscanner/core/Camera2Rules.kt) `stillSize` (กฎเดียวกับ CameraX: 4:3 ใกล้ 1920x1440 จากล่าง) และ `viewportInRaw` (ส่วนที่พรีวิวเห็น แทน ViewPort ของ CameraX); rollback [before-camera2-still-C3-1-20261125](../rollback/before-camera2-still-C3-1-20261125)
- **ทดสอบ** unit test 575 ผ่าน 0 ล้ม (+4), Release ผ่าน, replay 49 รูป ผลเท่าเดิมทุกรูป (median 1411 ms) [replay.json](../build/camera2-still-c31-20261125/replay.json); Tecno ไม่มีหน้า 10 ภาพ [shots.txt](../build/camera2-still-c31-20261125/shots.txt): 1600x1200 ทุกภาพ (เท่า CameraX), วัดแสง 291–346 ms, กดถึงได้ JPEG 600–678 ms, ตรวจ 394–743 ms, ข้อความ "ไม่พบใบหน้า กรุณาจัดหน้าแล้วถ่ายใหม่" ถูกต้อง; หน่วยความจำ (PSS) ว่าง 314 MB สูงสุด 417 MB [meminfo_cam2.txt](../build/camera2-still-c31-20261125/meminfo_cam2.txt); เข้า-ออก 12 รอบ (กดถ่ายแล้วออกทันที 4 รอบ) ไม่เด้ง ยกเลิกถ่ายเรียบร้อย [cycles.txt](../build/camera2-still-c31-20261125/cycles.txt); พรีวิวขึ้น 30 fps (เดิม 20) หลังเลิกตั้ง AF ที่กล้องไม่มี
- **ยังต้องตรวจ** ถ่ายกับหน้าจริงเทียบ CameraX (ผลตรวจ, เวลา, หน่วยความจำสูงสุดตอนโมเดลหนักทำงาน — ไม่มีหน้า ตัวตรวจหยุดเร็ว ตัวเลข 417 MB จึงยังไม่ใช่กรณีหนักสุด); viewport หน้าทดสอบเต็มภาพเพราะกรอบ 3:4 ส่วนหน้าจริงอาจตัดภาพตามจอ ต้องเทียบ

## 2026-11-25 · วัด CPU รายเธรดหน้า Camera2 เทียบ CameraX (วัดอย่างเดียว ไม่แก้โค้ด) — ไม่พบตัวแย่ง CPU

- **วิธี** Tecno Thermal 0, ไม่มีหน้า, สลับหน้า 2+2 รอบ x 2 ชุด: `top -H` รายเธรด 15 วิ, ระบบรายโปรเซส, ชนิดคอร์และกลุ่มของเธรดที่ทำงาน, ความถี่ CPU [build/cpu-20261125](../build/cpu-20261125)
- **ผล**

  | | Camera2 | CameraX |
  |---|---|---|
  | ผล/วิ (รอบนี้) | 12.7–14.9 | 15.7–16.9 |
  | CPU ทั้งแอป (1 คอร์ = 100%) | 88–89% | 87–88% |
  | camerahalserver | 72–82% | 69–82% |
  | surfaceflinger | 16–19% | 16–19% |
  | เธรดที่ทำงานอยู่บนคอร์ใหญ่ / กลุ่ม | 81–90% / top-app | 78–84% / top-app |
  | ความถี่ CPU | 1.9 GHz เล็ก, 1.8–2.1 GHz ใหญ่ | เท่ากัน |
  | CPU ทั้งเครื่องว่าง | ~4.7 จาก 8 คอร์ | ใกล้เคียง |

- **สรุป** ไม่มีงานไหนแย่ง CPU เพิ่มในหน้า Camera2, เธรดอยู่คอร์และความถี่เดียวกัน → สมมติฐาน "CPU ถูกแย่ง" ไม่จริง; ช่องว่างรอบนี้เหลือ ~10–20% และรอบต่อรอบของหน้าเดียวกันแกว่ง ~15% (cam2 14–15 vs cam2b 12–13); ยังไม่รู้สาเหตุส่วนที่เหลือ ข้อเสนอ: หยุดไล่ความเร็วที่หน้าทดสอบ ไปทำ C3 แล้ววัดใหม่ตอนหน้าสแกนจริงใช้ Camera2 (C5) เพราะหน้าทดสอบเป็น Dialog ไม่เหมือนหน้าจริง

## 2026-11-25 · E3 บันทึกรูปแบบข้อมูลภาพที่ส่งให้ ML Kit (log อย่างเดียว เวอร์ชันทดสอบ ผู้ใช้อนุมัติ) — รูปแบบเหมือนกัน ไม่ใช่สาเหตุ

- **สิ่งที่แก้** [FaceAnalyzer.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceAnalyzer.kt) `event=frame_layout` ครั้งเดียวต่อหน้า: ขนาด, crop, การหมุน, stride ของ 3 ระนาบ, U/V สลับกันแบบ NV21 ไหม, เธรดและลำดับความสำคัญ; unit test 571 ผ่าน, Release ผ่าน; rollback [before-plane-layout-E3-20261125](../rollback/before-plane-layout-E3-20261125)
- **ผล** Tecno Thermal 0 [e3cam2.txt](../build/analysis-speed-20261125/e3cam2.txt) [e3camerax.txt](../build/analysis-speed-20261125/e3camerax.txt): ทั้งสองหน้า **เหมือนกันทุกค่า** — 640x480, format 35, หมุน 270, crop เต็มภาพ, Y row 640 px 1, U/V row 640 px 2 ขนาด 153599, `nv21Interleaved=true`, priority 0 (Camera2 เธรด `Camera2Test`, CameraX `pool-3-thread-1`); พรีวิวทั้งคู่เป็น TextureView (CameraX `COMPATIBLE`)
- **สรุป** ML Kit ไม่ได้ช้าเพราะรูปแบบภาพ; ML Kit (~+12 ms) และ MediaPipe (~+7 ms) ช้ากว่าพอ ๆ กันราว 25–35% → น่าจะเป็น CPU ถูกแย่ง (กล้องส่ง ~20 ภาพ/วิ, หน้าทดสอบเป็น Dialog ซ้อนหน้าแรก, callback ทุกเฟรม) ยังไม่ยืนยัน; ขั้นถัดไปที่เสนอ: วัด CPU รายเธรดทั้งสองหน้า (log อย่างเดียว)

## 2026-11-25 · E1 เก็บภาพล่าสุดรอไว้ในหน้า Camera2 (ผู้ใช้อนุมัติ) — Camera2 เร็วขึ้นเท่าตัว

- **สิ่งที่แก้** [Camera2PreviewTest.kt](../app/src/main/java/com/example/facehandscanner/camera/Camera2PreviewTest.kt): ภาพที่มาระหว่างตัวตรวจหน้ายังทำงานถูกเก็บรอ 1 ภาพ (ภาพใหม่แทนภาพเก่าที่รอ) แล้วส่งทันทีเมื่อเฟรมก่อนเสร็จ เหมือน CameraX `KEEP_ONLY_LATEST`; ImageReader 2 → 3 ภาพ (+~0.5 MB); ตอนปิดหน้าปิดภาพที่รอก่อน. [FaceAnalyzer.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceAnalyzer.kt) `finishFrame`: ประกาศว่าว่างก่อนคืนภาพ (มีผลกับ CameraX ด้วย สลับลำดับ 2 บรรทัด); rollback [before-latest-frame-E1-20261125](../rollback/before-latest-frame-E1-20261125)
- **ทดสอบ** unit test 571 ผ่าน 0 ล้ม, Release ผ่าน; Tecno สลับหน้า 4+4 รอบ รอบละ 35 วิ ไม่มีหน้า Thermal 0 ตลอด [e1*.txt](../build/analysis-speed-20261125):

  | หน้า | ผล/วิ | ทิ้ง/วิ | ML Kit | MediaPipe | ทั้งเฟรม | ว่างรอเฟรม |
  |---|---|---|---|---|---|---|
  | Camera2 ก่อน E1 (24 พ.ย., Thermal 3) | 5.4–6.0 | 13.9 | 99–104 | 43 | 143–148 | 26–33 |
  | Camera2 หลัง E1 | **12.1–12.2** | **0** | 44–46 | 36 | 82 | **0** |
  | CameraX (รอบเดียวกัน) | 15.1–15.9 | 0 | 32–34 | 29 | 62–63 | 1 |

  เปิด-ปิดหน้า Camera2 12 รอบ: เปิด 12 ปิด 12 ปิดตัวรับภาพหลังคืนเฟรมครบ 12 ไม่เด้ง ไม่มี "already closed" [e1cycles.txt](../build/analysis-speed-20261125/e1cycles.txt)
- **ข้อควรรู้** รอบนี้เครื่องเย็น (Thermal 0) ส่วนรอบก่อน Thermal 3 ตัวเลขก่อน/หลังจึงเทียบตรง ๆ ไม่ได้ทั้งหมด แต่ช่วงว่างหายจริงและไม่ทิ้งเฟรมเลย; Camera2 ยังช้ากว่า CameraX ~20% (ML Kit ช้ากว่า ~12 ms, MediaPipe ~7 ms) → ขั้นถัดไป E3 ดูรูปแบบข้อมูลภาพ หรือ E2; ยังไม่ได้ทดสอบมีหน้าจริงและไม่ได้วัดหน่วยความจำรอบนี้

## 2026-11-24 · จับเวลาทุกขั้นทุกเฟรมใน FaceAnalyzer (log อย่างเดียว เวอร์ชันทดสอบ ผู้ใช้อนุมัติ) — รู้แล้วว่าช้าที่ไหน

- **สิ่งที่แก้** [FaceAnalyzer.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceAnalyzer.kt) `analyzer_rate` เพิ่มค่าเฉลี่ยต่อเฟรม (ms): ML Kit (+คิว), MediaPipe พรีวิว, มือ, แสง, ความคม, ทั้งเฟรม, ช่วงว่างก่อนเฟรมถัดไป; unit test 571 ผ่าน, Release ผ่าน; rollback [before-stage-timing-20261124](../rollback/before-stage-timing-20261124)
- **ผล** (สลับหน้า 2 รอบ 35 วิ, ไม่มีหน้า) [t*.txt](../build/analysis-speed-20261124):

  | หน้า | ผล/วิ | ML Kit | MediaPipe | มือ/แสง/ความคม | ทั้งเฟรม | ว่างรอเฟรมถัดไป |
  |---|---|---|---|---|---|---|
  | Camera2 | 5.4–6.0 | **99–104** | 43 | 0 | 143–148 | **26–33** |
  | CameraX | 10.0–10.3 | **60–62** | 33–34 | 0 | 95 | **1–4** |

- **สรุป** ช้ากว่า ~50–55 ms ต่อผล มาจาก 3 ส่วน: **ML Kit ช้ากว่า ~40 ms** (ใหญ่สุด, ยังไม่รู้สาเหตุ — สงสัยรูปแบบข้อมูลภาพที่ ML Kit ต้องแปลง หรือ CPU ถูกแย่งเพราะกล้องส่ง 20 ภาพ/วิ), MediaPipe ช้ากว่า ~10 ms (แปลงสีภาพ), และ**รอภาพถัดไป ~25–30 ms** (Camera2 ทิ้งภาพตอนยุ่ง แล้วต้องรอภาพใหม่ ส่วน CameraX มีภาพล่าสุดเก็บรอไว้)

## 2026-11-24 · ตัวนับผลวิเคราะห์ใน FaceAnalyzer (log อย่างเดียว เวอร์ชันทดสอบ ผู้ใช้อนุมัติ) — ยืนยัน Camera2 ช้ากว่าจริง

- **สิ่งที่แก้** [FaceAnalyzer.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceAnalyzer.kt) `event=analyzer_rate` ทุก 2 วิ: เฟรมเข้า, เฟรมที่ทิ้งเพราะยังทำเฟรมก่อนไม่เสร็จ, ผลที่ส่งออก; unit test 571 ผ่าน, Release ผ่าน; rollback [before-analyzer-counter-20261124](../rollback/before-analyzer-counter-20261124)
- **ผล** (สลับหน้า 2 รอบ 35 วิ, Thermal 3, ไม่มีหน้า) [rate*.txt](../build/analysis-speed-20261124):

  | หน้า | เฟรมเข้า/วิ | ทิ้ง/วิ | ผลออก/วิ | mesh/วิ |
  |---|---|---|---|---|
  | Camera2 | 19.9 | 13.9 | **6.0** | 5.7–6.0 |
  | CameraX | 10.3 | 0.0 | **10.3** | 10.3–10.4 |

- **สรุป** ตัวนับ mesh เดิมถูกต้อง (ตรงกับผลออก) → **Camera2 ได้ผลวิเคราะห์ ~60% ของ CameraX จริง** (~167 ms/ผล เทียบ ~97 ms); CameraX ส่งเฟรมมาเท่าที่ตัววิเคราะห์รับไหวจึงไม่ทิ้งเลย ส่วน Camera2 ส่ง 20 เฟรม/วิ แล้วทิ้ง 14; ค่า `totalMs` ของ `FaceAnalysisTiming` (บันทึกวินาทีละครั้ง) ไม่ตรงกับอัตราจริงจึงใช้เทียบไม่ได้ — สาเหตุส่วนที่เหลือ (นอกจากแปลงภาพ +8 ms) **ยังไม่รู้**

## 2026-11-24 · F2b ลดพรีวิว Camera2 เป็น 960×720 + คิวภาพ 3 (ผู้ใช้อนุมัติ) — ไม่ช่วย ย้อนกลับแล้ว; ตัวเลขความเร็วยังอธิบายไม่ได้

- **F2b** [Camera2PreviewTest.kt](../app/src/main/java/com/example/facehandscanner/camera/Camera2PreviewTest.kt) พรีวิว ≤960 + ImageReader 3 ภาพ: unit test 571 ผ่าน, Release ผ่าน; Camera2 ได้ 5.6–6.2 ครั้ง/วิ (3 รอบ) — **ย้อนกลับ** จาก [before-preview-size-F2b-20261124](../rollback/before-preview-size-F2b-20261124) แล้ววัด F2 ซ้ำได้ 5.7–6.0 → F2b ไม่มีผล; ค่า 8.0 รอบก่อนเป็นจังหวะเครื่องร้อนน้อยกว่า (Thermal 3 ตลอด)
- **วัดเวลาแต่ละขั้น** (สลับหน้า 2 รอบ, `FaceAnalysisTiming`) [stage*.txt](../build/analysis-speed-20261124):

  | หน้า | mesh ต่อวินาที | ML Kit + คิว (ค่ากลาง ms) | รวมต่อเฟรม (ค่ากลาง ms) |
  |---|---|---|---|
  | Camera2 | 5.7–6.0 | 106 | 152 |
  | CameraX | 10.8–11.0 | 104–105 | 140–142 |

- **ข้อขัดแย้ง** เวลาต่อเฟรมใกล้กัน (152 vs 140 ms) และ FaceAnalyzer ทำทีละเฟรม → ควรได้ไม่เกิน ~7 ครั้ง/วิ ทั้งคู่ แต่ CameraX นับ mesh ได้ 11 ครั้ง/วิ — ตัวนับ `mpPerSec` อาจนับไม่เหมือนกันระหว่างสองหน้า หรือ CameraX มีอะไรเรียก mesh เพิ่ม **ยังไม่รู้** → ต้องนับผลวิเคราะห์ที่ออกจาก FaceAnalyzer โดยตรงก่อนสรุปว่า Camera2 ช้ากว่าจริง

## 2026-11-24 · F2 เร่งตัวแปลง YUV→ARGB (ผู้ใช้อนุมัติ) — ดีขึ้น แต่ยังช้ากว่า CameraX ~30%

- **สิ่งที่แก้** [CameraFrame.kt](../app/src/main/java/com/example/facehandscanner/core/CameraFrame.kt) `YuvToArgb`: คัดลอกทีละแถวเข้า array, คำนวณสีครั้งเดียวต่อจุดสี (chroma) ต่อ 2 แถว, ใช้เลขจำนวนเต็ม (x1024)
- **ตรวจแล้ว** unit test 571 ผ่าน (+1 เทียบกับสูตรทศนิยมบนภาพสุ่มที่มี padding ต่างไม่เกิน 2 ระดับ), Release คอมไพล์ผ่าน; rollback [before-fast-yuv-F2-20261124](../rollback/before-fast-yuv-F2-20261124)
- **วัดซ้ำแบบเดิม** (40 วิ × 2 รอบ สลับหน้า, Thermal 3, ไม่มีหน้า) [ไฟล์ f2*](../build/analysis-speed-20261124):

  | หน้า | วิเคราะห์ต่อวินาที (ค่ากลาง, ช่วง) | แปลงภาพ ms (ค่ากลาง, สูงสุด) |
  |---|---|---|
  | Camera2 ก่อน F2 | ~5.0 (3.8–5.2) | 61–70 (118) |
  | **Camera2 หลัง F2** | **8.0** (6.3–9.9) | **16–17** (28) |
  | CameraX | 11.2–11.8 (9.8–12.8) | 8 (13) |

- **ยังเหลือช่องว่าง** ~3.5 ครั้ง/วิ แปลงภาพอธิบายได้แค่ ~8 ms จาก ~38 ms ต่อเฟรม — ข้อสงสัยอื่น (ยังไม่ได้ตรวจ): พรีวิว Camera2 ใหญ่กว่า (1280×960 เทียบ CameraX 960×720), ImageReader เก็บได้ 2 ภาพ
- ไม่มี crash

## 2026-11-24 · วัดความเร็ววิเคราะห์ Camera2 เทียบ CameraX (ไม่แก้โค้ด)

- **วิธี** เปิดแต่ละหน้าผ่าน adb 40 วิ สลับกัน 2 รอบ (เครื่อง Thermal 3 ทั้งสองหน้า ไม่มีหน้าในกล้อง) อ่าน `preview_mesh_summary` ที่มีอยู่แล้ว [ไฟล์](../build/analysis-speed-20261124)
- **ผล**

  | หน้า | วิเคราะห์ต่อวินาที | MediaPipe รัน (ms) | แปลงภาพเป็น bitmap (ms) |
  |---|---|---|---|
  | ทดสอบ Camera2 | **3.8–5.2** (ส่วนใหญ่ 5.0) | 16–24 | **59–118** (ส่วนใหญ่ 61–70) |
  | หน้าสแกน CameraX | **9.8–13.8** | 16–24 | **7–14** |

- **สาเหตุ** ตัวแปลง YUV→ARGB ที่เขียนด้วย Kotlin (`YuvToArgb`, อ่านทีละพิกเซลจาก ByteBuffer) ช้ากว่าตัวแปลงในตัวของ CameraX (ใช้โค้ดเนทีฟ) ~8 เท่า → Camera2 วิเคราะห์ได้ครึ่งเดียว — ตัวโมเดลเร็วเท่ากัน
- **ต้องแก้ก่อน C5** (ถ้าไม่แก้ วงรี/ข้อความจะตอบสนองช้ากว่าเดิมครึ่งหนึ่ง)

## 2026-11-24 · Camera2 ขั้น C2b-3: หน้าทดสอบ Camera2 ใช้ FaceAnalyzer + วงรี + คำแนะนำตัวจริง (เวอร์ชันทดสอบ ผู้ใช้อนุมัติ) — เสร็จ (แก้แอปเด้งตอนออกแล้ว)

- **สิ่งที่แก้**
  - [CameraFrame.kt](../app/src/main/java/com/example/facehandscanner/core/CameraFrame.kt) `Camera2ImageFrame` (เฟรม ImageReader → CameraFrame) + `YuvToArgb` (YUV_420_888 → ARGB แบบ BT.601 รองรับ stride) สำหรับ MediaPipe/ตัวหามือที่ต้องใช้ bitmap — **ต่างจาก CameraX ที่แปลงด้วยวิธีของมันเอง อาจได้สีต่างเล็กน้อย**
  - [Camera2PreviewTest.kt](../app/src/main/java/com/example/facehandscanner/camera/Camera2PreviewTest.kt) ส่งเฟรมเข้า `FaceAnalyzer.analyzeFrame` (ML Kit + MediaPipe พรีวิวเหมือนหน้าสแกน) → แปลงตำแหน่งด้วย `ownMapToPreview` → `FacePlacementRules` + `FacePlacementGuidance` + `FaceGuideOverlay` (พื้นที่ 3:4 เหมือนหน้าสแกน); ไม่มีการค้างนับถอยหลังและไม่ถ่าย (ใน C3)
- **ตรวจแล้ว** unit test 570 ผ่าน (+1 [YuvToArgbTest](../app/src/test/java/com/example/facehandscanner/core/YuvToArgbTest.kt)), Release คอมไพล์ผ่าน, ติดตั้งบน Tecno; ตัวเก็บ [log](../build/camera2-c2b3-20261124/live-logcat.txt) + [หน่วยความจำ](../build/camera2-c2b3-20261124/live-memory.txt)
- **ผู้ใช้: กดออกจากหน้า Camera2 แล้วแอปเด้ง** — log 3 ครั้ง (15:51:59, 15:52:11, 15:56:52) `IllegalStateException: Image is already closed` ที่ `Camera2ImageFrame.getTimestampNs` ← FaceAnalyzer ยังประมวลผลเฟรมอยู่ แต่ปิดหน้าแล้วโค้ดปิด ImageReader ซึ่งทำให้ Image ทุกใบใช้ไม่ได้ (ข้อผิดพลาดจากโค้ดขั้นนี้เอง)
- **แก้** `Camera2ImageFrame` อ่านขนาด/เวลา/crop เก็บไว้ตั้งแต่สร้าง และแจ้งเมื่อปิดเฟรม; หน้าทดสอบนับเฟรมที่ยังไม่คืน และ**เลื่อนการปิด ImageReader จนกว่าเฟรมสุดท้ายจะถูกปิด**; unit test 570 ผ่าน, Release คอมไพล์ผ่าน
- **ตรวจซ้ำบน Tecno (สั่งผ่าน adb)** เปิดแล้วกดย้อนกลับ 12 รอบ (ค้าง 1.8–5.1 วิ): **ไม่เด้งเลย**, ต้องเลื่อนการปิดตัวรับภาพ 10/12 รอบ (คือจังหวะที่เคยเด้ง) และปิดได้ครบหลังเฟรมคืน 10/10
- **ผู้ใช้ทดสอบหลังแก้ (16:39–16:40)** ไม่เด้ง; คำแนะนำเปลี่ยนตามท่า (ไม่พบหน้า, ใกล้เกิน/หน้าเกินกรอบ, ไม่อยู่กลาง, ขยับขึ้น → พร้อม) และ**วงรีเป็นสีเขียวเมื่อพร้อม** (ready=true 3 ช่วง: ตำแหน่ง/มุมหน้า/แสง/ความคม ผ่านครบ)
- **อัตราวิเคราะห์** 3.3–5.7 ครั้ง/วิ — น่าจะช้ากว่าหน้า CameraX (ยังไม่ได้วัดเทียบตรง ๆ) สงสัยตัวแปลง YUV→bitmap ที่เขียนด้วย Kotlin สำหรับ MediaPipe → ต้องวัดก่อน C5
- **หน่วยความจำ 30 วิ ไม่มีหน้า (สั่งผ่าน adb 2 รอบ)** Camera2 + FaceAnalyzer 279.9–283.2 MB (native 79–85) · หน้าสแกน CameraX 324.9–329.7 MB (native 116–120) — หน้า CameraX โหลด FaceAttribNet ไว้ด้วย (~42 MB native) จึงถือว่า**ใกล้เคียงกัน** ยังไม่เห็นว่า Camera2 ประหยัดกว่า
- rollback [before-camera2-analyzer-C2b3-20261124](../rollback/before-camera2-analyzer-C2b3-20261124)

## 2026-11-24 · Camera2 ขั้น C2b-2: แปลงตำแหน่งเองคู่กับ CameraX (log อย่างเดียว ผู้ใช้อนุมัติ) — เสร็จ ตรงกับ CameraX

- **สิ่งที่แก้** [Camera2Rules.kt](../app/src/main/java/com/example/facehandscanner/core/Camera2Rules.kt) `mapFromView` (ตัวกลับของ `mapToView`); [FaceCoordinateMapper.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCoordinateMapper.kt) `ownMapToPreview`, `ownGuideToSource`; [CameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/CameraPreview.kt) เวอร์ชันทดสอบบันทึก `event=mapping_compare` วินาทีละครั้ง (กรอบหน้า + วงรีของ CameraX เทียบกับของเรา, `decisionUsed=false`) — การตัดสินยังใช้ของ CameraX
- **ตรวจแล้ว** unit test 569 ผ่าน (+1 แปลงไป-กลับได้ค่าเดิม), Release คอมไพล์ผ่าน, replay 49 ผลตรงรอบก่อนทุกภาพ ค่ากลาง 1,648 ms [replay.json](../build/own-mapping-c2b2-20261124/replay.json)
- **ถ่ายจริงบน Tecno 15:34** 35 ครั้งเทียบ (หน้าขยับใกล้/ไกล/ซ้าย/ขวา/ขึ้นลง): กรอบหน้าต่างสูงสุด **0.00009 px** (ค่ากลาง 0.00006 = เศษทศนิยม), วงรี→ภาพต่าง **0 px** ทุกครั้ง; ไม่มี error; จอ 720×960 ภาพ 480×640 กล้องหน้ากลับซ้ายขวา — หมายเหตุ: จอหน้าสแกนเป็น 3:4 เท่ากับภาพ จึงไม่ได้ทดสอบกรณีครอปบนหน้านี้ (กรณีครอปผ่านด้วยตาใน C2a)
- **เกณฑ์ผ่าน** ต่างจาก CameraX ไม่เกิน 1–2 px; [log](../build/own-mapping-c2b2-20261124/live-logcat.txt)
- rollback [before-own-mapping-C2b2-20261124](../rollback/before-own-mapping-C2b2-20261124)

## 2026-11-24 · Camera2 ขั้น C2b-1: ชั้นกลาง CameraFrame แทน ImageProxy ในส่วนวิเคราะห์ใบหน้า (ผู้ใช้อนุมัติ) — เสร็จ

- **สิ่งที่แก้** [CameraFrame.kt](../app/src/main/java/com/example/facehandscanner/core/CameraFrame.kt) ใหม่ (`CameraFrame`, `CameraFramePlane`, ตัวแปลง `ImageProxyFrame`); [FaceAnalyzer.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceAnalyzer.kt) `analyze(ImageProxy)` ห่อแล้วเรียก `analyzeFrame(CameraFrame)` — OutputTransform ยังใช้ของ CameraX ผ่าน `cameraXProxy` (เปลี่ยนใน C2b-2); FaceLightMeter, FaceCameraPixels, FaceMeshPreviewShadow.detect, FaceHandGuard.live รับ `CameraFrame` แทน ImageProxy; ไม่เปลี่ยนการทำงาน
- **ตรวจแล้ว** unit test 568 ผ่าน, Release คอมไพล์ผ่าน (รอบแรกไม่ผ่าน: `FaceLightMeter.measure` เป็น public แต่รับชนิด internal → เปลี่ยนเป็น internal); replay 49 ผลตรงรอบก่อนทุกภาพ ค่ากลาง 1,680 ms (เครื่องเย็นลงแล้ว — ยืนยันว่ารอบ L1b ที่ 1,970 ms ช้าเพราะความร้อน) [replay.json](../build/camera-frame-c2b1-20261124/replay.json)
- **ถ่ายจริงบน Tecno 15:18–** [log](../build/camera-frame-c2b1-20261124/live-logcat.txt): บันทึก 2/2 ไม่มี crash ไม่มี error จากตัววิเคราะห์/ตัววัดแสง/ความคม/MediaPipe; คำแนะนำเปลี่ยนตามท่า (ใกล้เกิน 15, ไม่อยู่กลาง 8, ขยับขึ้น 6, ไกลเกิน 2 → ค้างนิ่ง → ถ่าย 2); กรอบหน้าและมุมหน้าจาก MediaPipe ทุกเฟรม; แสง READY; วัดความคมได้ทุกเฟรม; เวลาต่อเฟรม 87–173 ms
- rollback [before-camera-frame-C2b1-20261124](../rollback/before-camera-frame-C2b1-20261124) (+ ลบ core/CameraFrame.kt)

## 2026-11-24 · Camera2 ขั้น C2a: เฟรม Camera2 → ML Kit + วาดกรอบหน้าบนพรีวิว (เวอร์ชันทดสอบเท่านั้น ผู้ใช้อนุมัติ C2) — เสร็จ

- **แบ่ง C2** เป็น C2a (หน้าทดสอบ Camera2 ส่งเฟรมให้ ML Kit ตัวเดียวกับหน้าใบหน้า + แปลงพิกัดเอง แล้ววาดกรอบ) และ C2b (เปลี่ยน FaceAnalyzer ให้รับเฟรมผ่านชั้นกลางแทน ImageProxy)
- **สิ่งที่แก้ (C2a)**
  - [Camera2Rules.kt](../app/src/main/java/com/example/facehandscanner/core/Camera2Rules.kt) `mapToView` (กรอบจากภาพวิเคราะห์ตั้งตรง → จอ, กลับซ้ายขวาสำหรับกล้องหน้า, ครอปกลางแบบเดียวกับพรีวิว), `frontAnalysisRotation`
  - [Camera2PreviewTest.kt](../app/src/main/java/com/example/facehandscanner/camera/Camera2PreviewTest.kt) ImageReader YUV ≤ 640 (4:3) → ML Kit FAST (ทิ้งเฟรมระหว่างประมวลผล) → วาดกรอบเขียว; log `analysisFps`, `mlkitMs`, `faces`
- **ตรวจแล้ว** unit test 568 ข้อผ่าน (+2 [Camera2RulesTest](../app/src/test/java/com/example/facehandscanner/core/Camera2RulesTest.kt)); คอมไพล์ Release ผ่าน; ติดตั้งบน Tecno; ตัวเก็บ log + หน่วยความจำ [ตรงนี้](../build/camera2-c2a-20261124)
- **ทดสอบบน Tecno 14:49–14:51** ([log](../build/camera2-c2a-20261124/live-logcat.txt), [หน่วยความจำ](../build/camera2-c2a-20261124/live-memory.txt)) ไม่มี crash
  - ภาพวิเคราะห์ 640×480 หมุน 270; พรีวิว 25–30 fps; ML Kit 7–11 ครั้ง/วิ ใช้ 78–133 ms ต่อภาพ; พบหน้า 0–2 (ส่วนใหญ่ 1)
  - หน่วยความจำ: Camera2 + ML Kit FAST ~202–208 MB (native 34–40 MB) · หน้าสแกนเดิม (CameraX + ML Kit + MediaPipe พรีวิว + FaceAttribNet) ~332–347 MB ก่อนถ่าย → ~480 MB หลังมีการถ่าย/ตรวจ (เทียบตรง ๆ ไม่ได้ เพราะหน้าเดิมมีโมเดลมากกว่า)
  - ผู้ใช้ยืนยัน: กรอบเขียวตรงหน้า และเลื่อนตามหน้าทางเดียวกัน ✓ (การกลับซ้ายขวาและครอปกลางถูก)
- rollback [before-camera2-c2a-20261124](../rollback/before-camera2-c2a-20261124)

## 2026-11-24 · ย้อน L1 + L1b โหลดตัวแยกส่วนเมื่อตรวจรูปแรกแล้วเก็บไว้ (ผู้ใช้อนุมัติ) — เสร็จ (ถ่ายจริงผ่าน) เวลาแม่นยำรอวัดตอนเครื่องเย็น

- **ย้อน L1** คืนไฟล์จาก [before-load-on-demand-L1-20261124](../rollback/before-load-on-demand-L1-20261124) (ไม่มี `release()` / ไม่ปิดตัวหามือแล้ว)
- **L1b** [FaceAccessoryClassifier.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceAccessoryClassifier.kt) `prepare()` โหลดแค่ FaceAttribNet; SelfieMulticlass สร้างตอนตรวจรูปแรกแล้วเก็บไว้ (Hair สร้างเมื่อใช้อยู่แล้ว); เอาสวิตช์ศึกษา `hair_first` ออก; rollback [before-lazy-segmenter-L1b-20261124](../rollback/before-lazy-segmenter-L1b-20261124)
- **ตรวจแล้ว** unit test 566 ผ่าน, Release คอมไพล์ผ่าน; replay 49 + ชุดติดป้าย 40: **ผลตรงเดิมทุกรูป** [replay.json](../build/lazy-segmenter-20261124/replay.json)
  - **ไม่รั่ว** native ตอนเริ่มตรวจ: รูปแรก 49 → รูปที่ 9 402 → รูปสุดท้าย 403 MB (สูงสุด 404) คงที่
  - **เปิดหน้าสแกน** native หลัง prepare 209 → **64 MB**; PSS ที่ 30 วิ (ไม่มีหน้า) **~350 MB** (หลังแก้วงรี ~450, เดิม ~800) [screen_open.txt](../build/lazy-segmenter-20261124/screen_open.txt)
  - **เวลา** รูปแรก 6.0 วิ (เดิม 3.5); ค่ากลาง 1,970 ms (เดิม 1,645–1,689) แต่ทุกขั้นช้าลงเท่า ๆ กัน รวมขั้นที่ไม่ได้แก้ (FaceAttribNet 147 → 166 ms) และเครื่อง**ร้อน Thermal Status 3 (SEVERE)** แบต 46 °C ผิวเครื่อง 48.8 °C → ต้องวัดเวลาใหม่ตอนเครื่องเย็น
- **ถ่ายจริงบน Tecno 14:32** (เครื่องยังร้อน Thermal 3) [log](../build/lazy-segmenter-20261124/live-logcat.txt), [หน่วยความจำ](../build/lazy-segmenter-20261124/live-memory.txt): บันทึก 3/3 ไม่มี crash
  - ตรวจภาพ: รูปแรก 5.7 วิ, รูปที่ 2 2.8 วิ, รูปที่ 3 2.4 วิ (เทียบ 11:19 ก่อน L1b: รูปแรก ~4.7 วิ, ถัดไป ~3.0 วิ) → รูปแรกช้าขึ้น ~1 วิ ตามที่คาด
  - พรีวิวก่อนถ่าย PSS 313–325 MB; หลังถ่าย native คงที่ 466–475 MB; PSS สูงสุด 728 MB (เท่าเดิม ~730 — L1b ไม่ได้ลดค่าสูงสุดตอนตรวจ)
- **ยังไม่ได้ตรวจ** เวลาตอนเครื่องเย็น

## 2026-11-24 · L1 โหลดตัวแยกส่วน/ตัวแยกผม/ตัวหามือเมื่อใช้ และปิดหลังตรวจ (ผู้ใช้อนุมัติ) — **ไม่ผ่าน: หน่วยความจำรั่ว ~16 MB ต่อรูป**

- **สิ่งที่แก้** [FaceAccessoryClassifier.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceAccessoryClassifier.kt) เปิดหน้าโหลดแค่ FaceAttribNet, `check()` ปิด SelfieMulticlass + Hair หลังตรวจ (`release()` ใน [FaceSegmentation.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceSegmentation.kt), [FaceHairSegmentation.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceHairSegmentation.kt)); [FaceCaptureProcessor.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt) ปิดตัวหามือหลังสแกน — รอบแรกคอมไพล์ไม่ผ่าน (`@Synchronized` ซ้ำ) แก้แล้ว
- **ตรวจแล้ว** unit test 566 ผ่าน, Release คอมไพล์ผ่าน; replay 49 + ชุดติดป้าย 40 บน Tecno: **ผลผ่าน/ไม่ผ่านและข้อความตรงเดิมทุกรูป** [replay.json](../build/load-on-demand-20261124/replay.json)
- **ปัญหา 1: หน่วยความจำรั่ว** native ตอนเริ่มตรวจแต่ละรูป 49 → 288 (รูปที่ 9) → 617 (33) → 1,254 MB (89) ค่ากลางเพิ่ม **16 MB ต่อรูป** (เดิมคงที่ ~400–480) — การปิดแล้วสร้างโมเดล MediaPipe ใหม่ไม่คืนหน่วยความจำทั้งหมด (ยังไม่รู้ว่าตัวไหนรั่ว)
- **ปัญหา 2: ช้าลง** ค่ากลางเวลาตรวจ 1,689 → 2,899 ms (+1.2 วิ มากกว่าที่ประเมินไว้ ~1 วิ)
- **ห้ามใช้แบบนี้** — ต้องย้อนกลับหรือเปลี่ยนวิธี; rollback [before-load-on-demand-L1-20261124](../rollback/before-load-on-demand-L1-20261124)

## 2026-11-24 · ศึกษา SelfieMulticlass ใช้ 145 MB (สวิตช์เฉพาะเวอร์ชันทดสอบ ผู้ใช้อนุมัติ) — ไม่ได้ลดอะไร

- **ตรวจแล้ว** โมเดลไม่ได้ถูกคัดลอก: [ModelAssets.kt](../app/src/main/java/com/example/facehandscanner/core/ModelAssets.kt) map ไฟล์ตรงจาก APK (`noCompress tflite`) และตั้ง `setOutputConfidenceMasks(false)` อยู่แล้ว
- **ทดลอง** สวิตช์ `hair_first` (เวอร์ชันทดสอบ) สร้าง Hair Segmenter (ไฟล์ 0.8 MB, ภาพเข้า 512×512) ก่อน SelfieMulticlass; unit test 566 ผ่าน, Release คอมไพล์ผ่าน; วัด 2 รอบตรงกัน [hair_first_1/2](../build/model-memory-20261124)
  - Hair Segmenter สร้าง: **+52 MB** native (+69 RSS) ทั้งที่ไฟล์ 0.8 MB
  - SelfieMulticlass สร้างหลังจากนั้น: **+126 MB** (เดิมเป็นตัวแรก +145) → ค่าเริ่มต้นของ MediaPipe ที่ใช้ร่วม ~19 MB
- **สรุป** หน่วยความจำส่วนใหญ่ไม่ใช่น้ำหนักโมเดล แต่เป็นพื้นที่ทำงานระหว่างคำนวณของแต่ละโมเดล (ขึ้นกับขนาดภาพเข้าและจำนวนช่องในชั้นกลาง) ซึ่งจองไว้ตั้งแต่สร้างและค้างจนปิดตัวแยกส่วน — ลดขนาดด้วยการตั้งค่าไม่ได้ (Tasks API ไม่มีตัวเลือกจำนวนเธรด/พื้นที่ทำงาน) เหลือแค่คุมว่า**สร้างเมื่อไรและปิดเมื่อไร** หรือเปลี่ยนโมเดล
- ตัวเลขเป็นการตีความจากการวัด ยังไม่ได้ยืนยันกับเอกสาร MediaPipe

## 2026-11-24 · M1 วัดหน่วยความจำรายโมเดล (log อย่างเดียว เวอร์ชันทดสอบ ผู้ใช้อนุมัติ) — เสร็จ

- **สิ่งที่แก้** จุดวัด `m1_*` ใน [FaceCaptureProcessor.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt) (`debugMemoryLog` + trace ระหว่างตรวจภาพ), [FaceAccessoryClassifier.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceAccessoryClassifier.kt), [CameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/CameraPreview.kt); replay เก็บบรรทัด memory ด้วย; Release ไม่ทำงาน (เช็ก DEBUG / trace = null) — รอบแรกคอมไพล์ไม่ผ่านเพราะเขียน `\s` ใน regex ผิด แก้แล้ว
- **ตรวจแล้ว** unit test 566 ผ่าน, Release คอมไพล์ผ่าน, replay 49 ภาพ [replay.json](../build/model-memory-20261124/replay.json), เปิดหน้าสแกน 2 รอบ [screen_open3_1/2](../build/model-memory-20261124)
- **ผล (เพิ่มขึ้นของ native MB / RSS MB, Tecno)**

  | เมื่อไร | โมเดล | native | RSS |
  |---|---|---|---|
  | เปิดหน้าสแกน | ML Kit client | +1 | +2 |
  | เปิดหน้าสแกน | FaceAttribNet (ONNX) สร้าง session | +42 | +83 |
  | เปิดหน้าสแกน | **SelfieMulticlass สร้างตัวแยกส่วน** | **+145** | **+167** |
  | พรีวิว | MediaPipe FaceLandmarker VIDEO (จากสวิตช์) | ~+45 | – |
  | พรีวิว | ML Kit FAST (จากสวิตช์, PSS) | ~+60–130 | – |
  | ถ่ายรูปแรก | ML Kit ACCURATE รันครั้งแรก | +34 | +56 |
  | ถ่ายรูปแรก | MediaPipe FaceLandmarker IMAGE (ตัวที่ 2) | +49 | +22 |
  | ถ่ายรูปแรก | HandLandmarker IMAGE | +65 | +55 |
  | ถ่ายรูปแรก | FaceAttribNet รันครั้งแรก | +42 | +54 |
  | ถ่ายรูปแรก | SelfieMulticlass รัน + Hair Segmenter โหลด/รัน | +33 | +58 |
  | รูปถัดไป | (ทุกตัวค้างไว้) | ~0 | ~0 |

- **สรุป** ตัวใหญ่สุดคือ SelfieMulticlass (ไฟล์ 16 MB แต่สร้างแล้ว +145 MB) รองลงมา ML Kit 2 ตัวรวม ~95–165, FaceLandmarker 2 ตัวรวม ~94, FaceAttribNet รวม ~84, HandLandmarker 65 — ยังไม่รู้ว่าทำไม SelfieMulticlass ใช้มากขนาดนั้น

## 2026-11-24 · ศึกษาลดหน่วยความจำโมเดล (ไม่แก้โค้ด)

- **ข้อมูล** จุดวัด `stage=memory` ที่มีอยู่แล้วใน log ถ่ายจริง ([lens-rule](../build/lens-rule-20261124/live-logcat.txt), [glare-message](../build/glare-message-20261124/live-logcat.txt)) — เวอร์ชันทดสอบ (มีโค้ด log ศึกษาเพิ่ม)
- **หน่วยความจำ native (nativeAllocMb) ตอนตรวจภาพถ่ายรูปแรกของรอบ (โมเดลยังไม่โหลด)**
  - เริ่มตรวจ 258–259 MB (มีโมเดลพรีวิว: ML Kit FAST + MediaPipe FaceLandmarker VIDEO + ตัวที่ prepare ตอนเปิดหน้า)
  - หลังตรวจมือบังหน้า **+147 MB** (405–406): ถอด JPEG, ML Kit ACCURATE, MediaPipe FaceLandmarker IMAGE (ตัวที่สอง), HandLandmarker IMAGE
  - หลังตรวจหมวก/แว่น/ผม **+66 MB** (472–476): FaceAttribNet ONNX, SelfieMulticlass, Hair Segmenter
  - รูปถัดไป: คงที่ ~470–482 MB (โมเดลค้างไว้ใช้ซ้ำ ไม่ปล่อย) → **จุดสูงสุด = ค่าคงที่ตลอดที่อยู่หน้านี้**
- **ไฟล์โมเดลรวมแค่ ~50 MB** (FaceAttribNet 21.7, SelfieMulticlass 16.4, HandLandmarker 7.8, FaceLandmarker 3.8, Hair 0.8) แต่ใช้จริง ~470 MB → ส่วนใหญ่คือหน่วยความจำทำงานของตัวรันโมเดล (เทนเซอร์ระหว่างทาง, เธรด, น้ำหนักที่แปลงแล้ว) ไม่ใช่ตัวไฟล์
- **จุดที่ซ้ำ/ลดได้ (ยังไม่ได้วัดทีละตัว)**: FaceLandmarker 2 ตัว (พรีวิว VIDEO + ภาพถ่าย IMAGE); ML Kit 2 ตัว (FAST + ACCURATE) ซึ่งจะหายเมื่อถอด ML Kit (ข้อ 3 G2/G3); จำนวนเธรด/arena ของ ONNX และ MediaPipe; โมเดลค้างไว้ตลอดแม้ไม่ได้ถ่าย
- **ขั้นต่อไปที่เสนอ M1** เพิ่มจุดวัดหน่วยความจำก่อน/หลังโหลดโมเดลแต่ละตัว (log อย่างเดียว เวอร์ชันทดสอบ) เพื่อได้ตัวเลขรายโมเดลก่อนเลือกวิธีลด

## 2026-11-24 · แก้วงรีนำทางให้ใช้หน้ากากเดิมซ้ำ (ผู้ใช้อนุมัติ) — เสร็จ หน่วยความจำหน้าใบหน้าลด ~40%

- **สิ่งที่แก้** [FaceGuideOverlay.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceGuideOverlay.kt) สร้าง `Path` หน้ากาก (สี่เหลี่ยมเจาะวงรี) ครั้งเดียวด้วย `remember(guide, ขนาด)` แทนการสร้างใหม่ทุกครั้งที่วาด หน้าตาเหมือนเดิม
- **ตรวจแล้ว** unit test 566 ข้อผ่าน, คอมไพล์ Release ผ่าน, ติดตั้งบน Tecno; วัด 2 รอบ (เปิดผ่าน adb ไม่มีหน้า) [fixed1/fixed2](../build/memory-face-20261124/switch):
  - **GL mtrack 316,204–366,220 → 9,816–9,828 KB**; **รวม 769,042–821,414 → 449,969–457,578 KB** (ที่ 45 วิ)
  - ยืนยันกลไก: หน้ากากที่สร้างใหม่ทุกครั้งทำให้ตัววาดจอเก็บภาพหน้ากากชิ้นใหม่เรื่อย ๆ
- **ยังไม่ได้ตรวจ** ถ่ายจริงว่าวงรีแสดงและเปลี่ยนเป็นสีเขียวตามเดิม; หน่วยความจำตอนมีหน้าในกล้องและตอนถ่าย (ตัววัดทุก 2 วิ [live-after-fix.txt](../build/memory-face-20261124/live-after-fix.txt)); replay ไม่ได้รัน (แก้เฉพาะการวาดจอ)
- **ถ่ายจริงบน Tecno 13:29** บันทึกได้ 2/2 (13:29:01, 13:29:10) วงรีทำงานตามเดิม (แอปถ่ายเองได้เมื่อวงรีเป็นสีเขียว) ไม่มีรายงานปัญหาจากผู้ใช้
- **หน่วยความจำระหว่างใช้จริง** [live-after-fix.txt](../build/memory-face-20261124/live-after-fix.txt): รอถ่าย 439–460 MB (GL 9–13 MB) → หลังถ่าย/ตรวจภาพ 681–732 MB (GL 20–22 MB) — ส่วนที่เพิ่มหลังถ่ายคือโมเดลตรวจภาพถ่าย (Native Heap) ยังสูงสำหรับเครื่อง 2 GB
- **rollback** [before-overlay-mask-reuse-20261124](../rollback/before-overlay-mask-reuse-20261124)

## 2026-11-24 · หาตัวการหน่วยความจำ GL ~320–368 MB: วงรีนำทางบนหน้าใบหน้า (สวิตช์เฉพาะเวอร์ชันทดสอบ ผู้ใช้อนุมัติ) — เจอแล้ว ยังไม่แก้

- **สิ่งที่เพิ่ม (เวอร์ชันทดสอบเท่านั้น)** ไฟล์ `files/memtest.txt` ใส่คำสั่งปิดทีละตัว: `no_mesh_preview`, `no_hand_guard`, `no_mlkit`, `no_capture`, `no_analysis`, `no_overlay` ([CameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/CameraPreview.kt), [FaceAnalyzer.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceAnalyzer.kt)); Release อ่านไฟล์นี้ไม่ได้ (เช็ก `BuildConfig.DEBUG`); unit test 566 ผ่าน, Release คอมไพล์ผ่าน
- **ผล (PSS รวม / GL mtrack, KB ที่ 45 วิ, เปิดหน้าผ่าน adb ไม่มีหน้าในกล้อง)** [ไฟล์](../build/memory-face-20261124/switch)

  | ปิด | รวม | GL |
  |---|---|---|
  | ไม่ปิด (3 รอบ) | 769,042–821,414 | 316,204–366,220 |
  | MediaPipe พรีวิว | 768,229–768,348 | 365,184–365,312 |
  | ML Kit | 688,352–693,876 | 315,168–319,280 |
  | การถ่ายภาพ (ImageCapture) | 760,446–771,515 | 317,028–323,032 |
  | การวิเคราะห์ภาพ (ImageAnalysis) | 689,905 | 320,356 |
  | **วงรีนำทาง (FaceGuideOverlay)** | **454,349–455,201** | **7,868–8,124** |
  | (เทียบ) หน้าทดสอบ Camera2 | 177,692 | 5,636 |

- **กลไก** `dumpsys gfxinfo`: หน้าใบหน้ามีแคชภาพของตัววาดจอ (HWUI) 277.5 MB 421 ชิ้น (หน้าทดสอบ Camera2 2 MB); สั่ง `send-trim-memory` แล้ว GL ลด 366 → 106 MB แต่ 10 วิโตกลับเป็น 226 MB → สร้างภาพใหม่ตลอด; [FaceGuideOverlay.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceGuideOverlay.kt) สร้าง `Path` หน้ากาก (สี่เหลี่ยมเต็มจอเจาะวงรี) ใหม่ทุกครั้งที่วาด ตัววาดจึงเก็บภาพหน้ากากชิ้นใหม่ทุกครั้ง (~660 KB ต่อชิ้น ≈ จอ 720 กว้าง) — กลไกนี้ยังเป็นข้อสันนิษฐาน แต่การปิดวงรียืนยันว่าเป็นตัวการ
- **อื่น ๆ** ปิด MediaPipe พรีวิวลด Native ~45 MB; ปิด ML Kit ลด ~60–130 MB; ML Kit log `tflite ... XNNPack` 113 ครั้งใน ~12 วิ (สร้างตัวรันโมเดลซ้ำทุกเฟรม? ยังไม่ได้ตรวจ)
- **ยังไม่แก้** — รออนุมัติวิธีแก้

## 2026-11-24 · ศึกษา: หน้าสแกนใบหน้าใช้หน่วยความจำ ~800 MB (ไม่แก้โค้ด)

- **วิธี** เปิดแอปผ่าน adb (กดปุ่มด้วย `input tap`) แล้ว `dumpsys meminfo` ทีละช่วง ไม่ได้ถ่ายภาพ ไม่มีหน้าในกล้อง [ไฟล์ทั้งหมด](../build/memory-face-20261124)
- **ผล (PSS, KB)**

  | สถานะ | รวม | Native Heap | GL mtrack | EGL mtrack |
  |---|---|---|---|---|
  | หน้าแรก | 120,396 | 13,134 | 4,544 | 28,032 |
  | หน้าสแกนใบหน้า 5 / 15 / 30 / 45 วิ | 566,645 / 710,827 / 813,780 / **817,773** | 233,342 | **368,392** | 72,908 |
  | replay 49 ภาพ (โมเดลครบ ไม่มีกล้อง ไม่มีพรีวิว) | 578,020 | 381,896 | **4,980** | – |
  | หน้าสแกนมือ 15 / 30 วิ | 422,562 / 494,306 | 268,206 | 33,988 → 54,600 | 63,976 |

- **สรุป**
  - ตัวใหญ่สุดของหน้าใบหน้าคือ **GL mtrack ~368 MB** (หน่วยความจำกราฟิก) ไม่ใช่โมเดลที่ใช้ตรวจภาพถ่าย — replay ที่โหลดโมเดลครบมี GL แค่ ~5 MB; หน้ามือ (มี HandLandmarker โหมด VIDEO + พรีวิวแบบเดียวกัน) มี GL 34–55 MB
  - สิ่งที่หน้าใบหน้ามีแต่หน้ามือไม่มี ระหว่างพรีวิว: ML Kit สตรีม, `FaceMeshPreviewShadow` (MediaPipe FaceLandmarker โหมด VIDEO), `FaceHandGuard` แบบสด (HandLandmarker VIDEO) → ผู้ต้องสงสัยหลัก แต่**ยังไม่ได้พิสูจน์** ทุกตัวตั้ง Delegate.CPU
  - หน้ามือ GL โต 34 → 55 MB ใน 15 วิ → อาจรั่ว ต้องวัดนานกว่านี้
  - Native Heap 233–382 MB = โมเดล (ตัวที่สองที่ต้องลด)
- **ข้อจำกัด** วัดบน Tecno RAM 7.8 GB; บนเครื่อง 2 GB ตัวเลขอาจต่าง; วัดตอนไม่มีหน้าในกล้อง (มีหน้าอาจสูงกว่า)
- **ขั้นต่อไปที่เสนอ** สวิตช์ในเวอร์ชันทดสอบเพื่อปิดทีละตัว (preview shadow / hand guard สด / ML Kit) แล้ววัด GL ซ้ำ

## 2026-11-24 · ล็อกแอปเป็นแนวตั้งอย่างเดียว (ผู้ใช้สั่ง) — เสร็จ

- **ที่มา** ผู้ใช้: "ไม่หมุนจอดิครับ เอาแค่แนวตั้ง"
- **สิ่งที่แก้** [AndroidManifest.xml](../app/src/main/AndroidManifest.xml) `android:screenOrientation="portrait"` ที่ MainActivity (แอปมี Activity เดียว = ทุกหน้าเป็นแนวตั้ง); โค้ดรองรับการหมุนใน C1 คงไว้เผื่อเครื่องจอใหญ่
- **ตรวจแล้ว** unit test 566 ข้อผ่าน, คอมไพล์ Release ผ่าน, ติดตั้งบน Tecno แล้ว; lint เตือน LockedOrientationActivity/DiscouragedApi (คำเตือน ไม่ใช่ error)
- **ทดสอบบน Tecno** หมุนเครื่องแล้วจอยังเป็นแนวตั้ง (ผู้ใช้ยืนยัน) ✓
- **lint มี error เดิม 32 ข้อ** ไม่เกี่ยวกับรอบนี้ (RestrictedApi `OutputTransform.getMatrix`, opt-in `TransformExperimental` ในโค้ด CameraX ของ CameraPreview/FaceAnalyzer/HandFrameAnalyzer/HandCameraPreview) — จะหมดไปเมื่อเปลี่ยนเป็น Camera2
- **ข้อจำกัด** targetSdk 36: ตาม Android 16 เครื่องจอใหญ่ (แท็บเล็ต/จอพับ กว้าง ≥ 600dp) ระบบอาจไม่ทำตามการล็อกนี้ — ยังไม่ได้ตรวจกับเอกสารทางการรอบนี้ และไม่มีเครื่องทดสอบ
- **rollback** [before-portrait-lock-20261124](../rollback/before-portrait-lock-20261124)

## 2026-11-24 · Camera2 ขั้น C1: เปิดกล้องหน้า + พรีวิวด้วย Camera2 (เวอร์ชันทดสอบเท่านั้น ผู้ใช้อนุมัติ) — เสร็จ (ผ่านทุกข้อบน Tecno)

- **สิ่งที่แก้**
  - [Camera2Rules.kt](../app/src/main/java/com/example/facehandscanner/core/Camera2Rules.kt) ใหม่: เลือกขนาดพรีวิว 4:3 ด้านยาวไม่เกิน 1280 (ประหยัดหน่วยความจำ), อันดับระดับฮาร์ดแวร์, สเกลครอปกลางสำหรับแนวตั้ง
  - [Camera2PreviewTest.kt](../app/src/main/java/com/example/facehandscanner/camera/Camera2PreviewTest.kt) ใหม่: เลือกกล้องหน้าด้วย CameraChoiceRules เดิม เปิดด้วย CameraManager แสดงบน TextureView (หมุนจอได้) ปิดกล้องเมื่อ pause/ปิดหน้า log tag `Camera2Test` (กล้อง, sensorOrientation, ขนาด, การหมุน, fps ทุก 2 วิ, เวลาเปิด/ปิด, error ทุกรหัส)
  - [MainActivity.kt](../app/src/main/java/com/example/facehandscanner/MainActivity.kt) ปุ่ม "ทดสอบกล้อง Camera2 (เวอร์ชันทดสอบ)" แสดงเฉพาะ `BuildConfig.DEBUG`; หน้ากล้องเดิม (CameraX) ไม่เปลี่ยน
- **ตรวจแล้ว** unit test 566 ข้อผ่าน (+4 [Camera2RulesTest](../app/src/test/java/com/example/facehandscanner/core/Camera2RulesTest.kt)); คอมไพล์ Release ผ่าน; ติดตั้งบน Tecno แล้ว (ไม่ได้รัน replay เพราะไม่แตะขั้นตอนตรวจภาพ)
- **หลักฐานที่กำลังเก็บ** [live-logcat.txt](../build/camera2-c1-20261124/live-logcat.txt), [memory.txt](../build/camera2-c1-20261124/memory.txt) (PSS ทุก 3 วิ)
- **หมายเหตุ** หมุนจออัตโนมัติบน Tecno ปิดอยู่ (accelerometer_rotation=0)
- **ทดสอบบน Tecno 12:23–12:25** ([log](../build/camera2-c1-20261124/live-logcat.txt)) ไม่มี crash:
  - เลือกกล้องหน้า ID 1 (4.9 MP, FULL) sensorOrientation 270 พรีวิว 1280×960 เปิดกล้อง 14–68 ms เริ่มพรีวิว 62–211 ms ปิด 44–59 ms; fps 22–30 (ช่วงแรกของแต่ละครั้ง ~23 แล้วขึ้นถึง 25–30)
  - ออกไปหน้า Home แล้วกลับมา / ปิดเปิดจอ: pause → ปิดกล้อง → เปิดใหม่ได้ทุกครั้ง ✓ (ผู้ใช้: ภาพไม่กลับหัวไม่ยืด)
  - **หมุนเป็นแนวนอน: เด้งกลับหน้าแรก** (12:24:32 pause → dispose) เพราะสถานะ "เปิดหน้าทดสอบ" ใช้ `remember` ซึ่งหายเมื่อ Activity ถูกสร้างใหม่ตอนหมุน → แก้เป็น `rememberSaveable` แล้ว (unit test 566 ผ่าน, Release ผ่าน, ติดตั้งแล้ว) รอผู้ใช้ทดสอบหมุนอีกครั้ง
- **ทดสอบหมุนซ้ำ 12:31** หมุนเป็นแนวนอน (displayRotation=1) อยู่หน้า Camera2 ต่อ เปิดกล้องใหม่ใน ~0.3 วิ หมุนกลับแนวตั้งได้ ไม่มี crash; ผู้ใช้: แนวนอนภาพตั้งตรง ไม่ยืด ✓
- **หน่วยความจำ (PSS)** [memory.txt](../build/camera2-c1-20261124/memory.txt): หน้าแรกหลังปิดกล้อง ~130 MB · พรีวิว Camera2 ~175–180 MB · หน้าสแกนใบหน้าเดิม (CameraX + โมเดลวิเคราะห์) ~758 MB — เทียบตรง ๆ ไม่ได้เพราะหน้าเดิมโหลดโมเดลด้วย; เทียบยุติธรรมใน C2
- **ข้อสังเกตใหม่** หน้าสแกนใบหน้าเดิมใช้ ~758 MB บน Tecno ซึ่งสูงสำหรับเครื่อง RAM 2 GB (Redmi 9C 17 พ.ย. วัดได้ 490 MB) — ต้องตรวจแยกว่าส่วนไหนใช้มาก

## 2026-11-24 · ข้อ 4: ผู้ใช้เลือก Camera2 ทั้งแอป (แบบ C) — วางขั้น C1–C10 (ยังไม่แก้โค้ด)

- **ตัดสินใจ** ผู้ใช้: "camera 2 ทั้งแอปครับผมตัดสินเอง" ไม่ได้ถามพี่ออฟ
- **ปรับตามผู้ใช้** เครื่อง RAM 2 GB ต้องใช้ได้: สวิตช์ CameraX/Camera2 มีเฉพาะเวอร์ชันทดสอบ Release ใช้ Camera2 อย่างเดียว, วัดหน่วยความจำทุกขั้นเทียบ CameraX, ถอด CameraX ทันทีที่หน้ามือผ่าน
- **ขั้น** C1 เปิดกล้อง+พรีวิว (ทดสอบ) → C2 วิเคราะห์เฟรม → C3 ถ่าย → C4 ข้อผิดพลาด/ภาพค้าง → C5 หน้าใบหน้าใช้จริง → C6–C9 หน้ามือ → C10 ถอด CameraX ([เอกสาร](project/CAMERA2_BRIEF_2026-11-24.md))

## 2026-11-24 · ข้อ 4 ศึกษา Camera2 (ยังไม่แก้โค้ด)

- **เอกสาร** [CAMERA2_BRIEF_2026-11-24.md](project/CAMERA2_BRIEF_2026-11-24.md)
- **ขอบเขต** 14 ไฟล์ 6,858 บรรทัด import `androidx.camera` (มือ ~4,400 บรรทัด); ใช้ Camera2 อยู่แล้ว: เลือกกล้องตาม ID (Camera2CameraInfo) และหน้ามือตั้ง CaptureRequest ผ่าน Camera2Interop
- **Google** แนะนำ CameraX สำหรับแอปส่วนใหญ่ ใช้ Camera2 เมื่อต้องคุมระดับล่าง และใช้ interop ร่วมได้ (ลิงก์ในเอกสาร)
- **ทางเลือก** A interop เพิ่ม (เสี่ยงต่ำ) · B Camera2 เฉพาะหน้าใบหน้าก่อน 5 ขั้น · C ทั้งแอป (เสี่ยงสูงสุด)
- **ต้องถามพี่ออฟ** อาการ "ปัญหาการจัดการกล้อง" และรุ่นเครื่อง; ต้อง Camera2 ทั้งแอปหรือไม่

## 2026-11-24 · ข้อความ LENS_UNCERTAIN บอกวิธีแก้ + ถอดแว่นได้ (ผู้ใช้อนุมัติ) — replay ผ่าน

- **สิ่งที่แก้** [FaceRejectionReason.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceRejectionReason.kt) "ยังประเมินบริเวณเลนส์และดวงตาไม่แน่ชัด กรุณาปรับมุมรับแสงให้เห็นตาทั้งสองข้างแล้วถ่ายใหม่" → "ยังเห็นดวงตาผ่านเลนส์ไม่ชัด กรุณาก้มหรือเงยหน้าเล็กน้อย หันหลังให้หน้าต่าง หรือถอดแว่นแล้วถ่ายใหม่" (เกณฑ์ไม่เปลี่ยน)
- **ตรวจแล้ว** unit test 562 ข้อผ่าน (+1 `uncertainLensMessageTellsHowToFix`); คอมไพล์ Release ผ่าน; replay 49 + ชุดติดป้าย 40 บน Tecno: ผลผ่าน/ไม่ผ่านไม่เปลี่ยนเลย ข้อความเปลี่ยน 4 ภาพตามที่คาด (glasses_n4, n6, n7, liveD1_183739) ค่ากลาง 1491 ms [replay.json](../build/lens-uncertain-message-20261124/replay.json)
- **หมายเหตุ** n4 กับ n7 (ป้าย: ผ่าน) ยังถูกตัดผิดด้วยเกณฑ์นี้ (คะแนน sunglasses สูงเพราะแสงสะท้อน) — ข้อความใหม่อย่างน้อยบอกวิธีถ่ายผ่าน
- **ยังไม่ได้ถ่ายจริง** ข้อความนี้ขึ้นเมื่อคะแนน sunglasses อยู่ช่วง 0.5–0.65 ซึ่งสั่งให้เกิดบนเครื่องได้ยาก; replay แสดงข้อความจริงจากรูปจริงแล้ว
- **rollback** [before-lens-uncertain-message-20261124](../rollback/before-lens-uncertain-message-20261124)

## 2026-11-24 · D3-6 บันทึกความขรุขระของจุดสีเคลือบในตา (log อย่างเดียว ผู้ใช้อนุมัติ) — เสร็จ

- **สิ่งที่แก้** [FaceEyeQuality.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceEyeQuality.kt) `eye_exposure` เพิ่ม `coatingRatio`, `coatingGrad` (ค่าเฉลี่ย |ต่างความสว่างกับจุดขวาและล่าง| ของจุดฟ้าอมม่วงในแกนตา), `coatingStudyDecisionUsed=false`; เกณฑ์ไม่เปลี่ยน
- **ตรวจแล้ว** unit test 561 ข้อผ่าน (+1 `coatingTextureIsLoggedAndDoesNotChangeTheResult` — รอบแรกพังเพราะภาพทดสอบเปลี่ยนแค่สีฟ้า ความสว่างแทบไม่ต่าง แก้ภาพทดสอบแล้ว); คอมไพล์ Release ผ่าน; replay 49 + ชุดติดป้าย 40 บน Tecno ผลตรงรอบก่อนทุกรูป ค่ากลาง 1503 ms [replay.json](../build/coating-texture-20261124/replay.json)
- **ค่าบนเครื่องตรงกับที่คำนวณบนคอม** A4 (ผ่าน) 8.63 · A3 10.0, A2 10.0, A1 11.1, A7 17.4, C11 17.3, C12 20.0 (ไม่ผ่าน) → ถ้าใช้ "จุดสีเคลือบ ≥ 12% แต่ขรุขระ < 9.5 ไม่ตัด" A4 จะผ่าน ส่วนรูปไม่ผ่านยังถูกตัด แต่ระยะเผื่อจาก A2/A3 แค่ 0.5 → **ยังไม่ใช้ตัดสิน** รอรูปเลนส์เคลือบของเพื่อน
- **หมายเหตุ** ภาพที่ถูกตัดที่ตาข้างแรก แอปไม่ได้วัดตาข้างที่สอง (หยุดทันที) จึงมีค่าข้างเดียว
- **rollback** [before-coating-texture-D3-6-20261124](../rollback/before-coating-texture-D3-6-20261124)

## 2026-11-24 · ศึกษา A4 ถูกตัดผิดเพราะสีเคลือบเลนส์ (ไม่แก้โค้ด)

- **วิธี** จำลองการนับจุดในแกนตาของ `FaceEyeQuality.exposure` บนคอม (ตำแหน่งตาจาก trace `eye_geometry` ของ [replay.json](../build/lens-rule-20261124/replay.json), สคริปต์ coating_measure.ps1 / coating_texture.ps1 ใน scratchpad) — ค่า A4 ตาซ้าย 0.176 ตรงกับ log บนเครื่อง
- **ผล** A4 (ผ่าน) ไม่มีจุดขาวจ้าเลย มีแต่จุดฟ้าอมม่วง 17.6% / 24.1% แต่ **A3 (ไม่ผ่าน) ได้ 17.6% / 19.4% และสว่างน้อยกว่า A4** (สว่างสุด 160 กับ 174) → นับสี/ความสว่างแยกไม่ได้ ถ้าผ่อนเกณฑ์ให้ A4 ผ่าน A3 กับ A2 จะหลุดด้วย (แก้ 1 ผิด สร้าง 2 ผิด)
- **ค่าที่ดูมีหวัง** ความขรุขระ (gradient) ของจุดฟ้าอมม่วง: แสงสะท้อนหน้าต่างมีขอบ ส่วนสีเคลือบเรียบ — A4 8.7 / 8.2 · ไม่ผ่าน A2 10.1, A3 10.2, A1 10.8, A7 17.4, C11 17.2, C12 19.0 · ระยะเผื่อแค่ 1.4 จากจุดราว 20 จุดต่อตา คนเดียวแว่นอันเดียว → ยังไม่พอใช้ตัดสิน
- **ข้อเสนอ** บันทึกค่านี้ลง log ก่อน แล้วตัดสินเมื่อมีรูปเลนส์เคลือบของเพื่อน

## 2026-11-24 · D3-5 เปิดใช้เกณฑ์แสงสะท้อนในแถบตาแบบระวัง (ผู้ใช้อนุมัติ 2.9) — replay ผ่าน ถ่ายจริง 5/5 ถูกตามป้าย (ยังไม่เห็นภาพที่ถูกตัด)

- **สิ่งที่แก้**
  - [FaceLensReflectionStudy.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceLensReflectionStudy.kt) `FaceLensReflectionRules`: ไม่ผ่านเมื่อ bandBlob ข้างใดข้างหนึ่ง ≥ 2.9 **และ** คะแนนแว่น FaceAttribNet ≥ 0.65 → ข้อความเดียวกับ GLARE (บอกวิธีแก้ + ถอดแว่น)
  - [FaceMeshShadow.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceMeshShadow.kt) วัดแสงสะท้อนบนเลนส์ทุกบิลด์ (เดิมเฉพาะ log) ส่งต่อใน `FaceMeshObservation`
  - [FaceAccessoryClassifier.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceAccessoryClassifier.kt) ส่งคะแนนแว่นออกมา (`eyeglassesAttribute`)
  - [FaceCaptureProcessor.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt) ตรวจหลังเกณฑ์เดิมทั้งหมดผ่านแล้ว, trace `lens_reflection_decision`
- **ตรวจแล้ว** unit test 560 ข้อผ่าน (+4 [FaceLensReflectionRulesTest](../app/src/test/java/com/example/facehandscanner/camera/FaceLensReflectionRulesTest.kt)); คอมไพล์ Release ผ่าน; replay บน Tecno [replay.json](../build/lens-rule-20261124/replay.json):
  - 49 ภาพเดิม: ผลตรงรอบก่อนทุกภาพ ค่ากลาง 1502 ms (เดิม 1540)
  - ชุดติดป้าย 40 รูป: เปลี่ยนแค่ 3 รูปตามที่คาด C09 (3.29) C10 (2.99) D07 (3.31) บันทึก → ไม่ผ่าน (แว่น 0.93–0.94); ถูกตามป้าย **29 → 32/40**
  - ยังผิด 8: A4 (เกณฑ์สีเคลือบเดิม ตัดผิด), D08 D15 D17 (แสงสะท้อนจาง/ต่ำกว่า 2.9), C02 C04 D16 D18 (เบลอ ไม่มีตัวจับ)
- **ถ่ายจริงบน Tecno 11:19–11:20** ([log](../build/lens-rule-20261124/live-logcat.txt), [แผ่นรวม](../build/lens-rule-20261124/live_sheet.jpg)) 5 รูป บันทึกทั้งหมด ไม่มี crash; คะแนนแว่น 0.68–0.99; bandBlob #1 1.98 (แสงสะท้อนขอบบนเลนส์ ใกล้เปลือกตา — ผู้ใช้: ผ่าน ✓ แอปตัดสินถูก), #2 0.18, #3–#5 0 → ไม่มีรูปที่ควรผ่านถูกตัด แต่ยังไม่ได้เห็นกรณีที่เกณฑ์ตัดบนเครื่องจริง
- **ข้อจำกัด** ข้อมูลคนเดียวแว่นอันเดียว; ระยะเผื่อจาก C13 (ผ่าน 2.81) แค่ 0.09; คะแนนแว่นบางรูปต่ำ (ต่ำสุด 0.06) → เกณฑ์ไม่ทำงานกับรูปนั้น (ปล่อยผ่านเหมือนเดิม)
- **rollback** [before-lens-rule-D3-5-20261124](../rollback/before-lens-rule-D3-5-20261124) · ตัวเก็บ log [live-logcat.txt](../build/lens-rule-20261124/live-logcat.txt)

## 2026-11-24 · D3: ผู้ใช้เลือกเก็บรูปคนอื่นเพิ่ม — วางแผนถ่าย (ไม่แก้โค้ด)

- **แผนต่อคน (~12 รูป)** แว่นใสไม่มีแสงสะท้อน 3 · แสงสะท้อนทับตา 3 · แสงสะท้อนเหนือตาอย่างเดียว 2 · แสงสะท้อนใต้ตา 1 · ไม่ใส่แว่น 2 · (ถ้าได้) รอยนิ้วมือบนเลนส์ 1; อย่างน้อย 2–3 คน แว่นต่างแบบ
- **การเก็บรูป** เวอร์ชันทดสอบเก็บ JPEG ดิบทั้งผ่าน/ไม่ผ่าน แต่ละโฟลเดอร์เก็บล่าสุด 30 รูป (face_rejected เต็ม 30 แล้ว รูปเก่าที่ต้องใช้ดึงออกมาแล้ว) → ต้องดึงรูปหลังถ่ายแต่ละคน; ไม่ต้องเสียบสายตอนถ่าย เพราะค่าทั้งหมดได้จาก replay ของไฟล์ดิบ
- **ความเป็นส่วนตัว** ขอความยินยอมก่อนถ่าย รูปอยู่ในเครื่องทดสอบและ build/ ของโปรเจกต์เท่านั้น ไม่ส่งออก

## 2026-11-24 · D3-4 วัดก้อนสว่างเฉพาะแถบตา/เปลือกตา (log อย่างเดียว ผู้ใช้อนุมัติ) — ดีขึ้นแต่ยังไม่พอใช้ตัดสิน

- **สิ่งที่แก้** [FaceLensReflectionStudy.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceLensReflectionStudy.kt) เพิ่ม bandOpen / bandBlob / bandNoEye: อ่าน mask เดิมเฉพาะแถบ ตาลบ 0.45 ถึงตาบวก 0.30 เท่าความกว้างตา (bandNoEye ตัดช่องตาออก) decisionUsed=false
- **ตรวจแล้ว** unit test 556 ข้อผ่าน (+1); คอมไพล์ Release ผ่าน; 49 ภาพเดิมผลตรงรอบก่อนทุกภาพ ค่ากลาง 1540 ms; ชุดติดป้าย 40 รูปส่งเข้าแล้วลบออก (เหลือ 49) [replay.json](../build/eye-band-20261124/replay.json)
- **ผล bandBlob เทียบป้าย**
  - ผ่านที่ไม่มีแสงสะท้อน 13 รูป + ไม่ใส่แว่น 7 รูป = 0 ทุกรูป ✓
  - ไม่ผ่าน: C12 5.66, D07 3.31, C09 3.29, A1 3.01, C10 2.99, C08 2.95, D08 2.45, C11 1.69, A2 1.04, A7 1.01 → **จับได้ 10/14** (รวม C09 C10 D07 D08 ที่แอปปล่อยผ่านอยู่ตอนนี้)
  - **พลาด** A3, D15, D17 (แสงสะท้อนจางมาก) = 0 · **ผ่านแต่ค่าสูง** C13 2.81, C14 1.73, C05 1.12 (แสงสะท้อนใกล้ขอบบนของแถบ)
  - ถ้าตั้ง ≥ 1.0: ผิด 6 รูป (ตัดผิด 3, พลาด 3) — ยังไม่ถึงเป้าศูนย์ข้อผิดพลาด
  - **ภาพสต็อกไม่ใส่แว่นได้ค่าสูง** (aswan 9.83, cap_31407392 4.57, beard_11092039 3.98) → ต้องรู้ว่าใส่แว่นก่อนจึงใช้ได้
- **ข้อจำกัด** ข้อมูลจากคนเดียว แว่นอันเดียว 40 รูป — ตั้งเกณฑ์จากชุดนี้เสี่ยงเกินพอดี

## 2026-11-24 · กฎแว่น ขั้น 3: วัดชุดติดป้ายกฎ B 40 รูปบน Tecno (วิเคราะห์ ไม่แก้โค้ด)

- **ป้าย** ผู้ใช้ยืนยันตามที่ผมเดา ยกเว้น **A4 = ผ่าน** (ผมเดาผิด); B13 B14 ผ่าน · [manifest](../build/ruleb-set-20261124/manifest.txt): ไม่ผ่าน (แสงทับตา) 14, เบลอ/ไม่ชัด 4, ผ่าน (มีแว่น) 15, ไม่ใส่แว่น 7 (ตัด #21 รอบ 08:39 ออก ป้ายกฎ B ยังไม่ชัด)
- **วิธี** ส่งรูปเข้า files/head_cover_cases ชั่วคราว รัน replay แล้วลบออก (หลังลบเหลือ 49 เท่าเดิม); 49 ภาพเดิมผลตรงรอบก่อนทุกภาพ [replay.json](../build/ruleb-set-20261124/replay.json)
- **ทำไม A4 ถูกตัด** เกณฑ์เดิม core_brightness_or_coating: จุดฟ้าอมม่วงสว่างในตาซ้าย 17.6% ≥ 12% (ขาวจ้า 0%) — เลนส์เคลือบกันแสงสีฟ้าในที่สว่าง; A1 17.4% A3 17.6% (ไม่ผ่าน) เท่ากัน → เกณฑ์เดิมแยกไม่ได้
- **ผลเทียบป้าย**
  - เกณฑ์เดิม (coreBright) ปล่อยผ่าน 7 รูปที่ควรไม่ผ่าน (C09 C10 D07 D08 D15 D17 มีค่า 0–0.08) และตัดผิด A4
  - ก้อนสว่างบนเลนส์ (D3-3) ไม่ผ่าน 0–2.77 / ผ่าน 0–1.52 ปนกัน: C13 C14 (แสงสะท้อนเหนือตา = ผ่านตามกฎ B) ได้ 1.35/1.52 เพราะกล่องครอบถึงคิ้ว; ไม่ใส่แว่นทั้ง 7 ได้ 0
  - glare ตาดำ, lidSharp, catch แยกไม่ได้
  - เบลอ/ไม่ชัด 4 รูป ไม่มีค่าไหนจับได้
- **สรุป** กฎ B ต้องรู้ตำแหน่ง: ต้องวัดเฉพาะแถบตาและเปลือกตา ไม่ใช่ทั้งเลนส์

## 2026-11-24 · กฎแว่น ขั้น 2: แผ่นติดป้ายตามกฎ B 14 รูป — รอป้ายจากผู้ใช้

- **แผ่น** [ruleB_label_sheet.jpg](../build/glare-message-20261124/ruleB_label_sheet.jpg) + [ดัชนี](../build/glare-message-20261124/ruleB_label_index.txt): A1–A8 (ถ่าย 09:48–09:49), B13 B14 (รอบ 08:41 แสงสะท้อนเหนือตา), glasses_n3 n4 n7 n8
- **ผมเดา (ยังไม่ใช่ป้าย)** ไม่ผ่าน A1–A4 A7 · ผ่าน A5 A6 A8 n3 n4 n7 n8 · B13 B14 ไม่แน่ใจ (แสงสะท้อนลงมาถึงขอบเปลือกตาบนหรือไม่)
- ไม่แก้โค้ด

## 2026-11-24 · กฎแว่น ขั้น 1: ข้อความแจ้งแสงสะท้อนบอกวิธีแก้ + ถอดแว่นได้ (ผู้ใช้อนุมัติ) — ถ่ายจริงผ่าน

- **สิ่งที่แก้** [FaceEyeQuality.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceEyeQuality.kt) `GLARE`: "มีแสงสะท้อนหรือแสงจ้าบังบริเวณตา กรุณาปรับมุมรับแสงแล้วถ่ายใหม่" → "มีแสงสะท้อนบังบริเวณตา กรุณาก้มหรือเงยหน้าเล็กน้อย หันหลังให้หน้าต่าง หรือถอดแว่นแล้วถ่ายใหม่" (ไม่ใช้คำว่า "บนแว่นตา" เพราะขึ้นกับคนไม่ใส่แว่นได้ด้วย) ไม่ได้เปลี่ยนเกณฑ์
- **ตรวจแล้ว** unit test 555 ข้อผ่าน (+1 `glareMessageTellsHowToFix` ใน [FaceRejectionReasonsTest](../app/src/test/java/com/example/facehandscanner/camera/FaceRejectionReasonsTest.kt)); คอมไพล์ Release ผ่าน; replay 49/49 ผลตรงรอบก่อน ค่ากลาง 1472 ms [replay.json](../build/glare-message-20261124/replay.json) — **ไม่มีภาพใน replay ที่ขึ้นข้อความนี้** จึงต้องดูจากการถ่ายจริง
- **ถ่ายจริงบน Tecno 09:48–09:49** ([log](../build/glare-message-20261124/live-logcat.txt), [แผ่นรวม](../build/glare-message-20261124/live_sheet.jpg)) 8 รูป ไม่มี crash: ไม่ผ่าน 5 รูป ขึ้นข้อความใหม่ครบทั้ง 5 (#1–#4 #7 มีแสงสะท้อนของหน้าต่างบนเลนส์ช่วงตา); บันทึก 3 รูป (#5 #8 แว่นใส, #6 มีแสงสะท้อนเล็กที่ขอบบนเลนส์ขวา เหนือตา = ผ่านตามกฎ B) — ป้ายตามกฎ B ยังรอผู้ใช้ยืนยัน
- **ตัวเก็บ JPEG ดิบของรูปที่บันทึก (D3-3)** ทำงานบนเครื่องแล้ว 3 ไฟล์ใน files/face_debug_saved
- **ยังไม่ได้ปรับ** ข้อความ LENS_UNCERTAIN ("ยังประเมินบริเวณเลนส์และดวงตาไม่แน่ชัด…") ซึ่งขึ้นกับแว่นสะท้อนบางภาพเช่นกัน
- **ตัวเก็บ log** [live-logcat.txt](../build/glare-message-20261124/live-logcat.txt) · **rollback** [before-glare-message-20261124](../rollback/before-glare-message-20261124)

## 2026-11-24 · ผู้ใช้เลือกกฎแว่นแบบ B+C+D (ไม่ได้ถามพี่ออฟ) — ยังไม่แก้โค้ด

- **B** ไม่ผ่านเฉพาะแสงสะท้อนที่ทับตาหรือเปลือกตา แสงที่อยู่ส่วนอื่นของเลนส์ให้ผ่าน (ตรง ISO/IEC 39794-5 Annex D.2.3.6 ตามที่อ้างใน [arXiv 2211.08030](https://arxiv.org/pdf/2211.08030) ยังไม่ได้อ่านตัวมาตรฐาน)
- **C** ข้อความบอกวิธีแก้ (ก้ม/เงยหน้าเล็กน้อย หันหลังให้หน้าต่าง) · **D** เสนอให้ถอดแว่นได้
- แทนกฎ "ห้ามมีแสงสะท้อนบนแว่นเลย" ที่ตั้งเช้านี้ → ป้าย #13 #14 (แสงสะท้อนเหนือตา) และ n3 n4 n7 n8 ต้องติดใหม่ตามกฎ B

## 2026-11-24 · รายงานสถานะ 5 ข้อถึงพี่ออฟ

- **เอกสาร** [POFF_SUMMARY_2026-11-24.md](project/POFF_SUMMARY_2026-11-24.md) ข้อความที่ผู้ใช้รายงาน + หลักฐานแต่ละข้อ
- **ตรวจแล้ว** เทียบกับ WORK_LOG และโค้ด: manifest ลบสิทธิ์เน็ตแล้ว, ML Kit 16.1.7 และ CameraX ยังอยู่ใน build.gradle.kts
- **ยังไม่ทำ** ไม่มีการแก้โค้ดในรอบนี้

## 2026-11-24 · D3-3 วัดก้อนสว่างบนเลนส์ + บิลด์ทดสอบเก็บ JPEG ดิบทุกรูป (log อย่างเดียว ผู้ใช้อนุมัติ) — รอถ่ายชุดติดป้าย

- **สิ่งที่แก้**
  - [FaceLensReflectionStudy.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceLensReflectionStudy.kt) ใหม่: กล่องเลนส์จากจุด MediaPipe (คิ้วถึงใต้ตา 0.9 เท่าความกว้างตา), จุดสว่าง = ≥ p75 ของกล่อง + 35, ตัดเส้นบาง (กรอบแว่น) ด้วย opening k = 6% ความกว้างตา, รายงาน bright / open / blob; เขียนใน `mediapipe_eye_study` (`lensL/lensR/lensMs`, decisionUsed=false)
  - [CameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/CameraPreview.kt) + [FaceDebugRejectedPhotos.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceDebugRejectedPhotos.kt): **บิลด์ทดสอบเท่านั้น** เก็บ JPEG ดิบของรูปที่บันทึกด้วยใน files/face_debug_saved (Release ไม่เก็บ)
- **ตรวจแล้ว** unit test 554 ข้อผ่าน (+4 [FaceLensReflectionStudyTest](../app/src/test/java/com/example/facehandscanner/camera/FaceLensReflectionStudyTest.kt)); คอมไพล์ Release ผ่าน
- **replay 1 (อ้างอิงค่ากลาง)** 49/49 ผลตรงเดิม แต่ค่าใช้ไม่ได้: ทุกภาพสว่าง 25–40% เพราะคิ้ว/ตาดำดึงค่ากลางลง → เปลี่ยนเป็น p75 [replay.json](../build/lens-reflection-20261124/replay.json)
- **replay 2 (p75)** 49/49 ผลตรงเดิม ค่ากลางเวลา 1494 ms; lensMs ค่ากลาง 50 สูงสุด 464 ms [replay2.json](../build/lens-reflection-20261124/replay2.json)
  - blob ใหญ่สุดต่อภาพ: แว่นไม่ผ่าน n5 (ฝ้า) 8.50, C 2.46, n6 1.50 · แว่นผ่าน n8 0.31, n3 0, 183631 0, bare_clear 0 · **แต่ n7 1.39, n4 1.36 (ป้ายเดิม "ผ่าน")** มีแสงสะท้อนเป็นเส้นบนเลนส์ล่าง → ต้องให้ผู้ใช้ติดป้ายใหม่ตามกฎใหม่ [relabel_n4_n7.jpg](../build/lens-reflection-20261124/relabel_n4_n7.jpg)
  - **คนไม่ใส่แว่นได้ค่าสูง** (beard_6200777 12.42, beard_10019539 9.83) = ผิวมัน/หน้าผากสว่าง → ใช้ได้เฉพาะเมื่อรู้ว่าใส่แว่น ซึ่งคะแนน eyeglasses ยังไม่น่าเชื่อ
- **ตัวเก็บ log** เริ่ม 09:05 [live-logcat.txt](../build/lens-reflection-20261124/live-logcat.txt) ตรวจแล้วรับข้อความได้
- **rollback** [before-lens-reflection-D3-3-20261124](../rollback/before-lens-reflection-D3-3-20261124)

## 2026-11-24 · D3-2 ป้าย 21 รูป + กฎใหม่จากผู้ใช้: ห้ามมีแสงสะท้อนบนแว่นเลย (วิเคราะห์ ไม่แก้โค้ด)

- **กฎใหม่ (ผู้ใช้)** มีแสงสะท้อนตรงไหนบนเลนส์ก็ไม่ผ่าน แม้ไม่ทับตา ข้อความ: "มีแสงสะท้อนบนแว่นตา กรุณาเปลี่ยนมุมถ่าย"
- **ป้าย** ผ่าน: #1 #3 #5 #6 #7 #15–#20 · ไม่ผ่าน: #2 "เบลอ", #4 "ไม่ชัด", #8–#14 #21 แสงสะท้อน → แอปผิด 6 รูป (#2 #4 #9 #10 #13 #14 บันทึกทั้งที่ควรไม่ผ่าน); #8 #11 #12 #21 ตัดถูก
- **ค่า D3-2 แยกไม่ได้** lidSharp แว่นผ่าน 0.33–0.70 / ไม่ผ่าน 0.27–0.73; catch ผ่าน 64–91 / ไม่ผ่าน 60–130; glare ทุกรูป < 45
- **ลองนับจุดสว่างทั้งกรอบเลนส์ (กล่องประมาณ, สคริปต์ lens_measure.ps1)** แยกไม่ได้: กรอบโลหะ/ที่รองจมูกในรูปผ่านก็สว่าง (#7 ขวา 1.48% ≥200) มากกว่ารูปแสงสะท้อนของหน้าต่าง #10 (0.76–0.84%)
- **สรุป** ต้องรู้ตำแหน่งเลนส์จริงและตัดเส้นกรอบออกก่อน ค่าภาพรวม ๆ ไม่พอ

## 2026-11-24 · D3-2 ถ่ายชุดติดป้าย 08:39–08:43 บน Tecno — รอป้ายจากผู้ใช้

- **ผล** 21 รูป: แอปบันทึก 17, ไม่ผ่าน 4 (#8 #11 #12 #21 "มีแสงสะท้อนหรือแสงจ้าบังบริเวณตา") ไม่มี crash; ทุกรูปมีค่า clarity ใน log
- **หลักฐาน** [live_eyes_sheet.jpg](../build/eye-clarity-20261124/live_eyes_sheet.jpg), [sheet_index.txt](../build/eye-clarity-20261124/sheet_index.txt), รูปเต็ม [live/](../build/eye-clarity-20261124/live), [live-logcat.txt](../build/eye-clarity-20261124/live-logcat.txt)
- **สังเกตเบื้องต้น (ยังไม่มีป้าย)**: #21 ดูเป็นแว่นใสแต่แอปไม่ผ่าน; #9 #10 #13 #14 มีแสงสะท้อนของหน้าต่างบนเลนส์แต่แอปบันทึก
- **ยังต้องทำ** ป้ายผ่าน/ไม่ผ่านจากผู้ใช้ แล้วเทียบ lidSharp / catch / glare

## 2026-11-24 · D3-2 ค่าวัดความคมขอบตาและจุดสว่างในตา (log อย่างเดียว ผู้ใช้อนุมัติ) — replay ผ่าน รอถ่ายชุดติดป้าย

- **สิ่งที่แก้** [FaceIrisStudy.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceIrisStudy.kt) เพิ่ม `FaceEyeClarityStudy` (lidEdge, lidSharp = ขอบเปลือกตาบนช่วงสั้น/ช่วงยาว, catch = จุดสว่างในตาดำ p98−p50); [FaceMeshShadow.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceMeshShadow.kt) เขียน `clarityL/clarityR` ใน `mediapipe_eye_study` (decisionUsed=false ไม่มีผลต่อการตัดสิน)
- **ตรวจแล้ว** unit test 550 ข้อผ่าน (+3 [FaceEyeClarityStudyTest](../app/src/test/java/com/example/facehandscanner/camera/FaceEyeClarityStudyTest.kt)); คอมไพล์ Release ผ่าน
- **replay ไม่จบ** ได้ 7/49 ภาพ ([replay.json](../build/eye-clarity-20261124/replay.json)) ทั้ง 7 ผลตรงเดิม แต่ bare_normal57 ใช้ 216 วินาที — ตอนนั้นมือถือมี Facebook/Messenger ทำงาน (CPU 45%), RAM ว่าง 192 MB, load 14 ไม่ได้มาจากโค้ดที่เพิ่ม (ภาพอื่น 2–5 วินาที) ต้องรันใหม่ตอนเครื่องว่าง
- **replay รอบ 2 (หลังผู้ใช้ปิด Facebook/Messenger)** 49/49 ผลตรงเดิมทุกภาพ ([replay.json](../build/eye-clarity-20261124/replay.json)); ค่ากลาง 1248 ms (เดิม 1563) แต่ 5 ภาพแรกช้า (สูงสุด 72.7 วินาที) ตอนนั้นเครื่องโหลด 15 หลังติดตั้ง APK ทดสอบค้าง ภาพที่ 6 เป็นต้นไปปกติ — ยังไม่ได้วัดเวลาของโค้ดใหม่แยกต่างหาก
- **ค่าใหม่บน replay ยังแยกไม่ได้**: ภาพ replay ตาเล็ก (กว้าง ~70 px) lidSharp 0.24–0.59 ปนกัน; catch ข้างต่ำ n5 (ไม่ผ่าน) 27 แต่ n4 (ผ่าน) 37 → ต้องดูภาพถ่ายจริงความละเอียดเต็ม
- **ตัวเก็บ log** เริ่ม 08:29 [live-logcat.txt](../build/eye-clarity-20261124/live-logcat.txt) ตรวจแล้วรับข้อความได้
- **rollback** [before-eye-clarity-D3-2-20261124](../rollback/before-eye-clarity-D3-2-20261124)

## 2026-11-24 · D3 แว่น: ป้ายจากผู้ใช้ 12 รูป + ลองหาค่าที่แยกได้ (วิเคราะห์ ไม่แก้โค้ด)

- **ป้ายผู้ใช้** ผ่าน: #1 #4 #6 #23 #24 #25 · ไม่ผ่าน: #7 #8 #15 #17 (แสงสะท้อน), #16 "ไม่ชัด", #18 "เบลอ" → แอปบันทึกผิด 6/12
- **ดูภาพขยาย** [zoom_eyes_blur.jpg](../build/d3-20261123/zoom_eyes_blur.jpg): #15–#18 มีแสงสะท้อนจาง/คราบบนเลนส์พาดผ่านเปลือกตาบนซ้าย ทำให้ขอบตาไม่คม (แบบเดียวกับ n5 เลนส์ฝ้า) ส่วนกรอบแว่นยังคม = กล้องโฟกัสถูก
- **ค่าที่ลองแล้วแยกไม่ได้**: glare ม่านตา (#15–#18 ได้ 4–35 เท่ารูปผ่าน), ความคมทั้งหน้าที่แอปใช้ (#16 876, #18 1066 vs #1 942)
- **ค่าที่ดูมีหวัง (ตำแหน่งตาประมาณ ไม่ได้ใช้ landmark)**: จุดสว่างในตา p99−p50 ข้างที่ต่ำกว่า — แว่นผ่าน 44–61, แว่นไม่ผ่าน 17–42; แต่ไม่ใส่แว่น #25 ได้ 24 → ใช้ตรง ๆ จะตัดคนไม่ใส่แว่นผิด และมีแว่นผ่านแค่ 3 รูป ยังสรุปไม่ได้
- **สคริปต์** eye_measure2.ps1 / zoom_eyes2.ps1 ใน scratchpad

- **ข้อมูล** [live_eyes_sheet.jpg](../build/d3-20261123/live_eyes_sheet.jpg) + [live-logcat.txt](../build/d3-20261123/live-logcat.txt) + replay 49 ภาพ [replay.json](../build/backlit-dim-20261123/replay.json)
- **ค่า glare (ซ้าย/ขวา) ของรูปที่แอปบันทึก**: #1 −41/−14, #4 −27/−9, #6 −23/−25, **#7 89/6 (เกณฑ์ปัจจุบันจับได้)**, **#8 45/−12 (จับไม่ได้: สูงไม่ถึง 60)**, #15 13/3, #16 15/0, #17 35/18, #18 4/−2, #23 16/0, #24 22/1, #25 19/15
- **ดูด้วยตา (รอผู้ใช้ยืนยัน)**: #7 และ #8 มีแสงสะท้อนของหน้าต่างทับตาข้างซ้าย; #15–#17 มีแสงสะท้อนเหนือตา ไม่ทับตาดำ
- **ลองเกณฑ์ใหม่ สูง ≥ 40 และห่าง ≥ 50 บนข้อมูลเดิม (ยังไม่แก้โค้ด)**: replay จับเพิ่มแค่ niqab_19298222 (52/−16) ซึ่งแอปไม่ผ่านอยู่แล้ว; จับ #7, #8 และภาพ 14:50:57 (104/16); ภาพผ่านที่ใกล้เกณฑ์ที่สุดคือ 39/−6 (ห่าง 45) และ −22/37 (ห่าง 59 แต่สูงแค่ 37) → **ระยะเผื่อแคบทั้งสองฝั่ง ต้องเก็บภาพเพิ่ม**
- **ยังต้องทำ** ป้ายผ่าน/ไม่ผ่านจากผู้ใช้ของ 12 รูป, ถ่ายแสงสะท้อนเพิ่ม, เลนส์ฝ้า (n5) ยังจับไม่ได้, n4/n7 ยังถูกตัดผิดจากคะแนน sunglasses

## 2026-11-23 · เกณฑ์ย้อนแสงต้องเป็นหน้ามืดด้วย (แบบ A ผู้ใช้อนุมัติ) — เสร็จ

- **สิ่งที่แก้** [FaceLightingRules.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceLightingRules.kt) `MAX_BACKLIT_HIGHLIGHT = 145`: BACKLIT เมื่อความต่าง < 70 และฉากหลังสว่างกว่าหน้า **และ p90 ของหน้า < 145** (ใช้ทั้งพรีวิวและภาพถ่าย)
- **ตรวจแล้ว** unit test 547 ข้อผ่าน ([FaceLightingRulesTest](../app/src/test/java/com/example/facehandscanner/camera/FaceLightingRulesTest.kt) เพิ่มค่าจริง 15:03:09, 14:52:48, 14:50:57 และขอบ 144/145); คอมไพล์ Release ผ่าน; เล่น 49 ภาพบน Tecno ผลตรงเดิม เฉลี่ย 1417 ms [replay.json](../build/backlit-dim-20261123/replay.json)
- **ถ่ายจริงบน Tecno 16:15–16:17** [log](../build/backlit-dim-20261123/live2-logcat.txt) ไม่มี crash:
  - ชุด 1–2 (ผนังขาว, ในห้องใส่แว่น) บันทึกได้ 6/6 (ความต่าง 77–110 — รอบนี้แสงไม่เรียบเท่ารอบ 14:49 จึงยังไม่ได้เห็นภาพแบบที่เคยตัดผิดผ่านจริงบนเครื่อง; ครอบด้วย unit test ค่าจริง)
  - ชุด 3 ย้อนแสงหน้าต่างจริง: ภาพแรกไม่ผ่าน "แสงด้านหลังแรงกว่าใบหน้า" (p90 130, ความต่าง 59, หน้า 105 ฉากหลัง 132) [ภาพ](../build/backlit-dim-20261123/rejected/20261123_161649_806_rot0.jpg) ✓; หลังจากนั้นพรีวิวหาหน้าไม่เจอ (มืด) จึงถ่ายต่อไม่ได้ ✓
  - ภาพย้อนแสงจริงภาพแรกบน Tecno: p90 130 ห่างเกณฑ์ 145 แค่ 15
- **ยังไม่ได้ทดสอบ** ภาพหน้าสว่างแสงเรียบ (แบบ 15:03:09) บนเครื่องหลังแก้; ย้อนแสงที่กล้องปรับหน้าให้สว่างเกิน 145
- **ย้อนกลับ** `rollback/before-backlit-dim-20261123/`
## 2026-11-23 · ศึกษาเกณฑ์ย้อนแสง (ยังไม่แก้โค้ด)

- **เกณฑ์ตอนนี้** [FaceLightingRules.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceLightingRules.kt) BACKLIT เมื่อ p90−p10 ของหน้า < 70 และพื้นหลังสว่างกว่าหน้าเฉลี่ย (ตั้ง 11-19 จากภาพแสงไม่ดี 3 ภาพ Redmi 9C)
- **ภาพย้อนแสงจริงที่ต้องไม่ผ่าน** (11-19 Redmi 9C [ภาพ](../build/face-light-20261119/saved2/sheet.jpg)): p90 หน้า 107–129, หน้าเฉลี่ย 81–100, ความต่าง 45–54 = **หน้ามืด/มัว**
- **ภาพที่ตัดผิดวันนี้** (Tecno 14 ภาพ: 13 จากรอบแว่น [log](../build/d3-20261123/live-logcat.txt) + 15:03:09 [ภาพ](../build/d3-20261123/live/rejected-fixed/20261123_150309_600_rot0.jpg)): p90 161–179, หน้าเฉลี่ย 132–148, ความต่าง 52–69, ฉากหลังสว่างกว่าหน้าแค่ 4–31 = **หน้าสว่าง แสงเรียบ**
- **ค่าที่ลองแยก**: p90 ของหน้า แยกได้ชัด (≤129 กับ ≥161); หน้าเฉลี่ย/ฉากหลัง ซ้อนกัน (0.79 กับ 0.81); p90/ฉากหลัง ซ้อนกัน (0.98 กับ 0.97)
- **ภาพทดสอบ 49 ภาพ** ไม่มีภาพใดเข้าเงื่อนไขย้อนแสง (ความต่าง < 80 และฉากหลังสว่างกว่า) → เปลี่ยนเกณฑ์แล้วผลไม่เปลี่ยน; ภาพใกล้หน้าต่าง 11:17 ความต่าง 76/79 ผ่านอยู่แล้ว
- **แหล่งอ้างอิง** ISO/IEC 29794-5 (OFIQ) วัด "ความสม่ำเสมอของแสง" เป็นข้อดี และไม่กำหนดเกณฑ์ตัดสิน (OFIQ FAQ, eu-LISA); แนวทาง ISO/IEC 39794-5 ให้หน้ามีช่วงความสว่าง ≥ 7 บิต (NIST IFPC 2022) — ยังไม่ได้อ่านตัวมาตรฐานฉบับเต็ม
- **เสนอ** ย้อนแสงต้องเป็นหน้ามืดด้วย: เพิ่มเงื่อนไข p90 < 145 (กลางระหว่าง 129 กับ 161); ยังไม่มีภาพย้อนแสงจริงบน Tecno
## 2026-11-23 · แก้ตัวเก็บภาพที่ไม่ผ่าน (เวอร์ชันทดสอบ) ที่เก็บได้แต่ไฟล์ศูนย์ล้วน (ผู้ใช้อนุมัติ)

- **สิ่งที่แก้** [CameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/CameraPreview.kt) คัดลอก JPEG (`debugCopy`) ก่อนส่งตรวจ เฉพาะ `BuildConfig.DEBUG` แล้วเก็บสำเนานี้ตอนไม่ผ่าน และล้างสำเนาทิ้งเสมอ; [FaceDebugRejectedPhotos.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceDebugRejectedPhotos.kt) ตรวจหัวไฟล์ JPEG (FF D8) ถ้าไม่ใช่จะบันทึก `debug_rejected_photo_skipped` แทนการเก็บไฟล์เสีย
- **ตรวจแล้ว** unit test 545 ข้อผ่าน ([FaceDebugRejectedPhotosTest](../app/src/test/java/com/example/facehandscanner/camera/FaceDebugRejectedPhotosTest.kt)); คอมไพล์ Release ผ่าน (รุ่น Release ไม่คัดลอกภาพ); เล่น 49 ภาพบน Tecno ผลตรงเดิม เฉลี่ย 1436 ms [replay-keeper.json](../build/d3-20261123/replay-keeper.json)
- **ถ่ายจริงบน Tecno 15:03** เก็บได้ 2 ภาพ เป็น JPEG จริง (หัวไฟล์ FF D8) เปิดเป็นภาพหน้าผู้ใช้ได้ [rejected-fixed](../build/d3-20261123/live/rejected-fixed/): 15:03:27 หลับตา → "ยังยืนยันการเปิดตา…" (ถูก); 15:03:09 หลับตาหน้าผนังขาว → "แสงด้านหลังแรงกว่าใบหน้า" ทั้งที่หน้าสว่างเรียบดี (p90 172, ฉากหลัง 174 หน้า 145, ความต่าง 52) = ตัวอย่างภาพที่เกณฑ์ย้อนแสงตัดผิด
- ไฟล์ศูนย์ 13 ไฟล์จากรอบ 14:49 ยังอยู่ในเครื่อง (แอปลบเองเมื่อเกิน 30 ภาพ)
- **ย้อนกลับ** `rollback/before-keeper-copy-fix-20261123/` + ลบ FaceDebugRejectedPhotosTest.kt และฟังก์ชัน isJpeg
## 2026-11-23 · D3-2 ถ่ายภาพแว่นจริง 25 ภาพ (14:49–14:53) — ได้ข้อมูลบางส่วน + พบ 2 ปัญหา

- **ถ่ายจริงบน Tecno** [log](../build/d3-20261123/live-logcat.txt) 25 ภาพ ไม่มี crash: บันทึกได้ 12, ไม่ผ่าน 13 (ทั้ง 13 = "แสงด้านหลังแรงกว่าใบหน้า"); ผู้ใช้: ถ่ายไม่ครบชุดเพราะขึ้นแสงด้านหลังบ่อย, เลนส์ฝ้าทำไม่ได้
- **ภาพที่บันทึกได้** [แผ่นภาพตา 12 ภาพ](../build/d3-20261123/live_eyes_sheet.jpg) (ลำดับ #1–#25 ตามเวลา [sheet_index_all.txt](../build/d3-20261123/sheet_index_all.txt)); #7 และ #8 มีแสงสะท้อนของหน้าต่างพาดเลนส์ซ้ายทับตา แต่แอปบันทึก; ค่าแสงพาดตาดำ #7 ตาซ้าย 89 / ขวา 6 → กฎ D3-1 จะจับ; #8 45 / −12 → กฎไม่จับ; รอป้ายจากผู้ใช้
- **ปัญหา 1: ตัวเก็บภาพที่ไม่ผ่าน (เวอร์ชันทดสอบ) เก็บได้แต่ไฟล์ศูนย์ล้วน** [FaceCaptureProcessor.kt:359](../app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt) ล้าง `captured.bytes.fill(0)` ตอนตรวจจบ ก่อน [CameraPreview.kt:388](../app/src/main/java/com/example/facehandscanner/camera/CameraPreview.kt) จะเก็บ → ภาพไม่ผ่าน 13 ภาพหาย (มีแค่ค่าใน log); รอบ 11:17 ไม่มีภาพไม่ผ่านจึงไม่เคยเห็น
- **ปัญหา 2: เกณฑ์ย้อนแสงตัดหน้าที่สว่างพอในห้องปกติ** ภาพไม่ผ่าน 13 ภาพ: ส่วนสว่างของหน้า (p90) 161–179, ฉากหลังสว่างกว่าหน้าแค่ 4–31, ตัดเพราะความต่าง p90−p10 = 55–69 (< 70); ภาพที่ผ่านในชุดเดียวกัน 70–110 → เกณฑ์ `MIN_SPREAD` ใน [FaceLightingRules.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceLightingRules.kt) ตัดสินจากหน้าที่แสงเรียบ ไม่ใช่ย้อนแสงจริง
- **ยังไม่ได้แก้โค้ด**
## 2026-11-23 · D3-1 บันทึกค่า "แสงพาดตาดำ" (เฉพาะเวอร์ชันทดสอบ บันทึกอย่างเดียว) — เสร็จ

- **สิ่งที่แก้** [FaceIrisStudy.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceIrisStudy.kt) เพิ่ม `FaceIrisGlareRules` (glare = p90 ตาดำ − ค่าเฉลี่ยตาขาว; จะไม่ผ่านถ้าตาข้างหนึ่ง ≥ 60 และสูงกว่าอีกข้าง ≥ 55); [FaceMeshShadow.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceMeshShadow.kt) ต่อท้าย `mediapipe_eye_study` ด้วย `glareL glareR glareWouldReject decisionUsed=false` (บันทึกตอนถ่ายจริงด้วย ผ่าน tag FacePoseCapture ในเวอร์ชันทดสอบ)
- **ตรวจแล้ว** unit test 543 ข้อผ่าน ([FaceIrisGlareRulesTest](../app/src/test/java/com/example/facehandscanner/camera/FaceIrisGlareRulesTest.kt) ใช้ค่าจริง); คอมไพล์ Release ผ่าน; เล่น 49 ภาพบน Tecno ผลตรงเดิมทุกภาพ เฉลี่ย 1369 ms [replay.json](../build/d3-20261123/replay.json); กฎใหม่จะจับ 2 ภาพ: glasses_n6 (70/−7) และ C liveD1_183739 (73/2) — ตรงป้ายผู้ใช้ ไม่จับภาพอื่น
- **ยังค้าง** ถ่ายภาพแว่นจริงเพิ่ม 20–30 ภาพพร้อมป้าย (D3-2) ก่อนตั้งเกณฑ์จริง; เลนส์ฝ้า (n5) ยังไม่มีตัววัด; n4, n7 ยังไม่ผ่านผิดจากค่าแว่นดำ FaceAttribNet
- **ย้อนกลับ** `rollback/before-iris-glare-D3-1-20261123/` + ลบ FaceIrisGlareRulesTest.kt
## 2026-11-23 · D3 แว่นสะท้อน/ฝ้า: แก้ป้ายภาพ + วัดใหม่ (ยังไม่แก้โค้ด)

- **พบป้ายผิด** แผ่นภาพที่ผู้ใช้ตัดสิน [eyes_sheet.jpg](../build/eye-haze-20261120/saved/eyes_sheet.jpg) เรียง **กลับลำดับ** กับไฟล์ n1–n8 (ขนาดไฟล์ตรงกัน; ภาพ 3 = n6 มีแสงสี่เหลี่ยมบนเลนส์ซ้าย, ภาพ 4 = n5 เลนส์ซ้ายฝ้า, ภาพ 7–8 ไม่ใส่แว่น = n2, n1) ดู [ภาพตาเรียงตามชื่อไฟล์](../build/d3-20261123/eyes_sheet.jpg)
  - ป้ายที่ถูก: ไม่ผ่าน = **glasses_n6, glasses_n5, liveD1_183739 (C)**; ผ่าน (ใส่แว่น) = n8, n7, n4, n3, liveD1_183631, bare_clear_glasses; ไม่ใส่แว่น = n2, n1
  - การวัด D3a (11-20) และบันทึก F3c-2/G1b ใช้ n# = แว่น # → **ข้อสรุป "วัดจากพิกเซลแยกไม่ได้" อาจผิด**
- **แอปตอนนี้ผิด 3 ใน 10 ภาพแว่น** (ป้ายที่ถูก): n5 (ฝ้า) บันทึกได้ ทั้งที่ควรไม่ผ่าน; n4, n7 ไม่ผ่าน ทั้งที่ควรผ่าน (ค่าแว่นดำของ FaceAttribNet 0.58/0.59 ใกล้เกณฑ์)
- **วัดใหม่จากค่าที่แอปบันทึกอยู่แล้ว** (`mediapipe_eye_study` ใน [replayOff.json](../build/blaze-study-20261123/replayOff.json)) ค่า p90 ในตาดำ − ค่าเฉลี่ยวงตาขาวรอบตาดำ:
  - แสงพาดตาดำ: n6 ตาซ้าย 70 (ขวา −8), C ตาซ้าย 73 (ขวา 2) ; ภาพแว่นที่ผ่านทั้งหมด ≤ 22
  - แต่ทั้ง 49 ภาพ: beard_11800909 (บันทึกได้ ถูก) 83/54, beard_20596252 48/43 → ค่าเดียวใช้ไม่ได้; ถ้าใช้ "ตาข้างหนึ่ง ≥ 60 และสูงกว่าอีกข้าง ≥ 55" จับได้ n6, C และไม่จับภาพอื่นใน 49 ภาพ — **ฟิตจาก 2 ภาพ คนเดียว แว่นอันเดียว**
  - ฝ้า (n5) ค่านี้ไม่ขึ้น (−17/−24); ค่าต่างตาดำ–ตาขาวสูงสุดในชุด (37/34 เทียบผ่านสูงสุด 27) แต่มีภาพเดียว
  - ค่าแว่นตาของ FaceAttribNet ใช้แยกว่าใส่แว่นไม่ได้ (n4 0.08, แว่นใส 18:36 0.06)
- **ยังไม่ได้ทำ** ค้นหาโมเดลใหม่รอบนี้ (รอบ 11-20 ไม่พบโมเดลที่ใช้เชิงพาณิชย์ได้)
## 2026-11-23 · ผู้ใช้เลือกแบบ 1: FaceAttribNet ใช้กรอบ ML Kit ต่อจนกว่า D3 จะเสร็จ; ปิดส่วนเทียบค่า G1/G1b

- **สิ่งที่แก้** [FaceBlazeShadow.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceBlazeShadow.kt) เพิ่ม `STUDY_ENABLED = false` (เปลี่ยนเป็น true เพื่อบันทึก `attrib_box_compare` อีกครั้ง); [FaceCaptureProcessor.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt) เช็คสวิตช์ก่อนรัน + คำอธิบาย `modelBox` บอกเหตุผล
- **ตรวจแล้ว** unit test 540 ข้อผ่าน; คอมไพล์ Release ผ่าน; เล่น 49 ภาพบน Tecno ผลตรงเดิมทุกภาพ บันทึกได้ 26 ภาพ ไม่มีบรรทัด `attrib_box_compare` เวลาเฉลี่ย 1344 ms [replayOff.json](../build/blaze-study-20261123/replayOff.json)
- **ยังค้าง** ถอด ML Kit (G3) รอ D3 แว่นฝ้า/สะท้อนมีตัวตรวจของตัวเอง (ป้ายภาพแว่นแก้แล้วในรอบ D3 ด้านบน: glasses_n# กลับลำดับกับแผ่นภาพของผู้ใช้)
- **ย้อนกลับ** `rollback/before-blaze-study-off-20261123/`
## 2026-11-23 · G1b ขยายกรอบ BlazeFace ให้เท่า ML Kit แล้วเทียบค่า FaceAttribNet (เฉพาะเวอร์ชันทดสอบ บันทึกอย่างเดียว) — เสร็จ

- **สิ่งที่แก้** `FaceBoxMapping.photoFromBlaze` ใน [FaceCountRules.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCountRules.kt) (ซ้าย +0.002, บน −0.220, ขวา −0.028, ล่าง +0.018 ของขนาดกรอบ BlazeFace = ค่าเฉลี่ย 40 ภาพจาก G1); [FaceCaptureProcessor.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt) บันทึก `mapped=[...]` เพิ่มใน `attrib_box_compare`
- **ตรวจแล้ว** unit test 540 ข้อผ่าน ([FaceBoxMappingTest](../app/src/test/java/com/example/facehandscanner/camera/FaceBoxMappingTest.kt)); คอมไพล์ Release ผ่าน; เล่น 49 ภาพบน Tecno ผลตรงเดิมทุกภาพ [replayG1b.json](../build/blaze-study-20261123/replayG1b.json); กรอบหลังขยายทับกรอบ ML Kit IoU 0.61–0.96
- **ผล (ค่าขยายมาจากภาพชุดเดียวกัน ยังไม่ใช่หลักฐานกับภาพใหม่)**
  - หน้าปกติ: ค่าใกล้ ML Kit; แว่นดำผิดของกรอบดิบหายไป (glasses_n5 0.76→0.10, hijab_34870036 0.81→0.03); ตาเปิดต่างสูงสุด 0.11; หน้ากากจริง synthetic_mouth 0.98 เท่าเดิม; beard_8265216 หน้ากาก 0.35 (ต่ำกว่าเกณฑ์ใส 0.5)
  - **ค่าแว่นดำเปลี่ยนฝั่งเกณฑ์ 4 ภาพแว่นที่ตอนนี้ไม่ผ่าน**: glasses_n4 0.58→0.06, liveD1_183739 0.67→0.04, glasses_n6 0.78→0.12, glasses_n7 0.59→0.45; beard_33628114 หน้ากาก 0.52→0.05 (ไม่ผ่านด้วยเหตุจมูก/ปากอยู่แล้ว)
  - **แก้ป้าย (รอบ D3 ด้านบน)**: glasses_n# กลับลำดับกับแผ่นภาพที่ผู้ใช้ตัดสิน → ไม่ผ่าน = n6, n5, C (liveD1_183739); ดังนั้นกรอบที่ขยายจะทำให้ n6 และ C ผ่านผิด (n4, n7 ซึ่งผู้ใช้ให้ผ่านจะถูก) สรุปเดิมไม่เปลี่ยน
- **สรุป** การจับแว่นฝ้า/สะท้อนตอนนี้อาศัยค่าแว่นดำจากกรอบ ML Kit ซึ่งไวต่อการตัดภาพ (ทั้งจับถูกและจับผิด) → ยังไม่ควรทำ G2/G3 จนกว่า D3 จะมีตัวตรวจของตัวเอง
- **ย้อนกลับ** `rollback/before-blaze-mapped-G1b-20261123/`
## 2026-11-23 · G1 เทียบค่า FaceAttribNet จากกรอบ BlazeFace (เฉพาะเวอร์ชันทดสอบ บันทึกอย่างเดียว) — เสร็จ

- **สิ่งที่แก้** [FaceBlazeShadow.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceBlazeShadow.kt) ใช้ BlazeFace short range (`face_detector.tflite`) ที่อยู่ใน `face_landmarker.task` เดิม (Apache 2.0) **ไม่ได้ดาวน์โหลดไฟล์ใหม่** อ่านผ่าน central directory เพราะไฟล์มีไบต์นำหน้า 2 ไบต์ (ZipInputStream หาไม่เจอ test จับได้); [FaceAccessoryClassifier.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceAccessoryClassifier.kt) แยก `scoreAttributes` + `studyAttributes`; [FaceCaptureProcessor.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt) บันทึก `attrib_box_compare` เฉพาะ `BuildConfig.DEBUG` ไม่เปลี่ยนผล
- **ตรวจแล้ว** unit test 539 ข้อผ่าน ([FaceBlazeShadowTest](../app/src/test/java/com/example/facehandscanner/camera/FaceBlazeShadowTest.kt) รวมอ่านไฟล์จริงได้ 229,746 ไบต์ "TFL3"); คอมไพล์ Release ผ่าน; เล่น 49 ภาพบน Tecno ผลตรงเดิมทุกภาพ (ต่าง 0) [replay.json](../build/blaze-study-20261123/replay.json); เวลาเฉลี่ยต่อภาพ 1525 → 1701 ms (เฉพาะเวอร์ชันทดสอบ BlazeFace 21–112 ms + FaceAttribNet อีก 2 ครั้ง)
- **ผล 38 ภาพที่ไปถึงขั้นนี้** BlazeFace เห็นหน้า 1 หน้าทุกภาพ; กรอบกว้างพอ ๆ กับ ML Kit (×1.03) แต่ **ขอบบนต่ำกว่า 0.18 เท่าความสูง** (ตัดหน้าผากออก สูง ×0.81)
  - ดี: beard_8265216 หน้ากาก ML Kit 0.02 / BlazeFace 0.00 / กรอบจุดหน้า 0.74
  - ไม่ดี: แว่นดำบนภาพที่บันทึกได้ glasses_n5 0.06→**0.76**, hijab_34870036 0.02→**0.81** (เกณฑ์ 0.65 → จะไม่ผ่านผิด 2 ภาพ), hijab_9218732 0.00→0.58
  - กรอบจุดหน้า (meshRaw) แย่กว่า: หน้ากากผิดที่ beard_8265216, แว่นดำ cap_31407392 0.42
- **สรุป** ใช้กรอบ BlazeFace ตรง ๆ แทน ML Kit ยังไม่ได้ ต้องขยายขอบบนให้ได้ขนาดแบบ ML Kit ก่อน (ทำนองเดียวกับ FaceBoxMapping) แล้วเทียบอีกรอบ (G1b)
- **ย้อนกลับ** `rollback/before-blaze-study-G1-20261123/` + ลบ FaceBlazeShadow.kt และ FaceBlazeShadowTest.kt
## 2026-11-23 · ศึกษา: กรอบหน้าสำหรับโมเดลที่ตัดภาพ (ก่อนถอด ML Kit) — ยังไม่แก้โค้ด

- **โมเดลที่ยังใช้กรอบ ML Kit** [FaceAccessoryClassifier.kt:123](../app/src/main/java/com/example/facehandscanner/camera/FaceAccessoryClassifier.kt) `check(source, face)`: FaceAttribNet (หน้ากาก/แว่นดำ/แว่นใส/ตาเปิด) ตัดภาพตามกรอบ, ตัวหาหัว (`headCrop`), และโซนมือใน [FaceCaptureProcessor.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt)
- **วิธีตัดภาพต้นทางของ FaceAttribNet (อ่านโค้ดต้นทางเอง)** github.com/yakhyo/face-attribute `onnx_inference.py` + `models/onnx_model.py`: กรอบจากตัวหาหน้า SCRFD (ไลบรารี UniFace) ไม่ขยาย (margin ค่าเริ่มต้น 0) ไม่ทำเป็นสี่เหลี่ยมจัตุรัส ไม่จัดแนวตามจุดบนหน้า แล้วย่อ/ขยายรักษาสัดส่วนเป็น 128×128 เติมขอบดำ; Qualcomm (ผู้ฝึก) ไม่ระบุว่าตอนฝึกตัดภาพแบบไหน ("proprietary dataset")
- **ผล** การตัดภาพที่ FaceAttribNet คาดหวังคือ "กรอบจากตัวหาหน้า" ไม่ใช่กรอบจากจุดบนหน้า (MediaPipe landmark box ตัดเคราออก → ค่าหน้ากาก 0.76 ใน beard_8265216)
## 2026-11-23 · เวอร์ชันทดสอบเก็บภาพที่ไม่ผ่าน (ผู้ใช้อนุมัติ) + ถ่ายซ้ำจุดย้อนแสง

- **สิ่งที่แก้** [FaceDebugRejectedPhotos.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceDebugRejectedPhotos.kt) เก็บ JPEG + เหตุผลของภาพที่ไม่ผ่านใน `files/face_rejected` (30 ภาพล่าสุด) **เฉพาะ BuildConfig.DEBUG**; [CameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/CameraPreview.kt) เรียกตอนภาพไม่ผ่าน; [data_extraction_rules.xml](../app/src/main/res/xml/data_extraction_rules.xml)/[backup_rules.xml](../app/src/main/res/xml/backup_rules.xml) ห้ามสำรอง/ย้าย `face_rejected/`
- **ตรวจแล้ว** unit test 535 ข้อผ่าน; คอมไพล์ Release ผ่าน; เล่น 49 ภาพบน Tecno ผลตรงเดิม ไม่มี error [replay.json](../build/rejected-keep-20261123/replay.json)
- **ถ่ายซ้ำจุดหน้าต่างด้านหลัง 11:17–** [log](../build/rejected-keep-20261123/live-logcat.txt) บันทึกได้ทั้ง 8 ภาพ ไม่มี crash ไม่มีภาพไม่ผ่าน (จึงยังไม่มีภาพใน face_rejected); ส่วนต่าง p90−p10 ของหน้า 72–113 (หลายภาพ 72–79 ใกล้เกณฑ์ 70) พื้นหลังสว่างกว่าหน้าเกือบทุกภาพ → เกณฑ์ย้อนแสงตัดสินใกล้ขอบในจุดนี้ ยังไม่ได้เห็นภาพที่ไม่ผ่านจริง
- **ย้อนกลับ** `rollback/before-debug-rejected-photos-20261123/` + ลบ FaceDebugRejectedPhotos.kt และบรรทัด face_rejected ใน xml
## 2026-11-23 · นับคนในภาพถ่าย: ใช้ตัวกรองขนาดเดียวกับพรีวิว — เสร็จ (F3c-3 ใช้งานได้)

- **สิ่งที่แก้** [FaceCountRules.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCountRules.kt) `select(..., frameWidth, frameHeight)` ตัดกรอบ ML Kit ที่แคบกว่า 10% ของด้านสั้นหรืออยู่ในภาพไม่ถึงครึ่ง ก่อนนับคนที่สอง; [FaceCaptureProcessor.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt) ส่งขนาดภาพ
- **ตรวจแล้ว** unit test 535 ข้อผ่าน (เพิ่มกรอบจริง 10:31:47); คอมไพล์ Release ผ่าน; เล่น 49 ภาพบน Tecno ผลตรงเดิม ไม่มี error [replay2.json](../build/preview-mesh-boxes-20261123/replay2.json)
- **ถ่ายจริง 10:52** (รูปบนผนังด้านหลัง) [log](../build/preview-mesh-boxes-20261123/live2-logcat.txt) ไม่มี crash: ทุกภาพนับได้ 1 คน (รูปบนผนัง 30–36 จุดไม่นับแล้ว), พรีวิวไม่มี "อยู่หน้ากล้องคนเดียว" เลย; บันทึก 2 ภาพ
- **พบเพิ่ม (ยังไม่แก้)** 2 ภาพไม่ผ่าน "แสงด้านหลังแรงกว่าใบหน้า": ภาพถ่าย p10/p90 88–90/153–155 (ส่วนต่าง 65 < 70) พื้นหลัง 141–156 > หน้า 125 ขณะที่พรีวิวให้ผ่าน (กรอบพรีวิวกว้างกว่า รวมผม p10 47 ส่วนต่าง 110) — เคยเกิดแบบเดียวกัน 2 ครั้งตอน 09:46 ก่อนเปลี่ยนกรอบภาพถ่าย จึงไม่ได้เกิดจาก F3c-2 อย่างเดียว; รอผู้ใช้บอกว่าหน้าดูมืด/ย้อนแสงจริงไหม
- **ย้อนกลับ** `rollback/before-photo-count-filter-20261123/`
## 2026-11-23 · ขั้น F3c-3: พรีวิวใช้กรอบ + จำนวนหน้า MediaPipe + ตัวติดตามหน้าใหม่ — พบปัญหาตอนถ่าย (ยังไม่แก้)

- **สิ่งที่แก้** [FaceAnalyzer.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceAnalyzer.kt) MediaPipe ทุกเฟรม: จำนวนหน้า/กรอบ (แปลงเป็นขนาด ML Kit FAST + ตัวกรอง F2)/แสง/ความชัด/มือ/มุม; ML Kit เป็นสำรอง; [FaceCountRules.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCountRules.kt) `FacePreviewTracker` (IoU < 0.3 หรือหายเกิน 0.7 วินาที = คนใหม่), `FacePreviewEvidence`; เอา log เทียบกรอบของ F3c-1 ออกจากพรีวิว (สคริปต์แก้หลายไฟล์ถูกระบบสิทธิ์ปฏิเสธ จึงแก้ทีละจุด)
- **ตรวจแล้ว** unit test 534 ข้อผ่าน ([FacePreviewTrackerTest](../app/src/test/java/com/example/facehandscanner/camera/FacePreviewTrackerTest.kt)); คอมไพล์ Release ผ่าน; เล่น 49 ภาพบน Tecno ผลตรงเดิม ไม่มี error [replay.json](../build/preview-mesh-boxes-20261123/replay.json)
- **ถ่ายจริง 10:30–10:32** [log](../build/preview-mesh-boxes-20261123/live-logcat.txt) ไม่มี crash, MediaPipe ~5.7 ครั้ง/วินาที: หน้าตรง/ก้ม/อื่น ๆ บันทึก 3 ภาพ; **รูปบนผนังด้านหลัง: พรีวิวผ่าน แต่ภาพถ่ายขึ้น "ถ่ายทีละคน" 2 ครั้ง** — ขั้นตรวจภาพถ่าย (E1) ยังนับกรอบ ML Kit ที่แยกออกไปเป็นคนที่สอง: กรอบ 32×42 และ 41×55 จุดบนภาพ 1200 กว้าง (รูปบนผนัง) ซึ่งตัวกรองขนาด F2 ใช้กับพรีวิวเท่านั้น
- **ย้อนกลับ** `rollback/before-preview-mesh-boxes-F3c3-20261123/` + ลบ FacePreviewTrackerTest.kt
## 2026-11-23 · ขั้น F3c-2 (แก้): แยกกรอบ — เกณฑ์ตำแหน่งใช้ MediaPipe, โมเดลที่ตัดภาพใช้ ML Kit — เสร็จ

- **สิ่งที่แก้ (ผู้ใช้เลือกแบบ 1)** [FaceCaptureProcessor.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt) `b` (กรอบ MediaPipe แปลง) ใช้กับ อยู่ในกรอบ/ขนาด/กลาง/จุดตา/แสง/ความชัด/ตัดภาพบันทึก; `modelBox` (ML Kit) ใช้กับ FaceAttribNet + ตัวหาหัว (`classifier.check`) และโซนมือ — วิธีตัดภาพจากจุด MediaPipe ให้โมเดลเหล่านี้ต้องศึกษาก่อนขั้น G
- **ตรวจแล้ว**
  - unit test 532 ข้อผ่าน; คอมไพล์ Release ผ่าน
  - เล่น 49 ภาพบน Tecno ไม่มี error [replay2.json](../build/photo-box-20261123/replay2.json): ตรงกับก่อน F3c-2 47/49 (beard_8265216 กลับมาบันทึกได้, แว่น 4/C กลับมาไม่ผ่าน); ต่าง 2 ยังไม่ผ่านเหมือนเดิม: beard_2380795 → "พื้นที่รอบศีรษะไม่พอ" (ถูก), hijab_wm_aswan → "กรุณานำมือออก" (ภาพเต็มตัว มือบนตักอยู่ในกรอบกลาง; กรอบ ML Kit 159 < 160 แต่ MediaPipe 223 จึงผ่านเกณฑ์ขนาด); ภาพที่บันทึก 720–1920 ทุกภาพ
  - ถ่ายจริง 10:09–10:11 [log](../build/photo-box-20261123/live-logcat.txt) ไม่มี crash ทุกภาพ `box_source=mediapipe_mapped`: หน้าตรง บันทึก 789×1188; แว่นใส บันทึก 720×1060; มือแตะแก้ม "กรุณานำมือออก" (ถูก); หน้าตรง บันทึก 747×1105
## 2026-11-23 · ขั้น F3c-2: ภาพถ่ายใช้กรอบ MediaPipe (แปลงขนาด) — พบผลถดถอย (ยังไม่แก้)

- **สิ่งที่แก้** [FaceCaptureProcessor.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt) กรอบหน้า `b` = กรอบ MediaPipe แปลงเป็นขนาด ML Kit ACCURATE เมื่อ MediaPipe เห็นหน้าเดียว (log `box_source`)
- **ตรวจแล้ว** unit test 532 ข้อผ่าน; คอมไพล์ Release ผ่าน; เล่น 49 ภาพบน Tecno ไม่มี error [replay.json](../build/photo-box-20261123/replay.json); ใช้กรอบ MediaPipe 45 ภาพ; ขนาดภาพที่บันทึกอยู่ใน 720–1920 ทุกภาพ (เช่น 720×740 ถึง 1040×1619)
- **ผลต่างจากเดิม 7/49**
  - **ถดถอย:** beard_pexels_8265216 บันทึกได้ → "กรุณาถอดหน้ากาก" — กรอบ MediaPipe แปลงแล้วสั้นกว่ากรอบ ML Kit ด้านล่าง 64 จุด (ตัดเคราออก) FaceAttribNet ค่าหน้ากาก 0.02 → 0.76
  - hijab_wm_aswan "รายละเอียดใบหน้าไม่พอ" → "กรุณานำมือออก" (ยังไม่ผ่าน แต่เหตุผลไม่ตรง: มือวางบนตัก ภาพมีหน้าคนบนโปสเตอร์ด้านหลัง)
  - beard_2380795 "จัดใบหน้าให้เห็นครบ" → "พื้นที่รอบศีรษะไม่พอ" (ยังไม่ผ่าน เหตุผลถูก)
  - แว่น n4, n6, n7, C จาก "ยังประเมินบริเวณเลนส์ไม่แน่ชัด" → บันทึกได้: ค่า sunglasses ของ FaceAttribNet เปลี่ยนตามกรอบมาก (n6 0.78 → 0.23, n4 0.58 → 0.39); n6, n7 ถูก (ผู้ใช้: ผ่าน) แต่ n4, C ผู้ใช้ให้ไม่ผ่าน (ปัญหาเดียวกับ D3 ที่พักไว้)
- **สาเหตุ** โมเดลที่รับภาพตัดตามกรอบหน้า (FaceAttribNet หน้ากาก/แว่นดำ, ตรวจมือ) ไวต่อตำแหน่งกรอบมาก ค่ากลางที่ใช้แปลงกรอบใช้ได้กับเกณฑ์ตำแหน่ง แต่ไม่พอสำหรับโมเดลเหล่านี้ (หน้ามีเคราเป็นกรณีที่ห่างจากค่ากลางมาก)
- **ย้อนกลับ** `rollback/before-photo-box-F3c2-20261123/`
## 2026-11-23 · ขั้น F3c-1: เทียบกรอบหน้า MediaPipe (แปลงขนาด) กับ ML Kit (บันทึกค่าอย่างเดียว)

- **ที่มา** กรอบ ML Kit เทียบกรอบ MediaPipe (ค่ากลาง): พรีวิว (FAST, 710 เฟรม) ซ้าย −0.24W บน −0.14H ขวา +0.26W ล่าง +0.07H (กว้างกว่าหน้า ~1.5 เท่า); ภาพถ่าย (ACCURATE, 103 ภาพ) ซ้าย −0.02W บน −0.11H ขวา +0.03W ล่าง +0.04H
- **สิ่งที่แก้ (log อย่างเดียว)** [FaceCountRules.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCountRules.kt) `FaceBoxMapping` (พรีวิว/ภาพถ่าย) + `FacePreviewBoxCompare`; [FaceMeshPreviewShadow.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceMeshPreviewShadow.kt) ส่งกรอบหน้าเดียว; [FaceAnalyzer.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceAnalyzer.kt) `meshFaceBox`; [FaceCoordinateMapper.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCoordinateMapper.kt) `mapRectsToPreview`; [CameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/CameraPreview.kt) log `preview_box_compare` ทุก 2 วินาที; [FaceCaptureProcessor.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt) log `photo_box_compare`
- **ตรวจแล้ว** unit test 532 ข้อผ่าน ([FaceBoxMappingTest](../app/src/test/java/com/example/facehandscanner/camera/FaceBoxMappingTest.kt)); คอมไพล์ Release ผ่าน; เล่น 49 ภาพบน Tecno ผลตรงเดิมทุกภาพ ไม่มี error [replay.json](../build/box-compare-20261123/replay.json)
- **ผลเทียบ**
  - ภาพทดสอบ: เกณฑ์อยู่ในกรอบ/ขนาด/กลาง ตรงกัน 43/45; ต่าง 2: beard_2380795 (ML Kit บน −2 หลุดขอบ, MediaPipe 28 ไม่หลุด), hijab_wm_aswan (ML Kit กว้าง 159 < 160, MediaPipe 223)
  - พรีวิวถ่ายจริง 09:44–09:47 [log](../build/box-compare-20261123/live-logcat.txt) 534 เฟรม ผลวางตำแหน่งตรงกัน 497 (93.1%); ต่าง 37 ส่วนใหญ่อยู่ที่ขอบเกณฑ์ (เช่น ML Kit "ไม่อยู่กลาง" แต่ MediaPipe "พร้อม" 10 ครั้ง, "ขยับขึ้น" กับ "ใกล้เกิน" 7)
  - ภาพถ่ายจริง 6 ภาพ เกณฑ์ตรงกันทุกภาพ (บันทึก 4, ไม่ผ่านเรื่องย้อนแสง 2 — ไม่เกี่ยวกับกรอบ); ไม่มี crash
- **ย้อนกลับ** `rollback/before-box-compare-F3c1-20261123/` + ลบ FaceBoxMappingTest.kt
## 2026-11-23 · ขั้น F3b (แก้): MediaPipe ตรวจเฟรมเดียวกับ ML Kit — ถ่ายได้ครบ

- **สิ่งที่แก้ (ผู้ใช้เลือกแบบ 1)** [FaceMeshPreviewShadow.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceMeshPreviewShadow.kt) `detect()` รันบนเธรดวิเคราะห์ภาพ กับเฟรมเดียวกับที่ ML Kit ตัดสิน (ไม่ใช้เธรดแยก/ผลล่าสุดแล้ว); [FaceAnalyzer.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceAnalyzer.kt) เรียกเฉพาะเฟรมที่ ML Kit เห็นหน้าเดียว
- **ตรวจแล้ว**
  - unit test 530 ข้อผ่าน; คอมไพล์ Release ผ่าน
  - เล่น 49 ภาพบน Tecno ผลตรงเดิม ไม่มี error [replay2.json](../build/preview-pose-20261123/replay2.json) (ติดตั้ง APK ทดสอบค้าง ใช้ APK ทดสอบตัวเดิมซึ่งโค้ดเทสต์ไม่เปลี่ยน; แอปอัปเดต 09:27)
  - ถ่ายจริง 09:31–09:33 [log](../build/preview-pose-20261123/live2-logcat.txt) ไม่มี crash, **บันทึกได้ทั้ง 7 ภาพ**: หน้าตรง, เงย 8.7°, **ก้ม −12.8°** (ก่อนหน้านี้ก้มแล้วถ่ายไม่ได้เพราะพรีวิว ML Kit FAST ให้ pitch ต่าง ~7°), หันซ้าย/ขวา 15.3°/−21.8°, เอียง −19.6°/20.5°
  - พรีวิวใช้มุมจาก MediaPipe 35/37 ตัวอย่าง (อีก 2: MediaPipe เห็น 0 หรือ 2 หน้า); feature_UNKNOWN เหลือ 1 ครั้ง (รอบก่อน 32)
  - ความเร็ว: MediaPipe 64 ms/ครั้ง, ~5.7 ครั้ง/วินาที; เวลาวิเคราะห์ต่อเฟรม ~210–235 ms (ก่อนหน้า ~150–160)
- **ผู้ใช้ยืนยัน** "ไม่กระพริบแล้ว"
- **ยังไม่ได้ทดสอบ** มือถือราคาถูก
- **อื่น ๆ** ระหว่างแก้ ผมเผลอเขียนทับไฟล์ใน `rollback/before-preview-pose-F3b-20261123/` แล้วสร้างคืนจาก `rollback/before-preview-mediapipe-F3a-20261123/` + การแก้ F3a ทุกบรรทัด; สำรองก่อนแก้รอบนี้อยู่ที่ `rollback/before-preview-pose-F3b-sync-20261123/`
## 2026-11-23 · ขั้น F3b: มุมหน้าในพรีวิวจาก MediaPipe — ถ่ายจริงไม่ได้ (ยังไม่แก้)

- **สิ่งที่แก้** [FaceMeshPreviewShadow.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceMeshPreviewShadow.kt) `FacePreviewPoseRules`: ใช้มุม MediaPipe ล่าสุดถ้าใหม่ไม่เกิน 250 ms, ไม่งั้นรอ (ไม่มีหลักฐาน → "กำลังตรวจข้อมูลใบหน้า"), MediaPipe ใช้ไม่ได้ → ML Kit; เปิดในแอปตัวจริงด้วย
- **ตรวจแล้ว** unit test 530 ข้อผ่าน; คอมไพล์ Release ผ่าน; เล่น 49 ภาพบน Tecno ผลตรงเดิม ไม่มี error [replay.json](../build/preview-pose-20261123/replay.json) (ติดตั้ง APK ทดสอบค้างครั้งแรก ติดตั้งใหม่แล้วผ่าน)
- **ถ่ายจริง 09:13–09:18 ผู้ใช้: "ถ่ายไม่ได้ มันกระพริบ แล้วกลับไป 2 วิใหม่"** [log](../build/preview-pose-20261123/live-logcat.txt) ไม่มี crash: สถานะพรีวิวสลับ ready ↔ feature_UNKNOWN (45 ↔ 32 ครั้ง) การนับถือนิ่ง 2 วินาทีจึงเริ่มใหม่ทุกครั้ง; MediaPipe รันได้ ~9 ครั้ง/วินาที แต่ข้ามเฟรมเพราะยังไม่เสร็จประมาณครึ่งหนึ่ง (ML Kit ~17 เฟรม/วินาที); ตัวอย่างต่อวินาที: ใช้ mediapipe 13, stale 3, pending 1
- **สาเหตุ (ส่วนใหญ่ยืนยันจาก log, ยังอธิบายไม่ครบทุกเฟรม)** MediaPipe ทำงานแยกเธรด ผลมาไม่ตรงจังหวะกับเฟรม ML Kit บางเฟรมไม่มีผลใหม่ → ไม่มีมุมหน้า → การนับถือนิ่งรีเซ็ต
- **ย้อนกลับ** `rollback/before-preview-pose-F3b-20261123/`
## 2026-11-23 · ขั้น F3a: MediaPipe ในพรีวิว (เวอร์ชันทดสอบเท่านั้น บันทึกค่าอย่างเดียว)

- **สิ่งที่แก้** [FaceMeshPreviewShadow.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceMeshPreviewShadow.kt) Face Landmarker โหมด VIDEO บนเธรดแยก ข้ามเฟรมเมื่อยังไม่เสร็จ (กล้องไม่รอ); [FaceAnalyzer.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceAnalyzer.kt)/[CameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/CameraPreview.kt) ส่งเฟรมเฉพาะ BuildConfig.DEBUG; log `preview_mesh`, `preview_mesh_summary`
- **ตรวจแล้ว** unit test 526 ข้อผ่าน; คอมไพล์ Release ผ่าน; เล่น 49 ภาพบน Tecno ผลตรงเดิมทุกภาพ ไม่มี error [replay.json](../build/preview-mediapipe-20261123/replay.json)
- **วัดจริงบน Tecno 08:49–08:52** (พรีวิว ~1 นาที + ถ่าย 3 ภาพ บันทึกทั้งหมด ไม่มี crash) [log](../build/preview-mediapipe-20261123/live-logcat.txt), ภาพวิเคราะห์ 480×640:
  - MediaPipe: 436 ครั้ง ไม่มี error, ค่ากลาง 66 ms (p90 85, สูงสุด 378) → ~8 ครั้ง/วินาที (สูงสุด 14); แปลงภาพ ~8 ms
  - ML Kit FAST: ~9 ms ต่อเฟรม (ค่ากลาง), ~11 เฟรม/วินาที → MediaPipe ช้ากว่า ~7 เท่า
  - จำนวนหน้าตรงกัน 418/436; ML Kit เจอ MediaPipe ไม่เจอ 14 (หน้าเลื่อน/ออกขอบ ต้องดูต่อ), กลับกัน 2, 1↔2 อย่างละ 1
  - กรอบ: ขอบบนของ ML Kit FAST สูงกว่า MediaPipe 0.15 เท่าความสูงหน้า (p10–p90 0.12–0.20)
  - มุม: yaw ต่าง −0.9° (−4.5…+2.9), roll −0.7°, **pitch ต่าง +6.7° (+2.9…+12.6)** — ML Kit FAST ในพรีวิวให้ pitch ต่างจาก MediaPipe มาก (ขั้น B ภาพถ่าย ACCURATE ต่าง ≤2.5°)
- **ผู้ใช้** พรีวิว "ลื่นเหมือนเดิม" ขณะ MediaPipe ทำงานคู่
- **ยังไม่ได้ทดสอบ** มือถือราคาถูก (MediaPipe อาจช้ากว่านี้ 2–3 เท่า — ยังไม่ได้วัด)
- **ย้อนกลับ** `rollback/before-preview-mediapipe-F3a-20261123/` + ลบ FaceMeshPreviewShadow.kt
## 2026-11-23 · ขั้น F2: พรีวิวไม่นับกรอบปลอม — เสร็จ

- **สิ่งที่แก้** [FaceCountRules.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCountRules.kt) `FacePreviewFaceFilter`: ตัดกรอบ ML Kit FAST ที่อยู่ในภาพไม่ถึงครึ่ง, แคบกว่า 10% ของด้านสั้น (ค่า setMinFaceSize ที่ ML Kit ไม่บังคับ), หรือซ้อนหน้าหลัก ≥ 0.3; [FaceAnalyzer.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceAnalyzer.kt) กรองก่อนนับ/วัดแสง/มุม, log `preview_face_filter`
- **ตรวจแล้ว**
  - unit test 526 ข้อผ่าน ([FacePreviewFaceFilterTest](../app/src/test/java/com/example/facehandscanner/camera/FacePreviewFaceFilterTest.kt) กรอบจริงจาก log Tecno); คอมไพล์ Release ผ่าน
  - เล่น 49 ภาพบน Tecno ผลตรงเดิมทุกภาพ ไม่มี error [replay.json](../build/preview-filter-20261123/replay.json)
  - ถ่ายจริง 11-23 08:37–08:38 (รูปบนผนังอยู่ด้านหลัง) [log](../build/preview-filter-20261123/live-logcat.txt) ไม่มี crash: ตัดกรอบปลอม 187 เฟรม (กรอบ 13–17 จุด จากรูปบนผนัง และกรอบนอกภาพ x=710–728); "อยู่หน้ากล้องคนเดียว" เหลือ 1 เฟรม จากกรอบใหญ่ 162×161 เหนือหัว (258,−18..420,143) ไม่ซ้อนหน้า — ผู้ใช้ยืนยันว่าเป็นรูปภาพใหญ่บนผนัง (มีหน้าคน) นับเป็นคนที่สองถูกต้องตามหลักพื้นหลังไม่มีหน้าอื่น; บันทึก 1 ภาพ, 1 ภาพ "ภาพยังไม่ชัด" (ท่ากะพริบตา)
- **ยังไม่ได้ทดสอบ** คนที่สองตัวจริง (ใกล้และไกล)
- **อื่น ๆ** ผู้ใช้ตั้ง Logger buffer 8M ในตัวเลือกนักพัฒนา แต่ `logcat -g` ยังเป็น 64 KiB (อาจต้องรีสตาร์ท — ยังไม่ได้ยืนยัน)
- **ย้อนกลับ** `rollback/before-preview-face-filter-20261123/`
## 2026-11-23 · ขั้น F1: พรีวิวหน้า 3:4 + วงรีใหม่ — เสร็จ (ผู้ใช้: ไม่เมื่อยแขนแล้ว)

- **สิ่งที่แก้** [FaceScanViewport.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceScanViewport.kt) แนวตั้ง 9:16 → 3:4 (เห็นภาพกล้องเต็ม); [FaceGuideGeometry.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceGuideGeometry.kt) วงรีกว้าง 0.67 ของจอ สูงไม่เกิน 0.72 ของจอ (0.80 ทำให้หัวล้นตอนจอแนวนอน — unit test จับได้) ลบ `LAYOUT_MAX_WIDTH_RATIO`; [FacePlacementRules.kt](../app/src/main/java/com/example/facehandscanner/camera/FacePlacementRules.kt) หัวใหญ่กว่าจอ → "ขยับออก" ไม่งั้น "จัดให้อยู่กลาง"
- **ตรวจแล้ว**
  - unit test 520 ข้อผ่าน (เพิ่ม: หน้า 410 จุดบนจอ 720×960 ผ่าน; ทุกเฟรมที่ผ่านหัวอยู่ในจอ รวม 720×960); คอมไพล์ Release ผ่าน
  - เล่น 49 ภาพบน Tecno ผลตรงเดิมทุกภาพ ไม่มี error [replay2.json](../build/preview-34-20261123/replay2.json) (รอบแรกค้างที่ 39 ภาพเพราะมีการเปิด Messenger ระหว่างเล่น)
  - ถ่ายจริง 11-23 08:18–08:23 [log](../build/preview-34-20261123/live-logcat.txt) พรีวิว 720×960 วงรี 118.8,154.4,601.2,805.6 ไม่มี crash: เฟรมผ่าน 0.76–0.87 (ค่ากลาง 0.83 ตรงกลางช่วง ตามที่คำนวณ ~0.85); บันทึก 2 ภาพ ภาพตัด 801×1206 และ 720×1044 จากภาพ 1200×1600 (หน้าใหญ่ขึ้น รายละเอียดมากขึ้น อยู่ในช่วง 720–1920)
- **ผู้ใช้ยืนยัน** "ไม่เมื่อยแล้ว" ถือระยะสบายถ่ายได้; **ยังไม่ได้ดู** ภาพหน้าจอจริง (ข้อความกับวงรีทับกันไหม), คนอื่น/เครื่องอื่น
- **ย้อนกลับ** `rollback/before-preview-34-20261123/`
## 2026-11-23 · ระยะถ่ายหน้า แบบ 2 (พรีวิว 3:4) — ศึกษา (ยังไม่แก้โค้ด)

- **โค้ด** หน้าถ่ายหน้าใช้กล่อง 9:16 ([FaceScanViewport.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceScanViewport.kt)) + FILL_CENTER จึงตัดด้านข้างภาพกล้อง 3:4; ภาพถ่ายถูกตัดตามพรีวิวผ่าน `previewView.viewPort` และตำแหน่งหน้าแปลงด้วย CameraX `CoordinateTransform` จึงตามขนาดกล่องเองอัตโนมัติ; หน้าถ่ายฝ่ามือใช้สัดส่วนกล้องอยู่แล้ว (ไม่กระทบ)
- **ค่าจริง (ทุก log ถ่ายจริง, เฟรมพรีวิว)** ที่ระยะสบาย (หน้า 1.1–1.3 เท่าวงรี): หัวพร้อมขอบกว้าง 0.98–1.15 เท่าจอ 9:16 (ล้น) แต่สูงแค่ 0.61–0.72 ของจอ; ถ้าแสดงภาพกล้องเต็ม 3:4 หัวจะกว้าง 0.73–0.86 → ด้านที่จำกัดคือแนวกว้าง
- **ข้อควรระวัง** ถ้าเปลี่ยนเป็น 3:4 อย่างเดียว สูตรวงรีเดิมถูกจำกัดด้วยความสูง วงรีจะเหลือ 369 จุด (เท่าเดิมเมื่อเทียบเป็นพิกเซลกล้อง) ไม่ได้ระยะเพิ่ม ต้องปรับขนาดวงรีด้วย [ภาพเทียบ](../build/face-distance-20261123/layout_compare.png)
## 2026-11-23 · ระยะถ่ายหน้า แบบ 1: ขยายเกณฑ์ "ใกล้เกิน" 0.86 → 0.95 (ยังต้องยืดแขน)

- **ที่มา** ผู้ใช้ต้องยืดแขนสุดทุกครั้ง; log ถ่ายจริงทุกรอบ 471 เฟรมพรีวิว: "ไกลเกิน" 0, "ใกล้เกิน" 126 (0.86–1.40), ผ่าน 345 (0.81–0.87 ชิดเกณฑ์บน)
- **สิ่งที่แก้** [FaceGuideGeometry.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceGuideGeometry.kt) `MAX_WIDTH_RATIO` 0.95, วงรีบนจอยังคำนวณจาก `LAYOUT_MAX_WIDTH_RATIO` 0.86 (ถ้าใช้ค่าใหม่ วงรีหดและหน้าใหญ่ขึ้นได้แค่ ~3.5%); [FacePlacementRules.kt](../app/src/main/java/com/example/facehandscanner/camera/FacePlacementRules.kt) เพิ่ม: กรอบหัว (ขอบเท่ากับที่ตัดภาพ) ต้องอยู่ในจอทั้งหมด ไม่งั้น "ขยับออก"/"จัดให้อยู่กลาง"; [CameraPreview.kt](../app/src/main/java/com/example/facehandscanner/camera/CameraPreview.kt) ส่งขนาดจอ
- **ตรวจแล้ว**
  - unit test 520 ข้อผ่าน (เพิ่ม: ทุกเฟรมที่ผ่านบนจอ 5 ขนาด หัวอยู่ในจอ; เฟรมจริง Tecno 0.92 ตรงกลางผ่าน เลื่อนข้างไม่ผ่าน; แก้ 4 เทสต์ที่ผูกกับ 0.86); คอมไพล์ Release ผ่าน
  - เล่น 49 ภาพบน Tecno ผลตรงเดิมทุกภาพ ไม่มี error [replay.json](../build/face-distance-20261123/replay.json)
  - ถ่ายจริง 11-23 07:42– [log](../build/face-distance-20261123/live-logcat.txt) ผู้ใช้: ผลตรงทุกท่า (ระยะสบาย, ชิดขอบ, ใกล้มาก, แว่น) บันทึก 4 ภาพ ภาพตัด 720×920–985 จากภาพ 1200×1600 ไม่มี crash; เฟรมผ่าน 0.86–0.94 (ค่ากลาง 0.90), ใกล้เกิน 0.95–1.41
- **ผล** ดีขึ้นเล็กน้อยแต่ผู้ใช้ "ยังต้องยืดแขนเยอะ เมื่อยแขน" ข้อจำกัดคือพรีวิว 9:16 ตัดด้านข้างของภาพกล้อง 3:4 ทิ้ง (บนภาพถ่าย หัวพร้อมขอบกว้างแค่ ~55% ของภาพ 1200)
- **ย้อนกลับ** `rollback/before-face-distance-20261123/`
## 2026-11-22/23 · ข้อ 3 ขั้น E1: นับหน้าด้วย MediaPipe (ภาพถ่าย) — รอทดสอบ 2 คน

- **สิ่งที่แก้** [FaceCountRules.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCountRules.kt) MediaPipe นับหน้า (2 หน้า → "ถ่ายทีละคน"); 1 หน้า → ใช้กรอบ ML Kit ที่มีจุดกลางหน้า MediaPipe อยู่ข้างในและ IoU สูงสุด; กรอบ ML Kit ที่ซ้อนกรอบที่เลือก ≥ 0.3 = กรอบซ้ำ ไม่นับ; กรอบ ML Kit ที่แยกออกไป = ยังนับเป็นคนที่สอง (กันคนไกลที่ MediaPipe อาจไม่เห็น); MediaPipe ล้มเหลว/ไม่เห็นหน้า → กฎ ML Kit เดิม; [FaceMeshShadow.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceMeshShadow.kt) ส่งกรอบทุกหน้า; log `face_count`
- **ตรวจแล้ว**
  - unit test 518 ข้อผ่าน ([FaceCountRulesTest](../app/src/test/java/com/example/facehandscanner/camera/FaceCountRulesTest.kt)); คอมไพล์ Release ผ่าน
  - เล่นบน Tecno 49 ภาพ [replayE1b.json](../build/mediapipe-face-20261122/replayE1b.json) ไม่มี error: 48 ภาพผลเหมือนเดิม; beard_11092039 "ถ่ายทีละคน" (ผิด ML Kit เห็น 3 หน้า) → "พื้นที่รอบศีรษะไม่พอ" (ถูก หัวล้นขอบบน) — รอบแรกเลือกกรอบเล็กข้างในผิด [replayE1.json](../build/mediapipe-face-20261122/replayE1.json) จึงเปลี่ยนเป็นเลือกด้วย IoU
  - ถ่ายจริงบน Tecno 11-23 07:29–07:30 [log](../build/mediapipe-face-20261122/liveE1-logcat.txt) ไม่มี crash ทุกภาพ `face_count source=mediapipe reason=one`: หน้าตรงบันทึก; หลับตา 3 ครั้ง ไม่ผ่านทุกครั้ง (2 ครั้งแรก "ภาพยังไม่ชัด" เพราะเกณฑ์ความชัดตรวจก่อนตา, ครั้งที่ 3 "ยังยืนยันการเปิดตา...") ไม่มี "ถ่ายทีละคน"
- **พบในพรีวิว (ยังใช้ ML Kit FAST, ขั้น F)** "กรุณาอยู่หน้ากล้องเพียงคนเดียว" 3 ครั้งจากกรอบปลอม: กรอบเล็ก 18×18 จุด (รูปบนผนังด้านหลัง), กรอบนอกภาพ (1235,−15 บนภาพ 480×640), กรอบซ้อนบนหน้าตัวเองตอนหลับตา — [FacePlacementRules.kt:20](../app/src/main/java/com/example/facehandscanner/camera/FacePlacementRules.kt) นับทุกกรอบ
- **ยังไม่ได้ทดสอบ** 2 คนข้างกัน, คนที่สองอยู่ไกลด้านหลัง (ผู้ใช้ยังไม่มีคนช่วย)
- **ย้อนกลับ** `rollback/before-mediapipe-face-E1-20261122/` + ลบ FaceCountRules.kt
## 2026-11-20 · ข้อ 3 ขั้น D3: แว่นสะท้อน — ศึกษาใหม่ (ยังไม่แก้โค้ด)

- **หาสิ่งที่มีอยู่แล้ว (แหล่งต้นทาง)**
  - DFIC (arXiv 2602.10985, github.com/visteam-isr-uc/DFIC) มีป้าย "Flash Reflection on Lenses" และโมเดลที่ฝึกแล้ว แต่ LICENSE.md เป็น CC BY-NC-ND 4.0 และ README ระบุว่าโมเดล "RESTRICTED to non-commercial" → ใช้ไม่ได้
  - OFIQ (BSI, ตัวอ้างอิงของ ISO/IEC 29794-5) โค้ด MIT แต่รายการตัววัดใน data/ofiq_config.jaxn ไม่มีเรื่องแสงสะท้อนบนแว่น และสิทธิ์ของไฟล์โมเดลไม่ได้ระบุใน repo (ไฟล์ LICENSE ของโมเดลอยู่ในชุดดาวน์โหลดจาก ISO ยังไม่ได้เปิด) → ไม่ช่วยเรื่องนี้
  - ยังไม่พบโมเดลตรวจแสงสะท้อนบนแว่นที่ใช้เชิงพาณิชย์ได้ (ค้นยังไม่ครบทุกแหล่ง)
- **วัดค่าใหม่บริเวณเลนส์รอบตา (ไม่รวมช่องตา) เทียบแก้มใต้เลนส์** ภาพ 13 ภาพที่ผู้ใช้ตัดสิน (ไม่ผ่าน: แว่น 3, 4, C; ผ่าน: แว่น 1, 2, 5, 6, แว่นใส 18:36, bare_clear_glasses; ไม่ใส่แว่น 7, 8, 18:35, bare_normal57) ด้วยสคริปต์ PC จากจุดตาดำของ replay [replayD3a.json](../build/mediapipe-face-20261120/replayD3a.json)
  - สีจางลงเทียบแก้ม (satRatio): ไม่ผ่าน 0.81–0.97; ผ่าน 6 = 0.87, 5 = 0.79, 7 (ไม่ใส่แว่น) = 0.93 → ซ้อนกัน
  - สัดส่วนจุดสีจาง (veil): ไม่ผ่าน 0.03–0.12; ผ่าน 6 = 0.08, 7 = 0.06 → ซ้อนกัน
  - ความสว่าง/ส่วนเบี่ยงเบน: ซ้อนกันทั้งหมด
- **ผล** วิธีวัดจากพิกเซลทุกแบบที่ลอง (ความต่างตาดำ ความคมขอบ p10/p90 สี ความจาง) แยกภาพไม่ผ่านออกจากภาพผ่านไม่ได้ ภาพไม่ผ่านต่างจากภาพผ่านที่ "แสงสะท้อนพาดตรงตา" ไม่ใช่ที่ปริมาณแสงสะท้อนบนเลนส์
- **ยังไม่ได้แก้โค้ด** รอผู้ใช้เลือกทาง
## 2026-11-20 · ข้อ 3 ขั้น D2: ตาเปิดจากค่าตาหลับของ MediaPipe — เสร็จ

- **สิ่งที่แก้** [FaceMeshShadow.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceMeshShadow.kt) `FaceMeshEyeOpenRules` ตาไม่เปิดพอเมื่อค่าเฉลี่ย eyeBlink สองตา ≥ 0.34 หรือข้างใดข้างหนึ่ง ≥ 0.55; [FaceCaptureProcessor.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt) ตาเปิด → ผ่านเรื่องตา (แทนค่า ML Kit ที่ผิดตอนใส่แว่น/ยิ้ม), ตาไม่เปิด → FaceAttribNet/เส้นรอบตายืนยันแทนไม่ได้ (เคยยืนยันภาพยิ้มตาหยีว่าตาเปิด 0.99), MediaPipe ไม่มีค่า → ใช้ ML Kit เดิม (`eye_open_source`)
- **ที่มาของเกณฑ์** 72 หน้าบน Tecno: ตาเปิดค่าเฉลี่ยสูงสุด 0.304 (ข้างเดียวสูงสุด 0.385 ตอนก้มเล็กน้อย); ไม่ผ่านตามผู้ใช้: ยิ้มตาหยี 0.38/0.48, ตาปรือ 0.38 (ข้างเดียว 0.51), หลับ 0.64/0.76 ระยะห่างจากเกณฑ์ ~0.04 แต่ละฝั่ง
- **ตรวจแล้ว**
  - unit test 511 ข้อผ่าน ([FaceMeshEyeOpenRulesTest](../app/src/test/java/com/example/facehandscanner/camera/FaceMeshEyeOpenRulesTest.kt) ใช้ค่าจริงทั้งหมด); คอมไพล์ Release ผ่าน
  - เล่นบน Tecno [replayD2.json](../build/mediapipe-face-20261120/replayD2.json) 44 ภาพผลตรง D1 ทุกภาพ ไม่มี error ตาเปิดจาก MediaPipe 34 ภาพ
  - ถ่ายจริงบน Tecno 18:51–18:53 ภาพ 1200×1600 [log](../build/mediapipe-face-20261120/liveD2-logcat.txt) ไม่มี crash: ตาเปิด (0.18/0.12) บันทึก; หลับตา (0.73/0.70) ไม่ผ่าน; ตาปรือ (0.67/0.32) ไม่ผ่าน; ยิ้มตาหยี (0.48/0.39) ไม่ผ่าน; ยิ้มเห็นฟันตาเปิด (0.23/0.15) บันทึก; ก้มเล็กน้อย pitch −3.3 (0.11/0.04) บันทึก; แว่นใส (0.08/0.04) บันทึก; ML Kit เห็น 1 หน้าทุกภาพรอบนี้
- **ยังไม่ได้ทดสอบ** ก้มหน้ามากกว่านี้ (เกณฑ์มุมให้ถึง 25°), คนอื่นนอกจากผู้ใช้, ตาเล็กโดยธรรมชาติ; แว่นสะท้อน (ภาพ C) ยังผ่านได้ → ขั้น D3
- **ข้อความ** ตาไม่เปิดยังใช้ข้อความเดิม "ยังยืนยันการเปิดตาหรือส่วนสำคัญของใบหน้าไม่ได้..."
- **ย้อนกลับ** `rollback/before-mediapipe-face-D2-20261120/`
## 2026-11-20 · ข้อ 3 ขั้น D1: บันทึกค่าตาดำ/ตาหลับจาก MediaPipe (บันทึกค่าอย่างเดียว)

- **สิ่งที่แก้ (log อย่างเดียว ไม่ตัดสิน)** [FaceIrisStudy.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceIrisStudy.kt) วัดตาดำจากจุด 468–477: ขนาด, ความเข้มตาดำ, ตาขาวซ้าย-ขวา, ความต่าง, ความคมขอบ, p10/p90 → `mediapipe_eye_study`; [FaceMeshShadow.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceMeshShadow.kt) เพิ่ม eyeSquint/eyeWide; เทสต์เล่นภาพรับ .png ได้
- **ตรวจแล้ว** unit test 507 ข้อผ่าน ([FaceIrisStudyTest](../app/src/test/java/com/example/facehandscanner/camera/FaceIrisStudyTest.kt)); คอมไพล์ Release ผ่าน; เล่นบน Tecno [replayD1.json](../build/mediapipe-face-20261120/replayD1.json) 35 ภาพเดิมผลตรงขั้น B ไม่มี error
- **แว่นฝ้า (ภาพแว่น 8 ภาพที่แอปบันทึกไว้ 11-20 บ่าย, ภาพตัดแล้ว)** ความต่างตาดำ–ตาขาว / ความคมขอบ: ภาพไม่ผ่าน 3 = 15,22 / 19,24; 4 = 25,14 / 19,21; ภาพผ่าน 1 = 18,17 / 27,31; 2 = 18,27 / 21,31; 5 = 37,34 / 16,28; 6 = 7,25 / 21,25; 7 (ไม่ใส่แว่น) = 15,16 / 19,22 → **แยกไม่ได้** ไม่ตั้งเกณฑ์
- **ถ่ายจริงบน Tecno 18:35–18:37** [log](../build/mediapipe-face-20261120/liveD1-logcat.txt) [ภาพตา A/B/C](../build/mediapipe-face-20261120/liveD1/eyes_sheet_D1.jpg) ไม่มี crash; ค่าตาหลับ MediaPipe (ซ้าย/ขวา) กับ ML Kit ตาเปิด:
  - ตาเปิด 0.19/0.13 (ML Kit 0.98) บันทึก; ใส่แว่นใส 0.18/0.12 บันทึก
  - หลับตา 0.66/0.63 (ML Kit 0.01) → "ถ่ายทีละคน" (ML Kit เห็น 2 หน้า MediaPipe เห็น 1 → ข้อความผิดสาเหตุ แก้ในขั้น E); หลับตาอีกครั้ง 0.79/0.72 → "ยังยืนยันการเปิดตา..."
  - ตาปรือ 0.25/0.51 (ML Kit 0.24/0.77) → ไม่ผ่าน
  - ยิ้มตาหยี A 0.36/0.40 และ B 0.47/0.49 (ML Kit 0.03, 0.06) → บันทึก (FaceAttribNet ยืนยันตาเปิด 0.99)
  - แว่นสะท้อน ครั้งแรก → "มีแสงสะท้อน..." ไม่ผ่าน; ครั้งที่สอง C 0.15/0.13 → บันทึก
  - ค่าตาดำตอนหลับตา: ความต่าง −14…−5 ความคมขอบ 5–7; ตาเปิด 14–26 / 20–32; ยิ้มตาหยี −11…+6 / 5–12
- **ผู้ใช้ตัดสิน** A, B (ยิ้มตาหยี) และ C (แว่นสะท้อน) ไม่ผ่านทั้ง 3
- **ย้อนกลับ** `rollback/before-mediapipe-face-D1-20261120/` + ลบ FaceIrisStudy.kt
## 2026-11-20 · ข้อ 3 ขั้น C: จุดตาจาก MediaPipe (ตาดำ) — เสร็จ

- **สิ่งที่แก้** [FaceMeshShadow.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceMeshShadow.kt) `FaceMeshEyeRules.centres` จุดกลางตา = จุดตาดำ FaceMesh 468/473; [FaceCaptureProcessor.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt) ใช้จุดนี้สร้างบริเวณตา (ตามืด, ผมทับเปลือกตา, แว่น) ถ้า MediaPipe ไม่เห็นหน้าเดียวใช้จุด ML Kit (`eye_geometry source=`); จมูก/ปาก/แก้มยังใช้ ML Kit (ไม่มีภาพทดสอบใดถูกปฏิเสธจากจุดเหล่านี้ ทำในขั้น G)
- **รอบแรกใช้กึ่งกลางหัวตา–หางตา แล้วถ่ายจริงพลาด** หน้าม้าแตะเปลือกตา + เงย บันทึกได้ [ภาพ](../build/mediapipe-face-20261120/liveC/saved3.png) (log รอบนั้นหายเพราะตัวบันทึกเขียนผิดโฟลเดอร์) สาเหตุ: จุดหัวตา–หางตาต่ำกว่าจุด ML Kit ค่ากลาง +0.025 เท่าระยะตา (สูงสุด +0.07 มากขึ้นตอนเงย) แถบเปลือกตาที่ตั้งจากจุด ML Kit จึงเลื่อนลง; จุดตาดำต่างจาก ML Kit ค่ากลาง ~0 → ผู้ใช้เลือกใช้จุดตาดำ
- **ตรวจแล้ว**
  - unit test 504 ข้อผ่าน ([FaceMeshEyeRulesTest](../app/src/test/java/com/example/facehandscanner/camera/FaceMeshEyeRulesTest.kt)); คอมไพล์ Release ผ่าน
  - เล่นบน Tecno [replayC2.json](../build/mediapipe-face-20261120/replayC2.json): 35 ภาพเดิมผลตรงขั้น B 35/35 ไม่มี error ค่ากลาง 1.42 วินาที; hood_user_padded ผมบนเปลือกตา ML Kit 0.118 / หัวตา–หางตา 0.064 / ตาดำ 0.172 (เกณฑ์ 0.05); ภาพถ่ายจริงที่พลาด (saved3) ตอนนี้ "ปัดผมที่บังตาออก" (0.081/0.082)
  - ถ่ายจริงบน Tecno 18:18–18:19 ภาพ 1200×1600 [log](../build/mediapipe-face-20261120/poseC2-logcat.txt) ทุกภาพ `eye_geometry source=mediapipe` ไม่มี crash: ปัดผมขึ้น บันทึก; ใส่แว่น บันทึก; หน้าม้าแตะเปลือกตาหน้าตรง ไม่ผ่าน (0.196); หน้าม้า + เงย 24.5° ไม่ผ่าน (0.096); หน้าม้า + เงย 14.2° ไม่ผ่าน (0.114); หันซ้าย 20° บันทึก
  - จุดตาดำห่างจากจุด ML Kit ในภาพถ่ายจริง 1–9 พิกเซล (ระยะตา ~170)
- **ยังไม่ได้ทดสอบ** มองไม่ตรงกล้อง (ตาดำเลื่อนตามทิศที่มอง)
- **ย้อนกลับ** `rollback/before-mediapipe-face-C-20261120/`
## 2026-11-20 · ข้อ 3 ขั้น B: มุมหน้าของภาพถ่ายใช้ MediaPipe (ถ่ายยืนยันแล้ว)

- **เทียบมุมจากการถ่ายจริงบน Tecno** [log](../build/mediapipe-face-20261120/poseB-logcat.txt): หน้าตรง/เงย/หันซ้าย/หันขวา/เอียงซ้าย/เอียงขวา MediaPipe (pitch กลับทิศ) ต่างจาก ML Kit ≤ 2.5° ทุกค่า ยกเว้น roll ตอนหันขวา 8.7 กับ 1.0; ก้มหน้าถ่ายไม่ได้เพราะพรีวิวให้เงย หรือหน้าม้าตกทับตา (−6°, −8° → "ปัดผมที่บังตา") ถูกตามนโยบาย
- **สิ่งที่แก้** [FaceMeshShadow.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceMeshShadow.kt) `FaceMeshPoseRules.fromMatrix` (column-major, pitch กลับทิศ); [FaceCaptureProcessor.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt) ใช้มุมจาก MediaPipe เมื่อเห็นหน้าเดียว ไม่งั้นใช้ ML Kit (`pose_source`); เกณฑ์ ±25° เท่าเดิม; พรีวิวยังใช้ ML Kit
- **ตรวจแล้ว** [FaceMeshPoseRulesTest](../app/src/test/java/com/example/facehandscanner/camera/FaceMeshPoseRulesTest.kt) (หมุนแกนเดียว + เมทริกซ์จริง 2 ภาพ) ผ่าน; unit test ทั้งหมดผ่าน; คอมไพล์ Release ผ่าน; เล่น 35 ภาพบน Tecno ผลตรงขั้น A 35/35 ไม่มี error [replayB.json](../build/mediapipe-face-20261120/replayB.json)
- **ถ่ายจริงยืนยันบน Tecno 17:53–17:54** [log](../build/mediapipe-face-20261120/poseB2-logcat.txt) ภาพ 1200×1600 กล้องหน้า ทั้ง 6 ภาพเป็น `pose_source=mediapipe` ไม่มี crash
  - หน้าตรง yaw 2.4 pitch 0.6 roll 2.8 → บันทึก (4.7 วินาที ภาพแรกรวมโหลดโมเดล)
  - เงยเล็กน้อย pitch 17.3 (ML Kit 16.8) → บันทึก 2.4 วินาที
  - หันซ้าย yaw 19.1 (ML Kit 20.8) → บันทึก 2.3 วินาที
  - หันขวา ครั้งแรก yaw −25.9 เกิน ±25° (ML Kit −25.0 ก็เกินเช่นกัน) → "หันหน้าให้ตรงกับกล้อง แล้วถ่ายใหม่" ถูกต้อง; ถ่ายซ้ำ yaw −23.0 → บันทึก 2.3 วินาที
  - เอียงศีรษะ roll 12.6 (ML Kit 12.2) → บันทึก 2.3 วินาที
- **ยังไม่ได้ทดสอบ** ก้มหน้าโดยไม่มีผมบังตา (พรีวิวยังให้เงยก่อน แก้ในขั้น F)
- **ย้อนกลับ** `rollback/before-mediapipe-face-B-20261120/`

## 2026-11-20 · ข้อ 3 ขั้น A: MediaPipe Face รันคู่ ML Kit (บันทึกค่าอย่างเดียว)

- **ดาวน์โหลด (ผู้ใช้อนุมัติ)** `face_landmarker.task` 3,758,596 ไบต์ SHA-256 64184e22…c9ff ข้างใน face_detector.tflite, face_landmarks_detector.tflite, face_blendshapes.tflite, geometry metadata → `app/src/main/assets/face_accessories/` + FACE_LANDMARKER_NOTICE.md + รายการในหน้าสัญญาอนุญาต
- **สิ่งที่แก้** [FaceMeshShadow.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceMeshShadow.kt) เรียกหลัง ML Kit ใน [FaceCaptureProcessor.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt) บันทึก `mediapipe_face_shadow` ไม่ใช้ตัดสิน error ไม่กระทบ
- **ตรวจแล้ว** unit test ผ่าน คอมไพล์ Release ผ่าน เล่น 35 ภาพบน Tecno ผลตรง 35/35 ไม่มี error [replayA.json](../build/mediapipe-face-20261120/replayA.json)
  - เวลา MediaPipe 0.07–0.14 วินาที (ภาพแรก 0.29 รวมโหลด) เทียบ ML Kit ACCURATE ~0.46 วินาที
  - จำนวนหน้า: ตรงกัน 31 ภาพ; beard 11092039 ML Kit เจอ 3 หน้า (จึงขึ้น "ถ่ายทีละคน") MediaPipe เจอ 1; hijab_wm_gambian และ niqab 19298222 ML Kit ไม่เจอ MediaPipe เจอ; darkcap และ niqab_wm_blue ไม่เจอทั้งคู่
  - จุดกลางตา: ต่างจาก ML Kit ค่ากลาง 0.044 เท่าระยะตา (สูงสุด 0.10 ไม่นับ aswan)
  - มุมหน้า (คำนวณจากเมทริกซ์ แบบ column-major): yaw ต่าง −8…+6°, roll ต่าง −8…+3°, pitch ทิศกลับกันและต่าง −10…+5° หลังกลับทิศ → ต้องตั้งมุมจากค่าจริงก่อนใช้
  - กรอบจากจุดบนหน้า เทียบกรอบ ML Kit (สัดส่วนของกรอบ ML Kit): ซ้าย/ขวาใกล้กัน (ค่ากลาง +0.03/−0.02), บนต่ำกว่า 0.05–0.27 (ค่ากลาง 0.11), ล่าง −0.14…+0.16 → เกณฑ์ที่อิงกรอบหน้าต้องตั้งใหม่
- **ยังไม่ได้ทดสอบ** ถ่ายจริง, ตาปิด (ค่ากะพริบตา)
- **ย้อนกลับ** `rollback/before-mediapipe-face-A-20261120/` + ลบ FaceMeshShadow.kt และไฟล์โมเดล

## 2026-11-20 · ข้อ 3 เปลี่ยน ML Kit เป็น MediaPipe Face — ศึกษาและวางขั้น (ยังไม่แก้โค้ด)

- **สิทธิ์ใช้งาน (เปิด model card ของ Google เองทุกใบ)** ใน `face_landmarker.task` มี 3 โมเดล ทั้งหมด "Licensed under Apache License, Version 2.0": BlazeFace short range (หน้า 1), FaceMesh V2 (หน้า 1, ฝึกด้วยภาพที่ได้รับความยินยอม), Blendshape V2 (หน้า 1)
- **ไฟล์** storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/latest/face_landmarker.task 3,758,596 ไบต์ (ยังไม่ดาวน์โหลด)
- **ML Kit ใช้ที่ไหนบ้าง**
  - พรีวิว [FaceAnalyzer.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceAnalyzer.kt): FAST ไม่มีจุดหน้า — กรอบหน้า, จำนวนหน้า, trackingId (ใช้ต่อใน CameraPreview, FaceCaptureFlow, FaceCaptureRules, FaceInspectionTracker, FaceLookAtLensGate), มุมหน้า
  - ภาพถ่าย [FaceCaptureProcessor.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCaptureProcessor.kt) + [FaceFeatureEvidenceMapper.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceFeatureEvidenceMapper.kt): ACCURATE — มีหน้าเดียวไหม, กรอบหน้า, มุมหน้า, ความน่าจะเป็นตาเปิด, จุดตา/จมูก/ปาก/แก้ม
  - [FaceEyeContourTrial.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceEyeContourTrial.kt): ML Kit รอบที่ 2 แบบเส้นรอบตา เพื่อวัดตาเปิด
- **ความต่างที่ต้องระวัง** MediaPipe ไม่มีกรอบหน้าและ trackingId ให้ตรง ๆ, นิยามมุมหน้าอาจต่างกัน → ทุกเกณฑ์ที่อิงกรอบหน้า/มุมต้องเทียบและตั้งใหม่
- **ขั้นที่วางไว้ (ทดสอบทุกขั้น)** A รัน MediaPipe คู่ ML Kit บนภาพถ่าย บันทึกค่าอย่างเดียว → B มุมหน้า → C จุดตา/จมูก/ปาก → D ตาเปิด (+ วัดตาดำเรื่องแว่นสะท้อน) → E หน้าเดียว/กรอบหน้า + ตั้งเกณฑ์ใหม่ → F พรีวิว → G ถอด ML Kit

## 2026-11-20 · ข้อ 2 ปิดเน็ตของแอป (เสร็จ)

- **ที่มา** พี่ออฟ: "ต้อง run local ได้ เก็บข้อมูลบันทึกใน local ก่อน" แอปไม่ได้ใช้เน็ตเอง สิทธิ์เน็ตมาจากตัวส่งข้อมูลการใช้งานของ ML Kit/MediaPipe (`com.google.android.datatransport`) เท่านั้น
- **สิ่งที่แก้** [AndroidManifest.xml](../app/src/main/AndroidManifest.xml) `tools:node="remove"` สำหรับ INTERNET และ ACCESS_NETWORK_STATE
- **ตรวจแล้ว**
  - manifest ที่รวมแล้ว (debug และ release) เหลือแค่ CAMERA; `dumpsys package` บน Tecno เหลือแค่ CAMERA
  - unit test ผ่าน คอมไพล์ Release ผ่าน; เล่น 35 ภาพบน Tecno ผลตรง 35/35 ไม่มี error ไม่มี crash [replay.json](../build/no-internet-20261120/replay.json)
  - ใช้งานจริงบน Tecno ~4 นาที [log](../build/no-internet-20261120/live-logcat.txt): ถ่ายหน้า 4 ครั้งบันทึกได้ (1.9–2.8 วินาทีจากกดถ่าย), มือขวา/ซ้ายบันทึกได้, ออกไปแอปอื่นแล้วกลับมา, ปิดแอปแล้วเปิดใหม่ — ไม่มี crash ไม่มี CameraIssue
  - ตัวส่งข้อมูลของ Google ตั้งเวลาส่งไม่ได้ (`SecurityException ... ACCESS_NETWORK_STATE required`) ขึ้นใน log ครั้งเดียวต่อการเปิดแอป ไลบรารีจัดการเอง ไม่กระทบแอป
  - รูปหน้า/มือถูกตั้งไม่ให้สำรองขึ้นคลาวด์และไม่ย้ายไปเครื่องใหม่อยู่แล้ว ([data_extraction_rules.xml](../app/src/main/res/xml/data_extraction_rules.xml))
- **ยังไม่ได้ทดสอบ** ใช้งานนานหลายวัน (ข้อมูลที่ไลบรารีเก็บรอส่งจะค้างในเครื่อง ไลบรารีมีขีดจำกัดขนาดเอง — ยังไม่ได้ยืนยันตัวเลข)
- **ย้อนกลับ** `rollback/before-no-internet-20261120/` (ลบ 2 บรรทัดที่เพิ่มใน manifest)

## 2026-11-20 · แว่นสะท้อนฟุ้ง ขั้น 1: บันทึกค่าความต่างในบริเวณตา (ยังไม่ตัดสิน)

- **นโยบาย (ผู้ใช้ 11-20)** แว่นที่เลนส์สะท้อนฟุ้งจนตาจาง ต้องไม่ผ่าน
- **สิ่งที่แก้ (log อย่างเดียว)** [FaceEyeQuality.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceEyeQuality.kt) บันทึก p10/p90/ส่วนต่าง ของลูกตา (core) และรอบตา (outer) ใน `eye_exposure`
- **ตรวจแล้ว** unit test ผ่าน คอมไพล์ Release ผ่าน เล่น 35 ภาพบน Tecno ผลตรง 35/35 ไม่มี error [replay.json](../build/eye-haze-20261120/replay.json) ภาพปกติ: ส่วนต่างในลูกตา 42–169, p10 1–48
- **ถ่ายจริงบน Tecno** [log](../build/eye-haze-20261120/live-logcat.txt) [ภาพตา 8 ภาพตามลำดับ](../build/eye-haze-20261120/saved/eyes_sheet.jpg) (ภาพ 1–6 ใส่แว่น, 7–8 ไม่ใส่) ทุกภาพบันทึกได้
  | ภาพ | ส่วนต่างลูกตา ซ้าย/ขวา | p10 ซ้าย/ขวา | หน้าเฉลี่ย |
  |---|---|---|---|
  | 1 | 74 / 62 | 39 / 57 | 131 |
  | 2 | 44 / 54 | 41 / 47 | 122 |
  | 3 | 92 / 62 | 39 / 34 | 117 |
  | 4 (ฝ้ามาก) | 56 / 43 | 36 / 48 | 112 |
  | 5 | 44 / 46 | 37 / 53 | 119 |
  | 6 | 61 / 66 | 43 / 42 | 129 |
  | 7 ไม่ใส่แว่น | 78 / 55 | 23 / 22 | 120 |
  | 8 ไม่ใส่แว่น | 52 / 74 | 20 / 19 | 115 |
- **ผล** ค่าทั้งสองแบบแยกตาที่มีฝ้าออกจากตาที่ชัดไม่ได้ (ภาพที่ฝ้ามากได้ค่าใกล้ภาพปกติในชุดทดสอบ เช่น 7258638 ส่วนต่าง 49/56 p10 40/40) ยังไม่ตั้งเกณฑ์
- **ทางที่น่าจะได้ผล (ยังไม่ทดสอบ)** วัดเฉพาะตาดำกับตาขาวจากจุดม่านตาของ MediaPipe Face Landmarker (มีจุดม่านตา) ทำพร้อมข้อ 3
- **ผู้ใช้ตัดสินภาพ (คำตอบอ้างอิงสำหรับตั้งเกณฑ์)** ภาพ 1, 2, 5, 6 (แว่น) ผ่าน; ภาพ 3 และ 4 ไม่ผ่าน; ภาพ 7, 8 (ไม่ใส่แว่น) ผ่าน
  - ภาพ 3: ส่วนต่างลูกตาสูงสุดในชุด (92/62) แต่มีแสงสะท้อนสีสว่างทับบริเวณตาซ้าย → ค่าความต่างกลับสูงขึ้น ไม่ใช่ต่ำลง
  - ภาพ 4: ฝ้าทั้งเลนส์ + เส้นสะท้อน ค่า (56/43) อยู่ในช่วงเดียวกับภาพ 2, 5 ที่ผ่าน
  - สรุป: ต้องดูว่ามี "ภาพสะท้อน" ทับตาดำหรือไม่ ไม่ใช่แค่ความต่างสว่าง-มืด

## 2026-11-20 · ความเร็ว ขั้น 2: โมเดลแยกผมทำงานพร้อมตัวแยกส่วน

- **สิ่งที่แก้** [FaceAccessoryClassifier.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceAccessoryClassifier.kt) Hair Segmenter รันบนเธรดแยก (`face-hair-segmenter`) ขณะ SelfieMulticlass รันบนเธรดเดิม รอทั้งคู่เสร็จก่อนตัดสินเสมอ (ไม่อ่านภาพหลังจบฟังก์ชัน) ถ้า Hair Segmenter error ใช้ตัวเดิมตัวเดียว
- **ตรวจแล้ว** unit test ผ่าน คอมไพล์ Release ผ่าน; เล่น 35 ภาพบน Tecno: ผลตรง 35/35 ค่าวัดตรง 35/35 hair error 0 [replay2.json](../build/speed-20261120/replay2.json); เวลาตรวจภาพ (ค่ากลาง ภาพที่บันทึกได้) 1.96 → 1.56 วินาที (รวม 2 ขั้น 2.28 → 1.56)
- **ถ่ายจริงบน Tecno** 1200×1600 [log](../build/speed-20261120/live-logcat.txt) เวลาจากกดถ่ายถึงขึ้นผล
  | แบบ | ผล | เวลา |
  |---|---|---|
  | หน้าปกติ ×3 | บันทึกได้ | 3.30 (ครั้งแรก รวมโหลดโมเดล), 2.41, 2.33 วินาที (ก่อนแก้ 3.15) |
  | หน้าม้าแตะเปลือกตา | ไม่ผ่าน "ปัดผมที่บังตา" ✓ | 1.88 วินาที |
  | ใส่แว่น | บันทึกได้ ความคม 498 (เกณฑ์ 250) | 2.38 วินาที |
- **เจอเพิ่ม** ภาพใส่แว่น [ภาพ](../build/speed-20261120/saved/glasses_1312.png) ทั้งภาพคมแต่ในเลนส์มีแสงสะท้อนฟุ้ง ตาซ้ายจางมาก ด่านแสงจ้าที่ตาไม่จับ (ตรวจเฉพาะจุดขาวจัด) นโยบาย 11-02 ให้ปฏิเสธเมื่อแสงสะท้อนบังรายละเอียดตา — ต้องตัดสินว่าภาพนี้ควรผ่านไหม
- **ย้อนกลับ** `rollback/before-speed-20261120/`

## 2026-11-20 · ความเร็ว ขั้น 1: วนนับพิกเซลเฉพาะพื้นที่ที่เกี่ยวข้อง

- **ที่มา** ถ่ายจริงบน Tecno (12:42 token 27) จากกดถ่ายถึงขึ้นผล 3.15 วินาที: กล้องส่งภาพ 0.37, ML Kit บนภาพเต็ม 1200×1600 0.46, ตรวจมือ 0.15, FaceAttribNet 0.23, ตัวแยกส่วน+โมเดลแยกผม 1.23 (ตัว AI จริง ~0.67 ที่เหลือคือวนนับพิกเซลทั้งภาพ), บันทึก PNG 0.40
- **สิ่งที่แก้** [FaceSegmentation.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceSegmentation.kt) และ [FaceHairSegmentation.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceHairSegmentation.kt) วนเฉพาะช่องที่อยู่ในกล่อง (+1 ช่อง) ด้วยเงื่อนไขเดิม
- **ตรวจแล้ว** [FaceSegmentMeasureSpeedTest](../app/src/test/java/com/example/facehandscanner/camera/FaceSegmentMeasureSpeedTest.kt) สุ่ม 300 แบบ ค่าตรงกับโค้ดเดิมทุกตัว (ต่าง 0.0); unit test 497 ข้อผ่าน; คอมไพล์ Release ผ่าน; เล่น 35 ภาพบน Tecno ผลตรง 35/35 ค่าวัดตรง 35/35 ไม่มี error [replay1.json](../build/speed-20261120/replay1.json)
  - ช่วงตัวแยกส่วน (ค่ากลาง) 0.99 → 0.52 วินาที; เวลารวมตอนเล่นภาพที่บันทึกได้ (ค่ากลาง) 2.28 → 1.96 วินาที
- **ย้อนกลับ** `rollback/before-speed-20261120/`

## 2026-11-20 · ห้ามผมทับตา ขั้น 6: ใช้ 2 โมเดลร่วมกัน (เสร็จข้อ 1)

- **สิ่งที่แก้** [FaceSegmentation.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceSegmentation.kt) ผมในแถบเปลือกตา ≥ 0.05 จาก SelfieMulticlass **หรือ** Hair Segmenter → "กรุณาปัดผมที่บังตาออก"; ถ้า Hair Segmenter error ใช้ตัวเดิมตัวเดียว (ไม่บล็อกการถ่าย); unit test เพิ่ม 2 ข้อ
- **ตรวจแล้ว** unit test ผ่าน คอมไพล์ Release ผ่าน เล่น 35 ภาพบน Tecno ตรงรอบก่อน 35/35 ไม่มี error ค่ากลางเวลาบันทึก 2.3 วินาที [replay2.json](../build/hairseg-20261120/replay2.json)
- **ถ่ายจริงบน Tecno** 1200×1600 [log](../build/hairseg-20261120/live2-logcat.txt)
  | แบบ | pitch | ตัวเดิม ซ้าย/ขวา | Hair Segmenter ซ้าย/ขวา | ผล |
  |---|---|---|---|---|
  | หน้าม้าแตะเปลือกตา ×3 | 4–9° | 0.09/0.03, 0.05/0.21, 0.00/0.58 | 0.06/0.03, 0.03/0.16, 0.00/0.60 | ไม่ผ่าน ✓ ×3 |
  | หน้าม้า + เงย ×2 | 10°, 16° | 0.00/0.07, 0.00/0.19 | 0.00/0.11, 0.00/0.09 | ไม่ผ่าน ✓ ×2 |
  | ปัดผมขึ้น ×2 | 2°, 1° | 0/0 | 0/0 | บันทึกได้ ✓ |
  | ใส่แว่น | −1° | 0/0 | 0/0 | บันทึกได้ ✓ แว่น 0.77 ยืนยันว่าเป็นแว่นสายตา เห็นตาชัด มีแสงสะท้อนเล็กน้อยที่เลนส์ซ้ายแต่ไม่บังตา [ภาพ](../build/hairseg-20261120/saved/glasses_1242.png) |
- **ยังไม่ได้ทดสอบ** ผมสีอ่อน ผมหยิก หน้าม้าบาง คนอื่นนอกจากผู้ทดสอบ; ภาพหน้าม้าปิดตาเต็มไม่ผ่านเพราะ "ภาพไม่ชัด" ก่อนถึงด่านผม (ยังไม่ผ่านจริง แต่ข้อความไม่ตรงสาเหตุ)
- **ย้อนกลับ** `rollback/before-hair-segmenter-20261120/` (และ `before-eyelid-hair-20261120/`)

## 2026-11-20 · ห้ามผมทับตา ขั้น 5: ใส่ Hair Segmenter ในแอป (บันทึกค่าอย่างเดียว)

- **สิ่งที่แก้** [FaceHairSegmentation.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceHairSegmentation.kt) โหลด `face_accessories/hair_segmenter.tflite` (ตรวจ SHA-256) วัดผมในแถบเปลือกตาเดียวกัน บันทึก `hair_lid` ใน log อยู่ใน runCatching ไม่กระทบผล; NOTICE + รายการในหน้าสัญญาอนุญาต (167 รายการ); [FaceHairLidRulesTest](../app/src/test/java/com/example/facehandscanner/camera/FaceHairLidRulesTest.kt) 3 ข้อ
- **ตรวจแล้ว** unit test ผ่าน คอมไพล์ Release ผ่าน เล่น 35 ภาพบน Tecno ตรงเดิม 35/35 ไม่มี error [replay.json](../build/hairseg-20261120/replay.json)
  - เวลาโมเดลแยกผม 0.18–0.21 วินาทีต่อภาพ (ภาพแรก 0.53 รวมโหลดโมเดล) ค่ากลางเวลาบันทึกภาพ 2.1 วินาที (รอบก่อน 2.3)
  - ภาพปกติทุกภาพ = 0 (แว่น ฮิญาบ หมวก เครา); hood 0.117 (ตัวเดิม 0.141)
- **ถ่ายจริงบน Tecno** [log](../build/hairseg-20261120/live-logcat.txt)
  | เวลา | แบบ | pitch | ตัวเดิม ซ้าย/ขวา | Hair Segmenter ซ้าย/ขวา | ผล |
  |---|---|---|---|---|---|
  | 12:14:12 | หน้าม้าแตะเปลือกตา | 0.1° | 0.02 / 0.78 | 0.00 / 0.86 | ไม่ผ่าน ✓ |
  | 12:14:32 | หน้าม้าแตะเปลือกตา | −0.9° | 0.00 / 0.17 | 0.00 / 0.22 | ไม่ผ่าน ✓ |
  | 12:14:43 | หน้าม้าแตะเปลือกตา | 0.4° | 0.32 / 0.43 | 0.20 / 0.57 | ไม่ผ่าน ✓ |
  | 12:15:02 | หน้าม้า + เงย | 12.8° | 0.00 / 0.32 | 0.00 / 0.33 | ไม่ผ่าน ✓ |
  | 12:15:13 | หน้าม้า + เงย | 16.1° | 0.00 / 0.03 | 0.00 / 0.02 | บันทึกได้ — ในภาพปลายผมอยู่เหนือตา มีผิวคั่น [ภาพ](../build/hairseg-20261120/saved/lookup_1215.png) |
  | 12:15:31 | หน้าม้าปิดตาเต็ม | 0.8° | – | – | ไม่ผ่าน "ภาพไม่ชัด" (ก่อนถึงด่านผม) |
  | 12:15:46, 12:15:58 | ปัดผมขึ้น | 0.8°, 3.2° | 0 / 0 | 0 / 0 | บันทึกได้ ✓ |
  | 12:16:13 | ใส่แว่น | −0.5° | 0 / 0 | 0 / 0 | บันทึกได้ ✓ |
- **ผล** รอบนี้ทั้งสองตัวให้ผลไปทางเดียวกัน Hair Segmenter ไม่ได้จับเพิ่ม หลักฐานว่าโมเดลใหม่ดีกว่ายังมาจากภาพระบายสี 2 ภาพของรอบก่อนเท่านั้น

## 2026-11-20 · ห้ามผมทับตา ขั้น 4: ทดลอง MediaPipe Hair Segmenter (build ทดสอบเท่านั้น)

- **ดาวน์โหลด (ผู้ใช้อนุมัติ)** `hair_segmenter.tflite` 781,618 ไบต์ SHA-256 2628cf3c…bf84 จาก storage.googleapis.com/mediapipe-models, Apache 2.0 (model card หน้า 1), Google 2019, input 512×512, model card ไม่ระบุแหล่งข้อมูลฝึก เก็บที่ `app/src/androidTestDebug/assets/hair_study/` พร้อม NOTICE.md ไม่อยู่ในแอป
- **เทสต์** [FaceSegmentLabelDumpDeviceTest](../app/src/androidTestDebug/java/com/example/facehandscanner/camera/FaceSegmentLabelDumpDeviceTest.kt) เพิ่มการระบายผมจากโมเดลใหม่ (รอบแรก fail เพราะเทสต์ปิดภาพก่อนใช้ แก้แล้ว ผ่าน)
- **ผล** บน Tecno [หน้าตรงที่หลุด](../build/eyelid-20261120/hairseg/cmp_a_miss_front.jpg) [เงยหน้าที่หลุด](../build/eyelid-20261120/hairseg/cmp_b_miss_lookup.jpg) [ปัดผมขึ้น](../build/eyelid-20261120/hairseg/cmp_e_hair_up.jpg) (ซ้าย ภาพจริง / กลาง ตัวแยกส่วนเดิม / ขวา Hair Segmenter)
  - ภาพที่หลุดทั้ง 2 ภาพ: Hair Segmenter ระบายผมลงมาถึงขอบเปลือกตา รวมช่วงกลางหน้าผากที่ตัวเดิมนับเป็นผิว
  - ปัดผมขึ้น: เหนือตาเป็นผิวทั้งสองข้าง ผมอยู่แค่ด้านข้าง
  - ยังเป็นการดูด้วยตา ยังไม่ได้วัดเป็นตัวเลขในแถบเปลือกตา และยังไม่ได้วัดเวลา

## 2026-11-20 · ห้ามผมทับตา ขั้น 3: ดูป้ายของตัวแยกส่วนบนภาพที่หลุด (เทสต์เท่านั้น)

- **สิ่งที่เพิ่ม** [FaceSegmentLabelDumpDeviceTest](../app/src/androidTestDebug/java/com/example/facehandscanner/camera/FaceSegmentLabelDumpDeviceTest.kt) ระบายสีป้ายของตัวแยกส่วนทับภาพ ทั้งแบบทั้งภาพ (แบบที่แอปใช้) และแบบซูมแถบตา ไม่แก้แอป
- **ผล** บน Tecno [ภาพทั้งภาพ](../build/eyelid-20261120/labels/sheet_whole.jpg) [ภาพซูม](../build/eyelid-20261120/labels/sheet_eyes.jpg) [ซูมบริเวณตา: ภาพที่หลุด](../build/eyelid-20261120/labels/zoom_0.jpg) [ภาพที่จับได้](../build/eyelid-20261120/labels/zoom_1.jpg)
  - ภาพที่หลุด: ปลายหน้าม้าแตะเปลือกตาจริง แต่ตัวแยกส่วนติดป้ายช่วงล่างสุดของหน้าม้า (ประมาณ 0.1 เท่าระยะตา) เป็นผิว ขอบผมที่มันเห็นจึงสูงกว่าแถบเปลือกตาที่วัด
  - ซูมเข้าแถบตาแล้วป้ายแทบไม่เปลี่ยน → ปัญหาไม่ใช่ความละเอียด แต่ตัวแยกส่วนวางขอบผมสูงกว่าจริง
- **ทางเลือกที่พิจารณา**
  - MediaPipe Hair Segmenter: แยกผมโดยเฉพาะ input 512×512, ไฟล์ 781,618 ไบต์, Apache 2.0 (model card หน้า 1 "Licensed under Apache License, Version 2.0"), IoU เฉลี่ย 81.5%, ไม่ได้ระบุแหล่งข้อมูลฝึก ยังไม่ได้ทดสอบ ยังไม่ได้ดาวน์โหลด
  - ให้หน้าม้าห้ามลงต่ำกว่าคิ้ว: ใช้ตัวแยกส่วนเดิมได้ แต่เข้มกว่านโยบายตอนนี้ ต้องให้ผู้ใช้/พี่ออฟตัดสิน

## 2026-11-20 · ห้ามผมทับตา ขั้น 2: ใช้เกณฑ์ผมแถบเปลือกตา ≥ 0.05 — ยังจับไม่ครบ

- **สิ่งที่แก้** [FaceSegmentation.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceSegmentation.kt) `LID_HAIR_MIN = 0.05` → HAIR, unit test จากค่าจริง 2 ข้อ
- **ตรวจแล้ว** unit test ผ่าน คอมไพล์ Release ผ่าน เล่น 35 ภาพบน Tecno: 34/35 ตรงเดิม เปลี่ยนเฉพาะ hood_user_padded เป็น "กรุณาปัดผมที่บังตาออก" ตามคาด ไม่มี error [replay2.json](../build/eyelid-20261120/replay2.json)
- **ถ่ายยืนยันบน Tecno** [log](../build/eyelid-20261120/live2-logcat.txt) [ภาพที่ผ่าน](../build/eyelid-20261120/saved2/sheet.jpg)
  | เวลา | แบบ | pitch | ผมแถบเปลือกตา ซ้าย/ขวา | ผล |
  |---|---|---|---|---|
  | 11:24:21 | หน้าม้าแตะเปลือกตา หน้าตรง | 0.7° | 0.00 / 0.01 | **บันทึกได้ ✗** (ภาพ n5: หน้าม้าแตะเปลือกตาทั้งสองข้างชัด) |
  | 11:24:54 | หน้าม้าแตะเปลือกตา | 5.7° | 0.11 / 0.00 | ไม่ผ่าน ✓ |
  | 11:25:07 | หน้าม้าแตะเปลือกตา | −0.1° | 0.00 / 0.14 | ไม่ผ่าน ✓ |
  | 11:25:26 | หน้าม้า + เงยหน้า | 13.3° | 0.00 / 0.01 | **บันทึกได้ ✗** (ภาพ n4: ปลายผมเส้นเล็กห้อยแตะเปลือกตา) |
  | 11:25:37 | หน้าม้า + เงยหน้า | 18.8° | 0.04 / 0.19 | ไม่ผ่าน ✓ |
  | 11:25:50, 11:26:00 | ปัดผมขึ้น | ≈ −2° | 0.00 / 0.00 | บันทึกได้ ✓ |
  | 11:26:42 | ใส่แว่น | −2.1° | 0.00 / 0.00 | บันทึกได้ ✓ |
- **ผล** จับได้ 3/5 ครั้งที่ผมแตะเปลือกตา ภาพที่หลุดตัวแยกส่วนวัดผมได้ 0.00–0.01 ทั้งที่เห็นผมชัด สาเหตุยังไม่ยืนยัน (ความละเอียดตัวแยกส่วน 256×256 ทั้งภาพ / ปลายผมเส้นเล็ก / ตำแหน่งแถบ) เกณฑ์ท่าหน้ายอมให้เงย ±25°
- **ยังต้องทำ** ดูแผนที่ป้ายของตัวแยกส่วนบนภาพที่หลุด ก่อนเลือกวิธีแก้

## 2026-11-20 · ห้ามผมทับตา ขั้น 1: บันทึกผมในแถบเปลือกตาบน (ยังไม่ตัดสิน)

- **นโยบาย (ผู้ใช้ 11-20)** ผมยาวได้ แต่ห้ามทับตา รวมถึงแตะเปลือกตาบน
- **สิ่งที่แก้** [FaceSegmentation.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceSegmentation.kt) เพิ่ม `lidLeft/lidRight` = กล่องเหนือตาแต่ละข้าง กว้าง ±0.22 ระยะตา สูงจาก 0.20 ถึง 0.03 ระยะตาเหนือกลางตา บันทึกใน `segment_measure` เท่านั้น เพิ่ม unit test ยืนยันว่ายังไม่ใช้ตัดสิน
- **ตรวจแล้ว** unit test ผ่าน คอมไพล์ Release ผ่าน เล่น 35 ภาพบน Tecno ตรงรอบก่อน 35/35 ไม่มี error [replay.json](../build/eyelid-20261120/replay.json)
  - ผมในแถบเปลือกตา = 0.00 ทุกภาพ (แว่น ฮิญาบ หมวก เครา คิ้วดก) ยกเว้น hood_user_padded ตาขวา 0.14 — ดูภาพแล้วหน้าม้าลงมาถึงเปลือกตาจริง
- **ถ่ายจริงบน Tecno** 1200×1600 [log](../build/eyelid-20261120/live-logcat.txt) [ภาพ](../build/eyelid-20261120/saved/sheet.jpg)
  | แบบ | ผมแถบเปลือกตา ซ้าย/ขวา | ผมในลูกตา | ผลตอนนี้ |
  |---|---|---|---|
  | หน้าม้าแตะเปลือกตา 1 | 0.11 / 0.00 | 0.00 / 0.00 | บันทึกได้ ✗ |
  | หน้าม้าแตะเปลือกตา 2 | 0.05 / 0.12 | 0.00 / 0.02 | บันทึกได้ ✗ |
  | หน้าม้าแตะเปลือกตา 3 | 0.17 / 0.29 | 0.00 / 0.04 | บันทึกได้ ✗ |
  | ปัดผมขึ้น ×2 | 0.00 / 0.00 | 0.00 | บันทึกได้ ✓ |
  | ใส่แว่น | 0.00 / 0.00 | 0.00 | บันทึกได้ ✓ |
- **เกณฑ์ที่เสนอ** ผมในแถบเปลือกตาข้างใดข้างหนึ่ง ≥ 0.05 → "กรุณาปัดผมที่บังตาออก" (ภาพดีทั้งหมด 0.00, ภาพผมแตะเปลือกตาต่ำสุด 0.11) ผลที่จะเปลี่ยน: hood_user_padded จากบันทึกได้เป็นไม่ผ่าน (ตรงนโยบาย)
- **ข้อจำกัด** ข้อมูลผมแตะเปลือกตามาจากคนเดียว ทรงผมเดียว
- **ย้อนกลับ** `rollback/before-eyelid-hair-20261120/`

## 2026-11-20 · หน้าม้าปิดตาผ่านบน Tecno (กำลังหาสาเหตุ)

- **ที่เจอ** ภาพหน้าม้ายาวปิดตาเกือบหมด ถ่ายบน Tecno 09:31 แอปบันทึกได้ 720×918 [ภาพ](../build/tecno-20261120/hair/sheet.jpg) (ภาพซ้ายสุด) ตอนนั้นไม่ได้เปิดตัวบันทึก log
- **ลองแล้ว** เอาภาพที่บันทึกไว้ไปเล่นซ้ำ ใช้หาสาเหตุไม่ได้ ภาพถูกตัดและบีบอัดแล้ว แอปให้ไม่ผ่านเพราะ "ภาพไม่ชัด" ก่อนถึงด่านตรวจผม
- **error ที่เจอระหว่างทาง** bare_fringe ขึ้น `IllegalStateException: Check failed` 1 ครั้ง ในรอบที่ผู้ทดสอบเปิดแอปขึ้นมาระหว่างการทดสอบกำลังรัน รันซ้ำพร้อมเก็บ log เต็มแล้วไม่เกิด ผลตรงกับรอบแรก 35/35 [replay2.json](../build/tecno-20261120/hair/replay2.json) น่าจะเกิดจากเปิดแอปซ้อนกับการทดสอบ ยังไม่ยืนยัน
- **ถ่ายใหม่บน Tecno** [log](../build/tecno-20261120/bangs-live-logcat.txt) [ภาพรอบ 3](../build/tecno-20261120/bangs/r2.png)
  | รอบ | ผมในกรอบตา ซ้าย/ขวา (เกณฑ์ ≥ 0.12) | ผล |
  |---|---|---|
  | หน้าม้า 1 | 0.03 / 0.13 | ไม่ผ่าน "ปัดผมที่บังตา" ✓ |
  | หน้าม้า 2 | 0.00 / 0.15 | ไม่ผ่าน ✓ |
  | หน้าม้า 3 | 0.00 / 0.00 | บันทึกได้ 720×902 — ผมแตะขอบเปลือกตาบน คิ้วโดนบังหมด แต่เห็นตาดำทั้งสองข้าง |
  | ปัดผมขึ้น | 0.00 / 0.00 | บันทึกได้ 720×932 ✓ |
  - รอบ 1–2 ไม่ผ่านด้วยค่าเกินเกณฑ์เพียงเล็กน้อย
  - ตอนนี้แอปไม่ได้ตรวจคิ้ว ตรวจเฉพาะกรอบตา นโยบาย 11-12 ระบุตา จมูก ปาก แก้ม ไม่ได้ระบุคิ้ว
- **ต้องให้พี่ออฟตัดสิน** ต้องเห็นคิ้วด้วยไหม ถ้าต้อง เพิ่มกรอบคิ้วในตัวแยกส่วนได้

## 2026-11-20 · ศึกษา: เปลี่ยนเป็น Camera2 และ MediaPipe Face แทน ML Kit (พี่ออฟสั่ง ยังไม่แก้โค้ด)

- **พี่ออฟ (19 พ.ย. 18:33)** "Camera x จะเป็น high level กว่า มีปัญหาเรื่องการจัดการกล้อง ให้ใช้ camera 2" และ "ml kit // media pipe ควรเลือกอันใดอันหนึ่ง คิดว่า mediapipe face"
- **ขอบเขตในโค้ด**
  - CameraX อยู่ใน 12 ไฟล์ รวม 6,566 บรรทัด (ฝั่งมือ HandCameraPreview + HandFrameAnalyzer 4,369 บรรทัด)
  - ML Kit อยู่ใน 4 ไฟล์ รวม 661 บรรทัด ใช้: กรอบหน้า, trackingId, มุมหน้า X/Y/Z, ความน่าจะเป็นตาเปิด, จุดตา/แก้ม/จมูก/ปาก, เส้นรอบตา
- **MediaPipe Face Landmarker** (ตรวจจาก developers.google.com และ model card)
  - ให้จุดบนหน้า 478 จุด, blendshape 52 ค่า (มี eyeBlink), เมทริกซ์ท่าหน้า 4×4 ไม่มีกรอบหน้าและคะแนนโดยตรง
  - FaceMesh V2: Apache 2.0 (model card หน้า 1 "Licensed under Apache License, Version 2.0"), ฝึกด้วยภาพที่ได้รับความยินยอม, เหมาะกับกล้องหน้าระยะใกล้ ไม่เกิน 2 เมตร
  - ภายใน bundle มี BlazeFace short range + FaceMesh V2 + blendshape (สิทธิ์ของ blendshape ยังไม่ได้ยืนยัน)

## 2026-11-20 · เครื่องทดสอบที่ 2: Tecno Spark 40 5G — เล่นภาพ 35 ภาพ

- **เครื่อง** TECNO SPARK 40 5G (KM8n), MediaTek Dimensity 6300 (MT6835) 8 คอร์, RAM 8 GB + RAM เสมือน 8 GB (ผู้ทดสอบตั้ง 8+8), Android 15 / HiOS 15.1.2, จอ 720×1600, กล้องหลัง ID 0 (4096×3072, FULL) กล้องหน้า ID 1 (2592×1944, FULL), page size 4 KB, ติดตั้งแอปแบบ arm64-v8a (ครั้งแรกที่ทดสอบ ONNX Runtime/MediaPipe 64 บิตบนเครื่องจริง)
- **ผลเล่นภาพ** [replay.json](../build/tecno-20261120/replay.json)
  - ผลตัดสินและข้อความตรงกับ Redmi 9C 35/35
  - ภาพที่บันทึกได้ 20 ภาพ ขนาดเท่ากับบน Redmi (720×720 ถึง 1091×1641)
  - เวลา: บันทึกได้ 1.4–2.2 วินาที (มัธยฐาน 1.6) เทียบ Redmi 5.3–7.5 วินาที (มัธยฐาน 6.1) ไม่ผ่าน 0.1–1.5 วินาที
  - หน่วยความจำสูงสุด (VmHWM) 651 MB (Redmi แบบ 32 บิต 490 MB) เครื่องเหลือว่างต่ำสุด 3.3 GB [memory.txt](../build/tecno-20261120/memory.txt)
- **ที่เจอ: ระบบแช่แข็งโปรเซส** Android 15/HiOS แช่แข็งการทดสอบแบบเบื้องหลังหลังภาพแรก (ทุก thread อยู่ที่ `do_freezer_trap`) ทั้งที่ adb ต่ออยู่ พอผู้ทดสอบเปิดแอปบนจอ งานเดินต่อเอง ไม่ได้แก้การตั้งค่าเครื่อง ภาพที่โดนแช่แข็ง (bare_fringe) จึงมีเวลา 1,127 วินาที ไม่นับในค่าเวลา
  - การทดสอบเบื้องหลังบนเครื่องนี้ต้องเปิดแอปค้างบนจอไว้
  - ผู้ใช้จริง: ถ้าสลับแอประหว่างแอปตรวจภาพ การตรวจจะหยุดรอจนกลับมา ต้องลองตอนถ่ายจริง
- **ถ่ายจริงบน Tecno** [log](../build/tecno-20261120/live-logcat.txt) ภาพกล้อง 1200×1600
  - เลือกกล้อง: กล้องหน้า ID 1 (มีตัวเดียว 4.9 MP, FULL) เปิดได้ทุกครั้ง 4/4 ไม่มี CameraIssue รอบนี้ใช้แค่กล้องหน้า (หน้าและมือ) ยังไม่ได้ลองกล้องหลัง
  | แบบ | ผล | ขนาด / เวลา |
  |---|---|---|
  | หน้า แสงปกติ ×2 | บันทึกได้ ✓ | 720×932 / 4.0 วิ, 720×918 / 2.5 วิ |
  | มือขวา / มือซ้าย | บันทึกได้ ✓ | มือ 720×808 / 720×856, ฝ่ามือ 720×720 |
  | ย้อนแสงหลอดไฟ | ไม่ผ่าน "แสงด้านหลังแรงกว่าใบหน้า" ✓ (p90−p10 = 36) | 1.1 วิ |
  | ใต้ไฟ | ไม่ได้ถ่าย (ผู้ทดสอบบอกว่าเหมือนย้อนแสง) | – |
  | ตาอยู่ในเงา | ทดสอบไม่ได้ ห้องสว่างเกินไป ภาพที่ลองบันทึกได้ (720×985, 2.5 วิ) ตาผ่าน | – |
  | ใส่หมวก | ไม่ผ่าน "กรุณาปรับผ้าคลุม หมวก หรือผม ให้เห็นแก้มและกราม" | 2.1 วิ |
  | กด Home ระหว่างตรวจภาพ ×2 | ยกเลิกผลและลบไฟล์ (`cancelled ... files removed`) กลับมาแอปไม่ค้าง ✓ ต้องถ่ายใหม่ | – |
- **ยังต้องทำ** เกณฑ์ตาในเงา (0.30) ยังไม่ได้ยืนยันบนเครื่องจริง, กล้องหลังบน Tecno ยังไม่ได้ลอง

## 2026-11-19 · ด่านแสงที่ตาเทียบกับหน้าตัวเอง (ตา < 0.30 เท่าของหน้า)

- **สิ่งที่แก้** [FaceEyeQuality.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceEyeQuality.kt) `EYE_DARK_RATIO = 0.30` ตัดเกณฑ์ตา < 45 แบบตายตัวออก เพิ่ม unit test 2 ข้อใน [FaceEyeQualityTest](../app/src/test/java/com/example/facehandscanner/camera/FaceEyeQualityTest.kt)
- **ตรวจแล้ว** unit test ผ่าน คอมไพล์ Release ผ่าน เล่น 35 ภาพบน Redmi 9C [replay5.json](../build/face-light-20261119/replay5.json)
  - เทียบกับก่อนเปลี่ยนเกณฑ์แสงทั้งสองด่าน: ตรงเดิม 31/35
  - บันทึกได้เพิ่ม 3 ภาพผิวคล้ำ: 10019539 (720×958, 6.3 วินาที), 8265216 (737×1091, 6.1 วินาที), cap 31407392 (720×872, 5.3 วินาที)
  - beard 33628114 ยังไม่ผ่าน แต่เปลี่ยนเหตุเป็น "จมูกและปากไม่ชัด": FaceAttribNet ให้ค่าหน้ากาก 0.517 (เกินเกณฑ์ไม่แน่ใจ 0.50) เพราะหนวดเคราดำหนาปิดปาก ขณะที่ตัวแบ่งส่วนวัดปากเป็นผิวหน้า 1.00 → เป็นปัญหาเคราของเกณฑ์หน้ากาก ต้องศึกษาแยก
- **ยังต้องทำ** ถ่ายยืนยันบนเครื่องจริง

## 2026-11-19 · เปลี่ยนเกณฑ์แสงใบหน้าเป็นจุดสว่าง (p90) และ contrast

- **สิ่งที่แก้** [FaceLightingRules.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceLightingRules.kt)
  - มืดเกินไป: p90 ของหน้า < 110 (เลิกใช้ค่าเฉลี่ย 65 / มัธยฐาน 60 / พิกเซลมืด 0.45)
  - ย้อนแสง/แสงฟุ้ง: p90−p10 < 70 และพื้นหลังสว่างกว่าหน้า (แทนเกณฑ์ย้อนแสงเดิม)
  - สว่างเกินไปคงเดิม ใช้ทั้งพรีวิวและภาพถ่าย
  - [FaceLightingRulesTest](../app/src/test/java/com/example/facehandscanner/camera/FaceLightingRulesTest.kt) เขียนใหม่ด้วยค่าจริง 8 ข้อ
  - เทสต์เล่นภาพเก็บ `eye_exposure` เพิ่ม
- **ตรวจแล้ว** unit test ผ่าน คอมไพล์ Release ผ่าน เล่น 35 ภาพบน Redmi 9C [replay3.json](../build/face-light-20261119/replay3.json)
  - ตรงเดิม 31/35 ที่เปลี่ยน 4 ภาพเป็นภาพผิวคล้ำที่เคยไม่ผ่านเรื่องแสงทั้งหมด
  - beard 8265216 บันทึกได้แล้ว 737×1091, 6.8 วินาที
  - beard 33628114, 10019539, cap 31407392 ผ่านเรื่องแสงแล้ว แต่ไปไม่ผ่านด่าน "แสงส่องถึงดวงตา" [replay4.json](../build/face-light-20261119/replay4.json)
- **ด่านแสงที่ตา** [FaceEyeQuality.kt:102](../app/src/main/java/com/example/facehandscanner/camera/FaceEyeQuality.kt) ไม่ผ่านเมื่อตา < 45 และ < 0.45 เท่าของหน้า เป็น "ค่าทดลอง" ไม่มีหลักฐานที่มา
  - 3 ภาพที่ไม่ผ่าน: ตา/หน้า = 0.45, 0.36, 0.40 (ค่าตา 28–36) เปิดภาพดูแล้วเห็นตาชัด
  - ภาพที่ผ่าน: ตา/หน้าต่ำสุด 0.41 (ตา 46) และ 0.45 (ตา 44)
- **ยังต้องทำ** ปรับด่านแสงที่ตา (รออนุมัติ) และถ่ายยืนยันบนเครื่องจริง
- **ย้อนกลับ** `rollback/before-light-rule-20261119/`

## 2026-11-19 · เก็บค่า contrast/แสงจ้า และเสนอเกณฑ์แสงใหม่ (ยังไม่แก้เกณฑ์)

- **สิ่งที่แก้ (log เท่านั้น)** `FaceLightStudy` เพิ่ม p10, std และ backgroundGlareRatio (สัดส่วนพิกเซล ≥250 รอบหน้า) ผลตัดสินเหมือนเดิม: เล่น 35 ภาพตรงเดิม 35/35 [replay2.json](../build/face-light-20261119/replay2.json) unit test ผ่าน
- **ถ่ายจริงรอบ 2** Redmi 9C [log](../build/face-light-20261119/live2-logcat.txt) [ภาพ](../build/face-light-20261119/saved2/sheet.jpg)
  | แบบ | ผลตอนนี้ | p90−p10 | p90 | หน้าเฉลี่ย | พื้นหลัง |
  |---|---|---|---|---|---|
  | ย้อนแสงหลอดไฟ | บันทึกได้ ✗ | 45 | 124 | 100 | 126 |
  | ใต้ไฟ | บันทึกได้ ✗ | 50 | 107 | 81 | 112 |
  | ย้อนแสงหน้าต่าง | ถ่ายไม่ได้ ✓ | – | – | – | – |
  | ย้อนแสงไม่แรง | บันทึกได้ ✗ หน้ามัว | 54 | 129 | 97 | 131 |
  | แสงปกติ ×3 | บันทึกได้ ✓ | 103–121 | 171–193 | 123–136 | 142–164 |
- **เกณฑ์ที่เสนอ** (คำนวณกับข้อมูลทั้งหมดแล้ว)
  - มืดเกินไป: จุดสว่างของหน้า p90 < 110 (แทนค่าเฉลี่ย/มัธยฐาน/สัดส่วนพิกเซลมืด ซึ่งขึ้นกับสีผิว)
  - แสงฟุ้ง/ย้อนแสง: p90−p10 < 70 และพื้นหลังสว่างกว่าหน้า (แทนเกณฑ์ย้อนแสงเดิม)
  - ผล: ภาพผิวคล้ำ 4 ภาพผ่านเรื่องแสง, ภาพย้อนแสง/ใต้ไฟ 3 ภาพไม่ผ่าน, ภาพที่เคยผ่านยังผ่านทั้งหมด, พรีวิวแสงปกติยังผ่านทุกเฟรม
  - ข้อจำกัด: ภาพแสงไม่ดีจริงมีแค่ 3 ภาพจากเครื่องเดียว คนเดียว ยังต้องถ่ายยืนยันหลังแก้

## 2026-11-19 · เพิ่มโมเดลหามือในหน้าสัญญาอนุญาต และบันทึกค่าแสงแบบใหม่

- **หน้าสัญญาอนุญาต** เพิ่ม [hand_landmarker.json](../app/config/libraries/hand_landmarker.json) (MediaPipe Hand Landmarker, Apache 2.0 ตาม model card ของ Google หน้า 2 "Licensed under Apache License, Version 2.0") รายการเป็น 166 ตัว รอบแรกลืมโมเดลนี้ เจอตอนทำลิสต์ส่งพี่ออฟ
- **ค่าแสงสำหรับศึกษา (ไม่เปลี่ยนผลตัดสิน)** `FaceLightStudy` ใน [FaceLightMeter.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceLightMeter.kt) เพิ่ม p90, upperMedian, upperDarkRatio ลง log `jpeg_light` และ `preview_light` เพิ่ม [FaceLightStudyTest](../app/src/test/java/com/example/facehandscanner/camera/FaceLightStudyTest.kt)
- **ตรวจแล้ว** unit test ผ่าน คอมไพล์ Release ผ่าน ติดตั้งบน Redmi 9C แล้ว
- **พี่ออฟตอบ** "ต้อง run local ได้ เก็บข้อมูลบันทึกใน local ก่อน" ตอนนี้ไม่ต้องส่งรูปขึ้นเซิร์ฟเวอร์ ปิดเน็ตของแอปได้ (ยังไม่ได้ทำ รออนุมัติ)
- **ถ่ายจริง 4 แบบแสง** Redmi 9C กล้องหน้า 1200×1600 [log](../build/face-light-20261119/live-logcat.txt)
  | แบบ | ผล | mean | median | p90 | dark | พื้นหลัง |
  |---|---|---|---|---|---|---|
  | ปกติ | บันทึกได้ 720×852, 7.1 วินาที ✓ | 130 | 133 | 186 | 0.07 | 167 |
  | สลัว (2 ครั้ง) | ไม่ผ่านเพราะภาพไม่ชัด (แสงผ่าน) ✓ | 87–93 | 78–86 | 138–148 | 0.16–0.20 | 114 |
  | มืดจริง | ถ่ายไม่ได้ พรีวิวขึ้นมืดเกินไป/หาหน้าไม่เจอ ✓ | 6–57 (พรีวิว) | | 13–106 | 0.49–1.0 | |
  | ย้อนแสง (หลอดไฟด้านหลัง) | **บันทึกได้ 720×720, 6.2 วินาที ✗** หน้าซีดมัว ตาแทบไม่เห็น [ภาพ](../build/face-light-20261119/saved/backlit_face.png) | 101 | 96 | 127 | 0.00 | 130 |
  - กล้องปรับแสงให้หน้าสว่างขึ้นเองตอนย้อนแสง หน้าจึงไม่มืด เกณฑ์ที่ดูแค่ความสว่างเลยปล่อยผ่าน ปัญหาจริงคือแสงฟุ้งทำให้หน้าไม่มีความคมชัดของสี (contrast ต่ำ)
- **ยังต้องทำ** ต้องมีเกณฑ์ contrast/แสงฟุ้ง แยกจากเกณฑ์ความสว่าง และต้องไม่ทำให้ภาพผิวคล้ำหรือฮิญาบที่ดีไม่ผ่าน (เช่น hijab 34870036 p90 122 median 105 ก็ contrast ต่ำแต่ภาพดี) ต้องเก็บค่าเพิ่ม
- **ย้อนกลับ** `rollback/before-light-diagnostics-20261119/` และลบ `app/config/libraries/hand_landmarker.json`

## 2026-11-19 · ศึกษาเกณฑ์แสงกับคนผิวคล้ำ (ยังไม่แก้เกณฑ์)

- **สิ่งที่แก้ (เฉพาะเทสต์)** [FaceHeadCoverReplayDeviceTest.kt](../app/src/androidTestDebug/java/com/example/facehandscanner/camera/FaceHeadCoverReplayDeviceTest.kt) เก็บบรรทัด `jpeg_light` และ `jpeg_pose` ด้วย ไม่มีผลกับแอป
- **ผล** เล่น 35 ภาพบน Redmi 9C [replay.json](../build/face-light-20261119/replay.json) และคำนวณค่าทางเลือกบนคอมด้วยวงรีเดียวกัน [offline-light.json](../build/face-light-20261119/offline-light.json) (ค่าตรงกับเครื่องต่างกัน ≤ 0.5)
  - ภาพผิวคล้ำที่แสงดูพอ 4 ภาพไม่ผ่านเรื่องแสง: 33628114 (มืด, สัดส่วนพิกเซลมืด 0.46 เกิน 0.45), cap 31407392 (มืด, median 54 < 60), 10019539 และ 8265216 (ย้อนแสง, หน้าเฉลี่ย 81 / 76 < 95)
  - ไม่ใช่เพราะเครา: ตัดส่วนใต้จมูกออกแล้วสัดส่วนพิกเซลมืดยัง 0.32–0.75
  - ค่า p90 (จุดสว่างของหน้า) ของ 4 ภาพนี้ 127–163 อยู่ในช่วงเดียวกับภาพที่ผ่าน (122–240) จึงอาจใช้แยก "แสงน้อยจริง" กับ "ผิวคล้ำ" ได้ แต่ยังไม่มีภาพแสงน้อยจริงไว้เทียบ
- **ยังต้องทำ** เก็บค่าแสงแบบใหม่จากการถ่ายจริงในที่มืด/ย้อนแสง ก่อนเสนอเกณฑ์ใหม่

## 2026-11-19 · ทดสอบคนมีเครา 14 ภาพ (เล่นภาพบน Redmi 9C ไม่ได้แก้โค้ด)

- **ภาพ** 14 ภาพหน้าตรงจาก Pexels (Pexels License) กว้าง 1200 สูง 800–1800 ใช้ทดสอบภายในเท่านั้น [ที่มา](../build/beard-20261119/candidates/LICENSES.md) ทดสอบเสร็จลบออกจากโทรศัพท์แล้ว
- **ผล** [replay.json](../build/beard-20261119/replay.json) เครื่อง Redmi 9C (RAM 2.7 GB, Android 10)
  - ภาพชุดเดิม 21 ภาพ ผลตรงเดิม 21/21
  - ตัวแบ่งส่วนนับเคราเป็น "ผิวหน้า" ทุกภาพ ค่าผมในแก้ม/กราม/ปาก = 0.00 เกณฑ์ผม 45% จึงไม่เคยทำให้คนมีเคราไม่ผ่าน
  - บันทึกได้ 8/14 (เคราสั้น เคราเต็ม เคราแดง เครายาวสีขาว) ภาพ 720×720 ถึง 874×1276 ใช้เวลา 5.9–6.9 วินาที
  - ไม่ผ่าน 6/14 ด้วยเหตุอื่นที่ไม่ใช่เครา:
    | ภาพ | เหตุผล | ความเห็น |
    |---|---|---|
    | 2380795 | หน้าไม่ครบในกรอบ | ภาพแนวนอน ศีรษะชิดขอบบน ถูกต้อง |
    | 27552396 | ก้มหน้ามาก | ถูกต้องตามภาพ |
    | 11092039 | "ถ่ายทีละคน" | ภาพชิดหน้าจนศีรษะล้นกรอบ ไม่ผ่านถูก แต่ข้อความไม่ตรงสาเหตุ |
    | 33628114 | หน้ามืดเกินไป | **น่าสงสัย** ผิวคล้ำ เคราดำ แสงพอดูได้ |
    | 10019539, 8265216 | แสงด้านหลังแรงกว่าใบหน้า | **น่าสงสัย** ผิวคล้ำ พื้นหลังสว่าง |
- **สิ่งที่ต้องศึกษาต่อ** เกณฑ์แสง [FaceLightingRules.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceLightingRules.kt) เป็น "ค่าตั้งต้นสำหรับทดลอง" ทั้ง 3 ภาพที่ไม่ผ่านเรื่องแสงเป็นคนผิวคล้ำ อาจทำให้คนผิวคล้ำหรือเคราดำไม่ผ่านง่ายเกินไป ต้องเก็บค่าแสงจริงก่อนตัดสิน

## 2026-11-19 · หน้าแสดงสัญญาอนุญาตโอเพนซอร์ส (AboutLibraries 14.1.0)

- **สิ่งที่แก้**
  - เพิ่มปลั๊กอิน `com.mikepenz.aboutlibraries.plugin.android` และ `aboutlibraries-compose-m3` 14.1.0 (Apache 2.0) ใน [libs.versions.toml](../gradle/libs.versions.toml) และ [app/build.gradle.kts](../app/build.gradle.kts) ตั้ง `offlineMode = true` จึงไม่ต่อเน็ตทั้งตอน build และตอนเปิดหน้า
    - ไม่ใช้ 15.x เพราะต้องการ Compose 1.12 / Kotlin 2.4 (โปรเจกต์ใช้ Compose 1.10.4 / Kotlin 2.2.10)
  - [app/config/](../app/config/) เพิ่มโมเดล 2 ตัว (FaceAttribNet BSD-3, MediaPipe Selfie Multiclass Apache 2.0) และข้อความสัญญาฉบับเต็มที่โหมดออฟไลน์ไม่ใส่ให้: Apache 2.0 (จาก Guava jar), MIT, BSD-3, ONNX Runtime, Protocol Buffers, libyuv (ตรวจกับต้นฉบับแล้ว)
  - [OpenSourceLicences.kt](../app/src/main/java/com/example/facehandscanner/ui/OpenSourceLicences.kt) หน้าเต็มจอ และปุ่ม "สัญญาอนุญาตโอเพนซอร์ส" ท้ายหน้าแรกใน [MainActivity.kt](../app/src/main/java/com/example/facehandscanner/MainActivity.kt)
- **ตรวจแล้ว**
  - unit test ผ่าน คอมไพล์ Release ผ่าน ติดตั้งบน Redmi 9C แล้ว
  - รายการมี 165 ตัว = ไลบรารีเดิม 161 + AboutLibraries 2 + โมเดล 2 ทุกตัวมีชื่อสัญญาอนุญาต
  - ที่ยังเป็นลิงก์ไม่มีข้อความเต็ม: ML Kit Terms of Service, Android SDK License (เป็นข้อตกลงของ Google ไม่ใช่ประกาศโอเพนซอร์ส) และ GPL2+CPE ของ checker-compat-qual (ใช้คู่กับ MIT ซึ่งมีข้อความแล้ว)
  - ขนาดที่เพิ่ม: ไลบรารีประมาณ 0.24 MB (ก่อนบีบอัด) + ข้อมูลรายการ 15 KB (บีบอัดแล้ว)
- **ยืนยันบนเครื่องจริงแล้ว** ผู้ทดสอบเปิดดูบน Redmi 9C: ปุ่ม รายการ ข้อความสัญญา FaceAttribNet และปุ่มปิดทำงานถูกต้อง
- **ย้อนกลับ** `rollback/before-licence-screen-20261119/` แล้วลบ `app/config/` และ `OpenSourceLicences.kt`

## 2026-11-18 · ตัด YOLO ออก ใช้กรอบหน้าขยายเป็นกรอบศีรษะ (แบบ A')

- **สิ่งที่แก้**
  - [FaceAccessoryClassifier.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceAccessoryClassifier.kt) ไม่โหลด YOLO แล้ว กรอบศีรษะ = กรอบหน้า ML Kit ขยาย ซ้าย/ขวา 0.15 บน 0.38 ล่าง 0.06 (ค่าเดิมของ `FaceHeadGeometry` ที่เป็นกรอบค้นหาและกรอบนำบนจออยู่แล้ว ครอบกว่าค่า 0.33 ที่ศึกษาไว้) กรอบนี้ต้องอยู่ในภาพทั้งหมด
  - [FaceCropRules.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceCropRules.kt) กรอบศีรษะต้องอยู่ในส่วนที่เห็นบนจอ ส่วนขอบเพิ่ม 10–12% ถ้าล้นจอให้ตัดชิดขอบแทนการไม่ผ่าน
  - ลบ `yolomit_t_wholebody28_1x3x480x640.onnx` (7.8 MB), `FaceHeadDetection.kt`, test ของมัน, HEAD_DETECTOR_NOTICE, SGC_LICENSE, YOLOMIT_LICENSE และ trace ศึกษา `head_box` ตอนนี้แอปมีโมเดลแค่ FaceAttribNet + ตัวแบ่งส่วน MediaPipe
- **ตรวจแล้ว** unit test ผ่านทั้งหมด คอมไพล์ Release ผ่าน เล่นภาพ 21 ภาพบน Redmi 9C [ผล](../build/remove-yolo-20261118/replay.json)
  - ผลตัดสินและข้อความตรงเดิม 21/21
  - ภาพที่บันทึกได้เร็วขึ้น: 6.0–7.7 วินาที (เดิม 7.2–8.5)
  - ภาพหน้าที่บันทึกมีที่ว่างเหนือศีรษะเพิ่มเล็กน้อย เช่น 720×840 → 720×930, ใหญ่สุด 1091×1641 (ไม่เกิน 1920)
- **ถ่ายจริง** Redmi 9C (Helio G35 / mt6765, RAM 3 GB, Android 10) กล้องหน้า ภาพเต็ม 1200×1600 [log](../build/remove-yolo-20261118/live-logcat.txt) [ภาพที่บันทึก](../build/remove-yolo-20261118/saved/)
  | แบบ | ผล | ภาพที่บันทึก | เวลาตรวจ+บันทึก |
  |---|---|---|---|
  | หน้าเปล่า | บันทึกได้ ✓ ศีรษะครบ มีที่ว่างเหนือผม | 720×837 | 6.5 วินาที |
  | ผ้าขนหนูคลุมศีรษะ | บันทึกได้ ✓ ผ้าคลุมครบไม่โดนตัด | 720×932 | 6.1 วินาที |
  | หน้ากากจริง | ไม่ผ่าน ✓ "กรุณาถอดหน้ากากแล้วถ่ายใหม่" (FaceAttribNet mask 0.9995) | – | 5.4 วินาที |
  - ไม่มี crash หรือ error ใน log
- **ยังต้องทำ** ยังไม่ได้ทดสอบบนเครื่อง RAM 2 GB จริง
- **ย้อนกลับ** `rollback/before-remove-yolo-20261118/` (โค้ด, test และไฟล์โมเดล)

## 2026-11-18 · ตัด HHC, MWC และ sgc ออก ใช้ค่าหน้ากากของ FaceAttribNet แทน และเก็บข้อมูลกรอบศีรษะเพื่อแทน YOLO

- **สิ่งที่แก้**
  - [FaceAccessoryClassifier.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceAccessoryClassifier.kt) ไม่โหลด HHC (หมวก) และ MWC (หน้ากาก) แล้ว
    - คะแนนหมวกเป็น 0 เสมอ เพราะหมวกไม่ใช่เหตุผลให้ไม่ผ่านตั้งแต่ 11-13
    - หน้ากากใช้ค่า mask ของ FaceAttribNet แทน เกณฑ์เดิม 0.50/0.65 รอบยืนยันใช้กรอบหน้า 2 กรอบ
  - ลบ `hhc_is_l_48x48.onnx`, `mwc_l_48x48.onnx`, `sgc_is_s_48x48.onnx` และไฟล์สิทธิ์ของ HHC/MWC (รวม 6.9 MB)
  - ปรับ notice ของ YOLO และ FaceAttribNet ให้ตรงกับที่ใช้จริง
  - เพิ่ม trace `head_box` สำหรับการศึกษาเท่านั้น ไม่ใช้ตัดสิน: กรอบหน้า ML Kit, กรอบศีรษะ YOLO และขอบเขตจากตัวแบ่งส่วน
- **หลักฐานที่ใช้ตัดสิน** ถ่ายจริงวันนี้ ผ้าปิดจมูกและปาก: MWC 0.03 พลาด, FaceAttribNet 1.00 จับได้ ภาพอื่น 10 ภาพทั้งสองตัว ≤ 0.0001 ภาพเล่นซ้ำ 21 ภาพ MWC 0.000 ทุกภาพ
- **ตรวจแล้ว** unit test ผ่าน 487 ข้อ คอมไพล์ Release ผ่าน เล่นภาพ 21 ภาพบน Redmi 9C [ผล](../build/remove-hhc-mwc-20261118/replay.json)
  - ผลตัดสินตรงเดิม 21/21
  - ข้อความเปลี่ยน 1 ภาพ: `synthetic_bare_mouth_covered` ยังไม่ผ่าน แต่เปลี่ยนจาก "ยังเห็นจมูกหรือปากไม่ชัด" เป็น "กรุณาถอดหน้ากากแล้วถ่ายใหม่"
  - ภาพที่บันทึกได้เร็วขึ้น 0–1.6 วินาที (7.2–8.5 วินาที จากเดิม 8.2–8.9)
- **ศึกษากรอบศีรษะแทน YOLO** [ข้อมูล](../build/remove-hhc-mwc-20261118/replay-headbox.json) (11 ภาพที่ไปถึงขั้นนี้)
  - กรอบ YOLO เทียบกับกรอบหน้า ML Kit ยื่นออก: ซ้าย 0–0.14, บน 0.08–0.32, ขวา −0.09–0.15, ล่าง 0.02–0.06 (สัดส่วนของความกว้าง/สูงของหน้า)
  - ถ้าขยายกรอบหน้าคงที่ (ซ้าย/ขวา 0.15, บน 0.33, ล่าง 0.06): ครอบกรอบ YOLO ได้ทั้ง 11 ภาพ และอยู่ในภาพทั้ง 11 ภาพ แต่ถ้าเติมขอบ 10% แบบเดิม จะล้นภาพ 4 ภาพ (ฮิญาบที่ถ่ายชิด)
  - ใช้ขอบเขตจากตัวแบ่งส่วนแทนไม่ได้ เพราะผ้าคลุมถูกนับเป็นเสื้อผ้า กรอบจึงเล็กกว่าศีรษะจริงในภาพฮิญาบ
- **ยังต้องทำ** ถ่ายหน้ากากจริงซ้ำหลังตัด MWC และตัดสินใจเรื่องแทน YOLO
- **ย้อนกลับ** `rollback/before-remove-hhc-mwc-20261118/` (โค้ดและไฟล์โมเดล)

## 2026-11-18 · เกณฑ์ผ้าบังแก้ม/กรามแยกจากผม (ผ้า+เครื่องประดับ > 0.30)

- **สิ่งที่แก้** [FaceSegmentation.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceSegmentation.kt) `CLOTH_COVER_MAX = 0.30`
  - กล่องแก้มหรือกรามใดมีผ้า+เครื่องประดับเกิน 0.30 ถือว่า OUTLINE
  - ผมยังใช้เกณฑ์รวมเดิม 0.45 เพื่อไม่ให้คนมีเคราไม่ผ่านง่ายขึ้น
  - log `segment_measure` เพิ่มค่า `clothCoverMax`
- **ที่มาของเกณฑ์** ภาพที่ควรผ่านทั้งหมด (หน้าเปล่า 3, ฮิญาบ 5, ฮู้ด 1 จากการเล่นภาพ และถ่ายจริง 4 ภาพ) มีผ้าในกล่องแก้มหรือกรามสูงสุด 0.18 (ฮู้ด) ส่วนผ้าปิดแก้มจริงวัดได้ 0.50 ทุกภาพที่วัดไม่มีผมในกล่องแก้มหรือกรามเลย
- **ตรวจแล้ว**
  - unit test ผ่าน 487 ข้อ เพิ่ม [FaceSegmentRulesTest](../app/src/test/java/com/example/facehandscanner/camera/FaceSegmentRulesTest.kt) 6 ข้อ ใช้ค่าจริงทั้งหมด
  - คอมไพล์ Release ผ่าน
  - เล่นภาพเดิม 21 ภาพบน Redmi 9C ผลตรงเดิม 21/21 [ผล](../build/cloth-cover-20261118/replay.json)
- **ถ่ายจริง** [log](../build/cloth-cover-20261118/live-logcat.txt)
  | แบบ | ผล | ผ้าในกล่องแก้ม |
  |---|---|---|
  | ผ้าปิดแก้มประมาณครึ่ง | ไม่ผ่าน ✓ | 0.35 (เกณฑ์เดิม 0.45 จะผ่าน) |
  | ผ้าคลุมศีรษะลงมาแนบขอบหน้า (ตั้งใจให้เป็นผ้าบัง 1 ใน 3) | บันทึกได้ | 0.14 |
  | หน้าเปล่า | บันทึกได้ ✓ ไฟล์ 720×781 | 0.00 |
  - แบบที่ 2: ภาพที่บันทึกได้ ([ภาพ](../build/cloth-cover-20261118/saved/pair.jpg) ขวา) ผ้าอยู่แค่ตามขอบหน้า แก้มยังเห็นเกือบทั้งหมด ลักษณะเหมือนฮู้ดหรือฮิญาบ ตามนโยบาย 11-12 ภาพนี้ควรผ่าน ค่า 0.14 ก็ใกล้กับฮู้ดในชุดทดสอบ (0.14) จึงแยกด้วยเกณฑ์ไม่ได้ และไม่ควรแยก
- **ถ่ายเพิ่ม 15:32–15:33**
  - ผ้าพาดทับแก้มด้านหน้า: ไม่ผ่าน ✓ ผ้าในกล่องแก้มและกรามซ้าย 0.73
  - ผ้าแถบแคบที่ขอบแก้ม: บันทึกได้ ไฟล์ 720×788 ผ้าในกล่องแก้ม 0.11 ภาพ ([ภาพ](../build/cloth-cover-20261118/saved/strip_e9b01568.jpg)) เป็นผ้าคลุมแบบฮิญาบ ทับขอบแก้มด้านนอกเป็นแถบบาง แก้มยังเห็นเกือบทั้งหมด ถือว่าผ่านตามนโยบาย 11-12
- **ยังต้องยืนยัน** ผู้ทดสอบคนเดียว และยังไม่มีภาพคนมีเครา
- **ย้อนกลับ** `rollback/before-cloth-cover-rule-20261118/FaceSegmentation.kt` (ส่วน FaceAccessoryClassifier.kt แก้แค่ข้อความ log)

## 2026-11-18 · ถ่ายจริงกับตัวแบ่งส่วนใบหน้าตัวใหม่ (ผมบังตา) และวัดหน่วยความจำตอนถ่าย

- **ไม่ได้แก้โค้ด** ถ่ายจริงบน Redmi 9C (Helio G35, Android 10 แบบ 32 บิต, RAM 2.7 GB, กล้องหน้า ภาพ 1600×1200) [log](../build/live-segment-20261118/live-logcat.txt) · [หน่วยความจำ](../build/live-segment-20261118/memory.csv)
  | แบบ | ผล | ผมในกล่องตา ซ้าย/ขวา (เกณฑ์ ≥ 0.12) | ไฟล์ | เวลาตั้งแต่ชัตเตอร์ |
  |---|---|---|---|---|
  | หน้าเปล่า | บันทึก ✓ | 0.00 / 0.00 | 720×830 | 8.7 วินาที |
  | ผมปิดตาข้างเดียว | ไม่ผ่าน "ปัดผมที่บังตาออก" ✓ | 0.00 / 0.38 | – | 7.4 วินาที |
  | หน้าม้าปิดตา | ไม่ผ่าน "ปัดผมที่บังตาออก" ✓ | 0.55 / 0.43 | – | 8.6 วินาที |
  | ใส่แว่นใส | บันทึก ✓ | 0.00 / 0.00 | 720×760 | 7.5 วินาที |
  | มือปิดแก้ม | ไม่ผ่าน "นำมือออกจากบริเวณใบหน้า" ✓ | – (ตัวตรวจมือตัดสินก่อน) | – | 2.6 วินาที |
  - ผมบังตาวัดได้ 0.38–0.55 ห่างจากเกณฑ์ 0.12 มาก ภาพที่ผ่านวัดได้ 0.00
  - ผิวหน้าในกล่องจมูกและปากของภาพที่ผ่าน 0.98–1.00 (เกณฑ์ ≥ 0.50)
- **หน่วยความจำตอนถ่ายจริง** สูงสุดของโปรเซส 491 MB (เล่น JPEG ชุดเดิม 490 MB) หน่วยความจำว่างในเครื่องต่ำสุด 641 MB
- **รอบเพิ่ม ผ้าปิดหน้า (14:11–14:13)**
  | แบบ | ผล | ค่าที่วัด | เวลา |
  |---|---|---|---|
  | ผ้าปิดแก้ม (ครั้งแรก มือติดในภาพ) | ไม่ผ่าน "นำมือออก" | – ตัวตรวจมือตัดสินก่อน | 2.4 วินาที |
  | ผ้าปิดแก้มซ้าย | ไม่ผ่าน "ให้เห็นแก้มและกรามทั้งสองข้าง" ✓ | ผ้าในกล่องแก้มซ้าย 0.50 กรามซ้าย 0.48 (เกณฑ์ > 0.45) | 7.0 วินาที |
  | ผ้าปิดจมูกและปาก | ไม่ผ่าน "เปิดให้เห็นจมูกและปากครบ" ✓ | ผิวหน้าในกล่องปาก 0.00 จมูก 0.39 (เกณฑ์ ≥ 0.50) | 7.1 วินาที |
  - ผ้าปิดแก้มวัดได้ 0.50 เกินเกณฑ์ 0.45 ไม่มาก ถ้าผ้าบังแก้มน้อยกว่าครึ่งกล่อง ภาพจะผ่าน ฝั่งภาพที่ผ่านยังห่างเกณฑ์มาก (หน้าเปล่า ฮิญาบ และฮู้ด สูงสุด 0.18)
  - หน่วยความจำสูงสุดยัง 491 MB หน่วยความจำว่างในเครื่องต่ำสุด 496 MB
- **ยังต้องยืนยัน** มีผู้ทดสอบคนเดียว ผ้าที่บังแก้มน้อยกว่าครึ่งยังไม่มีภาพจริง

## 2026-11-18 · ตรวจภาพค้าง (กล้องหยุดส่งภาพโดยไม่มีข้อผิดพลาด)

- **สิ่งที่แก้**
  - [CameraFrameClock.kt](../app/src/main/java/com/example/facehandscanner/core/CameraFrameClock.kt) นับภาพที่กล้องส่งออกมาจริง ไม่ได้นับจากผลวิเคราะห์ภาพ เครื่องช้าจึงไม่ถูกเข้าใจผิดว่าค้าง
  - [CameraFrameTap.kt](../app/src/main/java/com/example/facehandscanner/core/CameraFrameTap.kt) ต่อเข้ากับพรีวิวหน้าใบหน้า ส่วนหน้าฝ่ามือใช้ callback เดิมที่มีอยู่
  - ภาพไม่มาเกิน 3 วินาที หรือเปิดกล้องแล้ว 6 วินาทียังไม่มีภาพแรก แอปแจ้งว่า "กล้องไม่ส่งภาพ ลองสลับกล้อง หรือรีสตาร์ทเครื่อง"
  - ไม่ตรวจตอนแอปถูกพับ ตอนรอแอปอื่นคืนกล้อง และตอนถ่ายหรือตรวจภาพ
- **เกณฑ์มาจากค่าที่วัด** ([CameraIssueDeviceTest#measureNormalFrameGaps](../app/src/androidTestDebug/java/com/example/facehandscanner/camera/CameraIssueDeviceTest.kt), [ผล](../build/camera-issues-20261117/frame-gaps-normal.json))
  - Redmi 9C กล้องหน้า 25 fps ช่องว่างนานสุด 263 ms ภาพแรกมาหลังผูกกล้อง 2.4 วินาที
  - กล้องหลัง 10 fps ช่องว่างนานสุด 163 ms ภาพแรก 1.2 วินาที
- **ตรวจแล้ว**
  - unit test ผ่าน 481 ข้อ คอมไพล์ Release ผ่าน
  - ใช้งานจริงบน Redmi 9C: ถ่ายหน้า 2 ครั้ง บันทึกได้ทั้งคู่ พับแอปแล้วกลับมา ถ่ายฝ่ามือขวา 1 ครั้ง บันทึกได้ (`hand_captures/right_44fae97c…jpg` เวลา 10:56) ไม่มีการเตือนภาพค้างผิด และไม่มี CameraIssue ใน log [log](../build/camera-stall-20261118/live-logcat.txt)
  - log รอบนี้ไม่ได้เก็บแท็กการถ่ายฝ่ามือ จึงยืนยันการถ่ายฝ่ามือจากไฟล์ในเครื่องแทน
- **ยังต้องยืนยัน**
  - ทำให้กล้องค้างจริงบนเครื่องไม่ได้ ส่วนที่แจ้งเตือนจึงยืนยันด้วย unit test
  - ยังไม่ได้วัดในที่มืดมาก
- **ย้อนกลับ** `rollback/before-camera-stall-20261118/` แล้วลบ `CameraFrameClock.kt`, `CameraFrameTap.kt` และเทสต์ที่เพิ่ม

## 2026-11-18 · แจ้งเตือนทุกกรณีกล้องผิดพลาด ทั้งตอนเปิด ระหว่างใช้ และตอนถ่าย

- **ที่มา** พี่ออฟให้ handle แจ้งเตือนทั้งหมด เดิมแอปรู้แค่ตอนเปิดกล้อง ถ้ากล้องหลุดหลังเปิด จอจะค้างโดยไม่มีข้อความ
- **สิ่งที่แก้**
  - [CameraIssue.kt](../app/src/main/java/com/example/facehandscanner/core/CameraIssue.kt) แปลง CameraState error ทุกรหัส (1–8) และ ImageCaptureException เป็นข้อความไทย
  - [CameraCore.kt](../app/src/main/java/com/example/facehandscanner/CameraCore.kt) ดูสถานะกล้องตลอดรอบ
  - หน้าใบหน้าและฝ่ามือแสดงข้อความตามสาเหตุ:
    - แอปอื่นใช้กล้อง: หยุดถ่ายอัตโนมัติ แสดง "กำลังรอ" แล้วทำงานต่อเองเมื่อกล้องว่าง
    - กล้องพังหรือถูกนโยบายปิด: ปิดกล้องแล้วบอกให้สลับกล้องหรือรีสตาร์ทเครื่อง
    - ไม่มีกล้องด้านนี้: บอกให้สลับกล้อง
- **ตรวจแล้ว**
  - unit test ผ่าน 475 ข้อ คอมไพล์ Release ผ่าน
  - Redmi 9C ไม่มีเมนูแบ่งจอ (ดูจากคลิปผู้ทดสอบ [ภาพรวมคลิป](../build/camera-issues-20261117/clip-frames/sheet.jpg)) จึงใช้เทสต์ [CameraIssueDeviceTest](../app/src/androidTestDebug/java/com/example/facehandscanner/camera/CameraIssueDeviceTest.kt) แทน: เปิดกล้องผ่าน CameraCore ตัวจริง แล้วให้เทสต์เปิดกล้องตัวเดียวกันแย่ง
  - ผล: ผ่านทั้งกล้องหน้า (ID 1) และกล้องหลัง (ID 0) แจ้ง "กำลังรอ" (รหัส 2 กล้องถูกใช้อยู่) ทันทีที่ถูกแย่ง และแจ้ง "กลับมาแล้ว" ภายในประมาณ 1.2 วินาที [ผล](../build/camera-issues-20261117/camera-issue.json)
- **ยังต้องยืนยัน**
  - ในเทสต์ ตัวแย่งอยู่โปรเซสเดียวกับแอป จึงมีสิทธิ์เท่ากัน CameraX เลยดึงกล้องคืนได้เองใน 1 วินาที กรณีแอปอื่นที่สิทธิ์สูงกว่าและถือกล้องนานยังไม่ได้ทดสอบบนเครื่องจริง
  - ข้อความบนจอยืนยันด้วย unit test กับการอ่านโค้ด ยังไม่เห็นบนจอจริง
  - ข้อผิดพลาดร้ายแรง (กล้องพัง ถูกนโยบายปิด) ทำให้เกิดบนเครื่องจริงไม่ได้
  - ยังไม่ได้ทำการตรวจภาพค้าง
- **ย้อนกลับ** `rollback/before-camera-issues-20261117/` แล้วลบ `CameraIssue.kt` กับเทสต์ที่เพิ่ม

## 2026-11-17 · แอปเลือกกล้องหลักเองแทนการให้ระบบเลือก

- **สิ่งที่แก้** กล้องทั้งหน้าและมือเปิดผ่าน [CameraCore.kt](../app/src/main/java/com/example/facehandscanner/CameraCore.kt) ตอนนี้แอปเลือกกล้องในทิศที่ต้องการเองตามกฎใน [CameraChoice.kt](../app/src/main/java/com/example/facehandscanner/core/CameraChoice.kt)
  1. ภาพใหญ่สุด
  2. กล้องเดี่ยวก่อนกล้องรวมที่สลับเลนส์เอง
  3. ระดับฮาร์ดแวร์สูงกว่า
  4. ID เลขน้อยกว่า
  - ถ้าอ่านข้อมูลกล้องไม่ได้ ใช้ตัวที่ระบบเลือกแบบเดิม
  - บันทึก log `CameraChoice` ว่าเครื่องมีกล้องอะไร เลือกตัวไหน และเปิดได้ตัวไหน
- **ตรวจแล้ว** unit test ผ่าน 466 ข้อ (รวม [CameraChoiceRulesTest](../app/src/test/java/com/example/facehandscanner/core/CameraChoiceRulesTest.kt) ที่ใช้ค่าจริงของ Redmi 9C) คอมไพล์ Release ผ่าน ติดตั้งบน Redmi 9C แล้ว
- **ผลเปิดกล้องจริงบน Redmi 9C** ใบหน้ากล้องหน้าเลือก ID 1 กล้องหลังเลือก ID 0 จาก 4 ตัว (0, 20, 22, 61) ฝ่ามือเลือก ID 1 ทุกครั้งเปิดได้ตรงกับที่เลือก ภาพถ่ายยังเป็น 1600×1200 เท่าเดิม ไม่มีแอปเด้ง [log](../build/camera-selection-20261117/live-camera-choice.txt)
- **ยังต้องยืนยัน** เครื่องที่มีกล้องหลายตัวแบบอื่นยังไม่มีเครื่องทดสอบ
- **ย้อนกลับ** `rollback/before-camera-choice-20261117/CameraCore.kt` แล้วลบ `CameraChoice.kt` และเทสต์ของมัน

## 2026-11-17 · ทดสอบเลือกกล้องตาม ID: CameraX เทียบ Camera2 และวัดหน่วยความจำหลังเปลี่ยนตัวแบ่งส่วน

- **ที่มา** พี่ออฟเห็นว่า CameraX อาจระบุกล้องไม่ได้ ให้ลอง Camera2
- **สิ่งที่เพิ่ม** เทสต์ [CameraSelectionDeviceTest.kt](../app/src/androidTestDebug/java/com/example/facehandscanner/camera/CameraSelectionDeviceTest.kt) อยู่ใน androidTestDebug ไม่อยู่ในแอปที่ส่งลูกค้า และไม่แก้โค้ดแอป
  - ฝั่ง Camera2 เปิดกล้องทุก ID ด้วย `CameraManager.openCamera`
  - ฝั่ง CameraX เลือก ID ด้วย `addCameraFilter` + `Camera2CameraInfo` แล้วถ่ายภาพในหน่วยความจำ 1 ใบ
  - กล้องรวมหลายเลนส์ลอง `setPhysicalCameraId` ด้วย
- **ผลบน Redmi 9C** (Android 10 แบบ 32 บิต, RAM 2.7 GB, CameraX 1.5.3) [ผล](../build/camera-selection-20261117/camera-selection.json)
  | ID | กล้อง | Camera2 เปิด | CameraX เปิด ID ตรงและถ่ายได้ |
  |---|---|---|---|
  | 0 | หลังหลัก 3.43 mm, LEVEL_3 | ได้ | ได้ 2448×3264 |
  | 1 | หน้า 2.23 mm, LEVEL_3 | ได้ | ได้ 1200×1600 |
  | 20 | หลัง 1.94 mm, LIMITED | ได้ | ได้ 1080×1440 |
  | 22 | หลัง 1.94 mm, LEVEL_3 | ได้ | ได้ 1080×1440 |
  | 61 | หลังแบบรวม (0 + 20), FULL | ได้ | ได้ 2448×3264 |
  - Camera2 และ CameraX เห็นกล้องชุดเดียวกัน 5 ตัว และ CameraX เปิดได้ตรง ID ทุกตัว
  - `setPhysicalCameraId` กับ ID 61 ผูกได้ทั้งเลนส์ 0 และ 20 แต่ภาพออกมา 2448×3264 เท่ากันทั้งคู่ จึงยังยืนยันไม่ได้ว่าภาพมาจากเลนส์ที่เลือกจริง
- **หน่วยความจำ** เล่น JPEG ใบหน้าชุดเดิม 5 ภาพ ผลตรง 5/5 หน่วยความจำสูงสุดของโปรเซส 490 MB (รอบ 9 พ.ย. 480 MB) หน่วยความจำว่างในเครื่องต่ำสุด 831 MB เวลา 6.6–10.9 วินาที [ผล](../build/memory-20261117/face-gate.json)
- **วิธีที่แอปเลือกกล้องตอนนี้** (`requireLensFacing` อย่างเดียว) บนเครื่องนี้เปิดกล้องหลัง ID 0 (หลังหลัก) และกล้องหน้า ID 1 แต่เป็นผลของเครื่องนี้เท่านั้น เครื่องอื่นอาจได้เลนส์รองหรือกล้องรวม
- **ยังต้องยืนยัน** ยังไม่ได้วัดหน่วยความจำตอนถ่ายสด และยังไม่เคยทดสอบเครื่อง RAM 2 GB

## 2026-11-17 · เปลี่ยนตัวแบ่งส่วนใบหน้าเป็น MediaPipe SelfieMulticlass (Apache 2.0)

- **สิ่งที่แก้** ตัดตัวแบ่งส่วนใบหน้าเดิม (`face_hat_parsing.onnx` ฝึกจาก CelebAMask-HQ ห้ามใช้เชิงพาณิชย์) ออกจากแอป แล้วใช้ `selfie_multiclass_256x256.tflite` แทน
  - ที่มาของโมเดล: Apache 2.0, SHA-256 `c6748b12…`, ที่มาอยู่ใน `assets/face_accessories/SELFIE_MULTICLASS_NOTICE.md`
  - รันผ่าน MediaPipe ImageSegmenter ที่มีในแอปอยู่แล้ว ([FaceSegmentation.kt](../app/src/main/java/com/example/facehandscanner/camera/FaceSegmentation.kt))
  - วัดสัดส่วนผม ผิวหน้า เสื้อผ้า และเครื่องประดับ ในกล่องตา จมูก ปาก แก้ม และกราม
  - เกณฑ์ใหม่:
    | ตรวจ | เกณฑ์ |
    |---|---|
    | ผิวหน้าในกล่องจมูกและปาก | อย่างน้อย 0.50 |
    | ผ้า ผม หรือเครื่องประดับทับแก้ม | ไม่เกิน 0.45 ต่อข้าง |
    | ผ้า ผม หรือเครื่องประดับทับกราม | ไม่เกิน 0.45 ต่อข้าง |
    | ผมในบริเวณตา | ถ้าตั้งแต่ 0.12 ขึ้นไป ถือว่าผมบังตา |
  - แว่นตายืนยันจากคะแนนแว่นของ FaceAttribNet อย่างเดียว เพราะโมเดลใหม่ไม่มีป้ายแว่น
- **ทดสอบบน Redmi 9C**
  - unit test ผ่าน ชุดภาพใบหน้าเดิม (`FaceJpegRegressionDeviceTest`) ผ่าน
  - ภาพผ้าคลุม 21 ภาพให้ผลเหมือนเดิมทุกภาพ ([ผล](../build/model-swap-20261117/replay-switched.json))
    - บันทึกได้: ฮิญาบ 5 ภาพ ฮู้ด 1 ภาพ หน้าเปล่า 3 ภาพ
    - ไม่ผ่าน: ภาพที่ทำผ้าทับแก้มหรือปากขึ้นเองทั้ง 3 ภาพ
    - กล่องดำทับแก้มที่ตัวเดิมตรวจไม่เจอ ตอนนี้ขึ้น "ปรับผ้าคลุม" ถูกต้อง
  - ค่าที่วัดเทียบกับตัวเดิมอยู่ใน `replay-shadow.json`
- **เวลา** ตัวแบ่งส่วนใหม่ใช้ 2.2–2.6 วินาที (ตัวเดิม 2.3–2.7) ตรวจทั้งภาพ 7.6–10.7 วินาที ใกล้เดิม จึงยังไม่เร็วขึ้น
- **ยังต้องทำ**
  - ถ่ายจริง โดยเฉพาะผมบังตา ซึ่งยังไม่มีภาพทดสอบกับโมเดลใหม่
  - ตัด HHC, MWC และ YOLO เพื่อให้เร็วขึ้น
  - ลบ faceocc ในแอปรุ่น debug
  - เพิ่มหน้าประกาศสิทธิ์ในแอป
- **สำเนาก่อนแก้** `rollback/before-segmenter-shadow-20261117/` และ `rollback/before-segmenter-switch-20261117/`

## 2026-11-17 · เกณฑ์สิทธิ์ใช้งาน: ต้องใช้เชิงพาณิชย์ได้

- **ผู้ใช้ตัดสิน** ตัวที่ใช้ได้คือตัวที่สิทธิ์อนุญาตให้ใช้เชิงพาณิชย์
  - ML Kit และ MediaPipe Tasks ใช้ต่อได้ โดยแจ้งพี่ออฟเรื่องข้อมูลที่ SDK ส่งให้ Google
- **แผนเหลือขั้นเดียว** เปลี่ยนตัวแบ่งส่วนใบหน้าที่ฝึกจาก CelebAMask-HQ เป็น SelfieMulticlass (Apache 2.0) และตัด HHC, MWC, YOLO ออกได้ ([รายละเอียด](face/MODEL_LICENSE_AUDIT_2026-11-13.md))
- **ยังไม่ได้แก้โค้ด** รอผู้ใช้อนุมัติ

## 2026-11-13 · ต้องใช้เชิงพาณิชย์ได้และไม่กระทบองค์กร: ตรวจ SDK ของ Google

- **ผล** ML Kit และ MediaPipe Tasks ส่งข้อมูลการใช้งานไปที่ Google
  - MediaPipe Terms กำหนดให้ผู้ทำแอปต้องขอความยินยอมจากผู้ใช้
  - MediaPipe ไม่มีทางปิดอย่างเป็นทางการ (issue 6291)
- **ส่วนที่ไม่มีภาระ** ไฟล์โมเดลของ MediaPipe เป็น Apache 2.0 (ตรวจจาก model card ของ Google) และ ONNX Runtime ไม่เก็บข้อมูลนอก Windows
- **แผน** ใช้ไฟล์โมเดล Apache 2.0 รันเองบน ONNX Runtime 3 ขั้น ได้แก่ ตัวแบ่งส่วน, ML Kit และมือ ([รายละเอียด](face/MODEL_LICENSE_AUDIT_2026-11-13.md))
- **ยังไม่ได้แก้โค้ด** รอผู้ใช้อนุมัติแผน

## 2026-11-13 · ตรวจสิทธิ์ใช้งานโมเดลทั้งหมดในแอป

- **กติกาใหม่จากผู้ใช้** ห้ามใช้ของที่เสียเงินหรือติดเรื่องสิทธิ์ใช้งาน
- **ผล** ตัวแบ่งส่วนใบหน้า (`face_hat_parsing.onnx`) ติดสิทธิ์ เพราะฝึกจาก CelebAMask-HQ ที่ใช้ได้เฉพาะงานวิจัยไม่ใช่เชิงพาณิชย์ โมเดลอื่นมีสถานะดังนี้
  - ใช้ได้: FaceAttribNet (BSD-3) และ MediaPipe hand (Apache 2.0 ตรวจจาก model card ของ Google)
  - ไม่ทราบว่าฝึกจากข้อมูลอะไร: HHC, MWC และ YOLO หาศีรษะ
  - ไม่มีโค้ดเรียกใช้แล้ว: `sgc_is_s_48x48.onnx`
- **ทางเลือกที่แนะนำ** เปลี่ยนเป็น MediaPipe SelfieMulticlass (Apache 2.0) แล้วตัด HHC, MWC และ YOLO ออก รายละเอียดอยู่ใน [MODEL_LICENSE_AUDIT_2026-11-13.md](face/MODEL_LICENSE_AUDIT_2026-11-13.md)
- **ยังไม่ได้แก้โค้ด** รอผู้ใช้อนุมัติ และรอผู้ใช้ตัดสินว่า ML Kit (ฟรี ตามเงื่อนไขของ Google) ยอมรับได้หรือไม่

## 2026-11-13 · ตรวจความถูกต้องของสรุปถึงพี่ออฟ

- **แก้ 2 จุดใน** [POFF_SUMMARY_2026-11-13.md](project/POFF_SUMMARY_2026-11-13.md)
  - ขนาดกล้อง: เปลี่ยนจาก "ไม่เกิน 1920" เป็น "ขอ 1920×1440 ถ้าไม่มีจะเลือกขนาดที่เล็กกว่าที่ใกล้ที่สุด" ตามเอกสาร CameraX ไฟล์ที่บันทึกถูกตรวจซ้ำว่าไม่เกิน 1920
  - ฮิญาบก่อนแก้: 4 ภาพตกกฎผ้าคลุม ส่วนอีก 1 ภาพตกเพราะที่ว่างเหนือหัวไม่พอ ไม่ได้ตกกฎผ้าคลุมทั้ง 5 ภาพ (`replay-baseline.json`)
- **พบเพิ่ม** ชุดข้อมูล CelebAMask-HQ ที่ใช้ฝึกตัวแบ่งส่วนภาพอนุญาตเฉพาะงานวิจัยที่ไม่ใช่เชิงพาณิชย์ จึงใส่เป็นข้อจำกัดในสรุปแล้ว
- **ตรวจลิงก์ ref ทั้งหมดเปิดได้และตรงกับที่อ้าง**
  - CameraX ResolutionStrategy
  - gov.uk และคู่มือ ICAO ของลัตเวีย: ผ้าคลุมทางศาสนาใส่ได้ถ้าไม่บังหน้า
  - CelebAMask-HQ และ Pexels License
- **ตรวจตัวเลขกับ log** ขนาดภาพ เวลา และหน้าม้าบังคิ้ว 98% ตรงกับ log

## 2026-11-13 · สรุปงานทั้งวันถึงพี่ออฟ

- **สิ่งที่ทำ** เขียน [POFF_SUMMARY_2026-11-13.md](project/POFF_SUMMARY_2026-11-13.md) มีข้อความพร้อมส่ง และรายละเอียดทั้ง 5 งาน
  - แต่ละงานมีที่มา ref โค้ดพร้อมเลขบรรทัด ไฟล์หลักฐานใน `build/` ref ภายนอก และสำเนาก่อนแก้
- **ตรวจ** ตัวเลขขนาดภาพและเวลาตรงกับ log ถ่ายจริงและไฟล์ผลรันภาพบนมือถือ

## 2026-11-13 · ศึกษาการหาภาพเพิ่มเพื่อยืนยันเกณฑ์ผ้าคลุม

- **ผล** จุดที่ห่างจากเกณฑ์น้อยที่สุดในภาพที่ผ่านแล้วมี 2 จุด
  - ปากของภาพฮิญาบสีขาว 0.15 (เกณฑ์ขั้นต่ำ 0.08)
  - ผ้าทับกรามของฮู้ด 0.20 (เกณฑ์สูงสุด 0.35)
- **ความเสี่ยงที่ยังไม่ได้ทดสอบ** ตัวแบ่งส่วนภาพไม่มีป้ายหนวดเครา เคราอาจถูกนับเป็นผมที่ทับกราม และคนมีเคราอาจไม่ผ่านโดยไม่ควร
- **แผน** ถ่ายจริงเพิ่ม และใช้ภาพ Pexels อีก 24 ภาพ รายชื่ออยู่ใน `build/head-cover-20261113/more-samples-candidates.md` ยังไม่ได้ดาวน์โหลด รอผู้ใช้อนุมัติ
- **ไม่ใช้ชุดข้อมูลวิจัย**
  - FaceOcc และ RealOcc สร้างจากชุดเดียวกับที่ใช้ฝึกตัวแบ่งส่วนภาพ ผลจะดีเกินจริง
  - COFW ยังหาเงื่อนไขการใช้งานที่ชัดเจนไม่ได้

## 2026-11-13 · ข้อความแสงน้อยและย้อนแสงบอกให้เอาผ้าหรือมือที่ปิดหน้าออก

- **สิ่งที่แก้** ผ้าปิดปากทำให้ค่าความสว่างของหน้าเหมือนตอนแสงน้อย (หน้าเฉลี่ย 60–67, ส่วนมืด 63–68%) แอปแยกสองกรณีนี้ไม่ได้ จึงเติมคำแนะนำให้ข้อความทั้งสอง (`FaceLightingRules.kt`, `FaceGuidancePresenter.kt`)
  - ข้อความเต็ม: ต่อท้ายว่า "หากมีผ้าหรือมือปิดหน้า ให้เอาออก"
  - ข้อความสั้นบนพรีวิว: "แสงน้อย หรือมีสิ่งปิดหน้า" และ "แสงย้อน หรือมีสิ่งปิดหน้า"
  - เกณฑ์แสงไม่เปลี่ยน สำเนาก่อนแก้อยู่ที่ `rollback/before-light-cover-hint-20261113/`
- **ทดสอบ** unit test ผ่าน 460 ข้อ ติดตั้งลงมือถือ Redmi 9C แล้ว
- **ถ่ายจริง Redmi 9C** เอาผ้าปิดปาก ผู้ใช้เห็น "แสงย้อน หรือมีสิ่งปิดหน้า" และกล้องไม่ถ่าย ตรงตามที่ตั้งใจ
- **ยังต้องทำ** ตอนผ้าปิดปาก เฟรมพรีวิวประมาณ 70% ขึ้น "ยังไม่พบใบหน้า" ซึ่งไม่ได้แก้ในรอบนี้

## 2026-11-13 · ผ้าคลุม หมวก ฮู้ด ผ่านได้ถ้าเห็นหน้าครบ ถ่ายจริงผ่าน

- **สิ่งที่แก้** หมวก ฮู้ด หรือผ้าคลุมจะไม่ทำให้ไม่ผ่านอีก แอปตรวจแทนว่าเห็นจมูก ปาก แก้ม และกรามครบหรือไม่ (`camera/FaceVisibilityRules.kt`) โดยใช้ตัวแบ่งส่วนภาพเดิม
  - จมูกหรือปากไม่ชัด: `LOWER_FACE_COVERED`
  - ผ้าหรือผมทับแก้มหรือกราม: `FACE_OUTLINE_COVERED`
  - วัดไม่ได้: `FACE_VISIBILITY_UNKNOWN`
  - กฎที่เอาออก: `HEAD_COVER_CONFIRMED/UNCERTAIN`, `HEAD_UNCERTAIN`, `HEAD_COVER_HOOD`, `COVER_UNCERTAIN`
  - หน้ากาก แว่นดำ ผมบังตา และแสงยังตรวจเหมือนเดิม
  - สำเนาก่อนแก้อยู่ที่ `rollback/before-head-cover-visibility-20261113/`
- **ทดสอบด้วยภาพบนมือถือ** unit test ผ่าน 460 ข้อ ชุดภาพใบหน้าเดิมผ่าน ใช้ 7.7–9.0 วินาทีต่อภาพ ([ผล](../build/head-cover-20261113/replay-final.json))
  - บันทึกได้: ฮิญาบที่เห็นหน้าครบ 5 ภาพ (มีลิขสิทธิ์ใช้ทดสอบ ดู `build/head-cover-20261113/candidates/LICENSES.md`), ฮู้ด และหน้าเปล่า 3 ภาพ
  - ไม่ผ่านตามที่ตั้งใจ: ภาพที่ทำผ้าทับแก้มหรือปากขึ้นเอง
- **ถ่ายจริง Redmi 9C** (Helio G35, Android 10 แบบ 32 บิต, RAM 2.7 GB, ภาพถ่าย 1600×1200) log อยู่ที่ `build/head-cover-20261113/live-logcat.txt`
  - หน้าเปล่า: บันทึกได้ 2 ครั้ง ไฟล์ 720×830 และ 720×842 ใช้ 10.3 วินาที (ครั้งแรกหลังเปิดแอป) และ 8.5 วินาที
  - ฮู้ด: บันทึกได้ ไฟล์ 720×884 ใช้ 8.5 วินาที
  - ผ้าทับแก้ม: ไม่ผ่าน ผ้าทับแก้มขวา 99% (เกณฑ์ 45%) ขึ้น "กรุณาปรับผ้าคลุม หมวก หรือผม…" ใช้ 7.5 วินาที
  - ภาพเพิ่ม 1 ครั้ง: บันทึกได้ 720×789 ใช้ 8.5 วินาที ผ้าทับแก้มขวา 26% ยังต่ำกว่าเกณฑ์
  - ผ้าปิดปาก: กล้องไม่ยอมถ่ายตั้งแต่หน้าจอพรีวิว ส่วนใหญ่จับหน้าไม่ได้ ที่เหลือขึ้นว่าแสงน้อยหรือย้อนแสง จึงไม่มีภาพบันทึก
- **ยังต้องทำ**
  - ข้อความตอนปิดปากเป็นเรื่องแสง ไม่ได้บอกให้เปิดปาก
  - เกณฑ์ยังตั้งจากภาพจำนวนน้อย
  - ผ้าที่ตัวแบ่งส่วนภาพไม่มองว่าเป็นผ้าอาจหลุดการตรวจ
  - รอพี่ออฟตอบว่า max 1920 ใช้กับภาพจากกล้องด้วยหรือไม่

## 2026-11-13 · ศึกษางานผ้าคลุม หมวก และฮู้ด

- **ผล** ตอนนี้แอปปฏิเสธผ้าคลุมจาก 4 จุด (`HEAD_COVER_CONFIRMED/UNCERTAIN`, `HEAD_UNCERTAIN`, `HEAD_COVER_HOOD`, `HAIR_FACE_EDGE`) ฮิญาบที่เห็นหน้าครบจึงน่าจะไม่ผ่าน แต่ยังไม่ได้ทดสอบกับภาพจริง ทางที่แนะนำคือเปลี่ยนไปตรวจว่าเห็นตา จมูก ปาก แก้มครบไหม โดยใช้ตัวแบ่งส่วนภาพเดิม [เอกสาร](face/HEAD_COVER_BRIEF_2026-11-13.md)
- **ยังไม่ได้แก้โค้ด** รอคำตอบพี่ออฟ 3 ข้อ ได้แก่ หมวกและฮู้ดธรรมดาใช้กติกาเดียวกันไหม ต้องเห็นขอบหน้าทั้งสองข้างไหม และใช้ภาพจาก Pexels หรือ Wikimedia ทดสอบได้ไหม ตรวจเอกสาร ICAO ต้นฉบับไม่ได้ จึงใช้กฎพาสปอร์ตของสหราชอาณาจักรเป็น ref หลัก

## 2026-11-13 · เอากฎ "ผมบังคิ้ว" (HAIR_BROW) ออก

- **สิ่งที่แก้** หน้าม้าบังคิ้วผ่านได้ถ้าเห็นตา จมูก ปาก ตามที่พี่ออฟยืนยันเมื่อ 2026-11-12 แอปยังวัดว่าผมบังคิ้วแค่ไหนและเก็บไว้ใน log แต่ไม่ใช้ตัดสินแล้ว ผมบังตายังไม่ผ่านด้วยกฎ `EYE_HAIR` ส่วนกฎหมวก ฮู้ด ผ้าคลุม และผมบังข้างแก้มยังเหมือนเดิม (`FaceHairCoverRules.kt`) สำเนาก่อนแก้อยู่ที่ `rollback/before-hair-brow-20261113/`
- **ทดสอบ** unit test ผ่าน 462 ข้อ ชุดภาพใบหน้าเดิมบนมือถือผ่านทั้งหมด `clear_glasses_3caef308` ที่มีหน้าม้าบังคิ้วข้างหนึ่งตอนนี้บันทึกได้ [ผล](../build/image-size-20261113/face-regression-no-hair-brow.json)
- **ถ่ายจริง Redmi 9C** หน้าม้าบังคิ้ว (คิ้วขวามองไม่เห็นเลย มีผมบัง 98%) บันทึกได้ ไฟล์ 720×781 ส่วนผมบังตาไม่ผ่าน ขึ้นข้อความ "กรุณาปัดผมที่บังตาออก แล้วถ่ายใหม่" ผลตรงตามนโยบาย log อยู่ที่ `build/image-size-20261113/live-logcat-widened.txt`
- **ยังต้องทำ** ฮิญาบ หมวก และฮู้ดที่เห็นหน้าครบต้องผ่าน แต่ตอนนี้กฎ `HEAD_COVER_HOOD` และ `HAIR_FACE_EDGE` ยังไม่ให้ผ่าน ต้องศึกษาและทดสอบกับภาพจริงที่มีสิทธิ์ใช้ก่อน

## 2026-11-13 · ขยายกรอบครอปให้ไฟล์ถึง 720 ถ่ายจริงผ่าน

- **สิ่งที่แก้** ไฟล์ใบหน้า มือ และฝ่ามือ ถ้าครอปแล้วด้านไหนไม่ถึง 720 จะขยายกรอบครอปรอบหน้าหรือมือจนได้ 720 โดยไม่ขยายภาพ ถ้าชิดขอบจะเลื่อนกรอบเข้ามาในภาพ (`CaptureSizePolicy.widenCrop`, `FaceCaptureProcessor.kt`, `PalmImageCropper.kt`) ไฟล์ที่ยาวเกิน 1920 ไม่ผ่าน เอาการให้ขยับเข้าใกล้ (closerScale) ออก ขั้นต่ำใบหน้ากลับเป็น 0.60 ของกรอบ ขั้นต่ำมือเป็น 0.50 ของด้านสั้น (เดิม 0.35) สำเนาก่อนแก้อยู่ที่ `rollback/before-image-size-20261113/before-crop-expand/`
- **ทดสอบ** unit test ผ่าน 462 ข้อ ชุดภาพใบหน้าเดิมบนมือถือผ่านทั้งหมด normal57 บันทึกได้ 720×840 (เดิม 596×840) [ผล](../build/image-size-20261113/face-regression-widened.json)
- **ถ่ายจริง Redmi 9C** (Helio G35, Android 10 แบบ 32 บิต, RAM 2.7 GB, ภาพถ่าย 1600×1200 ทั้งหน้าและมือ)
  - ใบหน้า: บันทึกได้ 3 จาก 4 ครั้ง ไฟล์ 720×773, 720×781, 720×811 (ครอปเดิม 568–583 กว้าง) ใช้เวลา 7.4–7.9 วินาทีต่อภาพ อีก 1 ครั้งไม่ผ่านเพราะกฎ "ผมบังคิ้ว" ซึ่งเป็นกฎเดิมที่ต้องเอาออกในงานถัดไป
  - มือขวาและมือซ้าย: บันทึกได้ทั้งสองข้าง ไฟล์มือ 720×860 และ 720×870 ไฟล์ฝ่ามือ 720×720 ทั้งคู่ ตรวจไฟล์และบันทึกใช้ประมาณ 3.3 วินาที
  - log อยู่ที่ `build/image-size-20261113/live-logcat-widened.txt`
- **ยังต้องทำ** ส่งสรุปให้พี่ออฟ ยังต้องถามว่า max 1920 ใช้กับภาพจากกล้องด้วยหรือไม่ ถ้าไม่ใช้ จะถ่ายภาพใหญ่ขึ้นเพื่อให้ได้รายละเอียดจริงมากขึ้น งานถัดไปคือเอากฎ `HAIR_BROW` ออกตามนโยบายผ้าคลุมศีรษะ

## 2026-11-13 · ใส่เกณฑ์ขนาดภาพ 720/1920 และผลถ่ายจริงบน Redmi 9C

- **สิ่งที่แก้** เพิ่ม `core/CaptureSizePolicy.kt` ให้กล้องหน้าและกล้องมือขอขนาด 1920×1440 (4:3) ไฟล์ใบหน้า มือ และฝ่ามือต้องมีด้านสั้นอย่างน้อย 720 โดยไม่ขยายภาพ ถ้ากล้องเล็กกว่าที่ขอ ขนาดขั้นต่ำของหน้าและมือในกรอบจะเพิ่มตาม (closerScale) โหมดมือล็อกไว้ที่ 4:3 สำเนาก่อนแก้อยู่ที่ `rollback/before-image-size-20261113/`
- **บั๊กที่แก้ระหว่างทดสอบ** ขั้นต่ำด้านสูงของใบหน้า (0.72 เมื่อ closerScale=1.2) ทำให้ไม่มีขนาดหน้าที่ผ่านเลย จึงขึ้น "ขยับเข้า/ขยับออก" สลับกัน ตอนนี้ขั้นต่ำด้านสูงคิดจากด้านกว้าง และเพิ่ม test ไว้กันปัญหานี้เกิดซ้ำ
- **ทดสอบ** unit test ผ่าน 461 ข้อ บนมือถือ ชุดภาพใบหน้าเดิมผ่าน แต่ normal57 ต้องคาดผลใหม่: ครอปได้ 596×840 จึงถูกปฏิเสธเพราะเล็กเกินไปอย่างเดียว ชุดทดสอบมือข้ามไปเพราะภาพชุดเดิมไม่อยู่ในเครื่องแล้ว
- **ถ่ายจริง (Redmi 9C, 32 บิต, RAM 2.7 GB) ไม่ผ่าน** กล้องหน้าและกล้องหลังของเครื่องนี้ไม่มีขนาด 1920×1440 จึงได้ 1600×1200
  - ใบหน้า: ถ่าย 3 ครั้ง หน้ากว้าง 0.83–0.86 ของกรอบ (เกือบถึงขั้นสูงสุด 0.86) แต่ไฟล์ครอปได้แค่ 594–622 กว้าง ต้องใช้ 720 ทั้ง 3 ครั้งรอ 7.2–9.1 วินาทีแล้วถูกปฏิเสธ
  - มือ: มือเต็มกรอบได้สูงสุดประมาณ 0.72 ของด้านสั้น แต่ขั้นต่ำคือ 0.78
  - log อยู่ที่ `build/image-size-20261113/live-logcat.txt` และ `face-regression-latest.json`
- **ข้อสรุป** การให้ขยับเข้าใกล้อย่างเดียวไม่พอ แม้กล้องจะได้ 1920×1440 หน้าก็ยังต้องเต็มกรอบพอดีจึงจะถึง 720 ต้องตัดสินใจทางแก้ก่อน: (B) ถ่ายที่ขนาดใหญ่กว่าแล้วย่อเหลือ 1920 หรือ (C) ขยายขอบไฟล์ครอปให้ถึง 720 โดยไม่ขยายภาพ

## 2026-11-13 · เอกสารศึกษางานขนาดภาพ

- **ผล** คำนวณจากไฟล์จริง ถ้าใช้ภาพถ่าย 1920×1440 ใบหน้าต้องใหญ่ขึ้น 3–7% และฝ่ามือต้องใหญ่ขึ้น 9–27% ไฟล์จึงจะมีด้านสั้นถึง 720 ถ้าใช้ 1600×1200 ใบหน้าต้องใหญ่ขึ้น 23–28% ส่วนแบบ 16:9 (1920×1080) มือต้องใหญ่ขึ้น 46–69% เสนอทางเลือก A คือวัดขนาดไฟล์ครอปจริงแล้วแนะนำให้ขยับเข้าใกล้ [เอกสาร](project/IMAGE_SIZE_BRIEF_2026-11-13.md)
- **ยังไม่ได้แก้โค้ด** มีคำถามสำหรับพี่ออฟ 2 ข้อ ได้แก่ กล้องที่ด้านสั้นไม่ถึง 720 และล็อกโหมดฝ่ามือเป็น 4:3 ยังต้องดูขนาดจริงของภาพถ่ายฝ่ามือจาก log

## 2026-11-12 · พี่ออฟยืนยันขนาดไฟล์และหน้าม้า

- **คำตอบ (15:27)** "ใช่ครับ" ทั้ง 3 ข้อ (1) ไฟล์ใบหน้าที่บันทึกต้องมีด้านสั้นอย่างน้อย 720 (ตอนนี้ประมาณ 580×820) (2) หน้าม้าบังหน้าผากหรือคิ้วได้ถ้าเห็นตา จมูก ปาก ครบ แต่ถ้าบังตาให้ไม่ผ่านและแจ้งให้ปัดผม จึงต้องเอากฎ `HAIR_BROW` ออก (3) เกณฑ์ 720–1920 ใช้กับไฟล์ฝ่ามือด้วย
- **ผลต่อแผน** ถ้าลดภาพถ่ายฝ่ามือเป็น 1920 อย่างเดียว ไฟล์ฝ่ามือจะเหลือประมาณ 600×710 จึงต้องทำให้มือใหญ่ขึ้นในภาพด้วย เรื่องขนาดภาพของใบหน้าและฝ่ามือจึงรวมเป็นงานเดียว

## 2026-11-12 · ตัดสินเรื่องแสงน้อยและการทดสอบฮิญาบ

- **แสงน้อย** ผู้ใช้ตัดสินว่าไม่ใช้หน้าจอเป็นไฟ ถ้าแสงไม่ถึง ให้ผู้ใช้หาแสงเพิ่มเท่านั้น ข้อนี้จึงถูกตัดออกจากแผน "ทุกเครื่องถ่ายผ่าน"
- **ทดสอบฮิญาบ** ใช้ภาพแทนการหาคนจริง โดยเล่นภาพผ่านขั้นตรวจของแอปบนมือถือแบบเดียวกับชุดทดสอบเดิม ต้องเป็นภาพคนจริงที่มีสิทธิ์ใช้ ภาพที่ AI สร้างใช้ทดลองเบื้องต้นได้เท่านั้น

## 2026-11-12 · คำตอบจากพี่ออฟก่อนเริ่มแก้

- **คำตอบ (13:57)** "ขอให้เห็นหน้า / หน้าผากคิ้ว เป็นไปได้ / หน้าม้า / minimum 720 / max 1920 / face standard 720 - 1920 อยู่ใน range นี้ถือว่าใช้ได้ / เครื่อง 32 bit น่าจะตีไม่ให้ใช้เลย แต่ dev ไปก่อน / เดวได้เครื่องใหม่ก่อน เดวค่อยเทสจากเครื่องนั้น / ภาพจริงๆ ต้องส่งต่อ แต่เซฟไว้ก่อน"
- **ผลต่อแผน** ผ้าคลุม หมวก และฮู้ด ให้ผ่านถ้าเห็นหน้า ส่วนหน้าผากและคิ้วให้เห็นถ้าทำได้ แต่ไม่บังคับ ขนาดภาพใบหน้าต้องอยู่ในช่วง 720–1920 ภาพถ่ายใบหน้า 1600×1200 อยู่ในช่วงแล้ว แต่ภาพถ่ายฝ่ามือ 2560 เกิน และภาพใบหน้าที่ครอปแล้ว (กว้างประมาณ 580) อาจต่ำกว่า 720 เครื่อง 32 บิตน่าจะไม่รองรับ แต่พัฒนาต่อบน Redmi 9C ไปก่อน แล้วค่อยทดสอบบนเครื่องใหม่ ภาพตอนนี้บันทึกในเครื่องก่อน แล้วค่อยส่งต่อภายหลัง
- **ยังไม่ชัด** เป้าหมายความเร็ว (ข้อ 6 ยังไม่ได้ตอบ), 720/1920 หมายถึงด้านสั้นหรือด้านยาว และใช้กับภาพถ่ายหรือไฟล์ครอป, กรณีหน้าม้าให้ผ่านหรือไม่

## 2026-11-12 · พี่ออฟบอกว่าตรวจใบหน้าหลังถ่ายนานเกินไป

- **ข้อมูล** ผู้ใช้ถามพี่ออฟเรื่องความเร็ว พี่ตอบว่า 7–11 วินาทีบนเครื่องทดสอบนานเกินไป ยังไม่ได้ตัวเลขเป้าหมาย เวลาที่วัดได้บนเครื่องทดสอบ ได้แก่ ตัวตรวจศีรษะประมาณ 1.4 วินาที, ตัวแบ่งส่วนภาพประมาณ 2.4 วินาที, ตรวจสิ่งปิดบังรวมประมาณ 5.1 วินาที และรวมตั้งแต่ได้ภาพจนตัดสินผลประมาณ 7.1 วินาที (Logcat 9 พ.ย. 17:40 และ 10 พ.ย. 18:53)
- **ต่อไป** ทำเอกสารศึกษาวิธีลดเวลา เสนอผู้ใช้และพี่ออฟก่อนแก้โค้ด

## 2026-11-12 · พี่ออฟให้ผู้สวมฮิญาบถ่ายผ่าน

- **การตัดสิน** ผู้ใช้คุยกับพี่ออฟแล้ว พี่ให้ผู้สวมฮิญาบถ่ายผ่าน เพราะแอปรองรับผู้ใช้หลายกลุ่ม แทนข้อกำหนดเมื่อ 9 พ.ย. ที่ให้ถอดสิ่งคลุมศีรษะทุกแบบ แนวทางใหม่บันทึกไว้ใน [เงื่อนไขใบหน้า](face/FACE_REQUIREMENTS_2026-11-06.md)
- **ผลต่อโค้ด** ยังไม่ได้แก้ กฎปัจจุบันที่น่าจะปฏิเสธผู้สวมฮิญาบ ได้แก่ `HEAD_COVER_CONFIRMED` และ `HEAD_COVER_UNCERTAIN` (ป้ายหมวกหรือ HHC), `HEAD_COVER_HOOD` (ผ้ารอบหน้าลงถึงขอบล่างและไม่เห็นหู) และอาจรวม `HAIR_FACE_EDGE` กับ `HAIR_BROW` ถ้าผ้าคลุมถูกติดป้ายเป็นผม ต้องทำเอกสารศึกษาและให้ผู้ใช้อนุมัติก่อน

## 2026-11-11 · สรุปงานศึกษาส่งพี่ออฟ

- **งาน** รวมงานศึกษาวันนี้ (ขอบเขตงาน, ข้อกำหนดภาพ, กล้องหลายรุ่น) เป็นข้อความ 3 ส่วน ส่วนละไม่เกิน 1,000 ตัวอักษร พร้อมคำถามและ ref ทั้งลิงก์และตำแหน่งโค้ด [ข้อความ](project/POFF_SUMMARY_2026-11-11.md)

## 2026-11-11 · รวบรวมข้อกำหนดภาพจากมาตรฐานและบริการทั่วไป

- **ผล** ใบหน้า: ISO/IEC 39794-5 กำหนด IED ≥ 90 px, best practice 120–240 px, Azure แนะนำใบหน้า ≥ 200 px และ IED ≥ 100 px, AWS ใบหน้า ≥ 50 px ภาพของแอปมี IED ประมาณ 170 px และหน้ากว้างประมาณ 280 px จึงผ่านขั้นต่ำทั้งหมด สัดส่วนภาพครอป 0.69–0.73 อาจแคบกว่าช่วง 74–80% ที่ ICAO แนะนำ ซึ่งยังต้องยืนยันจากเอกสาร ฝ่ามือ: งานแบบไม่สัมผัสด้วยมือถือใช้ประมาณ 75–200 ppi ภาพของแอปประมาณ 103–133 ppi โดยสมมติว่าระยะข้อนิ้วชี้ถึงก้อยคือ 7–8 cm ETDA ฉบับปรับปรุง 2569 กำหนดว่าถ้าใช้ข้อมูลบัตรประชาชน ต้องเทียบใบหน้าผ่านบริการของกรมการปกครอง [เอกสาร](project/IMAGE_REQUIREMENTS_REFERENCE_2026-11-11.md)
- **ขอบเขต** ไม่ใช่ข้อกำหนดของระบบปลายทางจริง เป็นค่าตั้งต้นสำหรับคุยกับพี่ออฟ ตัวเลข ICAO และ ETDA มาจากข้อความย่อในผลค้นหา ยังไม่ได้เปิดอ่าน PDF ฉบับเต็ม

## 2026-11-11 · เตรียมเอกสารศึกษาขั้นที่ 5 กล้องหลายรุ่น

- **งาน** ทำ [เอกสารศึกษา](project/CAMERA_MATRIX_BRIEF_2026-11-11.md) ที่มีสิ่งที่พบในโค้ด ทางเลือก A ตรวจขนาดใบหน้าขั้นต่ำ, B เลือกกล้องหลักให้ชัดเจน, C รวมนโยบายความละเอียดตามระดับเครื่อง พร้อม ref ภายนอกและตำแหน่งโค้ด ยังไม่ได้แก้โค้ด
- **ผู้ใช้ตัดสิน** โหมดใบหน้าต้องรองรับกล้องหลัง และภาพจากกล้องหน้าที่บันทึกแบบไม่กลับด้านใช้ต่อได้ ยังเหลือคำถามสำหรับพี่ออฟเรื่องขนาดใบหน้าขั้นต่ำ และขนาดหรือสัดส่วนภาพที่ส่งออก

## 2026-11-11 · รอเครื่อง 64 บิต และเตรียมเอกสารศึกษาก่อนทำงาน

- **การตัดสิน** ทีมจะหาเครื่อง 64 บิตมาให้ทดสอบ ระหว่างนี้พัฒนาโค้ดต่อ ส่วนเรื่องจะไม่รองรับเครื่อง 32 บิตยังรอพี่ออฟตัดสิน [เอกสารศึกษาเรื่องเครื่องทดสอบ](project/DEVICE_TESTING_BRIEF_2026-11-11.md)
- **วิธีทำงาน** ก่อนเริ่มงานแต่ละเรื่อง ให้เตรียมเอกสารศึกษาที่มีทางเลือก โอกาสที่แต่ละทางจะได้ผล คำถาม และ ref ทั้งเอกสารภายนอกและตำแหน่งโค้ด เพื่อคุยกับพี่ออฟก่อนลงมือ

## 2026-11-11 · ลอง uaparser.dev ตามที่พี่ออฟขอ

- **ผล** เปิด uaparser.dev ใน Chrome 150 บน Redmi 9C ได้ ส่วนดึงข้อมูลแสดง user agent เป็น `Mozilla/5.0 (Linux; Android 10; K) ... Chrome/150.0.0.0 Mobile` [ภาพหน้าจอ](../build/uaparser-check-20261111/screen-2.png) แต่ MIUI ไม่ยอมให้เลื่อนหน้าจอผ่าน ADB (`INJECT_EVENTS`) จึงยังไม่เห็นช่อง CPU บนเว็บ
- **เทียบบนคอม** ใช้ `ua-parser-js` 2.0.10 อ่าน user agent เดียวกัน ได้ `cpu: {}` และ device model เป็น `K` เพราะ Chrome ย่อ user agent แล้ว ถ้าใช้ user agent รุ่นเก่าที่มี `armv7l` จะได้ `arm`
- **ผลบนเว็บ** หลังผู้ใช้เลื่อนหน้าเอง เว็บแสดง `"cpu": {}` เหมือนบนคอม แต่ได้ `device.model` เป็น `M2006C3MT` และ vendor เป็น Xiaomi จาก Client Hints แปลว่า uaparser.dev ก็ตรวจ CPU 32/64 บิตของเครื่องนี้ไม่ได้ [ภาพที่ตีกรอบแล้ว](../build/uaparser-check-20261111/uaparser-highlight.png)

## 2026-11-10 · สำรวจกล้องก่อนเริ่มขั้นกล้องหลายรุ่น

- **กล้องในเครื่อง** Redmi 9C มีกล้อง 5 ID ได้แก่ 0 หลัง 4208×3120 (LEVEL_3), 1 หน้า 2592×1944 (LEVEL_3), 20 หลัง 1600×1200 (LIMITED), 22 หลัง 1600×1200 (LEVEL_3) และ 61 หลัง 4208×3120 (FULL) ทุกกล้องหลังหมุน 90° และกล้องหน้าหมุน 270° [dumpsys](../build/camera-matrix-20261110/dumpsys-media-camera.txt)
- **โค้ดตอนนี้** ใบหน้ากำหนดภาพถ่าย 1600×1200 และภาพวิเคราะห์ 640×480 แบบตายตัว โดยไม่ได้กำหนดสัดส่วนภาพ ส่วนฝ่ามือกำหนดสัดส่วนภาพ และขอ 2560×1440 หรือ 2560×1920 นโยบายของสองโหมดจึงไม่ตรงกัน และยังไม่ได้ทดสอบกล้องหลังของโหมดใบหน้า
- **ขั้นถัดไป** รวมนโยบายความละเอียดและสัดส่วนภาพไว้ใน Core ให้ภาพถ่ายมีขนาดใบหน้าขั้นต่ำตามชุดมาตรฐาน (หน้ากว้างประมาณ 280 px) ตรวจว่ากล้องหลังเลือกกล้องหลัก 13 MP ไม่ใช่กล้องเสริม 2 MP แล้วทดสอบทั้งกล้องหน้าและหลัง

## 2026-11-10 · ถ่ายจริงหลังปรับเกณฑ์ความคม

- **ผล** Logcat 18:07–18:09 มีช็อตที่ถ่ายแล้ว 5 ช็อต บันทึกได้ 3 ช็อต คะแนนความคม 701.6, 629.0 และ 622.1 (ความสว่างเฉลี่ยของหน้า 143.7, 160.2 และ 109.6) ถูกปฏิเสธด้วย `HAIR_BROW` 1 ช็อต คะแนน 597.7 และถูกปฏิเสธที่ `one_face` ("กรุณาถ่ายทีละคน") 1 ช็อต ก่อนถึงขั้นวัดความคม ไม่มีช็อตใดตกเกณฑ์ความคม คะแนนภาพจริงสูงกว่าเกณฑ์ 250 อย่างน้อย 2.4 เท่า [Logcat](../build/photo-sharpness-live-20261110/live-logcat.txt)
- **แสงน้อย** ผู้ใช้แจ้งว่าในแสงน้อยแอปไม่ถ่ายเลย จึงหยุดตั้งแต่ขั้นตรวจแสงก่อนถ่าย และยังไม่ได้ทดสอบภาพเบลอจากการขยับด้วยกล้องจริง
- **ยืนยันจากผู้ใช้** ช็อต `one_face` มีคนอยู่ในภาพ 2 คนจริง แอปจึงปฏิเสธถูกต้อง ส่วนช็อต `HAIR_BROW` ผู้ใช้จำไม่ได้ว่าปัดหน้าม้าขึ้นหรือไม่ จึงยังสรุปไม่ได้ว่ากฎเข้มเกินไปหรือไม่
- **เช็กต่อ** ทดสอบภาพเบลอจากการขยับในแสงที่แอปยังยอมถ่าย และถ่ายหน้าม้าปัดขึ้นซ้ำเพื่อยืนยันกฎผมบังคิ้ว

## 2026-11-10 · ลองเช็ก 32/64 บิตด้วย JavaScript ตามโค้ดของพี่ออฟ

- **งาน** รันฟังก์ชัน `checkAndroidBit()` ที่พี่ออฟส่งมา โดยเติม `||` และ backtick ที่ Discord ตัดหาย บน Chrome 150 ของ Redmi 9C ผ่าน `adb reverse` [หน้าทดสอบ](../build/bitness-check-20261110/index.html)
- **ผล** ได้ "ตรวจไม่ได้" เพราะ Client Hints คืน `architecture` และ `bitness` เป็นค่าว่าง และ user agent เหลือแค่ `Linux; Android 10; K` แต่ `navigator.platform` ยังได้ `Linux armv8l` ซึ่งแปลว่าชิป ARMv8 ที่รันแบบ 32 บิต ตรงกับ `uname -m` ส่วน `navigator.deviceMemory` ได้ 2 ซึ่งเป็นค่าที่ Chrome ปัดลงจาก 2.7 GB [ภาพหน้าจอ](../build/bitness-check-20261110/phone-result.png)

## 2026-11-10 · ปรับเกณฑ์ความคมของภาพถ่ายใบหน้าเป็น 250

- **งาน** เพิ่ม `MIN_PHOTO_LAPLACIAN_VARIANCE = 250` และ `isSharpPhoto()` ใช้กับภาพที่ถ่ายแล้วเท่านั้น ส่วนการค้างนิ่งก่อนถ่ายอัตโนมัติจากพรีวิวยังใช้ 35 เหมือนเดิม เพราะเฟรมพรีวิวเล็กกว่าและมีนอยส์ Trace เพิ่ม `stage=jpeg_sharpness score=...` [ไฟล์สำรอง](../rollback/before-photo-sharpness-20261110/)
- **คะแนนจริงบนมือถือ** ภาพจริงที่เคยบันทึก 9 ภาพได้ 395–850 ภาพทดสอบหน้าเปล่าได้ 403 ถ้าทำให้เบลอด้วย σ1, σ1.5, σ2 และ σ3 ได้ 214, 145, 106 และ 64 ซึ่งถูกปฏิเสธทั้งหมด σ1 เส้นผมและขนตาเริ่มหาย [ภาพเทียบ σ0/1/1.5/2](../build/photo-sharpness-20261110/normal57-blur-eyes.png) · [ผลรายภาพ](../build/photo-sharpness-20261110/blur-replay/)
- **ตรวจแล้ว** ชุดทดสอบบนคอมผ่าน 456 ข้อ คอมไพล์ Release ผ่าน JPEG ใบหน้าชุดเดิมได้ผลตรง 5 จาก 5 ครั้ง [ผล](../build/photo-sharpness-20261110/face-gate.json)
- **ความเสี่ยง** ภาพดีที่ต่ำสุดได้ 395 จึงเหลือระยะเผื่อเหนือเกณฑ์ 1.58 เท่า ภาพในแสงน้อยหรือจากกล้องรุ่นอื่นอาจได้ต่ำกว่านี้ ต้องดูคะแนนจาก log ของการถ่ายจริง

## 2026-11-10 · วิเคราะห์เกณฑ์ความคมใบหน้า

- **วิธี** คำนวณคะแนนบนคอมแบบเดียวกับแอป (กรอบหน้าส่วนใน 80% สุ่มตัวอย่างเป็น 96×96 แล้วหาความแปรปรวนของ Laplacian เกณฑ์ผ่าน ≥35) โดยใช้กรอบหน้าจากตัวแบ่งส่วนภาพแทน ML Kit ทดสอบกับภาพที่บันทึกไว้ 10 ภาพ และภาพหน้าเปล่าที่ทำให้เบลอด้วย Gaussian σ 1–8 [สคริปต์](../build/sharpness-20261110/app_sharpness.py) · [คะแนน](../build/sharpness-20261110/scores.jsonl) · [คะแนนภาพเบลอ](../build/sharpness-20261110/blur-scores.jsonl)
- **ผล** ภาพที่บันทึกได้ทั้งหมดได้ 427–1,025 ภาพมืดเวลา 18:52 ได้ 587 จึงไม่ต่างจากภาพดีด้วยคะแนนนี้ ภาพเบลอ σ1 ได้ 412, σ2 ได้ 174, σ3 ได้ 92, σ4 ได้ 56 และ σ6 ได้ 28 เกณฑ์ 35 จึงปล่อยภาพเบลอจนขนตาและรอยพับเปลือกตาหายไปให้ผ่านได้ถึง σ4 [ภาพเทียบ σ 0/2/3/4/6](../build/sharpness-20261110/blur-eyes.png)
- **ขอบเขต** คำนวณจากภาพครอป PNG ที่บันทึกไว้ ไม่ใช่ JPEG จากกล้อง กรอบหน้าเป็นค่าประมาณ และ Gaussian blur ไม่เหมือนการเบลอจากการขยับทุกกรณี ยังไม่ได้แก้โค้ด

## 2026-11-10 · ตรวจคลิปสาธิตกฎฮู้ดและผมบัง

- **ผล** คลิปยาว 2:03 ขนาด 5.7 MB เรียงผลได้ดังนี้ หน้าม้าบังคิ้วขึ้น "ผมบังคิ้ว" (0:17), ปัดหน้าม้าขึ้นบันทึกได้ (0:33), ผมบังตาขึ้นข้อความเดิม "ปัดผมที่บังตาออก" (0:49), สวมฮู้ดขึ้นข้อความให้ถอด (1:11), แว่นใสบันทึกได้ (1:35) และฝ่ามือขวาบันทึกได้ [ภาพจากคลิป](../build/demo-clip-review-20261110/contact-01.png) · [หน้าจอผล](../build/demo-clip-review-20261110/results-2.png)
- **ขอบเขต** ตรวจจากคลิปหน้าจออย่างเดียว ไม่มี Logcat

## 2026-11-09 · ถ่ายจริงหลังเพิ่มกฎฮู้ดและผมบัง

- **ผล** มีภาพบันทึก 2 ภาพ คือหน้าเปล่าปัดหน้าม้าขึ้น (18:52) และแว่นใส (18:53) ตรงกับที่คาด ภาพ 18:53 วัดได้ `hair_cover` เห็นคิ้วสองข้าง 13–16% ไม่มีผมใต้แนวตาหรือที่ขอบหน้า และผ่าน `--check` ช็อตหน้าม้าบังคิ้วและฮู้ดไม่มีภาพบันทึก แต่ Logcat ไม่เหลือบรรทัดของช็อตนั้น เพราะบัฟเฟอร์ main ของเครื่องมีแค่ 256 KB และเครื่องมือบันทึกหยุดไปก่อนที่ผู้ใช้จะถ่าย จึงยังไม่ได้ยืนยันข้อความที่แสดง [ภาพที่บันทึก](../build/hair-cover-live-20261109/saved-contact.png)
- **ข้อสังเกต** ภาพ 18:52 ไม่ผ่าน `--check` เพราะความคมทั้งภาพ 85.4 ต่ำกว่าเกณฑ์ 104.6 ส่วนความคมกลางหน้า 80.3 ยังผ่านเกณฑ์ 70.1 ภาพมืดกว่าชุดมาตรฐาน (luma 105.6 เทียบ 122.6–134.0) แต่ตัวตรวจความคมของแอปให้ผ่าน [ค่าที่วัด](../build/hair-cover-live-20261109/quality-check.json)
- **ยืนยันจากผู้ใช้** ช็อตหน้าม้าบังคิ้วขึ้นข้อความ "ผมบังคิ้ว" และช็อตฮู้ดขึ้นข้อความให้ถอดฮู้ดตามที่คาด ผู้ใช้เห็นบนหน้าจอเอง ไม่มี Logcat ยืนยัน ครบ 4 จาก 4 ช็อต แอปถูกติดตั้งใหม่ตอน 18:51:50 จาก Android Studio
- **เช็กต่อ** ภาพ 18:52 คมน้อยกว่าชุดมาตรฐานแต่แอปให้ผ่าน ต้องตัดสินว่าจะปรับเกณฑ์ความคมในแอปหรือไม่ ส่วนกฎผมบังขอบหน้ายังไม่มีตัวอย่างจริงที่ทำให้กฎนี้ทำงาน

## 2026-11-09 · ตรวจฮู้ด ผมบังคิ้ว และผมบังขอบหน้า

- **งาน** เพิ่ม `FaceHairCoverRules.kt` วัดจากผลของตัวแบ่งส่วนภาพชุดเดิม จึงไม่ได้เพิ่มโมเดล กฎฮู้ดหรือผ้าคลุมต้องเจอครบทั้ง "ผม" ใต้แนวตา ≥3%, "ผม" ในแถบล่าง ≥5% และใบหูน้อยกว่า 200 จุด กฎผมบังคิ้วต้องเจอคิ้วน้อยกว่า 3% และผมตั้งแต่ 65% ในกรอบเหนือตาข้างใดข้างหนึ่ง กฎผมบังขอบหน้าต้องเจอผมตั้งแต่ 50% ติดขอบแก้มช่วงแนวตาถึงปาก ใช้รหัส `HEAD_COVER_HOOD`, `HAIR_BROW` และ `HAIR_FACE_EDGE` พร้อมข้อความไทย ฮู้ดแจ้งก่อนผลตรวจตา ส่วนผมบังตายังใช้ข้อความเดิม เกณฑ์ตั้งจาก [ค่าที่วัดได้](../build/hood-analysis-20261109/hair-cover-metrics.txt) · [ไฟล์สำรอง](../rollback/before-hair-cover-20261109/)
- **ตรวจแล้ว** ชุดทดสอบบนคอมผ่าน 455 ข้อ คอมไพล์ Release ผ่าน บนมือถือเล่น JPEG ชุดเดิมผ่าน หน้าเปล่าบันทึกได้ 2 ครั้ง หลับตาถูกปฏิเสธ 2 ครั้ง ภาพแว่นใสถูกปฏิเสธด้วย `HAIR_BROW` เพราะหน้าม้าบังคิ้วข้างหนึ่งและส่วนตรวจแว่นผ่าน จึงปรับความคาดหวังในชุดทดสอบตามนโยบายใหม่ ภาพฮู้ด 18:06 ถูกปฏิเสธด้วย `HEAD_COVER_HOOD` ทั้ง FP16 และ FP32 [ผลใบหน้า](../build/hair-cover-20261109/face-gate.json) · [ผลรายภาพ](../build/hair-cover-20261109/replays/)
- **ข้อจำกัด** ภาพเดิม 5 จาก 7 ภาพที่นำมาเล่นซ้ำหยุดที่ `HEAD_MARGIN` เพราะเป็นภาพครอปที่ไม่มีพื้นที่รอบศีรษะ จึงยังไม่ได้ยืนยันกฎผมกับภาพเหล่านั้นบนมือถือ กฎผมบังขอบหน้ายังไม่มีตัวอย่างจริงที่ทำให้กฎนี้ทำงาน
- **เช็กต่อ** ถ่ายด้วยกล้องจริง 4 ช็อต ได้แก่ หน้าเปล่าปัดหน้าม้าขึ้น หน้าเปล่าปล่อยหน้าม้า ฮู้ด และแว่นใส

## 2026-11-09 · ปรับเกณฑ์สิ่งคลุมศีรษะและผมบัง

- **การตัดสิน** ผู้ใช้กำหนดว่าภาพต้องเห็นรายละเอียดใบหน้าครบ ถ้าตรวจเจอหมวก ฮู้ด หรือสิ่งที่สวมบนศีรษะ ให้ไม่บันทึกและแนะนำให้ถอด ซึ่งรวมถึงผ้าคลุมทางศาสนาด้วย ถ้าผมบังตา คิ้ว หรือขอบหน้า ให้ไม่บันทึกและแจ้งว่าผมบัง บันทึกไว้ใน [เงื่อนไขใบหน้า](face/FACE_REQUIREMENTS_2026-11-06.md) แล้ว
- **ข้อมูลประกอบ** ใน 7 ภาพไม่สวมฮู้ดที่เคยผ่าน ตัวแบ่งส่วนภาพเห็นคิ้วข้างหนึ่งหรือสองข้างแทบเป็นศูนย์ 3 ภาพ เพราะหน้าม้าบัง ถ้าใช้กฎผมบังคิ้ว ภาพลักษณะนี้จะถูกขอให้ปัดผม [ค่าทุกภาพ](../build/hood-analysis-20261109/labels.json)
- **ยังไม่ได้แก้โค้ด** รอผู้ใช้อนุมัติแผนก่อน

## 2026-11-09 · วิเคราะห์ฮู้ดสีดำที่ผ่านการตรวจ

- **ผล** ตัวแบ่งส่วนภาพไม่มีป้ายสำหรับฮู้ด จึงติดป้ายฮู้ดสีดำเป็น "ผม" ต่อลงไปจนถึงเสื้อ เทียบภาพฮู้ดกับภาพไม่สวมฮู้ด 7 ภาพ พบว่าฮู้ดมี "ผม" ใต้แนวตา 10.3% เทียบ ≤0.54%, มี "ผม" ในแถบล่างของภาพ 25% เทียบ 0% และไม่เห็นใบหูเลย เทียบ 2,515–3,929 จุด [รายงาน](face/FACE_HOOD_ANALYSIS_2026-11-09.md) · [ภาพป้ายเทียบ](../build/hood-analysis-20261109/hood-vs-plain.png)
- **ขอบเขต** ภาพไม่สวมฮู้ดทั้งหมดเป็นคนผมสั้นคนเดียว ยังไม่ได้แก้โค้ด เสนอทางเลือก 3 แบบให้ผู้ใช้ตัดสิน

## 2026-11-09 · เทียบ FP32 กับ FP16 บนภาพฮู้ดสีดำ

- **งาน** ใน Debug ตัวเก็บ JPEG ของช็อตที่ถูกปฏิเสธ ซึ่งต้องเปิดด้วย marker ก่อนและเก็บครั้งเดียว รับรหัส `HEAD_UNCERTAIN`, `HEAD_UNKNOWN` และ `HEAD_COVER_*` เพิ่ม และบันทึกค่า HHC กับสถานะศีรษะด้วย `FaceAccessoryClassifier` รับ checksum ทดแทนได้สำหรับใช้ทดสอบเท่านั้น เพิ่ม `FaceHeadEvidenceReplayDeviceTest` สำหรับเล่นภาพเดียวกันกับโมเดล FP16 และ FP32 ABI split ไม่เปิดเมื่อใช้ `-PfaceTestAbi` [ไฟล์สำรอง](../rollback/before-head-evidence-20261109/)
- **ผลกล้องจริง** ผู้ใช้สวมฮู้ดสีดำ รอบแรกถูกปฏิเสธ รอบสองเวลา 18:06 **บันทึกได้** ซึ่งผิดเงื่อนไขเรื่องสิ่งคลุมศีรษะ รอบแรกไม่มีหลักฐาน เพราะแอปถูกติดตั้งใหม่ตอน 18:05 และ Logcat ไม่มีบรรทัดของแอปในช่วงนั้น
- **ผลเทียบ** นำภาพครอปของรอบสองไปเล่นซ้ำบนมือถือ ทั้ง FP16 และ FP32 บันทึกได้เหมือนกัน hairRatio 0.2928 เทียบ 0.2930 hatRatio 0 ทั้งคู่ HHC 0.0121 ทั้งคู่ แปลว่าตัวแบ่งส่วนภาพเห็นฮู้ดเป็นผม และไม่ใช่ผลจาก FP16 แต่เป็นช่องโหว่เดิม ภาพที่ใช้เป็นภาพครอป ไม่ใช่ JPEG ดิบจากกล้อง [ผลเทียบ](../build/head-replay-20261109/hood-replay.json) · [ภาพ](../build/head-replay-20261109/hood/face.png)
- **เช็กต่อ** ต้องออกแบบการตรวจฮู้ดหรือผ้าคลุมสีเข้มที่ปิดผม แล้วทดสอบกับทั้งภาพนี้และภาพหน้าเปล่าที่ผมยาว ลบโมเดล FP32 ที่ใช้ทดสอบออกจากแคชมือถือแล้ว

## 2026-11-09 · ถ่ายใบหน้าด้วยกล้องจริงหลังใช้โมเดล FP16

- **ผล** หน้าเปล่า (17:38) และแว่นใส (17:39) บันทึกได้ และผ่าน `--check` กับชุดมาตรฐาน ช็อตสวมหมวกหรือผ้าคลุม (17:40) ถูกปฏิเสธด้วย `HEAD_UNCERTAIN` และข้อความให้ถอดหมวกหรือผ้าคลุม ใช้เวลาตรวจ 7.1 วินาที หน่วยความจำสูงสุด 494 MB [ภาพที่บันทึก](../build/fp16-live-20261109/saved-contact.png) · [Logcat](../build/fp16-live-20261109/logcat-full.txt)
- **ข้อสังเกต** ช็อตสวมหมวกถูกปฏิเสธเพราะยังตัดสินไม่ได้ ไม่ใช่เพราะยืนยันว่าเป็นหมวก ได้ hatRatio 0.011 ซึ่งอยู่ระหว่างเกณฑ์ 0.005 กับ 0.02 และ HHC 0.048 ขณะที่คลิปผ้าคลุมวันที่ 6 พ.ย. (FP32) ได้ hatRatio 0.23 ยังแยกไม่ได้ว่าต่างกันเพราะ FP16 หรือเพราะเป็นสิ่งคลุมศีรษะคนละแบบ เพราะไม่มี JPEG ของช็อตนี้ให้เล่นซ้ำ ส่วน Logcat ของสองช็อตแรกถูกบัฟเฟอร์ทับไปแล้ว
- **เช็กต่อ** ต้องมี JPEG ของช็อตสวมหมวกเพื่อรันซ้ำกับโมเดล FP32 และ FP16

## 2026-11-09 · ย่อโมเดลใบหน้าเป็น FP16

- **งาน** ติดตั้ง Python 3.12 และสร้าง venv สำหรับ onnx และ onnxruntime 1.24.3 นอกโปรเจกต์ที่ `%LOCALAPPDATA%\FaceHandScanner-tools\onnx-venv` เพิ่ม `tools/Convert-FaceModelsFp16.py` แปลงตัวแบ่งส่วนภาพ, FaceAttribNet, HHC และ MWC เป็น FP16 โดยอินพุตและเอาต์พุตยังเป็น float32 ส่วนตัวตรวจศีรษะ yolomit คงเป็น FP32 เพราะพิกัดกล่องต่างกันมากบนคอมและได้พื้นที่คืนแค่ 3.6 MB อัปเดต checksum ในโค้ดและไฟล์ NOTICE แล้ว โมเดลรวมลดจาก 111.6 เป็น 59.9 MB [ผลเทียบบนคอม](../build/model-fp16-20261109/fp16-report.json) · [ไฟล์สำรอง FP32](../rollback/before-model-fp16-20261109/)
- **ผลบนมือถือ** เล่น JPEG ใบหน้าชุดเดิม ผลตัดสินตรง 5 จาก 5 ครั้ง ค่าที่ต่างจาก FP32 มากที่สุดคือความน่าจะเป็นหมวก 0.4086 → 0.4102 หน่วยความจำสูงสุดลดจาก 512–519 เป็น 480 MB เวลาตรวจต่อภาพ 7.6–11.1 วินาที ใกล้เดิม ชุดทดสอบฝ่ามือผ่าน 9 ข้อ ชุดทดสอบบนคอมผ่าน 447 ข้อ [ใบหน้า](../build/model-fp16-20261109/face-gate.json) · [ฝ่ามือ](../build/model-fp16-20261109/hand-instrumentation.txt)
- **ขนาด Release** armeabi-v7a ลดจาก 163.6 เป็น 111.9 MB และ arm64-v8a จาก 178.6 เป็น 126.9 MB
- **เช็กต่อ** ภาพทดสอบชุดเดิมมีแค่ 3 แบบจากคนเดียว ควรถ่ายด้วยกล้องจริงทั้งหน้าเปล่า แว่น และหมวกเพื่อยืนยันกับโมเดลใหม่

## 2026-11-09 · แยก Release APK ตามชนิดชิป

- **งาน** เปิด ABI split เฉพาะงาน Release จาก APK เดียว 307.6 MB ที่รวมไลบรารี 4 ชนิดชิป (174 MB) เหลือ armeabi-v7a 163.6 MB, arm64-v8a 178.6 MB, x86_64 172.5 MB และ x86 192.5 MB ส่วน Debug ยังสร้าง `app-debug.apk` ไฟล์เดียวเหมือนเดิม [ขนาดก่อนแยก](../build/app-size-20261109/release-before-breakdown.txt) · [ไฟล์สำรอง](../rollback/before-abi-split-20261109/)
- **ตรวจแล้ว** ติดตั้ง Release armeabi-v7a บนมือถือได้และเปิดแอปได้ ไม่พบ crash Logcat แสดง `tier=LOW` จากนั้นติดตั้ง Debug กลับ ภาพที่บันทึกไว้ยังอยู่ครบ [Logcat ตอนเปิด](../build/app-size-20261109/release-launch-logcat.txt)
- **เช็กต่อ** โมเดลใบหน้า 111.6 MB ยังเป็นส่วนที่ใหญ่สุด การแปลงเป็น FP16 ต้องติดตั้ง Python และไลบรารี ONNX ก่อน แล้วต้องเทียบผลกับชุด JPEG เดิม

## 2026-11-09 · โหลดโมเดลใบหน้าโดยไม่ใช้ Java heap

- **งาน** เก็บไฟล์ `.onnx` แบบไม่บีบอัดใน APK และเพิ่ม `core/ModelAssets.kt` ให้ ONNX Runtime อ่านโมเดลผ่าน memory map แทนการคลายไฟล์ลง byte array ใช้กับโมเดลใบหน้าทั้ง 5 ตัวและตัวแบ่งส่วนภาพ ส่วนการปิดโมเดลเมื่อออกจากโหมดใบหน้าและการโหลดทีละตัวมีอยู่แล้วจึงไม่ได้แก้ APK เฉพาะ armeabi-v7a โตจาก 222 เป็น 234 MB [ไฟล์สำรอง](../rollback/before-model-mmap-20261109/)
- **ผลบนมือถือ** เล่น JPEG ใบหน้าชุดเดิม ผลตรง 5 จาก 5 ครั้ง หน่วยความจำสูงสุดของโปรเซสลดจาก 559 เป็น 512–519 MB, Java heap สูงสุดลดจาก 44 เป็น 13 MB การเปิดตัวแบ่งส่วนภาพรอบแรกลดจาก 1.10 เป็น 0.56 วินาที เวลาตรวจต่อภาพใกล้เดิมที่ 8.2–10.6 วินาที ชุดทดสอบฝ่ามือผ่าน 9 ข้อ ชุดทดสอบบนคอมผ่าน 447 ข้อ และคอมไพล์ Release ผ่าน [ใบหน้า](../build/model-mmap-20261109/face-gate.json) · [ฝ่ามือ](../build/model-mmap-20261109/hand-instrumentation.txt) · [ผล build](../build/model-mmap-20261109/build.txt)
- **เช็กต่อ** น้ำหนักโมเดลที่ ONNX Runtime ถือไว้ยังเท่าเดิม การลดต่อจึงต้องลดขนาดโมเดลในขั้นถัดไป ยังไม่ได้ถ่ายด้วยกล้องจริงหลังอัปเดต

## 2026-11-09 · แบ่งเครื่องเป็นระดับใน Core กลาง

- **งาน** เพิ่ม `core/DeviceTier.kt` จัดเครื่องเป็น LOW, MID และ HIGH จากชิป 64 บิต, RAM, heap, จำนวนแกน และ low-RAM ตัวตรวจมือแบบขนานใช้เฉพาะ HIGH ตามเงื่อนไขเดิม เธรดของตัวแบ่งส่วนใบหน้าย้ายมาใช้กฎเดียวกันโดยค่าไม่เปลี่ยน Debug ลดระดับได้ด้วย `-PdeviceTier=low|mid` แต่เพิ่มระดับไม่ได้ Logcat แท็ก `DeviceTier` แสดงระดับที่วัดได้และระดับที่ใช้ [ไฟล์สำรอง](../rollback/before-device-tier-20261109/)
- **ตรวจแล้ว** ชุดทดสอบบนคอมผ่าน 447 ข้อ รวมกรณีมือถือทดสอบ (32 บิต RAM 2.7 GB) ต้องเป็น LOW สร้าง Debug APK และคอมไพล์ Release ผ่าน [ผล build](../build/device-tier-20261109/build.txt)
- **มือถือ** ครั้งแรกติดตั้งไม่ได้ด้วย `INSTALL_FAILED_INSUFFICIENT_STORAGE` ขณะเหลือ 590–804 MB [ข้อความติดตั้ง](../build/device-tier-20261109/install.txt) หลังผู้ใช้เคลียร์จนเหลือ 1.2 GB จึงติดตั้ง APK เฉพาะ armeabi-v7a ขนาด 222 MB ได้ Logcat แสดง `tier=LOW measured=LOW is64Bit=false ramMb=2772` และตัวตรวจมือ `parallel=false` เหมือนเดิม JPEG ใบหน้าได้ผลตรง 5 จาก 5 ครั้ง ชุดคุณภาพฝ่ามือผ่าน `HandNativeStartupDeviceTest` ผ่าน 2 ข้อเมื่อรันซ้ำ รอบแรกโปรเซสถูก MIUI OneKeyClean ปิดระหว่างทดสอบ ไม่ใช่ crash ของแอป [ผลบนมือถือ](../build/device-tier-20261109/device-tests.txt) · [Logcat](../build/device-tier-20261109/logcat.txt)
- **เช็กต่อ** ยังไม่ได้ถ่ายด้วยกล้องจริงหลังอัปเดต ขั้นถัดไปคือลดหน่วยความจำตอนโหลดโมเดลตามระดับเครื่อง

## 2026-11-09 · ตั้งเกณฑ์ภาพผ่านก่อนรองรับหลายเครื่อง

- **งาน** ดึงภาพที่แอปรุ่น 12:08 บันทึกบนมือถือ ได้ใบหน้า 5 ภาพและมือ 6 คู่ ใช้เป็นชุดมาตรฐาน เพิ่ม `tools/Measure-CaptureBaseline.cjs` สำหรับวัดขนาด ความคม แสง และระยะมือถึงขอบ พร้อมโหมด `--check` [เกณฑ์](project/QUALITY_BASELINE_2026-11-09.md) · [ชุดมาตรฐาน](../build/quality-baseline-20261109/baseline.json)
- **ตรวจแล้ว** ไม่ได้แก้ซอร์สแอป รัน JPEG ใบหน้าบนมือถือได้ผลตรง 5 จาก 5 ครั้ง ชุดเล่นซ้ำคุณภาพฝ่ามือผ่าน 7 ข้อ `HandPosePairDeviceTest` รันไม่ได้เพราะเฟรมในแคชถูกล้างไปแล้ว ภาพมือรุ่นก่อนหน้าของวันนี้ผ่าน `--check`
- **เช็กต่อ** ชุดมาตรฐานมาจากคนเดียว แสงเดียว และมือถือเครื่องเดียว ต้องเทียบกับตัวอย่างภาพที่ระบบปลายทางรับเมื่อได้มา ขั้นต่อไปคือแบ่งเครื่องเป็นระดับใน Core กลาง

## 2026-11-09 · ครอปแถบสถานะออกจากคลิปสาธิต

- ครอปขอบบน 30 พิกเซลจากคลิปที่ตัดแถบแจ้งเตือนแล้ว ตรวจว่าหัวข้อหน้าสแกนยังอยู่และความยาวคงที่ 1:33.6 [คลิปพร้อมส่ง](../build/demo-clip-review-20261109/FaceHandScanner-demo-clean.mp4)

## 2026-11-09 · ตัดคลิปสาธิตสำหรับส่ง

- ตัดช่วงแถบแจ้งเตือน 1:16.8–1:20.2 จากคลิปเดิม ตรวจเฟรมรอบรอยตัดและผลบันทึกมือซ้ายท้ายคลิป ไฟล์ส่งออกยาว 1:33.6 [คลิปที่ตัดแล้ว](../build/demo-clip-review-20261109/FaceHandScanner-demo.mp4)

## 2026-11-09 · ตรวจคลิปสาธิตก่อนส่ง

- **ผล** คลิป 1:37 แสดงการถ่ายและบันทึกใบหน้า มือขวา และมือซ้าย พร้อมเปิดดูภาพเต็มมือและฝ่ามือ คลิปจบที่ผลมือซ้าย การกลับเข้าโหมดใบหน้าอ้างอิง Logcat รอบก่อนหน้า
- **ก่อนส่ง** ตัดช่วงที่แถบแจ้งเตือนมือถือโผล่ประมาณ 1:16 แล้วเปิดดูว่าจังหวะถ่ายและผลบันทึกทั้งสามกรณียังอยู่ครบ

## 2026-11-09 · เตรียมสรุปและสาธิต 13:00

- **งาน** จัดแผนถึง 12:58 และบทพูดหนึ่งนาที อิงผลจริง 5 ช็อตบนมือถือเครื่องเดิม [แผนและบทพูด](project/DEMO_1300_2026-11-09.md)
- **ตรวจแล้ว** รันชุดทดสอบโค้ดใหม่ผ่าน 444 ข้อ สำรอง APK ที่ติดตั้งบนเครื่องและตรวจ SHA-256 ตรงกัน เหลือซ้อมกล้องจริงก่อนสาธิต

## 2026-11-09 · ยืนยัน AE อัตโนมัติและสลับโหมดบนมือถือ

- **กล้องจริง** Logcat เวลา 12:11–12:13 แสดงหน้า → มือขวา → หน้า → มือซ้าย → หน้า ทั้งห้าช็อตบันทึกสำเร็จในโปรเซสเดียว ไม่พบข้อผิดพลาดตอนเปิดหรือ crash ในช่วงที่ส่งมา
- **ฝ่ามือ** เลือก FIXED_30 ทั้งสองรอบ กล้องรายงาน [30, 30] และรับแสง 30.007 ms ทั้งคู่ รายละเอียดมือขวา 3.11 และซ้าย 3.33 บันทึกทั้งภาพเต็มมือและฝ่ามือ
- **ขอบเขต** ยืนยันกล้องหน้าและการสลับโหมดสองรอบบนเครื่องเดิม ทางสำรองเมื่อเปิดกล้องล้มเหลวผ่านการจำลองกฎบนคอมและไม่ได้เกิดขึ้นใน Logcat ชุดนี้

## 2026-11-09 · เปิด AE 30 fps อัตโนมัติในโหมดฝ่ามือ

- **งาน** กล้องหน้าที่รองรับ [30, 30] เลือกโปรไฟล์ FIXED_30 อัตโนมัติ ทางสำรองสร้างกล้องรอบใหม่ด้วย NORMAL ได้ครั้งเดียวเมื่อมีข้อผิดพลาดตอนเปิด ปิดตัวสังเกตเมื่อพร้อมหรือออกจากหน้าสแกน และรอเฟรมจากรอบปัจจุบันก่อนเชื่อสถานะพรีวิว
- **ทดสอบแล้ว** ชุดทดสอบบนคอมสร้าง Debug APK และคอมไพล์ Release ผ่าน ติดตั้ง Debug ทับและเปิดแอปสำเร็จ [ผล build](../build/hand-ae-default-20261109/final-build.txt) · [ไฟล์สำรอง](../rollback/before-hand-ae-default-20261109/)
- **ขอบเขต** ใช้แนวทางอนุรักษนิยมกับมือถือหลายกล้องหน้า หากกล้องหน้าตัวใดไม่รายงานช่วงดังกล่าวจะเลือก NORMAL กล้องจริงหลังอัปเดตและทางสำรองเมื่อ HAL แจ้งข้อผิดพลาดยังต้องยืนยัน
- **เช็กต่อ** ถ่ายมือซ้ายและมือขวาอย่างละหนึ่งช็อตบนกล้องหน้าโดยใช้ค่าเริ่มต้น แล้วตรวจ Logcat ว่า profile=FIXED_30 และ actualAeFps=[30, 30] สลับหน้า → มือ → หน้าเพื่อตรวจการเปิดซ้ำ

## 2026-11-09 · วางแผน AE อัตโนมัติและทางสำรองฝ่ามือ

- **งาน** ตรวจโค้ดตั้งค่ากล้องและเส้นทางเปิด session แล้วจัดแผนแยกการเลือกโปรไฟล์ การลองเปิดใหม่ และการยืนยันกล้องจริงบนมือถือเครื่องเดิม [แผนงาน](superpowers/plans/2026-11-09-hand-auto-exposure.md)
- **ขั้นถัดไป** ตรวจความต้องการในแผนก่อนเริ่มแก้ จากนั้นรันชุดทดสอบทางสำรองและทดสอบถ่ายซ้าย–ขวาบนเครื่องจริง

## 2026-11-09 · ยืนยัน AE 30 fps กับฝ่ามือทั้งสองข้าง

- **ผลกล้องจริง** เปิด AE 30 fps แล้วกล้องรายงาน [30, 30] และรับแสง 30.007 ms ทั้งสองช็อต มือซ้ายได้รายละเอียด 3.87 ที่ ISO 1386 มือขวาได้ 4.75 ที่ ISO 1985 ทั้งคู่บันทึกภาพเต็มมือและฝ่ามือสำเร็จ
- **ขอบเขตผล** รวมรอบเปิด AE ก่อนหน้าแล้วบันทึกสำเร็จ 4 จาก 4 ช็อตบนกล้องหน้าเครื่องนี้ ผลยังจำกัดอยู่ที่เครื่องและสภาพแสงที่ทดสอบ ขั้นถัดไปประเมินการใช้ค่าเริ่มต้นและทางกลับไปใช้ AE ปกติ

## 2026-11-09 · ผลถ่ายจริงเปิดและปิด AE 30 fps

- **เปิด** 2 ช็อตแรก กล้องรายงาน [30, 30] รับแสง 30.007 ms ทั้งคู่ ค่า ISO 1142 และ 1256 คะแนนรายละเอียด 3.02 และ 3.10 บันทึกสำเร็จทั้งคู่
- **ปิด** 2 ช็อตท้าย กล้องรายงาน [5, 30] รับแสง 49.994 ms ทั้งคู่ ค่า ISO 783 และ 778 คะแนน 1.80 และ 1.78 ตกเกณฑ์รายละเอียดทั้งคู่
- **ขอบเขตผล** ยืนยันว่าการขอช่วง AE มีผลต่อเวลารับแสงและการบันทึกในชุดนี้ ผลมีเพียง 4 ช็อตจากเครื่องเดียว ควรยืนยันกับมือทั้งสองข้างและแสงอีกระดับก่อนพิจารณาใช้เป็นค่าเริ่มต้น

## 2026-11-09 · ทดลอง AE 30 fps ในกล้องหน้าฝ่ามือ

- **งาน** เพิ่มสวิตช์ทดลองในตั้งค่ากล้องสแกนมือของ Debug ค่าเริ่มต้นปิด เมื่อเปิดและกล้องหน้ารายงานว่ารองรับจึงขอช่วง AE 30–30 fps บันทึกค่าที่ขอ ค่าที่กล้องรายงาน และเวลารับแสงจริงใน `HandCaptureMeta`
- **ตรวจแล้ว** มือถือรายงานรองรับช่วงนี้ สร้าง Debug APK ผ่านชุดทดสอบบนคอมและคอมไพล์ Release Kotlin แล้ว ติดตั้งรุ่นทดลองบนมือถือสำเร็จ
- **ยังต้องยืนยัน** ถ่ายมือขวาแบบปิดและเปิดสวิตช์อย่างละ 2 ช็อตในแสง ระยะ และพื้นหลังเดียวกัน เทียบเวลารับแสงกับคะแนนรายละเอียดและผลขอบนิ้วจาก Logcat

## 2026-11-09 · ทดสอบมือขวากับพื้นหลังเข้ม

- **ผล** ทั้งสองช็อตผ่านเกณฑ์ความสว่าง แต่หยุดที่รายละเอียดฝ่ามือก่อนวัดขอบนิ้ว ได้ 1.36 และ 1.75 จากเกณฑ์ 2.00 ไม่มีภาพบันทึก [ภาพจากคลิป](../build/hand-background-20261109/contact-01.png)
- **หลักฐานกล้อง** ช็อตแรกเปิดรับแสง 70 ms ที่ ISO 1069 ช็อตสอง 50 ms ที่ ISO 937 ต่างจากชุดก่อนหน้า จึงยังแยกผลของพื้นหลังต่อขอบนิ้วไม่ได้
- **เช็กต่อ** ตรวจการตั้งค่าถ่ายภาพฝ่ามือและดูว่าควบคุมเวลารับแสงได้หรือไม่ ก่อนขอทดสอบพื้นหลังซ้ำหรือปรับเกณฑ์

## 2026-11-09 · เทียบแสงและเหตุปฏิเสธมือขวา

- **ผล** ใช้เฉพาะ 4 ช็อตเวลา 09:42–09:43 ที่ตรงกับคลิปใหม่ แยกจาก Logcat รอบ 09:37 ที่ติดมาด้วย สองช็อตแรกได้รายละเอียดฝ่ามือ 3.02 (บันทึก) และ 1.49 (ตกที่รายละเอียด) สองช็อตท้ายได้ 2.62 และ 2.72 ผ่านรายละเอียด แต่ตกที่ขอบนิ้วทั้งคู่ วัดผ่าน 1 จาก 4 นิ้ว [ภาพจากคลิป](../build/hand-light-compare-20261109/contact-01.png)
- **ข้อสังเกต** หากแบ่งชุดแสงตามลำดับที่นัด ชุดเพิ่มไฟผ่านเกณฑ์รายละเอียดทั้งสองช็อต แต่การบันทึกยังติดที่ขอบนิ้ว ขอบนิ้วกลาง นาง และก้อยมีค่าแรงขอบ 9.81–11.13 ต่ำกว่าเกณฑ์ 12 ทุกรอบท้าย ระยะรับแสงยังประมาณ 50 ms ทั้งสี่ช็อต
- **เช็กต่อ** ใช้แสงชุดท้ายและคงท่าเดิม เปลี่ยนเฉพาะพื้นหลังให้สีต่างจากมือ แล้วตรวจผลขอบนิ้วจาก Logcat

## 2026-11-09 · ตรวจหลักฐานมือขวา 3 ช็อต

- **ผล** ตก 2 จาก 3 ช็อต ค่ารายละเอียดฝ่ามือตามลำดับ 1.828, 2.880 และ 1.863 เทียบเกณฑ์ 2.00 ทุกช็อตใช้เวลารับแสงประมาณ 50 ms และ ISO 778, 618, 741 ตามลำดับ [ภาพจากคลิป](../build/hand-detail-live-20261109/contact-01.png)
- **ตรวจข้อมูลจริง** ดึงตารางความสว่าง 96×96 ของสองช็อตที่ตก ตรวจ SHA-256 และคำนวณ variance ซ้ำได้ตรงกับ Logcat ทั้งคู่ ค่ารายละเอียดสัมพัทธ์ผ่าน แต่รายละเอียดสัมบูรณ์ต่ำกว่าเกณฑ์ การวัดนี้ยังแยกแสงและการขยับออกจากกันไม่ได้ [ช็อตแรก](../build/hand-detail-live-20261109/probe-1.json) · [ช็อตที่สาม](../build/hand-detail-live-20261109/probe-2.json)
- **เช็กต่อ** เปรียบเทียบแสงเดิมกับเพิ่มไฟกระจายด้านหน้าอย่างละ 2 ช็อต โดยคงตำแหน่งกล้อง ระยะ และพื้นหลัง แล้วเทียบ ISO เวลารับแสง และคะแนนรายละเอียดจาก Logcat

## 2026-11-09 · ตรวจเหตุที่มือขวาต้องถ่ายใหม่

- **ผลจาก Logcat** ขนาดและมุมมือผ่านทั้งคู่ ใช้เวลารับแสงประมาณ 50 ms เท่ากัน ภาพตกใช้ ISO 935 และได้ variance 1.41 ภาพผ่านใช้ ISO 629 และได้ 2.84 ภาพแรกหยุดก่อนตรวจขอบนิ้วเพราะรายละเอียดในฝ่ามือต่ำกว่า 2.00 ค่า ISO อย่างเดียวระบุสาเหตุไม่ได้
- **เตรียมรอบถัดไป** ตรวจแคชบนมือถือแล้วพบเพียง marker เดิมและไม่มีตารางพิกเซลของช็อตที่ตก เปิดเก็บตารางความสว่างเฉพาะภาพที่ตกเกณฑ์รายละเอียดสูงสุด 3 ครั้งด้วยเครื่องมือ Debug เดิม อายุ 24 ชั่วโมง
- **ยังต้องยืนยัน** ถ่ายมือขวา 3 ครั้งในแสง ระยะ และพื้นหลังเดิม เก็บ Logcat ครบช่วงถ่ายและตรวจผล หากตกจะใช้ตารางพิกเซลช่วยวิเคราะห์ก่อนเปลี่ยนเกณฑ์

## 2026-11-09 · ทดสอบสลับใบหน้าและฝ่ามือด้วยกล้องจริง

- **ผล** ใบหน้า → มือซ้าย → มือขวา → ใบหน้า เปิดและบันทึกได้ครบในโปรเซสเดียวกัน มือขวาลองใหม่หนึ่งครั้ง ไม่พบ crash ระหว่างลำดับนี้ [ภาพจากคลิป](../build/face-hand-live-20261109/contact-01.png)
- **ฝ่ามือ** มือขวาครั้งแรกตกเกณฑ์รายละเอียดฝ่ามือโดยค่า variance 1.41 ต่ำกว่าขั้นต่ำ 2.00 ครั้งถัดไปได้ 2.84 และบันทึกสำเร็จ ผลรอบนี้ระบุเกณฑ์ที่ตก แต่ยังแยกสาเหตุจากแสง โฟกัส หรือการขยับไม่ได้ด้วย Logcat อย่างเดียว
- **ใบหน้า** หลังรับ JPEG ใช้ 12.2 และ 10.7 วินาทีจนบันทึก จึงยังต้องติดตามเวลารอและการสลับโหมดซ้ำหลายรอบ

## 2026-11-08 · เสถียรภาพตอนเปิดตัวตรวจและถ่ายใหม่

- **งาน** จัดคิวเปิดและปิดตัวตรวจมือของโหมดใบหน้าและฝ่ามือทีละตัว เพราะทั้งสองโหมดใช้ MediaPipe ร่วมกัน แก้ข้อความช่วยเหลือฝ่ามือกรณีวัดขอบนิ้วได้ไม่ครบให้แนะนำพื้นหลัง แสง และการค้างนิ่ง
- **ทดลองเวลาใบหน้า** JPEG เดิม 5 รอบต่อแบบ ให้ผลตรงกันทั้ง 10 รอบ การเตรียมตัวตรวจมือล่วงหน้าใช้ 0.95 วินาทีและลดเวลาโหลดหลังรับภาพจาก 0.99 เหลือ 0 วินาที แต่เวลาตรวจภาพแรกรวม 10.45 เทียบ 10.84 วินาที จึงใช้จังหวะโหลดเดิมในแอป [โหลดเมื่อใช้](../build/face-hand-stability-20261108/face-false.json) · [เตรียมล่วงหน้า](../build/face-hand-stability-20261108/face-true.json)
- **ทดสอบแล้ว** มือถือผ่านชุดเปิดและปิดโมเดลพร้อมกันระหว่างสองโหมด และตรวจภาพฝ่ามือเก่ารวม 5 ข้อ [ผลทดสอบ](../build/face-hand-stability-20261108/hand-instrumentation.txt)
- **สถานะติดตั้ง** รุ่นสุดท้ายสร้าง Debug APK คอมไพล์ Release Kotlin และผ่านชุดทดสอบบนคอมแล้ว Android ปฏิเสธการติดตั้งด้วย `INSTALL_FAILED_INSUFFICIENT_STORAGE` ขณะเหลือพื้นที่ 685 MB เครื่องยังมี APK ทดลองเตรียมตัวตรวจล่วงหน้าจากช่วงทดสอบ
- **เช็กต่อด้วยกล้องจริง** ถ่ายหน้าเปล่า → สลับไปถ่ายมือซ้ายและขวา → กลับมาถ่ายหน้าอีกครั้ง ดูว่าทุกโหมดเปิดได้และบันทึกภาพตามประเภท ช่วงที่ต้องถ่ายซ้ำหรือค้างให้เก็บ Logcat

## 2026-11-08 · เช็กกล้องจริงหลังเทียบจำนวนเธรด

- **ผลจากผู้ใช้** ถ่ายหน้าเปล่า 1 ครั้งบนมือถือ เห็น 2 → 1 → กำลังถ่าย → บันทึกสำเร็จ ตามที่คาด
- **ถัดไป** แยกวัดเวลาเริ่มโมเดลในการถ่ายครั้งแรก รอบนี้ผู้ใช้ยืนยันลำดับการถ่ายและผลบันทึก

## 2026-11-08 · เทียบจำนวนเธรดของโมเดลแบ่งส่วนใบหน้า

- **วิธีทดสอบ** ใช้ APK เดียวบนมือถือเครื่องเดิม เริ่มโปรเซสใหม่ต่อค่าและตรวจ JPEG ลำดับเดิม 5 รอบต่อค่า เทียบ SHA-256 ของภาพ ผลตรวจ และจำนวนเธรดจาก Logcat
- **ผลเวลา** 1, 2 และ 4 เธรดใช้เวลาตรวจรวมรอบแรก 16.43, 12.94 และ 10.12 วินาที ค่ากลางของ 4 รอบหลังโหลดโมเดลคือ 13.20, 9.68 และ 6.82 วินาทีตามลำดับ เฉพาะรันตัวแบ่งส่วนภาพมีค่ากลาง 7.71, 4.07 และ 2.13 วินาที [1 เธรด](../build/face-parser-threads-20261108/threads-1.json) · [2 เธรด](../build/face-parser-threads-20261108/threads-2.json) · [4 เธรด](../build/face-parser-threads-20261108/threads-4.json)
- **ผลตรวจและการเลือกค่า** หน้าเปล่าและแว่นใสผ่าน ภาพหลับตาถูกปฏิเสธตรงกันครบ 15 รอบ ชุดทดสอบบนคอมและคอมไพล์ Release ผ่าน ใช้ค่าอัตโนมัติเดิมที่เลือก 4 เธรดบนเครื่องนี้ ผลเป็นการเล่น JPEG ซ้ำบนมือถือเครื่องเดียว เวลาจากกล้องจริงอาจต่างกัน

## 2026-11-08 · วัดเวลาตรวจใบหน้าจากกล้องจริง

- **ผลทดสอบ** ถ่ายหน้าเปล่าสองครั้งติดกันและบันทึกสำเร็จทั้งคู่ ใช้ 16.5 และ 8.7 วินาทีจากรับ JPEG ถึงบันทึก ผลครั้งที่สองใกล้กับ 8.5 วินาทีในคลิปก่อนแก้ [ภาพจากคลิป](../build/face-speed-live-20261108/contact-01.png)
- **เวลารายขั้น** รอบแรกเทียบรอบถ่ายซ้ำ ตัวตรวจใบหน้า 3.08 เทียบ 1.28 วินาที ตรวจมือ 2.22 เทียบ 0.32 วินาที เตรียมโมเดลแบ่งส่วนภาพ 1.76 วินาทีเทียบประมาณ 1 มิลลิวินาที และรันโมเดลแบ่งส่วนภาพ 3.67 เทียบ 3.22 วินาที
- **ถัดไป** วัดซ้ำด้วย JPEG เดียวกันเพื่อแยกผลจากการรันครั้งแรกและเปรียบเทียบค่าตั้งตัวแบ่งส่วนภาพ รอบนี้ตรวจหลักฐานจากผู้ใช้

## 2026-11-08 · ลดเวลาเตรียมภาพใบหน้าก่อนเข้าโมเดล

- **งาน** คำนวณพิกัดแนวนอนครั้งเดียวต่อภาพและใช้ตารางแปลงค่าสีสำหรับตัวแบ่งส่วนภาพ Logcat กล้องจริงก่อนแก้พบว่า inference ใช้ประมาณ 3.1 วินาที และโหลดตัวแบ่งส่วนภาพรอบแรกเพิ่มประมาณ 1.5 วินาที
- **ทดสอบแล้ว** Debug APK และ Release Kotlin คอมไพล์ผ่าน ชุดทดสอบบนคอมผ่าน 440 ข้อ รวมเทียบค่า tensor 786,432 ค่าตรงทุกบิต ติดตั้งและตรวจ JPEG บนมือถือผ่านครบ 5 รอบ หน้าเปล่าและแว่นใสบันทึกได้ ภาพหลับตาถูกปฏิเสธ [ผลทดสอบ](../build/face-speed-20261108/jpeg-regression.json)
- **เวลา** เทียบ JPEG ชุดเดิมกับรายงาน 6 พ.ย. ค่ากลางของเวลาเตรียมภาพเข้าโมเดลตรวจศีรษะและตัวแบ่งส่วนรวมลดจากประมาณ 309 เป็น 180 มิลลิวินาที การรันทดสอบคนละรอบยังไม่ยืนยันว่าเวลารอรวมลดลง [ผลเดิม](../build/face-usability-20261106/jpeg-regression.json)

## 2026-11-08 · ยืนยันตัวนับถอยหลังด้วยกล้องจริง

- **ค้างนิ่ง** ข้อความแสดง 2 → 1 → กำลังถ่ายใบหน้า โดยไม่พบข้อความตรวจซ้ำขึ้นทับในภาพที่ตรวจทุก 0.1 วินาที กรอบเขียวจนถึงช่วงถ่ายและบันทึกสำเร็จ [ภาพรอบแรก](../build/face-countdown-live-20261108/first-countdown.png)
- **ออกแล้วกลับเข้ากรอบ** Logcat ยืนยันว่าตัวนับรีเซ็ตและไม่มีการสั่งถ่ายตอนออกนอกกรอบ เมื่อกลับมาค้างนิ่งจึงนับใหม่และบันทึกภาพที่สองสำเร็จ [ภาพรอบกลับเข้ากรอบ](../build/face-countdown-live-20261108/second-countdown.png)
- **เวลา** จากเฟรมเริ่มนับถึงเฟรมที่ใช้สั่งถ่าย 2.23 และ 2.20 วินาที ช่วงตรวจและบันทึกหลังรับ JPEG ประมาณ 12.4 และ 8.5 วินาที

## 2026-11-08 · จัดระเบียบไฟล์

- **งาน** ย้ายบันทึกเดิม 22 ไฟล์เข้าหมวดใบหน้า ฝ่ามือ และภาพรวม เพิ่มหน้าเริ่มต้นกับสารบัญ
- **ตรวจแล้ว** ตรวจ SHA-256 ก่อนและหลังย้ายครบทุกไฟล์ และตรวจเส้นทางลิงก์ในเอกสารใหม่

## 2026-11-08 · ตัวนับถอยหลังใบหน้า

- **งาน** ให้ข้อความนับถอยหลังตามสถานะกรอบเขียวและค้างเลขไว้ช่วงตรวจใบหน้าสะดุดชั่วครู่
- **ทดสอบแล้ว** สร้าง APK ผ่านชุดทดสอบโค้ด และผ่านชุดทดสอบข้อความบนมือถือ 1 กรณี ติดตั้งรุ่นแก้แล้ว
- **ยังต้องยืนยัน** ลองกล้องจริงหลังแก้ข้อความ ส่วนคลิปก่อนแก้ยืนยันว่ากรอบเขียวค้าง ถ่ายได้ และรีเซ็ตเมื่อออกนอกกรอบ [ภาพช่วงนับก่อนแก้](../build/green-shutter-review.png)

## 2026-11-06 · กรอบเขียวช่วงถ่าย

- **งาน** กรอบเขียวต่อเนื่องตั้งแต่เริ่มนับ 2 วินาทีจนกล้องรับภาพ
- **ทดสอบแล้ว** ชุดทดสอบโค้ด 439 ข้อและหน้าจอบนมือถือ 4 กรณีผ่าน [รายละเอียด](face/FACE_GREEN_HOLD_2026-11-06.md)

## 2026-11-06 · ปรับการใช้งานและทดสอบทั้งสองโหมด

- **ใบหน้า** ย่อคำแนะนำ เพิ่มสถานะตรวจภาพและเวลารอ [รายละเอียด](face/FACE_USABILITY_2026-11-06.md)
- **ฝ่ามือ** ปรับคุณภาพ JPEG หลังครอปและการวัดรายละเอียดเมื่อแสงไม่สม่ำเสมอ [รายละเอียด](hand/HAND_IMPLEMENTATION_2026-11-06.md)
- **ผลกล้องจริง** หน้าเปล่าและแว่นใสผ่าน คลุมศีรษะและหลับตาถูกปฏิเสธ มือซ้ายและขวาบันทึกได้ มีบางรอบที่ต้องถ่ายมือซ้ำเพราะวัดความชัดของขอบนิ้วได้ไม่ครบ [ผลคลิป](project/DEMO_REVIEW_2026-11-06_2215.md)

ดูรอบก่อนหน้านี้ใน [สารบัญเอกสาร](README.md)
# 2026-11-30 · Fix finger-edge rise crossing directions

- **Change** Updated `measureFingerEdges` so the 10% crossing is searched away from the palm center and the 90% crossing toward the center, with offset direction mapped to increasing profile indices.
- **Verification** Inspected the focused source diff. Gradle and adb were not run as requested.
- **Remaining check** Compile and device behavior remain for the authorized verification round.

