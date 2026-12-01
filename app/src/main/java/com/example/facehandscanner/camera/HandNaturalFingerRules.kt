package com.example.facehandscanner.camera

import kotlin.math.hypot

/** Engineering tolerance for one borderline model joint; not calibrated physical flexion. */
internal object HandNaturalFingerRules {
    fun extensionRatios(points: List<FingerImagePoint>): List<Double?> {
        if(points.size!=21 || points.any {!it.x.isFinite() || !it.y.isFinite()}) return List(4){null}
        fun distance(a: Int,b: Int)=hypot(points[a].x-points[b].x,points[a].y-points[b].y)
        return listOf(5,9,13,17).map { base ->
            val length=distance(base,base+1)+distance(base+1,base+2)+distance(base+2,base+3)
            if(!length.isFinite() || length<=.000001) null else distance(base,base+3)/length
        }
    }
    fun confirms(pip: List<Float>,dip: List<Float>,imageExtension: List<Double?>): Boolean {
        if(pip.size!=4 || dip.size!=4 || imageExtension.size!=4) return false
        if(pip.any {!it.isFinite() || it !in 135f..180f} || dip.any {!it.isFinite() || it !in 125f..180f}) return false
        // Recorded false rejection: one PIP estimate 138.9°, other fingers straight.
        // Several borderline joints may represent cupping: do not rescue that case.
        return pip.count {it<140f}<=1 && imageExtension.all {it!=null && it.isFinite() && it in .90..1.000001}
    }
}
