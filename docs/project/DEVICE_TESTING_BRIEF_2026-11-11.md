# ศึกษาก่อนทำ: ทดสอบกับเครื่องอื่น และการรองรับเครื่อง 32 บิต (11 พ.ย. 2026)

เอกสารนี้ใช้คุยกับพี่ออฟก่อนเริ่มงาน ยังไม่ได้แก้โค้ด

## สิ่งที่รู้แล้ว (มีหลักฐาน)

- เครื่องทดสอบมีเครื่องเดียวคือ Redmi 9C (M2006C3MT) ใช้ชิป MediaTek MT6765 (ARMv8) แต่ Android 10 ที่ติดตั้งมาเป็น 32 บิต: `ro.product.cpu.abilist` = `armeabi-v7a,armeabi`, `uname -m` = `armv8l`, RAM 2.7 GB [WORK_LOG 10 พ.ย.](../WORK_LOG.md)
- แอปเช็ก 32/64 บิตและ RAM เองตอนเปิด แล้วจัดเครื่องเป็นระดับ LOW/MID/HIGH เครื่องนี้ได้ `tier=LOW is64Bit=false ramMb=2772`
- บนเว็บ ตรวจ 32/64 บิตจาก user agent ไม่ได้ เพราะ Chrome ย่อ user agent เป็น `Android 10; K` และไม่ส่ง Client Hints `architecture`/`bitness` uaparser.dev จึงได้ `cpu: {}` เหลือแค่ `navigator.platform` = `Linux armv8l`
- ตอนนี้คอมยังไม่มี emulator หรือ system image ติดตั้งไว้

## ทางเลือกในการทดสอบนอกจากเครื่องนี้

| ทางเลือก | ทดสอบอะไรได้ | ทดสอบอะไรไม่ได้ | ค่าใช้จ่าย | โอกาสช่วยงาน |
| --- | --- | --- | --- | --- |
| A. Emulator บนคอม (x86_64) | เส้นทางเครื่อง 64 บิต, การแบ่งระดับ MID/HIGH, RAM และขนาดจอหลายแบบ, ชุดเล่น JPEG ซ้ำ (ไม่ใช้กล้อง) | กล้องจริง (มีแค่ virtual scene หรือเว็บแคม), ความเร็วจริง, ชิป ARM | ดาวน์โหลด 1–2 GB, ฟรี | สูงสำหรับตรรกะและการไม่เด้ง แต่ต่ำสำหรับคุณภาพภาพและความเร็ว |
| B. ยืมมือถือจริง 64 บิต | ครบทุกอย่าง ทั้งกล้อง ความเร็ว และหน่วยความจำ | — | ต้องมีเครื่อง | สูงที่สุด |
| C. Firebase Test Lab (เครื่องจริงบนคลาวด์) | รันชุด instrumented test เดิม เช่นเล่น JPEG ซ้ำ บนหลายรุ่น และวัดเวลา หน่วยความจำ และการเด้ง | ถ่ายหน้าและมือสดด้วยกล้อง | มีโควตาฟรีจำกัด ต้องมีบัญชี Firebase | ปานกลางถึงสูงสำหรับความเร็วและการเด้งบนหลายรุ่น |

ผมแนะนำให้ใช้ A ทดสอบตรรกะทันที ใช้ B เมื่อมีเครื่อง และพิจารณา C ถ้าพี่มีบัญชีหรืออนุญาตให้ใช้

## ทางเลือกเรื่องเครื่อง 32 บิต

| ทางเลือก | ผลต่อผู้ใช้ | งานที่ต้องทำ |
| --- | --- | --- |
| 1. รองรับต่อแบบช้า (ตอนนี้) | ใช้ได้ แต่ตรวจใบหน้าหลังถ่ายใช้ 7–11 วินาที | ลดเวลาตรวจต่อ |
| 2. ไม่รองรับ แจ้งตอนเปิดแอป | เครื่อง 32 บิตใช้ไม่ได้เลย | ใช้ `Process.is64Bit()` ที่มีอยู่แล้วแสดงหน้าแจ้งเตือน และเลิกทำ Release แบบ armeabi-v7a |
| 3. รองรับแบบจำกัด | ใช้ได้เฉพาะโหมดฝ่ามือ หรือมีข้อความเตือนว่าช้า | ต้องตกลงขอบเขตก่อน |

ยังไม่รู้ว่าผู้ใช้จริงใช้เครื่อง 32 บิตกี่เปอร์เซ็นต์ จึงยังประเมินผลกระทบเป็นตัวเลขไม่ได้

## คำถามสำหรับพี่ออฟ

1. จะไม่รองรับเครื่อง 32 บิตไหมครับ ถ้าไม่รองรับ ให้แอปแจ้งตอนเปิดหรือห้ามติดตั้งเลยครับ
2. มีมือถือ 64 บิตให้ยืมทดสอบไหมครับ ถ้าไม่มี ใช้ emulator ก่อนได้ไหมครับ
3. ทีมมีบัญชี Firebase Test Lab ไหมครับ
4. ผู้ใช้กลุ่มเป้าหมายใช้มือถือระดับไหนเป็นส่วนใหญ่ครับ

## Ref

**เอกสารภายนอก**
- Android ABIs (armeabi-v7a = 32 บิต, arm64-v8a = 64 บิต): https://developer.android.com/ndk/guides/abis
- กล้องใน Android Emulator (virtual scene, นำเข้าภาพ): https://developer.android.com/studio/run/emulator-use-camera
- Chrome ย่อ user agent บน Android ("Android 10; K"): https://developer.chrome.com/blog/user-agent-reduction-android-model-and-version
- User-Agent reduction (MDN): https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/User-agent_reduction
- Firebase Test Lab อุปกรณ์ที่มีให้ใช้: https://firebase.google.com/docs/test-lab/android/available-testing-devices

**โค้ดในโปรเจกต์**
- เช็ก 64 บิตและ RAM: `app/src/main/java/com/example/facehandscanner/core/DeviceTier.kt:68-70`
- กฎแบ่งระดับเครื่อง: `core/DeviceTier.kt:30` (`classify`), สวิตช์ Debug ลดระดับ: `core/DeviceTier.kt:37` และ `app/build.gradle.kts:51-55`
- ใช้ระดับเลือกโหลดโมเดลมือพร้อมกัน: `core/DeviceTier.kt:48`, `core/HandDetectionCore.kt:57`
- แยก Release APK ตามชิป: `app/build.gradle.kts:74-78`
- หน้าเว็บทดสอบ JavaScript ของพี่: `build/bitness-check-20261110/index.html`
