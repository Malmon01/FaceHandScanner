package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class FacePosePromptTest {
    private fun face(pitch:Float)=FaceFeatureEvidence(0f,pitch,0f,false,false,false,false,null,null)
    @Test fun persistentPitchExplainsPhonePlacementWithoutRelaxingPoseQuality() {
        val p=FacePosePrompt()
        assertEquals("ก้มหน้ามากเกินไป กรุณาเงยหน้าขึ้นเล็กน้อย",p.update(face(-26f),1000))
        assertEquals("ถือโทรศัพท์ระดับสายตา แล้วตั้งหน้าตรง",p.update(face(-26f),3500))
        assertEquals(FacePoseRules.Status.PITCH,FacePoseRules.assess(0f,-26f,0f))
        assertEquals(FacePoseRules.Status.READY.message,p.update(face(0f),3600))
        assertEquals("ก้มหน้ามากเกินไป กรุณาเงยหน้าขึ้นเล็กน้อย",p.update(face(-26f),3700))
    }
    @Test fun resetOrUnknownCannotReuseThePreviousCorrectionDuration() {
        val p=FacePosePrompt();p.update(face(26f),1000);p.reset()
        assertEquals("เงยหน้ามากเกินไป กรุณาก้มหน้าลงเล็กน้อย",p.update(face(26f),5000))
        p.update(null,6000)
        assertEquals("เงยหน้ามากเกินไป กรุณาก้มหน้าลงเล็กน้อย",p.update(face(26f),7000))
    }
}
