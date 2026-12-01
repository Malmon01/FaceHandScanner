package com.example.facehandscanner.camera

import kotlin.math.*

/** Debug measurement patches, not occluder classes, anatomical segmentation or acceptance rules. */
internal object FaceOccShadowGeometry {
    data class Point(val x: Double, val y: Double)
    data class Alignment(val scale: Double, val dx: Double, val dy: Double)
    interface Window { val name: String;fun contains(x: Double,y: Double): Boolean }
    data class Patch(override val name: String, val center: Point, val rx: Double, val ry: Double,
                     val ux: Double, val uy: Double): Window {
        override fun contains(x: Double, y: Double): Boolean {
            val a=((x-center.x)*ux+(y-center.y)*uy)/rx
            val b=(-(x-center.x)*uy+(y-center.y)*ux)/ry
            return a*a+b*b<=1.0
        }
    }
    data class Measurement(val name: String, val samples: Int, val nonvisible: Int) {
        val ratio: Double? get() = if(samples==0) null else nonvisible.toDouble()/samples
    }
    // pinv([Lm3D,1]), calculated once from the ORIGINAL similarity_Lm3D_all.mat.
    // Same five-point POS least-squares fit as the desktop prototype, not a new alignment.
    private val pinv=arrayOf(
        doubleArrayOf(-.9776562707522474,.9740523767312225,.008951027184092134,-.7890218668584924,.7836747336954251),
        doubleArrayOf(.6583620219987251,.6515940019991857,.35973120471590614,-.832738214381848,-.8369490143319691),
        doubleArrayOf(-.6547357046362903,-.6786256805113622,2.6710321455438337,-.659106006722297,-.6785647536738845),
        doubleArrayOf(.3952719508129996,.4018380810936633,-.4590084723245489,.32824897129639435,.3336494691214922))

    fun alignment(five: List<Point>, height: Int): Alignment {
        require(five.size==5 && height>0 && five.all { it.x.isFinite() && it.y.isFinite() })
        val x=DoubleArray(4) { r -> (0..4).sumOf { pinv[r][it]*five[it].x } }
        val y=DoubleArray(4) { r -> (0..4).sumOf { pinv[r][it]*(height-1-five[it].y) } }
        val size=(sqrt((0..2).sumOf { x[it]*x[it] })+sqrt((0..2).sumOf { y[it]*y[it] }))/2
        require(size.isFinite() && size>0)
        val s=116.0/size
        return Alignment(s,128-x[3]*s,128-(height-y[3])*s).also {
            require(listOf(it.scale,it.dx,it.dy).all(Double::isFinite))
        }
    }

    /** Five points are IMAGE-left eye/right eye/nose/left mouth/right mouth (not anatomical labels). */
    fun patches(five: List<Point>, cheeks: List<Point>): List<Patch> {
        require(five.size==5 && (five+cheeks).all { it.x.isFinite() && it.y.isFinite() })
        val (a,b,n,l,r)=five
        val d=hypot(b.x-a.x,b.y-a.y);require(d>0 && a.x<b.x && l.x<r.x)
        val ux=(b.x-a.x)/d;val uy=(b.y-a.y)/d
        val mid=Point((a.x+b.x)/2,(a.y+b.y)/2)
        fun down(p: Point)=-(p.x-mid.x)*uy+(p.y-mid.y)*ux
        require(down(n)>0 && down(l)>down(n) && down(r)>down(n))
        fun patch(name: String,p: Point,rx: Double,ry: Double)=Patch(name,p,rx,ry,ux,uy)
        val result=mutableListOf(patch("eye_image_left_core",a,.22*d,.095*d),
            patch("eye_image_right_core",b,.22*d,.095*d)) // Same core ellipse as FaceEyeRegions.
        result+=patch("nose_bridge_base_patch",Point((mid.x+n.x)/2,(mid.y+n.y)/2),.15*d,down(n)/2+.08*d)
        result+=patch("mouth_corner_patch",Point((l.x+r.x)/2,(l.y+r.y)/2),hypot(r.x-l.x,r.y-l.y)/2+.05*d,.12*d)
        cheeks.sortedBy { it.x }.forEachIndexed { i,p ->
            result+=patch(if(i==0) "cheek_image_left_patch" else "cheek_image_right_patch",p,.18*d,.22*d)
        }
        // No jaw patch: current photo detector does not produce a jaw contour.
        return result
    }

    /** [excluded] (patch name, source x, source y) drops a sample from BOTH counts, e.g. a confirmed
     * clear-glasses frame over the cheek. It never turns a counted non-visible sample into a visible one. */
    fun measure(logits: FloatArray, a: Alignment, patches: List<Window>, width: Int, height: Int,
                excluded: ((String,Double,Double) -> Boolean)? = null, active: () -> Unit = {}): List<Measurement> {
        require(logits.size==256*256 && logits.all(Float::isFinite))
        val totals=IntArray(patches.size);val hidden=IntArray(patches.size)
        for(y in 0..255) {
            active()
            for(x in 0..255) {
                val px=(x-a.dx)/a.scale;val py=(y-a.dy)/a.scale
                if(px<0 || py<0 || px>=width || py>=height) continue // Never count reflected padding.
                patches.forEachIndexed { i,p -> if(p.contains(px,py) && excluded?.invoke(p.name,px,py)!=true) {
                    totals[i]++;if(logits[y*256+x]<=0f) hidden[i]++ // Original logit threshold, no new gate.
                } }
            }
        }
        return patches.mapIndexed { i,p -> Measurement(p.name,totals[i],hidden[i]) }
    }

    private fun reflect(p: Int,size: Int): Int {
        if(size==1) return 0
        val cycle=2*(size-1);val q=((p%cycle)+cycle)%cycle
        return if(q<size) q else cycle-q
    }
    /** RGB bilinear + REFLECT_101 + original 10x10 padding blur, RGB/255 NCHW.
     * Scalar JVM vs optimized OpenCV rounding is checked to one uint8 quantization step. */
    fun tensor(width: Int,height: Int,a: Alignment,readRow: (Int,IntArray)->Unit,
               active: () -> Unit = {}): FloatArray {
        require(width>0 && height>0 && a.scale>0 && listOf(a.scale,a.dx,a.dy).all(Double::isFinite))
        val inv=a.scale/(a.scale*a.scale);val tx=-a.dx*inv;val ty=-a.dy*inv
        val rowA=IntArray(width);val rowB=IntArray(width)
        var cachedA=-1;var cachedB=-1
        val warped=IntArray(256*256)
        for(y in 0..255) {
            active()
            val yy=inv*y+ty
            val y0=floor(yy).toInt();val fy=yy-y0
            val ya=reflect(y0,height);val yb=reflect(y0+1,height)
            if(ya!=cachedA) { readRow(ya,rowA);cachedA=ya }
            if(yb!=cachedB) { readRow(yb,rowB);cachedB=yb }
            for(x in 0..255) {
                val xx=inv*x+tx;val x0=floor(xx).toInt();val fx=xx-x0
                val xa=reflect(x0,width);val xb=reflect(x0+1,width)
                val w00=(1-fx)*(1-fy);val w01=fx*(1-fy);val w10=(1-fx)*fy;val w11=fx*fy
                var rgb=0
                for(c in 0..2) {
                    val shift=16-8*c
                    val value=Math.rint(((rowA[xa] ushr shift) and 255)*w00+((rowA[xb] ushr shift) and 255)*w01+
                        ((rowB[xa] ushr shift) and 255)*w10+((rowB[xb] ushr shift) and 255)*w11).toInt().coerceIn(0,255)
                    rgb=rgb or (value shl shift)
                }
                warped[y*256+x]=rgb
            }
        }
        val pl=max(a.dx.toInt(),0);val pt=max(a.dy.toInt(),0)
        fun sliceStart(v: Int)=if(v<0) max(256+v,0) else v
        val pr=sliceStart(min(((width-1)*a.scale+a.dx).toInt(),255))
        val pb=sliceStart(min(((height-1)*a.scale+a.dy).toInt(),255))
        val result=FloatArray(3*256*256)
        for(y in 0..255) {
            active()
            for(x in 0..255) {
                val padded=y<pt || y>=pb || x<pl || x>=pr
                for(c in 0..2) {
                    val shift=16-8*c
                    val value=if(!padded) (warped[y*256+x] ushr shift) and 255 else {
                        var sum=0
                        for(j in -5..4) for(i in -5..4)
                            sum+=(warped[reflect(y+j,256)*256+reflect(x+i,256)] ushr shift) and 255
                        (sum+50)/100
                    }
                    result[c*65536+y*256+x]=value/255f
                }
            }
        }
        return result
    }
}
