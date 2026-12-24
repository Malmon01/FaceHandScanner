# TASK 2026-12-24: the screen lights the palm (front camera, hand mode)

User approved. Do ALL items. The work log entry AGENTS.md asks for is written by Claude at the end of this same round, so that rule is met without you editing docs. Do not build. Edit ONLY the files named here. Do not touch docs. Do not change or retype any Thai text. Keep geometry, sizes and all acceptance limits exactly as they are.
Folder: `app/src/main/java/com/example/facehandscanner/camera/`

1. New file `HandScreenLight.kt`:
   - `internal object HandScreenLight` with `fun isOn(handMode: Boolean, isFront: Boolean, offForTest: Boolean): Boolean = handMode && isFront && !offForTest`, and `val INK = Color(0xFF202124)`.
   - `@Composable internal fun rememberHandScreenLight(handMode: Boolean, isFront: Boolean): Boolean`. `offForTest` is read once with `remember(context)`: only when `BuildConfig.DEBUG`, true if `files/memtest.txt` contains `no_screen_light` (same runCatching style as CameraPreview.kt line 76).
   - `@Composable internal fun HandScreenBrightness(on: Boolean)`: finds the Activity by unwrapping `ContextWrapper` from `LocalContext.current`. `DisposableEffect(activity, on)`: when on and the window exists, remember the previous `window.attributes.screenBrightness`, set it to `WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL` by assigning a changed `attributes` back to the window, log `Log.i("HandScreenLight", "event=on previous=$previous")`; `onDispose` puts the previous value back and logs `event=off`. When off: do nothing.
2. `HandGuideOverlay.kt`: add parameter `screenLight: Boolean = false` to `HandGuideOverlay` (last parameter). Outside mask: `if (screenLight) Color.White.copy(alpha = 0.95f) else Color.Black.copy(alpha = 0.85f)`. Border: `if (screenLight) HandScreenLight.INK else Color.White`.
3. `HandGuidanceOverlay.kt`: add parameter `screenLight: Boolean = false` (last). Background `Color.White` when on, else the current colour. Both texts `HandScreenLight.INK` when on, else `Color.White`.
4. `HandCameraPreview.kt`: add parameter `screenLight: Boolean = false` (last) to `HandCameraPreview`; pass it to both overlays.
5. `CameraScreen.kt`, in the `else if (permissionGranted)` branch only:
   - `val screenLight = rememberHandScreenLight(scanMode == ScanMode.HAND, lensFacing == LensFacing.FRONT)` and `HandScreenBrightness(screenLight)` before `ScanViewportLayout`.
   - Wrap `ScanViewportLayout(...)` in `FaceHandScannerTheme(darkTheme = if (screenLight) false else isSystemInDarkTheme())`, always the same structure, and inside it `CompositionLocalProvider(LocalContentColor provides if (screenLight) MaterialTheme.colorScheme.onSurface else <the LocalContentColor.current read outside the theme>)`.
   - Layout modifier: `if (screenLight) modifier.background(Color.White) else modifier`.
   - Pass `screenLight = screenLight` to `HandCameraPreview`.
6. New unit test `app/src/test/java/com/example/facehandscanner/camera/HandScreenLightTest.kt` (JUnit4, like the other tests there): on for hand + front; off for face mode, the back camera, and the test switch.
