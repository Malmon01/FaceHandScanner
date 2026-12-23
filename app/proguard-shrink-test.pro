# Only for -PshrinkDebug=true: instrumented tests call these libraries from the test APK.
-keep class kotlin.** { *; }
-keep class kotlinx.** { *; }
-keep class androidx.** { *; }
