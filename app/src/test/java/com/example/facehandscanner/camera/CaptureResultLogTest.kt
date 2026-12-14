package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Test

class CaptureResultLogTest {
    @Test
    fun noReasonPreservesOldLine() {
        assertEquals(
            "event=result outcome=saved sinceShutterMs=1530 countStep=2 processingScreen=false",
            CaptureResultLog.line("saved", 1530L, 2, false, null)
        )
    }

    @Test
    fun thaiReasonIsLoggedLiterally() {
        assertEquals(
            "event=result outcome=rejected sinceShutterMs=1530 countStep=2 processingScreen=false reason=\"ภาพถ่ายจริง: หันฝ่ามือเข้าหาแสง ไฟอยู่ด้านหลังมือทำให้ฝ่ามือมืด\"",
            CaptureResultLog.line("rejected", 1530L, 2, false, "ภาพถ่ายจริง: หันฝ่ามือเข้าหาแสง ไฟอยู่ด้านหลังมือทำให้ฝ่ามือมืด")
        )
    }

    @Test
    fun whitespaceIsCollapsedAndQuotesAreReplaced() {
        assertEquals(
            "event=result outcome=rejected sinceShutterMs=1 countStep=0 processingScreen=true reason=\"first second 'quoted'\"",
            CaptureResultLog.line("rejected", 1L, 0, true, "  first\n  second  \"quoted\"  ")
        )
    }

    @Test
    fun blankReasonIsOmitted() {
        assertEquals(
            "event=result outcome=rejected sinceShutterMs=1 countStep=0 processingScreen=true",
            CaptureResultLog.line("rejected", 1L, 0, true, "  \n  ")
        )
    }

    @Test
    fun reasonIsLimitedTo300Characters() {
        val line = CaptureResultLog.line("rejected", 1L, 0, true, "x".repeat(400))
        assertEquals(300, line.substringAfter(" reason=\"").substringBeforeLast("\"").length)
    }
}