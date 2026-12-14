package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Test

class HandCaptureHelpLightTest {
    @Test fun lightMessageGetsLightHelpInsteadOfTiltOrFingerHelp() {
        val reason = "ภาพถ่ายจริง: หันฝ่ามือเข้าหาแสง ให้เห็นขอบนิ้วชัด แล้วค้างนิ่ง (วัดขอบนิ้วชัดได้ 1 จาก 4 นิ้ว ต้องได้อย่างน้อย 3)"
        assertEquals(
            "หันฝ่ามือเข้าหาไฟหรือหน้าต่าง อย่าให้หลังมือหันเข้าหาแสง ใช้พื้นหลังสีต่างจากมือ เช็ดเลนส์ และค้างนิ่ง",
            HandCaptureHelp.forReason(reason)
        )
    }
}