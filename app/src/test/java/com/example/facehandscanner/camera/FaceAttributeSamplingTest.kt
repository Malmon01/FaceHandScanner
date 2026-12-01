package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class FaceAttributeSamplingTest {
    private fun source(w: Int,h: Int,color: Int) = object : FacePixelSource {
        override val width=w;override val height=h
        override fun rgb(x:Int,y:Int):Int {
            require(x in 0 until width && y in 0 until height)
            return color
        }
    }
    @Test fun faceAspectRatioIsPreservedWithCenteredBlackPadding() {
        val a=FaceAttributeSampling.tensor(source(100,200,0xff0000),FacePixelRegion(0,0,100,200))
        fun red(x:Int,y:Int)=a[y*128+x]
        assertEquals(0f,red(31,64),0f);assertEquals(1f,red(32,64),0f)
        assertEquals(1f,red(95,64),0f);assertEquals(0f,red(96,64),0f)
        assertTrue(a.sliceArray(128*128 until a.size).all{it==0f})
    }
    @Test fun rgbNormalizationHasNoSecondMeanOrStandardDeviationTransform() {
        val a=FaceAttributeSampling.tensor(source(160,160,0x804020),FacePixelRegion(0,0,160,160))
        assertEquals(128/255f,a[0],.000001f)
        assertEquals(64/255f,a[128*128],.000001f)
        assertEquals(32/255f,a[2*128*128],.000001f)
        assertTrue(a.all{it in 0f..1f})
    }
    @Test fun wideSmallFacesAreEnlargedAndLetterboxedRatherThanStretched() {
        val a=FaceAttributeSampling.tensor(source(40,20,0x00ff00),FacePixelRegion(0,0,40,20))
        val green=128*128
        assertEquals(0f,a[green+31*128],0f);assertEquals(1f,a[green+32*128],0f)
        assertEquals(1f,a[green+95*128],0f);assertEquals(0f,a[green+96*128],0f)
    }
    @Test fun invalidFaceCannotSilentlyBecomeAValidModelInput() {
        assertThrows(IllegalArgumentException::class.java){FaceAttributeSampling.tensor(source(160,160,0),FacePixelRegion(-1,0,160,160))}
        assertThrows(IllegalArgumentException::class.java){FaceAttributeSampling.tensor(source(160,160,0),FacePixelRegion(1,1,1,10))}
    }
}
