package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class PalmDetailSignalTest {
    private val size=96
    private fun texture()=DoubleArray(size*size) {i ->128+8*sin(2*PI*(i%size)/10)+6*sin(2*PI*(i/size)/14)}
    private fun analyze(p: DoubleArray)=checkNotNull(PalmDetailSignal.analyze(p,size))
    private fun enough(r: PalmDetailSignal.Result)=PalmDetailQuality.hasEnoughDetail(
        PalmDetailQuality.Measurement(r.laplacianVariance,r.contrast,r.detailContrast))
    @Test fun smoothIlluminationCannotTurnDetailedTextureIntoABlurVerdict() {
        val pixels=texture();val baseline=analyze(pixels)
        val shaded=DoubleArray(pixels.size) {i ->val x=(i%size-47.5)/size;val y=(i/size-47.5)/size
            pixels[i]+100*x+50*y+40*x*y}
        assertTrue(shaded.all {it in 0.0..255.0})
        val result=analyze(shaded)
        assertTrue(enough(baseline))
        assertTrue("Fixture must reproduce the old contrast penalty",result.laplacianVariance/(result.contrast*result.contrast)<.0065)
        assertEquals(baseline.laplacianVariance,result.laplacianVariance,1e-9)
        assertEquals(baseline.detailContrast,result.detailContrast,1e-8)
        assertTrue(enough(result))
    }
    @Test fun blurRemainsRejectedEvenWithIlluminationRemoved() {
        var pixels=texture()
        repeat(20) {
            val old=pixels
            pixels=DoubleArray(old.size) {i ->val x=i%size;val y=i/size;var sum=0.0
                for(dy in -1..1)for(dx in -1..1)sum+=old[(y+dy).coerceIn(0,size-1)*size+(x+dx).coerceIn(0,size-1)]*
                    (if(dx==0)2 else 1)*(if(dy==0)2 else 1)
                sum/16}
        }
        assertFalse(enough(analyze(pixels)))
        val shaded=DoubleArray(pixels.size) {i ->pixels[i]+80*(i%size-47.5)/size}
        assertFalse(enough(analyze(shaded)))
    }
    @Test fun flatAndShadowOnlySurfacesHaveNoUsableDetail() {
        assertFalse(enough(analyze(DoubleArray(size*size){128.0})))
        val ramp=DoubleArray(size*size){i ->128+100*(i%size-47.5)/size+40*(i/size-47.5)/size}
        val result=analyze(ramp)
        assertEquals(0.0,result.laplacianVariance,1e-8);assertFalse(enough(result))
    }
    @Test fun absoluteDetailFloorIsStillEnforced() {
        val low=texture().map {128+(it-128)*.1}.toDoubleArray()
        assertFalse(enough(analyze(low)))
    }
    @Test fun constantExposureOffsetDoesNotChangeDetail() {
        val baseline=analyze(texture());val brighter=analyze(texture().map {it+20}.toDoubleArray())
        assertEquals(baseline.laplacianVariance,brighter.laplacianVariance,1e-10)
        assertEquals(baseline.detailContrast,brighter.detailContrast,1e-8)
    }
    @Test fun invalidSamplesCannotBeMeasured() {
        assertNull(PalmDetailSignal.analyze(DoubleArray(10),size))
        assertNull(PalmDetailSignal.analyze(texture().apply {this[100]=Double.NaN},size))
    }
}
