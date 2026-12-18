package com.example.facehandscanner.camera

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.os.Debug
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.FloatBuffer

/**
 * 2026-12-18 D3 study, PC-trained glasses student model: size, load time, RAM and run time on the phone.
 * Measurement only; the model is pushed to files/glasses_student.onnx with adb and is not part of the app.
 * Same session options as FaceAccessoryClassifier (1-2 threads, sequential).
 */
@RunWith(AndroidJUnit4::class)
class GlassesStudentBenchDeviceTest {
    @Test fun benchStudent() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(ctx.filesDir, "glasses_student.onnx")
        assumeTrue("push the model first", file.isFile)
        fun pssMb() = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }.totalPss / 1024.0
        fun nativeMb() = Debug.getNativeHeapAllocatedSize() / 1048576.0
        // The app already loads ONNX Runtime for FaceAttribNet, so the runtime itself is loaded before the baseline.
        val env = OrtEnvironment.getEnvironment()
        val arena = InstrumentationRegistry.getArguments().getString("arena") != "off"
        System.gc(); Thread.sleep(300)
        val pss0 = pssMb(); val native0 = nativeMb()
        val t0 = System.nanoTime()
        val options = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(if (Runtime.getRuntime().availableProcessors() >= 4) 2 else 1)
            setInterOpNumThreads(1)
            setExecutionMode(OrtSession.SessionOptions.ExecutionMode.SEQUENTIAL)
            setCPUArenaAllocator(arena)
        }
        val session = env.createSession(file.readBytes(), options)
        val loadMs = (System.nanoTime() - t0) / 1e6
        val input = FloatArray(6 * 64 * 64) { (it % 251) / 251f }
        val times = DoubleArray(30)
        for (i in 0 until 31) {
            val s = System.nanoTime()
            OnnxTensor.createTensor(env, FloatBuffer.wrap(input), longArrayOf(1, 6, 64, 64)).use { t ->
                session.run(mapOf("eyes" to t)).use { r -> (r[0].value as FloatArray)[0] }
            }
            if (i > 0) times[i - 1] = (System.nanoTime() - s) / 1e6     // first run is warm-up
        }
        val pss1 = pssMb(); val native1 = nativeMb()
        session.close(); options.close()
        times.sort()
        Log.i("GlassesBench", "event=glasses_student_bench arena=$arena sizeKb=${file.length() / 1024} loadMs=${"%.1f".format(loadMs)} " +
            "medianMs=${"%.2f".format(times[15])} maxMs=${"%.2f".format(times[29])} pssDeltaMb=${"%.1f".format(pss1 - pss0)} " +
            "nativeDeltaMb=${"%.1f".format(native1 - native0)} cores=${Runtime.getRuntime().availableProcessors()}")
    }
}
