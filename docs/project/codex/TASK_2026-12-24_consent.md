# TASK 2026-12-24: consent before scanning and in-app privacy policy (test builds only)

User approved. Write the code for items 1-4 now; the plan is final, so do not stop to ask. Do not build. Claude writes the work log entry AGENTS.md asks for and edits MainActivity.kt itself.
Never type or change Thai text: use `ui/PrivacyText.kt` (written by Claude, do not edit). Follow the style of `camera/SavedPhotosScreen.kt`.
App folder: `app/src/main/java/com/example/facehandscanner/`.

1. New `core/ConsentStore.kt`, plain java.io so JVM tests can run it: `internal class ConsentStore(filesDir: File, private val version: Int)`, file `consent.properties` in filesDir.
   - `fun givenAt(): Long?`: the time, only when the file is readable, its version equals `version` and the time is > 0; otherwise null. Never throws.
   - `fun give(nowMs: Long): Boolean`: write a temp file next to it, then rename over the old one; true only when `givenAt() == nowMs` afterwards; no temp file left behind; never throws.
   - `fun withdraw(): Boolean`: delete the file; true when it no longer exists.
   - `internal object ConsentGate { val ENABLED = BuildConfig.DEBUG }` with a KDoc line: blank policy fields must be filled before Release turns this on.
2. New `ui/PrivacyScreens.kt`:
   - `@Composable internal fun ConsentContent(onAgree: () -> Boolean, onDecline: () -> Unit, modifier: Modifier = Modifier)`: title, the points as a list, a READ_POLICY text button that opens the policy dialog without the withdraw part, DECLINE_NOTE, and at the bottom DECLINE and AGREE as two `OutlinedButton`s of equal width and identical style, min 48 dp. The text part scrolls; the buttons stay visible. When `onAgree()` returns false show SAVE_FAILED in error color.
   - `@Composable internal fun PrivacyPolicyDialog(onDismiss: () -> Unit, showConsent: Boolean, onWithdrawn: () -> Unit = {})`: full-size dialog like SavedPhotosScreen (same DialogProperties and status bar handling), title, CLOSE, scrolling EFFECTIVE, INTRO and SECTIONS. When `showConsent`: below the scrolling text `givenAt(savedPhotoDate(ms))` or NOT_GIVEN, and when given a WITHDRAW outlined button in error color.
   - Withdraw asks first (WITHDRAW_TITLE, WITHDRAW_TEXT, WITHDRAW_CONFIRM, CANCEL). Then on `Dispatchers.IO` inside `withContext(NonCancellable)`: first `ConsentStore.withdraw()`; when false show WITHDRAW_FAILED and delete nothing; when true `SavedPhotoStore.deleteAll()` and show WITHDRAWN or WITHDRAWN_PHOTOS_LEFT, then call `onWithdrawn()`. While running show WITHDRAWING, disable the buttons and ignore dismiss. Exceptions count as failure of that step. Log only success flags, tag `Consent`.
3. `camera/ScannerModal.kt`: when `ConsentGate.ENABLED` and `ConsentStore(filesDir, PrivacyText.VERSION).givenAt()` is null, show `ConsentContent` in the place of `CameraScreen`, so nothing of the camera or models is composed. AGREE: `give(System.currentTimeMillis())`, then show `CameraScreen`. DECLINE: `onDismiss()`.
4. New JVM test `app/src/test/java/com/example/facehandscanner/core/ConsentStoreTest.kt`: nothing given; give then read; another version is not valid; damaged file is not valid; withdraw; withdraw when nothing was given is true; no temp file left; `give` returns false when filesDir cannot be written (pass a filesDir whose parent path is a regular file).
