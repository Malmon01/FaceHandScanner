package com.example.facehandscanner.camera

import com.example.facehandscanner.camera.FaceOccShadowGeometry.Point
import com.example.facehandscanner.camera.FaceOccShadowGeometry.Alignment
import com.example.facehandscanner.camera.FaceOccShadowGeometry.Measurement
import com.example.facehandscanner.camera.FaceOccShadowGeometry.Window
import kotlin.math.hypot

/** Debug trial: one output-grid pixel of contour/mask registration uncertainty.
 * Does NOT remove the edge strip: both uncertain and occluded strips require valid depth evidence.
 * Only independently clear deeper samples can resolve a non-clear strip.
 * This is not proof that shallow nonvisibility is harmless or a hand-class detector.
 */
internal object FaceOccBoundaryEvidence {
    // Resolution-based trial, NOT the 1.86px observed maximum rounded to a fitted cutoff.
    // Distances are from pixel footprints on the aligned 256x256 output to the real contour.
    // In source pixels the margin is 1/a.scale: resizing a source and its landmarks together
    // preserves the decision. This remains an unvalidated registration assumption.
    const val REGISTRATION_PIXELS=1.0
    fun resolve(raw: Measurement, deep: Measurement): Measurement {
        if(!raw.name.endsWith("/edge")) return raw
        if(raw.name!=deep.name || raw.samples !in FaceOccRules.MIN_SAMPLES..65536 ||
            raw.nonvisible !in 0..raw.samples || deep.samples !in FaceOccRules.MIN_SAMPLES..raw.samples ||
            deep.nonvisible !in 0..deep.samples || deep.nonvisible>raw.nonvisible ||
            raw.nonvisible-deep.nonvisible>raw.samples-deep.samples) return Measurement(raw.name,0,0)
        val original=FaceOccCheekGeometry.regionAssessment(raw).state
        return if(original==FaceOccRules.State.CLEAR) raw else deep
    }
    /** Minimum contour distance to the CLOSED pixel footprint, not merely its center.
     * The original 1-model-pixel registration margin is unchanged. A cell is deep only
     * when its entire area is beyond that margin. Source footprint scales as 1/a.scale.
     */
    internal fun depthToPixelCell(polygon: List<Point>,x: Double,y: Double): Double {
        val left=x-.5;val right=x+.5;val top=y-.5;val bottom=y+.5
        fun pointBox(p:Point)=hypot(maxOf(left-p.x,0.0,p.x-right),maxOf(top-p.y,0.0,p.y-bottom))
        return polygon.indices.minOf { i ->
            val p=polygon[i];val q=polygon[(i+1)%polygon.size];val dx=q.x-p.x;val dy=q.y-p.y
            var lo=0.0;var hi=1.0
            fun clip(v:Double,d:Double,min:Double,max:Double):Boolean {
                if(d==0.0) return v in min..max
                val a=(min-v)/d;val b=(max-v)/d
                lo=maxOf(lo,minOf(a,b));hi=minOf(hi,maxOf(a,b));return lo<=hi
            }
            if(clip(p.x,dx,left,right) && clip(p.y,dy,top,bottom)) 0.0 else {
                var best=minOf(pointBox(p),pointBox(q));val length=dx*dx+dy*dy
                for(cx in listOf(left,right)) for(cy in listOf(top,bottom)) {
                    val u=if(length==0.0) 0.0 else (((cx-p.x)*dx+(cy-p.y)*dy)/length).coerceIn(0.0,1.0)
                    best=minOf(best,hypot(cx-p.x-u*dx,cy-p.y-u*dy))
                }
                best
            }
        }
    }
    fun adjust(raw: List<Measurement>,logits: FloatArray,a: Alignment,windows: List<Window>,
               outline: FaceOccCheekGeometry.Outline,width: Int,height: Int,active: ()->Unit={}): List<Measurement> {
        require(logits.size==65536 && logits.all(Float::isFinite))
        require(a.scale.isFinite() && a.scale>0 && a.dx.isFinite() && a.dy.isFinite())
        val polygon=outline.face.map { Point(it.x*a.scale+a.dx,it.y*a.scale+a.dy) }
        require(polygon.size>=8 && polygon.all { it.x.isFinite() && it.y.isFinite() })
        return raw.map { m ->
            if(!m.name.endsWith("/edge")) return@map m
            val w=windows.singleOrNull { it.name==m.name } ?: return@map Measurement(m.name,0,0)
            var all=0;var hidden=0;var deep=0;var deepHidden=0
            for(y in 0..255) {
                active()
                for(x in 0..255) {
                    val px=(x-a.dx)/a.scale;val py=(y-a.dy)/a.scale
                    if(px<0 || py<0 || px>=width || py>=height || !w.contains(px,py)) continue
                    all++;if(logits[y*256+x]<=0f) hidden++
                    if(depthToPixelCell(polygon,x.toDouble(),y.toDouble())>REGISTRATION_PIXELS) {
                        deep++;if(logits[y*256+x]<=0f) deepHidden++
                    }
                }
            }
            // Same mask/geometry only: mismatched or missing evidence must never clear a capture.
            if(all!=m.samples || hidden!=m.nonvisible) Measurement(m.name,0,0)
            else resolve(m,Measurement(m.name,deep,deepHidden))
        }
    }
}
