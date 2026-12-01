package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class HandGuidancePresenterTest {
    @Test fun transientReasonDoesNotReplaceReadableInstruction() {
        val p = HandGuidancePresenter()
        assertEquals("จัดมือ", p.update("จัดมือ", 0))
        assertNull(p.update("รอผล", 100))
        assertNull(p.update("จัดมือ", 500))
        assertNull(p.poll(2500))
    }
    @Test fun sustainedReasonReplacesAfterReadingTime() {
        val p = HandGuidancePresenter()
        p.update("จัดมือ", 0)
        assertNull(p.update("กางนิ้ว", 1000))
        assertNull(p.update("กางนิ้ว", 1500))
        assertEquals("กางนิ้ว", p.poll(1800))
    }
    @Test fun actualCaptureStageCancelsQueuedPreviewText() {
        val p = HandGuidancePresenter()
        p.update("จัดมือ", 0)
        p.update("กางนิ้ว", 1200)
        assertEquals("ถ่ายแล้ว", p.update("ถ่ายแล้ว", 1300, immediate = true))
        assertNull(p.poll(2300))
    }
    @Test fun expiredOrLifecycleCancelledTextIsNotPublished() {
        val p = HandGuidancePresenter()
        p.update("จัดมือ", 0)
        p.update("กางนิ้ว", 1200)
        assertNull(p.poll(2200))
        p.update("หันฝ่ามือ", 2300)
        p.cancelPending()
        assertNull(p.poll(3000))
    }
    @Test fun fingerFailurePreemptsReadingDelayWithoutRepeatingTheMessage() {
        val p = HandGuidancePresenter()
        p.update("พร้อมถ่าย", 1000)
        p.update("กำลังเตรียมถ่าย", 1100)
        assertEquals("กางนิ้วทั้งห้า", p.update("กางนิ้วทั้งห้า", 1200, immediate = true))
        assertNull(p.update("กางนิ้วทั้งห้า", 1300, immediate = true))
        assertNull(p.poll(1500))
    }

}
