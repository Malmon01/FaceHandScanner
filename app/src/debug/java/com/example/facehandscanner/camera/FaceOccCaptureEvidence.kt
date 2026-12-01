package com.example.facehandscanner.camera
import android.content.Context
import android.graphics.*
import org.json.JSONObject
import org.json.JSONArray
import java.io.File
import java.security.MessageDigest
import com.example.facehandscanner.camera.FaceOccShadowGeometry.Point
import com.example.facehandscanner.camera.FaceOccShadowGeometry.Alignment
import com.example.facehandscanner.camera.FaceOccShadowGeometry.Window
import com.example.facehandscanner.camera.FaceOccShadowGeometry.Measurement

/** Debug, armed once; artifacts are evidence, NEVER usable capture files. No retained bitmap/tensor. */
internal class FaceOccCaptureEvidence private constructor(private val out: File,private val report: JSONObject) {
    companion object {
        private val names=listOf("capture.jpg","input.png","contours.png","mask.png","overlay.png","result.json","result.json.tmp")
        @Synchronized fun begin(context: Context,captured: FaceCapturedJpeg?,id: String?,modelSha: String,state: FaceOccRules.State): FaceOccCaptureEvidence? {
            if(captured==null || id==null) return null
            val base=File(context.filesDir,"faceocc_capture")
            val arm=File(base,"arm")
            if(!FaceOccEvidenceTrigger.consume(arm,state)) return null
            return try {
                val out=File(base,"latest");check(out.isDirectory || out.mkdirs())
                for(name in names) { val f=File(out,name);check(!f.exists() || f.delete()) }
                val version=context.packageManager.getPackageInfo(context.packageName,0)
                val report=JSONObject().put("captureId",id).put("testStatus","incomplete")
                    .put("source","exact camera JPEG before crop; input.png is the upright bitmap used for inference")
                    .put("modelSha256",modelSha).put("inputSha256",hash(captured.bytes))
                    .put("rotationApplied",captured.rotation).put("mirrorApplied",false).put("pixelCropApplied",false)
                    .put("cameraWidth",captured.width).put("cameraHeight",captured.height)
                    .put("cameraTimestampNs",captured.cameraTimestampNs).put("receivedAtMs",captured.receivedAtMs)
                    .put("appVersion",version.versionName).put("appVersionCode",version.versionCode).put("viewport",captured.viewport.toString()).put("codeRevision","not_embedded")
                    .put("boundaryPolicy","one_pixel_cell_depth_trial").put("jaw","NOT_EVALUATED")
                val writer=FaceOccCaptureEvidence(out,report)
                writer.flush()
                File(out,"capture.jpg").writeBytes(captured.bytes)
                writer
            } catch(_: Exception) { null } catch(_: OutOfMemoryError) { null }
        }
        private fun hash(bytes: ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
    }
    private fun flush() {
        val temp=File(out,"result.json.tmp");temp.writeText(report.toString(2))
        check(temp.renameTo(File(out,"result.json")))
    }
    fun incomplete(reason: String) {
        try { report.put("testStatus","incomplete").put("error",reason);flush() } catch(_: Exception) {} catch(_: OutOfMemoryError) {}
    }
    private fun points(p: List<Point>)=JSONArray(p.map { listOf(it.x,it.y) })
    private fun png(file: File,bitmap: Bitmap) { file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) } }
    fun record(image: Bitmap,five: List<Point>,outline: FaceOccCheekGeometry.Outline,a: Alignment,
        windows: List<Window>,input: FloatArray,logits: FloatArray,raw: List<Measurement>,
        boundaryMeasured: List<Measurement>,decision: FaceOccRules.Decision,permit: FaceSavePermit) {
        try {
            permit.requireActive()
            report.put("width",image.width).put("height",image.height)
                .put("contourSource","ML Kit Android on same upright JPEG; no manual contour")
                .put("alignment",JSONObject().put("scale",a.scale).put("dx",a.dx).put("dy",a.dy))
            val before=FaceOccRules.assess(FaceOccCheekGeometry.forGate(raw,FaceOccRules.MIN_SAMPLES).map { FaceOccRules.Region(it.name,it.samples,it.nonvisible) })
            report.put("beforeCorrection",JSONObject().put("assessment",before.state.name).put("reason",before.reason))
            png(File(out,"input.png"),image)
            report.put("five",points(five)).put("faceContour",points(outline.face))
                .put("eyeContours",JSONArray(outline.eyes.map { points(it) }))
                .put("noseContour",points(outline.noseBottom)).put("lipContour",points(outline.lowerLip))
            val marked=image.copy(Bitmap.Config.ARGB_8888,true)
            try {
                val canvas=Canvas(marked);val paint=Paint().apply { color=Color.CYAN;strokeWidth=2f;style=Paint.Style.STROKE }
                for(poly in listOf(outline.face)+outline.eyes+listOf(outline.noseBottom,outline.lowerLip)) {
                    val path=Path();poly.forEachIndexed { i,p -> if(i==0) path.moveTo(p.x.toFloat(),p.y.toFloat()) else path.lineTo(p.x.toFloat(),p.y.toFloat()) }
                    canvas.drawPath(path,paint)
                }
                png(File(out,"contours.png"),marked)
            } finally { marked.recycle() }
            report.put("overallAssessment",decision.state.name).put("overallReason",decision.reason)
                .put("firstTriggerRegion",decision.region ?: JSONObject.NULL)
                .put("regions",JSONArray(raw.map { m ->
                    val assessed=FaceOccCheekGeometry.regionAssessment(m)
                    JSONObject().put("region",m.name).put("samples",m.samples).put("nonvisible",m.nonvisible)
                        .put("ratio",m.ratio ?: JSONObject.NULL).put("regionAssessment",assessed.state.name).put("regionReason",assessed.reason)
                }))
            // Test artifact only, not an acceptance tolerance: retain each excluded pixel's
            // signed location and Euclidean distance to ACTUAL ML Kit contour in model pixels.
            // A shallow depth alone does not prove that the pixel is harmless boundary error.
            val contourModel=outline.face.map { p -> FaceOccShadowGeometry.Point(p.x*a.scale+a.dx,p.y*a.scale+a.dy) }
            fun depth(x: Double,y: Double): Double = contourModel.indices.minOf { i ->
                val p=contourModel[i];val q=contourModel[(i+1)%contourModel.size]
                val dx=q.x-p.x;val dy=q.y-p.y;val length2=dx*dx+dy*dy
                val u=if(length2==0.0) 0.0 else (((x-p.x)*dx+(y-p.y)*dy)/length2).coerceIn(0.0,1.0)
                kotlin.math.hypot(x-p.x-u*dx,y-p.y-u*dy)
            }
            val excluded=JSONArray()
            for(y in 0..255) for(x in 0..255) {
                if(x==0) permit.requireActive()
                if(logits[y*256+x]>0f) continue
                val px=(x-a.dx)/a.scale;val py=(y-a.dy)/a.scale
                if(px<0 || py<0 || px>=image.width || py>=image.height) continue
                val part=windows.firstOrNull { it.name.startsWith("cheek") && it.contains(px,py) } ?: continue
                excluded.put(JSONObject().put("region",part.name).put("modelX",x).put("modelY",y)
                    .put("sourceX",px).put("sourceY",py).put("contourDepthModelPixels",depth(x.toDouble(),y.toDouble()))
                    .put("pixelCellDepthModelPixels",FaceOccBoundaryEvidence.depthToPixelCell(contourModel,x.toDouble(),y.toDouble())))
            }
            check(excluded.length()==raw.filter { it.name.startsWith("cheek") }.sumOf { it.nonvisible })
            report.put("nonvisibleCheekPixels",excluded).put("depthUsedForDecision",true).put("decisionDepthMetric","pixelCellDepthModelPixels")
                .put("boundaryPolicy","one_pixel_cell_depth_trial")
                .put("effectiveRegions",JSONArray(boundaryMeasured.map { JSONObject().put("region",it.name).put("samples",it.samples).put("nonvisible",it.nonvisible) }))
            // Three panels on the EXACT model grid: input / cheek bands / mask over same bands.
            val pixels=IntArray(768*256)
            fun blend(c: Int,t: Int)=Color.rgb((Color.red(c)+Color.red(t))/2,(Color.green(c)+Color.green(t))/2,(Color.blue(c)+Color.blue(t))/2)
            for(y in 0..255) for(x in 0..255) {
                if(x==0) permit.requireActive()
                val i=y*256+x
                val c=Color.rgb((input[i]*255).toInt(),(input[65536+i]*255).toInt(),(input[131072+i]*255).toInt())
                val px=(x-a.dx)/a.scale;val py=(y-a.dy)/a.scale
                val w=if(px>=0 && py>=0 && px<image.width && py<image.height)
                    windows.firstOrNull { it.name.startsWith("cheek") && it.contains(px,py) } else null
                val tint=when(w?.name?.substringAfter('/')) { "edge" -> Color.YELLOW;"middle" -> Color.CYAN;"inner" -> Color.GREEN;else -> c }
                pixels[y*768+x]=c
                pixels[y*768+256+x]=if(w==null)c else blend(c,tint)
                pixels[y*768+512+x]=if(w!=null && logits[i]<=0) Color.RED else if(logits[i]<=0) blend(c,Color.BLUE) else if(w!=null)blend(c,tint) else c
            }
            val overlay=Bitmap.createBitmap(pixels,768,256,Bitmap.Config.ARGB_8888)
            try { png(File(out,"overlay.png"),overlay) } finally { overlay.recycle() }
            report.put("legend","left=input; center=edge yellow/middle cyan/inner green; right=nonvisible inside cheek RED, outside cheek blue; same model grid")
            report.put("testStatus","completed; gate outcome is evidence, not an assertion that normal must pass")

            val mask=Bitmap.createBitmap(IntArray(65536) { if(logits[it]<=0f) Color.WHITE else Color.BLACK },256,256,Bitmap.Config.ARGB_8888)
            try { png(File(out,"mask.png"),mask) } finally { mask.recycle() }
            permit.requireActive()
            report.put("maskMeaning","white=nonvisible (logit<=0); black=visible; aligned model grid")
            report.put("testStatus","completed");flush()
        } catch(e: Exception) { incomplete(e.javaClass.simpleName) }
        catch(_: OutOfMemoryError) { incomplete("OutOfMemoryError") }
    }
}
