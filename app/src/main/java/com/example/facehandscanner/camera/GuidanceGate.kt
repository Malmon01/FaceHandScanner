package com.example.facehandscanner.camera

// ใช้บน main thread เวลา now ต้องมาจาก elapsedRealtime()
// หน่วงข้อความได้ แต่ห้ามใช้ข้อความที่แสดงเป็นเงื่อนไขสั่งถ่ายภาพ
class GuidanceGate {
    private var pending = ""
    private var pendingReady = false
    private var since = 0L
    private var displayed = ""
    private var displayedReady = false

    fun update(message: String, ready: Boolean, now: Long): String? {
        if (message != pending || ready != pendingReady) {
            pending = message
            pendingReady = ready
            since = now
        }
        // เมื่อผลไม่ผ่าน ให้ถอนข้อความผ่านทันที
        val withdrawReady = displayedReady && !ready
        val stable = now - since >= if (ready) 600L else 200L
        if ((withdrawReady || stable) &&
            (message != displayed || ready != displayedReady)) {
            displayed = message
            displayedReady = ready
            return message
        }
        return null
    }
}
