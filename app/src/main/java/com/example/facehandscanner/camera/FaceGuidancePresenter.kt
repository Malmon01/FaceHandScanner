package com.example.facehandscanner.camera

/** Display pacing only. Capture permission must always use the current frame's checks. */
internal class FaceGuidancePresenter {
    private var displayed = ""
    private var shownAt = 0L
    private var pending = ""
    private var pendingAt = 0L
    val current: String get() = displayed

    /** Frame corrections settle; withdrawing a countdown never waits for the reading timer. */
    fun updateFrame(text: String, now: Long, eligible: Boolean): String? {
        if (!eligible && FaceAttentionCue.isHoldMessage(displayed)) {
            pending = text; pendingAt = now
            displayed = text; shownAt = now
            return text
        }
        // Keep the 2 -> 1 countdown timely, but require a recovered ready state to settle
        // before showing it again. Flickering pose/detection must not flash ready/failure.
        val countdown = eligible && FaceAttentionCue.isHoldMessage(displayed) && FaceAttentionCue.isHoldMessage(text)
        return update(text, now, force = countdown)
    }

    fun update(text: String, now: Long, force: Boolean = false): String? {
        val wait = isWait(text)
        // Internal waits (stale frame, AF, hand pass, one missed detection) recur every analysis
        // cycle on slow devices and used to flash 3-4 times per second. They are never forced and
        // appear only after being requested continuously; a real instruction is never forced away
        // by one, and the shown text stays readable.
        if ((force && !wait) || displayed.isEmpty()) {
            pending = text; pendingAt = now
            if (text == displayed) return null
            displayed = text; shownAt = now
            return text
        }
        if (text != pending) { pending = text; pendingAt = now }
        if (text == displayed) return null
        val stableFor = if (wait) WAIT_STABLE_MS else 250L
        val readFor = if (wait) WAIT_READ_MS else 900L
        if (now - pendingAt < stableFor || now - shownAt < readFor) return null
        displayed = text; shownAt = now
        return text
    }

    /** Re-check a deferred message when no new analysis arrives (called by the UI watchdog). */
    fun tick(now: Long): String? = if (pending.isEmpty() || pending == displayed) null else update(pending, now)

    companion object {
        const val WAIT_STABLE_MS = 1200L
        const val WAIT_READ_MS = 1500L
        private val waits = setOf(
            "รอผลใบหน้าใหม่ กรุณาค้างนิ่ง",
            "กำลังรอภาพใบหน้าใหม่ กรุณาค้างนิ่ง",
            "กำลังตรวจใบหน้าอีกครั้ง กรุณาค้างนิ่ง",
            "รอภาพใหม่หลังโฟกัส กรุณาค้างนิ่ง",
            "กำลังตรวจข้อมูลใบหน้า กรุณาค้างนิ่ง",
            FaceAttentionCue.FOCUS_INSTRUCTION,
            FaceHandRules.WAIT)
        fun isWait(text: String) = text in waits

        fun compact(text: String): String = when {
            text == "ถือโทรศัพท์ระดับสายตา แล้วตั้งหน้าตรง" -> "ถือกล้องระดับตา ตั้งหน้าตรง"
            text.startsWith("เงยหน้ามากเกินไป") -> "ก้มหน้าลงเล็กน้อย"
            text.startsWith("ก้มหน้ามากเกินไป") -> "เงยหน้าขึ้นเล็กน้อย"
            text == FacePoseRules.Status.ROLL.message -> "ตั้งศีรษะตรง ไม่เอียง"
            text.startsWith("แสงด้านหลังแรง") -> "แสงย้อน หรือมีสิ่งปิดหน้า"
            text.startsWith("ใบหน้ามืด") -> "แสงน้อย หรือมีสิ่งปิดหน้า"
            text.startsWith("ใบหน้าสว่าง") -> "แสงจ้า หลีกเลี่ยงแสงส่องตรงหน้า"
            text.startsWith("ภาพยังไม่ชัด") -> "ภาพยังไม่ชัด เช็ดเลนส์และอยู่นิ่ง"
            text.startsWith("กรุณาอยู่หน้ากล้องเพียง") -> "อยู่หน้ากล้องทีละคน"
            text.startsWith("ไม่พบใบหน้า") -> "ยังไม่พบใบหน้าในภาพล่าสุด"
            else -> text
        }
    }
}
