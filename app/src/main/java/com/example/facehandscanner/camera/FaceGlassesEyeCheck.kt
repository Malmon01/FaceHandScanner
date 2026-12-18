package com.example.facehandscanner.camera

import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * 2026-12-18 (user approved "A และ B"), D3 faint lens reflections, which no pixel rule separates
 * (docs/face/GLASSES_EASIER_OPTIONS_2026-12-18.md):
 *  A. glasses tips: on the instructions screen, and on the camera screen after a shot showed glasses;
 *  B. after a saved photo with glasses, the person checks an enlarged strip of both eyes and keeps the photo
 *     or deletes it and retakes.
 * The same FaceAttribNet eyeglasses threshold as the accessory rules decides "wears glasses".
 */
internal object FaceGlassesEyeCheck {
    const val INSTRUCTION_STEP = "ถ้าใส่แว่น: หันหลังให้หน้าต่างหรือดวงไฟ และก้มคางเล็กน้อย เพื่อไม่ให้มีแสงสะท้อนบนเลนส์"
    const val CAMERA_TIP = "ใส่แว่น: หันหลังให้หน้าต่าง ก้มคางเล็กน้อย"
    const val TITLE = "ตรวจดวงตาก่อนใช้ภาพ"
    const val QUESTION = "คุณใส่แว่น ดูภาพตาด้านบน เห็นดวงตาชัด และไม่มีแสงสะท้อนทับตาใช่ไหม"
    const val ACCEPT = "ตาชัด ใช้ภาพนี้"
    const val RETAKE = "มีแสงทับตา ถ่ายใหม่"
    const val EYES_IMAGE = "ภาพดวงตาขยาย"

    /** True when FaceAttribNet is confident the person wears glasses. */
    fun wearsGlasses(eyeglassesAttribute: Float?): Boolean =
        eyeglassesAttribute != null && eyeglassesAttribute.isFinite() && eyeglassesAttribute >= FaceAccessoryRules.PRESENT_MIN

    /**
     * The strip around both eyes in photo pixels: one eye distance beyond each eye sideways, 0.45 above and 0.35
     * below the eye line (upper lids, where faint reflections sit). Clamped to the photo. Null when the eyes are
     * unusable or the strip would be too small to show.
     */
    fun stripRegion(first: FaceEyePoint, second: FaceEyePoint, width: Int, height: Int): FacePixelRegion? {
        if (!first.x.isFinite() || !first.y.isFinite() || !second.x.isFinite() || !second.y.isFinite()) return null
        val d = hypot(second.x - first.x, second.y - first.y)
        if (d < 10f || width <= 0 || height <= 0) return null
        val cy = (first.y + second.y) / 2f
        val left = (minOf(first.x, second.x) - d).roundToInt().coerceIn(0, width)
        val right = (maxOf(first.x, second.x) + d).roundToInt().coerceIn(0, width)
        val top = (cy - .45f * d).roundToInt().coerceIn(0, height)
        val bottom = (cy + .35f * d).roundToInt().coerceIn(0, height)
        if (right - left < 32 || bottom - top < 16) return null
        return FacePixelRegion(left, top, right, bottom)
    }
}
