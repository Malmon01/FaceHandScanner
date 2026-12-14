package com.example.facehandscanner.camera

/** 2026-12-14: one result line per shot, in all builds. The reason is the on-screen message only. */
internal object CaptureResultLog {
    fun line(outcome: String, sinceShutterMs: Long, countStep: Int, processingScreen: Boolean, reason: String?): String {
        val base = "event=result outcome=$outcome sinceShutterMs=$sinceShutterMs countStep=$countStep processingScreen=$processingScreen"
        val clean = reason?.replace(Regex("\\s+"), " ")?.trim()?.replace("\"", "'")?.take(300)
        return if (clean.isNullOrEmpty()) base else "$base reason=\"$clean\""
    }
}