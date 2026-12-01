# Hand Auto Exposure Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** ให้โหมดฝ่ามือกล้องหน้าเลือก AE 30 fps อัตโนมัติบนกล้องที่รองรับ และเปิดกล้องด้วย AE ปกติได้เมื่อการตั้งค่าแรกใช้ไม่ได้

**Architecture:** ให้กฎเลือกโปรไฟล์และการลองใหม่อยู่ในโค้ดที่ทดสอบบน JVM ได้ ให้หน้ากล้องมือสร้าง Preview และ ImageCapture ใหม่สำหรับการลองด้วย AE ปกติ และใช้ CameraCore ดูแล session ตามเดิม

**Tech Stack:** Kotlin, Jetpack Compose, CameraX, Camera2 Interop, JUnit

**Spec:** [ผลทดลองกล้องจริงและงานถัดไป](../../WORK_LOG.md#2026-11-09--ยืนยัน-ae-30-fps-กับฝ่ามือทั้งสองข้าง) ข้อกำหนดด้านล่างเป็นข้อเสนอสำหรับรอบแรกบนเครื่องที่ใช้อยู่

## Global Constraints

- โปรไฟล์ 30 fps ใช้กับฝ่ามือ กล้องหน้า และช่วง `[30, 30]` ที่กล้องรายงานว่ารองรับเท่านั้น
- กล้องหลัง กล้องที่ไม่รองรับ และกรณีอ่านความสามารถไม่ได้ใช้ AE ปกติ
- ลอง AE ปกติได้หนึ่งครั้งเมื่อ bind ด้วย 30 fps ล้มเหลว หรือ CameraX แจ้งข้อผิดพลาดระหว่างเปิดก่อนกล้องพร้อม แยกจากข้อผิดพลาดหลังเปิดสำเร็จและการปฏิเสธภาพที่ถ่ายแล้ว
- ผู้ทดสอบ Debug สามารถเลือก AE ปกติเพื่อเทียบผลได้ เกณฑ์คุณภาพภาพและเวลาค้างนิ่งใช้ค่าปัจจุบัน
- ใช้มือถือเครื่องเดิมยืนยันกล้องจริง เครื่องอื่นและทางสำรองที่บังคับให้ล้มเหลวรายงานแยกตามหลักฐานที่ตรวจได้
- โฟลเดอร์ปัจจุบันตรวจแล้วไม่มี Git repository ใช้ไฟล์สำรองใน `rollback/` สำหรับไฟล์ที่จะแก้

## Review Focus

- กล้องรายงานช่วง [5, 30] อย่างเดียว ต้องใช้ AE ปกติ (งาน 1)
- อ่านความสามารถกล้องไม่ได้ ต้องเปิดด้วย AE ปกติ (งาน 1)
- 30 fps เปิดไม่ได้ และ AE ปกติก็เปิดไม่ได้ ต้องแสดงข้อผิดพลาดครั้งเดียว (งาน 2)
- ผู้ใช้ปิดหรือสลับโหมดระหว่างเปิดกล้อง ต้องยกเลิกการลองซ้ำและเพิกเฉยต่อ callback เก่า (งาน 2)
- ภาพถ่ายไม่ผ่านเกณฑ์คุณภาพ ต้องแสดงเหตุเดิมและให้ถ่ายใหม่ตามปกติ (งาน 3)

---

### งาน 1 — เลือกโปรไฟล์สำหรับกล้องฝ่ามือ

**Files:** สร้าง `app/src/main/java/com/example/facehandscanner/camera/HandExposurePolicy.kt` และ `app/src/test/java/com/example/facehandscanner/camera/HandExposurePolicyTest.kt` แก้ `CameraSettings.kt`, `CameraScreen.kt` และส่วน ImageCapture builder ใน `HandCameraPreview.kt` ซึ่งอยู่ในแพ็กเกจเดียวกัน

**Interfaces:** `HandExposureProfile` มี `NORMAL` และ `FIXED_30`. `HandExposurePolicy.select(isFront: Boolean, supportsFixed30: Boolean, forceNormal: Boolean): HandExposureProfile` ให้โปรไฟล์แก่โค้ดเปิดกล้อง

- [ ] เขียนเทส `fixed30RequiresFrontSupportAndNoOverride` โดย assert ว่า `select(true, true, false) == FIXED_30` และทุกเงื่อนไขที่ปิดองค์ประกอบใดองค์ประกอบหนึ่งให้ `NORMAL`
- [ ] รัน `./gradlew.bat --offline :app:testDebugUnitTest --tests "*HandExposurePolicyTest"` และตรวจว่าเทสยังล้มเหลวเพราะกฎใหม่ยังไม่มี
- [ ] เปลี่ยนการตั้งค่าทดลองจากสวิตช์เปิด 30 fps เป็นตัวเลือก Debug **ใช้ AE ปกติ** ค่าเริ่มต้นปิด อ่านความสามารถด้วย Camera2 และ map กรณีไม่มีช่วงหรืออ่านไม่ได้เป็น `supportsFixed30=false` ใช้โปรไฟล์ที่เลือกใน ImageCapture builder ทั้ง Debug และ Release
- [ ] รันเทสเดิมซ้ำจนผ่าน และตรวจว่า log แยกโปรไฟล์ที่เลือกจากค่า fps และเวลารับแสงที่กล้องรายงานจริง

### งาน 2 — ลองเปิดใหม่ด้วย AE ปกติ

**Files:** สร้าง `app/src/main/java/com/example/facehandscanner/camera/HandCameraOpenAttempt.kt` และเทสชื่อเดียวกันใต้ `app/src/test/java/com/example/facehandscanner/camera/` แก้ `HandCameraPreview.kt` บริเวณ `cameraCore.open` และ `onDispose`

**Interfaces:** `HandCameraOpenAttempt(initialProfile: HandExposureProfile)` มี `profile`, `onOpenFailure(): Boolean` ซึ่งคืน true เมื่ออนุญาตลองด้วย NORMAL, `markReady()` และ `cancel()` ใช้หมายเลข attempt แยก callback ของ session ในหน้ากล้อง

- [ ] เขียนเทสให้ `FIXED_30 → failure → NORMAL` คืน true ครั้งเดียว จากนั้นคืน false ตรวจด้วยว่าเริ่มจาก NORMAL, markReady แล้ว หรือ cancel แล้ว คืน false ทันที
- [ ] รัน `./gradlew.bat --offline :app:testDebugUnitTest --tests "*HandCameraOpenAttemptTest"` และตรวจว่ากฎใหม่ยังไม่ถูกใช้ได้
- [ ] รวมจุดจัดการ bind error และ CameraX opening error เข้าเส้นทางเดียว ปิด session และปลดตัวสังเกตของ attempt เก่า แล้วสร้าง use case ใหม่โดยใช้ NORMAL; หลัง preview STREAMING หรือยกเลิกแล้วให้หยุด retry ใช้หมายเลข attempt ตรวจ callback ก่อนแก้ state หรือเปิดกล้องใหม่
- [ ] รันเทสกฎและตรวจเส้นทางเชื่อมต่อโดยจำลอง bind fail, CameraX opening error และ callback หลัง dispose โดยให้ผลเป็น fallback ครั้งเดียวหรือจบตามสถานะที่กำหนด

### งาน 3 — ตรวจบนมือถือและตัดสินว่าพร้อมใช้หรือยัง

**Files:** อัปเดต `docs/WORK_LOG.md` เก็บผลทดสอบใน `build/hand-ae-default-YYYYMMDD/`

- [ ] รัน `./gradlew.bat --offline -PfaceTestAbi=armeabi-v7a :app:testDebugUnitTest :app:assembleDebug :app:compileReleaseKotlin` ต้องขึ้น BUILD SUCCESSFUL แล้วติดตั้ง Debug APK ทับบนเครื่องเดิม
- [ ] เปิดกล้องหน้าฝ่ามือจากแอปที่เพิ่งเปิด ถ่ายซ้ายและขวาอย่างละ 1 ครั้ง ค่าโปรไฟล์ควรเป็น FIXED_30 บนเครื่องนี้ ตรวจ `actualAeFps` และผลบันทึกคู่ตามข้างมือ
- [ ] ใช้ตัวเลือก Debug **ใช้ AE ปกติ** เพื่อเช็กว่ากล้องยังเปิดและถ่ายได้ และแยกบันทึกจากผลจำลอง fallback ในงาน 2 ทดสอบภาพไม่ผ่านที่มีหลักฐานเดิมหรือกรณีจำลองเพื่อยืนยันว่าไม่ได้ retry กล้องจากการตัดสินคุณภาพภาพ
- [ ] ทำลำดับหน้า → ฝ่ามือ → หน้าอย่างน้อย 2 รอบและตรวจว่ากลับเข้ากล้องได้ ผลบันทึกตรงประเภท และไม่เห็นค้างหรือเด้งในชุดทดสอบ

## หลังรอบนี้

แยกแผนลดเวลารอใบหน้าเป็นอีกงาน เริ่มจากวัดรอบแรกกับรอบถ่ายซ้ำด้วย JPEG เดิม แล้วค่อยเลือกขั้นที่ใช้เวลามากที่สุดโดยอ้างอิงผลบนเครื่องจริง
