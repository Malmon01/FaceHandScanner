package com.example.facehandscanner.camera

/** Progress reports actual worker boundaries, never estimated completion percentages. */
internal enum class FacePhotoStage(val message: String) {
    READ("กำลังอ่านภาพที่ถ่าย"),
    FACE("กำลังตรวจตำแหน่งใบหน้า"),
    HAND("กำลังตรวจมือใกล้ใบหน้า"),
    DETAILS("กำลังตรวจดวงตา สิ่งปิดบัง และคุณภาพภาพ"),
    CROP("กำลังเตรียมภาพสำหรับบันทึก")
}
