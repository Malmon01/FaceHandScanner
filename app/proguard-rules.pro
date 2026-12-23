# 2026-12-23: MediaPipe tasks and ONNX Runtime ship no consumer rules and are called from native code by name.
-keep class com.google.mediapipe.** { *; }
-keep class ai.onnxruntime.** { *; }
# MediaPipe options are protobuf-lite messages whose fields are read by reflection.
-keepclassmembers class * extends com.google.protobuf.GeneratedMessageLite { <fields>; }
# Our own code is small: keep it whole so logs and crash reports stay readable.
-keep class com.example.facehandscanner.** { *; }
-keepattributes SourceFile,LineNumberTable
# Referenced by MediaPipe but not shipped in its AAR (also absent from unshrunk builds); the app does not call them.
-dontwarn com.google.auto.value.extension.memoized.Memoized
-dontwarn com.google.mediapipe.proto.CalculatorProfileProto$CalculatorProfile
-dontwarn com.google.mediapipe.proto.GraphTemplateProto$CalculatorGraphTemplate
# ML Kit creates these by name; its own rule keeps the classes but not their constructors (faces: NullPointerException).
-keepclassmembers class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
# MediaPipe's logger looks for its own class name on the stack (hands: "no caller found on the stack").
-keep class com.google.common.flogger.** { *; }
