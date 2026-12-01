# ทำให้คุณภาพก่อน–หลังครอปใช้สเกลและ geometry สอดคล้องกัน

## ปัญหาที่แก้

จากเคสจริง request 3 ในคลิป cbca0abb: original ผ่าน แต่ครอปพิกเซลเดิมโดยยังไม่ JPEG ก็เปลี่ยนผลเป็น QUALITY_UNCERTAIN เพราะ step เปลี่ยนจาก 4 เป็น 2.12708 และการตรวจ landmarks ซ้ำทำให้จุดวัดเปลี่ยนอีก ดู HAND_REJECTION_ANALYSIS_2026-11-06.md

## วิธีแก้

- HandEncodedQualityReference สร้างจาก original frame ที่ผ่านแล้วและ crop bounds ที่แอปใช้จริง แปล 21 landmarks เข้าพิกัด JPEG และเก็บ original sampling step ไม่เพิ่ม canvas เต็มภาพหรือ decode ต้นฉบับซ้ำ
- JPEG ยังตรวจเต็ม pipeline ของตัวเอง: จำนวนมือ/ค้นหามือเพิ่ม/การหมุน/ข้าง/ท่า/องศา/นิ้วเหยียด ก่อนวัดคุณภาพ
- เฉพาะ quality metric ใช้ reference geometry และ original step บนพิกเซล JPEG ที่ decode จริง ตรวจแสง รายละเอียดฝ่ามือ และขอบนิ้วใหม่ทั้งหมด ไม่คัดลอกผล quality pass จาก original
- มี correspondence guard: JPEG ต้องขนาดตรงกับ crop, ข้างตรง, landmarks ครบและต่างไม่เกิน 15% ของความกว้างฝ่ามือของ reference ที่ทุกจุด ค่านี้เป็น guard ภาพเดียวกัน ไม่ใช่เกณฑ์ขยับมือจาก preview
- ไม่เปลี่ยน threshold ขอบนิ้ว 12/กว้าง 4.5/ผ่านอย่างน้อย 3 นิ้ว หรือ palm detail variance 2.0/relative .0065 รวมถึงกฎ original/ความนิ่ง/มุม/FaceOcc เดิม

## การตรวจภาพบันทึกซ้ำ

- หลังผ่าน JPEG ทั้งคู่แล้ว HandImageStore เก็บ metadata เล็ก ๆ ชื่อ `<hand.jpg>.quality.json` พร้อมไฟล์คู่ ใช้ crop geometry/step เดิมและผูก SHA-256 ของ JPEG จริง
- การกดทดสอบภาพบันทึกใหม่โหลด reference ที่ hash ตรงและใช้ full pipeline พร้อม quality geometry เดียวกับตอนรับไฟล์
- รูปเก่าที่ไม่มี metadata ยังตรวจแบบ standalone เดิม ข้อมูลอ้างอิงที่มีอยู่แต่ผิด/ไม่ตรง hash จะไม่ถูกใช้อนุมัติภาพ
- การ commit ล้มเหลวหรือผู้ใช้ลบรูปจะลบ metadata ของรูปนั้นด้วย ไม่สร้าง sidecar ให้เคสที่ไม่ผ่าน ไม่มีการย้าย/แก้ไขภาพผู้ใช้เดิม

## ตรวจสอบ

- สำรองก่อนแก้: rollback/before-paired-jpeg-quality-20261106/
- Full offline build ผ่าน Debug/AndroidTest APK และ Release Kotlin, JVM 417 tests ผ่าน 0 failures/errors
- HandCaptureMotionGate hash ยังตรงเวอร์ชันก่อน fast motion ที่ผู้ใช้ให้ย้อนกลับ ไม่มี pixel motion gate กลับมา
- Device tests ใหม่ HandPairedQualityDeviceTest: เคส JPEG จริง, blur ทั้งภาพ, blur เฉพาะนิ้วโดยคง palm detail, ภาพแบน/มืด/ขาว, mismatch ข้าง/geometry/ขนาด/hash และ full store → metadata → saved-image recheck → ไม่มีมือต้องปฏิเสธ
- Device storage test ใช้ ContextWrapper ที่แยก files/cache ใน test directory ไม่บันทึกภาพทดลองเข้า gallery ของผู้ใช้
- ติดตั้ง main/test APK ด้วย install -r สำเร็จ ทดสอบ HandPairedQualityDeviceTest (3), HandEdgeQualityReplayDeviceTest (3), HandRejectionEvidenceDeviceTest (6) ผ่าน `OK (12 tests)` ใน 29.26 s โดยไม่มี skipped tests
- เคส actual JPEG ที่เดิม QUALITY_UNCERTAIN ผ่าน actual JPEG quality ด้วย reference แล้ว ทดสอบ full store บน original PNG เดิม → JPEG ตรวจเต็มขั้น → commit metadata → โหลด reference จากไฟล์ → ตรวจ JPEG ซ้ำเต็มขั้น ได้ PASSED_HAND_CHECKS; ภาพไม่มีมือยังไม่ผ่านโมเดล และ finger-only blur ยังไม่ผ่านขอบนิ้วแม้ palm detail เดิม
- ยืนยัน arm=0 หลัง tests และเปิด MainActivity พร้อมให้ผู้ใช้ลองภาพถ่ายใหม่ ข้อมูลและภาพผู้ใช้เดิมไม่ถูกแก้ไข ต้องยืนยันกล้องจริงหลังชุดแก้ก่อนกล่าวว่าทุกเคสใช้งานผ่าน

## ขอบเขต

แก้เคส original ผ่านแต่ JPEG quality เปลี่ยนจากการครอป/ตำแหน่งวัด ส่วนอีกสองเคสที่ original ไม่ผ่านยังคงถูกปฏิเสธตามเกณฑ์เดิม ต้องประเมินภาพต้นฉบับของมันแยก ไม่อ้างว่าแก้ JPEG ทำให้ทุกภาพผ่าน

รอบเก็บ PNG หลักฐานยังปิดอยู่ (arm=0) จึงไม่มี overhead 6–7 s จากการบันทึก PNG ในการทดสอบผู้ใช้ตามปกติ

## ผลกล้องจริง 7c544fa6 / 18:57–18:58

- คลิป 73.26 s ตรวจ contact sheet ทุก 4 s ครอบคลุมทั้งคลิป เทียบ Logcat attachment 04cda243-8610-434e-b980-99e7c5f3684e; shutter 4 ครั้ง บันทึกผ่าน 2 ครั้ง (RIGHT 1 / LEFT 1) original rejection LEFT 2 ครั้ง
- RIGHT request 1: shutter 18:57:19.594, original ผ่าน 4/4, JPEG ใช้ `paired_crop_quality_v1 sampleStep=4.0 dimensions=1051x1415` ผ่าน 4/4, palm JPEG ผ่าน, committed 18:57:29.300; ข้างก่อน/หลังถ่าย RIGHT ตรงกัน
- LEFT request 7: shutter 18:58:06.598, original ผ่าน 4/4, JPEG ใช้ `paired_crop_quality_v1 sampleStep=4.0 dimensions=976x1277` ผ่าน 3/4 (แนววัดนิ้วก้อยบางส่วนพ้น crop จึงข้ามตามกฎเดิมที่ต้องมีอย่างน้อย 3 นิ้ว ไม่อ้างว่าครบ 4), palm JPEG ผ่าน, committed 18:58:15.282; ข้างก่อน/หลังถ่าย LEFT ตรงกัน
- จึงยืนยัน paired JPEG fix บนภาพถ่ายใหม่จริงทั้งสองข้างในรอบนี้ ไม่ใช่แค่ replay fixture แต่ไม่ถือว่าทุกเคสฝ่ามือจบ
- LEFT request 1 เวลา 18:57:48.713 ถูก original IMAGE_UNCLEAR ก่อน encode: variance=1.97764 (<2), contrast=26.98037, relative=.0027168 (<.0065)
- LEFT request 4 เวลา 18:57:57.677 ถูก original IMAGE_UNCLEAR ก่อน encode: variance=4.30404 (ผ่าน absolute), contrast=28.45088, relative=.0053172 (<.0065) ดังนั้นไม่ใช่ทั้งสองครั้งตก absolute variance
- ทั้งสองครั้งหลังไม่มี JPEG stage ให้กล่าวว่า JPEG fix ล้มเหลว และไม่มี source PNG ใหม่เพราะ arm=0; ไม่อ้างว่าทั้งคู่เบลอจริง หรือเป็น false reject จาก screen recording/คะแนนอย่างเดียว
- โค้ด relativeDetail หารด้วย contrast ทั้ง ROI ยกกำลังสอง จึงมีความไวต่อความแปรผันความสว่างโดยรวมเป็นสมมติฐานให้ตรวจต่อ ต้องแยกเงา/แสงจากรายละเอียดก่อนปรับ threshold ไม่ใช้การลดเลขให้ผ่านคลิปอย่างเดียว
- ไม่พบ FATAL EXCEPTION/Fatal signal ใหม่ใน Logcat นี้; PROCESS ENDED อย่างเดียวไม่ใช่หลักฐาน crash
- รอบตรวจนี้ไม่เปลี่ยน acceptance code, ไม่เปิดเก็บ PNG เต็มภาพกลับโดยอัตโนมัติ และไม่ขอถ่ายซ้ำเพื่อยืนยัน JPEG fix ที่ผ่านแล้ว
