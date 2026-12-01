package com.example.facehandscanner.camera

import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.os.SystemClock
import com.example.facehandscanner.core.LensFacing
import kotlin.math.acos
import kotlin.math.sqrt

// 2026-11-30: TEST BUILDS ONLY gravity sample for the palm tilt study.
internal object DebugGravity {
    @Volatile var x = Float.NaN
    @Volatile var y = Float.NaN
    @Volatile var z = Float.NaN
    @Volatile var atMs = 0L
    @Volatile var lensFacing = -1

    fun listener(): SensorEventListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            runCatching {
                x = event.values[0]
                y = event.values[1]
                z = event.values[2]
                atMs = SystemClock.elapsedRealtime()
            }
        }

        override fun onAccuracyChanged(sensor: android.hardware.Sensor?, accuracy: Int) = Unit
    }

    fun trueTiltDegrees(): Float? = runCatching {
        val gx = x.toDouble()
        val gy = y.toDouble()
        val gz = z.toDouble()
        val magnitude = sqrt(gx * gx + gy * gy + gz * gz)
        if (x.isNaN() || y.isNaN() || z.isNaN() || magnitude < 1.0 ||
            SystemClock.elapsedRealtime() - atMs > 500L
        ) return@runCatching null

        val normalizedZ = (gz / magnitude).toFloat()
        val cosine = when (lensFacing) {
            LensFacing.BACK -> normalizedZ
            LensFacing.FRONT -> -normalizedZ
            else -> return@runCatching null
        }.coerceIn(-1f, 1f)
        Math.toDegrees(acos(cosine.toDouble())).toFloat()
    }.getOrNull()
}
