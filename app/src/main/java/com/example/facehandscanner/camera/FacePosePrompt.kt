package com.example.facehandscanner.camera

/** One actionable pose instruction at a time. Display only, never changes the pose limits. */
internal class FacePosePrompt {
    private var previous: FacePoseRules.Status? = null
    private var since = 0L
    fun reset() { previous=null;since=0L }
    fun update(e: FaceFeatureEvidence?, now: Long): String {
        if (e==null) { reset();return FaceFeatureStatus.UNKNOWN.message }
        val status=FacePoseRules.assess(e.yaw,e.pitch,e.roll)
        if (status!=previous || now<since) { previous=status;since=now }
        // A user should not have to keep guessing how far to bend their neck.
        return if (status==FacePoseRules.Status.PITCH && now-since>=2500L)
            "ถือโทรศัพท์ระดับสายตา แล้วตั้งหน้าตรง"
        else FacePoseRules.guidance(e.yaw,e.pitch,e.roll)
    }
}
