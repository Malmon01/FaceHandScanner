package com.example.facehandscanner.core

/** 2026-11-27 TEST BUILDS ONLY: one log line with the app's memory split, for the 2 GB RAM study. */
internal object DebugMemory {
    fun log(point: String) {
        if (!com.example.facehandscanner.BuildConfig.DEBUG) return
        runCatching {
            val info = android.os.Debug.MemoryInfo().also { android.os.Debug.getMemoryInfo(it) }
            fun mb(key: String) = (info.getMemoryStat(key)?.toLongOrNull() ?: -1L) / 1024
            android.util.Log.i("MemCheckpoint", "point=$point totalPssMb=${info.totalPss / 1024} " +
                "nativeMb=${mb("summary.native-heap")} graphicsMb=${mb("summary.graphics")} " +
                "javaMb=${mb("summary.java-heap")} codeMb=${mb("summary.code")} " +
                "nativeAllocMb=${android.os.Debug.getNativeHeapAllocatedSize() / 1_048_576}")
        }
    }
}
