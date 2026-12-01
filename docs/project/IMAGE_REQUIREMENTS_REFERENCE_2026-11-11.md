# ข้อกำหนดภาพจากมาตรฐานและบริการทั่วไป เทียบกับภาพของแอป (11 พ.ย. 2026)

ยังไม่รู้ว่าระบบยืนยันตัวตนปลายทางคือระบบไหน เอกสารนี้จึงรวบรวมข้อกำหนดจากมาตรฐานสากลและบริการที่ใช้กันทั่วไป เพื่อใช้เป็นค่าตั้งต้นและเป็น ref ตอนคุยกับพี่ออฟ ยังไม่ได้แก้โค้ด

## ใบหน้า

| แหล่ง | ขนาดใบหน้าขั้นต่ำ | ขนาดหรือสัดส่วนภาพ | ภาพของแอป |
| --- | --- | --- | --- |
| ISO/IEC 39794-5:2019 | ระยะห่างระหว่างตา (IED) ≥ 90 px | ยังไม่ได้ตัวเลข เพราะมาตรฐานต้องซื้อ | IED ประมาณ 170 px ✅ |
| ISO/IEC 19794-5:2011 (best practice) | IED ≥ 120 px แบบถ่ายสดแนะนำ 240 px | — | 170 px ผ่าน 120 แต่ต่ำกว่า 240 |
| ICAO Technical Report: Portrait Quality | — | กว้าง:สูงประมาณ 74–80% ตามข้อความย่อจากผลค้นหา ยังต้องเปิดเอกสารยืนยัน | ภาพครอป 0.69–0.73 ⚠️ อาจแคบกว่าเล็กน้อย |
| Azure Face (verify) | แนะนำใบหน้า ≥ 200×200 px และ IED ≥ 100 px ตรวจจับได้ต่ำสุด 36×36 | JPEG/PNG ไม่เกิน 6 MB | หน้ากว้างประมาณ 280 px ✅ |
| AWS Rekognition (CompareFaces) | ใบหน้า ≥ 50×50 px ในภาพไม่เกิน 1920×1080 | JPEG/PNG ไม่เกิน 5 MB | ✅ |
| ไทย: ETDA มาตรฐานการพิสูจน์ตัวตน (ฉบับปรับปรุง 2569) | ถ้าใช้ข้อมูลบัตรประชาชน ต้องเทียบใบหน้าผ่านบริการของกรมการปกครองเท่านั้น ยังไม่พบตัวเลขขนาดภาพ | — | ต้องถามว่าระบบปลายทางใช้บริการนี้หรือไม่ |

ภาพใบหน้าของแอปมาจากชุดมาตรฐาน 5 ภาพ มีขนาด 561–583 × 789–842 px ค่า IED ประเมินจาก label ตาของตัวแบ่งส่วนภาพ ไม่ได้วัดด้วย ML Kit

## ฝ่ามือ

| แหล่ง | ความละเอียด | ภาพของแอป |
| --- | --- | --- |
| งานวิจัยฝ่ามือแบบไม่สัมผัสด้วยมือถือ (arXiv 2401.08111) | มักต่ำกว่า 200 ppi ส่วนงานแบบสัมผัสใช้ ≥ 500 ppi | — |
| งานวิจัยระบบฝ่ามือแบบไม่สัมผัส (IntechOpen) | ภาพประมาณ 75 ppi | — |
| Innovatrics (ผู้ขาย) | 75–100 ppi กล้องอย่างน้อย 800×600 ระยะ 30–40 cm | — |
| งานนิติวิทยาศาสตร์ | ≥ 500 ppi | — |
| **ภาพของแอป** | ประมาณ 103–133 ppi | ✅ สูงกว่าเกณฑ์ของงานแบบไม่สัมผัส แต่ต่ำกว่าระดับนิติวิทยาศาสตร์ |

ค่า ppi ของแอปคำนวณจากระยะระหว่างข้อนิ้วชี้กับข้อนิ้วก้อย (landmark 5–17) ในภาพมือเต็ม 6 ภาพ ได้ 323–366 px โดยสมมติว่าระยะจริงของผู้ใหญ่คือ 7–8 cm จึงเป็นค่าประมาณ ไม่ได้วัดจากมือจริง ยังไม่พบมาตรฐานทางการสำหรับภาพฝ่ามือที่ถ่ายด้วยมือถือ

## สรุปสำหรับคุยกับพี่ออฟ

- ถ้าปลายทางใช้เกณฑ์แบบ ISO, Azure หรือ AWS ภาพใบหน้าของแอปผ่านขั้นต่ำแล้ว แต่ยังไม่ถึงระดับแนะนำของ ISO สำหรับการถ่ายสด (240 px)
- สัดส่วนภาพใบหน้าอาจแคบกว่าที่ ICAO แนะนำเล็กน้อย ต้องยืนยันตัวเลขจากเอกสาร ICAO ก่อน
- ถ้าปลายทางคือบริการยืนยันใบหน้าของกรมการปกครอง ต้องขอข้อกำหนดภาพจากบริการนั้นโดยตรง

## Ref

- ICAO Technical Report: Portrait Quality v1.0: https://www.icao.int/sites/default/files/TRIP/Publications/TR-Portrait-Quality-v1.0.pdf
- รีวิวคุณภาพภาพใบหน้า (IED ตาม ISO/IEC 19794-5 / 39794-5): https://arxiv.org/pdf/2211.08030
- AWS Rekognition คำแนะนำภาพสำหรับเทียบใบหน้า: https://docs.aws.amazon.com/rekognition/latest/dg/recommendations-facial-input-images.html
- AWS Rekognition guidelines and quotas: https://docs.aws.amazon.com/rekognition/latest/dg/limits.html
- Azure Face ข้อจำกัดและความแม่นยำ: https://learn.microsoft.com/en-us/azure/ai-foundry/responsible-ai/face/characteristics-and-limitations?view=foundry-classic
- Azure Face Verify: https://learn.microsoft.com/en-us/rest/api/face/face-recognition-operations/verify-face-to-face?view=rest-face-v1.2
- ETDA มาตรฐานการพิสูจน์ตัวตน (Rev-2569): https://www.etda.or.th/getattachment/Regulator/DigitalID/law/ETS-DID-Part2-IdentityProofing_(Rev-2569)_V01-15F.pdf.aspx?lang=th-TH
- ETDA ขมธอ. 29 เล่ม 2-2565 การรู้จำใบหน้าสำหรับการพิสูจน์และยืนยันตัวตน: https://www.etda.or.th/getattachment/b9eb7a7e-6ee5-47f2-abf8-7c6de351c476/%E0%B8%82%E0%B8%A1%E0%B8%98%E0%B8%AD-29-%E0%B9%80%E0%B8%A5%E0%B8%A1-2-2565.aspx
- ฝ่ามือแบบไม่สัมผัสด้วยมือถือ: https://arxiv.org/pdf/2401.08111
- ระบบฝ่ามือแบบไม่สัมผัส 75 ppi: https://www.intechopen.com/chapters/72616
- Innovatrics contactless palm: https://www.innovatrics.com/contactless-palm-recognition/

**ข้อมูลจากโปรเจกต์**
- ขนาดภาพที่บันทึก: `build/quality-baseline-20261109/baseline.json`
- landmark มือสำหรับคำนวณ ppi: `build/quality-baseline-20261109/baseline/hand_captures/*.quality.json`
- ครอปใบหน้า: `app/src/main/java/com/example/facehandscanner/camera/FaceCropRules.kt`
