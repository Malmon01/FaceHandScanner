package com.example.facehandscanner.camera

import java.util.concurrent.CancellationException

/** Debug trial policy only. Ratios describe missing visible-face pixels, NOT an object class.
 * Round coverage bands, not cutoffs fitted to individual captures. Not generally validated.
 * Cheek: <=1% clear / >=5% occluded. Eye and mouth: <=2% / >=10%.
 * Nose: <=20% / >=25%: existing no-hand/near-hand fixtures have ~18% nasal exclusion.
 * The interval between each pair is UNAVAILABLE, not CLEAR. No jaw is measured.
 */
internal object FaceOccRules {
    const val PROFILE="regional_coverage_trial_v1"
    const val MIN_SAMPLES=64 // Reject undersampled patches, unlike the ~330-870 samples in the paired logs.
    const val OCCLUDED_MESSAGE="กรุณานำสิ่งที่บังใบหน้าออก แล้วถ่ายใหม่"
    const val UNAVAILABLE_MESSAGE="ตรวจสิ่งปิดบังใบหน้าไม่สำเร็จ กรุณาจัดหน้าให้เห็นครบแล้วถ่ายใหม่"
    enum class State { CLEAR, OCCLUDED, UNAVAILABLE }
    data class Region(val name: String,val samples: Int,val nonvisible: Int)
    data class Limits(val clearMax: Double,val occludedMin: Double)
    data class Decision(val state: State,val reason: String,val region: String? = null)
    val limits: Map<String,Limits> = linkedMapOf(
        "eye_image_left_core" to Limits(.02,.10),"eye_image_right_core" to Limits(.02,.10),
        "nose_bridge_base_patch" to Limits(.20,.25),"mouth_corner_patch" to Limits(.02,.10),
        "cheek_image_left_patch" to Limits(.01,.05),"cheek_image_right_patch" to Limits(.01,.05))
    fun unavailable(reason: String)=Decision(State.UNAVAILABLE,reason)
    fun regionState(r: Region): State {
        val limit=limits[r.name] ?: return State.UNAVAILABLE
        if(r.samples !in MIN_SAMPLES..65536 || r.nonvisible !in 0..r.samples) return State.UNAVAILABLE
        val ratio=r.nonvisible.toDouble()/r.samples
        return when { ratio>=limit.occludedMin -> State.OCCLUDED
            ratio<=limit.clearMax -> State.CLEAR
            else -> State.UNAVAILABLE }
    }
    fun assess(regions: List<Region>): Decision {
        if(regions.size!=limits.size || regions.map { it.name }.toSet()!=limits.keys)
            return unavailable("incomplete_or_duplicate_regions")
        if(regions.any { it.samples !in MIN_SAMPLES..65536 || it.nonvisible !in 0..it.samples })
            return unavailable("invalid_or_insufficient_samples")
        regions.firstOrNull { regionState(it)==State.OCCLUDED }?.let {
            return Decision(State.OCCLUDED,"local_nonvisibility_above_trial_limit",it.name)
        }
        regions.firstOrNull { regionState(it)==State.UNAVAILABLE }?.let {
            return Decision(State.UNAVAILABLE,"local_nonvisibility_in_uncertain_band",it.name)
        }
        return Decision(State.CLEAR,"all_six_measured_patches_within_clear_band")
    }
}

/** Production pre-save boundary. The actual crop/commit continuation is never called on failure. */
internal object FaceOccJpegGate {
    fun <T> verifyThenSave(permit: FaceSavePermit, assess: () -> FaceOccRules.Decision, save: () -> T): T {
        permit.requireActive()
        val decision=try { assess() }
            catch(cancelled: CancellationException) { throw cancelled }
            catch(_: Exception) { FaceOccRules.unavailable("assessment_error") }
        permit.requireActive()
        when(decision.state) {
            FaceOccRules.State.OCCLUDED -> throw FacePhotoRejected(FaceOccRules.OCCLUDED_MESSAGE)
            FaceOccRules.State.UNAVAILABLE -> throw FacePhotoRejected(FaceOccRules.UNAVAILABLE_MESSAGE)
            FaceOccRules.State.CLEAR -> return save() // Existing checks/commit cancellation remain authoritative.
        }
    }
}
