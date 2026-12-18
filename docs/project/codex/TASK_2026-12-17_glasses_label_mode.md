# TASK 2026-12-17: Glasses labelling mode (TEST BUILDS ONLY)

## Goal

D3 (glasses reflection and soft eyes behind the lens) cannot be solved with pixel thresholds. We need several hundred face photos with glasses, each labelled by a person as "eyes clear" or "eyes not clear", to train our own model later.

Test builds already keep the raw JPEG of every face shot:
- `FaceDebugRejectedPhotos.keep` writes it to `files/face_rejected` or `files/face_debug_saved`.
- Each folder keeps at most 300 files, so old photos are pruned.

This task adds a mode in test builds. When it is on, the face result screen shows two label buttons, and the labelled photo is copied to a folder that is never pruned.

**Release builds must behave exactly as today:** no UI, no files. Guard every new path with `com.example.facehandscanner.BuildConfig.DEBUG`.

## Changes

### 1. New file `app/src/main/java/com/example/facehandscanner/camera/GlassesLabelStore.kt`
- KDoc: "2026-12-17, user approved: TEST BUILDS ONLY. Labels for the D3 glasses dataset; files stay in app private storage and are pulled with adb; never uploaded."
- `internal object GlassesLabelStore` with:
  - `const val DIR = "glasses_labels"`
  - `const val MODE_FILE = "glasses_label_mode.txt"`
  - `enum class Label(val code: String, val text: String)`:
    - `CLEAR("eyes_clear", "ตาชัด ควรผ่าน")`
    - `UNCLEAR("eyes_unclear", "ตาไม่ชัด/แสงทับตา ควรไม่ผ่าน")`
  - `fun isOn(filesDir: File): Boolean`: true when `MODE_FILE` exists.
  - `fun setOn(filesDir: File, on: Boolean)`: create it (empty) or delete it.
  - `fun label(filesDir: File, sourceDir: String, stem: String, label: Label, appOutcome: String, appMessage: String?, nowMs: Long = System.currentTimeMillis()): Boolean`
    - Copy `<stem>.jpg` (required; return false if missing) from `File(filesDir, sourceDir)` into `File(filesDir, DIR)`, overwriting.
    - Also copy `<stem>.txt` and `<stem>.log.txt` if they exist.
    - Write `<stem>.label.json` with `org.json.JSONObject`:
      - `schema=1`, `stem`, `sourceDir`, `label` (the code), `appOutcome` ("saved" or "rejected"), `appMessage` (or JSONObject.NULL), `labeledAtMs`
    - Overwriting the json lets the user change the label.
    - Catch exceptions, log a warning with tag `GlassesLabel`, and return false. On success log `event=glasses_labeled stem=... label=... appOutcome=...`.
  - Never delete or prune anything in `DIR`.

### 2. `FaceDebugRejectedPhotos.keep`
- Return `String?`: the stem `"${stamp}_rot$rotation"` on success, null when the photo was skipped or failed.
- Existing callers that ignore the value keep compiling.

### 3. `CameraPreview.kt` (face camera)
- Add state `var lastKept by remember(lensFacing) { mutableStateOf<Pair<String, String>?>(null) }`, meaning (sourceDir, stem).
- In the worker `finally` block, capture the stem returned by the two `keep` calls into a local val, with dir `FaceDebugRejectedPhotos.DIR` or `DIR_SAVED`.
- In the existing final `main.execute { ... }` block that shows the result, set `lastKept` to it.
  - Only when the result is actually shown, i.e. in the same branches that set `rejectedPhoto` or `savedFace`.
- Wherever retake/restart clears `rejectedPhoto` / `savedFace`, also set `lastKept = null`.
- Pass to both `SavedFaceCaptureDialog(...)` and `FaceCaptureFailureDialog(...)` a new trailing optional parameter `labelSlot: (@Composable () -> Unit)? = null`.
  - Pass a non-null slot only when `BuildConfig.DEBUG && GlassesLabelStore.isOn(context.filesDir)`.
  - The slot renders `GlassesLabelButtons(lastKept, appOutcome, appMessage)`:
    - `appOutcome` is "rejected" with the reject text, or "saved" with null.

### 4. `GlassesLabelButtons` (in `GlassesLabelStore.kt` or a small new composable file)
- If `kept == null`, show the text "กำลังเก็บรูป..." (the saved path keeps the file slightly after the dialog opens).
- Otherwise show:
  - the title "ติดป้ายรูปแว่น (รุ่นทดสอบ)"
  - two `OutlinedButton`s, full width, min height 48.dp, one per `Label`, with the label text
- On tap, call `GlassesLabelStore.label(...)` on a background thread (`Thread { }.start()` is fine), then post the result back to the UI.
- Show "ติดป้ายแล้ว: <label text>" or "ติดป้ายไม่สำเร็จ".
- Allow tapping the other button to change the label.
- Remember the chosen label keyed by stem.

### 5. Dialogs
- `FaceCaptureFailureDialog` and `SavedFaceCaptureDialog` get `labelSlot: (@Composable () -> Unit)? = null` as the last parameter.
- Render it just above the main "ถ่ายใหม่" button.
- Nothing else in the dialogs changes.

### 6. Toggle on the face instructions screen (`ScanInstructions.kt`)
- Only when `BuildConfig.DEBUG` and this is the face (not hand) screen, add a Row with a Checkbox and the text "โหมดเก็บรูปแว่น (รุ่นทดสอบ) ขอความยินยอมก่อนถ่ายคนอื่น".
- It reads its initial value from `GlassesLabelStore.isOn(context.filesDir)` and calls `setOn` on change.
- Place it below the existing steps, before the start button.
- If `ScanInstructions` has no context, use `LocalContext.current`.

## Tests

Add a new JVM unit test `GlassesLabelStoreTest` using a temp dir (`kotlin.io.path.createTempDirectory`). Cases:
1. `setOn`/`isOn` round-trip.
2. `label` copies the jpg, txt and log.txt and writes json with the expected fields. Read it back with `org.json.JSONObject`. If org.json is not usable in JVM unit tests, check the presence and key text of the file instead.
3. A missing jpg returns false and writes no json.
4. Relabelling overwrites the json label.
5. Nothing in `DIR` is ever deleted: label 3 stems, and all 3 remain.

## Do not
- change any face check, threshold, message or the Release behaviour
- touch the hand code
- run gradle, adb or git
