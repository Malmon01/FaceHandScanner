package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

class HandFaceInCropReplayDeviceTest {
    @Test
    fun replayFaceDetectionOnSavedCrops() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        // Tecno Hiber freezes a background test process: bring the test-only empty activity forward first (as FaceUsabilityLayoutTest does).
        instrumentation.uiAutomation.executeShellCommand("am start -W -n ${context.packageName}/androidx.activity.ComponentActivity").use { descriptor ->
            java.io.FileInputStream(descriptor.fileDescriptor).use { it.readBytes() }
        }
        val captures = File(context.filesDir, "hand_captures")
        val files = buildList {
            captures.listFiles()?.filter { it.isFile && it.extension.equals("jpg", ignoreCase = true) }
                ?.sortedBy { it.name }?.forEach { add("hand" to it) }
            File(captures, "palms").listFiles()
                ?.filter { it.isFile && it.extension.equals("jpg", ignoreCase = true) }
                ?.sortedBy { it.name }?.forEach { add("palm" to it) }
        }

        val fast = FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
                .setMinFaceSize(0.1f)
                .build()
        )
        val accurate = FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                .setMinFaceSize(0.1f)
                .build()
        )
        val outputDirectory = File(context.cacheDir, "face_in_hand")
        check(outputDirectory.isDirectory || outputDirectory.mkdirs())
        val csv = File(outputDirectory, "results.csv")
        var succeeded = 0
        var failed = 0
        try {
            csv.bufferedWriter().use { writer ->
                writer.appendLine("kind,file,width,height,fastCount,fastMaxAreaRatio,fastBoxes,accCount,accMaxAreaRatio,accBoxes,accLeftEyeOpen,accRightEyeOpen,error")
                for ((kind, file) in files) {
                    val started = android.os.SystemClock.elapsedRealtime()
                    var bitmap: Bitmap? = null
                    var width = 0
                    var height = 0
                    var fastFaces: List<Face> = emptyList()
                    var accurateFaces: List<Face> = emptyList()
                    var error = ""
                    try {
                        val decoded = BitmapFactory.decodeFile(file.absolutePath)
                            ?: throw IllegalArgumentException("BitmapFactory.decodeFile returned null")
                        bitmap = decoded
                        width = decoded.width
                        height = decoded.height
                        val image = InputImage.fromBitmap(decoded, 0)
                        fastFaces = Tasks.await(fast.process(image), 10, TimeUnit.SECONDS)
                        accurateFaces = Tasks.await(accurate.process(image), 10, TimeUnit.SECONDS)
                        succeeded++
                    } catch (exception: Exception) {
                        failed++
                        error = "${exception.javaClass.simpleName}: ${exception.message.orEmpty()}"
                    } finally {
                        bitmap?.recycle()
                    }

                    val largestAccurate = accurateFaces.maxByOrNull { faceArea(it, width, height) }
                    writer.appendLine(
                        listOf(
                            kind,
                            csvField(file.name),
                            width.toString(),
                            height.toString(),
                            fastFaces.size.toString(),
                            areaRatio(fastFaces, width, height),
                            csvField(boxes(fastFaces)),
                            accurateFaces.size.toString(),
                            areaRatio(accurateFaces, width, height),
                            csvField(boxes(accurateFaces)),
                            largestAccurate?.leftEyeOpenProbability?.toString().orEmpty(),
                            largestAccurate?.rightEyeOpenProbability?.toString().orEmpty(),
                            csvField(error)
                        ).joinToString(",")
                    )
                    Log.i(
                        "FaceInHandReplay",
                        "kind=$kind file=${file.name} fast=${fastFaces.size} acc=${accurateFaces.size} ms=${android.os.SystemClock.elapsedRealtime() - started}"
                    )
                }
            }
        } finally {
            fast.close()
            accurate.close()
        }
        Log.i("FaceInHandReplay", "summary files=${files.size} succeeded=$succeeded failed=$failed csv=${csv.absolutePath}")
        assertTrue("Expected at least one saved hand or palm crop", files.isNotEmpty())
        assertTrue("CSV output was not created", csv.isFile)
    }

    private fun faceArea(face: Face, width: Int, height: Int): Long {
        val box = face.boundingBox
        val left = box.left.coerceIn(0, width)
        val top = box.top.coerceIn(0, height)
        val right = box.right.coerceIn(0, width)
        val bottom = box.bottom.coerceIn(0, height)
        return (right - left).coerceAtLeast(0).toLong() * (bottom - top).coerceAtLeast(0).toLong()
    }

    private fun areaRatio(faces: List<Face>, width: Int, height: Int): String {
        val imageArea = width.toLong() * height
        val ratio = if (imageArea > 0) (faces.maxOfOrNull { faceArea(it, width, height) } ?: 0L).toDouble() / imageArea else 0.0
        return String.format(Locale.US, "%.4f", ratio)
    }

    private fun boxes(faces: List<Face>): String = faces.joinToString(";") { face ->
        val box = face.boundingBox
        "${box.left}:${box.top}:${box.right}:${box.bottom}"
    }

    private fun csvField(value: String): String = "\"${value.replace("\"", "\"\"")}\""
}
