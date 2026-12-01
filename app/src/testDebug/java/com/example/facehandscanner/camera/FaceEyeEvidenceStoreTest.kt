package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest

class FaceEyeEvidenceStoreTest {
    @get:Rule val temp=TemporaryFolder()
    private val jpeg=byteArrayOf(255.toByte(),216.toByte(),1,2,3,255.toByte(),217.toByte())
    private fun arm(cache: File)=File(cache,"${FaceEyeEvidenceStore.DIRECTORY}/arm").apply { checkNotNull(parentFile).mkdirs();writeText("one-shot") }
    @Test fun unarmedAndUnrelatedPhotosNeverWriteEvidenceOrCreateFolders() {
        val cache=temp.newFolder()
        assertFalse(FaceEyeEvidenceStore.record(cache,jpeg,true) { error("not armed") })
        assertTrue(cache.listFiles()!!.isEmpty())
        val marker=arm(cache)
        assertFalse(FaceEyeEvidenceStore.record(cache,jpeg,false) { error("unrelated photo") })
        assertTrue(marker.isFile)
        assertFalse(File(marker.parentFile,"latest").exists())
    }
    @Test fun oneShotPreservesExactJpegAndMatchingHashWithoutTouchingUsablePhotos() {
        val cache=temp.newFolder();val marker=arm(cache)
        val accepted=File(cache,"face_captures/keep.png").apply { checkNotNull(parentFile).mkdirs();writeText("keep") }
        var sha=""
        assertTrue(FaceEyeEvidenceStore.record(cache,jpeg,true) { sha=it;"hash=$it" })
        assertFalse(marker.exists())
        val latest=File(marker.parentFile,"latest")
        assertArrayEquals(jpeg,File(latest,"capture.jpg").readBytes())
        val expected=MessageDigest.getInstance("SHA-256").digest(jpeg).joinToString("") { "%02x".format(it.toInt() and 255) }
        assertEquals(expected,sha);assertEquals("hash=$expected",File(latest,"result.json").readText())
        assertEquals("keep",accepted.readText())
        assertFalse(FaceEyeEvidenceStore.record(cache,jpeg,true) { error("must not record twice") })
        assertEquals(setOf("capture.jpg","result.json"),latest.list()!!.toSet())
    }
    @Test fun rearmingReplacesOnlyTheLatestPair() {
        val cache=temp.newFolder();arm(cache)
        assertTrue(FaceEyeEvidenceStore.record(cache,jpeg,true) { "first" })
        arm(cache)
        val second=jpeg.copyOf().apply { this[2]=42 }
        assertTrue(FaceEyeEvidenceStore.record(cache,second,true) { "second" })
        val latest=File(cache,"${FaceEyeEvidenceStore.DIRECTORY}/latest")
        assertEquals(2,latest.list()!!.size)
        assertArrayEquals(second,File(latest,"capture.jpg").readBytes())
        assertEquals("second",File(latest,"result.json").readText())
    }
    @Test fun handAndEyeRecordingAreIsolatedAndArbitraryPathsAreRejected() {
        val cache=temp.newFolder();val eyeMarker=arm(cache)
        val handMarker=File(cache,"face_hand_evidence/arm").apply { checkNotNull(parentFile).mkdirs();writeText("one-shot") }
        assertTrue(FaceEyeEvidenceStore.record(cache,jpeg,true,"face_hand_evidence") { "hand" })
        assertTrue(eyeMarker.exists());assertFalse(handMarker.exists())
        assertFalse(File(cache,"face_eye_evidence/latest").exists())
        assertEquals("hand",File(cache,"face_hand_evidence/latest/result.json").readText())
        assertThrows(IllegalArgumentException::class.java) {
            FaceEyeEvidenceStore.record(cache,jpeg,true,"../other") { error("must not execute") }
        }
    }
    @Test fun failureConsumesArmAndRemovesPartialPair() {
        val cache=temp.newFolder();val marker=arm(cache)
        assertThrows(IllegalStateException::class.java) { FaceEyeEvidenceStore.record(cache,jpeg,true) { error("IO simulation") } }
        assertFalse(marker.exists())
        assertTrue(File(marker.parentFile,"latest").listFiles()!!.isEmpty())
    }
    @Test fun staleFutureAndInvalidInputsCannotLeaveAnActiveExpiredRecorder() {
        val cache=temp.newFolder();val marker=arm(cache)
        marker.setLastModified(System.currentTimeMillis()-FaceEyeEvidenceStore.ARM_TTL_MS-10000)
        assertFalse(FaceEyeEvidenceStore.record(cache,jpeg,true) { error("expired") });assertFalse(marker.exists())
        arm(cache).setLastModified(System.currentTimeMillis()+60000)
        assertFalse(FaceEyeEvidenceStore.record(cache,jpeg,true) { error("future") });assertFalse(marker.exists())
        arm(cache)
        for(bytes in listOf(byteArrayOf(),byteArrayOf(1,2,3),ByteArray(FaceEyeEvidenceStore.MAX_JPEG_BYTES+1)))
            assertFalse(FaceEyeEvidenceStore.record(cache,bytes,true) { error("invalid JPEG") })
        assertFalse(File(marker.parentFile,"latest").exists())
    }
}
