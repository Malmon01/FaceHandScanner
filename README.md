# FaceHandScanner

แอป Android สำหรับจัดท่า ถ่าย และตรวจคุณภาพภาพใบหน้าและฝ่ามือก่อนบันทึก

| สิ่งที่ต้องการ | เปิดที่ไหน |
| --- | --- |
| ดูว่ารอบล่าสุดแก้อะไร ทดสอบอะไร และเหลืออะไร | [บันทึกงานแต่ละรอบ](docs/WORK_LOG.md) |
| หาเอกสารเก่าตามหัวข้อ | [สารบัญเอกสาร](docs/README.md) |
| แก้โค้ดและหน้าจอแอป | `app/src/main/` |
| ดูโค้ดเฉพาะรุ่น Debug หรือ Release | `app/src/debug/` และ `app/src/release/` |
| ดูชุดทดสอบ | `app/src/test*/` สำหรับทดสอบบนคอม และ `app/src/androidTest*/` สำหรับทดสอบบน Android |
| หา APK ที่เพิ่งสร้าง | Debug: `app/build/outputs/apk/debug/app-debug.apk` · Release แยกตามชิป: `app/build/outputs/apk/release/app-<ABI>-release.apk` เครื่อง 32 บิตใช้ `armeabi-v7a` เครื่อง 64 บิตใช้ `arm64-v8a` |
| หา Logcat ภาพตรวจสอบ และผลทดลองเดิม | `build/` ตามชื่อหัวข้อและวันที่ ดูรายละเอียดในบันทึกงาน |
| หาไฟล์ก่อนแก้เพื่อเทียบหรือย้อนงาน | `rollback/before-…/` |
| หาเครื่องมือที่ใช้ช่วยตรวจสอบ | `tools/` |

เปิดโฟลเดอร์โปรเจกต์ใน Android Studio แล้วกด Run เพื่อสร้างและรันแอป ไฟล์ `build.gradle.kts` และ `settings.gradle.kts` เป็นการตั้งค่าการสร้างโปรเจกต์ ส่วน `local.properties` เก็บตำแหน่ง Android SDK ของเครื่องนี้

