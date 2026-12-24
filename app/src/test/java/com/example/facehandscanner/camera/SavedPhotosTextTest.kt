package com.example.facehandscanner.camera

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedPhotosTextTest {
    @Test fun `date shows the Gregorian year`() {
        val zone = ZoneId.of("Asia/Bangkok")
        val text = savedPhotoDate(ZonedDateTime.of(2026, 12, 24, 11, 40, 0, 0, zone).toInstant().toEpochMilli(), zone)
        assertTrue(text, text.startsWith("24 ") && "2026" in text && text.endsWith("11:40"))
    }

    @Test fun `previews are never decoded above the target size`() {
        assertEquals(1, savedPhotoSampleSize(160, 160)); assertEquals(8, savedPhotoSampleSize(1280, 160))
        assertEquals(2, savedPhotoSampleSize(1280, 1024)); assertEquals(1, savedPhotoSampleSize(-1, 160))
    }
}
