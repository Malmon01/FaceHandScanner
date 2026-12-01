# ลดผลของแสงไล่ระดับต่อการวัดรายละเอียดฝ่ามือ

## สาเหตุและขอบเขต

สูตรเดิมหาร Laplacian variance ด้วย variance ความสว่างทั้ง ROI จึงผสมแสงไล่ระดับ/เงากับรายละเอียดที่ต้องการวัด ค่าความสว่างที่เปลี่ยนอย่างเรียบสามารถทำให้ relativeDetail ตกได้ แม้ Laplacian และลายละเอียดเดิมไม่เปลี่ยน

รอบ 7c544fa6 มือซ้าย original ตก 2 ครั้ง: (variance 1.9776, contrast 26.98) และ (variance 4.3040, contrast 28.45) แต่ไม่ได้เก็บ original PNG สองภาพนั้น จึงยังไม่อ้างว่าแก้แล้วทั้งสองภาพผ่านหรือว่าการตกทุกครั้งเป็น false reject โดยเฉพาะครั้งแรกยังต่ำกว่า absolute floor 2.0

## การแก้

- PalmDetailSignal แยกคณิตศาสตร์ของ canonical grid 96×96 ให้ทดสอบได้บน JVM
- คง bilinear sampling, smoothing 1–2–1 และ Laplacian variance เดิม
- ประเมินแสงเรียบบน grid ด้วย basis x, y และ x*y ที่ centered และ orthogonal บนพื้นที่วัดสมมาตร แล้วหักส่วน variance ของแสงออกจากตัวหารของ relativeDetail เท่านั้น
- ไม่หัก/เพิ่มค่า Laplacian เพื่อทำให้รายละเอียดผ่าน และไม่เปลี่ยน absolute floor 2.0 หรือ relative threshold .0065
- เก็บ contrast เดิมไว้ใน log พร้อม detailContrast, rawRelativeDetail และ relativeDetail ใหม่ ใน profile `palm_detail_v4_illumination`
- ใช้ร่วมทั้ง original, paired JPEG และ palm JPEG ไม่แก้ motion/angle/pose/side/hand-count rules
- การชดเชยครอบคลุมแสงเรียบตามแบบจำลองดังกล่าว ไม่ใช้แทนการตรวจมืด/สว่าง/ไฮไลต์ของภาพจริง

## หลักฐานขนาดเล็กเมื่อยังตก

- Debug เท่านั้น เพิ่ม `cache/palm_detail_evidence/arm` จำนวน 1..4 เพื่อเปิดรอบ 24 h ตาม mtime
- เฉพาะ original IMAGE_UNCLEAR เพราะรายละเอียดฝ่ามือ: เก็บ grid grayscale ที่ใช้คำนวณจริง 96×96 เป็น Double แบบ lossless พร้อมเหตุผล/metrics/landmarks/hash ไม่เก็บ PNG หรือภาพเต็ม
- ไฟล์ probe-0..3.pds ขนาดไฟล์ละ 73,736 bytes (magic PDL4, size 96, ตามด้วย 9,216 big-endian Double); JSON คู่กัน พื้นที่รวมไม่เกินประมาณ 0.5 MB
- โควตาลดเฉพาะเมื่อเก็บสำเร็จ ไม่ต่ออายุเมื่อใช้ และเก็บกวาดไฟล์เกิน 24 h เมื่อเปิดหน้าสแกนมือ/ใช้ recorder ครั้งถัดไป
- full PNG recorder ยังคงปิด arm=0 ไม่มีการคืน overhead PNG 6–7 s

## การตรวจสอบ

- Backup: rollback/before-palm-illumination-quality-20261106/
- JVM เพิ่ม 6 tests: แสงแบบ bilinear ทำให้สูตรเก่าตกแต่ใหม่คงรายละเอียด, blur, flat/shadow-only, absolute floor, exposure offset, invalid input; รวม 423 tests ผ่าน
- Full Debug/AndroidTest build และ Release Kotlin compile ผ่าน
- Device tests เพิ่มการวัดจาก original fixtures จริง, blur controls และการเก็บ grid ที่อ่านกลับได้ตรง Double ทุกค่า
- ติดตั้ง main/test APK สำเร็จด้วย install -r บน TCW489VSV8IR6X6H แล้ว `PalmIlluminationDeviceTest` + paired JPEG + archived quality + rejection evidence รวมผ่าน `OK (14 tests)` ใน 47.973 s ไม่ skip
- Probe test เขียน 73,736 bytes, อ่านคืนตรง Double ทุกค่า และ log ioMs=80 บนเครื่องนี้ เป็นเวลารอบทดสอบไม่ใช่การรับประกัน latency กล้องทุกครั้ง
- เปิด palm_detail_evidence/arm=4 สำหรับรอบผู้ใช้ และยืนยัน hand_rejection_evidence/arm=0; เปิด MainActivity แล้ว ยังต้องยืนยันผลกล้องจริงหลังชุดแก้

## กล้องจริง 219a0374 / 19:35

- คลิป 51.97 s ตรวจ contact sheet ครอบคลุมทั้งคลิป เทียบ Logcat attachment 6285e6fd-6598-4c60-a0ef-e81687783e41
- ถ่ายจริง 1 ครั้ง: LEFT request 5 shutter 19:35:28.397; หลังจัดท่า/นับใหม่หลายรอบจึงครบ hold ของ source observations 2 s
- Original ใช้ palm_detail_v4_illumination จริง: variance 9.47983, raw contrast 25.83504, detailContrast 9.25533, rawRelative .0142031, correctedRelative .1106667; ผ่าน palm detail และ finger edges 4/4
- JPEG ใช้ paired_crop_quality_v1 step=4.0 ขนาด 994×1225, palm v4 ผ่าน และ finger edges 4/4
- JPEG ฝ่ามือ 822×957 ผ่าน; expectedSide=LEFT / actualSide=LEFT / matches=true; committed ภาพมือ+ฝ่ามือ 19:35:37.235 ชื่อ left_f7ca4aee-084f-423d-abe8-1592377e77d5.jpg (หลัง shutter ~8.84 s)
- ไม่มี post-capture rejection หรือ PalmDetailEvidence captured=true ใน log นี้ จึงไม่อ้างว่ามี probe เกิดแล้วจาก marker
- รอบนี้ยืนยัน full capture/storage กับกล้องจริงของรุ่น v4; ภาพนี้ rawRelative ก็เกิน .0065 และ variance เกิน 2 อยู่แล้ว จึงไม่ใช่ controlled proof ว่าภาพเดียวกันที่เคยถูกเงาทำให้ตกถูกแก้เป็นผ่าน ไม่สรุปว่าทุกเคสเงาหรือทุกสภาพแสงจบจากคลิปนี้
- ไม่พบ FATAL EXCEPTION/Fatal signal ใหม่ และไม่เปลี่ยนโค้ด/เกณฑ์จากผลรอบนี้ ไม่ต้องถ่ายเคสผ่านเดิมซ้ำเพื่อยืนยัน full pipeline อีก
