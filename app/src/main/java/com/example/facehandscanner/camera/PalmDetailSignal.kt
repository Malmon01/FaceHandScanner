package com.example.facehandscanner.camera

/** Canonical palm grid math, independent of Android/image decoding. */
internal object PalmDetailSignal {
    data class Result(val laplacianVariance: Double,val contrast: Double,val detailContrast: Double)

    fun analyze(pixels: DoubleArray,size: Int): Result? {
        if(size<8 || pixels.size!=size*size || pixels.any {!it.isFinite()})return null
        val smooth=DoubleArray(pixels.size)
        val weights=intArrayOf(1,2,1)
        for(y in 1 until size-1)for(x in 1 until size-1) {
            var value=0.0
            for(dy in -1..1)for(dx in -1..1)value+=pixels[(y+dy)*size+x+dx]*weights[dy+1]*weights[dx+1]
            smooth[y*size+x]=value/16.0
        }
        var count=0;var lapSum=0.0;var lapSquared=0.0;var sum=0.0;var squared=0.0
        var covarianceX=0.0;var covarianceY=0.0;var covarianceXY=0.0
        var varianceX=0.0;var varianceY=0.0;var varianceXY=0.0
        val center=(size-1)/2.0
        // Symmetric rectangular domain makes centered x, y, and x*y orthogonal
        // to each other and the mean. Bilinear illumination has zero Laplacian.
        for(y in 2 until size-2)for(x in 2 until size-2) {
            val i=y*size+x;val value=smooth[i]
            val lap=smooth[i-1]+smooth[i+1]+smooth[i-size]+smooth[i+size]-4*value
            val dx=(x-center)/size;val dy=(y-center)/size;val xy=dx*dy
            lapSum+=lap;lapSquared+=lap*lap;sum+=value;squared+=value*value;count++
            covarianceX+=dx*value;covarianceY+=dy*value;covarianceXY+=xy*value
            varianceX+=dx*dx;varianceY+=dy*dy;varianceXY+=xy*xy
        }
        val rawVariance=(squared/count-(sum/count)*(sum/count)).coerceAtLeast(0.0)
        val illuminationVariance=(covarianceX*covarianceX/varianceX+covarianceY*covarianceY/varianceY+
            covarianceXY*covarianceXY/varianceXY)/count
        return Result((lapSquared/count-(lapSum/count)*(lapSum/count)).coerceAtLeast(0.0),
            kotlin.math.sqrt(rawVariance),kotlin.math.sqrt((rawVariance-illuminationVariance).coerceAtLeast(0.0)))
    }
}
