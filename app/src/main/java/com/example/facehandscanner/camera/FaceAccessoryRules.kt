package com.example.facehandscanner.camera

data class FaceAccessoryEvidence(val hat: Float, val sunglasses: Float, val mask: Float)

enum class FaceAccessoryStatus(val message: String) {
    PENDING("กำลังตรวจหมวก แว่นดำ และหน้ากาก"),
    SLOW("กำลังตรวจสิ่งปิดบัง ใช้เวลานานกว่าปกติ"),
    CLEAR("ใบหน้าพร้อม"), HAT("กรุณาถอดหมวกก่อนถ่าย"),
    SUNGLASSES("กรุณาถอดแว่นดำก่อนถ่าย"), MASK("กรุณาถอดหน้ากากก่อนถ่าย"),
    UNCERTAIN("เปิดใบหน้าให้ชัด กำลังตรวจสิ่งปิดบัง"),
    INCOMPLETE("ขยับออกเล็กน้อย ให้เห็นศีรษะครบ"),
    UNAVAILABLE("ตรวจสิ่งปิดบังไม่สำเร็จ กรุณาเปิดหน้าสแกนใหม่")
}

internal object FaceAccessoryRules {
    // Conservative trial thresholds. Borderline scores never authorize a capture.
    const val CLEAR_MAX = 0.50f
    const val PRESENT_MIN = 0.65f
    fun assess(e: FaceAccessoryEvidence?): FaceAccessoryStatus {
        if (e == null || listOf(e.hat, e.sunglasses, e.mask).any { !it.isFinite() || it !in 0f..1f })
            return FaceAccessoryStatus.UNAVAILABLE
        return when {
            e.mask >= PRESENT_MIN -> FaceAccessoryStatus.MASK
            e.sunglasses >= PRESENT_MIN -> FaceAccessoryStatus.SUNGLASSES
            e.hat >= PRESENT_MIN -> FaceAccessoryStatus.HAT
            listOf(e.hat, e.sunglasses, e.mask).any { it > CLEAR_MAX } -> FaceAccessoryStatus.UNCERTAIN
            else -> FaceAccessoryStatus.CLEAR
        }
    }
}
