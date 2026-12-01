package com.example.facehandscanner.camera

import androidx.compose.ui.geometry.Rect
import kotlin.math.abs

/** Debug transitions only; no timers, images, history-based permissions or per-frame logging. */
internal class FacePlacementTrace(private val enabled: Boolean, private val sink: (String) -> Unit) {
    private var previous: String? = null
    fun reset() { previous=null }
    fun changed(key: String, fields: () -> String) {
        if(!enabled || key==previous) return
        previous=key
        try { sink("stage=placement ${fields()}") }
        catch (_: Exception) {} catch (_: LinkageError) {} catch (_: OutOfMemoryError) {}
    }
    companion object {
        fun metrics(face: Rect?, guide: Rect, continuing: Boolean): String {
            val ss=if(continuing) FaceGuideGeometry.CONTINUING_SIZE_SLACK else 0f
            val cs=if(continuing) FaceGuideGeometry.CONTINUING_CENTER_SLACK else 0f
            val minW=FaceGuideGeometry.minWidthRatio()-ss;val maxW=FaceGuideGeometry.MAX_WIDTH_RATIO+ss
            val minH=FaceGuideGeometry.minHeightRatio()-ss;val maxH=FaceGuideGeometry.MAX_HEIGHT_RATIO+ss
            val maxX=FaceGuideGeometry.MAX_HORIZONTAL_OFFSET+cs;val maxY=FaceGuideGeometry.MAX_VERTICAL_OFFSET+cs
            val thresholds="continuing=$continuing widthRange=$minW..$maxW heightRange=$minH..$maxH centerMax=$maxX,$maxY fullBoundsInsideGuideRequired=true"
            if(face==null || guide.width<=0 || guide.height<=0 ||
                !listOf(face.left,face.top,face.right,face.bottom,guide.left,guide.top,guide.right,guide.bottom).all { it.isFinite() } ||
                face.width<=0 || face.height<=0) return "ratios=unavailable $thresholds"
            val wr=face.width/guide.width;val hr=face.height/guide.height
            val dx=(face.center.x-guide.center.x)/guide.width;val dy=(face.center.y-guide.center.y)/guide.height
            val failed=buildList {
                if(wr<minW) add("width_below_min");if(wr>maxW) add("width_above_max")
                if(hr<minH) add("height_below_min");if(hr>maxH) add("height_above_max")
                if(abs(dx)>maxX) add("center_x");if(abs(dy)>maxY) add("center_y")
                if(face.left<guide.left || face.right>guide.right || face.top<guide.top || face.bottom>guide.bottom) add("outside_guide_bounds")
            }
            return "widthRatio=$wr heightRatio=$hr centerOffsetX=$dx centerOffsetY=$dy failed=${failed.ifEmpty { listOf("none") }} $thresholds"
        }
    }
}
