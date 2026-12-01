# ปรับฝ่ามือตามข้อกำหนดรอบใหม่ — 6 พฤศจิกายน 2026

ผู้ใช้ให้เลือกค่าที่เหมาะสมและใช้ง่ายจากการค้นข้อมูล ไม่ต้องรอให้ผู้ใช้เลือก 15/17/30 เอง การตัดสินใจต่อไปนี้เป็นค่าเริ่มต้นทางวิศวกรรมสำหรับแอปจับภาพ ไม่ใช่มาตรฐานสากลหรือการรับรอง matching ยืนยันบุคคล

## ข้อมูลอ้างอิงและเหตุผล

- Google Hand Landmarker แสดงผล landmarks ในภาพและ world coordinates และ handedness ไม่ได้ระบุ tolerance องศาเฉพาะงาน palmprint ของแอปนี้: https://developers.google.com/edge/mediapipe/solutions/vision/hand_landmarker
- งาน Mobile Contactless Palmprint Recognition: Use of Multiscale, Multimodel Embeddings อธิบาย pose/contrast/occlusion และคุณภาพเป็นหลายปัจจัย ไม่ใช่มุมเดียวที่รับรองภาพทุกเครื่อง: https://arxiv.org/html/2401.08111v1 (ส่วน II-F และ IV)
- งาน Smart touchless palm sensing via palm adjustment and dynamic registration แสดงปัญหา pose/ระยะ/คุณภาพและการจัด ROI แต่ใช้ infrared imaging จึงไม่ยก performance หรือ tolerance มาอ้างกับกล้องมือถือของเรา: https://pmc.ncbi.nlm.nih.gov/articles/PMC11937390/
- ไม่พบหลักฐานในแหล่งที่ตรวจว่ามุมมือ 15–30° และนิ้วงอ 10–15° ในภาพ Google AI เป็นค่าที่ใช้ได้กับทุกโมเดล จึงไม่เรียกตัวเลขดังกล่าวว่ามาตรฐาน

## สิ่งที่แก้

### จังหวะถ่าย

- หลัง AF เริ่มค้างนิ่ง 2,000 ms จากเวลา observations ของภาพที่สดและผ่านท่า/มุม/ข้าง/ตำแหน่งแล้ว
- เฟรมซ้ำ/ลำดับย้อนหลังและ callback delay ไม่เพิ่มเวลาค้าง
- วัดการขยับกับตำแหน่งต้น hold ไม่ใช่เทียบเพียงเฟรมก่อนหน้า จึงกันการเลื่อนทีละน้อยจนไกลจากจุดเริ่ม
- ขยับเกินเกณฑ์เดิม เปลี่ยนข้าง/ขนาดภาพ ท่าผิด มือหาย stale หรือเว้น observations นาน ต้องเริ่มใหม่
- ข้อความค้างนิ่งอีก 2/1 วินาทีและ progress อิง hold จริง เริ่มที่ 0; ครบแล้วอนุญาต shutter ด้วยเฟรมล่าสุดที่ยังสด ไม่ย้อนใช้ภาพเก่าหรือจับภาพที่วินาที 2 โดยไม่ดูสภาพล่าสุด
- Post-AF timeout เปลี่ยนเป็น hold duration + 5 วินาที (รวม 7 วินาที) เพื่อให้มีเวลาจัดท่าพร้อม hold ใหม่โดยไม่ค้างรอไม่สิ้นสุด
- เพิ่ม HandCaptureHold log สำหรับ requiredMs/progress/ready/side/imageAtMs

### มือเอียง

- เลือก total estimated palm tilt <=30° เป็นค่าเริ่มต้นทดลอง ภายในช่วงที่ผู้ใช้ให้ ลดการติดคำแนะนำมุมในกล้องจริงที่ก่อนหน้าแสดงประมาณ 18–24°
- ยังใช้มุมรวมจาก normal ของฝ่ามือ ไม่แยก pitch/yaw แล้วอนุญาตสองแกนรวมเกิน 30°; unknown/invalid ไม่ผ่าน
- เป็นค่าประเมินจากโมเดล ไม่ใช่มุมกายภาพที่สอบเทียบ และยังต้องผ่านรายละเอียด/แสง/ภาพจริง/JPEG ของตัวเอง

### นิ้วงอเล็กน้อยตามธรรมชาติ

- คงกฎเหยียดเดิมสำหรับกรณีที่โมเดลยืนยันชัด รวมถึงแยกร่องนิ้ว นิ้วโป้ง และปฏิเสธกำมือ
- เพิ่มทางยืนยันเฉพาะหนึ่ง PIP ที่โมเดลประเมิน borderline 135..<140° (เดิมต้อง >=140°) เมื่อ DIP ทุกนิ้วยัง >=125° และไม่พบ FingerState.BENT
- ต้องมีหลักฐานภาพแยกต่างหาก: ระยะ MCP–TIP / ผลรวมความยาวแต่ละท่อนนิ้ว >=0.90 ทุกนิ้ว พร้อมช่องว่างนิ้วในภาพ/world และนิ้วโป้งผ่านเดิม
- หลักฐานตั้งต้นคือ log ภาพจริงที่ถูกปฏิเสธเพราะหนึ่ง PIP=138.9097° ขณะนิ้วอื่นตรง การขยาย 5° เป็น buffer ของค่าที่โมเดลประเมิน ไม่เรียกเป็นการอนุญาตงอจริง 15°; ไม่แปลง 10–15° ในภาพเป็นมุมภายในข้อนิ้วโดยตรง
- หลายนิ้ว borderline, ข้อพับชัด, นิ้วโป้งพับ, ร่องนิ้วชิด/หาย หรือไม่มีหลักฐาน image-extension ไม่ถูก rescue
- ใช้ HandPoseRules ร่วมทั้ง preview, original และ encoded JPEG ไม่ใช้ผล preview อนุมัติภาพอื่น

### เครื่องประดับ/รอยผิว

ไม่เพิ่มตัวปฏิเสธเพราะมีแหวน นาฬิกา รอยแผล หรือรอยสักเพียงอย่างเดียว โค้ดเดิมประเมินตำแหน่ง ภาพครบ แสงและรายละเอียดภาพอยู่แล้ว การมีสิ่งเหล่านี้ยังไม่รับประกันผ่านหากบังรายละเอียดหรือภาพไม่มีคุณภาพ และยังไม่มีการเพิ่มโมเดลจำแนกรอยแผล/รอยสัก

## การตรวจสอบ

- เพิ่ม/ปรับ tests สำหรับ hold 2 วินาที, drift, duplicate, stale, frame gap, side/geometry reset, เวลา callback, 30° boundary และมุมรวม, recorded borderline joint กับข้อปฏิเสธนิ้วพับ/นิ้วโป้ง/ช่องว่าง
- มี test เรียก HandPoseRules.classify เต็มด้วย world/image landmarks แบบควบคุม เพื่อยืนยันว่าทางใหม่ถูกใช้จริง และภาพฉายนิ้วตรงไม่ช่วยโลกจำลองที่นิ้วพับกลับโคน
- สำรองก่อนแก้ที่ rollback/before-hand-hold-policy-20261106/; ไม่มีการเปลี่ยนโค้ดใบหน้าหรือเพิ่มโมเดล
- ต้องทดสอบกล้องสดบนเครื่องจริงก่อนรายงานว่าค่าใหม่ใช้ง่าย/แม่นยำแล้วทุกกรณี

## ผลตรวจและติดตั้ง

- JVM tests 417 ข้อ / 0 failures; Debug main APK, Android test APK และ Release Kotlin คอมไพล์ผ่าน
- ปรับ test ข้อความแจ้งองศาจากกรณี 18.5 เกิน 17 เป็น 31.5 เกิน 30 ให้ตรง policy ใหม่ ข้อปฏิเสธ invalid/multiple/back/fist ยังคงทดสอบอยู่
- ติดตั้ง main/test APK บน Xiaomi M2006C3MT แบบ install -r สำเร็จ คงข้อมูลเดิม พื้นที่ก่อนอัปเดต 3.4G
- HandEdgeQualityReplayDeviceTest รายงาน OK (3 tests), 15.633 วินาที: archived quality + negative controls (รวม blur เฉพาะนิ้ว), crop invariance และ full pipeline + encoded JPEG ผ่าน เวลานี้ไม่ใช่เวลา capture จริง
- ผล replay เก็บ build/hand-policy-20261106/quality-replay.json และ full-pipeline.json; เปิด one-shot rejected encoded JPEG ใหม่ อายุ 30 นาที เฉพาะหาก production ปฏิเสธคุณภาพ JPEG
- ยังไม่ทดสอบหน้ากล้องสด/countdown บนชุดนี้ รอบแรกขอซ้าย 1 รูป ขวา 1 รูป และขยับมือระหว่างนับ 1 รอบเพื่อยืนยัน reset พร้อมคลิป/Logcat เดิม ไม่ถือว่า unit tests ยืนยัน usability ของทุกคน

## กล้องจริงรอบ 87297da4 / log 13:41–13:42

- มือซ้ายผ่านครั้งแรก: hold source timestamps 2220726948 → 2220729239 = 2291 ms; progress 0/.3055/.5965/.8685/1 แล้วจึง shutter 13:41:06.913; original/JPEG ขอบผ่าน 4/4, LEFT ตรงกัน และบันทึกคู่ left_baf1024f-c473-4579-9a15-f4a76f310b83 สำเร็จ 13:41:18.052 (shutter ถึงบันทึก 11.139 วินาที)
- มือขวาผ่านครั้งแรก: hold 2220766054 → 2220768366 = 2312 ms; original/JPEG ขอบผ่าน 4/4, RIGHT ตรงกัน บันทึกคู่ right_74910cca-9acd-439f-8716-7911f5d14a0b 13:41:56.668 (shutter 13:41:46.140 ถึงบันทึก 10.528 วินาที)
- เคสขยับ: hold 2220799264 → 2220801447 = 2183 ms; progress เพิ่มต่อเนื่อง 0/.2805/.5435/.8075/1 ไม่มี record กลับศูนย์กลางรอบ แล้ว shutter 13:42:19.111; original IMAGE_UNCLEAR ขอบผ่าน 0/4 กว้าง 7–11 แรงขอบ 4.63–9.07 จึงปฏิเสธก่อนบันทึก ไม่ใช่ false accept
- คลิปมีการเปลี่ยนตำแหน่ง/ท่ามือเล็กน้อยใกล้ช่วงท้าย hold และถ่าย ไม่ยืนยันว่ามากกว่า motion bounds เดิมจาก screen recording เพียงอย่างเดียว ต้องแยกการยอม jitter ภายในเกณฑ์และข้อจำกัด latency ของ observations ออกจากข้อผิดพลาด reset ไม่กล่าวว่าผู้ใช้ขยับหลัง shutter แน่นอน
- ดังนั้นรอบนี้ยืนยัน hold >=2 s + บันทึกซ้าย/ขวา และการกันภาพไม่ชัด แต่ยังไม่ยืนยันการ reset เมื่อขยับเกินเกณฑ์กลาง hold บนกล้องจริง ต้องทดสอบเฉพาะจุดโดยเลื่อนมือชัดเจนขณะเพิ่งเริ่มขึ้น 2 วินาที แล้วกลับค้างใหม่ ไม่ต้องถ่ายซ้าย/ขวาปกติซ้ำเพื่อเหตุนี้
- Log ใช้ estimated_total_tilt_30_trial_v2/maxEstimatedDegrees=30.0 จริง ไม่พบ native crash ใหม่ใน log นี้ Header beginning of crash ไม่ใช่ crash event
- ไม่พบ naturalFingerConfirmed=true จึงยังไม่ถือว่าทางนิ้ว borderline ใหม่ถูกยืนยันด้วยเคสกล้องจริงรอบนี้ (unit classifier/negative tests ผ่านแล้วตามหัวข้อก่อนหน้า)
- รอบนี้ไม่เปลี่ยน threshold จากผลทดสอบ หลักฐานภาพที่ build/hand-hold-live-20261106/; ต้องดู contact.png และภาพช่วงท้ายเพื่อครอบคลุมคลิปทั้งหมด

## ยืนยันการ reset กล้องจริง bc7307c2 / 14:06–14:07

- คลิป 95.72 วินาทีแสดงเลื่อนมือระหว่างรอนับและ UI กลับข้อความค้าง 2 วินาที Log ยืนยัน reset ภายในรอบ เช่น 14:06:38.704 progress=.373 → 14:06:39.523 progress=0 และ 14:07:15.131 progress=.8465 → 14:07:15.707 progress=0 ไม่ใช่เพียงเริ่ม capture session ใหม่
- หลัง reset ที่ 14:07:15.707 (imageAt=2222298019) เพิ่ม .288/.549/.808/1 จึง shutter 14:07:17.796 (imageAt=2222300158) = source hold 2139 ms ไม่ใช้เวลาที่สะสมก่อนขยับมาอนุญาตถ่าย
- จึงผ่านการยืนยัน requirement ค้าง 2 วินาทีและเริ่มใหม่เมื่อขยับในเคสกล้องจริงนี้ ไม่ต้องขอผู้ใช้ถ่ายการ reset ซ้ำเพื่อเหตุเดิม
- มี shutters 4 ครั้ง (14:06:16.674, 14:07:01.559, 14:07:17.796, 14:07:31.332) รอบนี้ไม่พบการบันทึกสำเร็จ: 3 ภาพต้นฉบับไม่ผ่านคุณภาพ (palm detail/edge), อีกครั้ง original ผ่าน 3 นิ้วแต่ JPEG ผ่าน 1 นิ้ว จึงถูกปฏิเสธก่อน commit ไม่ใช้ผลเหล่านี้ล้มผลค้าง/รีเซ็ตที่ยืนยันแล้ว และไม่สรุปว่าเป็น false rejection หรือเกิด motion blur ทั้งหมดโดยไม่มี JPEG จริง
- ไม่พบ HandEncodedEvidence ใน log นี้ จึงยังไม่มีหลักฐานจาก one-shot recorder ของ JPEG ที่ไม่ผ่านรอบนี้ ไม่อ้างว่ามีไฟล์แล้วจากการที่เคยเปิด marker ไว้
- ไม่เปลี่ยนเกณฑ์ความชัดในรอบตรวจคลิปนี้ ข้อมูลทั้งหมดนี้มาจาก log + คลิปที่ผู้ใช้แนบ ไม่ได้รันหรือแก้แอปเพิ่ม หลักฐานภาพ build/hand-reset-live-20261106/

## แก้การถ่ายระหว่างขยับช้า (หลังผู้ใช้ทักคลิป bc7307c2)

ผล reset บางช่วงด้านบนยืนยันได้เฉพาะการเริ่มนับใหม่ในช่วงนั้น ไม่ยืนยันว่าเคลื่อนไหวต่อเนื่องทุกแบบจะกัน shutter ได้ ผู้ใช้สังเกตถูกต้องว่ายังขยับช้าอยู่แต่แอปถ่ายแล้วค่อยปฏิเสธภาพ จึงต้องแก้ก่อน shutter ด้วย

- เพิ่ม HandPreviewMotionSampler อ่าน TextureView ลง Bitmap ที่ใช้ซ้ำ 96×128 ประมาณทุก 100 ms เฉพาะช่วง post-AF hold แยกจาก worker โมเดลที่ใช้เวลาประมาณครึ่งวินาที ไม่มีโมเดลเพิ่มหรือ full-resolution bitmap อีกชุด
- HandPreviewMotionGate เทียบพื้นที่กลางภาพ 70%×80% ทั้งเฟรมก่อนหน้าและภาพต้น hold ชดเชยความสว่างเฉลี่ยเพื่อลดการ reset จาก AE อย่างเดียว ค่าทดลอง: residual >=8/255 ใน >=2% ของพื้นที่เทียบเฟรมก่อนหน้า หรือ >=2.5% เทียบต้น hold ถือว่าขยับ
- ต้องมี texture timestamp ใหม่จึงเพิ่ม hold; ภาพแบน/อ่านไม่ได้/เว้นช่วงเกิน 300 ms เริ่มใหม่ ไม่อนุญาต shutter ด้วยตัวอย่างอายุเกิน 200 ms
- ขยับแล้วถอน focus permission และ hold ของ landmarks ทันที ไม่ใช้ผลโมเดลที่เริ่มประมวลผลก่อนเวลาขยับล่าสุด; ต้องผ่านทั้ง pixel hold และ landmark hold ครบ 2 วินาที
- อ่านภาพเล็กซ้ำใน takeVerifiedPicture ก่อนคำสั่งถ่าย และตรวจ permission/อายุผลโมเดลซ้ำหลัง readback
- Landmark gate เพิ่มจุดปลายนิ้วทั้งห้า ลดระยะขยับเทียบภาพต้น hold จาก 6% เป็น 2% ของแกนภาพ และ span change จาก 10% เป็น 3% ค่าทั้งหมดเป็น tolerance ภาพทดลอง ไม่ใช่ความนิ่งสมบูรณ์หรือมุมที่สอบเทียบ
- คงการตรวจ original/JPEG ทุกข้อไว้ เพราะยังมีช่วงเวลาระหว่างคำสั่งถ่ายกับ exposure ที่ผู้ใช้ขยับได้
- เพิ่ม unit tests ภาพนิ่ง/ขยับช้า/ย้อนกลับ/หยุดแล้วค้างใหม่/ขยับก่อน shutter/texture ค้าง/AE/ภาพใช้ไม่ได้ รวมทั้งเลื่อน 5 px ต่อ 500 ms และขยับเฉพาะปลายนิ้ว: JVM รวม 425 เคสผ่าน; Debug, Release Kotlin และ AndroidTest compile ผ่าน
- ทดสอบภาพจริงเดิมบนมือถือผ่าน 3 เคส (quality + negative controls, crop, full pipeline original และ JPEG) ยังต้องยืนยันการใช้มือจริงหลังชุดแก้ ไม่ถือว่าจบจากผล synthetic tests
- Backup ก่อนแก้: rollback/before-hand-fast-motion-20261106/
- HandPreviewMotionDeviceTest ผ่านบนเครื่องจริง `OK (1 test)`, 7.316 s: วาดภาพบน TextureView จริงให้ sampler อ่าน พบ HOLDING → STILL หลังครบเวลา, เปลี่ยนภาพแล้ว MOVING ทันที, หยุดส่ง frame แล้ว UNAVAILABLE ไม่มี shutter permission; readMs ที่ log แสดง 4–14 ms สำหรับภาพทดสอบนี้ ไม่ใช่ benchmark กล้องจริง
- ตัวทดสอบเปิด MainActivity ผ่าน instrumentation shell เนื่องจากการเปิด Activity จาก background บนเครื่องนี้ไม่ resume; การรันสองครั้งแรกหยุดก่อนถึงขั้นอ่าน texture จึงไม่ถือเป็นผลของ motion detector
- อัปเดต APK บนมือถือด้วย install -r สำเร็จ ไม่ล้างข้อมูล/ภาพเดิม; ยังต้องคลิปมือจริงสองช่วง: เลื่อนช้าต่อเนื่องต้องไม่ถ่าย แล้วหยุดค้างใหม่จนถ่ายได้

## ผลกล้องจริงหลัง fast motion gate: คลิป 586cc37e / log 15:17:59–15:18:53

- ตรวจคลิป 51.85 วินาทีทั้งช่วงต้นและท้าย (contact sheet ทุก 3 s และภาพทุก 0.5 s ช่วงท้าย) เทียบ Logcat ที่ผู้ใช้ส่ง attachment 0288725d ไม่มี stage=shutter หรือคำสั่งเริ่มถ่ายภาพจริง จึงไม่มีภาพบันทึกให้ยืนยันในรอบนี้
- ตัวตรวจ pixel ติด MOVING ซ้ำ ๆ แม้ช่วงที่ผู้ใช้พยายามค้างมือและมีเพียงการเปลี่ยนตำแหน่งเล็กน้อยในคลิป UI ยังกลับข้อความค้าง 2 วินาที ไม่พบ state=STILL หรือ HandCaptureHold ที่เริ่มเดินได้ จึงยังไม่ผ่าน usability ของการหยุดมือแล้วถ่าย
- มีช่วงที่กฎเดิมผ่านครบมือเดียว RIGHT/PALM/OPEN, placement INSIDE และ tilt ผ่าน เช่น 15:18:24.610 มุมประมาณ 20.47° และ 15:18:25.345 ประมาณ 21.21° แต่ fast veto ยังปฏิเสธ แยกจากปัญหานิ้ว/มุม/ข้าง/ขอบภาพ
- ตัวอย่าง 15:18:25.213 pixel HOLDING progress=.0535 แล้ว 15:18:25.341 MOVING changed=.0262; ช่วง 15:18:36.745 เดิน .101 แล้ว 15:18:36.852 MOVING ไม่สะสมครบสองวินาทีได้
- ผลนี้ยืนยันเฉพาะไม่ถ่ายระหว่างการเคลื่อนไหวที่ทดสอบ ไม่ถือว่าแก้เสร็จ เพราะ stationary acceptance ยังไม่สำเร็จ ค่าทดลอง residual 8 / changed 2% ไวเกินไปสำหรับการใช้งานคลิปนี้; ภาพในพื้นที่กลางยังรวม background และไม่แยก noise/การเปลี่ยนแสงเชิงพื้นที่จากการเลื่อนมือ จึงไม่สรุปว่าผู้ใช้ขยับแรงตลอดคลิป หรือว่าทุก reset เป็น sensor noise
- readMs ที่ log เห็นส่วนมากประมาณ 4–16 ms บางตัวอย่าง 23 ms; ไม่ใช่หลักฐานว่าตัวอ่านภาพช้ามากจนหยุดนับเองทั้งหมด
- ไม่พบ Fatal signal/FATAL EXCEPTION ใหม่ใน log ที่แนบ คำว่า beginning of crash และ PROCESS ENDED อย่างเดียวไม่พิสูจน์ crash
- สิ่งที่ต้องปรับต่อคือ tolerance ความนิ่งให้ยอม jitter ตามธรรมชาติและตรวจเฉพาะการเคลื่อนของมือได้เหมาะสม พร้อมคง final shutter veto และตรวจ original/JPEG เดิมไว้ ไม่เพิ่มการผ่อนกฎความคมเพื่อให้ภาพที่ขยับผ่าน
- รอบตรวจหลักฐานนี้ยังไม่เปลี่ยนโค้ดหรือ thresholds หลักฐานที่ build/hand-fast-motion-live-20261106/

## ปรับโค้ดรับ noise/jitter ระหว่างถอด USB (ยังไม่ยืนยันผล)

- Backup: rollback/before-hand-motion-noise-tolerance-20261106/
- แทนเกณฑ์จำนวน raw pixels เปลี่ยน >=2% ด้วยภาพ luminance ที่กรอง 3×3 แบบน้ำหนัก 1–2–1 แล้ววัด residual เฉพาะขอบภาพที่มี gradient >=10; fit gain .75–1.33 และ bias เพื่อชดเชยการเปลี่ยน exposure/contrast โดยรวม
- เปรียบเทียบทั้งภาพก่อนหน้าและต้น hold เช่นเดิม รวมคะแนนขอบทั้งพื้นที่กับคะแนน tile 16×16 ที่สูงอันดับสอง (ต้องมีขอบอย่างน้อย 12 จุดต่อ tile) เพื่อลดผลจุดรบกวนโดด ๆ และลดการกลบการเคลื่อนในพื้นที่เล็กด้วย background จำนวนมาก
- ค่าทดลอง motionScore >=1.1 เทียบภาพก่อนหน้า หรือ anchorMotionScore >=1.0 เทียบต้น hold ทำให้เริ่มใหม่ เป็นคะแนนการเปลี่ยนภาพหารด้วยความแรงขอบ ไม่ใช่จำนวนพิกเซลเคลื่อนจริง ไม่ใช่ระยะทางที่สอบเทียบ และยังไม่อ้างว่าเป็น palm ROI/optical flow
- คง fresh frame timestamp, frame gap, hold 2 s, landmark gate, final shutter veto และ original/JPEG validation เดิม; ถ้าหาขอบที่ใช้ประเมินไม่ได้จะไม่อนุญาตถ่าย
- เพิ่ม profile=edge_noise_tolerant_v2/motionScore/anchorMotionScore ใน HandPreviewMotion log; เมื่ออ่านความนิ่งไม่ได้ UI บอกกำลังตรวจแทนกล่าวว่ามือขยับแน่นอน
- เพิ่ม tests สำหรับ jitter + noise + contrast, noise ที่ทำให้กฎเดิม reset ซ้ำ และวัตถุ contrast ต่ำเลื่อนสะสม พร้อมปรับ fixture การขยับก่อน shutter ให้แยกการขยับชัดจาก jitter ที่ตั้งใจยอมรับ
- คำสั่ง Gradle แรกไม่เริ่มทำงาน หลังชี้แจงขอบเขต offline unit tests บนคอมและได้รับสิทธิ์รันแล้ว ตรวจเฉพาะ HandPreviewMotionGateTest ผ่าน 9 เคส รวม noise/jitter ที่ยอมให้ผ่าน, drift/backtracking ที่ต้องรีเซ็ต, ขยับก่อน shutter, freshness/frozen frame, exposure และ invalid input
- ยังไม่เชื่อมต่อ/ติดตั้งมือถือระหว่างผู้ใช้ถอด USB ผล device ก่อนหน้าเป็นของเวอร์ชันก่อนแก้รอบนี้; synthetic fixture ไม่แทนกล้องจริงและไม่ใช้คลิปที่บีบอัดแล้วอ้างเป็น raw TextureView calibration
- Full verification รอบนี้: `:app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:compileReleaseKotlin` แบบ offline ผ่าน (`BUILD SUCCESSFUL in 27s`); JVM 428 tests, failures=0, errors=0; APK พร้อมที่ app/build/outputs/apk/debug/app-debug.apk ยังไม่ติดตั้งรุ่นนี้ลงมือถือ
- หลังผู้ใช้ต่อ USB กลับ: ติดตั้ง main APK และ AndroidTest APK ด้วย install -r สำเร็จบน TCW489VSV8IR6X6H แล้ว รัน HandPreviewMotionDeviceTest ด้วยเกณฑ์ edge_noise_tolerant_v2 ผ่าน `OK (1 test)` ใน 7.426 s และเปิด MainActivity พร้อมใช้งาน ผลนี้ทดสอบ texture ที่วาดขึ้นจริง ไม่ใช่การยืนยันการค้างมือผ่านจากกล้องจริง; รอคลิปทดสอบมือเลื่อนช้าและหยุดค้างหลังอัปเดต

## ผู้ใช้ขอย้อนชุดห้ามถ่ายระหว่างขยับมือ (หลังคลิป 75cee2f2)

- ผู้ใช้แจ้งว่าค้างนิ่งยากและเมื่อย ขอหยุดปรับเกณฑ์นี้และกลับก่อนเริ่มทำ fast motion veto จึงไม่วิเคราะห์คลิปต่อเพื่อปรับ threshold เพิ่ม
- คืน HandCameraPreview.kt, HandCaptureMotionGate.kt และ HandCaptureMotionGateTest.kt จาก rollback/before-hand-fast-motion-20261106/ โดยตรวจ hash ของ source สองไฟล์ตรงกับสำรอง
- เอา HandPreviewMotionGate, HandPreviewMotionSampler และ unit/device tests ที่เพิ่มเฉพาะระบบนี้ออกจาก app/src โดยย้ายเก็บใน rollback/before-user-revert-fast-motion-20261106/ พร้อมสำรอง source ก่อนคืน ไม่มี reference previewMotion/motionPump/HandPreviewMotion ใน source ที่ build แล้ว
- คืน palm landmarks 5 จุด/tolerance ตำแหน่ง 6%/span 10% ตามเดิมก่อนงานนี้ ยังคง hold 2 s จาก fresh observations หลัง AF, total estimated tilt 30°, natural finger policy และ original/JPEG validation เดิม ไม่เปลี่ยนใบหน้า
- Full offline verification ผ่าน (`BUILD SUCCESSFUL in 23s`): JVM 417 tests, failures=0, errors=0; Debug APK, AndroidTest APK และ Release Kotlin compile สำเร็จ จำนวน tests ลดลงเพราะคืน tests เดิมและนำ tests ของระบบที่ยกเลิกออก
- ติดตั้ง main APK รุ่นย้อนกลับด้วย install -r สำเร็จบน TCW489VSV8IR6X6H และเปิด MainActivity แล้ว ไม่ล้างข้อมูลหรือภาพเดิม

## เพิ่มหลักฐานภาพปฏิเสธโดยคงรุ่นความนิ่งที่ย้อนกลับ

- ดูรายละเอียดที่ HAND_REJECTION_EVIDENCE_2026-11-06.md: Debug เก็บ original PNG ก่อนครอปและ JPEG ที่ถูกปฏิเสธจริงพร้อม reason/landmarks/crop/hash ใน cache เฉพาะรอบที่เปิด marker, สูงสุด 4 เคส / 32 MiB รวม staging / อายุ 24 h (เก็บกวาดเมื่อใช้งาน recorder หรือเปิดหน้าสแกนมือ)
- ไม่เปลี่ยนเกณฑ์คุณภาพ/องศา/นิ้ว/ข้าง/ความนิ่ง และไม่มี fast motion veto กลับมา; HandCaptureMotionGate hash ยังตรงสำรองก่อนงาน fast motion
- JVM 417 tests ผ่าน; Debug/AndroidTest APK และ Release Kotlin compile ผ่าน; ทดสอบบนมือถือผ่าน 9 เคส แล้วทดสอบ retention รุ่นสุดท้ายเพิ่มอีกครั้งผ่าน
- ติดตั้งรุ่นสุดท้ายสำเร็จและยืนยัน arm quota=4 บน TCW489VSV8IR6X6H แล้ว รอคลิป+Logcat จากการถ่ายมือปกติซ้าย 2 / ขวา 2 ก่อนดึงหลักฐานที่เกิดจริง ไม่อ้างว่ามีภาพเก็บแล้วจาก marker

## แก้ quality ของ JPEG หลังพิสูจน์จาก cbca0abb

- ดู HAND_PAIRED_JPEG_QUALITY_2026-11-06.md: ใช้ geometry ของ verified source crop และ original sample step เพื่อวัดคุณภาพจากพิกเซล JPEG จริง พร้อม correspondence guard; pose/side/tilt/additional-hand checks ยังใช้ JPEG เองครบขั้น
- เก็บ reference ผูก SHA-256 กับ JPEG หลัง validation ผ่าน เพื่อให้การตรวจภาพบันทึกใหม่ใช้วิธีเดียวกัน; มี rollback/delete metadata พร้อมไฟล์คู่ ไม่มี reference ใส่ให้ภาพเก่าโดยคาดเดา
- JVM 417 tests ผ่าน; Debug/AndroidTest APK และ Release Kotlin compile ผ่าน; device tests 12 เคสผ่าน 29.26 s รวม full storage และ saved recheck ของเคสเดิมที่เคยตก พร้อม negative controls
- ติดตั้งรุ่นใหม่และเปิด MainActivity แล้ว arm การเก็บ PNG ยังปิด 0 ตามเดิม รอผลภาพถ่ายใหม่จากผู้ใช้ ไม่เพิ่มความเข้มของ motion gate และยังไม่ผ่อน original quality thresholds ของอีกสองเคสที่ต่างจาก JPEG failure

## ลดผลแสงและเงาต่อ palm detail

- หลังกล้องจริงยืนยัน JPEG ผ่านทั้งสองข้าง แต่ยังมี original palm-detail rejection: เพิ่ม `palm_detail_v4_illumination` หักความแปรปรวนของแสงเรียบแบบ centered x/y/x*y ออกจากตัวหาร normalized detail โดยคง Laplacian และ absolute floor 2.0 / relative threshold .0065
- ดู HAND_PALM_ILLUMINATION_2026-11-06.md; ไม่อ้างว่าสองภาพที่ตกในคลิป 7c544fa6 ผ่านแล้ว เพราะไม่มีต้นฉบับสองภาพนั้น และภาพที่ variance <2 ยังคงไม่ผ่าน
- JVM 423 tests ผ่าน, full Debug/AndroidTest/Release Kotlin build ผ่าน, device tests 14 เคสผ่าน 47.973 s รวม JPEG/storage/blur regressions
- ติดตั้งชุดแก้และเปิดแอปแล้ว เปิดเก็บเฉพาะ 96×96 measurement grid สูงสุด 4 เคส (ไม่เกินประมาณ .5 MB) ใน debug รอบนี้ โดยยังปิด full PNG recorder เพื่อลดการรอผล
- กล้องจริง 219a0374: LEFT ถ่าย 19:35:28.397 ผ่าน original/paired JPEG มือ/JPEG ฝ่ามือจน committed 19:35:37.235 โดย finger edges original และ JPEG ผ่าน 4/4, side ตรงกัน ไม่มี post-capture rejection; ยืนยันรุ่นใหม่ทำงานครบในรอบนี้ แต่ภาพนี้ raw score เดิมก็ผ่าน จึงไม่อ้างเป็น before/after proof ของสองภาพเก่าที่ไม่มี source
