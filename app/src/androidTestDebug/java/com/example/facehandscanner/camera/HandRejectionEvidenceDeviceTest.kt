package com.example.facehandscanner.camera

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.PointF
import androidx.test.platform.app.InstrumentationRegistry
import com.example.facehandscanner.core.HandDetectionCore
import com.example.facehandscanner.storage.SavedHandImage
import com.example.facehandscanner.storage.SavedPalmImage
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit

class HandRejectionEvidenceDeviceTest {
    private fun isolated(test: (Context,File)->Unit) {
        val target=InstrumentationRegistry.getInstrumentation().targetContext
        val folder=File(target.cacheDir,"hand_rejection_test_${UUID.randomUUID()}").apply {check(mkdir())}
        val context=object: ContextWrapper(target) {override fun getCacheDir()=folder}
        try {test(context,File(folder,HandRejectionEvidence.ROOT))}
        finally {folder.walkBottomUp().forEach {it.delete()}} // This unique test-owned cache only.
    }
    private fun image()=Bitmap.createBitmap(64,96,Bitmap.Config.ARGB_8888).apply {
        for(y in 0 until height)for(x in 0 until width)setPixel(x,y,Color.rgb(50+x*2,40+y*2,80+(x+y)%100))
    }
    private fun frame(bitmap: Bitmap)=HandFrameResult(1,imageWidth=bitmap.width,imageHeight=bitmap.height,
        handSides=listOf(HandSide.RIGHT),handPoses=listOf(HandPose.OPEN),handFacings=listOf(HandFacing.PALM),
        palmTiltDegrees=listOf(12f),handPoints=listOf((0..20).map {PointF(15f+it,25f+it)}))
    private fun failed(bitmap: Bitmap)=HandCaptureVerification(frame(bitmap),HandCaptureStatus.QUALITY_UNCERTAIN,
        requestId=77,checkStage="image_quality",qualityDetail="device test rejection")
    private fun arm(root: File): File {check(root.isDirectory||root.mkdirs());return File(root,"arm").apply {writeText("4")}}
    private fun cases(root: File)=root.listFiles()?.filter {it.isDirectory && it.name.startsWith("case-")}.orEmpty()
    private fun jpeg(folder: File,name: String,bitmap: Bitmap)=File(folder,name).apply {
        outputStream().use {check(bitmap.compress(Bitmap.CompressFormat.JPEG,95,it))}
    }
    private fun sha(file: File)=MessageDigest.getInstance("SHA-256").digest(file.readBytes())
        .joinToString(""){"%02x".format(it.toInt() and 255)}

    @Test fun exactPixelsAndBothJpegsSurvivePendingCleanupWithHashesAndReason()=isolated {context,root ->
        val original=image()
        try {
            arm(root)
            val hand=jpeg(root,"pending-hand.jpg",original)
            val palm=jpeg(root,"pending-palm.jpg",original)
            val handBytes=hand.readBytes();val palmBytes=palm.readBytes()
            val pair=SavedHandImage(hand,64,96,HandSide.RIGHT,SavedPalmImage(palm,64,96))
            val check=failed(original)
            assertTrue(HandRejectionEvidence.recordEncoded(context,original,pair,frame(original),check,"encoded_hand"))
            pair.deleteFiles()
            val directory=cases(root).single()
            assertArrayEquals(handBytes,File(directory,"capture.jpg").readBytes())
            assertArrayEquals(palmBytes,File(directory,"palm.jpg").readBytes())
            val restored=checkNotNull(BitmapFactory.decodeFile(File(directory,"original.png").path))
            try {assertTrue(original.sameAs(restored))}finally {restored.recycle()}
            val metadata=JSONObject(File(directory,"result.json").readText())
            assertEquals("encoded_hand",metadata.getString("stage"));assertEquals(77,metadata.getLong("requestId"))
            assertEquals("QUALITY_UNCERTAIN",metadata.getString("status"))
            assertEquals("PASSED_HAND_CHECKS",metadata.getString("originalStatus"))
            assertEquals(check.qualityDetail,metadata.getString("qualityDetail"))
            for(name in listOf("original.png","capture.jpg","palm.jpg")) {
                assertEquals(sha(File(directory,name)),metadata.getJSONObject("files").getJSONObject(name).getString("sha256"))
            }
            assertEquals("3",File(root,"arm").readText());assertFalse(original.isRecycled)
        } finally {original.recycle()}
    }
    @Test fun onlyArmedRejectionsConsumeQuotaAndSessionCannotExtendItsExpiry()=isolated {context,root ->
        val original=image()
        try {
            val check=failed(original)
            assertFalse(HandRejectionEvidence.recordOriginal(context,original,check))
            val marker=arm(root);val armedAt=System.currentTimeMillis()-60*60*1000
            check(marker.setLastModified(armedAt))
            assertFalse(HandRejectionEvidence.recordOriginal(context,original,check.copy(status=HandCaptureStatus.PASSED_HAND_CHECKS)))
            assertEquals("4",marker.readText())
            repeat(4){assertTrue(HandRejectionEvidence.recordOriginal(context,original,check))}
            assertFalse(HandRejectionEvidence.recordOriginal(context,original,check))
            assertEquals(4,cases(root).size);assertEquals("0",marker.readText())
            assertTrue(kotlin.math.abs(marker.lastModified()-armedAt)<1000)
        } finally {original.recycle()}
    }
    @Test fun expiredSessionAndExpiredEvidenceAreCleanedWithoutTouchingUnrelatedFiles()=isolated {context,root ->
        val original=image()
        try {
            val marker=arm(root)
            val old=File(root,"case-old").apply {check(mkdir())}
            File(old,"original.png").writeText("test only")
            val unrelated=File(root,"unrelated.txt").apply {writeText("keep")}
            val expired=System.currentTimeMillis()-HandRejectionEvidence.TTL_MS-10000
            check(old.setLastModified(expired));check(marker.setLastModified(expired))
            HandRejectionEvidence.maintain(context)
            assertFalse(old.exists());assertTrue(unrelated.isFile)
            assertFalse(HandRejectionEvidence.recordOriginal(context,original,failed(original)))
            assertEquals("4",marker.readText())
        } finally {original.recycle()}
    }
    @Test fun oversizeEvidenceFailsWithoutChangingDecisionOrLeavingPartialCase()=isolated {context,root ->
        val original=image()
        try {
            arm(root)
            val oversized=File(root,"oversized.jpg")
            RandomAccessFile(oversized,"rw").use {it.write(byteArrayOf(255.toByte(),216.toByte()));it.setLength(HandRejectionEvidence.MAX_CASE_BYTES)}
            val pair=SavedHandImage(oversized,64,96,HandSide.RIGHT)
            val check=failed(original)
            assertFalse(HandRejectionEvidence.recordEncoded(context,original,pair,frame(original),check,"encoded_hand"))
            assertEquals(HandCaptureStatus.QUALITY_UNCERTAIN,check.status)
            assertEquals("4",File(root,"arm").readText());assertTrue(oversized.exists())
            assertTrue(root.listFiles().orEmpty().none {it.isDirectory})
            assertFalse(original.isRecycled)
        } finally {original.recycle()}
    }
    @Test fun retentionPrunesOldestCaseBeforeCrossingTotalCap()=isolated {context,root ->
        val original=image()
        try {
            arm(root)
            repeat(4) {i ->
                val old=File(root,"case-old-$i").apply {check(mkdir())}
                RandomAccessFile(File(old,"original.png"),"rw").use {it.setLength(9*1024*1024L)}
                check(old.setLastModified(System.currentTimeMillis()-10000+i))
            }
            assertTrue(HandRejectionEvidence.recordOriginal(context,original,failed(original)))
            assertFalse(File(root,"case-old-0").exists())
            assertFalse(File(root,"case-old-1").exists())
            assertFalse(File(root,"case-old-2").exists()) // Staging's entire 16 MiB was reserved first.
            assertTrue(File(root,"case-old-3").isDirectory)
            assertTrue(cases(root).size<=HandRejectionEvidence.MAX_CASES)
            assertTrue(cases(root).sumOf {d ->d.listFiles().orEmpty().sumOf {it.length()}}<=HandRejectionEvidence.MAX_TOTAL_BYTES)
        } finally {original.recycle()}
    }
    @Test fun realEncodedRejectionRecordsSourceAndPendingJpegWithoutApprovingIt()=isolated {context,root ->
        val target=InstrumentationRegistry.getInstrumentation().targetContext
        val core=HandDetectionCore(target)
        try {
            core.worker.submit {
                check(core.initialize());arm(root)
                val original=checkNotNull(BitmapFactory.decodeFile(File(target.filesDir,"hand_capture_diagnostic/latest/still_original.png").path))
                var white: Bitmap?=null
                val analyzer=HandFrameAnalyzer(target,core,onResult={})
                try {
                    val originalCheck=analyzer.verifyForCapture(original)
                    assertEquals(HandCaptureStatus.PASSED_HAND_CHECKS,originalCheck.status)
                    val bounds=PalmImageCropper.handBounds(originalCheck.frame)
                    val blank=Bitmap.createBitmap(bounds.width(),bounds.height(),Bitmap.Config.ARGB_8888).apply {eraseColor(Color.WHITE)}
                    white=blank
                    val pending=SavedHandImage(jpeg(root,"pending-hand.jpg",blank),blank.width,blank.height,HandSide.RIGHT)
                    val bytes=pending.file.readBytes()
                    val status=HandSavedImageTester.verifyForStorage(context,core,pending,originalCheck.frame,
                        diagnosticRequestId=91,sourceBitmap=original)
                    assertNotEquals(HandCaptureStatus.PASSED_HAND_CHECKS,status)
                    pending.deleteFiles()
                    val directory=cases(root).single()
                    assertArrayEquals(bytes,File(directory,"capture.jpg").readBytes())
                    val metadata=JSONObject(File(directory,"result.json").readText())
                    assertEquals(status.name,metadata.getString("status"));assertEquals(91,metadata.getLong("requestId"))
                } finally {analyzer.close();original.recycle();white?.recycle()}
            }.get(90,TimeUnit.SECONDS)
        } finally {core.close();assertTrue(core.worker.awaitTermination(30,TimeUnit.SECONDS))}
    }
}
