package com.example.facehandscanner.camera

enum class HandCaptureStatus(val message: String) {
    PASSED_HAND_CHECKS("ผ่านการตรวจมือก่อนบันทึก"),

    NO_HAND("ไม่พบมือ กรุณาวางฝ่ามือในกรอบ"),

    MULTIPLE_HANDS(
        "พบมากกว่าหนึ่งมือ กรุณายกมือเพียงข้างเดียว"
    ),

    HAND_TOO_SMALL(
        "มือเล็กเกินไป กรุณาขยับมือเข้าใกล้กล้อง"
    ),

    HAND_ROTATED("หมุนมือให้ปลายนิ้วชี้ขึ้นด้านบน"),

    UNKNOWN_SIDE(
        "ยังแยกข้างมือไม่ได้ กรุณาหันฝ่ามือให้ชัดเจน"
    ),

    PALM_TILTED("มุมฝ่ามือที่วัดเกินเกณฑ์ กรุณาหันฝ่ามือตรงเข้ากล้อง"),
    PALM_ANGLE_UNKNOWN("ยังประเมินองศาฝ่ามือไม่ได้ กรุณาแบมือหันตรงเข้ากล้องแล้วค้างนิ่ง"),
    NOT_PALM("กรุณาหันฝ่ามือเข้าหากล้อง"),

    POSE_UNCERTAIN(
        "ยังยืนยันท่านิ้วไม่ได้ กรุณาหันฝ่ามือให้ตรงและค้างนิ่ง"
    ),

    NOT_OPEN("กรุณากางนิ้วทั้งห้าและนิ้วโป้ง"),

    PALM_LIGHT_UNKNOWN("ยังตรวจแสงฝ่ามือไม่ได้ กรุณาหันฝ่ามือให้ตรงและเพิ่มแสงด้านหน้า"),

    PALM_TOO_DARK("ฝ่ามือมืดเกินไป กรุณาเพิ่มแสงด้านหน้าแล้วค้างมือให้นิ่ง"),

    PALM_TOO_BRIGHT(
        "ฝ่ามือสว่างเกินไป กรุณาหลีกเลี่ยงแสงส่องตรงฝ่ามือ"
    ),

    IMAGE_UNCLEAR(
        "ภาพมือยังไม่ชัด กรุณาค้างมือนิ่งและให้แสงส่องถึงมือ"
    ),

    FACE_IN_PHOTO("ยกมือไปไว้ข้างใบหน้า อย่าให้เห็นหน้าด้านหลังมือ"),

    QUALITY_UNCERTAIN(
        "ยังยืนยันความชัดไม่ได้ กรุณาจัดมือให้เห็นนิ้วชัดและค้างนิ่ง"
    ),

    ERROR("ตรวจยืนยันไม่สำเร็จ กรุณาลองใหม่")
}

object HandCaptureRules {

    // ค่าเริ่มต้นสำหรับทดลอง ต้องตรวจบนโทรศัพท์จริง
    // ใช้ด้านยาวของกรอบจุดมือ เทียบกับด้านสั้นของภาพ
    // Raised from 0.35 on 2026-11-13 to keep palm detail now that the photo is capped at 1920x1440 (was 2560x1920):
    // a 0.50 span keeps the palm itself ~480-575 px wide on a 1200-1440 px photo. The saved file reaches 720 px
    // by widening the crop (CaptureSizePolicy.widenCrop). Live test: users held 0.59-0.72 with the hand filling the frame.
    private const val MIN_HAND_SPAN_RATIO = 0.50f
    fun minHandSpanRatio() = MIN_HAND_SPAN_RATIO

    // ต้องใช้กับผลจากตัวตรวจยืนยันที่รองรับสองมือ
    // Storage callers always use the full checks, including this image's own tilt.
    fun assess(result: HandFrameResult, tiltToleranceDegrees: Float = 0f): HandCaptureStatus =
        assessInternal(result, true, tiltToleranceDegrees)

    // Acquisition requires its own valid angle as well as one open palm.
    // Brightness/detail/blur checks remain in the captured-image quality pipeline.
    fun assessForCaptureStart(result: HandFrameResult): HandCaptureStatus = assessInternal(result, true)

    private fun assessInternal(result: HandFrameResult, checkTilt: Boolean, tiltToleranceDegrees: Float = 0f): HandCaptureStatus {
        if (result.error || result.handCount < 0) {
            return HandCaptureStatus.ERROR
        }

        if (result.handCount == 0) {
            return HandCaptureStatus.NO_HAND
        }

        if (result.handCount > 1) {
            return HandCaptureStatus.MULTIPLE_HANDS
        }

        // ผลต้องมีข้อมูลครบสำหรับมือหนึ่งข้าง
        if (
            result.handSides.size != 1 ||
            result.handPoses.size != 1 ||
            result.handFacings.size != 1 ||
            result.handPoints.size != 1 ||
            result.imageWidth <= 0 ||
            result.imageHeight <= 0
        ) {
            return HandCaptureStatus.ERROR
        }

        val points = result.handPoints.single()

        if (
            points.size != 21 ||
            points.any {
                !it.x.isFinite() || !it.y.isFinite()
            }
        ) {
            return HandCaptureStatus.ERROR
        }

        val handWidth =
            points.maxOf { it.x } - points.minOf { it.x }

        val handHeight =
            points.maxOf { it.y } - points.minOf { it.y }

        if (handWidth <= 0f || handHeight <= 0f) {
            return HandCaptureStatus.ERROR
        }

        val roll = HandRollRules.rollDegrees(points)
            ?: return HandCaptureStatus.ERROR
        if (kotlin.math.abs(roll) > HandRollRules.MAX_ROLL_DEGREES) {
            return HandCaptureStatus.HAND_ROTATED
        }

        // 2026-11-26 (user approved): a live preview snapshot (viewSpace) is compared with the view WIDTH, which is the
        // photo's short side (the view shows the full sensor width; the back-camera view 720x624 is cropped top/bottom).
        // Using its 624 px height made the live hand ~15% bigger than on the photo (build/angle-study-20261126), so the
        // photo said "hand too small" after the live check passed. Photos and files keep the shorter side as before.
        val imageShortSide =
            (if (result.viewSpace) result.imageWidth else minOf(
                result.imageWidth,
                result.imageHeight
            )).toFloat()

        val handSpanRatio =
            maxOf(handWidth, handHeight) / imageShortSide

        android.util.Log.i(
            "HandCapture",
            "B-size: ขนาดมือเทียบด้านสั้นภาพ=${handSpanRatio}, " +
                    "ขั้นต่ำ=${minHandSpanRatio()}"
        )

        if (handSpanRatio < minHandSpanRatio()) {
            return HandCaptureStatus.HAND_TOO_SMALL
        }

        if (result.handSides.single() == HandSide.UNKNOWN) {
            return HandCaptureStatus.UNKNOWN_SIDE
        }

        if (result.handFacings.single() != HandFacing.PALM) {
            return HandCaptureStatus.NOT_PALM
        }

        if (result.handPoses.single() == HandPose.UNKNOWN) {
            return HandCaptureStatus.POSE_UNCERTAIN
        }

        if (result.handPoses.single() != HandPose.OPEN) {
            return HandCaptureStatus.NOT_OPEN
        }

        if (!checkTilt) return HandCaptureStatus.PASSED_HAND_CHECKS

        // Original-photo and encoded-JPEG verification use their OWN tilt.
        // A good preview angle cannot authorize a different captured image.
        val tilt = result.palmTiltDegrees.singleOrNull()
        val angleStatus = HandPalmAngleRules.assess(tilt, tiltToleranceDegrees)
        android.util.Log.i("HandPalmAngle",
            "mode=trial_gate profile=${HandPalmAngleRules.PROFILE} " +
                "estimatedDegrees=$tilt maxEstimatedDegrees=${HandPalmAngleRules.MAX_TILT_DEGREES} toleranceDegrees=$tiltToleranceDegrees " +
                "status=$angleStatus calibrated=false")
        if (angleStatus != HandCaptureStatus.PASSED_HAND_CHECKS) return angleStatus

        return HandCaptureStatus.PASSED_HAND_CHECKS
    }
}
