package com.example.facehandscanner.camera

/** 2026-12-24 (user approved): wording of the saved photo list and its delete dialogs. */
internal object SavedPhotosText {
    const val TITLE = "รูปที่บันทึกไว้"
    const val CLOSE = "ปิด"
    const val DELETE = "ลบ"
    const val CANCEL = "ยกเลิก"
    const val DELETE_ALL = "ลบรูปทั้งหมด"
    const val DELETE_ALL_CONFIRM = "ลบทั้งหมด"
    const val LOADING = "กำลังเปิดรายการรูป…"
    const val DELETING = "กำลังลบ…"
    const val EMPTY = "ยังไม่มีรูปที่บันทึกไว้"
    const val LOAD_FAILED = "เปิดรายการรูปไม่สำเร็จ กรุณาลองใหม่"
    const val DELETE_FAILED = "ลบไม่สำเร็จ กรุณาลองใหม่"
    const val PREVIEW_FAILED = "เปิดรูปนี้ไม่ได้"
    const val FACE = "ใบหน้า"
    const val HAND = "มือ"
    const val NO_FACES = "ยังไม่มีรูปใบหน้า"
    const val NO_HANDS = "ยังไม่มีรูปมือ"
    const val DELETE_FACE_TITLE = "ลบรูปนี้ไหม"
    const val DELETE_FACE_TEXT = "รูปใบหน้านี้จะถูกลบถาวร กู้คืนไม่ได้"
    const val DELETE_HAND_TITLE = "ลบชุดนี้ไหม"
    const val DELETE_HAND_TEXT = "รูปมือและรูปฝ่ามือของชุดนี้จะถูกลบถาวร กู้คืนไม่ได้"
    const val DELETE_ALL_TITLE = "ลบรูปทั้งหมดไหม"

    fun faceHeader(count: Int) = "ใบหน้า $count รูป"
    fun handHeader(count: Int) = "มือ $count ชุด"
    fun deleteItem(name: String, date: String) = "ลบ$name $date"
    fun deleteAllText(faces: Int, hands: Int) = "ใบหน้า $faces รูป และมือ $hands ชุด จะถูกลบถาวร กู้คืนไม่ได้"
}
