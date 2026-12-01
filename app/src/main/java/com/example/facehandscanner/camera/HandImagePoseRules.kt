package com.example.facehandscanner.camera

import android.graphics.PointF
import android.util.Log
import kotlin.math.sqrt

object HandImagePoseRules {

    // ค่าเริ่มต้นสำหรับทดสอบ ยังต้องตรวจทั้งท่าถูกและท่าผิด
    private const val MIN_EXTENSION_RATIO = 0.90f

    fun isExtended(frame: HandFrameResult): Boolean {
        val points = frame.handPoints.singleOrNull()
            ?: return false

        if (
            points.size != 21 ||
            points.any { !it.x.isFinite() || !it.y.isFinite() }
        ) {
            return false
        }

        // นิ้วชี้ กลาง นาง ก้อย
        val fingerBases = listOf(5, 9, 13, 17)

        val ratios = fingerBases.map { base ->
            val mcp = points[base]
            val pip = points[base + 1]
            val dip = points[base + 2]
            val tip = points[base + 3]

            val chainLength =
                distance(mcp, pip) +
                        distance(pip, dip) +
                        distance(dip, tip)

            if (chainLength <= 0.000001f) {
                Float.NaN
            } else {
                distance(mcp, tip) / chainLength
            }
        }

        val passed = ratios.all {
            it.isFinite() && it >= MIN_EXTENSION_RATIO
        }

        Log.i(
            "HandCapture",
            "B-extension: ชี้/กลาง/นาง/ก้อย=$ratios, " +
                    "ขั้นต่ำ=$MIN_EXTENSION_RATIO, ผ่าน=$passed"
        )

        return passed
    }

    private fun distance(a: PointF, b: PointF): Float {
        val dx = a.x - b.x
        val dy = a.y - b.y
        return sqrt(dx * dx + dy * dy)
    }
}