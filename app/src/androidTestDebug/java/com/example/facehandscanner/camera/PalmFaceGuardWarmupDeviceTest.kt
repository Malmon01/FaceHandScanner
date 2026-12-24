package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Debug
import android.os.SystemClock
import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.facehandscanner.MainActivity
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith

/** 2026-12-24 measurement only: cost of the first face check on a palm photo, with and without a blank warm-up. */
@RunWith(AndroidJUnit4::class)
class PalmFaceGuardWarmupDeviceTest {
    @Test
    fun measure() {
        val warm = InstrumentationRegistry.getArguments().getString("warm") == "true"
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        // An open activity keeps the Tecno power manager from freezing the process.
        ActivityScenario.launch(MainActivity::class.java).use {
            val source = checkNotNull(File(context.filesDir, "hand_debug_saved").listFiles { f -> f.name.endsWith(".jpg") }
                ?.maxByOrNull { it.name }) { "no saved palm photo" }
            val full = BitmapFactory.decodeFile(source.path)
            val crop = Bitmap.createBitmap(full, (full.width - 720) / 2, (full.height - 720) / 2, 720, 720)
            val palm = File(context.cacheDir, "guard_palm.jpg")
            val blank = File(context.cacheDir, "guard_blank.jpg")
            palm.outputStream().use { crop.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            blank.outputStream().use {
                Bitmap.createBitmap(320, 320, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GRAY) }
                    .compress(Bitmap.CompressFormat.JPEG, 90, it)
            }
            Thread.sleep(1500)
            try {
                HandFaceInPhotoGuard().use { guard ->
                    val pssBefore = Debug.getPss()
                    fun timed(file: File): Long {
                        val started = SystemClock.elapsedRealtime()
                        guard.countFaces(file)
                        return SystemClock.elapsedRealtime() - started
                    }
                    val opened = SystemClock.elapsedRealtime()
                    guard.prepare()
                    val prepareMs = SystemClock.elapsedRealtime() - opened
                    val warmMs = if (warm) timed(blank) else -1L
                    val pssWarm = Debug.getPss()
                    val times = List(4) { timed(palm) }
                    Log.i("GuardWarmup", "warm=$warm prepareMs=$prepareMs warmMs=$warmMs palmMs=$times " +
                        "pssKb=$pssBefore,$pssWarm,${Debug.getPss()}")
                }
            } finally {
                palm.delete()
                blank.delete()
            }
        }
    }
}
