package com.example.facehandscanner.camera

import kotlin.math.sqrt

/** Area-weighted palm surface normal, using wrist and all four MCP bases.
 * No fingertips: finger articulation must not define palm tilt.
 * This is still a model estimate, not a calibrated physical angle.
 */
internal object HandPalmPlane {
    data class Point(val x: Double, val y: Double, val z: Double)
    fun normalZ(palm: List<Point>): Float? {
        if (palm.size != 5 || palm.any { !it.x.isFinite() || !it.y.isFinite() || !it.z.isFinite() }) return null
        val origin = palm[0]
        var nx=0.0; var ny=0.0; var nz=0.0
        for (i in 1 until palm.lastIndex) {
            val a=palm[i]; val c=palm[i+1]
            val ax=a.x-origin.x; val ay=a.y-origin.y; val az=a.z-origin.z
            val bx=c.x-origin.x; val by=c.y-origin.y; val bz=c.z-origin.z
            nx += ay*bz-az*by
            ny += az*bx-ax*bz
            nz += ax*by-ay*bx
        }
        val length=sqrt(nx*nx+ny*ny+nz*nz)
        if (!length.isFinite() || length < 1e-8) return null
        return (nz/length).toFloat().coerceIn(-1f,1f)
    }
}
