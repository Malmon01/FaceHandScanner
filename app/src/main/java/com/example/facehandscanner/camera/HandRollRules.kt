package com.example.facehandscanner.camera

import android.graphics.PointF
import kotlin.math.atan2
import kotlin.math.hypot

/** 2026-12-11: in-plane hand direction. 0° = fingers up, ±180° = fingers down. Mirroring flips only the sign. */
internal object HandRollRules {
    const val MAX_ROLL_DEGREES = 45f

    fun rollDegrees(points: List<PointF>): Float? {
        if (points.size != 21 || points.any { !it.x.isFinite() || !it.y.isFinite() }) return null
        val wrist = points[0]
        val base = points[9]
        return rollDegrees(wrist.x, wrist.y, base.x, base.y)
    }

    fun rollDegrees(wristX: Float, wristY: Float, baseX: Float, baseY: Float): Float? {
        if (!wristX.isFinite() || !wristY.isFinite() || !baseX.isFinite() || !baseY.isFinite()) return null
        val dx = baseX - wristX
        val dy = baseY - wristY
        if (!dx.isFinite() || !dy.isFinite() || hypot(dx, dy) < 1f) return null
        return Math.toDegrees(atan2(dx.toDouble(), -dy.toDouble())).toFloat()
    }
}
