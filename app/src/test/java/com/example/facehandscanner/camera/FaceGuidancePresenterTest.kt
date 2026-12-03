package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class FaceGuidancePresenterTest {
    @Test fun compactPosePreservesCorrectiveDirection() {
        assertEquals("ก้มหน้าลงเล็กน้อย", FaceGuidancePresenter.compact(FacePoseRules.guidance(0f,26f,0f)))
        assertEquals("เงยหน้าขึ้นเล็กน้อย", FaceGuidancePresenter.compact(FacePoseRules.guidance(0f,-26f,0f)))
        assertEquals("ตั้งศีรษะตรง ไม่เอียง", FaceGuidancePresenter.compact(FacePoseRules.guidance(0f,0f,26f)))
        assertEquals("ถือกล้องระดับตา ตั้งหน้าตรง", FaceGuidancePresenter.compact("ถือโทรศัพท์ระดับสายตา แล้วตั้งหน้าตรง"))
    }
    @Test fun realFrameFailureWithdrawsCountdownImmediatelyThenCorrectionsSettle() {
        val p = FaceGuidancePresenter()
        p.updateFrame(FaceAttentionCue.INSTRUCTION, 1000, true)
        assertEquals("หันหน้าตรง", p.updateFrame("หันหน้าตรง", 1050, false))
        for (t in 1100L..2000L step 100L)
            assertNull(p.updateFrame(if (t % 200L == 0L) "ขยับขึ้น" else "ขยับลง", t, false))
        assertEquals("หันหน้าตรง", p.current)
        assertNull(p.updateFrame("เพิ่มแสง", 2100, false))
        assertEquals("เพิ่มแสง", p.updateFrame("เพิ่มแสง", 2400, false))
    }
    @Test fun intermittentRecoveryCannotFlashCountdownAndTickCannotReviveIt() {
        val p = FaceGuidancePresenter()
        val wait = "กำลังรอภาพใบหน้าใหม่ กรุณาค้างนิ่ง"
        p.updateFrame(FaceAttentionCue.INSTRUCTION, 1000, true)
        assertEquals(wait, p.updateFrame(wait, 1050, false))
        for (t in 1100L..3100L step 200L) {
            assertNull(p.updateFrame(FaceAttentionCue.INSTRUCTION, t, true))
            assertNull(p.updateFrame(wait, t + 100, false))
            assertNull(p.tick(t + 150))
        }
        assertNull(p.updateFrame(FaceAttentionCue.INSTRUCTION, 3400, true))
        assertEquals(FaceAttentionCue.INSTRUCTION, p.updateFrame(FaceAttentionCue.INSTRUCTION, 3700, true))
        assertNull(p.updateFrame(FaceAttentionCue.holdMessage(.5f), 3750, true)) // 2026-12-02: hold text is now the fixed "1" step, same as INSTRUCTION
        assertEquals(wait, p.updateFrame(wait, 3800, false))
        assertNull(p.tick(6000))
    }
    @Test fun alternatingFramesCannotFlashInstructions() {
        val p = FaceGuidancePresenter()
        assertEquals("แสงน้อย", p.update("แสงน้อย", 1000))
        for (t in 1100L..3000L step 100L)
            assertNull(p.update(if (t % 200L == 0L) "ถอย" else "เข้าใกล้", t))
    }
    @Test fun newInstructionMustBeStableAndPreviousReadable() {
        val p = FaceGuidancePresenter()
        p.update("จัดหน้า", 1000)
        assertNull(p.update("เพิ่มแสง", 1100))
        assertNull(p.update("เพิ่มแสง", 1400))
        assertEquals("เพิ่มแสง", p.update("เพิ่มแสง", 1900))
        assertNull(p.update("เพิ่มแสง", 2000))
    }
    @Test fun actualCaptureAndSavedEventsAppearImmediately() {
        val p = FaceGuidancePresenter()
        p.update("อยู่นิ่ง", 1000)
        assertEquals("กำลังถ่าย", p.update("กำลังถ่าย", 1100, true))
        assertEquals("ถ่ายแล้ว", p.update("ถ่ายแล้ว", 1150, true))
        assertEquals("บันทึกแล้ว", p.update("บันทึกแล้ว", 1200, true))
    }
    @Test fun transientReadyMessageCannotErasePersistentFailure() {
        val p = FaceGuidancePresenter()
        p.update("เพิ่มแสง", 1000)
        assertNull(p.update("อยู่นิ่ง", 2000))
        assertNull(p.update("เพิ่มแสง", 2100))
        assertNull(p.update("อยู่นิ่ง", 2200))
        assertNull(p.update("เพิ่มแสง", 2300))
    }
    @Test fun everyCycleWaitsCannotFlashOverTheReadyInstruction() {
        // Device log: ready / stale / ready / missed-face, about every 150-400 ms.
        val p = FaceGuidancePresenter()
        assertEquals(FaceAttentionCue.INSTRUCTION, p.update(FaceAttentionCue.INSTRUCTION, 1000, true))
        var t = 1000L
        repeat(10) {
            for (text in listOf("กำลังรอภาพใบหน้าใหม่ กรุณาค้างนิ่ง", FaceAttentionCue.INSTRUCTION,
                    "กำลังตรวจใบหน้าอีกครั้ง กรุณาค้างนิ่ง", FaceAttentionCue.INSTRUCTION)) {
                t += 200; assertNull(p.update(text, t, true)); assertNull(p.tick(t))
            }
        }
        assertEquals(FaceAttentionCue.INSTRUCTION, p.current)
    }
    @Test fun aPersistentWaitStillAppearsAndRealInstructionsStayImmediate() {
        val p = FaceGuidancePresenter()
        p.update("ขยับใบหน้าขึ้นอีกเล็กน้อย", 1000, true)
        assertNull(p.update(FaceHandRules.WAIT, 1100, true))
        assertNull(p.tick(2000))
        assertEquals(FaceHandRules.WAIT, p.tick(2600)) // requested continuously >= 1.2 s, previous shown >= 1.5 s
        assertEquals(FaceHandRules.MESSAGE, p.update(FaceHandRules.MESSAGE, 2700, true))
        assertEquals("กำลังถ่ายใบหน้า กรุณาค้างนิ่ง", p.update("กำลังถ่ายใบหน้า กรุณาค้างนิ่ง", 2750, true))
    }
    @Test fun shortTextPreservesLightingMeaning() {
        assertEquals("แสงน้อย หรือมีสิ่งปิดหน้า", FaceGuidancePresenter.compact(FaceLightingStatus.TOO_DARK.message))
        assertEquals("แสงย้อน หรือมีสิ่งปิดหน้า", FaceGuidancePresenter.compact(FaceLightingStatus.BACKLIT.message))
        assertTrue(FaceLightingStatus.TOO_DARK.message.contains("ผ้าหรือมือปิดหน้า"))
    }
}
