# วิเคราะห์รอบ cbca0abb: 18:30–18:32

## หลักฐาน

- คลิป 106.83 s ตรวจ contact sheet ครอบคลุมทั้งคลิป; Logcat attachment 880503b5-bc48-4ec1-a228-c7480a87574a
- ส่งคำสั่งถ่าย 4 ครั้ง บันทึกสำเร็จ 1 ครั้ง อีก 3 ครั้งมี `HandRejectEvidence captured=true` และดึงแคชผ่าน binary-safe ADB tar สำเร็จ
- Local archive: build/hand-rejection-live-20261106/evidence.tar; images/metadata: hand_rejection_evidence/ ใต้ directory เดียวกัน
- ตรวจ SHA-256 ของทุกไฟล์รูปตรงกับ metadata ทั้ง 3 เคส ไม่มีการอ้างว่ามีรูปจาก marker อย่างเดียว

| ถ่ายจริง | ข้างตามโมเดล | ผล |
|---|---|---|
| 18:30:33 request 3 | RIGHT | original ผ่าน 3/4 นิ้ว แต่ JPEG QUALITY_UNCERTAIN 2/4 |
| 18:30:58 request 6 | RIGHT | original IMAGE_UNCLEAR จาก palm detail variance 1.93765 < 2.0; relative detail .00898 ผ่านขั้นต่ำ .0065 แต่ต้องผ่านทั้งสองเกณฑ์ |
| 18:31:18 request 9 | LEFT | original + JPEG มือ + JPEG ฝ่ามือ ผ่านและ committed 18:31:27 |
| 18:31:48 request 1 หลังเปิดใหม่ | LEFT | original QUALITY_UNCERTAIN ขอบชี้/กลางแรง 5.6746/9.0953 ต่ำกว่า 12 เหลือ 2/4 นิ้ว |

ผลสองเคส original ไม่ผ่านถูกทำซ้ำได้จาก PNG และ landmarks ที่เก็บจริง แต่ยังไม่ใช้ตัวเลขนี้อ้างว่าทุกกรณีคือ motion blur จริง หรือยืนยันว่า threshold เหมาะสมทั้งหมด

## Controlled replay โดยไม่เปลี่ยน production quality rules

เพิ่ม HandRejectedPairReplayDeviceTest เฉพาะ AndroidTestDebug อ่านเคสเดิมและเรียก HandImageQualityRules.assess โดยตรึงพิกัด ไม่รันโมเดลเพิ่ม ไม่บันทึก accepted capture และไม่อัปเดต main APK

`OK (1 test)`, 1.599 s; รายงาน build/hand-rejection-live-20261106/compare.json

| ภาพ / พิกัด | sampling step | ผล |
|---|---:|---|
| Original PNG 1920×2560 + original landmarks | 4.0 | ผ่าน 3/4 |
| ครอปพิกเซลเดิม 1021×1247 ไม่ JPEG + แปล original landmarks ตาม crop | 2.12708 | ไม่แน่ใจ 2/4 |
| JPEG จริง + original landmarks แปลตาม crop | 2.12708 | ไม่แน่ใจ 2/4 |
| JPEG จริง + landmarks ที่ตรวจซ้ำจริง | 2.12708 | ไม่แน่ใจ 2/4 |
| พิกเซล JPEG เดิมวางคืนตำแหน่งบน canvas ขนาด original + original landmarks | 4.0 | ผ่าน 3/4 |
| canvas เดิม + landmarks ที่ตรวจซ้ำแปลกลับ | 4.0 | ไม่แน่ใจ 2/4 |

- การครอปอย่างเดียวทำให้ผลเปลี่ยนได้ในเคสนี้ แม้พิกเซลและพิกัดเชิงกายภาพเดิม ไม่มี JPEG loss หรือ model rerun จึงมีหลักฐานปัญหา crop-dependent sampling ที่ `step=min(imageWidth,imageHeight)/480`
- Palm detail ของ exact crop แทบเท่าเดิม (variance 2.6623740 → 2.6623734) แต่ขอบนิ้วชี้จากแรง 12.3939 → 11.1005 ต่ำกว่า 12 ทำให้เหลือ 2 นิ้ว: การเปลี่ยนเกิดที่ finger-edge metric ในการทดลองนี้
- JPEG เดิมที่ใช้ sampling step เดิมและ original geometry ยังผ่าน จึงไม่ใช่หลักฐานว่าการบีบอัด JPEG เพียงอย่างเดียวทำให้ภาพเคสนี้เสียจนใช้ไม่ได้
- แม้คืน canvas/step แล้ว การใช้ redetected landmarks ก็ยังทำให้เหลือ 2/4 จึงต้องจัดการความไวต่อ geometry ด้วย ไม่กล่าวว่าแก้ sampling step เพียงจุดเดียวจะจบทั้งหมด
- การวางบน canvas เป็นการทดลองแยกปัจจัย ไม่ใช่ข้อเสนอเพิ่ม Bitmap เต็มภาพอีกใบใน production และไม่ใช่การรับประกันกรณี JPEG อื่น

## ขั้นต่อไป

ออกแบบการวัดคุณภาพ JPEG ให้มีสเกลและ geometry ที่เปรียบเทียบกับก่อนครอปได้อย่างสอดคล้อง โดยยังวัดจากพิกเซล JPEG จริงและตรวจ pose/side/tilt ของมันเอง ตรวจ negative controls ก่อนเปลี่ยนเกณฑ์รับภาพ ไม่ลดเลข threshold หรือใช้ original pass อนุมัติ JPEG ทันที

การทดสอบรอบนี้ไม่เปลี่ยน main acceptance code และไม่ต้องให้ผู้ใช้ถ่ายซ้ำเคสเดิมเพื่อพิสูจน์สาเหตุข้างต้น

การเขียน PNG หลักฐานเพิ่ม ioMs ~5,791–7,203 ms ใน 3 เคสนี้ เป็น overhead ของรอบเก็บหลักฐาน หลัง export ปิด quota marker เป็น 0 แล้ว ไม่ลบไฟล์บนมือถือ และไม่ล้างข้อมูลแอป
