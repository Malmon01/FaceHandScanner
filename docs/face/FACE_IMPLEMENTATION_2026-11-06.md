# ใบหน้าตามเกณฑ์รอบใหม่

## สิ่งที่เปลี่ยน

- FaceAutoCaptureGate และ FaceCaptureFlow ที่แอปสร้างตามปกติค้างนิ่ง 2,000 ms หลังโฟกัส แทนเดิม 1,000 ms ใช้ช่วงเวลาของภาพ distinct/fresh ที่ผ่านเกณฑ์ ไม่ใช้ delay รอแล้วถ่าย
- คง tolerance ตำแหน่ง/ขนาดหน้าเดิม ไม่เพิ่ม fast pixel motion gate; ภาพเก่า tracking เปลี่ยน ขยับเกินเกณฑ์ และ pause ยาวยังถอนสิทธิ์ตามเดิม ช่วง invalid ที่พักสั้นไม่เพิ่มเวลานิ่ง
- แสดงนับถอยหลัง 2/1 วินาทีตาม progress จริง ข้อความพร้อมถ่ายทั้งสองค่าถูกถอนเมื่อเฟรมไม่ผ่าน เช่นเดียวกับ static instruction เดิม
- ย้าย FaceHandGuard และ FaceEyeContourTrial จาก Debug ไปโค้ดร่วม Main และยกเลิก Release no-op เพื่อให้ JPEG hand-vicinity check และ strict joint clear-glasses eye confirmation ทำงานทั้ง Debug/Release; live hand model ยังปิดเพื่อไม่ชะลอ preview
- Joint direct parser eye evidence ใช้ทุก build โดยยังต้องครบ ML Kit landmarks/scores ที่ valid, exposure, accessory CLEAR, parser เห็นตาทั้งสองข้างและ attributes เปิดตาทั้งคู่ ไม่ผ่อน threshold หรือแก้คะแนน ML Kit
- หมวก: parser hat 0.5–2% ยังคง UNCERTAIN แม้ scalar HHC ต่ำ แก้ช่องที่ eye-only parse เคยล้างพื้นที่สิ่งคลุมศีรษะขนาดเล็กเป็น CLEAR ยังคงข้อยกเว้นฉากหลังที่มี geometry ยืนยันเดิม ไม่ใช้การไม่มีผมเป็นเหตุสรุปว่ามีหมวก
- แก้ข้อความเมื่อโมเดลยืนยัน sunglasses ให้ถอดเลนส์ทึบ/เลนส์สี/แว่นดำ และเพิ่มคำแนะนำหน้าเริ่มสแกน: แว่นใสไม่มีสีใช้ได้เมื่อเห็นตาชัด, ถอดหมวก/สิ่งคลุมศีรษะ, เปิดตาทั้งสองข้าง, นำมือออกจากใบหน้า และค้าง 2 s
- FaceOcc ยังปิดตามเดิม ไม่เพิ่มหรืออ้างโมเดลใหม่ และไม่เปลี่ยนค่ามุมเดิม ±25° ต่อแกนซึ่งยังเป็นค่าทดลอง ไม่ใช่ค่าที่พี่เพิ่งอนุมัติใหม่

## ข้อจำกัดที่ยังคงอยู่

- ไม่มี classifier แยกเลนส์สีชา/ชนิด photochromic โดยเฉพาะ ใช้ sunglasses/eye visibility/exposure ที่มีอยู่ จึงไม่รับรองว่าปฏิเสธเลนส์สีอ่อนทุกชนิด และไม่สามารถระบุ photochromic ที่อยู่ในภาวะใสเหมือนแว่นใสทั่วไปจากภาพเดียวได้
- ไม่มี gaze detector แยกจาก head pose คำแนะนำมองกล้องเป็นขั้นตอนผู้ใช้ ไม่รายงานว่า Euler angles เป็นทิศสายตา
- Parser/HHC อาจไม่รู้จักสิ่งคลุมศีรษะทุกวัสดุ การคง UNCERTAIN ปิดช่องที่ทราบ ไม่ใช่การรับรองว่ารู้จักหมวกทุกชนิด
- หลับตา/สิ่งปิดบังและมือใกล้หน้าใช้ JPEG ก่อนบันทึก ไม่เพิ่มโมเดลหนักไป preview ซึ่งยังใช้ตำแหน่ง/pose/light/sharpness/hold

## การตรวจสอบ

- สำรองก่อนแก้ที่ rollback/before-face-requirements-20261106/ รวม variant files และ test fixtures เดิม
- ลำดับทดสอบเดิมที่แยก invariants ของ state machine ยังใช้ระยะ 1 s ที่ inject อย่างชัดเจนผ่าน constructor เพื่อรักษาชุด sequence เดิม เพิ่ม FaceCurrentRequirementsTest ตรวจ application defaults 2 s / post-focus / stale / duplicate / countdown / policy consistency โดยเฉพาะ แอปหลักใช้ default 2 s เท่านั้น ไม่มี setting ให้ลดเวลา
- JVM 432 tests ผ่าน 0 failures/errors; Debug APK, AndroidTest APK และ Release Kotlin compile ผ่าน
- ไม่มี task testReleaseUnitTest ใน configuration นี้ จึงไม่อ้างว่าได้รัน Release unit tests การคอมไพล์ครั้งแรกหลังย้าย source พบ incremental cache ไม่อัปเดต จึงคอมไพล์แบบไม่ใช้ incremental cache สำเร็จ
- ชุด replay บนมือถือจะใช้ JPEG เดิม normal57 สองครั้ง, eyes_closed_real สองครั้ง และ clear_glasses_3caef308 หนึ่งครั้ง ผ่าน pre-save pipeline จริง ไม่ถ่าย/เปลี่ยนรูปผู้ใช้เดิม และลบเฉพาะ capture ที่ test สร้างเอง
- HandCaptureMotionGate hash ยังตรงรุ่นก่อน fast motion ที่ผู้ใช้ให้ย้อนกลับ ไม่เปลี่ยนฝ่ามือ
- ติดตั้ง main/test APK รุ่นนี้ด้วย install -r สำเร็จบน TCW489VSV8IR6X6H แล้ว รัน FaceJpegRegressionDeviceTest ผ่าน `OK (1 test)` ใน 48.933 s โดยภายในทดสอบ JPEG 5 รอบครบ: normal57 saved 2 รอบ, eyes_closed_real rejected ด้วย EYE rule 2 รอบ, clear_glasses_3caef308 saved 1 รอบ
- ทุก case expectedMatched=true และ captureFilesUnchanged=true ไม่มีภาพทดสอบตกค้างใน gallery ผู้ใช้; รายงานเก็บที่ build/face-requirements-20261106/jpeg-regression.json
- เวลา verify/commit ใน fixture ตามลำดับ 11.543 / 8.208 / 8.418 / 7.765 / 9.795 s เป็นเวลาทดสอบภาพเดิม ไม่ใช่ latency ของการเปิดกล้องหรือการค้างนิ่งใหม่
- เปิด MainActivity ให้ผู้ใช้ลองกล้องจริงแล้ว ต้องยืนยัน hold 2 s และข้อกำหนดสิ่งคลุมศีรษะจากภาพถ่ายใหม่ก่อนกล่าวว่าทุกเงื่อนไขใบหน้าจบ ไม่ต้องถ่ายหลับตาซ้ำเพียงเพื่อยืนยัน JPEG regression เดิมที่ผ่านแล้ว
