package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Looper
import android.util.Log
import kotlin.math.ceil
import kotlin.math.floor

class CropAreaUnavailableException(message: String) : IllegalArgumentException(message)

object PalmImageCropper {

    fun cropHand(
        original: Bitmap,
        frame: HandFrameResult
    ): Bitmap {
        return cropRegion(
            original = original,
            frame = frame,
            palmOnly = false
        )
    }

    // คงชื่อฟังก์ชันเดิมที่ HandCameraPreview เรียกใช้
    fun crop(
        original: Bitmap,
        frame: HandFrameResult
    ): Bitmap {
        return cropRegion(
            original = original,
            frame = frame,
            palmOnly = true
        )
    }

    fun handBounds(frame: HandFrameResult): Rect {
        return calculateBounds(
            frame = frame,
            palmOnly = false
        )
    }

    fun palmBounds(frame: HandFrameResult): Rect {
        return calculateBounds(
            frame = frame,
            palmOnly = true
        )
    }

    private fun cropRegion(
        original: Bitmap,
        frame: HandFrameResult,
        palmOnly: Boolean
    ): Bitmap {
        check(Looper.myLooper() != Looper.getMainLooper()) {
            "ต้องตัดภาพมือบนเธรดเบื้องหลัง"
        }

        require(!original.isRecycled) {
            "ภาพต้นฉบับถูกคืนหน่วยความจำแล้ว"
        }

        require(
            original.width == frame.imageWidth &&
                    original.height == frame.imageHeight
        ) {
            "ขนาดภาพต้นฉบับไม่ตรงกับพิกัดผลตรวจ"
        }

        val rect = calculateBounds(
            frame = frame,
            palmOnly = palmOnly
        )

        val cropped = Bitmap.createBitmap(
            original,
            rect.left,
            rect.top,
            rect.width(),
            rect.height()
        )

        // createBitmap อาจคืนต้นฉบับเมื่อขนาดเท่ากัน
        // ผู้เรียกต้องได้รับภาพที่เป็นเจ้าของแยกเสมอ
        val output = if (cropped === original) {
            checkNotNull(
                original.copy(
                    Bitmap.Config.ARGB_8888,
                    false
                )
            ) {
                "สร้างสำเนาภาพที่ตัดไม่สำเร็จ"
            }
        } else {
            cropped
        }

        val method = if (palmOnly) {
            "palm_red_reference_v6"
        } else {
            "shared_hand_margin_v4"
        }

        val paddingRatio = if (palmOnly) HandCropGeometry.PALM_PADDING_RATIO
            else HandCropGeometry.PADDING_RATIO
        val wristExtension = if (palmOnly) HandCropGeometry.PALM_WRIST_EXTENSION_RATIO
            else HandCropGeometry.WRIST_EXTENSION_RATIO

        Log.i(
            "PalmCrop",
            "method=$method " +
                    "source=${original.width}x${original.height} " +
                    "rect=(${rect.left},${rect.top})-" +
                    "(${rect.right},${rect.bottom}) " +
                    "output=${output.width}x${output.height} " +
                    "paddingRatio=$paddingRatio " +
                    "wristExtension=$wristExtension"
        )

        return output
    }

    private fun calculateBounds(
        frame: HandFrameResult,
        palmOnly: Boolean
    ): Rect {
        require(
            !frame.error &&
                    frame.handCount == 1 &&
                    frame.imageWidth > 0 &&
                    frame.imageHeight > 0
        ) {
            "ต้องมีผลตรวจมือหนึ่งข้างที่ใช้ได้"
        }

        val points = requireNotNull(
            frame.handPoints.singleOrNull()
        ) {
            "ไม่พบพิกัดมือหนึ่งข้าง"
        }

        require(
            points.size == 21 &&
                    points.all {
                        it.x.isFinite() && it.y.isFinite()
                    }
        ) {
            "พิกัดข้อต่อมือไม่ครบหรือไม่ถูกต้อง"
        }

        val geometryPoints = points.map { CropPoint(it.x.toDouble(), it.y.toDouble()) }
        val bounds = if (palmOnly) HandCropGeometry.palmBounds(geometryPoints)
            else HandCropGeometry.bounds(geometryPoints)
        return checkedRect(bounds.left, bounds.top, bounds.right, bounds.bottom, frame, palmOnly)
    }

    private fun checkedRect(
        left: Double, top: Double, right: Double, bottom: Double,
        frame: HandFrameResult, palmOnly: Boolean
    ): Rect {
        val fitsSource =
            left >= 0.0 &&
                    top >= 0.0 &&
                    right <= frame.imageWidth.toDouble() &&
                    bottom <= frame.imageHeight.toDouble()

        if (!fitsSource) {
            Log.w(
                "PalmCrop",
                "พื้นที่ที่ต้องเก็บเลยภาพต้นฉบับ " +
                        "palmOnly=$palmOnly " +
                        "source=${frame.imageWidth}x${frame.imageHeight} " +
                        "requested=($left,$top)-($right,$bottom)"
            )

            throw CropAreaUnavailableException(
                "พื้นที่ภาพไม่พอเก็บมือและข้อมือครบ " +
                        "กรุณาขยับมือเข้ากลางหรือถอยออกเล็กน้อย"
            )
        }

        // Widen the saved crop around the hand or palm until both sides reach 720 (P'Off 2026-11-12); no upscaling.
        // Every user of these bounds (file, quality reference, palm checks) reads them here, so they stay aligned.
        val widened = com.example.facehandscanner.core.CaptureSizePolicy.widenCrop(
            floor(left).toInt(), floor(top).toInt(),
            minOf(ceil(right).toInt(), frame.imageWidth), minOf(ceil(bottom).toInt(), frame.imageHeight),
            frame.imageWidth, frame.imageHeight)
        val rect = Rect(widened[0], widened[1], widened[2], widened[3])

        require(
            rect.left >= 0 &&
                    rect.top >= 0 &&
                    rect.right <= frame.imageWidth &&
                    rect.bottom <= frame.imageHeight &&
                    rect.width() >= 2 &&
                    rect.height() >= 2
        ) {
            "ขอบเขตภาพที่ตัดไม่ถูกต้อง"
        }

        return rect
    }
}