package com.example.facehandscanner.camera

import android.os.Debug
import java.util.concurrent.atomic.AtomicBoolean

/** Sampled process allocations, not an assertion about peak PSS or device RAM requirements. */
internal class HandTestMemory : AutoCloseable {
    private val runtime = Runtime.getRuntime()
    private val active = AtomicBoolean(true)
    val javaBefore = usedJava()
    val nativeBefore = Debug.getNativeHeapAllocatedSize()
    @Volatile var javaPeak = javaBefore
        private set
    @Volatile var nativePeak = nativeBefore
        private set
    private val thread = Thread({
        while (active.get()) {
            sample()
            try { Thread.sleep(20) } catch (_: InterruptedException) { break }
        }
    }, "HandTestMemory").apply { start() }

    private fun usedJava() = runtime.totalMemory() - runtime.freeMemory()
    private fun sample() {
        javaPeak = maxOf(javaPeak, usedJava())
        nativePeak = maxOf(nativePeak, Debug.getNativeHeapAllocatedSize())
    }
    override fun close() {
        active.set(false)
        thread.interrupt()
        thread.join()
        sample()
    }
    companion object {
        fun pssKb(): Int = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }.totalPss
    }
}
