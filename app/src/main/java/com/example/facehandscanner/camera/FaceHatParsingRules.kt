package com.example.facehandscanner.camera

/** Trial spatial corroboration, separate from the HHC scalar score.
 * Hair=17, hat=18, skin=1 in the CelebAMask-HQ 19-class parser.
 * Tiny hat areas/insufficient facial skin remain uncertain. Hair visibility is not required.
 * This parser has no separate religious-head-cover class; absence of hair is not hat evidence.
 */
internal object FaceHatParsingRules {
    /** Wording only: both existing positive thresholds must agree on this photo. */
    fun confirmsHeadCover(evidence: FaceAccessoryEvidence, parserHat: FaceAccessoryStatus): Boolean =
        FaceAccessoryRules.assess(evidence)!=FaceAccessoryStatus.UNAVAILABLE &&
            evidence.hat>=FaceAccessoryRules.PRESENT_MIN && parserHat==FaceAccessoryStatus.HAT

    fun assess(counts: IntArray, total: Int): FaceAccessoryStatus {
        if (counts.size != 19 || total <= 0 || counts.any { it < 0 } ||
            counts.sumOf { it.toLong() } != total.toLong()) return FaceAccessoryStatus.UNAVAILABLE
        val hat=counts[18].toDouble()/total
        val skin=counts[1].toDouble()/total
        return when {
            hat >= .02 -> FaceAccessoryStatus.HAT
            hat <= .005 && skin >= .05 -> FaceAccessoryStatus.CLEAR
            else -> FaceAccessoryStatus.UNCERTAIN
        }
    }

    /** The same small positive cover region remains uncertain even when parsing for eyes.
     * Only a measured backdrop band may be discounted; a clear scalar alone is insufficient. */
    fun incidental(counts: IntArray, total: Int, layout: HatLayout? = null): FaceAccessoryStatus {
        if(backdropBand(layout) && counts.size==19 && counts[18]>=0)
            return incidental(counts.copyOf().also { it[0]+=it[18];it[18]=0 },total)
        val hat=assess(counts,total)
        // A small positive head-cover region is uncertainty, not proof of bare head.
        // Only the explicit backdrop-band exception above can discount non-head cells.
        return hat
    }

    /** Diagnostics only: where the hat-labelled cells sit. Device 16:50-16:53 rejected dark fringe
     * hair as 3.3-5.3% hat; these numbers are logged to separate that from a real cap before any
     * threshold changes. Coordinates are 0..1 of the parser grid; [eyeRow] is the eye line row. */
    data class HatLayout(val pixels: Int, val left: Double, val top: Double, val right: Double, val bottom: Double,
                         val centroidY: Double, val hairAdjacent: Double, val skinAdjacent: Double,
                         val belowEyeLine: Double?, val upperQuarter: Double)

    /** Eye-only parse (hat scalar already clear): hat cells that start at the crop's top edge, stay
     * above the eye line, touch no facial skin and barely touch hair are the backdrop above the head,
     * not a cover (device 19:39:57: clear glasses, no hat, 6.4% such cells, hair contact 2.2%).
     * Every real hood/towel logged (17:17-17:27) touched skin or reached below the eye line. */
    fun backdropBand(l: HatLayout?): Boolean =
        l!=null && l.top==0.0 && l.belowEyeLine==0.0 && l.skinAdjacent==0.0 && l.hairAdjacent<.05

    fun hatLayout(labels: ByteArray, size: Int, eyeRow: Double?, radius: Int = 2): HatLayout? {
        if(size<=0 || labels.size!=size*size) return null
        var n=0; var minX=size; var minY=size; var maxX=-1; var maxY=-1; var sumY=0L
        var hair=0; var skin=0; var below=0; var upper=0
        for(y in 0 until size) for(x in 0 until size) {
            if((labels[y*size+x].toInt() and 255)!=18) continue
            n++; sumY+=y
            if(x<minX) minX=x; if(x>maxX) maxX=x; if(y<minY) minY=y; if(y>maxY) maxY=y
            if(eyeRow!=null && y>=eyeRow) below++
            if(y<size/4) upper++
            var nearHair=false; var nearSkin=false
            for(dy in -radius..radius) for(dx in -radius..radius) {
                val nx=x+dx; val ny=y+dy
                if(nx !in 0 until size || ny !in 0 until size) continue
                when(labels[ny*size+nx].toInt() and 255) { 17 -> nearHair=true; 1 -> nearSkin=true }
            }
            if(nearHair) hair++; if(nearSkin) skin++
        }
        if(n==0) return null
        val s=size.toDouble()
        return HatLayout(n,minX/s,minY/s,(maxX+1)/s,(maxY+1)/s,sumY.toDouble()/n/s,
            hair.toDouble()/n,skin.toDouble()/n,eyeRow?.let { below.toDouble()/n },upper.toDouble()/n)
    }

    /** Whether the cheek measurement may discount parser glasses pixels: visible eyes are always
     * required, then either the eyeglasses head or parser glasses over both eye cores with
     * independently open eyes. Sunglasses/mask rejection is decided elsewhere and unaffected. */
    fun glassesConfirmed(attribute: Float, parserBothEyes: Boolean, independentEyesOpen: Boolean, eyes: FaceEyeStatus?): Boolean =
        eyes==FaceEyeStatus.READY && (attribute>=FaceAccessoryRules.PRESENT_MIN || (parserBothEyes && independentEyesOpen))

    fun combine(evidence: FaceAccessoryEvidence, hat: FaceAccessoryStatus): FaceAccessoryStatus {
        if (FaceAccessoryRules.assess(evidence)==FaceAccessoryStatus.UNAVAILABLE ||
            hat !in listOf(FaceAccessoryStatus.CLEAR,FaceAccessoryStatus.HAT,
                FaceAccessoryStatus.UNCERTAIN,FaceAccessoryStatus.UNAVAILABLE)) return FaceAccessoryStatus.UNAVAILABLE
        return when {
            evidence.mask >= FaceAccessoryRules.PRESENT_MIN -> FaceAccessoryStatus.MASK
            evidence.sunglasses >= FaceAccessoryRules.PRESENT_MIN -> FaceAccessoryStatus.SUNGLASSES
            hat == FaceAccessoryStatus.UNAVAILABLE -> FaceAccessoryStatus.UNAVAILABLE
            hat == FaceAccessoryStatus.HAT -> FaceAccessoryStatus.HAT
            hat != FaceAccessoryStatus.CLEAR || evidence.mask > FaceAccessoryRules.CLEAR_MAX ||
                evidence.sunglasses > FaceAccessoryRules.CLEAR_MAX -> FaceAccessoryStatus.UNCERTAIN
            else -> FaceAccessoryStatus.CLEAR
        }
    }
}
