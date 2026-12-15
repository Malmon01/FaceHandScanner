package com.example.facehandscanner.camera

data class FaceHandPoint(val x: Double, val y: Double)
enum class FaceHandScanStatus { AVAILABLE, UNAVAILABLE }
/** Points refer to the full UPRIGHT, unmirrored input; no hand image is retained. */
data class FaceHandScan(val sequence: Long, val imageAtMs: Long, val width: Int, val height: Int,
    val status: FaceHandScanStatus, val hands: List<List<FaceHandPoint>>, val reason: String)

internal object FaceHandRules {
    const val MESSAGE = "กรุณานำมือออกจากบริเวณใบหน้า"
    const val WAIT = "กำลังตรวจมือบริเวณใบหน้า กรุณาค้างนิ่ง"
    const val ERROR = "ตรวจมือบริเวณใบหน้าไม่สำเร็จ กรุณาลองใหม่"
    // New proximity policy, not a skin-overlap classifier: relative to each region, never pixels.
    const val MARGIN_RATIO = 0.10
    // Ear false positives are 0.22–0.25× face width; real near-face hands were 0.71–1.24×.
    const val MIN_HAND_TO_FACE_RATIO = 0.45
    data class Box(val left: Double,val top: Double,val right: Double,val bottom: Double) {
        fun valid() = listOf(left,top,right,bottom).all { it.isFinite() && it in -4.0..4.0 } && right>left && bottom>top
        fun contains(p: FaceHandPoint) = p.x in left..right && p.y in top..bottom
        fun expanded(): Box {
            val dx=(right-left)*MARGIN_RATIO;val dy=(bottom-top)*MARGIN_RATIO
            return Box((left-dx).coerceAtLeast(0.0),(top-dy).coerceAtLeast(0.0),
                (right+dx).coerceAtMost(1.0),(bottom+dy).coerceAtMost(1.0))
        }
        fun corners()=listOf(FaceHandPoint(left,top),FaceHandPoint(right,top),FaceHandPoint(right,bottom),FaceHandPoint(left,bottom))
    }
    enum class State { CLEAR, NEAR, UNAVAILABLE }
    data class Decision(val state: State,val reason: String) {
        val allowed get()=state==State.CLEAR
        val message get()=when(state) { State.NEAR->MESSAGE;State.UNAVAILABLE->WAIT;State.CLEAR->"" }
    }
    data class Permit(val sequence: Long,val imageAtMs: Long,val decision: Decision)
    private val chains=listOf(listOf(0,1,2,3,4),listOf(0,5,6,7,8),listOf(5,9,10,11,12),
        listOf(9,13,14,15,16),listOf(13,17,18,19,20),listOf(17,0))
    private val edges=chains.flatMap { it.zipWithNext() }
    private fun cross(a: FaceHandPoint,b: FaceHandPoint,c: FaceHandPoint)=
        (b.x-a.x)*(c.y-a.y)-(b.y-a.y)*(c.x-a.x)
    private fun intersects(a: FaceHandPoint,b: FaceHandPoint,c: FaceHandPoint,d: FaceHandPoint): Boolean {
        if(maxOf(a.x,b.x)<minOf(c.x,d.x)||maxOf(c.x,d.x)<minOf(a.x,b.x)||
            maxOf(a.y,b.y)<minOf(c.y,d.y)||maxOf(c.y,d.y)<minOf(a.y,b.y)) return false
        return cross(a,b,c)*cross(a,b,d)<=0 && cross(c,d,a)*cross(c,d,b)<=0
    }
    private fun inPolygon(p: FaceHandPoint,poly: List<FaceHandPoint>): Boolean {
        var inside=false;var previous=poly.last()
        for(current in poly) {
            if((current.y>p.y)!=(previous.y>p.y) &&
                p.x<(previous.x-current.x)*(p.y-current.y)/(previous.y-current.y)+current.x) inside=!inside
            previous=current
        }
        return inside
    }
    fun assess(scan: FaceHandScan?,face: Box?,guide: Box?,onNear: ((String)->Unit)? = null,
        onIgnored: ((String)->Unit)? = null): Decision {
        fun missing(reason: String)=Decision(State.UNAVAILABLE,reason)
        if(scan==null) return missing("hand_pending")
        if(scan.status!=FaceHandScanStatus.AVAILABLE) return missing(scan.reason)
        if(scan.width<=0||scan.height<=0||face?.valid()!=true||guide?.valid()!=true) return missing("invalid_coordinate_space")
        if(scan.hands.size>2||scan.hands.any { hand -> hand.size!=21 || hand.any {
            !it.x.isFinite()||!it.y.isFinite()||it.x !in -4.0..4.0||it.y !in -4.0..4.0 } }) return missing("invalid_hand_landmarks")
        val zone=face.expanded()
        if(!zone.valid()) return missing("empty_protected_region")
        for((handIndex,hand) in scan.hands.withIndex()) {
            val minX=hand.minOf { it.x };val maxX=hand.maxOf { it.x }
            val minY=hand.minOf { it.y };val maxY=hand.maxOf { it.y }
            val handW=(maxX-minX)*scan.width;val handH=(maxY-minY)*scan.height
            val faceW=(face.right-face.left)*scan.width
            if(maxOf(handW,handH)<MIN_HAND_TO_FACE_RATIO*faceW) {
                onIgnored?.invoke("handIndex=$handIndex handBox=${handW}x${handH}px faceW=${faceW}px ratio=${maxOf(handW,handH)/faceW} min=$MIN_HAND_TO_FACE_RATIO")
                continue
            }
            val corners=zone.corners()
            val palm=listOf(0,1,5,9,13,17).map(hand::get)
            if(hand.any(zone::contains) || edges.any { (a,b) ->
                corners.indices.any { i -> intersects(hand[a],hand[b],corners[i],corners[(i+1)%4]) }
            } || corners.any { inPolygon(it,palm) }) {
                onNear?.invoke("zone=face_margin handIndex=$handIndex face=$face expandedFace=$zone guide=$guide landmarkHits=${hand.indices.filter { zone.contains(hand[it]) }} handBounds=${Box(hand.minOf { it.x },hand.minOf { it.y },hand.maxOf { it.x },hand.maxOf { it.y })}")
                return Decision(State.NEAR,"hand_in_face_vicinity")
            }
            // Guide: only the on-screen oval itself (inscribed in its box, no margin); the dark
            // area outside the oval is not protected (device 2026-11-02: hand resting there).
            if(touchesOval(hand,palm,guide)) {
                onNear?.invoke("zone=guide_oval handIndex=$handIndex face=$face expandedFace=$zone guide=$guide handBounds=${Box(hand.minOf { it.x },hand.minOf { it.y },hand.maxOf { it.x },hand.maxOf { it.y })}")
                return Decision(State.NEAR,"hand_in_face_vicinity")
            }
        }
        return Decision(State.CLEAR,if(scan.hands.isEmpty()) "detector_returned_no_hands" else "detected_hands_outside_face_vicinity")
    }
    private fun touchesOval(hand: List<FaceHandPoint>,palm: List<FaceHandPoint>,box: Box): Boolean {
        val cx=(box.left+box.right)/2;val cy=(box.top+box.bottom)/2
        val rx=(box.right-box.left)/2;val ry=(box.bottom-box.top)/2
        fun unit(p: FaceHandPoint)=FaceHandPoint((p.x-cx)/rx,(p.y-cy)/ry)
        fun inside(p: FaceHandPoint)=p.x*p.x+p.y*p.y<=1.0
        // In unit-circle space: a segment touches the oval when its closest point to the centre is inside.
        fun segment(a: FaceHandPoint,b: FaceHandPoint): Boolean {
            val dx=b.x-a.x;val dy=b.y-a.y;val len=dx*dx+dy*dy
            val t=if(len==0.0) 0.0 else (-(a.x*dx+a.y*dy)/len).coerceIn(0.0,1.0)
            return inside(FaceHandPoint(a.x+t*dx,a.y+t*dy))
        }
        val u=hand.map(::unit)
        return edges.any { (a,b) -> segment(u[a],u[b]) } || u.any(::inside) || inPolygon(FaceHandPoint(cx,cy),palm)
    }
    fun live(permit: Permit?,sequence: Long,imageAtMs: Long,now: Long): Decision {
        if(permit==null) return Decision(State.UNAVAILABLE,"hand_pending")
        if(permit.sequence!=sequence||permit.imageAtMs!=imageAtMs) return Decision(State.UNAVAILABLE,"hand_frame_mismatch")
        if(!FaceCaptureRules.isFresh(imageAtMs,now)) return Decision(State.UNAVAILABLE,"hand_stale")
        return permit.decision
    }
}

/** Same pre-commit contract for detected proximity, inference errors and cancellation. */
internal object FaceHandJpegGate {
    fun <T> verifyThenSave(permit: FaceSavePermit,assess: ()->FaceHandRules.Decision,save: ()->T): T {
        permit.requireActive()
        val result=try { assess() }
        catch(cancelled: java.util.concurrent.CancellationException) { throw cancelled }
        catch(_: Exception) { FaceHandRules.Decision(FaceHandRules.State.UNAVAILABLE,"hand_assessment_error") }
        permit.requireActive()
        if(!result.allowed) throw FacePhotoRejected(if(result.state==FaceHandRules.State.NEAR) FaceHandRules.MESSAGE else FaceHandRules.ERROR)
        return save()
    }
}
