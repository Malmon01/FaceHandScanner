# กรอบเขียวค้างระหว่างเตรียมและถ่าย

ตามคำขอให้กรอบเขียวค้างเมื่อเริ่มนับและถ่ายเมื่อครบวินาทีที่ 2

- ย้ายการแปลง controller เป็นสถานะวาดไว้ที่ FaceGuideState แยก greenFrame ออกจาก frameEligible ซึ่งยังใช้บอกความพร้อมของ frame ปัจจุบัน
- เริ่มเขียวเมื่อ post-focus frame พร้อมและเข้าสู่ hold คงเขียวระหว่าง hold และ bounded quality_paused ที่ controller เดิมยังรักษา hold ไว้ (เช่น detection สะดุดชั่วครู่) โดยหยุดสะสมเวลาช่วงที่ภาพไม่พร้อมเหมือนเดิม
- คงเขียวใน CAPTURE จนได้รับ JPEG แม้ preview ถูกพักหรือ frame เดิมหมดอายุ ไม่ย้อนกรอบเป็นขาวกลางจังหวะ CameraX ถ่าย
- quality failure จริง, pause ที่หมดอายุ, reset หรือ final shutter authorization ไม่ผ่าน กลับขาวตาม controller ไม่ใช้สีกรอบอนุญาตถ่ายหรือบันทึก
- ระยะสะสมภาพพร้อมยัง 2000 ms และต้องผ่าน final shutter authorization เดิม ไม่มีการเปลี่ยนแสง/pose/sharpness/JPEG gates หรือโค้ดฝ่ามือ
- สีเขียวหมายถึงช่วงเตรียมถ่าย/กำลังถ่าย ผลภาพผ่านยังต้องรอ JPEG verification

ทดสอบ JVM 439 ข้อผ่าน 0 failures/errors รวมทดสอบ controller จริงครบ 2 s แล้วยิงครั้งเดียว, pause ไม่เพิ่มเวลา/ไม่ให้สิทธิ์ถ่าย, capture คงเขียวแม้ frameReady=false และ failure/reset กลับขาว

Debug APK/AndroidTest APK/Release Kotlin compile ผ่าน ติดตั้ง install -r สำเร็จบน TCW489VSV8IR6X6H ชุด UI ผ่าน OK (4 tests) ใน 8.017 s รวมตรวจ pixel กรอบเขียวใน CAPTURE เมื่อ frameEligible=false และกลับขาวหลัง ALIGN ไม่มีการรันโมเดลซ้ำเพราะแก้เฉพาะการแสดงผล สำรองเดิมที่ rollback/before-face-green-hold-20261106/
