plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.aboutlibraries)
}

// Open-source notices screen. Collected at build time, no network at build or run time.
// Bundled models (not Maven artifacts) are added from config/libraries and config/licenses.
aboutLibraries {
    offlineMode = true
    collect {
        configPath = file("config")
    }
}

android {
    // Uncompressed so ModelAssets can memory-map ONNX files instead of inflating them onto the Java heap.
    androidResources {
        noCompress += "onnx"
        noCompress += "tflite"
    }
    namespace = "com.example.facehandscanner"
    compileSdk {
        version = release(37)
    }


    defaultConfig {
        applicationId = "com.example.facehandscanner"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Zero preserves the existing automatic policy. Overrides are Debug-only.
        buildConfigField("int", "FACE_PARSER_THREADS", "0")
        // Empty keeps the measured device tier. Overrides are Debug-only and can only lower it.
        buildConfigField("String", "DEVICE_TIER", "\"\"")
        buildConfigField("boolean", "HAND_CAPTURE_DIAGNOSTICS", "false")
        // Optional device-test build; ordinary builds still include all supported ABIs.
        providers.gradleProperty("faceTestAbi").orNull?.let { abi ->
            require(abi in setOf("armeabi-v7a", "arm64-v8a")) { "Unsupported faceTestAbi" }
            ndk { abiFilters += abi }
        }
    }

    buildTypes {
        debug {
            // Image diagnostics perform synchronous PNG writes. Enable only for a
            // paired evidence run, never for ordinary hand stability/speed testing.
            val handDiagnostics = providers.gradleProperty("handCaptureDiagnostics").orNull
            require(handDiagnostics == null || handDiagnostics in setOf("true", "false")) {
                "handCaptureDiagnostics must be true or false"
            }
            buildConfigField("boolean", "HAND_CAPTURE_DIAGNOSTICS", handDiagnostics ?: "false")
            val parserThreads = providers.gradleProperty("faceParserThreads").orNull?.let {
                require(it in setOf("1", "2", "4")) { "faceParserThreads must be 1, 2 or 4" }
                it
            } ?: "0"
            buildConfigField("int", "FACE_PARSER_THREADS", parserThreads)
            // Opt in with -PdeviceTier=low|mid to rehearse a smaller device on a stronger phone.
            val deviceTier = providers.gradleProperty("deviceTier").orNull?.also {
                require(it in setOf("low", "mid", "high")) { "deviceTier must be low, mid or high" }
            } ?: ""
            buildConfigField("String", "DEVICE_TIER", "\"$deviceTier\"")
            // Opt in with -PfaceOccJpegEnabled=true for comparison builds.
            buildConfigField("boolean", "FACE_OCC_JPEG_ENABLED",
                providers.gradleProperty("faceOccJpegEnabled").orNull?.toBooleanStrictOrNull()?.toString() ?: "false")
            // Test only: a debug build shrunk with the Release rules, so the replay tests can check them.
            if (providers.gradleProperty("shrinkDebug").orNull == "true") {
                isDebuggable = false // R8 only optimizes fully, as in Release, when the build is not debuggable
                isMinifyEnabled = true
                proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro", "proguard-shrink-test.pro")
            }
        }
        release {
            buildConfigField("boolean", "FACE_OCC_JPEG_ENABLED", "false")
            isDebuggable = false

            // ใช้กุญแจสำหรับทดสอบ เพื่อติดตั้งบนโทรศัพท์เครื่องเดิม
            signingConfig = signingConfigs.getByName("debug")

            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    // Release ships one APK per CPU type so a phone installs only its own native libraries.
    // Debug keeps the single app-debug.apk used by Android Studio and the device-test workflow.
    splits {
        abi {
            // A single-ABI device-test build (-PfaceTestAbi) already limits the APK and cannot be combined with splits.
            isEnable = gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) } &&
                providers.gradleProperty("faceTestAbi").orNull == null
            reset()
            include("armeabi-v7a", "arm64-v8a")
            isUniversalApk = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    testOptions {
        // Pure rule objects log via android.util.Log; JVM unit tests use the no-op stub.
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {

    // ระบบตรวจมือและจุดข้อต่อนิ้ว
    implementation("com.google.mediapipe:tasks-vision:0.10.26.1")


    // 2026-11-26 C10-3: CameraX removed; the app opens the camera with the platform Camera2 API (android.hardware.camera2).

    // Offline classifiers for hats, sunglasses and masks (bundled ONNX assets).
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.24.3")

    // ตรวจใบหน้า: รวมโมเดลไว้ในแอป
    implementation("com.google.mlkit:face-detection:16.1.7")

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.aboutlibraries.compose.m3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
