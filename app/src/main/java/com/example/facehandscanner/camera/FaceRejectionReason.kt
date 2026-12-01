package com.example.facehandscanner.camera

/** Stable diagnostic code and actionable text. Null is the only permission to proceed. */
internal data class FaceRejectionReason(val code: String,val message: String)
internal object FaceRejectionReasons {
    fun select(accessory: FaceAccessoryStatus, eye: FaceEyeStatus?, features: FaceFeatureStatus,
               headIssue: FaceHeadIssue? = null, evidence: FaceAccessoryEvidence? = null,
               exposure: FaceEyeStatus = FaceEyeStatus.READY,
               headCoverConfirmed: Boolean = false, hair: FaceHairIssue? = null): FaceRejectionReason? {
        fun reason(code:String,text:String)=FaceRejectionReason(code,text)
        // Same earlier JPEG exposure gate, explicit here for callers combining stage results.
        // Eye-open probabilities never supply this independently measured exposure status.
        if(exposure!=FaceEyeStatus.READY) return reason("EYE_"+exposure.name,exposure.message)
        if(accessory==FaceAccessoryStatus.UNAVAILABLE)
            return reason("MODEL_UNAVAILABLE","ตรวจภาพไม่สำเร็จ กรุณาเปิดหน้าสแกนใหม่")
        if(headIssue!=null && headIssue!=FaceHeadIssue.COVER_UNCERTAIN) return when(headIssue) {
            FaceHeadIssue.CROP_MARGIN -> reason("HEAD_MARGIN","พื้นที่รอบศีรษะไม่พอ กรุณาขยับออกเล็กน้อยแล้วถ่ายใหม่")
            FaceHeadIssue.COVER_UNCERTAIN -> error("handled after eye obstruction")
            FaceHeadIssue.DETECTION -> reason("HEAD_UNKNOWN","ยังระบุขอบเขตศีรษะไม่ได้ กรุณาหันหน้าตรง ให้เห็นศีรษะครบแล้วถ่ายใหม่")
        }
        // 2026-11-13: hats, hoods and hijabs pass when the face is visible. Eyes are judged first, then what a
        // cover may hide (nose/mouth, cheek/jaw outline). A detected cover alone never rejects.
        if(eye!=null && eye !in listOf(FaceEyeStatus.READY,FaceEyeStatus.UNKNOWN))
            return reason("EYE_"+eye.name,eye.message)
        if(hair!=null) return reason(hair.code,hair.message)
        val onlyHeadCover=accessory==FaceAccessoryStatus.HAT || (accessory==FaceAccessoryStatus.UNCERTAIN &&
            evidence!=null && evidence.mask<=FaceAccessoryRules.CLEAR_MAX && evidence.sunglasses<=FaceAccessoryRules.CLEAR_MAX &&
            FaceAccessoryRules.assess(evidence)!=FaceAccessoryStatus.UNAVAILABLE &&
            (evidence.hat>FaceAccessoryRules.CLEAR_MAX || headIssue==FaceHeadIssue.COVER_UNCERTAIN))
        if(accessory!=FaceAccessoryStatus.CLEAR && !onlyHeadCover) return when(accessory) {
            FaceAccessoryStatus.SUNGLASSES -> reason("LENS_UNCLEAR","กรุณาถอดแว่นเลนส์ทึบ เลนส์สี หรือแว่นดำ แล้วถ่ายใหม่ ให้เห็นตาทั้งสองข้างชัดเจน")
            FaceAccessoryStatus.MASK -> reason("MASK","กรุณาถอดหน้ากากแล้วถ่ายใหม่")
            else -> {
                val valid=evidence?.takeIf { FaceAccessoryRules.assess(it)!=FaceAccessoryStatus.UNAVAILABLE }
                when {
                    valid==null -> reason("ACCESSORY_UNCERTAIN","ยังตรวจสิ่งปิดบังได้ไม่แน่ชัด กรุณาหันหน้าตรงแล้วถ่ายใหม่")
                    valid.mask>FaceAccessoryRules.CLEAR_MAX -> reason("LOWER_FACE_UNCERTAIN","ยังเห็นบริเวณจมูกและปากไม่ชัด กรุณาเปิดให้เห็นครบแล้วถ่ายใหม่")
                    // 2026-11-24 rule B+C+D (user approved): seen on glasses with a reflection (glasses_n6, photo C), so say
                    // how to fix it and that glasses may be taken off, like FaceEyeStatus.GLARE.
                    valid.sunglasses>FaceAccessoryRules.CLEAR_MAX -> reason("LENS_UNCERTAIN","ยังเห็นดวงตาผ่านเลนส์ไม่ชัด กรุณาก้มหรือเงยหน้าเล็กน้อย หันหลังให้หน้าต่าง หรือถอดแว่นแล้วถ่ายใหม่")
                    else -> reason("ACCESSORY_DISAGREEMENT","ผลตรวจภาพยังไม่สอดคล้องกัน กรุณาหันหน้าตรงในแสงสม่ำเสมอแล้วถ่ายใหม่")
                }
            }
        }
        if(eye!=FaceEyeStatus.READY) return reason("EYE_UNKNOWN",FaceEyeStatus.UNKNOWN.message)
        if(features!=FaceFeatureStatus.READY)
            return reason("FEATURE_"+features.name,"ยังยืนยันการเปิดตาหรือส่วนสำคัญของใบหน้าไม่ได้ กรุณาเปิดตาทั้งสองข้างและหันหน้าตรงแล้วถ่ายใหม่")
        return null
    }
}
enum class FaceHeadIssue { CROP_MARGIN, DETECTION, COVER_UNCERTAIN }
