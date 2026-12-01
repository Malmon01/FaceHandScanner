package com.example.facehandscanner.camera

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import android.util.Log
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import com.example.facehandscanner.core.HandDetectionCore
import com.example.facehandscanner.storage.SavedHandImage

/** Pixel operations actually performed by the app; unknown sensor mirroring stays unknown. */
data class HandDiagnosticInput(
    val sampleId: Long,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val lensFacing: Int,
    val rotationApplied: Int,
    val mirrorApplied: Boolean,
    val crop: String,
    val transform: String,
    val requestId: Long? = null,
    val sourceTimestampNs: Long? = null,
    val analysisWidth: Int = sourceWidth,
    val analysisHeight: Int = sourceHeight
)

class HandDiagnosticTap(
    val before: (Bitmap) -> Unit,
    val after: (Bitmap, HandLandmarkerResult) -> Unit
)

/** Constructed only for debuggable apps. Uses existing bitmaps synchronously, never owns one.
 * One disk staging slot for the latest guide sample, and one latest capture pair.
 * All filenames are fixed; other cores cannot append to a newer core's request.
 */
internal class HandCaptureDiagnostics(context: Context) {
    private val root = File(context.filesDir, "hand_capture_diagnostic")
    private val latest = File(root, "latest")
    private val session = UUID.randomUUID().toString()
    private var activeRequest: Long? = null

    private fun safe(operation: String, block: () -> Unit) {
        synchronized(diskLock) {
            val started = SystemClock.elapsedRealtimeNanos()
            try {
                block()
            } catch (error: Exception) {
                Log.w("HandCaptureDiag", "operation=$operation diagnosticError=${error.javaClass.simpleName}: ${error.message}")
            } finally {
                Log.d("HandCaptureDiag", "operation=$operation ioMs=${(SystemClock.elapsedRealtimeNanos() - started) / 1_000_000.0}")
            }
        }
    }

    private fun read(file: File): JSONObject = JSONObject(file.readText())
    private fun write(file: File, json: JSONObject) {
        check(file.parentFile!!.isDirectory || file.parentFile!!.mkdirs())
        file.writeText(json.toString(2))
    }
    private fun png(file: File, bitmap: Bitmap) {
        check(!bitmap.isRecycled)
        check(file.parentFile!!.isDirectory || file.parentFile!!.mkdirs())
        file.outputStream().buffered().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }
    private fun keyMatches(json: JSONObject, sampleId: Long): Boolean =
        json.optString("session") == session && json.optLong("sampleId", Long.MIN_VALUE) == sampleId

    private fun requestMatches(id: Long?): Boolean {
        if (id == null || id != activeRequest) return false
        val file = File(latest, "request.json")
        if (!file.isFile) return false
        val json = read(file)
        return json.optString("session") == session && json.optLong("requestId", Long.MIN_VALUE) == id
    }

    private fun inputJson(info: HandDiagnosticInput, bitmap: Bitmap, mode: String): JSONObject = JSONObject()
        .put("session", session).put("requestId", info.requestId ?: JSONObject.NULL)
        .put("sampleId", info.sampleId).put("sourceTimestampNs", info.sourceTimestampNs ?: JSONObject.NULL)
        .put("sourceWidth", info.sourceWidth).put("sourceHeight", info.sourceHeight)
        .put("detectWidth", bitmap.width).put("detectHeight", bitmap.height)
        .put("facingScoreWidth", info.analysisWidth).put("facingScoreHeight", info.analysisHeight)
        .put("lensFacing", info.lensFacing).put("rotationAppliedDegrees", info.rotationApplied)
        .put("mirrorApplied", info.mirrorApplied).put("sensorMirrorVerified", false)
        .put("mirrorNote", if (mode == "VIDEO") "PreviewView assumed mirrored for front lens; app unmirrors only when mirrorApplied=true"
            else "No app mirror operation; raw buffer mirroring must be verified from saved pixels")
        .put("crop", info.crop).put("transform", info.transform).put("runningMode", mode)
        .put("bitmapConfig", bitmap.config.toString()).put("encoding", "PNG: exact detector input pixels")
        .put("device", "${Build.MANUFACTURER}/${Build.MODEL}").put("sdk", Build.VERSION.SDK_INT)
        .put("resultAvailable", false)

    private fun number(value: Float): Any = if (value.isFinite()) value else JSONObject.NULL
    private fun resultJson(result: HandLandmarkerResult, width: Int, height: Int): JSONObject {
        val hands = JSONArray()
        result.landmarks().forEachIndexed { index, points ->
            val categories = JSONArray()
            result.handedness().getOrNull(index)?.forEach {
                categories.put(JSONObject().put("label", it.categoryName()).put("score", number(it.score())))
            }
            val landmarks = JSONArray()
            points.forEach { landmarks.put(JSONArray(listOf(number(it.x()), number(it.y()), number(it.z())))) }
            val world = JSONArray()
            result.worldLandmarks().getOrNull(index)?.forEach {
                world.put(JSONArray(listOf(number(it.x()), number(it.y()), number(it.z()))))
            }
            hands.put(JSONObject().put("categories", categories)
                .put("rawFacingScore", HandFacingRules.measureImage(points, width, height) ?: JSONObject.NULL)
                .put("estimatedTiltDegrees", result.worldLandmarks().getOrNull(index)?.let {
                    HandPalmAngleRules.fromNormalCosine(HandFacingRules.measure(it))
                } ?: JSONObject.NULL)
                .put("landmarks", landmarks).put("worldLandmarks", world))
        }
        return JSONObject().put("handCount", hands.length()).put("hands", hands)
    }

    fun previewTap(info: HandDiagnosticInput): HandDiagnosticTap = HandDiagnosticTap(
        before = { bitmap -> safe("preview_input") {
            // Invalidate the old record first; a failed write can never be paired as current.
            val json = inputJson(info, bitmap, "VIDEO").put("inputReady", false)
            write(File(root, "pending_preview.json"), json)
            png(File(root, "pending_preview.png"), bitmap)
            write(File(root, "pending_preview.json"), json.put("inputReady", true))
        } },
        after = { bitmap, result -> safe("preview_raw") {
            val file = File(root, "pending_preview.json")
            val json = read(file)
            if (keyMatches(json, info.sampleId) && json.optBoolean("inputReady")) {
                write(file, json.put("raw", resultJson(result, info.analysisWidth, info.analysisHeight)).put("resultAvailable", true))
            }
        } }
    )

    fun previewDecision(sampleId: Long, sides: List<HandSide>, poses: List<HandPose>, facings: List<HandFacing>) = safe("preview_decision") {
        val file = File(root, "pending_preview.json")
        val json = read(file)
        if (keyMatches(json, sampleId) && json.optBoolean("resultAvailable")) {
            addDecision(json, sides, poses, facings)
            write(file, json.put("decisionReady", true))
        }
    }

    fun beginRequest(requestId: Long, previewSampleId: Long, lensFacing: Int) = safe("begin_request") {
        check(latest.isDirectory || latest.mkdirs())
        // Only our fixed files are removed. No image history or recursive deletion.
        listOf("request.json", "preview_input.png", "preview.json", "still_original.png", "still_input.png", "still.json",
            "shutter_preview_input.png", "shutter_preview.json", "encoded_hand.jpg", "encoded_palm.jpg",
            "encoded_hand.json", "encoded_hand_input.png", "encoded_palm.json", "same_original_256.png", "same_original_960.png",
            "latest_original.jpg", "same_original.json", "same_encoded_hand_256.png", "same_encoded_hand_960.png", "same_encoded_hand.json").forEach {
            val file = File(latest, it)
            check(!file.exists() || file.delete())
        }
        activeRequest = requestId
        val manifest = JSONObject().put("session", session).put("requestId", requestId)
            .put("previewSampleId", previewSampleId).put("lensFacing", lensFacing)
            .put("previewPaired", false).put("shutterPreviewPaired", false).put("captureComplete", false)
        write(File(latest, "request.json"), manifest)
        val pending = File(root, "pending_preview.json")
        if (pending.isFile) {
            val preview = read(pending)
            if (keyMatches(preview, previewSampleId) && preview.optBoolean("inputReady") && preview.optBoolean("decisionReady")) {
                File(root, "pending_preview.png").copyTo(File(latest, "preview_input.png"), overwrite = true)
                preview.put("requestId", requestId)
                write(File(latest, "preview.json"), preview)
                manifest.put("previewPaired", true)
            }
        }
        write(File(latest, "request.json"), manifest)
        Log.i("HandCaptureDiag", "request=$session:$requestId phase=begin previewSample=$previewSampleId paired=${manifest.optBoolean("previewPaired")} directory=${latest.absolutePath}")
    }

    fun stillOriginal(info: HandDiagnosticInput, bitmap: Bitmap) = safe("still_original") {
        if (requestMatches(info.requestId)) png(File(latest, "still_original.png"), bitmap)
    }

    fun stillTap(info: HandDiagnosticInput): HandDiagnosticTap = HandDiagnosticTap(
        before = { bitmap -> safe("still_input") {
            if (requestMatches(info.requestId)) {
                val file = File(latest, "still.json")
                val json = inputJson(info, bitmap, "IMAGE").put("inputReady", false)
                write(file, json)
                png(File(latest, "still_input.png"), bitmap)
                write(file, json.put("inputReady", true))
            }
        } },
        after = { bitmap, result -> safe("still_raw") {
            if (requestMatches(info.requestId)) {
                val file = File(latest, "still.json")
                val json = read(file)
                if (keyMatches(json, info.sampleId) && json.optBoolean("inputReady")) {
                    write(file, json.put("raw", resultJson(result, info.analysisWidth, info.analysisHeight)).put("resultAvailable", true))
                }
            }
        } }
    )

    private fun addDecision(json: JSONObject, sides: List<HandSide>, poses: List<HandPose>, facings: List<HandFacing>) {
        val decisions = JSONArray()
        sides.indices.forEach { index ->
            val raw = json.optJSONObject("raw")?.optJSONArray("hands")?.optJSONObject(index)
            val score = raw?.optDouble("rawFacingScore", Double.NaN) ?: Double.NaN
            val adjusted = when (sides[index]) { HandSide.RIGHT -> -score; HandSide.LEFT -> score; else -> Double.NaN }
            decisions.put(JSONObject().put("side", sides[index].name)
                .put("pose", poses.getOrNull(index)?.name ?: "UNKNOWN")
                .put("facing", facings.getOrNull(index)?.name ?: "UNKNOWN")
                .put("palmFacingScore", if (adjusted.isFinite()) adjusted else JSONObject.NULL))
        }
        json.put("decision", decisions)
    }

    fun complete(requestId: Long, verification: HandCaptureVerification) = safe("complete_request") {
        if (requestMatches(requestId)) {
            val file = File(latest, "still.json")
            if (file.isFile) {
                val json = read(file)
                addDecision(json, verification.frame.handSides, verification.frame.handPoses, verification.frame.handFacings)
                write(file, json.put("status", verification.status.name)
                    .put("checkStage", verification.checkStage)
                    .put("qualityDetail", verification.qualityDetail ?: JSONObject.NULL)
                    .put("measuredTiltDegrees", verification.frame.palmTiltDegrees.singleOrNull() ?: JSONObject.NULL)
                    .put("maxTiltDegrees", HandPalmAngleRules.MAX_TILT_DEGREES))
            }
            val manifestFile = File(latest, "request.json")
            write(manifestFile, read(manifestFile).put("captureComplete", true).put("status", verification.status.name)
                .put("checkStage", verification.checkStage).put("qualityDetail", verification.qualityDetail ?: JSONObject.NULL)
                .put("note", "Debug collection/comparison adds overhead; not a speed benchmark"))
            for (source in listOf("preview", "still")) {
                val jsonFile = File(latest, "$source.json")
                if (jsonFile.isFile) {
                    val json = read(jsonFile)
                    val hands = json.optJSONObject("raw")?.optJSONArray("hands")
                    val summary = JSONArray()
                    if (hands != null) for (i in 0 until hands.length()) {
                        val hand = hands.getJSONObject(i)
                        summary.put(JSONObject().put("categories", hand.optJSONArray("categories"))
                            .put("rawFacingScore", hand.opt("rawFacingScore")))
                    }
                    Log.i("HandCaptureDiag", "request=$session:$requestId source=$source raw=$summary decision=${json.optJSONArray("decision")} status=${verification.status}")
                }
            }
        }
    }

    fun pairShutterPreview(requestId: Long, sampleId: Long) = safe("shutter_preview") {
        if (requestMatches(requestId)) {
            val file=File(root,"pending_preview.json")
            if (file.isFile) {
                val json=read(file)
                if (keyMatches(json,sampleId) && json.optBoolean("decisionReady")) {
                    File(root,"pending_preview.png").copyTo(File(latest,"shutter_preview_input.png"),overwrite=true)
                    write(File(latest,"shutter_preview.json"),json.put("requestId",requestId))
                    val manifest=File(latest,"request.json")
                    write(manifest,read(manifest).put("shutterPreviewPaired",true).put("shutterSampleId",sampleId))
                }
            }
        }
    }

    fun encodedFiles(requestId: Long, image: SavedHandImage) = safe("encoded_files") {
        if (requestMatches(requestId)) {
            image.file.copyTo(File(latest,"encoded_hand.jpg"),overwrite=true)
            image.palmImage?.file?.copyTo(File(latest,"encoded_palm.jpg"),overwrite=true)
        }
    }

    fun encodedResult(requestId: Long, source: String, verification: HandCaptureVerification) = safe("encoded_result") {
        if (requestMatches(requestId)) {
            val file=File(latest,"$source.json")
            val json=if(file.isFile) read(file) else JSONObject()
            write(file,json.put("requestId",requestId).put("status",verification.status.name)
                .put("checkStage",verification.checkStage).put("qualityDetail",verification.qualityDetail ?: JSONObject.NULL)
                .put("measuredTiltDegrees",verification.frame.palmTiltDegrees.singleOrNull() ?: JSONObject.NULL)
                .put("maxTiltDegrees",HandPalmAngleRules.MAX_TILT_DEGREES))
        }
    }

    fun encodedInputTap(): HandDiagnosticTap? {
        val requestId=activeRequest ?: return null
        return HandDiagnosticTap(before={ bitmap -> safe("encoded_input") {
            if (requestMatches(requestId)) {
                png(File(latest,"encoded_hand_input.png"),bitmap)
                write(File(latest,"encoded_hand.json"),JSONObject().put("requestId",requestId)
                    .put("detectWidth",bitmap.width).put("detectHeight",bitmap.height)
                    .put("runningMode","IMAGE").put("encoding","PNG exact detector input"))
            }
        } },after={ bitmap,result -> encodedRaw(requestId,result,bitmap.width,bitmap.height) })
    }

    fun encodedRaw(requestId: Long, result: HandLandmarkerResult, width: Int, height: Int) = safe("encoded_raw") {
        if (requestMatches(requestId)) {
            val file=File(latest,"encoded_hand.json")
            val json=if(file.isFile) read(file) else JSONObject()
            write(file,json.put("requestId",requestId).put("raw",resultJson(result,width,height)))
        }
    }

    fun storageOutcome(requestId: Long, committed: Boolean, reason: String?) = safe("storage_outcome") {
        if (requestMatches(requestId)) {
            val file=File(latest,"request.json")
            write(file,read(file).put("storageOutcome",if(committed) "committed" else "rejected")
                .put("storageReason",reason ?: JSONObject.NULL))
        }
    }

    /** Reuse the IMAGE detector. One source Bitmap, sequential resized copies, no queue/history.
     * Existing production result at referenceEdge is not run twice. VIDEO-vs-IMAGE is a
     * remaining separate factor; this comparison isolates resizing in IMAGE mode only.
     */
    fun compareSamePhoto(core: HandDetectionCore, bitmap: Bitmap, requestId: Long,
        source: String, referenceEdge: Int) = safe("same_photo_comparison") {
        if (!requestMatches(requestId)) return@safe
        val output=File(latest,"same_$source.json")
        if (output.exists()) return@safe
        val report=JSONObject().put("requestId",requestId).put("source",source)
            .put("sourceWidth",bitmap.width).put("sourceHeight",bitmap.height)
            .put("productionReferenceEdge",referenceEdge).put("observationalOnly",true)
            .put("note","Same source pixels, IMAGE mode. No mirror/rotation/crop change; no acceptance override.")
        val rows=JSONArray()
        val seen=mutableSetOf<String>()
        fun dimensions(edge:Int):String {
            val scale=minOf(1.0,edge.toDouble()/maxOf(bitmap.width,bitmap.height))
            return "${kotlin.math.round(bitmap.width*scale).toInt().coerceAtLeast(1)}x${kotlin.math.round(bitmap.height*scale).toInt().coerceAtLeast(1)}"
        }
        seen.add(dimensions(referenceEdge))
        // Alternate size order across requests; repeated effective dimensions are skipped.
        val edges=if(requestId%2L==0L) listOf(256,960) else listOf(960,256)
        for(edge in edges) {
            if (!seen.add(dimensions(edge))) continue
            val row=JSONObject().put("edge",edge).put("resultAvailable",false)
            val tap=HandDiagnosticTap(before={ input ->
                row.put("detectWidth",input.width).put("detectHeight",input.height)
                png(File(latest,"same_${source}_$edge.png"),input)
            },after={ input,result ->
                row.put("raw",resultJson(result,input.width,input.height)).put("resultAvailable",true)
            })
            val at=SystemClock.elapsedRealtimeNanos()
            core.withVerificationTestSize(edge,"diagnostic-$requestId-$source-$edge") {
                core.detectForVerification(bitmap,"diagnostic_same_photo",tap)
            }
            row.put("elapsedMs",(SystemClock.elapsedRealtimeNanos()-at)/1_000_000.0)
            rows.put(row)
        }
        write(output,report.put("comparisons",rows))
        Log.i("HandCaptureDiag","request=$session:$requestId samePhoto=$source report=${output.absolutePath}")
    }

    private companion object { val diskLock = Any() }
}
