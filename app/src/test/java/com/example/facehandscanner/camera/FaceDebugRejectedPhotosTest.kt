package com.example.facehandscanner.camera

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FaceDebugRejectedPhotosTest {
    @Test fun jpegHeaderIsAccepted() {
        assertTrue(FaceDebugRejectedPhotos.isJpeg(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())))
    }

    @Test fun wipedBufferIsRejected() {
        // 2026-11-23: the kept files were all zeros because the processor wiped the bytes first.
        assertFalse(FaceDebugRejectedPhotos.isJpeg(ByteArray(620599)))
        assertFalse(FaceDebugRejectedPhotos.isJpeg(ByteArray(0)))
    }
}
