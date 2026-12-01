# แอปเด้งระหว่างเริ่มสแกนมือ 3 พฤศจิกายน 2026

## หลักฐาน

- คลิป 33ed6b20 ยาว 44.10 วินาที และ log 17:57–17:58: รอบแรกมือขวาบันทึกคู่สำเร็จ 17:58:12 เป็น right_eb780fe5-166d-42b8-a3b6-e7cfc6352fa1 ภาพมือ 982×1222 ฝ่ามือ 813×920; หลังเปิดสแกนมืออีกรอบเกิด native crash
- 17:58:28.490: SIGBUS / BUS_ADRERR ใน thread HandVerificationAux (ชื่อใน crash ถูกตัดเป็น HandVerificatio), ABI arm/32 บิต backtrace ผ่าน MediaPipe Graph.nativeStartRunningGraph และ HandDetector initialization
- ก่อน crash มี IMAGE-mode model initialization สอง thread เริ่มแทบพร้อมกัน 17:58:28.312 และ .313
- Crash buffer เก็บไว้ build/hand-native-crash-20261103/crash-buffer.txt มี SIGABRT destroyed mutex เก่าเวลา 17:38:52 ด้วย แยกจาก SIGBUS รอบนี้ ห้ามสรุปว่าแก้ SIGABRT เก่าแล้ว
- ไม่พบ ENOSPC, OutOfMemoryError หรือ Java fatal exception ใน log ที่แนบรอบนี้ การไม่มีข้อความเหล่านี้ไม่ตัดสาเหตุด้าน resource/native memory ทิ้ง และ backtrace ยังไม่ชี้ native function ที่ผิดพลาดแน่นอนใน library ที่ stripped symbols

## พื้นที่และ RAM ที่อ่านจริงก่อนอัปเดต

- /data ขนาด 52G ใช้ 51G ว่าง 942M ประมาณ 99% เต็ม จึงมีเหตุให้ระบบเตือนพื้นที่ต่ำ พื้นที่ว่างนี้ไม่ใช่ RAM
- MemTotal 2838688 kB (ประมาณ 2.71 GiB), MemAvailable ขณะอ่าน 866880 kB; ค่านี้เป็น snapshot หลัง crash ไม่ใช่ peak ระหว่างล้ม
- app private files 40235 KiB, cache 9331 KiB, code_cache 4 KiB รวมประมาณ 48.4 MiB ไม่รวม APK/ART/native install overhead
- hand_capture_diagnostic ประมาณ 5.8 MiB, face captures 31.1 MiB, hand captures 2.34 MiB; one-shot hand_encoded_failure มีเพียงโฟลเดอร์/marker ไม่มี failed JPEG เพราะรอบนี้บันทึกผ่านก่อน crash
- ตัวเลขนี้ยังอธิบายพื้นที่หายหลาย GB ในอดีตไม่ได้ ไม่มีการลบข้อมูลหรือ clear app data

## ชุดลดจุดเสี่ยง

- นโยบายเดิมดู CPU count, Java max heap และ isLowRamDevice แต่ไม่ได้ดู physical RAM/32-bit address space ทำให้เครื่องนี้สร้าง optional auxiliary native model ตัวที่สาม
- เพิ่ม HandVerificationPolicy: parallel ต้อง 64-bit, physical RAM อย่างน้อย 4 GiB, heap อย่างน้อย 256 MiB, CPU อย่างน้อย 4, ไม่ใช่ low-RAM device; หากอ่าน RAM ไม่ได้ใช้ serial
- บนเครื่องนี้ใช้ serial verification ไม่มี auxiliary model/worker; ยังคงตรวจท่า ข้างมือ คุณภาพ ค้นหา 4 พื้นที่ และตรวจหมุนเหมือนเดิม อาจใช้เวลาตรวจหลังถ่ายเพิ่มขึ้น
- โหลด guide และ verification ตามลำดับ ให้ IMAGE หลักสำเร็จก่อนเริ่ม optional auxiliary บนเครื่องที่เข้าเกณฑ์ หากโหลด verification ไม่สำเร็จจะไม่รายงาน startup ready
- เป็น mitigation ของเส้นทางที่พบ crash ไม่ใช่หลักฐานว่าระบุ root cause ของ SIGBUS ได้แน่นอน
- สำรอง HandDetectionCore เดิมที่ rollback/before-hand-native-startup-20261103/

## การตรวจสอบ

- 408 JVM tests / 0 failures รวม 3 tests ใหม่ของเงื่อนไข 32-bit, physical RAM, unknown RAM และเงื่อนไข parallel; Debug APK/Release Kotlin/Android test APK build ผ่าน
- เพิ่ม HandNativeStartupDeviceTest เปิด–ปิด core/native models 3 รอบและรอ cleanup แต่ละรอบเพื่อทดสอบบนมือถือ (แยกจากการยืนยัน Activity/camera navigation จริง)
- พยายามติดตั้ง main APK แบบ update หลังต่อสายกลับแล้ว แต่ระบบรายงาน INSTALL_FAILED_INSUFFICIENT_STORAGE จึงยังไม่ได้ติดตั้งชุดแก้ และยังไม่ได้รัน HandNativeStartupDeviceTest บน implementation ใหม่ ห้ามรายงานว่าแก้ crash สำเร็จหรือเปิด–ปิดโมเดลบนเครื่องนี้ผ่านแล้ว

## หลังผู้ใช้เคลียร์พื้นที่และต่อ USB กลับ

- อ่านพื้นที่ก่อนอัปเดตได้ 1.7G ติดตั้ง main APK และ Android test APK แบบ update สำเร็จ คงข้อมูลเดิม
- HandNativeStartupDeviceTest รายงาน OK (1 test), 4.194 วินาที ภายในทดสอบ initialize/prepare/close/drain 3 รอบ โดยไม่ crash
- Log HandModelPolicy ของทั้งสามรอบยืนยัน is64Bit=false, physicalRam=2906816512, parallel=false, startup=sequential จึงใช้ implementation ใหม่และไม่สร้าง auxiliary graph ตามที่ต้องการ
- ผลนี้ยืนยันการเปิด–ปิดโมเดลใน test ไม่ใช่การรับรองว่าการเข้าออกหน้ากล้องจริงทุกกรณีหรือ SIGABRT เก่าหายแล้ว
- รัน HandEdgeQualityReplayDeviceTest#fullPipelineOnArchivedOriginal บน serial implementation ใหม่ ได้ OK (1 test), 13.751 วินาที ภาพเดิมผ่านตรวจเต็มและ JPEG หลังครอป เวลาเป็น test ไม่ใช่เวลา capture จริง
- อ่านพื้นที่หลังอัปเดตและทดสอบยังได้ 1.7G เปิด one-shot hand_encoded_failure ใหม่เพราะ marker เดิมหมดอายุระหว่างเคลียร์พื้นที่; รอบหน้าตรวจหน้ากล้องจริงด้วยมือขวา 1 รูปแล้วออก–เข้า scanner ซ้ำ 3 รอบพร้อมคลิป/Logcat

## คลิปกล้องจริงหลังแก้ c3a09543 (ไม่มี log แนบ)

- คลิป 145.41 วินาที ช่วง 20:03–20:05 แสดงกลับเข้า scanner หลายรอบและแสดงภาพมือขวาที่บันทึกสำเร็จหลายครั้ง ไม่เห็นแอปหลุดสู่ home/crash ระหว่างช่วงที่บันทึก ต่างจากคลิป SIGBUS ก่อนหน้า
- ยังมีผลปฏิเสธบางภาพด้วยข้อความภาพถ่ายจริง: รายละเอียดลายฝ่ามือไม่พอ และผู้ใช้ retry แล้วบันทึกได้ เป็น palm-detail gate คนละเหตุผลกับ encoded finger-edge failure เดิม ไม่ใช้คลิปอย่างเดียวตัดสินว่าภาพเบลอจริงหรือ metric ผิด
- คลิปมีความเพียงพอสำหรับยืนยันการใช้งาน/navigation ในช่วงนี้ ไม่ต้องถ่ายซ้ำเพียงเพราะไม่ได้แนบ log แต่ไม่ใช่หลักฐานว่าทุก native crash หายแล้ว
- ลองอ่าน buffered logs เฉพาะ HandCapture/HandModelPolicy/HandImageQuality/HandSavedCheck/HandEncodedEvidence ช่วง 20:03–20:06 จากมือถือที่ต่ออยู่ ไม่พบรายการช่วงนี้ จึงไม่อ้างค่า quality metric/เวลา process ภายในจากคลิป
- ภาพหลักฐานแยกสองช่วงอยู่ build/hand-navigation-review-20261103/contact.png และ tail.png (ต้องดูทั้งสองภาพเพื่อครอบคลุมคลิปทั้งหมด)
