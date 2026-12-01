package com.example.facehandscanner.camera

import kotlin.math.hypot

/** Conservative joint confirmation, never an independent eye-open detector. */
internal object FaceEyeContourRules {
    const val PROFILE="clear_glasses_joint_contours_v2"
    const val ATTRIBUTE_MIN=.90f
    const val MIN_APERTURE=.26
    const val MAX_APERTURE=.45
    data class Point(val x: Double,val y: Double)
    fun candidate(enabled: Boolean,accessory: FaceAccessoryStatus,parser: FaceEyeStatus?,glasses: Boolean,
                  exposure: FaceEyeStatus,left: Float?,right: Float?,a: Float?,b: Float?): Boolean {
        fun valid(v: Float?)=v!=null && v.isFinite() && v in 0f..1f
        return enabled && accessory==FaceAccessoryStatus.CLEAR && parser==FaceEyeStatus.READY && glasses &&
            exposure==FaceEyeStatus.READY && valid(left) && valid(right) && valid(a) && valid(b) &&
            a!!>=ATTRIBUTE_MIN && b!!>=ATTRIBUTE_MIN
    }
    fun aperture(points: List<Point>,center: Point,eyeDistance: Double): Double? {
        if(points.size!=16 || !eyeDistance.isFinite() || eyeDistance<20 ||
            !center.x.isFinite() || !center.y.isFinite() || points.any { !it.x.isFinite() || !it.y.isFinite() }) return null
        val cx=points.sumOf { it.x }/16;val cy=points.sumOf { it.y }/16
        if(hypot(cx-center.x,cy-center.y)>eyeDistance*.15) return null
        val pair=points.flatMap { a -> points.map { b -> a to b } }.maxBy { (a,b) -> hypot(a.x-b.x,a.y-b.y) }
        val dx=pair.second.x-pair.first.x;val dy=pair.second.y-pair.first.y
        val width=hypot(dx,dy)
        if(width<eyeDistance*.20 || width>eyeDistance*.65) return null
        val projected=points.map { (-dy*(it.x-pair.first.x)+dx*(it.y-pair.first.y))/width }
        return ((projected.max()-projected.min())/width).takeIf { it.isFinite() }
    }
    fun confirms(left: Double?,right: Double?): Boolean =
        left!=null && right!=null && left in MIN_APERTURE..MAX_APERTURE && right in MIN_APERTURE..MAX_APERTURE
}
