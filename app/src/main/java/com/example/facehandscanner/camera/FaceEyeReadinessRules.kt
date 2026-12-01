package com.example.facehandscanner.camera

/** Joint JPEG evidence, no score averaging/voting, no fabricated ML Kit scores.
 * A dedicated eye-open head must confirm BOTH eyes and the parser must directly see
 * eye labels in BOTH valid eye cores (glasses fallback alone is insufficient).
 * Existing JPEG exposure, geometry, accessories and every other feature gate remain required.
 */
internal object FaceEyeReadinessRules {
    const val PROFILE="joint_eye_detail_v2"
    fun confirms(enabled:Boolean,left:Float?,right:Float?,landmarks:Boolean,geometry:Boolean,
        exposure:FaceEyeStatus,accessory:FaceAccessoryStatus,parser:FaceEyeStatus?,directDetail:Boolean,
        attributeLeft:Float?,attributeRight:Float?,onDecision: ((String)->Unit)? = null):Boolean {
        fun valid(v:Float?)=v!=null && v.isFinite() && v in 0f..1f
        val reason=when {
            !enabled -> "trial_disabled"
            !landmarks || !geometry -> "missing_eye_landmarks_or_geometry"
            !valid(left) || !valid(right) -> "invalid_mlkit_scores"
            exposure!=FaceEyeStatus.READY -> "eye_exposure_not_ready"
            accessory!=FaceAccessoryStatus.CLEAR -> "accessory_not_clear"
            parser!=FaceEyeStatus.READY -> "parser_eye_visibility_not_ready"
            !directDetail -> "direct_parser_eye_detail_missing"
            !valid(attributeLeft) || !valid(attributeRight) -> "invalid_attribute_scores"
            attributeLeft!!<FaceCaptureRules.MIN_EYE_OPEN_PROBABILITY ||
                attributeRight!!<FaceCaptureRules.MIN_EYE_OPEN_PROBABILITY -> "attribute_openness_not_confirmed"
            else -> "joint_eye_detail_confirmed"
        }
        onDecision?.invoke(reason)
        return reason=="joint_eye_detail_confirmed"
    }
}
