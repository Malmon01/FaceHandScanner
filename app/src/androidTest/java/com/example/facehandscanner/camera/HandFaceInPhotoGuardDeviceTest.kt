package com.example.facehandscanner.camera

import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Calendar
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class HandFaceInPhotoGuardDeviceTest {
    @Test fun savedPalmPhotosRejectExactlyTheKnownFacePhotos() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        // Some devices freeze a background test process; bring the test-only activity forward first.
        instrumentation.uiAutomation.executeShellCommand(
            "am start -W -n ${context.packageName}/androidx.activity.ComponentActivity"
        ).use { descriptor -> java.io.FileInputStream(descriptor.fileDescriptor).use { it.readBytes() } }

        val cutoff = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 11, 15, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val palmsDirectory = File(context.filesDir, "hand_captures/palms")
        val files = palmsDirectory.listFiles()
            ?.filter { it.isFile && it.extension.equals("jpg", ignoreCase = true) && it.lastModified() <= cutoff }
            ?.sortedBy { it.name }
            .orEmpty()
        val expected = setOf(
            "right_8f9ed0ce-c3a8-4ed3-ad18-39c5ed490224.jpg",
            "right_81ccc4ca-57d4-47f4-a942-c1e08fd3ef1f.jpg",
            "right_c9635a79-7aae-49c1-bda6-585b51177c4a.jpg",
            "right_b39356f6-fc5a-418c-b3a6-76082f505cb1.jpg"
        )
        val rejected = mutableSetOf<String>()
        val guard = HandFaceInPhotoGuard()
        val worker = Executors.newSingleThreadExecutor()
        try {
            worker.submit { guard.prepare() }.get(30, TimeUnit.SECONDS)
            for (file in files) {
                val started = android.os.SystemClock.elapsedRealtime()
                val faceCount = worker.submit<Int> { guard.countFaces(file) }.get(10, TimeUnit.SECONDS)
                val reject = HandFaceInPhotoRules.rejects(faceCount)
                if (reject) rejected += file.name
                Log.i("HandFaceGuardTest", "file=${file.name} rejected=$reject ms=${android.os.SystemClock.elapsedRealtime() - started}")
            }
        } finally {
            worker.submit { guard.close() }.get(30, TimeUnit.SECONDS)
            worker.shutdown()
            assertTrue("Face detector worker did not stop", worker.awaitTermination(30, TimeUnit.SECONDS))
        }
        Log.i("HandFaceGuardTest", "total=${files.size} rejected=${rejected.size}")
        assertTrue("Expected saved palm JPEGs from before the cutoff", files.isNotEmpty())
        assertEquals(expected, rejected)
    }
}
