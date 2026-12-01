package com.example.facehandscanner.camera

import android.graphics.BitmapFactory
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/** Replays real, reviewed JPEG fixtures through the production pre-save pipeline, without a camera. */
class FaceJpegRegressionDeviceTest {
    @Test fun replayOpenAndClosedJpegs() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val target=instrumentation.targetContext
        val prepareHand = InstrumentationRegistry.getArguments().getString("faceAuditPrepareHand") == "true"
        val parserThreads = InstrumentationRegistry.getArguments().getString("faceAuditParserThreads")?.let {
            require(it in setOf("1", "2", "4"))
            it.toInt()
        } ?: com.example.facehandscanner.BuildConfig.FACE_PARSER_THREADS
        val requested=InstrumentationRegistry.getArguments().getString("faceAuditCase")
        require(requested==null || requested in listOf("normal57","eyes_closed_real","clear_glasses_3caef308"))
        val cases=if(requested==null) listOf("normal57","normal57","eyes_closed_real","eyes_closed_real","clear_glasses_3caef308")
            else listOf(requested,requested)
        val results=JSONArray()
        val report=JSONObject().put("schema",1).put("parserThreads",parserThreads)
            .put("prepareHand",prepareHand)
            .put("faceOccEnabled",FaceOccShadow.ENABLED).put("cases",results)
            .put("limitations","Existing normal/closed-eye/clear-glasses JPEG fixtures, same person; live camera and hats/tinted lenses still need separate validation.")
        val output=File(target.filesDir,"face_audit_tests").apply { check(isDirectory || mkdirs()) }
        val root=File(target.filesDir,"face_captures")
        val failures=mutableListOf<String>()
        FaceCaptureProcessor().use { processor ->
            FaceAccessoryClassifier(parserThreads = parserThreads, segmentContext = target) {
                com.example.facehandscanner.core.ModelAssets.map(target.assets,it)
            }.use { classifier ->
                processor.prepare()
                check(classifier.prepare())
                if (prepareHand) {
                    val start = SystemClock.elapsedRealtime()
                    processor.prepareHandCheck(target)
                    report.put("prepareHandMs", SystemClock.elapsedRealtime() - start)
                }
                for(name in cases) {
                    val bytes=instrumentation.context.assets.open("faceocc_overlay/$name.jpg").use { it.readBytes() }
                    val sha=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
                    if(name=="clear_glasses_3caef308") check(sha=="126a2b6f5715e9c4bb5d95fc97de7f1caf45b42679927a8b84f03abaac8ad956")
                    val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true }
                    BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
                    val lines=mutableListOf<String>()
                    val trace=FacePoseCaptureTrace.create(true,results.length().toLong()) { lines+=it }
                    fun captureNames()=root.list()?.filter { it!=".staging" }?.toSet() ?: emptySet()
                    val before=captureNames()
                    val started=SystemClock.elapsedRealtime()
                    var saved: SavedFaceCapture?=null
                    var outcome="saved"
                    var message=""
                    val stages=mutableListOf<FacePhotoStage>()
                    try {
                        saved=processor.verifyAndCommit(target,FaceCapturedJpeg(bytes,bounds.outWidth,bounds.outHeight,0,
                            if(name=="clear_glasses_3caef308") FacePixelRegion(150,0,1050,1600)
                            else FacePixelRegion(0,0,bounds.outWidth,bounds.outHeight),receivedAtMs=started),classifier,FaceSavePermit(),trace,
                            onProgress = { stages += it })
                    } catch(rejected: FacePhotoRejected) {
                        outcome="rejected";message=rejected.message ?: ""
                    } finally { saved?.delete() }
                    val after=captureNames()
                    val eyeGate=lines.lastOrNull { it.contains("stage=eye_gate ") }
                    val rejectedForEyes=outcome=="rejected" && eyeGate!=null &&
                        (eyeGate.contains("finalRule=EYE_") || eyeGate.contains("finalRule=FEATURE_EYES_UNAVAILABLE"))
                    // P'Off 2026-11-12: a fringe over a brow passes. This fixture's fringe covers one brow and its
                    // clear glasses must not block the eyes, so it must now be saved (HAIR_BROW removed 2026-11-13).
                    val expected=when(name) {
                        "eyes_closed_real" -> rejectedForEyes
                        "clear_glasses_3caef308" -> outcome=="saved" && eyeGate!=null && eyeGate.contains("resolvedFeatures=READY ")
                        else -> outcome=="saved"
                    }
                    val unchanged=before==after
                    if (prepareHand) {
                        assertTrue("Prepared hand detector must be reused", lines.any {
                            it.contains("stage=hand_jpeg ") && it.contains("loadMs=0.0 ") && it.contains("result=AVAILABLE")
                        })
                    }
                    val stageOrder=stages.firstOrNull()==FacePhotoStage.READ &&
                        stages.zipWithNext().all { (a,b) -> a.ordinal < b.ordinal } &&
                        if(outcome=="saved") stages.lastOrNull()==FacePhotoStage.CROP else FacePhotoStage.CROP !in stages
                    results.put(JSONObject().put("fixture",name).put("sha256",sha).put("outcome",outcome)
                        .put("message",message).put("durationMs",SystemClock.elapsedRealtime()-started)
                        .put("expectedMatched",expected).put("captureFilesUnchanged",unchanged)
                        .put("progressStages",JSONArray(stages.map { it.name })).put("progressOrderMatched",stageOrder).put("trace",JSONArray(lines)))
                    File(output,"latest.json").writeText(report.toString(2))
                    if(!expected || !unchanged || !stageOrder) failures+="$name:outcome=$outcome eyeGate=$eyeGate filesUnchanged=$unchanged progress=$stages"
                }
            }
        }
        assertTrue(failures.joinToString("\n"),failures.isEmpty())
    }
}
