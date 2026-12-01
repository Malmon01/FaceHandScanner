package com.example.facehandscanner.camera

/** Display reasons only. This object never grants capture permission. */
internal data class FacePlacementHint(val reason: String, val text: String)
internal object FacePlacementGuidance {
    const val WAITING = "กำลังรอภาพจากกล้อง"
    fun select(fresh: Boolean, placement: FacePlacementStatus?, inSource: Boolean, inPreview: Boolean,
               light: FaceLightingStatus, feature: FaceFeatureStatus, poseText: String,
               sharp: Boolean, focusing: Boolean, transientMissing: Boolean, preFocusFrame: Boolean): FacePlacementHint {
        fun hint(reason: String, text: String) = FacePlacementHint(reason,text)
        return when {
            !fresh -> hint("stale_frame","กำลังรอภาพใบหน้าใหม่ กรุณาค้างนิ่ง")
            placement==null -> hint("transform_pending","กำลังเตรียมพิกัดกล้อง กรุณารอสักครู่")
            placement==FacePlacementStatus.NO_FACE && transientMissing ->
                hint("transient_no_face","กำลังตรวจใบหน้าอีกครั้ง กรุณาค้างนิ่ง")
            placement==FacePlacementStatus.NO_FACE -> hint("no_face","ยังไม่พบใบหน้าในภาพล่าสุด กรุณาให้เห็นใบหน้าครบ")
            placement==FacePlacementStatus.MULTIPLE_FACES -> hint("multiple_faces",placement.message)
            !inSource || !inPreview -> hint("clipped","จัดใบหน้าให้เห็นครบในกรอบ")
            feature==FaceFeatureStatus.TURN_FORWARD -> hint("pose",poseText)
            light!=FaceLightingStatus.READY -> hint("light_$light",light.message)
            feature!=FaceFeatureStatus.READY -> hint("feature_$feature",feature.message)
            placement!=FacePlacementStatus.READY -> hint("placement_$placement",placement.message)
            preFocusFrame -> hint("pre_focus_frame","รอภาพใหม่หลังโฟกัส กรุณาค้างนิ่ง")
            focusing -> hint("focus_pending",FaceAttentionCue.FOCUS_INSTRUCTION)
            !sharp -> hint("sharpness","ภาพยังไม่ชัด เช็ดเลนส์และค้างนิ่ง")
            else -> hint("ready",FaceAttentionCue.INSTRUCTION)
        }
    }
}
