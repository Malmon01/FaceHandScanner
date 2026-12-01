package com.example.facehandscanner.camera
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Explicitly armed next JPEG for a controlled hand test; not a usable accepted capture. */
internal object FaceHandCaptureEvidence {
    fun record(context: Context,captured: FaceCapturedJpeg,trace: FacePoseCaptureTrace?) {
        if(trace==null) return
        try {
            if(FaceEyeEvidenceStore.record(context.cacheDir,captured.bytes,true,"face_hand_evidence") { sha ->
                val v=captured.viewport
                JSONObject().put("schema",1).put("captureId",trace.captureId)
                    .put("purpose","one-shot Debug hand-boundary evidence; before quality checks; not an accepted photo")
                    .put("source","exact camera JPEG before crop and rotation").put("inputSha256",sha)
                    .put("cameraWidth",captured.width).put("cameraHeight",captured.height)
                    .put("rotationApplied",captured.rotation).put("mirrorApplied",false)
                    .put("viewport",JSONArray(listOf(v.left,v.top,v.right,v.bottom)))
                    .put("cameraTimestampNs",captured.cameraTimestampNs).put("receivedAtMs",captured.receivedAtMs)
                    .put("recordedWallTimeMs",System.currentTimeMillis()).put("qualityOutcome","see matching capture log")
                    .put("handMarginRatio",FaceHandRules.MARGIN_RATIO).toString(2)
            }) trace.event("hand_jpeg_evidence") {
                "status=captured path=cache/face_hand_evidence/latest oneShot=true usablePhoto=false decisionUsed=false"
            }
        } catch(_: Exception) { trace.event("hand_jpeg_evidence") { "status=failed decisionUsed=false" } }
        catch(_: OutOfMemoryError) { trace.event("hand_jpeg_evidence") { "status=failed_memory decisionUsed=false" } }
    }
}
