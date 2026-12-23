package com.example.facehandscanner.camera

import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.test.platform.app.InstrumentationRegistry
import com.example.facehandscanner.core.StorageFull
import org.junit.Test
import java.io.File

/** 2026-12-23: shows the real failure dialogs with no camera and no photo; screenshots go to cache/storage_full. */
class StorageFullDialogDeviceTest {
    @Test fun captureDialogs() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val out = File(context.cacheDir, "storage_full").apply { mkdirs() }
        fun shot(name: String, content: @Composable () -> Unit) {
            val activity = instrumentation.startActivitySync(Intent(context, ComponentActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as ComponentActivity
            instrumentation.runOnMainSync { activity.setContent { MaterialTheme { content() } } }
            SystemClock.sleep(1500)
            val image = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
            File(out, "$name.png").outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            instrumentation.runOnMainSync { activity.finish() }
        }
        shot("face_full") { FaceCaptureFailureDialog(StorageFull.MESSAGE, onClose = {}, onRetake = {}) }
        shot("face_other") { FaceCaptureFailureDialog("other reason", onClose = {}, onRetake = {}) }
        shot("palm_full") { HandCaptureFailureDialog(StorageFull.MESSAGE) {} }
        shot("palm_other") { HandCaptureFailureDialog("other reason") {} }
    }
}
