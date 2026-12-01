package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.PointF
import android.content.ContextWrapper
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.io.DataInputStream
import java.util.UUID

class PalmIlluminationDeviceTest {
    @Test fun rejectedMeasurementGridIsExactSmallAndQuotaLimitedWithoutPng() {
        val target=InstrumentationRegistry.getInstrumentation().targetContext
        val source=File(target.cacheDir,"hand_rejection_evidence/case-1793964659518-262a5c0f-8474-4675-8d35-03e79a560523")
        assumeTrue(File(source,"original.png").isFile)
        val folder=File(target.cacheDir,"palm_probe_test_${UUID.randomUUID()}").apply {check(mkdir())}
        val context=object: ContextWrapper(target) {override fun getCacheDir()=folder}
        val root=File(folder,"palm_detail_evidence").apply {check(mkdir())}
        File(root,"arm").writeText("4")
        val meta=JSONObject(File(source,"result.json").readText()).getJSONObject("sourceFrame")
        val a=meta.getJSONArray("landmarks").getJSONArray(0)
        val points=(0 until 21).map {i ->val p=a.getJSONArray(i);PointF(p.getDouble(0).toFloat(),p.getDouble(1).toFloat())}
        val frame=HandFrameResult(1,imageWidth=meta.getInt("width"),imageHeight=meta.getInt("height"),handPoints=listOf(points))
        val bitmap=checkNotNull(BitmapFactory.decodeFile(File(source,"original.png").path))
        try {
            var grid: DoubleArray?=null
            assertFalse(PalmDetailQuality.hasEnoughDetail(checkNotNull(PalmDetailQuality.measure(bitmap,points){grid=it})))
            val checked=HandCaptureVerification(frame,HandCaptureStatus.IMAGE_UNCLEAR,123,"image_quality","รายละเอียดฝ่ามือไม่พอ")
            HandRejectionEvidence.recordOriginal(context,bitmap,checked)
            val binary=File(root,"probe-0.pds")
            assertEquals(73736L,binary.length())
            DataInputStream(binary.inputStream().buffered()).use {input ->
                assertEquals(0x50444c34,input.readInt());assertEquals(96,input.readInt())
                checkNotNull(grid).forEach {assertEquals(it,input.readDouble(),0.0)}
                assertEquals(-1,input.read())
            }
            assertEquals("3",File(root,"arm").readText())
            assertFalse(folder.walk().any {it.extension=="png"})
            assertEquals(123L,JSONObject(File(root,"probe-0.json").readText()).getLong("requestId"))
        } finally {bitmap.recycle();folder.walkBottomUp().forEach {it.delete()}}
    }
    @Test fun illuminationCorrectionPreservesRealDetailsButStillRejectsBlurAndLowAbsoluteDetail() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val root=File(context.cacheDir,"hand_rejection_evidence")
        val ids=listOf("case-1793964639788-9ca141ff-2910-4345-83fa-96cb49d4eee5",
            "case-1793964659518-262a5c0f-8474-4675-8d35-03e79a560523")
        assumeTrue(ids.all {File(root,"$it/original.png").isFile})
        for((index,id) in ids.withIndex()) {
            val directory=File(root,id);val meta=JSONObject(File(directory,"result.json").readText())
            val a=meta.getJSONObject("sourceFrame").getJSONArray("landmarks").getJSONArray(0)
            val points=(0 until 21).map {i ->val p=a.getJSONArray(i);PointF(p.getDouble(0).toFloat(),p.getDouble(1).toFloat())}
            val image=checkNotNull(BitmapFactory.decodeFile(File(directory,"original.png").path))
            try {
                var sample: DoubleArray?=null
                val measured=checkNotNull(PalmDetailQuality.measure(image,points){sample=it})
                assertEquals(index==0,PalmDetailQuality.hasEnoughDetail(measured))
                val pixels=checkNotNull(sample)
                val shaded=DoubleArray(pixels.size) {i ->pixels[i]+100*(i%96-47.5)/96+30*(i/96-47.5)/96}
                val base=checkNotNull(PalmDetailSignal.analyze(pixels,96))
                val changed=checkNotNull(PalmDetailSignal.analyze(shaded,96))
                assertEquals(base.laplacianVariance,changed.laplacianVariance,1e-8)
                assertEquals(base.detailContrast,changed.detailContrast,1e-7)
                val tiny=Bitmap.createScaledBitmap(image,36,48,true)
                val blur=Bitmap.createScaledBitmap(tiny,image.width,image.height,true);tiny.recycle()
                try {assertFalse(PalmDetailQuality.hasEnoughDetail(checkNotNull(PalmDetailQuality.measure(blur,points))))}
                finally {blur.recycle()}
            } finally {image.recycle()}
        }
    }
}
