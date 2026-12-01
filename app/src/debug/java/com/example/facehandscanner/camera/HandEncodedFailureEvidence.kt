package com.example.facehandscanner.camera

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/** Explicit one-shot capture of a rejected pending JPEG; no preview work or accepted gallery file. */
internal object HandEncodedFailureEvidence {
    private const val TTL_MS=30*60*1000L
    private const val MAX_BYTES=8*1024*1024L
    fun record(context: Context, jpeg: File, source: HandFrameResult, checked: HandCaptureVerification): Boolean {
        if(checked.status !in setOf(HandCaptureStatus.QUALITY_UNCERTAIN,HandCaptureStatus.IMAGE_UNCLEAR)) return false
        val root=File(context.cacheDir,"hand_encoded_failure")
        val arm=File(root,"arm")
        var imagePart: File?=null
        var jsonPart: File?=null
        return try {
            if(!arm.isFile || System.currentTimeMillis()-arm.lastModified() !in 0L..TTL_MS ||
                !jpeg.isFile || jpeg.length() !in 3L..MAX_BYTES) return false
            if(!arm.delete()) return false
            val bytes=jpeg.readBytes()
            if(bytes.size.toLong() !in 3L..MAX_BYTES || (bytes[0].toInt() and 255) != 255 || (bytes[1].toInt() and 255) != 216) return false
            val sha=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {"%02x".format(it.toInt() and 255)}
            fun frameJson(frame: HandFrameResult)=JSONObject().put("width",frame.imageWidth).put("height",frame.imageHeight)
                .put("side",JSONArray(frame.handSides.map {it.name})).put("pose",JSONArray(frame.handPoses.map {it.name}))
                .put("facing",JSONArray(frame.handFacings.map {it.name})).put("tilt",JSONArray(frame.palmTiltDegrees))
                .put("landmarks",JSONArray(frame.handPoints.map { hand -> hand.map {listOf(it.x.toDouble(),it.y.toDouble())} }))
            val bounds=runCatching {PalmImageCropper.handBounds(source)}.getOrNull()
            val metadata=JSONObject().put("schema",1).put("purpose","one-shot rejected encoded hand JPEG; not an accepted image")
                .put("jpegSha256",sha).put("bytes",bytes.size).put("pendingFilename",jpeg.name)
                .put("recordedWallTimeMs",System.currentTimeMillis()).put("status",checked.status.name)
                .put("checkStage",checked.checkStage).put("qualityDetail",checked.qualityDetail)
                .put("sourceFrame",frameJson(source)).put("encodedFrame",frameJson(checked.frame))
                .put("crop",bounds?.let {JSONArray(listOf(it.left,it.top,it.right,it.bottom))} ?: JSONObject.NULL)
                .put("originalSampleStep",minOf(source.imageWidth,source.imageHeight)/480.0)
                .put("encodedSampleStep",minOf(checked.frame.imageWidth,checked.frame.imageHeight)/480.0)
            val latest=File(root,"latest").apply {check(isDirectory||mkdirs())}
            val resultFile=File(latest,"result.json")
            check(!resultFile.exists() || resultFile.delete())
            val jp=File(latest,"capture.jpg.part").also {imagePart=it}
            val mp=File(latest,"result.json.part").also {jsonPart=it}
            jp.writeBytes(bytes);mp.writeText(metadata.toString(2))
            check(jp.renameTo(File(latest,"capture.jpg")))
            check(mp.renameTo(resultFile))
            Log.i("HandEncodedEvidence","captured=true sha256=$sha bytes=${bytes.size} status=${checked.status}")
            true
        } catch(error: Exception) {
            Log.w("HandEncodedEvidence","capture_failed=${error.javaClass.simpleName}")
            false
        } catch(_: OutOfMemoryError) {false}
        finally {imagePart?.delete();jsonPart?.delete()}
    }
}
