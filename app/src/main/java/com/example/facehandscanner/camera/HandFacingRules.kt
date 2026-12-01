package com.example.facehandscanner.camera

import com.google.mediapipe.tasks.components.containers.Landmark
import kotlin.math.sqrt
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark

enum class HandFacing(val message: String) {
    PALM("ฝ่ามือ"),
    BACK("หลังมือ"),
    UNKNOWN("ยังระบุด้านมือไม่ได้")
}
object HandFacingRules {

    fun classify(
        imageScore: Float?,
        handSide: HandSide
    ): HandFacing {
        if (
            imageScore == null ||
            !imageScore.isFinite() ||
            imageScore !in -1f..1f
        ) {
            return HandFacing.UNKNOWN
        }

        // ปรับให้ค่าบวกหมายถึงแนวฝ่ามือสำหรับทั้งสองข้าง
        val palmScore = when (handSide) {
            HandSide.RIGHT -> -imageScore
            HandSide.LEFT -> imageScore
            HandSide.UNKNOWN -> return HandFacing.UNKNOWN
        }

        return when {
            palmScore >= MIN_FACING_SCORE -> HandFacing.PALM
            palmScore <= -MIN_FACING_SCORE -> HandFacing.BACK
            else -> HandFacing.UNKNOWN
        }
    }

    // เกณฑ์เริ่มต้นสำหรับทดลอง ต้องตรวจบนอุปกรณ์จริงเพิ่มเติม
    private const val MIN_FACING_SCORE = 0.45f

    fun measureImage(
        points: List<NormalizedLandmark>,
        imageWidth: Int,
        imageHeight: Int
    ): Float? {
        if (
            points.size != 21 ||
            imageWidth <= 0 ||
            imageHeight <= 0
        ) {
            return null

        }

        val wrist = points[0]
        val indexBase = points[5]
        val littleBase = points[17]

        if (listOf(wrist, indexBase, littleBase).any {
                !it.x().isFinite() || !it.y().isFinite()
            }
        ) {
            return null

        }

        // เปลี่ยนตำแหน่งสัดส่วนให้เป็นพิกเซลในภาพ
        val ax = (indexBase.x() - wrist.x()) * imageWidth
        val ay = (indexBase.y() - wrist.y()) * imageHeight
        val bx = (littleBase.x() - wrist.x()) * imageWidth
        val by = (littleBase.y() - wrist.y()) * imageHeight

        val lengthA = sqrt(ax * ax + ay * ay)
        val lengthB = sqrt(bx * bx + by * by)
        val denominator = lengthA * lengthB

        if (!denominator.isFinite() || denominator < 0.000001f) {
            return null
        }

        val score = (ax * by - ay * bx) / denominator

        return if (score.isFinite()) {
            score.coerceIn(-1f, 1f)
        } else {
            null
        }
    }

    fun measure(points: List<Landmark>): Float? {
        if (points.size != 21) return null
        return HandPalmPlane.normalZ(listOf(0,5,9,13,17).map { index ->
            val p=points[index]
            HandPalmPlane.Point(p.x().toDouble(),p.y().toDouble(),p.z().toDouble())
        })
    }
}
