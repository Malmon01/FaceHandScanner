package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Debug
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.imagesegmenter.ImageSegmenter
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 2026-12-23, measurement only. On 2026-11-24 closing the photo models after every photo leaked ~16 MB per photo and
 * the leaking model was not identified. This creates, runs and closes ONE model type per process, 10 rounds
 * (-e model selfie|hair|mesh|hand), and logs the native heap while the model is loaded and after close().
 * selfiePath and selfieFd load the same segmenter without handing MediaPipe a model buffer. A watchdog logs the
 * stacks when a round takes longer than 8 s.
 */
@RunWith(AndroidJUnit4::class)
class PhotoModelReleaseLeakDeviceTest {
    private fun nativeMb(): Double {
        step = "gc"; System.gc(); Thread.sleep(250)
        return Debug.getNativeHeapAllocatedSize() / 1048576.0
    }

    @Volatile private var step = "start"
    @Volatile private var beat = android.os.SystemClock.elapsedRealtime()

    private fun watchdog(owner: Thread) = Thread {
        while (true) {
            Thread.sleep(1000)
            if (android.os.SystemClock.elapsedRealtime() - beat < 8000) continue
            Log.i("PhotoModelLeak", "STUCK step=$step")
            Thread.getAllStackTraces().filter { (t, frames) -> t === owner || frames.any { "mediapipe" in it.className } }
                .forEach { (t, frames) -> Log.i("PhotoModelLeak", "STACK ${t.name} ${t.state}: ${frames.take(14).joinToString(" < ")}") }
            return@Thread
        }
    }.apply { isDaemon = true; start() }

    private fun direct(context: android.content.Context, base: BaseOptions.Builder): AutoCloseable {
        val segmenter = ImageSegmenter.createFromOptions(context, ImageSegmenter.ImageSegmenterOptions.builder()
            .setBaseOptions(base.setDelegate(Delegate.CPU).build()).setRunningMode(RunningMode.IMAGE)
            .setOutputCategoryMask(true).setOutputConfidenceMasks(false).build())
        val image = BitmapImageBuilder(Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)).build()
        try { segmenter.segment(image).categoryMask().ifPresent { it.close() } } finally { image.close() }
        return AutoCloseable { segmenter.close() }
    }

    @Test fun createRunClose() {
        // Without a visible screen the Tecno power manager freezes this process after a few seconds.
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val screen = instrumentation.startActivitySync(android.content.Intent(instrumentation.targetContext,
            com.example.facehandscanner.MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        watchdog(Thread.currentThread())
        val model = InstrumentationRegistry.getArguments().getString("model") ?: "selfie"
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val bitmap = Bitmap.createBitmap(1200, 1600, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GRAY) }
        val pixels = FaceBitmapPixels(bitmap)
        val region = FacePixelRegion(100, 200, 1100, 1400)
        val start = nativeMb()
        repeat(10) { round ->
            val began = android.os.SystemClock.elapsedRealtime(); beat = began; step = "create_run"
            val closeable: AutoCloseable = when (model) {
                "selfie" -> FaceSegmentation(context).also { it.labels(pixels, region) }
                "hair" -> FaceHairSegmentation(context).also { it.labels(pixels, region) }
                "mesh" -> FaceMeshShadow(context).also { it.observe(bitmap, null, null) }
                "hand" -> FaceHandGuard(context, photo = true).also { it.scan(bitmap, 0L, 0L) }
                "selfiePath" -> direct(context, BaseOptions.builder().setModelAssetPath(FaceSegmentation.ASSET))
                "selfieFd" -> {
                    // MediaPipe reads the whole descriptor, so the model must be a plain file, not an APK slice.
                    val file = java.io.File(context.cacheDir, "leak_test_selfie.tflite")
                    context.assets.open(FaceSegmentation.ASSET).use { input -> file.outputStream().use { input.copyTo(it) } }
                    android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                        direct(context, BaseOptions.builder().setModelAssetFileDescriptor(fd.fd))
                    }.also { file.delete() }
                }
                else -> error("Unknown model $model")
            }
            val ms = android.os.SystemClock.elapsedRealtime() - began
            val loaded = nativeMb()
            step = "close"; closeable.close()
            Log.i("PhotoModelLeak", "model=$model round=${round + 1} loadAndRunMs=$ms loadedMb=${"%.1f".format(loaded)} " +
                "closedMb=${"%.1f".format(nativeMb())} startMb=${"%.1f".format(start)}")
        }
        beat = Long.MAX_VALUE / 2
        instrumentation.runOnMainSync { screen.finish() }
    }
}
