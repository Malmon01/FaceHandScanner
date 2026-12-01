package com.example.facehandscanner.camera

internal object PalmCaptureFixture {
    fun points(shift: Float=0f): List<android.graphics.PointF> {
        val p=MutableList(21) { android.graphics.PointF().apply { x=320f+shift; y=420f } }
        p[4]=android.graphics.PointF().apply { x=130f+shift; y=280f }
        for((base,x) in listOf(5 to 220f,9 to 285f,13 to 350f,17 to 410f)) {
            val top=if(base==9) 40f else 70f
            for(j in 0..3) p[base+j]=android.graphics.PointF().apply {
                this.x=x+shift; y=240f-(240f-top)*j/3f
            }
        }
        return p
    }
}
