package com.example.facehandscanner.camera

import android.graphics.PointF
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import kotlin.math.hypot

/** Geometry of the exact verified source crop. Never stores/inherits its quality verdict. */
internal class HandEncodedQualityReference private constructor(
    val frame: HandFrameResult,
    val sampleStep: Double
) {
    fun matchesDetected(detected: HandFrameResult): Boolean {
        if(detected.error || detected.handCount!=1 || detected.imageWidth!=frame.imageWidth ||
            detected.imageHeight!=frame.imageHeight || detected.handSides.singleOrNull()!=frame.handSides.single()) return false
        val actual=detected.handPoints.singleOrNull() ?: return false
        val expected=frame.handPoints.single()
        if(actual.size!=21) return false
        val palmWidth=hypot((expected[17].x-expected[5].x).toDouble(),(expected[17].y-expected[5].y).toDouble())
        // Loose correspondence guard for the SAME encoded crop, not a motion rule.
        return palmWidth>0.0 && actual.indices.all {i -> actual[i].x.isFinite() && actual[i].y.isFinite() &&
            hypot((actual[i].x-expected[i].x).toDouble(),(actual[i].y-expected[i].y).toDouble())<=palmWidth*.15}
    }

    fun writeBoundTo(jpeg: File,destination: File) {
        val points=frame.handPoints.single()
        val json=JSONObject().put("schema",1).put("profile","paired_crop_quality_v1")
            .put("width",frame.imageWidth).put("height",frame.imageHeight).put("sampleStep",sampleStep)
            .put("side",frame.handSides.single().name).put("jpegSha256",sha(jpeg))
            .put("landmarks",JSONArray(points.map {listOf(it.x.toDouble(),it.y.toDouble())}))
        destination.writeText(json.toString())
    }
    companion object {
        fun fromSource(source: HandFrameResult,width: Int,height: Int): HandEncodedQualityReference {
            require(!source.error && source.handCount==1 && source.imageWidth>0 && source.imageHeight>0)
            val side=source.handSides.single();require(side!=HandSide.UNKNOWN)
            val points=source.handPoints.single();require(points.size==21 && points.all {it.x.isFinite() && it.y.isFinite()})
            val bounds=PalmImageCropper.handBounds(source)
            require(width==bounds.width() && height==bounds.height()) {"JPEG dimensions do not match verified crop"}
            val translated=points.map {PointF(it.x-bounds.left,it.y-bounds.top)}
            require(translated.all {it.x>=0 && it.y>=0 && it.x<width && it.y<height})
            return HandEncodedQualityReference(source.copy(imageWidth=width,imageHeight=height,
                handPoints=listOf(translated),sensorToImageTransform=null),
                minOf(source.imageWidth,source.imageHeight)/480.0)
        }
        fun fileFor(jpeg: File)=File(jpeg.parentFile,jpeg.name+".quality.json")
        private fun sha(file: File): String {
            val digest=MessageDigest.getInstance("SHA-256")
            file.inputStream().buffered().use {input ->val buffer=ByteArray(16*1024)
                while(true) {val count=input.read(buffer);if(count<0)break;digest.update(buffer,0,count)}}
            return digest.digest().joinToString(""){"%02x".format(it.toInt() and 255)}
        }
        /** Older images without a reference retain standalone checks. Invalid references never authorize a pass. */
        fun readFor(jpeg: File): HandEncodedQualityReference? {
            val file=fileFor(jpeg)
            if(!file.exists())return null
            require(file.length() in 1..16384) {"Invalid quality reference size"}
            val json=JSONObject(file.readText())
            require(json.getInt("schema")==1 && json.getString("profile")=="paired_crop_quality_v1")
            require(json.getString("jpegSha256")==sha(jpeg)) {"Quality reference does not match JPEG"}
            val width=json.getInt("width");val height=json.getInt("height");val step=json.getDouble("sampleStep")
            require(width>0 && height>0 && step.isFinite() && step>0 && step<=32)
            val side=HandSide.valueOf(json.getString("side"));require(side!=HandSide.UNKNOWN)
            val values=json.getJSONArray("landmarks");require(values.length()==21)
            val points=(0 until 21).map {i ->val p=values.getJSONArray(i);PointF(p.getDouble(0).toFloat(),p.getDouble(1).toFloat())}
            require(points.all {it.x.isFinite() && it.y.isFinite() && it.x>=0 && it.y>=0 && it.x<width && it.y<height})
            return HandEncodedQualityReference(HandFrameResult(1,imageWidth=width,imageHeight=height,
                handSides=listOf(side),handPoints=listOf(points)),step)
        }
    }
}
