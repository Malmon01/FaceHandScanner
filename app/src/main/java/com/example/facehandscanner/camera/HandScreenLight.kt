package com.example.facehandscanner.camera

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.facehandscanner.BuildConfig
import java.io.File

internal object HandScreenLight {
    fun isOn(handMode: Boolean, isFront: Boolean, offForTest: Boolean): Boolean =
        handMode && isFront && !offForTest

    val INK = Color(0xFF202124)
}

@Composable
internal fun rememberHandScreenLight(handMode: Boolean, isFront: Boolean): Boolean {
    val context = LocalContext.current
    val offForTest = remember(context) {
        BuildConfig.DEBUG && runCatching {
            File(context.filesDir, "memtest.txt").takeIf { it.exists() }
                ?.readText()?.contains("no_screen_light") == true
        }.getOrDefault(false)
    }
    return HandScreenLight.isOn(handMode, isFront, offForTest)
}

@Composable
internal fun HandScreenBrightness(on: Boolean) {
    val context = LocalContext.current
    val activity = remember(context) {
        generateSequence(context) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>()
            .firstOrNull()
    }
    DisposableEffect(activity, on) {
        val window = activity?.window
        val previous = if (on && window != null) {
            window.attributes.screenBrightness.also {
                window.attributes = window.attributes.apply {
                    screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
                }
                Log.i("HandScreenLight", "event=on previous=$it")
            }
        } else null
        onDispose {
            if (previous != null && window != null) {
                window.attributes = window.attributes.apply { screenBrightness = previous }
                Log.i("HandScreenLight", "event=off")
            }
        }
    }
}
