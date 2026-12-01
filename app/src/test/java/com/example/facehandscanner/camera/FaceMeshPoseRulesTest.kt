package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class FaceMeshPoseRulesTest {
    private fun colMajor(r: Array<DoubleArray>) = FloatArray(16).also { m ->
        for (row in 0..2) for (col in 0..2) m[col * 4 + row] = r[row][col].toFloat()
        m[15] = 1f
    }
    private val t = Math.toRadians(20.0)

    @Test fun identityIsStraight() {
        val p = checkNotNull(FaceMeshPoseRules.fromMatrix(colMajor(arrayOf(doubleArrayOf(1.0, 0.0, 0.0), doubleArrayOf(0.0, 1.0, 0.0), doubleArrayOf(0.0, 0.0, 1.0)))))
        assertEquals(0f, p.yaw, 1e-4f); assertEquals(0f, p.pitch, 1e-4f); assertEquals(0f, p.roll, 1e-4f)
    }

    @Test fun singleAxisRotations() {
        val c = cos(t); val s = sin(t)
        assertEquals(20f, checkNotNull(FaceMeshPoseRules.fromMatrix(colMajor(arrayOf(doubleArrayOf(c, 0.0, s), doubleArrayOf(0.0, 1.0, 0.0), doubleArrayOf(-s, 0.0, c))))).yaw, 1e-3f)
        // MediaPipe's raw pitch is the opposite sign of ML Kit's.
        assertEquals(-20f, checkNotNull(FaceMeshPoseRules.fromMatrix(colMajor(arrayOf(doubleArrayOf(1.0, 0.0, 0.0), doubleArrayOf(0.0, c, -s), doubleArrayOf(0.0, s, c))))).pitch, 1e-3f)
        assertEquals(20f, checkNotNull(FaceMeshPoseRules.fromMatrix(colMajor(arrayOf(doubleArrayOf(c, -s, 0.0), doubleArrayOf(s, c, 0.0), doubleArrayOf(0.0, 0.0, 1.0))))).roll, 1e-3f)
    }

    @Test fun realTecnoMatricesMatchMlKit() {
        // 2026-11-20 15:42:09 looking up: ML Kit yaw 3.4 pitch 16.3 roll 2.9
        val up = floatArrayOf(0.9983f,0.0193f,-0.0543f,0f,-0.0326f,0.9659f,-0.2567f,0f,0.0475f,0.2580f,0.9650f,0f,-0.1170f,-0.9197f,-54.2855f,1f)
        checkNotNull(FaceMeshPoseRules.fromMatrix(up)).let { assertEquals(16.3f, it.pitch, 2.5f); assertEquals(3.4f, it.yaw, 2.5f); assertEquals(2.9f, it.roll, 2.5f) }
        // 15:45:25 tilted: ML Kit yaw -7.1 pitch 5.9 roll 22.4
        val tilt = floatArrayOf(0.9096f,0.3990f,0.1161f,0f,-0.3871f,0.9151f,-0.1128f,0f,-0.1513f,0.0576f,0.9868f,0f,0.3047f,-1.5604f,-59.7102f,1f)
        checkNotNull(FaceMeshPoseRules.fromMatrix(tilt)).let { assertEquals(22.4f, it.roll, 2.5f); assertEquals(-7.1f, it.yaw, 2.5f); assertEquals(5.9f, it.pitch, 2.5f) }
    }

    @Test fun badMatrixIsRejected() {
        assertNull(FaceMeshPoseRules.fromMatrix(FloatArray(4)))
        assertNull(FaceMeshPoseRules.fromMatrix(FloatArray(16) { if (it == 0) Float.NaN else 0f }))
    }
}
