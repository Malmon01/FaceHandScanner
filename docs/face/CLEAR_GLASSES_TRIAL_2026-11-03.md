# แก้เคสแว่นใส — Debug trial 3 พฤศจิกายน 2026

## หลักฐานและลำดับ

ผู้ใช้เริ่มอัดวิดีโอ `369618b6-732a-4d6c-9846-6cd520723c7c.mp4` ตั้งแต่รูปที่ 2 ผล 4 การถ่ายยึดตาม log ไม่ถือว่ารูปที่ 1 มีหลักฐานวิดีโอ:

| รูป | Capture ID ช่วงต้น | เวลาจบ | ผลเดิม |
|---|---|---|---|
| 1 | 18b69fde | 12:45:27 | บันทึก |
| 2 | 844102cc | 12:45:47 | บันทึก |
| 3 | 3caef308 | 12:46:08 | FEATURE_EYES_UNAVAILABLE |
| 4 | 115d9074 | 12:46:24 | บันทึก |

ได้ JPEG ต้นฉบับรูปที่ 3 จาก one-shot cache สำเร็จ ขนาด 494,827 bytes; SHA256 `126a2b6f5715e9c4bb5d95fc97de7f1caf45b42679927a8b84f03abaac8ad956` ตรงกับ metadata และ capture ID `3caef308-f2fa-4606-852c-b3d59b3599de` ภาพเห็นดวงตาทั้งสองข้างผ่านเลนส์ ML Kit ให้ 0.255/0.023 แต่ attribute head ให้ 0.998/0.992 และ parser label บริเวณตาเป็นแว่น ไม่มี direct eye detail จึงถูกปฏิเสธ

ไฟล์อยู่ที่ `build/glasses-case-3caef308/capture.jpg` และ `result.json`; สำเนา JPEG สำหรับ regression อยู่ใน Android test assets เท่านั้น ไม่รวมเป็นภาพตัวอย่างในแอปผู้ใช้

## วิธีที่ทดลองก่อนแก้

- ตรวจซ้ำด้วย ML Kit บน crop 15%/30% padding ของใบหน้าเดิม: คะแนนยังต่ำและบาง control ไม่พบหน้า จึงไม่ใช้เป็นทางแก้
- ทดลองเส้นขอบตาบน full JPEG เดิม: aperture ratios ของแว่นใส 0.313/0.297, หน้าเปล่า 0.283/0.265, หลับตาจริง 0.199/0.181
- เส้นขอบตาเป็นผลคาดคะเนจากโมเดล ไม่ใช่หลักฐานว่าตาเปิดโดยตัวมันเอง ภาพหลับตายังมี contour ได้ จึงห้ามใช้เพียง contour เป็นตัวอนุญาต

[ML Kit concepts](https://developers.google.com/ml-kit/vision/face-detection/face-detection-concepts) อธิบาย eye contours 16 จุดและแยกจาก eye-open classification เกณฑ์ aperture ในงานนี้เป็นการทดลองของโปรเจกต์ ไม่ใช่เกณฑ์ที่ Google รับรอง

## สิ่งที่เปลี่ยน

เพิ่มทางยืนยันเฉพาะ Debug เมื่อการตรวจตาเดิมยังไม่ผ่าน ต้องมี accessory CLEAR, parser eyes READY, หลักฐานแว่น (`glassesMask`), exposure READY, คะแนนทั้งหมด valid และ attribute eye-open **ทั้งสองข้าง >=0.90** ก่อนเรียก contour detector เพิ่มบน JPEG upright เดิม ไม่มีการขยายภาพหรือเปลี่ยนภาพอินพุต

ตรวจว่ากรอบหน้าตรงกัน (IoU >=0.60), contour ข้างละ 16 จุด อยู่ในภาพ ใกล้ตำแหน่งตาเดิม สัดส่วนขนาดสมเหตุผล และ aperture ทั้งสองข้างอยู่ในช่วงทดลอง 0.26–0.45 จึงยืนยันตาเพิ่มได้ กฎจมูก/ปาก/แก้ม องศา แสง ความคม หมวก หน้ากาก และการ commit/cancel ยังต้องผ่านตามเดิม

ไม่เปลี่ยน threshold 0.5 ของ primary ML Kit ไม่แก้หรือสร้างคะแนน ML Kit ใหม่ `eye_gate` จะระบุ `ATTRIBUTES_AND_MLKIT_EYE_CONTOURS` และ `debug_glasses_contours_v1` แยกจาก parser fallback เดิม Release มี implementation ปิดและไม่เรียกเส้นทางนี้

สำรองโค้ดเดิมใน `rollback/before-clear-glasses-contours-20261103/`

## ผลตรวจเบื้องต้นบนมือถือ

- JVM 395 tests ผ่าน และ Debug/Release Kotlin คอมไพล์ผ่าน
- Replay JPEG ปัญหาเดิมผ่าน production pre-save pipeline: บันทึกได้ **2/2** และลบเฉพาะภาพที่ regression สร้างหลังตรวจ; ภาพเดิมของผู้ใช้ยังอยู่
- Trace ยืนยัน contour ratios 0.313/0.297, IoU 1.0 และใช้ fallback ใหม่นี้จริง
- Replay JPEG หลับตาจริงปฏิเสธ **2/2** และไม่มี usable test captures ค้าง
- Unit tests ยืนยันว่าคะแนน attributes ของหลับตา/ปิดตาข้างเดียวจาก live log รอบก่อน ไม่สามารถเข้าสู่ trial ได้ รวมทั้งกรณี geometry ขาด/ไม่ตรง/nonfinite

## ข้อจำกัดและทำต่อ

ผลนี้เป็นชุดเล็กและบุคคลเดียว ยังไม่ใช่การรับรองว่าแว่นใสทุกกรณีแก้ครบ ต้องทดสอบกล้องสดอีกครั้ง รวมถึงปิดตาข้างเดียวและเลนส์ทึบเมื่อมีอุปกรณ์ ไม่ควรเปิดใน Release จนตรวจ negative cases มากขึ้น

Contour inference เพิ่มประมาณ 2.27–3.07 วินาทีในเคสที่ต้องเข้า trial บนเครื่องนี้ รอบ replay แว่นใสใช้ 24.571 วินาทีครั้งแรกและ 12.066 วินาทีครั้งถัดมา รวมการเริ่มโมเดล/สภาพเครื่องขณะนั้น จึง **ไม่ใช่การปรับให้เร็วขึ้น** ภาพที่ primary checks ผ่านอยู่แล้วจะไม่เรียกขั้นตอนนี้ RAM 2 GB ยังไม่ยืนยัน

ผล JSON รายละเอียด: `build/glasses-case-3caef308/roi-probe.json`, `roi-contour-probe.json`, `contour-trial-glasses.json`, `contour-trial-closed.json`

## Build สุดท้ายที่ติดตั้งให้ทดสอบสด

ปรับให้ถือ bitmap จนงาน inference จบตามรูปแบบ primary JPEG pass แล้ว build/test อีกครั้ง: 395 JVM tests ผ่านและ Release Kotlin compile ผ่าน ติดตั้ง Debug บนมือถือโดยคงข้อมูลเดิม

รันทดสอบบน build สุดท้ายซ้ำ: exact clear-glasses JPEG บันทึก 2/2 (15.284 และ 11.998 วินาที), real closed-eye JPEG ปฏิเสธ 2/2, AndroidJUnitRunner ของแต่ละชุดรายงาน OK และตรวจว่าไม่มีภาพ regression ค้าง ผลอยู่ที่ `final-glasses.json` และ `final-closed.json` ในโฟลเดอร์หลักฐานเดียวกัน

รอบกล้องสดถัดไป: แว่นใส 3 ครั้ง, หลับตาสองข้าง 1 ครั้ง, ปิดตาข้างเดียว 1 ครั้ง เปิด Logcat ตัวกรองเดิมและอัดคลิปตั้งแต่ก่อนรูปแรก คงแสง/ระยะใกล้เคียงเดิม เก็บผลที่ไม่ผ่านด้วย การทดสอบนี้ยังต้องตรวจความสม่ำเสมอและ negative cases เพิ่มก่อนพิจารณาเปิดใน Release

## ผลกล้องสดรอบ 13:35–13:37

วิดีโอ `3643c22d-f45d-4adb-8375-33ad56f7ad55.mp4` ยาว 108.28 วินาที เทียบกับ log ที่แนบ `4f769e98-2c4c-4d87-a198-1a3c2f5fd483/Pasted text.txt` ได้ 6 การถ่าย:

| กรณี | เวลาจบ | ผลแอป | หลังสั่งถ่าย |
|---|---|---|---:|
| แว่นใส 1 | 13:35:40 | บันทึก โดยใช้ contour trial | 13.542 วินาที |
| แว่นใส 2 | 13:35:56 | บันทึกด้วย ML Kit baseline | 9.040 วินาที |
| แว่นใส 3 | 13:36:13 | บันทึกด้วย ML Kit baseline | 9.078 วินาที |
| หลับตาสองข้าง ไม่ใส่แว่น | 13:36:32 | ปฏิเสธ EYE_UNCLEAR | 8.546 วินาที |
| ช่วงปิดตาข้างเดียว ไม่ใส่แว่น | 13:36:46 | ปฏิเสธ EYE_UNCLEAR | 8.530 วินาที |
| ช่วงปิดตาข้างเดียว ใส่แว่น | 13:37:04 | ปฏิเสธ EYE_UNCLEAR | 9.787 วินาที |

**แว่นใสผ่าน 3/3, หลับตาทั้งสองข้างปฏิเสธ 1/1, ช่วงปิดตาข้างเดียวปฏิเสธ 2/2 ในชุดนี้** เป็นผลกล้องสดเพิ่มเติมจาก fixture replays ไม่ใช่ผลรับรองทุกคนหรือทุกสภาพ

หลักฐานว่าการแก้ถูกใช้จริง: capture `6fc7e77f-c2bd-49c0-96c0-347aee3251f1` มี ML Kit 0.819/0.450 และ parser direct detail false จึงไม่ผ่านทางยืนยันเดิม แต่ attributes 0.996/0.994, contours aperture 0.288/0.274, IoU 1.0 ผ่าน trial แล้ว `resolvedFeatures=READY` / `finalRule=PHOTO_READY` / `featureFallback=debug_glasses_contours_v1` ก่อนบันทึกจริง ส่วนสองภาพถัดมาไม่ต้องใช้ trial

ตัวตรวจ contours เพิ่มใช้ 1.613 วินาทีในรอบแรกนี้ ผลปฏิเสธทั้งสามครั้งไม่มีการยืนยันตาร่วมมาช่วยข้ามกฎ: parser UNCLEAR และ attributes ของตาที่ปิดต่ำ จึงไม่เข้าสู่ contour trial

RAM: หลัง cleanup RSS 414–436 MiB, process peak 497 MiB, `lowMemory=false` ในบันทึกที่อ่านได้ ตัวเลข peak ต่ำกว่าบางรอบก่อนหน้าไม่ใช่การพิสูจน์ว่าลด RAM ได้ เพราะเป็นคนละ process/input/สภาพเครื่อง ยังไม่ยืนยันเครื่อง 2 GB

ข้อมูล audit ที่แยกจาก log อยู่ใน `build/glasses-case-3caef308/live-trial/` รอบตรวจผลนี้ไม่มีการแก้เกณฑ์หรือเปลี่ยนโค้ดเพิ่มเติม ย้ายไปตรวจตำแหน่งมือ แสง เบลอ หลายใบหน้า และการถ่ายต่อเนื่องตามแผนได้ ส่วนเกณฑ์หมวก/คลุมหัวและเลนส์ทึบยังต้องตรวจเพิ่มก่อนเปิด trial ใน Release
