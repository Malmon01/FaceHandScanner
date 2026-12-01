# ภาพหลักฐานฝ่ามือที่ถูกปฏิเสธ

เพิ่มการเก็บหลักฐานใน Debug โดยไม่เปลี่ยนเกณฑ์รับภาพหรือความนิ่งที่ผู้ใช้ให้ย้อนกลับไว้

## สิ่งที่เก็บ

- เคส `original`: ภาพ Bitmap ที่หมุนตั้งตรงแล้วก่อนครอป เก็บ PNG แบบไม่เสียพิกเซล พร้อมผลตรวจภาพต้นฉบับ
- เคส `encoded_hand` / `encoded_palm`: PNG ต้นฉบับเดียวกับที่ใช้ครอป + สำเนา JPEG มือ/ฝ่ามือที่ตรวจจริงก่อน pending files ถูกลบ ไม่บีบอัด JPEG ซ้ำ
- `result.json`: request ID, เวลา, stage/status/checkStage/qualityDetail, พิกัดจุดมือและขนาดภาพต้นฉบับ/ภาพที่ตรวจ, hand/palm crop bounds, SHA-256/ขนาดไฟล์/ขนาดภาพ
- ไม่เก็บภาพผ่าน, preview, หรือเคส ERROR ที่ไม่มีผลตรวจภาพปกติ ไม่ครอบคลุมการยกเลิกโดยผู้ใช้และการปฏิเสธ placement/side หลัง original verification ใน UI

## ขอบเขต

- เปิดรอบทดสอบอย่างชัดเจนด้วย `cache/hand_rejection_evidence/arm` ในแคชส่วนตัวของแอป (ข้อความ `4`)
- จำกัดไม่เกิน 4 เคสปฏิเสธต่อรอบ ภาพผ่านไม่หักโควตา ไม่เก็บแทนภาพผ่านใน gallery
- จำกัดเคสละ 16 MiB และรวม 32 MiB รวม staging โดยสงวนพื้นที่ก่อนเริ่มเขียน จึงอาจเก็บน้อยกว่า 4 เคสหากภาพใหญ่และต้องทิ้งเคสเก่าที่สุด
- รอบทดสอบหมดอายุ 24 ชั่วโมงนับจาก mtime ตอนเปิดรอบ ไม่ต่ออายุเมื่อบันทึก; เคสเกิน 24 ชั่วโมงถูกเก็บกวาดเมื่อเปิดหน้าสแกนมือหรือใช้ recorder ครั้งถัดไป ไม่ใช้ background service
- ไฟล์อยู่ใน cache ซึ่ง Android ล้างได้ ไม่อ้างว่าเป็นที่เก็บถาวร
- เก็บหลังตัดสินแล้วบน worker ที่ครอบครอง Bitmap อยู่ ไม่มี Bitmap copy เต็มภาพเพิ่ม ไม่ใช้ UI thread; การเขียน PNG อาจเพิ่มเวลารอผลของเคสปฏิเสธระหว่างรอบเก็บหลักฐาน
- Writer error/OOM/เกินเพดานจะทิ้ง staging และ log `capture_failed` ไม่ทำให้ภาพที่ไม่ผ่านถูกอนุมัติ
- Release เป็น no-op ไม่อ่าน/เขียนหลักฐาน

## เปิดรอบผ่าน ADB

ใช้ device ที่ตรวจพบก่อนสั่งงาน ไม่ล้างข้อมูลแอปหรือภาพผู้ใช้:

```powershell
adb -s TCW489VSV8IR6X6H shell run-as com.example.facehandscanner mkdir -p cache/hand_rejection_evidence
adb -s TCW489VSV8IR6X6H shell "run-as com.example.facehandscanner sh -c 'echo 4 > cache/hand_rejection_evidence/arm'"
adb -s TCW489VSV8IR6X6H shell run-as com.example.facehandscanner cat cache/hand_rejection_evidence/arm
```

Log tag `HandRejectEvidence`: `captured=true id=... request=... stage=... status=... bytes=... remaining=... ioMs=...` เป็นหลักฐานว่ามีเคสเขียนสำเร็จจริง การเปิด marker อย่างเดียวไม่พิสูจน์ว่ามีภาพ

ดึงโฟลเดอร์ `cache/hand_rejection_evidence/case-*` ผ่าน run-as/tar เมื่อผู้ใช้ส่งผลทดสอบ โดยส่ง stdout แบบ binary หากใช้ PowerShell ห้าม text-pipe JPEG/tar

## จุดเชื่อมต่อและสำรอง

- `HandFrameAnalyzer`: บันทึก original rejection บน worker ก่อนโอน Bitmap ไป UI
- `HandSavedImageTester`: บันทึก JPEG rejection ก่อนล้าง Bitmap/ไฟล์ pending โดยรับ sourceBitmap จาก `HandCameraPreview`
- `HandCameraPreview`: เก็บกวาด TTL บน worker ตอนเตรียมตัวตรวจ ไม่ทำงานต่อเฟรม
- สำรองเดิม: `rollback/before-hand-rejection-evidence-20261106/`

## การตรวจสอบ

- Full offline build ผ่านทั้ง Debug/AndroidTest/Release Kotlin; JVM 417 tests ผ่าน
- Device tests รอบแรกผ่าน 9 เคสใน 31.184 s: exact original pixels/JPEG bytes/hashes, quota/pass/no-arm, TTL, size failure ไม่เปลี่ยนผล, retention, real encoded rejection และ 3 เคสกฎคุณภาพเดิม
- หลังเพิ่มการสงวนพื้นที่ staging ให้รวมไม่เกิน 32 MiB: full offline build/JVM tests ผ่านอีกครั้ง และ device test `retentionPrunesOldestCaseBeforeCrossingTotalCap` บนรุ่นสุดท้ายผ่าน `OK (1 test)` ใน 0.337 s
- มือถือหลุด USB ระหว่างอัปเดตรุ่นสุดท้ายครั้งแรก; หลังผู้ใช้ต่อกลับติดตั้ง main/test APK ด้วย install -r สำเร็จ ยืนยัน quota marker เป็น `4` แล้ว และเปิด MainActivity ไว้ พร้อมเก็บเคสปฏิเสธจากกล้องจริงรอบถัดไป ยังไม่มีหลักฐานการทดสอบมือจริงรอบใหม่จากการเปิด marker อย่างเดียว
- รอบ cbca0abb ได้หลักฐานจริง 3 เคส / บันทึกผ่าน 1 จาก 4 ครั้ง ดึงรูปพร้อมตรวจ hashes แล้ว และทดสอบแยก crop/JPEG/landmarks สำเร็จ ดู HAND_REJECTION_ANALYSIS_2026-11-06.md; ปิด marker เป็น 0 หลัง export เพื่อหยุด overhead การเก็บภาพ ไม่ลบหลักฐาน
