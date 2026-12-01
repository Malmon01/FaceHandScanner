# ปรับการใช้งานสแกนใบหน้า 6 พฤศจิกายน 2026

ปัญหาจากโค้ด: เส้นทางข้อความจากแต่ละ frame ใช้ urgent=true เมื่อ pose/feature ไม่ผ่าน จึงข้ามการหน่วงของ FaceGuidancePresenter และเปลี่ยนคำแนะนำตามทุกเฟรมได้ อีกด้านหนึ่ง internal wait ถูกหน่วงเสมอ ทำให้ข้อความค้างนิ่งเก่าอาจยังอยู่หลังภาพไม่พร้อม

## สิ่งที่เปลี่ยน

- แยก updateFrame จากข้อความเหตุการณ์ถ่าย/บันทึก: ข้อความแก้ท่าต้องต่อเนื่องอย่างน้อย 250 ms และข้อความก่อนหน้าอ่านได้ 900 ms
- เมื่อภาพไม่พร้อม ถอนข้อความนับถอยหลังทันที รวมกรณี watchdog ตรวจพบ frame เก่า จากนั้นจึงหน่วงการเปลี่ยนคำแนะนำอื่นเพื่อไม่ให้สลับถี่
- ย่อคำแนะนำระดับสายตา/ก้ม/เงย/เอียงให้เป็นการกระทำสั้น ๆ โดยคงทิศทางเดิม ภาพตรวจหน้าจอพบประโยคระดับสายตาเดิมเลื่อนอ่านไม่ครบใน landscape/fontScale 2 จึงย่อให้เห็นครบในกรณีนี้
- การกลับมาพร้อมต้องผ่านการหน่วงข้อความก่อนแสดง countdown อีกครั้ง แต่การเปลี่ยน 2 -> 1 ภายใน countdown เดิมแสดงทันที
- ไม่เปลี่ยนเงื่อนไขอนุญาตถ่าย เกณฑ์องศา เกณฑ์ภาพ หรือระยะค้างนิ่ง 2 s การตัดสินถ่ายยังใช้ผล frame ปัจจุบัน ไม่ใช้ข้อความที่มองเห็น
- หน้าหลังถ่ายแสดงขั้นตอนที่ worker เริ่มทำจริง: อ่านภาพ -> ตำแหน่งใบหน้า -> มือใกล้หน้า -> ดวงตา/สิ่งปิดบัง/คุณภาพ -> เตรียมภาพ ก่อนเปลี่ยนเป็นบันทึกเมื่อ onVerified
- callback ไป UI ผ่าน main executor พร้อม guard disposed/resumed/token/stage ป้องกันผลรอบเก่าแก้ข้อความรอบใหม่
- แสดงเวลาที่รอจาก monotonic clock ไม่แสดงเปอร์เซ็นต์หรือเวลาคงเหลือที่เดา เพิ่ม safe drawing padding และข้อความกรณีตรวจเกิน 20 s โดยไม่ตัดสินภาพตกเองจากเวลา
- ข้อความศีรษะไม่แน่ชัดบอกทางแก้: หากสวมหมวก/ผ้าคลุมให้ถอดออกและถ่ายใหม่ในแสงสม่ำเสมอ คงรหัส UNCERTAIN และไม่อ้างว่าจำแนกสิ่งคลุมได้แน่นอน

ไม่ได้ปรับความเร็ว inference ในรอบนี้ และไม่ได้เพิ่มตัวแยกแว่นเปลี่ยนสี เกณฑ์ฝ่ามือคงเดิม

## หลักฐานทดสอบ

- JVM 435 tests: 0 failures/errors รวมลำดับ frame แกว่ง การถอน countdown ทันที การกลับมาพร้อม watchdog tick ไม่คืนข้อความเก่า และทิศทางคำแนะนำก้ม/เงยหลังย่อข้อความ
- Debug APK, AndroidTest APK และ Release Kotlin compile ผ่าน
- สำรองไฟล์เดิมใน rollback/before-face-usability-20261106/
- FaceUsabilityLayoutTest ตรวจ production overlay ใน portrait 320x480 และ landscape 640x280/fontScale 2 รวมข้อความไม่ทับใบหน้า และสถานะตรวจ/บันทึกตาม state
- FaceJpegRegressionDeviceTest ตรวจเพิ่มลำดับ callback ของขั้นตอนจริง และยังตรวจผล JPEG กับรายการภาพผู้ใช้ก่อน/หลัง
- JPEG replay บน TCW489VSV8IR6X6H ผ่าน `OK (1 test)` ใน 47.808 s ภายในครบ 5 รอบ: หน้าเปล่า saved 2, หลับตา rejected 2, แว่นใส saved 1; ทุก case expectedMatched/captureFilesUnchanged/progressOrderMatched=true รายงาน build/face-usability-20261106/jpeg-regression.json
- ขั้นตอนภาพผ่านคือ READ, FACE, HAND, DETAILS, CROP; หลับตาหยุดที่ DETAILS ไม่อ้างว่าผ่านหรือเริ่มบันทึก
- UI instrumentation ช่วงแรกค้างเมื่อ ActivityScenario เปิด test activity จากเบื้องหลัง ยุติเฉพาะ process ทดสอบโดยไม่ลบข้อมูล แล้วแก้ test harness ให้เปิด empty test activity ผ่าน shell ก่อน กรณีทดสอบเข้าถึงได้แล้ว
- แก้ selector ให้ใช้ unmerged accessibility tree สำหรับข้อความย่อยในหน้ารอผลที่ตั้ง mergeDescendants=true แล้วชุดหน้าจอผ่าน `OK (3 tests)` ใน 7.284 s เก็บภาพ overlay และ processing จาก production composables ไว้ตรวจด้วยตา
- ไม่มีการแก้เกณฑ์ภาพหลัง JPEG replay รอบนี้ การแก้ท้ายรอบมีเฉพาะข้อความ compact และตัวทดสอบหน้าจอ ไม่จำเป็นต้องรันโมเดลซ้ำเพียงเพราะย่อข้อความ
- รุ่นข้อความสั้นสุดท้าย: Debug/AndroidTest APK และ Release Kotlin compile ผ่าน; ติดตั้ง install -r สำเร็จทั้งสอง APK และ UI test ซ้ำผ่าน `OK (3 tests)` ใน 6.773 s เปิด MainActivity กลับให้ใช้งานแล้ว เก็บภาพหน้าจอรุ่นสุดท้ายที่ build/face-usability-20261106/guide-320x480-font1.0.png, guide-640x280-font2.0.png และ processing-hand.png
