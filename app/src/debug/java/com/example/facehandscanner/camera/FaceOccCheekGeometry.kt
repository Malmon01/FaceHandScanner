package com.example.facehandscanner.camera

import com.example.facehandscanner.camera.FaceOccShadowGeometry.Point
import com.example.facehandscanner.camera.FaceOccShadowGeometry.Alignment
import com.example.facehandscanner.camera.FaceOccShadowGeometry.Measurement
import com.example.facehandscanner.camera.FaceOccShadowGeometry.Window
import kotlin.math.*

/** Debug only: face-oval clipped cheek strips. No model-dependent contour or acceptance threshold. */
internal object FaceOccCheekGeometry {
    data class Outline(val face: List<Point>,val eyes: List<List<Point>>,
                       val noseBottom: List<Point>,val lowerLip: List<Point>)
    private val baseNames=listOf("eye_image_left_core","eye_image_right_core","nose_bridge_base_patch","mouth_corner_patch")
    private val sides=listOf("cheek_image_left_patch","cheek_image_right_patch")
    private val bands=listOf("edge","middle","inner")

    private fun polygonContains(p: Point,poly: List<Point>): Boolean {
        var inside=false
        for(i in poly.indices) {
            val a=poly[i];val b=poly[(i+1)%poly.size]
            val cross=(p.x-a.x)*(b.y-a.y)-(p.y-a.y)*(b.x-a.x)
            if(abs(cross)<1e-8 && p.x>=min(a.x,b.x) && p.x<=max(a.x,b.x) &&
                p.y>=min(a.y,b.y) && p.y<=max(a.y,b.y)) return true
            if((a.y>p.y)!=(b.y>p.y) && p.x<(b.x-a.x)*(p.y-a.y)/(b.y-a.y)+a.x) inside=!inside
        }
        return inside
    }

    private class Cheeks(five: List<Point>,outline: Outline,alignment: Alignment) {
        private val origin=Point((five[0].x+five[1].x)/2,(five[0].y+five[1].y)/2)
        private val d=hypot(five[1].x-five[0].x,five[1].y-five[0].y)
        private val ux=(five[1].x-five[0].x)/d
        private val uy=(five[1].y-five[0].y)/d
        private fun uv(p: Point)=Point((p.x-origin.x)*ux+(p.y-origin.y)*uy,
            -(p.x-origin.x)*uy+(p.y-origin.y)*ux)
        private val oval=outline.face.map(::uv)
        private val eye=outline.eyes.map { points -> points.map(::uv) }.sortedBy { points -> points.map { it.x }.average() }
        private val nose=outline.noseBottom.map(::uv).sortedBy { it.x }
        private val lips=outline.lowerLip.map(::uv)
        private val mouths=listOf(uv(five[3]),uv(five[4]))
        private val tops=eye.map { points -> points.maxOf { it.y } }
        private val bottom=lips.maxOf { it.y }
        private val halfPixel=.5/alignment.scale
        private val wings=listOf(nose.first(),nose.last())
        private val eyeInner=listOf(eye[0].maxOf { it.x },eye[1].minOf { it.x })
        private var lastX=Double.NaN;private var lastY=Double.NaN;private var last=-1
        init {
            require(d>0 && d.isFinite() && alignment.scale>0)
            require(oval.size>=8 && eye.size==2 && eye.all { it.size>=3 } && nose.size>=2 && lips.size>=2)
            require((oval+eye.flatten()+nose+lips).all { it.x.isFinite() && it.y.isFinite() })
            // Association to the ORIGINAL quality detector, without switching its face/quality result.
            require(five.all { polygonContains(uv(it),oval) })
            require(eyeInner[0]<eyeInner[1] && wings[0].x<wings[1].x && mouths[0].x<mouths[1].x)
            for(side in 0..1) require(tops[side]<wings[side].y && wings[side].y<mouths[side].y && mouths[side].y<bottom)
            // Reject intersecting/non-simple outlines instead of inventing a boundary.
            for(i in oval.indices) for(j in i+1 until oval.size) {
                if(j==i+1 || (i==0 && j==oval.lastIndex)) continue
                val a=oval[i];val b=oval[(i+1)%oval.size];val c=oval[j];val e=oval[(j+1)%oval.size]
                fun cross(p: Point,q: Point,r: Point)=(q.x-p.x)*(r.y-p.y)-(q.y-p.y)*(r.x-p.x)
                require(!(cross(a,b,c)*cross(a,b,e)<0 && cross(c,e,a)*cross(c,e,b)<0))
            }
        }
        private fun medial(side: Int,v: Double): Double {
            val wing=wings[side];val mouth=mouths[side]
            return when {
                v<=wing.y -> eyeInner[side]+(wing.x-eyeInner[side])*(v-tops[side])/(wing.y-tops[side])
                v<=mouth.y -> wing.x+(mouth.x-wing.x)*(v-wing.y)/(mouth.y-wing.y)
                else -> mouth.x
            }
        }
        private fun classify(x: Double,y: Double): Int {
            val p=uv(Point(x,y))
            if(p.y<min(tops[0],tops[1]) || p.y>bottom) return -1
            val side=when { p.x<=medial(0,p.y) -> 0; p.x>=medial(1,p.y) -> 1; else -> return -1 }
            if(p.y<tops[side]) return -1
            var lo=Double.POSITIVE_INFINITY;var hi=Double.NEGATIVE_INFINITY;var crossings=0
            for(i in oval.indices) {
                val a=oval[i];val b=oval[(i+1)%oval.size]
                if((a.y>p.y)!=(b.y>p.y)) {
                    val u=a.x+(b.x-a.x)*(p.y-a.y)/(b.y-a.y)
                    lo=min(lo,u);hi=max(hi,u);crossings++
                }
            }
            if(crossings!=2) return -1
            val outer=if(side==0) lo else hi;val inner=medial(side,p.y)
            val width=abs(inner-outer)
            if(width<=0) return -1
            val t=if(side==0) (p.x-outer)/width else (outer-p.x)/width
            if(t<0 || t>1) return -1
            // Only full model-pixel footprints INSIDE the actual face oval and vertical cheek band.
            // No oval dilation; forehead/hair and everything below the lower lip are excluded.
            for(dx in listOf(-halfPixel,halfPixel)) for(dy in listOf(-halfPixel,halfPixel)) {
                val corner=uv(Point(x+dx,y+dy))
                if(corner.y<tops[side] || corner.y>bottom || !polygonContains(corner,oval)) return -1
            }
            return side*3+min((t*3).toInt(),2)
        }
        fun part(x: Double,y: Double): Int {
            if(x!=lastX || y!=lastY) { lastX=x;lastY=y;last=classify(x,y) }
            return last
        }
    }
    fun windows(five: List<Point>,outline: Outline,alignment: Alignment): List<Window> {
        require(five.size==5 && outline.eyes.size==2 && outline.eyes.all { it.size>=3 } &&
            outline.noseBottom.size>=2 && outline.lowerLip.size>=2 && outline.face.size>=8)
        val cheeks=Cheeks(five,outline,alignment)
        val result=FaceOccShadowGeometry.patches(five,emptyList()).map { it as Window }.toMutableList()
        for(side in 0..1) for(band in 0..2) result+=object: Window {
            override val name=sides[side]+"/"+bands[band]
            override fun contains(x: Double,y: Double)=cheeks.part(x,y)==side*3+band
        }
        return result
    }
    // Reporting only: assess each strip independently; never stamp the overall decision on it.
    fun regionAssessment(m: Measurement): FaceOccRules.Decision {
        val parent=m.name.substringBefore('/')
        if(parent !in FaceOccRules.limits || (m.name.contains('/') &&
            (parent !in sides || m.name.substringAfter('/') !in bands)))
            return FaceOccRules.unavailable("unknown_region")
        val r=FaceOccRules.Region(parent,m.samples,m.nonvisible)
        if(m.samples !in FaceOccRules.MIN_SAMPLES..65536 || m.nonvisible !in 0..m.samples)
            return FaceOccRules.unavailable("invalid_or_insufficient_samples")
        val state=FaceOccRules.regionState(r)
        return FaceOccRules.Decision(state,when(state) {
            FaceOccRules.State.CLEAR -> "within_existing_clear_band"
            FaceOccRules.State.OCCLUDED -> "above_existing_occlusion_limit"
            FaceOccRules.State.UNAVAILABLE -> "between_existing_limits"
        },m.name)
    }
    /** The edge strip touches the face contour, where contour and visible-face mask disagree on
     * clean faces (device: 3–10% edge vs 0% middle/inner). It is logged but does not gate; a hand
     * at the face edge is blocked by the hand-proximity gate (live and JPEG) instead. */
    val gateBands=listOf("middle","inner")
    /** Preserve centralized thresholds/names: each cheek uses its WORST adequately sampled gated strip.
     * Missing/undersampled strips are UNKNOWN, never dropped or diluted into a whole-cheek average. */
    fun forGate(raw: List<Measurement>,minSamples: Int): List<Measurement> {
        val expected=baseNames+sides.flatMap { side -> bands.map { side+"/"+it } }
        if(raw.size!=expected.size || raw.map { it.name }.toSet()!=expected.toSet())
            return (baseNames+sides).map { Measurement(it,0,0) }
        val result=baseNames.map { name -> raw.single { it.name==name } }.toMutableList()
        for(side in sides) {
            val parts=raw.filter { p -> gateBands.any { p.name==side+"/"+it } }
            result+=if(parts.any { it.samples !in minSamples..65536 || it.nonvisible !in 0..it.samples }) Measurement(side,0,0)
            else parts.maxBy { checkNotNull(it.ratio) }.let { Measurement(side,it.samples,it.nonvisible) }
        }
        return result
    }
}
