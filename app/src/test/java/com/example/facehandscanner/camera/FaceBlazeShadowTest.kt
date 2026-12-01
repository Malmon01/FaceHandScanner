package com.example.facehandscanner.camera

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class FaceBlazeShadowTest {
    private fun bundle(vararg files: Pair<String, ByteArray>): ByteArray = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { zip -> files.forEach { (n, b) ->
            val crc = java.util.zip.CRC32().apply { update(b) }
            zip.putNextEntry(ZipEntry(n).apply { method = ZipEntry.STORED; size = b.size.toLong(); compressedSize = b.size.toLong(); this.crc = crc.value })
            zip.write(b); zip.closeEntry() } }
    }.toByteArray()

    @Test fun readsDetectorOutOfBundle() {
        val detector = ByteArray(300) { it.toByte() }
        val b = bundle("face_landmarks_detector.tflite" to ByteArray(10), FaceBlazeShadow.ENTRY to detector)
        assertArrayEquals(detector, FaceBlazeShadow.entry(b, FaceBlazeShadow.ENTRY))
    }

    @Test fun readsBundleWithPaddingInFront() {
        val detector = ByteArray(50) { (it * 3).toByte() }
        val b = byteArrayOf(0, 0) + bundle(FaceBlazeShadow.ENTRY to detector)
        assertArrayEquals(detector, FaceBlazeShadow.entry(b, FaceBlazeShadow.ENTRY))
    }

    @Test fun missingEntryIsNull() {
        assertNull(FaceBlazeShadow.entry(bundle("other.tflite" to ByteArray(3)), FaceBlazeShadow.ENTRY))
    }

    @Test fun realBundleHoldsDetector() {
        val f = listOf("src/main/assets/face_accessories/face_landmarker.task", "app/src/main/assets/face_accessories/face_landmarker.task")
            .map { java.io.File(it) }.first { it.exists() }
        val model = FaceBlazeShadow.entry(f.readBytes(), FaceBlazeShadow.ENTRY)
        org.junit.Assert.assertEquals(229746, model?.size)
        // A TFLite flatbuffer carries the "TFL3" identifier at bytes 4..7.
        org.junit.Assert.assertEquals("TFL3", String(model!!, 4, 4, Charsets.US_ASCII))
    }
}
