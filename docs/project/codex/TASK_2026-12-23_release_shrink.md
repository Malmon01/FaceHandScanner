# TASK 2026-12-23: shrink Release, drop x86 APKs, turn off Android backup

User approved 2026-12-23. Edit only the files below, with apply_patch. No Kotlin code changes. Do not run Gradle, adb or git. Do not touch docs/.

1. New `app/proguard-rules.pro`, exactly:
```
# 2026-12-23: MediaPipe tasks and ONNX Runtime ship no consumer rules and are called from native code by name.
-keep class com.google.mediapipe.** { *; }
-keep class ai.onnxruntime.** { *; }
# MediaPipe options are protobuf-lite messages whose fields are read by reflection.
-keepclassmembers class * extends com.google.protobuf.GeneratedMessageLite { <fields>; }
# Our own code is small: keep it whole so logs and crash reports stay readable.
-keep class com.example.facehandscanner.** { *; }
-keepattributes SourceFile,LineNumberTable
```
2. New `app/proguard-shrink-test.pro`, exactly:
```
# Only for -PshrinkDebug=true: instrumented tests call these libraries from the test APK.
-keep class kotlin.** { *; }
-keep class kotlinx.** { *; }
-keep class androidx.** { *; }
```
3. `app/build.gradle.kts`:
   - release: replace the `optimization { enable = false }` block with `isMinifyEnabled = true`, `isShrinkResources = true` and `proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")`.
   - debug: at the end of the block add: when Gradle property `shrinkDebug` equals "true", set `isMinifyEnabled = true` and `proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro", "proguard-shrink-test.pro")`. Without the property debug stays unshrunk. Add the comment `// Test only: a debug build shrunk with the Release rules, so the replay tests can check them.`
   - splits: `include("armeabi-v7a", "arm64-v8a")`, with the comment `// MediaPipe ships no x86 library, so the hand scan cannot run there.`
   - `faceTestAbi`: allow only the same two ABIs.
4. `app/src/main/AndroidManifest.xml`: `android:allowBackup="false"`; keep the two rules attributes.
5. `app/src/main/res/xml/backup_rules.xml` and `data_extraction_rules.xml`: as the first exclude of `<full-backup-content>`, `<cloud-backup>` and `<device-transfer>` add `<exclude domain="file" path="." />`. Keep all existing lines.
