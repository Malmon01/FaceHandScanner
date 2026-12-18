package com.example.facehandscanner.camera

import android.util.Log
import java.io.File

/** 2026-12-17, user approved: TEST BUILDS ONLY. Labels for the D3 glasses dataset; files stay in app private storage and are pulled with adb; never uploaded. */
internal object GlassesLabelStore {
    const val DIR = "glasses_labels"
    const val MODE_FILE = "glasses_label_mode.txt"

    enum class Label(val code: String, val text: String) {
        CLEAR("eyes_clear", "ตาชัด ควรผ่าน"),
        UNCLEAR("eyes_unclear", "ตาไม่ชัด/แสงทับตา ควรไม่ผ่าน")
    }

    /** Thai UI text for the test-build labelling mode (kept here so every screen uses the same words). */
    const val TEXT_TOGGLE = "โหมดเก็บรูปแว่น (รุ่นทดสอบ) ขอความยินยอมก่อนถ่ายคนอื่น"
    const val TEXT_TITLE = "ติดป้ายรูปแว่น (รุ่นทดสอบ)"
    const val TEXT_WAITING = "กำลังเก็บรูป..."
    const val TEXT_DONE = "ติดป้ายแล้ว: "
    const val TEXT_FAILED = "ติดป้ายไม่สำเร็จ"

    /** One thread, so a quick relabel is written after the first tap, in tap order. */
    val writer: java.util.concurrent.ExecutorService by lazy { java.util.concurrent.Executors.newSingleThreadExecutor() }

    fun isOn(filesDir: File): Boolean = File(filesDir, MODE_FILE).exists()

    fun setOn(filesDir: File, on: Boolean) {
        val file = File(filesDir, MODE_FILE)
        if (on) {
            filesDir.mkdirs()
            file.createNewFile()
        } else {
            file.delete()
        }
    }

    fun label(
        filesDir: File,
        sourceDir: String,
        stem: String,
        label: Label,
        appOutcome: String,
        appMessage: String?,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean = try {
        copyAndWrite(filesDir, sourceDir, stem, label, appOutcome, appMessage, nowMs)
    } catch (error: Exception) {
        Log.w("GlassesLabel", "Could not label glasses photo stem=$stem", error)
        false
    }

    private fun copyAndWrite(filesDir: File, sourceDir: String, stem: String, label: Label, appOutcome: String,
        appMessage: String?, nowMs: Long): Boolean {
        val source = File(filesDir, sourceDir)
        val jpg = File(source, "$stem.jpg")
        if (!jpg.isFile) return false
        val destination = File(filesDir, DIR).apply { mkdirs() }
        jpg.copyTo(File(destination, jpg.name), overwrite = true)
        listOf("$stem.txt", "$stem.log.txt").forEach { name ->
            File(source, name).takeIf { it.isFile }?.copyTo(File(destination, name), overwrite = true)
        }
        // Plain JSON written by hand: android's org.json is a stub in JVM unit tests.
        val json = "{\"schema\":1,\"stem\":${quote(stem)},\"sourceDir\":${quote(sourceDir)}," +
            "\"label\":${quote(label.code)},\"appOutcome\":${quote(appOutcome)}," +
            "\"appMessage\":${appMessage?.let(::quote) ?: "null"},\"labeledAtMs\":$nowMs}"
        File(destination, "$stem.label.json").writeText(json, Charsets.UTF_8)
        Log.i("GlassesLabel", "event=glasses_labeled stem=$stem label=${label.code} appOutcome=$appOutcome")
        return true
    }

    internal fun quote(text: String): String = buildString {
        append('"')
        for (c in text) when {
            c == '"' -> append("\\\"")
            c == '\\' -> append("\\\\")
            c == '\n' -> append("\\n")
            c == '\r' -> append("\\r")
            c == '\t' -> append("\\t")
            c < ' ' -> append("\\u%04x".format(c.code))
            else -> append(c)
        }
        append('"')
    }
}
