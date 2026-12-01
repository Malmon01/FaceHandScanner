package com.example.facehandscanner.camera

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Debug-only, one shot, explicitly armed through the app-private cache. Never authorizes saving. */
internal object FaceEyeCaptureEvidence {
    fun record(context: Context,captured: FaceCapturedJpeg,trace: FacePoseCaptureTrace?,
               accessories: FaceAccessoryCheck,rejection: FaceRejectionReason?,
               leftOpen: Float?,rightOpen: Float?,eyes: FaceEyeRegions?) {
        // Capture only the ambiguous case that needs an exact JPEG, not ordinary closed-eye tests.
        val eyeCase=rejection?.code=="FEATURE_EYES_UNAVAILABLE" &&
            accessories.status==FaceAccessoryStatus.CLEAR && accessories.eyes==FaceEyeStatus.READY
        // Head-cover rejections, so FP32 and FP16 parser models can be replayed on the same frame.
        val headCase=rejection?.code in setOf("HEAD_UNCERTAIN","HEAD_UNKNOWN","HEAD_COVER_CONFIRMED","HEAD_COVER_UNCERTAIN") +
            FaceHairIssue.entries.map { it.code }
        val eligible=eyeCase || headCase
        if(!eligible || trace==null) return
        try {
            val capturedEvidence=FaceEyeEvidenceStore.record(context.cacheDir,captured.bytes,eligible) { sha ->
                fun score(v: Float?): Any=if(v!=null && v.isFinite()) v else JSONObject.NULL
                val v=captured.viewport
                JSONObject().put("schema",1).put("captureId",trace.captureId)
                    .put("source","exact camera JPEG before crop and rotation")
                    .put("purpose","one-shot Debug evidence; not an accepted photo")
                    .put("inputSha256",sha).put("cameraWidth",captured.width).put("cameraHeight",captured.height)
                    .put("rotationApplied",captured.rotation).put("mirrorApplied",false)
                    .put("viewport",JSONArray(listOf(v.left,v.top,v.right,v.bottom)))
                    .put("cameraTimestampNs",captured.cameraTimestampNs).put("receivedAtMs",captured.receivedAtMs)
                    .put("recordedWallTimeMs",System.currentTimeMillis())
                    .put("decisionStage","photo.merge_rejection_rules").put("rejectionCode",rejection?.code)
                    .put("mlkitLeftOpen",score(leftOpen)).put("mlkitRightOpen",score(rightOpen))
                    .put("attributeLeftOpen",score(accessories.leftEyeOpenAttribute))
                    .put("attributeRightOpen",score(accessories.rightEyeOpenAttribute))
                    .put("parserEyes",accessories.eyes?.name).put("directEyeDetail",accessories.directEyeDetail)
                    .put("eyeglassesMaskAvailable",accessories.glassesMask!=null)
                    .put("eyePoints",eyes?.let { JSONArray(listOf(listOf(it.first.x,it.first.y),listOf(it.second.x,it.second.y))) } ?: JSONObject.NULL)
                    .put("accessoryStatus",accessories.status.name).put("headIssue",accessories.headIssue?.name ?: JSONObject.NULL)
                    .put("hhcHat",score(accessories.evidence?.hat)).put("headCoverConfirmed",accessories.headCoverConfirmed)
                    .put("eyeReadinessProfile",FaceEyeReadinessRules.PROFILE)
                    .put("parserThreadOverride",com.example.facehandscanner.BuildConfig.FACE_PARSER_THREADS)
                    .put("faceOccEnabled",FaceOccShadow.ENABLED).toString(2)
            }
            if(capturedEvidence) trace.event("eye_jpeg_evidence") {
                "status=captured path=cache/face_eye_evidence/latest oneShot=true usablePhoto=false decisionUsed=false"
            }
        } catch(_: Exception) {
            trace.event("eye_jpeg_evidence") { "status=failed decisionUsed=false" }
        } catch(_: OutOfMemoryError) {
            trace.event("eye_jpeg_evidence") { "status=failed_memory decisionUsed=false" }
        }
    }
}
