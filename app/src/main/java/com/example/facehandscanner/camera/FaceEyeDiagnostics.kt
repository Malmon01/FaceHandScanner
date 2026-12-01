package com.example.facehandscanner.camera

/** Metadata only, emitted by the capture's Debug-only trace. Never grants permission. */
internal object FaceEyeDiagnostics {
    internal fun state(value: Float?): String = when {
        value == null -> "MISSING"
        !value.isFinite() -> "NON_FINITE"
        value !in 0f..1f -> "OUT_OF_RANGE"
        value < FaceCaptureRules.MIN_EYE_OPEN_PROBABILITY -> "BELOW_OPEN_THRESHOLD"
        else -> "AT_OR_ABOVE_OPEN_THRESHOLD"
    }
    fun mlkit(trace: FacePoseCaptureTrace?, evidence: FaceFeatureEvidence?) {
        trace?.event("eye_mlkit") {
            "source=captured_JPEG left=${evidence?.leftEyeOpen} right=${evidence?.rightEyeOpen} " +
                "leftState=${state(evidence?.leftEyeOpen)} rightState=${state(evidence?.rightEyeOpen)} " +
                "landmarksAvailable=${evidence?.eyesAvailable} evidenceMissing=${evidence==null} " +
                "openMin=${FaceCaptureRules.MIN_EYE_OPEN_PROBABILITY} featureStatus=${FaceCaptureRules.featureStatus(evidence)} " +
                "lowScoreMeaning=open_not_confirmed closedEyeClaim=false fallback=none"
        }
    }
    fun decision(trace: FacePoseCaptureTrace?, features: FaceFeatureStatus, parser: FaceEyeStatus?,
                 rejection: FaceRejectionReason?, eyeCorroborated: Boolean = false, rawFeatures: FaceFeatureStatus = features,
                 contourCorroborated: Boolean = false) {
        trace?.event("eye_gate") {
            "mlkitFeatures=$rawFeatures resolvedFeatures=$features eyeCorroborated=$eyeCorroborated parserVisibility=${parser ?: "NOT_AVAILABLE"} " +
                "finalRule=${rejection?.code ?: "PHOTO_READY"} " +
                "featureEyesSource=${if(contourCorroborated) "ATTRIBUTES_AND_MLKIT_EYE_CONTOURS" else if(eyeCorroborated) "ATTRIBUTES_AND_DIRECT_PARSER_DETAIL" else "MLKIT"} featureFallback=${if(contourCorroborated) FaceEyeContourRules.PROFILE else if(eyeCorroborated) FaceEyeReadinessRules.PROFILE else "none"} " +
                "priority=head_then_eye_obstruction_then_accessory_then_parser_unknown_then_features " +
                "closedEyeClaim=false"
        }
    }
}
