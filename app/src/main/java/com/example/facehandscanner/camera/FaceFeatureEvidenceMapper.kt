package com.example.facehandscanner.camera

import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceLandmark

/** ML Kit can estimate landmarks on covered regions. This does not prove uncovered skin. */
internal object FaceFeatureEvidenceMapper {
    fun from(face: Face): FaceFeatureEvidence {
        fun has(type: Int): Boolean {
            val p = face.getLandmark(type)?.position ?: return false
            val b = face.boundingBox
            return p.x.isFinite() && p.y.isFinite() &&
                p.x >= b.left && p.x <= b.right && p.y >= b.top && p.y <= b.bottom
        }
        return FaceFeatureEvidence(
            yaw = face.headEulerAngleY, pitch = face.headEulerAngleX, roll = face.headEulerAngleZ,
            eyesAvailable = has(FaceLandmark.LEFT_EYE) && has(FaceLandmark.RIGHT_EYE),
            noseAvailable = has(FaceLandmark.NOSE_BASE),
            mouthAvailable = has(FaceLandmark.MOUTH_LEFT) && has(FaceLandmark.MOUTH_RIGHT) &&
                has(FaceLandmark.MOUTH_BOTTOM),
            cheeksAvailable = has(FaceLandmark.LEFT_CHEEK) && has(FaceLandmark.RIGHT_CHEEK),
            leftEyeOpen = face.leftEyeOpenProbability, rightEyeOpen = face.rightEyeOpenProbability
        )
    }
}
