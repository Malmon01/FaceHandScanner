package com.example.facehandscanner.core

import java.io.File
import java.io.IOException

/**
 * 2026-12-23: a photo that passed every check could not be written because the phone is full. Without its own text the
 * user was asked to retake or to move the hand, and would retake forever.
 */
internal object StorageFull {
    const val MESSAGE = "พื้นที่ในเครื่องเต็ม กรุณาลบไฟล์ที่ไม่ใช้ แล้วถ่ายใหม่"
    /** The photo itself passed, so the dialog heading must not say that the photo failed. */
    const val TITLE = "บันทึกภาพไม่สำเร็จ"
    const val HELP = "ลบรูป วิดีโอ หรือแอปที่ไม่ใช้ออก แล้วกลับมาถ่ายใหม่ ภาพที่บันทึกไว้ก่อนหน้านี้ยังอยู่"

    fun titleFor(reason: String, otherwise: String): String = if (reason == MESSAGE) TITLE else otherwise

    /** One scan needs a few MB; partial files are already deleted when this is read, so leave a margin. */
    const val LOW_BYTES = 20L * 1024 * 1024
    private const val SIMULATE_FILE = "simulate_storage_full.txt"

    /** True when the write failed with "no space left", or when almost nothing is free after a failed save. */
    fun causedBy(error: Throwable?, freeBytes: Long): Boolean =
        error != null && (freeBytes in 0 until LOW_BYTES ||
            generateSequence(error) { it.cause }.take(8).any {
                val text = it.message.orEmpty()
                "ENOSPC" in text || "No space left" in text
            })

    /** TEST BUILDS ONLY: files/simulate_storage_full.txt makes the next photo write fail like a full phone. */
    fun failIfSimulated(filesDir: File) {
        if (com.example.facehandscanner.BuildConfig.DEBUG && File(filesDir, SIMULATE_FILE).exists())
            throw IOException("write failed: ENOSPC (No space left on device) simulated")
    }
}
