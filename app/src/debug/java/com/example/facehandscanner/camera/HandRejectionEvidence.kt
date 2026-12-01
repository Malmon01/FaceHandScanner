package com.example.facehandscanner.camera

import android.content.Context
import android.graphics.Bitmap
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.example.facehandscanner.storage.SavedHandImage
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.io.DataOutputStream
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.util.UUID

/** Explicit, bounded debug session. Runs after rejection on the existing worker only. */
internal object HandRejectionEvidence {
    const val ROOT="hand_rejection_evidence"
    const val TTL_MS=24*60*60*1000L
    const val MAX_CASES=4
    const val MAX_CASE_BYTES=16*1024*1024L
    const val MAX_TOTAL_BYTES=32*1024*1024L
    private val ownedFiles=setOf("original.png","capture.jpg","palm.jpg","result.json")

    // Arm explicitly through run-as: cache/hand_rejection_evidence/arm contains 1..4.
    // Its original mtime is retained when quota changes; failures cannot extend TTL.
    private fun quota(root: File,now: Long): Int {
        val arm=File(root,"arm")
        if(!arm.isFile || now-arm.lastModified() !in 0..TTL_MS) return 0
        return arm.takeIf {it.length()<=16}?.readText()?.trim()?.toIntOrNull()?.takeIf {it in 1..MAX_CASES} ?: 0
    }
    private fun cases(root: File)=root.listFiles()?.filter {
        it.isDirectory && (it.name.startsWith("case-") || it.name.startsWith(".case-"))
    }.orEmpty()
    private fun size(directory: File)=directory.listFiles()?.sumOf {if(it.isFile)it.length()else 0L} ?: 0L
    private fun removeOwnedCase(directory: File) {
        directory.listFiles()?.filter {it.name in ownedFiles && it.isFile}?.forEach {it.delete()}
        directory.delete() // Never recursively delete arbitrary files/directories.
    }
    @Synchronized fun maintain(context: Context) {
        try {
            val probes=File(context.cacheDir,"palm_detail_evidence")
            probes.listFiles()?.filter {it.name.matches(Regex("probe-[0-3]\\.(pds|json)(\\.part)?")) &&
                System.currentTimeMillis()-it.lastModified()>TTL_MS}?.forEach {it.delete()}
            val root=File(context.cacheDir,ROOT)
            val now=System.currentTimeMillis()
            cases(root).filter {it.name.startsWith(".case-") || now-it.lastModified()>TTL_MS}.forEach(::removeOwnedCase)
            Log.i("HandRejectEvidence","sessionRemaining=${quota(root,now)} maxCases=$MAX_CASES maxBytes=$MAX_TOTAL_BYTES")
        } catch(error: Exception) {Log.w("HandRejectEvidence","maintenance_failed=${error.javaClass.simpleName}")}
    }
    fun recordOriginal(context: Context,original: Bitmap,checked: HandCaptureVerification): Boolean {
        recordPalmProbe(context,original,checked)
        return record(context,original,checked.frame,checked,null,"original")
    }

    /** Small exact measurement grid for this debug round; no full photo/PNG encoding. */
    @Synchronized private fun recordPalmProbe(context: Context,original: Bitmap,checked: HandCaptureVerification) {
        if(checked.status!=HandCaptureStatus.IMAGE_UNCLEAR || checked.qualityDetail?.contains("รายละเอียดฝ่ามือ")!=true ||
            original.isRecycled || Looper.myLooper()==Looper.getMainLooper())return
        val root=File(context.cacheDir,"palm_detail_evidence")
        var binaryPart: File?=null;var jsonPart: File?=null
        try {
            val remaining=quota(root,System.currentTimeMillis())
            if(remaining==0)return
            val started=SystemClock.elapsedRealtime()
            val points=checked.frame.handPoints.singleOrNull() ?: return
            var grid: DoubleArray?=null
            val measurement=PalmDetailQuality.measure(original,points){grid=it} ?: return
            val pixels=grid ?: return
            val slot=MAX_CASES-remaining
            val binary=File(root,"probe-$slot.pds")
            val json=File(root,"probe-$slot.json")
            val bp=File(root,"probe-$slot.pds.part").also {binaryPart=it}
            val jp=File(root,"probe-$slot.json.part").also {jsonPart=it}
            DataOutputStream(bp.outputStream().buffered()).use {out ->
                out.writeInt(0x50444c34);out.writeInt(96);pixels.forEach {out.writeDouble(it)}
            }
            val sha=MessageDigest.getInstance("SHA-256").digest(bp.readBytes()).joinToString(""){"%02x".format(it.toInt() and 255)}
            jp.writeText(JSONObject().put("schema",1).put("requestId",checked.requestId)
                .put("recordedWallTimeMs",System.currentTimeMillis()).put("status",checked.status.name)
                .put("purpose","exact 96x96 canonical palm luminance; not a full photograph")
                .put("sha256",sha).put("laplacianVariance",measurement.laplacianVariance)
                .put("contrast",measurement.contrast).put("detailContrast",measurement.detailContrast)
                .put("relativeDetail",measurement.relativeDetail).put("sourceFrame",frameJson(checked.frame)).toString())
            check(!json.exists() || json.delete())
            check(bp.renameTo(binary));check(jp.renameTo(json))
            val arm=File(root,"arm");val armedAt=arm.lastModified();val armPart=File(root,"arm.part")
            armPart.writeText((remaining-1).toString());check(armPart.setLastModified(armedAt));check(armPart.renameTo(arm))
            Log.i("PalmDetailEvidence","captured=true file=${binary.name} request=${checked.requestId} " +
                "bytes=${binary.length()} remaining=${remaining-1} ioMs=${SystemClock.elapsedRealtime()-started}")
        } catch(error: Exception) {Log.w("PalmDetailEvidence","capture_failed=${error.javaClass.simpleName}")}
        catch(_: OutOfMemoryError) {Log.w("PalmDetailEvidence","capture_failed=OutOfMemoryError")}
        finally {binaryPart?.delete();jsonPart?.delete()}
    }

    fun recordEncoded(context: Context,original: Bitmap?,pending: SavedHandImage,source: HandFrameResult,
                      checked: HandCaptureVerification,stage: String): Boolean {
        if(original==null) return false
        return record(context,original,source,checked,pending,stage)
    }
    private fun frameJson(frame: HandFrameResult)=JSONObject()
        .put("width",frame.imageWidth).put("height",frame.imageHeight).put("handCount",frame.handCount)
        .put("error",frame.error).put("side",JSONArray(frame.handSides.map {it.name}))
        .put("pose",JSONArray(frame.handPoses.map {it.name})).put("facing",JSONArray(frame.handFacings.map {it.name}))
        .put("tilt",JSONArray(frame.palmTiltDegrees.map {if(it!=null && it.isFinite()) it else JSONObject.NULL}))
        .put("landmarks",JSONArray(frame.handPoints.map {hand -> hand.map {point ->
            listOf(if(point.x.isFinite()) point.x.toDouble() else JSONObject.NULL,
                if(point.y.isFinite()) point.y.toDouble() else JSONObject.NULL)
        }}))
    private fun bounds(frame: HandFrameResult,palm: Boolean): Any =runCatching {
        val r=if(palm)PalmImageCropper.palmBounds(frame)else PalmImageCropper.handBounds(frame)
        JSONArray(listOf(r.left,r.top,r.right,r.bottom))
    }.getOrElse {JSONObject.NULL}

    @Synchronized private fun record(context: Context,original: Bitmap,source: HandFrameResult,
                                     checked: HandCaptureVerification,pending: SavedHandImage?,stage: String): Boolean {
        if(checked.status==HandCaptureStatus.PASSED_HAND_CHECKS || checked.status==HandCaptureStatus.ERROR ||
            Looper.myLooper()==Looper.getMainLooper() || original.isRecycled) return false
        val started=SystemClock.elapsedRealtime()
        val root=File(context.cacheDir,ROOT)
        var staging: File?=null
        try {
            maintain(context)
            val now=System.currentTimeMillis()
            val remaining=quota(root,now)
            if(remaining==0) return false
            require(stage in setOf("original","encoded_hand","encoded_palm"))
            require(original.width==source.imageWidth && original.height==source.imageHeight)
            check(root.isDirectory || root.mkdirs())
            // Reserve the whole per-case budget BEFORE writing, so a staging PNG
            // cannot temporarily push this recorder past the 32-MiB disk limit.
            val previous=cases(root).sortedBy {it.lastModified()}.toMutableList()
            while(previous.isNotEmpty() && (previous.size>=MAX_CASES || previous.sumOf(::size)+MAX_CASE_BYTES>MAX_TOTAL_BYTES)) {
                removeOwnedCase(previous.removeAt(0))
            }
            check(cases(root).size<MAX_CASES && cases(root).sumOf(::size)+MAX_CASE_BYTES<=MAX_TOTAL_BYTES)
            val id="case-$now-${UUID.randomUUID()}"
            val folder=File(root,".$id").also {check(it.mkdir());staging=it}
            var total=0L
            val files=JSONObject()
            fun write(name: String,width: Int,height: Int,writer: (OutputStream)->Unit) {
                val file=File(folder,name)
                val digest=MessageDigest.getInstance("SHA-256")
                file.outputStream().buffered(16*1024).use { output ->
                    val bounded=object: OutputStream() {
                        override fun write(value: Int) {
                            if(++total>MAX_CASE_BYTES)throw IOException("Evidence size limit")
                            output.write(value)
                        }
                        override fun write(bytes: ByteArray,offset: Int,length: Int) {
                            if(total+length>MAX_CASE_BYTES)throw IOException("Evidence size limit")
                            total+=length;output.write(bytes,offset,length)
                        }
                    }
                    DigestOutputStream(bounded,digest).use {writer(it)}
                }
                files.put(name,JSONObject().put("bytes",file.length()).put("width",width).put("height",height)
                    .put("sha256",digest.digest().joinToString(""){"%02x".format(it.toInt() and 255)}))
            }
            // Exact pre-crop pixels, not another lossy JPEG, with no Bitmap copy/decode.
            write("original.png",original.width,original.height) {check(original.compress(Bitmap.CompressFormat.PNG,100,it))}
            if(pending!=null) {
                fun copy(file: File,name: String,width: Int,height: Int) {
                    require(file.isFile && file.length() in 3..MAX_CASE_BYTES)
                    file.inputStream().use {input ->
                        require(input.read()==255 && input.read()==216) {"Not JPEG"}
                    }
                    write(name,width,height) {out ->file.inputStream().use {it.copyTo(out,16*1024)}}
                }
                copy(pending.file,"capture.jpg",pending.width,pending.height)
                pending.palmImage?.let {copy(it.file,"palm.jpg",it.width,it.height)}
            }
            val metadata=JSONObject().put("schema",1).put("id",id).put("recordedWallTimeMs",now)
                .put("purpose","Rejected debug evidence only; never an accepted/gallery capture")
                .put("requestId",checked.requestId).put("stage",stage).put("status",checked.status.name)
                .put("checkStage",checked.checkStage).put("qualityDetail",checked.qualityDetail ?: JSONObject.NULL)
                .put("originalStatus",if(stage=="original")checked.status.name else HandCaptureStatus.PASSED_HAND_CHECKS.name)
                .put("sourceFrame",frameJson(source)).put("checkedFrame",frameJson(checked.frame))
                .put("handCrop",bounds(source,false)).put("palmCrop",bounds(source,true)).put("files",files)
            val json=metadata.toString(2).toByteArray(Charsets.UTF_8)
            check(total+json.size<=MAX_CASE_BYTES)
            File(folder,"result.json").writeBytes(json);total+=json.size
            check(cases(root).filter {it!=folder}.sumOf(::size)+total<=MAX_TOTAL_BYTES)
            check(folder.renameTo(File(root,id)))
            staging=null
            val arm=File(root,"arm");val armedAt=arm.lastModified()
            val armPart=File(root,"arm.part")
            armPart.writeText((remaining-1).toString());check(armPart.setLastModified(armedAt));check(armPart.renameTo(arm))
            Log.i("HandRejectEvidence","captured=true id=$id request=${checked.requestId} stage=$stage " +
                "status=${checked.status} bytes=$total remaining=${remaining-1} ioMs=${SystemClock.elapsedRealtime()-started}")
            return true
        } catch(error: Exception) {
            Log.w("HandRejectEvidence","capture_failed=${error.javaClass.simpleName}: ${error.message}")
            return false
        } catch(_: OutOfMemoryError) {Log.w("HandRejectEvidence","capture_failed=OutOfMemoryError");return false}
        finally {staging?.let(::removeOwnedCase)}
    }
}
