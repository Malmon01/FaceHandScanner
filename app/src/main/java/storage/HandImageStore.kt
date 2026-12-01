package com.example.facehandscanner.storage

import android.content.Context
import android.graphics.Bitmap
import android.os.Looper
import android.util.Log
import com.example.facehandscanner.camera.HandCaptureStatus
import com.example.facehandscanner.camera.HandFrameResult
import com.example.facehandscanner.camera.HandSide
import com.example.facehandscanner.camera.PalmImageCropper
import com.example.facehandscanner.camera.HandEncodedQualityReference
import com.example.facehandscanner.core.CaptureSizePolicy
import java.io.File
import java.io.IOException
import java.util.UUID

data class SavedPalmImage(val file: File, val width: Int, val height: Int)
data class SavedHandImage(
    val file: File,
    val width: Int,
    val height: Int,
    val side: HandSide,
    val palmImage: SavedPalmImage? = null
) {
    fun deleteFiles(): Boolean {
        val palmDeleted = palmImage?.file?.let { !it.exists() || it.delete() } ?: true
        val handDeleted = !file.exists() || file.delete()
        val reference=HandEncodedQualityReference.fileFor(file)
        val referenceDeleted=!reference.exists() || reference.delete()
        return palmDeleted && handDeleted && referenceDeleted
    }
}

class CaptureFileRejectedException(val status: HandCaptureStatus, reason: String = status.message) : IOException(reason)

enum class HandStorageStage { ENCODING, CHECKING_FILES, COMMITTING }

class HandImageStore(context: Context) {
    private val directory = File(context.applicationContext.filesDir, "hand_captures")
    private val palmDirectory = File(directory, "palms")
    private val pendingDirectory = File(directory, ".pending")

    // Compatibility paths: existing callers own their Bitmap(s).
    fun saveVerifiedImage(bitmap: Bitmap, side: HandSide): SavedHandImage {
        checkWorkerThread()
        validateBitmap(bitmap)
        validateSide(side)
        val destination = File(directory, createFileName(side))
        writeJpeg(bitmap, destination)
        return SavedHandImage(destination, bitmap.width, bitmap.height, side)
    }

    fun saveVerifiedPair(handBitmap: Bitmap, palmBitmap: Bitmap, side: HandSide): SavedHandImage {
        checkWorkerThread()
        validateBitmap(handBitmap)
        validateBitmap(palmBitmap)
        validateSide(side)
        val name = createFileName(side)
        val handFile = File(directory, name)
        val palmFile = File(palmDirectory, name)
        var completed = false
        try {
            writeJpeg(handBitmap, handFile)
            writeJpeg(palmBitmap, palmFile)
            val result = SavedHandImage(handFile, handBitmap.width, handBitmap.height, side,
                SavedPalmImage(palmFile, palmBitmap.width, palmBitmap.height))
            completed = true
            return result
        } finally {
            if (!completed) {
                deleteIfPresent(palmFile)
                deleteIfPresent(handFile)
            }
        }
    }

    // The active camera path must supply a validator. No default that bypasses it.
    // Original remains caller-owned; crops and decoded JPEGs are processed sequentially.
    fun saveVerifiedCrops(
        original: Bitmap,
        frame: HandFrameResult,
        side: HandSide,
        validateEncodedPair: (SavedHandImage) -> HandCaptureStatus,
        onStage: (HandStorageStage) -> Unit = {}
    ): SavedHandImage {
        checkWorkerThread()
        validateBitmap(original)
        validateSide(side)
        require(!frame.error && frame.handCount == 1 &&
                frame.imageWidth == original.width && frame.imageHeight == original.height &&
                frame.handSides.singleOrNull() == side) {
            "ผลตรวจไม่ตรงกับภาพหรือข้างมือที่จะบันทึก"
        }
        val handRect = PalmImageCropper.handBounds(frame)
        val palmRect = PalmImageCropper.palmBounds(frame)
        // Saved hand and palm files must be at least 720 px on the short side (P'Off 2026-11-12).
        val handVerdict = CaptureSizePolicy.check(handRect.width(), handRect.height(), original.width, original.height)
        val palmVerdict = CaptureSizePolicy.check(palmRect.width(), palmRect.height(), original.width, original.height)
        Log.i("HandSavedCheck", "stage=size hand=${handRect.width()}x${handRect.height()} " +
            "palm=${palmRect.width()}x${palmRect.height()} photo=${original.width}x${original.height} " +
            "hand=$handVerdict palm=$palmVerdict min=${CaptureSizePolicy.MIN_SAVED_SHORT_SIDE}")
        // Bounds are already widened to 720 when the photo allows it, so only a small camera or an oversized crop fails.
        val verdicts = setOf(handVerdict, palmVerdict)
        if (CaptureSizePolicy.Verdict.TOO_LARGE in verdicts)
            throw CaptureFileRejectedException(HandCaptureStatus.ERROR,
                "ภาพมือใหญ่เกิน 1920 พิกเซล กรุณาถอยมือออกจากกล้องเล็กน้อยแล้วถ่ายใหม่")
        if (verdicts.any { it != CaptureSizePolicy.Verdict.OK })
            throw CaptureFileRejectedException(HandCaptureStatus.ERROR,
                "กล้องของเครื่องนี้ถ่ายได้ความละเอียดไม่ถึงเกณฑ์ขั้นต่ำ 720 พิกเซล")
        ensureDirectory(directory)
        ensureDirectory(palmDirectory)
        ensureDirectory(pendingDirectory)
        val name = createFileName(side)
        val handFile = File(directory, name)
        val palmFile = File(palmDirectory, name)
        val pendingHand = File(pendingDirectory, "hand_$name")
        val pendingPalm = File(pendingDirectory, "palm_$name")
        val pendingReference=File(pendingDirectory,"quality_$name.json")
        val referenceFile=HandEncodedQualityReference.fileFor(handFile)
        var completed = false
        try {
            onStage(HandStorageStage.ENCODING)
            val handSize = writeAndRecycleCrop(original,
                PalmImageCropper.cropHand(original, frame), pendingHand)
            val palmSize = writeAndRecycleCrop(original,
                PalmImageCropper.crop(original, frame), pendingPalm)
            val pending = SavedHandImage(pendingHand, handSize.first, handSize.second, side,
                SavedPalmImage(pendingPalm, palmSize.first, palmSize.second))
            Log.i("HandSavedCheck", "stage=begin file=$name")
            onStage(HandStorageStage.CHECKING_FILES)
            val status = validateEncodedPair(pending)
            if (status != HandCaptureStatus.PASSED_HAND_CHECKS) {
                Log.i("HandSavedCheck", "stage=rejected status=$status file=$name")
                throw CaptureFileRejectedException(status)
            }
            onStage(HandStorageStage.COMMITTING)
            HandEncodedQualityReference.fromSource(frame,handSize.first,handSize.second).writeBoundTo(pendingHand,pendingReference)
            // Publish filenames only after both JPEG checks pass. Roll back both on failure.
            if (!pendingHand.renameTo(handFile)) throw IOException("จัดเก็บภาพมือไม่สำเร็จ")
            if (!pendingPalm.renameTo(palmFile)) throw IOException("จัดเก็บภาพฝ่ามือไม่สำเร็จ")
            if (!pendingReference.renameTo(referenceFile)) throw IOException("จัดเก็บข้อมูลอ้างอิงภาพมือไม่สำเร็จ")
            val result = pending.copy(file = handFile,
                palmImage = SavedPalmImage(palmFile, palmSize.first, palmSize.second))
            completed = true
            Log.i("HandSavedCheck", "stage=committed status=$status file=$name")
            return result
        } finally {
            deleteIfPresent(pendingPalm)
            deleteIfPresent(pendingHand)
            deleteIfPresent(pendingReference)
            if (!completed) {
                deleteIfPresent(palmFile)
                deleteIfPresent(handFile)
                deleteIfPresent(referenceFile)
            }
        }
    }

    private fun writeAndRecycleCrop(original: Bitmap, crop: Bitmap, destination: File): Pair<Int, Int> {
        try {
            require(crop !== original) { "ภาพที่ตัดต้องแยกจากภาพต้นฉบับ" }
            validateBitmap(crop)
            val size = crop.width to crop.height
            writeJpeg(crop, destination)
            return size
        } finally {
            if (crop !== original && !crop.isRecycled) crop.recycle()
        }
    }

    private fun createFileName(side: HandSide) = "${side.name.lowercase()}_${UUID.randomUUID()}.jpg"
    private fun checkWorkerThread() {
        check(Looper.myLooper() != Looper.getMainLooper()) { "ต้องบันทึกภาพบนเธรดเบื้องหลัง" }
    }
    private fun validateBitmap(bitmap: Bitmap) {
        require(!bitmap.isRecycled) { "ภาพถูกคืนหน่วยความจำแล้ว" }
        require(bitmap.width > 0 && bitmap.height > 0) { "ขนาดภาพไม่ถูกต้อง" }
    }
    private fun validateSide(side: HandSide) {
        require(side != HandSide.UNKNOWN) { "ต้องทราบข้างมือก่อนบันทึก" }
    }
    private fun ensureDirectory(folder: File) {
        if (!folder.isDirectory && !folder.mkdirs() && !folder.isDirectory) {
            throw IOException("สร้างโฟลเดอร์เก็บภาพไม่สำเร็จ")
        }
    }
    private fun deleteIfPresent(file: File) {
        if (file.exists() && !file.delete()) Log.w("HandSavedCheck", "ลบไฟล์ไม่สำเร็จ: ${file.absolutePath}")
    }
    private fun writeJpeg(bitmap: Bitmap, destination: File) {
        val folder = destination.parentFile ?: throw IOException("ไม่พบโฟลเดอร์เก็บภาพ")
        ensureDirectory(folder)
        val temporary = File.createTempFile("pending_", ".tmp", folder)
        try {
            temporary.outputStream().use { stream ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, stream)) {
                    throw IOException("เขียนภาพ JPEG ไม่สำเร็จ")
                }
                stream.flush()
                stream.fd.sync()
            }
            if (!temporary.renameTo(destination)) throw IOException("จัดเก็บไฟล์ภาพไม่สำเร็จ")
        } finally {
            deleteIfPresent(temporary)
        }
    }
}
