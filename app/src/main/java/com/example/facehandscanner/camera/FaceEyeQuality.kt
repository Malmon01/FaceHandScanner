package com.example.facehandscanner.camera

import kotlin.math.*

/** Photo-quality checks, not gaze estimation, identity matching or liveness. */
enum class FaceEyeStatus(val message: String) {
    READY("เห็นดวงตาทั้งสองข้าง"),
    HAIR("กรุณาปัดผมที่บังตาออก แล้วถ่ายใหม่"),
    // 2026-11-26 (user approved fix 3): sunglasses made this fire before the sunglasses check ran (Release clips
    // build/clips-20261126), so the message names sunglasses too. Pass/fail is unchanged.
    DARK("ดวงตามืดเกินไป หากใส่แว่นดำหรือแว่นเลนส์สี กรุณาถอดออก หรือหันหน้าเข้าหาแสง แล้วถ่ายใหม่"),
    // 2026-11-24 user chose glasses rule B+C+D: say how to fix it and that glasses may be taken off. Not "on the glasses"
    // because this status also fires without glasses (a light reflected in the eye).
    GLARE("มีแสงสะท้อนบังบริเวณตา กรุณาก้มหรือเงยหน้าเล็กน้อย หันหลังให้หน้าต่าง หรือถอดแว่นแล้วถ่ายใหม่"),
    UNCLEAR("ยังเห็นดวงตาไม่ชัด กรุณาเปิดตาและนำสิ่งที่บังตาออก แล้วถ่ายใหม่"),
    UNKNOWN("ตรวจบริเวณดวงตาไม่สำเร็จ กรุณาถ่ายใหม่")
}
internal data class FaceEyePoint(val x: Float, val y: Float)
internal class FaceEyeRegions private constructor(
    val first: FaceEyePoint, val second: FaceEyePoint, val distance: Float,
    val ux: Float, val uy: Float
) {
    fun contains(center: FaceEyePoint, x: Float, y: Float, core: Boolean): Boolean {
        val dx=x-center.x; val dy=y-center.y
        val a=(dx*ux+dy*uy)/(distance*if(core) .22f else .30f)
        val b=(-dx*uy+dy*ux)/(distance*if(core) .095f else .18f)
        return a*a+b*b<=1f
    }
    companion object {
        fun create(a: FaceEyePoint?, b: FaceEyePoint?, face: FacePixelRegion,
                   viewport: FacePixelRegion): FaceEyeRegions? {
            if(a==null || b==null || !listOf(a.x,a.y,b.x,b.y).all { it.isFinite() }) return null
            val d=hypot(b.x-a.x,b.y-a.y)
            if(d<20f || d>face.width()*.85f) return null
            val r=FaceEyeRegions(a,b,d,(b.x-a.x)/d,(b.y-a.y)/d)
            val ex=d*sqrt((r.ux*.30f).pow(2)+(r.uy*.18f).pow(2))
            val ey=d*sqrt((r.uy*.30f).pow(2)+(r.ux*.18f).pow(2))
            if(listOf(a,b).any { it.x<face.left || it.x>=face.right || it.y<face.top || it.y>=face.bottom ||
                it.x-ex<viewport.left || it.x+ex>=viewport.right ||
                it.y-ey<viewport.top || it.y+ey>=viewport.bottom }) return null
            return r
        }
    }
}
internal object FaceEyeQuality {
    const val EYE_DARK_RATIO = .30f
    // Trial local thresholds. Never infer hair from dark pixels: semantic labels do that.
    fun exposure(source: FacePixelSource, eyes: FaceEyeRegions, faceMean: Float, trace: FacePoseCaptureTrace? = null): FaceEyeStatus {
        if(!faceMean.isFinite() || faceMean !in 0f..255f) {
            trace?.event("eye_exposure") { "status=UNKNOWN reason=invalid_faceMean faceMean=$faceMean eyes=not_evaluated" }
            return FaceEyeStatus.UNKNOWN
        }
        for((index,center) in listOf(eyes.first,eyes.second).withIndex()) {
            var n=0; var sum=0L; var white=0
            var centerSamples=0; var centerBright=0
            var eyeSamples=0; var eyeBright=0
            // 2026-11-24 D3-6 (log only, user approved): texture of the bluish "coating" pixels in the core. A window
            // reflection has edges; a blue-light lens coating is smooth (A4 8.7 vs A3 10.2, build/ruleb-set-20261124).
            var coatingN=0; var coatingGrad=0.0
            // 2026-11-20 study (log only): contrast inside the eye core and the wider eye area, to detect a hazy lens
            // reflection that washes the eye out without any near-white glare pixel.
            val coreHist=IntArray(256); val outerHist=IntArray(256)
            fun pct(h: IntArray, q: Double): Int { val n=h.sum(); if(n==0) return -1
                val target=kotlin.math.ceil(n*q).toInt().coerceIn(1,n); var c=0; for(v in h.indices){ c+=h[v]; if(c>=target) return v }; return 255 }
            fun report(status: FaceEyeStatus, reason: String): FaceEyeStatus {
                trace?.event("eye_exposure") {
                    "landmark=${if(index==0) "MLKIT_LEFT" else "MLKIT_RIGHT"} center=$center status=$status reason=$reason " +
                        "samples=$n coreSamples=$eyeSamples centerSamples=$centerSamples " +
                        "mean=${if(n>0) sum.toFloat()/n else null} faceMean=$faceMean " +
                        "coreBrightRatio=${if(eyeSamples>0) eyeBright.toFloat()/eyeSamples else null} " +
                        "centerBrightRatio=${if(centerSamples>0) centerBright.toFloat()/centerSamples else null} " +
                        "whiteRatio=${if(n>0) white.toFloat()/n else null} " +
                        "coatingRatio=${if(eyeSamples>0) coatingN.toFloat()/eyeSamples else null} coatingGrad=${if(coatingN>0) coatingGrad/coatingN else null} coatingStudyDecisionUsed=false " +
                        "coreP10=${pct(coreHist,.10)} coreP90=${pct(coreHist,.90)} coreSpread=${pct(coreHist,.90)-pct(coreHist,.10)} " +
                        "outerP10=${pct(outerHist,.10)} outerP90=${pct(outerHist,.90)} outerSpread=${pct(outerHist,.90)-pct(outerHist,.10)} contrastStudy=true " +
                        "minSamples=16 minCoreSamples=16 minCenterSamples=12 coreBrightMin=0.12 centerBrightMin=0.25 " +
                        "darkFaceRatioMaxExclusive=$EYE_DARK_RATIO broadGlareMeanMinExclusive=190 whiteRatioMinExclusive=0.35 " +
                        "nextEye=${if(index==0 && status!=FaceEyeStatus.READY) "NOT_EVALUATED_EARLY_RETURN" else "see_following_or_complete"}"
                }
                return status
            }
            val radius=eyes.distance*.36f
            val step=max(1,(eyes.distance/40).toInt())
            for(y in floor(center.y-radius).toInt()..ceil(center.y+radius).toInt() step step)
                for(x in floor(center.x-radius).toInt()..ceil(center.x+radius).toInt() step step) {
                    if(!eyes.contains(center,x+.5f,y+.5f,false)) continue
                    if(x !in 0 until source.width || y !in 0 until source.height) return report(FaceEyeStatus.UNKNOWN,"sample_outside_image")
                    val p=source.rgb(x,y)
                    val v=(299*((p ushr 16) and 255)+587*((p ushr 8) and 255)+114*(p and 255))/1000
                    sum+=v; n++; if(v>=245) white++
                    outerHist[v.coerceIn(0,255)]++
                    if(eyes.contains(center,x+.5f,y+.5f,true)) {
                        eyeSamples++
                        coreHist[v.coerceIn(0,255)]++
                        val red=(p ushr 16) and 255; val green=(p ushr 8) and 255; val blue=p and 255
                        // Coating reflections can remain below white clipping after JPEG
                        // exposure. Require both brightness and a blue/magenta excess.
                        val coating=blue>=150 && blue-green>=12 && blue-red>=-25 && v>=110
                        if(v>=225 || coating) eyeBright++
                        if(v<225 && coating && x+1<source.width && y+1<source.height) {
                            fun luma(q: Int)=(299*((q ushr 16) and 255)+587*((q ushr 8) and 255)+114*(q and 255))/1000
                            coatingN++; coatingGrad+=abs(luma(source.rgb(x+1,y))-v)+abs(luma(source.rgb(x,y+1))-v)
                        }
                    }
                    // Inspect the central eye area separately; surrounding skin must
                    // not dilute a reflection over the iris. Follow eye-line rotation.
                    val dx=x+.5f-center.x; val dy=y+.5f-center.y
                    val u=(dx*eyes.ux+dy*eyes.uy)/(eyes.distance*.075f)
                    val w=(-dx*eyes.uy+dy*eyes.ux)/(eyes.distance*.075f)
                    if(u*u+w*w<=1f) {
                        centerSamples++
                        val r=(p ushr 16) and 255; val g=(p ushr 8) and 255; val b=p and 255
                        // White clipping or bright magenta/blue coating reflections.
                        // Color alone cannot reject a normally exposed eye.
                        val colored=maxOf(r,g,b)>=220 && maxOf(r,g,b)-minOf(r,g,b)>=65 && v>=120
                        if(v>=235 || colored) centerBright++
                    }
                }
            if(n<16 || centerSamples<12) return report(FaceEyeStatus.UNKNOWN,"insufficient_samples")
            if(eyeSamples<16) return report(FaceEyeStatus.UNKNOWN,"insufficient_core_samples")
            if(eyeBright.toFloat()/eyeSamples>=.12f) return report(FaceEyeStatus.GLARE,"core_brightness_or_coating")
            if(centerBright.toFloat()/centerSamples>=.25f) return report(FaceEyeStatus.GLARE,"central_glare")
            val mean=sum.toFloat()/n
            // 2026-11-19: relative only. The old absolute 45 rejected clearly visible eyes on darker skin
            // (eye 28-36, eye/face 0.36-0.45, build/face-light-20261119/replay4.json); passing photos are >= 0.41.
            if(mean<faceMean*EYE_DARK_RATIO) return report(FaceEyeStatus.DARK,"local_darkness")
            if(mean>190f && white.toFloat()/n>.35f) return report(FaceEyeStatus.GLARE,"broad_glare")
            report(FaceEyeStatus.READY,"passed")
        }
        return FaceEyeStatus.READY
    }
    fun visibility(labels: ByteArray, portrait: FacePixelRegion, eyes: FaceEyeRegions, independentEyesOpen: Boolean = false, trace: FacePoseCaptureTrace? = null,
                   onGlassesAtBothEyes: ((Boolean)->Unit)? = null, onDirectEyeDetail: ((Boolean)->Unit)? = null): FaceEyeStatus {
        val size=FaceHatParsingInput.SIZE
        if(labels.size!=size*size || portrait.width()<=0 || portrait.height()<=0 ||
            labels.any { (it.toInt() and 255)>18 }) {
            trace?.event("eye_parser") { "status=UNKNOWN reason=invalid_labels_or_portrait eyes=not_evaluated" }
            return FaceEyeStatus.UNKNOWN
        }
        var uncertain=false
        var directEyeDetail=true
        var glassesAtBothEyes=true
        for((index,center) in listOf(eyes.first,eyes.second).withIndex()) {
            var n=0; var hair=0; var eye=0; var glasses=0
            fun report(status: FaceEyeStatus, reason: String): FaceEyeStatus {
                trace?.event("eye_parser") {
                    "landmark=${if(index==0) "MLKIT_LEFT" else "MLKIT_RIGHT"} center=$center portrait=$portrait status=$status reason=$reason " +
                        "samples=$n hairPixels=$hair eyePixels=$eye glassesPixels=$glasses " +
                        "hairRatio=${if(n>0) hair.toFloat()/n else null} eyeRatio=${if(n>0) eye.toFloat()/n else null} " +
                        "glassesRatio=${if(n>0) glasses.toFloat()/n else null} independentEyesOpen=$independentEyesOpen " +
                        "minSamples=16 hairBlockMin=0.12 eyeMin=0.05 glassesFallbackMin=0.10 independentOpenMin=0.5 " +
                        "eyeLabels=4,5 glassesLabel=6 hairLabel=17 " +
                        "nextEye=${if(index==0 && status in listOf(FaceEyeStatus.HAIR,FaceEyeStatus.UNKNOWN)) "NOT_EVALUATED_EARLY_RETURN" else "see_following_or_complete"}"
                }
                return status
            }
            val radius=eyes.distance*.24f
            val left=floor((center.x-radius-portrait.left)/portrait.width()*size).toInt()
            val right=ceil((center.x+radius-portrait.left)/portrait.width()*size).toInt()
            val top=floor((center.y-radius-portrait.top)/portrait.height()*size).toInt()
            val bottom=ceil((center.y+radius-portrait.top)/portrait.height()*size).toInt()
            for(y in top..bottom) for(x in left..right) {
                val px=portrait.left+(x+.5f)*portrait.width()/size
                val py=portrait.top+(y+.5f)*portrait.height()/size
                if(!eyes.contains(center,px,py,true)) continue
                if(x !in 0 until size || y !in 0 until size) return report(FaceEyeStatus.UNKNOWN,"core_outside_parser_roi")
                val label=labels[y*size+x].toInt() and 255
                n++; if(label==17) hair++; if(label==4 || label==5) eye++; if(label==6) glasses++
            }
            if(n<16) return report(FaceEyeStatus.UNKNOWN,"insufficient_core_samples")
            if(hair.toFloat()/n>=.12f) return report(FaceEyeStatus.HAIR,"hair_core")
            // The parser labels clear lenses as eyeglasses too. Class 6 alone is
            // neither proof of visible eyes nor proof of an obstruction. Require
            // independent open-eye heads plus the JPEG/ML Kit/exposure guards.
            if(eye.toFloat()/n<.05f) directEyeDetail=false
            if(glasses.toFloat()/n<.10f) glassesAtBothEyes=false
            if(eye.toFloat()/n<.05f && !(independentEyesOpen && glasses.toFloat()/n>=.10f)) {
                uncertain=true
                report(FaceEyeStatus.UNCLEAR,"eye_labels_low_without_glasses_corroboration")
            } else report(FaceEyeStatus.READY,"eye_labels_or_independent_glasses_corroboration")
        }
        trace?.event("eye_parser_summary") { "status=${if(uncertain) FaceEyeStatus.UNCLEAR else FaceEyeStatus.READY} independentEyesOpen=$independentEyesOpen glassesAtBothEyes=$glassesAtBothEyes glassesMin=0.10" }
        // Only reached when both eyes were evaluated; early HAIR/UNKNOWN returns leave it false.
        onGlassesAtBothEyes?.invoke(glassesAtBothEyes)
        onDirectEyeDetail?.invoke(!uncertain && directEyeDetail)
        return if(uncertain) FaceEyeStatus.UNCLEAR else FaceEyeStatus.READY
    }
}
