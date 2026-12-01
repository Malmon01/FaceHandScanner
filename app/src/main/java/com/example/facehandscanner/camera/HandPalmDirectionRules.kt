package com.example.facehandscanner.camera

import kotlin.math.abs
import kotlin.math.hypot

/** Presentation only. Never grants capture permission or changes the configured angle gate. */
enum class HandPalmCorrection(val message: String) {
    FINGERS_TOWARD("กระดกปลายนิ้วเข้าหากล้องเล็กน้อย"),
    FINGERS_AWAY("กระดกปลายนิ้วออกจากกล้องเล็กน้อย"),
    THUMB_EDGE_TOWARD("หมุนขอบฝ่ามือด้านนิ้วโป้งเข้าหากล้องเล็กน้อย"),
    LITTLE_EDGE_TOWARD("หมุนขอบฝ่ามือด้านนิ้วก้อยเข้าหากล้องเล็กน้อย")
}

internal object HandPalmDirectionRules {
    data class Point(val x: Float, val y: Float, val z: Float)

    /** Normalized image landmarks: smaller z is closer to the camera.
     * Anatomical edges avoid screen-left/right instructions that reverse under mirroring.
     * Use wrist/index/little bases, not finger tips that move when fingers bend.
     */
    fun measure(points: List<Point>, width: Int, height: Int): HandPalmCorrection? {
        if (points.size != 21 || width <= 0 || height <= 0) return null
        val wrist = points[0]; val index = points[5]; val little = points[17]
        if (listOf(wrist,index,little).any { !it.x.isFinite() || !it.y.isFinite() || !it.z.isFinite() }) return null
        val aspect = height.toDouble()/width
        val cx = (index.x + little.x)*0.5 - wrist.x
        val cy = ((index.y + little.y)*0.5 - wrist.y)*aspect
        val across = hypot((index.x-little.x).toDouble(), (index.y-little.y)*aspect)
        val along = hypot(cx,cy)
        if (across < 0.000001 || along < 0.000001) return null
        val lengthSlope = ((index.z+little.z)*0.5-wrist.z)/along
        val widthSlope = (index.z-little.z)/across
        if (!lengthSlope.isFinite() || !widthSlope.isFinite() ||
            maxOf(abs(lengthSlope),abs(widthSlope)) < 0.01) return null
        return if (abs(lengthSlope) >= abs(widthSlope)) {
            if (lengthSlope > 0) HandPalmCorrection.FINGERS_TOWARD else HandPalmCorrection.FINGERS_AWAY
        } else {
            if (widthSlope > 0) HandPalmCorrection.THUMB_EDGE_TOWARD else HandPalmCorrection.LITTLE_EDGE_TOWARD
        }
    }
}
